"""Writes tools/tours/sky_<group>.txt: per world the sun at noon and dusk, each sky image where it stands highest,
the zenith at midnight and, where the sky draws the planet below, the view down and out from y 400.

usage: python3 tools/tours/sky_tour.py
"""
from pathlib import Path

# world: (sky image indices, images seen at night, planet below drawn, has ground)
WORLDS = {
    "moon": ([0], [], True, True),
    "mars": ([0, 1], [], True, True),
    "venus": ([], [], False, True),
    "mercury": ([0], [], True, True),
    "asteroids": ([0], [], False, False),
    "phobos": ([0, 1, 2], [0, 1], True, True),
    "ceres": ([1, 2, 3, 4], [], True, True),
    "io": ([0, 1, 2, 3], [], True, True),
    "europa": ([0, 1, 2, 3], [], True, True),
    "ganymede": ([0, 1, 2, 3], [], True, True),
    "callisto": ([0, 1, 2], [0, 1, 2], True, True),
    "enceladus": ([0, 1, 2], [], True, True),
    "titan": ([0], [], True, True),
    "miranda": ([0, 1], [], True, True),
    "triton": ([0], [], True, True),
    "pluto": ([0], [], True, True),
    "haumea": ([0], [0], True, True),
    "kuiper_belt": ([], [], False, False),
    "proxima_b": ([0, 1], [], True, True),
    "barnarda_c": ([0, 1], [], True, True),
    "barnarda_c1": ([0, 1], [], True, True),
    "tauceti_f": ([], [], True, True),
    "overworld_station": ([], [], False, False),
    "mars_station": ([0, 1, 2, 3], [0, 1, 2], False, False),
    "venus_station": ([], [], False, False),
    "overworld": ([], [], True, True),
}
GROUPS = {
    "inner": ["moon", "mars", "venus", "mercury", "asteroids"],
    "jupiter": ["phobos", "ceres", "io", "europa", "ganymede", "callisto"],
    "outer": ["enceladus", "titan", "miranda", "triton", "pluto", "haumea", "kuiper_belt"],
    "stars": ["proxima_b", "barnarda_c", "barnarda_c1", "tauceti_f"],
    "stations": ["overworld_station", "mars_station", "venus_station", "overworld"],
    "fog": ["mars", "venus", "titan", "tauceti_f", "venus_station", "overworld"],
}


def world(name):
    images, night, below, ground = WORLDS[name]
    dimension = f"minecraft:{name}" if name == "overworld" else f"bisquitspace:{name}"
    enter = f"station {name.removesuffix('_station')}" if name.endswith("_station") else f"server execute in {dimension} run tp @s 8 200 8 0 0"
    lines = [
        "server weather clear",
        enter,
        f"arrive {dimension}",
        "settle 300",
        "fly",
    ]
    if ground:
        lines += ["server execute as @s at @s positioned over motion_blocking run tp @s ~ ~4 ~", "wait 20"]
    shot = lambda tag: [f"wait 5", f"shot sky_{name}_{tag}"]
    lines += ["daytime 0", "wait 10", "aim sun", *shot("noon_sun")]
    lines += ["daytime .23", "wait 10", "aim sun", *shot("dusk_sun")]
    for i in images:
        lines += [f"seek {i}" + (" night" if i in night else ""), *shot(f"image{i}")]
    lines += ["daytime .5", "wait 10", "look 0 -90", *shot("midnight_up")]
    if name in ("overworld", "overworld_station"):
        lines += ["aim moon", *shot("midnight_moon")]
    if below:
        lines += ["server execute as @s at @s run tp @s ~ 400 ~", "daytime 0", "wait 20", "look 0 90", *shot("high_down"),
                  "look 0 10", *shot("high_out")]
    return lines


def main():
    here = Path(__file__).parent
    for group, names in GROUPS.items():
        lines = ["guiscale 4", "hud off", "server gamemode creative", "server gamerule doDaylightCycle false",
                 "server gamerule doWeatherCycle false", "wait 40", "close", "chat clear"]
        for name in names:
            lines += world(name)
        lines.append("quit")
        (here / f"sky_{group}.txt").write_text("\n".join(lines) + "\n")


main()
