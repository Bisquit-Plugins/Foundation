#!/bin/sh
# Opens the real client in a throwaway singleplayer world and plays a tour script inside the game: the commands are
# listed in src/main/kotlin/host/bisquit/foundation/devtour/client/TourDriver.kt. Screenshots are taken in-game, so the
# window may stay behind others. End the script with `quit`; after TOUR_TIMEOUT seconds (default 900) the client is
# killed. Reports client crashes and errors at the end.
#
# usage: [TOUR_UNCONFIRMED=1] tools/client_tour.sh [--server] <tour file> [output directory]
# TOUR_UNCONFIRMED leaves the save without the pre-confirmed experimental settings flag.
# --server plays the tour on the production dedicated server of tools/prod_server.sh instead (a fresh world, the
# player Tour an operator; PROD_NO_BUILD and PROD_KEEP_WORLD pass through), and reports its errors too.
cd "$(dirname "$0")/.."
SERVER=""
[ "$1" = "--server" ] && { SERVER=localhost:25596; shift; }
TOUR="$1"
OUT="${2:-build/tour}"
LOG=build/client.log
SAVE=run/saves/tour
[ -f "$TOUR" ] || { echo "usage: tools/client_tour.sh <tour file> [output directory]"; exit 1; }
mkdir -p "$OUT" build
# The client crashes at startup without the generated fluid resource pack.
[ -d src/generated/resources/resourcepacks ] || tools/gradle.sh runData >/dev/null 2>&1

rm -rf run/crash-reports
if [ -n "$SERVER" ]; then
    PROD_OPS=Tour PROD_JVM_ARGS=-Dfoundation.tourCommands=true tools/prod_server.sh --start || exit 1
    PLAY="-PquickPlayMultiplayer=$SERVER"
else
    # A fresh world: let a dedicated server create one, then move it into the client's saves.
    if [ ! -d run/world ]; then tools/server_run.sh "seed" >/dev/null 2>&1; fi
    rm -rf "$SAVE"
    mkdir -p run/saves
    cp -R run/world "$SAVE"
    rm -f "$SAVE/session.lock"
    [ -n "$TOUR_UNCONFIRMED" ] || python3 tools/confirm_experimental.py "$SAVE"
    PLAY="-PquickPlay=tour"
fi

# Skip the first-run screens and keep ticking when the window loses focus.
[ -f run/config/neoforge-client.toml ] && sed -i '' 's/showLoadWarnings = true/showLoadWarnings = false/' run/config/neoforge-client.toml
cat >run/options.txt <<OPTIONS
version:5023
onboardAccessibility:false
tutorialStep:none
skipMultiplayerWarning:true
pauseOnLostFocus:false
fullscreen:false
narrator:0
soundCategory_master:0.0
renderDistance:10
guiScale:${TOUR_GUI_SCALE:-4}
OPTIONS

tools/gradle.sh runClient "$PLAY" -Ptour="$(pwd)/$TOUR" -PtourOut="$(cd "$OUT" && pwd)" >"$LOG" 2>&1 &
client=$!
waited=0
while kill -0 "$client" 2>/dev/null; do
    sleep 2; waited=$((waited + 2))
    if [ "$waited" -ge "${TOUR_TIMEOUT:-900}" ]; then
        echo "tour did not finish in ${TOUR_TIMEOUT:-900} seconds, last step: $(grep 'tour: ' "$LOG" | tail -1 | cut -c1-160)"
        pkill -f "$(pwd)/build/moddev/clientRun" 2>/dev/null
        pkill -f "$(pwd)/.*runClient" 2>/dev/null
        break
    fi
done
wait 2>/dev/null
# The game runs under the Gradle daemon, so it can outlive the wrapper when it hangs on the way out.
for _ in 1 2 3 4 5 6 7 8 9 10; do pgrep -f "$(pwd)/build/moddev/clientRun" >/dev/null || break; sleep 2; done
pkill -9 -f "$(pwd)/build/moddev/clientRun" 2>/dev/null && echo "killed a client that did not quit"

echo "== crash reports"
ls run/crash-reports 2>/dev/null | head -5
for report in run/crash-reports/*.txt; do [ -f "$report" ] && sed -n '1,40p' "$report" | cut -c1-220; done 2>/dev/null | head -60
echo "== client errors"
grep -E "\[.*/(ERROR|FATAL)\]" "$LOG" | cut -c1-260 | sort | uniq -c | sort -rn | head -${TOUR_LOG_LINES:-25}
echo "== command failures"
grep -iE "Unknown or incomplete command|Incorrect argument|Failed to execute|tour: .* failed|tour: command failed|tour: chat: .*(Could not|Unknown|Incorrect|not loaded|No (entity|player)|Invalid|Expected)|Lost connection|Disconnected|kicked" "$LOG" | cut -c1-200 | head -10
[ -n "$SERVER" ] && tools/prod_server.sh --stop
echo "== screenshots"
ls "$OUT" 2>/dev/null | tr '\n' ' '
echo
