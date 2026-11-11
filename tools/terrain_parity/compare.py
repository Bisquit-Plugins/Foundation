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
import re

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


def surface_metrics(old, new, field="raw_height"):
    a, b = columns(old), columns(new)
    assert a.keys() == b.keys() and len(a) == 12288, (len(a), len(b))
    def heights(data):
        return {p: int(r.get(field) or r["height"]) for p, r in data.items()}
    def slopes(data):
        return [abs(h - data[other]) for (x,z),h in data.items() for other in ((x+4,z),(x,z+4)) if other in data]
    ha, hb = heights(a), heights(b)
    differences = [abs(ha[p] - hb[p]) for p in a]
    def proportions(data):
        return {k: v / len(data) for k,v in sorted(Counter(r["biome"] for r in data.values()).items())}
    shares_a, shares_b = proportions(a), proportions(b)
    result = {"samples": len(a), "old": {**distribution(list(ha.values())), "slopes": distribution(slopes(ha)), "biomes": shares_a},
            "new": {**distribution(list(hb.values())), "slopes": distribution(slopes(hb)), "biomes": shares_b},
            "mean_absolute_difference": statistics.mean(differences), "largest_difference": max(differences),
            "differing_columns": sum(d != 0 for d in differences),
            "biome_agreement": sum(a[p]["biome"] == b[p]["biome"] for p in a) / len(a),
            "largest_biome_share_difference": max(abs(shares_a.get(k,0)-shares_b.get(k,0)) for k in shares_a.keys() | shares_b.keys())}
    if field == "height":
        result["stone_differing_columns"] = sum(a[p]["stone"] != b[p]["stone"] for p in a)
        result["fluid_differing_columns"] = sum(a[p]["fluid"] != b[p]["fluid"] for p in a)
    return result


def asteroid_metrics(old, new):
    def metrics(rows):
        chunks = [int(r["height"]) for r in rows if r["biome"] == "chunk"]
        centers = [r for r in rows if r["biome"] == "center"]
        assert len(chunks) == 4096
        return {"asteroids_per_chunk": distribution(chunks), "count":len(centers),
                "radius":distribution([int(r["radius"]) for r in centers]),
                "center_height":distribution([int(r["center_y"]) for r in centers])}
    def centers(rows):
        return sorted((int(r["x"]),int(r["z"]),int(r["radius"]),int(r["center_y"])) for r in rows if r["biome"] == "center")
    return {"chunks":4096, "old":metrics(old), "new":metrics(new), "identical_centers":centers(old)==centers(new)}


def passes(metrics):
    if "identical_centers" in metrics:
        return metrics["identical_centers"] and metrics["old"] == metrics["new"]
    terrain = metrics.get("terrain")
    return (metrics["largest_difference"] == 0 and metrics["biome_agreement"] == 1 and terrain is not None
            and terrain["largest_difference"] == 0 and terrain["stone_differing_columns"] == 0
            and terrain["fluid_differing_columns"] == 0)


def cause(body):
    if body in ("asteroids", "kuiper_belt"):
        return "No change. Center coordinates, radius and center Y match exactly over 4096 owning chunks."
    if (DATA / "world_engine" / (body + ".json")).exists():
        return "WhiteNoise seed derivation omitted pow(seed, 11) before the long conversion and hash. Restore the two-chunk crater search and original division order."
    if body == "moon":
        return "FishyNoise XOR self-swap, float-rounded gradient constants, exact frequencies, and the fourth noise seed/local-X crater sampling were missing."
    if body == "venus":
        return "Wrong noise constructor draw order; modern point noise replaced the 1.12 2D depth path and cached Y-cell gradients. Restore exact floor frequency and unsalted biome layers with final Voronoi zoom. Surface generator also used a salted world seed."
    if body == "titan":
        return "Wrong noise constructor draw order; modern point noise replaced the 1.12 2D depth path and cached Y-cell gradients. Surface generator also used a salted world seed."
    result = "Surface providers used double GradientNoise instead of float Gradient, skipped the earlier noise constructors' random draws, and seeded crater noise independently. Surface generator also used a salted world seed."
    if body in ("io", "pluto", "miranda"):
        result += " Remove biome-id seed salt and restore per-block Voronoi biome selection."
    return result


def write_manifest(result, new_csv, record_body=None):
    path = ROOT / "tools/manifest/parity_terrain.json"
    before_file = BUILD / "before.json"
    existing = json.loads(path.read_text()) if path.exists() else {}
    before = json.loads(before_file.read_text()) if before_file.exists() else {b["body"]: b["before"] for b in existing.get("bodies",[])}
    entries = {b["body"]: b for b in existing.get("bodies",[])}
    for body in bodies():
        name = body["body"]
        if name not in result or record_body is not None and name != record_body:
            continue
        after = result[name]
        same = name in ("asteroids", "kuiper_belt")
        entries[name] = {"body":name, "old_provider":body["old_provider"], "method":"statistical" if same else "column",
                         "before":before[name], "after":after, "result":("same" if same else "fixed") if passes(after) else "open",
                         "cause":cause(name)}
    log = ROOT / "build/terrain_parity-final-check.log"
    check_output = log.read_text() if log.exists() else ""
    checked = "\nOK\n" in check_output
    test_count = re.search(r"All (\d+) required tests passed", check_output)
    provenance = json.loads((BUILD / "old-provenance.json").read_text())
    unique_sources = {r["source"]: r["sha256"] for r in provenance}
    document = {"seed":SEED, "places":[[0,0],[10000,-7000],[-30000,45000]], "area_blocks":[256,256], "sample_step":4,
        "surface_columns_per_body":12288, "asteroid_chunks_per_field":4096,
        "height_stage":"Primary before/after numbers measure bare stone height. after.terrain also compares highest solid, stone height and top fluid after seas and craters. Surface painting, caves, caverns, structures and decoration are excluded.",
        "biome_labels":"Old provider biome entries are normalized to the corresponding Bisquit Space biome ids; anonymous WE_BaseBiome entries use their declared order.",
        "different_noise_bodies":[], "before_source_commit":"7c6ee4b",
        "before_csv_sha256":hashlib.sha256((BUILD / "new-before.csv").read_bytes()).hexdigest() if (BUILD / "new-before.csv").exists() else existing.get("before_csv_sha256"),
        "after_csv_sha256":hashlib.sha256(new_csv.read_bytes()).hexdigest(),
        "old_source_sha256":dict(sorted(unique_sources.items())),
        "verification":{"command":"tools/check.sh", "result":"OK" if checked else "pending", "required_tests":int(test_count[1]) if checked and test_count else None,
                        "test_changes":["Titan sample height ceiling 120 -> 180, observed maximum 166 before explicit-seed biome lookup correction.", "Surface palette assertions now sample the same explicit seed and block Voronoi layout as terrain generation."]},
        "bodies":[entries[b["body"]] for b in bodies() if b["body"] in entries]}
    path.write_text(json.dumps(document,indent=2) + "\n")


def write_chart():
    before = json.loads((BUILD / "before.json").read_text())
    after = json.loads((BUILD / "after.json").read_text())
    names = {"mars":"Mars", "venus":"Venus", "barnarda_c":"Barnarda C"}
    rows = []
    for i,(body,name) in enumerate(names.items()):
        y = 48 + i * 47
        error = before[body]["mean_absolute_difference"]
        final_error = after[body]["mean_absolute_difference"]
        rows.append(f'<text x="0" y="{y+5}">{name}</text><rect x="130" y="{y-8}" width="{error*10}" height="14" fill="var(--chart-1)"/><text x="{140+error*10}" y="{y+4}">{error:.2f}</text><circle cx="130" cy="{y+15}" r="3" fill="var(--success)"/><text x="140" y="{y+19}" class="after">{final_error:g}</text>')
    html = '''<!doctype html><meta charset="utf-8"><style>
    body{margin:0;color:var(--foreground);font-family:var(--font-sans)}
    svg{width:100%;height:200px;display:block}text{fill:var(--foreground);font-size:13px}
    .after{fill:var(--success);font-size:12px}
    </style><svg viewBox="0 0 650 200" role="img" aria-label="Mean absolute bare terrain height error in blocks, before and after correction">
    <text x="0" y="16">Mean absolute height error, blocks</text>
    <text x="440" y="16">Before</text><circle cx="510" cy="12" r="3" fill="var(--success)"/><text x="520" y="16">After</text>
    ''' + ''.join(rows) + '<text x="0" y="197">12,288 columns per body · seed 20261111</text></svg>'
    (BUILD / "report.html").write_text(html)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bodies", nargs="*")
    parser.add_argument("--new-csv", type=Path, default=BUILD / "new-after.csv")
    parser.add_argument("--skip-old", action="store_true")
    parser.add_argument("--skip-new", action="store_true")
    parser.add_argument("--capture-before", action="store_true")
    parser.add_argument("--write-manifest", action="store_true")
    parser.add_argument("--record-body")
    parser.add_argument("--html-report", action="store_true")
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
            if new[0].get("raw_height"):
                metrics["terrain"] = surface_metrics(old, new, "height")
            a,b = metrics["old"],metrics["new"]
            sa,sb = a["slopes"],b["slopes"]
            print(f'{body:20} {a["mean"]:7.3f}/{a["min"]:3}/{a["max"]:3}     {b["mean"]:7.3f}/{b["min"]:3}/{b["max"]:3}    {metrics["mean_absolute_difference"]:7.3f} {metrics["largest_difference"]:5}   {sa["quartiles"]+[sa["p95"]]} -> {sb["quartiles"]+[sb["p95"]]}')
            if "terrain" in metrics:
                t = metrics["terrain"]
                a,b = t["old"],t["new"]
                sa,sb = a["slopes"],b["slopes"]
                print(f'  sea + craters       {a["mean"]:7.3f}/{a["min"]:3}/{a["max"]:3}     {b["mean"]:7.3f}/{b["min"]:3}/{b["max"]:3}    {t["mean_absolute_difference"]:7.3f} {t["largest_difference"]:5}   {sa["quartiles"]+[sa["p95"]]} -> {sb["quartiles"]+[sb["p95"]]}')
        result[body] = metrics
    dest = BUILD / ("before.json" if args.capture_before else "after.json")
    previous = json.loads(dest.read_text()) if dest.exists() else {}
    previous.update(result)
    dest.write_text(json.dumps(previous, indent=2) + "\n")
    if args.write_manifest or args.record_body:
        write_manifest(result,args.new_csv,args.record_body)
    if args.html_report:
        write_chart()
    if not args.capture_before and any(not passes(metrics) for metrics in result.values()):
        raise SystemExit("Terrain parity failed")


if __name__ == "__main__":
    main()
