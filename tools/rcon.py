#!/usr/bin/env python3
"""Minimal RCON client: sends each argument as a console command to a local server and prints the reply.
usage: rcon.py <port> <password> <command> [command ...]
A command of the form "sleep <seconds>" waits instead of being sent; "@<file>" sends the file's lines ('#' starts a comment)."""
import socket
import struct
import sys
import time


def packet(request_id, kind, body):
    payload = struct.pack("<ii", request_id, kind) + body.encode() + b"\x00\x00"
    return struct.pack("<i", len(payload)) + payload


def read(sock):
    (length,) = struct.unpack("<i", sock.recv(4, socket.MSG_WAITALL))
    data = sock.recv(length, socket.MSG_WAITALL)
    return struct.unpack("<ii", data[:8]) + (data[8:-2].decode(errors="replace"),)


def main(port, password, commands):
    with socket.create_connection(("127.0.0.1", int(port)), timeout=600) as sock:
        sock.sendall(packet(1, 3, password))
        if read(sock)[0] == -1:
            sys.exit("rcon login failed")
        for number, command in enumerate(commands, start=2):
            if command.startswith("sleep "):
                time.sleep(float(command.split()[1]))
                continue
            sock.sendall(packet(number, 2, command))
            print(f"> {command}\n{read(sock)[2]}")


def expand(arguments):
    for argument in arguments:
        if argument.startswith("@"):
            with open(argument[1:]) as file:
                yield from (line.split("#")[0].strip() for line in file if line.split("#")[0].strip())
        else:
            yield argument


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], list(expand(sys.argv[3:])))
