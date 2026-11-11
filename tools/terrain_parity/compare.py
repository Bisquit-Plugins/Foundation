#!/usr/bin/env python3
"""Run both executable samplers and compare the requested 12,288 columns per body."""
import argparse
from collections import Counter, defaultdict
import csv
import hashlib
import json
import os
from pathlib import Path
import statistics
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
BUILD = ROOT / "build/terrain_parity"
DATA = ROOT / "src/main/resources/data/bisquitspace/bisquitspace"
SEED = 20261111
JDK = Path(os.environ.get("JAVA_HOME_21", "/Users/yolki/Library/Java/JavaVirtualMachines/temurin-21.0.11/Contents/Home"))


def bodies():
    return json.loads((ROOT / "tools/manifest/parity_worldgen.json").read_text())["bodies"][:22]


def labels(body):
    for folder in ("world_engine", "surface_terrain"):
        path = DATA / folder / (body + ".json")
        if path.exists():
            return [b["biome"].split(":")[-1] for b in json.loads(path.read_text())["biomes"]]
    return [body]


def run_old(selected):
    subprocess.run([sys.executable, str(ROOT / "tools/terrain_parity/old/build.py")], check=True)
    for body in selected:
        with (BUILD / ("old-" + body + ".csv")).open("w") as output:
            subprocess.run([str(JDK / "bin/java"), "-Xmx2G", "-cp", str(BUILD / "old-classes"),
                            "OldMain", body, str(SEED), ",".join(labels(body))], stdout=output, check=True)


def run_new(selected, destination):
    env = os.environ.copy()
    env["JAVA_TOOL_OPTIONS"] = (env.get("JAVA_TOOL_OPTIONS", "") +
        " -Dbisquitspace.terrainParity=" + str(destination.resolve()) +
        " -Dbisquitspace.terrainParity.bodies=" + ",".join(selected))
    log = BUILD / "new-run.log"
    # Data generation supplies the tags, recipes and damage types required by the game-test world.
    for task in ("runData", "runGameTestServer"):
        with log.open("a") as output:
            subprocess.run([str(ROOT / "tools/gradle.sh"), task], cwd=ROOT, env=env, stdout=output, stderr=subprocess.STDOUT, check=True)


def read(path):
    with path.open() as source:
        return list(csv.DictReader(source))


def quantile(values, fraction):
    ordered = sorted(values)
    pos = (len(ordered) - 1) * fraction
    lower = int(pos)
    return ordered[lower] + (ordered[min(lower + 1, len(ordered) - 1)] - ordered[lower]) * (pos - lower)


def distribution(values):
    return {"mean": statistics.mean(values), "min": min(values), "max": max(values),
            "quartiles": [quantile(values, q) for q in (.25, .5, .75)], "p95": quantile(values, .95)}


def columns(rows):
    return {(int(r["x"]), int(r["z"])): r for r in rows}


def surface_metrics(old, new):
    a, b = columns(old), columns(new)
    assert a.keys() == b.keys() and len(a) == 12288, (len(a), len(b))
    def heights(data):
        return {p: int(r["height"]) for p, r in data.items()}
    def slopes(data):
        return [abs(h - data[other]) for (x,z),h in data.items() for other in ((x+4,z),(x,z+4)) if other in data]
    ha, hb = heights(a), heights(b)
    differences = [abs(ha[p] - hb[p]) for p in a]
    def proportions(data):
        return {k: v / len(data) for k,v in sorted(Counter(r["biome"] for r in data.values()).items())}
    shares_a, shares_b = proportions(a), proportions(b)
    return {"samples": len(a), "old": {**distribution(list(ha.values())), "slopes": distribution(slopes(ha)), "biomes": shares_a},
            "new": {**distribution(list(hb.values())), "slopes": distribution(slopes(hb)), "biomes": shares_b},
            "mean_absolute_difference": statistics.mean(differences), "largest_difference": max(differences),
            "differing_columns": sum(d != 0 for d in differences),
            "stone_differing_columns": sum(a[p]["stone"] != b[p]["stone"] for p in a),
            "fluid_differing_columns": sum(a[p]["fluid"] != b[p]["fluid"] for p in a),
            "biome_agreement": sum(a[p]["biome"] == b[p]["biome"] for p in a) / len(a),
            "largest_biome_share_difference": max(abs(shares_a.get(k,0)-shares_b.get(k,0)) for k in shares_a.keys() | shares_b.keys())}


def asteroid_metrics(old, new):
    def metrics(rows):
        chunks = [int(r["height"]) for r in rows if r["biome"] == "chunk"]
        centers = [r for r in rows if r["biome"] == "center"]
        assert len(chunks) == 4096
        return {"asteroids_per_chunk": distribution(chunks), "count":len(centers),
                "radius":distribution([int(r["radius"]) for r in centers]),
                "center_height":distribution([int(r["center_y"]) for r in centers])}
    return {"chunks":4096, "old":metrics(old), "new":metrics(new), "identical_centers":old==new}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bodies", nargs="*")
    parser.add_argument("--new-csv", type=Path, default=BUILD / "new-after.csv")
    parser.add_argument("--skip-old", action="store_true")
    parser.add_argument("--skip-new", action="store_true")
    parser.add_argument("--capture-before", action="store_true")
    args = parser.parse_args()
    BUILD.mkdir(parents=True, exist_ok=True)
    selected = args.bodies or [b["body"] for b in bodies()]
    if not args.skip_old:
        run_old(selected)
    if not args.skip_new:
        run_new(selected, args.new_csv)
    grouped = defaultdict(list)
    for row in read(args.new_csv):
        grouped[row["body"]].append(row)
    result = {}
    print("body                 old mean/min/max       new mean/min/max        MAD     max   slopes old -> new [Q1,Q2,Q3,P95]")
    for body in selected:
        old, new = read(BUILD / ("old-" + body + ".csv")), grouped[body]
        if body in ("asteroids", "kuiper_belt"):
            metrics = asteroid_metrics(old, new)
            print(body, json.dumps(metrics))
        else:
            metrics = surface_metrics(old, new)
            a,b = metrics["old"],metrics["new"]
            sa,sb = a["slopes"],b["slopes"]
            print(f'{body:20} {a["mean"]:7.3f}/{a["min"]:3}/{a["max"]:3}     {b["mean"]:7.3f}/{b["min"]:3}/{b["max"]:3}    {metrics["mean_absolute_difference"]:7.3f} {metrics["largest_difference"]:5}   {sa["quartiles"]+[sa["p95"]]} -> {sb["quartiles"]+[sb["p95"]]}')
        result[body] = metrics
    dest = BUILD / ("before.json" if args.capture_before else "after.json")
    previous = json.loads(dest.read_text()) if dest.exists() else {}
    previous.update(result)
    dest.write_text(json.dumps(previous, indent=2) + "\n")


if __name__ == "__main__":
    main()
