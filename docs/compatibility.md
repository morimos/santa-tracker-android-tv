# TV compatibility

[Project overview](../README.md) · [Device requirements](getting-started.md)

These results cover the checks listed for each device. Opening an activity
does not establish that every level works. Other models and software
versions may behave differently.

## Physical devices

| Android TV | OS | App | Result |
| --- | --- | --- | --- |
| Philips 65PUS8837/12 | 11 | 0.90.1 | Checks passed |

The update preserved a postcard and an animated GIF. We viewed old and new
pictures in the gallery and all three cinema shows. We also checked duplicate
detection, picture deletion and the credits in three languages.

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
