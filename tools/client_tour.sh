#!/bin/sh
# Opens the real client in a throwaway singleplayer world and plays a scripted tour: console commands
# at given seconds after the player joins, with screenshots of the screen along the way. Reports client
# crashes and errors. Opens a game window and needs screen recording permission for the screenshots, which capture
# only that window (tools/game_window.swift finds it), even while other windows cover it.
#
# usage: [TOUR_UNCONFIRMED=1] tools/client_tour.sh <tour file> [output directory]
# TOUR_UNCONFIRMED leaves the save without the pre-confirmed experimental settings flag.
# Tour file lines:  "<second> <command>",  "<second> shot <name>"  or  "<second> input <cliclick commands>" (keys and
# clicks in the game window, such as "kp:num-1" or "m:960,600 c:."; letters and function keys do not reliably reach
# the game, so keypad 1, 2 and 3 toggle the perspective, open the inventory and open the gear screen);
# "gear <slot>=<item> ..." puts gear on the player before the world opens (see tools/tour_gear.py); '#' starts a comment.
cd "$(dirname "$0")/.."
TOUR="$1"
OUT="${2:-build/tour}"
LOG=build/client.log
SAVE=run/saves/tour
[ -f "$TOUR" ] || { echo "usage: tools/client_tour.sh <tour file> [output directory]"; exit 1; }
mkdir -p "$OUT" build
front() { osascript -e 'tell application "System Events" to get name of first application process whose frontmost is true' 2>/dev/null; }
[ build/game_window -nt tools/game_window.swift ] || swiftc -O tools/game_window.swift -o build/game_window
crashed() { grep -qE "Crash report saved|crashed|BUILD FAILED" "$LOG" 2>/dev/null; }
# The client crashes at startup without the generated fluid resource pack.
[ -d src/generated/resources/resourcepacks ] || tools/gradle.sh runData >/dev/null 2>&1

# A fresh world: let a dedicated server create one, then move it into the client's saves.
if [ ! -d run/world ]; then tools/server_run.sh "seed" >/dev/null 2>&1; fi
rm -rf "$SAVE" run/crash-reports
mkdir -p run/saves
cp -R run/world "$SAVE"
rm -f "$SAVE/session.lock"
[ -n "$TOUR_UNCONFIRMED" ] || python3 tools/confirm_experimental.py "$SAVE"
gear=$(grep -E '^gear ' "$TOUR" | cut -d' ' -f2- | tr '\n' ' ')
# shellcheck disable=SC2086
[ -z "$gear" ] || python3 tools/tour_gear.py "$SAVE" $gear

# Skip the first-run screens and keep ticking when the window loses focus.
cat >run/options.txt <<OPTIONS
version:3955
onboardAccessibility:false
tutorialStep:none
skipMultiplayerWarning:true
pauseOnLostFocus:false
fullscreen:false
narrator:0
soundCategory_master:0.0
renderDistance:10
key_key.togglePerspective:key.keyboard.keypad.1
key_key.inventory:key.keyboard.keypad.2
key_key.bisquitspace.player_gear:key.keyboard.keypad.3
OPTIONS

last=$(grep -vE '^\s*(#|$)|^gear ' "$TOUR" | awk '{print $1}' | sort -n | tail -1)
PACK="$SAVE/datapacks/tour"
mkdir -p "$PACK/data/tour/function" "$PACK/data/minecraft/tags/function"
echo '{"pack":{"pack_format":48,"description":"Scripted tour"}}' >"$PACK/pack.mcmeta"
echo '{"values":["tour:tick"]}' >"$PACK/data/minecraft/tags/function/tick.json"
{
    echo "scoreboard objectives add tour dummy"
    echo "execute if entity @a run scoreboard players add #t tour 1"
    echo "execute if score #t tour matches 20 run say tour clock"
    grep -vE '^\s*(#|$)|^gear ' "$TOUR" | grep -vE '^[0-9]+ (shot|input) ' | while read -r second command; do
        echo "execute if score #t tour matches $((second * 20)) run $command"
    done
    { grep -E '^[0-9]+ (shot|input) ' "$TOUR" | awk '{print $1}'; echo "$last"; } | sort -nu | while read -r second; do
        echo "execute if score #t tour matches $((second * 20)) run say tour at $second"
    done
} >"$PACK/data/tour/function/tick.mcfunction"

tools/gradle.sh runClient -PquickPlay=tour >"$LOG" 2>&1 &
waited=0
until grep -qE "joined the game|BUILD FAILED|Crash report saved|crashed" "$LOG" 2>/dev/null; do
    sleep 2; waited=$((waited + 2))
    [ "$waited" -ge 600 ] && { echo "client did not reach the world in 10 minutes"; break; }
done
# Seconds in the tour count game ticks, which run unevenly while the world loads: the tour function says
# "tour at <second>" in chat at every second that has a shot or input, and the client log shows when that arrived.
reached() {
    waited=0
    until crashed || grep -qE "tour at $1\$" "$LOG" 2>/dev/null; do
        sleep 0.2; waited=$((waited + 1))
        [ "$waited" -ge 600 ] && { echo "second $1 never came"; break; }
    done
    sleep 0.5
}
grep -vE '^\s*(#|$)' "$TOUR" | grep -E '^[0-9]+ (shot|input) ' | sort -n | while read -r second action name; do
    reached "$second"
    # After a crash the game no longer covers the screen: take no more screenshots.
    if crashed; then break
    elif [ "$action" = input ]; then
        # Keys and clicks go to whatever app is in front.
        # shellcheck disable=SC2086
        if [ "$(front)" = java ]; then cliclick -w 50 $name || echo "input $name failed"
        else echo "input $name skipped: $(front) is in front, not the game"; fi
    else
        window=$(build/game_window)
        if [ -n "$window" ]; then screencapture -x -o -l"$window" "$OUT/$name.png" 2>/dev/null || echo "screenshot $name failed"
        else echo "screenshot $name skipped: no game window"; fi
    fi
done
reached "$last"
sleep 2
pkill -f "$(pwd)/build/moddev/clientRun" 2>/dev/null
pkill -f "$(pwd)/.*runClient" 2>/dev/null
wait 2>/dev/null

echo "== crash reports"
ls run/crash-reports 2>/dev/null | head -5
for report in run/crash-reports/*.txt; do [ -f "$report" ] && sed -n '1,40p' "$report" | cut -c1-220; done 2>/dev/null | head -60
echo "== client errors"
grep -E "\[.*/(ERROR|FATAL)\]" "$LOG" | cut -c1-260 | sort | uniq -c | sort -rn | head -${TOUR_LOG_LINES:-25}
echo "== command failures"
grep -iE "Unknown or incomplete command|Incorrect argument|Failed to execute" "$LOG" | cut -c1-200 | head -10
echo "== screenshots"
ls "$OUT" 2>/dev/null | tr '\n' ' '
