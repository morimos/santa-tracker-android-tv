# Getting started

[Project overview](../README.md) · [Activities and controls](activities.md)

Christmas Village TV runs on Android TV and Google TV devices with Android 11
(API 30) or later. You need a remote with a directional pad, OK and Back.
Railroad Ride also requires OpenGL ES 3.0. See [TV compatibility](compatibility.md)
for the devices tested.

The project publishes source code only. There is no APK on GitHub or in an
app store. The first build needs an internet connection to download tools and
dependencies. The installed app works offline.

## Building with Android Studio

1. In Android Studio, clone the [repository](https://github.com/morimos/santa-tracker-android-tv)
   and open the project root on the `develop` branch.
2. Use JDK 17 for Gradle. In the SDK Manager, install Android SDK Platform 34,
   Build Tools 34.0.0 and Platform Tools. Let Gradle finish syncing.
3. Connect a TV with Android debugging enabled and authorize your computer,
   or start an Android TV emulator in Device Manager.
4. Select the `santa-tracker` app and the target device, then choose *Run*.
   Android Studio builds, installs and opens the debug app.

On the TV home screen, look for *Weihnachtsdorf TV* if the TV is set to
German or *Christmas Village TV* in all other languages. The debug app adds
*· Test* to the name. It keeps its settings and records separate from the
[release build](development/build.md#release).

## First launch

Press OK on *Play* to start the suggested activity. Press Down to browse
the village or Up, then OK to open the full menu. The white outline marks
the current selection. The speaker button above *Play* turns on sound,
which starts muted.

The app uses the TV's language when supported and falls back to English.
To change it, open *Options* above the menu grid and select *Language*.
Choose *Use TV language* to restore automatic selection. Changing the language
in the village leaves the name and banner on the TV home screen unchanged.

The red clock opens the [Santa Tracker](tracker.md). All [activities](activities.md)
remain available throughout the year.
