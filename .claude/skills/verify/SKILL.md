---
name: verify
description: Use before every NJ Video release and after any change to an Android screen, text or layout - runs all tests, captures the main pages (Arabic/German, light/dark, small/large phone), checks for cut-off text, unwanted scrolling, overlaps and wrong RTL direction, then fixes and re-checks.
---

# NJ Video prüfen

Ziel: Der Nutzer findet keinen Darstellungsfehler mehr selbst auf dem Handy.

## Ablauf

1. **Arbeitszweig** `fix/…`, `feature/…`, `design/…` oder `claude/…` – nie direkt auf `main`. Ein Push auf `main` veröffentlicht.
2. **Betroffene Seiten abdecken.** Neue oder geänderte Seite in `NjVerifyShotTest.pages()` ergänzen (eine Zeile). Seiten, die MMKV brauchen,
   aus denselben Bausteinen nachbauen (Beispiel: `settings`).
3. **Ausführen.**
   - Mit Android-SDK: `./gradlew testGenericDebugUnitTest -PnoSplits --continue`
   - Ohne (Cloud-Sitzung, Google/Maven gesperrt): Zweig pushen, der Workflow `nj-verify.yml` startet von selbst:
     ```sh
     R=NawrasJessri/nj-video
     gh run list -R $R -w nj-verify.yml -b <zweig> -L 1        # Nummer
     gh run watch -R $R <nummer> --exit-status
     gh run download -R $R <nummer> -n nj-verify -D /tmp/nj    # Bilder und Berichte, 5 Tage verfügbar
     ```
   - Ist der Artefakt-Speicher in der Cloud-Sitzung gesperrt (Meldung „no rule or network setting allows this host“): nicht umgehen.
     Den Nutzer bitten, die Datei `nj-verify` auf der Seite des Laufs herunterzuladen und anzuhängen, oder den gemeldeten Host freizugeben.
     Ohne die Bilder gilt die Prüfung als **nicht** abgeschlossen.
4. **Berichte lesen:** `nj-shots/verify/report_*.txt`. `✗` = Fehler, der das Release blockiert. `·` = kleine Tippfläche, nur Hinweis.
5. **Bilder selbst ansehen**, nicht nur den Bericht:
   `python3 .claude/skills/verify/scripts/sheets.py <ordner>/nj-shots/verify /tmp/nj/sheets` macht Übersichtsbögen. Achten auf:
   - abgeschnittene oder mitten im Wort umbrochene Texte, „…“
   - Scrollen auf Seiten, die ganz passen sollen
   - Überlappungen, auch mit der unteren Leiste
   - Arabisch: Ausrichtung rechts, Pfeile und Reihenfolge gespiegelt, Satzzeichen am richtigen Ende
   - Kontrast in hell und dunkel
6. **Beheben und Schritt 3–5 wiederholen**, bis alles grün ist. Die Ursache beheben: keine Prüfung lockern, keinen Test löschen.
   Darf eine Seite scrollen, muss der Nutzer zugestimmt haben.
7. **Nutzer:** auf Arabisch berichten – was gefunden und behoben wurde, was offen ist, dazu die Bilder. Erst nach „نفذ“ nach `main`.

## Was die Prüfung nicht sieht

Netzwerkfunktionen, echte Systemleisten, Samsung-Schriften, Teilen-Menü und Widgets auf dem Startbildschirm: nur auf dem Gerät prüfbar.
Im Bericht ausdrücklich nennen, wenn die Änderung davon abhängt.
