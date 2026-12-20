# Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
"""Check the reviewed GeoNames to postcard mapping without a Web clone."""

import csv
from pathlib import Path
import re
import unicodedata
import unittest


ROUTE = Path(__file__).with_name("route")


class PostcardRoutesTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with (ROUTE / "stops.tsv").open(encoding="utf-8", newline="") as stream:
            cls.stops = list(csv.DictReader(stream, delimiter="\t"))
        with (ROUTE / "postcards.tsv").open(encoding="utf-8", newline="") as stream:
            table = csv.DictReader(stream, delimiter="\t")
            cls.columns = table.fieldnames
            cls.rows = list(table)
        cls.cards = {row["id"]: row["postcard"] for row in cls.rows}

    def test_route_order_and_identity(self):
        self.assertEqual(self.columns, ["id", "city", "region", "postcard"])
        self.assertEqual(len(self.rows), 190)
        self.assertEqual(len(set(self.cards.values())), len(self.rows))
        self.assertEqual(len(self.stops) - len(self.cards), 410)
        expected = [(s["id"], s["city"], s["region"]) for s in self.stops if s["id"] in self.cards]
        self.assertEqual([(r["id"], r["city"], r["region"]) for r in self.rows], expected)
        for row in self.rows:
            self.assertNotIn(None, row)
            self.assertRegex(row["id"], r"^[1-9][0-9]*$")
            self.assertRegex(row["postcard"], r"^[a-z]+(?:[-_][a-z]+)*$")

    def test_reviewed_aliases_and_landmarks(self):
        # Source note or description identifies the destination even when the key
        # names a country, a landmark or an alternate spelling of the city.
        aliases = {
            "Cebu City": "cebu", "Flying Fish Cove": "the_settlement", "Male": "maldives",
            "Agra": "taj_mahal", "Saint Petersburg": "st_petersburg", "Odesa": "odessa",
            "Amsterdam": "netherlands", "Sevilla": "seville", "Québec": "quebec_city",
            "New York City": "new_york",
        }
        for row in self.rows:
            name = row["city"].split(" (")[0]
            key = aliases.get(name, name)
            with self.subTest(city=row["city"]):
                normalized = re.sub("[^a-z]", "", unicodedata.normalize("NFD", key).lower())
                self.assertEqual(normalized, re.sub("[-_]", "", row["postcard"]))

    def test_namesakes_are_not_interchangeable(self):
        places = {(s["city"], s["region"]): self.cards.get(s["id"]) for s in self.stops}
        for city, region, expected in (
                ("London", "GB", "london"), ("London (Kiritimati)", "KI", None),
                ("Georgetown", "GY", "georgetown"), ("George Town", "KY", None),
                ("George Town (Penang)", "MY", None), ("San José (Costa Rica)", "CR", "san_jose"),
                ("San José (California)", "US", None), ("Charleston (South Carolina)", "US", "charleston"),
                ("Portland (Oregon)", "US", "portland"), ("Kingstown", "VC", "kingstown"),
                ("Manchester", "GB", None), ("Kingston", "JM", None),
                ("St. John's", "CA", None), ("Saint John’s", "AG", None)):
            self.assertEqual(places[city, region], expected, city)
        # new_haven names New Haven in its description but Hartford in its text.
        self.assertIsNone(places["Hartford", "US"])
        self.assertTrue(set(self.cards.values()).isdisjoint({
            "new_haven", "manchester", "kingston", "st_john", "maine", "charleston_wv",
        }))


if __name__ == "__main__":
    unittest.main()
