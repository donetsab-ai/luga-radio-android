package lradio.app.network

import android.content.Context

// ---- Weather (site: weather_api.php, 7.16) ----------------------------------

data class WeatherInfo(
    val temp: Int,
    val condition: String,
    val isDay: Boolean,
    val season: String,
    val city: String,
    val country: String
)

object WeatherRepository {
    suspend fun fetch(context: Context): WeatherInfo? {
        val j = SiteApi.getJson(context, "weather_api.php").json ?: return null
        if (!j.optBoolean("ok", false) || !j.optBoolean("available", false)) return null
        val city = j.optString("city").trim()
        val country = j.optString("country").trim()
        if (city.isBlank() && country.isBlank()) return null
        return WeatherInfo(
            temp = j.optInt("temp", 0),
            condition = j.optString("condition").trim(),
            isDay = j.optBoolean("is_day", true),
            season = j.optString("season").trim(),
            city = city,
            country = country
        )
    }
}

// ---- Listener geography (site: geo_api.php, 7.17) ---------------------------

data class GeoCountry(
    val cc: String,
    val country: String,
    val current: Int,
    val today: Int
)

data class GeoInfo(
    val countries: List<GeoCountry>,
    val currentTotal: Int,
    val countries24h: Int
)

object GeoRepository {
    suspend fun fetch(context: Context): GeoInfo? {
        val j = SiteApi.getJson(context, "geo_api.php").json ?: return null
        if (!j.optBoolean("ok", false) || !j.optBoolean("available", true)) return null
        val arr = j.optJSONArray("countries") ?: return null
        val list = ArrayList<GeoCountry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val cc = o.optString("cc").trim().uppercase()
            if (cc.length != 2) continue
            list += GeoCountry(
                cc = cc,
                country = o.optString("country").trim(),
                current = o.optInt("current", 0),
                today = o.optInt("today", 0)
            )
        }
        if (list.isEmpty()) return null
        val sorted = list.sortedWith(
            compareByDescending<GeoCountry> { it.current }.thenByDescending { it.today }
        )
        return GeoInfo(
            countries = sorted,
            currentTotal = j.optInt("current_total", sorted.sumOf { it.current }),
            countries24h = j.optInt("countries_24h", sorted.size)
        )
    }
}

// ---- Live listeners counter (site: listeners_live.php, 7.18) ----------------

data class ListenersLiveInfo(
    val mode: String,
    val allowed: Boolean,
    val current: Int,
    val delta: Int
)

object ListenersLiveRepository {
    suspend fun fetch(context: Context, bearer: String? = null): ListenersLiveInfo? {
        val j = SiteApi.getJson(context, "listeners_live.php", bearer = bearer).json ?: return null
        if (!j.optBoolean("ok", false)) return null
        return ListenersLiveInfo(
            mode = j.optString("mode").trim(),
            allowed = j.optBoolean("allowed", false),
            current = j.optInt("current", 0),
            delta = j.optInt("delta", 0)
        )
    }
}
