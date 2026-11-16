#!/bin/zsh
# Builds the mod jar with the Gradle build cache and swaps it into the "Foundation Tests" Modrinth profile.
# With --relaunch, a running game of that profile is stopped before the swap and started again after it.
set -euo pipefail

REPO="$(cd "$(dirname "$0")/../../../.." && pwd)"
PROFILE="$HOME/Library/Application Support/ModrinthApp/profiles/NeoForge 1.21.1"
MODS="$PROFILE/mods"
SCRIPTS="$(cd "$(dirname "$0")" && pwd)"
relaunch=0
[[ "${1:-}" == "--relaunch" ]] && relaunch=1

export JAVA_HOME_21="${JAVA_HOME_21:-$HOME/Library/Java/JavaVirtualMachines/jbr-21.0.10/Contents/Home}"
[[ -x "$JAVA_HOME_21/bin/java" ]] || { echo "JDK 21 not found at $JAVA_HOME_21" >&2; exit 1; }
[[ -d "$MODS" ]] || { echo "Profile mods folder not found: $MODS" >&2; exit 1; }

cd "$REPO"
version="$(sed -n 's/^mod_version=//p' gradle.properties)"
libs="$(cd build && pwd -P)/libs"
jar="$libs/foundation-$version.jar"

# --build-cache reuses task outputs from ~/.gradle/caches/build-cache-1, across checkouts and clean builds
tools/gradle.sh jar --build-cache --console=plain
[[ -f "$jar" ]] || { echo "Built jar not found: $jar" >&2; exit 1; }

game_pid="$(pgrep -f "$PROFILE" | head -1 || true)"
argv_file=""
cleanup() { if [[ -n "$argv_file" ]]; then rm -f "$argv_file"; fi }
trap cleanup EXIT

if [[ -n "$game_pid" ]]; then
    if (( relaunch )); then
        argv_file="$(mktemp -t foundation-argv)"
        chmod 600 "$argv_file"
        python3 -I "$SCRIPTS/procargs.py" "$game_pid" >"$argv_file"
        echo "Stopping the game (pid $game_pid)"
        kill -TERM "$game_pid"
        for _ in {1..60}; do kill -0 "$game_pid" 2>/dev/null || break; sleep 1; done
        kill -0 "$game_pid" 2>/dev/null && { echo "Game did not exit within 60 s, jar not swapped" >&2; exit 1; }
    else
        echo "Warning: the game is running (pid $game_pid); restart it to load the new jar" >&2
    fi
fi

find "$MODS" -maxdepth 1 -name 'foundation-*.jar' ! -name "foundation-$version.jar" -print -delete
cp "$jar" "$MODS/foundation-$version.jar.tmp"
mv -f "$MODS/foundation-$version.jar.tmp" "$MODS/foundation-$version.jar"
rm -f "$jar"
echo "Swapped $MODS/foundation-$version.jar ($(du -h "$MODS/foundation-$version.jar" | cut -f1))"

if [[ -n "$argv_file" ]]; then
    # Modrinth's theseus wrapper only works when launched by the app itself, so drop it and start Minecraft directly
    python3 -I - "$argv_file" "$PROFILE" <<'EOF'
import os, subprocess, sys
args = open(sys.argv[1], "rb").read().split(b"\0")[:-1]
args = [a.decode() for a in args]
os.remove(sys.argv[1])
kept = [a for a in args
        if not a.startswith("-javaagent:")
        and not a.startswith("-Dmodrinth.internal.")
        and a != "com.modrinth.theseus.MinecraftLaunch"]
log = open(os.path.join(sys.argv[2], "logs", "relaunch.log"), "wb")
p = subprocess.Popen(kept, cwd=sys.argv[2], stdout=log, stderr=subprocess.STDOUT, start_new_session=True)
print(f"Relaunched the game (pid {p.pid})")
EOF
fi
