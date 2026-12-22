# TV compatibility

[Back to the README](../README.md) · [Share a test result](https://github.com/morimos/santa-tracker-android-tv/issues/new?template=tv-compatibility.yml)

Each report covers one app version and the features listed. Other models from the same brand may behave differently.

## Physical devices

| Device and OS | App | Result |
| --- | --- | --- |
| **2021/22 Philips UHD Android TV**<br>Android TV 11 (API 30) | 0.90.0 RC1 | **Worked.** We installed the release as a separate app. We checked the German menu, holding OK on Options, credits, Memory Match, Wrap Battle, the empty gallery, leaderboard navigation, the North Pole preview and the return from the full map. The TV stayed on its normal clock. |
| **2021/22 Philips UHD Android TV**<br>Android TV 11 (API 30) | 0.89.5 | **Worked with some late frames.** After an update from 0.89.0, we checked quick changes of direction, the return from Wrap Battle, map zoom and postcards. The disco ran more smoothly after returning from the game. Some frames were still late in the disco and gift wrapping area. |
| **2021/22 Philips UHD Android TV**<br>Android TV 11 (API 30) | 0.79.0 | **Worked with some late frames.** Updated from 0.74.0. We checked the sound buttons in Elf Express and Snowball Storm. Railroad Ride kept its score and time after a trip to the TV home screen. My pictures stayed open at takeoff and offered the tracker on return. The accelerated trip reached 600 stops and returned to the village. Android reported no late frames in a separate 30-second sample of normal flight. |
| **2021/22 Philips UHD Android TV**<br>Android TV 11 (API 30) | 0.73.0 | **Worked.** After updating from 0.68.0, we checked the six menu options, focus in the credits, Arena mode selection, a Memory record and a saved postcard in the cinema. The postcard editor stayed open at takeoff. The accelerated journey ended with all 600 stops and returned to the village. |
| **2021/22 Philips UHD Android TV**<br>Android TV 11 (API 30) | 0.53.0 | **Worked.** After updating from 0.52.0, we saved two postcards and a Snowbox GIF. We checked duplicate detection, full-screen browsing, animation, cancellation and both deletion modes. Existing entries were unchanged. |
| **2021/22 Philips UHD Android TV**<br>Android TV 11 (API 30) | 0.51.0 | **Ran with some late frames.** The countdown, North Pole preview, full map, takeoff, flight and city stops ran at 1920 × 1080. Android reported late frames during the countdown, at the North Pole and at some stops. |

## Emulator

| Virtual device and OS | App | Result |
| --- | --- | --- |
| **Android TV emulator**<br>Android TV 12 (API 31) | 0.90.0 RC1 | **Worked.** On a clean release install at 720p, all 33 activities and three cinema shows opened and returned to their cards. All six editors saved their work. The gallery and an Elf Ski record survived a restart. Using the emulator clock, we checked automatic takeoff, the Berlin stop, landing, the return to the village and the next season. |
| **Android TV emulator**<br>Android TV 12 (API 31) | 0.89.5 | **Worked.** At 720p, we reversed direction during the return to the entrance and resumed on the same Wrap Battle card after leaving the game. We zoomed in on Tokyo, opened and flipped the postcard, browsed to Yakutsk and returned to the village. [How to repeat the checks](build.md#compare-village-drawing-and-tracker-memory) |
| **Android TV emulator**<br>Android TV 12 (API 31) | 0.89.0 | **Worked.** At 720p, all 33 activities and the three cinema shows opened and returned to their cards. We saved pictures from all six editors, viewed them in My pictures and checked that a score survived a restart. We checked launches and returns without playing every level. |
| **Android TV emulator**<br>Android TV 12 (API 31) | 0.84.0 | **Worked.** At 720p, all 33 activities and three cinema shows opened and returned to the village. We recovered both drawing editors after Android closed the background process. We also checked takeoff during a story and after cancelling a game launch. |
| **Android TV emulator**<br>Android TV 12 (API 31) | 0.79.0 | **Worked.** At 720p, we opened all 33 activities and the three cinema shows with the remote and returned to the village. Railroad Ride resumed after Android reclaimed the background process. Its final score survived a restart. The cinema stayed open at takeoff and offered the tracker on return. |
| **Android TV emulator**<br>Android TV 12 (API 31) | 0.74.0 | **Worked.** At 720p, we opened My pictures and My records from the village and the menu. Back restored the selected card. After a restart, the leaderboard reopened on the same game with Play selected. |
| **Android TV emulator**<br>Android TV 12 (API 31) | 0.73.0 | **Worked.** At 720p, we navigated all seven menu rows, reopened a leaderboard, paged through help and credits and checked the return from the trip. Holding OK on Options opened the test tools only in the debug build. |
| **Android TV emulator**<br>Android TV 12 (API 31) | 0.53.0 | **Worked.** The gallery found 33 earlier exports after an update. We checked all six editors, both file and byte limits, the 500 MB reserve and retrying a postcard after freeing space. A file from another owner stayed outside the gallery. |
| **Android TV emulator**<br>Android TV 12 (API 31) | 0.52.0 | **Worked.** We opened the village menu, switched languages and revealed pictures in Memory Match at 1280 × 720. |

## Share your results

Even a single game or a failed launch is worth reporting. Please write in English.

- **Open a [compatibility issue](https://github.com/morimos/santa-tracker-android-tv/issues/new?template=tv-compatibility.yml).** Give the model, OS and app versions, then describe what you tried and what happened. For example, “In Memory Match, I opened two doors with OK and paused with Back.”
- **Send a pull request.** Copy the row below into the matching table in `docs/compatibility.md` and replace the example text. Keep earlier versions separate.

```markdown
| **Brand and model**<br>OS version | App version | **Result.** What you tried and where it worked or failed. |
```

Both routes are public. Leave out serial numbers, network addresses, account details and raw logs.
