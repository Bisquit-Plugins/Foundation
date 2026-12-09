#!/usr/bin/env python3
"""Writes a world clock and a day timeline for every body dimension that has a clock (`default_clock` in its
dimension type). The timeline is vanilla's Overworld day stretched to the body's `destination.day_length`, so the sun,
sky light, star brightness and daylight-driven gameplay follow the body's own day. Fog keeps its color at night,
as the space skies never darkened it. Run it again after changing a day length."""
import json

from assetlib import ROOT, VANILLA

DATA = ROOT / "src/main/resources/data/foundation"
VANILLA_DAY = VANILLA / "data/minecraft/timeline/day.json"
SKIPPED_TRACKS = {"minecraft:visual/fog_color"}
MARKERS = {"minecraft:wake_up_from_sleep": (0, False), "minecraft:day": (1000, True), "minecraft:noon": (6000, True),
           "minecraft:night": (13000, True), "minecraft:midnight": (18000, True)}


def timeline(body: str, day: dict, length: int) -> dict:
    scale = lambda ticks: round(ticks * length / 24000)
    markers = {}
    for marker, (ticks, shown) in MARKERS.items():
        markers[marker] = {"show_in_commands": True, "ticks": scale(ticks)} if shown else scale(ticks)
    tracks = {}
    for attribute, track in day["tracks"].items():
        if attribute in SKIPPED_TRACKS:
            continue
        tracks[attribute] = {**track, "keyframes": [{**k, "ticks": scale(k["ticks"])} for k in track["keyframes"]]}
    return {"clock": f"foundation:{body}", "period_ticks": length, "time_markers": markers, "tracks": tracks}


def main():
    day = json.loads(VANILLA_DAY.read_text())
    for path in sorted((DATA / "dimension_type").glob("*.json")):
        clock = json.loads(path.read_text()).get("default_clock", "")
        if not clock.startswith("foundation:"):
            continue
        body = clock.removeprefix("foundation:")
        length = json.loads((DATA / f"foundation/celestial_body/{body}.json").read_text())["destination"]["day_length"]
        for folder, content in (("world_clock", {}), ("timeline", timeline(body, day, length))):
            out = DATA / folder / f"{body}.json"
            out.parent.mkdir(exist_ok=True)
            out.write_text(json.dumps(content, indent=2) + "\n")


if __name__ == "__main__":
    main()
