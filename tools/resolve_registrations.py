#!/usr/bin/env python3
"""Resolves merge conflicts in content registration files where two branches each replaced different
placeholder lines of the same block: for every pair of lines, keeps the one that names a real class
(a fully qualified host.bisquit.foundation reference). Stops if both sides changed the same line.

usage: resolve_registrations.py <file> [file ...]"""
import re
import sys
from pathlib import Path

REAL = "host.bisquit.foundation."


def resolve(match):
    ours, theirs = match.group(1).split("\n"), match.group(2).split("\n")
    if len(ours) != len(theirs):
        raise SystemExit("sides have different line counts; resolve by hand")
    out = []
    for a, b in zip(ours, theirs):
        if a == b or (REAL in a and REAL not in b):
            out.append(a)
        elif REAL in b and REAL not in a:
            out.append(b)
        else:
            raise SystemExit(f"both sides changed a line; resolve by hand:\n  {a.strip()[:110]}\n  {b.strip()[:110]}")
    return "\n".join(out)


for name in sys.argv[1:]:
    path = Path(name)
    text, count = re.subn(r"<<<<<<< HEAD\n(.*?)\n=======\n(.*?)\n>>>>>>> [^\n]*", resolve, path.read_text(), flags=re.S)
    path.write_text(text)
    print(f"{name}: {count} conflicts resolved")
