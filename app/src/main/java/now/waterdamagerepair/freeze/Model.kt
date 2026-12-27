package now.waterdamagerepair.freeze

import java.time.*
import java.util.UUID
import kotlin.math.roundToInt

const val MAX_HOMES = 3

data class Place(val zip: String, val lat: Double, val lon: Double, val state: String, val town: String) {
    companion object {
        fun fromLine(line: String): Place {
            val (zip, lat, lon, state, town) = line.split('|')
            require(zip.length == 5 && zip.all { it in '0'..'9' })
            return Place(zip, lat.toDouble(), lon.toDouble(), state, town)
        }
    }

    val title get() = "$town, $state"
}

fun helpUrl(place: Place?, spanish: Boolean): String {
    val page = if (spanish) "/es/tuberia-rota" else "/cost/burst-pipe"
    val local = place?.let { "zip=${it.zip}&" }.orEmpty()
    return "https://waterdamagerepair.now$page?${local}utm_source=android_freeze_app&utm_medium=app&utm_campaign=burst"
}

fun degreesF(value: Double, unit: String): Int = when (unit) {
    "F" -> value
    "C" -> value * 9 / 5 + 32
    else -> error("Unrecognized forecast unit")
}.roundToInt()

data class Night(val start: Instant, val end: Instant, val low: Int) {
    // At 2 a.m. NWS can start the partial overnight period after midnight.
    fun evening(zone: ZoneId): LocalDate = end.atZone(zone).toLocalDate().minusDays(1)
}

data class Week(val zone: ZoneId, val issued: Instant, val nearby: Boolean, val nights: List<Night>) {
    fun ahead(now: Instant) = nights.filter { it.end > now }.sortedBy { it.end }.take(7)
    fun current(now: Instant) = issued <= now.plusSeconds(900) && now < issued.plus(Duration.ofHours(24))
}

data class Home(
    val place: Place, val id: String = UUID.randomUUID().toString(),
    val week: Week? = null, val remind: Boolean = false, val threshold: Int = 20,
    val sent: LocalDate? = null, val valve: String = "", val checked: Set<Int> = emptySet()
)

fun canAdd(homes: List<Home>, zip: String) = homes.size < MAX_HOMES && homes.none { it.place.zip == zip }

data class Reminder(val date: LocalDate, val at: Instant, val night: Night)

fun Home.next(now: Instant): Reminder? {
    val forecast = week ?: return null
    if (!remind || !forecast.current(now)) return null
    return forecast.ahead(now).firstNotNullOfOrNull { night ->
        val date = night.evening(forecast.zone)
        val due = date.atTime(16, 0).atZone(forecast.zone).toInstant()
        val cutoff = date.atTime(22, 0).atZone(forecast.zone).toInstant()
        val at = maxOf(due, now)
        if (night.low <= threshold && date != sent && at < cutoff && forecast.current(at))
            Reminder(date, at, night) else null
    }
}
