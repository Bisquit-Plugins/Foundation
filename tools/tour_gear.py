#!/usr/bin/env python3
"""Puts gear on the player of a singleplayer save before the client opens it, since no command reaches the gear
slots: writes Data.Player in level.dat with the bisquitspace:player_gear attachment, standing at 0.5 120 0.5.

usage: tour_gear.py <save directory> <slot index>=<item id> ...   (slot indices follow GearSlot)"""
import gzip
import struct
import sys
from pathlib import Path

from confirm_experimental import BYTE, COMPOUND, DOUBLE, INT, LIST, STRING, Reader, write


def main(save, pairs):
    path = Path(save) / "level.dat"
    reader = Reader(gzip.decompress(path.read_bytes()))
    kind, name = reader.take(">b"), reader.string()
    root = reader.payload(kind)
    data = next(value for k, n, value in root if n == b"Data")
    items = []
    for pair in pairs:
        slot, item = pair.split("=")
        stack = [(STRING, b"id", item.encode()), (INT, b"count", 1)]
        items.append([(BYTE, b"Slot", int(slot)), (COMPOUND, b"Stack", stack)])
    gear = [(LIST, b"Items", (COMPOUND, items))]
    player = [
        (LIST, b"Pos", (DOUBLE, [0.5, 120.0, 0.5])),
        (INT, b"playerGameType", 1),
        (STRING, b"Dimension", b"minecraft:overworld"),
        (COMPOUND, b"neoforge:attachments", [(COMPOUND, b"bisquitspace:player_gear", gear)]),
    ]
    data[:] = [entry for entry in data if entry[1] != b"Player"] + [(COMPOUND, b"Player", player)]
    path.write_bytes(gzip.compress(struct.pack(">b", kind) + write(STRING, name) + write(kind, root)))


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2:])
