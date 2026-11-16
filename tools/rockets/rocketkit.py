"""The rocket family's shared parts, paint and markings, on top of tools/modelkit.py.

Every rocket is one script in this directory that builds a `Rocket` and calls `finish`, which writes
models/obj/<name>.obj and .mtl, textures/model/<name>.png and the item models of that tier. A rocket stands on
y 0 around the vertical axis through the origin, front (hatch and window side) toward -z. Positions around the
hull are given as an azimuth in degrees: 0 is the front, 90 the side to the right of someone looking at the
front (-x), 180 the back.

RocketRenderer draws the OBJ groups: `body` as is with holes where the texture is transparent, `glass`
translucent, `lights` at full brightness, `beacon` at full brightness while it blinks, and `burn` at full
brightness while the engines run.

Paint is world-space: a hull material is `paint(base, layers...)`, and a layer colors texels by their height and
azimuth, so one material covers every section of a stack and markings land where the script says. A material
paints every surface that uses it, flat ones too, so parts that should not share markings get their own.
Layers stay crisp only where hull heights and marking edges sit on the texel grid, sixteenths of a block.
After changing a model, copy the numbers `finish` prints into RocketTier.kt.

What makes the rockets one family, whatever their shape:
- Only the palette below. The hull is WHITE (the tier 6 hull STEEL, the tier 5 tank FOAM), engine sections and
  structure DARK, mechanical detail METAL, and ORANGE is the one accent.
- An ORANGE `band` 0.2 to 0.3 high around the hull right under the nose, capsule or fairing.
- The tier `numeral` in DARK at azimuth 0 and 180 (scale 2, or 3 from tier 4 up) and the `emblem` at 90 and 270,
  at the same height, in the upper half.
- A black and white `checker` ring 0.3 high right above the engine section.
- Engines are `nozzle` bells, windows `porthole`s, and a `beacon` sits on the very top.
- Sixteen sides for the main hull, twelve for boosters and other secondary bodies, eight or fewer for thin parts.
- The front (azimuth 0) carries the hatch (`door`) and, on a crewed rocket, a porthole at the pilot's head.
- No logos, flags, names or lettering from the real world.

Every crewed tier also has a cargo-only twin, written by the same script run with `--cargo` (`CARGO` is then true)
into `<name>_cargo`. It keeps the tier's shape and paint and changes only what says "no crew": the ORANGE band under
the nose becomes YELLOW and BLACK `hazard` stripes (write that band as `accent`), every `porthole` is plated over,
glass is left out, and the `crate` placard sits where the pilot's porthole was.
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from modelkit import (ROOT, Model, add, azimuth_point, centroid, cross, dot, mix, mul, newell, norm, ring,  # noqa: E402
                      rot_x, rot_y, rot_z, shade, sub)

WHITE, ORANGE, DARK, METAL = (234, 233, 228), (231, 116, 36), (62, 64, 70), (168, 172, 178)
BLACK, RED, STEEL, FOAM, SOOT = (34, 34, 36), (196, 48, 36), (186, 190, 196), (204, 108, 48), (50, 48, 48)
YELLOW = (236, 178, 34)

CARGO = "--cargo" in sys.argv

ITEMS = {
    1: ["tier_1_rocket", "prefueled_tier_1_rocket"],
    2: ["tier_2_rocket", "tier_2_rocket_prefueled"],
    3: ["tier_3_rocket", "tier_3_rocket_prefueled"],
    **{tier: [f"rocket_tier_{tier}", f"rocket_tier_{tier}_prefueled"] for tier in (4, 5, 6)},
}

GLYPHS = {
    "1": ("..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."),
    "2": (".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"),
    "3": ("####.", "....#", "....#", ".###.", "....#", "....#", "####."),
    "4": ("...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."),
    "5": ("#####", "#....", "####.", "....#", "....#", "#...#", ".###."),
    "6": (".###.", "#....", "#....", "####.", "#...#", "#...#", ".###."),
}


CRATE = (
    "bbbbbbbbbbb",
    "byyyyyyyyyb",
    "bybbbbbbbyb",
    "bybb...bbyb",
    "byb.b.b.byb",
    "byb..b..byb",
    "byb.b.b.byb",
    "bybb...bbyb",
    "bybbbbbbbyb",
    "byyyyyyyyyb",
    "bbbbbbbbbbb",
)


def _emblem():
    """The family roundel: an orange planet with a dark ring passing in front of it."""
    rows = []
    for y in range(11):
        row = ""
        for x in range(15):
            dx, dy = x - 7, y - 5
            u, v = dx * 0.94 + dy * 0.34, -dx * 0.34 + dy * 0.94
            ring = abs(math.hypot(u / 6.6, v / 2.0) - 1) < 0.17
            disc = math.hypot(dx, dy) < 3.7
            row += "d" if ring and (v > 0 or not disc) else "o" if disc else "."
        rows.append(row)
    return tuple(rows)


EMBLEM = _emblem()


def wrap(degrees):
    """An azimuth difference in -180..180."""
    return (degrees + 180) % 360 - 180


class Texel:
    """What a layer knows about the texel it colors: the surface `s`, texel `x`, `y`, the model point `p`, and
    around the surface's own axis (the rocket's for flat faces) the azimuth `a`, radius `r` and height `h`."""
    __slots__ = ("s", "x", "y", "rng", "p", "a", "r", "h")

    def __init__(self, s, x, y, rng):
        self.s, self.x, self.y, self.rng = s, x, y, rng
        self.p = s.world(x, y)
        if self.p is None:
            self.a = self.r = self.h = None
        else:
            cx, cz = getattr(s, "axis", (0.0, 0.0))
            dx, dz = self.p[0] - cx, self.p[2] - cz
            self.a, self.r, self.h = math.degrees(math.atan2(-dx, -dz)) % 360, math.hypot(dx, dz), self.p[1]

    def arc(self, azimuth):
        """Blocks along the surface from `azimuth` to this texel, positive to the right."""
        return math.radians(wrap(self.a - azimuth)) * self.r


def paint(base, *layers, seams=1.0, sectors=4, soot=0.9, noise=5, outline=-30):
    """A material in `base` color with `layers` applied in order, then the family finish: panel seams every
    `seams` blocks of height and at `sectors` azimuths (offset so the front stays clean), soot fading out at
    height `soot`, pixel noise and a darker outline around flat faces. A layer is `layer(texel, color) -> color or None`."""
    def painter(s, x, y, rng):
        q = Texel(s, x, y, rng)
        c = base
        if q.p is not None:
            for layer in layers:
                c = layer(q, c) or c
            if len(c) == 4:
                return c
            d = s.density
            if seams and int(q.h * d) % max(1, int(seams * d)) == 0:
                c = shade(c, -22)
            if sectors and s.strip is not None and q.r * d > 4:
                step = 360 / sectors
                off = (q.a - step / 2) % step
                if math.radians(min(off, step - off)) * q.r * d < 0.5:
                    c = shade(c, -22)
            if soot and q.h < soot:
                c = mix(c, SOOT, (1 - q.h / soot) ** 1.5 * (0.5 + rng.random() * 0.25))
        c = shade(c, rng.randint(-noise, noise - 1))
        edge = s.strip is None and (x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1)
        return shade(c, outline) if edge and outline else c
    return painter


def band(y0, y1, color):
    """A ring of `color` around the hull between two heights."""
    return lambda q, c: color if y0 <= q.h < y1 else None


def roll(y0, y1, colors=(BLACK, WHITE), sectors=4, offset=0.0):
    """A roll pattern between two heights: `sectors` equal fields around the hull, cycling through `colors`."""
    return lambda q, c: colors[int((q.a - offset) % 360 // (360 / sectors)) % len(colors)] if y0 <= q.h < y1 else None


def checker(y0, y1, colors=(BLACK, WHITE), sectors=8, rows=2):
    """A checkered ring between two heights."""
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        return colors[(int(q.a % 360 // (360 / sectors)) + int((q.h - y0) / (y1 - y0) * rows)) % len(colors)]
    return layer


def stripe(azimuth, width, y0, y1, color):
    """A vertical stripe `width` blocks wide centered on `azimuth`, between two heights."""
    return lambda q, c: color if y0 <= q.h < y1 and abs(q.arc(azimuth)) < width / 2 else None


def stamp(bitmap, azimuth, y, colors, scale=1):
    """A bitmap (rows of characters) centered at `azimuth` and height `y`, `scale` texels per character.
    `colors` maps characters to colors; characters not in it stay unpainted."""
    rows, columns = len(bitmap), len(bitmap[0])

    def layer(q, c):
        d = q.s.density
        column = math.floor(q.arc(azimuth) * d / scale + columns / 2)
        row = math.floor((y - q.h) * d / scale + rows / 2)
        if 0 <= row < rows and 0 <= column < columns:
            return colors.get(bitmap[row][column])
        return None
    return layer


def numeral(tier, azimuth, y, color=DARK, scale=2):
    """The tier's number as the family writes it."""
    return stamp(GLYPHS[str(tier)], azimuth, y, {"#": color}, scale)


def emblem(azimuth, y, scale=1):
    """The family roundel."""
    return stamp(EMBLEM, azimuth, y, {"o": ORANGE, "d": DARK}, scale)


def door(azimuth, y0, y1, width, color=DARK):
    """The outline of a hatch with an orange handle."""
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        d = q.s.density
        across, px = abs(q.arc(azimuth)) * d, 1.0
        half = width / 2 * d
        if across > half:
            return None
        if across > half - px or (q.h - y0) * d < px or (y1 - q.h) * d <= px:
            return color
        if half - 4 < q.arc(azimuth) * d < half - 2 and abs(q.h - (y0 + y1) / 2) * d < 2:
            return ORANGE
        return None
    return layer


def hazard(y0, y1, width=2):
    """YELLOW and BLACK stripes slanting around the hull between two heights, `width` texels each."""
    def layer(q, c):
        if not y0 <= q.h < y1:
            return None
        d = q.s.density
        return YELLOW if (math.floor(q.arc(0) * d) + math.floor(q.h * d)) // width % 2 else BLACK
    return layer


def accent(y0, y1):
    """The family band under the nose: ORANGE, or `hazard` stripes on a cargo-only rocket."""
    return hazard(y0, y1) if CARGO else band(y0, y1, ORANGE)


def crate(azimuth, y, scale=1):
    """The cargo-only placard: a WHITE crate drawn in BLACK on a YELLOW square, 11 texels a side at `scale` 1.
    Being odd, it lands on whole texels only when its center is half a texel off the grid."""
    return stamp(CRATE, azimuth, y, {"b": BLACK, "y": YELLOW, ".": WHITE}, scale)


def beyond(radius, color):
    """Everything farther than `radius` from the axis, for fin and wing tips."""
    return lambda q, c: color if q.r > radius else None


def tiles(a0, a1, y0, y1):
    """Black heat shield tiles over the azimuths from `a0` clockwise to `a1`, between two heights."""
    def layer(q, c):
        if not y0 <= q.h < y1 or (q.a - a0) % 360 > (a1 - a0) % 360:
            return None
        d = q.s.density
        line = int(q.h * d) % 4 == 0 or int(q.arc(a0) * d) % 4 == 0
        return (52, 54, 60) if line else (30, 31, 35)
    return layer


def flat(base, border=None, noise=5):
    """One color with a darker border and pixel noise."""
    border = border or shade(base, -24)

    def painter(s, x, y, rng):
        edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
        return shade(border if edge else base, rng.randint(-noise, noise))
    return painter


def emissive(core, rim):
    def painter(s, x, y, rng):
        edge = x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1
        return rim if edge and s.w > 2 and s.h > 2 else core
    return painter


def _radius(s, x, y):
    return math.hypot(x - (s.w - 1) / 2, y - (s.h - 1) / 2) / (min(s.w, s.h) / 2)


def _glass(s, x, y, rng):
    if _radius(s, x, y) > 0.86:
        return shade(METAL, -30)
    c = mix((120, 190, 230), (30, 70, 120), y / max(1, s.h))
    streak = (x + y) % 9
    if streak < 2:
        c = mix(c, (225, 240, 250), 0.35)
    return c + (150,)


def _nozzle(s, x, y, rng):
    if y >= s.h - 1:
        return shade(METAL, rng.randint(-4, 4))
    c = (58, 60, 66) if y % 3 == 0 else (84, 86, 94)
    return shade(mix(c, (150, 92, 58), max(0.0, y / s.h - 0.45) * 0.9), rng.randint(-4, 4))


def _burn(s, x, y, rng):
    r = _radius(s, x, y)
    return mix((255, 252, 226), (255, 150, 40), min(1.0, r * 1.15)) if r < 0.8 else mix((255, 150, 40), (214, 74, 20), min(1.0, (r - 0.8) * 5))


def _hazard(s, x, y, rng):
    return shade((236, 178, 34) if (x + y) % 8 < 4 else BLACK, rng.randint(-4, 4))


def _grid(s, x, y, rng):
    if x == 0 or y == 0 or x == s.w - 1 or y == s.h - 1:
        return shade(DARK, rng.randint(-4, 4))
    return shade((104, 108, 116), rng.randint(-4, 4)) if x % 3 == 0 or y % 3 == 0 else (0, 0, 0, 0)


def _plate(p, at, radius, distance, rng):
    """A texel of the bolted cover over a plated porthole: a dark rim, four bolts and the sheet."""
    if distance > radius + 0.05:
        return shade(METAL, -34)
    if distance > radius - 0.02:
        return shade(METAL, -12 + rng.randint(-3, 3))
    across, up = math.hypot(p[0] - at[0], p[2] - at[2]), p[1] - at[1]
    if abs(distance - radius * 0.68) < 0.035 and min(across, abs(up)) < 0.035:
        return shade(DARK, rng.randint(-4, 4))
    return shade(mix(WHITE, METAL, 0.55), rng.randint(-4, 4))


def _brushed(q, c):
    """Stainless sheet: columns of slightly different sheen."""
    return shade(c, (int(q.a * q.r * 0.9) * 37 % 9) - 4)


FAMILY = {
    "hull": paint(WHITE),
    "accent": paint(ORANGE),
    "fin": paint(WHITE, seams=0, sectors=0),
    "black": paint(BLACK, seams=0, sectors=0),
    "steel": paint(STEEL, _brushed, seams=0.5, sectors=8),
    "foam": paint(FOAM, seams=0, sectors=0, noise=9),
    "tiles": paint(BLACK, tiles(0, 359.9, -100, 100), seams=0, sectors=0, soot=0),
    "dark": flat(DARK),
    "metal": flat(METAL),
    "nozzle": _nozzle,
    "burn": _burn,
    "glass": _glass,
    "hazard": _hazard,
    "grid": _grid,
    "beacon": emissive((255, 64, 44), (176, 30, 22)),
    "light": emissive((255, 250, 226), (200, 196, 176)),
}


def radial(azimuth, center=(0.0, 0.0)):
    """A place function for `Model.extrude` and `placed_box`: local x points away from the axis at `azimuth`,
    y up and z along the hull."""
    out = sub(azimuth_point(azimuth, 1, 0), (0, 0, 0))
    along = cross((0, 1, 0), out)
    return lambda p: add((center[0], 0, center[1]), add(add(mul(out, p[0]), (0, p[1], 0)), mul(along, p[2])))


def ogive(base, tip, radius, steps=5, blunt=0.0):
    """Profile points of a nose cone from `radius` at height `base` to `blunt` at `tip`, for `Model.revolve`."""
    return [(base + (tip - base) * k / steps, blunt + (radius - blunt) * math.sqrt(max(0.0, 1 - (k / steps) ** 2)) ** 1.3)
            for k in range(steps + 1)]


def hull_at(profile, y):
    """Radius of a revolve profile at height `y` and the outward normal there as (radial, vertical)."""
    for (y0, r0), (y1, r1) in zip(profile, profile[1:]):
        if y0 <= y <= y1 and y1 > y0:
            slant = math.hypot(y1 - y0, r1 - r0)
            return r0 + (r1 - r0) * (y - y0) / (y1 - y0), ((y1 - y0) / slant, (r0 - r1) / slant)
    raise ValueError(f"height {y} is outside the profile")


class Rocket(Model):
    """A rocket of `tier` (1 to 6) named `name`, the base name of its files."""

    def __init__(self, name, tier, atlas=512):
        self.cargo = CARGO
        super().__init__(name + "_cargo" if self.cargo else name, f"tools/rockets/{name}.py", atlas)
        self.tier = tier
        self.materials = dict(FAMILY)
        self.holes = []
        self.plates = []
        self.nozzles = []

    def body(self, profile, material="hull", n=16, center=(0.0, 0.0), caps=(None, None), group="body"):
        """A hull section: `Model.revolve` with the family's sixteen sides."""
        return self.revolve(group, profile, material, n, center, caps)

    def nozzle(self, x, z, top, exit, throat, mouth, n=12, flame=True):
        """An engine bell around the vertical through (x, z), from radius `throat` at height `top` down to `mouth`
        at `exit`. Its inside glows in the `burn` group while the engines run. With `flame` the game's exhaust
        flames come out of it; a cluster of many small bells turns that off and calls `flame` once instead."""
        length = top - exit
        profile = [(exit + length * (1 - t), throat + (mouth - throat) * math.sqrt(t)) for t in (1.0, 0.55, 0.2, 0.0)]
        self.revolve("body", profile, "nozzle", n, (x, z))
        self.face("body", "dark", [azimuth_point(-360 * k / n, throat, top, (x, z)) for k in range(n)])
        y = exit + length * 0.3
        glow = [azimuth_point(-360 * k / n, throat + (mouth - throat) * math.sqrt(0.7) - 0.01, y, (x, z)) for k in range(n)]
        self.face("burn", "burn", glow, right=(1, 0, 0), up=(0, 0, 1))
        if flame:
            self.flame(x, exit, z, mouth)

    def flame(self, x, y, z, radius):
        """Where the game puts an exhaust flame: the middle of an engine's or a cluster's mouth and its radius."""
        self.nozzles.append((x, y, z, radius))

    def fins(self, outline, azimuths, thickness=0.08, material="fin", center=(0.0, 0.0)):
        """Flat fins standing out from the axis at each azimuth; `outline` lists convex (distance from the axis,
        height) points."""
        for a in azimuths:
            self.extrude("body", outline, thickness, radial(a, center), material)

    def porthole(self, azimuth, y, radius, profile, center=(0.0, 0.0)):
        """A round window through the hull section `profile` (as given to `body`): a hole with a metal rim and a
        pane of glass behind it, or on a cargo-only rocket a bolted cover plate in its place."""
        r, (nr, ny) = hull_at(profile, y)
        if self.cargo:
            self.plates.append((azimuth_point(azimuth, r, y, center), radius))
            return
        out = sub(azimuth_point(azimuth, 1, 0), (0, 0, 0))
        normal = norm(add(mul(out, nr), (0, ny, 0)))
        at = azimuth_point(azimuth, r, y, center)
        self.holes.append((at, radius))
        along = cross((0, 1, 0), out)
        up = cross(normal, along)
        inset = r - math.sqrt(max(0.0, r * r - radius * radius)) + 0.02
        middle = sub(at, mul(normal, inset))
        pane = [add(middle, add(mul(along, math.cos(2 * math.pi * k / 12) * (radius + 0.08)),
                                mul(up, math.sin(2 * math.pi * k / 12) * (radius + 0.08)))) for k in range(12)]
        self.face("glass", "glass", pane, sub(middle, normal))

    def tower(self, base, height, radius, legs=4):
        """A launch escape tower on top of a capsule: lattice legs from `radius` at height `base` up to a motor
        with an orange collar and a spike."""
        neck = base + height * 0.45
        for k in range(legs):
            a = 45 + 360 * k / legs
            self.tube("body", azimuth_point(a, radius, base), azimuth_point(a, 0.07, neck), 0.025, "dark", 4)
            self.tube("body", azimuth_point(a, radius * 0.55, base + height * 0.22),
                      azimuth_point(a + 360 / legs, radius * 0.55, base + height * 0.22), 0.02, "dark", 4)
        self.revolve("body", [(neck - 0.06, 0.13), (neck, 0.09), (neck + height * 0.08, 0.09)], "dark", 8)
        self.revolve("body", [(neck + height * 0.08, 0.09), (neck + height * 0.16, 0.09)], "accent", 8)
        self.revolve("body", [(neck + height * 0.16, 0.09), (base + height * 0.8, 0.09), (base + height, 0.02)], "hull", 8)

    def beacon(self, at, size=0.1):
        """The blinking red lamp every rocket carries at its top."""
        h = size / 2
        self.box("beacon", sub(at, (h, h, h)), add(at, (h, h, h)), "beacon")

    def _holed(self, painter):
        def painted(s, x, y, rng):
            p = s.world(x, y)
            if p is not None:
                for at, radius in self.holes:
                    distance = math.dist(p, at)
                    if distance < radius:
                        return (0, 0, 0, 0)
                    if distance < radius + 0.1:
                        return shade(METAL, -34 if distance > radius + 0.05 else rng.randint(-4, 4))
                for at, radius in self.plates:
                    distance = math.dist(p, at)
                    if distance < radius + 0.1:
                        return _plate(p, at, radius, distance, rng)
            return painter(s, x, y, rng)
        return painted

    def finish(self, seat, hitbox):
        """Packs, paints and writes the model and its item models. `seat` is where the pilot's feet stand
        (x, y, z), dropped on a cargo-only rocket, and `hitbox` the entity's (width, height)."""
        groups = {s.group for s in self.surfaces}
        assert not (self.cargo and "glass" in groups), "a cargo-only rocket has no windows"
        assert {"body", "burn", "beacon"} <= groups <= {"body", "burn", "beacon", "glass", "lights"}, groups
        assert 1 <= len(self.nozzles) <= 7, "a rocket has one to seven exhaust flames"
        lo, hi = self.bounds(("body",))
        assert -0.01 < lo[1] < 0.05, f"the rocket must stand on y 0, its lowest point is {lo[1]:.3f}"
        self.pack()
        self.paint({name: painter if name in ("glass", "burn", "beacon", "light") else self._holed(painter)
                    for name, painter in self.materials.items()})
        self.write()

        length = hi[1] - lo[1]
        shown = [g for g in groups if g != "burn"]
        item = {
            "loader": "neoforge:obj",
            "model": f"foundation:models/obj/{self.name}.obj",
            "flip_v": True,
            "automatic_culling": False,
            "gui_light": "front",
            "textures": {"particle": f"foundation:model/{self.name}"},
            "visibility": {"burn": False},
            "display": {
                "gui": self.display(shown, _euler(-45, 20, 215), 1.2 / length),
                "ground": self.display(shown, (0, 0, 0), 0.8 / length, (0, 2, 0)),
                "fixed": self.display(shown, _euler(45, 0, 180), 1.25 / length),
                "firstperson_righthand": self.display(shown, (0, 200, 0), 0.5 / length, (0, 4.5, 0)),
                "firstperson_lefthand": self.display(shown, (0, 200, 0), 0.5 / length, (0, 4.5, 0)),
                "thirdperson_righthand": self.display(shown, (0, 180, 0), 0.9 / length, (0, 4, 0)),
                "thirdperson_lefthand": self.display(shown, (0, 180, 0), 0.9 / length, (0, 4, 0)),
            },
        }
        if self.cargo:
            seat = None
        for name in [f"tier_{self.tier}_cargo_rocket"] if self.cargo else ITEMS[self.tier]:
            with open(os.path.join(ROOT, f"models/item/{name}.json"), "w") as f:
                json.dump(item, f, indent=2)
                f.write("\n")

        spec = {"model": self.name, "width": hitbox[0], "height": hitbox[1], "seat": seat,
                "nozzles": [[round(v, 3) for v in nozzle] for nozzle in self.nozzles],
                "bounds": [[round(v, 2) for v in lo], [round(v, 2) for v in hi]]}
        print(json.dumps(spec))
        used = max(s.rect[1] + s.h for s in self.surfaces) / self.atlas
        faces = sum(len(s.polys) for s in self.surfaces)
        print(f"{faces} faces, {self.vertices} vertices, {used:.0%} of the atlas height used")
        preview = f"python3 tools/model_preview.py {self.name} --hitbox {hitbox[0]},{hitbox[1]}"
        print("preview: " + preview + (f" --seat {seat[0]},{seat[1]},{seat[2]}" if seat else ""))


def _euler(lean, pitch, yaw):
    """XYZ display rotation of a rocket turned by `yaw`, tipped by `pitch` toward the viewer and then leaned by
    `lean` degrees in the plane of the screen."""
    def rot(axis, degrees):
        c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
        i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[axis]
        m = [[float(a == b) for b in range(3)] for a in range(3)]
        m[i][i], m[i][j], m[j][i], m[j][j] = c, -s, s, c
        return m

    def times(a, b):
        return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]

    m = times(times(rot("z", lean), rot("x", pitch)), rot("y", yaw))
    y = math.asin(max(-1.0, min(1.0, m[0][2])))
    x = math.atan2(-m[1][2], m[2][2])
    z = math.atan2(-m[0][1], m[0][0])
    return tuple(round(math.degrees(v), 3) for v in (x, y, z))
