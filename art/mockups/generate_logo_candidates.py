"""Candidates for the mod's logo (the mods list's `logoFile`, and the picture a store page shows).
Nothing is built from them.

Every candidate is made of textures the mod ships or shipped when the logo was made, pixel for pixel: a block
the way the game draws it in a slot (top at full light, the left face at 0.8, the right at 0.6) or one face
flat. Nothing is smoothed, so a candidate is a picture of the mod and reads the same at 16 pixels
as at 288. The array's three faces are drawn here as they were when the logo was made: the
blocks went white on 2026-12-30 (generate_ceramic_walls.py), the logo did not.

A slot shows a block from thirty degrees above: its top is half as deep as it is wide and its
sides are 1.22 times as tall as the top is deep. Here a side is 1.25 times (ten pixels a texel
down a side to eight across, so every texel row is whole). With sides only as tall as the top is
deep, a block is 18 % too short and looks squashed.

Writes art/mockups/candidates/logo.png only: each candidate at 288 on the mods list's dark and
on a store page's white, and at 96, 64, 32 and 16 on both. check() refuses a candidate with a
half-transparent pixel, with a colour that is no texture colour at one of the three lights,
with nothing drawn, or a block whose sides are not a slot's height; `--selftest` shows it
refusing each.

Run from the repository root: python art/mockups/generate_logo_candidates.py [--selftest]"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

from generate_item_mockups import CASING, COPPER, FLUX, HEAT, machine_casing

TEXTURES = Path("src/main/resources/assets/actualgenerators/textures/block")
OUT = Path("art/mockups/candidates/logo.png")
# The one that goes into the jar's root as the mods list's logo (neoforge.mods.toml, logoFile):
# the Tesla Array as a block.
LOGO = Path("src/main/resources/actualgenerators.png")
PICKED = 0
B = 16
LIGHTS = (1.0, 0.8, 0.6)
DARK = (27, 27, 31, 255)
WHITE = (255, 255, 255, 255)
SIZES = (96, 64, 32, 16)
BIG = 288
# The Tesla coil's wire, darkest last, its charge and its core.
WIRE_LIGHT, WIRE, WIRE_DARK = (200, 118, 60), (167, 92, 46), (110, 58, 30)
SPARK, SPARK_DARK = (87, 199, 224), (40, 120, 150)
INK = (24, 26, 30)
# A side's height over the top's depth: the game's slot is cos 30 / (sqrt 2 * sin 30) = 1.2247.
SIDE = (5, 4)


def texture(name):
    return Image.open(TEXTURES / (name + ".png")).convert("RGBA").crop((0, 0, B, B))


def coil():
    """The standing coil's side: two thick strands wound on a dark core, a charge running them."""
    picture = Image.new("RGBA", (B, B), INK)
    draw = ImageDraw.Draw(picture)
    for strand in range(2):
        for y in range(B):
            x = strand * 8 + y // 2
            for step, colour in enumerate((WIRE_LIGHT, WIRE_LIGHT, WIRE, WIRE, WIRE_DARK)):
                draw.point(((x + step) % B, y), fill=colour)
            if y % 4 == 0:
                draw.point(((x + 5) % B, y), fill=SPARK_DARK)
                draw.point(((x + 5) % B, y + 1), fill=SPARK)
    return picture


def coil_end():
    """Its end: the strands cut through, wound round the core."""
    picture = Image.new("RGBA", (B, B), INK)
    draw = ImageDraw.Draw(picture)
    for ring, colour in ((1, WIRE_DARK), (2, WIRE), (3, WIRE_LIGHT), (4, WIRE)):
        draw.rectangle([ring, ring, B - 1 - ring, B - 1 - ring], outline=colour)
    draw.rectangle([6, 6, 9, 9], fill=SPARK_DARK)
    draw.point([(7, 7), (8, 8)], fill=SPARK)
    return picture


def array_front():
    """The controller's face: the field gauge over a spark gap, let into the casing."""
    c = machine_casing()
    c.rect(3, 3, 12, 9, CASING[0])
    c.rect(4, 4, 11, 8, FLUX[0])
    # The gradient the array reads, drawn as a line climbing to the right.
    for x in range(4, 12):
        c.dot(x, 8 - (x - 4) // 2, FLUX[4])
    c.dot(11, 4, FLUX[4])
    c.rect(4, 11, 11, 12, CASING[1])
    for x in (5, 7, 9):
        c.dot(x, 11, COPPER[3])
        c.dot(x, 12, COPPER[1])
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        c.dot(x, y, HEAT[3])
    return c.img


def lit(colour, light):
    r, g, b, a = colour
    return (int(r * light), int(g * light), int(b * light), a)


def block(top, left, right, s=8, side=SIDE):
    """A block as a slot shows it, `s` pixels a texel across: every pixel asks which face it
    lies on and takes that face's texel, so no pixel is a mix of two. The picture is a square
    as tall as the block, the block in its middle."""
    h = B * s
    tall = h * side[0] // side[1]
    size = h + tall
    margin = (size - 2 * h) // 2
    picture = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out = picture.load()
    faces = [f.load() for f in (top, left, right)]
    for y in range(size):
        for x in range(margin, margin + 2 * h):
            cx, cy = x - margin + 0.5, y + 0.5
            dx = (cx - h) / h
            tu = (dx + 2 * cy / h) / 2
            tv = (2 * cy / h - dx) / 2
            if 0 <= tu < 1 and 0 <= tv < 1:
                out[x, y] = lit(faces[0][int(tu * B), int(tv * B)], LIGHTS[0])
                continue
            if cx < h:
                u, v = cx / h, (cy - (h / 2 + cx / 2)) / tall
                face, light = faces[1], LIGHTS[1]
            else:
                u, v = (cx - h) / h, (cy - (h - (cx - h) / 2)) / tall
                face, light = faces[2], LIGHTS[2]
            if 0 <= u < 1 and 0 <= v < 1:
                out[x, y] = lit(face[int(u * B), int(v * B)], light)
    return picture


def flat(face, s=BIG // B):
    return face.resize((B * s, B * s), Image.NEAREST)


def candidates():
    """The name on the sheet, the picture at 288, the textures it may take colours from, and
    whether it is a block."""
    face = array_front()
    tesla = [coil_end(), face, coil()]
    bank = [texture("surge_bank_top"), texture("surge_bank_front"), texture("logic_pad")]
    return [
        ("A  Tesla Array, as a block", block(*tesla), tesla, True),
        ("B  Surge Bank wearing a Logic Pad", block(*bank), bank, True),
        ("C  the Tesla Array's face, flat", flat(face), [face], False),
    ]


def allowed(sources):
    colours = set()
    for source in sources:
        for colour in source.getdata():
            for light in LIGHTS:
                colours.add(lit(colour, light))
    return colours


def side_over_depth(picture):
    """How tall a block's side is against how deep its top is, read off the picture: the
    height of its leftmost column (the left face's outer edge) over half its width."""
    width, height = picture.size
    pixels = picture.load()
    columns = [x for x in range(width) if any(pixels[x, y][3] for y in range(height))]
    if not columns:
        return 0.0
    edge = sum(1 for y in range(height) if pixels[columns[0], y][3])
    return edge / ((columns[-1] - columns[0] + 1) / 2)


def check(named):
    """Why a candidate may not go on the sheet, or nothing."""
    wrong = []
    for name, picture, sources, is_block in named:
        if picture.size != (BIG, BIG):
            wrong.append(f"{name}: {picture.size[0]}x{picture.size[1]}, not {BIG} square")
        if is_block and not 1.2 <= side_over_depth(picture) <= 1.3:
            wrong.append(f"{name}: its sides are {side_over_depth(picture):.2f} of its top's depth, a slot's are 1.22")
        colours = allowed(sources)
        pixels = list(picture.getdata())
        if not any(p[3] for p in pixels):
            wrong.append(f"{name}: nothing drawn")
        if any(p[3] not in (0, 255) for p in pixels):
            wrong.append(f"{name}: a half-transparent pixel")
        strangers = {p for p in pixels if p[3] == 255 and p not in colours}
        if strangers:
            wrong.append(f"{name}: {len(strangers)} colours no texture has")
    return wrong


def shown(picture, size, background):
    tile = Image.new("RGBA", (size + 16, size + 16), background)
    small = picture.resize((size, size), Image.NEAREST)
    tile.alpha_composite(small, (8, 8))
    return tile


def sheet(named):
    big = BIG + 16
    column = big + 4 + big + 24
    row = 30 + big + 12 + (96 + 16) + 12 + (96 + 16) + 20
    picture = Image.new("RGBA", (16 + len(named) * column, row), (58, 58, 64, 255))
    draw = ImageDraw.Draw(picture)
    for i, (name, candidate, _, _) in enumerate(named):
        x = 16 + i * column
        draw.text((x, 10), name, fill=(240, 240, 240, 255))
        picture.alpha_composite(shown(candidate, BIG, DARK), (x, 30))
        picture.alpha_composite(shown(candidate, BIG, WHITE), (x + big + 4, 30))
        for line, background in enumerate((DARK, WHITE)):
            sx = x
            y = 30 + big + 12 + line * (96 + 16 + 12)
            for size in SIZES:
                picture.alpha_composite(shown(candidate, size, background), (sx, y))
                sx += size + 16 + 8
    return picture


def selftest():
    named = candidates()
    cases = []
    cases.append(("the three candidates as drawn", check(named), False))
    name, picture, sources, is_block = named[0]
    smooth = picture.resize((128, 128), Image.BILINEAR).resize(picture.size, Image.BILINEAR)
    cases.append(("a candidate smoothed", check([(name, smooth, sources, is_block)]), True))
    empty = Image.new("RGBA", picture.size, (0, 0, 0, 0))
    cases.append(("a candidate with nothing drawn", check([(name, empty, sources, is_block)]), True))
    tinted = picture.copy()
    tinted.putpixel((144, 144), (255, 0, 255, 255))
    cases.append(("one pixel of a colour no texture has", check([(name, tinted, sources, is_block)]), True))
    squat = Image.new("RGBA", (BIG, BIG), (0, 0, 0, 0))
    squat.alpha_composite(block(*sources, side=(1, 1)), (16, 16))
    cases.append(("a block with sides only as tall as its top is deep (the first sheet's)",
                  check([(name, squat, sources, is_block)]), True))
    failed = 0
    for label, wrong, refused in cases:
        good = bool(wrong) == refused
        failed += not good
        print(("ok   " if good else "FAIL ") + label + (": " + wrong[0] if wrong else ""))
    return 1 if failed else 0


def main():
    if "--selftest" in sys.argv:
        return selftest()
    named = candidates()
    wrong = check(named)
    if wrong:
        print("\n".join(wrong))
        return 1
    OUT.parent.mkdir(parents=True, exist_ok=True)
    sheet(named).save(OUT)
    named[PICKED][1].save(LOGO)
    print(f"wrote {OUT} and {LOGO}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
