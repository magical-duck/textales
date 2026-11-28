# First-version verification — 2026-09-18

Built `outputs/PastTracks-0.1.0-debug.apk` (8,802,902 bytes), version 0.1.0, package `org.pasttracks`. Debug signing verified with Android apksigner (APK v2 signature). This is a testing artifact, not a store release.

- Python data tests: 4 passed.
- Android/JVM tests: 8 passed, zero failures/errors/skips.
- Android lint: no issues found after a full rerun.
- Android debug compilation and APK assembly: passed, including a build with Gradle offline mode after dependency download.
- SQLite integrity: passed; 17,369 total rows, 15,208 accepted locations, 13,257 automatic-narration-eligible rows.
- Database reproducibility: rebuilding from the same sources produced an identical SHA-256 hash.
- Packaged database: extracted APK asset hash matches the independently verified source database.

Database SHA-256: `dc8f0514cce16d7eb705e59296125aaf35eb6ddfc4015c497929329871eeb3d8`

APK SHA-256: `2e2b33aed3ac16afe4abbbf6e5587ee5445b40401ebb5b80954baa895491d093`

Source data hashes and exclusions are in `data-audit.json` and `data-issues.json`. Initial SDK/dependency downloads required network access. A sandbox restriction on an SDK file required the final lint rerun outside the sandbox; it passed.

Not verified: installation/launch on a phone, actual GPS approach behavior, offline TTS on a physical device, screen-lock/background continuity, calls/Bluetooth handling, battery and memory measurements. Run `docs/device-testing.md` before relying on the guide during travel. Passing host tests does not establish these device behaviors.
