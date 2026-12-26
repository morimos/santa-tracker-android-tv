# Build and install

[Project overview](../../README.md) · [Development](README.md)

For Android Studio, see [Getting started](../getting-started.md). These
examples use a POSIX shell. On Windows, use `gradlew.bat` for Gradle tasks.

## Requirements

Use JDK 17 and the Android SDK. Set `ANDROID_HOME` to the SDK directory.
Put the SDK command-line tools and `platform-tools` on your `PATH`.

To get the latest development code, clone the `develop` branch. If you
already have the source code for the version you want, skip this step.

```sh
git clone --single-branch --branch develop https://github.com/morimos/santa-tracker-android-tv.git
cd santa-tracker-android-tv
```

Check `versionName` in the [app build file](../../santa-tracker/build.gradle)
to confirm the version. Run the SDK and Gradle commands from the folder
containing `settings.gradle`.

```sh
sdkmanager "platforms;android-34" "build-tools;34.0.0" "platform-tools"
```

The [wrapper](../../gradle/wrapper/gradle-wrapper.properties) selects Gradle 8.7.
The [root build](../../build.gradle) pins Android Gradle Plugin 8.5.2 and Kotlin
1.9.24. The first build downloads Gradle and dependencies. Once cached, use
`--offline` to build without a network connection. Both variants include the
itinerary, artwork and language packs. Neither requires API keys, Node, import
tools or a Google Web checkout.

For installation, connect one authorized Android TV or Google TV device or
emulator running Android 11 (API 30) or later. Check the target with
`adb devices`. If several devices are connected, use `adb -s SERIAL` for each
device command. Railroad Ride requires OpenGL ES 3.0.

## Debug

Gradle signs the debug APK automatically. The following commands build,
install and launch it.

```sh
./gradlew :santa-tracker:assembleDebug
adb install -r santa-tracker/build/outputs/apk/debug/santa-tracker-debug.apk
adb shell am start -n io.github.morimos.santatrackertv.debug/com.google.android.apps.santatracker.village.VillageActivity
```

Look for the *· Test* suffix in the launcher. Only this variant includes
the [journey simulator and graphics tests](testing.md#debug-journey-preview).

## Release

The release uses the TV clock. Gradle produces an unsigned APK. To install
it locally, set `KEYSTORE` to the path of your own signing keystore outside
the repository. The example assumes a single key. For multiple entries,
pass `--ks-key-alias` with the desired alias. Enter passwords at the prompt.

```sh
./gradlew :santa-tracker:assembleRelease
BT="$ANDROID_HOME/build-tools/34.0.0"
APK="$HOME/christmas-village-tv.apk"
"$BT/apksigner" sign --ks "$KEYSTORE" --out "$APK" \
  santa-tracker/build/outputs/apk/release/santa-tracker-release-unsigned.apk
"$BT/apksigner" verify "$APK"
adb install -r "$APK"
```

Open the launcher entry without *· Test*. Keep the same signing key for
updates. The release ID is `io.github.morimos.santatrackertv`. Debug adds
`.debug`, so both variants can coexist. Each has its own settings, records
and access to exported pictures. Keep keys, passwords and APKs out of Git.

See [Testing](testing.md) for unit tests, lint and device checks.
