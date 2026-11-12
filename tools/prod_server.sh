#!/bin/sh
# A production dedicated server: the official NeoForge 21.1.265 installer in build/prodserver, the mod jar and
# KotlinForForge in mods/, no JEI and no development classpath. Builds the jar (data generation included), boots a
# fresh world, runs the given console commands over RCON, stops the server and prints errors from its log.
#
# usage: tools/prod_server.sh [command ...]     boot, run the commands, stop ("sleep <seconds>" waits)
#        tools/prod_server.sh --start           boot and return once RCON is up (the server keeps running)
#        tools/prod_server.sh --stop            stop a server started with --start, print errors
# PROD_NO_BUILD=1 reuses the jar in build/libs; PROD_KEEP_WORLD=1 keeps the world from the last run; PROD_JVM_ARGS
# adds JVM options (tools/client_tour.sh --server passes -Dbisquitspace.tourCommands=true for its /tour command);
# PROD_OPS="<name> ..." makes those offline players operators.
# Game port 25596, RCON port 25595 (password "check"), online-mode off.
cd "$(dirname "$0")/.."
ROOT=$(pwd)
DIR=build/prodserver
LOG=$DIR/logs/latest.log
OUT=build/prodserver.log
NEO=21.1.265
KFF_URL=https://cdn.modrinth.com/data/ordsPcFz/versions/uhJhCT7X/kotlinforforge-5.12.0-all.jar
KFF_SHA512=b8c3942f4d33179e
JAVA="${JAVA_HOME_21:-/Users/yolki/Library/Java/JavaVirtualMachines/temurin-21.0.11/Contents/Home}/bin/java"
GAME_PORT=25596
RCON_PORT=25595

running() { [ -f "$DIR/server.pid" ] && kill -0 "$(cat "$DIR/server.pid")" 2>/dev/null; }

errors() {
    echo "== server errors"
    grep -E "\[.*/(ERROR|FATAL)\]|Exception|Error:|Crash report saved" "$LOG" 2>/dev/null | cut -c1-300 | head -"${SERVER_LOG_LINES:-40}"
    ls "$DIR/crash-reports" 2>/dev/null | head -3
}

stop() {
    running || { echo "no production server running"; return; }
    python3 tools/rcon.py "$RCON_PORT" check "stop" >/dev/null 2>&1
    pid=$(cat "$DIR/server.pid")
    for _ in $(seq 1 60); do kill -0 "$pid" 2>/dev/null || break; sleep 2; done
    kill -0 "$pid" 2>/dev/null && { kill -9 "$pid"; echo "killed a server that did not stop"; }
    rm -f "$DIR/server.pid"
    errors
}

[ "$1" = "--stop" ] && { stop; exit; }
running && { echo "a production server is already running (pid $(cat "$DIR/server.pid")); tools/prod_server.sh --stop"; exit 1; }

mkdir -p "$DIR/cache" "$DIR/mods"
if [ ! -f "$DIR/libraries/net/neoforged/neoforge/$NEO/unix_args.txt" ]; then
    echo "== installing NeoForge $NEO"
    [ -f "$DIR/cache/installer.jar" ] || curl -sfL -o "$DIR/cache/installer.jar" \
        "https://maven.neoforged.net/releases/net/neoforged/neoforge/$NEO/neoforge-$NEO-installer.jar" || { echo "installer download failed"; exit 1; }
    (cd "$DIR" && "$JAVA" -jar cache/installer.jar --install-server . >cache/install.log 2>&1) || { tail -20 "$DIR/cache/install.log"; exit 1; }
fi
KFF="$DIR/cache/kotlinforforge-5.12.0-all.jar"
if [ ! -f "$KFF" ]; then
    curl -sfL -o "$KFF.part" "$KFF_URL" || { echo "KotlinForForge download failed"; exit 1; }
    shasum -a 512 "$KFF.part" | grep -q "^$KFF_SHA512" || { echo "KotlinForForge checksum mismatch"; rm -f "$KFF.part"; exit 1; }
    mv "$KFF.part" "$KFF"
fi

if [ -z "$PROD_NO_BUILD" ]; then
    echo "== building the mod jar"
    rm -rf src/generated build/libs
    tools/gradle.sh runData jar >"$OUT" 2>&1 || { grep -E "^e: |ERROR|What went wrong" -A3 "$OUT" | head -40; exit 1; }
fi
JAR=$(ls build/libs/bisquitspace-*.jar 2>/dev/null | grep -v -- "-sources" | head -1)
[ -n "$JAR" ] || { echo "no mod jar in build/libs"; exit 1; }
rm -f "$DIR"/mods/*.jar
cp "$JAR" "$KFF" "$DIR/mods/"

echo "eula=true" >"$DIR/eula.txt"
cat >"$DIR/server.properties" <<PROPS
enable-rcon=true
rcon.port=$RCON_PORT
rcon.password=check
server-port=$GAME_PORT
online-mode=false
level-seed=${SERVER_SEED:-20261111}
spawn-protection=0
max-tick-time=-1
PROPS
# Operators by offline-mode UUID: "op <name>" would look the name up as a Mojang account.
python3 - "$DIR/ops.json" $PROD_OPS <<'PY'
import hashlib, json, sys, uuid
def offline(name):
    digest = bytearray(hashlib.md5(f"OfflinePlayer:{name}".encode()).digest())
    digest[6] = digest[6] & 0x0F | 0x30
    digest[8] = digest[8] & 0x3F | 0x80
    return str(uuid.UUID(bytes=bytes(digest)))
ops = [{"uuid": offline(name), "name": name, "level": 4, "bypassesPlayerLimit": False} for name in sys.argv[2:]]
open(sys.argv[1], "w").write(json.dumps(ops, indent=2))
PY
[ -n "$PROD_KEEP_WORLD" ] || rm -rf "$DIR/world"
rm -rf "$DIR/crash-reports" "$DIR/logs"

echo "== booting"
(cd "$DIR" && exec "$JAVA" $PROD_JVM_ARGS @user_jvm_args.txt "@libraries/net/neoforged/neoforge/$NEO/unix_args.txt" nogui </dev/null >console.log 2>&1) &
echo $! >"$DIR/server.pid"
waited=0
until grep -qE 'RCON running on' "$LOG" 2>/dev/null; do
    sleep 2; waited=$((waited + 2))
    if ! running || [ "$waited" -ge 600 ]; then
        echo "server did not start"; tail -30 "$DIR/console.log"; rm -f "$DIR/server.pid"; errors; exit 1
    fi
done
echo "up after ${waited}s"
[ "$1" = "--start" ] && exit 0

python3 tools/rcon.py "$RCON_PORT" check "$@" 2>&1 | cut -c1-"${RCON_WIDTH:-400}"
stop
