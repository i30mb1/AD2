#!/bin/bash
# Plays a match to the app in the simulator and takes pictures of it.
# $1 - the built app, $2 - the folder for the pictures
set -euo pipefail
app="$1"; out="$2"; mkdir -p "$out"
token=0123456789abcdef0123456789abcdef
phone=$(xcrun simctl list devices available -j | python3 -c '
import json, sys
found = [d["udid"] for r, ds in json.load(sys.stdin)["devices"].items() if "iOS" in r for d in ds if d["name"].startswith("iPhone")]
print(found[-1])')
xcrun simctl boot "$phone"
xcrun simctl bootstatus "$phone" -b > /dev/null
xcrun simctl install "$phone" "$app"

shot() { sleep "${2:-4}"; xcrun simctl io "$phone" screenshot "$out/$1.png"; }

xcrun simctl launch "$phone" n7.ad2
shot intro 12
xcrun simctl terminate "$phone" n7.ad2

# the settings of the app may be given at the start: it is connected already and knows its key
start() { xcrun simctl launch "$phone" n7.ad2 -is_connected_before YES -token "$token" "$@"; }
start -AppleLanguages '(ru)'
shot home 8
curl -sSf --max-time 10 http://127.0.0.1:3000/ | grep -q "<html"
echo "the page for the computer opens"
curl -sSf --max-time 10 http://127.0.0.1:3000/status; echo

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
for second in 0 1 2 3 4 5 6 7 8; do test "$(send $((1120 + second)) 1240)" = 200; sleep 1; done
xcrun simctl io "$phone" screenshot "$out/match.png"

# the player looks at another app and comes back: the phone must be heard on the same port again
xcrun simctl launch "$phone" com.apple.Preferences
sleep 5
if curl -s -o /dev/null --max-time 3 http://127.0.0.1:3000/status; then echo "the hidden app still holds the port"; exit 1; fi
xcrun simctl launch "$phone" n7.ad2
sleep 5
test "$(send 1140 1300)" = 200
echo "it listens again after another app"
shot back 1
xcrun simctl terminate "$phone" n7.ad2

# the app has no Ukrainian: it must be in Russian, the second language of this phone
start -AppleLanguages '(uk, ru)'
shot second_language 8
ls -la "$out"
