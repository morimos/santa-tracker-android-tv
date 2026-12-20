# Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
"""Verify the bundled tracker artwork without image libraries or a Web checkout."""

import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

import web_reference


spec = importlib.util.spec_from_file_location("verify", Path(__file__).with_name("verify-sources.py"))
verify = importlib.util.module_from_spec(spec)
spec.loader.exec_module(verify)
MAIN = verify.ROOT / "tracker/src/main"


class TrackerMapTest(unittest.TestCase):
    def setUp(self):
        self.data = json.loads((MAIN / "assets/legal/tracker-map.json").read_bytes())

    def test_complete_catalog_and_web_references(self):
        verify.verify_tracker_map(self.data)
        inputs, _, _ = web_reference.inventory()
        owned = {path for path, consumers in inputs.items() if "tracker-map" in consumers}
        self.assertEqual(owned, set(self.data["sha256"]))
        self.assertEqual(len(owned), 46)
        self.assertEqual(len(self.data["generated"]), 34)
        for path, expected in self.data["generated"].items():
            verify.verify_file(MAIN, path, expected)

    def test_village_divider_keeps_the_web_canvas(self):
        strip = (MAIN / "assets/tracker/map/divider-tracker.png").read_bytes()
        self.assertEqual(strip[:8], b"\x89PNG\r\n\x1a\n")
        self.assertEqual(int.from_bytes(strip[16:20], "big"), 1444)
        self.assertEqual(int.from_bytes(strip[20:24], "big"), 72)

    def test_lossless_sleigh_canvases(self):
        for path in self.data["generated"]:
            if not path.endswith(".webp"):
                continue
            with self.subTest(path=path):
                header = (MAIN / path).read_bytes()[:25]
                self.assertEqual(header[8:16], b"WEBPVP8L")
                self.assertEqual(header[20], 0x2f)
                # VP8L stores width-1 and height-1 in consecutive 14-bit fields.
                bits = int.from_bytes(header[21:25], "little")
                size = (1 + (bits & 0x3fff), 1 + ((bits >> 14) & 0x3fff))
                square = path.endswith("/effects.webp") or "/sleigh-s-" in path
                self.assertEqual(size, (300, 300 if square else 245))

    def test_catalog_substitutions_are_rejected(self):
        for group, original, replacement in (
                ("sha256", "static/img/sleigh/sleigh-e-back.svg", "static/img/sleigh/masked/sleigh-e-back.svg"),
                ("generated", "assets/tracker/map/default0.png", "assets/tracker/map/unexpected.png")):
            with self.subTest(group=group), self.assertRaisesRegex(SystemExit, "catalog"):
                entries = self.data[group].copy()
                entries[replacement] = entries.pop(original)
                verify.verify_tracker_map({**self.data, group: entries})

    def test_incorrect_digests_are_rejected(self):
        self.data["generated"]["assets/tracker/map/chimney0.gif"] = "0" * 64
        with self.assertRaisesRegex(SystemExit, "unchanged"):
            verify.verify_tracker_map(self.data)
        self.data["sha256"]["static/img/sleigh/chimney0.gif"] = "0" * 64
        with self.assertRaisesRegex(SystemExit, "input digests"):
            verify.verify_tracker_map(self.data)

    def test_corrupted_generated_file_is_rejected(self):
        name = "assets/tracker/map/effects.webp"
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary).resolve()
            (root / name).parent.mkdir(parents=True)
            (root / name).write_bytes((MAIN / name).read_bytes()[:-1])
            with self.assertRaisesRegex(SystemExit, "Hash mismatch"):
                verify.verify_file(root, name, self.data["generated"][name])


if __name__ == "__main__":
    unittest.main()
