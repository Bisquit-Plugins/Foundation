#!/usr/bin/env python3
"""Marks a world save as having confirmed the "experimental settings" warning, so the client opens it
without the confirmation screen. Sets Data.confirmedExperimentalSettings in level.dat.

usage: confirm_experimental.py <save directory>"""
import gzip
import struct
import sys
from pathlib import Path

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTES, STRING, LIST, COMPOUND, INTS, LONGS = range(13)
FIXED = {BYTE: ">b", SHORT: ">h", INT: ">i", LONG: ">q", FLOAT: ">f", DOUBLE: ">d"}


class Reader:
    def __init__(self, data):
        self.data, self.at = data, 0

    def take(self, fmt):
        size = struct.calcsize(fmt)
        value = struct.unpack_from(fmt, self.data, self.at)
        self.at += size
        return value[0]

    def string(self):
        length = self.take(">H")
        self.at += length
        return self.data[self.at - length:self.at]

    def payload(self, kind):
        if kind in FIXED:
            return self.take(FIXED[kind])
        if kind == STRING:
            return self.string()
        if kind in (BYTES, INTS, LONGS):
            width = {BYTES: 1, INTS: 4, LONGS: 8}[kind]
            count = self.take(">i")
            self.at += count * width
            return (count, self.data[self.at - count * width:self.at])
        if kind == LIST:
            inner, count = self.take(">b"), self.take(">i")
            return (inner, [self.payload(inner) for _ in range(count)])
        entries = []
        while True:
            inner = self.take(">b")
            if inner == END:
                return entries
            name = self.string()
            entries.append((inner, name, self.payload(inner)))


def write(kind, value):
    if kind in FIXED:
        return struct.pack(FIXED[kind], value)
    if kind == STRING:
        return struct.pack(">H", len(value)) + value
    if kind in (BYTES, INTS, LONGS):
        return struct.pack(">i", value[0]) + value[1]
    if kind == LIST:
        return struct.pack(">bi", value[0], len(value[1])) + b"".join(write(value[0], item) for item in value[1])
    return b"".join(struct.pack(">b", k) + write(STRING, n) + write(k, v) for k, n, v in value) + b"\x00"


def main(save):
    path = Path(save) / "level.dat"
    reader = Reader(gzip.decompress(path.read_bytes()))
    kind, name = reader.take(">b"), reader.string()
    root = reader.payload(kind)
    data = next(value for k, n, value in root if n == b"Data")
    data[:] = [entry for entry in data if entry[1] != b"confirmedExperimentalSettings"] + [(BYTE, b"confirmedExperimentalSettings", 1)]
    path.write_bytes(gzip.compress(struct.pack(">b", kind) + write(STRING, name) + write(kind, root)))


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
