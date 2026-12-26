# NJ Video – Sicherheit und Datenschutz

Aus `CLAUDE.md` hierher verschoben (Dezember 2026), Wortlaut unverändert. Weitere Stellen mit Anmeldung, Cookies oder Netzwerk stehen
bei der jeweiligen Funktion in `docs/HISTORY.md`: `NjFbStories`/`NjFbLogin`, `NjRescue`/`NjWebGrab`, `NjLinkClean`/`NjCleanShare`/`NjProtect`, `NjPinterest`, `NjSponsor`.

## Entfernt (2.8.1 / Windows 1.3.1, auf Wunsch des Nutzers)
- 4.1.0 (nie veröffentlicht): „Lied erkennen“ mit AudD wieder entfernt – brauchte einen API-Schlüssel. **Regel des Nutzers: nur Funktionen, die sofort für alle ohne eigene Einrichtung (Schlüssel, Konto, Token) funktionieren.** Lied erkennen/Shazam nicht erneut vorschlagen.

## Seit 2.9.0 / Windows 1.4.0
- Android: Tresor `NjVault.kt` (filesDir/vault + index.json, Zugang über `NjLockScreen(forceBiometric = true)`), Aufräumen `NjClean.kt`
  (MediaStore-Papierkorb ab API 30), Status-Automatik + Widget `NjStatusAuto.kt` (WorkManager, 15 Min.), Bilder/Datensparen `NjImages.kt`,
  Untertitel-Übersetzung `NjSubs` (NjShared.kt). Untere Leiste: Start, Downloads, Status, Einstellungen.
- Windows: `desktop/src-tauri/src/extra.rs` (og:image-Bilder, Tresor mit SHA-256-Passwort – kein Vollverschlüsselung, Aufräumen mit Papierkorb `trash`);
  Tests `og_parsing`, `vault_and_clean` (laufen auch lokal als eigenes Crate).

## Seit 3.1.0
- `NjVaultBackup.kt`: verschlüsselte Tresor-Sicherung `*.njvault` (AES-256-CTR, PBKDF2, HMAC-Prüfwert).
- `NjStats.kt`: anonyme Zählung **nur nach Zustimmung** (Abacus-Zähler, Namespace `njvideo-nawras`, keine Kennung);
  Auswertung `docs/stats.html` → https://nawrasjessri.github.io/NJ-Video/stats.html (sync_root kopiert sie). „NJ Video teilen“ + QR (`nj_qr_site.png`, `docs/assets/qr.png`).

## Seit 4.0.0 / Windows 1.9.0
- Datenschutz: `docs/privacy.html` (sync_root kopiert sie), Tester-Liste `tools/stores/testers-ar.md`. Screenshot-Test `NjPolishShotTest` (Seal-Seiten selbst brauchen MMKV → im Test nachgebaut).

## Seit 4.7.0
- Wetter in der Himmelskarte (`NjWeather.kt`, Entwurf „أ“): Open-Meteo ohne Schlüssel, `ACCESS_COARSE_LOCATION` nur nach Chip „📍 أظهر الطقس“, Zustand `nj_wx` (""/on/off), Cache `nj_wx_cache` 30 Min.,
  `NjWeather.mood` = feine Zeile nach Zeit + Wetter, `NjWxArt` zeichnet das Wetter nur im eigenen Feld (nie über dem Text), Vorschau über `NjWeather.forced`. Datenschutzseite nennt Open-Meteo.
