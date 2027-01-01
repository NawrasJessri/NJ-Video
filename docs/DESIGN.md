# NJ Video – Design, Oberfläche, Videos, Website

Aus `CLAUDE.md` hierher verschoben (Dezember 2026), Wortlaut unverändert, in der ursprünglichen Reihenfolge.
Bei Widersprüchen gilt die höhere Versionsnummer. Vor jeder Änderung an Seiten, Widgets, Videos, Website oder Bildern lesen.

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

## Website (GitHub Pages)
- **Regel des Nutzers:** Bei jedem Update Website (Funktionen, Bilder, Texte ar/de/en) und QR-Codes mitziehen
  (QR `docs/assets/qr.png` + `nj_qr_site.png` zeigen fest auf https://nawrasjessri.github.io/NJ-Video/ – nur prüfen) und dem Nutzer am Ende
  den direkten Download-Link zum Kopieren geben: https://github.com/NawrasJessri/NJ-Video/releases/latest/download/NJ-Video.apk
- Quelle: `docs/index.html` (ar/de/en, Glas-Design) mit Bildern in `docs/assets/`.
- Pages veröffentlicht derzeit aus dem Hauptordner: nach jeder Änderung `python3 tools/site/sync_root.py` ausführen
  (erzeugt `index.html` im Hauptordner). Adresse: https://nawrasjessri.github.io/NJ-Video/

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

## Seit Windows 1.6.0
- Erklärvideo: `render.js … --lang=de` erzeugt die deutsche Fassung (Texte in `DE` in video.html, bei neuer Version Szene 6 ergänzen);
  Titelbilder: `node tools/promo-video/cover.js <datei>.png wide|tall ar|de`.

## Seit 3.3.0
- Widgets seit 3.3.1 „Liquid Glass“ (vom Nutzer aus 3 Entwürfen gewählt – Entwürfe immer vorher zeigen):
  2×2 `nj_widget.xml` (Umschalter Video|Audio, „Einfügen & laden“, Ring + Anzeigen/Abbrechen) und 1×1 `nj_wg_single.xml`
  (`NjVideo/Audio/StatusPasteWidgetProvider`), alles in `NjWidgetState` (NjWidget.kt), Texte in App-/Gerätesprache.
  Glas-Widget mit Foto (3.3.0) und 2×2-Farbkacheln gefielen nicht – nicht erneut vorschlagen. Vorschau: Test `NjWidgetShotTest`.

## Seit 3.4.0 / Windows 1.7.0
- `GlassPrimaryButton(stacked = true)`: Symbol über Text, Schrift passt sich an (gegen zerfallene Buchstaben bei großer Schrift).
- 3.4.1: Status-Seite mit vier Mappen (`NjStatusTabs.kt`, Entwurf „ج“ vom Nutzer gewählt): WhatsApp (inkl. Business, keine eigene Mappe – Wunsch des Nutzers) · Facebook · Instagram · Gespeichert.
  Gleitender Glas-Anzeiger in Plattformfarbe, Zeichen als Vektoren. Nutzer wünscht „8K-Qualität“: in der App nur Vektoren/Compose (auflösungsunabhängig), keine großen Bitmaps.

## Seit 3.5.0 / Windows 1.8.0 (17 Ideen, Phase 1)
- Entwürfe der 17 Ideen: Nutzer hat die Wahl an Claude delegiert → 1أ(+ج Karaoke), 2أ, 3أ(+ج für Listen), 4أ, 5أ, untere Leiste mit 5. Taste „قوائمي“.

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
- Website seit 4.3.0 im dunklen Aurora-Design „أ“ mit Videokarte aus „ج“ (vom Nutzer gewählt): Hero mit 3 Handys (`assets/s_*.jpg`), Videokarte
  (`assets/NJ-Video-Guide-16x9.mp4` + `-9x16.mp4`, Poster `guide-poster.jpg` – Ausnahme von „mp4 nicht committen“, komprimiert crf 30), Bento-Karten, „Alle Funktionen“ zum Aufklappen.
  Neue Funktionen als Karte im `#feat`-Raster (neueste zuerst, Badge `new`). Bei neuem Erklärvideo die Web-Fassungen neu komprimieren.
- Website seit Dezember 2026 (v2) nach Entwurf „أ“: schwarz mit Goldschein + feinem Raster, großes Medaillenfoto in der Mitte (`assets/medal.webp` aus `photo_hq.png`, damit die Burg gut sichtbar ist),
  darunter „فكرة وتطوير“ + Name, Überschrift „نزّل أي فيديو بضغطة زر واحدة“ („بلمسة“ gefällt dem Nutzer nicht – en „with one click“, de „mit einem Klick“). Handybilder je Sprache `s_*-de/-en.jpg`. `sync_root.py` schreibt auch `srcset` um.
- Erklärvideo-Intro (full.html, vom Nutzer gewählt: Variante 4): zuerst „الشرح الكامل للتطبيق“ → „NJ Video“ → Foto mit goldenem Lichtring + Funken → „فكرة وتطوير“ + Name (öffnet sich aus der Mitte mit Lichtblitz). Nicht mit dem Namen beginnen.
- Videos werden seit Dezember 2026 in 1080p gerendert (`render.js` Standard `--scale=1.5`, crf 17); Bilder in `shots/full*/` in 1080 px Breite.

## Seit 4.3.2
- Großes Erklärvideo `full.html` beginnt nach dem Intro mit „ابدأ هنا“: Installation (QR → Laden → Erlauben → Öffnen) und erster Start (`shots/full*/onboard.jpg`).

## Seit 4.4.0
- Verlauf nach Entwurf „أ“ (`NjHistoryGrid.kt`): Raster 2 Spalten/Liste (`NjHistoryPrefs`), `NjSort` (neueste, älteste, größte, Name, meist gespielt), Mehrfachauswahl (lange drücken → teilen `njShareMany`/löschen), `GlassCard(onLongClick)`, Vorschau aus der Datei `NjLocalThumb`. Vorschau-Test `NjHistoryShotTest`.

## Seit 4.5.0 (NJ Signature Edition)
- Vorschläge aus ChatGPT (Master-Prompt des Nutzers, Prompt-Datei `tools/ideen/chatgpt-prompt-identitaet.md`): Nutzer wählte hell = „ج“ (Glas verbessert), dunkel = „أ“ Signature Dark (`#0B1526`/`#13284A`, Champagner `#F2C66D`), neue Leiste الرئيسية · ملفاتي · الأدوات · موسيقاي · الإعدادات.
- Tab „الأدوات“ `NjToolsPage.kt` (Route `NJ_TOOLS`, `NjTileGrid`), Status nur noch als Seite mit Zurück-Taste (`NjStatusPage(onBack)`), Startseite: `NjHomeShortcuts` (4) + „كل الأدوات“, Begrüßung unten.
- `GlassPrimaryButton`: auf Gold marineblauer Text (WCAG), im Dunkeln Champagner-Gold/helleres Blau. Vorschau `NjHome43ShotTest` (home45/tools45).
- Website + Windows 1.10.0 ebenfalls Signature: Website dunkel Nachtblau/Champagner (Standard), hell Glas „ج“ – folgt `prefers-color-scheme`, Knopf 🌙/☀️ in der Kopfzeile (`data-theme`, localStorage `nj_site_theme`); Farben nur über Variablen in `:root`. Windows: `:root.dark`-Token in `style.css`, Gold mit marineblauer Schrift (`--onGold`), kein Violett.
- 4.5.2: `barPadding` in AppEntry = gemessene Höhe der Leiste (+ Mini-Player) + 20 dp – nie wieder fester Wert (letzte Zeilen lagen unter der Leiste bei 3-Tasten-Navigation/großer Schrift).

## Seit 4.6.0
- Startseite oben `NjSkyCard` (NjSky.kt, Entwurf „أ“ vom Nutzer): Himmel nach Tageszeit, Chips (kopierter Link ersetzt alte Hinweis-Karte, laufend, fehlgeschlagen → alle erneut, Name, Woche), Antippen → `NjWeekDialog`. Begrüßung nicht wieder nach unten verschieben.

## Seit 4.7.0
- 4.7.2: Bei arabischem Text **nie `softWrap = false`** für schrumpfende Texte – schnitt auf Geräten den Wortanfang ab („ساء الخير“). `NjAutoText` nutzt Umbruch + `lineCount` (Test `NjAutoTextShotTest`).

## Seit 4.3.1
- Videos: in DE-Fassungen `.name` nur bei arabischem Text auf rtl setzen (sonst „Jessri Nawras“); `motion.js` setzt `dir` je nach Schrift. Intro von video.html: Erklärung → NJ Video → Foto → „فكرة وتطوير“ → Name.

## Seit 4.8.0 / Windows 1.11.0
- **Textprüfung vor jedem Release (Regel):** `./gradlew testGenericDebugUnitTest --tests "*NjTextAuditTest*" -PnoSplits` → `app/build/nj-shots/text-audit-ar.txt`/`-de.txt` (abgeschnittene Texte bei Schrift 1,0/1,3/1,6; `didOverflowWidth` ist unter Robolectric unbrauchbar). Einzelne [H]-Zeilen aus dem Verkleinern von `NjAutoText` sind harmlos – Bilder `audit_*` prüfen.
- Untere Leiste: Beschriftung wächst höchstens auf 115 % Schrift und verkleinert sich (`NjAutoText`) – nie wieder Ellipsis.

## Seit 4.9.0 / Windows 1.12.0
- Himmelskarte „أ+ج“ (`NjSky.kt`): große Temperatur, Hinweis-Pille `NjWeather.hint` (Regen hört auf/beginnt, Frost, Hitze …), Stundenkurve `NjHourCurve` (bei großer Schrift aufklappbar), Himmel nach Wetter; Animation 12 s, dann still. `NjMotion.kt` (Federn, `forcedReduced` für Tests, reduzierte Bewegung).
- 4.9.1: Himmelskarte kompakt (Entwurf „أ“ vom Nutzer, alte große Karte war „zu groß“): `NjSkyPrefs.style()` = "a" (Wetter im Kopf, eine Infozeile, kompakte Stundenleiste); „ب“ nur noch für Vorschau (`forcedStyle`, Test `skyDrafts`). Karte nicht wieder vergrößern.
  4.9.3: Wetterbild + Zahl in festem Rahmen 118×54 dp (Zahl in dp, nicht sp), Begrüßung einzeilig – **Karte darf nie höher werden** (Nutzer). Prüfen mit `skyDrafts` (360 dp, Schrift bis 1,3).
  4.9.4: Video/Audio-Tasten (`GlassBigButton`) kompakt als Glas-Tasten 62 dp (Entwurf „أ“ vom Nutzer, alte große Kacheln wirkten „altmodisch“) – nicht wieder vergrößern; 4.9.5: Name der Begrüßung in eigener Zeile (wurde abgeschnitten), feine Wetterzeile bleibt immer sichtbar (Nutzer).
  `NjQuickBar.kt`: feste Benachrichtigung „🎬 فيديو · 🎵 صوت · 📱 للحالة“ → `NjPasteActivity` (Schalter unter Schnellzugriff, Wiederherstellung in App.onCreate + NjAutoUpdate-Worker).
- Store-Paket (Dezember 2026): `node tools/stores/store_shots.js` → fastlane `images/` (icon, featureGraphic.jpg, 8 phoneScreenshots je Sprache, Signature-Design);
  Anleitung `tools/stores/paket-anleitung-ar.md`. Kein Antrag bei IzzyOnDroid (Richtlinie lehnt mit KI geschriebenen Code ab, Stand 01.01.2027). Kein Google Play (Downloader-Richtlinie). **Kein Spenden-/Unterstützen-Knopf** (Wunsch des Nutzers).

## Seit 4.10.0
- Tour `NjOnboardingScreen(whatsNewVersion)` (NjOnboarding.kt): Erstinstallation (nach Zustimmung) und **nach jedem Update** (ersetzt `NjWhatsNewDialog`, erste Folie = `nj_whats_new_body`). Neue Funktionen → eigene Folie in `featurePages` (Texte `nj_tour_*`).
  Vorschau `NjTourShotTest` → `app/build/nj-shots/tour/`. In arabischen Texten kein „و“ direkt vor lateinischen Wörtern (bidi: „وAndroid Auto“ wird zu „Android Autoو“).
- Erklärvideo-Tempo: `render.js … --html=full.html --q=pace=0.78` (≈168 s statt 206 s, Wunsch „nicht langsam“). Facebook-Beitragsbild: `node tools/promo-video/fbpost.js <out>.png 2` (2160×2700, `fbpost.html`).

## Seit 4.12.0
- Weniger Scrollen (Wunsch des Nutzers, Entwurf „ب“ + Chips aus „أ“): `NjSkyCard(collapsed = urls.isNotEmpty())` → schmale Leiste, Antippen öffnet; Download-Optionen als `NjOptChip`-Reihe. Prüfen mit `NjHome43ShotTest.fold412` (360×740, Schrift 1,0/1,3) – „تنزيل الآن“ + „التنزيلات“ müssen ohne Scrollen sichtbar sein.
- 4.13.0: Gleiches Prinzip für Werkzeuge (4 Kacheln/Reihe, 3 bei großer Schrift, ohne Unterzeile), Einstellungen (Update in der Profilkarte, Suche hinter Lupe, eine Karte) und ملفاتي (Verlauf/Favoriten/Papierkorb in einer Reihe). Test `fold413`.
  Kachelnamen in schmalen Rastern mit normalem `Text(maxLines = 2)` – `NjAutoText` misst Arabisch unter Robolectric unzuverlässig (Namen wurden still abgeschnitten).
- 4.13.1: Startseite ohne Downloads-Bereich (eigener Tab, Wunsch des Nutzers – nicht wieder einfügen). `NjTileGrid` misst die Namen auf dem Gerät (`rememberTextMeasurer`) und wählt Spalten nach Breite – auf echten Geräten mit großer Anzeigegröße brachen Wörter mitten im Wort. Website-Bilder: Test `NjHome43ShotTest.site*` → `docs/assets/s_*.jpg` (600×1290).
- 4.14.0: Werkzeuge als Glasleisten in 2 Spalten (`NjToolPills`, ungerade → erste Leiste breit) statt Kachelraster; قوائمي mit `PlaylistPill`, gleich hohen intelligenten Listen. **Grundsatz (Nutzer): keine Löcher in Rastern, kein Wortbruch, möglichst ohne Scrollen** – immer auch schmal/große Anzeige prüfen (330 dp, Schrift 1,3: `p414b`).
- 4.14.1: Einstellungen-Bereiche ebenfalls als `NjToolPills`; Leisten/Symbole kompakter, intelligente Listen ohne Streckung. Nutzer prüft auf großer Anzeigegröße – Ziel: jede Hauptseite ohne Scrollen.

## Seit 4.15.0
- „كلمة من نورس“ (`NjNote.kt`, `NjNawrasNote`) seit 4.15.1 **in den Einstellungen** (seit 4.20.1 oben über den Bereichen) (`showUpdate = false`) – **nicht auf der Startseite** (Nutzer: Startseite ohne Scrollen): Foto + täglich wechselnde Botschaft (`nj_note_msgs`, 24 je Sprache – neue Botschaften dort ergänzen, ar/de/en gleich viele), Unterschrift (seit 4.15.2 **ohne Überschrift** „كلمة من نورس“ – Name steht schon in der Unterschrift), Version + Update-Suche mit Ergebnis in der Karte.

## Seit 4.16.0
- „كلمة من نورس“: Wortgruppen `NjNote.setFor` (Anlass > Muttertag `nj_note_mother_day` > Schulbeginn > Winter/Sommer > Freitag > Morgen/Abend > täglich 48), gemerkte Worte (♡), Teilen als Bild `NjNoteCard` (NjNoteShare.kt, Entwurf „أ“, Foto `nj_share_face.webp` = Kopf+Schultern ohne Medaillenring/Flagge – Nutzer: Foto nie falsch beschnitten).

## Seit 4.20.0
- Einstellungen als Kacheln: `GlassTileGrid` (Glass.kt) – `GlassRow` wird zur Kachel, wenn `LocalGlassTiles` == aktuelle View (Dialoge/Blätter behalten Zeilen). Nicht mit `BoxWithConstraints` in der Kachel (Intrinsics-Absturz).
- 4.20.1: Einstellungen-Startseite: „كلمة من نورس“ **oben**, Update unten als schlanke Leiste `NjProfileCard(slim = true)` (Wunsch des Nutzers) – nicht zurücktauschen. Prüfen mit `p414a/b`.
- 4.22.0: Startseite passt ohne Scrollen (Entwurf „A“, `NjHomeFit`): Reihenfolge und Aussehen bleiben, nur bei Platzmangel stufenweise dichter. Prüfen mit `NjHomeFitShotTest`.
