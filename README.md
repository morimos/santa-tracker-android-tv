# Christmas Village TV

Christmas Village TV is an independent, unofficial, non-commercial community fork of [Google Santa Tracker Android](https://github.com/google/santa-tracker-android). We modernize the original Android application module for Android TV and port the village and selected games from [Google Santa Tracker Web](https://github.com/google/santa-tracker-web) to native Kotlin. You can explore the village, play games and read the storybook offline with a standard TV remote. Google does not publish, sponsor or endorse this open-source project.

**Source code only.** This project provides no prebuilt APKs, GitHub Releases or store downloads.

## Choose a language

Version `0.52.0` includes a [native offline Santa Tracker](docs/remote.md#offline-santa-tracker) with an [animated North Pole countdown](docs/remote.md#north-pole-and-takeoff), an [interactive village map](docs/remote.md#embedded-village-map), a 600-stop itinerary, [personal arrival forecasts](docs/remote.md#my-location-and-arrival-time), a [travel journal with updates from Santa](docs/remote.md#travel-journal), a [map you can explore](docs/remote.md#explore-the-map), a postcard mailbox, [20 holiday fact cards](docs/remote.md#holiday-fact-cards) and a [journey recap](docs/remote.md#journey-recap) alongside twelve village sections and 33 playable activities. The app includes **46 language variants**. On first launch it follows the TV's primary language, with English as the fallback. The German launcher label stays the same in every language.

From **Play**, press **Up** and **OK** to open the village menu. Press **Up** again to reach **Options**, then **OK** twice to open **Language**. Use **Up / Down** to move one row or **Left / Right** to skip five. **OK** saves the choice on this TV. **Back** cancels. The first row, **Use TV language**, restores automatic selection. See [Contributing translations](docs/translations.md) to improve a label or remote hint.

## Explore the village

Open the [village menu](docs/remote.md#village-menu) for direct access to all 33 activities. Press **Menu** or use **Up** and **OK** from **Play**. The six-column grid uses the Web artwork and keeps your place when you return from a game. **Options → Santa's Village** jumps to a section. **Back** from the grid returns to the village.

Press **Down** from **Play** to enter the [Gingerbread Playroom](docs/remote.md#gingerbread-playroom). The first visit starts on Memory Match. From there, press Left for Gift Slingshot, Right for Santa Postcards or Right twice for Present Delivery.

Use **Left / Right** to select a card and **Up / Down** to move between sections. In the last row the left and middle columns lead to Snow Dodgeball, the right column to Present Drop. **OK** opens the selected card and **Back** returns. **Home** remains a system action.

Select a title below for its remote controls. The directions start at **Play** with the middle column selected, as on a fresh launch. If you have already moved sideways, the village remembers your column.

| Destination | From Play | What you can do |
| --- | --- | --- |
| [Countdown](docs/remote.md#north-pole-and-takeoff) | Up, Right twice, OK | Visit the North Pole before takeoff, follow Santa during the flight or open the [journey recap](docs/remote.md#journey-recap) after landing. |
| [North Pole preview](docs/remote.md#north-pole-preview) | Up twice | From 1 December until takeoff, check the countdown above the village. Press OK for Fullscreen. |
| [Gift Slingshot](docs/remote.md#gift-slingshot) | Down, Left, OK | Move along the riverbank. Hold OK or Right and release to shoot a gift onto a boat. |
| [Memory Match](docs/remote.md#memory-match) | Down, OK | Open doors in pairs to find the matching pictures across ten levels. |
| [Santa Postcards](docs/remote.md#santa-postcards) | Down, Right, OK | Combine eight backgrounds and eight characters, preview the card and optionally save it on this device. |
| [Present Delivery](docs/remote.md#present-delivery) | Down, Right twice, OK | Match each moving gift to its column symbol and numbered row before it leaves the belt. |
| [Christmas cinema](docs/remote.md#weihnachtskino-christmas-cinema) | Down twice | Browse three posters. OK explains why playback is disabled. |
| [Railroad Ride](docs/remote.md#bimmelbahnfahrt-railroad) | OK | Press OK to send a gift to the elf in the ring. The first delivery starts the 60-second ride. |
| [Elf station](docs/remote.md#wichtelbahnhof-elf-station) | Down three times or choose it from the menu | Choose Santa Selfie on the left, Elf Maker in the middle or Ollie's story on the right. |
| [Santa Selfie](docs/remote.md#weihnachtsmann-selfie-santa-selfie) | Down three times, Left, OK | Style Santa's beard, add decorations and save a portrait on the TV. |
| [Elf Maker](docs/remote.md#wichtelkiste-elf-maker) | Down three times, OK | Dress an elf, try a dance and save a portrait on the TV. |
| [Ollie Under The Sea](docs/remote.md#ollie-im-meer-ollie-under-the-sea) | Down three times, Right, OK | Press Right to start the 22-page story or OK on the cover to make ripples with the D-pad. |
| [Science lab](docs/remote.md#forschungslabor-science-lab) | Down four times or choose it from the menu | Play Code Lab on the left, Gumball Tilt in the middle or Railroad Ride on the right. |
| [Code Lab](docs/remote.md#code-labor-code-lab) | Down four times, Left, OK | Solve two picture puzzles and program an elf through twelve mazes using moves, loops and jumps. |
| [Gumball Tilt](docs/remote.md#lolli-flipper-gumball) | Down four times, OK | Tilt the board and guide 59 candies into the funnel across 17 levels. |
| [Toy workshop](docs/remote.md#spielzeugwerkstatt-toy-workshop) | Down five times or choose it from the menu | Play Present Bounce on the left, Elf Express in the middle or Snowball Storm on the right. |
| [Present Bounce](docs/remote.md#geschenkeautomat-present-bounce) | Down five times, Left, OK | Move and rotate conveyors and springs to guide round and square gifts into a sack across ten levels. |
| [Elf Express](docs/remote.md#wichtel-express-elf-express) | Down five times, OK | Pick an elf, sort toys on five floors and load eight sleighs. Watch out for snowballs and gusts. |
| [Snowball Storm](docs/remote.md#schneeballsturm-snowball-storm) | Down five times, Right, OK | Pick a 25-elf or 100-elf match against local bots. Move and aim with the D-pad. Press OK to throw in the direction of the red arrow. Back pauses the match. |
| [Christmas kitchen](docs/remote.md#weihnachtsküche-christmas-kitchen) | Down six times or choose it from the menu | Explore Holiday Traditions, compare languages in Translations or play Build & Bolt. |
| [Holiday Traditions](docs/remote.md#holiday-traditions) | Down six times, Left, OK | Pick a pin on the offline world map and press OK to read one of 20 illustrated traditions. Left and Right change countries. Up and Down scroll longer stories. |
| [Translations](docs/remote.md#translations) | Down six times, OK | Compare four holiday expressions in 24 languages and Elvish. Press Left or Right to change the phrase, Up to choose languages or shuffle, and OK on Play to hear the right side. |
| [Build & Bolt](docs/remote.md#build--bolt) | Down six times, Right, OK | Race the clock or a second player across ten levels. Collect parts at worktables, assemble four kinds of toys and deliver them to boxes in your color. |
| [Reindeer Daycare](docs/remote.md#rentierkindergarten-reindeer-daycare) | Down seven times or use the menu | Move between three animated cards with Left and Right. |
| [Quick Draw](docs/remote.md#quick-draw) | Down seven times, Left, OK | Draw four prompts in 30 seconds each. Press OK to lower or lift the pen. Tensor guesses locally. |
| [Santa’s Canvas](docs/remote.md#santas-canvas) | Down seven times, OK | Pick a tool, change color or size, add stickers and snow, undo a stroke or save a JPEG on the TV. |
| [Snowbox](docs/remote.md#snowbox) | Down seven times, Right, OK | Place and edit eight kinds of objects, orbit the camera and export an animated GIF. |
| [Greenhouse](docs/remote.md#gewächshaus-greenhouse) | Down eight times or choose it from the menu | Move between Elf Jetpack, Santa Search and Penguin Dash. |
| [Elf Jetpack](docs/remote.md#elf-jetpack) | Down eight times, Left, OK | Fly with the D-pad. Collect gifts and clocks and dodge hazards before time runs out. |
| [Santa Search](docs/remote.md#santa-search) | Down eight times, OK | Find six characters in each scene. Move the magnifier, press OK to check and hold OK to zoom. |
| [Penguin Dash](docs/remote.md#penguin-dash) | Down eight times, Right, OK | Glide across snow and moving ice. Collect gifts and reach the finish as fast as possible. |
| [Gift Wrapping](docs/remote.md#geschenkepackerei-gift-wrapping) | Down nine times or choose it from the menu | Move between Elf Ski, Season of Giving and Reindeer Racer. |
| [Elf Ski](docs/remote.md#elf-ski) | Down nine times, Left, OK | Press Down to ski, steer with Left and Right, collect presents and avoid the trees. |
| [Season of Giving](docs/remote.md#season-of-giving) | Down nine times, OK | Choose an ornament. Toggle drawing with OK, move with the arrows and press Back for tools and local PNG export. |
| [Reindeer Racer](docs/remote.md#reindeer-racer) | Down nine times, Right, OK | Start with OK and press Up once for continuous acceleration. Steer with Left and Right. Down brakes. |
| [Christmas Disco](docs/remote.md#weihnachts-disco-christmas-disco) | Down ten times or choose it from the menu | Move between Code Boogie, Elf Jamband and Wrap Battle. |
| [Code Boogie](docs/remote.md#code-boogie) | Down ten times, Left, OK | Watch the teacher and arrange dance blocks or make a freestyle routine. |
| [Elf Jamband](docs/remote.md#elf-jamband) | Down ten times, OK | Pick up an instrument with OK and place it on one of six spots. |
| [Wrap Battle](docs/remote.md#wrap-battle) | Down ten times, Right, OK | Tap or hold the matching arrow. Press OK once for a pair. |
| [Reindeer Gym](docs/remote.md#rentier-turnhalle-reindeer-gym) | Down eleven times or choose it from the menu | Left and Right select one of the three games. |
| [Map Quiz](docs/remote.md#map-quiz) | Down eleven times, Left, OK | Pick up a country with OK, move it with the arrows and press OK to place it. |
| [Elf Glider](docs/remote.md#elf-glider) | Down eleven times, OK | Steer with the arrows. Tap OK to drop a gift or hold it for repeated drops. |
| [Reindeer Runner](docs/remote.md#reindeer-runner) | Down eleven times, Right, OK | Press Up or OK once or twice to jump. Hold Down to slide. |
| [Village finale](docs/remote.md#dorfabschluss-village-finale) | Down twelve times or choose it from the menu | Left and Right switch games. Down selects the separate button to return to the start. |
| [Snow Dodgeball](docs/remote.md#snow-dodgeball) | Down twelve times, OK | Select a team with Up or Down and an elf with Left or Right. OK throws at an opponent or dodges with a teammate. |
| [Present Drop](docs/remote.md#present-drop) | Down twelve times, Right, OK | Hold Left or Right to move. Tap OK or Down to drop one gift. Each hit adds a second. |

In *Code Lab*, use OK to pick up and place puzzle pieces. In the first maze, add a block with OK, then press Right twice and OK to run the program. The [Code Lab controls](docs/remote.md#code-labor-code-lab) explain how to edit a loop or correct a jump. Leaving the game ends the session.

In *Gumball Tilt*, hold Left or Right to tilt the board. Release to level it. OK or Back opens the pause menu. The [Gumball controls](docs/remote.md#lolli-flipper-gumball) cover time bonuses, scoring and restarts.

In *Translations*, press Up, OK to open the target language list. Select *Elvish* and press OK, Down, OK to hear an original recording. Both language selectors are local to the activity. The 46 interface variants stay independent of this smaller phrase table.

In *Build & Bolt*, one remote is enough for solo play. Move with the D-pad and press OK beside a table or your box. For two players, select the two elves and confirm on the first device. Press OK or A on the second device. Android must recognize two separate input devices. Both players share the same screen and can pause with Back.

Village sound is muted on first launch. Press Up, Right and OK from *Play* to toggle it. In *Translations*, explicitly choosing Listen plays one phrase even with background music off. The [remote guide](docs/remote.md) covers every activity with German labels for reference.

## Follow the Christmas journey

From **1 December** until takeoff, press **Up twice** from *Spielen* for a [North Pole preview](docs/remote.md#north-pole-preview) above the village. The village remains the home screen. This early access is a TV feature that follows the local calendar. The red clock still opens the full map throughout the countdown. As takeoff approaches, the red ribbon drops the days, hours and minutes in turn. Only the numbers that change roll upward. For the last ten seconds the ribbon moves to the center of the screen. At 10:00 UTC on 24 December the tracker automatically follows the sleigh toward London on Kiritimati. A game in progress stays open at takeoff.

During the trip, use **Back** to return to the village. From *Spielen*, press **Up twice** to see Santa above the village. The embedded map shows the next or current stop, countdown and gift total. If you have [chosen a city](docs/remote.md#my-location-and-arrival-time), you can see your arrival estimate in place of the distance travelled. At illustrated stops, a postcard flies from Santa to the preview and slips into the mailbox at takeoff. The middle button opens **Fullscreen**. Press **Right** for **Picture postcards** or **Left** for **Explore map**. Confirm with **OK**. **Down** from the buttons returns to the village header. The menu and red clock still open the full tracker directly.

To [explore above the village](docs/remote.md#explore-above-the-village), move the crosshair with the arrows. Press **OK** to read a letter or pick a nearby city. Hold **OK** for five zoom levels and **Fullscreen**. In this view, **Back** from Fullscreen brings the same point and zoom back to the village. Press **Back** again to follow Santa.

Once Santa has reached the first city, press **Up** from any map button to select the most recent stop. Use **Left / Right** to revisit earlier stops or move forward along the route. **OK** opens the selected city's postcard or greeting. **Back** closes the letter. **Down** or **Back** from a pin returns to the sleigh. The camera also returns after 20 seconds without input. Take as long as you like to read a letter.

After 25 hours Santa lands at the North Pole on 25 December at 11:00 UTC. The camera pulls back to show the whole world and the final totals. Press **OK** to stay or let the app return to the village. Until 1 January at 00:00 UTC, the red clock in the village or its menu reopens the [journey recap](docs/remote.md#journey-recap). You can browse all 600 stops, 190 picture postcards and 410 greetings offline, even if you missed the flight.

Our [own itinerary](tools/route/stops.tsv) covers **600 destinations in 217 countries and territories** in 23 stages, from London on Kiritimati to Pago Pago. The North Pole is the start and finish. The dashboard shows the stop number, local time and progress toward eight billion gifts. Berlin is stop 218 at 19:30 UTC on 24 December.

The schedule repeats each year. The TV calculates the sleigh's position from its clock, the bundled schedule and the offline Natural Earth map. The route uses [GeoNames](LICENSES.md#artwork-sound-and-activities) place data. It requires no annual route service or live position feed. No sign-in, Maps key, Firebase download or device location is required.

The map combines the offline coastline and borders with [original Google Santa Tracker Web artwork](tracker/src/main/assets/legal/tracker-map.json). Follow the sleigh in eight directions, look for the chimney at a stop and find the North Pole by its ice floe. The green trail fades over the last 20 flights. A translucent pin marks the next destination. Solid gift pins mark places already visited. Zoom in to separate nearby stops. The panel illustrations are from the village. No online map tiles, place photos or tracking services are used.

To follow the sleigh and read updates side by side, choose **OK → [Santa Stats](docs/remote.md#santa-stats) → Journey timeline**. Up to three cards appear below the destination, countdown and gift counter. The newest card appears first. Open **OK → [Travel journal](docs/remote.md#travel-journal)** to browse older entries or read a postcard.

For a clearer view of the flight, choose **OK → [Santa Stats](docs/remote.md#santa-stats) → Compact**. The strip below the sleigh keeps the stop in view while the countdown and gift counter alternate. If you choose a home city, it shows an approximate arrival until the last ten minutes. **Detailed** is the default and keeps your exact forecast. The TV remembers your choice. The tracker requests five minutes of screen time when the flight opens and after each interaction.

During the journey, open **OK → [Automatic camera](docs/remote.md#automatic-camera)**. **Classic** frames the route and moves closer on approach. **Dynamic** adds a close-up at every city. The map also turns and tilts in flight when the leg lasts at least a minute. Choose **Off** to keep your zoom level. Colorful presents fly from the sleigh and chimney. Each lands at a spot on the map and stays there as the camera moves, then fades away. Choose **OK → [Fly around the sleigh](docs/remote.md#fly-around-the-sleigh)** for Santa's greeting and a four-second view of the journey from every direction.

Move **Left / Right** to inspect past stops. **Up / Down** changes the zoom. Press **OK** on a visited city to read its postcard or note. **Back** closes the card. Press it again to follow the sleigh, or wait 20 seconds on the map. In a debug build, choose **Options → Technical tests → Simulate journey** to [preview the flight](docs/remote.md#debug-journey-preview) at any time.

When a picture postcard appears beside the sleigh in Fullscreen, **hold OK** to open that card. A short press still opens the menu. Choose its first option to [open the mailbox](docs/remote.md#postcards) at any time during the flight. Collect up to **190 original Google illustrations** as the sleigh visits the corresponding cities. **Left / Right** browses the collection, **OK** flips a card and **Back** returns to the map. The other 410 cities have personal notes with stickers, accessible from their pins. The trip continues while you read. All pictures, greetings and controls work offline in every supported language.

At the North Pole or during the flight, open **OK → My location**. You can accept the TV's time zone suggestion, browse cities by country or territory, or [choose a point on the map](docs/remote.md#choose-on-map). If your town is missing, move the crosshair to your area and check the nearest route city's arrival time. Press **OK** and choose **Use this city** to confirm.

A house marks your choice on the map. The panel shows Santa's distance, scheduled arrival in TV time and a countdown. During the trip the panel changes color when Santa is within 30 minutes of arrival. Once Santa arrives, you can open your city's postcard or greeting directly from the tracker menu. Only the confirmed city ID is saved on this TV. You can change or clear it from the same menu.

Choose **OK → Explore map** during the flight. Use the arrows to move, **OK** to inspect a city and **Menu** to zoom. **Back** takes you to the sleigh. With the automatic camera on, the last five seconds of inactivity show a countdown before the camera returns.

Choose **OK → Travel journal** to browse the journey timeline. Santa sends updates at takeoff, on reaching each continent, at every billion gifts and on the way home. Select a home city for a personal greeting. The timeline also includes all 600 stops and 20 holiday facts as they unlock. Use **Up / Down** for one entry or **Left / Right** for ten. **OK** opens an update, fact or delivered letter. **Back** returns to the same entry, then to the sleigh. Everything works offline.

Choose **OK → [Did you know?](docs/remote.md#holiday-fact-cards)** to discover how people celebrate Christmas in 20 countries. The first card unlocks when Santa lands in Auckland. Each card pairs an illustration with a story from the village kitchen's Holiday Traditions activity. The journey recap includes the complete collection, even if you missed the flight.

## Current limits and seasonal plans

The village runs offline. It has no network permissions. Holiday Traditions uses [Natural Earth](LICENSES.md) outlines and Google's original pins, text and illustrations. Borders and zoom levels can differ from the Web map. Film streaming stays disabled until playback and hosting rights are clear. Some web activities and the full family guide remain unavailable.

All four expressions and the Elvish audio are bundled. Pronunciation in the other languages depends on installed Android offline voices. If the TV lacks a matching voice, the activity keeps the translation on screen and shows a notice. The app makes no web speech requests and downloads no voice data.

Quick Draw compares strokes with local examples for 31 prompts. Its guesses can differ from Google's online recognition. Speech requires an installed offline voice. Santa’s Canvas adapts brush spacing and effects to the D-pad. Snowbox supports 48 objects and simplifies rolling, tipping and collisions. The drawing and scene editors keep the current work in memory. Use Save before leaving to keep a picture or animation in `Pictures/Weihnachtsdorf`. Nothing is uploaded.

Santa Search uses local, tiled illustrations and draws only the six selected hiding places for each round. The TV version adjusts three problematic character groups to keep the figures visible and selectable. Penguin Dash uses Google's wave animations over a native water background. The Web background video is excluded. Flight and skating are tuned for both taps and held directions.

Elf Ski uses OpenGL ES 2.0 and remote instructions in place of the tutorial video. Season of Giving shows organization names and background information offline. It saves a 1920 × 1080 wallpaper on request. The Web links and print workflow are omitted. Reindeer Racer keeps the throttle engaged so a single D-pad can steer at speed.

The Disco works offline. Code Boogie and Elf Jamband omit online sharing. Wrap Battle places the four lanes in the middle of the TV screen. A single OK press replaces each two-direction chord. Timing can vary with the TV, audio output and remote.

Map Quiz draws the existing Natural Earth map offline. Borders can differ slightly from Google Maps. Both the pieces and their targets use the same Web level outlines. No map tiles, API keys or online services are required.

After the journey the village shows a holiday greeting until the next UTC year. German uses the itinerary's German city names. Other languages share the international names. Android supplies localized country names. Forecasts refer to scheduled stops, so choose a nearby city if your town is missing. All postcards are bundled. The app has no live photo or video feed.

We are modernizing the [original Google Android tracker](https://github.com/google/santa-tracker-android/tree/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker) so contributors can review the dates, test the seasonal transitions and update the route and artwork independently. See the [seasonal architecture](docs/architecture.md#native-offline-journey), [source checks](docs/assets.md#android-tracker-sources) and [tracker comparison](docs/tracker-comparison.md) for the differences from Google’s apps and the emulator measurements.

## Build and test

Use JDK 17 and set `ANDROID_HOME` to your Android SDK directory. The project includes the Gradle 8.7 wrapper and all runtime assets. It uses Android Gradle Plugin 8.5.2 and Kotlin 1.9.24.

With the Android SDK command-line tools installed, clone `develop` and install the required SDK packages.

```sh
git clone --single-branch --branch develop https://github.com/morimos/santa-tracker-android-tv.git
cd santa-tracker-android-tv
sdkmanager "platforms;android-34" "build-tools;34.0.0" "platform-tools"
```

Run the tests and build from the repository root. The first build downloads dependencies. On Windows use `gradlew.bat`.

```sh
./gradlew :tracker:testDebugUnitTest :santa-tracker:testDebugUnitTest :santa-tracker:assembleDebug
./gradlew :tracker:testReleaseUnitTest :tracker:lintRelease :santa-tracker:testReleaseUnitTest :santa-tracker:lintRelease
```

Use an Android TV device or emulator running Android 11 (API 30) or later. Railroad Ride requires OpenGL ES 3.0. With one authorized ADB target, install and launch your local debug build.

```sh
adb install -r santa-tracker/build/outputs/apk/debug/santa-tracker-debug.apk
adb shell am start -n io.github.morimos.santatrackertv.debug/com.google.android.apps.santatracker.village.VillageActivity
```

The application ID is `io.github.morimos.santatrackertv`. Debug builds add `.debug` and use separate app storage. No API keys, private signing setup or web checkout are required.

## Development

Android views, Canvas, OpenGL ES and Lottie render the village without a WebView. See the [architecture](docs/architecture.md) for focus, lifecycle and seasonal tests. The [asset guide](docs/assets.md) explains how to verify sources with `python3 tools/verify-sources.py`.

Before changing a port, run `python3 tools/web_reference.py check` to compare the [approved Web revision](tools/web-revision.txt) with Google's current `main`. Follow the [review workflow](AGENTS.md) before adopting changes. This optional development tool leaves the bundled content unchanged.

For a translation change, edit the [TV dictionaries](translations), regenerate the packs with `python3 tools/import_languages.py` and follow the [translation checks](docs/translations.md). The language packs are checked in, so an ordinary Android build needs no translation tools.

Base contributions on `develop`. Describe the D-pad path and test results for each change. Check focus, Back, sound and resume behavior on an offline TV emulator.

## Licenses and credits

The project builds on [Google Santa Tracker Android](https://github.com/google/santa-tracker-android) and adapts assets from the web project. Software uses [Apache 2.0](LICENSE), Google images and audio use [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), and the fonts use the SIL Open Font License 1.1. See [NOTICE](NOTICE) and [component licenses](LICENSES.md) for attribution, changes and additional terms.

Android is a trademark of Google LLC. Google, Google Sans and Android TV are also trademarks of Google LLC.
