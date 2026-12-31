"""Makes whom a hero is strong and weak against: matchups.json and pairs.json in feature/heroes/domain/impl/src/main/assets.

Run it before a release and a week after a big patch, standard library only:

    python feature/companion/tools/build_matchups.py [--phone SERIAL]

The numbers come from ordinary matches (All Pick, five days, about 1.7 million), two requests to the public API of OpenDota: it adds the
matches up itself and allows only a few such requests in a minute.
Where it can not be reached, --phone sends the requests through a phone connected with adb.

matchups.json has only the clearest enemies, the page of a hero is built from it at once. pairs.json has everybody against everybody,
the draft is advised from it: both are written from the same numbers, so they never argue with each other.

The advantage is how much more often a hero wins against an enemy than the strength of the two alone suggests: with the bare
winrate every hero would have the same enemies, the ones that are strong now. /heroes/{id}/matchups of the same API is no
good: it counts tournaments only, some tens of games for a pair.
"""
import argparse
import json
import math
import subprocess
import time
import urllib.parse
from collections import defaultdict
from datetime import date
from itertools import combinations

from build_catalog import ASSETS, ROOT
from build_skills import API, load

OUT = ROOT / "feature/heroes/domain/impl/src/main/assets"
# matches where nobody has a known rank are left out: one in eleven, and they take four points of a winrate from Vengeful Spirit alone
SQL = (
    "SELECT r, d, count(*) games, sum(w) wins FROM (SELECT radiant_win::int w, unnest(radiant_team) r, dire_team t FROM public_matches "
    "WHERE match_id >= {first} AND match_id < {last} AND game_mode = 22 AND lobby_type IN (0, 7) AND duration >= 900 "
    "AND avg_rank_tier IS NOT NULL) m, unnest(t) d GROUP BY r, d"
)
LATEST = "SELECT max(match_id) id FROM public_matches"
# match numbers go up by about two million a day, the newest matches are still being collected and the short ones come first
TAKEN, NOT_YET = 10_000_000, 500_000
# how far apart real advantages lie: with few games a big one is rather luck, so it is pulled to zero
SPREAD = 0.014
# points of a winrate an enemy has to differ by, and how many of them are kept
LEAST, KEPT = 1.0, 8
FEWEST_GAMES = 200


def ask(sql, phone):
    url = f"{API}/explorer?sql=" + urllib.parse.quote(sql)
    for attempt in range(3):
        try:
            if phone:
                answer = json.loads(subprocess.run(["adb", "-s", phone, "exec-out", f"curl -s -m 100 '{url}'"], capture_output=True, check=True).stdout)
            else:
                answer = load(None, url)
            if answer.get("rows"):
                return answer["rows"]
            problem = answer.get("err") or answer.get("error")
        # no network, a refusal, a page instead of the numbers
        except (OSError, ValueError, subprocess.CalledProcessError) as error:
            problem = type(error).__name__
        print(f"OpenDota: {problem}, trying again")
        time.sleep(20 * (attempt + 1))
    raise SystemExit("OpenDota does not answer, try later")


def shown(winrate):
    """The whole percent the app shows."""
    return math.floor(winrate + 0.5)


def logit(share):
    return math.log(share / (1 - share))


def advantage(wins, games, own, other):
    expected = 1 / (1 + math.exp(logit(other) - logit(own)))
    return 100 * (wins / games - expected) * SPREAD ** 2 / (SPREAD ** 2 + 0.25 / games)


def is_strong(advantage, winrate, average):
    """An enemy that is weak itself is beaten often by everybody, one that is strong by nobody: both numbers have to agree,
    and in whole percents, or the page says "usually wins 52%" and "wins 52%" against somebody he is weak against."""
    return advantage >= LEAST and shown(winrate) > shown(average)


def is_weak(advantage, winrate, average):
    return advantage <= -LEAST and shown(winrate) < shown(average)


def main_roles(roles):
    """What the hero is taken for: the game calls Axe a bit of a carry too. Who is a bit of everything has all of it."""
    return [row["role"] for row in roles if row["level"] > 1] or [row["role"] for row in roles]


def write_matchups(day, usual, pairs, names):
    """The clearest enemies of every hero. Returns those who have too few of them."""
    heroes, short = {}, []
    for hero in usual:
        rows = [{"hero": names[enemy], "advantage": pairs[hero, enemy][0], "winrate": pairs[hero, enemy][1]} for enemy in usual if (hero, enemy) in pairs]
        rows.sort(key=lambda row: (row["advantage"], row["hero"]))
        average = usual[hero]
        strong = [row for row in reversed(rows) if is_strong(row["advantage"], row["winrate"], average)][:KEPT]
        weak = [row for row in rows if is_weak(row["advantage"], row["winrate"], average)][:KEPT]
        heroes[names[hero]] = {"winrate": average, "strong": strong, "weak": weak}
        if min(len(strong), len(weak)) < 5:
            short.append(names[hero])
    write("matchups.json", day, heroes)
    return short


def is_doubtful(one, other, usual, pairs):
    """There is an advantage, but neither of the two wins more or less often than usual because of it: their pages would not name each other."""
    if (one, other) not in pairs or abs(pairs[one, other][0]) < LEAST:
        return False
    sides = (*pairs[one, other], usual[one]), (*pairs[other, one], usual[other])
    return not any(is_strong(*side) or is_weak(*side) for side in sides)


def write_pairs(day, usual, pairs, names, roles):
    """Every pair once: a row has the advantages of a hero over those who stand after him, in tenths of a percent, null where the games are too few."""
    order = list(usual)
    heroes = {}
    for place, hero in enumerate(order):
        after = order[place + 1:]
        found = [pairs.get((hero, enemy)) for enemy in after]
        heroes[names[hero]] = {"roles": roles[hero], "advantages": [pair and round(10 * pair[0]) for pair in found]}
        if doubtful := [names[enemy] for enemy in after if is_doubtful(hero, enemy, usual, pairs)]:
            heroes[names[hero]]["doubtful"] = doubtful
    write("pairs.json", day, heroes)


def write(name, day, heroes):
    lines = ",\n".join(f"{json.dumps(hero)}:{json.dumps(row, separators=(',', ':'))}" for hero, row in heroes.items())
    (OUT / name).write_text(f'{{"day":"{day}","heroes":{{\n{lines}\n}}}}\n', encoding="utf-8", newline="\n")


def main():
    arguments = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    arguments.add_argument("--phone", help="serial of a phone from adb devices")
    options = arguments.parse_args()
    names, roles = {}, {}
    for path in (ASSETS / "heroes").glob("*/en/description.json"):
        hero = json.loads(path.read_text(encoding="utf-8"))
        names[hero["id"]] = hero["name"]
        roles[hero["id"]] = main_roles(hero["roles"])

    last = int(ask(LATEST, options.phone)[0]["id"]) - NOT_YET
    games, wins = defaultdict(int), defaultdict(int)
    for row in ask(SQL.format(first=last - TAKEN, last=last), options.phone):
        one, other, count, won = int(row["r"]), int(row["d"]), int(row["games"]), int(row["wins"])
        games[one, other] += count
        wins[one, other] += won
        games[other, one] += count
        wins[other, one] += count - won

    played = {hero: sum(games[hero, enemy] for enemy in names) for hero in names}
    share = {hero: sum(wins[hero, enemy] for enemy in names) / played[hero] for hero in sorted(names, key=names.get) if played[hero]}
    usual = {hero: round(100 * share[hero], 1) for hero in share}
    pairs = {}
    for one, other in combinations(share, 2):
        count, won = games[one, other], wins[one, other]
        if count >= FEWEST_GAMES:
            gain, winrate = round(advantage(won, count, share[one], share[other]), 1), round(100 * won / count, 1)
            pairs[one, other] = gain, winrate
            pairs[other, one] = -gain, round(100 - winrate, 1)
    day = date.today()
    short = [names[hero] for hero in names if hero not in share] + write_matchups(day, usual, pairs, names)
    write_pairs(day, usual, pairs, names, roles)
    rare = [f"{names[one]} - {names[other]}" for one, other in combinations(share, 2) if (one, other) not in pairs]
    print(f"{sum(games.values()) // 50} matches, {len(share)} heroes, too few enemies: {', '.join(short) or 'nobody'}, too few games: {', '.join(rare) or 'no pair'}")


if __name__ == "__main__":
    main()
