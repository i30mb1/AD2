"""Makes how much gold and how many last hits other players have: engine/src/commonMain/resources/companion/benchmarks.json.

Run it together with build_builds.py, standard library only, it takes about seven minutes:

    python feature/companion/tools/build_benchmarks.py [--missing]

For every hero nine numbers of gold per minute and nine of last hits per ten minutes, for the cores and the supports apart:
one player of ten has less than the first number, nine of ten less than the last one. Matches of the last week of all ranks,
without Turbo. A hero whose answer is not full for both roles is left out. The public API of OpenDota takes 60 requests a minute;
when it goes away for long the file has what was collected, --missing asks only about the other heroes.
"""
import argparse
import json
import time
import urllib.request

from build_catalog import ASSETS, OUT, report
from build_skills import API

FILE = OUT / "benchmarks.json"
ROLES = "core", "support"
SHARES = [tenth / 10 for tenth in range(1, 10)]
# seconds between two requests and after an error: it is "too many requests" or a server that is not well
APART, REST = 1.1, 60
# sometimes an answer comes empty and the next one is full
TRIES = 5


def ask(hero, role):
    """None when every answer was empty."""
    request = urllib.request.Request(f"{API}/benchmarks?hero_id={hero}&role={role}", headers={"User-Agent": "stats-script/1.0"})
    problem = None
    for _ in range(TRIES):
        time.sleep(APART)
        try:
            with urllib.request.urlopen(request, timeout=60) as answer:
                usual, problem = read(json.load(answer)), None
        except (OSError, ValueError) as error:
            usual, problem = None, error
            print(f"{hero} {role}: {error}")
            time.sleep(REST)
        if usual:
            return usual
    if problem:
        raise problem
    return None


def read(answer):
    """None when a number is not there."""
    def numbers(name, times):
        values = {row["percentile"]: row["value"] for row in (answer.get("result") or {}).get(name) or []}
        return [round(values[share] * times) if values.get(share) is not None else None for share in SHARES]

    usual = {"gold": numbers("gold_per_min", 1), "lastHits": numbers("last_hits_per_min", 10)}
    return None if any(None in row for row in usual.values()) else usual


def write(rows):
    lines = ",\n".join(f"{json.dumps(valve)}:{json.dumps(usual, separators=(',', ':'))}" for valve, usual in sorted(rows.items()))
    FILE.write_text("{\n" + lines + "\n}\n", encoding="utf-8", newline="\n")


def main():
    arguments = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    arguments.add_argument("--missing", action="store_true")
    options = arguments.parse_args()
    rows, nothing = json.loads(FILE.read_text(encoding="utf-8")) if options.missing else {}, []
    try:
        for path in sorted((ASSETS / "heroes").glob("*/en/description.json")):
            hero = json.loads(path.read_text(encoding="utf-8"))
            if hero["key"] in rows:
                continue
            usual = {role: ask(hero["id"], role) for role in ROLES}
            if all(usual.values()):
                rows[hero["key"]] = usual
            else:
                nothing.append(f"{hero['name']}: {', '.join(role for role in ROLES if not usual[role])}")
    finally:
        write(rows)
    print(f"{len(rows)} heroes")
    report("not enough matches", nothing)


if __name__ == "__main__":
    main()
