"""Cuts the graded hatches from the plain ones: the inner frame of the door in the tier's metal,
loose and formed, for iron, gold, diamond, netherite and ultimate item, energy and fluid hatches. The
formed frame keeps its orange corners, the mark of a standing structure.

Run: python art/mockups/generate_hatch_tiers.py
"""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
BLOCK = ROOT / "src" / "main" / "resources" / "assets" / "actualgenerators" / "textures" / "block"
CANDIDATES = ROOT / "art" / "mockups" / "candidates"
B = 16
# The ring the tier is painted on: one pixel in from the bevel, the door's own frame.
RING = 2
KINDS = ["item", "energy", "fluid"]
TIERS = {
    "iron": ((216, 216, 216, 255), (138, 138, 138, 255)),
    "gold": ((249, 214, 72, 255), (168, 123, 18, 255)),
    "diamond": ((95, 240, 232, 255), (31, 158, 151, 255)),
    "netherite": ((122, 98, 102, 255), (59, 46, 49, 255)),
    # Past netherite, made with a Nether Star: the star's pale violet, the item's STAR ramp.
    "ultimate": ((236, 220, 255, 255), (140, 96, 200, 255)),
}


def ring():
    for x in range(RING, B - RING):
        yield x, RING
        yield x, B - 1 - RING
    for y in range(RING + 1, B - 1 - RING):
        yield RING, y
        yield B - 1 - RING, y


def corners():
    return {(RING, RING), (RING, B - 1 - RING), (B - 1 - RING, RING), (B - 1 - RING, B - 1 - RING)}


def graded(kind, tier, formed):
    picture = Image.open(BLOCK / f"{kind}_hatch{'_formed' if formed else ''}.png").convert("RGBA")
    light, dark = TIERS[tier]
    for spot in ring():
        if spot in corners():
            if not formed:
                picture.putpixel(spot, light)
        else:
            picture.putpixel(spot, dark)
    return picture


def sheet():
    columns = ["plain"] + list(TIERS)
    scale = 6
    cell = B * scale + 8
    out = Image.new("RGBA", (24 + len(columns) * cell, 24 + len(KINDS) * (2 * cell + 12)), (18, 19, 23, 255))
    draw = ImageDraw.Draw(out)
    for row, kind in enumerate(KINDS):
        for column, tier in enumerate(columns):
            for half, formed in enumerate((False, True)):
                if tier == "plain":
                    picture = Image.open(BLOCK / f"{kind}_hatch{'_formed' if formed else ''}.png").convert("RGBA")
                else:
                    picture = graded(kind, tier, formed)
                x = 24 + column * cell
                y = 24 + row * (2 * cell + 12) + half * cell
                out.paste(picture.resize((B * scale, B * scale), Image.NEAREST), (x, y))
        draw.text((4, 24 + row * (2 * cell + 12) + cell - 6), kind, fill=(226, 226, 230, 255))
    for column, tier in enumerate(columns):
        draw.text((24 + column * cell, 8), tier, fill=(226, 226, 230, 255))
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    out.save(CANDIDATES / "hatch_tiers.png")
    return CANDIDATES / "hatch_tiers.png"


def main():
    for kind in KINDS:
        for tier in TIERS:
            for formed in (False, True):
                graded(kind, tier, formed).save(BLOCK / f"{tier}_{kind}_hatch{'_formed' if formed else ''}.png")
                print(f"{tier}_{kind}_hatch{'_formed' if formed else ''}")
    print(sheet())


if __name__ == "__main__":
    main()
