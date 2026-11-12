#!/usr/bin/env python3
"""Run reproducible dedicated-server workloads through server_run.sh and RCON.

Usage: python3 tools/perf/scenarios.py before|after
Results and complete console replies are written to build/perf/<label>/.
"""
import json
import os
from pathlib import Path
import socket
import struct
import subprocess
import signal
import sys
import time

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools"))
from rcon import packet, read


def main(label):
    workload = os.environ.get("PERF_ONLY")
    entities_only = workload == "entities"
    machines_only = workload == "machines"
    small_run = workload in ("entities", "oxygen")
    machine_kinds = ((os.environ["PERF_MACHINE"],) if os.environ.get("PERF_MACHINE") else
                     ("terraformer", "panel_controller", "advanced_solar_panel", "electric_furnace",
                      "electric_compressor", "gravitation_module", "oxygen_distributor"))
    destination = ROOT / "build" / "perf" / label
    destination.mkdir(parents=True, exist_ok=True)
    results = {}
    console = (destination / "console.log").open("w", buffering=1)
    wrapper_log = (destination / "server-run.log").open("w")
    # Keep server_run.sh's lifecycle, but isolate its fixed ports from other agents.
    runner_script = destination / "server_run.sh"
    runner_script.write_text((ROOT / "tools" / "server_run.sh").read_text()
                             .replace('cd "$(dirname "$0")/.."', f'cd "{ROOT}"')
                             .replace("PORT=25599", "PORT=25699")
                             .replace("server-port=25598", "server-port=25698")
                             .replace("tools/gradle.sh runServer", "tools/gradle.sh runServer" +
                                      (" -x compileKotlin -x compileJava" if os.environ.get("PERF_SKIP_COMPILE") else "")))
    # A heartbeat keeps the runner alive; after our stop, its next command exits
    # and server_run.sh waits for the server process to finish.
    runner = subprocess.Popen(
        ["/bin/sh", str(runner_script), *(["sleep 1", "list"] * 7200)], cwd=ROOT,
        stdout=wrapper_log, stderr=subprocess.STDOUT, start_new_session=True,
    )
    connection = None
    request = 100

    def command(value):
        nonlocal request
        request += 1
        connection.sendall(packet(request, 2, value))
        reply = read(connection)[2]
        console.write(f"{time.monotonic():.3f} > {value}\n{reply}\n")
        return reply

    def dimension(name, value):
        return command(f"execute in {name} run {value}")

    def loaded(name, start, end, timeout=1200):
        started = time.monotonic()
        dimension(name, f"forceload add {start} {start} {end} {end}")
        positions = [(x, z) for x in range(start // 16, end // 16 + 1)
                     for z in range(start // 16, end // 16 + 1)]
        batches = [positions[i:i + 24] for i in range(0, len(positions), 24)]
        while batches:
            pending = []
            for batch in batches:
                tests = " ".join(f"if loaded {x * 16} 100 {z * 16}" for x, z in batch)
                if "Seed:" not in command(f"execute in {name} {tests} run seed"):
                    pending.append(batch)
            batches = pending
            if time.monotonic() - started > timeout:
                raise RuntimeError(f"Timed out loading {name}")
            if batches:
                time.sleep(.25)
        return round(time.monotonic() - started, 3)

    def samples(name, key, warmup=20):
        time.sleep(warmup)
        dimension(name, "kill @e[type=minecraft:item]")
        time.sleep(6)
        if "Test passed" in dimension(name, "execute if entity @e[type=minecraft:item]"):
            raise RuntimeError(f"Dropped items contaminated {key}")
        replies = []
        for _ in range(3):
            replies.append(command(f"neoforge tps {name}"))
            time.sleep(6)
        results[key] = {"tps_replies": replies}
        (destination / "results.json").write_text(json.dumps(results, indent=2) + "\n")
        print(key, replies, flush=True)

    def item(slot, name, count=1):
        return f'{{Slot:{slot},id:"{name}",count:{count}}}'

    def inventory(size, items):
        return f'Items:{{Size:{size},Items:[{",".join(items)}]}}'

    def machine_nbt(kind):
        battery = item(0, "bisquitspace:infinite_battery")
        if kind == "terraformer":
            slots = [item(1, "bisquitspace:infinite_battery"), item(2, "minecraft:bone_meal", 64),
                     item(6, "minecraft:oak_sapling", 64), item(10, "minecraft:wheat_seeds", 64)]
            return 'Energy:20000,radius:15.0f,Tank:{Fluid:{id:"minecraft:water",amount:2000}},' + inventory(14, slots)
        if kind == "electric_furnace":
            return "Energy:20000," + inventory(3, [battery, item(1, "minecraft:raw_iron", 64)])
        if kind == "electric_compressor":
            return "Energy:20000," + inventory(12, [battery, item(3, "minecraft:iron_ingot", 64), item(4, "minecraft:iron_ingot", 64)])
        if kind == "gravitation_module":
            return "Energy:20000," + inventory(5, [battery])
        if kind == "oxygen_distributor":
            return 'Energy:20000,radius:10.0f,Tank:{Fluid:{id:"bisquitspace:oxygen",amount:6000}},' + inventory(2, [battery, item(1, "bisquitspace:infinite_oxygen")])
        return "Energy:20000"

    try:
        deadline = time.monotonic() + 650
        while time.monotonic() < deadline:
            log = ROOT / "build" / "server.log"
            if runner.poll() is not None:
                raise RuntimeError("server_run.sh exited before RCON became ready")
            if log.exists() and "RCON running on" in log.read_text(errors="replace"):
                try:
                    connection = socket.create_connection(("127.0.0.1", 25699), timeout=600)
                    connection.sendall(packet(1, 3, "check"))
                    if read(connection)[0] == -1:
                        raise RuntimeError("RCON authentication failed")
                    break
                except ConnectionRefusedError:
                    pass
            time.sleep(1)
        if connection is None:
            raise RuntimeError("Server did not start")
        command("gamerule doMobSpawning false")
        command("gamerule commandModificationBlockLimit 65536")
        command("gamerule doWeatherCycle false")
        command("gamerule doDaylightCycle false")
        command("time set 1000")
        command("weather clear")
        for name in (() if small_run or machines_only else ("mars", "venus", "barnarda_c", "asteroids")):
            if name == "mars" and os.environ.get("PERF_SKIP_MARS"):
                results["generation/mars"] = {"seconds": None, "note": "Watchdog terminated a tick exceeding 60 seconds in CavernousVineBlock.getLightEmission; see threads.txt and mars-deadlock.log"}
                continue
            dimension_name = "bisquitspace:" + name
            duration = loaded(dimension_name, 4096, 4351)
            results["generation/" + name] = {"seconds": duration, "chunks": 256}
            print("generation/" + name, duration, flush=True)
            dimension(dimension_name, "forceload remove all")
            time.sleep(5)
        if not small_run:
            loaded("minecraft:overworld", 0, 63)
            command("jfr start")
        for kind in (() if small_run else machine_kinds):
            command("fill 0 197 0 63 205 63 air")
            command("kill @e[type=minecraft:item]")
            command("fill 0 200 0 63 200 63 bisquitspace:heavy_aluminum_wire")
            for x in range(0, 64, 4):
                command(f"fill {x + 1} 201 0 {x + 1} 201 63 bisquitspace:heavy_aluminum_wire")
                for z in range(0, 64, 4):
                    command(f"setblock {x} 201 {z} bisquitspace:{kind}[facing=north]{{{machine_nbt(kind)}}}")
                    command(f'setblock {x} 199 {z} bisquitspace:coal_generator[facing=north]{{heat:150.0f,burnTime:100000,configuredPowerOutput:4}}')
            samples("minecraft:overworld", "machines/" + kind)
            command(f"data get block 0 201 0")
        if not small_run:
            command("jfr stop")
            command("fill 0 197 0 63 205 63 air")
            command("kill @e[type=minecraft:item]")
            command("forceload remove all")
        if machines_only:
            return

        moon = "bisquitspace:moon"
        loaded(moon, 0, 127)
        for room in range(0 if entities_only else 10):
            x, z = room % 5 * 24, room // 5 * 40
            dimension(moon, f"fill {x} 198 {z} {x + 8} 206 {z + 8} glass hollow")
            dimension(moon, f"fill {x + 1} 199 {z + 1} {x + 7} 199 {z + 7} oak_leaves[persistent=true]")
            for dx, kind in ((2, "oxygen_sealer"), (4, "oxygen_distributor"), (6, "oxygen_collector")):
                slots = [item(0, "bisquitspace:infinite_battery")]
                if kind != "oxygen_collector":
                    slots.append(item(1, "bisquitspace:infinite_oxygen"))
                nbt = "Energy:20000," + inventory(3 if kind == "oxygen_sealer" else 2 if kind == "oxygen_distributor" else 1, slots)
                dimension(moon, f"setblock {x + dx} 200 {z + 4} bisquitspace:{kind}[facing=north]{{{nbt}}}")
            dimension(moon, f"setblock {x + 5} 200 {z + 4} bisquitspace:fluid_pipe")
        if not entities_only:
            samples(moon, "oxygen/ten_rooms", warmup=65)
            dimension(moon, "data get block 2 200 4")
            dimension(moon, "data get block 4 200 4")
            for room in range(10):
                x, z = room % 5 * 24, room // 5 * 40
                reply = dimension(moon, f'execute if data block {x + 2} 200 {z + 4} {{sealed:1b}}')
                if "Test passed" not in reply:
                    raise RuntimeError(f"Room {room} did not seal")
            if workload == "oxygen":
                return
        for room in range(0 if entities_only else 10):
            x, z = room % 5 * 24, room // 5 * 40
            dimension(moon, f"fill {x} 198 {z} {x + 8} 206 {z + 8} air")
        dimension(moon, "fill 0 195 0 63 195 63 stone")
        dimension(moon, "fill 0 196 0 63 207 63 barrier hollow")
        for index in range(250):
            kind = "evolved_zombie" if index < 100 else "evolved_spider" if index < 200 else "slimeling" if index < 225 else "astro_wolf"
            x, z = 2 + index % 16 * 4, 2 + index // 16 * 4
            dimension(moon, f'summon bisquitspace:{kind} {x} 197 {z} {{PersistenceRequired:1b,Invulnerable:1b,Tags:["perf"]}}')
        samples(moon, "entities/200_mobs_50_creatures")
        dimension(moon, 'execute if entity @e[tag=perf]')
        dimension(moon, "forceload remove all")
        (destination / "results.json").write_text(json.dumps(results, indent=2) + "\n")
    finally:
        if connection is not None:
            try:
                command("stop")
            except (OSError, ValueError, struct.error):
                pass
            connection.close()
        try:
            runner.wait(timeout=60)
        except subprocess.TimeoutExpired:
            os.killpg(runner.pid, signal.SIGTERM)
            try:
                runner.wait(timeout=10)
            except subprocess.TimeoutExpired:
                os.killpg(runner.pid, signal.SIGKILL)
                runner.wait(timeout=10)
            raise RuntimeError("Server runner failed to stop; inspect build/server.log")
        console.close()
        wrapper_log.close()


if __name__ == "__main__":
    main(sys.argv[1])
