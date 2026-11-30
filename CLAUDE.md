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
- Quelle: `docs/index.html` (ar/de/en, Glas-Design) mit Bildern in `docs/assets/`.
- Pages veröffentlicht derzeit aus dem Hauptordner: nach jeder Änderung `python3 tools/site/sync_root.py` ausführen
  (erzeugt `index.html` im Hauptordner). Adresse: https://nawrasjessri.github.io/NJ-Video/

## Handy ↔ PC (seit Android 2.8.0 / Windows 1.3.0)
- Windows: `desktop/src-tauri/src/phone.rs` – HTTP-Server Port 47800 (Token im Header `X-NJ-Token` oder `?k=`),
  Endpunkte `/api/info`, `POST /api/upload?name=`, `/api/files`, `/api/file/<id>`, Browser-Seite `/`;
  UDP 47801: „NJVIDEO?<Code>“ → „NJVIDEO!{port,token,name,code}“. Token/Code bleiben in `phone.json` (Datenordner).
  Test `server_roundtrip` läuft im Windows-Workflow (und lokal als eigenes Crate).
- Android: `NjPcLink.kt` (Kopplung per `njvideo://pair?h=&p=&k=&c=&n=` oder Code, automatische Neusuche bei neuer IP),
  Hörbibliothek `NjAudio.kt` (MediaSessionService) + `NjLibraryPage.kt`, Klingelton `NjRingtone.kt`.

