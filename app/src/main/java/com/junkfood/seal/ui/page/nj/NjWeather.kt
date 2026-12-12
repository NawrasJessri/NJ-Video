package com.junkfood.seal.ui.page.nj

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * 4.7.0 Wetter in der Himmelskarte (Entwurf „أ“ vom Nutzer): Open-Meteo – kostenlos, ohne Schlüssel und Konto.
 * Nur der ungefähre Standort (ACCESS_COARSE_LOCATION, auf ~10 km gerundet) geht an Open-Meteo; der Ortsname kommt vom
 * Android-Geocoder. Zwischenspeicher 30 Minuten, offline bleibt das letzte Wetter sichtbar.
 */
object NjWeather {
    private const val STATE = "nj_wx" // "" = noch nicht gefragt, "on", "off"
    private const val CACHE = "nj_wx_cache"
    private const val MAX_AGE = 30 * 60 * 1000L

    enum class Kind(val label: Int) {
        Clear(R.string.nj_wx_clear),
        Partly(R.string.nj_wx_partly),
        Cloudy(R.string.nj_wx_cloudy),
        Fog(R.string.nj_wx_fog),
        Drizzle(R.string.nj_wx_drizzle),
        Rain(R.string.nj_wx_rain),
        Snow(R.string.nj_wx_snow),
        Storm(R.string.nj_wx_storm);

        val wet get() = this == Drizzle || this == Rain || this == Storm

        companion object {
            /** WMO-Wettercodes von Open-Meteo. */
            fun of(code: Int): Kind =
                when (code) {
                    0, 1 -> Clear
                    2 -> Partly
                    3 -> Cloudy
                    45, 48 -> Fog
                    51, 53, 55, 56, 57 -> Drizzle
                    61, 63, 65, 66, 67, 80, 81, 82 -> Rain
                    71, 73, 75, 77, 85, 86 -> Snow
                    95, 96, 99 -> Storm
                    else -> Cloudy
                }
        }
    }

    data class Hour(val hour: Int, val temp: Int, val code: Int, val day: Boolean)

    data class Wx(
        val temp: Int,
        val code: Int,
        val day: Boolean,
        val max: Int,
        val min: Int,
        val city: String,
        val time: Long,
        val hours: List<Hour>,
    ) {
        val kind get() = Kind.of(code)
    }

    /** Testhilfe/Vorschau: festes Wetter. */
    var forced by androidx.compose.runtime.mutableStateOf<Wx?>(null)

    fun state(): String = runCatching { STATE.getString("") }.getOrDefault("")

    fun setState(s: String) = STATE.updateString(s)

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun cached(): Wx? = runCatching { parseCache(CACHE.getString("")) }.getOrNull()

    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()
    }

    /** Frisches Wetter (oder den Zwischenspeicher, wenn jünger als 30 Min. bzw. offline). */
    suspend fun load(context: Context, force: Boolean = false): Wx? =
        withContext(Dispatchers.IO) {
            val old = cached()
            if (!force && old != null && System.currentTimeMillis() - old.time < MAX_AGE) return@withContext old
            if (!hasPermission(context)) return@withContext old
            val loc = location(context) ?: return@withContext old
            // ~10 km genau: mehr braucht das Wetter nicht
            val lat = (loc.latitude * 10).roundToInt() / 10.0
            val lon = (loc.longitude * 10).roundToInt() / 10.0
            val body = runCatching { fetch(lat, lon) }.getOrNull() ?: return@withContext old
            val city = runCatching { cityName(context, loc) }.getOrNull().orEmpty().ifBlank { old?.city.orEmpty() }
            val wx = runCatching { parse(body, city, System.currentTimeMillis()) }.getOrNull() ?: return@withContext old
            runCatching { CACHE.updateString(toCache(wx)) }
            wx
        }

    private fun fetch(lat: Double, lon: Double): String? {
        val url =
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code,is_day&hourly=temperature_2m,weather_code,is_day" +
                "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=2"
        val req = Request.Builder().url(url).header("User-Agent", "NJVideo-Android").build()
        client.newCall(req).execute().use { r -> return if (r.isSuccessful) r.body.string() else null }
    }

    /** Antwort von Open-Meteo lesen; die nächsten 5 Stunden ab der aktuellen Stunde. */
    fun parse(body: String, city: String, now: Long): Wx {
        val o = JSONObject(body)
        val cur = o.getJSONObject("current")
        val curTime = cur.optString("time") // z. B. 2026-12-12T14:15 (Ortszeit)
        val hourly = o.getJSONObject("hourly")
        val times = hourly.getJSONArray("time")
        val temps = hourly.getJSONArray("temperature_2m")
        val codes = hourly.getJSONArray("weather_code")
        val days = hourly.optJSONArray("is_day")
        val curHour = curTime.take(13) // yyyy-MM-ddTHH
        var start = (0 until times.length()).firstOrNull { times.getString(it).take(13) == curHour } ?: 0
        start += 1
        val hours =
            (start until minOf(start + 5, times.length())).map { i ->
                Hour(
                    hour = times.getString(i).substring(11, 13).toInt(),
                    temp = temps.getDouble(i).roundToInt(),
                    code = codes.getInt(i),
                    day = days?.optInt(i, 1) != 0,
                )
            }
        val daily = o.optJSONObject("daily")
        return Wx(
            temp = cur.getDouble("temperature_2m").roundToInt(),
            code = cur.getInt("weather_code"),
            day = cur.optInt("is_day", 1) != 0,
            max = daily?.getJSONArray("temperature_2m_max")?.optDouble(0)?.roundToInt() ?: 0,
            min = daily?.getJSONArray("temperature_2m_min")?.optDouble(0)?.roundToInt() ?: 0,
            city = city,
            time = now,
            hours = hours,
        )
    }

    private fun toCache(w: Wx): String =
        JSONObject()
            .put("t", w.temp).put("c", w.code).put("d", w.day).put("mx", w.max).put("mn", w.min).put("city", w.city).put("time", w.time)
            .put("h", JSONArray().apply { w.hours.forEach { put(JSONObject().put("h", it.hour).put("t", it.temp).put("c", it.code).put("d", it.day)) } })
            .toString()

    private fun parseCache(s: String): Wx? {
        if (s.isBlank()) return null
        val o = JSONObject(s)
        val h = o.optJSONArray("h") ?: JSONArray()
        return Wx(
            o.getInt("t"), o.getInt("c"), o.optBoolean("d", true), o.optInt("mx"), o.optInt("mn"), o.optString("city"), o.getLong("time"),
            (0 until h.length()).map { h.getJSONObject(it).let { x -> Hour(x.getInt("h"), x.getInt("t"), x.getInt("c"), x.optBoolean("d", true)) } },
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun location(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val last =
            providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 6 * 60 * 60 * 1000L) return last
        val provider =
            when {
                LocationManager.NETWORK_PROVIDER in providers -> LocationManager.NETWORK_PROVIDER
                LocationManager.FUSED_PROVIDER in providers -> LocationManager.FUSED_PROVIDER
                LocationManager.GPS_PROVIDER in providers -> LocationManager.GPS_PROVIDER
                else -> return last
            }
        val fresh =
            withTimeoutOrNull(12_000) {
                withContext(Dispatchers.Main) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val cancel = CancellationSignal()
                        cont.invokeOnCancellation { cancel.cancel() }
                        runCatching {
                            LocationManagerCompat.getCurrentLocation(lm, provider, cancel, ContextCompat.getMainExecutor(context)) { l ->
                                if (cont.isActive) cont.resume(l)
                            }
                        }.onFailure { if (cont.isActive) cont.resume(null) }
                    }
                }
            }
        return fresh ?: last
    }

    @Suppress("DEPRECATION")
    private fun cityName(context: Context, loc: Location): String? {
        if (!Geocoder.isPresent()) return null
        val a = Geocoder(context, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull() ?: return null
        return a.locality ?: a.subAdminArea ?: a.adminArea
    }

    /** Emoji für die Stundenvorschau. */
    fun emoji(code: Int, day: Boolean): String =
        when (Kind.of(code)) {
            Kind.Clear -> if (day) "☀️" else "🌙"
            Kind.Partly -> if (day) "⛅" else "☁️"
            Kind.Cloudy -> "☁️"
            Kind.Fog -> "🌫️"
            Kind.Drizzle -> "🌦️"
            Kind.Rain -> "🌧️"
            Kind.Snow -> "❄️"
            Kind.Storm -> "⛈️"
        }

    /**
     * Gehobene Zeile unter der Begrüßung – passend zu Tageszeit und Wetter (ohne Wetter nur zur Tageszeit).
     */
    fun mood(w: Wx?, hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Int {
        val night = hour >= 21 || hour < 5
        if (w == null)
            return when (hour) {
                in 5..10 -> R.string.nj_mood_morning
                in 11..16 -> R.string.nj_mood_day
                in 17..20 -> R.string.nj_mood_evening
                else -> R.string.nj_mood_night
            }
        return when {
            w.kind == Kind.Storm -> R.string.nj_mood_storm
            w.kind == Kind.Snow -> R.string.nj_mood_snow
            w.kind.wet -> if (night) R.string.nj_mood_rain_night else R.string.nj_mood_rain
            w.kind == Kind.Fog -> R.string.nj_mood_fog
            w.temp <= 2 -> R.string.nj_mood_cold
            w.temp >= 30 && !night -> R.string.nj_mood_hot
            w.kind == Kind.Clear && (night || !w.day) -> R.string.nj_mood_clear_night
            w.kind == Kind.Clear && hour in 5..10 -> R.string.nj_mood_clear_morning
            w.kind == Kind.Clear -> R.string.nj_mood_clear_day
            night || !w.day -> R.string.nj_mood_cloudy_night
            else -> R.string.nj_mood_cloudy
        }
    }
}
