"""Makes the skill builds of the second screen: engine/src/commonMain/resources/companion/skills.json.

Run it two or three weeks after a big patch, standard library only:

    python feature/companion/tools/build_skills.py [--days 30] [--game "N:/SteamLibrary/steamapps/common/dota 2 beta"]

The order of the points comes from the pro matches since the patch (a rare hero takes older ones too), one request to the public API of OpenDota. Where it can
not be reached, save the answers elsewhere and pass them: --matches rows.json --abilities ability_ids.json (--show prints
the addresses). --game says which abilities share their levels and which talent stands on which side.
"""
import argparse
import json
import re
import time
import urllib.parse
import urllib.request
from collections import Counter, defaultdict
from pathlib import Path

from build_catalog import ASSETS, OUT, parse, read_vpk, report

API = "https://api.opendota.com/api"
SQL = (
    "SELECT pm.hero_id h, pm.ability_upgrades_arr a, m.start_time t FROM player_matches pm JOIN matches m USING(match_id) "
    "WHERE m.start_time > {since} AND pm.ability_upgrades_arr IS NOT NULL"
)
TALENT = "special_bonus_"
ATTRIBUTES = "special_bonus_attributes"
# the button belongs to the place of an ability: dotakeys.lst of the game
KEYS = "QWEDFR"
# fewer points are a game that ended early
ENOUGH = 14
OLDEST = 120
# one more point for an orb with these levels (7.41b), an orb has more levels than an ability
INVOKER, EXTRA_POINTS, ORB = "npc_dota_hero_invoker", [6, 12, 18], 8
FEW = 5


def load(path, url):
    if path:
        return json.loads(path.read_text(encoding="utf-8"))
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "AD2/1.0"}), timeout=100) as answer:
        return json.load(answer)


def read_hero(text, valve):
    """The abilities in the order of the buttons and the talents as "10left": in the file the right one of a pair is the first."""
    hero = dict(dict(parse(text)[0][1])[valve])
    slots = [hero[key] for key in sorted((key for key in hero if re.fullmatch(r"Ability\d+", key)), key=lambda key: int(key[7:]))]
    talents = [name for name in slots if name.startswith(TALENT)]
    return slots, {name: f"{10 + place // 2 * 5}{'left' if place % 2 else 'right'}" for place, name in enumerate(talents)}


def read_levels(text, skill):
    """When the hero can put points into the ultimate: 6, 12 and 18, Meepo has his own."""
    def find(block):
        for name, value in block:
            if isinstance(value, list):
                yield from [dict(value)] if name == skill else find(value)
    ultimate = next(find(parse(text)), {})
    first, between = int(ultimate.get("RequiredLevel", 6)), int(ultimate.get("LevelsBetweenUpgrades", 6))
    return list(range(first, 26, between)) if between != 6 else [6, 12, 18]


def read_links(block):
    """Pairs of abilities that get their points together: the two forms of Kez, the razes of Shadow Fiend."""
    for name, value in block:
        if isinstance(value, list):
            inside = dict(value)
            if "LinkedAbility" in inside:
                yield name, inside["LinkedAbility"]
            yield from read_links(value)


def is_talent(step):
    return step[0].isdigit()


def choose(builds):
    """One real build: glued of the favourites of every level it could ask for a fifth point in an ability of four."""
    full = [build for build in builds if len(build) >= ENOUGH] or builds
    favourite = [Counter(build[level] for build in full if level < len(build)).most_common(1)[0][0] for level in range(max(map(len, full)))]
    counts = Counter(step for build in full for step in set(build) if not is_talent(step))
    usual = [step for step, count in counts.most_common() if count * 2 > len(full)]
    best = max((build for build in full if set(usual) <= set(build)), key=lambda build: sum(a == b for a, b in zip(build, favourite)), default=full[0])
    # the game was over before the last points: what the others take there
    rest = [step for step in usual for _ in range(max(build.count(step) for build in full) - best.count(step))]
    steps, tiers = [], set()
    for step in best + rest + ["10", "15", "20", "25"]:
        if is_talent(step):
            tier = step[:2]
            if tier in tiers:
                continue
            tiers.add(tier)
            sides = Counter(one for build in full for one in build if one.startswith(tier) and len(one) > 2)
            step = sides.most_common(1)[0][0] if sides else tier
        steps.append(step)
    # some take the talent of 25 before the one of 20, it only confuses
    talents = iter(sorted(filter(is_talent, steps)))
    return [next(talents) if is_talent(step) else step for step in steps]


def fit(steps, most):
    """Every ability as many times as it has levels: some things of the game give a point more, some games ended before the last one."""
    seen, fitted = Counter(), []
    for step in steps:
        seen[step] += 1
        if is_talent(step) or seen[step] <= most[step]:
            fitted.append(step)
    return fitted + [step for step in most for _ in range(most[step] - seen[step])]


def main():
    arguments = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    arguments.add_argument("--days", type=int, default=30)
    arguments.add_argument("--game", type=Path, default=Path("N:/SteamLibrary/steamapps/common/dota 2 beta"))
    arguments.add_argument("--matches", type=Path)
    arguments.add_argument("--abilities", type=Path)
    arguments.add_argument("--show", action="store_true")
    options = arguments.parse_args()
    matches_url = f"{API}/explorer?sql=" + urllib.parse.quote(SQL.format(since=int(time.time()) - OLDEST * 86400))
    abilities_url = f"{API}/constants/ability_ids"
    if options.show:
        print(matches_url, abilities_url, sep="\n")
        return
    names = load(options.abilities, abilities_url)
    played = defaultdict(list)
    for row in load(options.matches, matches_url)["rows"]:
        played[row["h"]].append((row["t"], [names.get(str(ability), "") for ability in row["a"]]))
    fresh = time.time() - options.days * 86400

    heroes = {}
    for path in sorted((ASSETS / "heroes").glob("*/en/description.json")):
        hero = json.loads(path.read_text(encoding="utf-8"))
        heroes[hero["key"]] = hero
    files = {valve: f"scripts/npc/heroes/{valve}.txt" for valve in heroes}
    game = read_vpk(options.game / "game/dota/pak01_dir.vpk", set(files.values()))

    rows, few, strange = {}, [], []
    for valve, hero in heroes.items():
        slots, sides = read_hero(game[files[valve]], valve)
        known = {ability["key"]: ability["name"] for ability in hero["abilities"]}
        groups = {}
        for one, other in read_links(parse(game[files[valve]])):
            together = groups.get(one, {one}) | groups.get(other, {other})
            groups.update(dict.fromkeys(together, together))

        def to_step(point, number):
            if point.startswith(TALENT):
                return sides.get(point) or str(10 + min(number, 3) * 5)
            together = [skill for skill in groups.get(point, {point}) if skill in known]
            # the second button of an ability: Tether and Break Tether
            together = together or [skill for skill in known if point.startswith(skill)]
            return min(together, key=lambda skill: slots.index(skill) if skill in slots else 99, default=None)

        builds = []
        for at, points in played.get(hero["id"], []):
            build, number = [], 0
            for point in points:
                if point != ATTRIBUTES:
                    build.append(to_step(point, number))
                    number += point.startswith(TALENT)
            if None in build:
                strange.append(f"{valve}: {points[build.index(None)]}")
            elif build:
                builds.append((at, build))
        of_patch = [build for at, build in builds if at >= fresh]
        builds = of_patch if len(of_patch) >= FEW else [build for _, build in builds]
        if len(builds) < FEW:
            few.append(f"{valve}: {len(builds)}")
        if not builds:
            continue
        steps = choose(builds)
        own = [skill for skill in dict.fromkeys(steps) if skill in known]
        ultimate = next((ability["key"] for ability in hero["abilities"] if ability["kind"] == "ultimate" and ability["key"] in own), None)
        levels = read_levels(game[files[valve]], ultimate)
        steps = fit(steps, {skill: ORB if valve == INVOKER else len(levels) if skill == ultimate else 4 for skill in own})
        rows[valve] = {
            "names": {skill: known[skill] for skill in own},
            "keys": {skill: KEYS[slots.index(skill)] for skill in own if skill in slots[:len(KEYS)]},
            "ultimate": ultimate,
            "ultimateLevels": levels,
            "extraPoints": EXTRA_POINTS if valve == INVOKER else [],
            "steps": steps,
        }
    report("heroes with few matches", few)
    report("points that are not in the app", [f"{line} x{count}" for line, count in Counter(strange).most_common()])
    report("strange sums", [f"{valve}: {Counter(row['steps'])}" for valve, row in rows.items() if len(row["steps"]) != 19])
    report("without a key", [skill for row in rows.values() for skill in row["names"] if skill not in row["keys"]])
    report("without a picture", [skill for row in rows.values() for skill in row["names"] if not (ASSETS / f"images/abilities/{skill}.webp").exists()])
    lines = ",\n".join(f"{json.dumps(valve)}:{json.dumps(row, ensure_ascii=False, separators=(',', ':'))}" for valve, row in rows.items())
    (OUT / "skills.json").write_text("{\n" + lines + "\n}\n", encoding="utf-8", newline="\n")
    print(f"skills.json: {len(rows)}")


if __name__ == "__main__":
    main()
