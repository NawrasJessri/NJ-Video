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
        /** 4.8.0: restliche Stunden des heutigen Tages (nur für die Morgen-Benachrichtigung, nicht im Cache). */
        val today: List<Hour> = emptyList(),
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
            runCatching { com.junkfood.seal.NjWidgetState.push(context) }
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
        val today =
            (start - 1 until times.length()).filter { times.getString(it).take(10) == curHour.take(10) }.map { i ->
                Hour(times.getString(i).substring(11, 13).toInt(), temps.getDouble(i).roundToInt(), codes.getInt(i), days?.optInt(i, 1) != 0)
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
            today = today,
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

    // ---------- 4.8.0: Widget, Alter des Wetters, Morgen-Hinweis ----------

    /** „☀️ 8° · Koblenz“ für das 2×2-Widget – nur wenn das Wetter eingeschaltet und bekannt ist. */
    fun widgetLine(context: Context): String? {
        if (state() != "on") return null
        val w = cached() ?: return null
        if (System.currentTimeMillis() - w.time > 6 * 60 * 60 * 1000L) return null
        return "${emoji(w.code, w.day)} ${w.temp}°" + if (w.city.isNotBlank()) " · ${w.city}" else ""
    }

    /** „vor 2 Stunden“, wenn der Stand älter als eine Stunde ist (offline), sonst null. */
    fun age(w: Wx, now: Long = System.currentTimeMillis()): CharSequence? {
        if (w.time <= 0L || now - w.time < 60 * 60 * 1000L) return null
        return android.text.format.DateUtils.getRelativeTimeSpanString(w.time, now, android.text.format.DateUtils.HOUR_IN_MILLIS)
    }

    /** 4.9.0: praktischer Hinweis in der Himmelskarte („يتوقف المطر نحو 17:00“) – nur wenn er etwas nützt. */
    enum class HintKind { RainStops, RainAllDay, RainStarts, SnowStarts, StormStarts, Frost, Hot }

    data class Hint(val kind: HintKind, val hour: Int?)

    private fun wet(k: Kind) = k == Kind.Drizzle || k == Kind.Rain || k == Kind.Storm

    fun hint(w: Wx): Hint? {
        val next = w.today.drop(1).let { if (it.size >= w.hours.size) it else w.hours }
        if (next.isEmpty()) return null
        if (wet(w.kind)) {
            val dry = next.firstOrNull { !wet(Kind.of(it.code)) }
            return if (dry != null) Hint(HintKind.RainStops, dry.hour) else Hint(HintKind.RainAllDay, null)
        }
        next.firstOrNull { Kind.of(it.code) == Kind.Storm }?.let { return Hint(HintKind.StormStarts, it.hour) }
        if (w.kind != Kind.Snow) next.firstOrNull { Kind.of(it.code) == Kind.Snow }?.let { return Hint(HintKind.SnowStarts, it.hour) }
        next.firstOrNull { wet(Kind.of(it.code)) }?.let { return Hint(HintKind.RainStarts, it.hour) }
        next.firstOrNull { it.temp <= 0 }?.let { return Hint(HintKind.Frost, if (w.temp <= 0) null else it.hour) }
        if (w.temp <= 0) return Hint(HintKind.Frost, null)
        if (maxOf(w.max, next.maxOf { it.temp }) >= 30) return Hint(HintKind.Hot, null)
        return null
    }

    enum class AlertKind { Storm, Snow, Rain, Cold, Hot }

    data class Alert(val kind: AlertKind, val fromHour: Int?)

    /** Nur wenn es wichtig ist: Gewitter > Schnee > Regen (ab wann) > Frost > Hitze – sonst null. */
    fun alertFor(w: Wx): Alert? {
        val hours = w.today.ifEmpty { w.hours }
        fun first(k: (Kind) -> Boolean) = hours.firstOrNull { k(Kind.of(it.code)) }?.hour
        first { it == Kind.Storm }?.let { return Alert(AlertKind.Storm, it) }
        if (w.kind == Kind.Storm) return Alert(AlertKind.Storm, null)
        first { it == Kind.Snow }?.let { return Alert(AlertKind.Snow, it) }
        if (w.kind == Kind.Snow) return Alert(AlertKind.Snow, null)
        val wet = hours.filter { Kind.of(it.code) == Kind.Rain || Kind.of(it.code) == Kind.Drizzle }
        if (wet.size >= 2 || w.kind == Kind.Rain) return Alert(AlertKind.Rain, wet.firstOrNull()?.hour)
        val min = minOf(w.min, w.temp)
        if (min <= -3) return Alert(AlertKind.Cold, null)
        if (w.max >= 32) return Alert(AlertKind.Hot, null)
        return null
    }

    private const val ALERT = "nj_wxa" // "" = noch nicht angeboten, "on", "off"
    private const val ALERT_HOUR = "nj_wxa_hour"
    private const val ALERT_LAST = "nj_wxa_last"
    private const val ALERT_WORK = "nj_wx_alert"
    private const val ALERT_CHANNEL = "nj_weather"
    val ALERT_TIMES = listOf(390, 450, 510) // 6:30 · 7:30 · 8:30

    fun alertState(): String = runCatching { ALERT.getString("") }.getOrDefault("")

    fun alertMinutes(): Int = runCatching { ALERT_HOUR.getString("450").toInt() }.getOrDefault(450)

    fun setAlertMinutes(context: Context, m: Int) {
        ALERT_HOUR.updateString(m.toString())
        scheduleAlert(context, replace = true)
    }

    fun setAlert(context: Context, on: Boolean) {
        ALERT.updateString(if (on) "on" else "off")
        scheduleAlert(context, replace = true)
    }

    /** Täglich zur gewählten Morgenzeit (WorkManager, nur mit Netz). */
    fun scheduleAlert(context: Context, replace: Boolean = false) {
        val wm = androidx.work.WorkManager.getInstance(context)
        if (alertState() != "on" || state() != "on") {
            wm.cancelUniqueWork(ALERT_WORK)
            return
        }
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, alertMinutes() / 60); set(Calendar.MINUTE, alertMinutes() % 60); set(Calendar.SECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        wm.enqueueUniquePeriodicWork(
            ALERT_WORK,
            if (replace) androidx.work.ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else androidx.work.ExistingPeriodicWorkPolicy.KEEP,
            androidx.work.PeriodicWorkRequestBuilder<NjWxAlertWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(next.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
                .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).build())
                .build(),
        )
    }

    /** Vom Worker: frisches Wetter holen und – nur wenn wichtig, höchstens einmal am Tag – benachrichtigen. */
    suspend fun runAlert(context: Context) {
        if (alertState() != "on" || state() != "on") return
        val day = java.text.SimpleDateFormat("yyyyMMdd", Locale.US).format(java.util.Date())
        if (runCatching { ALERT_LAST.getString("") }.getOrDefault("") == day) return
        val w = load(context, force = true) ?: return
        val alert = alertFor(w) ?: return
        ALERT_LAST.updateString(day)
        notify(context, w, alert)
    }

    fun alertText(context: Context, w: Wx, a: Alert): String {
        val city = w.city.ifBlank { "" }
        val from = a.fromHour?.let { "%02d:00".format(it) }
        val line =
            when (a.kind) {
                AlertKind.Storm -> context.getString(R.string.nj_wxa_storm)
                AlertKind.Snow -> context.getString(R.string.nj_wxa_snow, minOf(w.min, w.temp))
                AlertKind.Rain ->
                    if (from != null) context.getString(R.string.nj_wxa_rain_from, from) else context.getString(R.string.nj_wxa_rain)
                AlertKind.Cold -> context.getString(R.string.nj_wxa_cold, minOf(w.min, w.temp))
                AlertKind.Hot -> context.getString(R.string.nj_wxa_hot, w.max)
            }
        return (if (city.isNotBlank()) "📍 $city · " else "") + line + "\n" + context.getString(R.string.nj_wx_minmax, w.max, w.min)
    }

    private fun notify(context: Context, w: Wx, a: Alert) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = context.getSystemService(android.app.NotificationManager::class.java) ?: return
        if (android.os.Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(android.app.NotificationChannel(ALERT_CHANNEL, context.getString(R.string.nj_wxa_channel), android.app.NotificationManager.IMPORTANCE_DEFAULT))
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val openPi = android.app.PendingIntent.getActivity(context, 7401, open, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        val offPi = android.app.PendingIntent.getBroadcast(
            context, 7402, android.content.Intent(context, NjWxAlertReceiver::class.java).setAction(NjWxAlertReceiver.ACTION_OFF),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val name = NjGreeting.name()
        val title = context.getString(R.string.nj_greet_morning) + if (name.isNotEmpty()) context.getString(R.string.nj_greet_name, name) else ""
        val text = alertText(context, w, a)
        val n = androidx.core.app.NotificationCompat.Builder(context, ALERT_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_seal)
            .setContentTitle("${emoji(w.code, w.day)}  $title")
            .setContentText(text.substringBefore("\n"))
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openPi)
            .addAction(0, context.getString(R.string.nj_wxa_open), openPi)
            .addAction(0, context.getString(R.string.nj_wxa_stop), offPi)
            .setAutoCancel(true)
            .build()
        nm.notify(7400, n)
    }
}

/** 4.8.0: Morgen-Hinweis zum Wetter (nur wenn wichtig). */
class NjWxAlertWorker(context: Context, params: androidx.work.WorkerParameters) : androidx.work.CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { NjWeather.runAlert(applicationContext) }
        runCatching { com.junkfood.seal.NjWidgetState.push(applicationContext) }
        return Result.success()
    }
}

/** Knopf „Hinweis ausschalten“ in der Benachrichtigung. */
class NjWxAlertReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: android.content.Intent) {
        if (intent.action == ACTION_OFF) {
            NjWeather.setAlert(context, false)
            context.getSystemService(android.app.NotificationManager::class.java)?.cancel(7400)
            com.junkfood.seal.util.ToastUtil.makeToast(context.getString(R.string.nj_wxa_stopped))
        }
    }

    companion object {
        const val ACTION_OFF = "com.junkfood.seal.NJ_WX_ALERT_OFF"
    }
}
