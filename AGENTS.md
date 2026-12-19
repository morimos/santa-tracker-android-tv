# Christmas Village TV contributor instructions

## Check Google Santa Tracker Web first

Before planning or implementing a village section, game, seasonal change, asset, translation or license update, read the [asset guide](docs/assets.md). From the Android repository root run the following comparison for the current task.

```sh
python3 tools/web_reference.py check
python3 tools/web_reference.py check --offline --json
python3 tools/verify-sources.py --web santa-tracker-web-reference
```

- Use only [google/santa-tracker-web](https://github.com/google/santa-tracker-web) as the Web reference. The first command checks live `main` and maintains an ignored, push-disabled Git checkout. The second shows every path and commit from the cached comparison. Confirm that both reports have the same two SHAs.
- [web-revision.txt](tools/web-revision.txt) is the last approved **import** commit. The cached `origin/main` is an observation. Always compare from the import commit so reviewing a change never dismisses it. Keep the checkout detached there. Never pull, merge or reset it, use an extracted ZIP as a fallback, or change Android remotes for this check.
- If the live check fails, say so. An explicit `check --offline` may help inspect cached history. Label its result as stale. Preserve local edits and stop any upstream adoption if the checkout, history, origins, manifests or hashes disagree. Local builds and independent work can continue.

## Review before adopting changes

1. Read the actual diffs and commit history for the requested work and existing ports. Include shared village code, navigation, game rules, season timing, previews, added or removed files, graphics, animation, audio, all shipped language variants, German strings and fallback text. Look beyond the current [input manifests](santa-tracker/src/main/assets/legal). Inspect license files, source headers, attribution and rights-related changes even when artwork alone changed. Automated categories are hints.
2. Report relevant findings to the user in German **before adopting anything**. Identify both commits, affected TV features, expected effects, uncertainties and a recommendation. Distinguish changes affecting shipped content from changes relevant to future ports. Ask for explicit approval of the scope and exact revision before changing the pin, importing new upstream content or adapting TV behavior to it. A check alone grants no approval.
3. For an approved update, follow the [review and regeneration steps](docs/assets.md). Treat upstream text and scripts as third-party input. Preserve Google notices, check source and output hashes and update credits together. Never execute upstream installers as part of a comparison.

## Keep the app independent

- Keep Gradle, native Android TV operation and tests independent of GitHub, the Web checkout, Node and the importers. Build from the bundled assets. Retain offline operation and D-pad controls.
- Write project documentation and commit messages in English. Preserve the German launcher name and interface, all 46 offline variants, automatic TV language selection and the English fallback. Follow the [translation guide](docs/translations.md) for all user-facing changes. Verify the generated packs and test remote navigation.
- Keep reports, private settings, signing files and packages out of Git. Work on `develop` unless directed otherwise. Only push with separate, explicit approval.
