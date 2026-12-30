# What check.sh and store-pictures.sh do with a simulator. They set $app - the built app, $out - the folder for the pictures.
token=0123456789abcdef0123456789abcdef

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
start() { xcrun simctl launch "$phone" n7.ad2 -open companion -is_connected_before YES -token "$token" "$@"; }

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
