#!/bin/sh
# Boots a real dedicated server in a fresh world, runs the given console commands over RCON once it is up,
# stops it, and prints the replies and any errors. Unlike the game test server, this loads datapack dimensions.
# usage: tools/server_run.sh "execute in bisquitspace:mars run forceload add 0 0 63 63" "forceload query" ...
cd "$(dirname "$0")/.."
LOG=build/server.log
PORT=25599
mkdir -p build run
if [ "${SERVER_KEEP_WORLD:-0}" != 1 ]; then rm -rf run/world; fi
echo "eula=true" >run/eula.txt
cat >run/server.properties <<PROPS
enable-rcon=true
rcon.port=$PORT
rcon.password=check
server-port=25598
online-mode=false
level-seed=${SERVER_SEED:-20261111}
spawn-protection=0
PROPS
tools/gradle.sh runServer >"$LOG" 2>&1 &
waited=0
until grep -qE 'RCON running on|BUILD FAILED|Failed to start the minecraft server|Crash report saved' "$LOG" 2>/dev/null; do
    sleep 3; waited=$((waited + 3))
    [ "$waited" -ge 600 ] && { echo "server did not start in 10 minutes"; break; }
done
python3 tools/rcon.py "$PORT" check "$@" "stop" 2>&1 | cut -c1-400
wait
echo "== errors"
grep -E "\[.*/(ERROR|FATAL)\]|Exception|Crash report saved|BUILD FAILED" "$LOG" | grep -v "server.properties" | cut -c1-300 | head -${SERVER_LOG_LINES:-40}
