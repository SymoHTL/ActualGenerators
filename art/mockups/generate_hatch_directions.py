"""Input and output hatches: how a hatch says which way it goes, from across the room.

Three candidates, each cut from the real hatch textures (plain and graded, loose and formed) in
the side panel's own colours -- input blue, output orange -- so the block, the face markers and
the panel all say the same thing:

    A  badge      a small arrow in the door's lower right corner, into the door or out of it
    B  tinted     the opening behind the glyph tinted, navy for in and rust for out
    C  both       B's tint with A's arrow

Run from the repo root:

    python art/mockups/generate_hatch_directions.py            # the candidate sheet
    python art/mockups/generate_hatch_directions.py --cut B    # writes the textures for one look
"""

import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
BLOCK = ROOT / "src" / "main" / "resources" / "assets" / "actualgenerators" / "textures" / "block"
CANDIDATES = ROOT / "art" / "mockups" / "candidates"
B = 16
KINDS = ["item", "energy", "fluid"]
TIERS = ["", "iron_", "gold_", "diamond_", "netherite_", "ultimate_"]

INPUT = (62, 155, 216, 255)
OUTPUT = (216, 129, 62, 255)
INPUT_DARK = (18, 44, 78, 255)
OUTPUT_DARK = (84, 38, 12, 255)
# The opening's own dark, which is what the tint replaces and nothing else.
OPENING = (26, 29, 36, 255)

# A 5x3 arrow: pointing down is "in" (into the block, the way the face marker's blue means), up is "out".
ARROW_IN = ("11111", ".111.", "..1..")
ARROW_OUT = ("..1..", ".111.", "11111")


def source(kind, tier, formed):
    return Image.open(BLOCK / f"{tier}{kind}_hatch{'_formed' if formed else ''}.png").convert("RGBA")


def badge(picture, output):
    colour = OUTPUT if output else INPUT
    rows = ARROW_OUT if output else ARROW_IN
    # Lower right of the door, inside the tier ring (ring is at 2 and 13), over the opening.
    for dy, row in enumerate(rows):
        for dx, ch in enumerate(row):
            if ch == "1":
                picture.putpixel((8 + dx, 9 + dy), colour)
    return picture


def tint(picture, output):
    dark = OUTPUT_DARK if output else INPUT_DARK
    for y in range(3, 13):
        for x in range(3, 13):
            if picture.getpixel((x, y)) == OPENING:
                picture.putpixel((x, y), dark)
    return picture


LOOKS = {
    "A": lambda picture, output: badge(picture, output),
    "B": lambda picture, output: tint(picture, output),
    "C": lambda picture, output: badge(tint(picture, output), output),
}


def directed(look, kind, tier, formed, output):
    return LOOKS[look](source(kind, tier, formed), output)


def wall(look, scale=3):
    """A 4x3 stretch of formed casing with an input and an output item hatch let in, the way a
    player sees them: the direction has to read at this size or it does not read."""
    casing = Image.open(BLOCK / "machine_casing_formed.png").convert("RGBA")
    img = Image.new("RGBA", (B * 4, B * 3))
    for x in range(4):
        for y in range(3):
            img.paste(casing, (B * x, B * y))
    img.paste(directed(look, "item", "", True, False), (B * 1, B * 1))
    img.paste(directed(look, "fluid", "iron_", True, True), (B * 2, B * 1))
    return img.resize((img.width * scale, img.height * scale), Image.NEAREST)


def sheet():
    scale = 5
    cell = B * scale + 6
    columns = [(kind, tier) for kind in KINDS for tier in ("", "iron_")]
    rows = [(look, output, formed) for look in LOOKS for output in (False, True) for formed in (False, True)]
    width = 70 + len(columns) * cell + 20 + B * 4 * 3
    height = 24 + len(rows) * cell + 12 * len(LOOKS)
    out = Image.new("RGBA", (width, height), (18, 19, 23, 255))
    draw = ImageDraw.Draw(out)
    for column, (kind, tier) in enumerate(columns):
        draw.text((70 + column * cell, 6), f"{tier}{kind}", fill=(226, 226, 230, 255))
    y = 24
    for look in LOOKS:
        top = y
        for output in (False, True):
            for formed in (False, True):
                label = f"{look} {'out' if output else 'in'}{' formed' if formed else ''}"
                draw.text((4, y + cell // 2 - 6), label, fill=(226, 226, 230, 255))
                for column, (kind, tier) in enumerate(columns):
                    picture = directed(look, kind, tier, formed, output)
                    out.paste(picture.resize((B * scale, B * scale), Image.NEAREST), (70 + column * cell, y))
                y += cell
        w = wall(look)
        out.paste(w, (70 + len(columns) * cell + 20, top + (4 * cell - w.height) // 2))
        y += 12
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    path = CANDIDATES / "hatch_directions.png"
    out.save(path)
    return path


def cut(look):
    for kind in KINDS:
        for tier in TIERS:
            for formed in (False, True):
                for output in (False, True):
                    name = f"{tier}{kind}_{'output' if output else 'input'}_hatch{'_formed' if formed else ''}"
                    directed(look, kind, tier, formed, output).save(BLOCK / f"{name}.png")
                    print(name)


def main():
    if len(sys.argv) >= 3 and sys.argv[1] == "--cut":
        cut(sys.argv[2].upper())
    else:
        print(sheet())


if __name__ == "__main__":
    main()
