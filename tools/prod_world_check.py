#!/usr/bin/env python3
"""Prints the console commands of the dedicated server world check, one per line, for tools/rcon.py's @file:
force loads chunks in every dimension of the mod, places every block of the mod in the Overworld and on the Moon and
lets them tick, summons every entity type of the mod, and locates every structure in its dimension.
usage: tools/prod_world_check.py >build/prod_world.txt && tools/prod_server.sh @build/prod_world.txt"""
import json
from pathlib import Path

DATA = Path("src/main/resources/data/bisquitspace")
STRUCTURES = {"abandoned_base": "asteroids", "ceres_dungeon": "ceres", "io_dungeon": "io", "mars_dungeon": "mars",
              "moon_dungeon": "moon", "moon_village": "moon", "venus_dungeon": "venus"}


def blocks():
    states = [Path("src/main/resources/assets/bisquitspace/blockstates"), Path("src/generated/resources/assets/bisquitspace/blockstates")]
    return sorted({file.stem for folder in states if folder.is_dir() for file in folder.glob("*.json")})


def entities():
    lang = json.loads(Path("build/generated/lang/assets/bisquitspace/lang/en_us.json").read_text())
    return sorted(key.removeprefix("entity.bisquitspace.") for key in lang if key.startswith("entity.bisquitspace.") and key.count(".") == 2)


def grid(dimension, ids, origin):
    run = f"execute in {dimension} run"
    side = 2 * int(len(ids) ** 0.5 + 1)
    yield f"{run} forceload add {origin} {origin} {origin + side} {origin + side}"
    yield "sleep 5"
    yield f"{run} fill {origin} 99 {origin} {origin + side} 99 {origin + side} minecraft:stone"
    yield f"{run} fill {origin} 100 {origin} {origin + side} 104 {origin + side} minecraft:air"
    for index, block in enumerate(ids):
        yield f"{run} setblock {origin + 2 * (index % (side // 2))} 100 {origin + 2 * (index // (side // 2))} bisquitspace:{block}"


def main():
    for dimension in sorted(file.stem for file in (DATA / "dimension").glob("*.json")):
        print(f"execute in bisquitspace:{dimension} run forceload add 0 0 95 95")
    print("sleep 120")
    for dimension in sorted(file.stem for file in (DATA / "dimension").glob("*.json")):
        print(f"execute in bisquitspace:{dimension} run forceload query")
    for dimension, origin in (("minecraft:overworld", 2000), ("bisquitspace:moon", 2000)):
        print("\n".join(grid(dimension, blocks(), origin)))
    print("sleep 30")
    for dimension in ("minecraft:overworld", "bisquitspace:moon"):
        run = f"execute in {dimension} run"
        print(f"{run} forceload add 3000 3000 3063 3063")
        print("sleep 3")
        print(f"{run} fill 3000 99 3000 3063 99 3063 minecraft:stone")
        for index, entity in enumerate(entities()):
            print(f"{run} summon bisquitspace:{entity} {3004 + 8 * (index % 7)} 101 {3004 + 8 * (index // 7)}")
        print("sleep 20")
        print(f"{run} kill @e[x=3000,z=3000,dx=64,dz=64,y=0,dy=400,type=!minecraft:player]")
    print("sleep 5")
    for structure, dimension in STRUCTURES.items():
        print(f"execute in bisquitspace:{dimension} run locate structure bisquitspace:{structure}")
    print("save-all flush")


if __name__ == "__main__":
    main()
