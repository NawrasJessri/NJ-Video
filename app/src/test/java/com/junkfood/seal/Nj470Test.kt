package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjWeather
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class Nj470Test {
    private val body =
        """{"current":{"time":"2026-12-12T14:15","temperature_2m":7.6,"weather_code":61,"is_day":1},
           "hourly":{"time":["2026-12-12T13:00","2026-12-12T14:00","2026-12-12T15:00","2026-12-12T16:00","2026-12-12T17:00","2026-12-12T18:00","2026-12-12T19:00","2026-12-12T20:00"],
             "temperature_2m":[7.0,7.5,8.1,7.4,6.2,5.0,4.4,4.0],"weather_code":[3,61,61,3,2,0,0,0],"is_day":[1,1,1,1,0,0,0,0]},
           "daily":{"temperature_2m_max":[9.6,8.0],"temperature_2m_min":[2.4,1.0]}}"""

    @Test
    fun parseOpenMeteo() {
        val w = NjWeather.parse(body, "Koblenz", 1L)
        assertEquals(8, w.temp)
        assertEquals(NjWeather.Kind.Rain, w.kind)
        assertEquals(10, w.max)
        assertEquals(2, w.min)
        assertEquals(listOf(15, 16, 17, 18, 19), w.hours.map { it.hour })
        assertEquals(8, w.hours.first().temp)
        assertEquals(false, w.hours[2].day)
        assertEquals(listOf(14, 15, 16, 17, 18, 19, 20), w.today.map { it.hour })
    }

    @Test
    fun kinds() {
        assertEquals(NjWeather.Kind.Clear, NjWeather.Kind.of(0))
        assertEquals(NjWeather.Kind.Partly, NjWeather.Kind.of(2))
        assertEquals(NjWeather.Kind.Fog, NjWeather.Kind.of(45))
        assertEquals(NjWeather.Kind.Snow, NjWeather.Kind.of(73))
        assertEquals(NjWeather.Kind.Storm, NjWeather.Kind.of(95))
    }

    @Test
    fun moods() {
        fun wx(code: Int, t: Int, day: Boolean = true) = NjWeather.Wx(t, code, day, t, t, "", 0L, emptyList())
        assertEquals(R.string.nj_mood_rain, NjWeather.mood(wx(61, 8), 14))
        assertEquals(R.string.nj_mood_rain_night, NjWeather.mood(wx(61, 8, false), 22))
        assertEquals(R.string.nj_mood_clear_morning, NjWeather.mood(wx(0, 12), 8))
        assertEquals(R.string.nj_mood_clear_night, NjWeather.mood(wx(0, 12, false), 23))
        assertEquals(R.string.nj_mood_cold, NjWeather.mood(wx(3, 0), 13))
        assertEquals(R.string.nj_mood_hot, NjWeather.mood(wx(0, 33), 14))
        assertEquals(R.string.nj_mood_evening, NjWeather.mood(null, 18))
    }
}
