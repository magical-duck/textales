# Prototype 0.2.0 verification — 2026-09-19

Changes: immediate multi-provider location startup; high-accuracy initial request with a 10-second window on Android 12+; provisional cached/coarse browsing without automatic alerts; acquisition diagnostics and Retry location; interactive nearby picker and manual speech; two debug-only home fixtures and test cooldown reset; logcat, bounded local diagnostic logs and user-initiated export.

Validation:

- Android compilation, debug APK assembly and lint completed successfully.
- 16 JVM unit tests passed: 11 approach/queue/speech tests and 5 location-selection/diagnostic-buffer tests.
- Lint: zero errors; one localization warning in the developer diagnostic text display.
- APK v2 signature verified with apksigner.
- APK contains exactly two unique home test fixtures; packaged historical SQLite asset hash is unchanged.
- APK size: 8,815,345 bytes.
- APK SHA-256: `849afed572b6d098050152697f4e53bfe856534f90e06c610046d408f99606d6`.

File transfer: Windows exposed the user's Pixel 8a internal shared storage. Copied `PastTracks-0.2.0-debug.apk` into the phone's Download folder. The phone file's `System.FileName` and `System.Size` metadata match the expected filename and 8,815,345 bytes. The basic Shell `Size` property reports zero for this MTP device; use `System.Size` instead. Installation on the phone has not been verified.

ADB currently lists no device. Windows reports the Pixel's file-transfer interface but no debugging interface. On-device installation, GPS timing, and live diagnostic collection remain pending phone-side USB-debugging authorization or manual installation and log export. No claim is made that a new accurate GPS fix has been measured within 5–10 seconds.

See `docs/testing-v0.2.md` for the device test procedure. Distinguish a cached browsable location from a new accurate live fix, and manual home-audio playback from automatic proximity triggering.
