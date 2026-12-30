#!/bin/bash
# Takes the pictures for the App Store in both languages, iosApp/store/make_pictures.py puts them into frames.
# $1 - the built app, $2 - the folder for the pictures, $3 - "iphone" or "ipad", $4 - the only picture wanted, empty - all of them
set -euo pipefail
app="$1"; out="$2/$3"; only="${4:-}"
source "$(dirname "$0")/simulator.sh"
case "$3" in
    iphone) wanted='iPhone [0-9]+ Pro Max' ;;
    ipad) wanted='iPad Pro.* 13' ;;
esac
devices=$(xcrun simctl list devices available)
echo "$devices"
# the newest is the last
udid=$(grep -E "$wanted" <<< "$devices" | tail -1 | grep -oE '[0-9A-F]{8}(-[0-9A-F]{4}){3}-[0-9A-F]{12}')
turn_on "$udid"
xcrun simctl status_bar "$phone" override --time 9:41 --dataNetwork wifi --wifiMode active --wifiBars 3 \
    --cellularMode active --cellularBars 4 --batteryState charged --batteryLevel 100

pages="heroes HEROES
hero HEROES hero/Mars
guide HEROES hero/Mars/guide
items ITEMS
item ITEMS item/battle_fury
matches TOURNAMENTS
games GAMES
show GAMES game/show
mid GAMES game/mid
invoker GAMES game/invoker
xo GAMES game/xo"

wanted() { test -z "$only" || test "$only" = "$1"; }

for language in ru en; do
    mkdir -p "$out/$language"
    words=(-AppleLanguages "($language)")
    if wanted menu; then
        # the menu is what is seen without a page to open
        xcrun simctl launch "$phone" n7.ad2 -section HEROES "${words[@]}"
        shot "$language/menu" 12
        xcrun simctl terminate "$phone" n7.ad2
    fi
    while read -r name section page <&3; do
        wanted "$name" || continue
        xcrun simctl launch "$phone" n7.ad2 -section "$section" -open "$page" "${words[@]}"
        shot "$language/$name" 8
        xcrun simctl terminate "$phone" n7.ad2
    done 3<<< "$pages"
    if wanted match; then
        start "${words[@]}"
        sleep 8
        # the match goes on while the picture is taken: the numbers get dim as soon as the packets are late
        play 25 &
        shot "$language/match" 8
        wait $!
        xcrun simctl terminate "$phone" n7.ad2
    fi
done
ls -lR "$out"
