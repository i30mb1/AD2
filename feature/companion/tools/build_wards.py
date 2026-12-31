"""Makes where the professionals put observer wards: engine/src/commonMain/resources/companion/wards.json.

Run it two or three weeks after a patch that has changed the map, standard library only, one request to the public API of OpenDota:

    python feature/companion/tools/build_wards.py --patch 7.42

For each side and each part of the game the most used places: in how many matches of a hundred that got so far the side had
a ward there, and how many seconds half of the wards stood. The places are in the units of the packets, as in DotaMap.kt.
Where the API can not be reached, save the answer elsewhere and pass it: --wards rows.json (--show prints the address). When it
says 503, try again in a minute.

WardsPageTest.kt compares the places with the rocks for wards that are drawn on the map of build_map.py.
"""
import argparse
import json
import urllib.parse
import urllib.request
from collections import Counter, defaultdict
from math import dist
from pathlib import Path
from statistics import median_low

from build_catalog import OUT
from build_skills import API

FILE = OUT / "wards.json"
SQL = (
    "SELECT m.match_id m, m.duration d, pm.player_slot < 128 r, (o->>'time')::int t, (o->>'x')::float x, (o->>'y')::float y, "
    "(SELECT min((l->>'time')::int) FROM unnest(pm.obs_left_log) l WHERE l->>'ehandle' = o->>'ehandle') e "
    "FROM player_matches pm JOIN matches m USING(match_id) JOIN match_patch p USING(match_id) CROSS JOIN unnest(pm.obs_log) o "
    "WHERE p.patch = '{patch}'"
)
# seconds of the clock of the game, a part starts here and ends where the next one starts
PARTS = {"BEFORE": -90, "TO_10": 0, "TO_20": 600, "TO_35": 1200, "LATER": 2100}
# the game counts the map in cells, the middle of the map is 128
CELL, MIDDLE = 128, 128
# cells: wards that are closer than this stand in one place, and a finger does not tell them apart either
JOIN = 5
MOST = 20
# of fewer wards the place is an accident
ENOUGH = 20
# seconds a ward stands when nobody touches it
WHOLE = 360


def ask(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "stats-script/1.0"}), timeout=100) as answer:
        return json.load(answer)


def find_places(wards):
    """The busiest place takes the wards around it, then the next one. A place is a cell where wards really stand: between two of them may be a cliff."""
    cells = defaultdict(list)
    for ward in wards:
        cells[round(ward["x"]), round(ward["y"])].append(ward)
    while cells:
        def around(cell, far):
            return sum(len(others) for other, others in cells.items() if dist(cell, other) <= far)

        busiest = max(sorted(cells), key=lambda cell: around(cell, JOIN))
        spot = max((cell for cell in sorted(cells) if dist(cell, busiest) <= JOIN), key=lambda cell: around(cell, 1.5))
        yield spot, [ward for cell in list(cells) if dist(cell, spot) <= JOIN for ward in cells.pop(cell)]


def read_part(wards, matches):
    """@param matches how many of them got to this part"""
    rows = []
    for (x, y), group in find_places(wards):
        # a ward the end of the match has cut would make the time shorter
        times = [min(ward["e"] - ward["t"], WHOLE) for ward in group if ward["e"] is not None and ward["d"] - ward["t"] >= WHOLE]
        if len(times) >= ENOUGH:
            share = round(100 * len({ward["m"] for ward in group}) / matches)
            rows.append({"x": (x - MIDDLE) * CELL, "y": (y - MIDDLE) * CELL, "share": share, "seconds": median_low(times)})
    return sorted(rows, key=lambda row: -row["share"])[:MOST]


def main():
    arguments = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    arguments.add_argument("--patch", required=True)
    arguments.add_argument("--wards", type=Path)
    arguments.add_argument("--show", action="store_true")
    options = arguments.parse_args()
    url = f"{API}/explorer?sql=" + urllib.parse.quote(SQL.format(patch=options.patch))
    if options.show:
        print(url)
        return
    wards = (json.loads(options.wards.read_text(encoding="utf-8")) if options.wards else ask(url))["rows"]
    lengths = {ward["m"]: ward["d"] for ward in wards}
    ends = dict(zip(PARTS, [*PARTS.values()][1:]))
    sides = {}
    for side, is_radiant in (("radiant", True), ("dire", False)):
        sides[side] = {}
        for part, start in PARTS.items():
            inside = [ward for ward in wards if ward["r"] == is_radiant and start <= ward["t"] < ends.get(part, float("inf"))]
            matches = sum(length > start for length in lengths.values())
            sides[side][part] = read_part(inside, matches)
            print(f"{side} {part}: {len(sides[side][part])} places of {len(inside)} wards in {matches} matches")

    def lines(parts):
        return ",\n".join(f"{json.dumps(part)}:[\n" + ",\n".join(json.dumps(row, separators=(",", ":")) for row in rows) + "\n]" for part, rows in parts.items())

    text = f'{{\n"patch":{json.dumps(options.patch)},\n"matches":{len(lengths)},\n' + ",\n".join(f'"{side}":{{\n{lines(parts)}\n}}' for side, parts in sides.items()) + "\n}\n"
    FILE.write_bytes(text.encode("utf-8"))
    print(FILE, FILE.stat().st_size)


if __name__ == "__main__":
    main()
