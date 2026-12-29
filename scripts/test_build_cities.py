"""Tests for scripts/cities/build_cities.py (standard library only, so CI runs them)."""
import gzip
import json
import os
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "cities"))
import build_cities as bc  # noqa: E402


def geoname(name, ascii_name, lat, lon, country, admin1, population):
    f = [""] * bc.COLUMNS
    f[0] = "1"
    f[bc.NAME], f[bc.ASCII] = name, ascii_name
    f[bc.LAT], f[bc.LON] = lat, lon
    f[bc.COUNTRY], f[bc.ADMIN1], f[bc.POPULATION] = country, admin1, population
    return "\t".join(f)


CITIES = "\n".join([
    geoname("Surat", "Surat", "21.19594", "72.83023", "IN", "09", "4591246"),
    geoname("Saint-Étienne", "Saint-Etienne", "45.43389", "4.39", "FR", "84", "172565"),
    geoname("Springfield", "Springfield", "39.80172", "-89.64371", "US", "IL", "116565"),
    geoname("Springfield", "Springfield", "37.21533", "-93.29824", "US", "MO", "169176"),
    "broken\trow",
])
ADMIN1 = "IN.09\tGujarāt\tGujarat\t1270770\nUS.IL\tIllinois\tIllinois\t4896861\n"


class BuildCitiesTest(unittest.TestCase):
    def test_admin1_names_use_the_ascii_name(self):
        self.assertEqual(bc.admin1_names(ADMIN1)["IN.09"], "Gujarat")

    def test_rows_skip_broken_lines_and_sort_by_population(self):
        table = bc.rows(CITIES, bc.admin1_names(ADMIN1))
        self.assertEqual(len(table), 4)
        self.assertEqual(table[0], ("Surat", "Surat", "IN", "Gujarat", "21.20", "72.83", 4591246))
        springs = [r for r in table if r[0] == "Springfield"]
        self.assertEqual([r[3] for r in springs], ["", "Illinois"])  # MO has no admin1 row here
        self.assertEqual(table[1][1], "Saint-Etienne")

    def test_clean_keeps_rows_on_one_line(self):
        self.assertEqual(bc.clean(" a\tb\n c "), "a b c")

    def test_encode_is_repeatable_with_a_header(self):
        table = bc.rows(CITIES, {})
        data = bc.encode(table)
        self.assertEqual(data, bc.encode(table))
        lines = gzip.decompress(data).decode("utf-8").splitlines()
        self.assertEqual(lines[0], bc.FORMAT)
        self.assertEqual(lines[1].split("\t")[0], "Surat")

    def test_build_writes_the_list_and_the_manifest(self):
        with tempfile.TemporaryDirectory() as tmp:
            src = os.path.join(tmp, "cities15000.zip")
            with zipfile.ZipFile(src, "w") as z:
                z.writestr(bc.MEMBER, CITIES)
            admin1 = os.path.join(tmp, "admin1.txt")
            with open(admin1, "w", encoding="utf-8") as f:
                f.write(ADMIN1)
            out = os.path.join(tmp, "out", "cities.tsv.gzip")
            manifest = os.path.join(tmp, "manifest.json")
            record = bc.build(src, admin1, out, manifest)
            self.assertEqual(record["output"]["rows"], 4)
            with open(manifest, encoding="utf-8") as f:
                self.assertEqual(json.load(f), record)
            with open(out, "rb") as f:
                self.assertEqual(bc.sha256(f.read()), record["output"]["sha256"])
            self.assertEqual(len(record["inputs"]["cities15000.zip"]), 64)


if __name__ == "__main__":
    unittest.main()
