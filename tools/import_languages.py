#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Assemble offline TV language packs. Only the optional Web refresh requires a checkout."""

import argparse
from hashlib import sha256
import json
from pathlib import Path
import re
import sys

from web_reference import CHECKOUT, PIN, ROOT, validate_source

MAIN = ROOT / "santa-tracker/src/main"
PACKS = MAIN / "assets/i18n"
MANIFEST = MAIN / "assets/legal/languages-sources.json"
TV = ROOT / "translations"
KEYS = """
santatracker santasvillage village_explore play featured scene_family explore fullscreen help
scene_railroad scene_santaselfie scene_elfmaker scene_ollieundersea scene_codelab
scene_gumball scene_presentbounce scene_elfexpress scene_snowball
scene_traditions scene_translations scene_build scene_quickdraw scene_canvas scene_snowbox
scene_jetpack scene_santasearch scene_dash
scene_elfski scene_seasonofgiving scene_racer nonprofit-instruction-coloring
scene_videoscene_likealight scene_videoscene_yulelog scene_videoscene_penguinproof
countdown_days countdown_hours countdown_minutes countdown_seconds countdown_until
holiday_message_0 language select-language back_to_previous_page close next
gameover pause playagain score time level gotovillage railroad_throw
scene_codeboogie scene_jamband scene_wrap error-try-again
scene_mercator scene_glider scene_runner
scene_snowdodgeball scene_presentdrop
scene_boatload scene_matching scene_postcard scene_latlong
tracker_arrival tracker_arriving_in tracker_current_stop tracker_departing_in tracker_distance_travelled
tracker_gifts_delivered tracker_next_stop tracker_see_route tracker_stats tracker_track tracker_travelogue
tracker_time_from_you_one tracker_time_from_you_many tracker_world_facts
tracker_santa_update_1 tracker_flight_start tracker_flight_nearby
""".split()
# Four Family Guide sections and ten playable cards from static/scenes/familyguide/js/strings.js.
# Keep Google's text intact. The TV displays its own map instructions and omits the cinema intro.
FAMILY_GUIDE = ["familyguide_title", "familyguide_body", "familyguide_card_age"]
for group in range(1, 5):
    FAMILY_GUIDE.extend((f"familyguide_nav_link_{group:02}", f"familyguide_group_{group:02}_title",
                         f"familyguide_group_{group:02}_body"))
FAMILY_GUIDE.extend(f"familyguide_card_{card:02}_body" for card in (1, 3, 4, 5, 6, 9, 10, 11, 12, 16))

# Keep the offline mailbox separate from sharing, downloads and branded stamps.
POSTCARD_UI = """
postcard_mailbox_label postcard_mailbox_empty postcard_journal_title postcard_close_mailbox
postcard_flip postcard_flip_to_back postcard_flip_to_front postcard_previous postcard_next
postcard_view_all postcard_back_to_carousel postcard_next_stop postcard_recipient_name
postcard_recipient_street postcard_recipient_city postcard_santa_signature
""".split()
POSTCARD_FALLBACKS = [f"postcard_fallback_note_{i}" for i in range(1, 6)]
REFERENCE = re.compile(r"(?<!\{)\{([a-z][a-zA-Z0-9_-]*)\}(?!\})")


def unique(items):
    result = {}
    for key, value in items:
        if key in result:
            raise ValueError(f"Duplicate key {key}")
        result[key] = value
    return result


def read(path):
    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique)


def encoded(value):
    return (json.dumps(value, ensure_ascii=False, sort_keys=True, indent=2) + "\n").encode()


def digest(data):
    return sha256(data).hexdigest()


def web_inputs(repo):
    sources = {}
    def load(name):
        data = (repo / name).read_bytes()
        sources[name] = digest(data)
        return data.decode()

    model = load("static/scenes/storybook/js/model.js")
    pages = [re.findall(r"_msg\x60(\w+)\x60", block)
             for block in re.findall(r"text:\s*\[([^\]]+)\]", model)]
    if len(pages) != 22 or sum(map(len, pages)) != 32 or not all(pages):
        raise ValueError("Review story layout before importing changed pages")
    traditions = re.findall(r'msgid="([a-z_-]+)"', load("static/scenes/traditions/index.html"))
    if len(set(traditions)) != 43 or sum(k.endswith("_tradition") for k in traditions) != 20:
        raise ValueError("Review changed Holiday Traditions messages")
    translations = sorted(set(re.findall(r'msgid="([\w-]+)"', load("static/scenes/translations/index.html"))))
    if len(translations) != 26 or "detected" not in translations:
        raise ValueError("Review changed Translations language selectors")
    messages = {f.stem: json.loads(load("_messages/" + f.name))
                for f in sorted((repo / "_messages").glob("*.json"))}
    if {f.stem for f in (repo / "_messages_postcards").glob("*.json")} != messages.keys():
        raise ValueError("Review postcard language coverage before importing")
    postcards = {tag: json.loads(load(f"_messages_postcards/{tag}.json"), object_pairs_hook=unique)
                 for tag in messages}
    notes = [key for key in postcards["en"] if key.startswith("postcard_note_")]
    if len(notes) != 301:
        raise ValueError("Review the postcard city list before importing")
    english = messages["en"]
    sketch = load("static/scenes/speedsketch/js/constants.js")
    words = json.loads(re.search(r"WORDS:\s*(\[[^\]]+\])", sketch)[1])
    if len(set(words)) != 31:
        raise ValueError("Review Speed Sketch vocabulary before updating its local matcher")
    drawing = ["speedsketch_item~" + ("santa claus" if w == "santa" else w) for w in words]
    keys = KEYS + FAMILY_GUIDE + traditions + translations + drawing + [
        k for k in english if k.startswith(("codelab-", "elfexpress_", "snowball_", "snowdodgeball_", "buildandbolt-", "quickdraw-", "santasearch_")) and "mwc-promo" not in k]
    # The final map also includes Mongolia and South Africa. Their names
    # appear in the same catalogs as quiz answers, outside the HTML list.
    countries = re.findall(r'msgid="([a-z]+_country_name)"', load("static/scenes/mercator/index.html"))
    if len(set(countries)) != 117:
        raise ValueError("Review the Map Quiz country labels")
    keys.extend(countries + ["trivia_hard_009_answer2", "trivia_beginner_095_answer1"])
    # The TV editor supports both dance modes but does not publish dances online.
    keys.extend(k for k in english if k.startswith(("codeboogie-", "wrapbattle_"))
                and k not in ("codeboogie-share-moves", "codeboogie-mode-freestyle-description"))
    # Only the five organizations and the painting instruction used in the offline gallery.
    keys.extend(f"nonprofit-{org}-{field}" for org in ("khan", "lwb", "code", "donorschoose", "pratham")
                for field in ("type", "description"))
    # The pinned release contains these six strings only in the source catalog.
    source = json.loads(load("en_src_messages.json"))
    snow = {k: v["message"] for k, v in source.items() if k.startswith(("snowball_mode_", "snowball_gameover_"))}
    if len(snow) != 6:
        raise ValueError("Review Snowball mode and result strings")
    result = {}
    for tag, data in messages.items():
        def text(key):
            value = data.get(key, {}).get("message")
            if not value:
                print(f"{tag}: using English for {key}", file=sys.stderr)
                return english[key]["message"]
            return value
        pack = {key: text(key) for key in keys}
        # Resolve {city} on the TV from our own itinerary, not in the TV template expander.
        for key in POSTCARD_UI + POSTCARD_FALLBACKS + notes:
            value = postcards[tag].get(key, {}).get("message")
            city = key == "postcard_next_stop" or key in POSTCARD_FALLBACKS
            if not isinstance(value, str) or not value.strip() or value.count("{city}") != int(city):
                raise ValueError(f"{tag}: missing or invalid postcard message {key}")
            pack[key] = value
        for key, fallback in snow.items():
            pack.setdefault(key, data.get(key, {}).get("message") or fallback)
        pack["pages"] = [[text(key) for key in page] for page in pages]
        result[tag] = pack
    return sources, result


def resolve(tag, originals, shared, overrides):
    # Templates reference translated buttons, directions and game titles by key.
    values = {**originals, **shared, **overrides}
    expanded = {}
    def expand(key, stack=()):
        if key in expanded:
            return expanded[key]
        if key in stack or key not in values:
            raise ValueError(f"{tag}: cyclic or missing reference {key} in {stack}")
        val = values[key]
        if not isinstance(val, str) or not val.strip():
            raise ValueError(f"{tag}: empty or invalid {key}")
        result = REFERENCE.sub(lambda m: expand(m[1], stack + (key,)), val)
        expanded[key] = result
        return result

    for key in shared:
        expand(key)
    return expanded


def compile_packs(repo=None):
    if repo is not None:
        sources, web = web_inputs(validate_source(repo))
    else:
        saved = read(MANIFEST)
        if saved["web"] != PIN:
            raise ValueError("Refresh the Web inputs at the approved revision")
        sources = saved["sha256"]
        web = {}
        for tag, expected in saved["originals"].items():
            data = read(PACKS / (tag + ".json"))["google"]
            if digest(encoded(data)) != expected:
                raise ValueError(f"Unexpected change in {tag} Google strings")
            web[tag] = data

    tv = {file.stem: read(file) for file in sorted(TV.glob("*.json"))}
    used = set()
    packs = {}
    for tag, original in web.items():
        base = tag.partition("-")[0]
        if base not in tv:
            raise ValueError(f"{tag}: missing TV dictionary for {base}")
        used.add(base)
        overrides = tv[base]
        if tag != base and tag in tv:
            overrides = {**overrides, **tv[tag]}
            used.add(tag)
        unknown = overrides.keys() - tv["en"].keys()
        if unknown:
            raise ValueError(f"{tag}: unknown keys {sorted(unknown)}")
        translated = resolve(tag, original, tv["en"], overrides)
        packs[tag] = {"google": original, "tv": {k: translated[k] for k in tv["en"]}}
    if used != tv.keys():
        raise ValueError(f"Unused translations {sorted(tv.keys() - used)}")

    files = {}
    for tag, pack in packs.items():
        for key, value in pack["tv"].items():
            def fields(text):
                return sorted(re.findall(r"\{[0-9]+\}", text))
            if fields(value) != fields(packs["en"]["tv"][key]):
                raise ValueError(f"{tag}: changed placeholders in {key}")
        files[PACKS / (tag + ".json")] = encoded(pack)

    manifest = dict(web=PIN, sha256=sources,
                    originals={tag: digest(encoded(data)) for tag, data in web.items()},
                    tv={name: digest((TV / (name + ".json")).read_bytes()) for name in tv},
                    generated={str(f.relative_to(MAIN).as_posix()): digest(b) for f, b in files.items()})
    files[MANIFEST] = encoded(manifest)
    return files


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--web", nargs="?", const=CHECKOUT, type=Path,
                        help="Refresh Google strings from the approved offline checkout")
    parser.add_argument("--check", action="store_true", help="Compare without writing")
    args = parser.parse_args()
    files = compile_packs(args.web)
    if set(PACKS.glob("*.json")) - files.keys():
        raise ValueError("Unexpected language packs. Review them before continuing.")
    for path, data in files.items():
        if args.check:
            if not path.exists() or path.read_bytes() != data:
                raise ValueError(f"Out of date: {path.name}")
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
    print("Verified" if args.check else "Built", len(files) - 1, "offline language packs.")


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, OSError) as exc:
        sys.exit(f"Language pack check failed. {exc}")
