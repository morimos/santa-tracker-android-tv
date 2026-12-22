# Contributing to Christmas Village TV

[Project overview](README.md) · [Development](docs/development/README.md)

## Report a problem

Check the [open issues](https://github.com/morimos/santa-tracker-android-tv/issues)
for an existing report. For a new issue, include the app version or commit,
TV model, Android version and language. Describe what you selected with the
remote, what happened and what you expected.

For device results, use the [TV compatibility form](https://github.com/morimos/santa-tracker-android-tv/issues/new?template=tv-compatibility.yml).
A failed installation or one tested game is useful. Leave out personal pictures,
network addresses, serial numbers, account details and raw device logs.

## Propose a change

- **Translations.** Follow the [translation guide](docs/translations.md) or
  report the language, screen, current wording and suggested correction.
- **Documentation.** Edit the page that covers the topic. Check the wording
  against the app and verify links, images and heading anchors in the preview.
- **Code.** Keep the app usable offline with a TV remote. Follow the
  [review procedure](AGENTS.md) before changing Google sources, assets or
  translations. Preserve the [credits and licenses](LICENSES.md).

Start from `develop` and target `develop` in your pull request. Keep the change
focused. Explain the result and list the [checks](docs/development/testing.md)
you ran. For a control change, include the remote steps and identify the TV or
emulator. Write documentation and commit messages in English.

Keep signing keys, device settings, private test reports and APKs out of Git.
