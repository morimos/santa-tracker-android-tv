# Archived tracker comparison, 0.47.0 and 0.50.0

[Project overview](../../../README.md) · [Current test procedures](../testing.md)

This comparison records two debug builds of Christmas Village TV on one
emulator. It does not measure either Google client or establish current
[TV compatibility](../../compatibility.md).

## Scope

Version 0.47.0 (`edb6d8b8`) used the dynamic landing view at 454 stops.
Version 0.48.0 added the other 146 while keeping short flights level.
Version 0.49.0 (`7d46c703`) anchored parcel drops to map coordinates.
Version 0.50.0 (`14651df4`) kept that renderer and added a full-route test.
The schedule and gift totals stayed the same.

The comparison used [Google Santa Tracker Web at 569b9e88][web] and
[Google Santa Tracker Android at ee84db8e][android] as design references.

| Reference | TV adaptation in 0.50.0 |
| --- | --- |
| [Web clock][clock], [time fields][time] and [village][village] | Shared countdown and a December preview above the village. |
| [Web calculations][map], [map][fragment] and [tracker][tracker] | Offline great-circle routes, local map outlines and TV remote navigation. |
| [Landing][landing] and [presents][presents] | A perspective transform on the flat map and decorative parcels independent of the delivery counter. |
| [Statistics][stats], [mailbox][mail] and [cards][cards] | Arrival estimates for a confirmed city and local messages timed to the route. |
| [Android tracker activity][activity] | The village stayed accessible throughout the trip and after landing. |

## Journey checks

The German-language walkthrough covered takeoff, the return from a game,
free exploration, Berlin mail, the Potsdam arrival forecast, landing and
the UTC year change. The 90-second accelerated run ended with 600 cities,
298,223 km, eight billion gifts, 190 picture postcards and 410 notes.
All four recap views opened. The walkthrough did not assess speaker output
or other language layouts.

The [playback test](../../../tracker/src/test/java/com/google/android/apps/santatracker/tracker/JourneyPlaybackTest.kt)
sampled 90,001 positions, including both endpoints. Separate tests covered
[landings](../../../tracker/src/test/java/com/google/android/apps/santatracker/tracker/JourneyFlightTest.kt),
[parcel motion](../../../tracker/src/test/java/com/google/android/apps/santatracker/tracker/JourneyPresentsTest.kt)
and [route boundaries](../../../tracker/src/test/java/com/google/android/apps/santatracker/tracker/SantaRouteTest.kt).
Those tests measure state changes, not drawing speed.

## Emulator benchmark

Both builds used an Android TV 12 emulator (API 31, 1280 × 720, 60 Hz,
SwiftShader), German UI, Europe/Berlin, Dynamic camera, Detailed dashboard,
normal playback speed, no saved city, muted sound and animation scale 1.

### Reproduce the sample

1. Set `EMULATOR_SERIAL` to a disposable emulator with automatic time off. Set the guest clock to 24 December 2026 at 10:04 UTC and restart the app. Wait nine seconds in Fullscreen. Do not change a physical TV's clock.
2. Set the guest clock to the offset below, relative to 10:00 UTC. Wait four seconds, reset the app's `gfxinfo` statistics, wait eight seconds and read them. Keep the tracker in the foreground and take any screenshots outside the timed interval.
3. Run flight, Yokohama and Berlin in that order for three cycles on 0.47.0 and three on 0.50.0. To check for outliers, repeat Yokohama and Berlin twice in that order, then flight twice, first on 0.50.0 and then on 0.47.0. Keep all five runs per scene, including slow ones. The [accelerated preview](../testing.md#debug-journey-preview) skips automatic camera motion and parcels and cannot substitute for these samples.

The offsets and sample windows below are in seconds after takeoff.

| Scene | Set clock | Sample window |
| --- | --- | --- |
| First flight to Kiritimati | +296 | 300–308 |
| Yokohama, landing at +9,925 | +9,918 | 9,922–9,930 |
| Berlin, landing at +34,200 | +34,193 | 34,197–34,205 |

Watch parcel motion in flight, the tilt after the short approach to
Yokohama and the holiday fact after the longer approach to Berlin.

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

#### Flight

| Metric | 0.47.0 | 0.50.0 |
| --- | --- | --- |
| Frames | 234 [207–235] | 227 [92–235] |
| p50 (ms) | 9 [7–20] | 14 [8–22] |
| p95 (ms) | 12 [9–77] | 24 [10–350] |
| p99 (ms) | 23 [10–109] | 26 [10–500] |

#### Yokohama

| Metric | 0.47.0 | 0.50.0 |
| --- | --- | --- |
| Frames | 264 [252–267] | 260 [246–265] |
| p50 (ms) | 10 [8–23] | 10 [9–19] |
| p95 (ms) | 13 [11–38] | 13 [11–27] |
| p99 (ms) | 20 [12–61] | 18 [14–250] |

#### Berlin

| Metric | 0.47.0 | 0.50.0 |
| --- | --- | --- |
| Frames | 259 [229–263] | 258 [204–262] |
| p50 (ms) | 12 [9–34] | 10 [9–29] |
| p95 (ms) | 18 [11–57] | 12 [11–97] |
| p99 (ms) | 48 [12–105] | 13 [13–250] |

### Interpretation

Median p95 rose from 12 to 24 ms on the first flight, remained at 13 ms
in Yokohama and fell from 18 to 12 ms in Berlin. The ranges overlapped
in all three scenes. The small sample and variable host load do not
establish a consistent change in performance.

One 0.50.0 flight sample began almost a second late and recorded 92 frames
with a 350 ms p95. The other four recorded 227, 227, 235 and 235 frames.
Both landing scenes had one run with a 250 ms p99. All samples are included.

Normal flight updates were scheduled roughly 33 ms apart. Marker redraws
could add frames between updates. The primary Android jank counter stayed
at zero even in slow runs, while the legacy counter varied. Neither was
used as a pass criterion. These short software-rendered samples cannot
predict hardware frame times, memory pressure or sustained operation.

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
