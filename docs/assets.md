# Artwork, sound and source verification

[Overview](../README.md) · [Architecture](architecture.md) · [Import scripts](../tools) · [Source manifests](../santa-tracker/src/main/assets/legal)

The checked-in assets are ready for a normal build. Run the importers only when deliberately updating those files. They overwrite files under `santa-tracker/src/main`. Work in a clean, disposable checkout when comparing results.

## Verify the packaged inputs

Use Python 3.9 or later from the repository root. The verifier uses the standard library and runs offline.

```sh
python3 tools/verify-sources.py
```

The check compares SHA-256 digests for generated assets, raw audio, fonts and the TV banner. It checks the source manifest's permission declarations and verifies that the three posters match the credited images. The tree icon is project-authored vector art. Its attribution is in [the XML](../santa-tracker/src/main/res/drawable/app_icon.xml) and [NOTICE](../NOTICE).

To verify the original files too, obtain the [pinned Web revision](https://github.com/google/santa-tracker-web/tree/2b5ecb5a7d11615a5bfcb6decbcccc38d9e98bc5) as a separate clean checkout or extracted source archive. Set `WEB` to that directory. This example assumes that the two repositories are in the same parent directory.

```sh
WEB=../santa-tracker-web
python3 tools/verify-sources.py --web "$WEB"
```

The verifier compares the files listed in the manifests. Matching digests establish byte identity with the recorded inputs. They do not establish publication rights. Preserve the upstream license files, source revision and modification notes whenever changing a resource.

## Optional regeneration

These commands use Node.js 24 and the tool versions used for the import checks. The commands shown are for a POSIX shell. Install the tools outside the checkout. The package installation and initial browser download need network access. The importers read local files.

```sh
TOOLS="$(mktemp -d)"
npm install --prefix "$TOOLS" --no-audit --no-fund --ignore-scripts \
  sharp@0.35.6 sass@1.83.4 playwright@1.61.0 three@0.158.0 draco3dgltf@1.5.6 three-mesh-bvh@0.6.8
export NODE_PATH="$TOOLS/node_modules"
"$TOOLS/node_modules/.bin/playwright" install chromium
node tools/import-village.cjs "$WEB"
node tools/import-codelab.cjs "$WEB"
node tools/import-gumball.cjs "$WEB"
node tools/import-presentbounce.cjs "$WEB"
node tools/import-railroad.cjs "$WEB"
node tools/import-elfmaker.cjs "$WEB"
node tools/import-selfie.cjs "$WEB"
node tools/import-storybook.cjs "$WEB"
python3 tools/verify-sources.py --web "$WEB"
git diff --stat
```

`CHROMIUM` can point to an existing compatible executable for the village, Gumball and Present Bounce importers. Run only the script for the activity you are changing.

| Importer | Inputs and outputs |
| --- | --- |
| [Village](../tools/import-village.cjs) | Rasterizes SVG and SCSS layers, extracts motion tracks, copies audio and social preview PNGs, and composes the TV banner. The two font files are local inputs. |
| [Science Lab](../tools/import-village.cjs) | The same village import rasterizes the lab and divider SVGs. It copies two Lottie layers, three card animations, two preview images and the drop and ambience clips unchanged. The verifier compares those nine files with their source digests. |
| [Toy Workshop](../tools/import-village.cjs) | Combines layers 0 and 1, keeps scroll layer 2 and draws layer 4 above the cards. The importer checks that the cropped foreground rows are transparent. The verifier checks the unmodified scroll animation, three card animations, three preview images and five MP3 clips against their originals. |
| [Code-Labor](../tools/import-codelab.cjs) | Parses the pinned scene, level definitions and map as data. Extracts twelve boards, toolbox rules and German messages. Rasterizes SVG artwork, block icons and animation strips. Copies two puzzle PNGs and eight MP3 clips unchanged. |
| [Geschenkeautomat](../tools/import-presentbounce.cjs) | Parses ten levels without running game JavaScript. Rasterizes the SVG layers, applies the four original gift palettes and renders the factory wall with disabled page scripts. Copies 13 OGG clips unchanged. The other clips are already packaged with Code Lab, Gumball and Railroad. |
| [Lolli-Flipper](../tools/import-gumball.cjs) | Extracts 17 levels, 59 candy outlets and 53 candy canes across ten active boards. Renders the fixed factory from local HTML and SCSS with JavaScript disabled, rasterizes nine moving layers and copies fourteen OGG clips unchanged. |
| [Bimmelbahnfahrt](../tools/import-railroad.cjs) | Converts the workshop, camera tracks, target visibility and gift geometry to a binary scene. Copies sprite and sound files and rasterizes overlay artwork. |
| [Wichtelkiste](../tools/import-elfmaker.cjs) | Builds the sprite catalog, lossless layer archive, background files and sounds. It verifies the hashes of two local JavaScript templates before evaluating them. |
| [Weihnachtsmann-Selfie](../tools/import-selfie.cjs) | Rasterizes tools and face components and copies animation strips, masks, decorations and sound effects. |
| [Ollie im Meer](../tools/import-storybook.cjs) | Copies 22 illustrations and the page-turn animation, assembles German chapter text and prepares controls and sound. |

### Gumball verification

The [source manifest](../santa-tracker/src/main/assets/legal/gumball-sources.json) records the Web inputs and resulting files. The first section of [levels.txt](../santa-tracker/src/main/assets/gumball/levels.txt) gives the board name and drop positions in order. The second section lists the board, horizontal and vertical offsets, width, rotation in degrees and horizontal mirror flag for each cane. The importer skips the two unused board definitions. The game shares the original music, hurry and ending tracks and the pause and result illustrations with Railroad.

The fixed background was generated with Playwright's Chromium and a 1600 × 900 viewport at device scale 1.2. A different browser or operating system may produce a different raster. Compare changed files visually and verify the source hashes before accepting a new manifest.

### Poster provenance

Use the three files named `likealight.png`, `yulelog.png` and `penguinproof.png` from `prod/images/og`. These originals contain the artwork without an embedded player control. Keep the filenames under `assets/dorf`. Android draws the indicator separately. The importer records the village card definitions and the calendar reference for provenance without running the Web application.

The village importer checks the Git revision when present and verifies the recorded Web input digests before writing. A source archive works even if extracted inside another Git project. Keep the copy outside the checkout when practical.

### Checking an Elf Maker re-import

The importer encodes color variants concurrently. Finished layers may arrive in a different order. This can change the bytes in `layers.bin`, offsets in `catalog.json` and the corresponding output hashes. Compare the entries by **layer key**. For each catalog entry `[offset, length, x, y, scale]`, compare the byte slice at that offset of the stated length and the three placement values. Also compare the rest of the catalog. Keep the original three files together if the only change is ordering.

## Reviewing changes

1. Examine the upstream diff before changing any revision or expected hash. Treat external code and artwork as third-party material. Keep import inputs and generated outputs together in the review.
2. Check both the source and output entries in the JSON manifests. Review the actual resource diff too. The importer writes a new set of expected digests, so running the verifier after an import alone cannot detect an unintended visual change.
3. Review [the licensing overview](../LICENSES.md), [in-app credits](../santa-tracker/src/main/assets/legal/NOTICE.txt) and the [library inventory](../santa-tracker/src/main/assets/legal/libraries.txt). After dependency changes, compare the inventory against `santa-tracker/build/outputs/sdk-dependencies/release/sdkDependencies.txt` from a local `:santa-tracker:assembleRelease` build. Check the original notices for bundled third-party code as well as the Maven license fields.
4. Run both test variants and release lint. Inspect permissions of the merged debug build with the Build Tools command below. No network permissions are expected. Open the affected screens with the remote and compare layout, focus, sound and Back behavior.

```sh
"$ANDROID_HOME/build-tools/34.0.0/aapt" dump permissions \
  santa-tracker/build/outputs/apk/debug/santa-tracker-debug.apk
```

Do not commit generated packages, developer keystores, local device identifiers, SDK configuration or personal captures.
