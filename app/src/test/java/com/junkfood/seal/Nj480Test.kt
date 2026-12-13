package com.junkfood.seal

import com.junkfood.seal.ui.page.nj.NjWeather
import com.junkfood.seal.ui.page.nj.NjWeather.AlertKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = NjTestApp::class, sdk = [34])
class Nj480Test {
    private fun wx(code: Int, t: Int, mx: Int, mn: Int, today: List<Pair<Int, Int>>) =
        NjWeather.Wx(t, code, true, mx, mn, "Koblenz", System.currentTimeMillis(), emptyList(),
            today.map { (h, c) -> NjWeather.Hour(h, t, c, true) })

    @Test
    fun onlyWhenItMatters() {
        assertNull(NjWeather.alertFor(wx(1, 8, 10, 3, listOf(8 to 1, 9 to 2, 10 to 3))))
        assertEquals(NjWeather.Alert(AlertKind.Rain, 14), NjWeather.alertFor(wx(3, 8, 10, 3, listOf(8 to 3, 14 to 61, 15 to 63))))
        // ein einzelner Nieselschauer ist kein Hinweis wert
        assertNull(NjWeather.alertFor(wx(3, 8, 10, 3, listOf(8 to 3, 14 to 51, 15 to 3))))
        assertEquals(AlertKind.Storm, NjWeather.alertFor(wx(3, 8, 10, 3, listOf(14 to 61, 15 to 95)))!!.kind)
        assertEquals(AlertKind.Snow, NjWeather.alertFor(wx(71, -1, 1, -2, listOf(8 to 71)))!!.kind)
        assertEquals(AlertKind.Cold, NjWeather.alertFor(wx(0, -5, 2, -6, listOf(8 to 0)))!!.kind)
        assertEquals(AlertKind.Hot, NjWeather.alertFor(wx(0, 25, 34, 18, listOf(8 to 0)))!!.kind)
    }

    @Test
    fun ageOnlyWhenOld() {
        val now = 10_000_000_000L
        assertNull(NjWeather.age(wx(0, 1, 1, 1, emptyList()).copy(time = now - 30 * 60_000L), now))
        assert(NjWeather.age(wx(0, 1, 1, 1, emptyList()).copy(time = now - 3 * 3_600_000L), now) != null)
    }
}
