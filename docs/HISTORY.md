# NJ Video – Verlauf und Technik je Version

Aus `CLAUDE.md` hierher verschoben (Dezember 2026), Wortlaut unverändert. Vor Änderungen an einer Funktion hier nach dem
Dateinamen suchen (z. B. `grep -n NjRescue docs/HISTORY.md`). Neue Versionen unten als eigener Abschnitt „Seit x.y.z“ ergänzen.
Design steht in `docs/DESIGN.md`, Sicherheit und Datenschutz in `docs/SECURITY.md`, Dauerregeln in `CLAUDE.md`.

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
  03–10 Alltagsfotos). Foto mit Kind wurde bewusst nicht gespeichert. Plakat: `node tools/promo-video/poster.js <datei>.png 4` (3840×4800).

## Windows-Version (`desktop/`, Tauri 2)
- Oberfläche: `desktop/src` (HTML/CSS/JS, Sprachen ar/de/en in `i18n.js`), Logik: `desktop/src-tauri/src/main.rs` (yt-dlp + FFmpeg).
- Neue Version: `version` in `desktop/src-tauri/tauri.conf.json`, `Cargo.toml` und `package.json` erhöhen,
  `whats_new_body` in `i18n.js` (ar/de/en) und `desktop/RELEASE-NOTES.md` anpassen.
- Push auf `main` mit Änderungen in `desktop/` baut `NJ-Video-Setup.exe` (Workflow `nj-windows.yml`) und aktualisiert
  das Release mit dem festen Tag `windows` (nicht „latest“, damit der Android-Link stabil bleibt).
- Direkter Link: https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Setup.exe
- Vorschau ohne Windows: `desktop/src/index.html` im Browser öffnen (Simulationsmodus in `bridge.js`).

## Entfernt (2.8.1 / Windows 1.3.1, auf Wunsch des Nutzers)
- Handy ↔ PC-Verbindung und Hörbibliothek wurden wieder entfernt – nicht erneut vorschlagen.
- Erhalten: Klingelton-Werkstatt (`NjRingtone.kt`).
- 3.0.2 / Windows 1.5.1: Status-Studio (Vorlagen für Anlässe) und Text-Sticker entfernt – Nutzer: Design, Bedienung, Ergebnis und Idee gefallen nicht. Nicht erneut vorschlagen.

## Seit 2.9.0 / Windows 1.4.0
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
- README = NJ Video (Seal-README als `SEAL-README.md`), fastlane-Texte nur ar-SA/de-DE/en-US (Changelog je versionCode).
  Anleitung für Uptodown/APKPure/IzzyOnDroid/F-Droid: `tools/stores/paket-anleitung-ar.md`.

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

## Seit 3.3.0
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
- Windows: Browser-Erweiterung `desktop/browser-extension/` (MV3, ar/de/en) → `njvideo://download?type=video|audio&url=…`;
  `main.rs` trägt das Protokoll unter HKCU ein, Link über Startargumente/Single-Instance → Ereignis `nj-quick`. CI packt `NJ-Video-Browser-Extension.zip` ins Release `windows`.
- 3.4.2: Widget-Fix – `NjPasteActivity` schließt erst, wenn `App.isServiceRunning` (Android 12+ verbietet FGS-Start aus dem Hintergrund); `DownloadService.startForeground` in runCatching; `NjLaterWorker` wartet bis Downloads fertig.

## Seit 3.5.0 / Windows 1.8.0 (17 Ideen, Phase 1)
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
- **Kommunikation mit dem Nutzer ausschließlich auf Arabisch** (ausdrücklicher Wunsch, Dezember 2026).

## Seit 4.3.2
- `NjRescue.kt`: Instagram/Threads-Rettung, wenn yt-dlp scheitert (in `DownloaderV2.njRescue`); Instagram-Anmeldung des Story-Browsers geht automatisch an yt-dlp (`addCookies`). Netzwerk nur auf dem Gerät prüfbar (Freigabe von threads.com/instagram.com in der Umgebung wurde abgelehnt). Test `NjRescueTest`.
- 4.3.3: `NjWebGrab` – unsichtbarer WebView als zweite Rettung (Video aus `<video>`/og:video/CDN-Anfragen).
- 4.3.4: In-App-Update – Installation auf dem Hauptthread (nicht über ActivityResult-Launcher aus IO), Größe -1 erlaubt, Ersatz `UpdateUtil.openInBrowser` (fester APK-Link). Alte Versionen (≤ 4.3.3) müssen einmal per Link aktualisiert werden.

## Seit 4.4.0
- Telegram in `NjRescue` (`tgPost`, Einbettungsseite `?embed=1`, Audio per `sniffAudio`); private/zu große Beiträge → `NjError.Telegram` über `NjRescue.explain`. t.me ist in der Sandbox nicht erreichbar.

## Seit 4.5.0 (NJ Signature Edition)
- Offen aus dem ChatGPT-Plan (nicht umgesetzt, erst nach Rückfrage): Easy Mode, A–B-Wiederholung, Reduzierte Bewegung, anpassbare Abkürzungen.
- 4.5.1: Update-Suche – API-Fehler (Limit 60/h pro IP) wurden als „aktuell“ gemeldet; jetzt Ersatzweg `UpdateUtil.latestFromWeb()` (Weiterleitung `releases/latest` → Tag) und bei Fehlschlag `njShowUpdateResult` → Hinweis + APK im Browser. Test `Nj451Test`.
- Windows-CI: Runner ohne `unzip` (Server 2025) → `7z x`.

## Seit 4.6.0
- `NjShortcutPrefs`/`NjShortcutPicker` (4 aus 10), `NjAutoText` für Kachelnamen, `NjTitle.clean` für Titel mit Zählern. Test `Nj460Test`.

## Seit 4.3.1
- Story-Browser (`NjFbStories.kt`): `FIT_JS` ordnet die Story-Liste `/stories/` in zwei Spalten in Bildschirmbreite (Computer-Version schnitt Reihen ab), `CUT_JS` → einmalig automatisch zur Handy-Version,
  „Alle Storys dieser Person laden“ (`grabAll`, `NEXT_JS`, max. 30, Abbruch bei anderer Person `njStoryOwner`), Zähler „✓ N gespeichert“ → Downloads. Nur auf dem Gerät prüfbar.
- Mehrere kopierte Links im Hinweis (`nj_clipboard_found_many`), `NjAutoUpdate.afterAppUpdate` (yt-dlp nach App-Update). Wortwahl: „بضغطة زر“ / „with one click“ / „mit einem Klick“ (nicht „بلمسة“/„Tipp“). Test `Nj431Test`.

## Seit 4.8.0 / Windows 1.11.0
- Wetter-Hinweis am Morgen (`NjWeather.alertFor/scheduleAlert`, `NjWxAlertWorker`, `NjWxAlertReceiver`, Prefs `nj_wxa*`, Kanal `nj_weather`): höchstens einmal täglich, nur bei Gewitter/Schnee/Regen/Kälte ≤ -3°/Hitze ≥ 32°. Wetter im 2×2-Widget (`NjWeather.widgetLine`), Alter offline (`NjWeather.age`). Test `Nj480Test`.
- Start: WorkManager-Planung in `App.onCreate` im IO-Thread. Profilbild `nj_profile.webp`.
- Windows: Himmelskarte `desktop/src/sky.js` (Stadt einmal eintippen → Open-Meteo-Geocoding, Koordinaten auf 0,1° gerundet, Cache `nj_wx_cache` 30 Min., offline mit Alter). Vorschau im Browser mit gesetztem `localStorage` (Open-Meteo ist in der Sandbox gesperrt).

## Seit 4.9.0 / Windows 1.12.0
- **Wochen-/Jahresstatistik entfernt** (`NjRecap.kt`, `NjWeekly`, Wochen-Chip) – Wunsch des Nutzers, nicht erneut vorschlagen.
- `NjDl49.kt`: `NjLinkClean` (Tracking-Parameter), `NjLastLink` (3 Tage), `NjNames` (Kanal – Titel), `NjCleanShare` (FFmpeg ohne Metadaten), `NjProtect` 🛡, `NjTrash` (30 Tage, getExternalFilesDir/trash), `njDeleteToTrash`.
  `NjDl49Ui.kt`: `NjTrashPage` (Route `NJ_TRASH`), `NjSaveWhere` (nj/gallery/custom, Frage vor dem ersten Download), `NjErrorsDialog` (alle erneut), `NjNetGuard` (WLAN → mobil: fragen bzw. bis WLAN pausieren).
- `NjWebActivity.kt`: In-App-Browser „⬇ Laden, was gezeigt wird“. `NjCapsule.kt`: schwebende Download-Kapsel (nicht auf Downloads/Player). `animatedComposableZoom` für den Player.
- `NjUpdate.kt`: Update im WLAN vorab laden (auch im `NjAutoUpdate`-Worker), Benachrichtigung `nj_update`, Karte `NjUpdateCard` auf der Startseite. Duplikat-Schutz in `DownloaderV2.enqueue` (Toast `nj_dup_running`).
- GIF gab es schon im Studio (`NjTool.Gif`). Tests `Nj490Test`.
- Windows 1.12: `nj_install_update` installiert still (`/S`) und startet neu; `cleanLink` + Duplikat-Prüfung in `app.js`.

## Monatlicher Seal/yt-dlp-Check (Wunsch des Nutzers, Dezember 2026)
- `.github/workflows/nj-upstream.yml` (am 2. jedes Monats + manuell): Issue „🔎 فحص Seal و yt-dlp“ mit Label `nj-upstream` – Versionen (Seal 1.13.1, youtubedl-android aus libs.versions.toml, yt-dlp), Seal-Commits seit dem letzten Bericht nach 🔴 Fix / 🟡 Feature / ⚪ Design sortiert, Vorschläge auf Arabisch.
- 4.9.6: youtubedl-android 0.18.1 (QuickJS für YouTube, automatisch über `--js-runtimes`). Version kommt von Maven Central (`io.github.junkfood02.youtubedl-android`), das GitHub-Repo hat diese Tags nicht.
- Vorgehen: kein Komplett-Merge von Seal (zu viele eigene Änderungen) – nur 🔴-Fixes von Hand übernehmen, Tests laufen lassen, 🟡 erst dem Nutzer zeigen. Seal 2.0 erst nach Bericht „Nutzen/Aufwand“. Bei Seal-Update `ourSeal` im Workflow anpassen.

## Seit 4.11.0
- `NjDl411.kt`: `NjFormats` (Prefs `nj_audio_fmt`/`nj_video_box`), `NjRescueLadder` (Hook in `NjSmartDl.onFailure` vor dem Ausweichformat), `NjWaChat` (wa.me, Landesvorwahl aus SIM/Locale), Dialoge.
- `NjStatusDiag` (NjStatusPage.kt, nur in Einstellungen → Über), `NjStatuses.statusDir` (BFS bis 5 Ebenen), Speichern mit Ausweichordner + MediaStore.
- `NjSoundSwapSheet` (NjStudio.kt, `NjTool.Sound`), `NjProcessTextActivity` (NjWidget.kt), `NjLiveNotif` (NjExtras.kt, nur API 36+, keine eigene RemoteViews-Ansicht). Startseite ohne Abkürzungen (Wunsch). Test `Nj411Test`.

## Seit 4.15.0
- Update: `NjUpdate.downloadAndInstall` (Fortschritt `NjUpdate.progress` in `NjUpdateCard`, dann Installation, kein Dialog). Tour: `NjTourScenes.kt` – jede Seite eigene Szene (`TourScene`), neue Funktionen bekommen eine eigene Szene statt `TourHero`.

## Seit 4.16.0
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
- `NjWatchLang` (NjLang420.kt): automatische YouTube-Untertitel in App-Sprache (Hook DownloadUtil, Fehler → `NjSmartDl.onFailure` ohne Untertitel), Player-Pille + `NjWatchSheet`. `NjCopyHelpButton` („؟“ neben dem Linkfeld). Tests `Nj420Test`.
- **Senden an TV (Chromecast/DLNA) gestrichen** – Nutzer (Dezember 2026): „لا حاجة لهذه الميزة“, nicht erneut vorschlagen.
- **Text aus Video (OCR) gestrichen** – Nutzer (Dezember 2026): „تجاوز هذه الميزة“, nicht erneut vorschlagen.
- Offen: 4.21 KI-Untertitel auf dem Gerät (erst Entwürfe, nur nach Zustimmung).

## Seit 4.21.0
- Teilen-Blatt „أ+ج“ (`NjShareSheet.kt`, Wunsch: Laden ganz vorne im Teilen-Menü): **einziges** SEND-Ziel `NjShareSheetActivity` – SEND-Filter von MainActivity/QuickDownload/`NjShare*Activity` entfernt, nicht wieder hinzufügen (verwässert die Rangfolge).
  Blatt (أ) bzw. bei `NjSharePrefs.instant()` Leiste mit 2-s-Ring (ج), „تغيير“ → Blatt. `<share-target>` zeigt auf das Blatt, Direktziele über `EXTRA_SHORTCUT_ID` ohne Blatt.
- `NjDirectShare.reportUsed` nach jedem Download über `NjPasteActivity.startDownloads` (gemeinsame Logik). Hinweis „anpinnen“ einmalig ab dem 2. Teilen. Vorschau `Nj421ShotTest`. Teilen-Menü nur auf dem Gerät prüfbar.

## Seit 4.22.0
- Startseite ohne Scrollen (Entwurf „A“ vom Nutzer, B „ruhig“ und C „Daumenzone“ nicht gewählt): `NjHomeFit` (Stufen 0–5) + `level` in `NjHomePage` – `scroll.maxValue > 0` → nächste Stufe (nicht bei offener Tastatur). Weitergereicht als `dense` an `NjSkyCard` und `slim` an `NjPersonalCards`. Neue Elemente auf der Startseite brauchen eine Stufe, in der sie schmaler werden oder entfallen.
- Bekannte Grenze: Schrift 1,3 auf sehr kleinem Handy (360×640) bzw. größter Anzeige scrollt mit Link oder laufenden Downloads noch 14–65 dp.
- `nj-release.yml` baut nur nach grünem `nj-verify.yml`. Prüfbilder je Lauf im Branch `verify-bilder` (nur von Arbeitsbranches, Zustimmung des Nutzers); `lauf.txt` nennt den Commit – vergleichen, bei fehlgeschlagenem Bau bleiben alte Bilder stehen.

## Seit 4.23.0
- „إعلان من نورس“ (`NjAnnounce.kt`, Entwurf „أ“, Wunsch: kostenlose Ankündigung ohne Werbenetzwerk): Inhalt in `ann.json` im **Hauptordner** (Pages) – ohne neue App-Version änderbar. `status` off/test/all, neue Ankündigung = neue `id`, `until` optional, Texte in 6 Sprachen, Bild unter `docs/assets/ann/` (volles Seitenverhältnis, max. 300 dp). Testmodus: 7× auf die Unterschrift in „كلمة من نورس“. Datenschutz `n_ann`. Test `Nj422ShotTest`.
- Erste Ankündigung: AVRS (Gründung) + Foto Abdalhadi Abou Harb (`avrs_abdalhadi.jpg`), Link Facebook – zunächst `test`; erst auf „انشره“ des Nutzers `all` setzen (Push auf main genügt, keine neue Version).
- Bewegung: `NjMotion.reduced` nur bei Animator-Skala 0, nicht im Energiesparmodus (Nutzer vermisste die Motion).
- 4.23.1: Bilder der Ankündigung über raw.githubusercontent, `person` (Ansprechpartner-Karte), Eintritts-Animation; `ann.json`-Änderungen lösen kein Release aus.
- 4.23.2: `times` in ann.json (wie oft je Gerät, 1–5), Zähler `nj_ann_seen` = `id#n`.
- 4.24.0 „اللمسة الفاخرة“: `ui/glass/GlassLux.kt` (`njPressGlow`, `njGlassSheen`, `GlassGoldHairline`), gleitende Pille in `GlassBottomBar`, `NjCheckBurst` in `NjCapsule.kt`, Skelett in `VideoCardV2`. Vorschau `Nj424LuxShotTest`.
- 4.25.0 „الحركة الحية“: `ui/page/nj/NjLive.kt` (`njShared`/`njMediaKey`, `NjPageFrame`, `NjRollingText`, `rememberNjTilt`/`njParallax`, `NjTint`/`njAmbientGlow`, `NjEmptyState`), `NjDupSheet.kt`, `NjQueueOrder.kt` (+ Reihenfolge in `DownloaderV2.doYourWork`), Haze-Glas `njBarGlass` in `GlassLux.kt`, neues `NjSplash`. Vorschau `Nj425LiveShotTest`.
- 4.27.0 „سينما الموسيقى“: Kinolicht + `njBreathHalo` in `NjMusic419Ui.kt`/`NjMusicPlayer.kt`, `NjAvatar` < 80 dp → `drawable-nodpi/nj_profile_small.webp`. Vorschau `Nj427ShotTest`.
- 4.26.0 „وضع السينما“: `ui/page/nj/NjCinema.kt` (`NjFrameGrab`, `NjCinema.colors`, `NjCinemaBackdrop`, `NjSeekPreview`), Kinomodus/Abdunkeln/Vorschau in `NjPlayerPage`, `NjDayTone`+`rememberNjHour` in `glass/Glass.kt`, Plex-Überschriften in `theme/Type.kt` (`res/font/plex_arabic_bold.ttf`). Vorschau `Nj426CinemaShotTest`.

## Arbeitszweig feature/bilder-auswahl (für 4.28.0, noch nicht veröffentlicht)
- Bilder eines Beitrags auswählen: `NjPostMedia` (Lesen/Speichern), `NjPostPickActivity` (Auswahl), Knopf „صور المنشور“ im Teilen-Blatt (`onPhotos`) und auf der Startseite. Instagram-API/GraphQL in Beitragsreihenfolge inkl. Videos, Threads nur der verlinkte Beitrag, Facebook/TikTok über Vorschau + unsichtbaren Browser, X nur Vorschaubild.
- „حفظ صورة الفيديو كملف منفصل“ (`THUMBNAIL`) jetzt unter Einstellungen › Download. Ursache der Nachfrage: „تنزيل متقدّم“ merkt sich diesen Schalter dauerhaft.
- Auf dem Gerät prüfen: echte Instagram-/Facebook-Beiträge (öffentlich, mit mehreren Bildern), Teilen aus der Auswahl, „عرض“.
