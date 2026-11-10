#!/bin/sh
# Runs ./gradlew with JDK 21, without a lingering daemon, and at most 3 Gradle builds at once across all
# checkouts of this project (several agents share one machine). Use this instead of ./gradlew.
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME_21:-/Users/yolki/Library/Java/JavaVirtualMachines/temurin-21.0.11/Contents/Home}"
LOCKS=/tmp/bisquitspace-gradle-slots
mkdir -p "$LOCKS"
slot=""
while [ -z "$slot" ]; do
    for n in 1 2 3; do
        dir="$LOCKS/$n"
        if [ -d "$dir" ] && ! kill -0 "$(cat "$dir/pid" 2>/dev/null)" 2>/dev/null; then rm -rf "$dir"; fi
        if mkdir "$dir" 2>/dev/null; then echo $$ >"$dir/pid"; slot="$dir"; break; fi
    done
    [ -z "$slot" ] && sleep 3
done
trap 'rm -rf "$slot"' EXIT INT TERM
./gradlew --no-daemon "$@"
