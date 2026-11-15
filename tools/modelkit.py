"""Builds a textured OBJ model from code. Shared by tools/rover_model.py and tools/rockets/*.py.

A model is in entity space: one unit is one block, the ground is y 0, the front is -z and the right is +x.
Geometry is added as surfaces: polygons that share one rectangle of the texture. Planar surfaces are mapped by
projection and strips (cylinder and revolve sides) by an explicit u around and v along, both at `density` texels
per block, so every face keeps the world's pixel size. The texture is then painted per surface by a material's
painter, `painter(surface, x, y, rng) -> (r, g, b) or (r, g, b, a)`, which can ask `surface.world(x, y)` for the
point in the model that a texel covers.
"""
import math
import os
import random
import struct
import zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/assets/foundation")


def add(a, b): return tuple(x + y for x, y in zip(a, b))
def sub(a, b): return tuple(x - y for x, y in zip(a, b))
def mul(a, s): return tuple(x * s for x in a)
def dot(a, b): return sum(x * y for x, y in zip(a, b))
def cross(a, b): return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
def norm(a):
    length = math.sqrt(dot(a, a)) or 1.0
    return mul(a, 1 / length)


def newell(points):
    n = [0.0, 0.0, 0.0]
    for i, p in enumerate(points):
        q = points[(i + 1) % len(points)]
        n[0] += (p[1] - q[1]) * (p[2] + q[2])
        n[1] += (p[2] - q[2]) * (p[0] + q[0])
        n[2] += (p[0] - q[0]) * (p[1] + q[1])
    return norm(tuple(n))


def centroid(points): return mul(tuple(map(sum, zip(*points))), 1 / len(points))


def rot_x(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0], p[1] * c - p[2] * s, p[1] * s + p[2] * c)


def rot_y(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0] * c + p[2] * s, p[1], -p[0] * s + p[2] * c)


def rot_z(p, a):
    c, s = math.cos(a), math.sin(a)
    return (p[0] * c - p[1] * s, p[0] * s + p[1] * c, p[2])


def mix(a, b, t): return tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))
def shade(c, d): return tuple(max(0, min(255, int(x + d))) for x in c)


def ring(center, radius, n, axis, phase=0.0):
    """Points of a regular n-gon around `axis` ("x", "y" or "z"), counter-clockwise seen from +axis."""
    points = []
    for k in range(n):
        a = phase + 2 * math.pi * k / n
        c, s = math.cos(a) * radius, math.sin(a) * radius
        offset = {"x": (0, c, s), "y": (s, 0, c), "z": (c, s, 0)}[axis]
        points.append(add(center, offset))
    return points


def clip(points, axis, value, keep_above):
    """Sutherland-Hodgman clip of a convex polygon against one axis-aligned plane."""
    out = []
    inside = (lambda p: p[axis] >= value) if keep_above else (lambda p: p[axis] <= value)
    for i, p in enumerate(points):
        q = points[(i + 1) % len(points)]
        if inside(p):
            out.append(p)
        if inside(p) != inside(q):
            t = (value - p[axis]) / (q[axis] - p[axis])
            out.append(add(p, mul(sub(q, p), t)))
    return out


def azimuth_point(a, r, y, center=(0.0, 0.0)):
    """The point `r` out from the vertical axis through `center` (x, z) at azimuth `a` degrees and height `y`.
    Azimuth 0 is the front (-z) and grows to the right of someone looking at the front: 90 is -x, 180 the back."""
    t = math.radians(a)
    return (center[0] - math.sin(t) * r, y, center[1] - math.cos(t) * r)


class Surface:
    """Polygons sharing one texture rectangle, mapped by planar projection or, for strips, by an explicit u."""

    def __init__(self, density, group, material, polys, right=None, up=None, strip=None, normals=None):
        self.density, self.group, self.material, self.polys = density, group, material, polys
        self.normals = normals
        self.strip = strip
        self.frame = None
        if strip is None:
            n = newell(polys[0])
            if right is None:
                up = norm((0, 0, -1) if abs(n[1]) > 0.9 else sub((0, 1, 0), mul(n, n[1])))
                right = cross(up, n)
            self.right, self.up, self.n = right, up, n
            us = [dot(p, right) for poly in polys for p in poly]
            ts = [dot(p, up) for poly in polys for p in poly]
            self.u0, self.t1 = min(us), max(ts)
            self.plane = dot(polys[0][0], n)
            self.w = max(1, math.ceil((max(us) - self.u0) * density - 1e-6))
            self.h = max(1, math.ceil((self.t1 - min(ts)) * density - 1e-6))
        else:
            length, width = strip
            self.w, self.h = max(1, math.ceil(length * density - 1e-6)), max(1, math.ceil(width * density - 1e-6))

    def texel(self, p, uv=None):
        if self.strip is not None:
            return uv[0] * self.w, uv[1] * self.h
        return (dot(p, self.right) - self.u0) * self.density, (self.t1 - dot(p, self.up)) * self.density

    def world(self, x, y):
        """The model point under texel (x, y); None for a strip without a frame."""
        if self.strip is not None:
            return self.frame((x + 0.5) / self.w, (y + 0.5) / self.h) if self.frame else None
        u, t = self.u0 + (x + 0.5) / self.density, self.t1 - (y + 0.5) / self.density
        return add(add(mul(self.right, u), mul(self.up, t)), mul(self.n, self.plane))


class Model:
    """Collects surfaces, packs them into a square atlas, paints it and writes the OBJ, MTL and PNG."""

    def __init__(self, name, generator, atlas=512, density=16, material=None):
        self.name, self.generator, self.atlas, self.density = name, generator, atlas, density
        self.material = material or name
        self.surfaces = []
        self.pixels = None
        self.vertices = 0

    def surface(self, group, material, polys, **kw):
        s = Surface(self.density, group, material, polys, **kw)
        self.surfaces.append(s)
        return s

    def face(self, group, material, points, center=None, **kw):
        """One convex polygon; with a center inside the solid it is turned to face outward."""
        if center is not None and dot(newell(points), sub(centroid(points), center)) < 0:
            points = points[::-1]
        return self.surface(group, material, [points], **kw)

    def solid(self, group, sections, materials, caps=(None, None)):
        """Loft between equal-length point rings: one face per edge, with optional end caps."""
        center = centroid([p for ring in sections for p in ring])
        for a, b in zip(sections, sections[1:]):
            for i in range(len(a)):
                j = (i + 1) % len(a)
                material = materials[i] if isinstance(materials, (list, tuple)) else materials
                if material:
                    self.face(group, material, [a[i], a[j], b[j], b[i]], center)
        for points, material in zip((sections[0], sections[-1]), caps):
            if material:
                self.face(group, material, list(points), center)

    def box(self, group, lo, hi, material, sides=None):
        """Axis-aligned box; `sides` maps "+x", "-y"... to materials that differ from `material` (None omits a side)."""
        sides = sides or {}
        x0, y0, z0 = lo
        x1, y1, z1 = hi
        c = mul(add(lo, hi), 0.5)
        quads = {
            "+x": [(x1, y0, z0), (x1, y1, z0), (x1, y1, z1), (x1, y0, z1)],
            "-x": [(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)],
            "+y": [(x0, y1, z0), (x0, y1, z1), (x1, y1, z1), (x1, y1, z0)],
            "-y": [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)],
            "+z": [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)],
            "-z": [(x0, y0, z0), (x0, y1, z0), (x1, y1, z0), (x1, y0, z0)],
        }
        for key, quad in quads.items():
            side = sides.get(key, material)
            if side:
                self.face(group, side, quad, c)

    def placed_box(self, group, lo, hi, material, place, sides=None):
        """A box built at the origin and moved by `place`, a function of a point. Its faces keep pointing outward
        when `place` mirrors."""
        start = len(self.surfaces)
        self.box(group, lo, hi, material, sides)
        center = place(mul(add(lo, hi), 0.5))
        placed = [(s.material, [place(p) for p in s.polys[0]]) for s in self.surfaces[start:]]
        self.surfaces[start:] = [
            Surface(self.density, group, material, [points if dot(newell(points), sub(centroid(points), center)) >= 0 else points[::-1]])
            for material, points in placed]

    def cylinder(self, group, center, radius, length, axis, n, side, caps, smooth=False):
        """A cylinder along `axis` starting at `center`; the side is one strip around it."""
        step = {"x": (length, 0, 0), "y": (0, length, 0), "z": (0, 0, length)}[axis]
        a, b = ring(center, radius, n, axis), ring(add(center, step), radius, n, axis)
        middle = add(center, mul(step, 0.5))
        polys, uvs, normals = [], [], []
        for k in range(n):
            j = (k + 1) % n
            quad = [a[k], a[j], b[j], b[k]]
            if dot(newell(quad), sub(centroid(quad), middle)) < 0:
                quad, order = quad[::-1], [(k + 1, 1), (k, 1), (k, 0), (k + 1, 0)]
            else:
                order = [(k, 0), (k + 1, 0), (k + 1, 1), (k, 1)]
            polys.append(quad)
            uvs.append([(i / n, t) for i, t in order])
            normals.append([norm(sub(p, add(center, mul(norm(step), dot(sub(p, center), norm(step)))))) for p in quad])
        surface = self.surface(group, side, polys, strip=(2 * math.pi * radius, length), normals=normals if smooth else None)
        surface.uvs = uvs
        for points, material in zip((a, b), caps):
            if material:
                self.face(group, material, list(points), middle)

    def revolve(self, group, profile, material, n=16, center=(0.0, 0.0), caps=(None, None), smooth=True, inside=False):
        """A body of revolution around the vertical axis through `center` (x, z). `profile` lists (y, radius) from
        the bottom up; each step becomes one strip, painted upright with its seam at the back. `material` is one
        name or one per step (None leaves a step open); `caps` close the bottom and the top. `inside` turns the
        strips to face the axis, for the inner wall of a nozzle or a tank."""
        materials = material if isinstance(material, (list, tuple)) else [material] * (len(profile) - 1)
        made = []
        for ((y0, r0), (y1, r1)), mat in zip(zip(profile, profile[1:]), materials):
            slant = math.hypot(y1 - y0, r1 - r0)
            if not mat or slant < 1e-9:
                continue
            # Outward normal of the cone: radial part and the slope's vertical part.
            nr, ny = (y1 - y0) / slant, (r0 - r1) / slant
            if inside:
                nr, ny = -nr, -ny

            def point(u, t, y0=y0, r0=r0, y1=y1, r1=r1):
                return azimuth_point(180 + 360 * u, r1 + (r0 - r1) * t, y1 + (y0 - y1) * t, center)

            polys, uvs, normals = [], [], []
            for k in range(n):
                u0, u1 = k / n, (k + 1) / n
                corners = [(u0, 1), (u1, 1), (u1, 0), (u0, 0)]
                if inside:
                    corners = corners[::-1]
                if r1 == 0:
                    corners = [c for c in corners if c != (u1, 0)]
                if r0 == 0:
                    corners = [c for c in corners if c != (u1, 1)]
                polys.append([point(u, t) for u, t in corners])
                uvs.append(corners)
                normals.append([norm(add(mul(sub(azimuth_point(180 + 360 * u, 1, 0), (0, 0, 0)), nr), (0, ny, 0)))
                                for u, t in corners])
            s = self.surface(group, mat, polys, strip=(2 * math.pi * max(r0, r1), slant), normals=normals if smooth else None)
            s.uvs, s.frame, s.axis = uvs, point, center
            made.append(s)
        (y0, r0), (y1, r1) = profile[0], profile[-1]
        for y, r, cap, down in ((y0, r0, caps[0], True), (y1, r1, caps[1], False)):
            if cap and r > 0:
                points = [azimuth_point(360 * k / n, r, y, center) for k in range(n)]
                self.face(group, cap, points[::-1] if down != inside else points)
        return made

    def tube(self, group, a, b, radius, material, n=6, caps=(None, None)):
        """A straight rod of `n` sides between two points, for struts, legs and pipes."""
        axis = norm(sub(b, a))
        side = norm(cross(axis, (0, 1, 0) if abs(axis[1]) < 0.9 else (1, 0, 0)))
        other = cross(axis, side)
        rings = [[add(p, add(mul(side, math.cos(2 * math.pi * k / n) * radius), mul(other, math.sin(2 * math.pi * k / n) * radius)))
                  for k in range(n)] for p in (a, b)]
        self.solid(group, rings, material, caps)

    def extrude(self, group, outline, thickness, place, material, edge=None):
        """A plate: the convex `outline` of (x, y) points, `thickness` deep around local z 0, moved by `place`.
        `edge` paints the rim when it differs from the two faces."""
        front = [place((x, y, -thickness / 2)) for x, y in outline]
        back = [place((x, y, thickness / 2)) for x, y in outline]
        center = centroid(front + back)
        self.face(group, material, front, center)
        self.face(group, material, back, center)
        for i in range(len(outline)):
            j = (i + 1) % len(outline)
            self.face(group, edge or material, [front[i], front[j], back[j], back[i]], center)

    def copy(self, source, target, places):
        """Copies the `source` group into `target` once per place function, sharing the source's texture."""
        for s in [s for s in self.surfaces if s.group == source]:
            for place in places:
                c = Surface(self.density, target, s.material, [[place(p) for p in poly] for poly in s.polys],
                            strip=s.strip, normals=None)
                if s.strip is not None:
                    c.uvs = s.uvs
                else:
                    c.right, c.up = norm(sub(place(s.right), place((0, 0, 0)))), norm(sub(place(s.up), place((0, 0, 0))))
                    c.n = cross(c.right, c.up)
                    c.u0 = min(dot(p, c.right) for poly in c.polys for p in poly)
                    c.t1 = max(dot(p, c.up) for poly in c.polys for p in poly)
                    c.plane = dot(c.polys[0][0], c.n)
                c.shared = s
                self.surfaces.append(c)

    def pack(self, pad=1):
        """Shelves of rectangles, tallest first; copies reuse their source's rectangle."""
        self.pad = pad
        x = y = shelf = 0
        for s in sorted([s for s in self.surfaces if not hasattr(s, "shared")], key=lambda s: -s.h):
            if x + s.w + 2 * pad > self.atlas:
                x, y, shelf = 0, y + shelf, 0
            s.rect = (x + pad, y + pad)
            x += s.w + 2 * pad
            shelf = max(shelf, s.h + 2 * pad)
            assert y + shelf <= self.atlas, f"atlas full: raise atlas above {self.atlas} or shrink surfaces"
        for s in self.surfaces:
            if hasattr(s, "shared"):
                s.rect = s.shared.rect

    def paint(self, materials):
        pad = self.pad
        self.pixels = [[(0, 0, 0, 0)] * self.atlas for _ in range(self.atlas)]
        for i, s in enumerate(s for s in self.surfaces if not hasattr(s, "shared")):
            rng = random.Random(i * 7919 + s.w * 31 + s.h)
            painter = materials[s.material]
            rx, ry = s.rect
            for yy in range(-pad, s.h + pad):
                for xx in range(-pad, s.w + pad):
                    c = painter(s, min(max(xx, 0), s.w - 1), min(max(yy, 0), s.h - 1), rng)
                    self.pixels[ry + yy][rx + xx] = c if len(c) == 4 else c + (255,)

    def write(self):
        """Writes textures/model/<name>.png and models/obj/<name>.obj and .mtl."""
        atlas = self.atlas
        raw = b"".join(b"\0" + bytes(v for px in row for v in px) for row in self.pixels)

        def chunk(kind, data):
            return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

        with open(os.path.join(ROOT, f"textures/model/{self.name}.png"), "wb") as f:
            f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", atlas, atlas, 8, 6, 0, 0, 0))
                    + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

        # Triangles and quads only, since the loader reads at most four corners per face.
        lines = [f"# Generated by {self.generator}", f"mtllib {self.name}.mtl"]
        v_count = vt_count = vn_count = 0
        for group in dict.fromkeys(s.group for s in self.surfaces):
            lines += [f"o {group}", f"usemtl {self.material}"]
            for s in (s for s in self.surfaces if s.group == group):
                rx, ry = s.rect
                for k, poly in enumerate(s.polys):
                    if s.strip is not None:
                        uv = [s.texel(p, t) for p, t in zip(poly, s.uvs[k])]
                    else:
                        uv = [s.texel(p) for p in poly]
                    normals = s.normals[k] if s.normals else [newell(poly)] * len(poly)
                    base = (v_count, vt_count, vn_count)
                    for p, (tx, ty), n in zip(poly, uv, normals):
                        tx = min(max(tx, 0), s.w)
                        ty = min(max(ty, 0), s.h)
                        lines.append("v %.5f %.5f %.5f" % p)
                        lines.append("vt %.6f %.6f" % ((rx + tx) / atlas, 1 - (ry + ty) / atlas))
                        lines.append("vn %.4f %.4f %.4f" % n)
                    v_count, vt_count, vn_count = v_count + len(poly), vt_count + len(poly), vn_count + len(poly)
                    idx = list(range(len(poly)))
                    tris = [idx] if len(poly) <= 4 else [[0, i, i + 1] for i in range(1, len(poly) - 1)]
                    for t in tris:
                        lines.append("f " + " ".join(f"{base[0] + i + 1}/{base[1] + i + 1}/{base[2] + i + 1}" for i in t))
        self.vertices = v_count
        with open(os.path.join(ROOT, f"models/obj/{self.name}.obj"), "w") as f:
            f.write("\n".join(lines) + "\n")
        with open(os.path.join(ROOT, f"models/obj/{self.name}.mtl"), "w") as f:
            f.write(f"newmtl {self.material}\nKa 1.0 1.0 1.0\nKd 1.0 1.0 1.0\nd 1.0\nmap_Kd foundation:model/{self.name}\n")

    def bounds(self, groups=None):
        points = [p for s in self.surfaces if groups is None or s.group in groups for poly in s.polys for p in poly]
        return [min(p[i] for p in points) for i in range(3)], [max(p[i] for p in points) for i in range(3)]

    def display(self, groups, rotation, scale, offset=(0, 0, 0)):
        """A display transform that turns the model by `rotation` (XYZ degrees), scales it and puts the center of
        `groups` at `offset` (in sixteenths), undoing the item renderer's half-block shift."""
        lo, hi = self.bounds(groups)
        p = sub(mul(add(lo, hi), 0.5), (0.5, 0.5, 0.5))
        p = rot_z(p, math.radians(rotation[2]))
        p = rot_y(p, math.radians(rotation[1]))
        p = rot_x(p, math.radians(rotation[0]))
        translation = [round(-v * scale * 16 + o, 3) for v, o in zip(p, offset)]
        return {"rotation": list(rotation), "translation": translation, "scale": [scale] * 3}
