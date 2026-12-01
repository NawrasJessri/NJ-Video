# NJ Video – Hinweise für Claude

## Feste Regeln
- Signatur nie verändern; App-Icon nur auf ausdrücklichen Wunsch ändern (Foto bleibt immer enthalten, aktuell seit 2.7.2: runde Medaille mit Foto, „NJ“, Name und goldenem Download-Abzeichen oben rechts – Erzeugung: Medaille aus Nutzerfoto, siehe Commit 01dbd7b); bestehende Funktionen erhalten.
- Neue Version: `buildSrc/src/main/kotlin/Version.kt` **und** `versionCode` in `app/build.gradle.kts` erhöhen,
  `NJ-RELEASE-NOTES.md` aktualisieren. Ein Push auf `main` baut die APK und veröffentlicht das Release.
  Danach macht `nj-cleanup.yml` ältere Android-Releases zu Entwürfen (nur die neueste ist öffentlich sichtbar)
  und entfernt versionierte Windows-Setups – Download-Zahlen alter Versionen nur noch mit Token abrufbar.
- Texte immer in `values` (en), `values-de` und `values-ar` pflegen.
- Bei jeder neuen Version `nj_whats_new_body` (en/de/ar) mit den Neuerungen, Änderungen und Fehlerbehebungen
  dieser Version aktualisieren – der Dialog „Was ist neu“ erscheint nach dem Update einmal
  (in der Gerätesprache, mit Gruß des Entwicklers „نورس جسري“ / „Nawras Jessri“).
- Berichte an den Nutzer auf Arabisch.
- In **allen Designs** (Videos, Plakate, Beiträge) immer das Foto des Nutzers verwenden
  (`tools/promo-video/photo_hq.png` bzw. `app/src/main/res/drawable-nodpi/nj_profile.png`), Name „نورس جسري“ / „Nawras Jessri“,
  **keine Berufsbezeichnung**. Plakat: `node tools/promo-video/poster.js <datei>.png 4` (3840×4800).

## Nach jedem Release: Erklärvideo erstellen
Nach jeder neuen Version ein veröffentlichbares Erklärvideo (Arabisch, 9:16, max. 60 s) erzeugen und dem Nutzer schicken:
1. Screenshots aktualisieren: `./gradlew testGenericDebugUnitTest --tests "*NjScreenshotTest*" -PnoSplits`,
   dann `app/build/nj-shots/ar_home_light.png` und `ar_downloads_dark.png` nach `tools/promo-video/shots/` kopieren.
2. In `tools/promo-video/video.html` die Szene „جديد في الإصدار“ an die neuen Funktionen anpassen
   (Aufbau: Einleitung mit Foto, Name „نورس جسري“, darunter „Nawras Jessri“, dann „حلّك البسيط لتنزيل الفيديو“,
   Logo „NJ Video“, „فكرة وتطوير: نورس جسري“ – **keine Berufsbezeichnung** → Link kopieren aus YouTube/Facebook und einfügen →
   Teilen an NJ Video → Video/Audio + Qualität → Downloads → Neu in dieser Version → Abschluss).
3. `node tools/promo-video/render.js NJ-Video-<version>-Erklaervideo.mp4` (Versionsnummer wird automatisch eingesetzt).

## Windows-Version (`desktop/`, Tauri 2)
- Oberfläche: `desktop/src` (HTML/CSS/JS, Sprachen ar/de/en in `i18n.js`), Logik: `desktop/src-tauri/src/main.rs` (yt-dlp + FFmpeg).
- Neue Version: `version` in `desktop/src-tauri/tauri.conf.json`, `Cargo.toml` und `package.json` erhöhen,
  `whats_new_body` in `i18n.js` (ar/de/en) und `desktop/RELEASE-NOTES.md` anpassen.
- Push auf `main` mit Änderungen in `desktop/` baut `NJ-Video-Setup.exe` (Workflow `nj-windows.yml`) und aktualisiert
  das Release mit dem festen Tag `windows` (nicht „latest“, damit der Android-Link stabil bleibt).
- Direkter Link: https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Setup.exe
- Vorschau ohne Windows: `desktop/src/index.html` im Browser öffnen (Simulationsmodus in `bridge.js`).

## Website (GitHub Pages)
- Quellen in `tools/site/`: `layout.html` (Kopf/Fuß, Sprachwahl), `home.html`, `style.css`, `texts.json` (ar/de/en),
  `guides.json` (Anleitungen), `changelog.json` (Versionsverlauf), `stats.json` (Downloadzahl). Bilder in `docs/assets/` (WebP),
  Schrift Cairo lokal in `docs/assets/fonts/` (keine Google-Fonts, keine Anfragen an Drittserver – DSGVO).
- `python3 tools/site/sync_root.py` erzeugt statische Seiten je Sprache (ar = Hauptordner, `de/`, `en/`): Startseite,
  `changelog/`, `guides/`, `guides/<thema>/`, dazu `sitemap.xml`, `llms.txt`; `docs/index.html` ist nur Weiterleitung.
  Versionsnummern automatisch aus `Version.kt`/`tauri.conf.json`, Downloadzahl über `gh api` (sonst letzter Wert aus `stats.json`).
- **Bei jedem Release:** `python3 tools/site/make_changelog.py` (braucht Git-Historie, liest `nj_whats_new_body`/`whats_new_body`),
  Abschnitt „Neu“ (`n1`–`n6`, `nw_win` in `texts.json`) anpassen, dann `sync_root.py`.
- Sprache: ohne gespeicherte Wahl öffnet die Seite automatisch die Browsersprache (sonst Englisch), Bots werden nicht umgeleitet;
  danach Hinweis mit Umschalter. Erklärvideo: `docs/assets/video/nj-video.mp4` + `poster.webp` (erscheint automatisch).
- Adresse: https://nawrasjessri.github.io/NJ-Video/

## Entfernt (2.8.1 / Windows 1.3.1, auf Wunsch des Nutzers)
- Handy ↔ PC-Verbindung und Hörbibliothek wurden wieder entfernt – nicht erneut vorschlagen.
- Erhalten: Klingelton-Werkstatt (`NjRingtone.kt`).

## Musik für Videos
- Mitreißende Musik: `python3 tools/promo-video/music_upbeat.py musik.wav 60` (benötigt numpy + scipy),
  dann `render.js … --audio=musik.wav`. Die ruhige `music.py` nicht mehr verwenden.

## Seit 2.9.0 / Windows 1.4.0
- Android: Tresor `NjVault.kt` (filesDir/vault + index.json, Zugang über `NjLockScreen(forceBiometric = true)`), Aufräumen `NjClean.kt`
  (MediaStore-Papierkorb ab API 30), Status-Automatik + Widget `NjStatusAuto.kt` (WorkManager, 15 Min.), Bilder/Datensparen `NjImages.kt`,
  Untertitel-Übersetzung `NjSubs` (NjShared.kt). Untere Leiste: Start, Downloads, Status, Einstellungen.
- Windows: `desktop/src-tauri/src/extra.rs` (og:image-Bilder, Tresor mit SHA-256-Passwort – kein Vollverschlüsselung, Aufräumen mit Papierkorb `trash`);
  Tests `og_parsing`, `vault_and_clean` (laufen auch lokal als eigenes Crate).
- Phase 4 (Musik entfernen): einfache RNNoise-Modelle getestet → kaum Wirkung (~1 dB); echte Trennung bräuchte ein KI-Modell (Demucs). Noch offen.

