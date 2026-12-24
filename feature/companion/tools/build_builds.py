"""Makes what the professionals build: engine/src/commonMain/resources/companion/builds.json.

Run it together with build_skills.py, after build_catalog.py, standard library only:

    python feature/companion/tools/build_builds.py [--days 30]

For every hero the purchases of real pro matches, the fresh ones apart from the older ones, every item is one letter; the
minute an item is usually there; and which items are bought more often against which hero. Where the public API of OpenDota can not be reached, save the answers
elsewhere and pass them: --matches fresh.json older.json (--show prints the addresses).
"""
import argparse
import json
import math
import time
import urllib.parse
from collections import Counter, defaultdict
from pathlib import Path
from statistics import median_low

from build_catalog import ASSETS, NEXT_LEVELS, OUT, report
from build_skills import API, OLDEST, load

# mithril_hammer:17 ogre_axe:20 black_king_bar:21
SQL = (
    "SELECT pm.match_id m, pm.player_slot s, pm.hero_id h, (SELECT string_agg((e->>'key')||':'||((e->>'time')::int/60), ' ' "
    "ORDER BY (e->>'time')::int) FROM unnest(pm.purchase_log) e WHERE e->>'key' IN ({items})) i "
    "FROM player_matches pm JOIN matches m USING(match_id) "
    "WHERE m.start_time > {since} AND m.start_time <= {until} AND pm.purchase_log IS NOT NULL"
)
# cheaper things are bought without help
PRICE = 900
# nothing is inside of these, but they are bought for themselves
WHOLE = {"blink", "aghanims_shard", "gem", "ghost", "lifesteal"}
DAGONS = {valve for valve in NEXT_LEVELS if valve.startswith("dagon")}
# minutes: what goes into the next item sooner is only a part of it
STEP = 4
BUILDS = 60
# less of them is said aloud
ENOUGH = 10
# an item against a hero: how sure it is, how much more often than usual, imaginary matches that calm the rare ones
SURE, MORE, CALM = 3.5, 1.25, 20
# of fewer purchases the usual minute is not known
TIMES = 5
LETTERS = [chr(code) for code in range(48, 1000) if chr(code).isalnum() and chr(code).isprintable()]


def read_build(text, prices, pieces):
    """Items in the order they were bought, with the minutes."""
    pairs = (pair.rsplit(":", 1) for pair in (text or "").split())
    # the next levels of Dagon are the same thing
    bought = [("dagon" if item in DAGONS else item, int(minute)) for item, minute in pairs]
    build = {}
    for place, (item, minute) in enumerate(bought):
        is_goal = prices.get(item, 0) >= PRICE and (pieces[item] or item in WHOLE)
        is_part = any(item in pieces.get(other, ()) and later - minute < STEP for other, later in bought[place + 1:])
        if is_goal and not is_part and item not in build:
            build[item] = minute
    return build


def count_against(players):
    """How many times more often an item is bought when the hero plays against, compared with the habits of every buyer."""
    matches, games, habits = defaultdict(list), Counter(), defaultdict(Counter)
    for player in players:
        matches[player["m"]].append(player)
        games[player["h"]] += 1
        habits[player["h"]].update(player["build"].keys())
    seen, usual, spread = Counter(), Counter(), Counter()
    for match in matches.values():
        for player in match:
            for enemy in match:
                if (enemy["s"] < 128) == (player["s"] < 128):
                    continue
                for item, count in habits[player["h"]].items():
                    share = count / games[player["h"]]
                    usual[item, enemy["h"]] += share
                    spread[item, enemy["h"]] += share * (1 - share)
                seen.update((item, enemy["h"]) for item in player["build"])
    more = defaultdict(dict)
    for (item, enemy), expected in sorted(usual.items()):
        times = (seen[item, enemy] + CALM) / (expected + CALM)
        if times >= MORE and seen[item, enemy] - expected >= SURE * math.sqrt(spread[item, enemy]):
            more[item][enemy] = round(times, 2)
    return more


def main():
    arguments = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    arguments.add_argument("--days", type=int, default=30)
    arguments.add_argument("--matches", type=Path, nargs=2)
    arguments.add_argument("--show", action="store_true")
    options = arguments.parse_args()
    items = {row["valve"]: row for row in json.loads((OUT / "items.json").read_text(encoding="utf-8"))}
    prices = {valve: row["cost"] for valve, row in items.items()}
    names = ",".join(f"'{valve}'" for valve, cost in prices.items() if cost >= PRICE)
    now, edges = int(time.time()), [0, options.days, OLDEST]
    urls = [
        f"{API}/explorer?sql=" + urllib.parse.quote(SQL.format(items=names, since=now - far * 86400, until=now - near * 86400))
        for near, far in zip(edges, edges[1:])
    ]
    if options.show:
        print(*urls, sep="\n")
        return

    def inside(valve):
        parts = items[valve]["parts"] if valve in items else []
        return set(parts).union(*map(inside, parts))

    pieces = {valve: inside(valve) for valve in items}
    ages = []
    for source in options.matches or urls:
        players = load(source if options.matches else None, source)["rows"]
        for player in players:
            player["build"] = read_build(player["i"], prices, pieces)
        ages.append(sorted(players, key=lambda player: (-player["m"], player["s"])))

    heroes = {}
    for path in sorted((ASSETS / "heroes").glob("*/en/description.json")):
        hero = json.loads(path.read_text(encoding="utf-8"))
        heroes[hero["id"]] = hero["key"]
    # one thing is a match that ended early
    fresh, older = ([(player["h"], player["build"]) for player in players if len(player["build"]) > 1] for players in ages)
    rows, few = {}, []
    for number, valve in sorted(heroes.items(), key=lambda pair: pair[1]):
        new, old = ([build for hero, build in age if hero == number] for age in (fresh, older))
        new = new[:BUILDS]
        old = old[:BUILDS - len(new)]
        rows[valve] = new, old
        if len(new) + len(old) < ENOUGH:
            few.append(f"{valve}: {len(new) + len(old)}")
    used = sorted({item for pair in rows.values() for builds in pair for build in builds for item in build})
    letter = dict(zip(used, LETTERS, strict=False))
    against = count_against(ages[0] + ages[1])
    minutes = defaultdict(lambda: defaultdict(list))
    for player in ages[0] + ages[1]:
        for item, minute in player["build"].items():
            minutes[player["h"]][item].append(minute)

    def line(valve, pair):
        return f"{json.dumps(valve)}:" + json.dumps([["".join(map(letter.get, build)) for build in builds] for builds in pair], ensure_ascii=False, separators=(",", ":"))

    parts = [
        '"items":' + json.dumps({letter[item]: item for item in used}, ensure_ascii=False, separators=(",", ":")),
        '"heroes":{\n' + ",\n".join(line(*row) for row in rows.items()) + "\n}",
        '"minutes":{\n' + ",\n".join(
            f"{json.dumps(valve)}:" + json.dumps(
                {letter[item]: median_low(times) for item, times in sorted(minutes[number].items()) if item in letter and len(times) >= TIMES},
                ensure_ascii=False, separators=(",", ":"),
            )
            for number, valve in sorted(heroes.items(), key=lambda pair: pair[1])
        ) + "\n}",
        '"against":{\n' + ",\n".join(
            f"{json.dumps(item)}:" + json.dumps({heroes[enemy]: times for enemy, times in enemies.items() if enemy in heroes}, separators=(",", ":"))
            for item, enemies in sorted(against.items()) if item in letter
        ) + "\n}",
    ]
    (OUT / "builds.json").write_text("{\n" + ",\n".join(parts) + "\n}\n", encoding="utf-8", newline="\n")
    print(f"{len(rows)} heroes, {sum(len(new) for new, _ in rows.values())} fresh builds, {sum(len(old) for _, old in rows.values())} older, {len(used)} items")
    print(f"{sum(map(len, against.values()))} items against heroes")
    report("too few builds", few)


if __name__ == "__main__":
    main()
