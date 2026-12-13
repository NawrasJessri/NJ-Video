<!-- Text für den Antrag bei IzzyOnDroid: https://gitlab.com/IzzyOnDroid/repo/-/issues → „New issue“ → Vorlage „App inclusion request“ -->
**App name:** NJ Video
**Package name:** com.nawrasjessri.njvideo
**Source code:** https://github.com/NawrasJessri/NJ-Video
**License:** GPL-3.0-or-later (fork of Seal by JunkFood02)
**APK source:** GitHub Releases (one APK per ABI, e.g. `NJ-Video-<version>-generic-arm64-v8a-release.apk`; `NJ-Video.apk` = arm64-v8a)
**Metadata:** Fastlane in `fastlane/metadata/android/` (ar-SA, de-DE, en-US) incl. icon, feature graphic, 8 screenshots and changelogs per versionCode

**Description:** Simple video & audio downloader (yt-dlp + FFmpeg) with WhatsApp status / story saver, music player with lyrics, private vault and small editing tools. Arabic, German and English UI. No ads, no account.

**Anti-features / network use (for transparency):**
- Downloads from third-party sites (YouTube, Facebook, Instagram …) via yt-dlp – probably `NonFreeNet`
- Optional, opt-in anonymous usage counter (abacus counter, no identifiers, off by default) – maybe `Tracking`
- Optional services without account/key: Open-Meteo (weather, opt-in), LRCLIB (lyrics), Deezer public API (song matching)
- No Google Play Services, no Firebase, no ads

**APK size:** about 44 MB per ABI (bundled Python/yt-dlp/FFmpeg, like Seal) – please let me know if an exception is needed.

**Developer:** Nawras Jessri – I confirm I am the author of this fork and agree to the inclusion.
