"""Draws the decoration ladders, one per decoration metal, shaded with the colors of that metal's decoration block.

    python3 tools/ladder_textures.py [--sheet out.png]

The layout matches the vanilla ladder: 2 px rails at x 2-3 and 12-13 and four 2 px rungs from x 1 to 14. The block model
`block/decoration_ladder` gives the rails 1 px of depth against the wall and puts the rungs 1 px in front of them.
"""
import sys

from PIL import Image

from assetlib import ASSETS

BLOCKS = ASSETS / "textures/block"

# Metal -> its decoration block's side texture, which the five tones are taken from.
SOURCES = {
    "tin": "deco_block.png",
    "steel": "dark_decoration.png",
    "desh": "desh_decoration_1.png",
    "aluminum": "overworld/blocks_decometals/deco_aluminum_side.png",
    "copper": "overworld/blocks_decometals/deco_copper_1.png",
    "cobalt": "overworld/blocks_decometals/deco_cobaltum_1.png",
    "magnesium": "overworld/blocks_decometals/deco_magnesium_1.png",
    "nickel": "overworld/blocks_decometals/deco_nickel_1.png",
}

RUNGS = (1, 5, 9, 13)


def tones(source):
    """Five tones from darkest to lightest, at fixed brightness quantiles of the texture."""
    image = Image.open(BLOCKS / source).convert("RGBA")
    pixels = [image.getpixel((x, y)) for x in range(image.width) for y in range(image.height)]
    pixels.sort(key=lambda c: c[0] * .3 + c[1] * .59 + c[2] * .11)
    return [pixels[int(q * (len(pixels) - 1))] for q in (.03, .25, .5, .75, .97)]


def ladder(source):
    shade = tones(source)
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x, tone in ((2, 3), (3, 1), (12, 3), (13, 1)):
            image.putpixel((x, y), shade[tone])
    for y in RUNGS:
        for x in range(1, 15):
            end = x in (1, 14)
            image.putpixel((x, y), shade[3 if end else 4])
            image.putpixel((x, y + 1), shade[0 if end else 1])
    return image


def main():
    images = {metal: ladder(source) for metal, source in SOURCES.items()}
    for metal, image in images.items():
        image.save(BLOCKS / f"{metal}_decoration_ladder.png")
    if "--sheet" in sys.argv:
        sheet = Image.new("RGBA", (len(images) * 136, 128), (40, 40, 44, 255))
        for i, image in enumerate(images.values()):
            sheet.alpha_composite(image.resize((128, 128), Image.NEAREST), (i * 136, 0))
        sheet.save(sys.argv[sys.argv.index("--sheet") + 1])


if __name__ == "__main__":
    main()
