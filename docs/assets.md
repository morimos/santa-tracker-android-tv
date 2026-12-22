# Artwork, sound and source verification

[Overview](../README.md) · [Architecture](architecture.md) · [Import scripts](../tools) · [Source manifests](../santa-tracker/src/main/assets/legal)

The checked-in assets are ready for a normal build. Run the importers only when deliberately updating those files. They overwrite files under `santa-tracker/src/main`. Work in a clean, disposable checkout when comparing results.

## Verify the packaged inputs

Use Python 3.9 or later from the repository root. The verifier uses the standard library and runs offline.

```sh
python3 tools/verify-sources.py
python3 tools/import_languages.py --check
```

The verifier compares SHA-256 digests for generated assets, raw audio, fonts and both launcher banners. The [village manifest](../santa-tracker/src/main/assets/legal/village-sources.json) records the standard banner in `androidSHA256` and the test banner in `debugSHA256`. The language check independently rebuilds each pack in memory using the [TV dictionaries](../translations) and the Google text recorded in the packs. See [Contributing translations](translations.md) for the offline edit cycle. It checks the source manifest's permission declarations and verifies that the three posters match the credited images. The tree icon is project-authored vector art. Its attribution is in [the XML](../santa-tracker/src/main/res/drawable/app_icon.xml) and [NOTICE](../NOTICE).

## Village collection artwork

The picture and high score cards use four original WebP files from Google Santa Tracker Android. The [collection manifest](../santa-tracker/src/main/assets/legal/collection-sources.json) records the camera elf from `tracker`, the winning elf from `common`, the mountain backdrop from `rocketsleigh` and the finish banner from `penguinswim`. The app scales and arranges the artwork at runtime. The Web comparison excludes these Android inputs.

The offline verifier checks all four files, the manifest and the bundled Android license against the hashes in the [collection importer](../tools/import_collection.py). With Android commit `ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9` available locally, also compare the images, README and license to their Git originals.

```sh
python3 tools/import_collection.py --check --verify-git
```

For approved regeneration, run `python3 tools/import_collection.py --write` in a disposable checkout. The importer verifies all six inputs before copying the four images unchanged into `assets/dorf` and writing the manifest. It never fetches missing Git objects.

## Android tracker sources

The offline check covers all four tracker manifests and the library's 263 recorded outputs. The project's [600 selected GeoNames rows and schedule](../tools/route/stops.tsv) are the sole itinerary input. The table stores integer seconds since takeoff and GeoNames population snapshots. Its 23 stages and both place name columns are reviewed in Git. Neither the app nor the build downloads a route or population dump. The [route manifest](../tracker/src/main/assets/legal/tracker-route.json) also pins the two Web references for time and spherical calculations. The [art manifest](../tracker/src/main/assets/legal/tracker-art.json) records the original Android files and renamed audio resources.

The [TV map manifest](../tracker/src/main/assets/legal/tracker-map.json) records 46 Web inputs, including the license and reference code, and 34 image outputs. The embedded view uses the original 1444 × 72 light strip from `static/scenes/modvil/img/divider-tracker.svg`, rasterized to PNG and repeated across the viewport. The [map importer](../tools/import-tracker-map.cjs) preserves both markers, the two 36-frame chimney GIFs and the four local illustrations. It converts 24 layered sleigh SVGs and the effects SVG to transparent lossless WebP. Five back layers are intentionally empty. Keep the full canvas for each layer so that the rider and sleigh align. Only the artwork importer needs Sharp. Both Gradle and the Python offline verifier use the bundled files.

The [postcard importer](../tools/import-tracker-postcards.cjs) joins the [reviewed index](../tools/route/postcards.tsv) to both the local itinerary and the Web registry by stable IDs. Check the region and landmarks in the picture and message before adding an entry. For example, the Web card for Manchester, New Hampshire does not match Manchester in England. A missing or ambiguous match uses a note. Keep the table in travel order and preserve the route itself.

The [postcard manifest](../tracker/src/main/assets/legal/tracker-postcards.json) records 205 Web inputs and 199 outputs. The importer copies 190 original 1,200-pixel WebP files, two PNG files and the index. It converts the stamp frame and five SVG stickers to PNG with Sharp 0.35.6. A reindeer sticker replaces the separate brand symbol at runtime. To compare all output bytes in memory, run the following command with Sharp available.

```sh
node tools/import-tracker-postcards.cjs santa-tracker-web-reference --check
```

Omit `--check` only for an approved regeneration in a disposable checkout. Review the manifest and any obsolete files, run the offline verifier and update the language packs and credits together. No importer runs during a build.

For an extra comparison with the local Android Git history, use a clone containing commit `ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9`. These commands never fetch missing Git objects.

```sh
python3 tools/import-tracker-route.py --check --verify-git --web santa-tracker-web-reference
python3 tools/import-tracker-art.py --check --verify-git
```

To regenerate the itinerary offline after approval, run the [route generator](../tools/import-tracker-route.py) with `--write`. Keep the two pole records out of the input. Verify the table and manifest with `python3 tools/import-tracker-route.py --check` and run `python3 -m unittest discover -s tools`. Review schedule boundaries, coordinates and names against the approved plan. If refreshing GeoNames, record the source date, digest, attribution and changes in the generator and [license overview](../LICENSES.md). The raw download is unnecessary for regeneration. Run the [art importer](../tools/import-tracker-art.py) with `--write` only for separately approved artwork changes in a disposable checkout.

## Compare the official Web history

The [approved revision](../tools/web-revision.txt) records the full Git SHA used by the [source manifests](../santa-tracker/src/main/assets/legal). Use Python 3.9+ and Git with partial clone support. These maintenance commands are separate from Gradle and the app.

```sh
python3 tools/web_reference.py check
WEB=./santa-tracker-web-reference
python3 tools/web_reference.py check --offline --json
python3 tools/verify-sources.py --web "$WEB"
```

The first online check creates a separate, ignored clone of [google/santa-tracker-web](https://github.com/google/santa-tracker-web) with complete commit history for `main`. Git downloads file contents as needed. The checkout stays detached at the approved SHA and its push URL is disabled. Subsequent checks query the official default branch, fetch a new tip by exact SHA and advance the clone's `origin/main` only after a successful comparison and ancestry checks. The Android remotes and approved revision stay unchanged.

`check --json` performs a live check with the full report. `check --offline` uses only the locally cached tip and objects. It cannot confirm freshness. A missing object, changed origin, dirty checkout or divergent history calls for inspection. Keep local work intact. If necessary, move the dedicated clone aside and repeat the online check in a clean location. Never substitute a downloaded archive or silently treat a failed check as up to date.

The report lists commit subjects, direct consumers of each recorded input, paths in implemented and preview scenes, shared code, artwork, sound, translations, German key changes and possible license changes. It counts moves on both sides and includes paths changed only in intermediate commits. The license scan checks file names, commit subjects and selected text diffs. Review actual content and original notices before adopting anything, including changes outside the known manifests. Compare changed keys across all 46 message files with the keys and story model consumed by the [language importer](../tools/import_languages.py).

```sh
base=$(cat tools/web-revision.txt)
tip=$(git -C "$WEB" rev-parse refs/remotes/origin/main)
git -C "$WEB" log --oneline "$base..$tip"
git -C "$WEB" diff --no-ext-diff --no-textconv --stat "$base" "$tip"
git -C "$WEB" diff --no-ext-diff --no-textconv "$base" "$tip" -- static/scenes/modvil _messages static/scenes/storybook/js/model.js
```

Inspect the relevant game and shared paths in the same way. A manual Git diff may download uncached blobs in the partial clone. For a strictly offline review, use the tool's `--offline` mode. Report relevant changes and obtain explicit approval before adopting them, as described in [AGENTS.md](../AGENTS.md).

The verifier checks the clean Git checkout and compares every recorded Web input and the original Web license. Matching digests establish byte identity. Publication rights require a separate review. Preserve the upstream license files, source revision and modification notes whenever changing a resource.

To test the comparison logic with temporary local Git repositories, run `python3 -m unittest discover -s tools -p 'test_web_reference.py'`.

## Optional regeneration

These commands use Node.js 24 and the tool versions used for the import checks. The commands shown are for a POSIX shell. Install the tools outside the checkout. The package installation and initial browser download need network access. The importers read local files.

```sh
TOOLS="$(mktemp -d)"
npm install --prefix "$TOOLS" --no-audit --no-fund --ignore-scripts \
  sharp@0.35.6 sass@1.83.4 playwright@1.61.0 three@0.158.0 draco3dgltf@1.5.6 three-mesh-bvh@0.6.8
export NODE_PATH="$TOOLS/node_modules"
"$TOOLS/node_modules/.bin/playwright" install chromium
node tools/import-tracker-map.cjs "$WEB"
node tools/import-village.cjs "$WEB"
node tools/import-playroom.cjs "$WEB"
node tools/import-boatload.cjs "$WEB"
node tools/import-matching.cjs "$WEB"
node tools/import-postcard.cjs "$WEB"
node tools/import-latlong.cjs "$WEB"
node tools/import-nursery.cjs "$WEB"
node tools/import-greenhouse.cjs "$WEB"
node tools/import-jetpack.cjs "$WEB"
node tools/import-santasearch.cjs "$WEB"
node tools/import-penguindash.cjs "$WEB"
node tools/import-wrapping.cjs "$WEB"
node tools/import-elfski.cjs "$WEB"
node tools/import-seasonofgiving.cjs "$WEB"
node tools/import-racer.cjs "$WEB"
node tools/import-disco.cjs "$WEB"
node tools/import-codeboogie.cjs "$WEB"
node tools/import-jamband.cjs "$WEB"
node tools/import-wrapbattle.cjs "$WEB"
node tools/import-gym.cjs "$WEB"
node tools/import-mercator.cjs "$WEB"
node tools/import-glider.cjs "$WEB"
node tools/import-runner.cjs "$WEB"
node tools/import-footer.cjs "$WEB"
node tools/import-snowdodgeball.cjs "$WEB"
node tools/import-presentdrop.cjs "$WEB"
node tools/import-speedsketch.cjs "$WEB"
node tools/import-santascanvas.cjs "$WEB"
node tools/import-snowbox.cjs "$WEB"
curl -fL 'https://raw.githubusercontent.com/nvkelso/natural-earth-vector/f1890d9f152c896d250a77557a5751a93d494776/geojson/ne_50m_admin_0_countries.geojson' \
  -o "$TOOLS/ne_50m_admin_0_countries.geojson"
node tools/import-traditions.cjs "$WEB" "$TOOLS/ne_50m_admin_0_countries.geojson"
node tools/import-translations.cjs "$WEB"
node tools/import-buildandbolt.cjs "$WEB"
node tools/import-codelab.cjs "$WEB"
node tools/import-gumball.cjs "$WEB"
node tools/import-presentbounce.cjs "$WEB"
node tools/import-elfexpress.cjs "$WEB"
node tools/import-snowball.cjs "$WEB"
node tools/import-railroad.cjs "$WEB"
node tools/import-elfmaker.cjs "$WEB"
node tools/import-selfie.cjs "$WEB"
node tools/import-storybook.cjs "$WEB"
python3 tools/import_languages.py --web "$WEB"
python3 tools/verify-sources.py --web "$WEB"
git diff --stat
```

`CHROMIUM` can point to an existing compatible executable for the village, Gumball and Present Bounce importers. Run only the script for the activity you are changing.

Only regeneration of the shared Natural Earth outlines needs the geographic download above. An existing copy of the exact 5.1.2 file works offline. The importer checks its SHA-256 before writing any output. The [manifest](../santa-tracker/src/main/assets/legal/traditions-sources.json) records this source separately from the approved Web revision. Changing the map source requires reviewing boundaries and credits, updating the pinned URL and digest, regenerating the atlas and checking every marker. Gradle builds use only the bundled files.

| Importer | Inputs and outputs |
| --- | --- |
| [Languages](../tools/import_languages.py) | Extracts messages and the order of the 22 story pages, then combines them with the TV dictionaries. The German files produced by the village, Code Lab and storybook importers remain regression references. |
| [Village](../tools/import-village.cjs) | Rasterizes SVG and SCSS layers, extracts motion tracks, copies audio and social preview PNGs, and composes the standard and test TV banners. The two font files are local inputs. |
| [Gingerbread Playroom](../tools/import-playroom.cjs) | Composes the two PNG layers, two loops, divider, two recordings and four game cards for a single TV row. |
| [Gift Slingshot](../tools/import-boatload.cjs) | Rasterizes the riverbank, boats, icebergs, launcher and elf. Adapts the original release timing to the D-pad. |
| [Memory Match](../tools/import-matching.cjs) | Extracts ten door layouts and their patterns, rasterizes the house and door sprites, and packs the sounds. |
| [Santa Postcards](../tools/import-postcard.cjs) | Crops eight backgrounds and eight characters from the original strips and keeps the editor sprites and sounds. |
| [Present Delivery](../tools/import-latlong.cjs) | Packs the map, conveyor, parcel labels and effects. Adds D-pad targeting and shape cues on TV. |
| [Science Lab](../tools/import-village.cjs) | The same village import rasterizes the lab and divider SVGs. It copies two Lottie layers, three card animations, two preview images and the drop and ambience clips unchanged. The verifier compares those nine files with their source digests. |
| [Toy Workshop](../tools/import-village.cjs) | Combines layers 0 and 1, keeps scroll layer 2 and draws layer 4 above the cards. The importer checks that the cropped foreground rows are transparent. The verifier checks the unmodified scroll animation, three card animations, three preview images and five MP3 clips against their originals. |
| [Christmas kitchen](../tools/import-village.cjs) | Scales desktop layers 0, 2 and 4 and verifies that the rows omitted from layers 2 and 4 are transparent. Checks the desktop layer order, card order and title mapping. The verifier compares the room loop, three card animations, three preview images and two MP3 clips against the pinned source. |
| [Reindeer Daycare](../tools/import-nursery.cjs) | Checks card order, frame counts and dimensions. Converts the desktop background and tiled divider to WebP. Preserves the two Lottie layers, card animations, previews and original recordings 14812 and 14813. |
| [Greenhouse](../tools/import-greenhouse.cjs) | Reuses the four layers in the village import. Validates the card order and animation timing. Packages the divider, three previews, three card animations and recordings 14828 and 14829. |
| [Elf Jetpack](../tools/import-jetpack.cjs) | Copies eight PNGs and nine Ogg files. Rasterizes four SVGs for the native renderer. |
| [Santa Search](../tools/import-santasearch.cjs) | Uses a local Chromium canvas to render four SVGs. Packages a small overview and 60 overlapping tiles per map. Extracts 140 visible character positions by comparing each layer with its background, correcting two groups in the mountains and one on the beach. Includes 25 interface graphics and eight recordings. |
| [Penguin Dash](../tools/import-penguindash.cjs) | Checks and exports ten courses, 41 original PNGs, seven losslessly repacked strips and ten recordings. The TV draws water behind the wave sprites. The Web video is excluded. |
| [Gift Wrapping](../tools/import-wrapping.cjs) | Checks card order, animation timing, colors and audio cues. Rasterizes two SVG layers and the divider. Preserves two room animations, three card animations, three previews and recordings 14817–14821. |
| [Elf Ski](../tools/import-elfski.cjs) | Converts the glTF skier and gift geometry to vertex buffers. Extracts the noise permutation, keeps two texture files and one skiing loop, and rasterizes three interface images. No video or JavaScript runtime is needed. |
| [Season of Giving](../tools/import-seasonofgiving.cjs) | Packs 36 graphics into a WebP atlas and byte index. Includes five line drawings, their colored previews and the art tools. Uses three original effects and two shared recordings. |
| [Reindeer Racer](../tools/import-racer.cjs) | Copies five PNGs, including the frame, sleigh and combined obstacle strip. Rasterizes the loading art, copies eleven recordings and checks four shared tracks. |
| [Christmas Disco](../tools/import-disco.cjs) | Scales the PNG background, tiles the divider and checks the 30-frame loop, 90-frame scroll animation, three cards and previews. Keeps both original MP3s. |
| [Code Boogie](../tools/import-codeboogie.cjs) | Extracts nine dances, packs 101 images into a WebP atlas and copies 22 Ogg files. |
| [Elf Jamband](../tools/import-jamband.cjs) | Samples the stage and instrument animations at 30 fps from the local styles with Playwright and Sass. Packs 77 images, 20 musical parts, ten previews and the crowd recording. |
| [Wrap Battle](../tools/import-wrapbattle.cjs) | Converts the charts to 341 notes across four songs, samples 18 character sheets, rasterizes 14 SVGs and packages the scene graphics and 41 Ogg files. |
| [Village finale](../tools/import-footer.cjs) | Renders the desktop SVG to lossless WebP and copies both animated cards and the Present Drop preview. The pinned source has no separate Snow Dodgeball preview. |
| [Snow Dodgeball](../tools/import-snowdodgeball.cjs) | Copies three player animations and four gift images. Converts the ball to WebP. Checks that the other three animations match the Build & Bolt files. Reuses local sounds. |
| [Present Drop](../tools/import-presentdrop.cjs) | Copies seven PNGs and two Ogg recordings. Checks the nine shared recordings against the existing sound files. |
| [Reindeer Gym](../tools/import-gym.cjs) | Scales the desktop room, tiles the divider and checks the two loops, three animated cards and five recordings. Elf Glider uses the Web social preview from `prod/images/og/glider.png` because its 2x scene preview is absent. |
| [Map Quiz](../tools/import-mercator.cjs) | Packs the ten original level definitions, 118 distinct countries, three graphics and four effects. Uses the existing Natural Earth `land.bin` without fetching tiles. Regenerate the language packs if the country list changes. |
| [Elf Glider](../tools/import-glider.cjs) | Exports 48 graphics, the 26 building and tree entries and the wind and gift recordings. |
| [Reindeer Runner](../tools/import-runner.cjs) | Keeps four PNG files, converts 63 vector images to WebP and copies three Ogg recordings. |
| [Quick Draw](../tools/import-speedsketch.cjs) | Verifies four rounds, 30 seconds and 31 distinct prompts. Rasterizes reference SVGs and scene sprites and extracts the marker sound. The language importer reads the same prompts. No recognition endpoint or service credentials are bundled. |
| [Santa’s Canvas](../tools/import-santascanvas.cjs) | Packs 755 WebP frames, a byte-offset index, 20 colors, 258 tool entries and the spray settings. Copies 32 Ogg recordings. Regenerate the binary and both TSV files together. |
| [Snowbox](../tools/import-snowbox.cjs) | Converts 13 OBJ models to triangle buffers for OpenGL ES and copies 17 images and 11 recordings. The importer runs without a browser. |
| [Holiday Traditions](../tools/import-traditions.cjs) | Extracts Google's 20 markers, viewports, sprite indices and reading order. Copies the 20 illustrations and two pin strips, rasterizes four SVGs and checks both shared audio files. Encodes Natural Earth polygons as projected rings in `land.bin`. Regenerate country names, stories and controls with the language importer. |
| [Translations](../tools/import-translations.cjs) | Reads the two HTML language lists and four phrase objects as data. Renders the room, elves, eyes, desk, speaker, lights, waves, controls and Elvish symbols from SVG. Copies the four referenced Ogg recordings and checks the shared music. Regenerate the interface labels separately with the language importer. See the [manifest](../santa-tracker/src/main/assets/legal/translations-sources.json). |
| [Build & Bolt](../tools/import-buildandbolt.cjs) | Parses the ten level definitions as data and records the boards, timers, movement tracks and fence edges in [levels.txt](../santa-tracker/src/main/assets/bolt/levels.txt). Rasterizes 97 SVGs. Keeps nine Lottie files, five platform PNGs and 29 Ogg recordings intact. The [manifest](../santa-tracker/src/main/assets/legal/buildandbolt-sources.json) also records the original scene logic and Klang configuration. |
| [Code-Labor](../tools/import-codelab.cjs) | Parses the pinned scene, level definitions and map as data. Extracts twelve boards, toolbox rules and German messages. Rasterizes SVG artwork, block icons and animation strips. Copies two puzzle PNGs and eight MP3 clips unchanged. |
| [Snowball Storm](../tools/import-snowball.cjs) | Extracts the two local mode definitions, copies eight PNGs and ten Ogg files, rasterizes three SVG images and samples nine animations from the original glTF rig with Three.js. The [manifest](../santa-tracker/src/main/assets/legal/snowball-sources.json) records the source model, Web scene, artwork and audio. |
| [Elf Express](../tools/import-elfexpress.cjs) | Reads eight numeric wave definitions without executing scene scripts, rasterizes 81 SVG layers to lossless WebP and copies six Ogg clips. The [manifest](../santa-tracker/src/main/assets/legal/elfexpress-sources.json) also records the Web logic, CSS and Klang configuration used as references. |
| [Geschenkeautomat](../tools/import-presentbounce.cjs) | Parses ten levels without running game JavaScript. Rasterizes the SVG layers, applies the four original gift palettes and renders the factory wall with disabled page scripts. Copies 13 OGG clips unchanged. The other clips are already packaged with Code Lab, Gumball and Railroad. |
| [Lolli-Flipper](../tools/import-gumball.cjs) | Extracts 17 levels, 59 candy outlets and 53 candy canes across ten active boards. Renders the fixed factory from local HTML and SCSS with JavaScript disabled, rasterizes nine moving layers and copies fourteen OGG clips unchanged. |
| [Bimmelbahnfahrt](../tools/import-railroad.cjs) | Converts the workshop, camera tracks, target visibility and gift geometry to a binary scene. Copies sprite and sound files and rasterizes overlay artwork. |
| [Wichtelkiste](../tools/import-elfmaker.cjs) | Builds the sprite catalog, lossless layer archive, background files and sounds. It verifies the hashes of two local JavaScript templates before evaluating them. |
| [Weihnachtsmann-Selfie](../tools/import-selfie.cjs) | Rasterizes tools and face components and copies animation strips, masks, decorations and sound effects. |
| [Ollie im Meer](../tools/import-storybook.cjs) | Copies 22 illustrations and the page-turn animation, assembles German chapter text and prepares controls and sound. |

### Gumball verification

The [source manifest](../santa-tracker/src/main/assets/legal/gumball-sources.json) records the Web inputs and resulting files. The first section of [levels.txt](../santa-tracker/src/main/assets/gumball/levels.txt) gives the board name and drop positions in order. The second section lists the board, horizontal and vertical offsets, width, rotation in degrees and horizontal mirror flag for each cane. The importer skips the two unused board definitions. The game shares the original music, hurry and ending tracks and the pause and result illustrations with Railroad.

The fixed background was generated with Playwright's Chromium and a 1600 × 900 viewport at device scale 1.2. A different browser or operating system may produce a different raster. Compare changed files visually and verify the source hashes before accepting a new manifest.

### Cinema sound and posters

The three shows use the existing Ollie, Snowbox and village music. The fireplace recording is the only additional audio. Check the original MP3 and its [manifest](../santa-tracker/src/main/assets/legal/cinema-sources.json) with `node tools/import-cinema.cjs santa-tracker-web-reference --check`. Omit `--check` only for an approved regeneration.

Use the three files named `likealight.png`, `yulelog.png` and `penguinproof.png` from `prod/images/og`. These originals contain the artwork without an embedded player control. Keep the filenames under `assets/dorf`. Android draws the indicator separately. The importer records the village card definitions and the calendar reference for provenance without running the Web application.

The Node importers use an [offline source check](../tools/web-source.cjs). The [language importer](../tools/import_languages.py) calls the same [Python validation](../tools/web_reference.py) when given `--web`. Their Web input defaults to the managed checkout. Without `--web`, the language importer uses the bundled Google text and checks its recorded hashes. An explicit path must also be a clean checkout of the official HTTPS repository at the approved SHA. The village importer additionally verifies its recorded input digests.

### Checking an Elf Maker re-import

The importer encodes color variants concurrently. Finished layers may arrive in a different order. This can change the bytes in `layers.bin`, offsets in `catalog.json` and the corresponding output hashes. Compare the entries by **layer key**. For each catalog entry `[offset, length, x, y, scale]`, compare the byte slice at that offset of the stated length and the three placement values. Also compare the rest of the catalog. Keep the original three files together if the only change is ordering.

## Reviewing changes

1. After approval of an exact SHA, work in a disposable Android checkout and a separate clean Web checkout at that SHA. Review every changed input before adjusting the central revision, manifest revisions, source hashes and importer safeguards together. The project uses one Web revision across all manifests. Defer the upgrade if any changed inputs still need review. Regenerate affected outputs only, then run both verifier commands and the Git comparison. Preserve the old reference for older Android revisions.
2. Check both the source and output entries in the JSON manifests. Review the actual resource diff too. The importer writes a new set of expected digests, so running the verifier after an import alone cannot detect an unintended visual change.
3. Review [the licensing overview](../LICENSES.md), [in-app credits](../santa-tracker/src/main/assets/legal/NOTICE.txt) and the [library inventory](../santa-tracker/src/main/assets/legal/libraries.txt). After dependency changes, compare the inventory against `santa-tracker/build/outputs/sdk-dependencies/release/sdkDependencies.txt` from a local `:santa-tracker:assembleRelease` build. Check the original notices for bundled third-party code as well as the Maven license fields.
4. Run both test variants and release lint. Inspect permissions of the merged debug build with the Build Tools command below. No network permissions are expected. Open the affected screens with the remote and compare layout, focus, sound and Back behavior.

```sh
"$ANDROID_HOME/build-tools/34.0.0/aapt" dump permissions \
  santa-tracker/build/outputs/apk/debug/santa-tracker-debug.apk
```

Do not commit generated packages, developer keystores, local device identifiers, SDK configuration or personal captures.

## Village details

With the same pinned checkout and Sharp setup, run
`node tools/import-village-details.cjs santa-tracker-web-reference` to regenerate the
[manifest](../santa-tracker/src/main/assets/legal/village-details-sources.json)
and its files. Append `--check` to compare bytes without writing. Featured icons
come from `static/img/featured`. Activities without a dedicated SVG use the
Web ticket icon. The local calendar and selection history require no service.
The importer decodes the three embedded SVG clouds in `santa-weather.js` at
300 × 180 pixels. Snow and the elf offsets are drawn at runtime.
For entrance audio, the importer matches unique MP3 IDs from the Web sound
configuration, copies the original files unchanged and records both hashes.
For the game transition, the same command copies `static/img/interlude/loader.json`
and both original menu transition cues. Layer timing and easing live in Kotlin.
The manifest also records the Web styles for the Play, Family Guide, Featured,
menu, sound and countdown controls. `VillageButtonMotion` draws the lift, press
and Play ripple in the existing scene. The focus outline stays visible and a
disabled Android animation scale skips the motion.
The entrance footer uses the Web `newtoday.scss` sticky range. The cinema and station
loops follow the visibility rule in `modvil-module.js`. Their original compositions
remain in the village manifest.

The same importer records the menu footer layout references and copies
`static/img/santa-menu.png` unchanged. The shortcuts reuse the existing offline
language picker, guide and notices.

### Family Guide

Run `node tools/import-family-guide.cjs santa-tracker-web-reference` to copy the desktop
illustration and the Elf Maker and Santa Selfie previews. The other eight pictures
already ship with the village. Append `--check` to compare files and the
[manifest](../santa-tracker/src/main/assets/legal/family-guide-sources.json) without writing.

### Card focus sounds

Run `node tools/import-village-focus.cjs santa-tracker-web-reference` to regenerate the
[focus manifest](../santa-tracker/src/main/assets/legal/village-focus-sources.json)
and copy 25 matching Web cues and one fallback recording. Add `--check` for a read-only comparison.
`VillageFocusSound` delays a single move by 90 ms and waits for 250 ms of quiet during
rapid navigation. Controls without artwork keep the short tap. Confirmation, leaving the
screen and muting cancel pending feedback.
