# Architecture

[Project overview](../../README.md) · [Development](README.md)

## Modules

Christmas Village TV builds on [Google Santa Tracker Android][android]. It adapts
[Google's web village][web] and its activities to native Android views and a TV remote.
The [source credits](../../LICENSES.md) describe the adaptations and original materials.
The [Gradle project](../../settings.gradle) has two modules.

| Module | Responsibility |
| --- | --- |
| [`santa-tracker`][app] | TV launcher, village, activities, input, language packs and tracker screens |
| [`tracker`][tracker] | Journey schedule, itinerary, map, camera, journal, counters and tracker audio |

The application depends on the tracker library. Gradle packages both modules'
assets in the app. The [import tools](../../tools) run separately. The app runs
offline without a WebView. Neither build requests internet access.

The [manifest][manifest] exposes `VillageActivity` as the Leanback launcher. Other
activities are internal. [Debug](../../santa-tracker/src/debug) adds diagnostics and
a simulated journey clock. [Release](../../santa-tracker/src/release) uses the system
clock. The two builds have separate application IDs and private data.

## Navigation and input

[VillageActivity][launcher] routes key events to the active screen or overlay.
[VillageModel][model] tracks the selected card, page and column. The menu uses a
separate [grid][grid] that remembers the preferred column across wide tiles.
Both use the same `Stop` identifiers and launch handler. Changing languages leaves
these identifiers intact.

The village stays on the Android back stack while a game runs. The menu, Family Guide
and My records are overlays in the village. Returning to an overlay restores its
selection. `GameReturn` supplies the corresponding exit label. My pictures and
the cinema use separate activities.

Games interpret key presses and releases locally. Clear held inputs when focus
changes. Build & Bolt also accepts joystick directions and uses Android input
device IDs to distinguish two players.

## Rendering and audio

[DorfView][view] scales the village artwork and focusable controls together inside
a 16:9 viewport. Canvas draws the layers and Lottie supplies selected animations.
Move focus to the next control before hiding the previous one so Android does
not select an unrelated button.

The village loads the entrance first. [VillageRooms][rooms] schedules decoding for
later sections and their neighbors, discarding results from canceled requests.
Opening the full tracker releases the embedded map and trims distant room bitmaps.

Railroad Ride uses OpenGL ES 3.0. Elf Ski, Snowball Storm and Snowbox use OpenGL ES 2.0.
Keep graphics resources on the rendering thread and save only the game model when
Android recreates a screen.

`DorfAudio` uses SoundPool for short effects and MediaPlayer for music and ambient
tracks. Playback depends on visibility, audio focus and the village mute preference.
The village starts muted and passes its setting to activities. The app leaves the
TV volume unchanged.

## Local state

### Game sessions

Snowball Storm keeps the match in a ViewModel during configuration changes.
[SnowActivity][snow] also saves a snapshot in the Android task. If Android restores
that task after terminating the process, [SnowGame][match] restores an interrupted
round in the paused state. A completed round returns to its result screen.
Exiting the game ends the session.

Code Boogie, Elf Ski and Penguin Dash use the same [checkpoint format][checkpoint]
with a separate version tag for each game. These checkpoints exist only in saved
instance state. The game starts fresh if its snapshot is missing, exceeds 96 KiB,
has an unknown tag or fails the checksum.

[Railroad Ride](../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/RailGame.kt)
uses its own snapshot format. An interrupted ride reopens in the pause menu.
A finished ride reopens on the results screen.

### Preferences and records

Private preferences hold settings, the confirmed home city, Elf Maker and Santa Selfie
drafts, and local records. [RecordBoard][boards] keys each leaderboard by activity,
variant and metric. The round observer records a finish once, including when Android
restores a result screen. `RecordStore` retains up to five qualifying results per board.

### Drawings and exports

Santa's Canvas and Season of Giving cache a temporary draft per editor. Only the
suspended task has the token to reopen it. Snowbox saves scene data in the task.
Restoring an editor does not export a picture.

All six editors publish new PNG, JPEG or GIF files through [PictureStore][pictures]
in the shared `Pictures/Christmas Village TV` directory. Earlier exports remain
in `Pictures/Weihnachtsdorf`. Updates leave their names and locations intact.

My pictures and the cinema use the same MediaStore query. The owner package
must match the running app. The filename prefix must match the directory,
and the extension and media type must match the editor. `PictureStore` serializes
saves, checks for identical files and applies [storage limits][policy] across
both directories. Incomplete exports block further saves if usage cannot be
calculated. The gallery rechecks each item in its original directory before
deleting it. The cinema only reads saved pictures.

## Languages

[VillageScreen][text] configures each activity with a bundled language pack.
A valid saved choice takes priority over the TV's first locale. Unsupported
locales fall back to English. `TvText` looks up TV-specific text before Google
messages in that pack. Android selects the launcher name and banner separately
using the TV's language.

Translations and Quick Draw use installed voices that support offline playback.
Text remains available without a suitable voice. Elvish uses bundled recordings.

## Native offline journey

The [village map][inline] and [full tracker][fullscreen] use the same cached
[itinerary][route]. [SantaRoute][schedule] calculates position, distance and gift
totals from the time since departure. No flight history is needed on resume.

```mermaid
flowchart TD
    Clock[Journey clock] --> Route[SantaRoute]
    Stops[Bundled itinerary] --> Route
    Route --> Frame[Journey frame]
    Frame --> Map[Map and counters]
    Frame --> Mail[Journal and mailbox]
```

The schedule uses UTC. The embedded December preview follows the TV's local
calendar. If the flight starts during a game, `JourneyEntry` offers the tracker
when the player returns to the village during that flight. See the
[journey guide](../tracker.md) for timing.

The map uses bundled Natural Earth outlines. `JourneyAtlas` retains a world
overview while a worker renders a more detailed area. Panning changes the camera
independently of the route. Only a confirmed home selection stores a GeoNames ID.
The picker uses no device location permission.

### Travel journal

[JourneyTimeline][timeline] schedules city arrivals, facts and milestones from
the itinerary and optional home choice. The journal and sidebar share these
events. Arrival unlocks each city's mail. The [postcard index][postcards] maps
illustrated stops to bundled artwork. Other stops receive text greetings.

### Compact dashboard and screen timer

The compact layout alternates the countdown and gift total alongside the destination.
During flight, [JourneyScreenTimer][timer] keeps the full tracker screen on for
five minutes after entry or interaction. Frame updates cannot extend the deadline.

### Homecoming and recap

[Homecoming][ending] starts a timed recap when the tracker reaches landing.
Choosing to stay cancels the timeout. Opening the recap from the village has no
timeout. Both paths use the final route frame until the UTC year changes.

## Extending the project

Keep game rules independent of views. For a new activity, register its internal
screen, card and launch handler. Check each return path, including recreation.
For seasonal changes, test the schedule at departure, landing and the year boundary.
Follow the [asset review](assets.md), [translation](translations.md) and
[testing](testing.md) procedures for the affected parts.

[android]: https://github.com/google/santa-tracker-android/tree/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9
[web]: https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil
[app]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village
[tracker]: ../../tracker/src/main/java/com/google/android/apps/santatracker/tracker
[manifest]: ../../santa-tracker/src/main/AndroidManifest.xml
[launcher]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageActivity.kt
[model]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageModel.kt
[grid]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageMenuGrid.kt
[view]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/DorfView.kt
[rooms]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageRooms.kt
[snow]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SnowActivity.kt
[match]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SnowGame.kt
[checkpoint]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/GameCheckpoint.kt
[boards]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/RecordBook.kt
[pictures]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/PictureStore.kt
[policy]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/PicturePolicy.kt
[text]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TvText.kt
[inline]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageJourneyView.kt
[fullscreen]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TrackerActivity.kt
[route]: ../../tracker/src/main/assets/tracker/route.tsv
[schedule]: ../../tracker/src/main/java/com/google/android/apps/santatracker/tracker/SantaRoute.kt
[timeline]: ../../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyTimeline.kt
[postcards]: ../../tracker/src/main/assets/tracker/postcards/index.tsv
[timer]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/JourneyScreenTimer.kt
[ending]: ../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/Homecoming.kt
