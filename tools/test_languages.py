# SPDX-License-Identifier: Apache-2.0
"""Offline verification of TV text, the original German material and the generated packs."""
import csv
import re
import unittest

from import_languages import MAIN, MANIFEST, PACKS, TV, compile_packs, read, resolve
from web_reference import ROOT


class LanguagePacksTest(unittest.TestCase):
    def test_family_guide_and_remote_help(self):
        expected = {"familyguide_title", "familyguide_body", "familyguide_card_age"}
        for group in ("01", "02", "03", "04"):
            expected.add(f"familyguide_nav_link_{group}")
            expected.update(f"familyguide_group_{group}_{field}" for field in ("title", "body"))
        expected.update(f"familyguide_card_{card}_body"
                        for card in ("01", "03", "04", "05", "06", "09", "10", "11", "12", "16"))
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                google, tv = pack["google"], pack["tv"]
                self.assertEqual(expected, {k for k in google if k.startswith("familyguide_")})
                for key in expected | {"help"}:
                    self.assertTrue(google[key].strip(), key)
                base = read(TV / (tag.partition("-")[0] + ".json"))
                regional = TV / (tag + ".json")
                if regional.exists():
                    base.update(read(regional))
                self.assertEqual(base["family_traditions"], tv["family_traditions"])
                self.assertIn("OK", tv["family_traditions"])
                self.assertNotEqual(google["familyguide_card_04_body"], tv["family_traditions"])
                self.assertIn(google["scene_railroad"], tv["guide"])
        self.assertEqual("Hilfe", self.packs["de"]["google"]["help"])
        self.assertIn("Spielen", self.packs["de"]["tv"]["guide"].splitlines()[0])

    def test_playroom_uses_original_titles_and_resolved_remote_hints(self):
        games = ("boatload", "matching", "postcard", "latlong")
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                tv = pack["tv"]
                self.assertIn(tv["playroom"], tv["back_playroom"])
                self.assertIn(tv["playroom"], tv["guide"])
                for name in games:
                    self.assertIn(pack["google"]["scene_" + name], tv["guide"])
                    self.assertIn("OK", tv[name + "_controls"])
                    self.assertNotIn("{", tv[name + "_controls"])
        self.assertEqual(["Geschenkeschleuder", "Memory", "Postkarten vom Weihnachtsmann", "Geschenkepost"],
                         [self.packs["de"]["google"]["scene_" + name] for name in games])

    @classmethod
    def setUpClass(cls):
        cls.packs = {file.stem: read(file) for file in PACKS.glob("*.json")}
        countries = MAIN / "assets/traditions/countries.txt"
        cls.traditions = [row.split()[0] for row in countries.read_text().splitlines()]

    def test_packs_match_sources_without_a_web_checkout(self):
        for path, data in compile_packs().items():
            self.assertEqual(path.read_bytes(), data, path.name)
        self.assertEqual(46, len(self.packs))
        google_files = {f"{folder}/{tag}.json" for tag in self.packs
                        for folder in ("_messages", "_messages_postcards")}
        self.assertEqual(google_files | {"static/scenes/storybook/js/model.js", "static/scenes/traditions/index.html",
                                        "static/scenes/translations/index.html", "static/scenes/speedsketch/js/constants.js",
                                        "static/scenes/mercator/index.html", "en_src_messages.json"},
                         set(read(MANIFEST)["sha256"]))

    def test_tv_copy_and_activity_words_are_complete(self):
        english = self.packs["en"]
        source = "\n".join(p.read_text() for p in (MAIN / "java").rglob("*.kt"))
        # A quoted prefix followed by + is only part of a key. The search
        # test below checks each complete dynamic character and scene label.
        keys = set(re.findall(r'\bui[\[(]"([\w-]+)"(?!\s*\+)', source))
        # Remote targets, actions and tools carry their labels via enum constructor arguments.
        for model in ("VillageModel", "SelfieGame", "CodeLabGame", "BounceWorld"):
            code = next((MAIN / "java").rglob(model + ".kt")).read_text()
            keys.update(re.findall(r'\b[A-Z_]+\("([\w-]+)"', code))
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                self.assertEqual(english["google"].keys(), pack["google"].keys())
                self.assertEqual(english["tv"].keys(), pack["tv"].keys())
                self.assertFalse(keys - pack["google"].keys() - pack["tv"].keys())
                for text in pack["tv"].values():
                    self.assertTrue(text.strip())
                    self.assertNotRegex(re.sub(r"\{[0-9]+\}", "", text), r"[{}\ufffd]")
                pages = pack["google"]["pages"]
                self.assertEqual(22, len(pages))
                self.assertEqual(list(map(len, english["google"]["pages"])), list(map(len, pages)))
                self.assertTrue(all(s.strip() for page in pages for s in page))
                for key in ("codelab-result-too-many-blocks-success", "codelab-result-missing-block-success"):
                    self.assertIn("{{ideal}}", pack["google"][key])

    def test_offline_postcards_and_city_placeholders(self):
        templates = {"postcard_next_stop"} | {f"postcard_fallback_note_{i}" for i in range(1, 6)}
        excluded = {"postcard_download", "postcard_share", "postcard_made_with_gemini"}
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                cards = {k: v for k, v in pack["google"].items() if k.startswith("postcard_")}
                self.assertEqual(322, len(cards))
                self.assertEqual(301, sum(k.startswith("postcard_note_") for k in cards))
                self.assertTrue(cards.keys().isdisjoint(excluded))
                self.assertTrue(templates <= cards.keys())
                for key, message in cards.items():
                    self.assertTrue(message.strip(), key)
                    self.assertEqual(["{city}"] if key in templates else [],
                                     re.findall(r"\{[^}]*\}", message), key)
        self.assertEqual("Postkarten des Weihnachtsmanns", self.packs["de"]["google"]["postcard_mailbox_label"])
        self.assertIn("Apia", self.packs["en"]["google"]["postcard_note_apia"])

    def test_postcard_map_and_storybook_hold_hints(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                base = tag.partition("-")[0]
                local = read(TV / (base + ".json"))
                regional = TV / (tag + ".json")
                if tag != base and regional.exists():
                    local.update(read(regional))
                tv = pack["tv"]
                for key in ("journey_postcard_hold", "journey_map_hold", "book_help_hold"):
                    hint = tv[key]
                    self.assertEqual(local[key], hint)
                    self.assertEqual(1, hint.count("OK"))
                    self.assertNotRegex(hint, r"[{}\n\r]")
                    self.assertIn(hint, tv["book_hint" if key == "book_help_hold" else "guide"])
                self.assertIn("OK", tv["book_leave"])
                self.assertNotEqual(tv["journey_postcard_hold"], tv["journey_map_hold"])
                options = " / ".join((tv["box_zoom"], pack["google"]["fullscreen"], tv["journey_return"]))
                self.assertIn(options, tv["guide"])
        self.assertEqual("OK halten zum Öffnen", self.packs["de"]["tv"]["journey_postcard_hold"])
        self.assertEqual("Hold OK to open", self.packs["en"]["tv"]["journey_postcard_hold"])
        self.assertEqual("OK halten für Optionen", self.packs["de"]["tv"]["journey_map_hold"])
        self.assertEqual("Hold OK for options", self.packs["en"]["tv"]["journey_map_hold"])

    def test_postcard_greetings_follow_the_tv_itinerary(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                base = tag.partition("-")[0]
                local = read(TV / (base + ".json"))
                regional = TV / (tag + ".json")
                if tag != base and regional.exists():
                    local.update(read(regional))
                for city in ("cairns", "charleston", "hilo"):
                    key = "postcard_note_" + city
                    greeting = pack["tv"][key]
                    self.assertEqual(local[key], greeting, key)
                    self.assertNotIn("Honolulu", greeting)
                    # Several original translations already describe Charleston at night.
                    if city != "charleston":
                        self.assertNotEqual(pack["google"][key], greeting, key)

        for tag, evening, night, farewell in (
                ("de", "Heute Abend", "laue Nacht", r"letzten Halt|heim|Hause"),
                ("en", "This evening", "balmy Lowcountry night", r"last stop|home")):
            tv = self.packs[tag]["tv"]
            self.assertIn(evening, tv["postcard_note_cairns"])
            self.assertIn(night, tv["postcard_note_charleston"])
            self.assertIn("Mauna Kea", tv["postcard_note_hilo"])
            self.assertNotRegex(tv["postcard_note_hilo"], farewell)

    def test_home_location_and_arrival_labels(self):
        keys = {
            "home_location", "home_suggest", "home_choose", "home_country", "home_clear",
            "home_map", "home_nearest", "home_map_distance", "home_map_use",
            "home_distance", "home_near", "home_here", "home_visited", "home_mail",
            "home_remaining", "home_postcard", "home_note",
        }
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                # Regions can inherit their base language, including the Brazilian pt dictionary.
                base = tag.partition("-")[0]
                local = read(TV / (base + ".json"))
                override = TV / (tag + ".json")
                if tag != base and override.exists():
                    local.update(read(override))
                for key in keys:
                    value = pack["tv"][key]
                    self.assertEqual(local[key], value, key)
                    self.assertNotRegex(value, r"[{}\n\r]", key)
                self.assertNotEqual(pack["tv"]["home_near"], pack["tv"]["home_here"])
                self.assertNotEqual(pack["tv"]["home_postcard"], pack["tv"]["home_note"])
        self.assertEqual("Mein Standort", self.packs["de"]["tv"]["home_location"])
        self.assertEqual("Post ist da!", self.packs["de"]["tv"]["home_mail"])

    def test_map_selection_guide_and_distance_labels(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                tv = pack["tv"]
                self.assertNotEqual(tv["home_map"], tv["home_choose"])
                self.assertNotEqual(tv["home_map_distance"], tv["home_distance"])
                self.assertNotEqual(tv["home_nearest"], pack["google"]["tracker_next_stop"])
                self.assertIn(f'OK → {tv["home_location"]} → {tv["home_map"]}', tv["guide"])
                self.assertIn(f'OK  {tv["home_map_use"]} / {tv["box_zoom"]}', tv["guide"])
        self.assertEqual("Auf der Karte auswählen", self.packs["de"]["tv"]["home_map"])
        self.assertEqual("Nächstgelegener Halt", self.packs["de"]["tv"]["home_nearest"])
        self.assertEqual("Choose on map", self.packs["en"]["tv"]["home_map"])

    def test_dashboard_modes_and_arrival_placeholder(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                tv, google = pack["tv"], pack["google"]
                self.assertTrue(google["tracker_time_from_you_one"].strip())
                self.assertEqual(1, google["tracker_time_from_you_many"].count("{{hours}}"))
                labels = [tv["journey_data_detailed"], tv["journey_data_compact"],
                          tv["journey_chronicle"], tv["journey_data_off"]]
                self.assertEqual(4, len(set(labels)))
                self.assertIn("OK → " + tv["journey_data"], tv["guide"])
                self.assertIn(" / ".join(labels), tv["guide"])
        self.assertEqual("Kompakt", self.packs["de"]["tv"]["journey_data_compact"])
        self.assertEqual("Reisechronik", self.packs["de"]["tv"]["journey_chronicle"])

    def test_automatic_camera_has_a_local_label_in_every_variant(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                base = tag.partition("-")[0]
                regional = TV / (tag + ".json")
                local = read(regional) if regional.exists() else {}
                label = local.get("journey_camera") or read(TV / (base + ".json"))["journey_camera"]
                self.assertEqual(label, pack["tv"]["journey_camera"])
                self.assertNotRegex(label, r"[{}\n\r]")
                self.assertNotEqual(pack["tv"]["on"], pack["tv"]["off"])
        self.assertEqual("Automatic camera", self.packs["en"]["tv"]["journey_camera"])
        self.assertEqual("Automatische Kamera", self.packs["de"]["tv"]["journey_camera"])

    def test_embedded_journey_labels(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                for key in ("explore", "fullscreen"):
                    self.assertTrue(pack["google"][key].strip())
                    self.assertNotIn(key, pack["tv"])
        self.assertEqual("Vollbild", self.packs["de"]["google"]["fullscreen"])
        self.assertEqual("Entdecken", self.packs["de"]["google"]["explore"])

    def test_north_pole_preview_in_family_guide(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                tv, google = pack["tv"], pack["google"]
                base = read(TV / (tag.partition("-")[0] + ".json"))
                local = TV / (tag + ".json")
                if local.exists():
                    base.update(read(local))
                window = tv["journey_pole_window"]
                self.assertEqual(base["journey_pole_window"], window)
                self.assertIn(f'{tv["journey_pole"]} · {window}', tv["guide"])
                self.assertIn(f'{google["play"]} ↑ ↑    OK  {google["fullscreen"]}    '
                              f'↓ / {tv["back"]}  {tv["village"]}', tv["guide"])
        self.assertIn("Vom 1. Dezember bis zum Abflug", self.packs["de"]["tv"]["guide"])
        self.assertIn("From 1 December until takeoff", self.packs["en"]["tv"]["guide"])

    def test_travel_journal_remote_labels(self):
        keys = ("journey_journal", "journey_chronicle", "journey_rows", "journey_jump")
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                base = tag.partition("-")[0]
                local = read(TV / (base + ".json"))
                regional = TV / (tag + ".json")
                if tag != base and regional.exists():
                    local.update(read(regional))
                for key in keys:
                    label = pack["tv"][key]
                    self.assertEqual(local[key], label, key)
                    # The tracker draws the remote controls separately.
                    self.assertNotRegex(label, r"[←↑→↓↔↕{}\r\n]|\bOK\b", key)
                self.assertEqual(["10"], re.findall(r"\d+", pack["tv"]["journey_jump"]))

        for tag, labels in (("de", ("Reisetagebuch", "Reisechronik", "Eintrag wählen", "10 Einträge")),
                            ("en", ("Travel journal", "Journey timeline", "Select entry", "10 entries"))):
            self.assertEqual(labels, tuple(self.packs[tag]["tv"][key] for key in keys))

    def test_journal_updates_and_local_milestones(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                for key in ("tracker_santa_update_1", "tracker_flight_start", "tracker_flight_nearby"):
                    self.assertTrue(pack["google"][key].strip())
                    self.assertNotIn(key, pack["tv"])
                # Regional variants may inherit wording, but every base language needs its own text.
                base = read(TV / (tag.partition("-")[0] + ".json"))
                for event in ("continent", "gifts", "home", "last", "return"):
                    key = "journey_news_" + event
                    self.assertIn(key, base)
                    slots = re.findall(r"\{\d+\}", pack["tv"][key])
                    self.assertEqual([] if event == "return" else ["{0}"], slots, key)
        self.assertEqual("Neuigkeiten zum Weihnachtsmann", self.packs["de"]["google"]["tracker_santa_update_1"])

    def test_journey_labels_and_guide(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                tv, google = pack["tv"], pack["google"]
                for key in ("tracker_arrival", "tracker_arriving_in", "tracker_departing_in",
                            "tracker_gifts_delivered", "tracker_track", "tracker_current_stop",
                            "tracker_next_stop", "tracker_distance_travelled", "tracker_travelogue"):
                    self.assertTrue(google[key].strip())
                self.assertNotIn("journey_archive", tv)
                for key in ("journey_review", "journey_cities", "journey_duration",
                            "journey_cards", "journey_notes"):
                    self.assertTrue(tv[key].strip(), key)
                self.assertIn(tv["journey_review"], tv["guide"])
                self.assertNotIn("2017", tv["guide"])
                self.assertIn("600", tv["journey_label"])
                self.assertTrue(tv["journey_pole"].strip())
                self.assertTrue(tv["journey_local"].strip())
                self.assertIn(tv["journey_hint"], tv["guide"])
                self.assertIn("OK", tv["journey_hint"])
                self.assertIn(tv["journey_label"], tv["guide"])
        self.assertEqual("Reise simulieren", self.packs["de"]["tv"]["journey_simulate"])
        for tag, labels in (("de", ("600 Reiseziele", "Nordpol", "Ortszeit")),
                            ("en", ("600 destinations", "North Pole", "Local time"))):
            tv = self.packs[tag]["tv"]
            self.assertEqual(labels, (tv["journey_label"], tv["journey_pole"], tv["journey_local"]))

    def test_finale_controls_and_messages(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                tv, google = pack["tv"], pack["google"]
                for key in ("scene_snowdodgeball", "scene_presentdrop"):
                    self.assertIn(google[key], tv["guide"])
                self.assertEqual(7, sum(k.startswith("snowdodgeball_") for k in google))
                for key in ("dodge_controls", "presentdrop_controls"):
                    self.assertIn("OK", tv[key])
                    self.assertIn(tv[key], tv["guide"])
                for key in ("dodge_throw", "dodge_evade", "dodge_select"):
                    self.assertIn(tv[key], tv["dodge_controls"])
                self.assertIn(tv["footer"], tv["back_footer"])
        self.assertEqual("Schneeball-Spiel", self.packs["de"]["google"]["scene_snowdodgeball"])
        self.assertEqual("Bescherung", self.packs["de"]["google"]["scene_presentdrop"])

    def test_gym_controls_and_country_labels(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                tv, google = pack["tv"], pack["google"]
                for key in ("scene_mercator", "scene_glider", "scene_runner",
                            "trivia_hard_009_answer2", "trivia_beginner_095_answer1"):
                    self.assertTrue(google[key].strip())
                for key in ("mercator_controls", "mercator_move", "glider_controls", "runner_controls"):
                    self.assertIn("OK", tv[key])
                    self.assertIn(tv[key], tv["guide"])
                self.assertIn(tv["gym"], tv["back_gym"])
        self.assertEqual("Rentier-Turnhalle", self.packs["de"]["tv"]["gym"])

    def test_disco_activities_and_remote_controls(self):
        titles = ("scene_codeboogie", "scene_jamband", "scene_wrap")
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                tv, google = pack["tv"], pack["google"]
                for key in titles:
                    self.assertIn(google[key], tv["guide"])
                for key in ("boogie_controls", "jam_controls", "battle_controls"):
                    self.assertIn("OK", tv[key])
                    self.assertIn(tv[key], tv["guide"])
                self.assertIn(tv["disco"], tv["back_disco"])
                for key in ("codeboogie-mode-dance-class", "codeboogie-mode-freestyle",
                            "wrapbattle_combo", "wrapbattle_feedback_perfect", "wrapbattle_feedback_miss"):
                    self.assertTrue(google[key].strip())
                self.assertNotIn("codeboogie-share-moves", google)
                # Five catalogs omit the number and two localize the placeholder itself.
                placeholders = {"is": "best", "lt": "idealius"}
                expected = [] if tag in {"hr", "lv", "pl", "ru", "sr"} else [placeholders.get(tag, "ideal")]
                for result in ("missing-block-success", "too-many-blocks-success"):
                    feedback = google["codeboogie-result-" + result]
                    self.assertTrue(feedback.strip())
                    self.assertEqual(expected, re.findall(r"\{\{([^{}]+)\}\}", feedback))
        self.assertEqual(["Code-Boogie", "Wichtel-Wunschkonzert", "Verpackungskünstler"],
                         [self.packs["de"]["google"][key] for key in titles])

    def test_wrapping_games_and_offline_ornaments(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                tv, google = pack["tv"], pack["google"]
                for key in ("scene_elfski", "scene_seasonofgiving", "scene_racer"):
                    self.assertIn(google[key], tv["guide"])
                for key in ("ski_controls", "giving_controls", "racer_controls"):
                    self.assertIn("OK", tv[key])
                    self.assertIn(tv[key], tv["guide"])
                self.assertIn(tv["wrapping"], tv["back_wrapping"])
                self.assertTrue(google["nonprofit-instruction-coloring"].strip())
                for org in ("khan", "lwb", "code", "donorschoose", "pratham"):
                    for field in ("type", "description"):
                        text = google[f"nonprofit-{org}-{field}"].strip()
                        self.assertTrue(text)
                        self.assertNotRegex(text, r"https?://|<[^>]+>")
        self.assertEqual("Rentierrennen", self.packs["de"]["google"]["scene_racer"])

    def test_greenhouse_titles_search_and_remote_controls(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                tv, google = pack["tv"], pack["google"]
                for key in ("scene_jetpack", "scene_santasearch", "scene_dash"):
                    self.assertIn(google[key], tv["guide"])
                for key in ("jetpack_controls", "search_controls", "search_zoom", "penguin_controls"):
                    self.assertIn("OK", tv[key])
                    self.assertIn(tv[key], tv["guide"])
                self.assertIn(tv["greenhouse"], tv["back_greenhouse"])
                for person in ("santa", "penguin", "gingerbread_man", "reindeer", "pegman", "mrs_claus"):
                    self.assertTrue(google["santasearch_character_" + person].strip())
                for scene in ("museum", "lab", "mountains", "beach"):
                    self.assertTrue(google["santasearch_level_" + scene].strip())
                self.assertTrue(google["santasearch_hint"].strip())
        self.assertEqual("Rentier", self.packs["de"]["google"]["santasearch_character_reindeer"])

    def test_nursery_vocabulary_and_remote_controls(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                tv, google = pack["tv"], pack["google"]
                for key in ("scene_quickdraw", "scene_canvas", "scene_snowbox"):
                    self.assertIn(google[key], tv["guide"])
                for key in ("sketch_controls", "canvas_draw", "box_controls"):
                    self.assertIn("OK", tv[key])
                    self.assertIn(tv[key], tv["guide"])
                self.assertIn(tv["nursery"], tv["back_nursery"])
                self.assertEqual(31, sum(k.startswith("speedsketch_item~") for k in google))
                self.assertTrue(google["speedsketch_item~santa claus"].strip())
        self.assertEqual("Rentierkindergarten", self.packs["de"]["tv"]["nursery"])

    def test_kitchen_titles_and_workshop_controls(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                for key in ("scene_traditions", "scene_translations", "scene_build"):
                    self.assertTrue(pack["google"][key].strip())
                tv = pack["tv"]
                self.assertIn(tv["kitchen"], tv["guide"])
                self.assertIn(pack["google"]["scene_build"], tv["guide"])
                self.assertIn(tv["bolt_controls"], tv["guide"])
                self.assertIn("OK", tv["bolt_join"])
                self.assertIn("{0}", tv["bolt_join"])
                self.assertEqual(19, sum(k.startswith("buildandbolt-") for k in pack["google"]))
                self.assertIn(tv["kitchen"], tv["back_kitchen"])
        self.assertEqual("Weihnachtsküche", self.packs["de"]["tv"]["kitchen"])
        self.assertEqual("Build & Bolt", self.packs["en"]["google"]["scene_build"])

    def test_translations_labels_in_every_interface_language(self):
        codes = (MAIN / "assets/translations/phrases.tsv").read_text().splitlines()[0].split("\t")
        self.assertEqual(len(set(codes)), 25)
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                for code in codes:
                    self.assertTrue(pack["google"][code + "_language_name"].strip())
                self.assertTrue(pack["google"]["detected"].strip())
                self.assertIn(pack["google"]["scene_translations"], pack["tv"]["guide"])
                self.assertIn(pack["tv"]["tr_listen"], pack["tv"]["tr_controls"])
                self.assertIn(pack["tv"]["tr_shuffle"], pack["tv"]["tr_options"])
                self.assertTrue(pack["tv"]["tr_unavailable"].strip())

    def test_journey_facts_and_first_available_country(self):
        self.assertEqual(20, len(self.traditions))
        self.assertEqual(20, len(set(self.traditions)))
        for code in self.traditions:
            self.assertGreater((MAIN / f"assets/traditions/{code}.png").stat().st_size, 0, code)

        # The empty collection hint names New Zealand in each language.
        regions = {"GB" if code == "uk" else code.upper() for code in self.traditions}
        with (ROOT / "tools/route/stops.tsv").open(encoding="utf-8", newline="") as stream:
            visits = [row["region"] for row in csv.DictReader(stream, delimiter="\t")]
        self.assertTrue(regions <= set(visits))
        self.assertEqual("NZ", next(region for region in visits if region in regions))
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                self.assertTrue(pack["google"]["tracker_world_facts"].strip())
                hint = pack["tv"]["journey_facts_empty"]
                self.assertTrue(hint.strip())
                regional = TV / (tag + ".json")
                dictionary = regional if regional.exists() else TV / (tag.split("-")[0] + ".json")
                self.assertEqual(read(dictionary)["journey_facts_empty"], hint)
        self.assertEqual("Schon gewusst?", self.packs["de"]["google"]["tracker_world_facts"])
        self.assertIn("Neuseeland", self.packs["de"]["tv"]["journey_facts_empty"])

    def test_traditions_text_and_controls(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                for code in self.traditions:
                    self.assertTrue(pack["google"][code + "_country_name"].strip())
                    self.assertTrue(pack["google"][code + "_tradition"].strip())
                for key in ("traditions-world", "traditions-prev", "traditions-next"):
                    self.assertTrue(pack["google"][key].strip())
                self.assertIn(pack["google"]["scene_traditions"], pack["tv"]["guide"])
                self.assertIn("OK", pack["tv"]["traditions_map"])
                self.assertIn(pack["google"]["traditions-world"], pack["tv"]["traditions_detail"])

    def test_express_messages_and_remote_controls(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                messages = {k: v for k, v in pack["google"].items() if k.startswith("elfexpress_")}
                self.assertEqual(27, len(messages))
                self.assertTrue(all(v.strip() for v in messages.values()))
                counter = messages["elfexpress_sleigh_counter"]
                self.assertIn("{current}", counter)
                self.assertIn("{total}", counter)
                self.assertIn("OK", pack["tv"]["express_nav"])
                self.assertIn("express_sort", pack["tv"])
                self.assertIn("express_ten", pack["tv"])

    def test_snowball_messages_and_remote_controls(self):
        for tag, pack in self.packs.items():
            with self.subTest(tag=tag):
                counter = pack["google"]["snowball_remaining"]
                for field in ("{{remaining}}", "{{total}}"):
                    self.assertIn(field, counter)
                tv = pack["tv"]
                for key, count in (("quick", "25"), ("arena", "100")):
                    self.assertIn(count, tv["snow_" + key + "_info"])
                self.assertIn("OK", tv["snow_nav"])
                self.assertIn(tv["snow_nav"], tv["guide"])
                self.assertNotEqual(tv["snow_win"], tv["snow_lose"])

    def test_german_originals(self):
        google = self.packs["de"]["google"]
        assets = MAIN / "assets"
        for key, text in read(assets / "dorf/de.json").items():
            self.assertEqual(text, google[key])
        for key, text in read(assets / "codelab/de.json").items():
            self.assertEqual(text, google["codelab-" + key])
        book = "\n\n".join("\n".join(page) for page in google["pages"])
        self.assertEqual((assets / "storybook/de.txt").read_text().rstrip(), book)
        self.assertEqual("Weihnachtsdorf TV", self.packs["de"]["tv"]["welcome"])
        self.assertEqual("Gute Reise!", self.packs["de"]["tv"]["voyage"])
        self.assertEqual("Frohes Fest!", self.packs["de"]["tv"]["holidays"])
        self.assertEqual("Christmas Village TV", self.packs["en"]["tv"]["welcome"])

    def test_missing_tv_text_uses_english_and_templates_keep_local_buttons(self):
        self.assertEqual("Test · Retour", resolve("fr", {"back": "Retour"},
                         {"example": "Test · {back}"}, {})["example"])
        for template in ("{example}", "{missing}"):
            with self.assertRaises(ValueError):
                resolve("en", {}, {"example": template}, {})

    def test_dictionaries_have_all_translatable_terms(self):
        # Shared button templates can be overridden when the language needs a different order.
        base = read(TV / "en.json")
        shared = {"welcome", "read_ok", "selfie", "left_way", "right_way"}
        terms = {key for key, value in base.items() if "{" not in value} - shared
        for tag in self.packs:
            dictionary = read(TV / (tag.split("-")[0] + ".json"))
            self.assertFalse(terms - dictionary.keys(), (tag, terms - dictionary.keys()))
