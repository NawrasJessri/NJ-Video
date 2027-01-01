# NJ Video – Hinweise für Claude

Nur Dauerregeln. Einzelheiten bei Bedarf lesen:
- `docs/HISTORY.md` – Technik je Version (vor Änderungen an einer Funktion nach dem Dateinamen suchen)
- `docs/DESIGN.md` – Oberfläche, Widgets, Videos, Website (vor jeder Gestaltung)
- `docs/SECURITY.md` – Tresor, Zählung, Standort, Datenschutz

Neue Details dort eintragen, nicht hier. Diese Datei bleibt unter 6 KB.

## Zusammenarbeit
- Mit dem Nutzer ausschließlich auf Arabisch schreiben.
- Neue Gestaltung: erst Entwürfe zeigen. Bestehende Funktionen erhalten.
- Nur Funktionen, die sofort für alle ohne Schlüssel, Konto oder Token laufen.
- Eigene neue Apps (`tools/ideen/neue-apps.md`) erst nach Einzelbesprechung beginnen.

## Signatur, Icon, Foto, Name
- Signatur nie verändern.
- App-Icon nur auf ausdrücklichen Wunsch ändern. Sein Foto bleibt immer enthalten; keine Flagge, keine Berufsbezeichnung.
- In allen Designs sein Foto verwenden (`tools/promo-video/photo_hq.png`, `nj_profile.webp`), nie falsch beschneiden.
- Name: „نورس جسري“, in allen anderen Sprachen immer „Nawras Jessri“. Elegant in eigener Zeile:
  „فكرة وتطوير · نورس جسري“ / „Idee & Entwicklung · Nawras Jessri“. Nie eine Berufsbezeichnung.

## Sprachen
- Neue Texte in sechs Sprachen: `values` (en), `-de`, `-ar`, `-fr`, `-es`, `-uk`; auch `nj_whats_new_body` und `nj_note_*` (gleiche Anzahl).
- Wortwahl: „بضغطة زر“ / „mit einem Klick“ / „with one click“, nicht „بلمسة“ / „Tipp“.
- Arabisch: kein „و“ direkt vor lateinischen Wörtern; bei schrumpfendem Text nie `softWrap = false`.

## Oberfläche
- Hauptseiten möglichst ohne Scrollen, keine Löcher in Rastern, kein Wortbruch, kein abgeschnittener Text.
- Der Nutzer prüft mit großer Anzeigegröße: immer auch 330 dp Breite und Schrift 1,3 ansehen.
- Himmelskarte nie höher machen; die feine Wetterzeile bleibt sichtbar. Video/Audio-Tasten nicht vergrößern.

## Release (Android)
**Takt (Wunsch des Nutzers, 01.01.2027): höchstens alle zwei Wochen ein stabiles Release.** Änderungen bis dahin auf einem Arbeitszweig sammeln, nicht auf `main`. Ausnahme nur: Absturz, Sicherheitsproblem oder eine Plattform lädt nicht mehr. Täglicher Link-Check: `nj-linkcheck.yml` (meldet als Issue `nj-linkcheck`).

1. Skill `verify` ausführen (`.claude/skills/verify`): Tests grün, Bilder angesehen.
2. `buildSrc/src/main/kotlin/Version.kt` **und** `versionCode` in `app/build.gradle.kts` erhöhen.
3. `NJ-RELEASE-NOTES.md` und `nj_whats_new_body` aktualisieren; neue Funktion → eigene Tour-Folie (`NjTourScenes.kt`).
4. Website mitziehen (`tools/site/index.src.html`, sechs Sprachen; QR nur prüfen), dann `python3 tools/site/sync_root.py`.
5. Push auf `main` testet, baut und veröffentlicht. Bei fehlgeschlagenen Tests erscheint kein Release.
   Danach macht `nj-cleanup.yml` ältere Releases zu Entwürfen.
6. Dem Nutzer den Link geben: https://github.com/NawrasJessri/NJ-Video/releases/latest/download/NJ-Video.apk

Windows: Version in `tauri.conf.json`, `Cargo.toml`, `package.json`; `whats_new_body` in `desktop/src/i18n.js`; `desktop/RELEASE-NOTES.md`.
Der Push baut das Release mit dem festen Tag `windows`.

## Endgültig abgelehnt – nicht erneut vorschlagen
- Handy↔PC-Verbindung, Hörbibliothek
- Lied erkennen/Shazam
- Status-Studio (Vorlagen für Anlässe), Text-Sticker
- Wochen-/Jahresstatistik
- Senden an TV (Chromecast/DLNA)
- Text aus Video (OCR)
- Spenden-/Unterstützen-Knopf, Google Play
- Glas-Widget mit Foto, 2×2-Farbkacheln
- Auf der Startseite: Downloads-Bereich, Abkürzungen, „كلمة من نورس“
- Weitere SEND-Ziele im Teilen-Menü (nur `NjShareSheetActivity`)
- Videos ohne ausdrücklichen Wunsch, auch nicht nach Releases

Verschoben: Musik entfernen (nur wenn er danach fragt), KI-Untertitel (erst Entwürfe, nur nach Zustimmung).
