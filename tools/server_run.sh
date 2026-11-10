#!/bin/sh
# Boots a real dedicated server in a fresh world, runs the given console commands once it is up, stops it,
# and prints errors plus the server's replies. Unlike the game test server, this loads datapack dimensions.
# usage: tools/server_run.sh "execute in bisquitspace:mars run forceload add 0 0 63 63" "forceload query" ...
cd "$(dirname "$0")/.."
LOG=build/server.log
FIFO=build/server.in
mkdir -p build run
rm -rf run/world "$FIFO"
echo "eula=true" >run/eula.txt
mkfifo "$FIFO"
tools/gradle.sh runServer <"$FIFO" >"$LOG" 2>&1 &
exec 3>"$FIFO"
waited=0
until grep -qE 'Done \([0-9.]+s\)!|BUILD FAILED|Failed to start the minecraft server|Crash report saved' "$LOG" 2>/dev/null; do
    sleep 3; waited=$((waited + 3))
    [ "$waited" -ge 600 ] && { echo "server did not start in 10 minutes"; break; }
done
for command in "$@"; do
    echo "$command" >&3
    sleep "${SERVER_COMMAND_DELAY:-20}"
done
echo "stop" >&3
exec 3>&-
wait
rm -f "$FIFO"
echo "== errors"
grep -E "\[.*/(ERROR|FATAL)\]|Exception|Crash report saved|BUILD FAILED" "$LOG" | grep -v "server.properties" | cut -c1-300 | head -${SERVER_LOG_LINES:-40}
echo "== after startup"
sed -n '/Done ([0-9.]*s)!/,$p' "$LOG" | grep -vE "^\s+at |Saving|ThreadedAnvilChunkStorage" | cut -c1-300 | head -${SERVER_LOG_LINES:-40}
