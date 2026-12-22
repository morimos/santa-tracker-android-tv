# Licenses, attribution and changes

[Project overview](README.md)

Christmas Village TV is an independent, unofficial, non-commercial open-source project. Google does not publish, sponsor or endorse it. The project goal does not change any license terms. The [original Android license](LICENSE) is preserved. The app includes [license texts and source manifests](santa-tracker/src/main/assets/legal) and a [German summary of modifications](santa-tracker/src/main/assets/legal/NOTICE.txt) under *Quellen und Lizenzen*.

## Upstream projects

### [Google Santa Tracker Android, ee84db8e](https://github.com/google/santa-tracker-android/tree/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9)

Modernized the `santa-tracker` application and original `tracker` library for Android TV. The native village is the entry point.

© 2019 Google LLC. [Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0).

### [Google Santa Tracker Web, 569b9e88](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674)

Adapted the village and its activities for TV. Implemented the schedule from `static/scenes/modvil/elements/maputils.js` as a local calendar. The TV project maintains its own itinerary below.

© Google LLC. [Web license](santa-tracker/src/main/assets/legal/Google-Santa-Tracker-Web.txt).

## Artwork, sound and activities

The [upstream web license](santa-tracker/src/main/assets/legal/Google-Santa-Tracker-Web.txt) covers images and audio under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). It covers other files, including code, text, animation data and 3D models, under Apache 2.0 unless separate terms apply. The linked manifests record source paths and SHA-256 digests.

[Village and controls](#village-and-controls) · [Journey and map](#journey-and-map) · [Village activities](#village-activities) · [Posters and calendar](#posters-and-calendar) · [Fonts](#fonts) · [Libraries](#libraries-and-build-tools) · [Trademarks](#project-contributions-and-trademarks)

### Village and controls

#### [Offline languages](docs/translations.md)

© 2020 Google LLC. Selected messages from [46 Web catalogs](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/_messages), grouped the story by page using the Web story model and added project-authored TV controls and instructions. Text is covered by Apache 2.0.

[Languages](santa-tracker/src/main/assets/legal/languages-sources.json)

#### Village and cinema

© 2020 Google LLC. Rasterized, grouped and cropped layers for Canvas. Adapted motion, sound and cards to the remote. Combined village layers with English and German titles for the TV banners.

[Village](santa-tracker/src/main/assets/legal/village-sources.json)

#### Village menu

© 2020 Google LLC. Native D-pad adaptation of [santa-cardnav](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/src/elements/santa-cardnav.js), its stylesheet, `santa-card` and `santa-card-player` under Apache 2.0. The grid reuses packaged village artwork and translations, adds TV focus, and replaces the install prompt with local options.

#### Village pictures and high scores

© 2019 Google LLC. [Google Santa Tracker Android](https://github.com/google/santa-tracker-android/tree/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9) artwork under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The TV app scales and arranges the camera elf, winning elf, mountain backdrop and finish banner at runtime. All four WebP files are unchanged.

[Collection artwork](santa-tracker/src/main/assets/legal/collection-sources.json)

#### [Card focus sounds](santa-tracker/src/main/assets/legal/village-focus-sources.json)

© 2020 Google LLC. 26 unmodified Web menu recordings under CC BY 4.0. Scene selection and levels adapted for the TV remote from Apache 2.0 code.

#### [Family Guide](santa-tracker/src/main/assets/legal/family-guide-sources.json)

© 2020 Google LLC. Web family guide topic order and layout adapted for remote navigation under Apache 2.0. Hero illustration and two activity previews copied unchanged under CC BY 4.0. Localized text is recorded in the language manifest.

#### [Village details](santa-tracker/src/main/assets/legal/village-details-sources.json)

© 2020 Google LLC. Adapted Web selection logic for an independent, offline December calendar. Rasterized featured SVG icons and the three weather clouds as lossless WebP. Adapted snow, wind and elf effects for the TV canvas. Copied the square, cinema and station loops, two skier variations and three surprise cues unchanged. Adapted the Web interlude timing and copied the loader animation and two transition cues unchanged. Adapted the button and menu footer styles and copied the Santa menu illustration unchanged. Code under Apache 2.0 and art and audio under CC BY 4.0.

#### Science Lab (Forschungslabor)

© 2020 Google LLC. Rasterized the [Science Lab](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/img/modules/sciencelab) and divider SVGs. Reused the loop, scroll and card animations, preview images and sounds 14801 and 14802 unchanged. Adapted Web timing, sound triggers, focus and preview controls to Android TV.

[Village](santa-tracker/src/main/assets/legal/village-sources.json)

#### Toy Workshop (Spielzeugwerkstatt)

© 2020 Google LLC. Combined and scaled the [Toy Making](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/img/modules/toymaking) backgrounds, cropped transparent foreground pixels and rasterized the divider. Retained the scroll and card animations, three preview images and five audio clips (14805, 14823–14826) unchanged. Extracted German titles and added TV navigation, cue handling and preview descriptions.

[Village](santa-tracker/src/main/assets/legal/village-sources.json)

#### Christmas kitchen (Weihnachtsküche)

© 2020 Google LLC. Scaled the [kitchen layers](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/img/modules/kitchen), cropped transparent rows and rasterized the divider. The room loop, three card animations, three preview illustrations and audio clips 14810 and 14815 are unchanged. Adapted the layout, sound timing, focus and preview controls for TV.

[Village](santa-tracker/src/main/assets/legal/village-sources.json) and [titles](santa-tracker/src/main/assets/legal/languages-sources.json)

#### Reindeer Daycare

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/img/modules/nursery). Resized the background, rendered the divider and extended the wall for a three-column TV layout. Kept two Lottie layers, three card animations, three preview images and two recordings unchanged. Images and audio use CC BY 4.0. Other files use Apache 2.0.

[Reindeer Daycare](santa-tracker/src/main/assets/legal/nursery-sources.json)

#### Greenhouse

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/img/modules/greenhouse). Reused two scaled PNGs and two Lottie layers from the [animation demo](santa-tracker/src/main/assets/legal/village-sources.json). Rasterized the divider. Retained the card animations, previews and both recordings unchanged. Adapted scrolling, timing and focus for TV. Images and audio use CC BY 4.0. Other files use Apache 2.0.

[Greenhouse](santa-tracker/src/main/assets/legal/greenhouse-sources.json)

#### Gift Wrapping

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/img/modules/wrapping). Rasterized the divider and two SVG layers. Retained the room animations, three card animations, previews and five recordings. Adapted scrolling, timing and focus for TV. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Gift Wrapping](santa-tracker/src/main/assets/legal/wrapping-sources.json)

#### Christmas Disco

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/img/modules/disco). Rescaled the room, rasterized the divider and adapted the camera and focus to TV. Preserved the two room animations, three card animations, previews and two recordings. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Christmas Disco](santa-tracker/src/main/assets/legal/disco-sources.json)

#### Reindeer Gym

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/img/modules/gym). Scaled the background, tiled the divider and aligned the two loops, three cards and five sounds with the TV controls. Elf Glider uses the original social preview. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Reindeer Gym](santa-tracker/src/main/assets/legal/gym-sources.json)

#### Village finale

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/img/modules/footer). Rasterized the desktop background, aligned both animated cards for D-pad use and retained the Present Drop preview. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Village finale](santa-tracker/src/main/assets/legal/footer-sources.json)

#### Gingerbread Playroom

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/img/modules/android). Composes the two PNG layers, two loops, divider, two recordings and four game cards for a single TV row. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Gingerbread Playroom](santa-tracker/src/main/assets/legal/playroom-sources.json)

### Journey and map

#### Android journey

© 2019 Google LLC. Adapted the [Android tracker](https://github.com/google/santa-tracker-android/tree/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker) for the offline TV journey, including camera timing (`FollowSantaAnimator` and `CurrentPathAnimation`), flight and landing views (`MoveAroundSanta` and `AtLocation`), destination markers and parcel motion (`SantaMarker` and `PresentMarker`). The [return countdown](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/FollowSantaButton.kt) and [return camera](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/TrackerMapFragment.kt) use the TV remote. The manual camera turn and greeting adapt `TrackerMapFragment.whirl`, `SantaMarker` and `TrackerSoundPlayer` for the offline map. Adapted [map interaction, stop zoom and automatic refocusing](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker.js), elapsed-time and spherical calculations and the [nearest-stop calculation and time zone fallback](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/maputils.js) from Google Santa Tracker Web, © 2020 Google LLC. The TV version uses the point chosen with the D-pad or the TV time zone to suggest a city on the bundled route and waits for confirmation. Code under Apache 2.0. Map outlines use the existing public-domain Natural Earth data.

[Route](tracker/src/main/assets/legal/tracker-route.json)

#### Homecoming

© 2020 Google LLC. The [Web camera](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker.js#L194-L200) and [trail](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/maputils.js#L543-L565) inform the TV return to world view. The recap reuses the credited map, village and postcard art.

[Design and data flow](docs/development/architecture.md#homecoming-and-recap)

#### Tracker graphics and audio

© 2019 Google LLC. [Original Android materials](https://github.com/google/santa-tracker-android/tree/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9) from tracker, common and wearable under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Kept graphics and audio bytes unchanged, renamed audio resources and adapted the five gift sprites’ motion, animation, layout, icon rendering and playback for TV.

[Artwork and sound](tracker/src/main/assets/legal/tracker-art.json)

#### Offline map

Made with [Natural Earth](https://www.naturalearthdata.com/about/terms-of-use/). The [1:50m Admin 0 countries dataset, version 5.1.2](https://raw.githubusercontent.com/nvkelso/natural-earth-vector/f1890d9f152c896d250a77557a5751a93d494776/geojson/ne_50m_admin_0_countries.geojson) is in the public domain. The importer selects country codes and polygon rings, projects and encodes them for local display.

[Natural Earth source and digest](santa-tracker/src/main/assets/legal/traditions-sources.json)

#### Itinerary

[GeoNames geographical database](https://www.geonames.org/), [cities500](https://download.geonames.org/export/dump/cities500.zip), retrieved 20 December 2026, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Christmas Village TV contributors selected 600 locations, edited names, retained IDs, country codes, zones, coordinates and populations, and added the sequence, stage numbers, timing and gift allocation. The adapted tables are distributed under CC BY 4.0.

[Source table](tools/route/stops.tsv) and [changes and digests](tracker/src/main/assets/legal/tracker-route.json)

#### Embedded village map

© 2020 Google LLC. The [Web village](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/index.html) and [map controls](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker.js) are adapted for the D-pad, offline pan and zoom, and transitions to Fullscreen under Apache 2.0. The [divider](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/img/divider-tracker.svg) is converted to PNG and tiled under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The preview adapts the two inline SVG icons in [modvil-tracker-stats.js](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker-stats.js) to native paths and the [mailbox animation](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker-mailbox.js) (© 2026 Google LLC) to the cropped map. It reuses the credited postcard artwork and localized Web labels.

[Map sources](tracker/src/main/assets/legal/tracker-map.json) and [messages](santa-tracker/src/main/assets/legal/languages-sources.json)

#### TV map

© 2020 Google LLC. [Sleigh and chimney artwork](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/img/sleigh), [markers and village illustrations](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/img/tracker) under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Copied PNG and GIF files unchanged, scaled and cropped at display time. Rasterized the SVG layers and effects to lossless WebP. Adapted the [tracker presentation](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements), [map palette](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/src/deps/mapstyles.json) and [sleigh motion](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/src/elements/santa-santa.scss) for native offline drawing under Apache 2.0.

[Map sources and changes](tracker/src/main/assets/legal/tracker-map.json)

#### North Pole and takeoff

© 2020 Google LLC. Adapted the Web [countdown](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/src/elements/santa-countdown.js), [ribbon and motion](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/src/elements/santa-countdown.scss) and [time calculations](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/src/lib/time.js) for the TV canvas. The village and both maps share the ribbon, rolling numbers and finale. The December preview uses the bundled map artwork. Adapted [Android map and sound cues](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/TrackerMapFragment.kt), © 2019 Google LLC, to the offline clock. Code under Apache 2.0. Reused the bundled recordings under CC BY 4.0.

[Countdown](santa-tracker/src/main/java/com/google/android/apps/santatracker/village/LaunchFinale.kt) and [recordings](tracker/src/main/assets/legal/tracker-art.json)

#### Travel journal

© 2019 Google LLC. Adapted Android's [destination list](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/viewmodel/TrackerViewModel.kt) and [wide layout](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/res/layout-w700dp/activity_tracker.xml) under Apache 2.0 for the remote and offline route. The optional timeline sidebar also adapts the Android card list. Both layouts scale the credited Web postcard illustrations at runtime.

[Design and data flow](docs/development/architecture.md#travel-journal)

#### Updates from Santa

The [Android update card](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/res/layout/card_update.xml) and mixed card list (© 2019 Google LLC) inform the TV layout. The TV version reuses the credited Santa avatar and the Web heading, takeoff and nearby messages (© 2020 Google LLC). The project supplies the remaining messages and the offline schedule. No external feed is included.

[Tracker art](tracker/src/main/assets/legal/tracker-art.json) and [messages](santa-tracker/src/main/assets/legal/languages-sources.json)

#### Holiday fact cards

The [Android fact card](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/res/layout/card_factoid.xml) inspired the reader (© 2019 Google LLC). The TV version unlocks the 20 Holiday Traditions illustrations and texts above in route order. It adds the localized Web heading `tracker_world_facts` and uses the existing artwork scaled for TV. No external feed entries, sponsor artwork or endorsement are included.

[Illustrations](santa-tracker/src/main/assets/legal/traditions-sources.json) and [messages](santa-tracker/src/main/assets/legal/languages-sources.json)

#### Santa's mailbox

© 2026 Google LLC. [Postcard artwork](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/img/postcards) under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Copied 190 small WebP illustrations, the postmark and mailbox. Rasterized five stickers and the stamp frame, used a reindeer on the stamp and typeset the city and local arrival date. Adapted the [Web components](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements) for TV and selected [postcard messages](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/_messages_postcards) in 46 languages under Apache 2.0. The TV tracker adapts the [preview interaction and delivery path](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker-mailbox.js#L182-L317) and [mailbox animation](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker-mailbox.scss#L106-L116) for a remote control and two native map layouts. The TV dictionaries adapt the Cairns, Charleston and Hilo greetings to the local itinerary. The [city index](tools/route/postcards.tsv) uses the GeoNames attribution above. See the [art manifest](tracker/src/main/assets/legal/tracker-postcards.json) and [language manifest](santa-tracker/src/main/assets/legal/languages-sources.json).

#### Compact dashboard and screen timer

© 2019 Google LLC. Adapted Android's [layout](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/res/layout/card_dashboard.xml), counter timing and [screen timer](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/TrackerActivity.kt#L388-L397). © 2020 Google LLC. Adapted the [Web statistics](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker-stats.js) and styles to the local itinerary under Apache 2.0.

[Design and data flow](docs/development/architecture.md#compact-dashboard-and-screen-timer) · [Messages](santa-tracker/src/main/assets/legal/languages-sources.json)

### Village activities

#### Gift Slingshot

Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/boatload). Rasterizes the riverbank, boats, icebergs, launcher and elf. Adapts the original release timing to the D-pad. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Gift Slingshot](santa-tracker/src/main/assets/legal/boatload-sources.json)

#### Memory Match

Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/matching). Extracts ten door layouts and their patterns, rasterizes the house and door sprites, and packs the sounds. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Memory Match](santa-tracker/src/main/assets/legal/matching-sources.json)

#### Santa Postcards

Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/postcard). Crops eight backgrounds and eight characters from the original strips and keeps the editor sprites and sounds. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Santa Postcards](santa-tracker/src/main/assets/legal/postcard-sources.json)

#### Present Delivery

Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/latlong). Packs the map, conveyor, parcel labels and effects. Adds D-pad targeting and shape cues on TV. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Present Delivery](santa-tracker/src/main/assets/legal/latlong-sources.json)

#### Santa Selfie (Weihnachtsmann-Selfie)

© 2015 Google Inc., © 2026 Google Inc. and © 2020 Google LLC. Adapted tools, beard physics, colors and motion to Canvas and the D-pad.

[Santa Selfie](santa-tracker/src/main/assets/legal/selfie-sources.json)

#### Elf Maker (Wichtelkiste)

© 2020 Google LLC. Rasterized variants, menus and body parts. Implemented native color selection, movement and portrait export.

[Elf Maker](santa-tracker/src/main/assets/legal/elfmaker-sources.json)

#### Ollie Under The Sea (Ollie im Meer)

© 2020 Google LLC. Retained illustrations, sound and transitions. Assembled German text and adapted input and water motion.

[Storybook](santa-tracker/src/main/assets/legal/storybook-sources.json)

#### Code Lab (Code-Labor)

Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. Adapted [Code Lab](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/codelab) to a native Kotlin editor, remote controls and Canvas animation. Extracted map data and German messages, rasterized SVG artwork and retained the two puzzle PNGs and eight sound clips unchanged.

[Code Lab](santa-tracker/src/main/assets/legal/codelab-sources.json)

#### Gumball Tilt (Lolli-Flipper)

Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. Adapted [Gumball](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/gumball) and shared scoreboard and level transitions for native TV controls. Extracted active boards, rasterized background and sprites, kept fourteen sound files unchanged and reused the shared Railroad music and overlays.

[Gumball](santa-tracker/src/main/assets/legal/gumball-sources.json)

#### Railroad Ride (Bimmelbahnfahrt)

© Google LLC. `present-system.js` © 2023 Google LLC and `scoreboard.js` © 2015 Google Inc. Converted the workshop and gift, sampled animation, adapted aiming and throwing, and rasterized the pause and game-over art from `static/img/overlay`.

[Railroad](santa-tracker/src/main/assets/legal/railroad-sources.json)

#### Present Bounce (Geschenkeautomat)

Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. Adapted [Present Bounce](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/presentbounce), the shared scoreboard and level transitions for native TV controls. Extracted ten boards, rasterized and animated SVG layers, applied the original Sass colors and retained thirteen sound effects unchanged. Music and other effects reuse the Railroad, Code Lab and Gumball assets.

[Present Bounce](santa-tracker/src/main/assets/legal/presentbounce-sources.json)

#### Elf Express (Wichtel-Express)

© 2020 Google LLC. Adapted [Elf Express](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/elfexpress) to native Kotlin and Android Canvas with D-pad controls. Extracted eight wave definitions, rasterized 81 SVG layers, retained six Ogg effects unchanged and reused shared music and level cues. The language packs include the original messages and separate TV instructions.

[Elf Express](santa-tracker/src/main/assets/legal/elfexpress-sources.json)

#### Snowball Storm (Schneeballsturm)

© 2020 Google LLC. Adapted [Snowball Storm](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/snowball) for Kotlin, OpenGL ES, Canvas and remote controls. Sampled the original animated elf mesh, extracted the two local modes, converted the cloud, parachuting elf and loss artwork to WebP and retained eight PNGs and ten Ogg effects unchanged. Reused the pause and trophy artwork, music and a pickup cue. Added TV text for mode selection and results. The reference includes `js/constants.js`, Copyright 2018 Google Inc. All rights reserved.

[Snowball Storm](santa-tracker/src/main/assets/legal/snowball-sources.json) · [Languages](santa-tracker/src/main/assets/legal/languages-sources.json)

#### Holiday Traditions

Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. Adapted [the Web scene](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/traditions), map styling, viewports, marker data and reading order to Kotlin and remote navigation. Reused the 20 PNG illustrations, two pin strips, audio clips 13622 and 842 and localized messages. Rasterized four SVG icons.

[Traditions](santa-tracker/src/main/assets/legal/traditions-sources.json) and [languages](santa-tracker/src/main/assets/legal/languages-sources.json)

#### Translations

Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. Adapted [the Web language desk](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/translations) to Kotlin, including phrase order, timing and shuffle. Extracted the four expressions, rasterized the inline SVG artwork and shared controls, cropped the room and separated moving elements. Kept the four Elvish Ogg recordings (6043, 6041, 6040 and 6039) unchanged and reused music 13622. Android provides any other voices at runtime. No voice models or synthesized speech files are distributed.

[Translations](santa-tracker/src/main/assets/legal/translations-sources.json) and [languages](santa-tracker/src/main/assets/legal/languages-sources.json)

#### Build & Bolt

© 2020 Google LLC. Adapted the [Web workshop](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/buildandbolt) to Kotlin, including ten level layouts, timing, physics and scoring. Rasterized 97 SVGs. Retained the nine Lottie animations, five platform PNGs and 29 Ogg recordings unchanged. Added local controller pairing, pause controls and TV instructions. Images and audio use CC BY 4.0. Code, text and animation data use Apache 2.0.

[Build & Bolt](santa-tracker/src/main/assets/legal/buildandbolt-sources.json) and [languages](santa-tracker/src/main/assets/legal/languages-sources.json)

#### Quick Draw

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/speedsketch). Copyright 2015 Google Inc. All rights reserved. Rasterized 31 reference pictures and 12 interface SVGs. Reused the original marker sound. Adapted the prompts, timing and feedback. The local matcher uses original project examples. Images and audio use CC BY 4.0. Other files use Apache 2.0.

[Quick Draw](santa-tracker/src/main/assets/legal/speedsketch-sources.json)

#### Santa’s Canvas

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/santascanvas). Copyright 2015 Google Inc. All rights reserved. Copyright 2017 Google Inc. All rights reserved. Resized and packed artwork into 755 images and adapted the drawing tools, palettes, snow and undo history. Kept 32 recordings unchanged. Images and audio use CC BY 4.0. Other files use Apache 2.0.

[Santa’s Canvas](santa-tracker/src/main/assets/legal/santascanvas-sources.json)

#### Snowbox

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/snowbox). Triangulated, centred and scaled 13 OBJ meshes and converted their texture coordinates and normals. Included eight PNGs, nine JPEGs and eleven recordings unchanged. Implemented the renderer, physics, D-pad editor and GIF encoder locally. Images and audio use CC BY 4.0. Other files use Apache 2.0.

[Snowbox](santa-tracker/src/main/assets/legal/snowbox-sources.json)

#### Elf Jetpack

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/jetpack). Copyright 2015 Google Inc. All rights reserved. Adapted ten stages, flight and scoring for D-pad input. Rasterized four SVGs. Reused eight PNGs and nine recordings unchanged. Images and audio use CC BY 4.0. Other files use Apache 2.0.

[Elf Jetpack](santa-tracker/src/main/assets/legal/jetpack-sources.json)

#### Santa Search

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/santasearch). Copyright 2015 Google Inc. All rights reserved. Rendered four maps as tiles and separate character overlays. Adjusted a hit area, removed one duplicate and exposed an obscured figure. Added a remote-controlled cursor, zoom and hints. Kept eight recordings unchanged. Images and audio use CC BY 4.0. Other files use Apache 2.0.

[Santa Search](santa-tracker/src/main/assets/legal/santasearch-sources.json)

#### Penguin Dash

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/penguindash). Copyright 2015 Google Inc. All rights reserved. Converted ten courses to level data. Repacked seven sprite strips without resampling. Kept 41 PNGs and ten recordings unchanged. The native water background uses Google wave sprites. The Web video is excluded. Images and audio use CC BY 4.0. Other files use Apache 2.0.

[Penguin Dash](santa-tracker/src/main/assets/legal/penguindash-sources.json)

#### Elf Ski

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/elfski). Copyright 2017, 2018 Google Inc. All rights reserved. Converted model and gift geometry, rasterized three SVGs and reused the textures and ski audio. Adapted the slope and skiing to OpenGL ES and D-pad controls. The noise permutation comes from [noise.js](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/third_party/lib/noise/noise.js) (2012-03-09), public domain by Stefan Gustavson, optimized by Peter Eastman and converted to JavaScript by Joseph Gentle. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Elf Ski](santa-tracker/src/main/assets/legal/elfski-sources.json)

#### Season of Giving

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/seasonofgiving). Copyright 2015 Google Inc. All rights reserved. Converted 36 images into a WebP atlas and reused three recordings. Adapted the gallery, drawing and local export. Organization names identify the subjects of the translated descriptions. They belong to their respective owners and imply no endorsement. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Season of Giving](santa-tracker/src/main/assets/legal/seasonofgiving-sources.json)

#### Reindeer Racer

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/racer). Copyright 2015 Google Inc. All rights reserved. Retained five PNGs and eleven recordings. Rasterized the loading illustration. Adapted the course, sleigh physics and controls to Android TV. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Reindeer Racer](santa-tracker/src/main/assets/legal/racer-sources.json)

#### Code Boogie

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/codeboogie). Copyright 2015 Google Inc. All rights reserved. Adapted nine dances, freestyle and feedback to a native block editor. Packed 101 images and retained 22 recordings. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Code Boogie](santa-tracker/src/main/assets/legal/codeboogie-sources.json)

#### Elf Jamband

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/jamband). Copyright 2015, 2016 Google Inc. All rights reserved. Sampled animation styles, converted 77 images and retained 31 recordings. Adapted instrument placement, audio mixing and local storage to Android TV. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Elf Jamband](santa-tracker/src/main/assets/legal/jamband-sources.json)

#### Wrap Battle

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/wrapbattle). Copyright 2016 Google Inc. All rights reserved. Converted animation sheets, scene art and four rhythm charts for a landscape display. Adapted scoring and controls for a D-pad. Retained 41 recordings. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Wrap Battle](santa-tracker/src/main/assets/legal/wrapbattle-sources.json)

#### Map Quiz

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/mercator). Copyright 2015 Google Inc. All rights reserved. Packed ten levels, localized labels, three graphics and four effects. Used the existing public-domain Natural Earth map in place of online maps. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Map Quiz](santa-tracker/src/main/assets/legal/mercator-sources.json)

#### Elf Glider

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/glider). Copyright 2015 Google Inc. All rights reserved. Adapted steering and gift drops, converted 48 graphics, indexed the buildings and retained two recordings. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Elf Glider](santa-tracker/src/main/assets/legal/glider-sources.json)

#### Reindeer Runner

© 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/runner). Copyright 2015 Google Inc. All rights reserved. Adapted jumping and sliding to TV. Kept four PNGs and three recordings, rasterized 63 graphics and cropped or scaled effects for the track. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Reindeer Runner](santa-tracker/src/main/assets/legal/runner-sources.json)

#### Snow Dodgeball

Copyright 2025 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/snowdodgeball). Adapted team selection, throwing, dodging and the tutorial. Converted the ball, retained the gift art and elf animations and reused existing audio and Build & Bolt animations. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Snow Dodgeball](santa-tracker/src/main/assets/legal/snowdodgeball-sources.json)

#### Present Drop

Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. [Web source](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/presentdrop). Adapted movement and gift drops to the remote. Kept seven images and two recordings and shared nine more with existing activities. Images and audio use CC BY 4.0. Other Google files use Apache 2.0.

[Present Drop](santa-tracker/src/main/assets/legal/presentdrop-sources.json)

### Posters and calendar

The three unmodified poster images (`likealight.png`, `yulelog.png` and `penguinproof.png`) are © Google LLC, CC BY 4.0, from [prod/images/og](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/prod/images/og). The TV view draws its own controls, labels and focus frames. The ordering follows the [original village cards](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/index.html#L434-L436). The season follows [maputils.js](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/maputils.js#L36-L68). The [village manifest](santa-tracker/src/main/assets/legal/village-sources.json) records these inputs.

The [fireplace loop](santa-tracker/src/main/assets/legal/cinema-sources.json) is an unchanged MP3 from Google Santa Tracker Web, © Google LLC, CC BY 4.0. The cinema reuses the credited Ollie, Snowbox and village soundtracks. The three shows are original Canvas scenes displaying locally saved artwork.

The poster credits apply only to the images. Rights to play the films and use external streaming infrastructure remain unresolved. The app includes no movies, playback endpoints or streaming client.

## Fonts

Both fonts are unmodified. The SIL Open Font License 1.1 and original notices accompany the app.

- [Google Sans](https://github.com/google/fonts/tree/main/ofl/googlesans) © 2025 The Google Sans Project Authors. See the [OFL](santa-tracker/src/main/assets/legal/googlesans-OFL.txt) and [trademark notice](santa-tracker/src/main/assets/legal/googlesans-TRADEMARKS.md).
- [Lobster](https://github.com/google/fonts/tree/main/ofl/lobster) © 2010 The Lobster Project Authors. “Lobster” is a Reserved Font Name. See the [OFL](santa-tracker/src/main/assets/legal/lobster-OFL.txt).

## Libraries and build tools

The [library inventory](santa-tracker/src/main/assets/legal/libraries.txt) lists the resolved components and versions. The following Android dependencies use [Apache 2.0](santa-tracker/src/main/assets/legal/Google-Santa-Tracker.txt).

- [AndroidX](https://android.googlesource.com/platform/frameworks/support/) by the Android Open Source Project. [Kotlin](https://github.com/JetBrains/kotlin), [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) and [Java annotations](https://github.com/JetBrains/java-annotations) by JetBrains and contributors.
- [Guava](https://github.com/google/guava) and related components by Google and contributors.
- [Lottie Android 6.4.1](https://github.com/airbnb/lottie-android) by Airbnb and [Okio 1.17.6](https://github.com/square/okio/tree/okio-parent-1.17.6) by Square and contributors.

Gumball and Present Bounce share the physics library used by the original [Android module](https://github.com/google/santa-tracker-android/tree/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/gumball), © 2019 Google LLC, Apache 2.0. Gradle resolves [JBox2D 2.2.1.1](https://repo.maven.apache.org/maven2/org/jbox2d/jbox2d-library/2.2.1.1/), Copyright (c) 2013, Daniel Murphy. All rights reserved. The [BSD 2-Clause license and disclaimer](santa-tracker/src/main/assets/legal/jbox2d-LICENSE.txt) ship with the application.

Kotlin's `MathJVM.kt` includes functions derived from work by Eric Ford and Hubert Holin, © 2001, under the [Boost Software License 1.0](santa-tracker/src/main/assets/legal/boost-LICENSE.txt). See the [Kotlin third-party inventory](https://github.com/JetBrains/kotlin/blob/v1.9.24/license/README.md).

Sound mapping refers to `static/third_party/lib/klang/config.js`. The project includes the full [Plan8 Production MIT notice](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/third_party/lib/klang/LICENSE) in the [bundled credits](santa-tracker/src/main/assets/legal/NOTICE.txt). The Klang engine is excluded.

The Gradle 8.7 wrapper downloads a distribution with a pinned checksum. The [Gradle license](gradle/wrapper/LICENSE) and [notice](gradle/wrapper/NOTICE) cover that distribution. Gradle and the test tools stay outside the app. The optional [importers](tools) use separately installed tools. Their dependencies and the entire web checkout are external to this tree.

## Project contributions and trademarks

The [README banner](docs/images/banner.webp) is a new AI-generated winter illustration for this project. The six [app screenshots](docs/images) show the English interface of version 0.52.0 running on the Android TV emulator. The tracker uses the built-in journey simulation. The artwork, map data and fonts visible in the screenshots retain the credits and terms listed above.

© 2026 Christmas Village TV contributors. Original Kotlin, tooling, tests, TV translations and documentation are under [Apache 2.0](LICENSE). The project-authored [tree icon](santa-tracker/src/main/res/drawable/app_icon.xml) and image elements of the TV banners use [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

The release banners in [English](santa-tracker/src/main/res/drawable-xhdpi/tv_banner.png) and [German](santa-tracker/src/main/res/drawable-de-xhdpi/tv_banner.png) combine adapted Google artwork with new titles. The [English](santa-tracker/src/debug/res/drawable-xhdpi/tv_banner.png) and [German](santa-tracker/src/debug/res/drawable-de-xhdpi/tv_banner.png) debug banners also identify the test build. Rights in the originals remain with their owners.

Android is a trademark of Google LLC. Google, Google Home, Google Sans and Android TV are trademarks of Google LLC. The speaker in Translations is part of the original scene artwork and has no connection to a smart speaker service. The upstream project names, German village heading and historical Java namespace identify the source material and platform. No endorsement or general trademark license is implied.

When redistributing material, keep the applicable licenses, disclaimers, copyright, source and trademark notices, and identify modifications. See [NOTICE](NOTICE) and the [asset guide](docs/development/assets.md).
