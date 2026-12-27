package now.waterdamagerepair.freeze

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import java.time.Instant

@Composable
fun AddHome(app: App, w: Words, close: () -> Unit, burst: () -> Unit) {
    var zip by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    fun add() {
        if (pending || zip.length != 5) return
        focus.clearFocus()
        pending = true
        val code = zip
        scope.launch {
            val existing = app.homes.firstOrNull { it.place.zip == code }
            if (existing != null) { app.select(existing.id); close(); return@launch }
            val p = withContext(Dispatchers.IO) { app.lookup(code) }
            pending = false
            if (p == null) error = true
            else { app.add(p); close() }
        }
    }
    Text(if (app.homes.isEmpty()) w("Cold nights at home", "Noches frías en casa")
        else w("Add another home", "Añade otra vivienda"),
        style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
    Text(w("See overnight lows and choose when to get a reminder to check your pipes. Save up to three US ZIP codes.",
        "Consulta las mínimas y elige cuándo recibir un aviso para revisar las tuberías. Guarda hasta tres códigos postales de EE. UU."))
    CardBody {
        OutlinedTextField(value = zip, onValueChange = { input ->
            zip = input.filter { it in '0'..'9' }.take(5); error = false
        }, label = { Text(w("US ZIP code", "Código postal de EE. UU.")) },
            modifier = Modifier.fillMaxWidth(), singleLine = true, readOnly = pending,
            isError = error, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }))
        if (error) Text(w("No matching ZIP area. Try a nearby residential ZIP code.",
            "No encontramos esa zona. Prueba con un código postal residencial cercano."))
        Detail(w("For forecasts, your phone sends an approximate point for this ZIP code to the National Weather Service. No GPS or account needed.",
            "Para obtener el pronóstico, tu teléfono envía un punto aproximado de esta zona al Servicio Meteorológico Nacional. Sin GPS ni cuenta."))
        Button(onClick = { add() }, enabled = zip.length == 5 && !pending, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
            Text(w("See forecast", "Ver pronóstico"))
        }
        if (app.homes.isNotEmpty()) TextButton(onClick = close) { Text(w("Cancel", "Cancelar")) }
    }
    OutlinedButton(onClick = burst, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
        Text(w("Pipe burst? See what to do", "¿Se rompió una tubería? Qué hacer"))
    }
    Detail(w("The checklists work offline, even without a ZIP code.",
        "Las listas funcionan sin internet, incluso sin código postal."))
}

private val blue = Color(0xFF076EB3)

@Composable
fun Outlook(app: App, h: Home, w: Words, now: Instant, resume: Int, prepare: () -> Unit) {
    val p = h.place
    val week = h.week
    val nights = week?.ahead(now).orEmpty()
    val cold = nights.minByOrNull { it.low }
    val refreshing = app.busy(h.id)
    var deleting by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(p.title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        IconButton(onClick = { app.refresh(h.id) }, enabled = !refreshing) {
            if (refreshing) CircularProgressIndicator(Modifier.size(21.dp), strokeWidth = 2.dp)
            else Icon(Icons.Rounded.Refresh, w("Refresh", "Actualizar"))
        }
    }
    if (app.offline(h.id) || (week != null && !week.current(now))) {
        CardBody {
            Text(when {
                week == null -> w("Forecast unavailable. Check your connection and try again.",
                    "Pronóstico no disponible. Revisa la conexión e inténtalo otra vez.")
                !week.current(now) -> w("Old forecast. Reminders are paused until the forecast updates.",
                    "Pronóstico desactualizado. Los avisos se reanudarán cuando se actualice.")
                else -> w("Update failed. Showing the saved forecast.", "No se pudo actualizar. Se muestra el pronóstico guardado.")
            })
            TextButton(onClick = { app.refresh(h.id) }, enabled = !refreshing) { Text(w("Try again", "Reintentar")) }
        }
    }
    if (week != null && cold != null && week.current(now)) {
        val today = now.atZone(week.zone).toLocalDate()
        fun title(night: Night): String {
            val date = night.evening(week.zone)
            return when {
                date < today -> w("Overnight", "Madrugada")
                date == today -> w("Tonight", "Esta noche")
                else -> w.date(w("EEE, MMM d", "EEE d MMM")).format(date).replaceFirstChar { it.titlecase(w.locale) }
            }
        }
        Surface(color = blue, contentColor = Color.White, shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(w("Coldest night", "Noche más fría"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Icon(Icons.Rounded.AcUnit, null, Modifier.size(27.dp))
                }
                Text("${cold.low}°F", fontSize = 53.sp, lineHeight = 61.sp, fontWeight = FontWeight.Bold)
                Text(title(cold), style = MaterialTheme.typography.titleLarge)
                if (cold.low <= 32) {
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = prepare, colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White, contentColor = Color(0xFF161A1F))) {
                        Text(w("Check your pipes", "Revisa las tuberías"))
                    }
                }
            }
        }
        Reminders(app, h, w, resume)
        Heading(w("Overnight lows", "Mínimas nocturnas"))
        CardBody {
            nights.forEachIndexed { index, n ->
                if (index != 0) HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 29.dp)) {
                    Text(title(n), Modifier.weight(1f))
                    if (n.low <= h.threshold) Icon(Icons.Rounded.AcUnit, w("At or below your limit", "Igual o inferior al límite"),
                        Modifier.padding(end = 9.dp).size(18.dp))
                    Text("${n.low}°F", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Detail(w("A snowflake marks lows at or below ${h.threshold}°F. Outdoor temperatures alone cannot predict a frozen pipe.",
            "El copo marca mínimas de ${h.threshold}°F o menos. La temperatura exterior por sí sola no predice si se congelará una tubería."))
    } else {
        if (refreshing) Text(w("Getting the forecast…", "Buscando el pronóstico…"))
        else if (!app.offline(h.id) && (week == null || week.current(now))) {
            Text(w("No upcoming nights. Refresh the forecast.", "Sin noches previstas. Actualiza el pronóstico."))
        }
        OutlinedButton(onClick = prepare) { Text(w("Open offline checklist", "Abrir lista sin conexión")) }
        Reminders(app, h, w, resume)
    }
    if (week != null) {
        val time = w.date(w("MMM d, h:mm a z", "d MMM, HH:mm z")).format(week.issued.atZone(week.zone))
        Detail(w("National Weather Service · Updated $time", "Servicio Meteorológico Nacional · Actualizado el $time"))
        if (week.nearby) Detail(w("A nearby land point is used because the ZIP center is offshore.",
            "Se usa un punto cercano en tierra porque el centro de la zona está en el agua."))
    }
    OutlinedButton(onClick = { deleting = true }) { Text(w("Remove ${p.zip}", "Eliminar ${p.zip}")) }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false },
        title = { Text(w("Remove ${p.zip}?", "¿Eliminar ${p.zip}?")) },
        text = { Text(w("Delete the forecast, shutoff note and checklist and stop reminders for this ZIP code.",
            "Borra el pronóstico, la nota de la llave de paso y la lista y desactiva los avisos de esta zona.")) },
        confirmButton = { TextButton(onClick = { app.remove(h.id) }) { Text(w("Remove", "Eliminar")) } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text(w("Cancel", "Cancelar")) } })
}

@Composable
private fun Reminders(app: App, h: Home, w: Words, resume: Int) {
    val context = LocalContext.current
    var blocked by rememberSaveable { mutableStateOf(false) }
    var details by rememberSaveable { mutableStateOf(false) }
    var allowed by remember(resume) { mutableStateOf(app.permitted()) }
    fun enable() {
        allowed = app.permitted()
        blocked = !allowed
        if (allowed) {
            app.change(h.id) { it.copy(remind = true) }
            if (h.week?.current(Instant.now()) != true) app.refresh(h.id)
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { enable() }
    CardBody {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(w("Remind me at 4 PM", "Avísame a las 4 p. m."), fontWeight = FontWeight.SemiBold)
                Detail(w("Local time in ${h.place.zip}", "Hora local de ${h.place.zip}"))
            }
            Switch(checked = h.remind, modifier = Modifier.semantics {
                contentDescription = w("Cold night reminder for ${h.place.zip}", "Aviso de frío para ${h.place.zip}")
            }, onCheckedChange = { on ->
                if (!on) app.change(h.id) { it.copy(remind = false) }
                else if (Build.VERSION.SDK_INT >= 33 && !app.permitted()) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                else enable()
            })
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(20, 32).forEach { t ->
                FilterChip(selected = h.threshold == t, onClick = { app.change(h.id) { it.copy(threshold = t) } },
                    label = { Text(w("$t°F or below", "$t°F o menos")) })
            }
        }
        Detail(w("When on, the phone checks this area's forecast in the background. Android may delay or miss reminders.",
            "Al activarlo, el teléfono consulta el pronóstico de esta zona en segundo plano. Android puede retrasar u omitir avisos."))
        if (!allowed && (blocked || h.remind)) {
            Text(w("Notifications are blocked on this phone.", "Este teléfono tiene las notificaciones bloqueadas."))
            OutlinedButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text(w("Notification settings", "Configurar notificaciones")) }
        }
        if (h.remind) {
            Text(w("How reminders work", "Cómo funcionan los avisos"), Modifier.fillMaxWidth()
                .clickable(role = Role.Button) { details = !details }.padding(vertical = 8.dp), fontWeight = FontWeight.Medium)
            if (details) Detail(w("Once per qualifying night, from 4 to 10 PM at this home. Requires a forecast less than a day old. Check the weather yourself if service is interrupted.",
                "Un aviso por noche que cumpla el límite, entre las 4 y las 10 p. m. en esta vivienda. Requiere un pronóstico de menos de un día. Si falla el servicio, consulta el tiempo."))
        }
    }
}
