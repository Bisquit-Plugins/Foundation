#!/usr/bin/env python3
"""Lists references to client-only classes from compiled common code, the classes a dedicated server loads.
Walks build/classes/{kotlin,java}/main; skips classes in a `client` package, devtour/ and compat/jei/. Any reference
to net/minecraft/client/, com/mojang/blaze3d/, net/neoforged/neoforge/client/ or a `client` package of this mod is
reported. References in the allow list below are known to be safe and only printed; any other fails with exit status
1. Allowed references still need a dist check at the call site: the scan sees which classes are named, not where.
usage: tools/dist_scan.py   (after tools/gradle.sh compileKotlin compileJava)"""
import re
import struct
import sys
from pathlib import Path

ROOTS = [Path("build/classes/kotlin/main"), Path("build/classes/java/main")]
SKIP = re.compile(r"(^|/)client/|^host/bisquit/foundation/devtour/|^host/bisquit/foundation/compat/jei/")
CLIENT = re.compile(r"net/minecraft/client/[\w/$]+|com/mojang/blaze3d/[\w/$]+|net/neoforged/neoforge/client/[\w/$]+|"
                    r"host/bisquit/foundation/(?:[\w$]+/)*client/[\w/$]+")

SETUP = "calls its client setup from register() behind FMLEnvironment.getDist().isClient"
HANDLER = "client-bound payload handler lambda; NeoForge only runs it on the client, and it is guarded by getDist().isClient"
CLIENT_MIXIN = "listed under \"client\" in foundation.mixins.json"

# class -> (why its client references never load on a dedicated server, the client classes it may name)
ALLOW = {
    "host/bisquit/foundation/beam/BeamFeature": (SETUP, {"BeamClient"}),
    "host/bisquit/foundation/boss/BossFeature": (SETUP, {"BossClient"}),
    "host/bisquit/foundation/crafting/CraftingFeature": (SETUP, {"CraftingClient"}),
    "host/bisquit/foundation/cutscene/CutsceneFeature": (HANDLER, {"CutsceneClient"}),
    "host/bisquit/foundation/creature/CreatureFeature": (SETUP, {"CreatureClient"}),
    "host/bisquit/foundation/display/DisplayFeature": (SETUP, {"DisplayClient"}),
    "host/bisquit/foundation/dungeon/DungeonFeature": (SETUP, {"DungeonClient"}),
    "host/bisquit/foundation/fixture/FixtureFeature": (SETUP, {"FixtureClient"}),
    "host/bisquit/foundation/fluid/FluidFeature": (SETUP, {"FluidClient", "FluidStorageClient"}),
    "host/bisquit/foundation/gadget/GadgetFeature": (SETUP, {"GadgetClient"}),
    "host/bisquit/foundation/gsmachine/GsMachineFeature": (SETUP, {"GsMachineClient"}),
    "host/bisquit/foundation/logistics/LogisticsFeature": (SETUP, {"LogisticsClient"}),
    "host/bisquit/foundation/machine/MachineFeature": (SETUP, {"MachineClient"}),
    "host/bisquit/foundation/map/MapFeature": (SETUP, {"MapClient"}),
    "host/bisquit/foundation/miner/MinerFeature": (SETUP, {"MinerClient"}),
    "host/bisquit/foundation/mob/MobFeature": (SETUP, {"MobClient"}),
    "host/bisquit/foundation/oxygen/OxygenFeature": (SETUP, {"OxygenClient"}),
    "host/bisquit/foundation/player/PlayerFeature": (SETUP, {"GearClient"}),
    "host/bisquit/foundation/power/PowerFeature": (SETUP, {"PowerClient"}),
    "host/bisquit/foundation/race/RaceFeature": (SETUP, {"RaceClient"}),
    "host/bisquit/foundation/refining/RefiningFeature": (SETUP, {"RefiningClient"}),
    "host/bisquit/foundation/rocket/RocketFeature": (SETUP, {"RocketClient"}),
    "host/bisquit/foundation/sky/SkyFeature": (SETUP, {"SkyClient"}),
    "host/bisquit/foundation/suit/SuitFeature": (SETUP, {"SuitClient"}),
    "host/bisquit/foundation/survival/SurvivalFeature": (SETUP, {"SurvivalHud"}),
    "host/bisquit/foundation/tool/ToolFeature": (SETUP, {"ToolClient", "ToolClientConfig"}),
    "host/bisquit/foundation/utility/UtilityFeature": (SETUP, {"UtilityClient"}),
    "host/bisquit/foundation/vehicle/VehicleFeature": (SETUP, {"VehicleClient"}),
    "host/bisquit/foundation/weather/WeatherFeature": (SETUP, {"ClientWeather"}),
    "host/bisquit/foundation/world/settlement/Settlements": (SETUP, {"SettlementClient"}),
    "host/bisquit/foundation/world/spawning/Spawning": (SETUP, {"MeteorClient"}),
    "host/bisquit/foundation/world/station/Stations": (SETUP, {"StationClient"}),
    "host/bisquit/foundation/world/travel/Travel": (SETUP, {"TravelClient"}),
    "host/bisquit/foundation/world/zerog/ZeroG": (SETUP, {"ZeroGClient"}),
    "host/bisquit/foundation/creature/CreatureNetwork": (HANDLER, {"CreatureClient"}),
    "host/bisquit/foundation/display/DisplayNetwork": (HANDLER, {"DisplayClient"}),
    "host/bisquit/foundation/map/MapNetwork": (HANDLER, {"MapClient"}),
    "host/bisquit/foundation/player/GearNetwork": (HANDLER, {"ClientGear"}),
    "host/bisquit/foundation/race/RaceNetwork": (HANDLER, {"RaceClient"}),
    "host/bisquit/foundation/suit/ScanResult$Companion": (HANDLER, {"SuitClient"}),
    "host/bisquit/foundation/tool/ToolNetworkKt": (HANDLER + " (bidirectional: checks the side first)", {"ToolClient"}),
    "host/bisquit/foundation/utility/UtilityNetwork": (HANDLER, {"PainterColors"}),
    "host/bisquit/foundation/weather/WeatherPayload$Companion": (HANDLER, {"ClientWeather"}),
    "host/bisquit/foundation/beam/BeamMachineBlock": ("animateTick spawns telepad particles behind dist.isClient", {"TelepadParticle", "TelepadParticle$Companion"}),
    "host/bisquit/foundation/display/DisplayBlockEntity": ("releases the screen texture on removal behind dist.isClient", {"DisplayClient"}),
    "host/bisquit/foundation/race/SpaceRaces": ("reads the client team cache for a client level behind dist.isClient", {"RaceClient"}),
    "host/bisquit/foundation/rocket/RocketEntity": ("client-side tick effects behind dist.isClient", {"RocketClient"}),
    "host/bisquit/foundation/player/test/GearRenderGameTests": ("game tests; NeoForge registers none in production", {"GearAppearanceKt", "SuitAppearance", "TankAppearance"}),
    "host/bisquit/foundation/mixin/CameraCryogenicMixin": (CLIENT_MIXIN, {"Camera", "CryogenicView", "CryogenicView$Shot"}),
    "host/bisquit/foundation/mixin/CapeLayerCryogenicMixin": (CLIENT_MIXIN,
        {"CapeLayer", "AbstractClientPlayer", "CryogenicView", "PoseStack", "MultiBufferSource"}),
    "host/bisquit/foundation/mixin/ClientLevelShadeMixin": (CLIENT_MIXIN, {"ClientLevel", "SideSunShading"}),
    "host/bisquit/foundation/mixin/ModelBlockRendererShadeMixin": (CLIENT_MIXIN, {"ModelBlockRenderer", "BakedQuad", "PoseStack", "PoseStack$Pose", "VertexConsumer", "SideSunShading"}),
    "host/bisquit/foundation/mixin/HumanoidModelFreefallMixin": (CLIENT_MIXIN, {"HumanoidModel", "ZeroGClient", "CryogenicView"}),
    "host/bisquit/foundation/mixin/LivingEntityRendererCryogenicMixin": (CLIENT_MIXIN,
        {"LivingEntityRenderer", "CryogenicView", "PoseStack", "MultiBufferSource"}),
    "host/bisquit/foundation/mixin/WorldOpenFlowsMixin": (CLIENT_MIXIN, {"WorldOpenFlows"}),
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
