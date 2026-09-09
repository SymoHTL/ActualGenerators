"""Round two of the array's textures: the cable rod with its strands actually lining up, and
Polymer Decking in the style of the casing Symo picked (casing_F_random_details).

The rod: two thick strands wound on a dark core. They climb EIGHT pixels across a block, which is
exactly the spacing between strands, so the strand leaving the right edge is the one entering on
the left of the next block — one texture, no variants, seamless sideways and upwards. The four
pixels of the first take were half a spacing, which is why every seam stepped.

The decking: a quiet plate that is mostly plain, with a detail tile now and then, picked per block
by a hash of its position exactly like the casing's middle. Three sets of details to choose from.

Writes art/mockups/candidates/tesla_rod_c.png and art/mockups/candidates/decking_candidates.png.
"""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
CANDIDATES = ROOT / "art" / "mockups" / "candidates"

B = 16

COPPER_LIGHT = (200, 118, 60)
COPPER = (167, 92, 46)
COPPER_DARK = (110, 58, 30)
STEEL_LIGHT = (198, 203, 212)
STEEL = (139, 147, 160)
STEEL_DARK = (74, 81, 92)
BODY = (46, 51, 59)
SPARK = (87, 199, 224)
SPARK_DARK = (40, 120, 150)
INK = (24, 26, 30)

DECK_LIGHT = (203, 208, 214)
DECK = (176, 182, 190)
DECK_MID = (150, 156, 165)
DECK_DARK = (108, 114, 124)
DECK_INK = (72, 78, 87)
EARTH = (232, 176, 74)


def px(draw, x, y, colour):
    draw.point((x, y), fill=colour)


def band(draw, x0, y, width, colour):
    draw.line([(x0, y), (x0 + width - 1, y)], fill=colour)


def column(draw, x, y0, height, colour):
    draw.line([(x, y0), (x, y0 + height - 1)], fill=colour)


# ---------------------------------------------------------------- the rod


def cable(draw, ox, oy, left_edge, right_edge, top, bottom, strands=2, lean=8, phase=0):
    """One block of wound cable, standing up.

    The strands lean {lean} pixels across a block's height, and that has to be a whole multiple of
    the gap between them, or a strand leaving one edge does not meet the strand entering the next
    block. With two strands the gap is eight, so eight is as upright as it goes; with four fine
    strands the gap is four and it can stand up twice as straight.
    """
    gap = B // strands
    thick = max(2, gap - 3)
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=INK)
    for strand in range(strands):
        for y in range(B):
            x = (strand * gap + phase * lean + y * lean // B) % B
            for step in range(thick):
                shade = COPPER_LIGHT if step < max(1, thick // 3) else (
                    COPPER if step < thick - 1 else COPPER_DARK)
                px(draw, ox + (x + step) % B, oy + y, shade)
    # Only the outside of a rod wears a rail: inside the rod the winding runs on.
    if left_edge:
        column(draw, ox, oy, B, STEEL_DARK)
    if right_edge:
        column(draw, ox + B - 1, oy, B, STEEL_DARK)
    if top:
        band(draw, ox, oy, B, STEEL_LIGHT)
        band(draw, ox, oy + 1, B, STEEL)
    if bottom:
        band(draw, ox, oy + B - 2, B, STEEL)
        band(draw, ox, oy + B - 1, B, STEEL_DARK)


def cage(draw, ox, oy, left_edge, right_edge):
    """The banded ring from candidate A, which is the one that read as a ring."""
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
    if left_edge:
        column(draw, ox, oy, B, STEEL_LIGHT)
        column(draw, ox + 1, oy, B, STEEL_DARK)
    if right_edge:
        column(draw, ox + B - 2, oy, B, STEEL_DARK)
        column(draw, ox + B - 1, oy, B, STEEL_LIGHT)


def rod(strands, lean):
    wide, tall, ring = 5, 9, 2
    tile = Image.new("RGBA", (wide * B, (tall + ring) * B), (20, 22, 26, 255))
    draw = ImageDraw.Draw(tile)
    for row in range(ring):
        for cell in range(wide):
            cage(draw, cell * B, row * B, cell == 0, cell == wide - 1)
    for row in range(tall):
        for cell in range(wide):
            cable(draw, cell * B, (ring + row) * B, cell == 0, cell == wide - 1,
                  row == 0, row == tall - 1, strands, lean,
                  (tall - 1 - row) % max(1, (B // strands) // lean))
    return tile


def rod_sheet():
    leans = [("S2  thick strands, 8 px a block, one face", 2, 8),
             ("S2v thick strands, 4 px a block, two faces by course", 2, 4),
             ("S4  fine strands, 4 px a block, one face", 4, 4)]
    scale = 4
    tiles = [(name, rod(strands, lean)) for name, strands, lean in leans]
    cell_w = tiles[0][1].width * (scale + 1) + 24
    sheet = Image.new("RGBA", (len(tiles) * (cell_w + 24) + 24, tiles[0][1].height * scale + 48),
                      (18, 19, 23, 255))
    draw = ImageDraw.Draw(sheet)
    for index, (name, tile) in enumerate(tiles):
        x = 24 + index * (cell_w + 24)
        sheet.paste(tile.resize((tile.width * scale, tile.height * scale), Image.NEAREST), (x, 30))
        sheet.paste(tile, (x + tile.width * scale + 16, 30))
        draw.text((x, 10), name + "   (4x, then 1x)", fill=(226, 226, 230, 255))
    out = CANDIDATES / "tesla_rod_c.png"
    sheet.save(out)
    return out


# ---------------------------------------------------------------- the decking


def plate(draw, ox, oy):
    """The plain insulating plate every decking block starts from: flat, like the casing's own
    plain panel. Anything with a direction to it (stripes, a grain) turns a floor this big into
    corrugated iron."""
    draw.rectangle([ox, oy, ox + B - 1, oy + B - 1], fill=DECK)
    px(draw, ox + 4, oy + 9, DECK_MID)
    px(draw, ox + 11, oy + 3, DECK_MID)


def d_bolts(draw, ox, oy):
    for spot in ((3, 3), (12, 3), (3, 12), (12, 12)):
        px(draw, ox + spot[0], oy + spot[1], DECK_INK)
        px(draw, ox + spot[0] + 1, oy + spot[1], DECK_DARK)
        px(draw, ox + spot[0], oy + spot[1] + 1, DECK_DARK)


def d_drain(draw, ox, oy):
    for row in range(5, 11, 2):
        band(draw, ox + 4, oy + row, 8, DECK_INK)
        band(draw, ox + 4, oy + row + 1, 8, DECK_DARK)


def d_panel(draw, ox, oy):
    """An inspection panel: its outline and its four fixings, not a filled square. A solid block
    of colour is the loudest thing on a floor and there is no reason for it to be."""
    draw.rectangle([ox + 3, oy + 3, ox + 12, oy + 12], outline=DECK_DARK)
    for spot in ((5, 5), (10, 5), (5, 10), (10, 10)):
        px(draw, ox + spot[0], oy + spot[1], DECK_INK)


def d_earth(draw, ox, oy):
    draw.rectangle([ox + 6, oy + 6, ox + 9, oy + 9], fill=DECK_INK)
    draw.rectangle([ox + 7, oy + 7, ox + 8, oy + 8], fill=EARTH)


def d_tread(draw, ox, oy):
    for row in range(4, 13, 4):
        for x in range(4, 13, 4):
            shift = 2 if (row // 4) % 2 else 0
            px(draw, ox + x + shift, oy + row, DECK_LIGHT)
            px(draw, ox + x + shift + 1, oy + row, DECK_LIGHT)
            px(draw, ox + x + shift, oy + row + 1, DECK_DARK)
            px(draw, ox + x + shift + 1, oy + row + 1, DECK_DARK)


def d_seam(draw, ox, oy):
    band(draw, ox, oy + 8, B, DECK_INK)
    band(draw, ox, oy + 9, B, DECK_LIGHT)
    for x in range(2, B, 6):
        px(draw, ox + x, oy + 7, DECK_DARK)


def d_hatch(draw, ox, oy):
    draw.rectangle([ox + 2, oy + 2, ox + 13, oy + 13], outline=DECK_INK)
    draw.rectangle([ox + 3, oy + 3, ox + 12, oy + 12], fill=DECK_MID)
    band(draw, ox + 4, oy + 7, 8, DECK_DARK)
    band(draw, ox + 4, oy + 8, 8, DECK_LIGHT)
    px(draw, ox + 11, oy + 11, DECK_INK)


def d_grain(draw, ox, oy):
    for spot in ((2, 5), (6, 2), (9, 11), (13, 6), (5, 13)):
        px(draw, ox + spot[0], oy + spot[1], DECK_MID)
        px(draw, ox + spot[0] + 1, oy + spot[1] + 1, DECK_DARK)


SETS = {
    "P1 utility  (bolts, drain, panel, earth stud)":
        [(None, 56), (d_bolts, 18), (d_drain, 12), (d_panel, 9), (d_earth, 5)],
    "P2 worn floor  (grain, tread patch, bolts, hatch)":
        [(None, 52), (d_grain, 20), (d_tread, 13), (d_bolts, 10), (d_hatch, 5)],
    "P3 laid sheets  (seam, bolts, few panels, earth stud)":
        [(None, 58), (d_seam, 22), (d_bolts, 12), (d_panel, 4), (d_earth, 4)],
}


def pick(details, x, z):
    """The casing's own trick: a hash of the position, so a wall is stable and unpatterned."""
    hashed = (x * 374_761_393 + z * 668_265_263) & 0x7FFFFFFF
    hashed = (hashed ^ (hashed >> 13)) * 1_274_126_177 & 0x7FFFFFFF
    roll = (hashed >> 7) % sum(share for _, share in details)
    for detail, share in details:
        if roll < share:
            return detail
        roll -= share
    return None


def deck_patch(details, blocks, seed):
    tile = Image.new("RGBA", (blocks * B, blocks * B), (20, 22, 26, 255))
    draw = ImageDraw.Draw(tile)
    for z in range(blocks):
        for x in range(blocks):
            ox, oy = x * B, z * B
            plate(draw, ox, oy)
            detail = pick(details, x + seed, z + seed * 7)
            if detail is not None:
                detail(draw, ox, oy)
    return tile


def decking_sheet():
    close, far = 8, 40
    scale = 4
    cell_w = close * B * scale + far * B + 36
    cell_h = max(close * B * scale, far * B) + 34
    sheet = Image.new("RGBA", (cell_w + 36, len(SETS) * (cell_h + 12) + 12), (18, 19, 23, 255))
    draw = ImageDraw.Draw(sheet)
    for index, (name, details) in enumerate(SETS.items()):
        top = 12 + index * (cell_h + 12)
        draw.text((18, top), name + "   (left: 8x8 blocks at 4x, right: 40x40 at 1x)",
                  fill=(226, 226, 230, 255))
        near = deck_patch(details, close, index * 11)
        sheet.paste(near.resize((close * B * scale, close * B * scale), Image.NEAREST), (18, top + 16))
        wide = deck_patch(details, far, index * 11 + 3)
        sheet.paste(wide, (18 + close * B * scale + 18, top + 16))
    out = CANDIDATES / "decking_candidates.png"
    sheet.save(out)
    return out


if __name__ == "__main__":
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    print(rod_sheet())
    print(decking_sheet())
