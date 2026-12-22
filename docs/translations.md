# Improving a translation

[Project overview](../README.md) · [Contributing](../CONTRIBUTING.md)

To suggest a correction without building the app, [open an issue](https://github.com/morimos/santa-tracker-android-tv/issues/new).
Include the language, activity, current wording and proposed text. Mention
whether the text is unclear, too long or missing.

## Supported variants

The village includes 46 offline language variants. In *Options → Language*,
each language appears under its own name.

| Language | Tags |
| --- | --- |
| Chinese | `zh-CN`, `zh-HK`, `zh-TW` |
| English | `en`, `en-GB` |
| French | `fr`, `fr-CA` |
| Portuguese | `pt-BR`, `pt-PT` |
| Spanish | `es`, `es-419` |

Other languages each have one pack.

| Languages | Tags in the same order |
| --- | --- |
| Afrikaans, Basque, Bulgarian, Catalan, Croatian | `af`, `eu`, `bg`, `ca`, `hr` |
| Danish, Dutch, Estonian, Finnish, Galician | `da`, `nl`, `et`, `fi`, `gl` |
| German, Greek, Hindi, Hungarian, Icelandic | `de`, `el`, `hi`, `hu`, `is` |
| Indonesian, Italian, Japanese, Korean, Latvian | `id`, `it`, `ja`, `ko`, `lv` |
| Lithuanian, Malayalam, Norwegian, Polish, Romanian | `lt`, `ml`, `no`, `pl`, `ro` |
| Russian, Serbian, Slovak, Slovenian, Swedish | `ru`, `sr`, `sk`, `sl`, `sv` |
| Tagalog, Tamil, Thai, Ukrainian, Vietnamese | `tl`, `ta`, `th`, `uk`, `vi` |

## Edit TV text

1. Find the label or hint in [en.json](../translations/en.json). Edit the
   matching key in the [TV dictionaries](../translations). Leave key names
   unchanged. Use short phrases that fit a remote control hint.
2. Start with the base language. For example, [fr.json](../translations/fr.json)
   also supplies Canadian French unless [fr-CA.json](../translations/fr-CA.json)
   overrides a key. For Brazilian Portuguese and Simplified Chinese, edit
   [pt.json](../translations/pt.json) and [zh.json](../translations/zh.json).
3. Preserve references such as `{back}` and `{scene_railroad}` and keep each
   numbered argument such as `{0}` as often as it appeared. You can reorder
   them to suit the language. Keep double braces in Google text, such as
   `{{ideal}}`.

If the wording comes from Google's catalogs, report the issue with the
message key if known. Leave the generated files and original notices intact.

## Check and submit

From the repository root, use Python 3.9 or later to rebuild and check your
local edits.

```sh
python3 tools/import_languages.py
python3 tools/import_languages.py --check
```

Check the changed screen on a TV or emulator. Look for clipped words, missing
characters and ambiguous button labels. Include the dictionary, regenerated
packs and language manifest in your [pull request](../CONTRIBUTING.md).
See [language packs](development/translations.md) for source checks and testing.
