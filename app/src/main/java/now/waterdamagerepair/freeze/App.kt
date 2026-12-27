package now.waterdamagerepair.freeze

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.app.job.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import java.time.Instant
import java.util.concurrent.TimeUnit

private const val CHANNEL = "cold_nights"
private const val JOB = 315
private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
const val OPEN_HOME = "home"

class App : Application() {
    private val saved by lazy { getSharedPreferences("freeze", MODE_PRIVATE) }
    private val alerts by lazy { getSystemService(NotificationManager::class.java) }
    private val alarms by lazy { getSystemService(AlarmManager::class.java) }
    private val jobs by lazy { getSystemService(JobScheduler::class.java) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val loading = mutableStateMapOf<String, Deferred<Unit>>()
    private val failed = mutableStateMapOf<String, Boolean>()

    var homes by mutableStateOf(emptyList<Home>())
        private set
    var active by mutableStateOf("")
        private set
    val current get() = homes.firstOrNull { it.id == active }
    fun busy(id: String) = loading.containsKey(id)
    fun offline(id: String) = failed[id] == true

    private val es get() = resources.configuration.locales[0].language == "es"

    override fun onCreate() {
        super.onCreate()
        homes = unpack(saved.getString("homes", "[]") ?: "[]")
        active = saved.getString("active", "") ?: ""
        if (current == null) active = homes.firstOrNull()?.id.orEmpty()
        alerts.createNotificationChannel(NotificationChannel(CHANNEL,
            if (es) "Noches frías" else "Cold nights", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun save() {
        saved.edit().putString("homes", homes.pack()).putString("active", active).apply()
    }

    fun select(id: String?) {
        if (homes.none { it.id == id }) return
        active = id ?: return
        save()
    }

    fun add(p: Place) {
        if (!canAdd(homes, p.zip)) return
        val h = Home(place = p)
        homes = homes + h
        select(h.id)
        refresh(h.id)
    }

    fun remove(id: String) {
        loading.remove(id)?.cancel()
        failed.remove(id)
        alerts.cancel(id, 1)
        homes = homes.filterNot { it.id == id }
        if (active == id) active = homes.firstOrNull()?.id.orEmpty()
        save()
        schedule()
    }

    fun change(id: String, edit: (Home) -> Home) {
        val old = homes.firstOrNull { it.id == id } ?: return
        val updated = edit(old)
        homes = homes.map { if (it.id == id) updated else it }
        save()
        if (old.remind != updated.remind || old.threshold != updated.threshold || old.week != updated.week) {
            if (!updated.remind) alerts.cancel(id, 1)
            schedule()
        }
    }

    // One in-flight read per home. Never merge a delayed response into a different
    // selection, a removed/re-added ZIP or over a newer note or threshold.
    fun refresh(id: String): Deferred<Unit>? {
        loading[id]?.let { return it }
        val home = homes.firstOrNull { it.id == id } ?: return null
        failed.remove(id)
        val work = scope.async(start = CoroutineStart.LAZY) {
            try {
                val week = withContext(Dispatchers.IO) { forecast(home.place) }
                change(id) { h -> if (h.week != null && h.week.issued > week.issued) h else h.copy(week = week) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed[id] = true
            } finally { loading.remove(id) }
        }
        loading[id] = work
        work.start()
        return work
    }

    fun permitted() = (Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
        alerts.areNotificationsEnabled() && alerts.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    @SuppressLint("MissingPermission")
    private fun notify(h: Home, r: Reminder): Boolean {
        if (!permitted()) return false
        val intent = Intent(this, MainActivity::class.java).putExtra(OPEN_HOME, h.id).setAction(h.id)
        val open = PendingIntent.getActivity(this, 0, intent, FLAGS)
        val title = "${h.place.title} · ${h.place.zip}"
        val text = if (es) "Mínima de ${r.night.low} °F esta noche. Revisa las tuberías expuestas."
            else "Low of ${r.night.low}°F tonight. Check exposed pipes before bed."
        val notification = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_note)
            .setContentTitle(title).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true)
            .setTimeoutAfter((r.night.end.toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(1))
            .build()
        return try { alerts.notify(h.id, 1, notification); true } catch (_: SecurityException) { false }
    }

    // Android may defer both jobs and inexact alarms. Re-evaluate the forecast,
    // permission and local hour on every wake, even after reboot or a clock change.
    fun schedule() {
        val tick = PendingIntent.getBroadcast(this, 0, Intent(this, ReminderReceiver::class.java), FLAGS)
        val enabled = permitted() && homes.any { it.remind }
        if (!enabled) {
            alarms.cancel(tick)
            if (jobs.getPendingJob(JOB) != null) jobs.cancel(JOB)
            return
        }
        if (jobs.getPendingJob(JOB) == null) {
            jobs.schedule(JobInfo.Builder(JOB, ComponentName(this, ForecastJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(TimeUnit.HOURS.toMillis(6)).setPersisted(true).build())
        }
        val now = Instant.now()
        val updated = homes.map { h ->
            val r = h.next(now)
            if (r != null && r.at <= now && notify(h, r)) h.copy(sent = r.date) else h
        }
        if (updated != homes) { homes = updated; save() }
        val next = homes.mapNotNull { it.next(now)?.at }.filter { it > now }.minOrNull()
        if (next != null) alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), tick)
        else alarms.cancel(tick)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            null, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> (context.applicationContext as App).schedule()
        }
    }
}

class ForecastJob : JobService() {
    private var work: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        val app = application as App
        if (!app.permitted() || app.homes.none { it.remind }) { app.schedule(); return false }
        work = CoroutineScope(Dispatchers.Main).launch {
            app.homes.filter { it.remind }.mapNotNull { app.refresh(it.id) }.joinAll()
            app.schedule()
            jobFinished(params, false)
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean { work?.cancel(); return true }
}
