# PastTracks 0.6.0

## Interface

- Original scalable star-and-trail logo in both tab headers, with a matching launcher icon and notification mark. Explanatory copy retains the app name.
- Navy, red, white, and pale blue palette; serif hero; borderless card and button surfaces. Your Tour and Listen & Discover keep blue heading highlights. The 500-foot notice is pale blue.
- Six 1280-pixel photographic assets: Alamo, San Jacinto Monument, Texas State Capitol, Mission San José, Reunion Tower, and Santa Elena Canyon. Each was visually inspected. The gallery preserves full photographs, rotates every seven seconds, and has previous/pause/next controls without a numerical counter.
- Fixed white bottom navigation retains Tour and Settings.
- Listen & Discover explains permission, automatic alerts, offline narration, manual browsing, and settings. Playback controls were removed from this section. Pause/resume and End tour appear in Your Tour only while a tour is active.
- Arrival chime replaces the old sound name everywhere in the interface. Classic chime, Soft bell, and Bright chime remain available.
- Voice and chime menus use scrollable single-choice dialogs with wrap-content, multiline rows and font padding. Voice names show locale and a distinct voice number, rather than long engine identifiers.

## Build and device checks — 2026-09-26

- `scripts/build-android.ps1 -Offline`: success; 17 host tests passed.
- Android lint: zero errors, eight warnings (English strings and pre-existing draw allocations).
- APK: 10,824,007 bytes, below the enforced 16,000,000-byte cap.
- Installed with `adb install -r` on the connected Pixel 8a and launched successfully.
- Inspected on-device home and Settings screenshots, including the new logo and full Alamo photograph.
- Further interactive menu checks were stopped when the phone changed apps and orientation during testing. Large-font dialog verification remains manual; no claim of a completed 150% on-device check is made.
- Existing preferences and marker history are preserved by the in-place update.
- Physical road/GPS behavior, Bluetooth routing, and audio quality were not revalidated for this interface update.

Photo attribution and license links are in [photo-credits.md](photo-credits.md), bundled offline, and available by tapping each photograph. The original vector logo source is [pasttracks-logo.svg](pasttracks-logo.svg); Android draws it natively without a bitmap dependency.
