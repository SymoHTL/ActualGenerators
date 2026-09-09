"""Connected-texture candidates for the Tesla Array's own blocks.

The array is the only multiblock whose blocks do not join up: the deck already uses the connected
casing model, but a rod is a stack of identical coil blocks and a cage ring is a row of identical
cage blocks, so both read as repeated tiles rather than as one built thing.

Each candidate is drawn at wall scale — a rod in elevation with its cage ring on top, and a patch
of deck from above — because that is how a player sees it: never one block, always fifty.

Writes art/mockups/candidates/tesla_connected.png.
"""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "art" / "mockups" / "candidates" / "tesla_connected.png"

B = 16  # one block

# The palette the existing textures already use, sampled off them.
COPPER_LIGHT = (200, 118, 60)
COPPER = (167, 92, 46)
COPPER_DARK = (110, 58, 30)
STEEL_LIGHT = (198, 203, 212)
STEEL = (139, 147, 160)
STEEL_DARK = (74, 81, 92)
BODY = (46, 51, 59)
BODY_LIGHT = (56, 62, 71)
SPARK = (87, 199, 224)
SPARK_DARK = (40, 120, 150)
DECK_LIGHT = (195, 200, 208)
DECK = (166, 172, 182)
DECK_DARK = (110, 116, 126)
INK = (24, 26, 30)


def px(draw, x, y, colour):
    draw.point((x, y), fill=colour)


def band(draw, x0, y, width, colour):
    draw.line([(x0, y), (x0 + width - 1, y)], fill=colour)


def column(draw, x, y0, height, colour):
    draw.line([(x, y0), (x, y0 + height - 1)], fill=colour)


# ---------------------------------------------------------------- coil faces


def coil_current(draw, ox, oy, top, bottom, phase):
    """What ships today: four bands, the same on every block of every rod."""
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=BODY)
    for row in (1, 5, 9, 13):
        band(draw, ox, oy + row, B, COPPER_LIGHT)
        band(draw, ox, oy + row + 1, B, COPPER)
        band(draw, ox, oy + row + 2, B, COPPER_DARK)


def coil_helix(draw, ox, oy, top, bottom, phase):
    """A: a real winding. The band climbs four pixels across the block and the block above starts
    where this one stopped (four faces, picked by course), so a rod is one coil and not a stack of
    tiles. Rails down both edges give the rod a corner."""
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=BODY)
    for turn in range(4):
        for x in range(B):
            y = (turn * 4 + phase * 4 + (x * 4) // B) % B
            px(draw, ox + x, oy + y, COPPER_LIGHT)
            px(draw, ox + x, oy + (y + 1) % B, COPPER)
            px(draw, ox + x, oy + (y + 2) % B, COPPER_DARK)
    column(draw, ox, oy, B, STEEL_DARK)
    column(draw, ox + B - 1, oy, B, STEEL_DARK)
    if top:
        band(draw, ox, oy, B, STEEL_LIGHT)
        band(draw, ox, oy + 1, B, STEEL)
    if bottom:
        band(draw, ox, oy + B - 2, B, STEEL)
        band(draw, ox, oy + B - 1, B, STEEL_DARK)


def coil_ribbed(draw, ox, oy, top, bottom, phase):
    """B: fine ribs and one live seam. Smooth from far off, which is how a rod is mostly seen; the
    seam climbs with the course so the rod still turns."""
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=COPPER_DARK)
    for row in range(0, B, 2):
        band(draw, ox, oy + row, B, COPPER)
        band(draw, ox, oy + row + 1, B, COPPER_DARK)
    column(draw, ox + 2, oy, B, COPPER_LIGHT)
    column(draw, ox + B - 3, oy, B, COPPER_LIGHT)
    for x in range(B):
        y = (phase * 4 + (x * 4) // B) % B
        px(draw, ox + x, oy + y, SPARK)
        px(draw, ox + x, oy + (y + 1) % B, SPARK_DARK)
    column(draw, ox, oy, B, STEEL_DARK)
    column(draw, ox + B - 1, oy, B, STEEL_DARK)
    if top:
        band(draw, ox, oy, B, STEEL_LIGHT)
    if bottom:
        band(draw, ox, oy + B - 1, B, STEEL_DARK)


def coil_cable(draw, ox, oy, top, bottom, phase):
    """C: heavy cable wound on a core — two thick strands climbing together with the dark core
    showing between them. Reads as rope rather than as stripes."""
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=INK)
    for turn in range(2):
        for x in range(B):
            y = (turn * 8 + phase * 4 + (x * 4) // B) % B
            for thick, colour in ((0, COPPER_LIGHT), (1, COPPER_LIGHT), (2, COPPER),
                                  (3, COPPER), (4, COPPER_DARK)):
                px(draw, ox + x, oy + (y + thick) % B, colour)
            px(draw, ox + x, oy + (y + 5) % B, INK)
    column(draw, ox, oy, B, STEEL_DARK)
    column(draw, ox + B - 1, oy, B, STEEL_DARK)
    if top:
        band(draw, ox, oy, B, STEEL_LIGHT)
        band(draw, ox, oy + 1, B, STEEL)
    if bottom:
        band(draw, ox, oy + B - 1, B, STEEL_DARK)


# ---------------------------------------------------------------- cage faces


def cage_current(draw, ox, oy, left, right):
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=BODY)
    for x in (1, 5, 9, 13):
        column(draw, ox + x, oy + 1, B - 2, STEEL_LIGHT)
        column(draw, ox + x + 1, oy + 1, B - 2, STEEL)
    draw.rectangle([ox + 6, oy + 5, ox + 9, oy + 9], fill=SPARK_DARK)
    px(draw, ox + 7, oy + 6, SPARK)
    px(draw, ox + 8, oy + 8, SPARK)


def cage_band(draw, ox, oy, left, right):
    """A ring that reads as one band: rails top and bottom carried through the seams, a window of
    charge between them, and an end post only where the ring actually stops."""
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=BODY)
    band(draw, ox, oy + 1, B, STEEL_LIGHT)
    band(draw, ox, oy + 2, B, STEEL)
    band(draw, ox, oy + 3, B, STEEL_DARK)
    band(draw, ox, oy + B - 4, B, STEEL_DARK)
    band(draw, ox, oy + B - 3, B, STEEL)
    band(draw, ox, oy + B - 2, B, STEEL_LIGHT)
    draw.rectangle([ox, oy + 5, ox + B - 1, oy + B - 6], fill=SPARK_DARK)
    for x in range(1, B, 5):
        column(draw, ox + x, oy + 5, B - 10, SPARK)
    for x in range(3, B, 5):
        px(draw, ox + x, oy + 2, STEEL_LIGHT)
        px(draw, ox + x, oy + B - 3, STEEL)
    if left:
        column(draw, ox, oy, B, STEEL_LIGHT)
        column(draw, ox + 1, oy, B, STEEL_DARK)
    if right:
        column(draw, ox + B - 2, oy, B, STEEL_DARK)
        column(draw, ox + B - 1, oy, B, STEEL_LIGHT)


def cage_ribs(draw, ox, oy, left, right):
    """Ribbed, to match a ribbed rod: upright insulator ribs carried across the seam with charge
    showing between them."""
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=SPARK_DARK)
    for x in range(0, B, 4):
        column(draw, ox + x, oy, B, STEEL)
        column(draw, ox + x + 1, oy, B, STEEL_LIGHT)
        column(draw, ox + x + 2, oy, B, STEEL_DARK)
    band(draw, ox, oy, B, STEEL_DARK)
    band(draw, ox, oy + B - 1, B, STEEL_DARK)
    for x in range(3, B, 4):
        for row in range(3, B - 2, 5):
            px(draw, ox + x, oy + row, SPARK)
    if left or right:
        column(draw, ox if left else ox + B - 1, oy, B, STEEL_LIGHT)


# ---------------------------------------------------------------- deck tiles


def deck_current(draw, ox, oy, edge):
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=DECK)
    draw.rectangle([ox + 1, oy + 1, ox + B - 2, oy + B - 2], outline=DECK_LIGHT)
    draw.polygon([(ox + 8, oy + 4), (ox + 12, oy + 8), (ox + 8, oy + 12), (ox + 4, oy + 8)],
                 outline=DECK_DARK)
    for corner in ((1, 1), (B - 2, 1), (1, B - 2), (B - 2, B - 2)):
        px(draw, ox + corner[0], oy + corner[1], STEEL_DARK)


def deck_quiet(draw, ox, oy, edge):
    """A poured insulating floor: one surface, a little grain so a hexagon of it is not a flat
    colour, and a rolled edge only where the deck ends."""
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=DECK)
    for row in range(1, B, 3):
        for x in range((row * 5) % 7, B, 7):
            px(draw, ox + x, oy + row, DECK_LIGHT)
            px(draw, ox + (x + 3) % B, oy + (row + 1) % B, DECK_DARK)
    if edge:
        band(draw, ox, oy + B - 2, B, STEEL_DARK)
        band(draw, ox, oy + B - 1, B, DECK_DARK)


def deck_tread(draw, ox, oy, edge):
    """Chequer plate, the floor of every substation: a tread that carries across the seam, so a
    big deck reads as one plate."""
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=DECK)
    for row in range(0, B, 4):
        for x in range(0, B, 4):
            shift = 2 if (row // 4) % 2 else 0
            sx = (x + shift) % B
            px(draw, ox + sx, oy + row, DECK_LIGHT)
            px(draw, ox + (sx + 1) % B, oy + row, DECK_LIGHT)
            px(draw, ox + sx, oy + row + 1, DECK_DARK)
            px(draw, ox + (sx + 1) % B, oy + row + 1, DECK_DARK)
    if edge:
        band(draw, ox, oy + B - 2, B, STEEL_DARK)
        band(draw, ox, oy + B - 1, B, DECK_DARK)


# ---------------------------------------------------------------- composition

ROD_HEIGHT = 6
ROD_WIDTH = 3
CAGE_ROW = 2
DECK_SIDE = 5


def candidate(coil, cage, deck):
    """One candidate: a rod in elevation with its cage ring, and a patch of deck from above."""
    width = (ROD_WIDTH + 1 + DECK_SIDE) * B
    height = (ROD_HEIGHT + CAGE_ROW) * B
    tile = Image.new("RGBA", (width, height), (20, 22, 26, 255))
    draw = ImageDraw.Draw(tile)

    for row in range(CAGE_ROW):
        for cell in range(ROD_WIDTH):
            cage(draw, cell * B, row * B, cell == 0, cell == ROD_WIDTH - 1)
    for row in range(ROD_HEIGHT):
        for cell in range(ROD_WIDTH):
            coil(draw, cell * B, (CAGE_ROW + row) * B,
                 row == 0, row == ROD_HEIGHT - 1, (ROD_HEIGHT - 1 - row) % 4)

    left = (ROD_WIDTH + 1) * B
    top = (height - DECK_SIDE * B) // 2
    for row in range(DECK_SIDE):
        for cell in range(DECK_SIDE):
            deck(draw, left + cell * B, top + row * B, row == DECK_SIDE - 1)
    return tile


def main():
    scale = 6
    label = 16
    candidates = [
        ("current", coil_current, cage_current, deck_current),
        ("A helix + banded ring + poured deck", coil_helix, cage_band, deck_quiet),
        ("B ribs + ribbed ring + tread plate", coil_ribbed, cage_ribs, deck_tread),
        ("C cable + banded ring + tread plate", coil_cable, cage_band, deck_tread),
    ]
    tiles = [(name, candidate(coil, cage, deck)) for name, coil, cage, deck in candidates]
    cell_w = tiles[0][1].width * scale
    cell_h = tiles[0][1].height * scale
    sheet = Image.new("RGBA", (len(tiles) * (cell_w + 18) + 18, cell_h + label + 30), (18, 19, 23, 255))
    draw = ImageDraw.Draw(sheet)
    for index, (name, tile) in enumerate(tiles):
        x = 18 + index * (cell_w + 18)
        sheet.paste(tile.resize((cell_w, cell_h), Image.NEAREST), (x, 18))
        draw.text((x, 18 + cell_h + 6), name, fill=(226, 226, 230, 255))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(OUT)
    print(OUT)


if __name__ == "__main__":
    main()
