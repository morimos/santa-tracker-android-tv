# Using the TV remote

[Project overview](../README.md) · [Architecture](architecture.md) · [Licenses](../LICENSES.md)

Christmas Village TV works with a D-pad, OK and Back. The examples below use the German interface, where the title is *Auf den Spuren des Weihnachtsmanns* and *Spielen* means *Play*. The controls work the same way in [all 46 variants](translations.md).

Sound buttons and remote shortcuts show what pressing the button will do. If you see *Ton einschalten* (turn sound on), the game is currently muted. Press once to enable sound. The button then reads *Ton ausschalten* (turn sound off).

In Code Boogie, Elf Ski, Penguin Dash and Snowball Storm, press **Home** to step away. Return to the same task to pick up your edits or resume a paused round, even if Android freed the app's memory. Release any held direction and press it again to move. Leaving a game deliberately ends that session.

## Change the language

1. From *Play*, press Up and OK on the menu icon. A dedicated Menu key also works in the village.
2. Press Up to reach *Options* (*Optionen*) and OK to open it. Select the first entry, *Language* (*Sprache · Language* in German). Each language appears under its own name.
3. Press Up or Down to move one row. Left and Right jump five rows. OK saves the selection locally and returns to the village menu. Back dismisses the picker without changing the saved setting.
4. To follow the TV again, select the first row, *Use TV language* (*Fernsehsprache verwenden*). It shows which language will be used. An unsupported TV language selects English.

If you selected an unfamiliar language, press Up from the top card row, then OK twice. Press Left repeatedly to reach the top. English and German are the next two rows.

## Village menu

When you start an activity, press **OK** once. **Back** during the closing curtain cancels the launch. The curtain is skipped when system animations are disabled.

After eight seconds without input, another card may briefly animate in the menu or village. The white outline stays on your selection. **OK** always opens the outlined card.

The village menu opens over the current scene. From *Spielen*, press **Up** then **OK**. You can also press the remote's **Menu** button while browsing a section.

- The white outline starts on the current card, or on *Weihnachtsmann-Selfie* at the entrance. **Left / Right** moves one card in the row. **Up / Down** keeps your column even across a double-width poster or the shorter final row.
- Press **OK** to start any of the 33 activities. Leaving the game restores its menu card. The three cinema cards start [offline shows](#weihnachtskino-christmas-cinema) using your saved pictures.
- The last row ends with [My pictures](#my-pictures) and [My records](#my-records). Press **OK** to open either card. The menu shows no saved pictures, scores or player names.
- Press **Down** from a card in the last row to reach the nearest shortcut in the table below. Move **Left / Right** between shortcuts and press **OK** to open one. **Back** closes the panel. **Up** from any shortcut returns to the exact card you came from, even after moving sideways.
- Press **Up** from the first row for *Optionen*. Move **Left** for sound and left again to close the menu. Move **Right** from *Optionen* for the countdown, tracker or journey recap. **Down** restores the last selected card.
- *Optionen* offers the same three choices as the shortcuts below the grid. In **Sources and licenses**, jump five entries with **Left / Right**. Scroll a document with **Up / Down** or page with **Left / Right**. **Back** returns to the same entry.
- **Back** dismisses an open panel. **Back** or **Menu** from the grid returns to the original village position.

| Last menu row | Press Down for |
| --- | --- |
| Memory Match or Santa Postcards | Language |
| Present Delivery or My pictures | Family Guide |
| My records | Sources and licenses |

### Family Guide

From **Play**, press **Left**, then **OK**. You can also use **Options → Family Guide**.
Use **Up / Down** to pick a topic and **Left / Right** to choose an activity.
**OK** opens one of ten activities. Leaving it restores your selection.
Below the fourth topic, choose **Help** and press **OK** for the original remote
instructions. **Back** closes the guide and restores the village or menu.

## My records

Highlight either game in the [village finale](#dorfabschluss-village-finale) and press **Down**. Select **My records** (*Meine Rekorde*) on the right and press **OK**. You can also open the last card in the [village menu](#village-menu).

| Action | Remote |
| --- | --- |
| Browse the 29 boards for 21 games | **Left / Right** moves between challenges and wraps at either end. |
| Play | **OK** starts the highlighted game. Santa Search, Snowball Storm and Build & Bolt preselect the board’s map or mode. Confirm or change it on the start screen. Leaving the game returns to the same board. |
| Name a top-five result | Hold **OK** on the game's results. Pick the player first if both players placed in a duel. Short **OK** keeps its usual action. |
| Choose an elf | Use **Left / Right**, then **Down** to the optional nickname field. **OK** opens the TV keyboard. **Down** again moves to **Confirm**. |
| Reuse a player | Press **Up** from the elves, choose one of the last four players still on a board and press **OK**. Review and confirm. **Guest** removes your name and elf from this result. |
| Clear one board | From the game card inside My records press **Down**, then **OK** on **Reset**. |
| Clear all records and names | From the same card press **Down**, **Right**, then **OK**. |
| Confirm or cancel | **Cancel** has focus first. **Down** then **OK** deletes the selected records permanently. Pictures and settings stay intact. **Back** cancels. |

**Up** or **Back** from the reset buttons returns to the game card. **Back** from the game card returns to **My records** in the village or menu, wherever you opened it. Reopen it from either place during the same village visit to resume on the same board with the game card selected. See [scoring and local storage](guide.md#my-records).

## My pictures

Highlight either game in the [village finale](#dorfabschluss-village-finale) and press **Down**. Select **My pictures** (*Meine Bilder*) on the left and press **OK**. You can also find it between **Present Delivery** and **My records** in the [village menu](#village-menu). The newest picture comes first. The two meters show the number of files and the space they use.

| Action | Remote |
| --- | --- |
| View a picture or animated GIF | Move with the arrows and press **OK**. In full screen, use **Left / Right** to browse. **OK** or **Back** returns to the grid. |
| Delete one picture | In full screen press **Down** to ask for confirmation. |
| Select several pictures | From the first row press **Up**, then **OK** on *Select pictures*. Move with the arrows and press **OK** to mark or unmark each picture. **Back** clears the selection. |
| Delete the selection | Press **Up** above the first row, or press **Menu** from any row. Press **OK** on *Delete* to check the number of pictures. |
| Confirm or cancel | *Cancel* has focus first. Press **OK** or **Back** to keep everything. Press **Down** then **OK** on *Delete* to permanently remove only the chosen files. |

**Back** from the regular grid returns to the card in the village or menu that opened the gallery. If you opened it from an editor, **Back** returns to your draft. See [storage limits and existing pictures](guide.md#my-pictures).

## Village

Start on *Spielen*. The focus outline tells you what OK will open. On a fresh launch, the middle column is selected. The Gingerbread Playroom has four cards. The next ten sections show three cards each. The last two sections have two cards each. Left and Right change the selected card without scrolling. Vertical movement preserves the column. The middle column enters both two-card rows on the left.

Select an activity in the table for its controls. The titles match the German TV interface.

| Section | Left | Middle | Right |
| --- | --- | --- | --- |
| [Lebkuchen-Spielstube](#gingerbread-playroom) | [Geschenkeschleuder](#gift-slingshot) | [Memory](#memory-match) / [Postkarten vom Weihnachtsmann](#santa-postcards) | [Geschenkepost](#present-delivery) |
| [Weihnachtskino](#weihnachtskino-christmas-cinema) | Die große Premiere | Kaminzauber | Wichtel-Galerie |
| Wichtelbahnhof | [Weihnachtsmann-Selfie](#weihnachtsmann-selfie-santa-selfie) | [Wichtelkiste](#wichtelkiste-elf-maker) | [Ollie im Meer](#ollie-im-meer-ollie-under-the-sea) |
| Forschungslabor | [Code-Labor](#code-labor-code-lab) | [Lolli-Flipper](#lolli-flipper-gumball) | [Bimmelbahnfahrt](#bimmelbahnfahrt-railroad) |
| Spielzeugwerkstatt | [Geschenkeautomat](#geschenkeautomat-present-bounce) | [Wichtel-Express](#wichtel-express-elf-express) | [Schneeballsturm](#schneeballsturm-snowball-storm) |
| Weihnachtsküche | [Weihnachtstraditionen aus aller Welt](#holiday-traditions) | [Übersetzungen](#translations) | [In der Weihnachtswerkstatt](#build--bolt) |
| Rentierkindergarten | [Flugs gezeichnet](#quick-draw) | [Die Leinwand des Weihnachtsmanns](#santas-canvas) | [Schneebox](#snowbox) |
| Gewächshaus | [Wichtel-Jetpack](#elf-jetpack) | [Such den Weihnachtsmann](#santa-search) | [Pinguin gib Acht](#penguin-dash) |
| Geschenkepackerei | [Wichtel auf der Piste](#elf-ski) | [Zeit des Gebens](#season-of-giving) | [Rentierrennen](#reindeer-racer) |
| Weihnachts-Disco | [Code-Boogie](#code-boogie) | [Wichtel-Wunschkonzert](#elf-jamband) | [Verpackungskünstler](#wrap-battle) |
| Rentier-Turnhalle | [Kartenquiz](#map-quiz) | [Schwebender Wichtel](#elf-glider) | [Rasendes Rentier](#reindeer-runner) |
| Dorfabschluss | [Schneeball-Spiel](#snow-dodgeball) | — | [Bescherung](#present-drop) |
| Below the finale | [Meine Bilder](#my-pictures) | — | [Meine Rekorde](#my-records) |

| Button | Action |
| --- | --- |
| OK on *Spielen* | Start the activity named below the button. In December the first suggestion is the daily pick. After opening it you get a different suggestion. |
| Down | Move to the next row in the table. Below My pictures and My records, press OK on *Zum Dorfanfang* to return to *Spielen* or Up to return to the selected card. |
| Up | Move to the previous section in the selected column. From *Spielen*, go up to *Menü*. Right selects sound and then the countdown. |
| Left or Right | Move between adjacent cards. The focus stops at the outer edges. At the entrance, Left reaches *Leitfaden für Familien* and Right reaches the featured card in December. In other months Right stays on *Spielen*. |
| OK on the speaker | Toggle village sound. Sound starts muted and the app remembers the choice locally. |
| OK on the countdown | Visit the [North Pole](#north-pole-and-takeoff) before takeoff, reopen the tracker during the flight or open the [journey recap](#journey-recap) after landing. |
| OK on a poster | Play a show from My pictures. Back returns to the selected poster. |
| Menu | Toggle the [village menu](#village-menu) for direct game access and *Optionen*. |
| Back | Dismiss a dialog or move up one section. Back from *Spielen* exits the village. |
| Home | Return to Android. The village pauses audio and animation in the background. |

## Gingerbread Playroom

Press Down from *Spielen*. Left and Right move along all four cards. Memory and Santa Postcards both lead down to the centre cinema poster. Up from that poster returns to the last of those two cards you used. Up or Back from the playroom returns to *Spielen*.

In the three timed games, press OK on the title screen to start. Back during play pauses the game. Choose Resume, Restart, Sound or the last option to leave, then press OK. Back from the title screen also exits. Leaving returns to the same village or menu card.

### Gift Slingshot

From *Spielen* on a fresh launch, press Down, Left and OK to open *Geschenkeschleuder*. Use Up and Down to move the elf along the bank. Hold **OK** or **Right** to draw the slingshot, then release to throw a gift. A longer press sends it farther. Aim ahead of a boat and wait for an opening between icebergs. Give the launcher half a second to reload.

You start with 60 seconds. The first hit on a boat adds two seconds. Each extra hit on it adds one second and increases the reward up to the bonus limit. The current gets faster through ten stages.

### Memory Match

From *Spielen* on a fresh launch, press Down and OK to open *Memory*. Select a door with the arrows and press OK to reveal a picture. Open a second door. Matches stay visible and different pictures close again. The cursor skips unavailable doors. You start with 30 seconds. Complete all pairs to earn more time and advance through ten boards.

### Santa Postcards

From *Spielen* on a fresh launch, press Down, Right and OK to open *Postkarten vom Weihnachtsmann*. Press Left or Right for a background and Up or Down for a character. The strips wrap in both directions. Menu toggles sound for this session.

Press OK for a large preview. **Edit** is selected first. Press OK or Back to return to the editor. From **Edit**, press **Left** and **OK** to toggle sound without a Menu button. To save, move **Right** from **Edit**, then press **OK** on **Save**. The app writes one 850 × 500 PNG without controls to `Pictures/Weihnachtsdorf` on this device. Nothing is sent. This studio is separate from the [tracker mailbox](#offline-santa-tracker). Back from the editor returns to the card.

### Present Delivery

From *Spielen* on a fresh launch, press Down, Right twice and OK to open *Geschenkepost*. Look at the tags on the moving belt. Left and Right select a color and symbol. Up and Down select a number from 1 to 5. Press OK on the intersection for a visible gift. The starting cell is the blue square in row 3.

Each correct delivery earns ten points and three seconds. A wrong cell costs no time, but a gift that passes off the belt costs six seconds. The five stages contain 2, 4, 8, 16 and 50 gifts.

## Weihnachtskino (Christmas cinema)

From *Spielen*, press **Down** twice. Choose a show with **Left / Right** and press **OK**. You can also start a show from the village menu. The posters use public artwork. Starting a show displays everything in [My pictures](#my-pictures) on this TV, including animated GIFs.

| Show | What you see | Default per picture |
| --- | --- | --- |
| The Big Premiere (*Die große Premiere*) | A curtain, a countdown, full-screen pictures from newest to oldest and a Christmas greeting. | 8 seconds |
| Fireside Magic (*Kaminzauber*) | The newest picture first, framed above a crackling fire. | 18 seconds |
| Elf Gallery (*Wichtel-Galerie*) | Up to three prints at once, shuffled when you open the show. | 8 seconds |

Shows repeat until you leave. Press **OK** to pause or resume, **Left / Right** to step through pictures and **Down** to cycle through 5, 8, 12, 18 and 30 seconds. **Up** toggles the soundtrack for this showing. It starts with the village sound setting. **Back** returns to the same poster.

If you haven't saved anything, use the arrows and **OK** to open one of the six creative activities. Save your work and leave the editor to see it in your chosen show. The cinema makes no copies and cannot delete pictures. Open [My pictures](#my-pictures) to manage them.

## Wichtelbahnhof (Elf station)

From *Spielen* on a fresh launch, press Down three times. Press OK for [Elf Maker](#wichtelkiste-elf-maker), Left then OK for [Santa Selfie](#weihnachtsmann-selfie-santa-selfie) or Right then OK for [Ollie Under the Sea](#ollie-im-meer-ollie-under-the-sea).

Leaving an activity returns you to its card. From the station, Up or Back selects the poster above it. Down selects the game in the same column in the [science lab](#forschungslabor-science-lab).

## Offline Santa Tracker

From 24 December at 10:00 UTC until 25 December at 11:00 UTC, the tracker follows the same 600-stop schedule every year. If a game is running at departure, finish or leave it first. You can then follow Santa or stay in the village. If you cancelled the game with **Back** while the curtain was closing, the flight opens automatically once the village is visible. During travel, use the village menu or the red clock (*Weihnachtsmann orten*) to return to the map.

### North Pole and takeoff

The village, the preview and Fullscreen share the same red countdown. With 300 days or more left, it shows only days. From 299 days on, it shows all four units. Below 24 hours it drops the days, below one hour it drops the hours and below one minute only the seconds remain. The right edge stays in place. If you have the clock selected, it keeps focus as the ribbon shrinks. Turn off system animations to make the numbers change in place.

1. Before departure, start at *Spielen*. Press **Up**, **Right** twice, then **OK** on the red clock. The ice floe marks the North Pole. Compare UTC with the TV clock and check the dashboard for the scheduled departure in TV time. Gifts and distance start at zero.
2. Press **Up / Down** to zoom. **OK** or **Menu** opens **My location**, the **Santa Stats** menu and the sound switch, and the way back to the village. **Back** from the map returns to the village even after zooming. Visited stops and the mailbox become available during the trip.
3. Stay on the map or return to the village. A large red sign counts down from **10** to **01**. At zero the map follows Santa to London on Kiritimati without another button press. With sound enabled, listen for his laugh at takeoff and the sleigh bells in flight. The tracker starts with the village's sound setting. Changes in the tracker last for that visit.

### North Pole preview

From midnight on 1 December in the TV's time zone until 24 December at 10:00 UTC, the map is available just above the village. This is a seasonal shortcut for this TV app. The village opens as usual.

1. From *Spielen*, press **Up** to reach the header. Look for **↑ North Pole** (*Nordpol*). Release the button and press **Up** again from any header control.
2. Find the ice floe on the world map. The red clock counts down to takeoff. The green panel shows the departure date and time on your TV, zero distance and zero delivered gifts.
3. Press **OK** to open **Fullscreen**. **Back** from there returns to the preview. From the preview, **Down** or **Back** returns to the same header control.
4. Stay for the final ten seconds to watch the countdown. At takeoff the tracker follows the sleigh in Fullscreen. If you already opened Fullscreen, the flight starts there. Press **Back** to return to the embedded map. You can now explore the map and access the mailbox.

The red clock also opens the full map before December. After landing, use it for the [journey recap](#journey-recap).

### Embedded village map

While Santa is travelling, press **Up** from any of the three village header controls. From *Spielen*, press **Up** twice, releasing the button between presses. The map appears above the village. A curved arrow indicates the next destination. A pin marks a stop while Santa delivers gifts.

The upper left of the green panel uses the [city you confirmed](#my-location-and-arrival-time) in the full tracker. More than ten minutes before Santa arrives there, it shows the same estimate as [Compact mode](#santa-stats). With ten minutes or less to go, after arrival or without a selection, it shows distance travelled. The countdown on the right always refers to Santa’s current flight or stop. You can change or clear your city in Fullscreen and press **Back** to see the result.

The mailbox count changes immediately at an illustrated stop. Five seconds later, the postcard flies from Santa to the preview. If you open the map during a stop, the wait is about half a second. At departure the card slips into the mailbox and its thumbnail returns. A text-only stop leaves the latest picture in place. You can read your post throughout the journey. Selecting a pin, opening the reader, disabling Android animations or using the accelerated preview skips the flight animation.

| Button | Action |
| --- | --- |
| Left / Right | Start on **Fullscreen** (*Vollbild*). Move left for **Explore map** (*Karte erkunden*) or right for the picture mailbox (*Bildpostkarten*). |
| OK on Explore map | [Move around the map](#explore-above-the-village) while the green panel follows Santa. |
| OK on Fullscreen | Open the [full tracker](#during-the-flight). Back from normal follow mode returns to the preview. |
| OK on the mailbox | Open the newest delivered picture. Before Apia, the mailbox is empty. Press Left or Right to browse and OK to flip a postcard. Back closes the reader. |
| Up from any button | Select the most recently visited city. **Travelogue** (*Besuchte Orte*) appears after the first arrival. Release Up before pressing it again. |
| Left / Right on a pin | Select the previous or next visited city in route order, even where pins overlap. The counter shows your position among the cities reached so far. |
| OK on a pin | Read that city's greeting or picture postcard. OK flips a picture. Back closes the reader and restores the original pin. |
| Down or Back on a pin | Follow the sleigh again and restore the previous button. |
| Down or Back from any button | Return to the same header control. Down again enters the village. |

The purple label shows your selection. The green panel continues to show Santa’s progress. New arrivals extend the list without moving your selection. After 20 seconds without input the camera returns to the sleigh. An open letter pauses the timer. Closing it gives you another 20 seconds.

Try the [Berlin preview](#debug-journey-preview). Select **Travelogue**, press **OK** to open Berlin’s picture, then **Back**, **Left** and **OK** to read the greeting from Poznań (*Posen*).

The embedded section disappears at landing. The zoom buttons in the full tracker keep their usual function.

### Explore above the village

During the flight, open the embedded map and press **Left**, then **OK**. The crosshair starts on the sleigh. The purple label identifies the city under the crosshair. The green panel still shows the live trip.

| Button | Action |
| --- | --- |
| Arrows | Move in any direction. Hold to move faster. East and west wrap across the date line. |
| OK on a stop | Read a delivered postcard or greeting. For the next stop, see the local arrival time until Santa lands. |
| OK on a cluster | A yellow **+** shows the number of additional stops. Select a city with **Up / Down**, then press **OK**. |
| Hold OK, press Menu or press OK over open space | Open the options. Select a zoom level from 1 to 5, **Fullscreen** or **Back to Santa**. Press **OK** to confirm. |
| Back | Close the current letter or menu first. From the free village map, follow the sleigh again with **Explore map** focused. |

Opening **Fullscreen** from these options keeps the same point and zoom. Move or zoom there, then press **Back** while still exploring to bring that view back to the village. If you have resumed following Santa, you return to the village in follow mode. Opening the tracker from the regular **Fullscreen** button still starts on the sleigh.

After 20 seconds of inactivity the village map follows Santa again. The last five seconds appear in the upper right. Reading a letter or using a menu pauses the countdown. Returning to the map gives you another 20 seconds. Moving the map leaves [My location](#my-location-and-arrival-time) unchanged.

### During the flight

| Button | Action |
| --- | --- |
| Left / Right | Start at the previous stop or at the North Pole, then move backward or forward through visited stops. |
| Up / Down | Zoom in or out through five levels. |
| OK | Tap to open options while following the sleigh. Hold OK while a [postcard preview](#postcards) is visible to open it. Read the selected city's card or note. At the North Pole, return to the sleigh. |
| Menu | Open options directly. Read postcards, set your location, open the journal, explore the map, resume following, choose a camera mode, choose a dashboard layout or toggle sound, or return to the village. |
| Back | Close the mailbox or options, resume following after inspection or manual zoom, or return to the village. |
| Home | Suspend the app. When reopened, the clock and map catch up. |

The city panel shows the destination number and country. The upper left clock shows the current date and time at that destination, or UTC at the North Pole. The upper right clock uses the TV time zone.

When inspecting a pin, the upper left clock shows the scheduled arrival in the town's time zone. The arrival row shows that same instant in the TV time zone. The gift and distance totals continue to reflect the journey. The arrow before a city name identifies the next destination. The sleigh itself faces the direction of travel.

The green line shows the part of the current flight already covered and up to 20 recent flights. Gift pins appear at visited stops. Nearby pins are hidden at lower zoom levels, but Left and Right still visit every stop in order. The selected pin stays visible. Its information panel turns purple. The ice floe marks the North Pole.

### Santa Stats

While following the sleigh, press **OK** or **Menu**, choose **Santa Stats** (*Reisedaten*) and press **OK**. Move **Up / Down** and press **OK** to save. **Back** cancels. The TV remembers the layout separately from the camera mode.

| Mode | On the map |
| --- | --- |
| Detailed (*Ausführlich*) | The default sidebar shows the countdown, gifts, distance and previous stop together. If you set [My location](#my-location-and-arrival-time), you also see your precise arrival time. |
| Compact (*Kompakt*) | The city stays on the right of a green strip. On the left, the countdown and the gift count alternate in five-second intervals. The closing seconds always show the countdown. |
| Journey timeline (*Reisechronik*) | See the current or next stop, countdown and gifts above the last three entries. Santa’s updates, facts and delivered mail appear automatically. Your personal arrival panel stays visible if you chose a home city. |
| Off (*Aus*) | Hide both data panels. The map, clocks, pins, mailbox and remote hints remain available. |

In Journey timeline mode the arrow keys still control the map. A city appears in the heading during the flight and its card arrives when Santa lands. To read a card or browse older entries, choose **OK → [Travel journal](#travel-journal)**. Press **Back** from the list to catch up with Santa. At the North Pole before takeoff or while you inspect a pin, the detailed panel takes its place. The timeline returns when you follow the sleigh.

In Compact mode the bottom line estimates arrival at your chosen city in half-hour steps. Under 90 minutes it says Santa is approaching. With ten minutes or less to go, after arrival or without a home city it shows the total distance travelled. Choose Detailed to check the exact time. The North Pole before takeoff and individual pins during inspection use the detailed layout in place of the strip. Return to the flight to resume Compact.

The flight asks Android to keep the screen on for five minutes after it opens or you press a button. After five minutes without input the TV's own settings apply again. Leaving the tracker or landing at the North Pole releases the request. The app never changes the TV's screen timeout.

### Fly around the sleigh

While following Santa, press **OK** and choose **Fly around the sleigh** (*Rundflug um den Schlitten*). If you are browsing stops or exploring, return to the sleigh first.

- Santa greets you with “Ho ho ho!” and the camera makes two half-turns in four seconds. The route keeps advancing. The clocks, place names and dashboard stay upright. The map ends facing north.
- Press **Back** to end the turn and stay on the tracker. An arrow stops the turn and performs its usual action immediately. **OK** reopens the menu.
- The greeting is visible even when muted. With Android animations disabled the map stays still relative to north. You can start a turn with automatic camera movement switched off. The option is available during regular travel, including stops, but is hidden before launch and in the accelerated debug preview.

### Explore the map

During the flight press **OK → Explore map** (*Karte erkunden*). To start at a stop you are inspecting, use **Menu → Explore map**. The sleigh keeps moving while you explore. The top row shows its current or next stop.

| Button | Action |
| --- | --- |
| Arrows | Move the center of the map. Hold to move faster. East and west wrap across the date line. |
| OK over a city | Open its postcard or note. For the next destination, check the scheduled arrival until the mail unlocks. |
| OK over several cities | Choose from the list, nearest first. A **+** and a number show how many other cities are within the ring. |
| Hold OK anywhere, press Menu or tap OK over empty space | Choose one of five zoom levels, choose a camera mode or return to Santa. Zoom keeps the same point in the center. |
| Back | Close the current letter or dialog. From the free map, return to the sleigh and the previous camera setting. |

The ring turns gold over visited stops and the current flight destination. It also finds stops hidden by other pins. The North Pole and later destinations have no selectable mail. For a list of stops in route order, use the [travel journal](#travel-journal).

### Automatic camera

While following the sleigh, press **OK → Automatic camera** (*Automatische Kamera*). From a selected stop or the free map, press **Menu** to find the same setting. Use **Up / Down** and **OK** to save a mode on this TV. **Back** cancels the choice.

| Mode | What you see |
| --- | --- |
| **Off** (*Aus*) | Your zoom stays fixed. You can inspect a stop or explore until you choose to return. |
| **Classic** (*Klassisch*) | The view faces north. It shows the next destination at departure, follows the sleigh and moves closer during the last 15 seconds. |
| **Dynamic** (*Dynamisch*) | On flights of at least one minute the camera also pans, tilts and follows the sleigh from changing angles. Shorter flights stay level. The camera moves in for a closer look at all 600 stops, including those after short flights. |

The default is **Classic**. Upgrading keeps the previous automatic camera setting. An enabled camera becomes **Classic**, a disabled one stays **Off**.

To see the difference, try the [Tokyo preview](#debug-journey-preview). In Dynamic mode the camera faces north again before the final approach. After touchdown the map tilts over two seconds. The sleigh, pins and labels stay upright. The map levels out during the last five seconds at the stop. A [manual turn](#fly-around-the-sleigh) takes priority in all three modes.

A translucent pin marks the next destination when it is in view. A thin line connects a displaced pin to its actual location. On the final flight, look for the translucent ice floe instead. The [travel journal](#travel-journal) can focus the flight target before arrival. The map arrows still browse visited stops only. While following Santa, watch a present land and fade at the same spot as the sleigh moves on. These parcels are decorative. The gift total and mailbox follow the schedule even when animations are off.

- Use the arrows to take control. **Back** starts the return to the sleigh. Press **Back** again to return to the village.
- In **Classic** and **Dynamic**, after 20 seconds without input on the map, the camera returns to the sleigh. A five-second countdown appears at the top right before the return. Move an arrow to keep exploring. Time spent in the mailbox, journal, menus, city picker or another app does not count.
- Returning from a stop or the free map takes two seconds. If Android animations are disabled the camera skips the glide.
- Disabling Android animations also suppresses the automatic zoom, turns, tilt and flying parcels.

### My location and arrival time

1. Before takeoff, press **OK** twice on the North Pole map to open **My location**. While following Santa, press **OK**, **Down**, **OK**. If you are inspecting a stop, press **Back** to follow the sleigh first.
2. Press **OK** to accept the TV time zone suggestion. Move **Down** once for **Choose a city** or twice for [Choose on map](#choose-on-map), then press **OK**. A time zone can cover many cities. The suggestion remains unsaved until confirmed.
3. Pick a country or territory, then a city. **Up / Down** moves one row, **Left / Right** jumps ten and **OK** confirms. **Back** returns one level and preserves your previous choice.
4. Look for the house on the map. Zoom out with **Down** if the city is outside the current view. In Detailed and Journey timeline modes the arrival panel shows the scheduled date and time on your TV, the countdown and the straight-line distance from the sleigh. It stays tied to your city as you inspect other stops. Turning off the dashboard hides the panel.
5. Once the trip has started, the panel changes color within 30 minutes of arrival and again during the visit. The trip and remote focus continue uninterrupted. Once Santa arrives, press **OK** while following him, then **Down** twice and **OK** to open your city's postcard or greeting. **Back** returns to the map.
6. To remove the house and forget the city, open **My location** again and select **Clear selection**. The app only stores the confirmed route ID on this TV. It never requests device location or sends your choice anywhere.

#### Choose on map

Before takeoff or during the flight, open **My location → Choose on map** (*Mein Standort → Auf der Karte auswählen*). The crosshair starts on your saved city or the suggested city at zoom 5. The house identifies the closest of the 600 route cities. Dots show nearby stops, including ones Santa has yet to visit.

1. Tap the **arrows** to move a short distance. Hold to move faster. Check the city, country, distance from the crosshair and scheduled arrival in TV time. The time belongs to that stop. It is an estimate for the surrounding area.
2. To travel farther, press **OK**, move **Down** to **Zoom 1 / 5** and press **OK**. Choose a higher level for small movements. Zooming preserves the point under the crosshair.
3. Press **OK** to open the actions and **OK** again on **Use this city** (*Diesen Ort wählen*) to save. The tracker resumes and shows the distance from Santa to the confirmed city. Its mail unlocks at arrival.
4. **Back** from the actions resumes movement. **Back** from the map returns to **My location** with your previous choice intact.

For example, from Berlin at zoom 5, tap **Left** eleven times. The nearest stop switches to Potsdam. You can check its arrival without saving the change.

### Travel journal

1. While following Santa, press **OK** and choose **Travel journal** (*Reisetagebuch*) to open the **Journey timeline** (*Reisechronik*). From a visited pin, use **Menu** to start at that city. After landing, open the journal from the [journey recap](#journey-recap).
2. The latest updates appear first. On the way to a city, the top row previews the destination. Compare its local arrival time with the time on your TV. The two dates can differ. The counter shows cities visited, excluding messages and facts.
3. Press **Down** for an older entry or **Up** for a newer one. **Right** jumps ten entries down and **Left** jumps ten up. The map follows your selection. New messages leave your selection in place.
4. Press **OK** to read an update from Santa, open a [holiday fact](#holiday-fact-cards) or read a city's [postcard or note](#postcards). A preview becomes readable when Santa arrives. To close an update, press **OK** or **Back**.
5. **Back** from a reader returns to the same entry. Press **Back** again to follow the sleigh or return to the recap.

Look for Santa's first message at takeoff. Others mark his first landing on each continent, each billion gifts delivered, his last stop and his return to the North Pole. If you have [chosen a home city](#my-location-and-arrival-time), look for a greeting on arrival and a heads-up 30 minutes beforehand if Santa is already flying. Changing the city replaces those personal messages. All times and updates come from the offline itinerary.

### Holiday fact cards

1. While following Santa, press **OK**, choose **Did you know?** (*Schon gewusst?*) and press **OK**. The number beside the title counts unlocked countries. Until Santa reaches Auckland, the collection shows where to look for the first card.
2. Press **Right** for an older tradition or **Left** for a newer one. Both directions wrap. A white ring marks the current card. New arrivals leave the story you are reading in place.
3. Use **Down / Up** to scroll longer stories. **Back** returns to the map or the recap. The flight continues while you read.

The first landing in each of 20 countries unlocks one card. On the live map, a four-second preview appears before any postcard. It leaves the controls with you. If you join later, the tracker works out which countries Santa has reached from the offline schedule. The kitchen still offers all 20 traditions throughout the year.

### Postcards

The mailbox counter shows how many illustrated stops Santa has reached. A preview appears beside the map five seconds after an illustrated arrival. If you enter during a stop, the preview appears after a short delay. It flies into the mailbox at departure. The mailbox bounces briefly as the card arrives. A preview never takes focus. It stays hidden while you inspect a stop or read a card.

1. In Fullscreen, look for **Hold OK to open** (*OK halten zum Öffnen*) under the preview. Hold **OK** for about half a second to open that picture. Release the button before pressing it again to flip the card. If Santa leaves as you hold the button, the reader still opens the picture you chose.
2. A short **OK** still opens the menu. Press **OK** twice to open the newest picture. Until the first illustrated arrival in Apia, the collection is empty.
3. Press **Right** for older postcards and **Left** for newer ones. The list wraps at either end. **OK** turns a picture over and back.
4. **Back** returns to the same map view. From the map, use **Left / Right** and **OK** to read any visited city's mail. Stops without pictures open a single-sided note. From a note, the arrows jump to the nearest collected picture in that direction.

On the [embedded village map](#embedded-village-map), select the picture mailbox and press **OK** once as usual. If Android animations are off, a still preview in Fullscreen offers the same shortcut.

The collection follows the journey even when the app is closed. Returning from the village restores all pictures due at that time. At the North Pole an open card closes and the full collection becomes available in the recap.

### Journey recap

At 11:00 UTC on 25 December, Santa lands at the North Pole. If you are watching the flight, the camera pulls back for three seconds and the totals stay on screen for ten more seconds. **OK** keeps the recap open. **Back** skips straight to the village. With no input you return to the village automatically.

If you leave a flight in the background and return after landing, the same timed finale plays. A recap you chose to keep open with **OK** stays open until you leave or the season ends.

From the village, select the red clock under **Happy Holidays!** or open the village menu and select its red clock (*Reiserückblick*). This opens the recap without a timer. It works even on a first visit after landing. The next countdown replaces it at 00:00 UTC on 1 January.

Use **Left / Right** to choose a view and **OK** to open it.

| View | What you can do |
| --- | --- |
| [Travel journal](#travel-journal) | Start with Santa’s return to the North Pole. Press Down to find the last stop announcement and the letter from Pago Pago. Press OK to read any entry. |
| [Postcards](#postcards) | Start with Hilo, the most recent of 190 pictures. OK flips the card. Right moves to older pictures and Left to newer ones. Find the 410 text greetings in the journal or on the map. |
| [Explore map](#explore-the-map) | Move the crosshair with the arrows. Tap OK to open mail or a list of nearby cities. Hold OK anywhere or press Menu to choose a zoom level. A tap over open water also opens zoom. |
| [Did you know?](#holiday-fact-cards) | Start with the United States. Left goes to New Zealand and Right goes to Canada. Back returns to the same button. |

**Back** closes a letter or dialog first, then returns from the journal or map to the recap. From the recap, **Back** returns to the village.

## Debug journey preview

In the village menu, highlight *Optionen* (Options) and hold **OK** for half a second. Choose *Reise simulieren* (Simulate journey) in *Techniktests*. A short press opens the regular options. Simulation exists only in debug builds. No changes are made to the TV clock.

- Choose **−60 s** to watch the last minute in the village or open the red clock to watch from the North Pole. You can also start at takeoff.
- Tokyo and New York begin 30 seconds before arrival. Berlin opens at arrival.
- For the first fact card, select **UTC**, then **24 Dec 10:00 UTC** and **24 Dec 10:37 UTC**. Auckland unlocks ten seconds later. Berlin unlocks card 9, Guatemala City (stop 485) unlocks card 17 and Buffalo (stop 516) completes the collection.
- Open the travel journal at **24 Dec 13:24 UTC** to read the first billion-gift update. At Berlin, look for a fact and postcard at the same time, plus a greeting if you selected Berlin as home.
- **−15 s** before landing tests the pullback, timed totals and return to the village. Repeat and press OK during the totals to stay.
- **×1000** keeps the compact gift counter visible to avoid rapid switching. It compresses the entire journey into 90 seconds, starting at world zoom with sound, automatic zoom and flying parcels suppressed. It stops at landing.
- **UTC** lets you select an hour, then a minute. Left and Right jump five entries. OK confirms.
- **600 destinations** opens a stop picker. Choose a group of 25, then a city to start at its exact arrival second. Left and Right jump five entries. Try stop 1 (Kiritimati), 218 (Berlin) or 600 (Pago Pago).
- **Journey recap** starts in the village just after landing. Use the red clock to open the completed trip. The **1 January −30 s** preset lets you watch the recap expire at the UTC year change.
- Select *Fernsehuhr* (TV clock) to leave the preview. Stopping the debug process also clears it.

## Forschungslabor (Science Lab)

Press Down four times from *Spielen*. The middle card is *Lolli-Flipper*. Left selects *Code-Labor* and Right selects *Bimmelbahnfahrt* from the middle.

| From the station, press Down on | Lab card | OK |
| --- | --- | --- |
| Weihnachtsmann-Selfie | Code-Labor | Start the two picture puzzles and twelve mazes. |
| Wichtelkiste | Lolli-Flipper | Start the timed candy game. |
| Ollie im Meer | Bimmelbahnfahrt | Start the ride. Exiting the ride restores the lab selection. |

Up or Back on a lab card returns to its station card. Down enters the toy workshop.

## Spielzeugwerkstatt (Toy Workshop)

Press Down five times from *Spielen* after a fresh start to select *Wichtel-Express*. Left selects *Geschenkeautomat* and Right selects *Schneeballsturm* from the middle card.

| Button | Action |
| --- | --- |
| OK | Start *Geschenkeautomat* on the left, *Wichtel-Express* in the middle or *Schneeballsturm* on the right. |
| Up or Back on a card | Select the lab card in the same column, including after a horizontal move. |
| Down on any card | Move to the Christmas kitchen in the same column. |

## Weihnachtsküche (Christmas kitchen)

From *Spielen* on a fresh start, press Down six times to select *Übersetzungen*. Left selects *Weihnachtstraditionen aus aller Welt*. Right from the middle selects *In der Weihnachtswerkstatt*.

| Button | Action |
| --- | --- |
| OK on the left card | Open the Holiday Traditions world map. |
| OK on the middle card | Open Translations with Play selected. |
| OK on the right card | Choose one or two players in Build & Bolt. |
| Up or Back on a card | Return to the workshop in the selected column. |
| Down on a card | Move to Reindeer Daycare in the same column. |

## Rentierkindergarten (Reindeer Daycare)

From *Spielen*, press Down seven times. The centre card opens Santa’s Canvas. Left selects Quick Draw and Right from the centre selects Snowbox. Press OK to enter. Up or Back returns to the kitchen in the same column. Down moves to the Greenhouse in the same column.

## Quick Draw

Press OK to begin, then OK on the prompt to start the 30-second clock. The game draws four different prompts from a set of 31. The robot's guesses appear in the speech bubble. Turning on sound also enables speech if an appropriate offline voice is installed.

| Where | Button | Action |
| --- | --- | --- |
| Drawing | Arrows | Move the cursor. Hold to move faster. |
| Drawing | OK | Toggle the pen. Lift it to start a separate stroke. |
| Drawing | Back | Pause the clock. Select Resume, Clear, Restart, Sound or return to Reindeer Daycare. |
| Results | Up, Left / Right, OK | Select a drawing and compare it with the original illustration. Use Left / Right to browse and OK or Back to close the comparison. |
| Results | Down, OK / Back | Choose Play Again or return to the village with Back. |

## Santa's Canvas

| Where | Button | Action |
| --- | --- | --- |
| Categories | Up / Down, OK | Choose pens, stamps, sprays, rollers, shapes, stickers, backgrounds or the eraser. |
| Tools | Arrows, OK | Select a tool or apply a background. Back returns to categories. |
| Drawing | Arrows, OK | Move the cursor. Toggle continuous tools with OK or press once to stamp an item. Back finishes the stroke and returns to the tools. |
| Categories | Left | Open the action column. A Menu key also opens it from the drawing. |
| Actions | Up / Down, OK | Change color, size or rotation, undo, redo, toggle snow, save, clear, toggle sound or exit. Back cancels a picker. |
| Categories | Back | Return to Reindeer Daycare. Confirm before discarding unsaved edits. |

Save writes a JPEG to `Pictures/Weihnachtsdorf` on the TV. This is a flattened picture. To keep editing, stay on the canvas. Saving an identical picture again leaves one copy in the gallery. You can then leave without a warning unless you make further changes.

## Snowbox

| Where | Button | Action |
| --- | --- | --- |
| Palette | Left / Right, OK | Pick a cube, tree, gift, snowman, arch, sphere, pyramid or prism. |
| Placement | Arrows, OK | Move the preview, then drop the object. Back cancels. |
| Palette | Up | Select an existing piece with Left / Right and press OK. |
| Edit | Arrows, OK | Move, turn, recolor, resize or delete a piece. Confirm changes with OK. Back leaves the current step. |
| Palette | Down | Choose Camera, Zoom or GIF. Use the arrows and OK to adjust the view. GIF saves a rotating view in `Pictures/Weihnachtsdorf`. |
| Palette | Back | Pause, resume, start over, change sound or return to the same village card. |

If you leave with unsaved changes, **Cancel** is selected first. Press **OK** to stay or choose **Confirm** to discard the scene. When Android restores an interrupted scene, choose **Resume** to continue. Start a new GIF export yourself if one was interrupted.

## Gewächshaus (Greenhouse)

From *Spielen*, press Down eight times. The centre card opens Santa Search. Choose Left for Elf Jetpack or Right for Penguin Dash. From any card, Up or Back returns to Reindeer Daycare in the same column. Down moves to Gift Wrapping in the same column.

## Elf Jetpack

Press OK to start. You have 60 seconds on the clock. Each of the ten stages lasts 21 seconds. Fly through gifts, balls and sweets to score. Clocks add five or ten seconds. Avoid hazards that reduce your score and remaining time.

| Button | Action |
| --- | --- |
| Arrows | Tap for a small correction. Hold to fly and release to slow down. Pickups are automatic. |
| OK or Back during flight | Pause. Use Up / Down and OK to resume, restart, change sound or return to the Greenhouse. |
| Back on the start screen | Return to the left card. |
| Results | Choose another flight or return to the village. |

## Santa Search

Choose the museum, lab, mountains or beach with the arrows and OK. Each scene hides Santa, a penguin, a gingerbread man, a reindeer, Pegman and Mrs Claus. Find them in any order. There is no timer.

| Where | Button | Action |
| --- | --- | --- |
| Search | Arrows | Move the magnifying glass. The view pans near the edges when zoomed. |
| Search | OK | Check the spot under the cursor. Hold OK to cycle through zoom levels from 1× to 4×. |
| Search | Back | Open the tools. Press Back again to resume. |
| Tools | Up / Down | Choose zoom, a hint, restart, scene selection, sound, return to the Greenhouse or resume. |
| Zoom | Left / Right, OK | Adjust the magnification and return to the picture. |
| Hint | Left / Right, OK | Choose a missing character. The view moves to the surrounding area at 2× zoom. |
| Six figures found | Arrows, OK | Play again, choose another picture or return to the Greenhouse. Back opens scene selection. |

## Penguin Dash

Press OK to start. The clock counts up. Each gift earns 10 points and each move to the next course earns 50. Falling in the water adds 20 seconds and returns the penguin to the beginning of that course.

| Button | Action |
| --- | --- |
| Arrows | Hold to accelerate. Release to glide and press the opposite direction to brake. Moving platforms carry the penguin. |
| OK or Back while skating | Pause. Use Up / Down and OK to resume, restart, change sound or return to the Greenhouse. |
| Back on the start screen | Return to the right card. |
| Results | Play again or return to the Greenhouse. |

## Geschenkepackerei (Gift Wrapping)

From *Spielen*, press Down nine times to reach Season of Giving. Choose Left for Elf Ski or Right for Reindeer Racer. Up or Back goes to the Greenhouse in the same column. Down goes to the same column in the Christmas Disco.

## Elf Ski

Press OK or Down to start. Tap Left or Right to change direction slightly. Hold to turn across the slope and slow down. Release to keep the current heading. Hold Down to face downhill again. Presents add 25 points each. Distance also scores. Hitting a tree above half speed ends the run after the snowball animation.

OK or Back during a run opens the pause menu. Use the arrows and OK to resume, restart, change sound or return to Gift Wrapping. After a crash, choose another run or return. Back from the title or results goes straight to the village.

## Season of Giving

| Where | Controls |
| --- | --- |
| Gallery | Left and Right cycle through five ornaments. OK opens the selected design. Back leaves. Confirm before discarding unsaved drawings. |
| Drawing | Arrows move the crayon. OK starts or ends a stroke. Back stops drawing and opens the crayon tray. |
| Crayons | Choose one of ten colors, a random rainbow color per stroke or the eraser. OK returns to drawing. Move above or below the tray for four widths, then choose with Left, Right and OK. |
| Actions | Move past either side of the crayon tray or press Menu while drawing. Up and Down select an action. On the first row, Left and Right change the ornament. OK resumes drawing. |
| Information | Scroll with the arrows. OK or Back closes the text. |
| Save | Select Save and press OK to store the current ornament as a PNG in `Pictures/Weihnachtsdorf`. Save each ornament separately. Saving an exact duplicate counts as saving only that ornament. |
| Reset | Confirm to clear only the current ornament. Back cancels. |
| Return | Back from the crayons or actions shows the gallery. The drawings remain available during this visit. |

## Reindeer Racer

Press OK, then tap Up once to keep accelerating. Left and Right turn the reindeer. The sleigh follows on flexible reins. Down disengages acceleration and brakes. Press Up to accelerate again. Watch the green arrow for the throttle state and the side bar for speed.

The countdown starts when the sleigh crosses the starting line. Collect gifts and reach all ten checkpoints before time runs out. OK or Back opens the pause menu for resume, restart, sound and return. Back from the title or result returns to Gift Wrapping.

## Weihnachts-Disco (Christmas Disco)

From *Spielen*, press Down ten times. Elf Jamband is in the middle, Code Boogie on the left and Wrap Battle on the right. Choose a card with Left or Right and press OK. Up or Back returns to Gift Wrapping in the same column. Down moves to the same column in the Reindeer Gym.

## Code Boogie

| Where | Controls |
| --- | --- |
| Mode | Choose Dance Class or Freestyle with the arrows and OK. Back leaves. |
| Dance Class | Watch the teacher. OK skips the demonstration. Match the steps to advance through nine lessons. |
| Editor | Left and Right switch between the blocks and the dance sequence. Up and Down select a block or row. OK inserts a block or opens its actions. |
| Repeat | Set the repetition count with the arrows and OK. Place the steps to repeat inside the group. Back cancels editing. |
| Start | Press Down from the last block on the left or the final **+ Insert** row in the sequence. Right from any sequence row is a shortcut. Press OK to dance or Up to return to the same selection. In Freestyle, use up to 32 steps after expanding repeats. |
| Pause | Back opens the options. Use the arrows and OK to continue, restart, change sound, choose a mode or return to the Disco. |

## Elf Jamband

Choose one of ten instruments with Left and Right. OK previews it and picks it up. Choose one of the six stage spots with the arrows and press OK to place the musician. The front spot plays the alternate part. Changes take effect on the next bar.

Select a musician with OK to move it. OK on an occupied spot swaps the musicians. To remove an instrument, carry it down to the tray and press OK. Back cancels a move. The controls to the left of the tray shuffle the band and toggle sound. Back when empty-handed opens the pause menu. Reset clears the stage. Reopening the activity restores your lineup on this TV.

## Wrap Battle

Start with OK. As the notes reach the target line, press the matching D-pad arrow. Hold it for a long note and release at the end of the tail. For **two arrows at once**, press **OK once**. This applies to all 15 pairs in the last two stages. The four music tracks run at 80, 87, 110 and 140 beats per minute. Accurate hits fill the power meter for Mega mode.

Back pauses play. Choose with Up and Down and confirm with OK. Restart returns to the first stage. Back from the title or results returns to the Disco.

## Rentier-Turnhalle (Reindeer Gym)

Move down eleven times from *Spielen* to reach *Schwebender Wichtel*. Use Left or Right to switch cards and OK to open one. Up or Back returns to the Disco in the same column. Down opens the village finale.

In all three games, press OK on the title screen to start. Back opens the pause menu during play, except when carrying a country. Choose resume, restart, sound or return to the Gym with the arrows and OK. Back at the title or results returns to the same card.

## Map Quiz

Select an outline with the arrows. OK picks it up. Tap a direction for a small step or hold it to move faster. Press OK to drop the piece. It locks into place when the outline fits the target. Back while carrying cancels the move. A second Back pauses. In the last round, a country's apparent size and shape change as it moves north or south.

## Elf Glider

Hold an arrow to steer. Release it and tap OK to drop a gift into a chimney. The glider keeps moving briefly, so you can switch between steering and dropping on remotes that send only one key at a time. Hold OK for another drop every half second. Aim slightly ahead to allow for the release delay and fall. Collect clocks to extend the flight and avoid obstacles as the town speeds up.

## Reindeer Runner

The reindeer runs automatically. Press Up or OK to jump. Release and press again while airborne for a second jump. Hold Down on the ground to slide under an obstacle or press Down in the air to descend faster. Collect gifts and treats for points. Clocks extend the race and magnets draw in collectibles.

## Dorfabschluss (Village finale)

Press Down twelve times from *Spielen* on a fresh launch. From the Gym, the left and middle cards lead to *Schneeball-Spiel*. The right card leads to *Bescherung*. Left and Right switch games. Up or Back restores the Gym column you came from. After a horizontal change, it selects the corresponding outer column.

Press **Down** from *Schneeball-Spiel* to select [Meine Bilder](#my-pictures) or from *Bescherung* to select [Meine Rekorde](#my-records). Switch cards with **Left / Right**. **Up** or **Back** returns to the game above. Press **Down** once more for *Zum Dorfanfang*. **OK** returns to *Spielen* and **Up** restores the selected picture or records card.

In either game, press OK on the title screen to start. During play, press Back to pause. Use the arrows and OK to resume, restart, change sound or return to the finale. Back on the title or results screen returns to the same card.

## Snow Dodgeball

Your three elves collect snowballs automatically. The dots on the right show how many are ready. Press Up to target the opposing team or Down to select your own. Left and Right cycle through the elves in their current screen order. The ring follows the chosen elf. Press OK to throw at an opponent's current position or to make a teammate dodge. There is no need to hold two buttons at once.

Five hits decide the round. Win to advance through three levels. The results show hits taken, balls thrown and accuracy.

## Present Drop

Hold Left or Right to move the elf and release to stop. Tap OK or Down to drop one gift. Release and press again after half a second for another. Lead the moving chimneys to allow for the fall. Narrow chimneys pay double, and every additional hit in the same chimney doubles its value. Every successful delivery adds one second to the initial minute. Try to last through ten increasingly fast levels.

## Holiday Traditions

*Weihnachtstraditionen aus aller Welt* opens with the United States selected. The larger pin with a white ring shows the current country. The map and all 20 illustrated stories work offline. To change the sound, use the village sound button before opening the map.

| Button | On the world map | While reading |
| --- | --- | --- |
| Arrows | Move to a nearby pin in that direction. If there is no pin ahead, the selection stays put. | Left and Right step through the countries in the original reading order and wrap at either end. Up and Down scroll a long story three lines at a time. |
| OK | Open the selected country. | Return to the map with the last country selected. |
| Back | Return to the same kitchen card. | Return to the map with the last country selected. |

## Translations

From *Spielen*, press Down six times and OK to open *Übersetzungen*. The left panel starts in the app language if supported, otherwise English. The right panel starts in a different, randomly chosen language. Compare the four original expressions in any of the 25 choices, including *Elfisch*. These choices last for this visit.

| Where | Button | Action |
| --- | --- | --- |
| Play | Left / Right | Move to the previous or next expression. Both panels change together and wrap at either end. |
| Play | OK | Hear the right panel. An explicit request works with village music off. A new selection interrupts the previous reading. |
| Play | Up | Focus the target language on the right. |
| Upper row | Left / Right | Move between source language, target language and shuffle (*Zufall*). |
| Upper row | OK | Open a language list or shuffle both the expression and target language. Shuffle keeps the source and avoids repeating the previous target or phrase. |
| Upper row | Down | Return to Play. |
| Language list | Up / Down | Move by one language, wrapping at either end. |
| Language list | Left / Right | Jump five entries, stopping at the first or last language. |
| Language list | OK / Back | Confirm or cancel and return to the selector. |
| Outside a list | Back | Return to the middle kitchen card. |

Elvish uses pictograms and four local recordings. Other languages use installed offline voices. If a voice is unavailable, you can still compare the written forms, switch languages or choose Elvish.

## Build & Bolt

From *Spielen*, press Down six times, Right and OK to open *In der Weihnachtswerkstatt*. A single TV remote controls the entire solo game. In a local race, the blue elf belongs to the first device and the pink elf to the second. Both players see the same board.

| Where | Button | Action |
| --- | --- | --- |
| Player selection | Left / Right, OK | Select one or two elves. The device that confirms plays blue. Back returns to the kitchen. |
| Second player | OK or gamepad A | Join on a different device. Another press on the first remote leaves the prompt open. Back cancels. |
| Instructions and countdown | OK | Start the round, then optionally skip the recipe and countdown. |
| Workshop | D-pad or stick | Tap to step or hold to walk. Use moving platforms to cross pits. Ice changes stopping distance. Penguins and the other elf can push you. |
| Beside a table | OK or A | Pick up one part. Collect each different part once, in any order. The completed toy appears above the elf. |
| Beside your open box | OK or A | Deliver the toy and earn one point. The box closes. Take the next toy to another box of your color. |
| During a round | Back or Play/Pause | Pause. Use the arrows and OK to resume, restart from level one, switch game sound or return to the same kitchen card. Back resumes. |
| Scoreboard | OK / Back | Continue or return to the kitchen. After level ten, OK opens player selection. |

The round ends when time runs out or one elf fills all their boxes. Falling costs the carried parts. Delivered toys count across all ten rounds. If a controller disconnects, press OK or A on its replacement and resume from pause. Controllers that Android reports as one device cannot play against each other.

## Schneeballsturm (Snowball Storm)

From *Play*, press Down five times, Right, then OK. Quick Mode (*Schnellspiel*) has 25 elves and a smaller island. Arena Mode (*Arena*) has 100 elves. The total includes you and elves that will arrive during the round. Both games run offline against bots.

| Button | Action |
| --- | --- |
| Left or Right, then OK | Choose a mode and start. Back returns to the workshop. |
| OK during the opening animation | Skip to the parachute descent. Find the red ring on the ice. |
| D-pad | Tap to take a step or hold to keep walking. The arrow shows the next throw direction. The elf follows the hexes around obstacles. |
| OK after landing | Throw one snowball along the arrow, even after releasing the D-pad. Holding OK does not repeat the throw. |
| Back, Menu or Play/Pause | Pause. Use the D-pad and OK to resume, restart this mode, toggle sound or return to the workshop. Back resumes. Home stays with Android. |
| End of a round | Choose another match in the same mode, change modes or return to the workshop. Back returns to the selected card. |

Avoid incoming snowballs and leave shaking ice before it sinks. Walk over a wrapped gift for three large snowballs. You can carry one spare pack. A green shield gift protects you from snowballs for three seconds. Another shield renews the timer. The shield cannot save you from sinking. *Iced* counts other elves eliminated while you were still in play, including those hit by bots. Be the last elf left to win.

## Wichtel-Express (Elf Express)

From *Play*, press Down five times and OK. Use the D-pad to select one of six elves. Press OK or move Down from the bottom row to focus *Start the shift* (*Schicht beginnen*).

- **Before a shift**, press OK on *Start the shift* to begin. Down highlights *Back · Toy workshop* (*Zurück zur Werkstatt*). Up returns to the start button and another Up restores the selected elf.
- **After a win or loss**, *Play again* (*Noch einmal*) has focus. Down highlights *Back · Toy workshop*. Up returns to *Play again*. Press OK there to choose an elf for a new shift.
- **On either screen**, press Back or confirm *Back · Toy workshop* with OK to leave the game. The village keeps the *Elf Express* card selected.

The tutorial starts with two toys on different floors. To skip it, press Back, move down to *Skip tutorial* and press OK.

| Control | Action |
| --- | --- |
| Left | Run to the belt. The elf catches a toy as it reaches the edge and can hold two toys at once. |
| Up or Down | Walk to the ladder and climb one floor. Press again to go farther. You can choose a side while climbing. |
| Right | Run to the chute. Toys matching its icon go to the wrapper. If neither matches, the oldest goes to recycling. The tutorial prevents wrong drops. |
| OK | Reach for a toy early or deliver by hand near the ladder or chute. Confirm instructions and play again after the shift. |
| Back or Menu during a shift | Pause. Use Up, Down and OK to resume, restart the shift, change sound, skip the tutorial when available or return to the workshop. Back resumes. |
| Home | Leave the app through Android TV. Gameplay pauses when the app loses focus. |

Each full sleigh unlocks the next round. The second round opens three more floors. From the third round on, each chute has two toy icons. A snowball turns your elf into a snowman for 2.5 seconds of movement at half speed. A gust can speed up a belt. Ten recycled toys in one round end the shift. Load a sleigh without recycling any toys to earn a star.

## Geschenkeautomat (Present Bounce)

Guide each gift from the pipe into the red sack. On level one, press OK to pick up the conveyor. Place its left end under the pipe with the right end pointing towards the sack. Press OK to put it down. Press Up to select the green arrow and OK to drop a gift. You can try again without rebuilding the level.

| State | Controls |
| --- | --- |
| Choosing a tool | Left and Right cycle through available tools, placed parts and the drop button. Up jumps to the button. Down advances to the next item. OK picks up a new part or opens the selected part’s actions. |
| Moving | Tap an arrow for a fine step or hold to accelerate. OK places the part. Red indicates a blocked location. Back cancels the edit and preserves the previous layout. |
| Editing a placed part | Select *Verschieben* to move it or *Drehen* to rotate it. Left and Right adjust the angle by one degree per tap. Confirm with OK or cancel with Back. On a conveyor, *Richtung wechseln* reverses the belt. |
| Dropping a gift | OK on the green arrow replaces any gift still in flight. Editing a part also clears the current throw. Hitting the inside of the sack advances the level. |
| Pause | Back outside an edit or the Menu button opens the pause menu. Resume, retry this level, restart the game, toggle sound or return to the workshop. Home remains a system action. |
| After level ten | Play again or return to the workshop. The village keeps the left card selected. |

The clock counts up. Quicker solutions earn more points. There is no time limit. Levels 7–10 use square gifts, which slide and tumble differently from round ones.

## Lolli-Flipper (Gumball)

From *Spielen*, press Down four times and OK to open *Gumball Tilt* in the middle of the science lab. The first candy drops automatically. Guide it down the candy canes into the funnel in the middle.

On the first board, tilt right to reach the second cane, then left to reach the last one. Release or tilt right as the candy approaches the funnel. If you miss, watch the same outlet for another chance. The clock keeps running.

| Button | Action |
| --- | --- |
| Hold Left or Right | Tilt the board up to nine degrees. Short taps make small corrections. |
| Release | Return the board to horizontal. The candies keep rolling. |
| OK, Back, Menu or Play/Pause | Pause the action and the clock. Back resumes from the pause menu. |
| Arrows and OK while paused | Resume, restart from level one or toggle sound for this session. To leave, press Down three times from *Weiterspielen* and OK on *Zurück zum Labor*. |
| Home | Leave the app. A suspended round reopens paused. |
| After the round | Press OK to play again. To return to the middle card in the lab, press Back or select *Zurück zum Labor* with Down and OK. |

You start with 60 seconds. Each yellow light turns green when you catch a candy. Turn all the lights green to advance and earn 20 more seconds. A catch earns 50 points times the level number, minus 50 for each previous miss of that candy, with a minimum of 50. The round ends when the clock runs out or you clear level 17.

## Code-Labor (Code Lab)

From *Spielen*, press Down four times, Left, then OK. Complete two picture puzzles, then guide the elf to the gift in twelve mazes. The yellow outline shows what OK will select.

1. In the **first puzzle**, press OK to pick up the first piece, Down to choose the lower slot and OK to place it. The next piece is already selected. Press OK twice to put it in the remaining slot. Select *Nächste Aufgabe* to try the three-piece puzzle.
2. In the **first maze**, one move is already in place. Press OK to add a second move, Right to enter the program and Down from the final insertion point to reach *Start*. Press OK to run. If you stop a run, your blocks stay in place.

| Where | Remote controls |
| --- | --- |
| Picture puzzle | Choose a piece with Up or Down, press OK to pick it up, choose a slot with Up or Down and press OK to drop. Pick up a placed piece and drop it on another to swap them. Back cancels the pickup. |
| Toolbox on the left | Up and Down select a block. OK inserts it at the blue line or opens its settings. Right moves into the program. |
| Program | Use Up and Down to select a block or an insertion point. Press Left to return to the toolbox or Right to reach *Start*. OK on an empty row opens the toolbox there. |
| Existing block | OK opens the available actions. Choose *Bearbeiten* to edit, *Verschieben* to move a block with its contents, *Davor einfügen* to insert before it or *Löschen* to remove it. Select the destination with Up or Down and confirm with OK. The first maze has a fixed starter block. |
| Move, loop or jump settings | Left and Right set a direction, a repeat count of 2–6 or a jump over 1–3 squares. For jumps, use Up and Down to switch between distance and direction. The elf lands one square beyond the skipped squares. OK confirms and Back cancels. |
| Inside a loop | Adding a loop places the insertion point inside it. Add commands, press Right to enter the program, move Down to the next outer row and press Left to continue outside the loop. |
| Start | Press Down from the last tool or the final insertion point, or Right from any program row. Holding Down stays on *Start*. Up returns to the previous selection. OK runs the program. A Play or Play/Pause key also works from the editor. OK or Back stops a run and keeps the blocks. |
| Result | OK continues or retries. Some successful solutions also offer a second try with fewer blocks. Back lets you try again. *Fertigstellen* returns to the village. |

Back first cancels a pending action. From the puzzle tray or editor, Back opens the game menu. You can resume, restart the current task or toggle sound for this session. To leave, press Down three times and OK on *Zurück zum Labor*. Opening Code Lab again starts at the first puzzle.

## Bimmelbahnfahrt (Railroad)

Start *Railroad Ride* from the menu or the right card in the science lab (Down four times, Right, OK from *Spielen*).

Look for the ring around an elf and press OK to throw your first gift. The 60-second clock starts when the gift arrives. Each elf you reach earns you 100 points. Deliver to all 20 for a perfect score of 2,000.

| Button | Action |
| --- | --- |
| OK during the ride | Throw a gift at the marked elf. The ring automatically moves to the nearest available elf. You can play the whole ride with OK alone. |
| D-pad | Choose another visible elf. The ring skips elves who already have a gift or have one on the way. If the ring disappears, wait for another elf to come into view. |
| Home | Return to Android TV. Reopen the suspended task to resume from pause with the same time, score and sound setting. Closing the task ends the ride. |
| Back, Menu or Play/Pause | Pause the ride and the clock. Back resumes. |
| Up or Down, then OK while paused | Resume, restart, toggle sound or choose *Zum Dorf* to leave. To exit quickly, press Up once from *Weiterspielen*, then OK. |
| After the ride | Press OK on *Noch einmal* to play again. To leave, press Back or select *Zum Dorf* with Down and OK. |

The ride inherits the village sound setting. Changes in the pause menu last for this session. Leaving the app pauses the ride. The renderer uses OpenGL ES 3.0 with simplified lighting and a TV-specific targeting ring.

## Wichtelkiste (Elf Maker)

From *Spielen*, press Down three times and OK. A dark blue ring shows the selected control. Choose a category to design your elf, or try a random outfit first.

From the top row of categories, press Up twice and OK on *Zufallswichtel*. Each press of OK creates another elf. When you like one, press Down and OK to preview the portrait.

| Button | Action |
| --- | --- |
| D-pad, then OK on a category | Choose one of eight categories. Open colors or go directly to background thumbnails. |
| D-pad in the palette | Preview colors. OK moves to the variants or, for the suit, back to categories. |
| Left or Right on a variant | Try the item. Hold to keep scrolling. OK returns to categories. |
| Up from the top category row or Menu | Select the camera (*Foto machen*). Up again selects the random elf. |
| Right from the camera | Press OK on *Tanzen* to see your elf dance. Press Right again to reach the sound switch. |
| OK on the camera | Open the preview with *Auf dem TV speichern* selected. Press OK to save a PNG. To keep editing, press Back or select *Weiter gestalten* with Right and OK. |
| Back in the editor | Return to the categories. Back from the categories returns to the middle station card. |

Drafts stay in app storage. Sound changes last for this session. Saving writes a 640 × 1,000 PNG to `Pictures/Weihnachtsdorf`. Gallery availability depends on the TV. The editor uses neither a physical camera nor a sharing service.

## Weihnachtsmann-Selfie (Santa Selfie)

From *Spielen*, press Down three times, Left, then OK. Try trimming Santa's beard first. Press OK to pick up the clippers, move the ring over the beard, then press OK again to switch them on. Move the ring to cut a path. Press Back to put the clippers down.

| Button | Action |
| --- | --- |
| D-pad, then OK in the tray | Pick up a tool. Up from the first row reaches *Frisur* and *Deko*. Left at the left edge switches tabs. |
| D-pad on the face | Tap for a small adjustment or hold for a continuous stroke. You can also reach the forelock and sideburns. |
| OK with a tool | Switch the tool on or off. Yellow means active. Use *Haarwuchs* to grow hair back or *Reinigung* to remove color, patterns and decorations. |
| OK with a decoration | Place one item at the ring. A red ring means the position is outside the hair. |
| Rainbow spray | Use the D-pad to select a color. Press OK to confirm, then OK to spray. The editor holds up to twelve custom colors. |
| Back | Put the tool down. Back from the actions or tabs returns to the tray. Back from the tray returns to the left station card. |
| Menu or Right beyond the tray | Open the actions. Without a Menu button, move past the right edge of the first tool row to reach *Selfie*. Use Up and Down to select beard pulling, sound or reset. |
| OK on *Selfie* | Preview the portrait. Press Right to select *Lokal speichern*, then OK to save a 1,080 × 1,080 PNG in `Pictures/Weihnachtsdorf`. Back closes the preview without saving a picture. |
| OK on *Zurücksetzen* | Right and OK confirm the reset. |

Losing focus pauses the editor and turns the tool off. Sound starts with the village setting and can be changed independently. Drafts are local. Export renders the portrait without controls, camera access or an upload. Web sharing links are unsupported.

## Ollie im Meer (Ollie Under the Sea)

From *Spielen*, press Down three times, Right, then OK. Each visit opens the cover. **Press Right to start reading.** OK on the cover lets you play with the water. Move the ring with the D-pad, then press OK or Back to return to the book.

| Button | Action |
| --- | --- |
| Left or Right | Turn a page. Left stops at the cover. Right after *Ende* returns to the cover. |
| Down while reading | Open the page selector. Use Left or Right to choose one of 22 pages, OK to open it or Back to keep your current page. |
| Up | Toggle music for this visit. The initial setting comes from the village. |
| Tap OK while reading | Make ripples on the cover, pages 7–19 and the last page. On other pages OK advances the story. |
| Hold OK while reading or press Menu | Show help and the current page number. Press OK or Back to dismiss it and keep reading. |
| Back while reading | Return to the right station card. If the page selector or water play is active, press Back once to close it and again to leave. |

The story uses all 22 desktop illustrations. Text appears one paragraph at a time. Page 20 introduces the lullaby. Turning back to page 18 restores the first track. Page 19 keeps the previous music. Text wrapping, ripples and transition timing may differ from the browser version.
