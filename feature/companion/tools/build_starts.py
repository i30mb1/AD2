"""Makes what to buy before the horn: engine/src/commonMain/resources/companion/starts.json.

Run it together with build_skills.py, standard library only:

    python feature/companion/tools/build_starts.py [--days 30]

One real purchase of a pro match for every hero, the one that is most like all the others. A rare hero takes older matches
too. Where the public API of OpenDota can not be reached, save the answers elsewhere and pass them:
--matches fresh.json [older.json ...] (--show prints the addresses).
"""
import argparse
import json
import time
import urllib.parse
from collections import Counter, defaultdict
from pathlib import Path

from build_catalog import ASSETS, OUT, report
from build_skills import API, OLDEST, load

SQL = (
    "SELECT h, i, count(*) c FROM (SELECT pm.hero_id h, (SELECT string_agg(e->>'key', ' ' ORDER BY e->>'key') "
    "FROM unnest(pm.purchase_log) e WHERE (e->>'time')::int < 0) i FROM player_matches pm JOIN matches m USING(match_id) "
    "WHERE m.start_time > {since} AND pm.purchase_log IS NOT NULL) t WHERE i IS NOT NULL GROUP BY h, i"
)
GOLD = 600
# less is a player who has not finished the shopping
SPENT = 350
ENOUGH = 15


def likeness(one, other):
    return 2 * (one & other).total() / (one.total() + other.total())


def choose(purchases):
    """The most usual one: every other purchase votes for those that look like it."""
    return max(purchases, key=lambda one: sum(count * likeness(one[0], other) for other, count in purchases))[0]


def main():
    arguments = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    arguments.add_argument("--days", type=int, default=30)
    arguments.add_argument("--matches", type=Path, nargs="+")
    arguments.add_argument("--show", action="store_true")
    options = arguments.parse_args()
    urls = [f"{API}/explorer?sql=" + urllib.parse.quote(SQL.format(since=int(time.time()) - days * 86400)) for days in (options.days, OLDEST)]
    if options.show:
        print(*urls, sep="\n")
        return
    prices = {row["valve"]: row["cost"] for row in json.loads((OUT / "items.json").read_text(encoding="utf-8"))}
    purchases = defaultdict(list)
    for source in options.matches or urls:
        fresh = defaultdict(list)
        for row in load(source if options.matches else None, source)["rows"]:
            # an observer and a sentry in one place are written once more as a third thing
            items = Counter(item for item in row["i"].split() if item != "ward_dispenser")
            if all(item in prices for item in items) and SPENT <= sum(prices[item] * count for item, count in items.items()) <= GOLD:
                fresh[row["h"]].append((items, row["c"]))
        for hero, found in fresh.items():
            if sum(count for _, count in purchases[hero]) < ENOUGH:
                purchases[hero] = found

    rows, nothing = {}, []
    for path in sorted((ASSETS / "heroes").glob("*/en/description.json")):
        hero = json.loads(path.read_text(encoding="utf-8"))
        if purchases[hero["id"]]:
            chosen = choose(purchases[hero["id"]])
            rows[hero["key"]] = sorted(chosen.elements(), key=lambda item: (-prices[item], item))
        else:
            nothing.append(hero["name"])
    lines = ",\n".join(f"{json.dumps(valve)}:{json.dumps(items, separators=(',', ':'))}" for valve, items in sorted(rows.items()))
    (OUT / "starts.json").write_text("{\n" + lines + "\n}\n", encoding="utf-8", newline="\n")
    print(f"{len(rows)} heroes")
    report("nothing to buy", nothing)


if __name__ == "__main__":
    main()
