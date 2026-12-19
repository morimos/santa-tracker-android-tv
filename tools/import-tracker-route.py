#!/usr/bin/env python3
# Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
"""Verify the bundled route, or rebuild it from the original local Android Git object."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess

from web_reference import PIN, ROOT, require, validate_source


ANDROID = "ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9"
FIXTURE = "tracker/src/androidTest/res/raw/santa.json"
FIXTURE_HASH = "3149fbce46982d52a0457f962e798116b9285b99b7b0de2969b67c3098117510"
SOURCE = "tracker/src/main/java/com/google/android/apps/santatracker/tracker/"
REFERENCES = [
    "LICENSE", "README.md", SOURCE + "parser/ApiResponse.kt", SOURCE + "viewmodel/TrackerViewModel.kt",
    SOURCE + "ui/PresentCounter.kt", SOURCE + "ui/SantaMarker.kt",
]
WEB = "569b9e8837739e4e230c7afdd753fae9d7f60674"
WEB_REFERENCES = {
    "static/scenes/modvil/elements/maputils.js":
        "6058444938cfa9435120ccce57d2e439add1a225ff93286b3fb7e00969177ab6",
    "static/src/api/spherical.js":
        "709c4abed797de67dc1e65a834bc8fee46cab616db5b5156d7c8bf9cd576e2bb",
}
MAIN = ROOT / "tracker/src/main"
TABLE = "assets/tracker/route.tsv"
MANIFEST = "assets/legal/tracker-route.json"
LICENSES = ROOT / "santa-tracker/src/main/assets/legal"


def digest(data):
    return hashlib.sha256(data).hexdigest()


def original(path):
    # Read unfiltered bytes. No checkout, filters or implicit partial-clone fetches.
    env = dict(os.environ, GIT_NO_LAZY_FETCH="1", GIT_ALLOW_PROTOCOL="",
               GIT_NO_REPLACE_OBJECTS="1", GIT_OPTIONAL_LOCKS="0")
    return subprocess.check_output(
        ["git", "-C", str(ROOT), "cat-file", "blob", f"{ANDROID}:{path}"], env=env)


def reduce_route(raw):
    data = json.loads(raw)
    stops = data["destinations"]
    start = stops[0]["departure"]
    end = stops[-1]["arrival"]
    require(data["language"] == "en" and len(stops) == 366 and end - start == 90_000_000,
            "Expected the 25-hour English 2017 test itinerary.")
    rows = ["id\tcity\tregion\tlat\tlng\tarrivalMs\tdepartureMs\tpresents"]
    for stop in stops:
        # The original first arrival is the epoch and the last departure is a year later.
        arrival = max(start, stop["arrival"]) - start
        departure = min(end, stop["departure"]) - start
        point = stop["location"]
        row = (stop["id"], stop["city"].strip(), stop["region"].strip(), point["lat"],
               point["lng"], arrival, departure, stop["presentsDelivered"])
        rows.append("\t".join(map(str, row)))
    return ("\n".join(rows) + "\n").encode("utf-8")


def manifest(inputs, table):
    return {
        "android": ANDROID,
        "androidSHA256": inputs,
        "web": WEB,
        "sha256": WEB_REFERENCES,
        "license": "Apache-2.0",
        "credits": [
            "Google Santa Tracker Android, Copyright 2019 Google LLC",
            "Google Santa Tracker Web, Copyright 2020 Google LLC",
        ],
        "changes": [
            "Extracted offline waypoints from the 2017 English Android test fixture.",
            "Trimmed place labels and limited times to milliseconds from takeoff through landing.",
            "Omitted streams, media, weather, notifications and service configuration.",
            "Adapted Android and Web timing, gift counting and spherical geometry to Kotlin.",
        ],
        "generated": {TABLE: digest(table)},
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--check", action="store_true", help="Verify the packaged files (default).")
    mode.add_argument("--write", action="store_true", help="Regenerate from local Android Git objects.")
    parser.add_argument("--verify-git", action="store_true", help="Also reproduce from local Android Git.")
    parser.add_argument("--web", type=Path, help="Also verify the pinned Web logic references.")
    args = parser.parse_args()
    require(PIN == WEB, "Review tracker references before changing the Web revision.")
    if args.web is not None:
        checkout = validate_source(args.web)
        for path, expected in WEB_REFERENCES.items():
            require(digest((checkout / path).read_bytes()) == expected, f"Changed input {path}")
        bundled = LICENSES / "Google-Santa-Tracker-Web.txt"
        require((checkout / "LICENSE").read_bytes() == bundled.read_bytes(),
                "Bundled Web license differs from the original.")

    if args.write or args.verify_git:
        raw = original(FIXTURE)
        require(digest(raw) == FIXTURE_HASH, "Unexpected Android test route.")
        table = reduce_route(raw)
        inputs = {FIXTURE: FIXTURE_HASH, **{p: digest(original(p)) for p in REFERENCES}}
    else:
        table = (MAIN / TABLE).read_bytes()
        recorded = json.loads((MAIN / MANIFEST).read_bytes())
        require(recorded["generated"][TABLE] == digest(table), "Tracker route hash mismatch.")
        inputs = recorded["androidSHA256"]
        require(set(inputs) == {FIXTURE, *REFERENCES} and inputs[FIXTURE] == FIXTURE_HASH,
                "Unexpected Android route inputs.")
    require(inputs["LICENSE"] == digest((LICENSES / "Google-Santa-Tracker.txt").read_bytes()),
            "Bundled Android license differs from the original.")
    metadata = (json.dumps(manifest(inputs, table), indent=2) + "\n").encode("utf-8")
    for name, content in ((TABLE, table), (MANIFEST, metadata)):
        target = MAIN / name
        if args.write:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(content)
        require(target.read_bytes() == content, f"Unexpected content in {name}")
        print("Wrote" if args.write else "Verified", name, digest(content))


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, subprocess.CalledProcessError) as error:
        raise SystemExit(str(error)) from error
