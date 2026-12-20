# TV compatibility

[Back to the README](../README.md) · [Share a test result](https://github.com/morimos/santa-tracker-android-tv/issues/new?template=tv-compatibility.yml)

Each report covers one app version and the features listed. Other models from the same brand may behave differently.

## Physical devices

| Device and OS | App | Result |
| --- | --- | --- |
| **2021/22 Philips UHD Android TV**<br>Android TV 11 (API 30) | 0.51.0 | **Ran with some late frames.** The countdown, North Pole preview, full map, takeoff, flight and city stops ran at 1920 × 1080. Android reported late frames during the countdown, at the North Pole and at some stops. |

## Emulator

| Virtual device and OS | App | Result |
| --- | --- | --- |
| **Android TV emulator**<br>Android TV 12 (API 31) | 0.52.0 | **Worked.** We opened the village menu, switched languages and revealed pictures in Memory Match at 1280 × 720. |

## Share your results

Even a single game or a failed launch is worth reporting. Please write in English.

- **Open a [compatibility issue](https://github.com/morimos/santa-tracker-android-tv/issues/new?template=tv-compatibility.yml).** Give the model, OS and app versions, then describe what you tried and what happened. For example, “In Memory Match, I opened two doors with OK and paused with Back.”
- **Send a pull request.** Copy the row below into the matching table in `docs/compatibility.md` and replace the example text. Keep earlier versions separate.

```markdown
| **Brand and model**<br>OS version | App version | **Result.** What you tried and where it worked or failed. |
```

Both routes are public. Leave out serial numbers, network addresses, account details and raw logs.
