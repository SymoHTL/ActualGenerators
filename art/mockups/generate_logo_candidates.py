"""Candidates for the mod's logo (the mods list's `logoFile`, and the picture a store page shows).
Nothing is built from them: a logo is a look, so it is his pick off this sheet first.

Every candidate is made of textures the mod already ships, pixel for pixel: a block the way the
game draws it in a slot (top at full light, the left face at 0.8, the right at 0.6) or one face
flat. Nothing is drawn here and nothing is smoothed, so a candidate is a picture of the mod and
reads the same at 16 pixels as at 256.

Writes art/mockups/candidates/logo.png only: each candidate at 256 on the mods list's dark and
on a store page's white, and at 96, 64, 32 and 16 on both. check() refuses a candidate with a
half-transparent pixel, with a colour that is no texture colour at one of the three lights, or
with nothing drawn; `--selftest` shows it refusing each.

Run from the repository root: python art/mockups/generate_logo_candidates.py [--selftest]"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

TEXTURES = Path("src/main/resources/assets/actualgenerators/textures/block")
OUT = Path("art/mockups/candidates/logo.png")
B = 16
LIGHTS = (1.0, 0.8, 0.6)
DARK = (27, 27, 31, 255)
WHITE = (255, 255, 255, 255)
SIZES = (96, 64, 32, 16)


def texture(name):
    return Image.open(TEXTURES / (name + ".png")).convert("RGBA").crop((0, 0, B, B))


def lit(colour, light):
    r, g, b, a = colour
    return (int(r * light), int(g * light), int(b * light), a)


def block(top, left, right, s=8):
    """A block as a slot shows it, `s` pixels a texel: every pixel asks which face it lies on
    and takes that face's texel, so no pixel is a mix of two."""
    h = B * s
    picture = Image.new("RGBA", (2 * h, 2 * h), (0, 0, 0, 0))
    out = picture.load()
    faces = [f.load() for f in (top, left, right)]
    for y in range(2 * h):
        for x in range(2 * h):
            cx, cy = x + 0.5, y + 0.5
            dx = (cx - h) / h
            tu = (dx + 2 * cy / h) / 2
            tv = (2 * cy / h - dx) / 2
            if 0 <= tu < 1 and 0 <= tv < 1:
                out[x, y] = lit(faces[0][int(tu * B), int(tv * B)], LIGHTS[0])
                continue
            if cx < h:
                u, v = cx / h, (cy - (h / 2 + cx / 2)) / h
                face, light = faces[1], LIGHTS[1]
            else:
                u, v = (cx - h) / h, (cy - (h - (cx - h) / 2)) / h
                face, light = faces[2], LIGHTS[2]
            if 0 <= u < 1 and 0 <= v < 1:
                out[x, y] = lit(face[int(u * B), int(v * B)], light)
    return picture


def flat(face, s=16):
    return face.resize((B * s, B * s), Image.NEAREST)


def candidates():
    """The name on the sheet, the picture at 256, and the textures it may take colours from."""
    tesla = [texture("tesla_coil_top_formed"), texture("tesla_array_front_formed"), texture("tesla_coil_formed")]
    bank = [texture("surge_bank_top"), texture("surge_bank_front"), texture("logic_pad")]
    face = texture("tesla_array_front_formed")
    return [
        ("A  Tesla Array, as a block", block(*tesla), tesla),
        ("B  Surge Bank wearing a Logic Pad", block(*bank), bank),
        ("C  the Tesla Array's face, flat", flat(face), [face]),
    ]


def allowed(sources):
    colours = set()
    for source in sources:
        for colour in source.getdata():
            for light in LIGHTS:
                colours.add(lit(colour, light))
    return colours


def check(named):
    """Why a candidate may not go on the sheet, or nothing."""
    wrong = []
    for name, picture, sources in named:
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
    column = 256 + 16 + 256 + 16 + 24
    row = 30 + 272 + 12 + (96 + 16) + 12 + (96 + 16) + 20
    picture = Image.new("RGBA", (16 + len(named) * column, row), (58, 58, 64, 255))
    draw = ImageDraw.Draw(picture)
    for i, (name, candidate, _) in enumerate(named):
        x = 16 + i * column
        draw.text((x, 10), name, fill=(240, 240, 240, 255))
        picture.alpha_composite(shown(candidate, 256, DARK), (x, 30))
        picture.alpha_composite(shown(candidate, 256, WHITE), (x + 272 + 4, 30))
        for line, background in enumerate((DARK, WHITE)):
            sx = x
            y = 30 + 272 + 12 + line * (96 + 16 + 12)
            for size in SIZES:
                picture.alpha_composite(shown(candidate, size, background), (sx, y))
                sx += size + 16 + 8
    return picture


def selftest():
    named = candidates()
    cases = []
    cases.append(("the three candidates as drawn", check(named), False))
    name, picture, sources = named[0]
    smooth = picture.resize((128, 128), Image.BILINEAR).resize(picture.size, Image.BILINEAR)
    cases.append(("a candidate smoothed", check([(name, smooth, sources)]), True))
    empty = Image.new("RGBA", picture.size, (0, 0, 0, 0))
    cases.append(("a candidate with nothing drawn", check([(name, empty, sources)]), True))
    tinted = picture.copy()
    tinted.putpixel((128, 128), (255, 0, 255, 255))
    cases.append(("one pixel of a colour no texture has", check([(name, tinted, sources)]), True))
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
    print(f"wrote {OUT}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
