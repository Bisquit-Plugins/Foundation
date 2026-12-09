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
PATTERN="Missing textures in model|Missing texture references in model|Using missing texture|Exception loading blockstate|Failed to load (model|blockstate definition)|Failed to open item model|Couldn't parse|Missing (block |item )?model|Rejecting block model|Unable to bake (item )?model|Unknown blockstate property|Missing subtitle|Invalid sounds.json|File .* does not exist, cannot add it to event|Crash report saved|BUILD FAILED"
count=$(grep -cE "$PATTERN" "$LOG")
echo "$count resource problems"
grep -E "$PATTERN" -A1 "$LOG" | cut -c1-260 | head -${1:-60}
