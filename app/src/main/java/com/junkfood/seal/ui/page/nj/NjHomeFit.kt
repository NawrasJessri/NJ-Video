package com.junkfood.seal.ui.page.nj

/**
 * 4.22.0: Startseite ohne Scrollen (Entwurf „A“ vom Nutzer): alles bleibt sichtbar, solange Platz ist;
 * sonst verdichtet sich die Seite Stufe für Stufe, bis sie passt.
 *
 * Stufen: 1 engere Abstände, Lied des Tages als schmale Zeile · 2 ohne Stundenkurve (steht im Wetterfenster) ·
 * 3 Wetterhinweis als Zeile statt Pille · 4 ohne Datum/Infozeile, kleineres Foto · 5 ohne Lied des Tages
 * Mit Link: 2 engere Download-Karte · 3 „تنزيل متقدّم“ in der Chip-Reihe · 5 ohne Hinweis zum mobilen Netz
 */
object NjHomeFit {
    const val MAX = 5
}
