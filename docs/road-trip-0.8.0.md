# Road Trip 0.8.0

Version 0.8.0 (code 10) installed on the Pixel 8a on October 9, 2026. APK: 13,320,529 bytes, below 16,000,000.

## Experience

- Four bottom tabs: Tour, Suggestions, Road Trip, Settings.
- Road Trip requests a fresh starting location when empty; a typed starting address or coordinates also works. Users enter a destination and confirm geocoder address matches.
- Spacing choices: 5, 10, 15, 20, 30 and 60 minutes.
- Target stop count is floor(estimated driving seconds / spacing seconds). The page displays the arithmetic and available candidate count. A selection helper spreads up to nine choices across the route; users can change the choices.
- A small native route overview shows the original road geometry and selected markers, without an embedded maps SDK.
- Matching uses spherical distance to route segments, not a straight line between endpoints. All candidates must be within 8,046.72 meters (five miles) of the original route. Within timing windows, nearer-road candidates are preferred. Timing uses step durations distributed over each step's geometry; it is approximate and excludes live traffic, detours and visits. Empty windows remain gaps.
- Selected stops are reviewed with another driving-route request to estimate additional driving time, then sent in travel order to Google Maps. Nine-waypoint limit is enforced; browser fallback permits at most three. Google Maps can calculate different roads. Five-mile eligibility applies to the planner's original route, not subsequent Google Maps rerouting.

## Free routing

No Google Cloud project, billing account, API key or paid fallback is used. Routing comes from the FOSSGIS OSRM car service at https://routing.openstreetmap.de/routed-car/route/v1/driving/. Requests are explicit, serialized and spaced at least 1.1 seconds apart. The app identifies itself, displays attribution and links to the service/privacy page and OpenStreetMap's map-correction page.

The public service allows light use, not heavy production traffic. Before a large distribution, revisit capacity and deployment in accordance with its policy. It is not an unlimited or guaranteed service. Start/destination/selected-stop coordinates are sent to the routing provider. Local marker matching does not upload the historical catalog. Address lookup uses Android's geocoder.

Sources:
- https://routing.openstreetmap.de/about.html
- https://project-osrm.org/docs/v5.24.0/api/
- https://developers.google.com/maps/documentation/urls/get-started

## Reading guides

All marker cards now use the same reading-guide path. Twelve existing editorial summaries remain. Other cards use a concise standalone fact with conservative vocabulary simplification when suitable; otherwise they introduce the marker and its catalog topics in complete sentences. These are reading guides, not a claim that every historical inscription has received a full human rewrite. Original inscriptions remain unchanged and separately available.

The complete 17,369-record catalog was checked for nonempty, sentence-ended guide output without truncated ellipses. In the general guide generator, 9,912 records use topic introductions because no suitable short standalone fact was selected. Samples and counts are in `reports/road-trip-check/reading-guide-audit.txt`.

## Verification

- 34 unit tests passed; Android lint reported zero errors.
- A real Katy–Austin OSRM route was fetched: about 147 minutes and 134 miles, with 1,888 geometry points.
- Live-route matching verified every spacing option, unique markers, minimum spacing, the five-mile bound, travel order and URL length. At 20-minute spacing, six suitable candidates were found; sparse intervals are not filled with fabricated markers.
- Package installed successfully; on-device screen inspection verified four tabs and automatic starting-location population. End-to-end Google Maps navigation was not started during verification.
