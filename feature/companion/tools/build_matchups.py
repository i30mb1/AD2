"""Makes whom a hero is strong and weak against: feature/heroes/domain/impl/src/main/assets/matchups.json.

Run it before a release and a week after a big patch, standard library only:

    python feature/companion/tools/build_matchups.py [--phone SERIAL]

The numbers come from ordinary matches (All Pick, five days, about 1.7 million), two requests to the public API of OpenDota: it adds the
matches up itself and allows only a few such requests in a minute.
Where it can not be reached, --phone sends the requests through a phone connected with adb.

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

from build_catalog import ASSETS, ROOT
from build_skills import API, load

OUT = ROOT / "feature/heroes/domain/impl/src/main/assets/matchups.json"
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


def main():
    arguments = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    arguments.add_argument("--phone", help="serial of a phone from adb devices")
    options = arguments.parse_args()
    names = {}
    for path in (ASSETS / "heroes").glob("*/en/description.json"):
        hero = json.loads(path.read_text(encoding="utf-8"))
        names[hero["id"]] = hero["name"]

    last = int(ask(LATEST, options.phone)[0]["id"]) - NOT_YET
    games, wins = defaultdict(int), defaultdict(int)
    for row in ask(SQL.format(first=last - TAKEN, last=last), options.phone):
        one, other, count, won = int(row["r"]), int(row["d"]), int(row["games"]), int(row["wins"])
        games[one, other] += count
        wins[one, other] += won
        games[other, one] += count
        wins[other, one] += count - won

    played = {hero: sum(games[hero, enemy] for enemy in names) for hero in names}
    usual = {hero: sum(wins[hero, enemy] for enemy in names) / played[hero] for hero in names if played[hero]}
    heroes, short = {}, []
    for hero, name in sorted(names.items(), key=lambda pair: pair[1]):
        if hero not in usual:
            short.append(name)
            continue
        rows = []
        for enemy in usual:
            if enemy != hero and games[hero, enemy] >= FEWEST_GAMES:
                count, won = games[hero, enemy], wins[hero, enemy]
                rows.append({"hero": names[enemy], "advantage": round(advantage(won, count, usual[hero], usual[enemy]), 1), "winrate": round(100 * won / count, 1)})
        rows.sort(key=lambda row: (row["advantage"], row["hero"]))
        average = round(100 * usual[hero], 1)
        # an enemy that is weak itself is beaten often by everybody, one that is strong by nobody: both numbers have to agree,
        # and in whole percents, or the page says "usually wins 52%" and "wins 52%" against somebody he is weak against
        strong = [row for row in reversed(rows) if row["advantage"] >= LEAST and shown(row["winrate"]) > shown(average)][:KEPT]
        weak = [row for row in rows if row["advantage"] <= -LEAST and shown(row["winrate"]) < shown(average)][:KEPT]
        heroes[name] = {"winrate": average, "strong": strong, "weak": weak}
        if min(len(strong), len(weak)) < 5:
            short.append(name)
    lines = ",\n".join(f"{json.dumps(name)}:{json.dumps(row, separators=(',', ':'))}" for name, row in heroes.items())
    OUT.write_text(f'{{"day":"{date.today()}","heroes":{{\n{lines}\n}}}}\n', encoding="utf-8", newline="\n")
    print(f"{sum(games.values()) // 50} matches, {len(heroes)} heroes, too few enemies: {', '.join(short) or 'nobody'}")


if __name__ == "__main__":
    main()
