#!/bin/sh
# Contact sheets of tour screenshots, labeled with their names: tools/sheet.sh <output prefix> <columns>x<rows> <tile size> <png> ...
# writes <prefix>_1.png, <prefix>_2.png, ... with columns*rows images each.
prefix="$1"; tile="$2"; size="$3"; shift 3
per=$(( ${tile%x*} * ${tile#*x} ))
n=1
while [ $# -gt 0 ]; do
    set -- "$@"
    batch=""; i=0
    while [ $# -gt 0 ] && [ $i -lt $per ]; do batch="$batch $1"; shift; i=$((i + 1)); done
    # shellcheck disable=SC2086
    montage -font /System/Library/Fonts/Supplemental/Arial.ttf -label '%t' -pointsize 20 $batch -tile "$tile" -geometry "$size+4+4" \
        -background '#222' -fill white "${prefix}_$n.png"
    n=$((n + 1))
done
