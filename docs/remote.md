# Using the TV remote

[Project overview](../README.md) · [Architecture](architecture.md) · [Licenses](../LICENSES.md)

Christmas Village TV works with a D-pad, OK and Back. The examples below use the German interface, where the title is *Auf den Spuren des Weihnachtsmanns* and *Spielen* means *Play*. The controls work the same way in [all 46 variants](translations.md).

## Change the language

1. From *Play*, press Up and OK on the menu icon. A dedicated Menu key also works in the village.
2. Select the first entry, *Language* (*Sprache · Language* in German). Each language appears under its own name.
3. Press Up or Down to move one row. Left and Right jump five rows. OK saves the selection locally and returns to the village. Back dismisses the picker without changing the saved setting.
4. To follow the TV again, select the first row, *Use TV language* (*Fernsehsprache verwenden*). It shows which language will be used. An unsupported TV language selects English.

If you selected an unfamiliar language, open the first menu entry and press Left repeatedly to reach the top. English and German are the next two rows.

## Village

Start on *Spielen*. The focus outline tells you what OK will open. On a fresh launch, the middle column is selected. The first ten sections show three cards each. The finale has two. Left and Right change the selected card without scrolling. Vertical movement and menu jumps preserve the column. The middle column enters the finale on the left.

| Section | Left | Middle | Right |
| --- | --- | --- | --- |
| Weihnachtskino | Knipst die Lichter aus! | Christklotz | Pinguin-Passwortschutz |
| Wichtelbahnhof | Weihnachtsmann-Selfie | Wichtelkiste | Ollie im Meer |
| Forschungslabor | Code-Labor | Lolli-Flipper | Bimmelbahnfahrt |
| Spielzeugwerkstatt | Geschenkeautomat | Wichtel-Express | Schneeballsturm |
| Weihnachtsküche | Weihnachtstraditionen aus aller Welt | Übersetzungen | In der Weihnachtswerkstatt |
| Rentierkindergarten | Flugs gezeichnet | Die Leinwand des Weihnachtsmanns | Schneebox |
| Gewächshaus | Wichtel-Jetpack | Such den Weihnachtsmann | Pinguin gib Acht |
| Geschenkepackerei | Wichtel auf der Piste | Zeit des Gebens | Rentierrennen |
| Weihnachts-Disco | Code-Boogie | Wichtel-Wunschkonzert | Verpackungskünstler |
| Rentier-Turnhalle | Kartenquiz | Schwebender Wichtel | Rasendes Rentier |
| Dorfabschluss | Schneeball-Spiel | — | Bescherung |

| Button | Action |
| --- | --- |
| OK on *Spielen* | Start Bimmelbahnfahrt. |
| Down | Move through the cinema, station, science lab, toy workshop, Christmas kitchen, Reindeer Daycare, Greenhouse, Gift Wrapping, Christmas Disco, Reindeer Gym and village finale. The return button is below the finale. |
| Up | Move to the previous section in the selected column. From *Spielen*, go up to *Menü*. Right selects sound and then the countdown. |
| Left or Right | Move between adjacent cards. The focus stops at the outer edges. At the entrance, Left reaches *Leitfaden für Familien* and Right reaches the featured card. |
| OK on the speaker | Toggle village sound. Sound starts muted and the app remembers the choice locally. |
| OK on the countdown | Show the scheduled departure in the TV's time zone or reopen the tracker during the flight. |
| OK on a poster | Open the local playback notice. Back returns to the selected poster. |
| Menu | Open the village menu for language, navigation, help, *Techniktests* and *Quellen und Lizenzen*. |
| Back | Dismiss a dialog or move up one section. Back from *Spielen* exits the village. |
| Home | Return to Android. The village pauses audio and animation in the background. |

The left station card opens the salon, the middle card opens the elf editor and the right card opens the book.

## Offline Santa Tracker

From 24 December at 10:00 UTC until 25 December at 11:00 UTC, the tracker follows the same 600-stop schedule every year. If a game is running at departure, finish or leave the game first. During travel, use the village menu or the red clock (*Weihnachtsmann orten*) to return to the map.

| Button | Action |
| --- | --- |
| Left / Right | Start at the previous stop or at the North Pole, then move backward or forward through visited stops. |
| Up / Down | Zoom in or out through five levels. |
| OK | Open options while following the sleigh. Read the selected city's card or note. At the North Pole, return to the sleigh. |
| Menu | Open options directly. Read postcards, resume following, toggle the dashboard or sound, or return to the village. |
| Back | Close the mailbox or options, leave inspection or return to the village. |
| Home | Suspend the app. When reopened, the clock and map catch up. |

The city panel shows the destination number and country. The upper left clock shows the current date and time at that destination. The upper right clock uses the TV time zone. At the North Pole the center clock uses UTC.

When inspecting a pin, the upper left clock shows the scheduled arrival in the town's time zone. The arrival row shows that same instant in the TV time zone. The gift and distance totals continue to reflect the journey. The arrow before a city name identifies the next destination. The sleigh itself faces the direction of travel.

The green line shows the part of the current flight already covered and up to 20 recent flights. Gift pins appear at visited stops. Nearby pins are hidden at lower zoom levels, but Left and Right still visit every stop in order. The selected pin stays visible. Its information panel turns purple. The ice floe marks the North Pole.

### Postcards

The mailbox counter shows how many illustrated stops Santa has reached. A preview appears beside the map five seconds after an illustrated arrival. If you enter during a stop, the preview appears after a short delay. It flies into the mailbox at departure. A preview never takes focus. It stays hidden while you inspect a stop or read a card.

1. While following the sleigh, press **OK** twice to open the newest picture. Until the first illustrated arrival in Apia, the collection is empty.
2. Press **Right** for older postcards and **Left** for newer ones. The list wraps at either end. **OK** turns a picture over and back.
3. **Back** returns to the same map view. From the map, use **Left / Right** and **OK** to read any visited city's mail. Stops without pictures open a single-sided note. From a note, the arrows jump to the nearest collected picture in that direction.

The collection follows the journey even when the app is closed. Returning from the village restores all pictures due at that time. The mailbox closes when the sleigh returns to the pole.

## Debug journey preview

In the village menu, select *Techniktests → Reise simulieren* (Technical tests → Simulate journey). This menu exists only in debug builds. No changes are made to the TV clock.

- Choose **−60 s** for the last minute of the countdown, or start at takeoff.
- Tokyo and New York begin 30 seconds before arrival. Berlin opens at arrival.
- **−15 s** before landing tests the automatic return to the village.
- **×1000** compresses the entire journey into 90 seconds, starting at world zoom with sound suppressed. It stops at landing.
- **UTC** lets you select an hour, then a minute. Left and Right jump five entries. OK confirms.
- **600 destinations** opens a stop picker. Choose a group of 25, then a city to start at its exact arrival second. Left and Right jump five entries. Try stop 1 (Kiritimati), 218 (Berlin) or 600 (Pago Pago).
- Select *Fernsehuhr* (TV clock) to leave the preview. Stopping the debug process also clears it.

## Forschungslabor (Science Lab)

Press Down three times from *Spielen* or choose *Forschungslabor* from the village menu. The middle card is *Lolli-Flipper*. Left selects *Code-Labor* and Right selects *Bimmelbahnfahrt* from the middle.

| From the station, press Down on | Lab card | OK |
| --- | --- | --- |
| Weihnachtsmann-Selfie | Code-Labor | Start the two picture puzzles and twelve mazes. |
| Wichtelkiste | Lolli-Flipper | Start the timed candy game. |
| Ollie im Meer | Bimmelbahnfahrt | Start the ride. Exiting the ride restores the lab selection. |

Up or Back on a lab card returns to its station card. Down enters the toy workshop.

## Spielzeugwerkstatt (Toy Workshop)

Press Down four times from *Spielen* after a fresh start to select *Wichtel-Express*. Left selects *Geschenkeautomat* and Right selects *Schneeballsturm* from the middle card.

| Button | Action |
| --- | --- |
| OK | Start *Geschenkeautomat* on the left, *Wichtel-Express* in the middle or *Schneeballsturm* on the right. |
| Up or Back on a card | Select the lab card in the same column, including after a horizontal move. |
| Down on any card | Move to the Christmas kitchen in the same column. |

## Weihnachtsküche (Christmas kitchen)

From *Spielen* on a fresh start, press Down five times to select *Übersetzungen*. Left selects *Weihnachtstraditionen aus aller Welt*. Right from the middle selects *In der Weihnachtswerkstatt*. The menu also lists the kitchen and all three cards.

| Button | Action |
| --- | --- |
| OK on the left card | Open the Holiday Traditions world map. |
| OK on the middle card | Open Translations with Play selected. |
| OK on the right card | Choose one or two players in Build & Bolt. |
| Up or Back on a card | Return to the workshop in the selected column. |
| Down on a card | Move to Reindeer Daycare in the same column. |

## Rentierkindergarten (Reindeer Daycare)

From *Spielen*, press Down six times. The centre card opens Santa’s Canvas. Left selects Quick Draw and Right from the centre selects Snowbox. Press OK to enter. The menu provides shortcuts to the room and each card. Up or Back returns to the kitchen in the same column. Down moves to the Greenhouse in the same column.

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

Save writes a JPEG to `Pictures/Weihnachtsdorf` on the TV. This is a flattened picture. To keep editing, stay on the canvas.

## Snowbox

| Where | Button | Action |
| --- | --- | --- |
| Palette | Left / Right, OK | Pick a cube, tree, gift, snowman, arch, sphere, pyramid or prism. |
| Placement | Arrows, OK | Move the preview, then drop the object. Back cancels. |
| Palette | Up | Select an existing piece with Left / Right and press OK. |
| Edit | Arrows, OK | Move, turn, recolor, resize or delete a piece. Confirm changes with OK. Back leaves the current step. |
| Palette | Down | Choose Camera, Zoom or GIF. Use the arrows and OK to adjust the view. GIF saves a rotating view in `Pictures/Weihnachtsdorf`. |
| Palette | Back | Pause, resume, start over, change sound or return to the same village card. |

## Gewächshaus (Greenhouse)

From *Spielen*, press Down seven times. The centre card opens Santa Search. Choose Left for Elf Jetpack or Right for Penguin Dash. The village menu also lists the Greenhouse and each activity. From any card, Up or Back returns to Reindeer Daycare in the same column. Down moves to Gift Wrapping in the same column.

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

From *Spielen*, press Down eight times to reach Season of Giving. Choose Left for Elf Ski or Right for Reindeer Racer. The menu also offers shortcuts to this room and its three cards. Up or Back goes to the Greenhouse in the same column. Down goes to the same column in the Christmas Disco.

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
| Save | Select Save and press OK to store the current ornament as a PNG in `Pictures/Weihnachtsdorf`. Save each ornament separately. |
| Reset | Confirm to clear only the current ornament. Back cancels. |
| Return | Back from the crayons or actions shows the gallery. The drawings remain available during this visit. |

## Reindeer Racer

Press OK, then tap Up once to keep accelerating. Left and Right turn the reindeer. The sleigh follows on flexible reins. Down disengages acceleration and brakes. Press Up to accelerate again. Watch the green arrow for the throttle state and the side bar for speed.

The countdown starts when the sleigh crosses the starting line. Collect gifts and reach all ten checkpoints before time runs out. OK or Back opens the pause menu for resume, restart, sound and return. Back from the title or result returns to Gift Wrapping.

## Weihnachts-Disco (Christmas Disco)

From *Spielen*, press Down nine times. Elf Jamband is in the middle, Code Boogie on the left and Wrap Battle on the right. Choose a card with Left or Right and press OK. The village menu also lists the room and all three activities. Up or Back returns to Gift Wrapping in the same column. Down moves to the same column in the Reindeer Gym.

## Code Boogie

| Where | Controls |
| --- | --- |
| Mode | Choose Dance Class or Freestyle with the arrows and OK. Back leaves. |
| Dance Class | Watch the teacher. OK skips the demonstration. Match the steps to advance through nine lessons. |
| Editor | Left and Right move between the blocks, program and Start. Up and Down choose a tool or row. OK inserts a block or opens its actions. |
| Repeat | Set the repetition count with the arrows and OK. Place the steps to repeat inside the group. Back cancels editing. |
| Start | OK runs the routine. In Freestyle, use up to 32 steps after expanding repeats. |
| Pause | Back opens the options. Use the arrows and OK to continue, restart, change sound, choose a mode or return to the Disco. |

## Elf Jamband

Choose one of ten instruments with Left and Right. OK previews it and picks it up. Choose one of the six stage spots with the arrows and press OK to place the musician. The front spot plays the alternate part. Changes take effect on the next bar.

Select a musician with OK to move it. OK on an occupied spot swaps the musicians. To remove an instrument, carry it down to the tray and press OK. Back cancels a move. The controls to the left of the tray shuffle the band and toggle sound. Back when empty-handed opens the pause menu. Reset clears the stage. Reopening the activity restores your lineup on this TV.

## Wrap Battle

Start with OK. As the notes reach the target line, press the matching D-pad arrow. Hold it for a long note and release at the end of the tail. For **two arrows at once**, press **OK once**. This applies to all 15 pairs in the last two stages. The four music tracks run at 80, 87, 110 and 140 beats per minute. Accurate hits fill the power meter for Mega mode.

Back pauses play. Choose with Up and Down and confirm with OK. Restart returns to the first stage. Back from the title or results returns to the Disco.

## Rentier-Turnhalle (Reindeer Gym)

Move down ten times from *Spielen* to reach *Schwebender Wichtel*. Use Left or Right to switch cards and OK to open one. Up or Back returns to the Disco in the same column. Down opens the village finale.

In all three games, press OK on the title screen to start. Back opens the pause menu during play, except when carrying a country. Choose resume, restart, sound or return to the Gym with the arrows and OK. Back at the title or results returns to the same card.

## Map Quiz

Select an outline with the arrows. OK picks it up. Tap a direction for a small step or hold it to move faster. Press OK to drop the piece. It locks into place when the outline fits the target. Back while carrying cancels the move. A second Back pauses. In the last round, a country's apparent size and shape change as it moves north or south.

## Elf Glider

Hold an arrow to steer. Release it and tap OK to drop a gift into a chimney. The glider keeps moving briefly, so you can switch between steering and dropping on remotes that send only one key at a time. Hold OK for another drop every half second. Aim slightly ahead to allow for the release delay and fall. Collect clocks to extend the flight and avoid obstacles as the town speeds up.

## Reindeer Runner

The reindeer runs automatically. Press Up or OK to jump. Release and press again while airborne for a second jump. Hold Down on the ground to slide under an obstacle or press Down in the air to descend faster. Collect gifts and treats for points. Clocks extend the race and magnets draw in collectibles.

## Dorfabschluss (Village finale)

Press Down eleven times from *Spielen* on a fresh launch. From the Gym, the left and middle cards lead to *Schneeball-Spiel*. The right card leads to *Bescherung*. Left and Right switch games. Up or Back restores the Gym column you came from. After a horizontal change, it selects the corresponding outer column. Down selects *Zum Dorfanfang*. OK returns to *Spielen*. Up or Back returns to the selected game card.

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

From *Spielen*, press Down five times and OK to open *Übersetzungen*. The left panel starts in the app language if supported, otherwise English. The right panel starts in a different, randomly chosen language. Compare the four original expressions in any of the 25 choices, including *Elfisch*. These choices last for this visit.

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

From *Spielen*, press Down five times, Right and OK to open *In der Weihnachtswerkstatt*. A single TV remote controls the entire solo game. In a local race, the blue elf belongs to the first device and the pink elf to the second. Both players see the same board.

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

From *Play*, press Down four times, Right, then OK. Quick Mode (*Schnellspiel*) has 25 elves and a smaller island. Arena Mode (*Arena*) has 100 elves. The total includes you and elves that will arrive during the round. Both games run offline against bots.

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

From *Play*, press Down four times and OK. Use the D-pad to select one of six elves. Press OK or move Down from the bottom row to focus *Start the shift* (*Schicht beginnen*).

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

Select the middle card in *Forschungslabor* and press OK. The first candy drops automatically. Guide it down the candy canes into the funnel in the middle. On the first board, tilt right to reach the second cane, then left to reach the last one. Release or tilt right as the candy approaches the funnel.

| Button | Action |
| --- | --- |
| Hold Left or Right | Tilt the board up to nine degrees. Short taps make small corrections. |
| Release | Return the board to horizontal. The candies keep rolling. |
| OK, Back, Menu or Play/Pause | Pause the action and the clock. Back resumes from the pause menu. |
| Arrows and OK while paused | Resume, restart from level one, toggle sound for this session or return to the selected card in the lab. |
| Home | Leave the app. A suspended round reopens paused. |
| Arrows and OK after the round | Play again or return to the lab. Back also returns to the lab. |

You start with 60 seconds. Collect every candy on a board to advance and earn 20 more seconds. The yellow lights count the candies on the board and turn green as you collect them. A missed candy drops again from its original outlet. A catch earns 50 points times the level number, minus 50 for every previous miss of that candy, with a minimum of 50. The round ends when the clock runs out or you clear level 17.

## Code-Labor (Code Lab)

Focus the left card in *Forschungslabor* or choose *Code-Labor* in the village menu. Press OK on the card to start. The yellow outline marks the current focus. Every task works with the D-pad, OK and Back.

| Where | Remote controls |
| --- | --- |
| Picture puzzle | Choose a piece with Up or Down, press OK to pick it up, choose a slot with Up or Down and press OK to drop. Pick up a placed piece and drop it on another to swap them. Back cancels the pickup. |
| Toolbox on the left | Up and Down select a block. OK inserts it at the blue line or opens its settings. Right moves into the program. |
| Program | Use Up and Down to select a block or an insertion point. Press Left to return to the toolbox or Right to reach *Start*. OK on an empty row opens the toolbox there. |
| Existing block | OK opens the available actions. Choose *Bearbeiten* to edit, *Verschieben* to move a block with its contents, *Davor einfügen* to insert before it or *Löschen* to remove it. Select the destination with Up or Down and confirm with OK. The first maze has a fixed starter block. |
| Move, loop or jump settings | Left and Right set a direction, a repeat count of 2–6 or a jump over 1–3 squares. For jumps, use Up and Down to switch between distance and direction. The elf lands one square beyond the skipped squares. OK confirms and Back cancels. |
| Inside a loop | Adding a loop places the insertion point inside it. Add commands, press Right to enter the program, move Down to the next outer row and press Left to continue outside the loop. |
| Start | OK runs the program. A Play or Play/Pause key also works from the editor. OK or Back stops a run and keeps the blocks. |
| Result | OK continues or retries. Some successful solutions also offer a second try with fewer blocks. Back lets you try again. *Fertigstellen* returns to the village. |

Back first cancels a pending action. From the puzzle tray or editor it opens the game menu. Resume, restart the current task, toggle sound or choose *Zurück zum Labor* to leave. Sound changes apply to the current session. Starting a new session begins with the first puzzle.

## Bimmelbahnfahrt (Railroad)

Open *Spielen* or the featured card at the entrance. A ring marks the target. You can play with the D-pad, OK and Back.

1. Press a direction to select another elf. OK throws a gift. Automatic targeting skips elves who already have a gift or have one on the way. When the ring disappears, wait for an available elf to come into view.
2. The first successful delivery starts the 60-second ride. Each of the 20 elves awards 100 points once, for a maximum of 2,000.
3. Press Back or Menu to pause. Choose resume, restart, sound or return to the village. At the end select *Noch einmal* to replay or *Zum Dorf* to leave.

The ride inherits the village sound setting. Changes in the pause menu last for this session. Leaving the app pauses the ride. The renderer uses OpenGL ES 3.0 with simplified lighting and a TV-specific targeting ring.

## Wichtelkiste (Elf Maker)

Go down twice from *Spielen*, select the middle station card and press OK. A dark blue ring shows the selected control.

| Button | Action |
| --- | --- |
| D-pad, then OK on a category | Choose one of eight categories. Open colors or go directly to background thumbnails. |
| D-pad in the palette | Preview colors. OK moves to the variants or, for the suit, back to categories. |
| Left or Right on a variant | Try the item. Hold to keep scrolling. OK returns to categories. |
| Up from the top category row or Menu | Select the camera. Up again selects the random elf. |
| Right from the camera | Select an animation, then sound. OK activates the selection. |
| OK on the camera | Render the elf portrait. Use Left or Right and OK to save or keep editing. Back discards the preview. |
| Back | Leave a selection, then return from categories to the station. |

Drafts stay in app storage. Sound changes last for this session. Saving writes a 640 × 1,000 PNG to `Pictures/Weihnachtsdorf`. Gallery availability depends on the TV. The editor uses neither a physical camera nor a sharing service.

## Weihnachtsmann-Selfie (Santa Selfie)

Go down twice from *Spielen*, select the left station card and press OK.

| Button | Action |
| --- | --- |
| D-pad, then OK in the tray | Pick up a tool. Up from the first row reaches *Frisur* and *Deko*. Left at the left edge switches tabs. |
| D-pad on the face | Tap to move 20 units or hold for a continuous stroke. You can also reach the forelock and sideburns. |
| OK with a tool | Toggle the tool. Yellow means active. The clipper cuts hair, the green treatment regrows it and the blue spray removes color, patterns and decorations. |
| OK with a decoration | Place one item at the ring. A red ring means the position is outside the hair. |
| Rainbow spray | Use the D-pad to select a color. Press OK to confirm, then OK to spray. The editor holds up to twelve custom colors. |
| Back | Switch off the tool and put it down. Back from the tray returns to the station. |
| Menu or Right beyond the tray | Reach *Selfie*, beard pulling, sound and reset. From the first row, move past the right edge to reach *Selfie* without Menu. |
| OK on *Selfie* | Preview the portrait. Right and OK save a 1,080 × 1,080 PNG in `Pictures/Weihnachtsdorf`. Back discards the preview. |
| OK on *Zurücksetzen* | Right and OK confirm the reset. |

Losing focus pauses the editor and turns the tool off. Sound starts with the village setting and can be changed independently. Drafts are local. Export renders the portrait without controls, camera access or an upload. Web sharing links are unsupported.

## Ollie im Meer (Ollie Under the Sea)

Go down twice from *Spielen*, select the right station card and press OK. Each visit opens the cover.

| Button | Action |
| --- | --- |
| Left or Right | Turn a page. Left stops at the cover. Right after *Ende* returns to the cover. |
| Down | Open page selection. Use Left or Right to choose one of 22 pages, OK to open or Back to cancel. |
| Up | Toggle music for this visit. The initial setting comes from the village. |
| OK on the cover, pages 7–19 or the ending | Start water play. Move the ring with the D-pad to make ripples. OK or Back returns to reading. On other pages OK advances the story. |
| Menu | Show help and the current page number. Press any key to dismiss. |
| Back while reading | Return to the right station card. |

The story uses all 22 desktop illustrations. Text appears one paragraph at a time. Page 20 introduces the lullaby. Turning back to page 18 restores the first track. Page 19 keeps the previous music. Text wrapping, ripples and transition timing may differ from the browser version.
