#!/usr/bin/env python3
# Copyright 2026 Weihnachtsdorf TV contributors. SPDX-License-Identifier: Apache-2.0
"""Verify the village collection artwork or copy it from local Android Git history."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess


ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "santa-tracker/src/main"
MANIFEST = MAIN / "assets/legal/collection-sources.json"
REV = "ee84db8e0f58f5777bb10e4d576c73f9cbcba5c9"
# Pin the originals independently of both the generated manifest and the local Git checkout.
INPUTS = {
    "LICENSE": "7d84c4b4ced823593c8531763474bce06ff15f1cf1301e328a7e6a96f09bf4d4",
    "README.md": "0d9c1dfe810dfa6d014760d12c9ead6e75c7c9176bb9825caf1962b95f0c465d",
    "tracker/src/main/res/drawable-xxxhdpi/avatar_photo.webp":
        "a02f639539a03965524be525c1cf2ff39583fc980e024179d865f526861e6227",
    "common/src/main/res/drawable-xxhdpi/winner.webp":
        "37c2b5bd761d7abd92ff3d761fe0e756846c9b5fed861a31e83a07fe13d90f55",
    "rocketsleigh/src/main/res/drawable-xxhdpi/bg_finalscore.webp":
        "a5151e23cbe696f6a8aba40a047546e0df5ba05e21dcc6a1173c1592efd19c79",
    "penguinswim/src/main/res/drawable-nodpi/penguin_swim_banner.webp":
        "d65da353cd0e2f25cfbae1aacda3d1d759673f472a679fc72fadefff9e8c3785",
}
COPIES = {f"assets/dorf/{Path(src).name}": src for src in INPUTS if src.endswith(".webp")}


def manifest():
    return {
        "source": "https://github.com/google/santa-tracker-android",
        "android": REV,
        "credit": "Google Santa Tracker Android, Copyright 2019 Google LLC",
        "license": "Images CC BY 4.0. See legal/Google-Santa-Tracker.txt.",
        "changes": [
            "Copied four WebP images byte for byte. The TV app scales and arranges them "
            "for the village collection of pictures and high scores."
        ],
        "sha256": INPUTS,
        "generated": {dst: INPUTS[src] for dst, src in COPIES.items()},
        "unchanged": COPIES,
    }


def verify(content, expected, name):
    if hashlib.sha256(content).hexdigest() != expected:
        raise SystemExit(f"Collection hash mismatch: {name}")


def check(write=False, verify_git=False):
    license_file = MAIN / "assets/legal/Google-Santa-Tracker.txt"
    verify(license_file.read_bytes(), INPUTS["LICENSE"], license_file)
    if write or verify_git:
        blobs = {}
        for src, expected in INPUTS.items():
            blobs[src] = subprocess.check_output(
                ["git", "--no-replace-objects", "show", "--no-ext-diff", "--no-textconv", f"{REV}:{src}"],
                cwd=ROOT, env=dict(os.environ, GIT_NO_LAZY_FETCH="1", GIT_ALLOW_PROTOCOL="",
                                   GIT_OPTIONAL_LOCKS="0"),
            )
            verify(blobs[src], expected, src)
    data = manifest()
    metadata = (json.dumps(data, indent=2) + "\n").encode("utf-8")
    if write:
        for dst, src in COPIES.items():
            (MAIN / dst).write_bytes(blobs[src])
        MANIFEST.write_bytes(metadata)
    if MANIFEST.read_bytes() != metadata:
        raise SystemExit("Unexpected Android collection manifest")
    for dst, expected in data["generated"].items():
        verify((MAIN / dst).read_bytes(), expected, dst)
    return data["generated"]


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--write", action="store_true", help="copy from local Android Git objects")
    mode.add_argument("--check", action="store_true", help="verify the packaged files (default)")
    parser.add_argument("--verify-git", action="store_true", help="also check all local Git inputs")
    args = parser.parse_args()
    try:
        outputs = check(args.write, args.verify_git)
    except (OSError, subprocess.CalledProcessError) as error:
        raise SystemExit(str(error)) from error
    print(f"Verified {len(outputs)} Android collection images from {REV}")
