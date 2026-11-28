# Suggestions update

Installed version 0.7.0 (code 9) on the connected Pixel 8a on October 9, 2026.

The APK includes the unchanged, source-verified historical catalog: 17,369 spreadsheet records, of which 13,257 have accepted coordinates, text, In Situ condition and explicitly non-private access. Both automatic tours and suggestions use eligible records only. No debug practice-marker asset is packaged.

Suggestions ranks the 12 closest eligible records statewide by haversine distance. Foreground location is independent of narration; leaving the tab removes its location subscription. Results update with movement and show accuracy, stale-location messaging, straight-line distance, original inscriptions and map links. Photos remain on the left, descriptions on the right, with wrapping text that follows the font-size preference.

Three original, unmodified county photographs are bundled under `assets/marker-photos`:

- 5201010711: The City of Katy — https://historicalcommission.harriscountytx.gov/Historical-Markers/Historical-Marker-Inventory/Marker-Details/10711
- 5201010663: First United Methodist Church of Katy — https://historicalcommission.harriscountytx.gov/Historical-Markers/Historical-Marker-Inventory/Marker-Details/10663
- 5201011675: First Baptist Church of Katy — https://historicalcommission.harriscountytx.gov/Historical-Markers/Historical-Marker-Inventory/Marker-Details/11675

Credit: Harris County Historical Commission. Other images are retrieved only from the associated official Atlas image section. Each displayed photo provides its source link; no unrelated photograph substitutes for a missing image. Twelve original summaries are keyed to Atlas IDs in MarkerBlurbs; other cards explicitly identify source excerpts.

Verification: 21 unit tests passed; Android lint has zero errors (17 warnings); APK size 13,275,367 bytes. Package verification compares the bundled SQLite bytes with the catalog, verifies source file hashes against the ingestion audit, checks eligibility constraints, and confirms the absence of the test asset. On-device UI inspection confirmed real-marker suggestions, distances and all three bottom tabs. Photo coverage remains limited to available official records.
