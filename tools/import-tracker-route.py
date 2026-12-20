#!/usr/bin/env python3
# Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
"""Build or verify the annual Christmas Village TV itinerary entirely offline."""

import argparse
import hashlib
import json
from math import isqrt
import os
from pathlib import Path
import re
import subprocess

from web_reference import PIN, ROOT, require, validate_source


ANDROID = "ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9"
SOURCE = "tracker/src/main/java/com/google/android/apps/santatracker/tracker/"
REFERENCES = {
    "LICENSE": "7d84c4b4ced823593c8531763474bce06ff15f1cf1301e328a7e6a96f09bf4d4",
    "README.md": "0d9c1dfe810dfa6d014760d12c9ead6e75c7c9176bb9825caf1962b95f0c465d",
    SOURCE + "parser/ApiResponse.kt":
        "e868393fc28ff7543cf1ae9cba7a697234ca5259750138e460fb2cfac0b46b6d",
    SOURCE + "viewmodel/TrackerViewModel.kt":
        "582d2ca28cb9962e85652ff9f422ff8312aeedd0c1c4b21c6747aeafb6ebe493",
    SOURCE + "ui/PresentCounter.kt":
        "62f8a0ff363286cd4f63432b95563c8fc07ab593a4b36d524fc995a918fd188d",
    SOURCE + "ui/SantaMarker.kt":
        "8d18981521ab952957f694580a3ab2252df61ea4f9633788ce6c46150b0ca834",
}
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
ITINERARY = "tools/route/stops.tsv"
SOURCE_HEADER = "stage\tid\tcity\tcityDe\tregion\tzone\tlat\tlng\tarrivalS\tdepartureS\tpopulation"
TABLE_HEADER = "id\tcity\tcityDe\tregion\tzone\tlat\tlng\tarrivalMs\tdepartureMs\tpresents"
LANDING_S = 25 * 60 * 60
PRESENTS = 8_000_000_000


def digest(data):
    return hashlib.sha256(data).hexdigest()


def original(path):
    # Read unfiltered bytes. No checkout, filters or implicit partial-clone fetches.
    env = dict(os.environ, GIT_NO_LAZY_FETCH="1", GIT_ALLOW_PROTOCOL="",
               GIT_NO_REPLACE_OBJECTS="1", GIT_OPTIONAL_LOCKS="0")
    return subprocess.check_output(
        ["git", "-C", str(ROOT), "cat-file", "blob", f"{ANDROID}:{path}"], env=env)


def read_stops(raw):
    lines = raw.decode("utf-8").splitlines()
    require(len(lines) == 601 and lines[0] == SOURCE_HEADER, "Expected the header and 600 cities.")
    seen = set()
    previous_stage = previous_departure = 0
    for number, line in enumerate(lines[1:], 2):
        prefix = f"{ITINERARY} line {number}"
        fields = line.split("\t")
        require(len(fields) == 11, f"{prefix} has unexpected columns.")
        stage, code, city, german, region, zone, lat, lng, arrival, departure, population = fields
        for value in (stage, code, arrival, departure, population):
            require(re.fullmatch(r"0|[1-9][0-9]*", value), f"{prefix} has an invalid integer.")
        require(code != "0" and code not in seen, f"{prefix} needs a unique GeoNames ID.")
        seen.add(code)
        require(1 <= int(stage) <= 23 and int(stage) in (previous_stage, previous_stage + 1),
                f"{prefix} has an unexpected stage.")
        previous_stage = int(stage)
        for label in (city, german):
            require(label and label[0].isalpha() and label.isprintable() and label == label.strip(),
                    f"{prefix} has an invalid city label.")
        require(re.fullmatch("[A-Z]{2}", region) and region != "ZZ", f"{prefix} has a bad region.")
        require(re.fullmatch(r"[A-Za-z]+(/[A-Za-z_-]+)+", zone), f"{prefix} has a bad zone.")
        require(all(re.fullmatch(r"-?[0-9]{1,3}(\.[0-9]{1,5})?", x) for x in (lat, lng))
                and abs(float(lat)) < 90 and abs(float(lng)) <= 180, f"{prefix} has a bad position.")
        require(previous_departure < int(arrival) < int(departure) < LANDING_S,
                f"{prefix} has overlapping or invalid times.")
        previous_departure = int(departure)
        # Fixed-point square roots, including a nonzero weight for missing population.
        weight = isqrt(max(1, int(population)) * 1_000_000)
        stop = (code, city, german, region, zone, lat, lng, int(arrival) * 1000, int(departure) * 1000)
        yield stop, weight
    require(previous_stage == 23, "Expected all 23 stages.")


def build_table(raw):
    stops = list(read_stops(raw))
    total = sum(weight for _, weight in stops)
    pole = "North Pole\tNordpol\tZZ\tUTC\t90\t0"
    rows = [TABLE_HEADER, f"takeoff\t{pole}\t0\t0\t0"]
    cumulative = delivered = 0
    for stop, weight in stops:
        cumulative += weight
        # Round only the running total. The final city reaches the exact target.
        gifts = PRESENTS * cumulative // total
        require(delivered < gifts <= PRESENTS, f"Invalid gift allocation at {stop[0]}.")
        delivered = gifts
        rows.append("\t".join(map(str, (*stop, gifts))))
    end = LANDING_S * 1000
    rows.append(f"landing\t{pole}\t{end}\t{end}\t{PRESENTS}")
    return ("\n".join(rows) + "\n").encode("utf-8")


def manifest(raw, table):
    return {
        "android": ANDROID,
        "androidSHA256": REFERENCES,
        "web": WEB,
        "sha256": WEB_REFERENCES,
        "logicLicense": "Apache-2.0",
        "credits": [
            "GeoNames geographical database, https://www.geonames.org/ (CC BY 4.0)",
            "Christmas Village TV contributors, itinerary and schedule, 2026",
            "Google Santa Tracker Android, Copyright 2019 Google LLC",
            "Google Santa Tracker Web, Copyright 2020 Google LLC",
        ],
        "geonames": {
            "source": "https://download.geonames.org/export/dump/cities500.zip",
            "retrieved": "2026-12-20",
            "sourceFile": "cities500.txt",
            "sourceSHA256": "0a25a58518fe6303fafef1b4f84c2104ec0684db100b339e6592a8cb552c0bd5",
            "license": "CC-BY-4.0",
            "licenseUrl": "https://creativecommons.org/licenses/by/4.0/",
        },
        "itinerary": {
            "source": ITINERARY,
            "sourceSHA256": digest(raw),
            "stages": 23,
            "cities": 600,
            "start": "December 24 at 10:00 UTC every year",
            "durationSeconds": LANDING_S,
            "presents": PRESENTS,
            "weight": "floor(sqrt(max(1, population) * 1000000))",
            "cumulativePresents": "floor(presents * cumulativeWeight / totalWeight)",
        },
        "changes": [
            "Selected GeoNames IDs, names, country codes, time zones, coordinates and populations.",
            "Disambiguated place names, added German labels and scheduled the stops independently.",
            "Added two North Pole endpoints, converted seconds to milliseconds and allocated gifts.",
            "Adapted Google Android and Web timing, gift counting and spherical geometry to Kotlin.",
        ],
        "generated": {TABLE: digest(table)},
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--check", action="store_true", help="Verify the packaged files (default).")
    mode.add_argument("--write", action="store_true", help=f"Regenerate from {ITINERARY}.")
    parser.add_argument("--verify-git", action="store_true", help="Check Android logic in local Git.")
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

    if args.verify_git:
        for path, expected in REFERENCES.items():
            require(digest(original(path)) == expected, f"Changed Android input {path}")
    require(REFERENCES["LICENSE"] == digest((LICENSES / "Google-Santa-Tracker.txt").read_bytes()),
            "Bundled Android license differs from the original.")
    raw = (ROOT / ITINERARY).read_bytes()
    table = build_table(raw)
    metadata = (json.dumps(manifest(raw, table), indent=2) + "\n").encode("utf-8")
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
