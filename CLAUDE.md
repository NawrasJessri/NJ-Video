# NJ Video – Hinweise für Claude

## Feste Regeln
- Signatur nie verändern; App-Icon nur auf ausdrücklichen Wunsch ändern (Foto bleibt immer enthalten, aktuell seit 3.4.2: goldenes Glas-Design mit Foto, Download-Knopf, „NJ“ und „Nawras Jessri“ – **keine Flagge** (wirkt wie Sprachlern-App), keine Berufsbezeichnung; Quelle `tools/promo-video/icon_source.png`, Erzeugung `icon_make.py` + `icon_apply.py`; frühere Medaille: Commit 01dbd7b); bestehende Funktionen erhalten.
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
  (`tools/promo-video/photo_hq.png` bzw. `app/src/main/res/drawable-nodpi/nj_profile.webp`), Name „نورس جسري“ / „Nawras Jessri“,
  **keine Berufsbezeichnung**. Weitere Fotos des Nutzers (dauerhaftes Referenzarchiv, frei für Designs zu bearbeiten):
  `tools/promo-video/photos/` (01 Medaille, 02 Plakat nur als Referenz – enthält Berufsbezeichnungen, nicht übernehmen,
  03–10 Alltagsfotos, 11/12 Aleppo-Zitadelle + Burg Cochem mit Namen, 12 = Facebook-Beitrag 4.21). Foto mit Kind wurde bewusst nicht gespeichert. Plakat: `node tools/promo-video/poster.js <datei>.png 4` (3840×4800).

## Erklärvideo (nur auf ausdrücklichen Wunsch)
**Regel des Nutzers (Dezember 2026): „لا تصنع فيديوهات اذا لم اطلب منك ذلك“ – keine Videos erzeugen, wenn er nicht danach fragt (auch nicht nach Releases).** Wenn gewünscht:
1. Screenshots aktualisieren: `./gradlew testGenericDebugUnitTest --tests "*NjScreenshotTest*" -PnoSplits`,
   dann `app/build/nj-shots/ar_home_light.png` und `ar_downloads_dark.png` nach `tools/promo-video/shots/` kopieren.
2. In `tools/promo-video/video.html` die Szene „جديد في الإصدار“ an die neuen Funktionen anpassen
   (Aufbau: Einleitung mit Foto-Medaille (enthält bereits „Nawras Jessri“), darunter **nur einmal** „نورس جسري“ –
   Name nicht wiederholen (Wunsch des Nutzers: 1× Arabisch + 1× Latein), dann „حلّك البسيط لتنزيل الفيديو“,
   Logo „NJ Video“ – **keine Berufsbezeichnung** → Link kopieren aus YouTube/Facebook und einfügen →
   Teilen an NJ Video → Video oder nur Audio (MP3) + Qualität → Widget: Laden mit einem Tipp → WhatsApp-Status speichern →
   Downloads → Neu in dieser Version → Abschluss). Kein „للعائلة“ / „für die Familie“ im Video (Wunsch des Nutzers).
3. `node tools/promo-video/render.js NJ-Video-<version>-Erklaervideo.mp4` (Versionsnummer wird automatisch eingesetzt; Ton entsteht automatisch, siehe „Bewegung und Ton“).

## Windows-Version (`desktop/`, Tauri 2)
- Oberfläche: `desktop/src` (HTML/CSS/JS, Sprachen ar/de/en in `i18n.js`), Logik: `desktop/src-tauri/src/main.rs` (yt-dlp + FFmpeg).
- Neue Version: `version` in `desktop/src-tauri/tauri.conf.json`, `Cargo.toml` und `package.json` erhöhen,
  `whats_new_body` in `i18n.js` (ar/de/en) und `desktop/RELEASE-NOTES.md` anpassen.
- Push auf `main` mit Änderungen in `desktop/` baut `NJ-Video-Setup.exe` (Workflow `nj-windows.yml`) und aktualisiert
  das Release mit dem festen Tag `windows` (nicht „latest“, damit der Android-Link stabil bleibt).
- Direkter Link: https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Setup.exe
- Vorschau ohne Windows: `desktop/src/index.html` im Browser öffnen (Simulationsmodus in `bridge.js`).

## Website (GitHub Pages)
- **Regel des Nutzers:** Bei jedem Update Website (Funktionen, Bilder, Texte ar/de/en) und QR-Codes mitziehen
  (QR `docs/assets/qr.png` + `nj_qr_site.png` zeigen fest auf https://nawrasjessri.github.io/NJ-Video/ – nur prüfen) und dem Nutzer am Ende
  den direkten Download-Link zum Kopieren geben: https://github.com/NawrasJessri/NJ-Video/releases/latest/download/NJ-Video.apk
- Quelle: `docs/index.html` (ar/de/en, Glas-Design) mit Bildern in `docs/assets/`.
- Pages veröffentlicht derzeit aus dem Hauptordner: nach jeder Änderung `python3 tools/site/sync_root.py` ausführen
  (erzeugt `index.html` im Hauptordner). Adresse: https://nawrasjessri.github.io/NJ-Video/

## Entfernt (2.8.1 / Windows 1.3.1, auf Wunsch des Nutzers)
- Handy ↔ PC-Verbindung und Hörbibliothek wurden wieder entfernt – nicht erneut vorschlagen.
- Erhalten: Klingelton-Werkstatt (`NjRingtone.kt`).
- 4.1.0 (nie veröffentlicht): „Lied erkennen“ mit AudD wieder entfernt – brauchte einen API-Schlüssel. **Regel des Nutzers: nur Funktionen, die sofort für alle ohne eigene Einrichtung (Schlüssel, Konto, Token) funktionieren.** Lied erkennen/Shazam nicht erneut vorschlagen.
- 3.0.2 / Windows 1.5.1: Status-Studio (Vorlagen für Anlässe) und Text-Sticker entfernt – Nutzer: Design, Bedienung, Ergebnis und Idee gefallen nicht. Nicht erneut vorschlagen.

## Widget-Video („Schnellster Weg“)
- `tools/promo-video/widget.html` (45 s, ar/de): Widget hinzufügen → Link kopieren → „الصق ونزّل“ tippen → lädt automatisch (Ring) → Benachrichtigung → Zusammenfassung → Abschluss.
  `node tools/promo-video/render.js NJ-Video-Widget-Schnellster-Weg.mp4 --html=widget.html [--lang=de]` (Motion + interaktiver Ton automatisch).

## Anleitungs-Videos WhatsApp-Status / Facebook-Stories (je 45 s, ar/de)
- `tools/promo-video/status.html`: Status in WhatsApp ansehen → einmalig Ordnerzugriff → ⬇ / „حفظ الكل“ → automatisch sichern → Zusammenfassung.
  Musik: `music_trailer.py m.wav 45 --cuts=4.5,11,19,28,35,38.9 --minor=12.4,22.6,25.1,29.4`.
- `tools/promo-video/fbstory.html`: „قصص فيسبوك“ öffnen → Anmelden (echter Screenshot `shots/ar|de_fb_intro.png` aus `NjFbLayoutTest`) →
  Story-Liste → „⬇ نزّل هذه القصة“. Musik: `--cuts=4.5,11,19,27,35,38.9 --minor=13.4,23.8,30.2`.
- Rendern: `node tools/promo-video/render.js <out>.mp4 --html=status.html|fbstory.html [--lang=de]` (seit 4.2.0 Motion + interaktiver Ton automatisch; die music_trailer-Werte oben nur noch für `--audio`).

## Bewegung und Ton für Videos (seit 4.2.0, Wunsch des Nutzers: modernste Motion + interaktiver Ton)
- `tools/promo-video/motion.js` (in video/widget/status/fbstory.html, `NJMotion.init()` vor dem Pausieren): Szenenwechsel mit Licht-Wischer + Zoom/Unschärfe,
  Wort-für-Wort-Typografie, Wellen beim Antippen, Glanz auf Glas, schwebende Lichtpunkte, Filmkorn/Vignette, 3D-Schweben des Handys.
  Liefert `window.SFX` (Ereignisse aus allen CSS-Animationen: tap, pop, whoosh, swipe, sheet, ding, focus, rise/success, transition).
- `render.js` **ohne `--audio`** erzeugt automatisch den interaktiven Ton mit `sound.py` (120 BPM, jede Szene beginnt auf dem Taktschlag,
  Riser + Wirbel vor jedem Wechsel, Impact darauf, Klang für jede Bewegung, Musik weicht den Klängen aus). Das ist jetzt der Standard –
  `--audio=…` (music_trailer.py) nur noch auf ausdrücklichen Wunsch. Szenenzeiten in Vielfachen von 0,5 s halten (Taktraster).
- Musik seit 4.2.0 standardmäßig `score.py` (Wunsch: „edlere Musik“): echte Instrumente (Klavier, Streicher, Pizzicato, Harfe, Celesta, Pauken)
  über FluidSynth + FluidR3_GM, Bedien-Klänge spielen Töne aus dem aktuellen Akkord (Antippen = Celesta, Pop = Marimba, Hinweis = Glockenspiel,
  Erfolg = Harfe). Vorher in jedem neuen Container: `apt-get install -y fluidsynth fluid-soundfont-gm` und `pip install mido pedalboard`
  (sonst fällt render.js automatisch auf die Synthese zurück). `--music=synth` erzwingt die alte Synthese.

## Musik für Videos (älter)
- Standard seit 3.3.4: spannende Trailer-Musik passend zu den Szenenwechseln:
  `python3 tools/promo-video/music_trailer.py musik.wav 60 --cuts=4.5,20.5,27.5,34.5,41,46,52.5 --minor=8.54,12.73,16.93`
  (Whoosh vor, Impact/Braam auf jedem Wechsel; bei geänderten Szenenzeiten die Werte anpassen), dann `render.js … --audio=musik.wav`.
  `music_upbeat.py` als Alternative; die ruhige `music.py` nicht mehr verwenden.

## Seit 2.9.0 / Windows 1.4.0
- Android: Tresor `NjVault.kt` (filesDir/vault + index.json, Zugang über `NjLockScreen(forceBiometric = true)`), Aufräumen `NjClean.kt`
  (MediaStore-Papierkorb ab API 30), Status-Automatik + Widget `NjStatusAuto.kt` (WorkManager, 15 Min.), Bilder/Datensparen `NjImages.kt`,
  Untertitel-Übersetzung `NjSubs` (NjShared.kt). Untere Leiste: Start, Downloads, Status, Einstellungen.
- Windows: `desktop/src-tauri/src/extra.rs` (og:image-Bilder, Tresor mit SHA-256-Passwort – kein Vollverschlüsselung, Aufräumen mit Papierkorb `trash`);
  Tests `og_parsing`, `vault_and_clean` (laufen auch lokal als eigenes Crate).
- Phase 4 (Musik entfernen): einfache RNNoise-Modelle getestet → kaum Wirkung (~1 dB); echte Trennung bräuchte ein KI-Modell (Demucs). Auf Wunsch des Nutzers verschoben – erst wieder anbieten, wenn er danach fragt.


## Seit 3.0.0 (Status-Update)
- `NjStudio.kt`: `NjArt` (Sticker-Bildhilfen), `NjStickerMaker` (animierte WebP-Sticker aus Einzelbildern),
  Sheets: Für Status teilen, Foto aus Video, Tempo, Live-Hintergrund (`NjVideoWallpaper`, Datei filesDir/nj_wallpaper.mp4).
  Hinweis: FFmpeg auf Android hat kein drawtext/libass.
- `NjSmartLink` (NjHomePage.kt): Link-Erkennung mit „Smart laden“.
- Windows 1.5.1: Werkzeuge `split`/`speed`, Bild-für-Bild-Tasten, smarter Link. Kein Live-Hintergrund auf Windows.
- Teilen für Status: FFmpeg-Segment braucht `-segment_time_delta 0.05` und Teile 0,2 s unter der Grenze.

## Seit 3.1.0
- Startseite: mit Link eine Download-Karte (Video/Audio-Umschalter, Vorschlag, „Jetzt herunterladen“, „Ändern“ → Qualitätsblatt); ohne Link Video/Audio-Tasten.
- `NjErrors.kt` (`NjError.of(throwable)` → Ursache/Lösung, ggf. yt-dlp aktualisieren) – Anzeige in `NjDownloadsPage`.
- `NjVaultBackup.kt`: verschlüsselte Tresor-Sicherung `*.njvault` (AES-256-CTR, PBKDF2, HMAC-Prüfwert).
- `NjStats.kt`: anonyme Zählung **nur nach Zustimmung** (Abacus-Zähler, Namespace `njvideo-nawras`, keine Kennung);
  Auswertung `docs/stats.html` → https://nawrasjessri.github.io/NJ-Video/stats.html (sync_root kopiert sie). „NJ Video teilen“ + QR (`nj_qr_site.png`, `docs/assets/qr.png`).
- README = NJ Video (Seal-README als `SEAL-README.md`), fastlane-Texte nur ar-SA/de-DE/en-US (Changelog je versionCode).
  Anleitung für Uptodown/APKPure/IzzyOnDroid/F-Droid: `tools/stores/anleitung-stores.md`.

## Seit 3.2.0
- `NjDub.kt`: „In deiner Sprache hören“ im Player (Untertitel per yt-dlp/Datei → Android-TTS synchron, Originalton 22 %).
- Teilen-Ziele `NjShareVideo/Audio/StatusActivity` (Unterklassen von `NjPasteActivity` in `NjWidget.kt`); „Für Status“ merkt den Link
  (`NjQuick.markForStatus`) → nach Download automatisch `NjStatusSplit` (NjStudio.kt) + Benachrichtigung.
- `NjBubble.kt` (schwebende Blase, SYSTEM_ALERT_WINDOW, FGS specialUse), `res/xml/nj_shortcuts.xml` (targetPackage fest = Release-ID),
  Fertig-Benachrichtigung mit Knöpfen über `NjNotifyActionActivity`, „Schon geladen“ (`NjQuick.alreadyDownloaded`), `NjBatteryGuard`.
- Kachel `NjTileService` und Widgets gab es schon vorher – nicht erneut als neu vorschlagen.
- Android erlaubt kein Erkennen des Kopierens im Hintergrund (ab Android 10) – deshalb Blase/Kachel/Teilen.

## Seit Windows 1.6.0
- Fehler erklären (`errInfo`), „Schon geladen“ (`findDuplicate`), „In deiner Sprache hören“ (Rust `nj_subs` + `extra::find_sidecar_subs`,
  Web Speech API), Akku-Schutz (`navigator.getBattery`), Teilen + QR (`assets/qr.png`), anonyme Zählung mit Schlüsseln `w-*` (stats.html).
- Erklärvideo: `render.js … --lang=de` erzeugt die deutsche Fassung (Texte in `DE` in video.html, bei neuer Version Szene 6 ergänzen);
  Titelbilder: `node tools/promo-video/cover.js <datei>.png wide|tall ar|de`.

## Seit 3.3.0
- Widgets seit 3.3.1 „Liquid Glass“ (vom Nutzer aus 3 Entwürfen gewählt – Entwürfe immer vorher zeigen):
  2×2 `nj_widget.xml` (Umschalter Video|Audio, „Einfügen & laden“, Ring + Anzeigen/Abbrechen) und 1×1 `nj_wg_single.xml`
  (`NjVideo/Audio/StatusPasteWidgetProvider`), alles in `NjWidgetState` (NjWidget.kt), Texte in App-/Gerätesprache.
  Glas-Widget mit Foto (3.3.0) und 2×2-Farbkacheln gefielen nicht – nicht erneut vorschlagen. Vorschau: Test `NjWidgetShotTest`.
- Facebook-Stories (`NjFbStories.kt`): WebView-Browser, Erkennung per JS + `shouldInterceptRequest` (fbcdn, efg-Tag → DASH Bild/Ton, mit FFmpeg zusammengefügt);
  Zugang: Seite Status, Story-Link auf der Startseite (`NjSmartLink.FbStory`). yt-dlp kann keine Stories.
  3.3.2: Anmeldung über `NjFbLogin` (Chrome-UA ohne `wv`, Login-Seite wenn kein `c_user`-Cookie, fb://-/intent://-Links abgefangen).
  Facebook ist in der Sandbox nicht erreichbar – Änderungen nur auf dem Gerät des Nutzers prüfbar.
  3.3.3: WebView klassisch im LinearLayout (nicht Compose-AndroidView – grauer Bildschirm), X-Requested-With aus (androidx.webkit), Schalter Computer-Version.
  3.3.4: Startbildschirm `FbIntro` (3 Schritte + Anmelde-Knopf, nur ohne Anmeldung), danach automatisch Story-Liste (`NjFbLogin.storiesUrl`), Knopf „📚 القصص“.

## Seit 3.4.0 / Windows 1.7.0
- `NjAuto.kt`: `NjAutoUpdate` (yt-dlp täglich im WLAN + Selbstheilung nach Fehler in `DownloaderV2`), `NjLater` (Warteliste WLAN/ab 23 Uhr, WorkManager), `NjHabits` (Video/Audio pro Webseite).
- `NjExtras.kt`: `NjGreeting`/`NjGreetingBar` (Startseite), `NjOccasion` (Ramadan/Eid/Neujahr, abschaltbar), `NjBadge` (3× teilen), `NjNotif` (Glas-Benachrichtigung `nj_notif_progress.xml`).
- Instagram-Storys im selben Browser: `NjFbStoriesActivity.open(context, instagram = true)`, Cookie `sessionid`. Nur auf dem Gerät prüfbar.
- `GlassPrimaryButton(stacked = true)`: Symbol über Text, Schrift passt sich an (gegen zerfallene Buchstaben bei großer Schrift).
- Windows: Browser-Erweiterung `desktop/browser-extension/` (MV3, ar/de/en) → `njvideo://download?type=video|audio&url=…`;
  `main.rs` trägt das Protokoll unter HKCU ein, Link über Startargumente/Single-Instance → Ereignis `nj-quick`. CI packt `NJ-Video-Browser-Extension.zip` ins Release `windows`.

- 3.4.1: Status-Seite mit vier Mappen (`NjStatusTabs.kt`, Entwurf „ج“ vom Nutzer gewählt): WhatsApp (inkl. Business, keine eigene Mappe – Wunsch des Nutzers) · Facebook · Instagram · Gespeichert.
  Gleitender Glas-Anzeiger in Plattformfarbe, Zeichen als Vektoren. Nutzer wünscht „8K-Qualität“: in der App nur Vektoren/Compose (auflösungsunabhängig), keine großen Bitmaps.

- 3.4.2: Widget-Fix – `NjPasteActivity` schließt erst, wenn `App.isServiceRunning` (Android 12+ verbietet FGS-Start aus dem Hintergrund); `DownloadService.startForeground` in runCatching; `NjLaterWorker` wartet bis Downloads fertig.

## Seit 3.5.0 / Windows 1.8.0 (17 Ideen, Phase 1)
- Entwürfe der 17 Ideen: Nutzer hat die Wahl an Claude delegiert → 1أ(+ج Karaoke), 2أ, 3أ(+ج für Listen), 4أ, 5أ, untere Leiste mit 5. Taste „قوائمي“.
- `NjSmartDl.kt` (Hook in `DownloadUtil` + `DownloaderV2.onFailure`): sauberes MP3, Nummerierung, Fortsetzen nach Netzabbruch, Ausweichformat.
- `NjSearch.kt` (Suche im Startfeld), `NjPageVideos.kt`, `NjDownloads.enqueueWhatsApp/enqueueListen`.
- Windows: `register_hotkeys` in main.rs (Strg+Umschalt+D/M).

## Seit 3.6.0 (Phase 2 + 3)
- `NjMusic.kt`: `NjLibrary` (Audios aus der DB), `NjPlaylists` (filesDir/nj_playlists.json), `NjEq`, `NjMusicService` (media3 `MediaLibraryService`, Android Auto über `automotive_app_desc.xml`), Client `NjMusic`, Player-Widget `NjPlayerWidget(Provider)` (`nj_wg_player.xml`; in RemoteViews kein einfaches `View`).
- `NjLyrics.kt` (LRCLIB + `.lrc`, Cache filesDir/lyrics), `NjMusicPlayer.kt` (Player 1أ, Karaoke, Fahrmodus, Mini-Player, Debug `NjMusicDebug` für Tests), `NjLibraryPage.kt` (Tab „قوائمي“ = `nj_tab_mylists`, Route `NJ_LIBRARY`).
- `NjMatch.kt` (Spotify-Embed `__NEXT_DATA__`, Deezer-API, JSON-LD/og; Treffer-Bewertung; Künstler per `NjSmartDl.matchArtist`), `NjIgHighlights.kt` (Instagram-Web-API mit Cookies aus dem Story-Browser).
- 3.6.1: `NjSnapshotWake` (DownloaderV2.kt) – ohne Compose-UI meldet niemand Snapshot-Änderungen → Download blieb beim Widget-Kaltstart nach „Infos lesen“ stehen. Nicht entfernen.
- 3.6.2: Kein `(?U)` in Regex – Android/ICU stürzt ab (Robolectric merkt es nicht); stattdessen `(?<![\p{L}\p{N}])`.
- 3.6.3: Abgleich – `PREVIEW_UA`-Zweitversuch, `splitTitle`, Apple `?i=` (`trackId`), Zweitsuche < 70 %, `SQUARE_COVER` (nur für `NjSmartDl.matched`), `MatchManual` (Eingabe von Hand).
- Vorschau: `NjMusicShotTest`; Tests `NjMatchTest`, `NjIgTest`. Netzfunktionen (LRCLIB, Spotify, Instagram, Android Auto) nur auf dem Gerät prüfbar.

## Seit 3.7.0
- `NjMusicPlus.kt`: `NjSleep`, `NjFade`, `NjPlays` (filesDir/nj_plays.json), `NjFavSongs` (Liste `fav` – Name `NjFavorites` ist schon für Video-Favoriten vergeben!), `NjSmart` (3 Listen, IDs `__smart_*__`, in Android Auto unter `nj_smart:`).
  Lautstärke/Timer/Statistik laufen im Ticker von `NjMusicService` (200 ms).
- `NjClipPicker.kt`: Abschnitt wählen im Qualitätsblatt (Video + Audio, nur bei einem Link).

## Seit 4.0.0 / Windows 1.9.0
- `targetSdk`/`compileSdk` 36 (`android.suppressUnsupportedCompileSdk=36` in gradle.properties, AGP 8.7.2); MainActivity: `supportsPictureInPicture`, `configChanges` inkl. screenSize.
- `NjReport.kt` („Problem melden“, auch im Absturzbildschirm), `NjOnboarding.kt` (3 Seiten, nur Erstinstallation), `NjSealSkin` (Glass.kt) für alle Seal-Seiten (`glassComposable` in AppEntry), Einstellungssuche `njSettingsIndex`.
- `NjVideoPlus.kt` (Vollbild, Bild-im-Bild, Gesten, `NjSubStyle`), `NjLessons.kt` (Filter „Lernen“, Kurse, `nj_done_*`), `NjRecap.kt` (Jahresrückblick, nur lokal), Sicherung v2 mit Musiklisten/Statistik.
- Datenschutz: `docs/privacy.html` (sync_root kopiert sie), Tester-Liste `tools/stores/testers-ar.md`. Screenshot-Test `NjPolishShotTest` (Seal-Seiten selbst brauchen MMKV → im Test nachgebaut).
- Windows 1.9: `nj_match`/`nj_lyrics` (extra.rs, Test `song_parsing`), Liedtext-Karte im Player, Musik-Links auf der Smart-Karte.

## Seit 4.1.0
- „Mit ausgeschaltetem Bildschirm hören“ (NjPlayerPage, `listenOnly`): Video → `NjMusic.play(NjTrack(path), startMs)` → `NjMusicPlayerPage`. Einzige gewählte Idee aus der Liste vom Dezember 2026 (Kanal folgen, Kapitel, Lesezeichen usw. nicht gewählt).

- 4.1.2: Playlist-Links (Anghami u. a.) – `NjMatch.isListPage`/`listFrom`/`songsIn` lesen die Lieder der Liste; nie nach dem Listennamen suchen (leere Liste + Meldung). Anghami ist in der Sandbox nicht erreichbar.
- 4.1.1: Datei nach Download wiederfinden, wenn der Titel bereinigt wurde (`FileUtil.snapshot`/`newFilesPostDownload`, DownloadUtil `njBefore`) – sonst fehlt der Abspielen-Knopf.

## Neue App-Ideen
- Ausgewählte Ideen für eigene, neue Apps: `tools/ideen/neue-apps.md` – erst nach Einzelbesprechung beginnen.

## Seit 4.2.0
- `NjStream.kt` (Anhören vor dem Laden `njstream:`, `NjRadio`, `NjAutoList`), `NjSound.kt`/`NjSoundUi.kt` (Lautheit, DynamicsProcessing, Raumklang, Klangblatt + Radioblatt), `NjEase.kt` (Shimmer, `NjLiveProgress`).
- `NjExtras42.kt` (MP3 aus Video, Cover HD, `NjVideoBoost`, `NjStorage`, `NjSplash`, `NjWatched`), `NjPersonal.kt` (Lied des Tages, Wochenrückblick, Willkommen zurück, `NjPrayer` Gebetszeit leiser – Standard aus).
- `NjYtdlpGuard` (NjAuto.kt), `NjBackgroundHelp` (NjQuick.kt), `NjErrorLog` (NjReport.kt), Unterordner `NjSmartDl.subfolder`. Kein echtes Überblenden mit zwei Playern (nur Aus-/Einblenden). Tests `Nj420Test`.

## Seit 4.3.0
- Startseite nach Entwurf „أ“ (`NjHome43.kt`): Begrüßung → Link einfügen → Downloads (Fortschritt + letzte 3) → „أدواتك الذكية“ (Name vom Nutzer gewählt; Raster 3×2 `njSmartTiles` – neue Funktionen hier als Kachel) → „لك“ (`NjPersonalCards`, nur sichtbare Karten).
  „Weitere Optionen“ ersetzt durch kleinen Link „تنزيل متقدّم“. Lied des Tages nur echte Lieder (`NjDaySong.isSong/clean`), Wochenrückblick ohne Nullwerte.
- Einstellungen nach Entwurf „أ“ (`NjSettings43.kt`): Profilkarte, Suche, 8 Bereiche (`nj_cat_*`) mit Zustandszeile, jeder Bereich eigene Seite (`cat`, Zurück-Taste). Vorschau: `NjHome43ShotTest`.
- Musik für das große Erklärvideo (ohne Sprecher, Text + Musik, 16:9 und 9:16): Nutzer wählte Stil 6 = elektronisch (`--music=synth`). Musikstile in `score.py --style=cinematic|pop|arabic|lofi|epic`.
- Großes Erklärvideo (alle Funktionen, ~146 s): `tools/promo-video/full.html` mit Bildern in `shots/full/`;
  `node tools/promo-video/render.js <out>.mp4 --html=full.html --music=synth [--w=1280 --h=720]` (9:16 bzw. 16:9).
  Fassungen `--lang=de` (Bilder `shots/full_de/`) und `--lang=uk` (Ukrainisch, Bilder `shots/full_en/` – die App hat keine ukrainische Oberfläche, zeigt dort Englisch; Schrift Inter, da Cairo kein Kyrillisch hat).
  Fassung `--lang=en` ebenfalls (Bilder `shots/full_en/`). Texte in `TR` in full.html.
- **Name in nicht-arabischen Fassungen (de/en/uk – Videos, Website, Designs) immer „Nawras Jessri“, nie Arabisch** (Wunsch des Nutzers). In video/widget/status/fbstory.html über `DE`-Wörterbuch, Website: `name2` in de/en leer.
  Deutsche/englische Screenshots: Tests mit `+en`-Varianten bzw. `NJ_SHOT_LANG=de|en ./gradlew … --tests "*NjMusicShotTest*" …` (Helfer `NjShotLang`, Präfix `de_`/`en_`).
- **Name des Nutzers immer stilvoll und professionell nennen** (Wunsch, Dezember 2026): in jeder Vorstellung, jedem Dank, Abspann, „Über“, Website, Designs – „فكرة وتطوير · نورس جسري“ bzw. „Idea & development · Nawras Jessri“ / „Idee & Entwicklung · Nawras Jessri“, elegant gesetzt (eigene Zeile, ruhige Typografie, kein Beiwerk), nie vergessen.
- **Kommunikation mit dem Nutzer ausschließlich auf Arabisch** (ausdrücklicher Wunsch, Dezember 2026).
- Website seit 4.3.0 im dunklen Aurora-Design „أ“ mit Videokarte aus „ج“ (vom Nutzer gewählt): Hero mit 3 Handys (`assets/s_*.jpg`), Videokarte
  (`assets/NJ-Video-Guide-16x9.mp4` + `-9x16.mp4`, Poster `guide-poster.jpg` – Ausnahme von „mp4 nicht committen“, komprimiert crf 30), Bento-Karten, „Alle Funktionen“ zum Aufklappen.
  Neue Funktionen als Karte im `#feat`-Raster (neueste zuerst, Badge `new`). Bei neuem Erklärvideo die Web-Fassungen neu komprimieren.
- Website seit Dezember 2026 (v2) nach Entwurf „أ“: schwarz mit Goldschein + feinem Raster, großes Medaillenfoto in der Mitte (`assets/medal.webp` aus `photo_hq.png`, damit die Burg gut sichtbar ist),
  darunter „فكرة وتطوير“ + Name, Überschrift „نزّل أي فيديو بضغطة زر واحدة“ („بلمسة“ gefällt dem Nutzer nicht – en „with one click“, de „mit einem Klick“). Handybilder je Sprache `s_*-de/-en.jpg`. `sync_root.py` schreibt auch `srcset` um.
- Erklärvideo-Intro (full.html, vom Nutzer gewählt: Variante 4): zuerst „الشرح الكامل للتطبيق“ → „NJ Video“ → Foto mit goldenem Lichtring + Funken → „فكرة وتطوير“ + Name (öffnet sich aus der Mitte mit Lichtblitz). Nicht mit dem Namen beginnen.
- Videos werden seit Dezember 2026 in 1080p gerendert (`render.js` Standard `--scale=1.5`, crf 17); Bilder in `shots/full*/` in 1080 px Breite.

## Seit 4.3.2
- `NjRescue.kt`: Instagram/Threads-Rettung, wenn yt-dlp scheitert (in `DownloaderV2.njRescue`); Instagram-Anmeldung des Story-Browsers geht automatisch an yt-dlp (`addCookies`). Netzwerk nur auf dem Gerät prüfbar (Freigabe von threads.com/instagram.com in der Umgebung wurde abgelehnt). Test `NjRescueTest`.
- 4.3.3: `NjWebGrab` – unsichtbarer WebView als zweite Rettung (Video aus `<video>`/og:video/CDN-Anfragen).
- Großes Erklärvideo `full.html` beginnt nach dem Intro mit „ابدأ هنا“: Installation (QR → Laden → Erlauben → Öffnen) und erster Start (`shots/full*/onboard.jpg`).

- 4.3.4: In-App-Update – Installation auf dem Hauptthread (nicht über ActivityResult-Launcher aus IO), Größe -1 erlaubt, Ersatz `UpdateUtil.openInBrowser` (fester APK-Link). Alte Versionen (≤ 4.3.3) müssen einmal per Link aktualisiert werden.

## Seit 4.4.0
- Verlauf nach Entwurf „أ“ (`NjHistoryGrid.kt`): Raster 2 Spalten/Liste (`NjHistoryPrefs`), `NjSort` (neueste, älteste, größte, Name, meist gespielt), Mehrfachauswahl (lange drücken → teilen `njShareMany`/löschen), `GlassCard(onLongClick)`, Vorschau aus der Datei `NjLocalThumb`. Vorschau-Test `NjHistoryShotTest`.
- Telegram in `NjRescue` (`tgPost`, Einbettungsseite `?embed=1`, Audio per `sniffAudio`); private/zu große Beiträge → `NjError.Telegram` über `NjRescue.explain`. t.me ist in der Sandbox nicht erreichbar.

## Seit 4.5.0 (NJ Signature Edition)
- Vorschläge aus ChatGPT (Master-Prompt des Nutzers, Prompt-Datei `tools/ideen/chatgpt-prompt-identitaet.md`): Nutzer wählte hell = „ج“ (Glas verbessert), dunkel = „أ“ Signature Dark (`#0B1526`/`#13284A`, Champagner `#F2C66D`), neue Leiste الرئيسية · ملفاتي · الأدوات · موسيقاي · الإعدادات.
- Tab „الأدوات“ `NjToolsPage.kt` (Route `NJ_TOOLS`, `NjTileGrid`), Status nur noch als Seite mit Zurück-Taste (`NjStatusPage(onBack)`), Startseite: `NjHomeShortcuts` (4) + „كل الأدوات“, Begrüßung unten.
- `GlassPrimaryButton`: auf Gold marineblauer Text (WCAG), im Dunkeln Champagner-Gold/helleres Blau. Vorschau `NjHome43ShotTest` (home45/tools45).
- Offen aus dem ChatGPT-Plan (nicht umgesetzt, erst nach Rückfrage): Easy Mode, A–B-Wiederholung, Reduzierte Bewegung, anpassbare Abkürzungen.
- Website + Windows 1.10.0 ebenfalls Signature: Website dunkel Nachtblau/Champagner (Standard), hell Glas „ج“ – folgt `prefers-color-scheme`, Knopf 🌙/☀️ in der Kopfzeile (`data-theme`, localStorage `nj_site_theme`); Farben nur über Variablen in `:root`. Windows: `:root.dark`-Token in `style.css`, Gold mit marineblauer Schrift (`--onGold`), kein Violett.

- 4.5.1: Update-Suche – API-Fehler (Limit 60/h pro IP) wurden als „aktuell“ gemeldet; jetzt Ersatzweg `UpdateUtil.latestFromWeb()` (Weiterleitung `releases/latest` → Tag) und bei Fehlschlag `njShowUpdateResult` → Hinweis + APK im Browser. Test `Nj451Test`.
- 4.5.2: `barPadding` in AppEntry = gemessene Höhe der Leiste (+ Mini-Player) + 20 dp – nie wieder fester Wert (letzte Zeilen lagen unter der Leiste bei 3-Tasten-Navigation/großer Schrift).
- Windows-CI: Runner ohne `unzip` (Server 2025) → `7z x`.

## Seit 4.6.0
- Startseite oben `NjSkyCard` (NjSky.kt, Entwurf „أ“ vom Nutzer): Himmel nach Tageszeit, Chips (kopierter Link ersetzt alte Hinweis-Karte, laufend, fehlgeschlagen → alle erneut, Name, Woche), Antippen → `NjWeekDialog`. Begrüßung nicht wieder nach unten verschieben.
- `NjShortcutPrefs`/`NjShortcutPicker` (4 aus 10), `NjAutoText` für Kachelnamen, `NjTitle.clean` für Titel mit Zählern. Test `Nj460Test`.

## Seit 4.7.0
- Wetter in der Himmelskarte (`NjWeather.kt`, Entwurf „أ“): Open-Meteo ohne Schlüssel, `ACCESS_COARSE_LOCATION` nur nach Chip „📍 أظهر الطقس“, Zustand `nj_wx` (""/on/off), Cache `nj_wx_cache` 30 Min.,
  `NjWeather.mood` = feine Zeile nach Zeit + Wetter, `NjWxArt` zeichnet das Wetter nur im eigenen Feld (nie über dem Text), Vorschau über `NjWeather.forced`. Datenschutzseite nennt Open-Meteo.
- 4.7.2: Bei arabischem Text **nie `softWrap = false`** für schrumpfende Texte – schnitt auf Geräten den Wortanfang ab („ساء الخير“). `NjAutoText` nutzt Umbruch + `lineCount` (Test `NjAutoTextShotTest`).

## Seit 4.3.1
- Story-Browser (`NjFbStories.kt`): `FIT_JS` ordnet die Story-Liste `/stories/` in zwei Spalten in Bildschirmbreite (Computer-Version schnitt Reihen ab), `CUT_JS` → einmalig automatisch zur Handy-Version,
  „Alle Storys dieser Person laden“ (`grabAll`, `NEXT_JS`, max. 30, Abbruch bei anderer Person `njStoryOwner`), Zähler „✓ N gespeichert“ → Downloads. Nur auf dem Gerät prüfbar.
- Mehrere kopierte Links im Hinweis (`nj_clipboard_found_many`), `NjAutoUpdate.afterAppUpdate` (yt-dlp nach App-Update). Wortwahl: „بضغطة زر“ / „with one click“ / „mit einem Klick“ (nicht „بلمسة“/„Tipp“). Test `Nj431Test`.
- Videos: in DE-Fassungen `.name` nur bei arabischem Text auf rtl setzen (sonst „Jessri Nawras“); `motion.js` setzt `dir` je nach Schrift. Intro von video.html: Erklärung → NJ Video → Foto → „فكرة وتطوير“ → Name.


## Seit 4.8.0 / Windows 1.11.0
- Wetter-Hinweis am Morgen (`NjWeather.alertFor/scheduleAlert`, `NjWxAlertWorker`, `NjWxAlertReceiver`, Prefs `nj_wxa*`, Kanal `nj_weather`): höchstens einmal täglich, nur bei Gewitter/Schnee/Regen/Kälte ≤ -3°/Hitze ≥ 32°. Wetter im 2×2-Widget (`NjWeather.widgetLine`), Alter offline (`NjWeather.age`). Test `Nj480Test`.
- **Textprüfung vor jedem Release (Regel):** `./gradlew testGenericDebugUnitTest --tests "*NjTextAuditTest*" -PnoSplits` → `app/build/nj-shots/text-audit-ar.txt`/`-de.txt` (abgeschnittene Texte bei Schrift 1,0/1,3/1,6; `didOverflowWidth` ist unter Robolectric unbrauchbar). Einzelne [H]-Zeilen aus dem Verkleinern von `NjAutoText` sind harmlos – Bilder `audit_*` prüfen.
- Untere Leiste: Beschriftung wächst höchstens auf 115 % Schrift und verkleinert sich (`NjAutoText`) – nie wieder Ellipsis.
- Start: WorkManager-Planung in `App.onCreate` im IO-Thread. Profilbild `nj_profile.webp`.
- Windows: Himmelskarte `desktop/src/sky.js` (Stadt einmal eintippen → Open-Meteo-Geocoding, Koordinaten auf 0,1° gerundet, Cache `nj_wx_cache` 30 Min., offline mit Alter). Vorschau im Browser mit gesetztem `localStorage` (Open-Meteo ist in der Sandbox gesperrt).

## Seit 4.9.0 / Windows 1.12.0
- Himmelskarte „أ+ج“ (`NjSky.kt`): große Temperatur, Hinweis-Pille `NjWeather.hint` (Regen hört auf/beginnt, Frost, Hitze …), Stundenkurve `NjHourCurve` (bei großer Schrift aufklappbar), Himmel nach Wetter; Animation 12 s, dann still. `NjMotion.kt` (Federn, `forcedReduced` für Tests, reduzierte Bewegung).
- **Wochen-/Jahresstatistik entfernt** (`NjRecap.kt`, `NjWeekly`, Wochen-Chip) – Wunsch des Nutzers, nicht erneut vorschlagen.
- `NjDl49.kt`: `NjLinkClean` (Tracking-Parameter), `NjLastLink` (3 Tage), `NjNames` (Kanal – Titel), `NjCleanShare` (FFmpeg ohne Metadaten), `NjProtect` 🛡, `NjTrash` (30 Tage, getExternalFilesDir/trash), `njDeleteToTrash`.
  `NjDl49Ui.kt`: `NjTrashPage` (Route `NJ_TRASH`), `NjSaveWhere` (nj/gallery/custom, Frage vor dem ersten Download), `NjErrorsDialog` (alle erneut), `NjNetGuard` (WLAN → mobil: fragen bzw. bis WLAN pausieren).
- `NjWebActivity.kt`: In-App-Browser „⬇ Laden, was gezeigt wird“. `NjCapsule.kt`: schwebende Download-Kapsel (nicht auf Downloads/Player). `animatedComposableZoom` für den Player.
- `NjUpdate.kt`: Update im WLAN vorab laden (auch im `NjAutoUpdate`-Worker), Benachrichtigung `nj_update`, Karte `NjUpdateCard` auf der Startseite. Duplikat-Schutz in `DownloaderV2.enqueue` (Toast `nj_dup_running`).
- GIF gab es schon im Studio (`NjTool.Gif`). Tests `Nj490Test`.
- Windows 1.12: `nj_install_update` installiert still (`/S`) und startet neu; `cleanLink` + Duplikat-Prüfung in `app.js`.
- 4.9.1: Himmelskarte kompakt (Entwurf „أ“ vom Nutzer, alte große Karte war „zu groß“): `NjSkyPrefs.style()` = "a" (Wetter im Kopf, eine Infozeile, kompakte Stundenleiste); „ب“ nur noch für Vorschau (`forcedStyle`, Test `skyDrafts`). Karte nicht wieder vergrößern.
  4.9.3: Wetterbild + Zahl in festem Rahmen 118×54 dp (Zahl in dp, nicht sp), Begrüßung einzeilig – **Karte darf nie höher werden** (Nutzer). Prüfen mit `skyDrafts` (360 dp, Schrift bis 1,3).
  4.9.4: Video/Audio-Tasten (`GlassBigButton`) kompakt als Glas-Tasten 62 dp (Entwurf „أ“ vom Nutzer, alte große Kacheln wirkten „altmodisch“) – nicht wieder vergrößern; 4.9.5: Name der Begrüßung in eigener Zeile (wurde abgeschnitten), feine Wetterzeile bleibt immer sichtbar (Nutzer).
  `NjQuickBar.kt`: feste Benachrichtigung „🎬 فيديو · 🎵 صوت · 📱 للحالة“ → `NjPasteActivity` (Schalter unter Schnellzugriff, Wiederherstellung in App.onCreate + NjAutoUpdate-Worker).
- Store-Paket (Dezember 2026): `node tools/stores/store_shots.js` → fastlane `images/` (icon, featureGraphic.jpg, 8 phoneScreenshots je Sprache, Signature-Design);
  Anleitung `tools/stores/paket-anleitung-ar.md`, IzzyOnDroid-Antrag `tools/stores/izzy-request.md`. Kein Google Play (Downloader-Richtlinie). **Kein Spenden-/Unterstützen-Knopf** (Wunsch des Nutzers).

## Monatlicher Seal/yt-dlp-Check (Wunsch des Nutzers, Dezember 2026)
- `.github/workflows/nj-upstream.yml` (am 2. jedes Monats + manuell): Issue „🔎 فحص Seal و yt-dlp“ mit Label `nj-upstream` – Versionen (Seal 1.13.1, youtubedl-android aus libs.versions.toml, yt-dlp), Seal-Commits seit dem letzten Bericht nach 🔴 Fix / 🟡 Feature / ⚪ Design sortiert, Vorschläge auf Arabisch.
- 4.9.6: youtubedl-android 0.18.1 (QuickJS für YouTube, automatisch über `--js-runtimes`). Version kommt von Maven Central (`io.github.junkfood02.youtubedl-android`), das GitHub-Repo hat diese Tags nicht.
- Vorgehen: kein Komplett-Merge von Seal (zu viele eigene Änderungen) – nur 🔴-Fixes von Hand übernehmen, Tests laufen lassen, 🟡 erst dem Nutzer zeigen. Seal 2.0 erst nach Bericht „Nutzen/Aufwand“. Bei Seal-Update `ourSeal` im Workflow anpassen.

## Seit 4.10.0
- Tour `NjOnboardingScreen(whatsNewVersion)` (NjOnboarding.kt): Erstinstallation (nach Zustimmung) und **nach jedem Update** (ersetzt `NjWhatsNewDialog`, erste Folie = `nj_whats_new_body`). Neue Funktionen → eigene Folie in `featurePages` (Texte `nj_tour_*`).
  Vorschau `NjTourShotTest` → `app/build/nj-shots/tour/`. In arabischen Texten kein „و“ direkt vor lateinischen Wörtern (bidi: „وAndroid Auto“ wird zu „Android Autoو“).

- Erklärvideo-Tempo: `render.js … --html=full.html --q=pace=0.78` (≈168 s statt 206 s, Wunsch „nicht langsam“). Facebook-Beitragsbild: `node tools/promo-video/fbpost.js <out>.png 2` (2160×2700, `fbpost.html`).

## Seit 4.11.0
- `NjDl411.kt`: `NjFormats` (Prefs `nj_audio_fmt`/`nj_video_box`), `NjRescueLadder` (Hook in `NjSmartDl.onFailure` vor dem Ausweichformat), `NjWaChat` (wa.me, Landesvorwahl aus SIM/Locale), Dialoge.
- `NjStatusDiag` (NjStatusPage.kt, nur in Einstellungen → Über), `NjStatuses.statusDir` (BFS bis 5 Ebenen), Speichern mit Ausweichordner + MediaStore.
- `NjSoundSwapSheet` (NjStudio.kt, `NjTool.Sound`), `NjProcessTextActivity` (NjWidget.kt), `NjLiveNotif` (NjExtras.kt, nur API 36+, keine eigene RemoteViews-Ansicht). Startseite ohne Abkürzungen (Wunsch). Test `Nj411Test`.

## Seit 4.12.0
- Weniger Scrollen (Wunsch des Nutzers, Entwurf „ب“ + Chips aus „أ“): `NjSkyCard(collapsed = urls.isNotEmpty())` → schmale Leiste, Antippen öffnet; Download-Optionen als `NjOptChip`-Reihe. Prüfen mit `NjHome43ShotTest.fold412` (360×740, Schrift 1,0/1,3) – „تنزيل الآن“ + „التنزيلات“ müssen ohne Scrollen sichtbar sein.
- 4.13.0: Gleiches Prinzip für Werkzeuge (4 Kacheln/Reihe, 3 bei großer Schrift, ohne Unterzeile), Einstellungen (Update in der Profilkarte, Suche hinter Lupe, eine Karte) und ملفاتي (Verlauf/Favoriten/Papierkorb in einer Reihe). Test `fold413`.
  Kachelnamen in schmalen Rastern mit normalem `Text(maxLines = 2)` – `NjAutoText` misst Arabisch unter Robolectric unzuverlässig (Namen wurden still abgeschnitten).
- 4.13.1: Startseite ohne Downloads-Bereich (eigener Tab, Wunsch des Nutzers – nicht wieder einfügen). `NjTileGrid` misst die Namen auf dem Gerät (`rememberTextMeasurer`) und wählt Spalten nach Breite – auf echten Geräten mit großer Anzeigegröße brachen Wörter mitten im Wort. Website-Bilder: Test `NjHome43ShotTest.site*` → `docs/assets/s_*.jpg` (600×1290).
- 4.14.0: Werkzeuge als Glasleisten in 2 Spalten (`NjToolPills`, ungerade → erste Leiste breit) statt Kachelraster; قوائمي mit `PlaylistPill`, gleich hohen intelligenten Listen. **Grundsatz (Nutzer): keine Löcher in Rastern, kein Wortbruch, möglichst ohne Scrollen** – immer auch schmal/große Anzeige prüfen (330 dp, Schrift 1,3: `p414b`).
- 4.14.1: Einstellungen-Bereiche ebenfalls als `NjToolPills`; Leisten/Symbole kompakter, intelligente Listen ohne Streckung. Nutzer prüft auf großer Anzeigegröße – Ziel: jede Hauptseite ohne Scrollen.

## Seit 4.15.0
- „كلمة من نورس“ (`NjNote.kt`, `NjNawrasNote`) seit 4.15.1 **in den Einstellungen** (seit 4.20.1 oben über den Bereichen) (`showUpdate = false`) – **nicht auf der Startseite** (Nutzer: Startseite ohne Scrollen): Foto + täglich wechselnde Botschaft (`nj_note_msgs`, 24 je Sprache – neue Botschaften dort ergänzen, ar/de/en gleich viele), Unterschrift (seit 4.15.2 **ohne Überschrift** „كلمة من نورس“ – Name steht schon in der Unterschrift), Version + Update-Suche mit Ergebnis in der Karte.
- Update: `NjUpdate.downloadAndInstall` (Fortschritt `NjUpdate.progress` in `NjUpdateCard`, dann Installation, kein Dialog). Tour: `NjTourScenes.kt` – jede Seite eigene Szene (`TourScene`), neue Funktionen bekommen eine eigene Szene statt `TourHero`.

## Seit 4.16.0
- „كلمة من نورس“: Wortgruppen `NjNote.setFor` (Anlass > Muttertag `nj_note_mother_day` > Schulbeginn > Winter/Sommer > Freitag > Morgen/Abend > täglich 48), gemerkte Worte (♡), Teilen als Bild `NjNoteCard` (NjNoteShare.kt, Entwurf „أ“, Foto `nj_share_face.webp` = Kopf+Schultern ohne Medaillenring/Flagge – Nutzer: Foto nie falsch beschnitten).
- Einfacher Modus `NjEasy.kt` (Entwurf „أ“): eigene Startseite, Leiste mit 3 großen Tasten, Schalter in المظهر واللغة, Rücktaste oben in den Einstellungen. Ohne Scrollen (Test `easyAr/De`).
- Nächste Schritte (vom Nutzer gewählt, Reihenfolge): 4.17 Sprachen fr/es/uk (alle NJ-Texte), 4.18 Senden an TV (Entwurf „أ“: Liste der Geräte + Fernbedienung, Chromecast + DLNA), 4.19 KI-Untertitel auf dem Gerät (Entwurf „أ“: Blatt im Player, zwei Zeilen Original + Übersetzung).

## Seit 4.17.0
- Aus dem Vergleich mit Snaptube/Vidate/NewPipe u. a. (Nutzer wählte 1, 2, 7 + Stille/Sperre): `NjDl417.kt` (`NjCaption`, `NjPlayPrefs`, `NjSponsor`, `NjSites`), `NjDl417Ui.kt`.
- Beitragstext (Entwurf „ب“): Hook in `DownloadUtil.insertInfoIntoDownloadHistory` → `filesDir/nj_captions/<md5(Pfad)>.json`; „📝 النص“ in ملفاتي → `NjCaptionSheet`.
- Browser (Entwurf „أ“): Kachel in الأدوات → `NjWebActivity.openHome` (Compose-Startseite im klassischen Layout, WebView bleibt klassisch). Raster immer 7 Seiten + 1 eigener Platz (keine Lücken).
- Player (Entwurf „أ“): Stille überspringen, Touch-Sperre (`NjTouchLock`, 2 s halten), SponsorBlock nur YouTube mit Hash-Präfix, nur bei gleicher Dateilänge. sponsor.ajay.app ist in der Sandbox nicht prüfbar. `nj_lock`/`nj_lock_desc` = App-Sperre (vergeben!) → Touch-Sperre heißt `nj_tlock*`.
- Weiter nach Plan: 4.18 Sprachen fr/es/uk, 4.19 TV, 4.20 KI-Untertitel.

## Seit 4.18.0 / Windows 1.13.0
- Plan (vom Nutzer gewählt): 4.18 Downloads · 4.19 Musik (Tag-Editor, Lied statt Clip, SponsorBlock `music_offtopic` im Musikplayer, bewegter Cover-Hintergrund – erst Entwürfe) · 4.20 Sprachen fr/es/uk + „أين زر نسخ الرابط؟“ + „شاهد بلغتك تلقائياً“ · 4.21 TV · 4.22 KI-Untertitel + Text aus Video (OCR: ML Kit kann kein Arabisch → Entscheidung offen).
- `NjCompress.kt` (Entwurf „ج“): `NjSizeTarget.plan` (Ziel-MB → Bitrate/Höhe), Ziele E-Mail 25/Nachricht 16/halbe Größe/eigene MB, zweiter Lauf bei > 3 % zu groß. Vorschau über Parameter `preview`.
- `NjPinterest.kt` + `NjPinActivity.kt` (Entwurf „ب“): öffentliche Pinterest-API wie yt-dlp (`BoardResource`, `BoardFeedResource`), `NjSmartLink.PinBoard`. pinterest.com ist in der Sandbox gesperrt – Format nur aus yt-dlp-Quelltext + Tests.
- `NjDl418.kt`: `NjTikTok` (Wasserzeichen-Format ausschließen, Hook in DownloadUtil), `NjDirectShare` (Teilen-Ziele, Kategorien in `nj_shortcuts.xml`), `NjBootResume`/`NjResumeWorker`/`NjResumeReceiver` (Name `NjResume` ist schon für Wiedergabeposition vergeben!).
- Windows 1.13: `extra::size_plan`, `extra::pinterest_board`, `nj_media_probe`, `nj_pinterest`, `nj_pin_save`, `is_tiktok` in `build_args`. `extra.rs` lokal testbar als eigenes Crate (ureq ohne „json“-Feature → `into_string` + serde_json).
- Tests `Nj418Test`, Vorschau `Nj418ShotTest` → `app/build/nj-shots/418/`.


## Seit 4.19.0
- `NjMusic419.kt`: `NjSongText` (Titel säubern/teilen), `NjSongSwap` („الأغنية وليس الكليب“, Entwurf „ج“ automatisch: Hook in `DownloadUtil` vor `YoutubeDLRequest`, nur Audio + YouTube-Clip, Liedfassung nur von „- Topic“-Kanälen; Marke in Downloads, Benachrichtigung mit `CLIP` → Clip-Ton, Prefs `nj_song_*`),
  `NjTags` (FFmpeg `-c copy` + DB `updateTitleByPath`; Opus/OGG/WebM ohne Cover), `NjMusicSkip` (SponsorBlock `music_offtopic` im Ticker von `NjMusicService`), `NjCoverMotion`.
- `NjMusic419Ui.kt`: `NjTagSheet` (أ, Player-Werkzeuge + ⋯ in Listen), `NjTidySheet`/`NjTidyChip` (ج, قوائمي), `NjSkipMarks`/`NjSkipToast`, `NjCoverBackground` (still bei Pause/reduzierter Bewegung). Drei Schalter in Einstellungen → Download.
- `NjSponsor.fetch(id, categories)` – Cache je Kategorie. Tests `Nj419Test`, Vorschau `Nj419ShotTest` → `app/build/nj-shots/419/`. Liedsuche/SponsorBlock/Schreiben in Dateien nur auf dem Gerät prüfbar.
- Weiter nach Plan: 4.20 Sprachen fr/es/uk + „أين زر نسخ الرابط؟“ + „شاهد بلغتك تلقائياً“ · 4.21 TV · 4.22 KI-Untertitel + OCR (erst Entwürfe).

## Seit 4.20.0
- Sprachen fr/es/uk: alle NJ-Texte in `values-fr|es|uk` (Seal-Texte gab es schon). Neue Texte ab jetzt in **sechs** Sprachen pflegen (en/de/ar + fr/es/uk; Name dort immer „Nawras Jessri“), auch `nj_whats_new_body` und Wortlisten `nj_note_*` (gleiche Anzahl wie en). Muttertag `nj_note_mother_day`: fr `mayL`, es `may1`, uk `may2`.
  Sprachblatt `NjLanguageSheet`, Willkommensblatt `NjLangWelcome` (NjLang420Ui.kt). In schmalen Kacheln/Leisten kurze Namen wählen (Prüfung: `NjHome43ShotTest.cats420fr|es|uk`, `siteFr|Uk`).
- Einstellungen als Kacheln: `GlassTileGrid` (Glass.kt) – `GlassRow` wird zur Kachel, wenn `LocalGlassTiles` == aktuelle View (Dialoge/Blätter behalten Zeilen). Nicht mit `BoxWithConstraints` in der Kachel (Intrinsics-Absturz).
- `NjWatchLang` (NjLang420.kt): automatische YouTube-Untertitel in App-Sprache (Hook DownloadUtil, Fehler → `NjSmartDl.onFailure` ohne Untertitel), Player-Pille + `NjWatchSheet`. `NjCopyHelpButton` („؟“ neben dem Linkfeld). Tests `Nj420Test`.
- 4.20.1: Einstellungen-Startseite: „كلمة من نورس“ **oben**, Update unten als schlanke Leiste `NjProfileCard(slim = true)` (Wunsch des Nutzers) – nicht zurücktauschen. Prüfen mit `p414a/b`.
- **Senden an TV (Chromecast/DLNA) gestrichen** – Nutzer (Dezember 2026): „لا حاجة لهذه الميزة“, nicht erneut vorschlagen.
- **Text aus Video (OCR) gestrichen** – Nutzer (Dezember 2026): „تجاوز هذه الميزة“, nicht erneut vorschlagen.
- Offen: 4.21 KI-Untertitel auf dem Gerät (erst Entwürfe, nur nach Zustimmung).

## Seit 4.21.0
- Teilen-Blatt „أ+ج“ (`NjShareSheet.kt`, Wunsch: Laden ganz vorne im Teilen-Menü): **einziges** SEND-Ziel `NjShareSheetActivity` – SEND-Filter von MainActivity/QuickDownload/`NjShare*Activity` entfernt, nicht wieder hinzufügen (verwässert die Rangfolge).
  Blatt (أ) bzw. bei `NjSharePrefs.instant()` Leiste mit 2-s-Ring (ج), „تغيير“ → Blatt. `<share-target>` zeigt auf das Blatt, Direktziele über `EXTRA_SHORTCUT_ID` ohne Blatt.
- `NjDirectShare.reportUsed` nach jedem Download über `NjPasteActivity.startDownloads` (gemeinsame Logik). Hinweis „anpinnen“ einmalig ab dem 2. Teilen. Vorschau `Nj421ShotTest`. Teilen-Menü nur auf dem Gerät prüfbar.

## Seit 4.22.0
- „إعلان من نورس“ (`NjAnnounce.kt`, Entwurf „أ“): Inhalt in `ann.json` im **Hauptordner** (Pages) – ohne neue App-Version änderbar. `status` off/test/all, neue Ankündigung = neue `id`, Texte in 6 Sprachen, Bild unter `docs/assets/ann/` (volles Seitenverhältnis). Testmodus: 7× auf die Unterschrift in „كلمة من نورس“. Kein Werbenetzwerk (Regel: kein Konto/Schlüssel). Datenschutz `n_ann`.
- Erste Ankündigung: AVRS (Gründung) + Foto Abdalhadi Abou Harb, Link Facebook – zunächst `test`; erst auf „انشره“ des Nutzers `all` setzen (Push auf main genügt, keine neue Version).
