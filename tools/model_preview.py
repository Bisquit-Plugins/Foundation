#!/usr/bin/env python3
"""Renders generated OBJ models to a PNG without starting the game, lit and filtered like the entity renderer.

One model gives a turnaround: front, right, back, from above and from below. The view from below draws the
`burn` group (the engine running); the others leave it out. Several models give a lineup at one scale.
A gray figure the size of a player stands beside each model, and `--seat` puts a magenta one inside it
where the rider stands, which shows only through glass and holes.

usage: tools/model_preview.py <name> [<name> ...] [--out file.png] [--scale pixels per block]
           [--views front,right,back,left,above,below] [--seat x,y,z] [--hitbox width,height] [--hide group,...]
           [--crop y0,y1]
Models are read from models/obj/<name>.obj and textures/model/<name>.png; the default output is build/preview/<name>.png.
"""
import argparse
import math
import os

from PIL import Image, ImageDraw

from modelkit import ROOT, add, dot, mul, norm, rot_x, rot_y

VIEWS = {"front": (0, 0), "right": (270, 0), "back": (180, 0), "left": (90, 0), "above": (325, 22), "below": (35, -38)}
LIGHTS = (norm((0.2, 1.0, -0.7)), norm((-0.2, 1.0, 0.7)))
BRIGHT = ("lights", "beacon", "burn")
SKY, GROUND = (118, 150, 190), (92, 96, 104)


def load(name):
    """Triangles of the model as (group, [(position, uv, normal) x3]) and its texture."""
    v, vt, vn, tris, group = [], [], [], [], "body"
    with open(os.path.join(ROOT, f"models/obj/{name}.obj")) as f:
        for line in f:
            part = line.split()
            if not part:
                continue
            if part[0] == "v":
                v.append(tuple(map(float, part[1:4])))
            elif part[0] == "vt":
                vt.append(tuple(map(float, part[1:3])))
            elif part[0] == "vn":
                vn.append(tuple(map(float, part[1:4])))
            elif part[0] in ("o", "g"):
                group = part[1]
            elif part[0] == "f":
                corners = []
                for ref in part[1:]:
                    i = [int(x) if x else 0 for x in (ref.split("/") + ["", ""])[:3]]
                    corners.append((v[i[0] - 1], vt[i[1] - 1] if i[1] else (0, 0), vn[i[2] - 1] if i[2] else (0, 1, 0)))
                for k in range(1, len(corners) - 1):
                    tris.append((group, [corners[0], corners[k], corners[k + 1]]))
    texture = Image.open(os.path.join(ROOT, f"textures/model/{name}.png")).convert("RGBA")
    return tris, texture


def figure(at, color):
    """A player-sized block figure standing at `at`: legs, body with arms, head."""
    tris = []
    for lo, hi in (((-0.25, 0, -0.125), (0.25, 0.75, 0.125)), ((-0.5, 0.75, -0.125), (0.5, 1.5, 0.125)),
                   ((-0.25, 1.5, -0.25), (0.25, 2.0, 0.25))):
        lo, hi = mul(lo, 0.9), mul(hi, 0.9)
        for axis in range(3):
            for value, sign in ((lo[axis], -1), (hi[axis], 1)):
                a, b = (axis + 1) % 3, (axis + 2) % 3
                quad = []
                for da, db in ((0, 0), (1, 0), (1, 1), (0, 1)):
                    p = [0, 0, 0]
                    p[axis], p[a], p[b] = value, (hi if da else lo)[a], (hi if db else lo)[b]
                    quad.append(add(tuple(p), at))
                n = tuple(sign if i == axis else 0 for i in range(3))
                tris.append((color, [(quad[0], None, n), (quad[1], None, n), (quad[2], None, n)]))
                tris.append((color, [(quad[0], None, n), (quad[2], None, n), (quad[3], None, n)]))
    return tris


def project(p, yaw, pitch):
    """Screen x to the right, y down and depth away from a camera that looks at azimuth `yaw` from `pitch` above."""
    q = rot_x(rot_y(p, math.radians(-yaw)), math.radians(-pitch))
    return -q[0], -q[1], q[2]


def render(tris, texture, yaw, pitch, scale, window, hidden, extras=()):
    """Draws into an RGB image of `window` (x0, y0, x1, y1 in projected blocks)."""
    x0, y0, x1, y1 = window
    width, height = max(1, math.ceil((x1 - x0) * scale)), max(1, math.ceil((y1 - y0) * scale))
    horizon = min(height, max(0, int((project((0, 0, 0), yaw, pitch)[1] - y0) * scale)))
    color = bytearray(bytes(SKY) * (width * horizon) + bytes(GROUND) * (width * (height - horizon)))
    depth = [1e9] * (width * height)
    tw, th = texture.size
    texels = list(texture.getdata())

    def fill(corners, sample, alpha_blend):
        pts = sorted(corners, key=lambda c: c[1])
        (ax, ay, *aa), (bx, by, *ba), (cx, cy, *ca) = pts
        if cy - ay < 1e-9:
            return
        for row in range(max(0, math.ceil(ay - 0.5)), min(height - 1, math.floor(cy - 0.5)) + 1):
            y = row + 0.5
            t = (y - ay) / (cy - ay)
            lx, la = ax + (cx - ax) * t, [p + (q - p) * t for p, q in zip(aa, ca)]
            if y < by:
                s = (y - ay) / (by - ay) if by > ay else 0.0
                rx, ra = ax + (bx - ax) * s, [p + (q - p) * s for p, q in zip(aa, ba)]
            else:
                s = (y - by) / (cy - by) if cy > by else 0.0
                rx, ra = bx + (cx - bx) * s, [p + (q - p) * s for p, q in zip(ba, ca)]
            if lx > rx:
                lx, rx, la, ra = rx, lx, ra, la
            span = rx - lx
            for col in range(max(0, math.ceil(lx - 0.5)), min(width - 1, math.floor(rx - 0.5)) + 1):
                f = (col + 0.5 - lx) / span if span > 1e-9 else 0.0
                z = la[0] + (ra[0] - la[0]) * f
                i = row * width + col
                if z >= depth[i]:
                    continue
                r, g, b, a = sample(la[1] + (ra[1] - la[1]) * f, la[2] + (ra[2] - la[2]) * f)
                if a < 26:
                    continue
                light = la[3] + (ra[3] - la[3]) * f
                j = i * 3
                if alpha_blend:
                    k = a / 255
                    color[j] = int(color[j] * (1 - k) + r * light * k)
                    color[j + 1] = int(color[j + 1] * (1 - k) + g * light * k)
                    color[j + 2] = int(color[j + 2] * (1 - k) + b * light * k)
                else:
                    depth[i] = z
                    color[j], color[j + 1], color[j + 2] = int(r * light), int(g * light), int(b * light)

    def textured(u, v):
        return texels[min(th - 1, max(0, int((1 - v) * th))) * tw + min(tw - 1, max(0, int(u * tw)))]

    def draw(group, corners, blend):
        solid = isinstance(group, tuple)
        out = []
        for p, uv, n in corners:
            sx, sy, z = project(p, yaw, pitch)
            light = 1.0 if group in BRIGHT else min(1.0, 0.4 + 0.6 * sum(max(0.0, dot(n, l)) for l in LIGHTS))
            out.append(((sx - x0) * scale, (sy - y0) * scale, z, *(uv or (0, 0)), light))
        fill(out, (lambda u, v: group + (255,)) if solid else textured, blend)

    everything = list(extras) + [t for t in tris if t[0] not in hidden]
    for group, corners in everything:
        if group != "glass":
            draw(group, corners, False)
    for group, corners in everything:
        if group == "glass":
            draw(group, corners, True)
    return Image.frombytes("RGB", (width, height), bytes(color))


def extent(tris, yaw, pitch):
    points = [project(p, yaw, pitch) for _, corners in tris for p, _, _ in corners]
    return (min(p[0] for p in points), min(p[1] for p in points), max(p[0] for p in points), max(p[1] for p in points))


def wire(image, corners, yaw, pitch, scale, window, color):
    """The edges of a box given by its (lo, hi) corners."""
    lo, hi = corners
    draw = ImageDraw.Draw(image)
    pts = {}
    for i in range(8):
        p = tuple((hi if i >> k & 1 else lo)[k] for k in range(3))
        sx, sy, _ = project(p, yaw, pitch)
        pts[i] = ((sx - window[0]) * scale, (sy - window[1]) * scale)
    for i in range(8):
        for k in range(3):
            if not i >> k & 1:
                draw.line([pts[i], pts[i | 1 << k]], fill=color)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("names", nargs="+")
    parser.add_argument("--out")
    parser.add_argument("--scale", type=float)
    parser.add_argument("--views")
    parser.add_argument("--seat")
    parser.add_argument("--hitbox")
    parser.add_argument("--hide", default="")
    parser.add_argument("--crop")
    args = parser.parse_args()
    lineup = len(args.names) > 1
    views = (args.views or ("above" if lineup else "front,right,back,above,below")).split(",")
    hidden = set(filter(None, args.hide.split(",")))
    models = [(name, *load(name)) for name in args.names]
    tallest = max(max(p[1] for _, corners in tris for p, _, _ in corners) for _, tris, _ in models)
    scale = args.scale or min(72.0, max(20.0, 640 / tallest))

    panels = []
    for name, tris, texture in models:
        reach = max(math.hypot(p[0], p[2]) for _, corners in tris for p, _, _ in corners)
        extras = figure((-(reach + 0.8), 0, 0), (150, 152, 158))
        if args.seat:
            extras += figure(tuple(map(float, args.seat.split(","))), (255, 0, 220))
        for view in views:
            yaw, pitch = VIEWS[view]
            off = hidden if view == "below" else hidden | {"burn"}
            scene = [t for t in tris if t[0] not in off] + extras
            x0, y0, x1, y1 = extent(scene, yaw, pitch)
            if args.crop:
                lo, hi = map(float, args.crop.split(","))
                y0, y1 = max(y0, -hi), min(y1, -lo)
            window = (x0 - 0.3, y0 - 0.3, x1 + 0.3, y1 + 0.3)
            image = render(tris, texture, yaw, pitch, scale, window, off, extras)
            if args.hitbox:
                w, h = map(float, args.hitbox.split(","))
                wire(image, ((-w / 2, 0, -w / 2), (w / 2, h, w / 2)), yaw, pitch, scale, window, (255, 230, 60))
            ImageDraw.Draw(image).text((4, 3), f"{name} {view}" if lineup else view, fill=(255, 255, 255))
            panels.append(image)

    gap = 6
    sheet = Image.new("RGB", (sum(p.width for p in panels) + gap * (len(panels) - 1), max(p.height for p in panels)), (30, 32, 36))
    x = 0
    for panel in panels:
        sheet.paste(panel, (x, sheet.height - panel.height))
        x += panel.width + gap
    out = args.out or os.path.join(os.path.dirname(os.path.abspath(__file__)), "../build/preview", ("lineup" if lineup else args.names[0]) + ".png")
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    sheet.save(out)
    print(os.path.abspath(out), f"{sheet.width}x{sheet.height}")


if __name__ == "__main__":
    main()
