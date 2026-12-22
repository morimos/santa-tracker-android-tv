# Build and test

[Overview](../README.md) · [Player guide](guide.md) · [Remote controls](remote.md) · [Development](#development)

Christmas Village TV is distributed as source code. You can build a [release candidate](#build-the-release-candidate) or a [debug APK](#run-tests-and-build-the-debug-apk) for an Android TV device or emulator running **Android 11 (API 30) or later**. Railroad Ride requires OpenGL ES 3.0.

The repository includes the Gradle 8.7 wrapper, the offline route, all runtime assets and all 46 language packs. Both builds work without API keys, a Web checkout, Node or the import tools. Android signs the debug build automatically. To install the release, sign it locally with your own key.

## Set up the Android SDK

Use **JDK 17** and the Android SDK command-line tools. Set `ANDROID_HOME` to your Android SDK directory and make sure `sdkmanager` is on your path. The project uses Android Gradle Plugin 8.5.2 and Kotlin 1.9.24.

Clone the `develop` branch and install the SDK packages.

```sh
git clone --single-branch --branch develop https://github.com/morimos/santa-tracker-android-tv.git
cd santa-tracker-android-tv
sdkmanager "platforms;android-34" "build-tools;34.0.0" "platform-tools"
```

## Run tests and build the debug APK

Run these commands from the repository root. On Windows, use `gradlew.bat` in place of `./gradlew`. The first run downloads Gradle and the required dependencies. Once those are cached, you can add `--offline` to the Gradle commands.

Run the debug unit tests for both modules and build the APK.

```sh
./gradlew :tracker:testDebugUnitTest :santa-tracker:testDebugUnitTest :santa-tracker:assembleDebug
```

Run the release unit tests and Android lint checks for both modules.

```sh
./gradlew :tracker:testReleaseUnitTest :tracker:lintRelease :santa-tracker:testReleaseUnitTest :santa-tracker:lintRelease
```

## Build the release candidate

Version **0.90.0 (RC1)** uses the TV clock. On December 24 the [journey](guide.md#follow-the-christmas-journey) starts automatically. Holding **OK** on **Options** opens the same settings as a short press. The technical menu, 3D test and simulated clock are available only in the debug build.

```sh
./gradlew :santa-tracker:assembleRelease
```

Gradle writes `santa-tracker/build/outputs/apk/release/santa-tracker-release-unsigned.apk`. To try it locally, use your own signing key and Android SDK Build Tools 34.0.0. Set `KEYSTORE` to a keystore outside the checkout. The signing tool prompts for the password.

```sh
BT="$ANDROID_HOME/build-tools/34.0.0"
"$BT/apksigner" sign --ks "$KEYSTORE" --out "$HOME/christmas-village-tv.apk" \
  santa-tracker/build/outputs/apk/release/santa-tracker-release-unsigned.apk
"$BT/apksigner" verify "$HOME/christmas-village-tv.apk"
adb install -r "$HOME/christmas-village-tv.apk"
```

Open **Weihnachtsdorf TV** from the TV launcher. Keep the same signing key for future updates. The release and **Weihnachtsdorf TV · Test** are separate installations. Preferences, records and access to saved pictures do not transfer between them. You can try the release alongside the test app without removing it.

## Install and launch

Add the SDK's `platform-tools` directory to your path so the shell can find `adb`. With one authorized TV or emulator connected, install and launch your debug build.

```sh
adb install -r santa-tracker/build/outputs/apk/debug/santa-tracker-debug.apk
adb shell am start -n io.github.morimos.santatrackertv.debug/com.google.android.apps.santatracker.village.VillageActivity
```

The application ID is `io.github.morimos.santatrackertv`. Debug builds add `.debug` and use separate app storage.

From **Play**, press **Down**, then **OK** to try [Memory Match](remote.md#memory-match). To try the tracker outside the Christmas season, open the village menu and highlight **Options**, hold **OK** and choose **Simulate journey**. The [debug preview](remote.md#debug-journey-preview) leaves the TV clock unchanged.

## Development

Base contributions on `develop`. Describe the D-pad path and test results for each change. Check focus, Back, sound and resume behavior on an offline TV emulator.

To check the last village section, press **Down** from either game card in the [village finale](remote.md#dorfabschluss-village-finale). Open **My pictures** and **My records** in turn. Check that **Back** restores the card you opened. Repeat from the [last menu row](remote.md#village-menu) and check that each shortcut below it returns to the original card with **Up**.

Android views, Canvas, OpenGL ES and Lottie render the village without a WebView. See the [architecture](architecture.md) for focus, lifecycle and seasonal tests. The [tracker comparison](tracker-comparison.md) covers the original Android tracker, the Web version and the TV implementation.

- To verify bundled assets, run `python3 tools/verify-sources.py` from the repository root. The [asset guide](assets.md#verify-the-packaged-inputs) explains what the offline checks cover.
- Before changing a port, follow the [Web comparison steps](assets.md#compare-the-official-web-history), starting with `python3 tools/web_reference.py check`. This compares the [approved Web revision](../tools/web-revision.txt) with Google's current `main` and leaves the bundled content unchanged. Follow the [review workflow](../AGENTS.md) and obtain approval before adopting changes.
- To improve a translation, edit the [TV dictionaries](../translations), regenerate the packs with `python3 tools/import_languages.py` and follow the [translation checks](translations.md#regenerate-and-verify-offline).

## Whole-app checks before a release

Use the signed release APK for the walkthrough. Run the accelerated journey separately on a debug build of the same revision. On a disposable emulator, also test the release across takeoff and landing using the emulator clock. Record the version and device in [TV compatibility](compatibility.md). Distinguish opening an activity from finishing every level.

1. From **Play**, follow the [village card table](remote.md#village) through all 33 activities. Verify the expected screen and the return to its card. Check the same launch from the menu, Family Guide and a leaderboard. In Elf Express and Snowball Storm, toggle sound twice while paused. The button should name the next action.
2. Deliver a gift in Railroad Ride. Press **Home**, then reopen the same task. Compare score, clock, sound and target before resuming. On an emulator, repeat after Android reclaims the background process. Closing the task deliberately starts a new ride.
3. On a disposable emulator, export one picture from each editor. Open [My pictures](remote.md#my-pictures) after restarting the app. Expect four PNGs (Santa Selfie, Elf Maker, Santa Postcards and Season of Giving), one JPEG (Santa's Canvas) and one animated GIF (Snowbox). Step through them in full screen. On the canvas, undo, redo and save again. Expect one copy and no discard prompt. Leave another ornament unsaved and check that its prompt still appears. Test all three [cinema shows](remote.md#weihnachtskino-christmas-cinema) with a damaged test picture between good ones. Check order, pause and retry on the next visit.
4. Start a game with a previous score and press OK immediately. The brief record hint should leave the score, clock and controls readable. Check both the points and time rows in Penguin Dash. Finish a scored game, reopen **My records** after restarting, and check the same entry. Verify that abandoning a round adds nothing. Use only your own test results and pictures when checking removal.
5. Use the [journey preview](remote.md#debug-journey-preview). Cross takeoff inside the gallery and cinema. Expect one choice on returning. Recreate the fullscreen view across landing and New Year without restarting the preview process. Compare the timed finale with a recap opened from the clock. Run the entire accelerated route and verify all 600 stops, the return to the village and the normal TV clock afterwards.
6. On a physical TV, check an in-place update with the same signing key. Sample memory and frame times during the trip, inspect app crashes and note the playback speed. Keep test captures local and exclude personal content.

## Compare village drawing and tracker memory

Use the same device, screen size, graphics backend and build type for both runs. Restart the app process each time. Keep the app language, animation settings and journey preset unchanged.

1. From **Play**, go down seven rows to the reindeer nursery. Visit the greenhouse, gift wrapping and the disco. Start **Wrap Battle** and return to the same card. Continue to the gym, then use the button at the bottom to return to the village entrance.
2. At each resting scene, reset the app's Android frame statistics and sample for five seconds. Record the median of `SyncQueued - DrawStart` for the latest 120 valid frames and Android's 95th percentile of total frame duration. Compare each value with its own baseline. Repeat outliers in reverse build order. Check the dividers and selection ring as well.
3. Start the [debug journey preview](remote.md#debug-journey-preview) on approach to Tokyo. Zoom after 8 and 20 seconds and return to the sleigh after 16 and 28 seconds. Record the app's total PSS every four seconds from 0 to 76 seconds. Compare the median and highest sample, then return to the village. This includes the village behind the map. A sample can miss a short peak.
4. In a separate pass, open the delivered postcard, flip it, step through several cities and return. Check the picture, caption and number together. Interrupt a return to the entrance by pressing Down again and check that all visible layers reload.

Record emulator and hardware results separately. An emulator cannot predict a TV's frame rate or graphics memory use.
