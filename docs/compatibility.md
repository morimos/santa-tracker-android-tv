# TV compatibility

[Project overview](../README.md) · [Device requirements](getting-started.md)

These results cover the checks listed for each device. Opening an activity
does not establish that every level works. Other models and software
versions may behave differently.

## Physical devices

| Device | Android TV | App | Result |
| --- | --- | --- | --- |
| Philips UHD Android TV (2021/22) | 11 | 0.90.0 RC1 | Checks passed |

The Philips checks covered installation, German menus and credits, Memory
Match, Wrap Battle, the empty gallery, leaderboard navigation, the North
Pole preview and the return from the full map. The TV stayed on its
normal clock. This run did not cover the Christmas flight.

## Emulator

| Virtual device | Android TV | App | Result |
| --- | --- | --- | --- |
| Android TV emulator, 720p | 12 | 0.90.0 RC1 | Checks passed |

All 33 activities and three cinema shows opened and returned to their cards.
All six editors exported pictures. Saved pictures and an Elf Ski record
survived a restart. Changing the emulator clock allowed checks at takeoff,
Berlin, landing and the start of the next season. Emulator performance
does not predict frame rates on a TV.

## Share your results

[Report a device](https://github.com/morimos/santa-tracker-android-tv/issues/new?template=tv-compatibility.yml)
or [submit a pull request](../CONTRIBUTING.md). Include the model, Android
version, app version, what you tried and what happened. Failed installations
and partial results are useful. Update the existing entry for the same
device and keep emulators separate.

Reports are public. Omit serial numbers, network addresses, account details,
personal pictures and raw logs.
