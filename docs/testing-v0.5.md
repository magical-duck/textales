# PastTracks 0.5.0 verification

- Built on 2026-09-26 using scripts/build-android.ps1 -Offline.
- 17 host unit tests passed (12 TourEngine, 5 LocationPolicy).
- Android lint: 0 errors, 8 warnings (hardcoded English strings and existing unused silhouette view allocations).
- APK: 10,232,653 bytes, below the strict 16,000,000-byte limit. The build helper now enforces that limit.
- Installed with adb install -r on the connected Pixel 8a; package version verified as 0.5.0 / code 6. App launched successfully.
- Device screenshots verified enlarged real photos, synchronized captions, gallery controls, fixed white bottom tabs, and Settings layout.
- New preferences persist in the settings SharedPreferences file. Voice choices are installed offline English voices; automatic falls back to the highest-quality available voice. Voice and narration volume are read for each new passage; Replay applies them to the current marker. Alert choice and volume apply on the next marker. Phone media volume remains the upper bound.
- Gallery rotates every six seconds while the activity is visible. Pause, previous, next, full photo/credits, and screen-reader rotation suppression are available.
- Added two original locally synthesized PCM sounds (Soft bell and Bright chime) alongside the existing Classic cha-ching.
- Physical GPS/road detection, audible quality, Bluetooth routing, and background endurance were not revalidated in this UI update.
