# PastTracks 0.2.0 — location and home tests

Install `outputs/PastTracks-0.2.0-debug.apk` as an update. Keep the existing app installed so Android preserves permissions and history.

## Location startup

Start tour while outdoors, with precise location granted. The app immediately requests high-accuracy fused (Android 12+), network and GPS updates in parallel with voice/database startup. Recent last-known readings may populate Nearby markers immediately, but are labeled provisional. Cached or inaccurate readings never authorize automatic narration.

The target is a usable location in 5–10 seconds when the phone can provide one; a satellite cold start, indoor reception, or disabled location assistance can take longer. No artificial location is used to meet the target. After 10 seconds the UI gives an actionable status instead of an indefinite generic wait. Retry location reissues acquisition without reinstalling. The display shows provider, accuracy and age; when no usable fix exists it shows acquisition time and satellite counts.

## Clickable markers and home fixtures

Nearby markers is now a button: open the picker, choose a marker, then Play audio. Approximate/recent location is sufficient for browsing, and its uncertainty is displayed. Manual playback bypasses proximity and cooldown intentionally.

Debug builds include two dummy markers at the homeowner's supplied Katy address. Both use the same Census-geocoded street address point. They are explicitly test data, separate from the historical SQLite catalog, and absent from release assets. This geocode is interpolated and is not a surveyed house position.

Tap Home test markers → Play both to check audio sequencing without a GPS fix. This does not prove GPS acquisition. To test automatic detection, choose Reset test cooldowns, go outside, obtain an accurate live fix, and approach the geocoded point. Both should play sequentially if still eligible when their turns arrive. Manual playback also creates a cooldown; reset it before repeating automatic tests. Reset affects only test marker IDs.

## Device diagnostics

Debug builds maintain a 500-entry in-app buffer, emit Android logcat tag `PastTracks`, and persist rotating app-private `files/diagnostics/current.log` and `previous.log` (approximately 256 KB each). Logs include version/device, provider registration, fix age/accuracy, time to first browsable and accurate live fix, the 10-second checkpoint, satellite counts, nearby queries, controls and playback events. They omit coordinates, home address and narration text.

On the phone: Diagnostics → Refresh to inspect the latest snapshot; Save log → choose Downloads to export a text file for PC inspection. No automatic upload occurs.

For direct PC debugging, connect the unlocked phone and enable USB debugging, then accept the PC's authorization prompt. File-transfer mode alone does not authorize ADB. The separate “USB controlled by” setting does not need to be changed for this workflow.

```powershell
./scripts/device.ps1 -Action status
./scripts/device.ps1 -Action install
# On the phone, tap Start tour and wait 30–60 seconds outdoors.
./scripts/device.ps1 -Action logs
```

Inspect `FIRST_BROWSABLE_FIX`, `FIRST_ACCURATE_LIVE_FIX`, `LOCATION_10S_CHECK`, `LOCATION_FIX`, `NEARBY_RESULT`, and `ERROR`. Distinguish quick cached data from a new accurate reading. Run at least three starts with location assistance available, then repeat offline. Record device version, elapsed times, accuracy, satellite counts, and whether the phone was indoors. A manual home-audio test is separate from the GPS timing test.
