# Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
"""Regression checks for the community itinerary. No Git, remote data or device required."""

import csv
import importlib.util
import json
from pathlib import Path
import unittest


spec = importlib.util.spec_from_file_location("route", Path(__file__).with_name("import-tracker-route.py"))
route = importlib.util.module_from_spec(spec)
spec.loader.exec_module(route)


class TrackerRouteTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.raw = (route.ROOT / route.ITINERARY).read_bytes()
        cls.table = route.build_table(cls.raw)
        cls.stops = list(csv.DictReader(cls.table.decode().splitlines(), delimiter="\t"))

    def test_packaged_data_and_credits(self):
        self.assertEqual(self.table, (route.MAIN / route.TABLE).read_bytes())
        manifest = json.loads((route.MAIN / route.MANIFEST).read_bytes())
        self.assertEqual(route.manifest(self.raw, self.table), manifest)
        self.assertEqual("CC-BY-4.0", manifest["geonames"]["license"])
        self.assertEqual(route.digest(self.raw), manifest["itinerary"]["sourceSHA256"])

    def test_reviewed_schedule(self):
        cities = self.stops[1:-1]
        self.assertEqual(600, len(cities))
        for field in ("id", "city", "cityDe"):
            self.assertEqual(600, len({r[field] for r in cities}))
        self.assertEqual(217, len({r["region"] for r in cities}))
        self.assertEqual(265, len({r["zone"] for r in cities}))
        # Computed independently from the reviewed UTC plan relative to Dec 24 at 10:00.
        schedule = [(r["id"], r["cityDe"], r["region"], r["zone"], str(float(r["lat"])),
                     str(float(r["lng"])), int(r["arrivalMs"]), int(r["departureMs"])) for r in cities]
        self.assertEqual("b67a09bb0d7e5c483aed091c1edad006f3d88ac4088d889d5fbd70489d457a10",
                         route.digest(json.dumps(schedule, separators=(",", ":")).encode()))
        for pole, name, offset in ((self.stops[0], "takeoff", "0"), (self.stops[-1], "landing", "90000000")):
            self.assertEqual((name, offset, offset), (pole["id"], pole["arrivalMs"], pole["departureMs"]))

    def test_gift_allocation(self):
        gifts = [int(r["presents"]) for r in self.stops]
        self.assertEqual([0, 539841], gifts[:2])
        self.assertEqual([8_000_000_000] * 2, gifts[-2:])
        # Even Ngerulmud, whose GeoNames population is zero, receives presents.
        self.assertTrue(all(a < b for a, b in zip(gifts, gifts[1:-1])))

    def test_invalid_inputs(self):
        lines = self.raw.decode().splitlines()
        for key, invalid in (("id", "4035413"), ("stage", "2"), ("city", "=1+2"), ("cityDe", "A\x00"),
                             ("zone", "../UTC"), ("region", "ZZ"), ("lat", "NaN"), ("lng", "-200"),
                             ("arrivalS", "0"), ("departureS", "1295"), ("population", "-1")):
            with self.subTest(field=key), self.assertRaises(ValueError):
                first = lines[1].split("\t")
                first[lines[0].split("\t").index(key)] = invalid
                route.build_table("\n".join([lines[0], "\t".join(first), *lines[2:]]).encode())


if __name__ == "__main__":
    unittest.main()
