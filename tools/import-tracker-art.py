#!/usr/bin/env python3
# Copyright 2026 Weihnachtsdorf TV contributors. SPDX-License-Identifier: Apache-2.0
"""Verify packaged tracker art, or copy it from this fork's local Android history."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess


ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "tracker/src/main"
MANIFEST = MAIN / "assets/legal/tracker-art.json"
REV = "ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9"
# Pin the complete source digest table so --check works even in an exported source tree.
INPUTS_HASH = "8bbe8154270db71af9672d9986dfc24677daa8f93a5141acb9bb83736359b637"
LICENSE = ROOT / "santa-tracker/src/main/assets/legal/Google-Santa-Tracker.txt"
RES = "tracker/src/main/res"
CODE = "tracker/src/main/java/com/google/android/apps/santatracker/tracker"
REFERENCES = [
    "LICENSE", "README.md", f"{RES}/layout/card_dashboard.xml",
    f"{CODE}/ui/SantaMarker.kt", f"{CODE}/ui/PresentMarker.kt",
    f"{CODE}/audio/TrackerSoundPlayer.kt", f"{CODE}/ui/TrackerMapFragment.kt",
]


def resources():
    sprites = [f"santa_{direction}" for direction in ("n", "ne", "e", "se", "s", "sw", "w", "nw")]
    sprites += [f"marker_santa_presents{i}" for i in range(1, 9)]
    sprites += [f"{color}_100" for color in ("blue", "purple", "yellow", "red", "green")]
    names = [f"{RES}/drawable-xxhdpi/{name}.webp" for name in sprites]
    names += [f"{RES}/drawable-xxxhdpi/{name}.webp" for name in ("avatar_santa", "follow_santa")]
    names += [f"{RES}/drawable/{name}.xml" for name in ("marker_pin", "marker_pin_active", "ic_arrival")]
    names.append("wearable/src/main/res/drawable/ic_gift.xml")
    return {
        **{f"assets/tracker/art/{Path(name).name}": name for name in names},
        "res/raw/tracker_sleighbells.m4a": f"{RES}/raw/sleighbells.m4a",
        "res/raw/tracker_ho_ho_ho.mp3": "common/src/main/res/raw/ho_ho_ho.mp3",
    }


def original(path):
    return subprocess.check_output(
        ["git", "--no-replace-objects", "cat-file", "blob", f"{REV}:{path}"],
        cwd=ROOT, env=dict(os.environ, GIT_NO_LAZY_FETCH="1", GIT_ALLOW_PROTOCOL="",
                           GIT_OPTIONAL_LOCKS="0"),
    )


def digest(content):
    return hashlib.sha256(content).hexdigest()


def manifest(inputs, copies):
    return {
        "source": "https://github.com/google/santa-tracker-android",
        "android": REV,
        "credit": "Google Santa Tracker Android, Copyright 2019 Google LLC",
        "license": "Images and audio CC BY 4.0, code Apache-2.0. See legal/Google-Santa-Tracker.txt.",
        "changes": [
            "Original graphics and sounds copied byte for byte. Audio resource names prefixed for TV.",
            "SantaMarker and PresentMarker adapted for Canvas with a fixed map orientation, "
            "time-based frames and local gift trails. Vector icons rendered from the original paths.",
            "Dashboard adapted for a TV sidebar with simultaneous counters, distance and previous stop.",
            "TrackerSoundPlayer and TrackerMapFragment cues adapted for the TV mute setting and audio focus.",
        ],
        "sha256": inputs,
        "generated": {dst: inputs[src] for dst, src in copies.items()},
        "unchanged": copies,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--write", action="store_true", help="regenerate from local Android Git objects")
    mode.add_argument("--check", action="store_true", help="verify the packaged files (default)")
    parser.add_argument("--verify-git", action="store_true", help="also check all local Git inputs")
    args = parser.parse_args()
    copies = resources()
    paths = sorted([*copies.values(), *REFERENCES])
    if args.write or args.verify_git:
        blobs = {name: original(name) for name in paths}
        inputs = {name: digest(content) for name, content in blobs.items()}
    else:
        inputs = json.loads(MANIFEST.read_bytes())["sha256"]
    if sorted(inputs) != paths or digest(json.dumps(inputs, sort_keys=True).encode("ascii")) != INPUTS_HASH:
        raise SystemExit("Unexpected Android tracker art inputs")
    if inputs["LICENSE"] != digest(LICENSE.read_bytes()):
        raise SystemExit("Android license does not match the bundled license")
    data = manifest(inputs, copies)
    metadata = (json.dumps(data, indent=2) + "\n").encode("utf-8")
    if args.write:
        for dst, src in copies.items():
            path = MAIN / dst
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(blobs[src])
        MANIFEST.parent.mkdir(parents=True, exist_ok=True)
        MANIFEST.write_bytes(metadata)
    if MANIFEST.read_bytes() != metadata:
        raise SystemExit("Unexpected Android tracker art manifest")
    for dst, expected in data["generated"].items():
        if digest((MAIN / dst).read_bytes()) != expected:
            raise SystemExit(f"Android tracker art hash mismatch: {dst}")
    print(f"Verified {len(copies)} Android tracker resources from {REV}")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, subprocess.CalledProcessError) as error:
        raise SystemExit(str(error)) from error
