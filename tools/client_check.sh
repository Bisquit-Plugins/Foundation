#!/bin/sh
# Boots the real client to the title screen, then quits it and reports resource problems the static
# validator cannot see (unresolvable models, missing textures, blockstate errors). Opens a game window.
cd "$(dirname "$0")/.."
LOG=build/client.log
mkdir -p build
tools/gradle.sh runClient >"$LOG" 2>&1 &
waited=0
until grep -qE "Sound engine started|Created: [0-9]+x[0-9]+x[0-9]+ minecraft:textures/atlas/blocks.png-atlas|BUILD FAILED|Crash report saved" "$LOG" 2>/dev/null; do
    sleep 5; waited=$((waited + 5))
    [ "$waited" -ge 420 ] && { echo "client did not finish loading in 7 minutes"; break; }
done
sleep 15
pkill -f "$(pwd)/build/moddev/clientRun" 2>/dev/null
pkill -f "$(pwd)/.*runClient" 2>/dev/null
wait 2>/dev/null
PATTERN="Unable to load model|Missing textures in model|Using missing texture|Exception loading blockstate|Unable to resolve texture|Failed to load model|Couldn't parse|Missing model|Crash report saved|BUILD FAILED|Unable to bake model|Unknown blockstate property|missing sound|File .* does not exist, cannot add it to event"
count=$(grep -cE "$PATTERN" "$LOG")
echo "$count resource problems"
grep -E "$PATTERN" -A1 "$LOG" | cut -c1-260 | head -${1:-60}
