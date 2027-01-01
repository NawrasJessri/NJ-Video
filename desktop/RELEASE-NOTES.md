## NJ Video für Windows

**Direkter Download (immer die neueste Version):**
- Installer: https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Setup.exe
- Portable (ohne Installation, ZIP entpacken und „NJ Video.exe“ starten): https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Portable.zip
- Browser-Erweiterung für Chrome/Edge: https://github.com/NawrasJessri/NJ-Video/releases/download/windows/NJ-Video-Browser-Extension.zip

### Neu in 1.14
- **Kinomodus** (wie Android 4.26): Player-Seite dunkel, Licht in den Farben des laufenden Bildes (Canvas-Stichprobe alle 2,6 s, `--c0..--c2` mit `@property` weich überblendet); nach 3 s ohne Maus/Taste treten Seitenleiste, Titel und Karten zurück
- **Eigene Steuerleiste** statt der Standard-Leiste: Abspielen, ±10 s, Zeit, goldene Zeitleiste, Lautstärke, Vollbild; Leertaste und Pfeiltasten
- **Vorschaubild auf der Zeitleiste**: beim Überfahren ein Bild der Stelle mit Goldrahmen und Zeit (zweites stummes Video)
- **Lieder mit Titelbild**: bei Audio statt schwarzer Fläche das eingebettete Cover (ID3-APIC aus den ersten 2 MB, `readCover`), atmender Goldschein beim Abspielen, Kinofarben aus dem Cover; ohne Cover ein goldenes Notenfeld
- **Kinofarben sicher lesbar**: `crossorigin="anonymous"` an den Videos (das Asset-Protokoll von Tauri sendet `Access-Control-Allow-Origin`)
- **Kleines Profilbild** (wie Android 4.27, Entwurf 4ب): Seitenleiste, Himmelskarte und Begrüßung nutzen `assets/photo_small.jpg`, „Über“ das vollständige Foto
- **Hintergrund nach Tageszeit** (`dayTone`): Fajr golden, Tag blau, Abend orange/violett, Nacht Marine
- **Überschriften in IBM Plex Sans Arabic** (SIL OFL, `assets/plex-OFL.txt`), Fließtext Cairo

### Neu in 1.13
- **„Wohin schickst du es?“** (Entwurf „ج“): Verkleinern nach Ziel – E-Mail 25 MB, schnelle Nachricht 16 MB, Platz sparen (halbe Größe) oder eigene MB; Bitrate und Höhe aus der Dauer berechnet (`extra::size_plan`, `nj_media_probe`, `nj_compress … targetMb`)
- **Pinterest-Pinnwand** (Entwurf „ب“): Smart-Karte „📌“ → Galerie mit Auswahl, speichert nach „NJ Video\Bilder\<Pinnwand>“ (`nj_pinterest`, `nj_pin_save`); reine HLS-Videos gehen als normaler Download an yt-dlp
- **TikTok ohne Wasserzeichen** (Entwurf „أ“): Format mit Wasserzeichen ausgeschlossen, grüne Marke in den Downloads

### Neu in 1.12
- **Update mit einem Klick**: „Installieren und neu starten“ installiert still im Hintergrund und startet NJ Video neu (`nj_install_update`), „Was ist neu?“ direkt im Hinweis
- **Saubere Links**: Tracking-Teile (si, fbclid, utm_* …) werden entfernt, derselbe Link wird nicht doppelt geladen

### Neu in 1.11
- **Himmelskarte** auf der Startseite (wie Android 4.6–4.8, `src/sky.js`): Begrüßung nach Tageszeit, feine Zeile nach Wetter, Himmel in Morgen-/Tag-/Abend-/Nachtfarben, Sterne in der Nacht
- **Wetter für deine Stadt**: Stadt einmal eintippen (Open-Meteo-Geocoding, ohne Schlüssel/Konto/Standortfreigabe), Wetterbild animiert, Stunden-Dialog mit Höchst-/Tiefstwert
- **Offline**: letzter bekannter Stand mit Alter („vor 3 Stunden“), Zwischenspeicher 30 Min.

### Neu in 1.10
- **NJ Signature Edition** (wie Android 4.5): dunkler Modus in Nachtblau `#0B1526`/`#13284A` mit Champagner-Gold `#F2C66D`, heller Modus mit klarerem Glas
- Goldene Schaltflächen mit dunkelblauer Schrift (Kontrast nach WCAG), kein Violett mehr

### Neu in 1.9
- **Liedtext im Player**: synchron (LRCLIB oder .lrc neben der Datei), aktuelle Zeile golden, Zeile anklicken springt dorthin (`nj_lyrics`)
- **Abgleichen & laden**: Spotify-/Deezer-/Anghami-/Apple-Music-Link → Titel und Künstler lesen (`nj_match`, Deezer-API bzw. Seiten-Vorschau) → als MP3 von YouTube laden (`ytsearch1:`)

### Neu in 1.8
- **Tastenkürzel überall in Windows**: Strg+Umschalt+D lädt den kopierten Link als Video, Strg+Umschalt+M als Audio (Plugin `tauri-plugin-global-shortcut`)

### Neu in 1.7.1
- **Neues Programmsymbol**: goldenes Glas-Design mit klarem Download-Knopf (wie die Android-App 3.4.2)

### Neu in 1.7
- **Browser-Erweiterung für Chrome und Edge**: NJ-Video-Knopf im Browser (Video oder nur Audio) und Eintrag im Rechtsklick-Menü auf Seiten, Links und Videos – das Programm öffnet sich und lädt sofort (Protokoll `njvideo://`, wird beim Start für den aktuellen Benutzer eingetragen)
- Einrichtung: ZIP entpacken → `chrome://extensions` bzw. `edge://extensions` → Entwicklermodus → „Entpackte Erweiterung laden“; Anleitung unter „Einstellungen → Browser“

### Neu in 1.6
- **In deiner Sprache hören** (Player): Windows liest arabische, deutsche oder englische Untertitel synchron vor, der Originalton wird leiser (22 %). Untertitel neben dem Video oder per Link; benötigt eine installierte Windows-Stimme
- **Schon geladen!** – Hinweis vor dem erneuten Laden eines vorhandenen Videos (Öffnen oder erneut laden)
- **Verständliche Fehler**: Ursache und Lösung unter jedem fehlgeschlagenen Download, „Bibliothek aktualisieren und erneut versuchen“
- **Akku-Schutz** für Laptops (Pause bei 15 %, Fortsetzen beim Laden)
- **NJ Video teilen** mit QR-Code; freiwillige **anonyme Zählung** (nur nach Zustimmung, ohne Kennung)

### 1.5.1
- Status-Studio (Vorlagen) und Text-Sticker nach Rückmeldung entfernt – Für Status teilen, Tempo, Bild für Bild und smarter Link bleiben

### Neu in 1.5 – das Status-Update
- **Status-Studio** (neue Seite): eigener Text (Cairo) auf Foto, Video oder Farbverlauf im Format 9:16 – Video bis 60 s mit unscharfem Rand, Foto als JPG
- **Vorlagen für Anlässe**: Freitag, Ramadan, Eid al-Fitr/al-Adha, islamisches Neujahr, Morgen/Abend/Nacht, Dank – nach Hidschri-Kalender (Umm al-Qura), Wochentag und Uhrzeit vorgeschlagen
- **Text-Sticker**: animierter WhatsApp-Sticker (WebP) unter „NJ Video\Sticker“
- **Werkzeuge**: „Für Status teilen“ (30/60/90 s), „Tempo“ (0,5×–2×), Bild-für-Bild-Navigation für das Titelbild
- **Smarter Link** auf der Startseite (Playlist, Audio, Kurzvideo, Beitrag, Video)

### Neu in 1.4
- **Tresor**: versteckter, passwortgeschützter Ordner im Programm (🔒 bei jeder Datei im Verlauf) – keine Vollverschlüsselung
- **Aufräumen**: Duplikate, Reste, große und alte Dateien, Verlauf ohne Dateien – standardmäßig in den Windows-Papierkorb
- **Bilder aus Beiträgen** (Instagram, Facebook, X, Threads, Pinterest)

### Neu in 1.3.1
- Seiten „Handy“ und „Hörbibliothek“ wieder entfernt (nach Rückmeldung) – die Werkzeuge bleiben

### Neu in 1.3 (entfernt in 1.3.1)
- **Seite „Handy“**: Kopplung mit NJ Video für Android per QR-Code oder 4-stelligem Code; Dateien vom Handy empfangen (Ordner „Downloads\NJ Video\Vom Handy“) und Dateien für das Handy bereitstellen – nur im eigenen WLAN. Ohne App: nach dem Scannen direkt im Handy-Browser senden/laden
- **Hörbibliothek** mit Bereichen (Unterricht, Lieder, Koran, Geschichten, eigene), Fortsetzen, Tempo und Schlaf-Timer; der Audio-Player bleibt beim Seitenwechsel unten sichtbar
- Hinweis: Beim ersten Öffnen der Seite „Handy“ fragt Windows nach dem Netzwerkzugriff – bitte für private Netzwerke „Zulassen“

### Neu in 1.2.2
- Neues Programmsymbol (Medaille mit Foto, „NJ“ und Download-Abzeichen) und neues Foto im Programm

### Neu in 1.2.1
- „Was ist neu“ mit Höhepunkten (Schneiden, Sticker, Ton, Sprachnachricht) und Gruß des Entwicklers

### Neu in 1.2
- **Seite „Werkzeuge“** für jede Video- oder Audiodatei (auch über ✨ im Verlauf):
  - **Ausschnitt schneiden** mit Vorschau und Von/Bis-Reglern (MP4)
  - **Animierter WhatsApp-Sticker** (WebP 512×512, bis 6 s, unter 500 KB)
  - **GIF** und **Audio-Ausschnitt** (MP3)
  - **Ton verbessern**: Rauschen entfernen, Lautstärke angleichen, Sprache verstärken
  - **Sprachnachricht** für WhatsApp (OGG/Opus)
  - **Titelbild** von jeder Stelle als JPG; optional zu jedem Download speichern (Einstellungen)
- **Nutzungsbedingungen & Datenschutz**: einmalige Zustimmung beim Start, Datenschutzseite in den Einstellungen
- Ergebnisse liegen neben dem Original – das Original bleibt immer unverändert

### Neu in 1.1
- **Download-Fehler behoben**: aktuelle YouTube-Unterstützung (JavaScript-Laufzeit Deno mitgeliefert), arabische Titel und Dateinamen, Speicherort immer „Downloads\NJ Video“
- **Mehrere Formate**: Video MP4 (empfohlen, H.264/AAC – läuft überall), MKV, WEBM; Audio MP3 (empfohlen), M4A, OPUS, WAV, FLAC; Qualität 360p bis „Beste“
- **Vorschau** mit Bild, Titel, Dauer und geschätzter Größe je Qualität
- **Symbol neben der Uhr** mit „Kopierten Link als Video/Audio laden“; Schließen = weiter im Hintergrund
- **Kopierte Links werden überwacht**: kleines Fenster „Jetzt herunterladen?“
- **Links per Ziehen & Ablegen** ins Fenster
- **Benachrichtigung** bei Abschluss oder Fehler, Fehlerdetails zum Kopieren
- **Interner Player** mit Geschwindigkeit, A–B-Wiederholung und Fortsetzen
- **Favoriten**, **Video verkleinern** (480p/720p) für WhatsApp
- **Update mit einem Klick** und **portable Version**

**Hinweis:** Windows zeigt beim ersten Start „Der Computer wurde durch Windows geschützt“, weil das Programm nicht kostenpflichtig signiert ist. Klicken Sie auf **„Weitere Informationen“ → „Trotzdem ausführen“**.

**Haftungsausschluss:** NJ Video ist ein privates Werkzeug für den persönlichen Gebrauch. Jede Nutzerin und jeder Nutzer ist selbst dafür verantwortlich, nur Inhalte herunterzuladen, für die sie oder er die nötigen Rechte besitzt. Der Entwickler übernimmt keine Haftung für eine rechtswidrige Nutzung der App.

Idee & Entwicklung: Nawras Jessri · GPLv3 · enthält yt-dlp (Unlicense), FFmpeg (GPL) und Deno (MIT)
