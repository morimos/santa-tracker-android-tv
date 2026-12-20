# SPDX-License-Identifier: Apache-2.0
"""Exercise the Web reference against a disposable Git history without network access."""

import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import web_reference as web


class ReferenceTests(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.repo = self.root / "web"
        self.repo.mkdir()
        self.git("init", "--quiet")
        self.git("remote", "add", "origin", web.URL)
        self.git("config", "remote.origin.pushurl", web.NO_PUSH)
        self.write("static/scenes/modvil/card.svg", "<svg/>")
        self.write("static/img/card/next.json", "{}")
        self.write("_messages/de.json", '{"same":1,"old":2}')
        self.write("static/src/common.js", "// Copyright Example\n")
        self.base = self.commit("First import")
        self.git("update-ref", web.BRANCH, self.base)
        self.git("checkout", "--detach", self.base)
        sources = ["static/scenes/modvil/card.svg", "static/img/card/next.json", "_messages/de.json"]
        self.manifest = self.root / "village-sources.json"
        self.manifest.write_text(json.dumps({"rev": self.base, "sourceSHA256": dict.fromkeys(sources)}))
        overrides = patch.multiple(web, PIN=self.base, CHECKOUT=self.repo, LEGAL=self.root,
                                   TRACKER_LEGAL=self.root / "tracker")
        overrides.start()
        self.addCleanup(overrides.stop)

    def test_web_references_exclude_android_inputs(self):
        (self.root / "collection-sources.json").write_text(json.dumps({
            "android": "android-only", "sha256": {"common/src/main/res/drawable-xxhdpi/winner.webp": "digest"}
        }))
        web.TRACKER_LEGAL.mkdir()
        (web.TRACKER_LEGAL / "tracker-route.json").write_text(json.dumps({
            "web": self.base, "sha256": {"static/src/api/spherical.js": "digest"},
            "androidSHA256": {"tracker/src/androidTest/res/raw/santa.json": "fixture"}
        }))
        references, _, _ = web.inventory()
        self.assertIn("tracker-route", references["static/src/api/spherical.js"])
        self.assertNotIn("tracker/src/androidTest/res/raw/santa.json", references)
        self.assertNotIn("common/src/main/res/drawable-xxhdpi/winner.webp", references)

    def git(self, *args):
        return web.git(self.repo, *args)

    def write(self, name, data):
        file = self.repo / name
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(data, encoding="utf-8")

    def commit(self, subject):
        self.git("add", "--all")
        self.git("-c", "user.name=Fixture", "-c", "user.email=fixture.invalid",
                 "commit", "--no-gpg-sign", "-m", subject)
        return self.git("rev-parse", "HEAD")

    def test_identical_cached_tip(self):
        report = web.reference(offline=True)
        self.assertIn("cached", report["source"])
        self.assertEqual((report["changes"], report["commits"], report["german_keys"]), ([], [], []))

    def test_postcard_translations_are_included_in_the_german_key_review(self):
        self.write("_messages_postcards/de.json", '{"postcard_flip":{"message":"Wenden"}}')
        self.write("_messages/de.json", '{"old":2}')
        tip = self.commit("Translate the postcard action")
        report = web.compare(self.repo, self.base, tip)
        self.assertEqual(report["german_keys"], ["postcard_flip", "same"])
        self.assertTrue(all("translations" in change["categories"] for change in report["changes"]))

    def test_history_includes_moves_transient_files_and_new_scene_content(self):
        self.git("mv", "static/scenes/modvil/card.svg", "moved.svg")
        self.write("static/scenes/modvil/new.js", "new scene code")
        self.write("static/scenes/next/img/frame.png", "new graphics")
        self.write("_messages/de.json", '{"same":1,"new":2}')
        self.write("static/src/common.js", "// SPDX-License-Identifier: MIT\n")
        self.write("NOTICE", "attribution")
        self.commit("Legal review")
        self.git("rm", "NOTICE")
        tip = self.commit("Undo notice")
        report = web.compare(self.repo, self.base, tip)
        files = {f["path"]: f for f in report["changes"]}
        self.assertEqual(report["german_keys"], ["new", "old"])
        self.assertEqual(files["static/scenes/modvil/card.svg"]["inputs"], ["village"])
        self.assertEqual(files["static/scenes/modvil/card.svg"]["status"], "D")
        self.assertEqual(files["moved.svg"]["status"], "A")
        self.assertIn("implemented or shared scene", files["static/scenes/modvil/new.js"]["categories"])
        self.assertIn("preview scene", files["static/scenes/next/img/frame.png"]["categories"])
        self.assertIn("graphics", files["static/scenes/next/img/frame.png"]["categories"])
        self.assertIn("license text signal", files["static/src/common.js"]["categories"])
        self.assertEqual(files["NOTICE"]["status"], "history-only")
        self.assertIn("license or documentation path", files["NOTICE"]["categories"])
        self.assertTrue(report["commits"][1]["legal_signal"])

    def test_source_must_be_clean_official_and_pinned(self):
        with self.assertRaisesRegex(ValueError, "Missing"):
            web.validate_source(self.root)
        self.git("remote", "set-url", "origin", "wrong")
        with self.assertRaisesRegex(ValueError, "origin"):
            web.validate_source(self.repo)
        self.git("remote", "set-url", "origin", web.URL)
        self.write("extra", "local work")
        with self.assertRaisesRegex(ValueError, "edits"):
            web.validate_source(self.repo)
        self.commit("Different input")
        with self.assertRaisesRegex(ValueError, "pin"):
            web.validate_source(self.repo)

    def test_inconsistent_manifest_blocks_the_check(self):
        self.manifest.write_text('{"rev":"other"}')
        with self.assertRaisesRegex(ValueError, "pin"):
            web.reference(offline=True)

    def test_unavailable_remote_does_not_claim_a_live_result(self):
        original = web.git

        def unavailable(repo, *args, online=False):
            if online:
                raise ValueError("unavailable")
            return original(repo, *args)

        with patch.object(web, "git", unavailable):
            with self.assertRaisesRegex(ValueError, "unavailable"):
                web.reference(offline=False)
        self.assertEqual(self.git("rev-parse", web.BRANCH), self.base)


if __name__ == "__main__":
    unittest.main()
