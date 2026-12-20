# Contributing translations to Christmas Village TV

[Overview](../README.md) · [Remote controls](remote.md) · [Architecture](architecture.md) · [Source and license notes](../LICENSES.md)

The village and its 33 activities, including the storybook and village finale games, work offline along with the countdown and tracker. The TV's first language is used by default. From *Play*, press **Up**, **OK**, then **Up** to focus **Options**. Press **OK** twice to pick a language. Check that the localized `menu_options` label fits the pill and the game titles fit their cards. The first row restores automatic selection. See [Change the language](remote.md#change-the-language) for the controls.

## Choose the right source

- **Google text** includes village and game titles, original controls, Code Lab feedback and all 22 pages of *Ollie Under The Sea*. The [importer](../tools/import_languages.py) reads the approved Web revision's `_messages` files and groups the 32 story fragments according to `static/scenes/storybook/js/model.js`. The original wording stays in each pack's `google` object.
- **TV text** covers navigation, remote hints, instructions, game actions, dialogs and accessibility labels. Edit the UTF-8 JSON files in [translations](../translations). The [English dictionary](../translations/en.json) defines the keys and shared templates. The [German dictionary](../translations/de.json) preserves the existing German interface. Contributions from native speakers are welcome, especially for short button labels and instructions.
- **Build inputs** live in [assets/i18n](../santa-tracker/src/main/assets/i18n). Each generated file contains the Google text and a resolved `tv` object. The [language manifest](../santa-tracker/src/main/assets/legal/languages-sources.json) records the Web commit, source hashes, original text hashes, TV dictionary hashes and output hashes. Regenerate these files with the importer. Keep original copyright and license texts intact.

Snowball Storm keeps five original `snowball_` messages from each language catalog. The two mode names, two descriptions and two result messages are available only in `en_src_messages.json` at this revision. The TV dictionaries supply localized versions under `snow_quick`, `snow_arena`, `snow_quick_info`, `snow_arena_info`, `snow_win` and `snow_lose`. Keep 25 and 100 in the respective descriptions. Check both circles, the remaining count, the end screen and `snow_nav` on TV. Preserve the two Google placeholders `{{remaining}}` and `{{total}}`.

Elf Express keeps all 27 original `elfexpress_` messages in each pack. The TV uses `express_nav`, `express_sort` and `express_ten` for controller instructions and the recycling limit. The shared templates combine localized button names with arrows and icons. To change the wording for a language, override those keys in its TV dictionary. Keep the two named fields in the original sleigh counter intact.

The German launcher name, TV banner and the original language of the legal notices stay fixed. Artwork and sound are shared across languages.

The tracker imports the Web `tracker_*` headings for flight, arrival and counters. Check the TV keys `journey_label` (600 destinations), `journey_local` (local time), `journey_pole`, `journey_previous`, `journey_camera` (automatic camera menu), `journey_simulate`, `journey_clock` and `journey_hint`. The [offline route](../tools/route/stops.tsv) contains German (`cityDe`) and international (`city`) place names. All German locales use `cityDe`. The other interface languages share `city`. Android localizes country names from two-letter codes. Check the date, country and stop number on a TV when reviewing a language.

The family guide uses `journey_pole_window` for the North Pole preview. Translate the period from 1 December in the TV's time zone until takeoff. Keep the month unambiguous and omit the year. Check the hint near the start of the guide. From **Play**, press **Up** twice to open the preview, **OK** for fullscreen and **Down** or **Back** from the preview to return to the village.

During the flight, check all three buttons on the [embedded map](remote.md#embedded-village-map) in order from left to right. The TV label `journey_explore` opens the free map, Google’s `fullscreen` opens the full tracker and `journey_cards` opens the mailbox. Keep the mailbox label short enough for its count and OK indicator. The Down arrow uses Google’s `explore` to return to the village. The Up hint and selection title reuse `journey_places`. Check long city names, the empty mailbox before the first illustrated arrival and `journey_return` below the Down arrow when a pin is selected.

Keep `journey_map_hold` short and include **OK** once. Holding OK opens the map options, including zoom and fullscreen. Check this hint on the village map and in the family guide. Use a distinct translation for `journey_postcard_hold`, which opens a postcard.

The [journey recap](remote.md#journey-recap) reuses the Web gift, distance and hour labels. Check `journey_review` on the red clock, in the village menu and on the recap. Keep `journey_cities`, `journey_duration`, `journey_cards` and `journey_notes` short enough for the final totals. The last two distinguish picture postcards from text greetings. Check all four actions with the D-pad.

[Holiday fact cards](remote.md#holiday-fact-cards) use Google's `tracker_world_facts` title and the same country names, stories and controls as Holiday Traditions. The TV hint `journey_facts_empty` names New Zealand because the first eligible stop is Auckland. Recheck that hint in every language if the itinerary changes. Check long stories, the scroll indicator, the country name on the small preview and the title on the fourth recap button.

The [travel journal](remote.md#travel-journal) uses `journey_journal` in the menu and `journey_chronicle` on the timeline. Keep `journey_rows` and `journey_jump` short. They refer to one or ten entries, including updates and facts. Google supplies `tracker_santa_update_1`, `tracker_flight_start` and `tracker_flight_nearby`. In the TV messages, keep `{0}` for the localized gift total in `journey_news_gifts` and the city name in `journey_news_continent`, `journey_news_home` and `journey_news_last`. The return greeting `journey_news_return` has no parameter. Check the preview and full message, both arrival time zones and the transition from preview to delivered mail.

The [free map](remote.md#explore-the-map) uses `journey_explore` for the menu and header and `journey_return` next to the sleigh and countdown. Keep the return label short enough for the badge. Check the guide, the zoom list and the changing OK action over empty space, one city and overlapping cities.

The [camera menu](remote.md#automatic-camera) uses `journey_camera_off`, `journey_camera_classic` and `journey_camera_dynamic`. Translate them as three states. The selected label also appears beside `journey_camera` in both menus. Check the combined text and the last line of the family guide.

For [Fly around the sleigh](remote.md#fly-around-the-sleigh), translate `journey_orbit` as a camera move around Santa. The short `journey_greeting` replaces the title during the turn, including when muted. Check both the options list and the guide. The original recorded laugh is shared across languages.

The [North Pole](remote.md#north-pole-and-takeoff) reuses the village's `countdown_*` labels. Keep `countdown_seconds` readable both in the compact clock and under the large digits during the final ten seconds. Preview **−60 s** in a debug build and check the scheduled departure with the dashboard both visible and hidden.

Keep `journey_postcard_hold` short and include the button name **OK** once. Check the [postcard preview](remote.md#postcards) above the personal arrival panel and the same hint in the family guide. The hint describes a long press, while tapping OK still opens the menu.

The mailbox imports 301 city messages, five note templates and 16 controls or address strings from each `_messages_postcards` catalog. Only a reviewed [city match](../tools/route/postcards.tsv) displays a picture. Preserve the literal `{city}` once in each `postcard_fallback_note_*` and `postcard_next_stop` entry. The runtime fills these with the visited city and the following route stop respectively. On the TV, check the two-sided Berlin postcard, the single-sided note for Poznań and the empty mailbox at takeoff. Test long messages, the recipient address and the localized postmark month.

The TV dictionaries override three Google greetings under their original keys. Check `postcard_note_cairns` against the evening arrival at 21:38 and `postcard_note_charleston` against the night arrival at 01:55 (both local times). Hilo is the last illustrated card, with five more stops before the North Pole. Keep `postcard_note_hilo` free of farewells and leave Honolulu to the separate next-stop line. Recheck these details when the [itinerary](../tools/route/stops.tsv) changes.

The village finale uses `footer`, `scene_snowdodgeball` and `scene_presentdrop`. Translate `dodge_elf` and `dodge_avoid` in the TV dictionaries. Check `back_footer`, `dodge_select`, `dodge_throw`, `dodge_evade`, `dodge_controls` and `presentdrop_controls` on screen. The Web catalog supplies the match statistics and results. The TV displays remote instructions in place of the two mouse prompts.

Below the finale, check `gallery_title` on the left, `records_title` on the right and `top` on the return button. The same card titles appear in the last row of the village menu and in the Family Guide help. Check both card sizes and keep the labels consistent by referencing the keys in `guide`.

Reindeer Gym uses `scene_mercator`, `scene_glider` and `scene_runner`. Edit the room name `gym` and verbs `gym_fly` and `gym_slide` in the TV dictionaries. Check `mercator_controls`, `mercator_move`, `glider_controls` and `runner_controls` in the family guide and games. Map Quiz imports the 117 country labels from the Web page. Mongolia and South Africa use `trivia_hard_009_answer2` and `trivia_beginner_095_answer1` from the same message catalogs because the page omits their labels.

The Christmas Disco uses `scene_codeboogie`, `scene_jamband` and `scene_wrap`. The last key names the Web scene `wrapbattle`. Keep the TV room name `disco` separate from the Android game title `scene_android_dancer`. Check the short instructions `boogie_controls`, `jam_controls`, `battle_controls` and the return label `back_disco`. Explain that a pair of arrows uses one OK press. The dance feedback retains the Google placeholders `{{ideal}}`, `{{best}}` and `{{idealius}}` where present. Five languages express the hint without a count. The TV version omits online sharing prompts.

Gift Wrapping uses three original titles (`scene_elfski`, `scene_seasonofgiving` and `scene_racer`) and eleven Google messages for the gallery. Preserve the `nonprofit-` topic and description pairs for the five organizations. The TV dictionaries supply the room name, controls and gallery actions. Keep the three control lines short enough for the start screens. In particular, Up in Reindeer Racer turns on continuous acceleration and Down brakes. In Elf Ski, Down points the skier downhill.

The Greenhouse uses Google's `scene_jetpack`, `scene_santasearch` and `scene_dash` titles. The `santasearch_` messages include the four scenes and six character names. Preserve the `reindeer` key. The TV dictionary shares `greenhouse` with the animation demo. Check `back_greenhouse`, `jetpack_controls`, `penguin_controls` and the `search_` labels on the controller. Make the difference between pressing OK to check a location and holding OK to zoom clear.

Reindeer Daycare uses Google's `scene_quickdraw`, `scene_canvas` and `scene_snowbox` titles. The importer takes the 31 prompts from the Speed Sketch word list. Its `santa` identifier maps to `speedsketch_item~santa claus`. Keep the original `{{thing}}` and `{{recognized}}` tokens in Google feedback. Translate `nursery`, the `canvas_`, `sketch_` and `box_` terms and, where needed, the shared `back_nursery` template. Check the long canvas title, the robot's bubble, the action column and the object palette from a distance.

The Christmas kitchen uses Google's `scene_traditions`, `scene_translations` and `scene_build` titles. Translate `kitchen` in the TV dictionaries. Override `back_kitchen` if the language needs a different word order. Check that the longest title fits the two-line card.

Build & Bolt uses the Web player's labels, instructions, toy counts and results. Preserve `{{count}}` in the plural recipes. Keep `bolt_controls` short enough to read on the instructions screen. In `bolt_join`, keep `{0}` for the name of the player who needs to connect. Check both player numbers, a single car and a round with multiple toys.

Holiday Traditions imports 20 pairs of country names and stories (for example `de_country_name` and `de_tradition`) plus `traditions-prev`, `traditions-next` and `traditions-world` from Google's catalogs. The TV keys `traditions_map`, `traditions_detail` and `traditions_scroll` supply the map instructions, spoken control summary and scroll hint. Check a long country name on the map and scroll a long story to its last line. Verify that changing countries starts the next story at the top.

### Translating the Translations activity

The [language importer](../tools/import_languages.py) reads the 25 language names and the detected-language label from each Google catalog. The [scene importer](../tools/import-translations.cjs) generates a separate [phrase table](../santa-tracker/src/main/assets/translations/phrases.tsv) from the four expressions in Google's scene. The Elvish cells identify the associated pictograms and recordings. Keep these source strings separate from the TV dictionaries.

To improve the TV controls, edit `tr_phrase`, `tr_source`, `tr_target`, `tr_listen`, `tr_shuffle` or `tr_unavailable` in your dictionary. Override `tr_controls` and `tr_options` for word order if needed. Check both long Chinese language names, an Arabic expression, the longest Polish expression and the unavailable-voice message.

### Personal arrival forecast

Check the [Santa Stats](remote.md#santa-stats) menu and the remote guide with `journey_data_detailed`, `journey_data_compact`, `journey_chronicle` and `journey_data_off`. The third option reuses the journal title. Check that long city names, facts and updates fit the three smaller cards. The compact strip uses the original Google messages `tracker_time_from_you_one` and `tracker_time_from_you_many`. Preserve the single `{{hours}}` placeholder and check half-hour values such as 3½. Verify the city name and the text just above the remote hints. Also check the same messages in the green [embedded village panel](remote.md#embedded-village-map), where longer estimates wrap. Confirm that the transit arrow and stop pin leave space for the city name.

Translate the 17 TV-only `home_*` entries in each language file. Check [Choose on map](remote.md#choose-on-map) in both the picker and the family guide. `home_map` opens the map and `home_map_use` confirms the city. `home_nearest` means geographically closest, regardless of travel order. `home_map_distance` measures distance from the crosshair. Keep the time zone suggestion distinct from the chosen city. `home_remaining` labels a countdown and `home_distance` labels kilometers from the sleigh. Keep `home_near`, `home_here` and `home_visited` short enough for the arrival panel. Check both `home_postcard` and `home_note` with `home_mail`. The time next to `tracker_arrival` uses the TV time zone. Test the menu with long country and city names.

## Supported variants

The 46 tags match the message files at the [approved Web revision](../tools/web-revision.txt).

| Group | Tags |
| --- | --- |
| A–E | `af`, `bg`, `ca`, `da`, `de`, `el`, `en`, `en-GB`, `es`, `es-419`, `et`, `eu` |
| F–K | `fi`, `fr`, `fr-CA`, `gl`, `hi`, `hr`, `hu`, `id`, `is`, `it`, `ja`, `ko` |
| L–S | `lt`, `lv`, `ml`, `nl`, `no`, `pl`, `pt-BR`, `pt-PT`, `ro`, `ru`, `sk`, `sl`, `sr`, `sv` |
| T–Z | `ta`, `th`, `tl`, `uk`, `vi`, `zh-CN`, `zh-HK`, `zh-TW` |

An explicit selection takes precedence over the TV language. In automatic mode, [Language.kt](../santa-tracker/src/main/java/com/google/android/apps/santatracker/village/Language.kt) chooses a supported variant using the language, region and script. For example, Mexican Spanish selects `es-419`, Austrian German selects `de`, and an unsupported language falls back to `en`.

## Improve a TV translation

1. Start from `develop`. Follow the [Web review workflow](../AGENTS.md) before adopting any upstream changes. An edit to the local TV wording can be built and checked entirely offline.
2. Find the key in [en.json](../translations/en.json). For example, `pick` supplies the verb used in `piece_hint`. Update the same key in the base language file. In [fr.json](../translations/fr.json) a change applies to French and Canadian French. To change only the Canadian variant, override that key in [fr-CA.json](../translations/fr-CA.json).
3. Keep the JSON keys stable. Each base language supplies the individual terms. Regional dictionaries only need differences. Brazilian Portuguese uses [pt.json](../translations/pt.json) and Simplified Chinese uses [zh.json](../translations/zh.json). A missing template inherits the English pattern with localized terms. Override the whole pattern if your language needs a different order.
4. Keep references such as `{back}` and `{scene_railroad}` when reordering a hint. Preserve numbered arguments such as `{0}` and `{1}` exactly once per original occurrence. Code Lab also uses Google's `{{ideal}}` token in feedback. Keep that token intact. Use short phrases that fit a TV button.
5. For a new TV action, define its English key, supply translations for the base dictionaries and reference the key from Kotlin. Keep identifiers for controls and saved state independent of translated text.

### Record labels

The `records_title` and `record_*` entries cover the offline leaderboards. Keep `record_entry` short and include the **hold OK** gesture. Check that the two reset prompts clearly distinguish the selected board from all scores and names. The optional nickname is entered locally and is independent of the interface language.

### Regenerate and verify offline

Use Python 3.9 or later from the repository root. These commands use the standard library. The default importer checks the stored Google text against its recorded hashes and reuses it locally.

```sh
python3 tools/import_languages.py
python3 tools/import_languages.py --check
python3 -m unittest discover -s tools
python3 tools/verify-sources.py
git diff --stat
```

With the [Android build dependencies](build.md) cached, run the app tests and build a debug package.

```sh
./gradlew --offline :santa-tracker:testDebugUnitTest :santa-tracker:assembleDebug
```

Test the changed screen on an offline Android TV emulator. Check long labels, accent marks, line wrapping, focus and Back. Change the language from a lower village row, restart the app and confirm the saved selection. Switch back to automatic mode and try a supported and an unsupported TV language. Include the edited dictionaries, regenerated packs and manifest together. Mention the language tag, D-pad path and test results in your contribution.

## Updating the upstream text

For an issue in a Google message, report the language, key, current wording and proposed correction. Keep upstream changes separate from TV copy edits. Review the [official Web comparison](assets.md#compare-the-official-web-history) and get approval for a revision change before updating the pin. Check all affected games, the story model, licenses and notices.

To compare the packaged text with the approved detached checkout without writing files, run the following command.

```sh
python3 tools/import_languages.py --web santa-tracker-web-reference --check
```

For an approved source refresh, follow the [asset regeneration steps](assets.md#optional-regeneration). Review any English fallback reported by the importer and repeat the offline tests. If the set of supported variants changes, review the dictionaries, locale resolver, coverage tests and table above together.

### Family Guide

The four topic labels, introductions and activity descriptions come from the pinned
Web locale files. Keep `family_traditions` specific to selecting a country with OK.
The last topic uses the story description alone because streaming is disabled.
`guide` is the separate TV help text.
