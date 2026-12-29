"""Build the bundled city list for the weather city lookup (#156).

Reads the GeoNames dump files `cities15000.zip` (cities with more than 15,000 people, and
capitals) and `admin1CodesASCII.txt` (state and province names), both from
https://download.geonames.org/export/dump/ (CC BY 4.0), and writes a gzipped, tab-separated list:

    name, ASCII name, country code, state or province (ASCII), latitude, longitude, population

The file ends in `.gzip`, not `.gz`: the Android build unpacks `.gz` assets and drops the suffix.
Coordinates keep 2 decimals: the app rounds every place to 1 decimal before it stores or sends
it. Rows are sorted by population, largest first, so the app takes the first match. Names in
other languages (`alternatenames`) are left out to keep the file small.

GeoNames changes the dump every day, so nothing is downloaded here and no download is pinned:
pass the two files you downloaded. The SHA-256 of both inputs and of the output go to
`manifest.json` next to this script, and the licence ledger names that manifest.

Usage (standard library only):
    python scripts/cities/build_cities.py --cities cities15000.zip --admin1 admin1CodesASCII.txt
"""
import argparse
import gzip
import hashlib
import io
import json
import os
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(ROOT, "core-data", "src", "main", "assets", "cities", "cities.tsv.gzip")
MANIFEST = os.path.join(HERE, "manifest.json")
MEMBER = "cities15000.txt"
FORMAT = "fabric-cities 1"

# GeoNames 'geoname' table columns (readme.txt), 0-based.
NAME, ASCII, LAT, LON, COUNTRY, ADMIN1, POPULATION = 1, 2, 4, 5, 8, 10, 14
COLUMNS = 19


def clean(text):
    """Tabs and line breaks would break the row format; GeoNames has none, but be safe."""
    return " ".join(text.replace("\t", " ").split())


def admin1_names(text):
    """`CC.code<TAB>name<TAB>ascii name<TAB>geonameid` lines to {"CC.code": ascii name}."""
    names = {}
    for line in text.splitlines():
        parts = line.split("\t")
        if len(parts) >= 3 and parts[0]:
            names[parts[0]] = clean(parts[2] or parts[1])
    return names


def rows(cities_text, admin1):
    """GeoNames rows to output rows, largest population first (ties: name, then country)."""
    out = []
    for line in cities_text.splitlines():
        f = line.split("\t")
        if len(f) < COLUMNS or not f[NAME] or not f[COUNTRY]:
            continue
        country = f[COUNTRY].upper()
        state = admin1.get(f"{country}.{f[ADMIN1]}", "")
        out.append((
            clean(f[NAME]),
            clean(f[ASCII]),
            country,
            state,
            f"{float(f[LAT]):.2f}",
            f"{float(f[LON]):.2f}",
            int(f[POPULATION] or 0),
        ))
    out.sort(key=lambda r: (-r[6], r[0], r[2]))
    return out


def encode(table):
    """Header line, then one tab-separated row each; gzip with a fixed time (same bytes again)."""
    text = FORMAT + "\n" + "".join("\t".join(map(str, r)) + "\n" for r in table)
    buf = io.BytesIO()
    with gzip.GzipFile(fileobj=buf, mode="wb", compresslevel=9, mtime=0, filename="") as gz:
        gz.write(text.encode("utf-8"))
    return buf.getvalue()


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def build(cities_zip, admin1_path, out=OUT, manifest=MANIFEST):
    with open(cities_zip, "rb") as f:
        zipped = f.read()
    with open(admin1_path, "rb") as f:
        admin1_bytes = f.read()
    cities_text = zipfile.ZipFile(io.BytesIO(zipped)).read(MEMBER).decode("utf-8")
    table = rows(cities_text, admin1_names(admin1_bytes.decode("utf-8")))
    data = encode(table)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "wb") as f:
        f.write(data)
    record = {
        "source": "https://download.geonames.org/export/dump/",
        "licence": "CC BY 4.0",
        "inputs": {
            "cities15000.zip": sha256(zipped),
            "admin1CodesASCII.txt": sha256(admin1_bytes),
        },
        "output": {"rows": len(table), "bytes": len(data), "sha256": sha256(data)},
    }
    with open(manifest, "w", encoding="utf-8", newline="\n") as f:
        json.dump(record, f, indent=2)
        f.write("\n")
    return record


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--cities", required=True, help="path to cities15000.zip")
    parser.add_argument("--admin1", required=True, help="path to admin1CodesASCII.txt")
    args = parser.parse_args()
    record = build(args.cities, args.admin1)
    print(f"{record['output']['rows']} rows, {record['output']['bytes']} bytes")


if __name__ == "__main__":
    main()
