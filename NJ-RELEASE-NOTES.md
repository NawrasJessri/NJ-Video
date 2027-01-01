## NJ Video 4.27.0 – „سينما الموسيقى“

- **Musikseite im Kinolicht** (Entwurf 5): drei Lichter in den Cover-Farben oben (`NjCinema.colors` in `NjCoverBackground`), beim Abspielen heller, unten etwas dunkler für die Tasten.
- **Atmender Goldschein** (`Modifier.njBreathHalo`) hinter Play und kleinem Cover, nur beim Abspielen, ruhiger fester Takt (kein Mikrofon), still bei reduzierter Bewegung.
- **Saubere kleine Profilbilder** (Entwurf 4ب): unter 80 dp `nj_profile_small.webp` – Gesicht und Schultern, ruhiger unscharfer Hintergrund, ohne Band/Schrift; ab 80 dp (Start, „حول“) das vollständige Foto.

Tests `Nj427ShotTest`.

## NJ Video 4.26.0 – „وضع السينما“

Vier Entwürfe (أ ج د هـ), Auswahl dem Entwickler überlassen:
- **أ Kinomodus** (`NjCinema.kt`): Player-Seite immer dunkel (Statusleiste hell), beim Abspielen Licht in den Farben des laufenden Bildes (`NjFrameGrab` holt alle 2,6 s ein kleines Bild, `NjCinema.colors` → links/Mitte/rechts, weich überblendet). Nach 3 s ohne Berührung treten Titel und Bedienelemente zurück (Alpha .28), jede Berührung holt sie zurück.
- **ج Vorschau auf der Zeitleiste**: beim Ziehen ein Bild der Stelle mit Goldrahmen und Zeit über dem Finger (`NjSeekPreview`, Popup, ohne Layout-Sprung).
- **د Hintergrund atmet** (`NjDayTone`, `rememberNjHour` in `GlassBackground`): Fajr golden, Tag blau, Abend orange/violett, Nacht Marine; nur Verlaufsfarben, Karten/Texte unverändert; aktualisiert beim Zurückkehren in die App.
- **هـ Überschriften in IBM Plex Sans Arabic** (SIL OFL, `assets/licenses`): `CairoFamily` nimmt für Bold/ExtraBold/Black Plex, Fließtext bleibt Cairo.

Neue Tour-Folie „وضع السينما“ (`TourScene.Cinema`). Tests `Nj426CinemaShotTest`, Tour 0–10.

## NJ Video 4.25.0 – „الحركة الحية“

Zehn genehmigte Ideen (Wunsch: kein Scrollen, edle moderne Bewegung):
1. **Gemeinsamer Übergang**: `SharedTransitionLayout` um den NavHost; Vorschaubild in „ملفاتي“ (`NjGridThumb`) und Player-Bild teilen `njMediaKey(path)` – das Bild wächst zum Player und kehrt zurück; Vorschaubild blendet ins Video über.
2. **Echtes Glas**: Haze 1.5.4 (`hazeSource` am Inhalt, `njBarGlass` an `GlassBottomBar`), ab Android 12; sonst wie bisher.
3. **Zurück-Wischen**: `NjPageFrame` gibt jeder Seite beim Wechsel runde Ecken, eine feine Goldkante und eigene Fläche (wirkt mit Predictive Back ab Android 14).
4. **Startbild**: Foto im sich schließenden Goldring → „NJ Video“ mit Lichtstreif → „فكرة وتطوير · نورس جسري“ (unter 1 s).
5. **Farbe aus dem Vorschaubild** (`NjTint`, ohne Bibliothek): Schein hinter dem Player, Farbhauch auf `VideoCardV2`.
6. **Rollende Ziffern** (`NjRollingText`) in der Download-Kapsel; Ziffern immer LTR.
7. **Neigung**: Glanz, Sterne und Wetterbild der Himmelskarte wandern leicht beim Kippen (Rotationssensor); Höhe unverändert.
8. **Leere Zustände** (`NjEmptyState`): schwebendes Symbol, kreisende Goldfunken, warmer Satz, „الذهاب إلى الرئيسية“ (Dateien, Favoriten, Papierkorb).
10. **„نزّلته من قبل“** als Blatt (`NjDupSheet`): Vorschaubild mit Haken, Datum und Größe, „▶ افتحه“ / „نزّل مرة أخرى“.
13. **Warteschlange ordnen** (`NjQueueOrder`, `NjReorderColumn`): lange drücken, ziehen, Haptik und Goldrand; der Downloader startet in dieser Reihenfolge.

**Absturz behoben** (Gerätebericht 4.24.0, Android 17): `IndexOutOfBoundsException` in `Transition.calculateTotalDurationNanos` – `NjSnapshotWake` meldete Snapshot-Änderungen auf einem Hintergrund-Thread, während Animationen auf dem Haupt-Thread liefen. Jetzt nur noch auf dem Haupt-Thread (wie Composes GlobalSnapshotManager); Test `NjSnapshotWakeMainTest`.

**Nachtrag (Wunsch 1+2):** Player öffnet sich jetzt auch von „Zuletzt geladen“ (Startseite), aus „نزّلته من قبل“ und aus Benachrichtigungen (`NjBus.play` + `playRequest`; vorher wurde nur das Element gesetzt, ohne Seitenwechsel) – mit gemeinsamem Bildübergang. Feine Haptik (`NjHaptic`): Tick beim Goldring, Bestätigung beim Haken; Bestätigung beim Aufspringen des Hakens im Blatt.

Außerdem: Datum der Himmelskarte bei großer Schrift auf Arabisch ohne Wochentag (Monat fehlte an langen Tagen wie „الثلاثاء“); Prüftest der Ankündigung unabhängig vom Live-Status. Neue Tour-Folie „الحركة الحية“ (`TourScene.Grow`). Alles still bei „Animationen aus“.

## NJ Video 4.24.0 – „اللمسة الفاخرة“

Fünf Entwürfe vom Nutzer genehmigt (keine Änderung an Anordnung oder Menüs):
1. **Tasten-Reaktion**: `njPressGlow` (goldene Welle ab der Fingerstelle) an GlassCard, GlassBigButton, GlassPrimaryButton; Federung .94 (MediumBouncy).
2. **Download fertig**: Kapsel zeigt erst `NjCheckBurst` (Ring zeichnet sich, Haken, Lichtschein) mit „تم الحفظ في ملفاتي“, dann wie bisher „Abspielen“.
3. **Skelett**: VideoCardV2 zeigt Schimmer für fehlendes Vorschaubild und unbekannten Titel.
4. **Untere Leiste**: eine goldene Pille gleitet (Feder), Lichtspur zwischen alter und neuer Position, Punkt unter der Auswahl.
5. **Glas-Schliff** (`GlassLux.kt`): Körnung, Lichtkante oben, dunkel eine feine Goldkante.

Alle Bewegungen ruhen bei „Animationen aus“. Ankündigung (ann.json) bleibt unverändert; Zähler läuft weiter.

## NJ Video 4.23.2

- **Ankündigung höchstens N-mal** (Wunsch des Nutzers: „nur zweimal, nicht immer“): neues Feld `times` in `ann.json` (1–5, Standard 1); gezählt je Gerät und `id` in `nj_ann_seen` als `id#n` (alter Wert `id` = einmal). Aktuell `times: 2`. Testmodus zeigt weiterhin bei jedem Öffnen.

## NJ Video 4.23.1

- **Ankündigung verbessert** (Rückmeldung des Nutzers: ohne Bild, ohne Motion, Name von Abdalhadi fehlte): Bild über raw.githubusercontent (Pages-Pfad `docs/assets` lieferte nichts), Ladefläche mit Glanz, bei Fehler ausgeblendet; Teile gleiten nacheinander herein, Bild zoomt sanft, Glanz über dem goldenen Knopf, 📢 wackelt (alles still bei reduzierter Bewegung).
- **Ansprechpartner** in `ann.json` (`person`: name/role je Sprache, photo) → eigene Glaskarte mit Foto im Goldring.
- `nj-release.yml` ignoriert `ann.json` und `docs/assets/ann/**` – Ankündigungen ändern löst kein Release aus.

## NJ Video 4.23.0

- **„إعلان من نورس“** (Entwurf „أ“, Wunsch des Nutzers: kostenlose Ankündigung ohne Werbenetzwerk): `NjAnnounce.kt` liest `ann.json` aus dem Hauptordner der Website (Ersatz: raw.githubusercontent). `status`: off / test / all; `id` je Ankündigung (einmal je Gerät), optional `until`, Texte je Sprache (App-Sprache → en → ar), Bild nur https (volles Seitenverhältnis, nie beschnitten), Knopf öffnet `url`.
- **Testmodus:** 7× auf die Unterschrift in „كلمة من نورس“ (Einstellungen) tippen → Test-Ankündigungen erscheinen bei jedem Öffnen, mit Abzeichen „تجربة“. Kein Konto, keine Kennung, kein Tracking.
- Erste Ankündigung (zunächst nur im Testmodus): Gründung der AVRS mit Kontakt zu Abdalhadi Abou Harb. Tests `Nj422ShotTest`.
- **Bewegung wieder da:** `NjMotion.reduced` richtet sich nur noch nach „Animationen entfernen“ (Animator-Skala 0), nicht mehr nach dem Energiesparmodus – Tour, Himmel und Übergänge waren im Energiesparmodus still.

## NJ Video 4.22.0

- **Startseite ohne Scrollen** (Entwurf „A“ vom Nutzer): `NjHomeFit` – passt die Seite nicht, verdichtet sie sich Stufe für Stufe (engere Abstände → Lied des Tages als schmale Zeile → ohne Stundenkurve → Wetterhinweis als Zeile → ohne Datum/Infozeile → ohne Lied des Tages). Auf großen Handys bleibt alles wie gewohnt; mit Link wird die Download-Karte enger und „تنزيل متقدّم“ rückt in die Chip-Reihe. Himmelskarte nicht höher, Video/Audio-Tasten unverändert, Tippflächen ≥ 48 dp.
- **Nichts mehr abgeschnitten:** Platzhalter im Linkfeld (Deutsch), Hilfetaste „؟“, Namen in der unteren Leiste, deutsches Datum in der Himmelskarte.
- **Release nur nach bestandener Prüfung:** `nj-release.yml` ruft zuerst `nj-verify.yml` auf (alle Tests + Sichtprüfung ar/de, hell/dunkel, klein/groß). Schlägt etwas fehl, wird nichts gebaut und nichts veröffentlicht.
- Tests `NjVerifyShotTest`, `NjHomeFitShotTest` (→ `app/build/nj-shots/verify|homefit/`), Skill `.claude/skills/verify`.

## NJ Video 4.21.0

- **Teilen-Blatt „أ+ج“** (Wunsch des Nutzers: „Laden muss im Teilen-Menü ganz vorne stehen“): neues einziges Teilen-Ziel `NjShareSheetActivity` (NjShareSheet.kt, durchsichtig, Signature Dark). Ohne Sofort-Modus Blatt unten (Vorschaubild bei YouTube aus der Video-ID, Titel aus `EXTRA_SUBJECT`, Tasten 🎬 Video · Qualität / 🎵 Audio MP3 / 📱 Status, letzte Wahl golden, Schalter „⚡ nächstes Mal sofort“, „تنزيل متقدّم ›“ → App, Unterschrift „فكرة وتطوير · نورس جسري“). Mit Sofort-Modus schmale Leiste mit Ring (2 s, letzte Wahl) und „تغيير“ → Blatt. Danach sofort zurück in die Quell-App.
- **Weniger Einträge im Teilen-Menü:** SEND-Filter von MainActivity, QuickDownloadActivity und `NjShareVideo/Audio/StatusActivity` entfernt (Klassen bleiben für Widget, Kachel, Shortcuts). `<share-target>` zeigt jetzt auf das Blatt; Direktziele `nj_ds_video/audio` laden über `EXTRA_SHORTCUT_ID` sofort ohne Blatt.
- **Rangfolge:** `NjDirectShare.reportUsed` (`ShortcutManagerCompat.reportShortcutUsed`) nach jedem Download aus Teilen/Widget/Kachel – Android stuft NJ Video dann höher ein. Einmaliger Hinweis „📌 lange drücken → anpinnen“ ab dem zweiten Teilen (Android 10+).
- `NjPasteActivity.startDownloads` (gemeinsame Logik inkl. „Schon geladen?“ und Warten auf den Dienst), `NjSharePrefs` (`nj_ss_instant`, `nj_ss_last`, `nj_ss_uses`, `nj_ss_pin_seen`), Schalter in Einstellungen → Download. Vorschau `Nj421ShotTest` (→ `app/build/nj-shots/421/`).

## NJ Video 4.20.1

- **Einstellungen umgestellt** (Wunsch des Nutzers): „كلمة من نورس“ (kompakt, Anführungszeichen in der Textzeile) steht jetzt oben, die Update-Suche ist unten eine schmale Leiste in einer Zeile ohne Foto (`NjProfileCard(slim = true)`: Name ✏️ · ✨ Version → „Was ist neu“ · Taste). Die ganze Seite passt ohne Scrollen (360 dp bis Schrift 1,3; Test `p414a/b`).

## NJ Video 4.20.0

- **Neue Sprachen Français, Español, Українська** (Entwurf „أ+ج“): alle NJ-Texte (~1340 je Sprache, inkl. `nj_note_*`-Wortlisten, Plural `nj_music_count`) in `values-fr|es|uk`; Muttertag je Land (`mayL` = letzter Sonntag im Mai für fr, `may1` es, `may2` uk). Sprachblatt `NjLanguageSheet` (Telefonsprache + 2×3 Karten mit Begrüßung), Willkommensblatt `NjLangWelcomeSheet` einmalig, wenn das Telefon fr/es/uk spricht.
- **„شاهد بلغتك“** (Entwurf „أ+ب“): `NjWatchLang` (NjLang420.kt) – YouTube-Video in anderer Sprache → yt-dlp lädt automatische Untertitel in der App-Sprache mit (`--write-auto-subs --sub-langs --embed-subs`, Hook in `DownloadUtil`), Untertitelfehler → Neustart ohne Untertitel (`NjSmartDl.onFailure`). Im Player Pille „🌐 Sprache · Modus“ → `NjWatchSheet` (Untertitel / Stimme in deiner Sprache über `NjDubCard` / wie es ist), Wahl je Sprache gemerkt. Schalter in Einstellungen → Download.
- **„أين زر نسخ الرابط؟“** (Entwurf „أ“): Knopf „؟“ neben dem Linkfeld → `NjCopyHelpSheet` mit Mini-Handy je App (YouTube, Facebook, Instagram, TikTok, WhatsApp), goldener Ring um den Knopf, 3 Schritte, „افتح …“.
- **Einstellungen als Kacheln ohne Scrollen** (Entwurf „أ“): `GlassTileGrid` + Kachelmodus in `GlassRow` (`LocalGlassTiles`, an die View gebunden – Dialoge behalten Zeilen), 2 Spalten gleicher Höhe, langes Drücken zeigt die Erklärung, lange Wörter → ganze Breite. Musikschalter von 4.19 in „الصوت والموسيقى“ verschoben.
- **Kompaktere Seiten** (Plan 2): ملفاتي mit festem Kopf, قوائمي mit Chips „🧹“/„🚗“ statt Karten, „كلمة من نورس“ kleiner.
- Tests `Nj420Test`, Vorschau `NjHome43ShotTest.cats420*` (ar/de/fr/es/uk).

## NJ Video 4.19.0

- **„الأغنية وليس الكليب“** (Entwurf „ج“, ganz automatisch): `NjSongSwap` (NjMusic419.kt, Hook in `DownloadUtil` vor `YoutubeDLRequest`) – beim Ton eines YouTube-Musikvideos (`isClip`: Official Video/MV/فيديو كليب …, kein „- Topic“-Kanal) sucht yt-dlp `ytsearch8:` nach der Liedfassung eines „- Topic“-Kanals (Wortüberdeckung ≥ 70 %/60 %, Künstler = Kanal, Länge 55 %–100 % des Clips). Marke „🎵 الأغنية الأصلية“ in den Downloads, Fertig-Meldung mit Knopf „أريد صوت الكليب“ (`NjQuick.songActions`, Aktion `CLIP` → Clip-Ton ohne Tausch). Schalter in Einstellungen → Download.
- **Nicht-Musik überspringen** (Entwurf „أ“): `NjMusicSkip` im Ticker von `NjMusicService` – SponsorBlock-Kategorie `music_offtopic` (gleiche k-Anonymität wie 4.17), graue Marken über der Zeitleiste des Musikplayers, Hinweis „⏭ تخطّينا مقدمة الكليب (0:34) · تراجع“.
- **Liedangaben bearbeiten** (Entwurf „أ“): `NjTagSheet` (Player → Werkzeuge, ⋯ in Listen) – Name, Künstler, Album, Cover (Fotoauswahl, quadratisch ≤ 1000 px) + automatischer Vorschlag; `NjTags.save` schreibt per FFmpeg (`-c copy`, MP3 mit ID3v2.3 + Cover, Opus/OGG/WebM ohne Cover) und ändert Titel/Künstler in der Datenbank (`updateTitleByPath`).
- **Liednamen ordnen** (Entwurf „ج“): `NjTidySheet` – vorher/nachher, „رتّب الكل (n)“, Antippen öffnet den Editor; Chip „🧹“ in قوائمي nur bei unordentlichen Namen (`NjSongText.clean/split`).
- **Bewegter Cover-Hintergrund** (Entwurf „أ“): `NjCoverBackground` – Cover stark verkleinert/weich, 1,5-fach, langsames Zoomen/Drehen (32 s), steht bei Pause und reduzierter Bewegung still; Schalter in den Einstellungen.
- Tests `Nj419Test`, Vorschau `Nj419ShotTest` (→ `app/build/nj-shots/419/`). Liedsuche, SponsorBlock und Schreiben in Dateien nur auf dem Gerät prüfbar.

## NJ Video 4.18.0

- **„Wohin schickst du es?“** (Entwurf „ج“, Idee aus LibreGet): `NjCompress.kt` neu – Ziele E-Mail 25 MB, schnelle Nachricht 16 MB, Platz sparen (halbe Größe, mind. 2 MB), eigene MB. `NjSizeTarget.plan` rechnet Video-Bitrate (94 % des Ziels minus 128 kbit/s Ton) und Höhe (1080/720/480/360/240, nie über der Quelle) aus Dauer und Ziel; zu groß geraten → ein zweiter Lauf mit 72 % Bitrate. Kopie in `Video/Komprimiert/`, Original bleibt.
- **Pinterest-Pinnwand** (Entwurf „ب“): `NjPinterest` (öffentliche BoardResource/BoardFeedResource wie yt-dlp, `pin.it` wird aufgelöst, höchstens 500 Pins; Bilder `orig`, Videos beste MP4 aus `video_list`, nur HLS/Einbettung → yt-dlp), Galerie `NjPinActivity` (3 Spalten, alle gewählt, Antippen wählt ab, „✓ الكل“/„لا شيء“), Speichern nach `Bilder/NJ Video/<Pinnwand>` mit Fortschritt + Benachrichtigung. Erkennung `NjSmartLink.PinBoard` auf der Startseite.
- **TikTok ohne Wasserzeichen** (Entwurf „أ“): `NjTikTok.CLEAN_FORMAT` schließt `format_note*=watermark`/`download_addr` aus; grüne Marke „✓ بدون علامة مائية“ im Vorschaubild der Downloads, Fertig-Meldung „نظيف بدون علامة“.
- **Direktziele im Teilen-Menü** (Entwurf „ب“): `NjDirectShare` (dynamische, langlebige Shortcuts + `<share-target>` in `nj_shortcuts.xml`, goldene Symbole „NJ ▶“/„NJ ♪“), Bestätigung „⬇ بدأ التنزيل في NJ Video · فيديو“.
- **Weiter nach dem Neustart** (Entwurf „أ“): `DownloaderV2.enqueueFromBackup` merkt unterbrochene Aufgaben (`NjBootResume`), `NjResumeReceiver` (BOOT_COMPLETED) → `NjResumeWorker` (mit Netz, 20 s Verzögerung) startet sie neu (`--continue`), Benachrichtigung „🔄 نكمل N تنزيلات توقفت“ mit Fortschritt, „إيقاف مؤقت“ und „عرض“.
- Tests `Nj418Test`, Vorschau `Nj418ShotTest` (→ `app/build/nj-shots/418/`). Pinterest, TikTok, Teilen-Menü und Neustart nur auf dem Gerät prüfbar.

## NJ Video 4.17.0

- **Beitragstext** (Entwurf „ب“, Idee aus Vidate): `NjCaption` (NjDl417.kt) speichert Beschreibung + Hashtags (yt-dlp `description`/`tags`, Hashtags aus dem Text, sonst Schlagwörter als #Wort) nach jedem Download in `filesDir/nj_captions/<md5(Pfad)>.json` (Hook in `DownloadUtil.insertInfoIntoDownloadHistory`). In ملفاتي Knopf „📝 النص“ (Raster) bzw. Symbol (Liste) → Blatt `NjCaptionSheet`: Alles / nur Text / nur # / einzelne Hashtags, „أعد النشر مع ذكر صاحبه“ (Datei + Text + „📹 المصدر: @konto“), Schalter „automatisch kopieren“.
- **Browser mit schnellen Seiten** (Entwurf „أ“, Idee aus Snaptube): Kachel „🌐 المتصفح“ in الأدوات → `NjWebActivity.openHome` mit Compose-Startseite `NjBrowserHome` (Suche/Adresse, 4×2-Raster: 7 Seiten + eigener Platz „＋ أضف“, zuletzt besucht `NjSites`). „🏠“ in der Leiste zurück zur Startseite.
- **Player** (Entwurf „أ“): Chips „⚡ تخطّي الصمت“ (`skipSilenceEnabled`) und „🔒 قفل“, Karte mit drei Schaltern (`NjPlayToolsCard`). **Touch-Sperre** `NjTouchLock`: nur Video + Schloss, Entsperren 2 s gedrückt halten (goldener Ring), Zurück gesperrt. **Werbung überspringen** (`NjSponsor`, nur YouTube): SponsorBlock-API mit SHA-256-Präfix (k-Anonymität), Kategorien sponsor/selfpromo/interaction, nur wenn die Datei so lang ist wie das Original (sonst wurde sie gekürzt), grüne Marken unter der Zeitleiste, Hinweis mit „تراجع“; automatisch aus → Knopf „تخطَّ الإعلان“.
- Datenschutzseite: SponsorBlock ergänzt. Tests `Nj417Test`, Vorschau `Nj417ShotTest` (→ `app/build/nj-shots/417/`).

## NJ Video 4.16.0

- **„كلمة من نورس“ erweitert** (Wunsch des Nutzers): 48 tägliche Worte je Sprache, eigene Worte für Morgen (5–11 Uhr) und Abend (ab 18 Uhr), Freitag, letzte zehn Ramadan-Nächte, Muttertag (ar 21. März, de/en 2. Sonntag im Mai – `nj_note_mother_day`), Schulbeginn (1.–7. Sept.), Winter-/Sommeranfang. Auswahl in `NjNote.setFor` (Test `Nj416Test`).
- **Worte merken ♡/❤** mit Liste „كلماتي المحفوظة“; **„✨ ما الجديد“** in der Profilkarte öffnet die Tour erneut.
- **Wort als Bild teilen** (Entwurf „أ · ليلي ذهبي“): `NjNoteCard` (NjNoteShare.kt) zeichnet 1080×1920 – Nachtblau, Goldrahmen, Foto `nj_share_face.webp` (Kopf + Schultern aus `photo_hq.png`, Medaillenring/Flagge entfernt), Wort, Unterschrift, „NJ Video“.
- **Einfacher Modus** (Entwurf „أ“, für ältere Menschen): `NjEasy.kt` – Startseite mit großem Feld, „نزّل فيديو“ / „نزّل صوت فقط“ (fügt kopierten Link selbst ein) und „ملفاتي“; Leiste nur Start · ملفاتي · Einstellungen (`GlassBottomBar(large = true)`); Schalter unter Einstellungen → المظهر واللغة, große Taste zurück oben in den Einstellungen. Alles ohne Scrollen (Test `NjHome43ShotTest.easyAr/De`).
- Wort „أناشيد“ überall ersetzt (Wunsch des Nutzers).

## NJ Video 4.15.2

- „كلمة من نورس“: Überschrift entfernt (Nutzer: der Name steht schon in der Unterschrift), nur ein feines goldenes „❝“. Überschrift nicht wieder einfügen.

## NJ Video 4.15.1

- **„كلمة من نورس“ in die Einstellungen verschoben** (Wunsch des Nutzers, Stelle rot markiert): unter den 8 Bereichen (`NjNawrasNote(showUpdate = false)`, etwas kompakter); Startseite wieder ohne Scrollen.
- **Update in der Profilkarte direkt:** Taste zeigt „جارٍ البحث…“ / „✓ لديك أحدث إصدار“ / „حدّث الآن“ / Prozent, lädt mit `NjUpdate.downloadAndInstall` und öffnet die Installation – kein Toast, kein Dialog.

## NJ Video 4.15.0

- **„كلمة من نورس“** (Wunsch des Nutzers: „كلمة راقية متجددة مع صورة لي وكلمة موجهة للمستخدم“): Karte `NjNawrasNote` (NjNote.kt) auf der Startseite unter „تنزيل متقدم“ – Foto mit Goldring, 24 Botschaften je Sprache (`nj_note_msgs`), täglich wechselnd (`NjNote.indexFor`), Antippen zeigt die nächste, Unterschrift „— نورس جسري“ / „— Nawras Jessri“.
- **Update leichter finden und installieren:** in der Karte Version + „ابحث عن تحديث“ mit Ergebnis direkt in der Karte (✓ neueste Version / ✨ حدّث إلى … بضغطة زر / Fehler → Website). Goldene Update-Karte lädt jetzt direkt mit Fortschrittsbalken und Prozent (`NjUpdate.progress`, `downloadAndInstall`) und öffnet danach die Installation – kein Dialog mehr; bei Fehler fester APK-Link im Browser.
- **Tour mit eigener Bewegungsidee pro Seite** (`NjTourScenes.kt`, `TourScene`): Link fliegt ins Feld → Pfeil → Ring → Haken; Video ↔ Schallwellen; Lichtbahnen von Apps zum Teilen-Symbol; Status-Karten fächern auf; Schallplatte mit Tonarm und Noten; Filmstreifen mit Schere und GIF-Clip; Sonnenbogen mit Wolken und Regen; Konfetti; Geschenk mit Strahlen. Reduzierte Bewegung = ruhiges Standbild.
- Prüfung `NjHome43ShotTest.note415ar/de`, `NjTourShotTest`.

## NJ Video 4.14.1

- **Ohne Scrollen** (Wunsch des Nutzers mit markiertem Foto: „Symbole verkleinern, damit alles passt“): `NjToolPills` kompakter (Symbol 32/28 dp, min. 48 dp hoch, Abstand 8 dp, bis 3 Zeilen), Werkzeuge ohne Unterzeile im Kopf, kleinere Abschnittstitel `NjPillTitle`.
- **Einstellungen:** die 8 Bereiche als `NjToolPills` (2 Spalten) statt Liste; Zustandszeilen nur noch auf der Bereichsseite.
- **قوائمي:** intelligente Listen kompakt (Symbol 24 dp + Anzahl in einer Zeile, Name 2 Zeilen, ohne Streckung), „Alle Audios“ 42 dp.
- **ملفاتي:** Kacheln Verlauf/Favoriten/Papierkorb kleiner (Symbol 30 dp).
- Prüfung `p414a/b` erweitert um Einstellungen und Dateien.

## NJ Video 4.14.0

- **Werkzeuge als Glasleisten** (`NjToolPills`, Wunsch des Nutzers – Foto vom Gerät zeigte Löcher „3 + 2 / 3 + 1“ und viel Scrollen): zwei Spalten, Symbol neben dem Namen, bei ungerader Zahl die erste (wichtigste) Leiste über die ganze Breite mit Unterzeile; Schrift gemeinsam verkleinert, bis das längste Wort passt (Messung + Schätzung 0,66 em/Zeichen), Symbol 32 dp ab Schrift 1,15.
- **قوائمي kompakter:** Untertitel einzeilig und kürzer, „Alle Audios“ kleiner, intelligente Listen gleich hoch mit großzügiger Zeilenhöhe (17 sp schnitt „لم تسمعها“ ab), Wiedergabelisten als Leisten `PlaylistPill` statt großer Bildkacheln (ebenfalls ohne Loch), Hinweiskarten schmaler.
- Prüfung `NjHome43ShotTest.p414a/b` (360/330 dp, Schrift 1,0/1,15/1,3), `NjMusicShotTest.libraryLarge`.

## NJ Video 4.13.1

- **Startseite ohne Bereich „التنزيلات“** (Wunsch des Nutzers – hat eigenen Tab ملفاتي): Titel, `NjLiveProgress` und `NjRecentStrip` entfernt; laufende Downloads zeigen Himmelskarte (Chip) und schwebende Kapsel. Speicher-Warnkarte bleibt.
- **Werkzeuge auf dem Gerät des Nutzers** (Wörter wurden mitten im Wort getrennt: „موسيقا/ي“, „الاستودي/و“): `NjTileGrid` wählt die Spaltenzahl nach der echten Breite (`BoxWithConstraints`, min. 70 dp × Schriftfaktor, höchstens 4), misst das längste Wort aller Namen mit `rememberTextMeasurer` und verkleinert die Schrift gemeinsam (bis 9 sp), Kacheln einer Reihe gleich hoch (`IntrinsicSize.Min`).
- Website: neue Handybilder (`s_link*`, `s_downloads*`, `s_home`) im aktuellen Aussehen (Test `NjHome43ShotTest.site*`). Prüfung `tools4131a/b` (360/320 dp, Schrift 1,0/1,15/1,3).

## NJ Video 4.13.0

- **Weniger Scrollen auch in Werkzeuge, Einstellungen und ملفاتي** (Wunsch des Nutzers, gleiche Idee wie 4.12.0):
  - Werkzeuge: `NjTileGrid(showSub = false)`, 4 Kacheln pro Reihe (3 ab Schrift 1,15), Namen mit normalem Zweizeilen-Umbruch, kompakter Kopf; Kachelname „محادثة واتساب“ (`nj_wachat_tile`).
  - Einstellungen: Update-Knopf in `NjProfileCard(onUpdate)` statt eigener Karte, Suche hinter der Lupe neben dem Titel, alle 8 Bereiche in einer Karte, Zeilen einzeilig/kompakter.
  - ملفاتي: Verlauf · Favoriten · Papierkorb (mit Zahl) als eine Reihe `NjFilesTile`, kleinere Leer-Karte.
- **Korrektur `NjAutoText`:** prüft jetzt, ob die letzte sichtbare Zeile das Textende erreicht (mit `maxLines` blieb `lineCount` ≤ 1 → Text wurde still abgeschnitten, z. B. „قصص“ statt „قصص إنستغرام“).
- Prüfung `NjHome43ShotTest.fold413` (360×740, Schrift 1,0/1,3).

## NJ Video 4.12.0

- **Weniger Scrollen auf der Startseite** (Entwurf „ب“ + Chips aus „أ“, vom Nutzer gewählt): `NjSkyCard(collapsed)` schrumpft mit Link zur schmalen Leiste (Foto, Gruß + Name, laufend/fehlgeschlagen, Wetter), Antippen öffnet sie; ohne Link unverändert. Karte wird nie höher.
- Download-Karte: Zusatzwege als Chips in einer Reihe (`NjOptChip`: WhatsApp-fertig/Hören, vorher anhören, später, Seiten-Videos), Kopf nur noch bei Listen, engere Abstände; Überschrift über dem Link-Feld nur bei geteiltem Link; Daten-Hinweis einzeilig und kürzer.
- Prüfung auf echter Handyhöhe 360×740 dp, Schrift 1,0 und 1,3: „تنزيل الآن“ und „التنزيلات“ ohne Scrollen sichtbar (Test `NjHome43ShotTest.fold412`).

## NJ Video 4.11.0

- **Formate nach Wahl** (`NjDl411.kt` → `NjFormats`): Audio MP3/M4A/OPUS/FLAC/WAV, Video MP4/MKV/Original (Einstellungen → Download), angehängt in `NjSmartDl.addOptions`.
- **Rettungsleiter** `NjRescueLadder`: je Aufgabe einmal pro Maßnahme – TLS (`--legacy-server-connect`), 403 (`--force-ipv4` + andere YouTube-Clients), 429 (25 s warten), Umpacken fehlgeschlagen (Einzelformat ohne Einbetten), Zeitüberschreitung (IPv4); danach wie bisher Ausweichformat + yt-dlp-Selbstheilung.
- **Studio „صوت الفيديو“** (`NjSoundSwapSheet`, NjStudio.kt): stumm, durch Lied ersetzen oder unterlegen (35 %), Bild ohne Neukodierung, Lied wird wiederholt.
- **Text markieren → „نزّل بـ NJ Video“** (`NjProcessTextActivity`, PROCESS_TEXT).
- **Android 16 Live-Update** (`NjLiveNotif`, ProgressStyle + Prozent-Chip in der Statusleiste, `POST_PROMOTED_NOTIFICATIONS`); ältere Versionen behalten die Glas-Benachrichtigung.
- **WhatsApp-Chat ohne Nummer speichern** (`NjWaChat`, Werkzeuge), **Status-Diagnose** in Einstellungen → Über (`NjStatusDiag`).
- WhatsApp-Status: Ordnersuche über mehrere Ebenen, Speichern mit Ausweichordner + MediaStore, ehrliche Meldungen. Tour ohne Scrollen, Abkürzungen von der Startseite entfernt. Test `Nj411Test`.

## NJ Video 4.10.0

- **Bebilderte Tour** (`NjOnboarding.kt` neu, Wunsch des Nutzers): 9 Glas-Folien mit Motion – Begrüßung mit Foto (goldener Lichtring, Funken, „فكرة وتطوير“ + Name), Link einfügen, Video/Ton, von überall, Status & Storys, Musik, Werkzeuge, Himmelskarte, „Alles bereit“.
  Bühne mit schwebendem Glas-Symbol und kreisenden Chips, Parallaxe beim Wischen, gestaffelt einfliegende Punkte, Hintergrundfarbe folgt der Seite, Fortschritt in Segmenten; reduzierte Bewegung respektiert.
- Erscheint bei der Erstinstallation **und nach jedem Update** – dann mit „Neu in Version …“ vorneweg (ersetzt den Dialog „Was ist neu“). Erneut über Einstellungen → Über → „شاهد جولة التطبيق مجدداً“.
- Textkorrekturen (bidi: „وAndroid Auto“, „وGIF“, „مشاركة ← NJ Video:“). Vorschau-Test `NjTourShotTest` (ar/de/en, hell/dunkel, Schrift 1,3, Update-Variante).

## NJ Video 4.9.6

- **Download-Motor aktualisiert:** youtubedl-android 0.17.3 → 0.18.1 (Vorschlag aus dem ersten Monatscheck `nj-upstream.yml`): bringt **QuickJS** (`libqjs.so`, wird automatisch mit `--js-runtimes quickjs:` an yt-dlp übergeben – YouTube braucht seit Ende 2025 eine JS-Laufzeit), neueres Python und FFmpeg. APK pro Architektur ca. +20 MB.

## NJ Video 4.9.5

- Korrektur zu 4.9.4: Begrüßung zeigt den Namen wieder („يا نورس“ wurde auf dem Gerät abgeschnitten) – Name jetzt in eigener Zeile; die feine Wetterzeile (z. B. „غيومٌ هادئة …“) ist wieder da, Hinweis-Pille darunter wie zuvor

## NJ Video 4.9.4

- **Video/Audio-Tasten neu** (Entwurf „أ“ vom Nutzer): kompakte Glas-Tasten (62 dp statt ~175 dp), Symbol im Farbquadrat neben Text, feiner Farbschein – „التنزيلات“ ohne Scrollen sichtbar (`GlassBigButton`)
- Himmelskarte „أ“ niedriger: Wetter-Hinweis ersetzt die feine Zeile (keine eigene Zeile mehr), engere Abstände
- `NjSearch.recent()` sicher (runCatching)

## NJ Video 4.9.3

- Korrektur zu 4.9.2 (Nutzer: Karte wurde höher, Download-Knöpfe nur noch durch Scrollen erreichbar): Wetterbild + Temperatur jetzt in **festem Rahmen 118×54 dp** – Zahl (40 dp, wächst nicht mit der Systemschrift) liegt halb über dem schwebenden Bild; Begrüßung und Datum wieder einzeilig (verkleinern statt umbrechen). Kartenhöhe wie 4.9.1. Test `skyDrafts` jetzt auf 360 dp bei Schrift 1,0/1,15/1,3

## NJ Video 4.9.2

- Himmelskarte „أ“: Temperatur größer (50 sp) mit weichem Hochzählen + Feder beim Öffnen (`NjTempCount`), Wetterbild größer (96×60 dp) und schwebt sanft (`njFloat`), Animation läuft dauerhaft (außer bei reduzierter Bewegung/Energiesparen)
- `NjWxArtFrame` skaliert die Zeichnung mit der Feldhöhe (Wolken liefen im kleinen Feld über)

## NJ Video 4.9.1

- **Kleinere Himmelskarte** (Nutzer: „zu groß“, Entwurf „أ“ gewählt): Temperatur + Wetterbild klein neben der Begrüßung, eine Zeile Zustand · ↑↓ · Ort, Stundenleiste kompakt (Kurve 22 dp), bei großer Schrift Stunden hinter „🕐 الساعات القادمة“ – Karte weniger als halb so hoch, Link-Feld sofort sichtbar (`NjSkyPrefs.style`, Entwurf „ب“ bleibt für Vorschau)
- **Download-Knöpfe in der Benachrichtigung** (`NjQuickBar.kt`, Vorschlag 1): feste, leise Benachrichtigung „🎬 فيديو · 🎵 صوت · 📱 للحالة“ → `NjPasteActivity` liest den kopierten Link und lädt sofort; Schalter unter Einstellungen → Schnellzugriff, wird beim Start und vom täglichen Worker wiederhergestellt

## NJ Video 4.9.0 (mit Windows 1.12.0)

**Himmelskarte „أ+ج“ (Entwurf vom Nutzer)**
- Große Temperatur, Zustand · ↑Höchst ↓Tiefst, Ort · Alter; Himmel färbt sich nach dem Wetter (`njSkyColors`)
- Hinweis-Pille aus `NjWeather.hint` („☂️ Der Regen hört gegen 17:00 auf“, Frost, Hitze, Schnee, Gewitter)
- Stundenkurve `NjHourCurve` (jetzt + 4 Std., goldene Linie zeichnet sich ein, Regenbalken), bei großer Schrift zum Aufklappen
- Animationen laufen 12 s und stoppen dann; reduzierte Bewegung/Energiesparen wird beachtet (`NjMotion.kt`)
- Wochen- und Jahresstatistik entfernt (`NjRecap.kt`, `NjWeekly`, Wochen-Chip) – Wunsch des Nutzers

**Download-Helfer (`NjDl49.kt`, `NjDl49Ui.kt`)**
- Links werden gesäubert (si, fbclid, utm_*, igsh, mibextid …), gleicher Link läuft schon → Hinweis statt Doppel-Download
- Letzter Link bleibt 3 Tage im Feld; Speicherort beim ersten Download wählen (NJ-Ordner / Galerie / eigener Ordner), „Wo gespeichert?“
- Klarere Dateinamen (Kanal – Titel, optional), sauberes Teilen ohne Metadaten (Standard an)
- Schützen 🛡 (Aufräumen/Löschen überspringt), Papierkorb 30 Tage mit Wiederherstellen
- Quelle öffnen, erneut laden; Kopfhörer ab → Pause
- Fehler gesammelt: „Alle erneut versuchen“ (vorher yt-dlp aktualisieren, falls nötig), „Im Browser öffnen“
- Netzwächter: WLAN → mobile Daten während eines Downloads → fragen bzw. im Hintergrund bis WLAN pausieren
- In-App-Browser `NjWebActivity`: „⬇ Laden, was gezeigt wird“
- SponsorBlock-Schalter in den Einstellungen

**Bedienung**
- Schwebende Download-Kapsel `NjCapsule.kt` (Fortschritt, Tempo, nach Abschluss „▶ Abspielen ✓“)
- Player öffnet mit Zoom-Übergang (`animatedComposableZoom`)
- Einfache Updates (`NjUpdate.kt`): Update wird im WLAN vorab geladen, Benachrichtigung „bereit“, Karte „Jetzt installieren“ + „Was ist neu?“
- Tests `Nj490Test`

**Windows 1.12.0**
- Update mit einem Klick: still installieren und neu starten
- Links säubern, Doppel-Download verhindern, „Was ist neu?“ im Update-Hinweis

## NJ Video 4.8.0 (mit Windows 1.11.0)

- **Wetter-Hinweis am Morgen** (optional, Chip „🔔“ in der Himmelskarte bzw. Einstellungen): einmal täglich zur gewählten Zeit (6:30/7:30/8:30), nur bei Gewitter, Schnee, Regen (≥ 2 nasse Stunden), starker Kälte (≤ -3°) oder Hitze (≥ 32°) – `NjWxAlertWorker`, Kanal `nj_weather`, Knopf „Ausschalten“
- **Wetter im 2×2-Widget**: „☀️ 8° · Koblenz“ statt des Hinweises (nur wenn eingeschaltet und höchstens 6 h alt)
- **Offline**: letzter bekannter Wetterstand mit Alter („vor 3 Stunden“)
- Feinere deutsche und englische Begrüßungszeilen
- **Textprüfung** `NjTextAuditTest` (ar + de, Schrift 1,0/1,3/1,6): untere Leiste verkleinert statt „Meine …“ (wächst höchstens auf 115 %), Einstellungs-Zeilen zweizeilig, Himmelskarte: Datum/Zeile/Wetter vollständig, Kacheln zweizeilig
- **Schnellerer Start**: WorkManager-Einrichtung im Hintergrund, Koin-Protokoll nur Fehler; Profilbild als WebP (465 → 90 KB)
- Windows 1.11.0: Himmelskarte mit Begrüßung und Wetter für die eingegebene Stadt (`desktop/src/sky.js`)

## NJ Video 4.7.2

- Begrüßung abgeschnitten („ساء الخير“ statt „مساء الخير“, Nutzer-Screenshot): `NjAutoText` mit `softWrap = false` – auf manchen Geräten war die Box schmaler als die arabische Zeile, der Anfang wurde rechts abgeschnitten. Jetzt Umbruch + Zeilenzahl als Überlauf-Signal, Begrüßung notfalls zweizeilig (`fallbackLines = 2`). Test `NjAutoTextShotTest`

## NJ Video 4.7.1

- Begrüßung am Tag (11–16 Uhr): „نهارك سعيد“ statt „طاب يومك“ (Wunsch des Nutzers)

## NJ Video 4.7.0

**Wetter in der Himmelskarte** (Nutzer wählte Entwurf „أ“: Wetter an der Stelle der Sonne, „mit feiner Begrüßung passend zu Zeit und Zustand“)

- `NjWeather.kt`: Open-Meteo (kostenlos, ohne Schlüssel/Konto), Standort per `ACCESS_COARSE_LOCATION` (auf 0,1° ≈ 10 km gerundet), Ortsname über Android-Geocoder, Zwischenspeicher 30 Min. (offline letzter Stand), WMO-Codes → `Kind` (klar, leicht bewölkt, bewölkt, Nebel, Niesel, Regen, Schnee, Gewitter)
- `NjSkyCard`: Wetterfeld (Temperatur groß, Zustand · Ort) mit eigenem Canvas `NjWxArt` – Sonne/Mond, Wolken, fallende Tropfen, Schneeflocken, Blitz, Nebelstreifen; Himmel wird bei trübem Wetter grauer (`njSkyColors`); Wolken nie mehr über dem Text
- Feine Zeile unter der Begrüßung nach Zeit + Wetter (`NjWeather.mood`, 17 Texte), Begrüßungen „نهارك سعيد“ (ab 4.7.1) / „طابت ليلتك“
- Chip „📍 أظهر الطقس“ fragt einmal nach dem Standort (lange drücken = ausblenden), Antippen des Wetters → nächste 5 Stunden, Höchst/Tiefst, Quelle, „Wetter ausblenden“; Schalter in Einstellungen → Erscheinungsbild
- Datenschutzseite: Berechtigung + Open-Meteo ergänzt. Test `Nj470Test`

## NJ Video 4.6.0

**Himmelskarte** (Nutzer wählte Entwurf „أ · بطاقة السماء“ + alle vier Zusätze; Begrüßung stand unten)

- `NjSky.kt`: `NjSkyCard` ganz oben (ersetzt Kopfzeile + `NjGreetingBar` unten): Verlauf nach Tageszeit (`NjSkyPhase` Morgenröte/Tag/Abendrot/Nacht), pulsierende Sonne + ziehende Wolken bzw. Mond + funkelnde Sterne (Canvas, Endlos-Animation), Datum oder Anlass, Foto öffnet „Über“
- Chips nur bei Bedarf: kopierter Link (golden, antippen = einfügen, lange drücken = ausblenden – ersetzt die alte Hinweis-Karte), laufende Downloads, fehlgeschlagene → alle neu starten (`DownloaderV2.restart`), Name eintragen, „Deine Woche“
- Antippen → `NjWeekDialog` (Wochenrückblick jederzeit) mit Sprung zum Jahresrückblick
- `NjShortcutPrefs` + `NjShortcutPicker`: bis zu 4 Abkürzungen aus 10 wählbar (lange drücken oder „✏️ تخصيص“), `NjTileGrid(onLongClick)`
- `NjAutoText`: Kachelnamen werden verkleinert statt abgeschnitten („الاستو…“)
- `NjTitle.clean`: Zähler wie „540K views · 12K reactions |“ aus Titeln (Startseite, Verlauf)
- Test `Nj460Test`

## NJ Video 4.5.2

**Letzte Zeilen unter der Leiste** (Nutzer-Screenshots: Einstellungen „حول ومساعدة“, Meine Dateien, Werkzeuge abgeschnitten)

- `AppEntry`: Abstand unten fest 100 dp (166 mit Mini-Player) berücksichtigte weder die Navigationsleiste des Systems (3 Tasten) noch große Schrift. Jetzt wird die schwebende Leiste gemessen (`onSizeChanged`) → Abstand = echte Höhe + 20 dp (mindestens wie bisher)

## NJ Video 4.5.1

**Update-Suche repariert** (Nutzer: Suche nach Update in der App zeigt nichts an)

- `UpdateUtil.checkForUpdate`: Jeder Fehler der GitHub-API (z. B. Limit 60 Anfragen/Stunde pro IP – bei Mobilfunk mit geteilter IP schnell erreicht, oder HTTP-Fehlerseite) wurde still als „neueste Version“ gemeldet. Jetzt: Antwortcode geprüft, User-Agent gesetzt, Ersatzweg `latestFromWeb()` über die Weiterleitung `github.com/…/releases/latest` → `/releases/tag/vX.Y.Z` (ohne API-Limit), APK über den festen Link
- Scheitern beide Wege: Hinweis `nj_update_check_failed` + neueste APK im Browser (`njShowUpdateResult`) statt „لديك أحدث إصدار“
- Test: `Nj451Test` (Version aus Weiterleitung)

## NJ Video 4.5.0

**NJ Signature Edition** (Vorschläge aus ChatGPT, vom Nutzer gewählt: hell = „ج“ Glas verbessert, dunkel = „أ“ Signature Dark; neue untere Leiste)

- Untere Leiste: الرئيسية · ملفاتي · الأدوات · موسيقاي · الإعدادات. Neuer Tab „الأدوات“ (`NjToolsPage`, Route `NJ_TOOLS`): Aus Apps speichern (Status, Facebook-/Instagram-Storys, Abgleich), Erstellen (Studio, Musik), Ordnen & schützen (Tresor, Favoriten, Aufräumen, Speicher). Status-Seite bleibt erreichbar (Werkzeuge, Startseite, Widget, Benachrichtigung) – jetzt mit Zurück-Taste
- Startseite: Foto 52 dp öffnet „Über“, „تطوير نورس جسري“; Link einfügen zuerst; Abkürzungen (Status, Storys, Studio, Tresor) + „كل الأدوات“; Begrüßung nach unten zu „لك“; zuletzt geladen mit Dauer
- Signature Dark: tiefes Marineblau `#0B1526`/`#13284A` + Champagner-Gold `#F2C66D` statt Violett; hell: kräftigeres Glas (70 %), dunklerer Zweittext
- Kontrast: Text/Symbole auf goldenen Knöpfen marineblau statt weiß (WCAG)
- Vorschau: `NjHome43ShotTest` (home45/tools45/settings45, hell/dunkel, ar/de/en)

## NJ Video 4.4.0

**Downloads als Kacheln + Telegram-Kanäle** (Nutzer wählte Entwurf „أ“ mit Sortieren und Mehrfachauswahl; Fehlerbericht `t.me/Marodeutsch/10794` → „فشل التنزيل“)

- Verlauf (`NjHistoryPage`, `NjHistoryGrid.kt`): Raster mit 2 Spalten (große Vorschau, aus der Datei falls keine Online-Vorschau, Dauer, Typ 🎬/🎵/📚, Weiterschauen-Balken, Menü ⋮), Umschalter Raster/Liste (gemerkt)
- Sortieren: neueste, älteste, größte, Name, meist gespielt (`NjSort`, gemerkt)
- Mehrfachauswahl: lange drücken → mehrere wählen → alle auswählen, gemeinsam teilen (`ACTION_SEND_MULTIPLE`) oder löschen; Zurück beendet die Auswahl. `GlassCard(onLongClick)`
- Telegram (`NjRescue`): scheitert yt-dlp, liest NJ Video die öffentliche Einbettungsseite des Beitrags (`t.me/Kanal/Nr?embed=1`) – Video, Fotos und Sprachnachrichten/Audios (Endung nach Inhalt), sonst unsichtbarer Browser. Private Kanäle (`/c/…`) oder zu große Dateien → verständliche Meldung `NjError.Telegram` mit Lösung
- Qualitäten ergänzt: 480p, 2K (1440p) und 4K (2160p) neben 360/720/1080 (`NjQuality`, zwei Reihen im Qualitätsblatt)
- Audio-Erkennung vereinheitlicht (`AUDIO_REGEX`, `isAudioFile`): auch OGG/OGA (Telegram-Sprachnachrichten), FLAC, WAV, WMA, AMR, AIFF, M4B, MKA, WEBA – vorher erschienen sie als Video
- Tests: `NjRescueTest` (Telegram, Audio-Erkennung, Sortierung), Vorschau `NjHistoryShotTest`

## NJ Video 4.3.4

**In-App-Update repariert** (Nutzer: „يتوفر تحديث“ wird angezeigt, aber es aktualisiert nicht)

- `AppUpdater`: Installation wurde aus einem Hintergrund-Thread über einen ActivityResult-Launcher gestartet und scheiterte still → jetzt auf dem Hauptthread; fehlt die Erlaubnis „Unbekannte Apps installieren“, öffnet sich die Einstellung mit Hinweis und die Installation startet nach der Rückkehr
- `UpdateUtil.downloadApk`: Antwort wird geprüft, unbekannte Dateigröße (-1) bricht nicht mehr ab, Ersatz-Asset `NJ-Video.apk`/universal, eigener Client mit 60 s Timeout
- Scheitert etwas, lädt der Browser die neueste APK (`UpdateUtil.openInBrowser`, fester Link) – nie mehr „passiert nichts“

## NJ Video 4.3.3

**Threads/Instagram: unsichtbarer Browser als zweite Rettung** (Nutzer: Threads-Link scheitert weiterhin)

- `NjWebGrab` (NjRescue.kt): findet das direkte Lesen kein Video, öffnet NJ Video den Beitrag in einem unsichtbaren WebView (Desktop-Chrome-UA, JS, Weiterleitungen wie `/share/…`, Cookies) und liest `<video>`-Adresse, og:video bzw. die geladenen CDN-Videos (`NjFbMedia.classify`); bei reinen Bild-Beiträgen große Bilder. Max. 25 s
- Laden der Medien mit den Cookies des Browsers

## NJ Video 4.3.2

**Instagram- und Threads-Links laden zuverlässig** (Fehlerbericht des Nutzers: „غير مدعوم“ bei Threads, „فشل التنزيل“ bei Instagram-Beiträgen)

- `NjRescue.kt`: Scheitert yt-dlp bei Instagram oder Threads, lädt NJ Video die Medien selbst – Instagram über API (mit Anmeldung aus dem Story-Browser), GraphQL, Embed-Seite und Beitragsseite; Threads über die Beitragsseite (Teilen-Links `/share/…` werden aufgelöst). Videos → `Video/Instagram|Threads`, bei „Audio“ als MP3, Bilder/Karussells → „Bilder/NJ Video“
- Eingebunden in `DownloaderV2` (Infos lesen + Laden), Aufgabe wird als fertig markiert, Benachrichtigung zum Öffnen
- Ist der Nutzer im Story-Browser bei Instagram angemeldet, nutzt yt-dlp diese Anmeldung automatisch (`--cookies`, nur instagram.com)
- Tests: `NjRescueTest`; Erklärvideo mit Installation und erstem Start

## NJ Video 4.3.1

**Story-Browser und Komfort** (vom Nutzer gewählt: alle 8 Vorschläge)

- Facebook-Storys: Story-Liste (`/stories/`) per `FIT_JS` in zwei Spalten in Bildschirmbreite (Computer-Version zeigte abgeschnittene Reihen); läuft per MutationObserver weiter, Story-Ansicht unverändert. Instagram-Browser bekommt dasselbe Skript (dort ist die Story-Leiste rund und scrollbar – nichts abgeschnitten)
- Bleibt die Liste trotzdem abgeschnitten (`CUT_JS`), einmalig automatisch zur Handy-Version mit Hinweis
- „Alle Storys dieser Person laden“ (`grabAll`): speichert bis zu 30 Storys nacheinander, `NEXT_JS` (Knopf „Weiter“, Pfeiltaste, Tippen rechts), Abbruch bei anderer Person, doppelter Story oder „Stopp“
- Zähler „✓ N gespeichert“ mit „Anzeigen“ → Downloads (`NjBus.openDownloads`)
- Mehrere kopierte Links: Hinweis „N Links gefunden“ fügt alle ein (`nj_clipboard_found_many`)
- `NjAutoUpdate.afterAppUpdate`: erster Start nach einem Update → yt-dlp still aktualisieren (nach `YoutubeDL.init`)
- Texte: „بضغطة زر“ / „with one click“ / „mit einem Klick“
- Tests: `Nj431Test`; Videos jetzt 1080p

## NJ Video 4.3.0

**Neue Ordnung für Startseite und Einstellungen** (vom Nutzer gewählt: Entwurf „أ“ für beide, Abschnittsname „أدواتك الذكية“)

- Startseite (`NjHome43.kt`): Begrüßung → Link einfügen → Downloads (`NjLiveProgress` + `NjRecentStrip`, letzte 3 Dateien, „عرض الكل“) → „أدواتك الذكية“ (Raster 3×2: Status, Storys, Finden & laden, Meine Musik, Studio, Tresor) → „لك“
- Studio (`NjStudioPicker`): geladene Datei wählen → bekanntes Werkzeugblatt (MP3, Schneiden, Klingelton …)
- „Weitere Optionen“ ersetzt durch den Link „تنزيل متقدّم“
- Einstellungen (`NjSettings43.kt`): Profilkarte (Foto, Name änderbar, Version, Update-Zustand), Suche, 8 Bereiche mit Zustandszeile und eigener Seite; neuer Bereich „Klang & Musik“ (Klang, Equalizer, Videoton, Gebetszeit); Suche springt in den Bereich
- Fehlerbehebungen: Lied des Tages nur echte Lieder (`NjDaySong.isSong`, bereinigter Titel), Wochenrückblick ohne Nullwerte, „لك“ nur mit sichtbaren Karten
- Tests: `Nj420Test` erweitert, Vorschau `NjHome43ShotTest`

## NJ Video 4.2.0

**Großes Musik- und Komfort-Update** (vom Nutzer gewählt: Entwürfe 1, 2, 10 · Praktisch 1, 3, 5 · alle 10 Fehlerbehebungen · Bedienung 2, 3, 5, 6, 8, 9 · Persönlich 1, 2, 6, 7, 9, 10 · Extras 1, 2, 3, 5, 6, 8)

**Musik**
- `NjStream.kt`: „Vor dem Laden anhören“ (Suche, Abgleichen, Smart-Karte) – Titel `njstream:<url>`, yt-dlp löst die Audioadresse erst beim Abspielen auf (`ResolvingDataSource`, 2 h Cache, erneuter Versuch bei abgelaufener Adresse); „أعجبتني، نزّلها“ im Player
- `NjRadio`: Radio aus einem Lied (YouTube-Mix `RD<id>`, ohne Seed und > 15 Min.), „Radio laden“ legt eine Liste an und lädt nummeriert (`NjAutoList`)
- `NjSound.kt`/`NjSoundUi.kt`: Lautheit messen (ffmpeg ebur128, Cache `nj_loudness.json`) → Ziel −14 LUFS; `DynamicsProcessing` (5-Band-EQ, Kompressor, Begrenzer), Klangarten Normal/Klar/Bass/Kino, Nachtmodus, Raumklang über den System-Spatializer (Dolby Atmos bei Samsung u. a.) bzw. `Virtualizer`
- Lückenlos + weiche Übergänge (Ausblenden/Einblenden, nicht zwischen Titeln desselben Albums – `NjAlbum`); echtes überlappendes Überblenden mit zwei Playern ist nicht umgesetzt
- Stille am Anfang/Ende entfernen (`silenceremove` als ffmpeg-Nachbearbeitung)

**Praktisch & Extras**
- Unterordner automatisch (Musik nach Künstler, Video nach Webseite, `NJ_SMART_SUBFOLDERS`, nicht bei eigener Vorlage mit „/“ und Playlists)
- `NjExtras42.kt`: MP3 aus Video (Standbild als Cover, in den Verlauf), Cover in HD speichern (eingebettet, maxresdefault), leise Videos lauter (`LoudnessEnhancer`, Ziel −16 LUFS, max. +12 dB), Speicherwarnung (< 1 GB, Karte + Hinweis beim Download-Start), „Weiterschauen“-Balken auf Download-Karten (`NjWatched`), Startanimation < 1 s (`NjSplash`)
- Klingelton und Cover speichern im Werkzeugblatt des Musik-Players

**Bedienung & Persönlich**
- Fortschritt live auf der Startseite (`NjLiveProgress`), kein Sprung mehr zu Downloads; Ladeplatzhalter (Shimmer); Cover „fliegt“ herein (Feder-Animation), Doppeltipp = Lieblingslied mit Herz; Mini-Player nach oben wischen; Farben des Mini-Players folgen dem Cover; kluges Zurück (Eingabe leeren, zweimal zum Verlassen)
- `NjPersonal.kt`: Lied des Tages, Wochenrückblick am Freitag, „Willkommen zurück“ nach ≥ 7 Tagen, Musik zur Gebetszeit leiser (MWL, Ort aus der Zeitzone, aus = Standard), Name in Benachrichtigungen (`NjGreeting.personal`)

**Fehlerbehebungen**
- SD-Karte (Medien zuerst verschieben), Hilfe für Hintergrundbetrieb je Hersteller (`NjBackgroundHelp`), Listen bis 500 Titel (3 parallel), `--trim-filenames 90`, Schutz vor doppeltem Tippen (`isDuplicateTap`), yt-dlp-Sicherung + Wiederherstellung (`NjYtdlpGuard`), Coil-Bildspeicher begrenzt (RGB565 bei wenig RAM), AutoMirrored-Symbole für RTL, Fehlerprotokoll im Problembericht (`NjErrorLog`)
- Android 14 „Teilzugriff auf Medien“: betrifft die App nicht (keine READ_MEDIA-Berechtigung, Status über SAF)
- Tests `Nj420Test`

## NJ Video 4.1.2

**Fehlerbehebung** (Meldung des Nutzers: Anghami-Playlist wurde nach dem Playlist-Namen gesucht)
- Anghami liefert für Playlists kein schema.org-`track` → Rückfall auf `og:title` („… playlist | Play on Anghami“) als einzelnes Lied
- Neu in `NjMatch.generic`: Listen-Seiten erkennen (`isListPage`: /playlist/, /album/, og:type, Titel) und Lieder lesen über `listFrom` (App-Zustand `application/json` inkl. Angular-`&q;`, Lied-Links `/song/…` + `/artist/…`, `music:song`-Angaben), bei Anghami zusätzlich die öffentliche Web-Schnittstelle
- Keine Lieder lesbar → leere Liste mit eigener Meldung (`nj_match_list_unreadable`) statt Suche nach dem Listennamen; `cleanName` entfernt „playlist | Play“
- Test `NjMatchTest.anghamiPlaylist`

## NJ Video 4.1.1

**Fehlerbehebung** (Meldung des Nutzers: kein Abspielen nach dem Download)
- „Sauberes MP3“ kürzt den Titel (`--replace-in-metadata`, z. B. „| …“, „(Official Video)“) → die Suche nach dem Originaltitel in `FileUtil.scanFileToMediaLibraryPostDownload` fand die Datei nicht → `Completed(null)`, kein Abspielen-Knopf, kein Eintrag im Verlauf/„قوائمي“
- Neu: `FileUtil.snapshot` vor dem Download + `newFilesPostDownload` als Ersatz (neue Dateien ohne Vorschaubild/Untertitel/Teil-Dateien, bei mehreren bevorzugt die zum Titel passende)
- Test `NjFindFileTest`

## NJ Video 4.1.0

**Neu: Mit ausgeschaltetem Bildschirm hören** (vom Nutzer aus der Ideenliste gewählt)
- Video-Player: Knopf „Mit ausgeschaltetem Bildschirm hören“ übergibt das Video an `NjMusicService` (ab aktueller Stelle), der Video-Player wird freigegeben und der Musik-Player öffnet sich (Sperrbildschirm-/Benachrichtigungs-Steuerung, Schlaf-Timer, Tempo)
- Kein Umwandeln in MP3 nötig

## NJ Video 4.0.0

**Großes Update – „fehlerfrei, poliert, startklar“** (Wunsch des Nutzers: alles umsetzen, was für 4.0 vorgeschlagen wurde)

**Phase 1 – Prüfen & reparieren**
- Code-Prüfung von `ui/page/nj`: 10 Fehler behoben (Abschnitt-Regler, Listen laden im Player, abgelaufener Schlaf-Timer, Liedende bei Wiederholung, Statistik bei Wiederholung, smarte Listen aktualisieren sich, Restzeit tickt, Lieblingslieder-Name je Sprache, Abschnitt auch bei mehreren Links, Statistik räumt gelöschte Dateien auf)
- Zurück-Taste im Story-Browser (`OnBackPressedCallback` statt `onBackPressed`, nötig mit `enableOnBackInvokedCallback`)
- `compileSdk`/`targetSdk` 36 (Android 16); alle 15 Berechtigungen geprüft und auf der Datenschutzseite erklärt
- **„Problem melden“** (`NjReport.kt`): Über-Seite und Absturzbildschirm – Gerät, Version, letzte 3 Fehler; der Nutzer sendet selbst

**Phase 2 – Feinschliff**
- Seal-Seiten (erweiterte Einstellungen, Formate, Netzwerk, Verlauf klassisch) im Glas-Design (`NjSealSkin`)
- **Suche in den Einstellungen** (`njSettingsIndex`, springt zum Abschnitt oder öffnet die Seal-Seite)
- **Einführung** mit 3 Seiten bei der Erstinstallation (`NjOnboarding.kt`, statt „Was ist neu“)
- Letzte 5 unübersetzte Seal-Texte übersetzt; Prüfung großer Schrift und Hell/Dunkel per Screenshot-Test `NjPolishShotTest`

**Neue Funktionen**
- **Video-Player** (`NjVideoPlus.kt`): Vollbild (Querformat bei breiten Videos), Bild-im-Bild (Knopf + automatisch ab Android 12), Doppeltipp ±10 s, Wischen rechts Lautstärke / links Helligkeit, Zoom mit zwei Fingern, Untertitel ein/aus, Größe, Umriss oder dunkler Kasten
- **Lernmodus** (`NjLessons.kt`): Filter „Lernen“ im Verlauf, Kurse je Kanal mit Fortschritt und „Weiterlernen“ (gesehen = über 90 %)
- **Dein Jahr mit NJ Video** (`NjRecap.kt`): nur lokal; Karte unter „قوائمي“ im Dezember/Januar, Eintrag in den Einstellungen; Teilen als Text
- **Sicherung** enthält jetzt Musiklisten, Hör-Statistik und weitere Einstellungen (Version 2, abwärtskompatibel)
- Datenschutzseite `docs/privacy.html` (ar/de/en) + Eintrag in der App

## NJ Video 3.7.0

**Neu** (Wunsch des Nutzers – Ideen 1, 2, 3, 4 und 7 aus der Ideenliste; Gestaltung im bestehenden Glas-Design)
- **❤️ Lieblingslieder** (`NjFavSongs`, feste Liste `fav`): Herz im Player (Feder-Animation), Kachel in Rosé mit Herz unter „قوائمي“, auch in Android Auto
- **✨ Intelligente Listen** (`NjSmart`): Meistgehört (ab 2× gehört), Neu hinzugefügt (50 neueste), Länger nicht gehört (> 30 Tage bzw. nie, ohne die 10 neuesten); Hör-Statistik `NjPlays` (filesDir/nj_plays.json, zählt ab 30 s Hören); drei Farbkacheln unter „قوائمي“ und Ordner in Android Auto
- **🌙 Schlaf-Timer** (`NjSleep`): 15/30/45/60 Min. oder Liedende (`MEDIA_ITEM_TRANSITION_REASON_AUTO` → anhalten); letzte 12 s werden leise; Pille mit Restzeit im Player
- **🎶 Sanfter Übergang** (`NjFade`): Aus/3/6/10 s, Ende aus- und Anfang einblenden (weiche Kurve, im Dienst-Ticker alle 200 ms) – kein echtes Überblenden zweier Lieder (bräuchte zwei Player)
- **✂️ Abschnitt wählen** (`NjClipPicker.kt`): Vorschaubild, Bereichsregler über die Videolänge (yt-dlp-Infos), Länge des Abschnitts, ±5-s-Tasten, Eingabe von Hand; jetzt auch für Audio (`enqueueAudio(…, clip)`)
- Idee 5 (Lied erkennen wie Shazam) noch offen: braucht einen Erkennungsdienst mit Schlüssel (ShazamKit/ACRCloud/AudD) – Entscheidung des Nutzers

## NJ Video 3.6.3

**Verbessert – „Abgleichen & laden“** (Wunsch des Nutzers)
- **Besser lesen**: zweiter Versuch mit Vorschau-Abrufer-Kennung (`facebookexternalhit`) für Seiten, die sonst nur eine leere App liefern; `<title>`-Rückfall; Titel-Muster „… by … on Apple Music“, „استمع إلى … من … على أنغامي“, „- Single/EP“; `music:duration`
- **Apple Music**: Link auf ein Lied im Album (`?i=`) lädt nur dieses Lied statt des ganzen Albums
- **Genauer suchen**: unter 70 % zweite Suche („Titel Künstler audio“), Ergebnisse zusammengeführt
- **Quadratisches Album-Cover**: YouTube-Vorschaubild mittig zugeschnitten (`NjSmartDl.SQUARE_COVER`, lokal mit yt-dlp + FFmpeg geprüft); Cover/Metadaten bei Abgleich immer, auch wenn „Sauberes MP3“ aus ist
- **Unsicherer Treffer** (< 60 %): Hinweis und andere Versionen gleich geöffnet
- **Listen**: Lied antippen → andere Version wählen; schon Geladenes wird übersprungen (auch beim Einzellied)
- **Lesen fehlgeschlagen**: „Erneut versuchen“ oder Liednamen eingeben („Künstler - Titel“) → normaler Abgleich

## NJ Video 3.6.2

**Behoben**
- **Absturz bei Anghami-/Spotify-Links** (Meldung des Nutzers, Android 17): Android (ICU-Regex) kennt den Schalter `(?U)` nicht → `PatternSyntaxException` beim Laden von `NjMatch` → Startseite stürzte ab, sobald ein Musik-Link erkannt wurde. Wortgrenzen jetzt mit `(?<![\p{L}\p{N}])…(?![\p{L}\p{N}])`; Test `noJavaOnlyRegexFlags` verhindert `(?U)` künftig

## NJ Video 3.6.1

**Behoben**
- **Widget lädt sofort, auch bei geschlossener App**: Beim Kaltstart über Widget/Teilen/Kachel gab es keine Compose-Oberfläche, die Snapshot-Änderungen meldet – der Download-Planer (`snapshotFlow` in `DownloaderV2`) bekam nach dem Lesen der Video-Infos nichts mehr mit und der Download blieb stehen, bis die App geöffnet wurde. Neu: `NjSnapshotWake` meldet Änderungen selbst (Test `NjSnapshotWakeTest`)

## NJ Video 3.6.0

**Neu** (Phase 2 + 3 der 17 Ideen – Entwürfe vom Nutzer an Claude delegiert)
- **Musik-Player** (`NjMusicPlayer.kt`, Entwurf 1أ): Liedtext läuft synchron mit (LRCLIB bzw. `.lrc` neben der Datei, Zwischenspeicher), Zeile antippen springt dorthin; Umschalter Liedtext/Cover; Farbverlauf aus dem Cover; Tempo und A–B-Schleife
- **Karaoke** (Entwurf ج): Wörter färben sich golden im Takt, nächste Zeile darunter
- **Wiedergabe im Hintergrund** (`NjMusicService`, media3 `MediaLibraryService`): Steuerung in der Benachrichtigung, Mini-Player über der unteren Leiste, letzte Warteschlange wird wiederhergestellt
- **Tab „Meine Listen“** (`NjLibraryPage.kt`, 5. Taste der unteren Leiste): alle Audiodateien, eigene Wiedergabelisten (anlegen, umbenennen, löschen, Lieder hinzufügen/verschieben); in Downloads „Zur Liste hinzufügen“
- **Equalizer** (`NjEq`): Normal, Bass, klare Stimme, Höhen, Auto, Eigene – abschaltbar
- **Fahrmodus** mit großen Knöpfen (Bildschirm bleibt an) und **Android Auto** (Bibliothek: alle Lieder + Listen)
- **Player-Widget** 4×2 (`nj_wg_player.xml`, Entwurf 5أ): Cover, Titel, aktuelle Liedzeile, Zurück/Abspielen/Weiter
- **Abgleichen & laden** (`NjMatch.kt`, Entwürfe 3أ + 3ج): Link aus Spotify, Anghami, Apple Music, Deezer, Tidal … → Titel/Künstler/Dauer lesen → passende öffentliche Version suchen (Bewertung Titel/Künstler/Dauer) → MP3 mit Cover und Metadaten; ganze Listen mit „Alle laden“ und Nummerierung
- **Instagram-Highlights** (`NjIgHighlights.kt`, Entwurf 4أ): im Instagram-Browser „⭐ Highlights“ → Konto, Story-Blasen, Raster, einzeln oder „Alle speichern“

## NJ Video 3.5.0

**Neu** (Phase 1 der 17 Ideen – Entwürfe vom Nutzer an Claude delegiert: „wähle das Edelste, Modernste, Praktischste“)
- **Suchen und laden ohne Link** (`NjSearch.kt`, Entwurf 2أ): Text ohne Link im Eingabefeld → YouTube-Suche per yt-dlp (`ytsearch12:`), Ergebnisliste mit Bild, Dauer, Kanal und Knöpfen 🎬 Video / 🎵 Audio; letzte Suchen als Chips; Tastatur mit Suchtaste
- **📱 Bereit für WhatsApp** (`NjDownloads.enqueueWhatsApp`): Sortierung `res:720,vcodec:h264,acodec:aac,ext:mp4:m4a`
- **🚗 Fürs Auto & Hören** (`enqueueListen`): MP3 ~128 kbit/s im Unterordner „NJ Listen“
- **🔎 Alle Videos dieser Seite** (`NjPageVideos.kt`): nur für normale Webseiten; Liste mit Häkchen, „Alle auswählen“
- **Sauberes MP3** (`NjSmartDl`): Cover einbetten, Metadaten, Titel ohne „(Official Video)“/„[HD]“/„| Lyrics“, „Künstler - Titel“ aufgeteilt
- **Nummerierung** von Playlists: `%(playlist_index)02d - ` (nur bei Playlist-Einträgen)
- **Automatisch fortsetzen**: `--retries/--fragment-retries 10`, bei Netzfehler Warten auf Netz und Neustart (max. 5×); Formatfehler → einmal `-f b/bv*+ba`; sonst Selbstheilung aus 3.4.0
- Einstellungen: drei neue Schalter (Sauberes MP3, Playlists nummerieren, Automatisch fortsetzen)

## NJ Video 3.4.2

**Neu** (Wunsch des Nutzers – aus ChatGPT-Entwürfen Nr. 6 → Variante ohne Flagge, „1“ gewählt)
- **Neues App-Symbol**: goldenes Glas-Design mit Foto, Download-Knopf, „NJ“ und „Nawras Jessri“ – ohne Deutschlandflagge (wirkte wie eine Sprachlern-App), ohne Berufsbezeichnung.
  Quelle `tools/promo-video/icon_source.png`, Erzeugung `icon_make.py` + `icon_apply.py` (Android adaptiv: Inhalt 68 dp mittig, Hintergrund `#0E2A55`; Windows/Website/Erweiterung mit Goldrahmen)

**Behoben**
- **Widget lud nicht mehr**: Das unsichtbare Fenster schloss sich vor dem Einreihen (seit der „Schon geladen?“-Prüfung asynchron) → der Vordergrund-Dienst startete im Hintergrund, was Android 12+ verbietet → Absturz ohne Meldung. Jetzt schließt es erst, wenn der Dienst läuft; `DownloadService.startForeground` stürzt nicht mehr ab
- **Später laden**: Worker wartet, bis die Downloads fertig sind (Prozess bleibt aktiv)

## NJ Video 3.4.1

**Geändert** (Wunsch des Nutzers – Entwurf „ج“ aus 3 Vorschlägen gewählt)
- **Status-Seite mit vier Mappen** (`NjStatusTabs.kt`): Glasleiste WhatsApp · Facebook · Instagram · Gespeichert mit gleitendem, leuchtendem Anzeiger in der Plattformfarbe (Feder-Animation), Plattform-Zeichen als Vektoren (Canvas)
- **WhatsApp Business** ohne eigene Mappe: Status beider Apps erscheinen zusammen; ist Business zusätzlich installiert, dezenter Hinweis „Auch Business-Status anzeigen“
- **Facebook/Instagram**: eigene Mappe mit Logo, 3 Schritten, Knopf in Plattformfarbe und den zuletzt gespeicherten Storys (`NjStatuses.stories`: Videos aus `Video/Facebook|Instagram`, Fotos über MediaStore „… Story …“); die großen Karten oben entfallen
- **Gespeichert** zeigt alles: WhatsApp-Status + Facebook- und Instagram-Storys (`NjStatuses.allSaved`)
- Vorschau: Test `NjStatusTabsShotTest`

## NJ Video 3.4.0

**Neu** (vom Nutzer aus drei Ideenlisten gewählt)
- **yt-dlp aktualisiert sich selbst** (`NjAuto.kt`, `NjAutoUpdate`): täglich im WLAN per WorkManager; scheitert ein Download (Outdated/Bot/Unknown/Unsupported), wird yt-dlp aktualisiert (höchstens 1× pro Stunde) und der Download einmal neu gestartet (`DownloaderV2`)
- **Später laden** (`NjLater`): „⏰ Später“ auf der Download-Karte → im WLAN oder ab 23 Uhr; Warteliste auf der Downloads-Seite (sofort laden / entfernen)
- **Instagram-Storys**: gleicher Browser wie Facebook (`NjFbStoriesActivity` mit `EXTRA_IG`, Anmeldung über Cookie `sessionid`), Karte auf der Status-Seite, Story-Links auf der Startseite (`NjSmartLink.IgStory`), Speicherort `Video/Instagram`
- **Glas-Benachrichtigung** beim Laden (`nj_notif_progress.xml`, `NjNotif`): Titel, Prozent, ⚡ Tempo · ⏱ Restzeit · 📦 Größe, Verlaufsbalken Gold→Türkis
- **Begrüßung** nach Tageszeit, optional mit Vornamen (`NjGreetingBar`), **Anlass-Designs** Ramadan, Eid al-Fitr, Eid al-Adha (Umm al-Qura) und Neujahr – abschaltbar
- **Gewohnheiten pro Webseite** (`NjHabits`): nach ≥ 3 Downloads mit ≥ 70 % Audio bzw. Video wird das vorgeschlagen; Hinweis auf sparsame Qualität bei mobilen Daten (`NjDataSaver`)
- **Dankeskarte** im „Was ist neu“-Dialog bei großen Versionen (x.y.0), **Botschafter-Abzeichen 🏅** nach 3× „NJ Video teilen“

**Behoben**
- Status-Viewer: Knöpfe „حفظ/مشاركة/نشر“ zerfielen bei großer Schrift in Einzelbuchstaben → `GlassPrimaryButton(stacked = true)` mit automatisch kleinerer Schrift (Test `NjButtonTextTest`)

## NJ Video 3.3.4

**Verbessert** (Wunsch des Nutzers: „besser und einfacher“ – aus Entwürfen „Start + Story-Liste“ gewählt)
- **Facebook-Stories**: Startbildschirm (`FbIntro` in `NjFbStories.kt`) mit Facebook-Logo, 3 nummerierten Schritten, großem Knopf „Bei Facebook anmelden“, Hinweis „Anmeldung bleibt auf dem Handy“ und Ausweg „Computer-Version“ – erscheint nur ohne Anmeldung, die Seite lädt erst nach dem Tippen
- Nach erfolgreicher Anmeldung (Cookie `c_user`) öffnet sich automatisch die Story-Liste (`NjFbLogin.storiesUrl`) bzw. der geteilte Story-Link; neuer Knopf „📚 Stories“ in der Kopfzeile

**Aus 3.3.3**


**Behoben**
- **Facebook-Stories – grauer Bildschirm** (Screenshot des Nutzers: Fläche einheitlich RGB 127 = weiße Seite unter halbtransparentem Dialog-Hintergrund, Dialog selbst unsichtbar):
  Browser nicht mehr per Compose `AndroidView` eingebettet, sondern klassisch im `LinearLayout` (WebView mit Gewicht 1, Kopf/Fuß als `ComposeView`);
  `WebChromeClient` mit Ladebalken, Fehlermeldung bei `onReceivedError`, Header `X-Requested-With` abgeschaltet (`androidx.webkit` 1.12.1),
  Schalter „Computer-Version“ (Desktop-UA, www.facebook.com), `shouldOverrideUrlLoading` lässt about:/data:/blob: durch, Zustand bei Drehung erhalten.
  Test `NjFbLayoutTest` prüft den Platz für den Browser.

**Aus 3.3.2**

**Behoben**
- **Facebook-Stories – Anmeldung**: Nutzer konnte sich nicht anmelden. Jetzt: ohne Cookie `c_user` direkt `m.facebook.com/login/?next=…`, Hinweis + Knopf „Anmelden“ statt Download-Knopf (`NjFbLogin`);
  User-Agent wie Chrome für Android (ohne `wv`, sonst zeigt Facebook nur „App öffnen“); `fb://`/`intent://`/`market://` werden abgefangen (`browser_fallback_url` wird geladen);
  Download-Knopf überdeckt die Seite nicht mehr (unter dem Browser statt darüber), Tastatur schiebt die Seite hoch (`adjustResize`, `imePadding`); Cookies werden nach jedem Laden gespeichert.

**Aus 3.3.1**

**Geändert** (Wunsch des Nutzers – Glas-Widget mit Foto aus 3.3.0 gefiel nicht; Entwürfe vorab gezeigt, Stil „Liquid Glass“ gewählt)
- **Haupt-Widget 2×2 „Liquid Glass“** (`nj_widget.xml`, `nj_wg_glass.xml`, `NjWidgetState` in `NjWidget.kt`): klares Glas mit Lichtrand, Umschalter Video|Audio (Broadcast `WIDGET_MODE`, gespeichert in `nj_wg_mode`), Knopf „Einfügen & laden“; beim Download Fortschrittsring + Prozent, „Anzeigen“ (Downloads-Tab) und „Abbrechen“ (`WIDGET_CANCEL` → `DownloaderV2.cancel`)
- **Einzel-Widgets 1×1**: Video, Audio und neu Status (`NjStatusPasteWidgetProvider`), Layout `nj_wg_single.xml`, Linien-Symbole `nj_wg_ic_*`; beim Download Ring um das Symbol
- Texte in App-Sprache (LocaleManager ab API 33, sonst Einstellung), sonst Gerätesprache; Aktualisierung bei `LOCALE_CHANGED` und Sprachwechsel in der App
- Foto-Widget, `nj_widget_photo.png` und alte Widget-Layouts `nj_widget_video/audio.xml` entfernt
- Release-Seite, Webseite und README zeigen nur die neueste Version (ältere Releases bleiben Entwürfe)

**Aus 3.3.0**

**Neu**
- **Neues Haupt-Widget** (`nj_widget.xml`, `NjWidgetState` in `NjWidget.kt`): Glas-Optik (hell/dunkel über `values-night`), Foto des Entwicklers (`nj_widget_photo.png`), großer Knopf „Einfügen & laden“, Audio, Status; zeigt laufende Downloads mit Fortschritt und danach das letzte Video mit ▶
- **Facebook-Stories** (`NjFbStories.kt`): eingebauter Browser (Anmeldung bleibt auf dem Gerät), erkennt Video/Ton/Bild der gezeigten Story, fügt DASH-Bild und -Ton mit FFmpeg zusammen; Zugang über Seite Status und Story-Links auf der Startseite (yt-dlp unterstützt Stories nicht)

**Aus 3.2.0**

**Neu**
- **In deiner Sprache hören** (Player, nur Video): Untertitel in Arabisch/Deutsch/Englisch (Datei daneben oder per yt-dlp, bei YouTube auch automatisch übersetzt) werden synchron mit der Android-Sprachausgabe vorgelesen; Originalton auf 22 %, Sprechtempo passt sich an (`NjDub.kt`, Test `NjDubTest`)
- **Teilen mit einem Tipp**: Teilen-Ziele „NJ · Video“, „NJ · Audio MP3“, „NJ · Für Status“ (`NjShareVideoActivity` usw.) – laden ohne die App zu öffnen; „Für Status“ schneidet nach dem Download automatisch in 60-s-Teile und meldet „An WhatsApp senden“
- **Schwebende Download-Blase** (optional, Einstellungen → Schnell herunterladen): antippen = kopierten Link laden, lange drücken = Video/Audio/Status, auf ✕ ziehen = aus (`NjBubble.kt`, Recht „Über anderen Apps einblenden“)
- **App-Verknüpfungen** (lange auf das Symbol): kopierten Link als Video/MP3 laden, WhatsApp-Status
- **Fertig-Benachrichtigung** mit Knöpfen WhatsApp · Für Status · Abspielen (`NjQuick.completionActions`)
- **„Schon geladen!“**: Startseite fragt „Öffnen oder erneut laden?“, Schnellwege überspringen bereits geladene Links
- **Akku-Schutz**: bei „Akku schwach“ ohne Ladegerät Downloads pausieren, beim Anschließen fortsetzen (`NjBatteryGuard`)

**Hinweis**: Kachel „NJ“ in den Schnelleinstellungen und Widgets gab es schon – jetzt in den Einstellungen erklärt.

**Aus 3.1.0**

**Neu**
- **Eine smarte Download-Taste**: Sobald ein Link da ist, zeigt die Startseite eine Karte mit erkannter Linkart, Umschalter Video/Audio, Vorschlag (z. B. „Video MP4 · 720p“) und „Jetzt herunterladen“; „Ändern“ öffnet die bisherige Auswahl. Ohne Link bleiben die Tasten Video/Audio.
- **Klare Fehlermeldungen** in den Downloads: Ursache + nächster Schritt (Internet, privat, Altersgrenze, blockiert, gelöscht, Land, nicht unterstützt, Speicher, Berechtigung, veraltet) und „Download-Werkzeug aktualisieren und erneut versuchen“ (`NjErrors.kt`)
- **Tresor-Sicherung**: verschlüsselte Datei `*.njvault` (AES-256-CTR, PBKDF2, Passwortprüfung per HMAC) speichern und wiederherstellen; Hinweis, dass Tresor-Dateien beim Löschen der App verloren gehen (`NjVaultBackup.kt`)
- **NJ Video teilen**: Link senden, kopieren oder QR-Code zur Webseite zeigen (Einstellungen → Mehr)
- **Anonyme Nutzungszählung** nur nach Zustimmung (einmalige Frage, abschaltbar): keine Kennung, nur Zähler pro Tag/Monat/Version/Sprache; Auswertung unter https://nawrasjessri.github.io/NJ-Video/stats.html (`NjStats.kt`)

**Geändert**
- README und Store-Texte (fastlane, ar/de/en) zeigen NJ Video; Seal-README als `SEAL-README.md` mit Quellenangabe erhalten
- Zustimmungstext angepasst (keine persönlichen Daten; anonyme Zählung nur mit Zustimmung)

**Aus 3.0.2**

**Entfernt (nach Rückmeldung)**
- Status-Studio (Vorlagen für Anlässe) und Text-Sticker

**Bleibt aus 3.0**: Für Status teilen, Foto aus Video, Tempo, Live-Hintergrund, smarter Link

**Aus 3.0.1**

**Behoben**
- **Für Status teilen**: Teile haben jetzt genau die gewählte Länge (29,8 / 59,8 / 89,8 s) – vorher konnte der erste Teil länger werden, weil FFmpeg nur an Schlüsselbildern teilt (`-segment_time_delta`)

**Windows 1.5** bringt Status-Studio, Vorlagen, Text-Sticker, Für Status teilen, Tempo und den smarten Link auch auf den PC.

**Aus 3.0.0**

**Neu**
- **Status-Studio** (Status-Seite → „Status-Studio“ oder ✨ bei einem Video): eigener Text (Schrift Cairo) auf Foto, Video oder Farbverlauf, Farbe, Textfeld, Position, Größe; Ergebnis im Format 9:16 (Video bis 60 s mit unscharfem Rand)
- **Vorlagen für Anlässe**: Freitag, Ramadan, Eid al-Fitr, Eid al-Adha, islamisches Neujahr, Morgen/Abend/Nacht, Dank – passende Vorlagen werden nach Hidschri-Kalender (Umm al-Qura), Wochentag und Uhrzeit zuerst vorgeschlagen („✨ Heute“)
- **Text-Sticker**: Text wird zum animierten WhatsApp-Sticker (Kontur oder Blase) im NJ-Video-Paket
- **Für Status teilen**: Video in Teile mit 30/60/90 s schneiden, „Alle an WhatsApp senden“
- **Foto aus Video**: genaues Einzelbild (Schieberegler, Bild für Bild) in voller Auflösung, auch als Sticker oder in den Tresor
- **Tempo** 0,5×–2× (Tonhöhe bleibt) für Video und Audio
- **Video als Live-Hintergrund** (5–30 s, stumm, auf Bildschirmformat zugeschnitten)
- **Smarter Link** auf der Startseite: erkennt Playlist, Audio-Link, Kurzvideo, Beitrag oder Video und bietet „Smart laden“ an

**Aus 2.9.1**

**Behoben / verbessert**
- **„Was ist neu“** folgt jetzt immer der tatsächlichen App-Sprache von Android (auch wenn sie in den System-Einstellungen gewählt wurde); die eigene Kopie dient nur noch als Ersatz auf älteren Android-Versionen
- **WhatsApp-Status automatisch speichern**: Die Statusseite zeigt den letzten Lauf im Hintergrund (Uhrzeit, gefunden, gespeichert oder Fehler/fehlender Ordnerzugriff) und bietet „Im Hintergrund erlauben (Akku)“ an, wenn die Akku-Optimierung die App bremst
- Hintergrundprüfung robuster (Fehler werden abgefangen und protokolliert, Widget wird trotzdem aktualisiert)

**Aus 2.9.0**

**Neu**
- **Privater Tresor** (Einstellungen → Privater Tresor, ✨ → „In den Tresor“, auch aus der Status-Vorschau): Dateien im app-eigenen Speicher, unsichtbar für Galerie und andere Apps, Zugang mit Fingerabdruck oder PIN, sperrt beim Verlassen
- **Intelligent aufräumen** (Einstellungen): Duplikate (gleicher Inhalt), Reste/Cache, große Dateien, seit 3 Monaten unveränderte Dateien, Verlauf ohne Dateien – ab Android 11 in den Papierkorb (30 Tage wiederherstellbar)
- **WhatsApp-Status automatisch speichern** (etwa alle 15 Minuten, auch bei geschlossener App) und neues **Widget „WhatsApp-Status“** mit den neuesten Status und „Alle speichern“
- **Bilder aus Beiträgen** (Instagram, Facebook, X, Threads, Pinterest): Schaltfläche erscheint beim Einfügen eines solchen Links
- **Automatische Untertitel** in Arabisch/Deutsch/Englisch (bei Bedarf automatisch übersetzt)
- **Datensparmodus**: bei mobilen Daten wird 360p vorgeschlagen (auch beim Widget)
- **Untere Leiste mit 4 Tasten**; Favoriten als Karte unter „Downloads“

**Aus 2.8.1**

- **WhatsApp-Status**: Filter Alle · Fotos · Videos („Alle speichern“ speichert nur die gefilterten)
- **Favoriten** wieder als Tab; Hörbibliothek und PC-Verbindung entfernt (nach Rückmeldung)
- **Widget**: liest die Zwischenablage zuverlässiger (Wiederholung, falls Android sie verzögert freigibt)
- **Behoben**: „Was ist neu“ und die Zustimmungsseite erschienen bei älteren Android-Versionen kurz in der Gerätesprache statt in der App-Sprache
- Bleibt: Klingelton-Werkstatt (✨ → „Klingelton“)

**Aus 2.8.0 / 2.7**

- **Neues App-Symbol**: hochwertige Medaille mit Foto, „NJ“, Name und goldenem Download-Abzeichen
- Neues Foto auch in der App („Über die App“, „Was ist neu“, Zustimmungsseite)

**Aus 2.7.1**


- **Behoben:** „Was ist neu“ erschien nach dem Update auf 2.7.0 nicht (wegen der neuen Zustimmungsseite) – jetzt erscheint es zuverlässig, auch bei der Erstinstallation
- **Neu gestaltet:** „Was ist neu“ als ganze Glas-Seite mit den Höhepunkten (WhatsApp-Status mit Fotos und Videos, eigene Sticker, Werkzeuge, Tonverbesserung, Schnellkachel), Schaltfläche „WhatsApp-Status jetzt ausprobieren“ und Gruß des Entwicklers

**Aus 2.7.0**


**Neu**
- **WhatsApp-Status** (neuer Tab „Status“): Status von WhatsApp und WhatsApp Business ansehen, einzeln oder alle speichern, teilen oder erneut posten – einmaliger Ordnerzugriff, nur für den privaten Gebrauch
- **Werkzeuge für jede Datei** (✨ im Verlauf):
  - Ausschnitt schneiden (Video, Audio, GIF oder Sticker)
  - **Animierte WhatsApp-Sticker** – gesammelt im eigenen Paket „NJ Video“, ab 3 Stickern direkt zu WhatsApp hinzufügen
  - **Ton verbessern**: Rauschen entfernen, Lautstärke angleichen, Sprache verstärken – mit Vorher/Nachher-Vergleich
  - **Sprachnachricht** für WhatsApp (Opus/OGG)
  - **Titelbild** in hoher Qualität unter Bilder/NJ Video speichern
- **Kachel „NJ laden“** in den Schnelleinstellungen: kopierten Link mit einem Tipp herunterladen
- **Nutzungsbedingungen & Datenschutz**: einmalige Bestätigung beim Start, Datenschutzseite unter „Über die App“

Das Original bleibt bei allen Werkzeugen unverändert.

**Aus 2.6.4**

- **Sicherheit:** Nach 5 falschen PIN-Versuchen wird die Eingabe gesperrt (30 s, danach länger)
- **Datenschutz:** Automatische Android-Sicherung deaktiviert – Cookies und PIN bleiben auf dem Handy

**Aus 2.6.3**

- **Englisch** als App-Sprache wählbar (zusätzlich zu Arabisch und Deutsch)
- Neu: **NJ Video für Windows** – Link auf der Seite „Über die App“:
  https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Setup.exe

**Aus 2.6.2**

- Seite „Über die App“: Name, „Idee & Entwicklung“ und Version (ohne Berufsbezeichnung)

**Aus 2.6.1**

**Neu**
- **„Was ist neu“ nach jedem Update**: Beim ersten Start nach einer Aktualisierung zeigt die App einmal, was neu, geändert oder behoben wurde – automatisch in der Sprache des Geräts (Arabisch, Deutsch oder Englisch), mit einem Gruß des Entwicklers

**Aus 2.6.0**
- Abschnitt wiederholen (A–B), Fortsetzen an der letzten Stelle, Zeitlimit im Kindermodus, Sicherung & Wiederherstellung

Für die meisten Handys: Datei mit **arm64-v8a** herunterladen.

**Haftungsausschluss:** NJ Video ist ein privates Werkzeug für den persönlichen Gebrauch. Jede Nutzerin und jeder Nutzer ist selbst dafür verantwortlich, nur Inhalte herunterzuladen, für die sie oder er die nötigen Rechte besitzt. Der Entwickler übernimmt keine Haftung für eine rechtswidrige Nutzung der App.

NJ Video – für die Familie. Basiert auf Seal (GPLv3), Quellcode in diesem Repository.
