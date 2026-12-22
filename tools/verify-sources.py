#!/usr/bin/env python3
# Copyright 2026 Weihnachtsdorf TV contributors. SPDX-License-Identifier: Apache-2.0
"""Check bundled resources and optionally compare the original Web checkout, offline."""

import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET

from import_collection import check as verify_collection
from web_reference import PIN as WEB_REV, validate_source, village_web_manifests


ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "santa-tracker/src/main"
LEGAL = MAIN / "assets/legal"


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def verify_file(root, name, expected):
    path = (root / name).resolve()
    require(root in path.parents and path.is_file(), f"Missing or invalid path: {name}")
    require(hashlib.sha256(path.read_bytes()).hexdigest() == expected, f"Hash mismatch: {name}")


def merge(group, entries):
    for name, digest in entries.items():
        require(group.setdefault(name, digest) == digest, f"Conflicting hashes for {name}")


def verify_tracker_map(data):
    """Check the complete catalog without needing Node, Sharp or the Web checkout."""
    require(data["web"] == WEB_REV, "Tracker map Web pin mismatch")
    require(data["artworkLicense"] == "CC-BY-4.0" and data["codeLicense"] == "Apache-2.0"
            and "Google LLC" in data["credit"] and data["changes"], "Missing tracker map attribution")
    sources, outputs = data["sha256"], data["generated"]
    folder = "assets/tracker/map/"
    images = "static/img/tracker/"
    sleigh = "static/img/sleigh/"
    copies = {folder + name: images + name for name in (
        "marker.png", "northpole.png", "default0.png", "default1.png", "default2.png", "default3.png")}
    copies.update({folder + name: sleigh + name for name in ("chimney0.gif", "chimney1.gif")})
    layers = {f"sleigh-{direction}-{part}" for direction in ("n", "ne", "e", "se", "s", "sw", "w", "nw")
              for part in ("back", "santa", "front")} | {"effects"}
    references = {"LICENSE", "static/src/deps/mapstyles.json", "static/src/elements/santa-santa.js",
                  "static/scenes/modvil/index.html", "static/scenes/modvil/index.scss",
                  "static/scenes/modvil/img/divider-tracker.svg",
                  "static/src/elements/santa-santa.scss"}
    references.update("static/scenes/modvil/elements/" + name for name in (
        "maputils.js", "modvil-tracker.js", "modvil-tracker.scss", "modvil-tracker-stats.js",
        "modvil-tracker-stats.scss", "modvil-tracker-photos.js"))
    require(set(sources) == references | set(copies.values()) | {sleigh + n + ".svg" for n in layers},
            "Unexpected tracker map input catalog")
    require(set(outputs) == set(copies) | {folder + n + ".webp" for n in layers} | {folder + "divider-tracker.png"},
            "Unexpected tracker map output catalog")
    for output, original in copies.items():
        require(outputs[output] == sources[original], f"Expected an unchanged source for {output}")
    verify_file(LEGAL, "Google-Santa-Tracker-Web.txt", sources["LICENSE"])
    # Protect the reviewed source hashes even in source archives without a Web clone.
    inputs = json.dumps(sources, sort_keys=True, separators=(",", ":")).encode("ascii")
    require(hashlib.sha256(inputs).hexdigest() == "9c8ae3f2418bb36bf2091d19690032cf3721f976a101f1f35ec3a4cdca48d35a",
            "Tracker map input digests differ from the approved Web sources")


def verify_tracker_postcards(data):
    """Verify all approved postcard inputs and the exact offline selection."""
    require(data["web"] == WEB_REV, "Tracker postcard Web pin mismatch")
    require(data["artworkLicense"] == "CC-BY-4.0" and data["codeLicense"] == "Apache-2.0"
            and "Google LLC" in data["credit"] and "GeoNames" in data["index"]["credit"]
            and data["changes"], "Missing tracker postcard attribution")
    sources, outputs = data["sha256"], data["generated"]
    folder = "assets/tracker/postcards/"
    images = "static/img/postcards/"
    index = "tools/route/postcards.tsv"
    expected = "866ed3d595d43ba87337ee3660fa107b25fb775f875b3ba1bd81f3b2d828a1f2"
    require(data["index"]["source"] == index and data["index"]["sourceSHA256"] == expected
            and outputs.get(folder + "index.tsv") == expected, "Unexpected tracker postcard index")
    verify_file(ROOT, index, expected)
    rows = (ROOT / index).read_text(encoding="utf-8").splitlines()[1:]
    cards = {row.split("\t")[-1] for row in rows}
    require(len(cards) == len(rows) == data["index"]["postcards"], "Unexpected postcard count")
    copies = {folder + n + ".webp": images + n + "_1200.webp" for n in cards}
    copies.update({folder + n: images + n for n in ("mailbox.png", "postcard_postmark.png")})
    vectors = {"postcard_stamp", "sticker_cookie", "sticker_santa", "sticker_reindeer",
               "sticker_sleigh", "sticker_presents"}
    references = {"LICENSE"}
    references.update("static/scenes/modvil/elements/" + n for n in (
        "postcards-data.js", "modvil-tracker.js", "modvil-tracker-mailbox.js",
        "modvil-tracker-mailbox.scss", "modvil-tracker-postcard.js", "modvil-tracker-postcard.scss"))
    require(set(sources) == references | set(copies.values()) | {images + n + ".svg" for n in vectors},
            "Unexpected tracker postcard input catalog")
    require(set(outputs) == {folder + "index.tsv"} | set(copies) | {folder + n + ".png" for n in vectors},
            "Unexpected tracker postcard output catalog")
    for output, original in copies.items():
        require(outputs[output] == sources[original], f"Expected an unchanged source for {output}")
    verify_file(LEGAL, "Google-Santa-Tracker-Web.txt", sources["LICENSE"])
    inputs = json.dumps(sources, sort_keys=True, separators=(",", ":")).encode("ascii")
    require(hashlib.sha256(inputs).hexdigest() == "85e1bfb74aed683c4c1c68f9764c761e5b292c1a3c0e0019825aba6ed6c75160",
            "Tracker postcard input digests differ from the approved Web sources")


def verify_tracker(sources):
    main = ROOT / "tracker/src/main"
    manifest = ET.parse(main / "AndroidManifest.xml")
    require(not any(item.tag.startswith("uses-permission") for item in manifest.getroot()),
            "Unexpected tracker permission")
    expected = {}
    for part in ("route", "art"):
        subprocess.run([sys.executable, str(ROOT / f"tools/import-tracker-{part}.py"), "--check"],
                       check=True, stdout=subprocess.DEVNULL)
        data = json.loads((main / f"assets/legal/tracker-{part}.json").read_text(encoding="utf-8"))
        if part == "route":
            require(data["web"] == WEB_REV, "Tracker Web pin mismatch")
            merge(sources, data["sha256"])
        merge(expected, data["generated"])
    for part, check in (("map", verify_tracker_map), ("postcards", verify_tracker_postcards)):
        data = json.loads((main / f"assets/legal/tracker-{part}.json").read_text(encoding="utf-8"))
        check(data)
        merge(sources, data["sha256"])
        merge(expected, data["generated"])
    for name, digest in expected.items():
        verify_file(main, name, digest)
    packaged = {item.relative_to(main).as_posix() for folder in ("assets/tracker", "res/raw")
                for item in (main / folder).rglob("*") if item.is_file() and not item.name.startswith(".")}
    require(packaged == set(expected), "Tracker assets differ from recorded outputs")
    return len(expected)


def verify_launcher(data):
    """Keep the two launcher locales in sync across release and debug builds."""
    banners = set()
    digests = set()
    for locale, title in (("", "Christmas Village TV"), ("-de", "Weihnachtsdorf TV")):
        banner = f"res/drawable{locale}-xhdpi/tv_banner.png"
        banners.add(banner)
        for variant, hashes, suffix in (("main", "androidSHA256", ""), ("debug", "debugSHA256", " · Test")):
            root = MAIN.parent / variant
            strings = ET.parse(root / f"res/values{locale}/strings.xml")
            require(strings.findtext("string[@name='app_name']") == title + suffix,
                    f"Unexpected launcher name in {variant}/res/values{locale}")
            digest = data.get(hashes, {}).get(banner)
            require(digest and digest not in digests, f"Missing or duplicate banner: {variant}/{banner}")
            digests.add(digest)
            if variant == "debug":
                verify_file(root, banner, digest)
    require(set(data["debugSHA256"]) == banners, "Unexpected debug banner entries")


def verify(web):
    android = "{http://schemas.android.com/apk/res/android}"
    manifest = ET.parse(MAIN / "AndroidManifest.xml")
    for item in manifest.getroot():
        if item.tag.startswith("uses-permission"):
            name = item.get(android + "name")
            require(name not in {"android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE"},
                    f"Unexpected network permission: {name}")

    sources, outputs = {}, verify_collection()
    for file in village_web_manifests():
        data = json.loads(file.read_text(encoding="utf-8"))
        require(data.get("web", data.get("rev")) == WEB_REV, f"Unexpected source revision in {file.name}")
        # The village importer predates the shorter field names used by the activity importers.
        merge(sources, data.get("sha256") or data["sourceSHA256"])
        merge(outputs, data.get("generated") or data["androidSHA256"])
        if file.name == "village-sources.json":
            verify_launcher(data)

    languages = {Path(p).name for p in sources if p.startswith("_messages/")}
    postcards = {Path(p).name for p in sources if p.startswith("_messages_postcards/")}
    require(len(languages) == 46 and postcards == languages, "Incomplete postcard language coverage")

    for title in ("likealight", "yulelog", "penguinproof"):
        original = f"prod/images/og/{title}.png"
        require(original in sources and outputs.get(f"assets/dorf/{title}.png") == sources[original],
                f"Expected an unchanged poster for {title}")

    lab = "static/scenes/modvil/img/modules/sciencelab"
    unchanged = {
        "assets/dorf/sciencelab_1.json": f"{lab}/1.json",
        "assets/dorf/sciencelab_2.json": f"{lab}/2.json",
        **{f"assets/dorf/{k}.json": f"static/img/card/{k}.json" for k in ("codelab", "gumball", "railroad")},
        **{f"assets/dorf/{k}_preview.png": f"static/img/scenes/{k}_2x.png" for k in ("codelab", "gumball")},
    }
    for suffix, prefix in (("drip", "14801"), ("ambience", "14802")):
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".mp3")]
        require(len(clips) == 1, f"Expected one Science Lab clip for {suffix}")
        unchanged[f"res/raw/science_{suffix}.mp3"] = clips[0]
    room = "static/scenes/modvil/img/modules/android"
    for layer in ("0", "2", "divider"):
        src = "divider.svg" if layer == "divider" else layer + ".png"
        require(f"{room}/{src}" in sources and f"assets/dorf/playroom_{layer}.webp" in outputs,
                f"Missing playroom artwork for {src}")
    for layer in (1, 3):
        unchanged[f"assets/dorf/playroom_{layer}.json"] = f"{room}/{layer}.json"
    for name, prefix in (("ambience", "14806"), ("laugh", "14807")):
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".mp3")]
        require(len(clips) == 1, f"Expected one playroom clip for {name}")
        unchanged[f"res/raw/playroom_{name}.mp3"] = clips[0]
    unchanged["assets/dorf/boatload.json"] = "static/img/card/boatload.json"
    for name in ("matching", "postcard"):
        unchanged[f"assets/dorf/{name}.png"] = f"static/img/scenes/{name}_2x.png"
    require("static/scenes/latlong/img/loading.svg" in sources and "assets/dorf/latlong.png" in outputs,
            "Missing Present Delivery preview")
    for game in ("boatload", "matching", "postcard", "latlong"):
        require(any(s.startswith(f"static/scenes/{game}/") for s in sources)
                and any(s.startswith(f"assets/{game}/") for s in outputs)
                and any(s.startswith(f"res/raw/{game}_") for s in outputs),
                f"Incomplete playroom import for {game}")
    workshop = "static/scenes/modvil/img/modules/toymaking"
    unchanged["assets/dorf/toymaking_2.json"] = f"{workshop}/2.json"
    for layer in ("0.png", "1.png", "4.png", "divider.svg"):
        require(f"{workshop}/{layer}" in sources, f"Missing workshop layer {layer}")
    for key in ("presentbounce", "elfexpress", "snowball"):
        unchanged[f"assets/dorf/{key}.json"] = f"static/img/card/{key}.json"
        unchanged[f"assets/dorf/{key}_preview.png"] = f"static/img/scenes/{key}_2x.png"
    toy_clips = {"ambience": 14805, "snowman": 14826, "jump1": 14823, "jump2": 14825, "jump3": 14824}
    for suffix, prefix in toy_clips.items():
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".mp3")]
        require(len(clips) == 1, f"Expected one workshop clip for {suffix}")
        unchanged[f"res/raw/toy_{suffix}.mp3"] = clips[0]
    kitchen = "static/scenes/modvil/img/modules/kitchen"
    unchanged["assets/dorf/kitchen_1.json"] = f"{kitchen}/1.json"
    for layer in ("0", "2", "4", "divider"):
        ext = "svg" if layer == "divider" else "png"
        require(f"{kitchen}/{layer}.{ext}" in sources and f"assets/dorf/kitchen_{layer}.webp" in outputs,
                f"Missing kitchen layer {layer}")
    require("static/src/strings/scenes.js" in sources, "Missing kitchen title mapping")
    for key in ("traditions", "translations", "buildandbolt"):
        unchanged[f"assets/dorf/{key}.json"] = f"static/img/card/{key}.json"
        unchanged[f"assets/dorf/{key}_preview.png"] = f"static/img/scenes/{key}_2x.png"
    for suffix, prefix in (("ambience", 14810), ("fire", 14815)):
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".mp3")]
        require(len(clips) == 1, f"Expected one kitchen clip for {suffix}")
        unchanged[f"res/raw/kitchen_{suffix}.mp3"] = clips[0]
    nursery = "static/scenes/modvil/img/modules/nursery"
    for layer in ("1", "3"):
        unchanged[f"assets/dorf/nursery_{layer}.json"] = f"{nursery}/{layer}.json"
    for layer, ext in (("0", "png"), ("divider", "svg")):
        require(f"{nursery}/{layer}.{ext}" in sources and f"assets/dorf/nursery_{layer}.webp" in outputs,
                f"Missing nursery layer {layer}")
    for key in ("speedsketch", "santascanvas", "snowbox"):
        unchanged[f"assets/dorf/{key}.json"] = f"static/img/card/{key}.json"
        unchanged[f"assets/dorf/{key}_preview.png"] = f"static/img/scenes/{key}_2x.png"
    for label, prefix in (("ambience", 14812), ("clap", 14813)):
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".mp3")]
        require(len(clips) == 1, f"Expected one nursery clip for {label}")
        unchanged[f"res/raw/nursery_{label}.mp3"] = clips[0]
    greenhouse = "static/scenes/modvil/img/modules/greenhouse"
    for layer in ("1", "2"):
        unchanged[f"assets/dorf/greenhouse_{layer}.json"] = f"{greenhouse}/{layer}.json"
    for name in ("0.png", "3.png", "divider.svg"):
        asset = name.replace(".svg", ".webp")
        require(f"{greenhouse}/{name}" in sources and f"assets/dorf/greenhouse_{asset}" in outputs,
                f"Missing greenhouse layer {name}")
    for key in ("jetpack", "santasearch", "penguindash"):
        unchanged[f"assets/dorf/{key}.json"] = f"static/img/card/{key}.json"
        unchanged[f"assets/dorf/{key}_preview.png"] = f"static/img/scenes/{key}_2x.png"
    for label, prefix in (("ambience", 14829), ("swing", 14828)):
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".mp3")]
        require(len(clips) == 1, f"Expected one greenhouse clip for {label}")
        unchanged[f"res/raw/greenhouse_{label}.mp3"] = clips[0]
    wrapping = "static/scenes/modvil/img/modules/wrapping"
    for layer in ("1", "2"):
        unchanged[f"assets/dorf/wrapping_{layer}.json"] = f"{wrapping}/{layer}.json"
    for layer in ("0", "3", "divider"):
        require(f"{wrapping}/{layer}.svg" in sources and f"assets/dorf/wrapping_{layer}.webp" in outputs,
                f"Missing Gift Wrapping layer {layer}")
    for key in ("elfski", "seasonofgiving", "racer"):
        unchanged[f"assets/dorf/{key}.json"] = f"static/img/card/{key}.json"
        unchanged[f"assets/dorf/{key}_preview.png"] = f"static/img/scenes/{key}_2x.png"
    for label, prefix in (("ambience", 14817), ("elfslide", 14818), ("package2", 14819),
                          ("package1", 14820), ("press", 14821)):
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".mp3")]
        require(len(clips) == 1, f"Expected one Gift Wrapping clip for {label}")
        unchanged[f"res/raw/wrapping_{label}.mp3"] = clips[0]
    require("static/scenes/modvil/img/modules/footer/0.svg" in sources and
            "assets/dorf/footer_0.webp" in outputs, "Missing village finale artwork")
    for key in ("snowdodgeball", "presentdrop"):
        unchanged[f"assets/dorf/{key}.json"] = f"static/img/card/{key}.json"
    unchanged["assets/dorf/presentdrop_preview.png"] = "static/img/scenes/presentdrop_2x.png"
    dodge = "static/scenes/snowdodgeball/img"
    for side in ("front", "back", "side"):
        for team, folder in (("a", "bolt"), ("b", "snowdodgeball")):
            name = f"players/{team}/{side}.json"
            unchanged[f"assets/{folder}/{name}"] = f"{dodge}/{name}"
    for color in ("blue", "red"):
        for state in ("true", "false"):
            gift = f"gift_{color}_{state}.png"
            unchanged[f"assets/snowdodgeball/{gift}"] = f"{dodge}/{gift}"
    require(f"{dodge}/snowball.svg" in sources and "assets/snowdodgeball/snowball.webp" in outputs,
            "Missing Snow Dodgeball projectile")
    for name in ("chimneys", "environment", "level-bg", "level-fg", "mountains", "player-rails", "player"):
        unchanged[f"assets/presentdrop/{name}.png"] = f"static/scenes/presentdrop/img/{name}.png"
    gym = "static/scenes/modvil/img/modules/gym"
    for layer in ("1", "2"):
        unchanged[f"assets/dorf/gym_{layer}.json"] = f"{gym}/{layer}.json"
    for layer, ext in (("0", "png"), ("divider", "svg")):
        require(f"{gym}/{layer}.{ext}" in sources and f"assets/dorf/gym_{layer}.webp" in outputs,
                f"Missing Reindeer Gym layer {layer}")
    for key in ("mercator", "glider", "runner"):
        unchanged[f"assets/dorf/{key}.json"] = f"static/img/card/{key}.json"
        unchanged[f"assets/dorf/{key}_preview.png"] = (
            "prod/images/og/glider.png" if key == "glider" else f"static/img/scenes/{key}_2x.png")
        for script in ("constants", "game"):
            require(f"static/scenes/{key}/js/{script}.js" in sources, f"Missing {key} {script}")
    for name in ("bg-tile-layer1", "bg-tile-layer2", "bg-windows-repeating", "ceiling-repeating"):
        unchanged[f"assets/runner/{name}.png"] = f"static/scenes/runner/img/{name}.png"
    require("static/scenes/mercator/js/levels.js" in sources and
            "assets/mercator/levels.bin" in outputs and "assets/traditions/land.bin" in outputs,
            "Missing Map Quiz level data or offline map")
    require("assets/glider/buildings.tsv" in outputs and
            all(f"assets/glider/hit-house-{i:02d}.webp" in outputs for i in range(1, 25)),
            "Missing Elf Glider buildings")
    for group, clips in (
            ("gym", {"ambience": 14899, "grunt4": 14900, "grunt3": 14901, "grunt2": 14902, "grunt1": 14903}),
            ("mercator", {"success": 5745, "place": 5746, "pickup": 5747, "nextlevel": 5748}),
            ("glider", {"wind": 5968, "drop": 5969}),
            ("presentdrop", {"drop": 696, "pull": 703}),
            ("runner", {"present": 6064, "jump2": 6065, "jump1": 6066})):
        ext = "mp3" if group == "gym" else "ogg"
        for label, number in clips.items():
            files = [s for s in sources if s.startswith(f"static/audio/{number}_") and s.endswith("." + ext)]
            require(len(files) == 1, f"Expected one recording for {group} {label}")
            unchanged[f"res/raw/{group}_{label}.{ext}"] = files[0]
    disco = "static/scenes/modvil/img/modules/disco"
    for layer in ("1", "2"):
        unchanged[f"assets/dorf/disco_{layer}.json"] = f"{disco}/{layer}.json"
    for layer, ext in (("0", "png"), ("divider", "svg")):
        require(f"{disco}/{layer}.{ext}" in sources and f"assets/dorf/disco_{layer}.webp" in outputs,
                f"Missing Christmas Disco layer {layer}")
    for key in ("codeboogie", "jamband", "wrapbattle"):
        unchanged[f"assets/dorf/{key}.json"] = f"static/img/card/{key}.json"
        unchanged[f"assets/dorf/{key}_preview.png"] = f"static/img/scenes/{key}_2x.png"
    for prefix, label in ((14890, "kick"), (14898, "ambience")):
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".mp3")]
        require(len(clips) == 1, f"Expected one Christmas Disco clip for {label}")
        unchanged[f"res/raw/disco_{label}.mp3"] = clips[0]
    for game, reference, folder, files in (
            ("codeboogie", "js/levels.js", "boogie", ("art.bin", "index.tsv", "levels.tsv")),
            ("jamband", "js/instruments.js", "jam", ("art.bin", "catalog.tsv")),
            ("wrapbattle", "js/levels.js", "battle", ("levels.txt", "poses.txt"))):
        require(f"static/scenes/{game}/{reference}" in sources, f"Missing {game} reference")
        for name in files:
            require(f"assets/{folder}/{name}" in outputs, f"Missing {game} resource {name}")
    ski = "static/scenes/elfski"
    unchanged["assets/ski/elf.png"] = f"{ski}/models/elf-tidy.png"
    unchanged["assets/ski/tiles.png"] = f"{ski}/img/tiles.png"
    require(all(f"{ski}/models/elf-ski.{ext}" in sources for ext in ("gltf", "bin"))
            and "static/third_party/lib/noise/noise.js" in sources
            and all(f"assets/ski/{name}.bin" in outputs for name in ("elf", "present", "noise")),
            "Missing Elf Ski model or terrain data")
    for motif in ("khan-academy", "libraries-without-borders", "code", "donors-choose", "pratham-books"):
        require(f"static/scenes/seasonofgiving/img/color-guide--{motif}.svg" in sources,
                f"Missing ornament for {motif}")
    require("assets/giving/art.bin" in outputs and "assets/giving/catalog.tsv" in outputs,
            "Missing Season of Giving artwork")
    for name in ("reindeer", "santa-sleigh", "surround", "tree", "present"):
        unchanged[f"assets/racer/{name}.png"] = f"static/scenes/racer/img/{name}.png"
    for name in ("birds", "clock", "clouds", "danger", "fire", "goal", "items", "player"):
        unchanged[f"assets/jetpack/{name}.png"] = f"static/scenes/jetpack/img/{name}.png"
    for name in ("museum", "secretlab", "mountains", "beach"):
        require(f"static/scenes/santasearch/img/maps/{name}.svg" in sources and
                all(f"assets/search/{name}.{ext}" in outputs for ext in ("bin", "tsv")),
                f"Missing Santa Search scene {name}")
    require("static/scenes/penguindash/js/config/levels.js" in sources and "assets/penguin/levels.txt" in outputs,
            "Missing Penguin Dash tracks")
    originals = {digest for name, digest in sources.items() if name.startswith("static/audio/")}
    for label, count in (("jetpack", 9), ("search", 8), ("penguin", 10),
                         ("ski", 1), ("giving", 3), ("racer", 11),
                         ("boogie", 22), ("jam", 31), ("battle", 41)):
        clips = [v for k, v in outputs.items() if k.startswith(f"res/raw/{label}_") and k.endswith(".ogg")]
        require(len(clips) == count and all(c in originals for c in clips), f"Unexpected {label} recordings")
    translations = "static/scenes/translations/"
    queries = {item.get(android + "name") for item in manifest.findall("./queries/intent/action")}
    require("android.intent.action.TTS_SERVICE" in queries, "Missing offline voice service query")
    for key in ("index.html", "js/scene.js", "js/constants.js", "translations-scene.scss",
                "sass/_elves.scss", "sass/_google-home.scss"):
        require(translations + key in sources, f"Missing Translations input {key}")
    for name in ("room", "desk", "elves", "eyes_0", "eyes_1", "speaker", "warm", "cool", "waves",
                 "arrows", "arrow-key-left", "arrow-key-right", "play", "shuffle", "dropdown-arrow",
                 "dropdown-arrow-active", "elf_0", "elf_1", "elf_2", "elf_3"):
        require(f"assets/translations/{name}.png" in outputs, f"Missing Translations layer {name}")
    require("assets/translations/phrases.tsv" in outputs, "Missing Translations phrase table")
    for i, cue in enumerate(("santaclaus", "hohoho", "happynewyear", "seasonsgreetings")):
        clips = [s for s in sources if s.endswith(f"_translations_elf_{cue}.ogg")]
        require(len(clips) == 1, f"Expected one Elvish recording for {cue}")
        unchanged[f"res/raw/translation_elf_{i}.ogg"] = clips[0]
    traditions = "static/scenes/traditions/"
    for key in ("index.html", "index.js", "js/traditions.js", "traditions-scene.scss", "img/traditions_icon.svg"):
        require(traditions + key in sources, f"Missing Holiday Traditions input {key}")
    for code in "us mx gt ca ar br fi is uk gh fr de gr kg kr ru lt ph au nz".split():
        unchanged[f"assets/traditions/{code}.png"] = traditions + f"img/country/{code}.png"
    for size in ("small", "large"):
        unchanged[f"assets/traditions/pins_{size}.png"] = traditions + f"img/pins_{size}_2x.png"
    for name in ("countries.txt", "land.bin", "icon.png", "globe.png", "previous.png", "next.png"):
        require("assets/traditions/" + name in outputs, f"Missing Holiday Traditions output {name}")
    for suffix, prefix in (("maker_music.ogg", 13622), ("village_tap.mp3", 842)):
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(Path(suffix).suffix)]
        require(len(clips) == 1, f"Expected a single original recording for {suffix}")
        unchanged["res/raw/" + suffix] = clips[0]
    for number in (1, 2):
        image = f"puzzle-{number}.png"
        unchanged[f"assets/codelab/{image}"] = f"static/scenes/codelab/img/{image}"
    code_clips = {"fail": 5764, "huh": 5765, "walk": 5766, "success": 5767,
                  "place": 5768, "pickup": 5769, "trash": 5801, "connect": 5832}
    for suffix, prefix in code_clips.items():
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".mp3")]
        require(len(clips) == 1, f"Expected one Code Lab clip for {suffix}")
        unchanged[f"res/raw/code_{suffix}.mp3"] = clips[0]
    gum_clips = {"goal": 511, "bounce3": 512, "bounce2": 513, "bounce1": 514,
                 "factory": 515, "fall": 516, "turn3": 517, "turn2": 518, "turn1": 519,
                 "roll": 520, "drop": 522, "close": 726, "open": 843, "level": 13627}
    for suffix, prefix in gum_clips.items():
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".ogg")]
        require(len(clips) == 1, f"Expected one Gumball clip for {suffix}")
        unchanged[f"res/raw/gum_{suffix}.ogg"] = clips[0]
    bounce_clips = {"wall4": 8054, "wall3": 8055, "wall2": 8056, "wall1": 8057,
                    "spring2": 8058, "spring1": 8059, "button": 8082, "belt": 8083,
                    "fall": 8176, "error": 8177, "reverse": 8178, "bounce": 8180, "goal": 13624}
    for suffix, prefix in bounce_clips.items():
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".ogg")]
        require(len(clips) == 1, f"Expected one Present Bounce clip for {suffix}")
        unchanged[f"res/raw/pb_{suffix}.ogg"] = clips[0]
    for config in ("levels", "materials", "styles"):
        require(f"static/scenes/presentbounce/js/config/{config}.js" in sources,
                f"Missing Present Bounce input for {config}")
    express = "static/scenes/elfexpress/"
    layers = [Path(s).stem for s in sources if s.startswith(express + "img/") and s.endswith(".svg")]
    require(len(layers) == 81 and all(f"assets/elfexpress/{key}.webp" in outputs for key in layers),
            "Expected all 81 Elf Express layers and their WebP outputs")
    for name in ("constants.js", "index.js", "index.css", "index.html", "renderer.js", "snowman.js"):
        require(express + name in sources, f"Missing Elf Express input for {name}")
    require("assets/elfexpress/waves.txt" in outputs, "Expected Elf Express wave definitions")
    express_clips = {"miss1": 694, "miss2": 695, "pick1": 697, "pick2": 698, "pick3": 699, "cheer": 10462}
    for suffix, prefix in express_clips.items():
        clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".ogg")]
        require(len(clips) == 1, f"Expected one Elf Express clip for {suffix}")
        unchanged[f"res/raw/express_{suffix}.ogg"] = clips[0]
    snow = "static/scenes/snowball/"
    for name in ("sleigh", "tiles", "parachute", "parachute-button", "powerup-1",
                 "shield-gift", "snowball", "item-frame"):
        unchanged[f"assets/snowball/{name}.png"] = snow + f"img/{name}.png"
    for name in ("models/elf-animated.gltf", "models/elf-animated.bin", "js/snowball-game.js",
                 "js/snowball/components/game-map.js", "js/snowball/levels/local-level.js",
                 "img/elves-parachuting.svg", "index.scss"):
        require(snow + name in sources, f"Missing Snowball Storm input for {name}")
    for name in ("pause", "gameover", "gameover-lose"):
        require("static/img/overlay/" + name + ".svg" in sources, f"Missing Snowball overlay for {name}")
    for name in ("elf.bin", "modes.txt", "cloud.webp", "arrival.webp", "lose.webp"):
        require("assets/snowball/" + name in outputs, f"Missing Snowball Storm output for {name}")
    for effect, ids in {"toss": (12889, 12890), "hit": (12888, 12887, 12886),
                        "frozen": (12885, 12884, 12883), "pick": (13623, 13625)}.items():
        for i, prefix in enumerate(ids, 1):
            clips = [s for s in sources if s.startswith(f"static/audio/{prefix}_") and s.endswith(".ogg")]
            require(len(clips) == 1, f"Expected one Snowball Storm clip for {prefix}")
            unchanged[f"res/raw/snow_{effect}{i}.ogg"] = clips[0]
    bolt = "static/scenes/buildandbolt/"
    for actor in ("players/a", "players/b", "penguin"):
        for side in ("front", "back", "side"):
            part = f"{actor}/{side}.json"
            unchanged["assets/bolt/" + part] = bolt + "img/" + part
    for part in ("top_side", "middle", "middle_side", "bottom_middle", "bottom_side"):
        name = f"platform/platform_{part}.png"
        unchanged["assets/bolt/" + name] = bolt + "img/" + name
    clips = {sources[path]: path for path in sources if path.startswith("static/audio/") and
             "_buildandbolt_" in path and path.endswith(".ogg")}
    sounds = {digest: path for path, digest in outputs.items() if path.startswith("res/raw/bolt_")}
    require(len(clips) == 29 and clips.keys() == sounds.keys(), "Expected the original 29 Build & Bolt recordings")
    for digest, path in sounds.items():
        unchanged[path] = clips[digest]
    require(bolt + "js/config/levels.js" in sources and "assets/bolt/levels.txt" in outputs,
            "Missing Build & Bolt level data")
    for output, original in unchanged.items():
        require(original in sources and outputs.get(output) == sources[original],
                f"Expected an unchanged source for {output}")

    for folder in ("assets", "res/raw", "res/font", "res/drawable-xhdpi", "res/drawable-de-xhdpi"):
        for file in (MAIN / folder).rglob("*"):
            if file.is_file() and LEGAL not in file.parents and not file.name.startswith("."):
                relative = file.relative_to(MAIN).as_posix()
                require(relative in outputs, f"Missing provenance for {relative}")

    for name, digest in outputs.items():
        verify_file(MAIN, name, digest)
    tracker_files = verify_tracker(sources)
    print(f"Verified {len(outputs) + tracker_files} bundled files and both offline manifests.")

    require((ROOT / "LICENSE").read_bytes() == (LEGAL / "Google-Santa-Tracker.txt").read_bytes(),
            "Bundled Android license differs from the original.")
    if web is not None:
        try:
            web = validate_source(web)
        except ValueError as exc:
            raise SystemExit(str(exc)) from exc
        for name, digest in sources.items():
            verify_file(web, name, digest)
        require((web / "LICENSE").read_bytes() == (LEGAL / "Google-Santa-Tracker-Web.txt").read_bytes(),
                "Bundled Web license differs from the original.")
        print(f"Verified {len(sources)} Web inputs at {WEB_REV[:12]}.")
    else:
        print("Web inputs were not compared. Supply --web PATH to include them.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--web", type=Path, help="Local Google Santa Tracker Web tree at " + WEB_REV)
    verify(parser.parse_args().web)
