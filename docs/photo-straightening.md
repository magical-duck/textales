# Photo straightening — 2026-10-05

Built-in image generation tool, edit mode, one call for each original photograph. Inspected the outputs for level facade horizontals and upright building verticals. Exported to JPEG quality 91 for the app's 16 MB package limit. Source credits and adaptation notices remain in the app.

## Saved assets

- android/app/src/main/res/drawable-nodpi/alamo_photo.jpg
- android/app/src/main/res/drawable-nodpi/reunion_photo.jpg

## Alamo prompt

Edit this photograph only to straighten the Alamo. Apply precise architectural perspective and roll correction: door jambs and facade verticals must be vertical, and window sills and the long facade courses horizontal. Retain the entire recognizable curved parapet and facade, original stone details, doors, windows, lawn, trees, lighting, and photographic realism. No new architectural features, no stylization, no text. Make the building look upright and level, not leaning or slanted. Preserve the landscape composition.

## Reunion Tower prompt

Edit this photograph only to straighten Reunion Tower and the adjacent buildings. Apply precise architectural perspective/keystone and roll correction so the tower shaft and all building verticals are parallel to the image's vertical axis, not leaning. Preserve the full spherical observation deck, shaft, glass hotel, trees, blue sky, clouds, materials, lighting and all real architectural details. No redesign, no added objects or text, no stylization. Keep the landscape composition with the full tower clearly visible.


## Verification

Version 0.6.1 / code 8. Build, 17 host unit tests, and Android lint passed on 2026-10-05. APK size: 11,114,747 bytes. Both packaged images were checked byte-for-byte against the corrected workspace assets.
