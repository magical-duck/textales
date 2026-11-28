# TexTales

**Discover the Texas history around you.**

TexTales is a native Android app that helps you explore historical markers across Texas, from famous landmarks to places you might otherwise drive past. It finds nearby markers, reads their original inscriptions aloud, and helps you add historical stops to a journey.

The project grew out of family trips around Texas and a simple question about a roadside historical-marker sign: what happened here?

## Features

| Tab | What you can do |
| --- | --- |
| **Tour** | Start a location-based audio tour. As you approach an eligible marker within 500 feet, hear an arrival sound and its original inscription. Explore a rotating gallery of six Texas landmarks. |
| **Suggestions** | Browse the 12 nearest eligible markers, with short reading guides, photographs when available, full inscriptions, and location links. |
| **Journey** | Enter a destination, choose a preferred interval between stops, and find markers near an estimated driving route. Select stops to open in Google Maps. |
| **Settings** | Change the narration voice, text size, narration volume, arrival-sound volume, and arrival sound. |

The current version is **0.8.2**. The launcher name is `textales`; the Android application ID remains `org.pasttracks` from the project's earlier name to preserve existing installations' settings and data.

## How to use TexTales

You need an Android phone running **Android 8.0 or later**, with GPS and a text-to-speech engine. Build and install the app using the instructions below.

1. Open TexTales and grant precise location access when prompted. Enable your phone's location services.
2. Install an offline English voice through your phone's text-to-speech settings if needed.
3. Open **Settings** to choose your voice, text size, and sound preferences.
4. Open **Tour** and start a tour while the app is visible. Allow notifications so tour controls are easy to reach.
5. Browse **Suggestions** to discover nearby markers, or use **Journey** to plan historical stops.

A tour runs as a foreground service with a notification. It does not automatically restart after the app's process ends or the phone reboots. GPS accuracy and freshness checks can delay alerts until a reliable location is available.

### Plan a journey

1. Use your current location as the starting point, or enter a starting address or coordinates.
2. Enter your destination and confirm any address matches.
3. Choose a stop interval: **5, 10, 15, 20, 30, or 60 minutes**.
4. Tap **Find History on My Route** to see the estimated drive time, distance, and suggested markers.
5. Select the markers you want to visit, review the route, and open your stops in Google Maps.

The planner searches within **five miles of the original estimated route**, favoring markers closer to the road. Intervals are approximate; fewer markers may be suggested where suitable markers are scarce. You can select up to nine stops for the Google Maps app; the browser fallback supports up to three.

TexTales plans a route within the app; it does not read an existing Google Maps route. Google Maps may choose different roads. Estimates exclude live traffic and time spent visiting markers.

## Offline features and network use

| Feature | Internet needed? |
| --- | --- |
| Bundled marker information and reading guides | No |
| GPS-based nearby-marker lookup and tour alerts | No, but a usable GPS fix is required |
| Narration | No, with a compatible installed offline English voice |
| Landmark gallery and bundled marker photographs | No |
| Additional marker photographs | Yes for the initial download; downloaded photos are cached |
| Address lookup and route planning | Yes |

Routing uses the public FOSSGIS OSRM service with OpenStreetMap data. The implementation requires **no Google Cloud project, billing account, or API key**. The shared routing service can be unavailable or rate-limited; it is not a guaranteed or unlimited backend.

Nearby-marker matching happens on the phone. Route requests send start, destination, and selected-stop coordinates to the routing provider. Address lookup uses Android's geocoder. Opening directions shares the selected route locations with Google Maps. Additional photos are requested from external sources.

## Build from source

### Requirements

- JDK **17**
- Android SDK **35**
- Android Studio, or a command-line Android SDK installation
- Internet access for the first dependency download

The project pins Gradle **8.11.1** and Android Gradle Plugin **8.9.2**. The Android application is written in **Java**, with **SQLite** for local marker storage and **Python** for data preparation.

Open `android/` in Android Studio and let Gradle sync. Configure your SDK location through Android Studio, `ANDROID_HOME`, or an untracked `android/local.properties` file.

Alternatively, from the repository root on Windows:

```powershell
.\android\gradlew.bat -p android testDebugUnitTest lintDebug assembleDebug
```

On macOS or Linux:

```sh
bash android/gradlew -p android testDebugUnitTest lintDebug assembleDebug
```

The debug APK is generated at:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

This debug-signed build is for development and testing, not store distribution.

### Optional Windows tooling helpers

The setup script downloads project-local tools into `.tools/`. Setup requires network access, disk space, and Android SDK license acceptance.

```powershell
./scripts/setup-android-tools.ps1
./scripts/build-android.ps1
```

The build helper runs unit tests, Android lint, and APK assembly, then checks that the APK is **under 16,000,000 bytes**. After dependencies are cached:

```powershell
./scripts/build-android.ps1 -Offline
```

### Install on a phone

Enable USB debugging, connect your phone, and accept its debugging authorization prompt. With `adb` on your PATH:

```sh
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

If you used the Windows helper, its ADB executable is `.tools/android-sdk/platform-tools/adb.exe`.

## Historical-marker data

The bundled catalog is `android/app/src/main/assets/markers.sqlite`, built from Texas Historical Commission spreadsheet and GIS exports supplied for this project.

The current dataset contains:

- **17,369** source records.
- **15,208** records with resolved coordinates.
- **13,257** eligible records for automatic narration and marker discovery.

Eligibility requires valid matched coordinates, an inscription, an in-situ marker, and explicitly non-private access in the source data. Ambiguous matches, conflicting identifiers, missing text, and unsuitable access or condition records are excluded from automatic playback. Eligibility does not guarantee current public access or a safe stopping place.

Reading guides provide a short introduction or selected, simplified fact. Original inscriptions remain unchanged and are used for narration.

### Rebuild the catalog

Rebuilding is optional when the bundled SQLite asset is present. It requires the original workbook and shapefile, including projection and companion files. The current script expects the workbook under `Atlas*/Historical*.xlsx`, even when displaying command-line help, and defaults to `HistoricalMarkers_shp/HistoricalMarkers/HistoricalMarkers.shp` for geometry.

Using Python 3.12, preferably in a virtual environment, from the repository root:

```sh
python -m pip install -r pipeline/requirements.txt
python pipeline/build_data.py --help
python pipeline/build_data.py
python -m unittest discover -s pipeline -p 'test_*.py'
```

The script supports `--workbook`, `--shp`, `--output`, and `--report-dir` overrides. It leaves source exports unchanged, validates record identities, transforms shapefile geometry into latitude/longitude, and writes the SQLite asset and audit reports. It does not use unreliable coordinate attributes as a fallback.

See `reports/data-audit.json` for counts and source hashes, and `reports/data-issues.json` for records requiring review.

## Project structure

```text
android/                       Native Android app and Gradle configuration
  app/src/main/java/           Java UI, tour service, routing, and marker logic
  app/src/main/assets/         Bundled SQLite catalog and photo credits
  app/src/main/res/            Images, icons, and Android resources
  app/src/test/                Host-side Java unit tests
pipeline/                      Spreadsheet/GIS ingestion and Python tests
scripts/                       Build, verification, and media utilities
docs/                          Design notes, photo credits, and device checks
reports/                       Data audits and verification reports
```

## Testing and contributing

Bug reports, accessibility improvements, documentation fixes, and contributions are welcome. Include your Android version, steps to reproduce the issue, and expected behavior. Avoid sharing personal location history in public reports.

Keep changes focused and run the Android checks shown in the build instructions. Run the Python tests when changing the data pipeline. For location, audio, or background-service changes, also follow the [physical-device checklist](docs/device-testing.md). Unit tests cannot fully validate GPS reception, Bluetooth audio, or Android battery-management behavior.

Keep the APK below the project's 16 MB limit, preserve photo attribution, and keep original inscriptions separate from reading guides. Do not commit signing keys, credentials, local SDK installations, or personal device logs.

## Limitations

- Proximity is geographic: a nearby marker may be across a river, on another road, or inaccessible from your route.
- Marker information reflects the supplied exports and may not reflect current conditions.
- Narration depends on a compatible installed voice. GPS performance and background operation vary by device.
- The route overview is not turn-by-turn navigation. Use Google Maps for navigation and interact with the app when safely stopped or as a passenger.

## Credits and licensing

Historical-marker records and inscriptions come from the Texas Historical Commission exports used by this project. Routing uses OSRM and OpenStreetMap data through the FOSSGIS service.

Photographs retain their individual licenses and attribution requirements. See [photo credits](docs/photo-credits.md) and [image correction notes](docs/photo-straightening.md). Marker photographs also come from separate official sources; do not assume that every image or historical record shares one license.

**A source-code license has not yet been selected or added to this repository.** Add a `LICENSE` file before distributing the code as open source, and review redistribution terms for the bundled dataset and photographs separately.
