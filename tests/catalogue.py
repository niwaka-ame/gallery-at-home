"""Offline checks of the catalogue and packaged artwork."""
import csv
import json
import re
import zipfile
from pathlib import Path
from urllib.parse import urlsplit

assets = Path("app/src/main/assets")
data = json.loads((assets / "collection.json").read_text(encoding="utf-8"))
works = {w["id"]: w for w in data["works"]}
groups = data["groups"]
assert len(works) == len(data["works"]) == 1450
assert [len(g) for g in groups] == [50, 96, 10, 11, 3]
assert data["hero"] in works
assert [len(r["ids"]) for r in groups[4]] == [50, 48, len(works)]
for group in groups:
    for route in group:
        assert route["cover"] in works
        assert not re.search("new rooms|edition [12]|version [12]", route["title"] + route["desc"], re.I)
        assert len(set(route["ids"])) == len(route["ids"]) > 0
        assert set(route["ids"]) <= works.keys()
order = [i for room in groups[0] for i in room["ids"]]
assert order == groups[4][2]["ids"]
assert set(order) == set(works)
for number, room in enumerate(groups[0], 1):
    assert all(works[i]["room_no"] == number for i in room["ids"])
thumbs = {}
for path in Path("artwork/thumbnails").glob("*.zip"):
    with zipfile.ZipFile(path) as bundle:
        for name in bundle.namelist():
            uid = Path(name).stem
            assert uid not in thumbs and name == f"thumbs/{uid}.webp"
            assert works[uid]["museum"] == path.stem
            thumbs[uid] = bundle.read(name)
assert thumbs.keys() == works.keys()
with open("CREDITS.csv", encoding="utf-8-sig", newline="") as file:
    credits = list(csv.DictReader(file))
    assert len(credits) == len(works) and {row["id"] for row in credits} == works.keys()
    for row in credits:
        w = works[row["id"]]
        assert row["changes"]
        assert all(value == str(w[key]) for key, value in row.items() if key != "changes")
for uid, work in works.items():
    assert work["museum"] != "KHM"
    assert all(work[k] for k in ["artist","title","date","looking_note","credit_line","w","h"])
    assert work["photographer"] in work["credit_line"]
    if work["rights"] == "CC BY 4.0":
        assert work["rights_url"] == "https://creativecommons.org/licenses/by/4.0/"
    for k in ("large", "web", "record_url", "image_source_url"):
        url = urlsplit(work[k])
        assert url.scheme == "https" and url.netloc
    raw = thumbs[uid]
    assert raw[:4] == b"RIFF" and raw[8:12] == b"WEBP"
apk = Path("build/Gallery-at-Home.apk")
if apk.exists():
    with zipfile.ZipFile(apk) as package:
        assert package.testzip() is None
        for name in ("LICENSE", "NOTICE"):
            assert package.read(f"assets/{name}") == Path(name).read_bytes()
        for p in assets.rglob("*"):
            if p.is_file():
                assert package.read(p.relative_to(assets.parent).as_posix()) == p.read_bytes()
        for uid, raw in thumbs.items():
            assert package.read(f"assets/thumbs/{uid}.webp") == raw
        assert "classes.dex" in package.namelist()
print(f"{len(works):,} artworks, thumbnail files, routes and credits passed.")

# Exercise the same production selection algorithm for every painting in the app.
import sys
if len(sys.argv) > 1:
    with open(sys.argv[1], "w", encoding="utf-8") as out:
        for work in works.values():
            print(*(work[k] for k in ("id", "museum", "web", "large", "w", "h", "bytes")),
                  sep="\t", file=out)
