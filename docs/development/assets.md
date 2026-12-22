# Assets and provenance

[Project overview](../../README.md) · [Development](README.md)

Gradle packages the checked-in assets. Building and running the app requires
no Web checkout, browser or importer. The maintenance tools below run from
the Android repository root. Use Python 3.9 or later and Git.

## Verify the packaged inputs

```sh
python3 tools/verify-sources.py
python3 tools/import_languages.py --check
```

These checks work offline. The [verifier](../../tools/verify-sources.py)
checks SHA-256 digests, including audio, fonts, tracker data, posters and
all four launcher banners. It checks permission declarations in the source
manifest. Inspect the merged APK separately during [testing](testing.md).
The [language check](translations.md) reconstructs the packs in memory.

Use the [application manifests](../../santa-tracker/src/main/assets/legal)
and [tracker manifests](../../tracker/src/main/assets/legal) to trace an
output to its importer and original files. The [village manifest](../../santa-tracker/src/main/assets/legal/village-sources.json)
distinguishes `sourceSHA256`, `androidSHA256` and `debugSHA256`. Other
manifests generally use `sha256` and `generated`.

The [license overview](../../LICENSES.md) records authors, terms and changes.
Google's image and audio credits, code and text notices, font licenses,
third-party libraries and geographic data have separate entries. Matching
hashes establish file identity. They do not establish redistribution rights.

## Compare the official Web history

The Web inputs come from [Google Santa Tracker Web at 569b9e88](https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674).
[web-revision.txt](../../tools/web-revision.txt) holds the full approved
import commit. Follow the [review rules](../../AGENTS.md) before planning
or changing a port.

```sh
WEB=./santa-tracker-web-reference
python3 tools/web_reference.py check
python3 tools/web_reference.py check --offline --json
python3 tools/verify-sources.py --web "$WEB"
```

1. The online check creates or updates an ignored, push-disabled partial
   clone with the full history of `main`. Its working tree stays detached at
   the approved commit. After origin, ancestry and comparison checks,
   `origin/main` records the observed tip.
2. Confirm that the online and cached reports have the same base and tip.
   Compare from the approved import even after earlier reviews. The cached
   report alone cannot establish freshness. The verifier checks the recorded
   Web inputs and the original license against the detached tree.
3. Review intermediate commits as well as the final diff. Inspect affected
   scenes, shared behavior, artwork, audio, previews, text in every language
   variant, fallback text and changes to copyright or license notices.
   Check added, removed and renamed files outside the current manifests.
   The report's classifications are only hints.

```sh
base=$(cat tools/web-revision.txt)
tip=$(git -C "$WEB" rev-parse refs/remotes/origin/main)
git -C "$WEB" log --oneline "$base..$tip"
git -C "$WEB" diff --no-ext-diff --no-textconv --stat "$base" "$tip"
git -C "$WEB" diff --no-ext-diff --no-textconv "$base" "$tip" -- \
  static/scenes/modvil _messages _messages_postcards static/scenes/storybook/js/model.js
```

Repeat the last command for affected scene and shared paths. Manual diffs
may fetch missing objects. Use the tool's `--offline` mode for a cached review.
If the online check fails, report it and label any cached findings as stale.
On a dirty checkout or mismatched origins, history, revisions, manifests or
hashes, preserve local work and stop adoption. Never substitute a ZIP, pull,
merge or reset the reference, or change Android remotes.

Report your findings as described in the [review process](../../AGENTS.md#review-before-adopting-changes).
Obtain explicit approval for the scope and exact SHA before importing any
change or adapting behavior. Do not run installers from the Web project.

## Android and geographic sources

The Android inputs come from [Google Santa Tracker Android at ee84db8e](https://github.com/google/santa-tracker-android/tree/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9).
With that commit available locally, these commands also check the historical
Git objects. They do not fetch missing history.

```sh
python3 tools/import_collection.py --check --verify-git
python3 tools/import-tracker-art.py --check --verify-git
python3 tools/import-tracker-route.py --check --verify-git --web "$WEB"
```

- **Android artwork.** The [collection importer](../../tools/import_collection.py)
  checks the Android README, license and four WebP files from `tracker`,
  `common`, `rocketsleigh` and `penguinswim`. The app scales them for
  My pictures and My records. [Tracker artwork](../../tracker/src/main/assets/legal/tracker-art.json)
  includes the original Android graphics and renamed audio resources.
- **Itinerary.** The [source table](../../tools/route/stops.tsv) contains 600
  selected GeoNames rows in 23 stages, population snapshots and times in
  seconds from takeoff. The [generator](../../tools/import-tracker-route.py)
  adds the two North Pole endpoints and calculates cumulative gifts. Keep
  the endpoints out of the input. Verify boundaries, names, zones and
  coordinates. When updating GeoNames, record the retrieval date, digest,
  changes and attribution in the generator and [credits](../../LICENSES.md).
  The [route manifest](../../tracker/src/main/assets/legal/tracker-route.json)
  records the GeoNames data and Android and Web logic references. Regeneration
  needs no population download.
- **Map outlines.** The [traditions importer](../../tools/import-traditions.cjs)
  checks Natural Earth 5.1.2 against a pinned digest and converts the
  country polygons to `land.bin`. Holiday Traditions, Map Quiz and the
  tracker share this data. For an approved map change, review boundaries,
  markers, URL, digest and credits together.
- **Postcards.** The [city index](../../tools/route/postcards.tsv) matches
  route IDs to the Web registry in travel order. Verify region, picture,
  landmarks and text. Manchester in New Hampshire and Manchester in England
  are different stops. Use a note where the match is ambiguous. The
  [postcard manifest](../../tracker/src/main/assets/legal/tracker-postcards.json)
  covers the 190 illustrations, index, mailbox, postmark, frame and stickers.
  The TV uses a reindeer sticker in place of the brand symbol.

## Regenerating approved assets

Work in a disposable Android checkout. For a revision change, preserve the
previous reference and prepare a separate clean Web checkout at the approved
SHA. Review every changed input before updating the single Web pin, affected
source guards, digests and manifest revisions together. Defer the upgrade if
an input still needs review. The [Web source helper](../../tools/web-source.cjs)
and Python importers validate the official HTTPS origin, clean tree and SHA.

Run only the importer for the approved change. Most Node importers overwrite
files under a module's `src/main` immediately. The three Android and route
scripts above use `--write` instead of `--check` to regenerate outputs.

### Optional tools

For Web artwork, use Node.js 24 and the tool versions below outside the
repository. Package installation and the first browser download need network
access. The importers use local inputs. Set `WEB` to the verified checkout.

```sh
TOOLS="$(mktemp -d)"
npm install --prefix "$TOOLS" --no-audit --no-fund --ignore-scripts \
  sharp@0.35.6 sass@1.83.4 playwright@1.61.0 three@0.158.0 \
  draco3dgltf@1.5.6 three-mesh-bvh@0.6.8
export NODE_PATH="$TOOLS/node_modules"
"$TOOLS/node_modules/.bin/playwright" install chromium
```

The following importers support a byte comparison. Omit `--check` only to
regenerate their files.

```sh
node tools/import-village-details.cjs "$WEB" --check
node tools/import-village-focus.cjs "$WEB" --check
node tools/import-family-guide.cjs "$WEB" --check
node tools/import-cinema.cjs "$WEB" --check
node tools/import-tracker-postcards.cjs "$WEB" --check
```

### Importer selection

For Web artwork, match the prefix of an application manifest named
`*-sources.json` to `tools/import-<prefix>.cjs`. The collection and language
importers use Python instead. The
[Snowball Storm importer](../../tools/import-snowball.cjs) samples the glTF
rig and packs textures and sounds. The [tools directory](../../tools) contains
the complete list. For language packs, see [translation inputs](translations.md).
The following examples write files.

```sh
node tools/import-village.cjs "$WEB"
node tools/import-snowball.cjs "$WEB"
node tools/import-tracker-map.cjs "$WEB"
```

Only the shared map regeneration needs the exact Natural Earth source file.
Use an existing verified copy or obtain it from the pinned source.

```sh
NE="$TOOLS/ne_50m_admin_0_countries.geojson"
curl -fL 'https://raw.githubusercontent.com/nvkelso/natural-earth-vector/f1890d9f152c896d250a77557a5751a93d494776/geojson/ne_50m_admin_0_countries.geojson' -o "$NE"
node tools/import-traditions.cjs "$WEB" "$NE"
```

Refresh Google text only for an approved source change with
`python3 tools/import_languages.py --web "$WEB"`. Regenerate the TV
dictionaries' outputs separately for local wording edits.

### Reproducibility checks

- **Village.** The importer renders SVG and SCSS, copies selected animation
  and audio files and composes English and German banners for the release
  and debug builds using local fonts. Keep
  `likealight.png`, `yulelog.png` and `penguinproof.png` from `prod/images/og`
  without embedded player controls. Android draws the controls. The cinema
  importer checks the fireplace recording. The other shows reuse bundled music.
- **Launcher.** Run `node tools/import-village.cjs "$WEB" --banners-only` to
  rebuild just the four banners and their manifest hashes from the bundled
  village layers and Lobster font. Check the names and banners on the
  [TV home screen](translations.md#inputs-and-resolution).
- **Shared resources.** Village details include featured icons, clouds,
  entrance cues, transition art and the menu footer. Check focus sounds and
  the Family Guide separately. The greenhouse uses village layers. Compare
  reused sounds and sprites when updating a game that supplies them.
- **Browser rendering.** The village, Gumball Tilt, Present Bounce and Elf
  Jamband accept a compatible browser via `CHROMIUM`. Gumball Tilt uses a
  1600 × 900 viewport at scale 1.2. Browser and OS changes can affect pixels.
  Compare rasters visually as well as checking digests.
- **Atlases.** Keep the Santa's Canvas archive and both TSV files together.
  Elf Maker may finish layers in a different order. Compare each layer by
  key, byte slice at the catalog offset and length, and placement values.
  Compare the remaining catalog fields too. Retain the original archive,
  catalog and manifest if ordering is the only difference.
- **Tracker.** Keep the full canvas for the 24 sleigh layers, including
  five empty back layers. The [map importer](../../tools/import-tracker-map.cjs)
  also processes effects, markers, chimney GIFs, illustrations and the
  divider. Review new and obsolete outputs against the
  [map manifest](../../tracker/src/main/assets/legal/tracker-map.json).

## Reviewing the result

1. Inspect the changed source and output entries and the actual files.
   Importers write expected hashes, so a passing check alone cannot catch
   a newly introduced visual error. Repeat the packaged checks and Web
   comparison above. Use `git status --short` and `git diff --stat`.
2. Preserve copyright, trademark, license and modification notices. Review
   [credits](../../LICENSES.md), [NOTICE](../../NOTICE), the
   [German](../../santa-tracker/src/main/assets/legal/NOTICE.txt) and
   [English](../../santa-tracker/src/main/assets/legal/NOTICE-en.txt) in-app summaries
   and the [library inventory](../../santa-tracker/src/main/assets/legal/libraries.txt).
   For dependency changes compare the inventory to
   `santa-tracker/build/outputs/sdk-dependencies/release/sdkDependencies.txt`
   after assembling release. Check original third-party notices as well as
   Maven metadata.
3. Run [tests and release lint](testing.md#automated-checks). Verify the APK
   permissions, then compare layout, focus, sound and Back on each affected
   screen. Neither variant should request internet access.

```sh
"$ANDROID_HOME/build-tools/34.0.0/aapt" dump permissions \
  santa-tracker/build/outputs/apk/debug/santa-tracker-debug.apk
```

Keep downloaded tools, reference trees, packages, developer keys, local
settings and personal captures outside version control.
