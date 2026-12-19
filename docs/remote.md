# Using the TV remote

[Project overview](../README.md) · [Architecture](architecture.md) · [Licenses](../LICENSES.md)

The village title is *Auf den Spuren des Weihnachtsmanns*. The labels in italics match the German interface. You can reach the village menu with the D-pad even if your remote has no Menu button.

## Village

Start on *Spielen*. The focus outline tells you what OK will open. On a fresh launch, the middle column is selected. The village remembers your last column as you move between the cinema and the station.

| Button | Action |
| --- | --- |
| OK on *Spielen* | Start Bimmelbahnfahrt. |
| Down | Move from the entrance to the cinema, then to the station. Press Down once more and OK on *Zum Dorfanfang* to return to the entrance. |
| Up | Move to the previous section. From *Spielen*, go up to *Menü*. Right selects sound and then the countdown. |
| Left or Right | Move between cards. At the entrance, Left reaches *Leitfaden für Familien* and Right reaches the featured card. |
| OK on the speaker | Toggle village sound. Sound starts muted and the app remembers the choice locally. |
| OK on the countdown | Show the scheduled departure in the TV's time zone. |
| OK on a poster | Open the local playback notice. Back returns to the selected poster. |
| Menu | Open the village menu for navigation, help, *Techniktests* and *Quellen und Lizenzen*. |
| Back | Dismiss a dialog or move up one section. Back from *Spielen* exits the village. |
| Home | Return to Android. The village pauses audio and animation in the background. |

The middle station card opens the elf editor. The outer cards are previews.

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
