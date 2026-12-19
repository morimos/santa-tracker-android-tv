# Licenses, attribution and changes

Christmas Village TV is an independent, unofficial, non-commercial open-source project. Google does not publish, sponsor or endorse it. The project goal does not change any license terms. The [original Android license](LICENSE) is preserved. The app includes [license texts and source manifests](santa-tracker/src/main/assets/legal) and a [German summary of modifications](santa-tracker/src/main/assets/legal/NOTICE.txt) under *Quellen und Lizenzen*.

## Upstream projects

| Source | Use in this project | Copyright and terms |
| --- | --- | --- |
| [Google Santa Tracker Android, ee84db8](https://github.com/google/santa-tracker-android/tree/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9) | Modernized the `santa-tracker` module, build and manifest for Android TV. The native village is the entry point. | © 2019 Google LLC. [Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0). |
| [Google Santa Tracker Web, 19b1dfc9](https://github.com/google/santa-tracker-web/tree/19b1dfc9be41f7926292d6aca0464db0bd80feb9) | Adapted the village and its activities for TV. Implemented the schedule from `static/scenes/modvil/elements/maputils.js` as a local calendar. | © Google LLC. [Web license](santa-tracker/src/main/assets/legal/Google-Santa-Tracker-Web.txt). |

## Artwork, sound and activities

The [upstream web license](santa-tracker/src/main/assets/legal/Google-Santa-Tracker-Web.txt) covers images and audio under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). It covers other files, including code, text, animation data and 3D models, under Apache 2.0 unless separate terms apply. The linked manifests record source paths and SHA-256 digests.

| Area | Credit and changes | Manifest |
| --- | --- | --- |
| [Offline languages](docs/translations.md) | © 2020 Google LLC. Selected messages from [46 Web catalogs](https://github.com/google/santa-tracker-web/tree/19b1dfc9be41f7926292d6aca0464db0bd80feb9/_messages), grouped the story by page using the Web story model and added project-authored TV controls and instructions. Text is covered by Apache 2.0. | [Languages](santa-tracker/src/main/assets/legal/languages-sources.json) |
| Village and cinema | © 2020 Google LLC. Rasterized, grouped and cropped layers for Canvas. Adapted motion, sound and cards to the remote. Combined village layers with a new title for the TV banner. | [Village](santa-tracker/src/main/assets/legal/village-sources.json) |
| Forschungslabor | © 2020 Google LLC. Rasterized the [Science Lab](https://github.com/google/santa-tracker-web/tree/19b1dfc9be41f7926292d6aca0464db0bd80feb9/static/scenes/modvil/img/modules/sciencelab) and divider SVGs. Reused the loop, scroll and card animations, preview images and sounds 14801 and 14802 unchanged. Adapted Web timing, sound triggers, focus and preview controls to Android TV. | [Village](santa-tracker/src/main/assets/legal/village-sources.json) |
| Spielzeugwerkstatt | © 2020 Google LLC. Combined and scaled the [Toy Making](https://github.com/google/santa-tracker-web/tree/19b1dfc9be41f7926292d6aca0464db0bd80feb9/static/scenes/modvil/img/modules/toymaking) backgrounds, cropped transparent foreground pixels and rasterized the divider. Retained the scroll and card animations, three preview images and five audio clips (14805, 14823–14826) unchanged. Extracted German titles and added TV navigation, cue handling and preview descriptions. | [Village](santa-tracker/src/main/assets/legal/village-sources.json) |
| Weihnachtsküche | © 2020 Google LLC. Scaled the [kitchen layers](https://github.com/google/santa-tracker-web/tree/19b1dfc9be41f7926292d6aca0464db0bd80feb9/static/scenes/modvil/img/modules/kitchen), cropped transparent rows and rasterized the divider. The room loop, three card animations, three preview illustrations and audio clips 14810 and 14815 are unchanged. Adapted the layout, sound timing, focus and preview controls for TV. | [Village](santa-tracker/src/main/assets/legal/village-sources.json) and [titles](santa-tracker/src/main/assets/legal/languages-sources.json) |
| Code-Labor | Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. Adapted [Code Lab](https://github.com/google/santa-tracker-web/tree/19b1dfc9be41f7926292d6aca0464db0bd80feb9/static/scenes/codelab) to a native Kotlin editor, remote controls and Canvas animation. Extracted map data and German messages, rasterized SVG artwork and retained the two puzzle PNGs and eight sound clips unchanged. | [Code Lab](santa-tracker/src/main/assets/legal/codelab-sources.json) |
| Schneeballsturm | © 2020 Google LLC. Adapted [Snowball Storm](https://github.com/google/santa-tracker-web/tree/19b1dfc9be41f7926292d6aca0464db0bd80feb9/static/scenes/snowball) for Kotlin, OpenGL ES, Canvas and remote controls. Sampled the original animated elf mesh, extracted the two local modes, converted the cloud, parachuting elf and loss artwork to WebP and retained eight PNGs and ten Ogg effects unchanged. Reused the pause and trophy artwork, music and a pickup cue. Added TV text for mode selection and results. The reference includes `js/constants.js`, Copyright 2018 Google Inc. All rights reserved. | [Snowball Storm](santa-tracker/src/main/assets/legal/snowball-sources.json) · [Languages](santa-tracker/src/main/assets/legal/languages-sources.json) |
| Wichtel-Express | © 2020 Google LLC. Adapted [Elf Express](https://github.com/google/santa-tracker-web/tree/19b1dfc9be41f7926292d6aca0464db0bd80feb9/static/scenes/elfexpress) to native Kotlin and Android Canvas with D-pad controls. Extracted eight wave definitions, rasterized 81 SVG layers, retained six Ogg effects unchanged and reused shared music and level cues. The language packs include the original messages and separate TV instructions. | [Elf Express](santa-tracker/src/main/assets/legal/elfexpress-sources.json) |
| Geschenkeautomat | Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. Adapted [Present Bounce](https://github.com/google/santa-tracker-web/tree/19b1dfc9be41f7926292d6aca0464db0bd80feb9/static/scenes/presentbounce), the shared scoreboard and level transitions for native TV controls. Extracted ten boards, rasterized and animated SVG layers, applied the original Sass colors and retained thirteen sound effects unchanged. Music and other effects reuse the Railroad, Code Lab and Gumball assets. | [Present Bounce](santa-tracker/src/main/assets/legal/presentbounce-sources.json) |
| Lolli-Flipper | Copyright 2015 Google Inc. All rights reserved. © 2020 Google LLC. Adapted [Gumball](https://github.com/google/santa-tracker-web/tree/19b1dfc9be41f7926292d6aca0464db0bd80feb9/static/scenes/gumball) and shared scoreboard and level transitions for native TV controls. Extracted active boards, rasterized background and sprites, kept fourteen sound files unchanged and reused the shared Railroad music and overlays. | [Gumball](santa-tracker/src/main/assets/legal/gumball-sources.json) |
| Bimmelbahnfahrt | © Google LLC. `present-system.js` © 2023 Google LLC and `scoreboard.js` © 2015 Google Inc. Converted the workshop and gift, sampled animation, adapted aiming and throwing, and rasterized the pause and game-over art from `static/img/overlay`. | [Railroad](santa-tracker/src/main/assets/legal/railroad-sources.json) |
| Wichtelkiste | © 2020 Google LLC. Rasterized variants, menus and body parts. Implemented native color selection, movement and portrait export. | [Elf Maker](santa-tracker/src/main/assets/legal/elfmaker-sources.json) |
| Weihnachtsmann-Selfie | © 2015 Google Inc., © 2026 Google Inc. and © 2020 Google LLC. Adapted tools, beard physics, colors and motion to Canvas and the D-pad. | [Santa Selfie](santa-tracker/src/main/assets/legal/selfie-sources.json) |
| Ollie im Meer | © 2020 Google LLC. Retained illustrations, sound and transitions. Assembled German text and adapted input and water motion. | [Storybook](santa-tracker/src/main/assets/legal/storybook-sources.json) |

### Posters and calendar

The three unmodified poster images (`likealight.png`, `yulelog.png` and `penguinproof.png`) are © Google LLC, CC BY 4.0, from [prod/images/og](https://github.com/google/santa-tracker-web/tree/19b1dfc9be41f7926292d6aca0464db0bd80feb9/prod/images/og). The TV view draws its own controls, labels and focus frames. The ordering follows the [original village cards](https://github.com/google/santa-tracker-web/blob/19b1dfc9be41f7926292d6aca0464db0bd80feb9/static/scenes/modvil/index.html#L434-L436). The season follows [maputils.js](https://github.com/google/santa-tracker-web/blob/19b1dfc9be41f7926292d6aca0464db0bd80feb9/static/scenes/modvil/elements/maputils.js#L36-L68). The [village manifest](santa-tracker/src/main/assets/legal/village-sources.json) records these inputs.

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

Sound mapping refers to `static/third_party/lib/klang/config.js`. The project includes the full [Plan8 Production MIT notice](https://github.com/google/santa-tracker-web/blob/19b1dfc9be41f7926292d6aca0464db0bd80feb9/static/third_party/lib/klang/LICENSE) in the [bundled credits](santa-tracker/src/main/assets/legal/NOTICE.txt). The Klang engine is excluded.

The Gradle 8.7 wrapper downloads a distribution with a pinned checksum. The [Gradle license](gradle/wrapper/LICENSE) and [notice](gradle/wrapper/NOTICE) cover that distribution. Gradle and the test tools stay outside the app. The optional [importers](tools) use separately installed tools. Their dependencies and the entire web checkout are external to this tree.

## Project contributions and trademarks

© 2026 Christmas Village TV contributors. Original Kotlin, tooling, tests, TV translations and documentation are under [Apache 2.0](LICENSE). The project-authored [tree icon](santa-tracker/src/main/res/drawable/app_icon.xml) and image elements of the [TV banner](santa-tracker/src/main/res/drawable-xhdpi/tv_banner.png) use [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The banner combines adapted Google artwork with a new title. Rights in the originals remain with their owners.

Android is a trademark of Google LLC. Google, Google Sans and Android TV are trademarks of Google LLC. The upstream project names, German village heading and historical Java namespace identify the source material and platform. No endorsement or general trademark license is implied.

When redistributing material, keep the applicable licenses, disclaimers, copyright, source and trademark notices, and identify modifications. See [NOTICE](NOTICE) and the [asset guide](docs/assets.md).
