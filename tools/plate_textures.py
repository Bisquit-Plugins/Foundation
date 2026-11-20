"""Draws the heavy-duty plates of tiers 4 to 6 and the GalaxySpace compressed plates in the style of the redesigned ones.

    python3 tools/plate_textures.py [--sheet out.png]

Heavy-duty plates reuse the heavy plating silhouette: its grey body and its tinted right edge are shaded with the colors of
what each tier is made from. Compressed plates reuse the compressed iron silhouette, shaded with the metal's colors.
"""
import sys

from PIL import Image

from assetlib import ASSETS

ITEMS = ASSETS / "textures/item"

# Tier -> (body color, edge tint color), each the mid tone the template's mid tone maps to.
HEAVY_DUTY = {
    "hdp/hdp4": ((0x5a, 0x55, 0x66), (0x7c, 0x4c, 0x76)),  # tier 3 plate, magnesium, SDHD-120
    "hdp/hdp5": ((0x9a, 0x92, 0x70), (0x3c, 0x8c, 0x84)),  # tier 4 plate, nickel, cobalt
    "hdp/hdp6": ((0xa6, 0xb4, 0xc2), (0x8e, 0x3c, 0x24)),  # tier 5 plate, SDHD-120, volcanic stone
}

# Item -> mid tone the compressed iron's b8b8b8 maps to, or a pair of them an alloy fades between from top left to bottom right.
COMPRESSED = {
    "compressed_plates/compressed_cobaltum": (0x6e, 0xb8, 0xae),
    "compressed_plates/compressed_magnesium": (0xc0, 0x84, 0xb2),
    "compressed_plates/compressed_nickel": (0xc5, 0xbc, 0x92),
    "compressed_plates/compressed_coal": (0x26, 0x26, 0x28),
    "compressed_plates/compressed_sdhd120": ((0xa2, 0x62, 0x2e), (0x4a, 0x4a, 0x52)),  # bronze to coal
}


def shade(color, ratio):
    """Darkens a color by ratio below 1 and blends it toward white above 1"""
    if ratio <= 1:
        return tuple(round(c * ratio) for c in color)
    t = min(1.0, (ratio - 1) * 1.6)
    return tuple(round(c + (255 - c) * t) for c in color)


def luma(rgb):
    r, g, b = rgb[:3]
    return 0.299 * r + 0.587 * g + 0.114 * b


def mix(a, b, t):
    return tuple(x + (y - x) * t for x, y in zip(a, b))


def heavy_duty(body, tint):
    """The template's tint strength and a left-to-right ramp blend the body color into the edge color gradually"""
    template = Image.open(ITEMS / "heavy_plating.png").convert("RGBA")
    body_mid, tint_mid = luma((0x7d, 0x83, 0x88)), luma((0x62, 0x4d, 0x4a))
    out = Image.new("RGBA", template.size)
    for y in range(template.height):
        for x in range(template.width):
            px = template.getpixel((x, y))
            if not px[3]:
                continue
            strength = min(1.0, max(0.0, (px[0] - px[2]) / 24))
            ramp = min(1.0, max(0.0, (x - 2) / 12))
            ramp = ramp * ramp * (3 - 2 * ramp)
            weight = 0.2 * strength + 0.8 * ramp
            ratio = luma(px) / (body_mid + (tint_mid - body_mid) * strength)
            out.putpixel((x, y), (*shade(mix(body, tint, weight), ratio), px[3]))
    return out


def compressed(color):
    template = Image.open(ITEMS / "basic_item.compressed_iron.png").convert("RGBA")
    mid = luma((0xb8, 0xb8, 0xb8))
    start, end = color if isinstance(color[0], tuple) else (color, color)
    # Coal has no metallic shine, so its highlights stay close to the body
    soft = max(start) < 0x60
    out = Image.new("RGBA", template.size)
    for y in range(template.height):
        for x in range(template.width):
            px = template.getpixel((x, y))
            if px[3]:
                ratio = min(luma(px) / mid, 1.12) if soft else luma(px) / mid
                fade = min(1.0, max(0.0, (x + y - 8) / 14))
                out.putpixel((x, y), (*shade(mix(start, end, fade), ratio), px[3]))
    return out


def main():
    made = {name: heavy_duty(*colors) for name, colors in HEAVY_DUTY.items()}
    made |= {name: compressed(color) for name, color in COMPRESSED.items()}
    for name, image in made.items():
        image.save(ITEMS / f"{name}.png")
    if "--sheet" in sys.argv:
        scale = 8
        sheet = Image.new("RGBA", (len(made) * (16 * scale + 8) + 8, 16 * scale + 16), (60, 60, 60, 255))
        for i, image in enumerate(made.values()):
            sheet.alpha_composite(image.resize((16 * scale,) * 2, Image.NEAREST), (8 + i * (16 * scale + 8), 8))
        sheet.save(sys.argv[sys.argv.index("--sheet") + 1])


if __name__ == "__main__":
    main()
