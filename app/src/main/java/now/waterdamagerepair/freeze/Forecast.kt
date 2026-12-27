package now.waterdamagerepair.freeze

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

fun Context.lookup(zip: String): Place? =
    assets.open("zips.txt").bufferedReader().useLines { rows ->
        rows.firstOrNull { it.startsWith("$zip|") }?.let(Place::fromLine)
    }

private fun properties(address: String): JSONObject {
    val url = URL(address)
    require(url.protocol == "https" && url.host == "api.weather.gov" && url.port == -1)
    val conn = url.openConnection() as HttpsURLConnection
    try {
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 9000
        conn.readTimeout = 12000
        conn.setRequestProperty("Accept", "application/geo+json")
        conn.setRequestProperty("User-Agent", "FreezeAlert-Android/1.0 (https://waterdamagerepair.now/contact)")
        check(conn.responseCode == 200)
        return conn.inputStream.bufferedReader().use { JSONObject(it.readText()) }.getJSONObject("properties")
    } finally { conn.disconnect() }
}

private fun JSONArray.rows() = (0 until length()).map { getJSONObject(it) }

fun forecast(place: Place): Week {
    // A coastal ZIP's center can be in the water. Use a nearby land forecast only
    // when the service identifies the center as marine. Mark the result as such.
    val steps = listOf(0.0 to 0.0, 0.0 to -0.05, 0.0 to 0.05, 0.05 to 0.0, -0.05 to 0.0)
    for ((ix, step) in steps.withIndex()) {
        val at = String.format(Locale.US, "%.3f,%.3f", place.lat + step.first, place.lon + step.second)
        val point = properties("https://api.weather.gov/points/$at")
        if (point.optString("type") == "marine") continue
        val zone = ZoneId.of(point.getString("timeZone"))
        val forecast = properties(point.getString("forecast"))
        val issued = Instant.parse(forecast.getString("updateTime"))
        val nights = forecast.getJSONArray("periods").rows().filter { !it.getBoolean("isDaytime") }.map {
            Night(Instant.parse(it.getString("startTime")), Instant.parse(it.getString("endTime")),
                degreesF(it.getDouble("temperature"), it.getString("temperatureUnit")))
        }
        check(nights.isNotEmpty())
        return Week(zone, issued, ix > 0, nights)
    }
    error("No land forecast")
}

private fun Week.pack() = JSONObject().put("zone", zone.id).put("issued", issued.toString())
    .put("nearby", nearby).put("nights", JSONArray(nights.map {
        JSONObject().put("start", it.start.toString()).put("end", it.end.toString()).put("low", it.low)
    }))

private fun JSONObject.week() = Week(ZoneId.of(getString("zone")), Instant.parse(getString("issued")),
    getBoolean("nearby"), getJSONArray("nights").rows().map {
        Night(Instant.parse(it.getString("start")), Instant.parse(it.getString("end")), it.getInt("low"))
    })

fun List<Home>.pack() = JSONArray(map { h ->
    val p = h.place
    JSONObject().put("place", "${p.zip}|${p.lat}|${p.lon}|${p.state}|${p.town}")
        .put("id", h.id).put("week", h.week?.pack()).put("remind", h.remind)
        .put("threshold", h.threshold).put("sent", h.sent?.toString())
        .put("valve", h.valve).put("checked", JSONArray(h.checked))
}).toString()

fun unpack(text: String): List<Home> = runCatching {
    JSONArray(text).rows().map { row ->
        val marks = row.getJSONArray("checked")
        Home(Place.fromLine(row.getString("place")), row.getString("id"), row.optJSONObject("week")?.week(),
            row.getBoolean("remind"), row.getInt("threshold"), row.optString("sent").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
            row.getString("valve"), (0 until marks.length()).map { marks.getInt(it) }.toSet())
    }
}.getOrDefault(emptyList())
