#!/bin/sh
# Plays a tour in a production client, installed the way a player installs the mod: the Prism Launcher instance
# "Foundation Test" (Minecraft 26.4, NeoForge 26.4.0.16-beta) with the mod jar from build/libs, KotlinForForge and JEI
# in mods/. (Re)creates the instance, launches it offline as the player Tour, waits for the game to quit (the tour
# ends with `quit`; after PRISM_TIMEOUT seconds, default 900, it is killed) and prints crashes and errors from the
# instance's log. Touches nothing in Prism outside the instance directory, and refuses to run while Prism is open,
# since a second launcher would hand the launch to the running one.
#
# usage: tools/prism_client.sh [--server] [--no-jei] [--no-tour] [<tour file> [output directory]]
# --server joins the production dedicated server of tools/prod_server.sh (started and stopped here, the player Tour
# an operator) instead of a fresh singleplayer world made by that server. --no-jei leaves JEI out. --no-tour starts
# the game without the tour property (a player's setup): the game stays open until PRISM_TIMEOUT and is then closed.
# PRISM_NO_BUILD=1 reuses the jar in build/libs; PROD_NO_BUILD, PROD_KEEP_WORLD pass through to tools/prod_server.sh;
# PRISM_SERVER_JVM_ARGS replaces the server's -Dfoundation.tourCommands=true (set it empty to start the server without /tour).
cd "$(dirname "$0")/.."
ROOT=$(pwd)
PRISM="/Applications/Prism Launcher.app/Contents/MacOS/prismlauncher"
NAME="Foundation Test"
INST="$HOME/Library/Application Support/PrismLauncher/instances/$NAME"
GAME="$INST/minecraft"
JAVA="${JAVA_HOME_25:-/Library/Java/JavaVirtualMachines/zulu-25.jdk/Contents/Home}/bin/java"
NEO=26.4.0.16-beta
KFF=build/prodserver/cache/kotlinforforge-6.6.0-all.jar
JEI_VERSION=32.2.0.2
JEI=$(ls "$HOME"/.gradle/caches/modules-2/files-2.1/mezz.jei/jei-26.4-neoforge/$JEI_VERSION/*/jei-26.4-neoforge-$JEI_VERSION.jar 2>/dev/null | head -1)
TEMPLATE=build/prism/world

SERVER="" JEI_ON=1 TOUR_ON=1
while :; do
    case "$1" in
        --server) SERVER=localhost:25596; shift ;;
        --no-jei) JEI_ON=""; shift ;;
        --no-tour) TOUR_ON=""; shift ;;
        *) break ;;
    esac
done
TOUR="$1"
OUT="${2:-build/prism-tour}"
[ -z "$TOUR_ON" ] || [ -f "$TOUR" ] || { echo "usage: tools/prism_client.sh [--server] [--no-jei] [--no-tour] [<tour file> [output directory]]"; exit 1; }
pgrep -f "Prism Launcher.app/Contents/MacOS/prismlauncher" >/dev/null && { echo "Prism Launcher is running; close it first"; exit 1; }

if [ -z "$PRISM_NO_BUILD" ]; then
    tools/gradle.sh jar >build/prism-build.log 2>&1 || { grep -E "^e: |ERROR|What went wrong" -A3 build/prism-build.log | head -40; exit 1; }
fi
JAR=$(ls build/libs/foundation-*.jar 2>/dev/null | grep -v -- "-sources" | head -1)
[ -n "$JAR" ] || { echo "no mod jar in build/libs"; exit 1; }
[ -f "$KFF" ] || PROD_NO_BUILD=1 tools/prod_server.sh >/dev/null 2>&1
[ -f "$KFF" ] || { echo "no KotlinForForge in $KFF"; exit 1; }
[ -z "$JEI_ON" ] || [ -f "$JEI" ] || { echo "no JEI $JEI_VERSION in the Gradle cache (a development run downloads it)"; exit 1; }

# A fresh world for singleplayer: one made by the production server, kept as a template.
if [ -z "$SERVER" ] && [ ! -d "$TEMPLATE" ]; then
    PROD_NO_BUILD=1 tools/prod_server.sh >/dev/null 2>&1
    mkdir -p build/prism && cp -R build/prodserver/world "$TEMPLATE" && rm -f "$TEMPLATE/session.lock"
    python3 tools/confirm_experimental.py "$TEMPLATE"
fi

# The instance. Libraries and game files are Prism's shared ones, so recreating it costs nothing.
rm -rf "$INST"
mkdir -p "$GAME/mods" "$GAME/saves"
mkdir -p "$OUT"
OUT=$(cd "$OUT" && pwd)
ARGS=""
[ -n "$TOUR_ON" ] && ARGS="-Dfoundation.tour=$ROOT/$TOUR -Dfoundation.tour.out=$OUT"
cat >"$INST/instance.cfg" <<CFG
[General]
ConfigVersion=1.3
InstanceType=OneSix
name=$NAME
iconKey=default
AutomaticJava=false
OverrideJavaLocation=true
JavaPath=$JAVA
OverrideJavaArgs=true
JvmArgs="$ARGS"
OverrideMemory=true
MinMemAlloc=512
MaxMemAlloc=4096
OverrideWindow=true
LaunchMaximized=false
MinecraftWinWidth=1600
MinecraftWinHeight=1000
OverrideConsole=true
ShowConsole=false
AutoCloseConsole=true
ShowConsoleOnError=false
OverrideMiscellaneous=true
CloseAfterLaunch=false
QuitAfterGameStop=true
CFG
# Prism's own format, with the LWJGL dependency and the cached fields it writes itself: without them it does not
# resolve the components and starts a bare game that dies at once.
cat >"$INST/mmc-pack.json" <<'PACK'
{
    "components": [
        {"uid": "org.lwjgl3", "version": "3.4.3", "cachedName": "LWJGL 3", "cachedVersion": "3.4.3", "cachedVolatile": true, "dependencyOnly": true},
        {"uid": "net.minecraft", "version": "26.4", "cachedName": "Minecraft", "cachedVersion": "26.4", "important": true,
            "cachedRequires": [{"suggests": "3.4.3", "uid": "org.lwjgl3"}]},
        {"uid": "net.neoforged", "version": "26.4.0.16-beta", "cachedName": "NeoForge", "cachedVersion": "26.4.0.16-beta",
            "cachedRequires": [{"equals": "26.4", "uid": "net.minecraft"}]}
    ],
    "formatVersion": 1
}
PACK
cp "$JAR" "$KFF" "$GAME/mods/"
[ -n "$JEI_ON" ] && cp "$JEI" "$GAME/mods/"
cat >"$GAME/options.txt" <<OPTIONS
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

if [ -n "$SERVER" ]; then
    PROD_OPS=Tour PROD_JVM_ARGS="${PRISM_SERVER_JVM_ARGS--Dfoundation.tourCommands=true}" tools/prod_server.sh --start || exit 1
    PLAY="--server $SERVER"
else
    cp -R "$TEMPLATE" "$GAME/saves/tour"
    PLAY="--world tour"
fi

# Offline mode keeps the default account's UUID, so the game resolves its profile to that account's name and the
# integrated server never sees its owner leave: singleplayer would hang on quit. Singleplayer therefore uses the
# default account; the dedicated server (online-mode off) gets the throwaway name Tour, which it has as an operator.
# Offline launches also skip library downloads, so the first launch with this NeoForge is never offline.
AS=""
[ -n "$SERVER" ] && AS="--offline Tour"
[ -d "$HOME/Library/Application Support/PrismLauncher/libraries/net/neoforged/neoforge/$NEO" ] || {
    echo "NeoForge $NEO not installed in Prism yet: this launch uses the default account so Prism downloads it"; AS=""; }
"$PRISM" --launch "$NAME" $AS $PLAY >build/prism-launcher.log 2>&1 &
prism=$!
game() { pgrep -f "instances/$NAME/natives" ; }
waited=0
while kill -0 "$prism" 2>/dev/null || game >/dev/null; do
    sleep 2; waited=$((waited + 2))
    if [ "$waited" -ge "${PRISM_TIMEOUT:-900}" ]; then
        [ -n "$TOUR_ON" ] && echo "tour did not finish in ${PRISM_TIMEOUT:-900} seconds, last step: $(grep 'tour: ' "$GAME/logs/latest.log" | tail -1 | cut -c1-160)"
        game | xargs kill 2>/dev/null; sleep 5; game | xargs kill -9 2>/dev/null
        sleep 3; kill "$prism" 2>/dev/null; sleep 2; kill -9 "$prism" 2>/dev/null
        break
    fi
done
wait 2>/dev/null

LOG="$GAME/logs/latest.log"
echo "== crash reports"
for report in "$GAME"/crash-reports/*.txt; do [ -f "$report" ] && { echo "$report"; sed -n '1,40p' "$report" | cut -c1-220; }; done 2>/dev/null | head -60
echo "== client errors and warnings from the mod"
grep -E "\[.*/(ERROR|FATAL)\]" "$LOG" | cut -c1-260 | sed -E 's/^\[[^]]*\] //' | sort | uniq -c | sort -rn | head -"${TOUR_LOG_LINES:-25}"
grep -E "/WARN\]" "$LOG" | grep -iE "bisquit|foundation" | cut -c1-260 | sed -E 's/^\[[^]]*\] //' | sort | uniq -c | sort -rn | head -"${TOUR_LOG_LINES:-25}"
echo "== command failures"
grep -iE "Unknown or incomplete command|Incorrect argument|Failed to execute|tour: .* failed|tour: command failed|tour: chat: .*(Could not|Unknown|Incorrect|not loaded|No (entity|player)|Invalid|Expected)|Lost connection|Disconnected|kicked" "$LOG" | cut -c1-200 | head -10
[ -n "$SERVER" ] && tools/prod_server.sh --stop
echo "== screenshots in $OUT"
ls "$OUT" 2>/dev/null | tr '\n' ' '
echo
