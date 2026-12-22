# Architecture and remote navigation

[Project overview](../README.md) · [Kotlin sources](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village) · [Remote controls](remote.md) · [Artwork and sound](assets.md)

## Runtime boundary

The [application](../santa-tracker/build.gradle) depends on the [offline tracker library](../tracker/build.gradle). The source namespace, `com.google.android.apps.santatracker`, follows the original Android project. It determines the package for generated resources and the fully qualified activity names. Android uses the application ID to identify an installation and its data. The installable ID is `io.github.morimos.santatrackertv`, with a `.debug` suffix for local debug builds. The [manifest](../santa-tracker/src/main/AndroidManifest.xml) targets Leanback devices, makes touch optional and exposes `VillageActivity` as the launcher. Android owns Home. Other activities are internal.

The [debug source set](../santa-tracker/src/debug) adds the test launcher label and banner, the graphics activity and the technical menu. Its journey clock supports previews. The [release source set](../santa-tracker/src/release) reads the system clock and provides no test tools. Both builds use the same offline assets and gameplay.

All game logic, rendering and input handling run in the Android process. Artwork and audio ship in both modules. Optional Node scripts run on a developer machine during asset preparation. A standard build uses a JDK, the Gradle wrapper and the Android SDK.

```mermaid
flowchart TD
    Remote["D-pad / OK / Back"] --> Entry["VillageActivity"]
    Entry --> State["VillageModel · focus, page, column"]
    Entry --> Tiles["VillageMenu · cards and header"]
    Entry --> Guide["FamilyGuideView · four topics, ten activity shortcuts and TV help"]
    Tiles --> Shortcuts["VillageMenuAction · language, family guide and credits"]
    Tiles --> Grid["VillageMenuGrid · row, column and span"]
    Tiles --> Options["VillageOptions · language, family guide and credits"]
    Entry --> Collection["My pictures and My records"]
    Grid --> Collection
    Collection --> Pictures["PictureGalleryActivity · saved pictures and GIFs"]
    Collection --> Records["RecordGallery · 29 boards and replay"]
    Records --> Entry
    State --> View["DorfView · controls, scroll, Canvas"]
    View --> Loops["VillageEntranceLoops · cinema and station playback while visible"]
    Art["DorfArt · bundled layers"] --> View
    Clock["VillageCountdown · UTC schedule"] --> View
    Entry --> Audio["DorfAudio"]
    Entry --> Gate["JourneyEntry"]
    Clock --> Gate
    Gate --> Tracker["TrackerActivity · TV controls"]
    Tracker --> Native["tracker · route, camera, markers, audio"]
    Native --> Atlas["Natural Earth · bundled land.bin"]
    Entry --> Posters["Local poster dialog"]
    Entry --> Station["Station cards"]
    Entry --> Tools["Diagnostics"]
    Entry --> Picks["Daily pick and rotating Play button"]
    Entry --> Room["Gingerbread Playroom"]
    Room --> Boat["BoatloadActivity"]
    Room --> Pairs["MatchingActivity"]
    Room --> Studio["PostcardStudioActivity"]
    Room --> Delivery["LatLongActivity"]
    Entry --> Workshop["Toy Workshop cards"]
    Workshop --> Bounce["BounceActivity"]
    Workshop --> Express["ExpressActivity"]
    Workshop --> Snow["SnowActivity"]
    Entry --> Kitchen["Christmas kitchen cards"]
    Kitchen --> Traditions["TraditionsActivity"]
    Traditions --> Atlas["TraditionsAtlas · offline map"]
    Kitchen --> Translations["TranslationsActivity"]
    Translations --> Voice["Bundled clips or installed offline voices"]
    Kitchen --> Bolt["BuildBoltActivity"]
    Bolt --> Round["BoltGame · local input and simulation"]
    Entry --> Nursery["Reindeer Daycare cards"]
    Nursery --> QuickDraw["SketchActivity · offline shape matching"]
    Nursery --> Canvas["CanvasActivity · drawing and JPEG export"]
    Nursery --> Snowbox["SnowboxActivity · OpenGL ES and GIF export"]
    Entry --> Greenhouse["Greenhouse cards"]
    Greenhouse --> Jetpack["JetpackActivity · timed flight"]
    Greenhouse --> Search["SearchActivity · tiled hidden pictures"]
    Greenhouse --> Penguin["PenguinActivity · ice courses"]
    Entry --> Wrapping["Gift Wrapping cards"]
    Wrapping --> Ski["SkiActivity · downhill skiing"]
    Wrapping --> Giving["GivingActivity · coloring and PNG export"]
    Wrapping --> Racer["RacerActivity · timed sleigh racing"]
    Entry --> Disco["Christmas Disco cards"]
    Disco --> Boogie["BoogieActivity · dance editor"]
    Disco --> Jam["JamActivity · six-piece band"]
    Disco --> Battle["BattleActivity · rhythm game"]
    Entry --> Gym["Reindeer Gym cards"]
    Gym --> MapQuiz["MercatorActivity · offline puzzle"]
    Gym --> Glider["GliderActivity · gift drops"]
    Gym --> Runner["RunnerActivity · obstacle course"]
    Entry --> Finale["Village finale cards"]
    Finale --> Dodge["DodgeActivity · team snowball match"]
    Finale --> Drop["PresentDropActivity · moving chimneys"]
    Entry --> Lab["Science Lab cards"]
    Lab --> Code["CodeLabActivity"]
    Lab --> Gumball["GumballActivity"]
    Lab --> Railroad["RailroadActivity"]
    Station --> Maker["MakerActivity"]
    Station --> Selfie["SelfieActivity"]
    Station --> Book["BookActivity"]
```

## Language and screen state

[Language.kt](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/Language.kt) resolves the saved language, the primary TV locale and finally English. The allowed tags come from the packaged JSON filenames. An unknown saved value is ignored. The resolver handles aliases such as `fil` and `tl`, Latin American Spanish, Portuguese regions and Chinese script subtags. A regional selection uses its own Google messages even when it shares most TV terms with a related variant.

[VillageScreen and TvText](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TvText.kt) attach an activity-local configuration and read one bundled language pack per screen. Dialogs, accessibility descriptions, countdown dates and Canvas views use that selection. The app leaves the system language and clock settings alone. The German launcher label and original legal materials are independent of this setting.

The language control under **Menu → Options** opens a single-choice list. OK writes the chosen tag to the private `appearance` preferences or removes the override for automatic mode. A changed setting recreates the village. It restores the selected card, page and column through saved state. Back cancels without writing. Navigation and game models use identifiers that stay stable across translations.

The [translation guide](translations.md) describes the two text sources and offline generation. [LanguageTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/LanguageTest.kt) covers system and manual selection and localized dates. [Pack tests](../tools/test_languages.py) check keys, story layout and retained German copy.

[GameCheckpoint](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/GameCheckpoint.kt) backs up Code Boogie, Penguin Dash, Elf Ski and Snowball Storm to the retained Android task. A ViewModel takes precedence while the process lives. After process death, each activity reads its own versioned state with a checksum and a 96 KiB cap. Damaged or unknown state falls back to a fresh game. The snapshot contains model data, never graphics handles, audio resources or held buttons. Moving blocks retain both the picked-up group and its original insertion point. Running games and performances return paused. The record overlay keeps its own saved state so restoring a result does not post it again.

## How input reaches a scene

1. [VillageActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageActivity.kt) translates D-pad directions to `Way` values. Holding a direction repeats at a reduced rate. OK, Enter and the primary gamepad button activate the selection once per press. The menu is also reachable through the visible menu button.
2. [VillageModel](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageModel.kt) owns the navigation graph. `move` computes the next `Stop`. `select` updates focus, page and the remembered column. The header has its own row, so entering it does not erase the previous page. `back` supplies the next focus target or returns `null` to exit.
3. [DorfView](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/DorfView.kt) places transparent Android buttons over the illustrated controls. The buttons carry accessibility descriptions. `choose` focuses the destination **before** hiding the previous row. Reversing this order can send Android focus to an unrelated control. `position` keeps visibility, accessibility, input and scrolling aligned.
4. `activate` opens a dialog or starts an internal activity. A dialog leaves the selected card in place. A returning activity reveals the same village instance when possible. The village restores the page, column and `Stop` name from the saved instance state on recreation.

**Example.** From the initial Play button, press Down to select Memory Match. Move Right and then Down to reach the middle cinema poster from Santa Postcards. Back restores Santa Postcards. Another Back returns to Play. This path is covered in [VillageModelTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/VillageModelTest.kt).

The ordered `villageSections` list defines navigation and card geometry for 13 rows. Each `VillageSection` declares two to four cards, one camera position and a small optional height offset for the middle card. Artwork and Android buttons share the same dimensions. Cards measure 304 × 228 in the playroom, 428 × 338 in the last row and 416 × 312 elsewhere. The playroom shares the middle navigation column between two cards. The saved `playroomInner` index distinguishes them on the return trip. At each edge the focus stops. Up, Down and Back use the currently selected column. In a two-card row, horizontal movement uses the actual card index. The model remembers the logical column separately so a round trip through the middle column works even across activity recreation.

When adding a section, register its cards in left-to-right order, place the row between its neighbors and keep the return button below My pictures and My records. Run the grid tests for all paths, focus ring margins and column changes. Check the original artwork at each fixed camera position, including the foreground during transitions.

## Village menu

[VillageMenu](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageMenu.kt) overlays the current scene at the same 1600 × 900 design size. It reuses the village header and clock. The countdown stays in the corner during the last ten seconds so the cards remain usable. The village stops drawing animation frames and blocks input to its underlying controls. Automatic tracker entry waits until the menu closes.

[VillageMenuGrid](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageMenuGrid.kt) places 33 activities, three cinema posters and two cards for My pictures and My records in seven rows. Each row has six 200-unit cells with 20-unit gaps. A cinema poster takes two cells. The model remembers the preferred column across a wide poster or the short bottom row. The focused card, first visible row and selected header control survive activity recreation. Both the grid and the village call `VillageActivity.activate`. Opening a card from the grid leaves the village page and selection intact.

The menu draws the countdown and sound buttons in a separate header. A clock tick redraws that strip only when its visible text or mute state changes. Opening a dialog stops the animation, and closing it refreshes the header. Check animated digits before takeoff and a stationary tracker button during flight separately when profiling.

[VillageMenuCard](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageMenuCard.kt) draws a localized title, poster, storybook cover or Lottie preview. The tile selects its PNG, WebP or Lottie file independently of the caption gradient. Only visible rows, including the partial row, request artwork. Focus animates the selected card. Leaving the screen releases the card drawables.

[VillageOptions](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageOptions.kt) and the menu footer share three `VillageMenuAction` entries for Language, Family Guide and Sources and licenses. Each shortcut spans two grid columns. Down from the last row focuses the link below the selected card. Up restores that card even after lateral movement in the footer. Reading a notice leaves the list and its focus in place.

For future ports, add a launcher, bundled art, translations and a tested return path before enabling a tile. The four playroom cards follow Snow Dodgeball in the menu. My pictures and My records follow Present Delivery. Check [grid navigation](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/VillageMenuGridTest.kt) whenever the catalog changes.

## Local game records

`VillageActivity` displays `RecordGallery` above the village or menu and blocks focus on the controls beneath it. The two entry points share `recordPage` for the village session, including after closing and reopening the menu. Saved state retains the board index across activity recreation. Reopening a board always focuses its game card. Reset actions require a fresh selection.

The village keeps the launching surface beneath each game. `GameReturn` carries a caption hint through recreation, so exits can name the section, village, menu, Family Guide or records. A board can preselect a map or mode, never a locked level or a second controller. Penguin Dash uses one player identity for the two independently ranked results.

Each of the 21 scored activities registers its start and final states through `watchRecords`. Frame sampling runs on the main thread after the game draws, before input and on pause. Railroad Ride exposes an immutable HUD snapshot from its GL thread. The observer only reads the local store on a new challenge and only writes on a qualifying finish. It does not keep a timer or request new frames. For Santa Search, active time starts after the map opens and stops at the last key. Tools and loss of focus hide the picture and stop the clock.

`RecordBoard` uses the game asset ID, mode and metric as a stable key. The 29 boards include four Santa Search maps, three Snow Dodgeball levels, both Snowball Storm sizes, solo and duel Build & Bolt and separate time and score boards for Penguin Dash. The other 16 games each use one board. Scores sort high to low, times low to high. Earlier runs win ties. Each board holds up to five attempts, including repeat players. A duel ranks both players in one update. One nickname applies to both Penguin Dash metrics from the same run.

`RecordStore` keeps results in private app preferences with backup disabled. It derives recent names from remaining entries. Clearing a board removes those entries and clearing all boards also removes the recent players. This store is independent of the gallery and app language. The [player controls](remote.md#my-records) reserve a held OK only at a qualifying result.

When adding a scored game, choose a comparable final metric and a stable board key. Add the activity observer, list the game in `RecordBoard.games`, label any variants in `RecordGallery` and update the navigation and ranking tests. Include pauses, replay, ties, abandoned runs, re-created activities and the return to the same board in the remote checks.

## Saved pictures

Santa’s Canvas and Season of Giving each keep one temporary drawing in the app cache while the editor is in the background. The retained task holds a random token for that file. A worker compresses editable layers and tool settings into at most 2 MB per editor, sharing the gallery storage lock and respecting the 500 MB free space reserve. Missing, oversized, incomplete or mismatched drafts start a fresh drawing. Resuming or finishing clears the slot. Undo history stays in memory. Recovery never creates a gallery entry.

Snowbox stores up to 48 pieces, the current preview and camera in the task state. It restores paused and leaves interrupted GIF capture to the player. A successful export clears the unsaved flag.

The six editors keep their existing formats. Each calls `PictureStore.save` on a worker with an encoder for PNG, JPEG or GIF. The store serializes writes and deletions. It compares the bounded output with equal-size files byte for byte, then applies `PicturePolicy` to the projected count, decimal bytes and remaining space on primary storage. Only successful writes publish a pending MediaStore row. Both ordinary success and a warning indicate a completed save. A byte-for-byte match also marks the exported canvas or individual ornament as saved. Blocked writes leave the editor open with unsaved edits intact. See [gallery limits](guide.md#my-pictures).

`PictureGalleryActivity` reads MediaStore when it resumes. The query requires ownership by this package, the primary volume, the original directory, a known export name and matching MIME type. Trashed rows stay out. The query includes pending rows because the process may have stopped before publication. Listing and writing share a lock. A pending row, null size or nonpositive size appears as unavailable, blocks quota calculations and stays out of playback. Confirmed deletion checks the original pending flag and size, including SQL null, so a newly published item cannot match its former state. There is no separate gallery database or broad media permission. Before deleting, the store checks the confirmed rows again and constrains each delete to the matching URI and metadata.

`PictureNavigation` keeps focus and marks by media ID. The gallery decodes thumbnails only for the visible rows and sizes the full-screen drawable to at most 1920 × 1080. A generation counter discards stale loads. Leaving the viewer stops animated GIF playback.

## Drawing and lifetime

- The activity centers a 16∶9 village viewport. `VW` and `VH` define its 1600 × 900 logical coordinates. A single scale maps artwork and focusable controls to physical pixels. Scene cards use the camera translation, while the top controls remain fixed.
- [DorfArt](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/DorfArt.kt) caches bitmaps and evaluates the imported motion tracks. The village prepares the entrance before the lower sections. Lottie supplies selected animations. Keep disk reads and decoding off the drawing path. Reuse buffers for expensive layers.
- [VillageRooms](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageRooms.kt) preloads neighbouring rooms and holds the last complete view until the scrolling path is ready. Two workers decode later sections. At the top or on entry to the full tracker, the village drops the drawing buffers and releases distant room bitmaps. Obsolete loads cannot restore them. Android can reclaim the pixels once the previous frame no longer references them.
- [VillageLayers](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageLayers.kt) checks a room and its 72-unit divider separately. At rest in the Disco, only the divider from Gift Wrapping is visible. Drawing the hidden room would overwrite the shared scroll bitmap even with an empty screen clip. Keep the audio envelopes independent of these drawing bounds. At rest, the nursery and the other scrolling layers share a single bitmap. Camera motion bypasses that buffer, while each animated card keeps its own pose.
- The village updates animations using elapsed uptime. It stops posting frames and silences sound on loss of foreground or window focus. [DorfAudio](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/DorfAudio.kt) remembers the local mute choice. The app starts muted and never changes the TV's system volume.
- [VillageCountdown](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageCountdown.kt) takes an `Instant` and the TV time zone. Departure is 24 December, 10:00 UTC. The countdown becomes a tracker button at departure and a holiday greeting after 25 hours. A new UTC year selects a new departure. Before departure the red clock opens the North Pole map. The map and the post-flight greeting format departure in the TV's time zone. Clock callbacks start in `onStart` and are removed in `onStop`. Test this with fixed instants instead of changing the clock on a physical TV.

## Scene implementation

### Sound levels

`TvSoundLevels` balances the editing and dance loops in Code Boogie, the three layers in Wrap Battle and the level cue shared by several games. Compare matching tracks at their in-game gains. If the recordings change, measure the decoded audio again and update the reference levels in `TvSoundLevelsTest`. Check pause, resume and mute separately. A short effect can sound loud even when its average level is low.

### Entrance recommendations

`VillageRecommendations` replaces the Web configuration service with our own 31-day December schedule. The local date comes from the journey clock and the TV time zone. `VillageActivity` records the date of the last daily pick played in local preferences. The last five distinct activities and the current suggestion survive activity recreation in the saved state. All entry points report actual launches. Play draws from the 33 activities with the Web's fourth-power bias toward earlier entries. It excludes cinema posters, My pictures, My records, recent selections and the current daily pick. A remote can still launch the daily pick repeatedly. Outside December the card leaves both the layout and the focus path.

The entrance updates 40 flakes and six clouds on the existing village clock. The sky sits behind the buildings. The elf uses short clipped offsets of the existing artwork. Disabling system animations freezes the weather and stars and removes the elf effect. The embedded map clips the covered sky before drawing.

The square, cinema and station mix their own ambience by scroll position. `VillageSquareCues` follows the visible animation clock. Short effects use SoundPool. The bicycle and ambient loops use asynchronously prepared MediaPlayers. Closing a scene, losing focus or muting releases them. The menu keeps music and navigation clicks only.

After eight idle seconds, `VillageCardPreview` can temporarily change the artwork pose of a fully visible, loaded, unfocused card. It never selects a card or plays a sound. The village uses its frame clock and the menu schedules only the start and end of a preview. Both reset on interaction or loss of visibility and respect the system animation switch.

### Game curtain

All 33 game starts share the same route through `VillageActivity`. A 240 ms cover follows the Web layer order and easing. The first game frame starts a 200 ms reveal in `VillageScreen`. The loader is optional and cannot delay a launch. The overlay never takes focus. Back or losing the window cancels an unfinished cover. Repeated starts are ignored until the village resumes. A muted village skips the two sound cues. Disabling system animations bypasses both halves. Dialogs, posters, the tracker and returns keep their normal behavior.

### Gingerbread Playroom

The Web Android module follows the entrance. The TV version keeps its two illustrated layers, both 96-frame loops at 24 fps and its divider above the cinema. The laugh cue crosses frame 40 of the first loop. Four native activities replace the six Android launch links. Both village and menu draw the Boatload animation, the two still previews for Matching and Postcard, and a rasterized version of the LatLong loading illustration. See the [remote guide](remote.md#gingerbread-playroom).

* `BoatloadGame` models the current, moving boats, icebergs and thrown gifts. It uses both key edges and the event duration to handle short taps and held shots on TV remotes.
* `MatchingGame` deals the ten door layouts from the local `matching/levels.tsv` file. Door motion and the mismatch delay run on the game clock. The D-pad skips unavailable doors.
* `PostcardStudio` selects independent background and character strips. Preview defaults to editing. An explicit save publishes a PNG through MediaStore after the write succeeds. The editor has no dependency on the tracker mailbox, the flight date or a network.
* `LatLongGame` advances the conveyor belt and checks the selected grid cell against visible parcels. Each of the five colors has a distinct symbol. Delivery and expiry are separate so a parcel cannot score twice.

### Cinema

The village and menu draw only the three static posters. Selecting one starts the private `PictureShowActivity`. A worker reads the same scoped `PictureStore.list` as My pictures on each resume. Only this installation’s saved pictures are eligible. With no pictures, `CinemaLobby` links to the six editors through the same `pictureStudios` map as the village. The editor returns to the show after saving or cancelling.

`CinemaReel` owns the current media ID, sequence, pause state and timing. `CinemaProjection` decodes a bounded window on the worker, up to three drawables for the premiere and fireplace or five for the moving gallery. It discards stale results, skips unreadable items for this showing and releases drawables on pause. A failed decode removes that ID from the running sequence. The remaining pictures keep their order and the viewer can stay paused. A fresh visit retries the file. The three Canvas scenes draw through `CinemaFrame`. The slideshow clock, GIFs and audio pause on lost focus. With system animations disabled the slides still advance, without camera effects or the animated countdown.

`CinemaSound` uses bundled music and a local fire loop. It releases audio focus on pause and never changes the village preference. The cinema has no write or delete path, external film client or network permission. Verify the merged manifest when dependencies change.

### Forschungslabor

The lab follows the station in the same scrolling view. Its 1600 × 1440 surface starts after the station divider. All three cards share a fixed camera position that leaves the characters and top controls visible. The workshop follows the lab divider. [ScienceLabTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/ScienceLabTest.kt) covers column changes and sound timing.

`DorfView` draws the rasterized background, looping Lottie layer, scroll-controlled Lottie layer and three animated cards in the order specified by the Web module. The scroll calculation includes the 72-unit divider. At rest the lab, station and workshop reuse one full-size texture. While moving, the scroll layers draw directly. Card animations ease toward a pose on focus and reverse on blur.

The 35-frame loop advances at 15 fps while the lab is visible. Crossing frame 28 triggers one drop, even if a frame was skipped. `DorfAudio` prepares the longer ambience asynchronously, adjusts its volume with scroll progress and pauses it when leaving the lab or losing audio focus. The village mute setting covers both sounds.

The left card starts Code Lab. The middle card opens Gumball. The right card uses the same `RailroadActivity` as the menu. Closing any of these restores the selected card.

### Spielzeugwerkstatt

The workshop follows the original desktop module. Two static backgrounds sit behind the scroll animation. Cards appear between that animation and the cropped foreground. Entering the lab starts the bitmap decoder and requests the four Lottie compositions for the workshop. The foreground starts at logical y = 840. The top 1,008 physical rows contain no artwork at 1080p and are omitted during import.

The workshop uses the same three columns as the lab and kitchen. Down moves to the kitchen in the selected column. The activity restores the selected card after recreation. The three cards launch Present Bounce, Elf Express and Snowball Storm from left to right.

The scroll position determines the frame of the 178-frame scene. The snowman and jump cues fire on crossings of frames 38 and 74 in either direction, with a one-second cooldown per cue. The workshop uses its own looping ambience, so it can fade in as the lab fades out. [WorkshopTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/WorkshopTest.kt) exercises the camera, directional paths, cue crossings and bundled previews.

### Weihnachtsküche (Christmas kitchen)

Entering the workshop starts loading the kitchen. Its desktop composition draws layer 0, the 168-frame loop, layer 2, the three cards and the static foreground in that order. The kitchen clock runs at 24 fps while the room is visible. Crossing frame 20 triggers the fire cue. The Web module uses `4.png` for the foreground, so the unused animation `4.json` and its pancake cue stay outside the APK.

The kitchen uses the shared focus grid. Long titles can wrap to two lines. From left to right, the cards open Holiday Traditions, Translations and Build & Bolt. Each activity returns to the same card. Down crosses the divider into Reindeer Daycare in the same column. [KitchenTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/KitchenTest.kt) covers this path, layer clearance, animation timing and sound transitions.

### Reindeer Daycare and the three creative activities

The kitchen triggers preloading of the daycare. `DorfView` extends the yellow wall behind the TV row to keep the teacher visible. It draws the background, the 121-frame loop, the cards and the 73-frame scroll layer in Web order. The 24 fps clock advances only while the scene is visible. Frame crossings at 45, 65 and 80 trigger claps. The room ambience fades as the camera scrolls. [NurseryTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/NurseryTest.kt) covers timing, menu restoration and moving down into the Greenhouse.

**Quick Draw.** [SketchGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SketchGame.kt) picks four different prompts, updates the cursor while keys are held and pauses the round timer during menu use. [SketchMatcher](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SketchMatcher.kt) normalizes strokes onto a grid and compares distances in both directions against hand-authored examples. It ranks the three closest shapes. Google's illustrations are kept for the result view. No drawing leaves the device. `SketchSound` uses installed offline voices only. Without a matching voice, guesses remain visible.

**Santa’s Canvas.** [CanvasGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/CanvasGame.kt) handles categories, tools, actions and pickers. [CanvasBoard](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/CanvasBoard.kt) uses the catalog offsets to decode individual pictures on demand. Undo records only touched tiles, with a limit of 32 steps and 264 tiles. The activity retains the board across configuration changes. Saving snapshots the composition at 1600 × 900 and encodes a JPEG off the UI thread.

**Snowbox.** [SnowboxGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SnowboxGame.kt) handles previews, camera-relative movement, gravity and stacking with rotated footprints. The TV version limits the scene to 48 pieces and simplifies rolling and tipping. [SnowboxRenderer](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SnowboxRenderer.kt) renders a snapshot with OpenGL ES 2.0. The GIF encoder combines 16 views at 480 × 270 with a 200 ms delay. No browser, JavaScript physics library or external encoding service is involved.

Both editors write to the TV's `Pictures/Weihnachtsdorf` collection only on explicit request. They use pending MediaStore entries while writing and remove incomplete output on error. Saved pictures do not contain editable project state.

### Greenhouse and its three games

The seventh room shares its four artwork layers with the existing scene preview. The room has its own camera position, a 120-frame loop and a 73-frame scroll track. Crossing frame 25 triggers the swing sound with a one-second cooldown. The ambience follows the camera. [GreenhouseTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/GreenhouseTest.kt) covers the menu and moving between rooms in the same column.

**Elf Jetpack.** [JetpackGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/JetpackGame.kt) simulates acceleration, collisions, time bonuses and hazards in a fixed 1200 × 675 play area. A minimum press duration makes short D-pad inputs useful. The flight starts with 60 seconds and runs for up to ten stages of 21 seconds. The game saves its random state, active items and clock across recreation.

**Santa Search.** [SearchGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SearchGame.kt) selects one hiding place per character and keeps cursor and camera coordinates in the 5120 × 2880 map space. [SearchArt](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SearchArt.kt) shows an overview while a single worker decodes visible tiles. A bounded cache and overlapping tile edges keep zooming practical on a TV. The same tools are available through Back on remotes without a menu key or long presses.

**Penguin Dash.** [PenguinGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/PenguinGame.kt) advances at 60 ticks per second. Course data describes land, ice, obstacles, gifts and moving platforms. The renderer draws the water and animates the original wave strips. [PenguinReplayTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/PenguinReplayTest.kt) completes all ten courses using only single-direction inputs and coasting with three gift distributions.

### Gift Wrapping and its three activities

The eighth room starts loading as the camera reaches the Greenhouse. Two raster layers surround a 124-frame loop and a 72-frame animation driven by camera position. Crossing the press cue in either direction plays a short sound with a cooldown. [WrappingTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/WrappingTest.kt) checks navigation between rooms, the footer and the menu.

**Elf Ski.** [SkiGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SkiGame.kt) advances the skier at 60 ticks per second and generates trees and gifts near the camera from a seeded noise field. [SkiRenderer](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SkiRenderer.kt) renders the imported geometry and textures with OpenGL ES 2.0. The score and remote menus live in a separate Android view.

**Season of Giving.** [GivingBoard](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/GivingBoard.kt) composes the strokes and outlines for each ornament. The gallery and editor share a [GivingSession](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/GivingActivity.kt) view model for the duration of a visit. Only the explicit save action writes a PNG to the TV's local image collection. The information panel reads the bundled translations.

**Reindeer Racer.** [RacerGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/RacerGame.kt) updates the reindeer, reins and sleigh at 60 ticks per second. [RacerTrack](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/RacerTrack.kt) generates the course. The Canvas view draws the cabinet in the center and puts the clock, score and controls on the sides. A tap on Up keeps the throttle engaged so a remote can steer without holding two buttons.

### Village finale

Entering the Gym starts loading the desktop footer image and two card animations. The original 1440 × 1000 artwork spans 1600 × 1111 logical units. There is no divider or room loop. The cards sit on the same row for horizontal D-pad travel and leave Santa visible between them.

**Snow Dodgeball.** `DodgeGame` tracks both three-elf teams, ball pickups, movement, dodges, five-hit rounds and results. Targeting follows a stable elf ID. A horizontal press sorts the selected team by current screen position. The throw aims at the selected opponent's position at release. The other team uses the game's local AI. TV demonstrations replace the Web mouse prompts.

**Present Drop.** `PresentDropGame` handles rail movement, one drop per press, scoring and ten 21-second levels. It checks gifts crossing the chimney lip. One successful delivery adds one second, matching the runtime in the Web game. Key release stops movement. Pausing clears held input. The stage draws four environments from the bundled sheets.

### My pictures and My records

The village captures the time when the viewer selects an activity, including **My pictures** and all three cinema shows. It records that time only when the activity launches. If takeoff falls inside the transition or the visit, the village offers the tracker once on return. Cancelling the curtain drops the pending launch. A menu or leaderboard alone does not count as leaving the village.

If a clock correction brings back the visible preflight countdown, the village can trigger the same departure again. The tracker launch blocks village input immediately so a timer tick behind the North Pole cannot reset that departure.

The two cards below the finale share one camera position with the return button. Down moves to the button. Up restores the selected card without scrolling. `DorfView` and `VillageMenuCard` use bundled illustrations for both cards. Drawing them requires no gallery or leaderboard query and reveals no pictures, scores or names.

`Stop.PICTURES` opens `PictureGalleryActivity` and `Stop.RECORDS` opens `RecordGallery`. Back restores the card in the village or the menu that opened it. The editor’s existing gallery shortcut keeps the draft on the back stack.

### Reindeer Gym and its three activities

The Disco triggers background loading of the Gym. Both room layers loop at 30 fps while visible. The 16-frame exercise and 72-frame pool animations use the same elapsed clock. The sound cue crosses frame 1 of every third exercise loop. The navigation tests follow all three columns into the Gym, back to the Disco and through the finale and the last two cards to the return button.

**Map Quiz.** The importer decodes the Web level data. The game places the outlines over the same Natural Earth data used by Holiday Traditions. Hit testing uses the level geometry so a small difference in the background border cannot block a match. The last level recalculates the outline on the globe as the player moves it. D-pad selection orders pieces along the chosen axis to keep overlapping outlines reachable.

**Elf Glider.** The simulation reads the chimney locations and scores from the building table. Steering and dropping are independent. Gift release follows the animation by 200 ms. The half-second cooldown is measured in game time so holding OK works without relying on Android key repeats.

**Reindeer Runner.** The track and player simulation handle the four speed stages, collisions, platforms and time bonuses. Distinct key presses trigger jumps. Releasing Down ends a slide. A time bonus moves the finish line as well as extending the clock.

### Christmas Disco and its three activities

Gift Wrapping starts the background load for the ninth section. The 30-frame dance loop advances once per second while the 90-frame confetti animation follows the camera. The two sounds use a looping ambience track and a kick at 101 beats per minute. [DiscoTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/DiscoTest.kt) checks the camera, timing, menu, footer and return focus.

**Code Boogie.** [BoogieGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BoogieGame.kt) reuses the Code Lab block, row and editing types. The dance evaluator expands repeat groups, compares the steps with the lesson and times each move to a four-beat bar. Freestyle uses the same editor without an expected sequence.

**Elf Jamband.** [JamGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/JamGame.kt) schedules changes on bar boundaries. [JamMixer](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/JamMixer.kt) mixes the active parts against a single sample clock. Using the source loop lengths avoids cumulative drift from padding in the recordings.

**Wrap Battle.** [BattleGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BattleGame.kt) tracks note and animation positions on the same musical timeline. Scoring uses fixed steps for sustained notes and the power meter. Single directions, holds and OK chords share the original charts, so the TV controls preserve the timing and order of each song.

### Holiday Traditions

[TraditionsActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TraditionsActivity.kt) restores the country ID, view and first visible line. It inherits the village mute setting, reuses the scene music and tap recording and releases audio focus when the screen loses focus.

[TraditionsModel](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TraditionsModel.kt) has two navigation modes. On the map, each arrow chooses a nearby pin in the requested direction, penalizing sideways travel. In a story, Left and Right use the HTML reading order. The JavaScript marker table has a different order, so the importer records the sprite index separately. [TraditionsTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/TraditionsTest.kt) checks reachability from every pin, both wrap directions, the atlas and marker clearance.

[TraditionsAtlas](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TraditionsAtlas.kt) reads public-domain Natural Earth polygons projected into Web Mercator at import time. A worker draws the visible outlines, wraps the map at the date line and discards outdated requests when the viewer pages quickly. The overview stays cached. The detail camera fits Google's viewports to the space between the story and illustration. Country outlines, framing and highlights can differ from the Web map. No map SDK, API key, location permission or network connection is required.

[TraditionsView](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TraditionsView.kt) draws the original pin strips, country art and a localized reading panel. Android's `StaticLayout` measures each line, including fallback fonts. Scrolling uses whole lines. Returning to the map preserves the selected country.

### Translations

[TranslationsActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TranslationsActivity.kt) passes remote events to [TranslationsModel](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TranslationsModel.kt). Play, the two language selectors and shuffle form two rows. A list cursor stages changes until OK. The activity restores both languages, the expression, focus and any open list after recreation. Leaving the activity stops audio. These choices never change the app locale.

[TranslationsView](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TranslationsView.kt) measures the phrases with Android text layout and animates both panels together over 650 ms. [TranslationsArt](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TranslationsArt.kt) draws the imported layers at the Web desktop anchor. Independent eye paths follow the original blink schedules. The speaker lights and waves follow actual playback.

[TranslationsSound](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TranslationsSound.kt) plays one of four Elvish clips or requests an installed Android voice. The manifest declares visibility of TTS services. Before speaking, it checks the requested language, Chinese script or region, the network requirement and the missing-data flag. Unsupported languages stay readable. The Web TTS endpoint is absent from the app. Each request has an ID so a delayed callback cannot restart an older reading.

A cold speech service has up to 30 seconds to start a reading. Some engines register bundled voices just after initialization. If no eligible voice is visible, the app checks again after delays of 0.5, 1 and 2 seconds within that deadline. Changing the selection cancels these checks. Each request submits the phrase at most once.

The start callback replaces the startup deadline with a separate 20-second playback limit. If either limit expires, the app returns to Play and releases the stalled engine so the next request can retry. A timeout alone does not trigger the missing-voice notice.

[TranslationsTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/TranslationsTest.kt) covers the phrase table, selection in both lists, cancellation, restoration, wrapping, shuffle, voice eligibility and both time limits. For a device check, use a TV without a network connection. Try Elvish, the first reading after opening the scene, a change between installed voices and a language without local data. Check Home during playback and Back from the list and the main scene.

### Build & Bolt

[BuildBoltActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BuildBoltActivity.kt) passes key transitions and joystick directions to [BoltGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BoltGame.kt). The device that confirms two-player mode controls the blue elf. The pink elf needs a different Android device ID. This also works with a virtual remote whose ID is negative. Losing a controller opens the join prompt. Losing window focus clears held directions and pauses the clock. Saved state includes the remaining countdown, positions, inventory, closed boxes, obstacle tracks and scores. The activity rechecks controller IDs on recreation.

[BoltLevel](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BoltLevel.kt) parses a 28 × 16 grid for each of the ten boards. The model advances in 60 Hz steps. Short directional taps last at least seven ticks. A round ends at the time limit or when one player fills every box of their color. Points carry across levels. [BoltGameTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/BoltGameTest.kt) checks deliveries, movement, collisions, controller loss and restoration.

[BoltView](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BoltView.kt) draws the recipe, controls and scores over [BoltArt](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BoltArt.kt). One cached bitmap holds static terrain. The game clock drives moving platforms and the two elves and penguins use the original Lottie frames. [BoltSound](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BoltSound.kt) uses MediaPlayer for the three music loops and SoundPool for the short effects. During a controller test, check separate inventories and deliveries, disconnect a pad, rejoin and verify that the clock waits for Resume.

### Schneeballsturm (Snowball Storm)

[SnowActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SnowActivity.kt) passes key-down and key-up separately. A short press begins a step immediately. Holding the key keeps a direction active until release. Two-hex lookahead produces a throw heading that the red marker shows even at rest. Each new confirmation press launches one shot after landing. Losing focus releases the D-pad and pauses the simulation. A ViewModel retains the match across activity recreation. Exiting the activity or losing the process ends the match.

[SnowGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SnowGame.kt) implements the two offline modes from [modes.txt](../santa-tracker/src/main/assets/snowball/modes.txt). Choreographer advances a fixed 60 Hz simulation in bounded steps. Drops, shields, bot arrivals and erosion share that clock. [SnowIsland](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SnowIsland.kt) uses staggered hex columns, the seeded terrain generator, connected spawn cells and a separate erosion stream. Bots use a compact spatial tree for target visibility and breadth-first paths. Navigation and collision tests are native approximations, so seeded matches need not reproduce a browser replay. The score freezes at the last tick the player survived.

[SnowRenderer](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SnowRenderer.kt) renders a depth-tested OpenGL ES 2 scene. It shares a vertex buffer of sampled elf poses across all players and batches the terrain, trees, parachutes, gifts and particles. The GL thread reads the match under the same lock used for simulation and input. The [Canvas overlay](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SnowHud.kt) uses the active language pack and fits text to TV controls. [SnowSound](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SnowSound.kt) releases audio focus during pause. [SnowTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/SnowTest.kt) exercises both modes and the mesh layout without Android or a Web checkout.

### Wichtel-Express (Elf Express)

[ExpressActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/ExpressActivity.kt) translates D-pad, confirmation, Back and media keys into model actions. One horizontal press selects a side. Vertical presses set the target floor, and the elf walks to the ladder first. [ExpressGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/ExpressGame.kt) advances the tutorial, movement, two-slot bag, wrapping routes, scoring and departure in steps of at most 1/60 second. Only gifts that reach the sleigh count toward the goal. Losing focus suspends the round and audio. The saved state includes the pending move, bag order, active toys and spawn schedule. Future random draws can differ after process recreation.

[ExpressFlow](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/ExpressWave.kt) uses the [eight imported wave definitions](../santa-tracker/src/main/assets/elfexpress/waves.txt). It draws belts and categories from shuffled bags, schedules pairs, snowballs and gusts, and limits the number of active toys. The spawner uses the Web game's touch timing. The sequence of random draws, animation timing and particle effects can differ from a browser session.

[ExpressView](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/ExpressView.kt) drives the frame clock and places the score and control hints around the original 900 × 700 stage. [ExpressArt](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/ExpressArt.kt) draws local layers using Canvas. [ExpressTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/ExpressTest.kt) plays a seeded shift through all eight sleighs with controller input. See the [remote guide](remote.md#wichtel-express-elf-express) for the tutorial and pause menu.

### Geschenkeautomat

[BounceActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BounceActivity.kt) reads the [ten boards](../santa-tracker/src/main/assets/presentbounce/levels.txt) in the original order. Each row describes the gift type and position, pipe, sack, inventory and groups of four fields for beam artwork, X, Y and rotation. [BounceGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BounceGame.kt) separates remote input, editing and level progression. Key repeats accelerate movement and rotation only. Drafts are separate from the confirmed inventory, so Back can discard an edit. Losing focus pauses the game. Android instance state preserves the layout, edit, time and score. A live throw is reconstructed from up to 600 simulation steps. Exiting to the village ends the session.

[BounceWorld](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BounceWorld.kt) maps 30 artwork pixels to one metre. The 60 Hz simulation applies a force of 150 to the gift, so the circle and square accelerate differently. The solver uses eight velocity and eight position iterations. The JBox2D contact tangent drives the belts. Only the inner floor of the sack awards points. The clock counts up per level. The score uses 1,500 divided by elapsed seconds plus 50 per initially supplied tool, rounded once as in the Web implementation.

[BounceView](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BounceView.kt) places the 1600 × 900 board on a 1920 × 1080 reference canvas. [BounceArt](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BounceArt.kt) draws the individual Web layers. [BounceSound](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BounceSound.kt) handles shared music, local effects and audio focus. Localized button hints teach the remote controls. Exact trajectories can differ from Box2DWeb. Rotated pieces are checked against the board at placement, with extra guards for the pipe and sack. [BounceTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/BounceTest.kt) runs a complete solution for each board through the key handler and physics engine.

### Lolli-Flipper

[GumballActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/GumballActivity.kt) passes key-down and key-up events separately. Holding Left or Right accelerates toward a nine-degree tilt. A short tap lasts at least six simulation ticks so the game can register a press and release between frames. Losing focus pauses the round and clears held inputs. A saved round includes ball positions and velocities, respawn counters, the dispenser queue, board motion, clock, score and transition progress. Android recreation opens a live round paused. Leaving through the menu ends the session.

[GumballGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/GumballGame.kt) runs the clock, dispenser, score and menus. It reads the 17 levels from [levels.txt](../santa-tracker/src/main/assets/gumball/levels.txt). The clock starts at 40 seconds plus the first 20-second level bonus. The dispenser waits one second, travels at 300 logical pixels per second and leaves 700 ms between drops at one outlet. A candy that misses the target reenters the queue when it leaves the sides or spends 3.5 seconds on the floor.

[GumballWorld](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/GumballWorld.kt) uses JBox2D 2.2.1.1 from the original Android module. At 100 logical pixels per metre, the pivot is the world origin. The board and mirrored candy canes share a kinematic body. The floor and funnel stay fixed. The polygon contact margin follows Box2DWeb's 0.005 m value so a candy can roll out of a hook. Collision handlers defer body changes until the world step ends.

[GumballView](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/GumballView.kt) advances the simulation at 60 ticks per second from the Android frame clock. [GumballArt](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/GumballArt.kt) renders a 1600 × 900 canvas. The pivot at (800, 420) preserves the vertical offset of the web scene. The TV score display shows the time, points and level together. [GumballSound](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/GumballSound.kt) inherits the village mute setting, handles audio focus and mixes the local music and effects.

[GumballTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/GumballTest.kt) replays all 17 levels using direction changes and releases. Only the subpixel variation at the outlet is fixed for that test. The app keeps the original random variation. Physics engine and frame timing differences can change individual bounces. Also test a real remote for key hold, release, pause, restart and return to the middle lab card.

### Code-Labor

[CodeLabActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/CodeLabActivity.kt) translates remote events, manages SoundPool and pauses the animation clock when the window loses focus. It saves the current task, placed pieces, program, cursor, initial direction, result state and mute setting for Android recreation. A pending move is saved at its original position. An interrupted run reopens in the editor after recreation. Leaving the activity ends the session.

[CodeLabGame](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/CodeLabGame.kt) handles the two picture puzzles and the block editor. Each editable list has an insertion point after its last block, even inside empty loops. Moving a loop moves its children together. The editor limits programs to 64 blocks and four nested loops. [CodeMaze](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/CodeMaze.kt) reads the twelve boards from [levels.txt](../santa-tracker/src/main/assets/codelab/levels.txt). It executes typed instructions locally, checking landing squares and stopping at the first obstacle or gift. A run that would exceed 256 movements returns an error before animation begins.

[CodeLabView](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/CodeLabView.kt) draws a 1600 × 900 logical canvas. [CodeLabArt](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/CodeLabArt.kt) draws the board, sprites and motion between squares. The active instruction stays visible during playback. Localized D-pad hints and a native editor replace the web mouse tutorials and drag gestures. The app ships without Blockly or a JavaScript engine.

[CodeLabTest](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/CodeLabTest.kt) solves all 14 tasks through the controller using arrows and OK. When updating the boards, check the solution sequences, locked starters, loop insertion points, jump distances, failure hints and optional shorter solutions.

### Bimmelbahnfahrt

[RailroadActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/RailroadActivity.kt) pairs a 1280 × 720 OpenGL ES 3.0 surface with a Canvas HUD at display resolution. Key decisions enter the rendering thread through `queueEvent`. `RailRenderer` sends HUD state back to the main thread. `Choreographer` requests frames during play. Pause and game over update on demand. Window focus loss pauses a round and silences sound.

When Android pauses the ride, the render thread captures a compact snapshot before the surface stops. The activity saves these bytes with the task. Recreating the screen restores the paused round or its result, including gifts in flight. The scene resamples the train position from the ride clock. Saved targets stay reserved until their gifts land. The snapshot contains no textures or GL handles.

`RailScene` reads `workshop.bin`. `RailGame` chooses visible targets, reserves elves while gifts are in flight and starts the round on the first successful delivery. Missing an explicit target falls back to automatic selection. Keep the binary layout and the importer in sync.

### Wichtelkiste

[MakerActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/MakerActivity.kt) translates remote events to `MakerKey`. `MakerModel` separates categories, palettes, items and photo confirmation. `MakerArt` reads a layer archive through a catalog of byte offsets and original SVG placement data. `MakerView` draws the selected pieces on Canvas. The encoded draft stays in local preferences.

The camera control renders the character into a bitmap. It never requests the device camera. Saving requires an explicit choice and writes a PNG through MediaStore under `Pictures/Weihnachtsdorf`. A saved picture is shared device media and can outlive the app. No upload is performed.

### Weihnachtsmann-Selfie

[SelfieActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/SelfieActivity.kt) routes button presses and releases to the tool state in `SelfieGame`. A direction tap moves the tip, holding a direction continues movement. OK latches a tool on or off. Decorations apply once. Back first drops the tool. A focus change must not leave the clippers running.

`SelfieBeard` handles the strand simulation. `SelfieView` draws the face, hair and controls. The draft stays local. The preview and explicit MediaStore export follow the same boundaries as the elf portrait.

### Ollie im Meer

The storybook in reading mode and the full map during flight and review share `RemoteOkPress`. It waits for release before performing a tap. A 480 ms timer or a long key event opens help or map options once, including on remotes without repeats. Losing focus, pausing or another command cancels the gesture. The sleigh's postcard preview keeps its own delivery checks.

[BookActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/BookActivity.kt) maps input to reading, page selection, help and water interaction. `BookModel` determines which action OK performs. Back leaves an interaction before it closes the book. Activity recreation restores the page, mute setting and lullaby state.

`BookText` lays out each of the 22 translated pages in the text areas of the original illustrations, adjusting the type size to fit. `BookView` decodes regions of the original illustrations on a worker and renders the page, text, page-turn animation and water grid. `BookSound` follows both activity visibility and window focus. Release the decoder and sound resources when the activity is destroyed.
### Diagnostics

Only debug builds expose `Techniktests`. Hold OK on the Options header to open it. A tap opens the same three choices as a release build. The debug menu includes a greenhouse scene and an isolated 3D test. The greenhouse lazily loads its Lottie compositions and lets the remote step the camera. The 3D test reports input-to-render-start latency. It cannot measure wireless remote latency or the display panel's response time.

## Extending the village

- Add each new selectable target to the graph and define both its entry and exit paths. For a vertically stacked section, update the camera offsets, section drawing and visibility rules. Avoid relying on touch events or automatic focus search.
- Keep scene state and key decisions in a model that can be unit tested without a device. Connect the activity to its renderer, sound, pause behavior and Back handling. Register the activity as internal.
- Store imported resources with a source revision, hashes, credits and a description of adjustments. Update the remote guide, menu labels, credits and tests. See [asset maintenance](assets.md).
- Walk every edge of the new focus graph on a TV emulator. Test key repeats, returning from a dialog, backgrounding with Home, resuming, muted startup and loss of connectivity. Check for duplicate audio, stale selections and callbacks that outlive their activity.

## Preparing a new season

Keep the calendar independent of rendering and focus. To review a change before December, use these steps.

1. Compare the upstream departure instant, duration and year boundary with the current values in [VillageCountdown](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageCountdown.kt). If they change, update the local calculation and the [boundary tests](../santa-tracker/src/test/java/com/google/android/apps/santatracker/village/VillageCountdownTest.kt) together.
2. Test fixed instants just before and at departure, at the end of the journey and on either side of the UTC year change. Check the displayed departure in multiple time zones and confirm the clock refreshes after resuming the app. Keep the device clock untouched.
3. Review any new artwork, text and sounds against their pinned sources. Regenerate the relevant files and update the [manifests and credits](assets.md). Retest all affected remote paths and verify the merged application permissions.
4. Update the [Christmas journey](guide.md#follow-the-christmas-journey) and [current limits](guide.md#current-limits-and-seasonal-plans) in the player guide. Keep planned changes separate from the behavior available in this checkout.

## Native offline journey

The [Android base](https://github.com/google/santa-tracker-android/tree/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker) supplies the original data model, marker directions, gift animation and large-screen dashboard design. The library keeps time calculations and controls independent of Android views. The app supplies its own language pack, activity lifecycle and map data. This build has no Maps, Firebase, location, Cast or network dependency.

1. [JourneySchedule and SantaRoute](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/SantaRoute.kt) use the UTC year and the first departure as the reference. The 25-hour interval includes departure and excludes landing. Only relative milliseconds are stored. The final arrival ends the trip. Direct lookup works after a seek or a suspended TV session.
2. [JourneyEntry](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/JourneyEntry.kt) consumes an automatic launch once per season and simulation. The village saves the handled window and any unanswered offer across recreation. A restored offer belongs only to that flight and simulation session. Both the timer and the button check for landing. Simulated daily activity picks stay separate from the real calendar. A visit to the North Pole marks that window. Returning before takeoff rearms automatic entry. Returning after takeoff keeps the village open. A game covering departure results in an offer on return. A focused dialog or technical scene defers the transition. Back keeps the current village selection. The red clock and menu remain available.
3. [TrackerActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TrackerActivity.kt) owns focus, audio, controls and clock callbacks. Home suspends updates. On return the current time determines the frame. Landing dismisses open flight options before showing the recap. Debug and release provide separate JourneyTime implementations. Only the debug source set contains the preview controls and elapsed-realtime offset.
4. The original Android and Web algorithms use great-circle interpolation. Each leg distributes 30% of its gift increase in flight and 70% at the stop. Counts are 64-bit. At the exact departure millisecond the next flight starts, following the Android behavior. The itinerary has 600 stops and two North Pole endpoints. The offline generator allocates eight billion gifts in proportion to the square root of each population, with a minimum population of one. Integer weights and cumulative rounding give an exact final total. The last leg carries the completed total back to the pole.
5. [JourneyAtlas](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyAtlas.kt) and [JourneyMap](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyMap.kt) convert the existing Mercator land outlines to a cylindrical map. The atlas caches the overview and a padded detail bitmap. [AtlasDetail](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/AtlasDetail.kt) tracks the latest viewport while one worker renders. A slow pan uses more of the existing page. Once zoom settles, a sharper page replaces a magnified one. Returning to the world view or closing the map drops the detail page and cancels obsolete work. The map wraps longitudes at the date line and draws the sleigh, trail and pins separately. [JourneyControls](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyControls.kt) keeps inspection separate from the moving journey. The dashboard shows the live totals even when browsing. The tracker inherits village mute at launch. Its own mute lasts for that visit.

6. The [route generator](../tools/import-tracker-route.py) converts [23 ordered stages](../tools/route/stops.tsv) into a runtime table. Arrival and departure are offsets from 24 December at 10:00 UTC. Stage and population stay in the source table. Both pole records store 90° N, 0°. Rendering uses the adjacent city's meridian at each pole. Each leg follows the shorter arc across the date line.
7. [JourneyPlaces](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/JourneyPlaces.kt) formats the time at the selected destination using the TV's IANA time zone rules. A pin freezes its clocks at arrival while counters continue. Older zone names are supported for Kyiv and Nuuk. An unavailable zone is explicitly labeled UTC. Updates to a TV's zone rules can change a displayed local time without moving the scheduled UTC instant.

### Embedded village map

[VillageJourneyNav](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageJourneyNav.kt) keeps the map controls separate from the village grid. A fresh Up press on any header control opens the map during the December preview or the flight. The underlying header, page and column stay intact. The departure second identifies the season, so landing and clock changes invalidate stale selections.

The [Web host](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/index.html#L176-L191) can insert the tracker independently of takeoff. The [original Android TV launcher](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/santa-tracker/src/main/java/com/google/android/apps/santatracker/launch/TvStartupActivity.java#L213-L228) locked it before departure. This fork uses a local rule. The preview starts on 1 December at midnight on the TV, in the same year as the upcoming UTC departure. A TV still in December at the UTC year boundary cannot reopen the previous season.

Only Fullscreen can receive focus while waiting. The overview uses the bundled North Pole marker at world zoom and hides route markers, mail and the personal forecast. Both maps use the village’s `LaunchClock` for the countdown and finale. The existing `JourneyEntry` handles takeoff once. The preview keeps its place under Fullscreen and enables the flight controls when the viewer returns.

[VillageJourneyView](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageJourneyView.kt) samples the same offline route as the full tracker. The [map](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageJourneyMap.kt), [stats and thumbnail](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageJourneyPanel.kt) and mailbox share that frame. The camera crops the map without stretching the coastline. The latest delivered picture is independent of the letter being read. The reader uses the existing postcard carousel.

The [Web marker click](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker.js#L360-L381) becomes a separate D-pad selection in the village. Up from any of the three buttons starts at `JourneyMailbox.deliveredThrough`. This includes text-only stops and excludes both poles. Left and Right use route order independently of marker visibility. OK samples the clock again and calls `showDelivered` so a stale pin cannot open an unrelated picture. A new arrival leaves the selected city and any open letter in place. The 20-second idle timer uses device uptime, pauses while reading and restarts on close.

`JourneyCamera.villageFrame` keeps the live camera advancing while a pin is selected. It moves to the pin in 320 ms and back to the moving sleigh in 800 ms. Rapid inputs start from the current view. With animations disabled or in the accelerated simulation these transitions are immediate. The green panel continues to use the current journey frame. While inspecting, deliveries update the thumbnail without launching a postcard from the selected pin.

[VillageArrival](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageArrival.kt) resolves the saved route ID once when the preview opens or returns from Fullscreen. It uses the home stop’s scheduled arrival and the same elapsed time as the map. The next-stop timer can refer to a different city. Both displays share `ArrivalEstimate` for the ten-minute cutoff and half-hour rounding. [VillageJourneyStats](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageJourneyStats.kt) wraps the localized estimate and draws the Web tracker’s transit and stop paths.

[VillagePostFlight](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillagePostFlight.kt) uses `PostcardDelivery` and the projected sleigh position after the map crop. The preview keeps the previous thumbnail while the new picture decodes off the UI thread. It draws one moving card and fades its thumbnail back in after departure. The last illustrated stop is remembered for the current preview so Home and Fullscreen do not replay a delivery. Closing the preview clears that state.

Free exploration uses [JourneyExplorer](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyExplorer.kt) and [JourneyTargets](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyTargets.kt) in both views. The village shifts the projection up by 110 logical units before cropping 80 from the top. The shared reticle therefore sits at (800, 250) in the village and (800, 440) in Fullscreen. The same 30-unit hit radius applies. The selected city can be the next flight destination. The reader checks the latest flight frame again before opening mail.

[VillageMapPress](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageMapPress.kt) distinguishes a tap from an options request after 480 ms, including remotes without repeat events. Map dialogs retain the preview and pause the idle timer. The activity releases the preview before opening the full tracker and when covered by another app. [VillageMapPosition](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageMapPosition.kt) transfers the free point and zoom through activity state, launch extras and the activity result. The departure and clock session must match. Following Santa again discards the temporary position. The activity saves the selected action, pin, open letter and side for the same flight. This keeps only one active map and lets the village keep its sound setting. No new location source, network service or audio player is involved.

### North Pole and takeoff

The North Pole uses the existing route frame at index zero. The dashboard shows the scheduled departure in TV time, the first destination and zero counters. The world view supports manual zoom without an idle timeout. Stop inspection, the mailbox, trail, gifts and sleigh wait for departure. A confirmed home is visible before departure in Fullscreen. The clock and home badge reserve separate areas on the map.

[CountdownRoll](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/CountdownRoll.kt) rounds up the remaining time before choosing which fields to show. The day field widens for three digits. With at least 300 days left, it is the only field. Below one day, one hour and one minute, the leading field disappears. Only a value that was visible on both sides of a single tick can roll. The 600 ms transition uses the departure deadline, so resuming the app or skipping seconds does not queue animations.

[LaunchClock](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/LaunchFinale.kt) anchors the ribbon on the right. The village uses its regular drawing loop. Each map draws the clock separately so the map can stay on its one-second schedule while the digits move. Zoom and the final ten seconds use the flight cadence. `LaunchFinale` starts at the single remaining field. With system animations off the sign fades in and the digits change in place. At zero the tracker drops the temporary pole zoom, honors the camera preference and follows the first leg. The same activity remains open if the viewer was already at the pole.

[TrackerSound](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/TrackerSound.kt) loops the bundled bells in flight. A separate player adds one laugh at takeoff and at each observed arrival and departure. The first window has three seconds to acquire visibility at launch. Later cues require a continuous transition across a scheduled boundary. Opening options, muting, losing audio focus or leaving the app stops both players. Resuming mid-flight restarts only the bells. Accelerated preview remains silent.

### Offline map rendering

The map uses the palette in Google's `mapstyles.json` as a reference for water, land, administrative borders and text. The geographic detail comes from the bundled Natural Earth shapes. There are no Google Maps tiles, road or park layers, location requests, external photo lookups or postcard feeds.

- [JourneyCamera](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyCamera.kt) uses the schedule for framing and monotonic uptime for easing. It fits the short longitude interval across the date line, holds an overview for six seconds, returns to cruise over four seconds and eases in for the final 15 seconds. Short legs compress both windows. The underlying follow camera stays north-up during a manual turn. The atlas scales the cached detail page during transitions and requests a replacement near an edge or after substantial magnification.
- [JourneyControls](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyControls.kt) takes manual input from the displayed zoom. The 20-second return timer runs only on the focused map, outside the mailbox and dialogs. The follow and exploration menus save `off`, `classic` or `dynamic` in the private preference `journey_camera/mode`. When the mode is missing or unknown, the previous `automatic` flag selects Classic (default) or Off. Accelerated preview and disabled system animators skip automatic zoom, rotation, tilt and parcel effects.
- [NextMarker](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/NextMarker.kt) positions the 60% opacity destination pin or returning ice floe separately from visited stops. It reserves label space and checks the sleigh, caption, house and dashboard before accepting an offset. Only the scheduled arrival changes the visited range and unlocks mail.
- [JourneyPresents](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyPresents.kt) uses five bundled Android sprites. Every 1.45 seconds of route time, a parcel leaves the sleigh or chimney. The renderer samples the original position at launch, converts the spread to geographic coordinates at the first visible scale and keeps the endpoints in a three-slot cache. It projects the 2.6-second arc through the current camera, with altitude drawn above the ground. During the final second only the opacity changes at the landing point. Longitudes stay on a continuous interval across the date line. Skipped frames do not queue work or change the gift total.
- [JourneyTrail](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyTrail.kt) rebuilds the visible window from the current frame. The active line ends at the sleigh. A ring of 21 reusable paths holds that line and up to 20 fading completed legs. Seeking or resuming never exposes future route geometry.
- [JourneyLabels](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyLabels.kt) draws text at screen resolution. The atlas worker finds label positions inside the largest country polygons. Android localizes the country names. Locality names use the route's German or international column. The layout reserves space for the panel, clocks, callout, sleigh and visible markers. The pin filter prioritizes focus, the pole and recent stops without changing D-pad order.
- [SantaArt](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/SantaArt.kt) draws the back, rider, effects and front layers in the order used by the Web tracker. The two six-second motion curves use cosine easing between the original keyframes. Android decodes the original chimney GIFs at half resolution. Playback stops when the artwork leaves the map or the window loses focus.
- [JourneyDashboard](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyDashboard.kt) uses four bundled village illustrations in a deterministic rotation. Accelerated preview keeps one image to prevent rapid changes. The statistics card uses darker greens than the Web panel for TV contrast. The local illustrations are independent of the schedule.

Test the map at takeoff, over the Pacific, at a city, around midnight in the TV time zone and at landing. Check all five zoom levels. Leave a card open for more than 20 seconds and check that the return timer resumes only after closing it. Disable the camera, restart and verify the preference. Re-enable it and verify that leaving for a game or the Android launcher does not reset route time. See [debug controls](remote.md#debug-journey-preview).

### Compact dashboard and screen timer

[JourneyControls](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyControls.kt) keeps the dashboard preference separate from the camera. The stable IDs are `detailed`, `compact`, `chronicle` and `off`. Missing or unknown values select Detailed. [TrackerActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TrackerActivity.kt) saves only a confirmed selection. Inspecting a stop and visiting the pole before takeoff temporarily use the detailed layout in Compact and Journey timeline modes. The journal, explorer and recap retain their own controls.

[CompactDashboard](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/CompactDashboard.kt) uses the [two Android columns](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/res/layout/card_dashboard.xml) and [time bands](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/viewmodel/TrackerViewModel.kt#L318-L333). Remaining milliseconds to arrival or departure determine the phase. Even five-second bands show the countdown. A 200 ms crossfade uses uptime. Disabled animations switch immediately and accelerated simulation holds the gifts. In the 1600 × 900 viewport, reserve x = 420–1180 and y = 578–752 above the remote hints. Center the sleigh horizontally, keep its caption above the strip and allow room for the ice floe on the final leg.

[ArrivalEstimate](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/ArrivalEstimate.kt) follows [Web time formatting](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker-stats.js#L58-L76) for the confirmed local route ID. Exact quarter-hour ties round down. The [ten-minute cutoff](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker-stats.js#L97-L122) restores total route distance. Use Berlin at 19:30 UTC and the debug UTC selector for boundary checks.

[JourneyScreenTimer](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/JourneyScreenTimer.kt) sets the flight window's `FLAG_KEEP_SCREEN_ON` for five minutes of real uptime. The activity and its dialogs refresh the deadline on user input. Rendering, route updates and repeated visibility checks cannot renew it. Pause, landing and destruction cancel pending callbacks and release the flag. Expiry returns control to Android. No wake lock, power permission or system setting is needed.

### Personal arrival forecast

[JourneyForecast](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyForecast.kt) works on the same itinerary as the flight. The picker first looks for the city named by the TV's IANA time zone. Within a shared zone it otherwise favors the arrival closest to local midnight on 25 December. For a fixed offset or unmatched zone it minimizes the difference in UTC offsets for Christmas before comparing arrival times. Ties follow route order. This is a suggestion, never a measurement of the viewer's location.

[HomePicker](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/HomePicker.kt) sorts localized countries and cities for the remote while retaining route indices. Only an explicit confirmation stores a GeoNames ID in the app's private preferences. Each season resolves this ID against the loaded route. The two polar endpoints and missing IDs are ineligible. Clearing the selection removes the key. Neither coordinates nor the time zone are persisted.

[HomeMapSelection](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/HomeMapSelection.kt) replaces the Web location lookup with an in-memory cursor. `JourneyForecast.nearestCity` compares great-circle distances to all 600 city coordinates, breaking ties in travel order. This search is independent of the visible pins, zoom level and trip clock. Longitude wraps at the date line and latitude stops at the poles. At the finest zoom one tap moves one logical unit, keeping the grid diagonal shorter than the minimum spacing between stops on this route.

[HomeMapView](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/HomeMapView.kt) shares the existing map and atlas while the picker has focus. It draws neutral dots, a fixed crosshair and a house or direction arrow. Atlas detail loads asynchronously. The view requests another draw while the atlas is loading. [HomeMapControls](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/HomeMapControls.kt) keeps movement and actions separate. Only a fresh OK on the confirmation row sends the city back to the picker. The flight and unlock schedule keep running. Closing the picker discards the point, zoom and pending action.

The map, mailbox and [arrival panel](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/HomeCard.kt) use one elapsed time sample. Distance is the great-circle distance from the moving sleigh. The panel uses TV time and counts total hours across midnight. The approach starts at most 30 minutes before arrival and never before takeoff. The visit includes arrival and ends at departure. The mailbox unlocks the city's picture or greeting at arrival and retains it for the rest of the trip. The house, panel and delivery preview leave remote focus alone. The picker closes on landing.

### Dynamic flight and landing

[JourneyFlight](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyFlight.kt) adapts [MoveAroundSanta](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/followsanta/MoveAroundSanta.kt) and [AtLocation](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/followsanta/AtLocation.kt). The stop index and route clock select repeatable views. A late start or resume samples the current phase directly.

- Flights shorter than 60 seconds use Classic framing until touchdown. All 600 cities use the same landing sequence. On longer flights the first 10 seconds and final 15 seconds keep the normal departure and approach.
- During cruise the view pans for 10 seconds and leads the sleigh by up to three seconds. The lead falls back to zero over five seconds. The next view starts after 40 seconds if the remaining cruise window can fit it. The view faces north again by the start of the approach.
- At a stop, a two-second turn brings the map closer with a tilt of up to 35 degrees and a change of heading within 45 degrees. The camera levels out in the last five seconds before departure.
- Manual controls take priority. Inspecting a stop, exploring, reading, returning to Santa or starting a manual turn suspends the dynamic view. When it resumes, Android uptime eases the perspective back in over two seconds.

The map remains a flat surface. [JourneyMap](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyMap.kt) applies a perspective matrix around the sleigh to the atlas and route. The same transform projects pins, parcel ground positions and upright labels. The inverse projection of the viewport corners determines how much map the atlas must cover. The untransformed follow position stays available for zoom and return calculations.

Use the Tokyo preview to check the one-minute threshold, the Berlin stop to interrupt the landing view and the short flight to Potsdam to check the transition from a level approach to a tilted landing. Verify both menus, the saved mode after relaunch and the manual turn with Android animations disabled.

### Fly around the sleigh

The TV menu replaces the tap on Santa in [TrackerMapFragment](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/TrackerMapFragment.kt#L146-L159). [JourneyControls](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyControls.kt) waits for the map to regain focus before starting the turn and requesting one greeting. The sound player suppresses overlapping laughs and switches bells independently at arrival and departure. The greeting text works with sound off. Losing window focus cancels an active turn.

[JourneyOrbit](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyOrbit.kt) uses uptime for two eased half-turns of two seconds each. It sets the direction explicitly, so the turn ends exactly at north. The bearing is applied after the live camera calculates its projection. The sleigh remains the pivot as the schedule advances. Android's animation setting can suppress the rotation while the greeting remains visible.

[JourneyProjection](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyProjection.kt) rotates the land and trail together. Labels and pins use rotated anchors with upright bounds. The sleigh uses its heading relative to the camera. The gift arcs turn with the map. During the turn a square detail page covers the farthest corner with room for travel. The overview fills in while a worker prepares the page. Test near the date line, at a pole, at an arrival, with both dashboard settings and with animations off. Check that Back cancels the turn before exiting and a single arrow both cancels and navigates.

### Free map and return to Santa

[JourneyExplorer](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyExplorer.kt) keeps a geographic center separate from the live route. It starts at the selected pin or the sleigh. Arrow repeats accelerate in screen space, longitude wraps and latitude stops at the poles. The five zoom levels share one projection with [JourneyTargets](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyTargets.kt). Zooming preserves the point under the ring.

[ExplorePanel](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/ExplorePanel.kt) shows the nearest city within 30 logical pixels. The search includes overlapping pins up to the active destination, excluding both poles. A city list keeps its ordering while open. The activity checks delivery again on selection so an arrival can unlock a letter while the list is visible. The map center and zoom survive an activity recreation in the same journey.

The return timer uses Android uptime. The badge counts down the last five seconds of the 20-second delay. **Back** also works with automation off. [JourneyReturn](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyReturn.kt) interpolates from the last visible projection to the moving camera over two seconds, taking the short route across the date line. It zooms out for long distances. New input cancels the glide. Disabling system animations skips it.

### Travel journal

The optional Journey timeline layout adapts the [wide Android tracker](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/res/layout-w700dp/activity_tracker.xml#L26-L51) and its [mixed cards](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/CardAdapter.kt#L68-L89). `JourneyJournal.recent(frame)` takes up to three released events in reverse order from the same offline schedule as the interactive journal. It reuses that list until the release count or home choice changes. Only the dashboard previews the next city. The sidebar leaves focus and camera control with the map.

`TrackerView` draws a shorter `JourneyDashboard` above `JournalPanel.drawRecent`. New entries slide in over 400 ms. Initial display, accelerated playback and disabled animations show the cards immediately. Opening the journal releases the sidebar thumbnails and switches to the interactive list. Closing it restores the latest cards at the current flight time.

Google's [TrackerViewModel](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/viewmodel/TrackerViewModel.kt#L346-L373) combines different card types in one list. [JourneyTimeline](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyTimeline.kt) builds the TV equivalent once per route and confirmed home choice. It uses no external feed or stored viewing history. Each of the 600 cities doubles as its mail entry. A fact unlocks on the first arrival in one of 20 featured countries.

The 16 general messages mark takeoff, six first landings by continent, seven billion-gift thresholds, the last stop and the return. Geographic groups use route regions with exceptions for individual stops and zones. A binary search finds the first millisecond when the displayed gift counter reaches each threshold. A confirmed home adds an arrival greeting and, if it falls after departure, a message 30 minutes earlier. Clearing the choice removes both. A stable time sort puts messages above facts above mail when displayed newest first.

[JourneyJournal](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyJournal.kt) searches for the released entries at the current journey time, including ties. Only the next city's locked preview can appear ahead of schedule. Stable event keys keep the selection across arrivals, clock changes and activity recreation. A rewind past the selected event closes its update and selects the newest available entry. Neither pole is a city row.

[TrackerActivity](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TrackerActivity.kt) gives readers priority over the list and the list priority over the map. It samples the route again on **OK** before opening mail. The camera idle timer pauses while the list is open. [JournalPanel](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/JournalPanel.kt) draws up to five rows beside the map, reusing the Santa avatar, unlocked holiday illustrations and delivered postcard thumbnails. Use the Auckland preview to check focus when the first fact unlocks. See [simulation controls](remote.md#debug-journey-preview) for more cases.

### Holiday fact cards

The Android [card adapter](https://github.com/google/santa-tracker-android/blob/ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9/tracker/src/main/java/com/google/android/apps/santatracker/tracker/ui/CardAdapter.kt#L75-L102) had a separate fact card type. The TV version pairs the first landing in each eligible country with its [Holiday Traditions](#holiday-traditions) story. It does not fetch a stream. The tracker and kitchen read the same images, text and country IDs.

[JourneyFacts](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyFacts.kt) indexes the route once, mapping GeoNames `GB` to the scene's `uk`. Each frame uses the last visited stop to recover the count. The current story keeps its country ID through recreation and stays selected as new countries unlock. No viewing history is stored. Landing at the pole closes the live reader and makes the full collection available in the recap.

[FactsPanel](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/FactsPanel.kt) measures the body with Android text layout and scrolls by whole lines. A worker decodes the requested illustration and caches at most two countries. A brief preview shares the right edge with postcard delivery. An eligible landing reserves the first four seconds for a fact and delays the postcard until the fifth second, including when a viewer joins at touchdown. Opening other views, losing focus or accelerating the journey suppresses previews without affecting the collection.

### Homecoming and recap

The [Web tracker](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/modvil-tracker.js#L194-L200) zooms out on the return to the pole and [clears the trail](https://github.com/google/santa-tracker-web/blob/569b9e8837739e4e230c7afdd753fae9d7f60674/static/scenes/modvil/elements/maputils.js#L543-L565). The TV adaptation adds an offline recap with remote navigation. It uses the same route, illustrations and mailbox as the flight.

- [Homecoming](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/Homecoming.kt) separates the UTC season from elapsed device time. An active flight enters the finale once. Restoring a suspended flight after landing starts the same timed finale on resume. Recreating an existing recap preserves its original deadline or the viewer’s decision to stay. Restoring an expired season returns to the village. The sleigh fades on the ice, sound and deliveries stop and the camera pulls back for three seconds. The totals remain until 13 seconds after landing even if the simulator clock freezes. Accelerated playback and disabled animations go directly to the overview. OK cancels the deadline.
- The village clock and menu open the recap directly from landing through 31 December UTC. [VillageCountdown](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/VillageCountdown.kt) changes season at midnight UTC. The activity checks that window even behind a dialog and rechecks on resume. No background job, flight history or prior launch is required.
- [ReviewPanel](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/ReviewPanel.kt) derives totals from the final frame, route and postcard index. The return flight contributes to the distance and duration. Neither polar endpoint counts as a city or has mail.
- [JourneyReview](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyReview.kt) isolates post-flight selection from live controls. Back closes the topmost letter or dialog before leaving its source. A recreation in the same journey restores the selection, letter side, map center, zoom and any active deadline. The journal and map include every delivered city. The picture carousel includes only illustrated stops.

Use the [debug presets](remote.md#debug-journey-preview) to test landing with a dialog open, staying with OK, returning without input, entering from the village and crossing New Year with a picker open.

### Offline postcards

[JourneyMailbox](../tracker/src/main/java/com/google/android/apps/santatracker/tracker/JourneyMailbox.kt) validates each GeoNames ID, city and region against the bundled route. It derives the number of pictures from the last visited stop. The collection needs no account, persisted history, network or background job. A card unlocks at arrival. A clock rewind removes future cards and a new arrival leaves the current selection on screen. The selected route index and side survive activity recreation. The two polar markers have no mail.

The [index](../tools/route/postcards.tsv) matches 190 cities to Web illustrations. The other 410 have note-only stationery. The unsigned Java string hash of the GeoNames ID modulo five selects a stable message and sticker pair. Postmarks use the date at the city at scheduled arrival. The next city comes from the same itinerary as the map. The last city omits that line.

[TrackerMailbox](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TrackerMailbox.kt) and the village share `VillagePostFlight`. A normal arrival starts a five-second timer. Joining during a stop uses 600 ms unless a holiday fact needs to finish first. The card flies from the projected sleigh position to the preview in 920 ms. At departure the card tucks into the mailbox over 740 ms, starting from its actual position even during a late arrival. After 520 ms the mailbox starts a 600 ms bounce. The village restores its latest thumbnail. Fullscreen clears its preview. Inspection, reading and accelerated simulation suppress automatic deliveries. With Android animations disabled the full map still offers a static shortcut.

In Fullscreen, [PostcardPress](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/PostcardPress.kt) captures the stop, device and key only for a visible, decoded picture. A short press opens the menu on release. The flight tick, key release or Android long-press signal can resolve a hold once, even on remotes without key repeats. The 480 ms threshold uses device uptime, independent of the simulated journey. `JourneyMailbox.showDelivered` checks the captured stop again so that departure cannot redirect the reader to a newer card. Losing focus, leaving the tracker or pressing another key cancels a pending gesture. The trip clock continues while the reader is open.

[PostcardArt](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/PostcardArt.kt) draws both sides with local fonts and Android text layout. [PostcardCache](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/PostcardCache.kt) keeps up to three decoded fronts. Previews use a quarter of the source width at 720p, half at 1080p and full size at 4K. Opening a card requests full resolution. The previous card can stay visible with its own caption and number while the next front loads. Obsolete results cannot replace the selection. The view shuts down the worker when detached. For regression checks, try takeoff with an empty mailbox, Tokyo before arrival, Berlin at arrival, a pin without a picture, fast scrolling and landing with a card open.
