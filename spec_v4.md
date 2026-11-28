# PastTracks — Android offline historical marker guide

Version 4.0 · 2026-09-18 · supersedes spec_v3.txt

## Implementation amendment — prototype 0.2.0, 2026-09-19

The location implementation now starts before database/TTS readiness, subscribes to available fused, network and GPS providers, requests a high-accuracy one-shot fix with a 10-second acquisition window on Android 12+, and continues live updates afterward. Target usable-location startup is 5–10 seconds under suitable device conditions; no fresh satellite-fix timing is guaranteed. Recent (at most two minutes), approximate (at most 1,000 m uncertainty) readings may populate a clearly labeled nearby picker. Automatic narration still requires a live fix at most 15 seconds old and at most 50 m reported uncertainty. This supersedes the earlier GPS-only startup design and prohibition on all coarse browsing.

Nearby markers is an interactive picker with manual playback. Debug builds add two clearly labeled, co-located home fixtures in a separate debug-only asset and a Home test markers picker with Play both and test-only cooldown reset. Manual fixture playback works without a fix and is not a GPS test. Production historical data remains unchanged.

Debug diagnostics record acquisition timing, provider, age/accuracy, satellite counts, queue/control events and errors in logcat plus bounded local logs. In-app export is user-initiated; no coordinates, street address or story text are logged. Diagnostics supersede the earlier lack of device logging. See docs/testing-v0.2.md for acceptance tests.

## Product contract

The first release is an installed Android app. A user starts a tour while the app is visible, grants precise location access, and hears historical marker text as they approach eligible markers. The tour is designed to continue with the screen off or another app visible through an explicitly started foreground service. Stop ends location updates and speech. Device testing is required before promising background reliability.

No account, backend, online routing, runtime LLM, telemetry, or network voice is required. Initial installation and installing an offline system voice may require connectivity. Once the database and voice are installed, the tour must pass an airplane-mode test with GPS enabled. GPS acquisition itself is not guaranteed indoors or in poor reception.

Android first is confirmed by the user. iOS is a later native client that can reuse the SQLite data contract and approach rules. A PWA is not the production runtime. The initial Android prototype supports Android 8/API 26 and newer and targets API 35; recheck distribution requirements before store submission.

## First-version scope

Included: bundled source-backed catalog; native GPS foreground service; installed English offline TTS voice; nearby eligible markers; approach detection; one active narration; pause/resume (restart current narration), skip, replay, stop; visible tour notification; explicit permission, GPS, and voice errors. Narration uses original marker text, with its title, rather than generated celebrity scripts.

Deferred: routes and turn-by-turn navigation, maps, multi-stop exports, generated summaries/personas, geocoding, downloaded regional packs, social features, and iOS. Never label a nearby marker as “on your route” without route data. No claims about which side of the road a marker occupies or whether it is visible from the car.

## Source audit and ingestion

Inputs are the unchanged Historical Marker workbook and companion HistoricalMarkers shapefile in this workspace. Workbook: Data!A1:W17370, 17,369 records, 23 fields. Preserve Atlas_Number as a string primary key and MarkerNum as a separate integer. Neither field is silently repaired. Preserve Title, Address, City, County, Loc_Desc, Code, Year, PrivateProperty, ConditionText, and MarkerText. Year is designation metadata, not an inferred event date. Code is a semicolon-separated source classification.

3,701 workbook rows have incomplete/zero UTM coordinates. Zones 13, 14 and 15 occur. The workbook UTM datum has not been established; EPSG:32614/32615 must not be assumed. Future UTM fallback requires source datum confirmation and support for all three zones.

Read actual .shp point geometry and transform the .prj-defined NAD83 Texas Statewide Lambert Conformal Conic CRS to WGS84 using pyproj with always_xy=True. Do not use the DBF latitude/longitude attributes as authoritative: 3,028 are zero pairs and 52 longitudes are positive. All 16,137 actual geometry points pass the coarse Texas box check in the initial build. This is not proof of surveyed accuracy or that all points fall inside the Texas polygon.

Join by Atlas number. Quarantine duplicate GIS Atlas numbers, disagreed MarkerNum values, missing matches, nonfinite points, and points outside the coarse Texas box. Keep quarantined workbook records in the catalog with null coordinates. Do not silently choose among duplicate GIS rows, flip longitude signs, or geocode a town centroid.

The current strict join yields 15,208 located records and resolves 2,218 records with incomplete workbook UTM data. Automatic narration additionally requires nonempty text, ConditionText exactly “In Situ”, and PrivateProperty explicitly false. Unknown/private/restricted/missing/in-storage/damaged/replacement states are excluded pending review. These policy exclusions do not imply that the history is invalid. Initial eligible count: 13,257. Review counts overlap.

Outputs:

- android/app/src/main/assets/markers.sqlite: complete normalized catalog, index, source metadata, schema version.
- reports/data-audit.json: reconciliation counts, source SHA-256 hashes, limitations, database size.
- reports/data-issues.json: marker-specific exclusion reasons.

The build is deterministic for identical input files and library versions, makes no network requests, and writes the database through a temporary file. Fail on duplicate/missing workbook IDs. Check SQLite integrity and prohibit eligible records lacking coordinates/text. Original spreadsheets and GIS exports remain unchanged.

## Storage contract

SQLite schema version 1 has metadata and markers tables; see pipeline/build_data.py for executable column definitions. Atlas IDs are TEXT. Null coordinates mean unresolved. coordinate_source records provenance. eligible and exclusion_reason encode ingestion policy. Source content remains bundled; no whole-catalog JSON parse in mobile memory.

Use an indexed latitude/longitude bounding-box query followed by exact Haversine filtering. Longitude delta depends on cos(latitude). Load only bounded nearby results and their text. An R-tree is optional if device profiling warrants it. Import the bundled database to private app storage atomically on first use. Database upgrades must use versioned filenames and preserve user history separately.

The initial SQLite asset is approximately 21.1 MB. APK compression, installed storage, peak memory, and query latency are separate measurements. The old 14 MB/four-script and 35 MB total-memory promises are removed. Device targets: nearby query p95 under 100 ms and no UI-thread database or file-copy work; validate on a named midrange Android device before release.

## Location and approach engine

Use Android LocationManager GPS updates in a foreground service initiated from the visible activity after permission grant. Request approximately two-second updates, understanding Android may deliver at a different cadence. Use monotonic elapsed time for fix freshness and queue timing. Reject fixes older than 15 seconds, nonfinite values, or accuracy worse than 50 m. Do not convert denied permission or a stale fix into “no nearby markers.”

Use reported speed when available, with a distance/time fallback only between good fixes. Walking/driving transitions use hysteresis: enter driving at 3 m/s, leave below 1.5 m/s. Reject implausible jumps/speeds; keep raw device tracks in memory only.

Walking trigger radius: 45 m. Driving trigger radius: clamp(speed × 15 seconds + accuracy, 120 m, 600 m). Search at least 1,500 m in driving mode and 300 m while walking. These are prototype tuning defaults, not field-validated guarantees. Require distance to decrease by at least 5 m across accepted fixes; when a usable driving bearing exists, reject markers more than 70 degrees away from heading. At rest, walking mode may announce a marker within 30 m. Freshly started tours need a second good fix for moving approach detection.

Radial proximity and heading do not establish road connectivity. Parallel roads, divided highways, and roadside accessibility remain documented limitations until route matching exists. Never claim the user should turn or stop.

## Audio and tour state

States: initializing, ready/tracking, playing, gap, paused, stopped, error. Select an English voice with isNetworkConnectionRequired=false and no not-installed feature; if none exists, stop and show instructions to install voice data. Check TTS initialization and speak return values. Chunk long text at sentence/word boundaries under the engine input limit without truncation.

Queue at most three markers, ordered by distance on each scan; deduplicate active, queued, and recently narrated IDs. Revalidate fix freshness and distance before starting every queued item. Drop items more than 60 seconds old or outside the current trigger radius. Only one utterance may run. A three-second gap remains locked even when GPS updates arrive. Use unique utterance generations to ignore callbacks after pause/skip/stop. A speech watchdog must prevent indefinite queue lock.

Persist a 30-minute cooldown keyed by Atlas ID only after successful completion or an explicit user skip. Persist no GPS track. Replay bypasses cooldown only after the user requests it. Pausing stops TTS, and resuming restarts the current marker from its beginning. Stop removes location updates, queued work, speech, audio focus, and the foreground notification. Do not auto-restart a killed tour or start at boot.

Request transient audio focus for speech and stop/pause on loss. Use speech/navigation audio attributes. Handle calls and Bluetooth route changes in device testing. Notification includes an explicit Stop action. A failure must surface a human-readable status rather than silently narrating stale entries.

## Android implementation

Native Java UI and service, platform SQLite and TTS APIs; minimal external runtime dependencies. Pure Java approach logic can be tested on a host JVM. UI: dark background, amber accents, clear Start/Pause/Resume/Skip/Replay/Stop buttons, current narration and nearby list. All controls have readable labels and at least 48 dp targets. Large lists and destination entry are outside driving scope.

Permissions: precise/coarse location; foreground service, location and media playback service types; notification permission on Android 13+. Start the service while the app is visible. Request only the permissions needed; do not request unrestricted background-location permission as a shortcut. No INTERNET permission in the first version. Disable application backup of history. Do not log precise location.

## Acceptance tests and release gates

Automated: source counts reconcile; ambiguous joins remain excluded; blank text and missing access state are handled; signed coordinates and longitude bounds are correct; Haversine known distances; stationary, approaching, receding, heading rejection, poor accuracy, stale fix, and implausible jump cases; cooldown and gap behavior; SQLite integrity; Android compilation and lint.

Physical device: initial permission denial and later grant; approximate-only location; GPS off/on; no offline voice; airplane mode with GPS enabled; screen lock; navigation app in foreground; incoming call; Bluetooth disconnect; pause/skip/replay; two nearby markers; slow walking and highway speed; tour stop; process termination; battery use. Conduct vehicle tests as a passenger or using recorded/simulated fixes. Do not declare background/offline reliability from host tests alone.

Milestones: (1) reproducible catalog and source audit; (2) native vertical slice and debug APK; (3) physical-device acceptance and tuning; (4) release signing and distribution. The first implementation is a prototype until milestone 3 passes.

## Platform references

- https://developer.android.com/develop/background-work/services/fgs/service-types
- https://developer.android.com/about/versions/oreo/background-location-limits
- https://developer.android.com/reference/android/speech/tts/Voice
- https://developer.android.com/reference/android/speech/tts/TextToSpeech
- https://www.w3.org/TR/geolocation/ (why foreground browser GPS is insufficient for the intended mobile tour)


## Version 0.3 additions

Use a Texas red, white and navy interface with original Alamo, State Capitol and San Jacinto silhouettes, clear tour/audio controls and full-width Nearby markers and Test markers buttons. Bundle an offline two-note alert before the spoken marker introduction and source narration. Cancel the chime on pause, skip, stop or replacement playback. Test fixtures must be announced as test markers, without asserting historical status. Keep eight debug-only fixtures at seven distinct geocoded points; store per-marker coordinates and source provenance. See docs/testing-v0.3.md for acceptance checks.


## Version 0.3.1: 500-foot alerts
Automatic marker eligibility and queued playback use a fixed 152.4-meter (500-foot) straight-line radius at every speed, replacing the previous speed-dependent radius. Fresh accurate location, approach/heading checks, cooldowns and audio queue rules still apply. Manual playback remains available at any distance. GPS uncertainty can affect actual ground distance.


## Version 0.4.0: photographic interface
Replace the silhouette banner with real offline photographs of the Alamo, San Jacinto Monument and Texas Capitol. Provide a tappable larger view with author, source and license credits. Preserve whole photographs with fit-center scaling. Use larger 21sp bold section headings within outlined frames, 16sp outlined buttons with 56dp minimum height and pressed feedback, red primary tour action, white/navy secondary controls, and pale blue/gold accents. Keep layout flexible for text scaling and preserve 500-foot alert rules.
