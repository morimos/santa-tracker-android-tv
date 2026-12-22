# Testing

[Project overview](../../README.md) · [Development](README.md)

## Automated checks

Follow the [build requirements](build.md#requirements). Run the unit tests
for both modules and variants, then run Android lint against the release.

```sh
./gradlew :tracker:testDebugUnitTest :santa-tracker:testDebugUnitTest
./gradlew :tracker:testReleaseUnitTest :santa-tracker:testReleaseUnitTest
./gradlew :tracker:lintRelease :santa-tracker:lintRelease
```

Each module writes results under `build/reports/`. For changes to the route,
assets or translations, also run the offline checks from the repository root
with Python 3.9 or later and Git available.

```sh
python3 -m unittest discover -s tools
python3 tools/verify-sources.py
python3 tools/import_languages.py --check
```

These checks use bundled files and local fixtures. Follow the
[asset review procedure](assets.md) before adopting upstream changes.

## Release checks

Use a [locally signed release](build.md#release) on a clean TV emulator.
Check the merged manifest for unexpected permissions. Disconnect the emulator
from the network and confirm that the village, games and tracker still work.
Repeat the affected paths on hardware, including an update signed with the
same key when a previous release is available.

| Area | Procedure and expected result |
| --- | --- |
| Navigation | Open all [33 activities](../activities.md) and three cinema shows. Return to the original card each time. Sample launches from the menu, Family Guide and leaderboards. Check My pictures and My records from both the village and the menu. |
| Remote and sound | Test taps, holds, repeats, Back and focus after dialogs. Holding OK on Options opens regular settings. Toggle sound twice while paused in Elf Express and Snowball Storm. Each label should describe the next action. Check for duplicate audio after resuming. |
| Display | Check text, focus and score overlays at 720p and 1080p. Change languages, restart and verify the selection. Check both time and points in Penguin Dash. |
| Sources and licenses | Open *Sources and changes* with the app set to German, English and a third language. Expect the German summary only for German and the English summary otherwise. Check that the library inventory and original licenses stay the same. |
| Records | Finish a scored game. Verify its entry in My records after restarting. Start it again and press OK during the record hint. Abandon the round and check that no new score appears. |
| Task recovery | In Railroad Ride, deliver a gift, press Home and reopen the same task. Compare score, clock, sound and target. Repeat with an active Snowball Storm match. |

On an emulator, also let Android reclaim the background process, for example
with `adb shell am kill io.github.morimos.santatrackertv` after pressing Home.
Verify that the old process has stopped before reopening the retained task.
Expect a paused match in Snowball Storm when Android returns valid saved state.
Keep the task in Recents and avoid force-stop.

### Pictures and cinema

On a disposable emulator, save one picture from each editor. Check the filename
prefixes and formats, then restart the app. In My pictures, open each export
in full screen.

- PNG from Santa Selfie (`SantaSelfie`), Elf Maker (`ElfMaker`), Santa Postcards
  (`SantaPostcard`) and Season of Giving (`Ornament`)
- JPEG from Santa's Canvas (`SantaCanvas`)
- Animated GIF from Snowbox (`Snowbox`)

To test an update, save a picture with the previous build first. Install the
new build over it with the same package name and signing key. Verify that the
earlier picture stays in place and new exports use the
[current directory](architecture.md#drawings-and-exports). Check both in
My pictures and the cinema. Confirm that the gallery totals include both
and exclude files from other apps.

Undo and redo a canvas edit, then save the identical result again. Expect one
copy and no discard prompt. Leave a different ornament unsaved and check that
the prompt appears. Place a damaged test picture between two valid ones. Check
that each cinema show skips it, supports pause and retries on a later visit.
Test cancellation before confirming deletion. Remove only your own test files
and records.

## Seasonal checks

Test the [journey](../tracker.md) at the UTC boundaries for departure,
landing and New Year. In a release build, use a disposable emulator that
allows manual clock changes. Start just before each boundary, let the clock
advance and repeat after backgrounding the app. Check local time formatting
in different time zones. Leave physical TV clocks unchanged.

[JourneyPlaybackTest](../../tracker/src/test/java/com/google/android/apps/santatracker/tracker/JourneyPlaybackTest.kt)
samples every second of the route. It checks all 600 landings, sleigh position,
parcel coordinates and cumulative totals. Measure rendering separately.

## Debug journey preview

In the debug village menu, highlight Options and hold OK for about half a
second. Select **Technical tests → Simulate journey**. The preview affects
only the running app. Choose **TV clock** afterwards or end the debug process.

| Preset | What to check |
| --- | --- |
| Departure time −60 s or departure | Watch the final countdown and launch. Repeat with a game, gallery or cinema open. The activity should continue. Expect one offer to follow Santa on return. |
| Tokyo or New York City | Start 30 seconds before arrival. Check automatic zoom and the landing view at normal speed. |
| Berlin | Check the postcard, fact and greeting with Berlin selected as home. Open the postcard from the journal, flip it and return to the same entry. |
| Time in UTC | Choose an hour, then a minute. Try 24 December at 10:37 UTC for the first fact in Auckland ten seconds later. |
| 600 destinations | Select a group of 25, then a city. Left and Right jump five entries here and in the time picker. Compare Dynamic and Classic on the short flight from Berlin to Potsdam. |
| See the route ×1000 | Run the 90-second trip through landing. Check the final 600 stops and eight billion gifts. Sound, automatic zoom and flying parcels are suppressed at this speed. |
| Go to the Village −15 s | Check the automatic return to the village at landing. Repeat with OK to hold the totals. |
| Journey recap or 1 January −30 s | Open the recap from the village clock. Verify that the new countdown replaces it at midnight UTC. |

The separate 3D test measures the interval from app input to the start of
rendering. Wireless remote and display latency fall outside that interval.

## Performance and memory

Compare two debug builds on the same device. Keep resolution, graphics backend,
language, animation settings and camera mode fixed. Restart the process before
each run. Keep screenshots outside timed intervals. Repeat outliers in reverse
build order.

1. Visit the nursery, greenhouse, gift wrapping area and disco. Open Wrap
   Battle and return. Continue to the gym. Check the dividers and focus ring
   after each transition. Reverse direction during the return to the entrance
   and check that the visible layers reload.
2. At each resting scene, reset frame statistics and sample for five seconds.
   Compare the median of `SyncQueued - DrawStart` for the latest 120 valid
   frames and Android's 95th percentile of total frame time separately.

```sh
pkg=io.github.morimos.santatrackertv.debug
adb shell dumpsys gfxinfo "$pkg" reset
sleep 5
adb shell dumpsys gfxinfo "$pkg" framestats
```

For tracker memory, start the Tokyo preview at normal speed. Zoom at 8 and
20 seconds and return to the sleigh at 16 and 28 seconds. Sample
`adb shell dumpsys meminfo "$pkg"` every four seconds from 0 through 76 seconds.
Compare the median and maximum total proportional set size (PSS). This includes
the village behind the map. Short peaks can fall between samples.

Keep logs and captures local. Report the build, device, test scope and limitations
in [TV compatibility](../compatibility.md). Distinguish launches from completed
levels and emulator results from hardware observations. The
[historical tracker comparison](archive/tracker-comparison.md) documents a
separate emulator benchmark.
