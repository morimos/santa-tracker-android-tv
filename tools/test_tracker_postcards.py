# Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
"""Verify the TV postcard catalog offline, without Sharp or a Web checkout."""

import importlib.util
import json
from pathlib import Path
import struct
import unittest

import web_reference


spec = importlib.util.spec_from_file_location("verify", Path(__file__).with_name("verify-sources.py"))
verify = importlib.util.module_from_spec(spec)
spec.loader.exec_module(verify)
MAIN = verify.ROOT / "tracker/src/main"
FOLDER = "assets/tracker/postcards/"


class TrackerPostcardsTest(unittest.TestCase):
    def setUp(self):
        self.data = json.loads((MAIN / "assets/legal/tracker-postcards.json").read_bytes())

    def test_complete_catalog_and_web_references(self):
        verify.verify_tracker_postcards(self.data)
        inputs, _, _ = web_reference.inventory()
        owned = {path for path, consumers in inputs.items() if "tracker-postcards" in consumers}
        self.assertEqual(owned, set(self.data["sha256"]))
        self.assertEqual(len(owned), 205)
        self.assertEqual(len(self.data["generated"]), 199)
        for path, expected in self.data["generated"].items():
            verify.verify_file(MAIN, path, expected)
        self.assertEqual((MAIN / FOLDER / "index.tsv").read_bytes(),
                         (verify.ROOT / "tools/route/postcards.tsv").read_bytes())

    def test_postcard_and_transparent_png_dimensions(self):
        png_sizes = {
            "postcard_stamp": (300, 360), "postcard_postmark": (965, 562), "mailbox": (385, 353),
            "sticker_cookie": (368, 368), "sticker_santa": (368, 368), "sticker_reindeer": (360, 424),
            "sticker_sleigh": (432, 312), "sticker_presents": (368, 328),
        }
        for path in self.data["generated"]:
            with self.subTest(path=path):
                with (MAIN / path).open("rb") as stream:
                    header = stream.read(30)
                if path.endswith(".webp"):
                    self.assertEqual(header[8:16], b"WEBPVP8 ")
                    self.assertEqual(header[23:26], b"\x9d\x01\x2a")
                    self.assertIn(struct.unpack("<HH", header[26:30]), {(1200, 896), (1200, 900)})
                elif path.endswith(".png"):
                    self.assertEqual(header[:8], b"\x89PNG\r\n\x1a\n")
                    self.assertEqual(struct.unpack(">II", header[16:24]), png_sizes[Path(path).stem])
                    self.assertIn(header[25], (4, 6))  # Grayscale or RGB with alpha.

    def test_unapproved_images_and_resolutions_are_rejected(self):
        for group, path in (("sha256", "static/img/postcards/apia.webp"),
                            ("generated", FOLDER + "gemini_spark.png")):
            with self.subTest(group=group), self.assertRaisesRegex(SystemExit, "catalog"):
                entries = {**self.data[group], path: "0" * 64}
                verify.verify_tracker_postcards({**self.data, group: entries})

    def test_wrong_index_and_copied_image_digests_are_rejected(self):
        for path, reason in (("index.tsv", "index"), ("apia.webp", "unchanged")):
            with self.subTest(path=path), self.assertRaisesRegex(SystemExit, reason):
                entries = {**self.data["generated"], FOLDER + path: "0" * 64}
                verify.verify_tracker_postcards({**self.data, "generated": entries})
        self.data["sha256"]["static/img/postcards/postcard_stamp.svg"] = "0" * 64
        with self.assertRaisesRegex(SystemExit, "input digests"):
            verify.verify_tracker_postcards(self.data)


if __name__ == "__main__":
    unittest.main()
