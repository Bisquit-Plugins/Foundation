#!/usr/bin/env python3
"""Lists references to client-only classes from compiled common code, the classes a dedicated server loads.
Walks build/classes/{kotlin,java}/main; skips classes in a `client` package, devtour/ and compat/jei/. Any reference
to net/minecraft/client/, com/mojang/blaze3d/ or a `client` package of this mod is reported. References in the
allow list below are known to be safe and only printed; any other fails with exit status 1. Allowed references
still need a dist check at the call site: the scan sees which classes are named, not where.
usage: tools/dist_scan.py   (after tools/gradle.sh compileKotlin compileJava)"""
import re
import struct
import sys
from pathlib import Path

ROOTS = [Path("build/classes/kotlin/main"), Path("build/classes/java/main")]
SKIP = re.compile(r"(^|/)client/|^host/bisquit/space/devtour/|^host/bisquit/space/compat/jei/")
CLIENT = re.compile(r"net/minecraft/client/[\w/$]+|com/mojang/blaze3d/[\w/$]+|host/bisquit/space/(?:[\w$]+/)*client/[\w/$]+")

SETUP = "calls its client setup from register() behind FMLEnvironment.dist.isClient"
HANDLER = "client-bound payload handler lambda; NeoForge only runs it on the client, and it is guarded by dist.isClient"
CLIENT_MIXIN = "listed under \"client\" in bisquitspace.mixins.json"

# class -> (why its client references never load on a dedicated server, the client classes it may name)
ALLOW = {
    "host/bisquit/space/beam/BeamFeature": (SETUP, {"BeamClient"}),
    "host/bisquit/space/boss/BossFeature": (SETUP, {"BossClient"}),
    "host/bisquit/space/crafting/CraftingFeature": (SETUP, {"CraftingClient"}),
    "host/bisquit/space/creature/CreatureFeature": (SETUP, {"CreatureClient"}),
    "host/bisquit/space/display/DisplayFeature": (SETUP, {"DisplayClient"}),
    "host/bisquit/space/dungeon/DungeonFeature": (SETUP, {"DungeonClient"}),
    "host/bisquit/space/fixture/FixtureFeature": (SETUP, {"FixtureClient"}),
    "host/bisquit/space/fluid/FluidFeature": (SETUP, {"FluidClient", "FluidStorageClient"}),
    "host/bisquit/space/gadget/GadgetFeature": (SETUP, {"GadgetClient"}),
    "host/bisquit/space/gsmachine/GsMachineFeature": (SETUP, {"GsMachineClient"}),
    "host/bisquit/space/logistics/LogisticsFeature": (SETUP, {"LogisticsClient"}),
    "host/bisquit/space/machine/MachineFeature": (SETUP, {"MachineClient"}),
    "host/bisquit/space/map/MapFeature": (SETUP, {"MapClient"}),
    "host/bisquit/space/miner/MinerFeature": (SETUP, {"MinerClient"}),
    "host/bisquit/space/mob/MobFeature": (SETUP, {"MobClient"}),
    "host/bisquit/space/oxygen/OxygenFeature": (SETUP, {"OxygenClient"}),
    "host/bisquit/space/player/PlayerFeature": (SETUP, {"GearClient"}),
    "host/bisquit/space/power/PowerFeature": (SETUP, {"PowerClient"}),
    "host/bisquit/space/race/RaceFeature": (SETUP, {"RaceClient"}),
    "host/bisquit/space/refining/RefiningFeature": (SETUP, {"RefiningClient"}),
    "host/bisquit/space/rocket/RocketFeature": (SETUP, {"RocketClient"}),
    "host/bisquit/space/sky/SkyFeature": (SETUP, {"SkyClient"}),
    "host/bisquit/space/suit/SuitFeature": (SETUP, {"SuitClient"}),
    "host/bisquit/space/survival/SurvivalFeature": (SETUP, {"SurvivalHud"}),
    "host/bisquit/space/tool/ToolFeature": (SETUP, {"ToolClient", "ToolClientConfig"}),
    "host/bisquit/space/utility/UtilityFeature": (SETUP, {"UtilityClient"}),
    "host/bisquit/space/vehicle/VehicleFeature": (SETUP, {"VehicleClient"}),
    "host/bisquit/space/weather/WeatherFeature": (SETUP, {"ClientWeather"}),
    "host/bisquit/space/world/settlement/Settlements": (SETUP, {"SettlementClient"}),
    "host/bisquit/space/world/spawning/Spawning": (SETUP, {"MeteorClient"}),
    "host/bisquit/space/world/station/Stations": (SETUP, {"StationClient"}),
    "host/bisquit/space/world/travel/Travel": (SETUP, {"TravelClient"}),
    "host/bisquit/space/world/zerog/ZeroG": (SETUP, {"ZeroGClient"}),
    "host/bisquit/space/creature/CreatureNetwork": (HANDLER, {"CreatureClient"}),
    "host/bisquit/space/display/DisplayNetwork": (HANDLER, {"DisplayClient"}),
    "host/bisquit/space/map/MapNetwork": (HANDLER, {"MapClient"}),
    "host/bisquit/space/player/GearNetwork": (HANDLER, {"ClientGear"}),
    "host/bisquit/space/race/RaceNetwork": (HANDLER, {"RaceClient"}),
    "host/bisquit/space/suit/ScanResult$Companion": (HANDLER, {"SuitClient"}),
    "host/bisquit/space/tool/ToolNetworkKt": (HANDLER + " (bidirectional: checks the side first)", {"ToolClient"}),
    "host/bisquit/space/utility/UtilityNetwork": (HANDLER, {"PainterColors"}),
    "host/bisquit/space/weather/WeatherPayload$Companion": (HANDLER, {"ClientWeather"}),
    "host/bisquit/space/beam/BeamMachineBlock": ("animateTick spawns telepad particles behind dist.isClient", {"TelepadParticle", "TelepadParticle$Companion"}),
    "host/bisquit/space/display/DisplayBlockEntity": ("releases the screen texture on removal behind dist.isClient", {"DisplayClient"}),
    "host/bisquit/space/race/SpaceRaces": ("reads the client team cache for a client level behind dist.isClient", {"RaceClient"}),
    "host/bisquit/space/rocket/RocketEntity": ("client-side tick effects behind dist.isClient", {"RocketClient"}),
    "host/bisquit/space/player/test/GearRenderGameTests": ("game tests; NeoForge registers none in production", {"GearAppearanceKt", "SuitAppearance", "TankAppearance"}),
    "host/bisquit/space/mixin/CameraCryogenicMixin": (CLIENT_MIXIN, {"Camera", "CryogenicView", "CryogenicView$Shot"}),
    "host/bisquit/space/mixin/HumanoidModelFreefallMixin": (CLIENT_MIXIN, {"HumanoidModel", "ZeroGClient", "CryogenicView"}),
    "host/bisquit/space/mixin/LivingEntityRendererCryogenicMixin": (CLIENT_MIXIN,
        {"LivingEntityRenderer", "CryogenicView", "PoseStack", "MultiBufferSource"}),
    "host/bisquit/space/mixin/WorldOpenFlowsMixin": (CLIENT_MIXIN, {"WorldOpenFlows"}),
}


def utf8_constants(data):
    """The UTF8 entries of a class file's constant pool: class names, descriptors and signatures."""
    count = struct.unpack(">H", data[8:10])[0]
    pos, index = 10, 1
    while index < count:
        tag = data[pos]
        if tag == 1:
            length = struct.unpack(">H", data[pos + 1:pos + 3])[0]
            yield data[pos + 3:pos + 3 + length].decode("utf-8", "replace")
            pos += 3 + length
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            pos += 5
        elif tag in (5, 6):
            pos += 9
            index += 1
        elif tag in (7, 8, 16, 19, 20):
            pos += 3
        elif tag == 15:
            pos += 4
        else:
            raise ValueError(f"constant pool tag {tag}")
        index += 1


def scan():
    found = {}
    for root in ROOTS:
        for file in sorted(root.rglob("*.class")):
            name = file.relative_to(root).with_suffix("").as_posix()
            if SKIP.search(name):
                continue
            refs = {match for text in utf8_constants(file.read_bytes()) for match in CLIENT.findall(text)}
            if refs:
                found[name] = sorted(refs)
    return found


def main():
    found = scan()
    bad = 0
    for name, refs in found.items():
        reason, allowed = ALLOW.get(name, ("", set()))
        leaks = [ref for ref in refs if ref.rsplit("/", 1)[-1] not in allowed]
        if leaks:
            bad += 1
            print(f"LEAK {name}: {', '.join(leaks)}")
        else:
            print(f"ok   {name}: {reason}")
    for name in sorted(set(ALLOW) - set(found)):
        print(f"stale allow entry {name}")
    print(f"{len(found)} classes reference client classes, {bad} not allowed")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
