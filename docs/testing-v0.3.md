# PastTracks 0.3.0 — Texas design and marker alerts

Install `outputs/PastTracks-0.3.0-debug.apk` over the existing app (do not uninstall). If copied to the phone, open Files → Downloads → PastTracks-0.3.0-debug.apk → Update. Allow installation from Files if Android asks, then open PastTracks.

## Try the update while parked

1. Open **Test markers**, allow precise location if prompted, and wait for the catalog and offline voice to initialize.
2. Choose a location, then **Play audio**. Expect a short two-note ding-dong, a spoken test-marker introduction, and the place description.
3. Try Pause during the chime or narration. Resume restarts the announcement. Skip moves on; Stop tour ends audio and location tracking.
4. The picker contains the original two home fixtures plus Wilson Elementary, Tompkins High School, 4343 Wedgeoak Drive, Tays Junior High, Triveni Supermarket, and Gong Cha. **Play home pair** plays only the original two home fixtures.
5. For GPS testing, start a tour outside, grant precise location, and approach a test location. Reset test cooldowns before repeating. Manual playback verifies audio only, not automatic GPS detection.
6. Use **Diagnostics → Save log** after testing. The log includes CHIME_START, PLAY_START, PLAY_COMPLETE, location timing and satellite diagnostics.

The UI uses red, white, and navy, scalable original silhouettes of the Alamo, Texas State Capitol and San Jacinto Monument, and separate tour, narration, browsing and settings cards. The illustration does not indicate nearby results.

Every announcement uses the bundled offline chime before speech. Historical entries say “You're approaching a Texas historical marker,” while fixtures say “Test marker ahead.” Test places are not claimed to have historical status. Chime and narration use media volume.

Coordinates are approximate address points, not surveyed entrances. School addresses were checked against Katy ISD campus websites; Triveni against its Katy store page; Gong Cha against store listings and franchise disclosure. Census address geocoding supplied five of the new points; Esri supplied Tompkins. Source URLs and coordinate provenance are recorded in `android/app/src/debug/assets/test_markers.json`.

Validation: Android assembly and all 16 host tests passed; lint reported no errors and two warnings (drawing allocation and diagnostic text concatenation). APK signature verified, all eight fixtures and chime verified inside the APK, historical SQLite asset unchanged. On-phone layout, GPS and audio remain unverified because ADB did not detect a device.
