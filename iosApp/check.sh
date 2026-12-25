#!/bin/bash
# Plays a match to the app in the simulator, looks into every section and takes pictures: on a usual iPhone, then on the one that folds.
# $1 - the built app, $2 - the folder for the pictures
set -euo pipefail
app="$1"; out="$2"; mkdir -p "$out"
token=0123456789abcdef0123456789abcdef
failed=
phones=$(xcrun simctl list devices available -j | python3 -c '
import json, sys
for runtime, devices in json.load(sys.stdin)["devices"].items():
    for d in devices:
        if "iOS" in runtime and d["name"].startswith("iPhone"): print(d["udid"], d["name"])')
echo "$phones"

turn_on() {
    phone="$1"
    xcrun simctl boot "$phone"
    xcrun simctl bootstatus "$phone" -b > /dev/null
    xcrun simctl install "$phone" "$app"
}

# a phone that folds has two screens and asks which one is wanted
shot() {
    sleep "${2:-4}"
    local answer
    if answer=$(xcrun simctl io "$phone" screenshot "$out/$1.png" 2>&1); then return; fi
    local screens; screens=$(grep -oE -- '--display=[0-9]+' <<< "$answer" || true)
    test -n "$screens" || { echo "$answer"; return 1; }
    for screen in $screens; do xcrun simctl io "$phone" screenshot "$screen" "$out/$1-screen${screen#*=}.png"; done
}

# the settings of the app may be given at the start: it is connected already and knows its key
start() { xcrun simctl launch "$phone" n7.ad2 -section MATCH -is_connected_before YES -token "$token" "$@"; }

# $1 - the picture, $2 - the section, $3 - a page in it, may be empty. If the app falls the rest is checked all the same
look() {
    local words="$out/$1.log"
    xcrun simctl launch --stdout="$words" --stderr="$words" "$phone" n7.ad2 -AppleLanguages '(ru)' -section "$2" -open "$3"
    shot "$1" 9
    if xcrun simctl terminate "$phone" n7.ad2 2> /dev/null; then return; fi
    failed="$failed; the app falls in $1"
    echo "---- the app falls in $1"
    tail -n 40 "$words" || true
    sleep 5
    python3 - ~/Library/Logs/DiagnosticReports <<'PY' || true
import glob, json, os, sys
report = json.loads(open(max(glob.glob(sys.argv[1] + "/MyMatch*.ips"), key=os.path.getmtime)).read().split("\n", 1)[1])
print(report.get("exception"), report.get("termination"))
for frame in next(t for t in report["threads"] if t.get("triggered"))["frames"][:30]: print("   ", frame.get("symbol") or frame.get("imageOffset"))
PY
}
look_around() {
    look "$1heroes" HEROES ""
    look "$1hero" HEROES hero/Axe
    look "$1items" ITEMS ""
    look "$1item" ITEMS item/battle_fury
    look "$1news" NEWS ""
    look "$1matches" NEWS part/TOURNAMENTS
    look "$1streams" NEWS part/STREAMS
    # a channel that is on day and night
    look "$1stream" NEWS stream/monstercat
    look "$1games" GAMES ""
    look "$1game" GAMES game/invoker
}

send() {
    python3 - "$token" "$1" "$2" <<'PY' | curl -sS -o /dev/null -w '%{http_code}\n' --max-time 10 -H 'Content-Type: application/json' --data-binary @- http://127.0.0.1:3000/
import json, sys
clock, gold = int(sys.argv[2]), int(sys.argv[3])
print(json.dumps({
    "auth": {"token": sys.argv[1]},
    "map": {"name": "start", "matchid": "77", "game_time": clock + 100, "clock_time": clock, "daytime": True, "game_state": "DOTA_GAMERULES_STATE_GAME_IN_PROGRESS", "paused": False, "win_team": "none"},
    "player": {"accountid": "1", "activity": "playing", "team_name": "radiant", "kills": 3, "deaths": 1, "assists": 4, "gold": gold, "gold_reliable": 100, "gold_unreliable": gold - 100, "gpm": 480, "last_hits": 90},
    "hero": {"id": 104, "name": "npc_dota_hero_legion_commander", "level": 12, "xpos": -3000, "ypos": -2500, "alive": True, "respawn_seconds": 0, "health_percent": 90, "buyback_cost": 700, "buyback_cooldown": 0},
    "items": {"slot0": {"name": "item_phase_boots"}, "slot1": {"name": "item_ogre_axe"}, "teleport0": {"name": "item_tpscroll", "charges": 1}},
}))
PY
}
play() { for second in $(seq 0 "$1"); do test "$(send $((1120 + second)) 1240)" = 200; sleep 1; done; }

# ---- a usual iPhone
usual=$(grep -E ' iPhone [0-9]+( Pro)?$' <<< "$phones" | tail -1 | cut -d' ' -f1)
turn_on "$usual"
xcrun simctl launch "$phone" n7.ad2 -section MATCH
shot intro 12
xcrun simctl terminate "$phone" n7.ad2

start -AppleLanguages '(ru)'
shot home 8
curl -sSf --max-time 10 http://127.0.0.1:3000/ | grep -q "<html"
echo "the page for the computer opens"
curl -sSf --max-time 10 http://127.0.0.1:3000/status; echo
play 8
shot match 0

# the player looks at another app and comes back: the phone must be heard on the same port again
xcrun simctl launch "$phone" com.apple.Preferences
# the phone of the cloud may take long to show another app
for second in $(seq 1 30); do
    answer=$(curl -s -o /dev/null -w '%{http_code}' --max-time 3 http://127.0.0.1:3000/status) || answer=closed
    if [ "$answer" = closed ]; then break; fi
    sleep 1
done
echo "the port of the hidden app after $second s: $answer"
shot hidden 0
# the rest is checked all the same: a turn in the cloud is waited for hours
test "$answer" = closed || failed="; the hidden app still holds the port"
xcrun simctl launch "$phone" n7.ad2
sleep 5
test "$(send 1140 1300)" = 200
echo "it listens again after another app"
shot back 1
xcrun simctl terminate "$phone" n7.ad2

# the app has no Ukrainian: it must be in Russian, the second language of this phone
start -AppleLanguages '(uk, ru)'
shot second_language 8
xcrun simctl terminate "$phone" n7.ad2
look_around ""
xcrun simctl shutdown "$phone"

# ---- the one that folds is the last in the list of Xcode
folding=$(tail -1 <<< "$phones" | cut -d' ' -f1)
if [ "$folding" != "$usual" ]; then
    turn_on "$folding"
    start -AppleLanguages '(ru)'
    shot folding_home 12
    play 4
    shot folding_match 0
    xcrun simctl terminate "$phone" n7.ad2
    look_around folding_
fi
ls -la "$out"
test -z "$failed" || { echo "failed${failed}"; exit 1; }
