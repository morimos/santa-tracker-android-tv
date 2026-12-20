# Offline tracker comparison · 0.50.0

[Overview](../README.md) · [Remote controls](remote.md#offline-santa-tracker) · [Architecture](architecture.md#native-offline-journey) · [Build and test](../README.md#build-and-test)

The TV tracker follows an independent 600-city route. It needs no server, location permission or downloaded map tiles. This review compares its behavior with the pinned Google sources. The performance comparison covers two versions of this TV app on the same emulator. Neither Google client was benchmarked.

## What changed since 0.47.0

| Behavior | 0.47.0 | 0.50.0 |
| --- | --- | --- |
| Dynamic landing | 454 cities after flights of at least one minute | All 600 cities, including the 146 after shorter flights |
| Short flights | Level throughout | Still level until touchdown. The close-up takes two seconds to settle and levels out in the last five seconds of the stop. |
| Decorative parcels | Screen offsets followed the moving sleigh or chimney | The release point follows the itinerary at launch. Each parcel lands on the map and stays there during its one-second fade. |
| Time and totals | 25 hours, 600 cities, eight billion gifts | Same route, times and counters. The parcel animation never advances the counter. |

0.48.0 changed the landing camera. 0.49.0 changed parcel motion. 0.50.0 adds a whole-journey regression test and this comparison. **Classic** remains the default. Choose **Dynamic** in [Automatic camera](remote.md#automatic-camera) to see the landing change.

## How the TV version compares with Google

The references are [Google Santa Tracker Web at 569b9e88][web] and [Google Santa Tracker Android at ee84db8e][android]. These are source snapshots. Google's live service can vary by season and configuration.

| Area | Google reference | Offline behavior and limits |
| --- | --- | --- |
| Countdown and launch | [Web clock][clock] and [time fields][time] | The [village, preview and full map](remote.md#north-pole-and-takeoff) share the rolling clock. Days stand alone at 300 or more. Leading units disappear as the deadline approaches. The final ten seconds lead into the flight. The 1 December preview above the village is a TV shortcut. |
| Route and map | [Web map calculations][map] and [Android map][fragment] | The [bundled route](../tracker/src/main/assets/tracker/route.tsv) starts at 10:00 UTC on 24 December. Santa follows great-circle legs over a Natural Earth map. The next stop, visited pins and up to 20 recent flights stay visible as space permits. The same schedule repeats each year. |
| Camera and remote | [Web tracker][tracker] and [Android stop view][landing] | Follow Santa, browse visited stops, zoom, fly around the sleigh or [explore freely](remote.md#explore-the-map). Back restores tracking. The TV camera tilts the flat map with a perspective transform. Buildings and terrain have no 3D geometry. |
| Presents | [Android parcel animation][presents] | Five bundled sprites alternate sides. The first visible zoom sets each spread. A map keeps up to three active paths, even when the camera turns. Reopening the map can change the spread. These are decorative landing points, independent of households and postal addresses. |
| Statistics and location | [Web stats][stats] and [nearest stop][map] | Detailed, compact, timeline and hidden layouts share the same route clock. A [confirmed city](remote.md#my-location-and-arrival-time) enables distance and scheduled arrival. A TV time zone can suggest a city. It never silently sets a destination or forecast. |
| Post and news | [Web mailbox][mail] and [Android cards][cards] | The [mailbox](remote.md#postcards) has 190 picture cards. The other 410 stops have notes. The [journal](remote.md#travel-journal), timeline and 20 holiday facts unlock from local timestamps. No external feed or sharing service is needed. |
| Village and return | [Web village][village] and [Android tracker activity][activity] | The [embedded map](remote.md#embedded-village-map) shares the schedule with Fullscreen. Takeoff leaves an active game alone. At 11:00 UTC on 25 December, the camera pulls back. OK holds the totals. Without input the village returns. The [recap](remote.md#journey-recap) stays available until 1 January at 00:00 UTC. |

Weather, Street View, city photo galleries, live feeds, video streams, automatic time-zone forecasts, spoken arrival and departure announcements and a second classic Android theme are outside the scope of this version. The Classic camera setting only changes camera movement.

## Regression coverage

Run both modules' [offline tests](../README.md#build-and-test) with the Gradle dependencies cached. The [playback test](../tracker/src/test/java/com/google/android/apps/santatracker/tracker/JourneyPlaybackTest.kt) reuses one camera and three parcel slots at 90,001 one-second samples including takeoff and landing. It checks the sleigh's screen bounds, every tilted stop, finite parcel projections, monotonic totals and the final world view. That cadence tests state transitions. It cannot measure drawing speed.

The [flight tests](../tracker/src/test/java/com/google/android/apps/santatracker/tracker/JourneyFlightTest.kt) check approach, touchdown, hold and departure at every city. The [parcel tests](../tracker/src/test/java/com/google/android/apps/santatracker/tracker/JourneyPresentsTest.kt) cover both date-line directions, camera changes, slot reuse, time jumps and the fade. The [route tests](../tracker/src/test/java/com/google/android/apps/santatracker/tracker/SantaRouteTest.kt) check gifts and distance at arrival and departure boundaries.

### Emulator walkthrough

The 0.50.0 debug build completed the 90-second accelerated trip. Its recap showed 600 cities, 298,223 km, eight billion gifts, 190 picture postcards and 410 notes. All four recap views opened with the D-pad. The Hilo postcard flipped, the journal listed Pago Pago and the fact reader wrapped from the last country to the first.

At normal speed, the countdown kept focus as it dropped the minute field. The preview opened Fullscreen at departure. A long OK press opened the Berlin postcard. Back restored the selected journal entry after reading. The free map returned to follow mode. Detailed, Compact and the journey timeline displayed their respective panels. Selecting Potsdam on the map produced the expected local arrival at 20:32:10 on 24 December in Berlin time. The forecast changed to a greeting and a note on arrival. Clearing the choice removed the home panel.

A game in progress continued through takeoff. The village offered tracking when the game closed. On the final approach to the North Pole the recap opened, then returned to the village without input. At the UTC year change the clock showed the new countdown. This walkthrough used the German UI. It did not assess speaker output or every language layout.

## Emulator comparison

Both builds used the same Android TV emulator (API 31, 1280 × 720, 60 Hz, SwiftShader), German UI, Europe/Berlin, Dynamic camera, Detailed dashboard, no saved city, muted sound and animation scale 1. Measurements use the debug build at normal speed. The baseline was 0.47.0 (`edb6d8b8`). The 0.50.0 renderer matches 0.49.0 (`7d46c703`).

### Reproduce the sample

1. Set `EMULATOR_SERIAL` to a disposable emulator with automatic time off. Set the guest clock to 24 December 2026 at 10:04 UTC and restart the app. Wait nine seconds in Fullscreen. Do not change a physical TV's clock.
2. Set the guest clock to the offset below, relative to 10:00 UTC. Wait four seconds, reset the app's `gfxinfo` statistics, wait eight seconds and read them. Keep the tracker in the foreground and take any screenshots outside the timed interval.
3. Run flight, Yokohama and Berlin in that order for three cycles on 0.47.0 and three on 0.50.0. To check for outliers, repeat Yokohama and Berlin twice in that order, then flight twice, first on 0.50.0 and then on 0.47.0. Keep all five runs per scene, including slow ones. The [accelerated preview](remote.md#debug-journey-preview) skips automatic camera motion and parcels and cannot substitute for these samples.

| Scene | Set clock to | Approximate window after takeoff | What to watch |
| --- | --- | --- | --- |
| First flight | +296 s | 300–308 s | Sleigh, path and parcels on the way to Kiritimati |
| Yokohama | +9,918 s | 9,922–9,930 s | Short flight, touchdown at +9,925 s and the new tilt |
| Berlin | +34,193 s | 34,197–34,205 s | Longer flight, touchdown at +34,200 s and a fact card |

```sh
# Use only the selected test emulator. Run once per sample after the four-second wait.
pkg=io.github.morimos.santatrackertv.debug
(
case "${EMULATOR_SERIAL:-}" in
  emulator-[0-9]*) ;;
  *) echo "Select a disposable Android emulator" >&2; exit 1 ;;
esac
adb -s "$EMULATOR_SERIAL" shell \
  "dumpsys gfxinfo $pkg reset >/dev/null && date +%s%3N && sleep 8 && date +%s%3N && dumpsys gfxinfo $pkg"
)
```

### Results

Each value is the median of five runs. Brackets give the lowest and highest run. Frame counts are totals for the sample window. Android reports frame-time percentiles in milliseconds. At the p95 threshold, 95% of the recorded frames took that long or less.

| Scene | Build | Frames | p50 (ms) | p95 (ms) | p99 (ms) |
| --- | --- | --- | --- | --- | --- |
| Flight | 0.47.0 | 234 [207–235] | 9 [7–20] | 12 [9–77] | 23 [10–109] |
| Flight | 0.50.0 | 227 [92–235] | 14 [8–22] | 24 [10–350] | 26 [10–500] |
| Yokohama | 0.47.0 | 264 [252–267] | 10 [8–23] | 13 [11–38] | 20 [12–61] |
| Yokohama | 0.50.0 | 260 [246–265] | 10 [9–19] | 13 [11–27] | 18 [14–250] |
| Berlin | 0.47.0 | 259 [229–263] | 12 [9–34] | 18 [11–57] | 48 [12–105] |
| Berlin | 0.50.0 | 258 [204–262] | 10 [9–29] | 12 [11–97] | 13 [13–250] |

**Prioritize the first flight on hardware.** Its median p95 rose from 12 to 24 ms. Yokohama was unchanged at 13 ms despite the new landing view. Berlin went from 18 to 12 ms. The ranges overlap in all three scenes. These results do not establish a consistent slowdown or speedup.

One 0.50.0 flight run rendered only 92 frames in about eight seconds and had a 350 ms p95. The other four rendered 227, 227, 235 and 235 frames. The slow run began almost a second later in the flight than the nominal offset and remains in the table. Both landing scenes also had a 250 ms p99 in one run each. Neither the timing nor the sample size identifies a cause.

The app schedules normal flight updates about 33 ms apart. Animated markers can redraw between updates. Frame counts measure rendering work, not the number of unique map positions or guaranteed display refreshes. Android's primary jank counter stayed at zero even during slow samples while the legacy counter varied widely. Neither is used as a pass criterion.

The emulator used software rendering under varying host load. This sample covers three short map scenes, not continuous playback for 25 hours, remote latency or memory pressure on a physical TV. A device run is still needed before drawing conclusions about smoothness.

## Device checks before fine-tuning

These measurements cover an emulator only. Use the [debug journey preview](remote.md#debug-journey-preview) on a free TV for the following checks, without changing its system clock.

- Start one minute before departure. Keep the red clock selected across the change to seconds, then watch the last ten seconds and takeoff from the North Pole. Repeat with animations off and restore the original setting.
- Choose Dynamic. From the city picker, check Yokohama (47) and the short flight from Berlin (218) to Potsdam (219). Check the two-second landing, steady hold and last five seconds. Compare with Classic.
- Follow the route from Tonga to Fiji. Turn the camera, zoom and return with Back. Watch whether landed parcels remain in place as the map moves. Check for pauses during the first turn and at the first detailed view of a city.
- Confirm a test city, compare the forecast on both maps and read the letter at arrival. Check that the journal keeps its selection while a new stop arrives. Clear the test selection afterward.
- Start 15 seconds before landing. Check the return to the village with no input, then repeat with OK to keep the recap open. Exit the simulated journey and restore the previous settings.


[web]: https://github.com/google/santa-tracker-web/tree/569b9e8837739e4e230c7afdd753fae9d7f60674
[android]: https://github.com/google/santa-tracker-android/tree/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9
[clock]: https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/src/elements/santa-countdown.js
[time]: https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/src/lib/time.js
[map]: https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/maputils.js
[tracker]: https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker.js
[stats]: https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker-stats.js
[mail]: https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker-mailbox.js
[village]: https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/index.html
[fragment]: https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/TrackerMapFragment.kt
[landing]: https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/followsanta/AtLocation.kt
[presents]: https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/PresentMarker.kt
[cards]: https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/CardAdapter.kt
[activity]: https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/TrackerActivity.kt
