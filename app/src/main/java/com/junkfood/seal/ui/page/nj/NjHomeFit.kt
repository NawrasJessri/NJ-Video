package com.junkfood.seal.ui.page.nj

/**
 * Startseite ohne Scrollen – drei Entwürfe, noch NICHT aktiv (Standard = bisheriges Aussehen, bis der Nutzer wählt):
 * a = stufenweise: alles bleibt sichtbar, solange Platz ist; sonst wird Stufe für Stufe verdichtet
 * b = ruhig: überall dieselbe kurze Himmelskarte (Stunden per Tipp auf das Wetter)
 * c = Daumenzone: wie a, aber Linkfeld und Tasten sitzen unten über der Leiste
 *
 * Stufen: 1 engere Abstände, Lied des Tages als schmale Zeile · 2 ohne Stundenkurve (steht im Wetterfenster) ·
 * 3 Wetterhinweis als Zeile statt Pille · 4 ohne Datum/Infozeile, kleineres Foto · 5 ohne Lied des Tages
 * Mit Link: 2 engere Download-Karte · 3 „تنزيل متقدّم“ in der Chip-Reihe · 5 ohne Hinweis zum mobilen Netz
 */
object NjHomeFit {
    const val MAX = 5

    /** Für Vorschau-Bilder („a“, „b“, „c“); null = bisherige Startseite. */
    var forced: String? = null

    fun mode(): String = forced ?: ""

    fun start(mode: String): Int = if (mode == "b") 3 else 0
}
