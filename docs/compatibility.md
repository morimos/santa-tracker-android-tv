# TV compatibility

[Project overview](../README.md) · [Device requirements](getting-started.md)

These results cover the checks listed for each device. Opening an activity
does not establish that every level works. Other models and software
versions may behave differently.

## Physical devices

| Android TV | OS | App | Result |
| --- | --- | --- | --- |
| Philips 65PUS8837/12 | 11 | 1.0.0 | Checks passed |

After updating from 0.90.1, we used the remote to open all 33 activities
and all three cinema cards at 1080p. Each time we returned to the village,
the original card was still selected. We also checked the leaderboards and
journey recap, resumed two games after pressing Home and verified the credits
with three different app language settings.

The gallery was empty, so each cinema card offered a choice of picture
editors. This run did not cover picture exports, cinema playback or the
Christmas flight.

## Emulator

| Display | Android TV | App | Result |
| --- | --- | --- | --- |
| 720p | 12 | 1.0.0 | Checks passed |
| 1080p | 12 | 1.0.0 | Checks passed |

At 720p, updating from 0.90.1 preserved a postcard, an animated GIF, the
language setting and an Elf Ski record. All 33 activities and three cinema
shows opened and returned to the village.

At 1080p, we installed the app from scratch and saved pictures in all six
editors. We changed the emulator clock to check takeoff, the stop in
Berlin, the return to the North Pole and the next season's countdown.

Both emulators ran offline. Emulator performance does not predict frame
rates on a TV.

## Share your results

[Report a device](https://github.com/morimos/santa-tracker-android-tv/issues/new?template=tv-compatibility.yml)
or [submit a pull request](../CONTRIBUTING.md). Include the model, Android
version, app version, what you tried and what happened. Failed installations
and partial results are useful. Update the existing entry for the same
device and keep emulators separate.

Reports are public. Omit serial numbers, network addresses, account details,
personal pictures and raw logs.
