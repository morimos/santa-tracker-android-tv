# Language packs

[Project overview](../../README.md) · [Development](README.md)

For a wording change, see [supported variants and TV dictionaries](../translations.md).

## Inputs and resolution

[Language.kt](../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/Language.kt)
uses a valid saved choice first. Otherwise it resolves the TV's first locale
by language, region and script. Mexican Spanish selects `es-419`, Austrian
German selects `de`, and unsupported languages fall back to `en`.

The launcher uses Android resources outside the language packs. Both builds
use `values` and `drawable-xhdpi` for the English name and banner, with German
overrides in `values-de` and `drawable-de-xhdpi`. Check both on the TV home
screen after changing the system language.

The project's *Sources and changes* summary also sits outside the packs.
The app shows [NOTICE.txt](../../santa-tracker/src/main/assets/legal/NOTICE.txt)
for German and [NOTICE-en.txt](../../santa-tracker/src/main/assets/legal/NOTICE-en.txt)
for every other app language. Keep both summaries in sync. Leave third-party
notices and license texts in their original language.

Each [generated pack](../../santa-tracker/src/main/assets/i18n) contains two objects.

- `google` holds selected Web messages, activity titles and story text.
  The importer groups 32 story fragments into 22 pages according to the Web
  story model.
- `tv` contains resolved labels and templates for remote input and TV features.
  [en.json](../../translations/en.json) defines the available TV keys.
  Base dictionaries override the English values. Regional overrides apply last.

[TvText](../../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/TvText.kt)
looks up TV keys before Google keys. Keep control IDs, stored state and route
identifiers independent of translated labels. Add new TV actions to the
English dictionary and translate the terms in each base dictionary.

## Generation and verification

The [importer](../../tools/import_languages.py) normally reuses the `google`
objects in the existing packs. It checks them against the approved revision
and the original text hashes in the [language manifest](../../santa-tracker/src/main/assets/legal/languages-sources.json).
It resolves template references and rejects duplicate keys, unknown overrides,
missing or cyclic references and changes to numbered arguments.

Run the [offline edit and check commands](../translations.md#check-and-submit)
after a dictionary edit. Review the diff for the affected languages and the
manifest. It records source, original text, dictionary and output SHA-256
digests. Run the [automated checks](testing.md#automated-checks).

To compare the generated packs and Google text with the approved detached Web
checkout without writing files, run the following command from the project root.

```sh
python3 tools/import_languages.py --web santa-tracker-web-reference --check
```

A Web refresh requires the [upstream review and approval process](assets.md#compare-the-official-web-history).
Review changes in `_messages`, `_messages_postcards`, `en_src_messages.json` and
the scene data used by the importer. Check English fallbacks reported during
import. For a change to the set of locales, update the resolver, dictionaries,
coverage tests and [variant list](../translations.md#supported-variants) together.

## Cases to check

- **Templates.** Keep Google tokens such as `{{count}}`, `{{ideal}}` and
  `{{hours}}` intact. Preserve the single `{city}` in each postcard fallback
  and next-stop message. The tracker fills that value at runtime.
- **Journey.** The postcard catalog contains 301 city messages. The
  [reviewed index](../../tools/route/postcards.tsv) controls which cities receive
  illustrations. The TV dictionaries adapt the greetings for Cairns, Charleston
  and Hilo to the itinerary. Keep their wording consistent with local arrival
  times and the stops after Hilo. German uses `cityDe` from the route. Other
  languages use `city`. Android supplies country names.
- **Games.** Snowball Storm has six mode and result strings from the English
  source catalog, with localized TV equivalents. Map Quiz uses extra answer
  keys for Mongolia and South Africa. Check those mappings and the 31
  Quick Draw prompts when changing their source lists.
- **Speech.** The Translations activity has a separate [phrase table](../../santa-tracker/src/main/assets/translations/phrases.tsv)
  for four expressions. Its 25 language labels are independent of the app
  language picker. The [scene importer](../../tools/import-translations.cjs)
  handles the phrase data and Elvish recordings.
- **Layout.** Check long titles, diacritics, focus, Back and press versus hold
  hints. Verify the reset prompts for one leaderboard and all records. Switch
  languages from a lower village row, restart and check the selection. Restore
  automatic selection and try a supported and an unsupported TV locale.
