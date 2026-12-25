#!/bin/bash
# Plays a match to the app in the simulator, looks into every section and takes pictures: on a usual iPhone, on the one that folds, then on an iPad.
# $1 - the built app, $2 - the folder for the pictures
set -euo pipefail
app="$1"; out="$2"; mkdir -p "$out"
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
token=0123456789abcdef0123456789abcdef
failed=
devices=$(xcrun simctl list devices available -j | python3 -c '
import json, sys
for runtime, devices in json.load(sys.stdin)["devices"].items():
    for d in devices:
        if "iOS" in runtime: print(d["udid"], d["name"])')
echo "$devices"
phones=$(grep ' iPhone ' <<< "$devices")
tablet=$(grep ' iPad ' <<< "$devices" | head -1 | cut -d' ' -f1 || true)
test -n "$tablet" || { echo "no iPad among the simulators"; exit 1; }

turn_on() {
    phone="$1"
    xcrun simctl boot "$phone"
    xcrun simctl bootstatus "$phone" -b > /dev/null
    xcrun simctl install "$phone" "$app"
}

# the simulator can not be turned from here: the same app is made to know only the lying screen
lay_down() {
    local lying="$work/lying/$(basename "$app")" key
    mkdir -p "$work/lying"
    cp -R "$app" "$work/lying/"
    for key in UISupportedInterfaceOrientations UISupportedInterfaceOrientations~ipad; do
        plutil -replace "$key" -json '["UIInterfaceOrientationLandscapeRight"]' "$lying/Info.plist"
    done
    plutil -replace UIRequiresFullScreen -bool YES "$lying/Info.plist"
    xcrun simctl install "$phone" "$lying"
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
start() { xcrun simctl launch "$phone" n7.ad2 -open companion -is_connected_before YES -token "$token" "$@"; }

# $1 - the picture, $2 - the section, $3 - a page over it, empty - the section itself. If the app falls the rest is checked all the same
look() { look_with "$1" -section "$2" -open "$3"; }

# $1 - the picture, then the settings of the app
look_with() {
    local words="$out/$1.log"
    xcrun simctl launch --stdout="$words" --stderr="$words" "$phone" n7.ad2 -AppleLanguages '(ru)' "${@:2}"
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
# the most watched stream of the game: a channel picked beforehand may be off the air. Asked for the way the app does it
live_channel() {
    python3 - feature/streams/screen/src/commonMain/kotlin/n7/ad2/streams/internal/data/TwitchApi.kt <<'PY' || echo monstercat
import json, re, sys, urllib.request
source = open(sys.argv[1], encoding="utf-8").read()
value = lambda name: re.search(rf'const val {name} = "?([^"\s]+)', source).group(1)
request = urllib.request.Request(f"{value('HELIX')}?first=1&game_id={value('GAME')}", headers={"client-id": value("CLIENT_ID"), "Authorization": "Bearer " + value("ACCESS_TOKEN")})
login = json.load(urllib.request.urlopen(request, timeout=20))["data"][0]["user_login"]
print(re.fullmatch(r"\w+", login).group())
PY
}

# a match that has not begun, its page is the one without data
next_match() {
    python3 - <<'PY' || echo https://dota2.ru/none
import re, urllib.request
agent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"
page = urllib.request.urlopen(urllib.request.Request("https://dota2.ru/esport/matches/", headers={"User-Agent": agent}), timeout=20).read().decode()
rows = [row for row in page.split("list-match-item")[1:] if 'class="live' not in row and 'class="score' not in row]
print("https://dota2.ru" + next(filter(None, (re.search(r"/esport/dota2/match/[\w-]+/", row) for row in rows))).group())
PY
}

look_around() {
    look_with "$1menu" -section HEROES
    look "$1heroes" HEROES ""
    look "$1hero" HEROES hero/Axe
    look "$1items" ITEMS ""
    look "$1item" ITEMS item/battle_fury
    look "$1news" NEWS ""
    look "$1matches" TOURNAMENTS ""
    look "$1streams" STREAMS ""
    look "$1next_match" TOURNAMENTS "match/$(next_match)"
    look "$1stream" STREAMS "stream/$(live_channel)"
    look "$1games" GAMES ""
    look_at_games "$1"
}

look_at_games() {
    look "$1game" GAMES game/invoker
    look "$1show" GAMES game/show
    look "$1mid" GAMES game/mid
    look "$1xo" GAMES game/xo
}

# $1 - the beginning of the names of the pictures, $2 - how long the match goes
home_and_match() {
    start -AppleLanguages '(ru)'
    shot "$1home" 12
    play "$2"
    shot "$1match" 0
    xcrun simctl terminate "$phone" n7.ad2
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
xcrun simctl launch "$phone" n7.ad2 -open companion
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
    home_and_match folding_ 4
    look_around folding_
    xcrun simctl shutdown "$phone"
fi

# ---- an iPad: upright, then on its side
turn_on "$tablet"
home_and_match ipad_ 4
look_around ipad_
lay_down
home_and_match ipad_lying_ 4
look_around ipad_lying_
# ---- the usual iPhone on its side: the least height of all
xcrun simctl shutdown "$phone"
turn_on "$usual"
lay_down
look_with lying_menu -section HEROES
look lying_intro HEROES companion
look_at_games lying_
ls -la "$out"
test -z "$failed" || { echo "failed${failed}"; exit 1; }
