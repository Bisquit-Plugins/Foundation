#!/bin/sh
# Full verification: compile, generate data, scan common code for client classes, validate assets, then boot a headless server and run the game tests.
# usage: [GAME_TESTS=Class,Class] tools/check.sh [module ...]
#   modules limit the asset validation, GAME_TESTS the game test classes run (all when unset)
set -e
cd "$(dirname "$0")/.."

LOG=build/check.log
mkdir -p build

echo "== runData"
# Regenerate from scratch: a stale generated file that a module has since replaced by hand breaks the build.
rm -rf src/generated
tools/gradle.sh runData >"$LOG" 2>&1 || { grep -E "^e: |ERROR|Exception|Caused by|What went wrong" -A3 "$LOG" | head -60; exit 1; }
# NeoForge 26.4.0.16-beta validates default attributes when it freezes the registries, before it fires
# EntityAttributeCreationEvent, so every modded mob is reported as having none.
if grep -E "\[.*/ERROR\]" "$LOG" | grep -v "has no attributes" | head -20 | grep .; then echo "runData logged errors"; exit 1; fi

echo "== final scan"
# The development Minecraft jar has no final modifiers, so check overrides against the production jars.
MC=$(sed -n 's/^minecraft_version=//p' gradle.properties)
NEO=$(sed -n 's/^neo_version=//p' gradle.properties)
find "$HOME/.gradle/caches/neoformruntime/artifacts/minecraft_${MC}_client.jar" \
    "$HOME/.gradle/caches/modules-2/files-2.1/net.neoforged/neoforge/$NEO" -name "*.jar" ! -name "*sources*" ! -name "*userdev*" -print0 |
    xargs -0 java tools/FinalScan.java build/classes/kotlin/main:build/classes/java/main

echo "== dist scan"
python3 tools/dist_scan.py >build/dist_scan.log || { grep -v "^ok " build/dist_scan.log; exit 1; }
tail -1 build/dist_scan.log

echo "== validate assets"
python3 tools/validate_assets.py "$@"

echo "== game tests"
# A fresh world each run: chunks saved by earlier runs can hold blocks that have since been renamed or removed.
rm -rf run/world
tools/gradle.sh runGameTestServer ${GAME_TESTS:+-PgameTests="$GAME_TESTS"} >"$LOG" 2>&1 || true
grep -E "tests? (passed|failed)|required tests|optional tests" "$LOG" | sed 's/^.*GameTestServer]: //' || true
if grep -q "All [0-9]* required tests passed" "$LOG"; then
    if grep -E "\[.*/ERROR\]" "$LOG" | grep -v "server.properties" | grep -v "has no attributes" | head -20 | grep .; then echo "server logged errors"; exit 1; fi
    echo "OK"
else
    grep -E "ERROR|Exception|Caused by|failed" -A2 "$LOG" | head -60
    exit 1
fi
