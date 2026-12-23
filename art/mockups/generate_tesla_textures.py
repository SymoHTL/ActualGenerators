"""Writes the Tesla Array's block textures: the wound cable rod, its cage ring (side and top)
and Polymer Decking, from the candidates Symo picked (C for the rod, P3 for the decking).

The rod's strands lean eight pixels across a block, which is exactly the gap between them, so the
strand leaving one edge is the strand entering the next block: one texture, seamless sideways and
upwards, no variants and no model work. The decking is the casing's own trick — a plain plate plus
four detail tiles the connected model picks per block by a hash of its position — with the details
drawn inside the middle twelve pixels, since the rim is where a joined block draws its panel.

These are mockups, as every texture here is: correct size, shared palette, one light direction,
for Symo to redraw in Aseprite.

Run: python art/mockups/generate_tesla_textures.py
"""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
BLOCK = ROOT / "src" / "main" / "resources" / "assets" / "actualgenerators" / "textures" / "block"

B = 16
# The rim the connected model draws from the panel texture: a detail inside this is never cut.
RIM = 2

COPPER_LIGHT = (200, 118, 60)
COPPER = (167, 92, 46)
COPPER_DARK = (110, 58, 30)
STEEL_LIGHT = (198, 203, 212)
STEEL = (139, 147, 160)
STEEL_DARK = (74, 81, 92)
BODY = (46, 51, 59)
SPARK = (87, 199, 224)
SPARK_DARK = (40, 120, 150)
DEAD = (86, 94, 104)
DEAD_DARK = (58, 64, 73)
INK = (24, 26, 30)

DECK_LIGHT = (203, 208, 214)
DECK = (176, 182, 190)
DECK_MID = (150, 156, 165)
DECK_DARK = (108, 114, 124)
DECK_INK = (72, 78, 87)
EARTH = (232, 176, 74)


def image():
    return Image.new("RGBA", (B, B), (0, 0, 0, 0))


def px(draw, x, y, colour):
    draw.point((x % B, y % B), fill=colour)


def band(draw, y, colour, x0=0, width=B):
    draw.line([(x0, y), (x0 + width - 1, y)], fill=colour)


def save(picture, name):
    picture.save(BLOCK / f"{name}.png")
    return name


# ---------------------------------------------------------------- the rod


def cable(live):
    """Two thick strands wound on a dark core, leaning eight pixels across the block."""
    picture = image()
    draw = ImageDraw.Draw(picture)
    draw.rectangle([0, 0, B - 1, B - 1], fill=INK)
    for strand in range(2):
        for y in range(B):
            x = (strand * 8 + y // 2) % B
            for step, colour in enumerate((COPPER_LIGHT, COPPER_LIGHT, COPPER, COPPER, COPPER_DARK)):
                px(draw, x + step, y, colour)
            if live and y % 4 == 0:
                # A charge running the winding: only once the structure stands.
                px(draw, x + 5, y, SPARK_DARK)
                px(draw, x + 5, y + 1, SPARK)
    return picture


def bundle():
    """The end of a standing rod, however thick: the strands cut through, side by side, a charge
    on a few of them. A strand is three pixels and a gap of one, so the bundle runs on into the
    next block (Symo, 2026-12-23: "everythign needs conencted textures"; the loose block's end,
    a square wound round a core, made a grid of squares)."""
    picture = image()
    draw = ImageDraw.Draw(picture)
    draw.rectangle([0, 0, B - 1, B - 1], fill=INK)
    for row in range(4):
        for column in range(4):
            x, y = column * 4, row * 4
            draw.rectangle([x, y, x + 2, y + 2], fill=COPPER)
            draw.line([(x, y), (x + 1, y)], fill=COPPER_LIGHT)
            px(draw, x, y + 1, COPPER_LIGHT)
            px(draw, x + 2, y + 2, COPPER_DARK)
            px(draw, x + 1, y + 1, SPARK if (column + 2 * row) % 8 == 1 else COPPER_DARK)
    return picture


def rimmed(picture, outer_light, outer_dark, inner):
    """The picture where the structure ends: a rim two pixels wide round it, lit from the upper left."""
    picture = picture.copy()
    draw = ImageDraw.Draw(picture)
    draw.rectangle([1, 1, B - 2, B - 2], outline=inner)
    draw.line([(0, B - 1), (B - 1, B - 1)], fill=outer_dark)
    draw.line([(B - 1, 0), (B - 1, B - 1)], fill=outer_dark)
    draw.line([(0, 0), (B - 1, 0)], fill=outer_light)
    draw.line([(0, 0), (0, B - 1)], fill=outer_light)
    return picture


def cable_top(live):
    """The end of a loose rod: the strands cut through, wound round a dark core."""
    picture = image()
    draw = ImageDraw.Draw(picture)
    draw.rectangle([0, 0, B - 1, B - 1], fill=INK)
    draw.rectangle([1, 1, B - 2, B - 2], outline=COPPER_DARK)
    for ring, colour in ((2, COPPER), (3, COPPER_LIGHT), (4, COPPER)):
        draw.rectangle([ring, ring, B - 1 - ring, B - 1 - ring], outline=colour)
    draw.rectangle([6, 6, 9, 9], fill=SPARK_DARK if live else DEAD_DARK)
    if live:
        px(draw, 7, 7, SPARK)
        px(draw, 8, 8, SPARK)
    return picture


def cage(live):
    """A ring of capacitance: steel rails top and bottom running through every seam, the charge
    window between them. A ring is closed, so it needs no end post."""
    picture = image()
    draw = ImageDraw.Draw(picture)
    draw.rectangle([0, 0, B - 1, B - 1], fill=BODY)
    band(draw, 1, STEEL_LIGHT)
    band(draw, 2, STEEL)
    band(draw, 3, STEEL_DARK)
    band(draw, B - 4, STEEL_DARK)
    band(draw, B - 3, STEEL)
    band(draw, B - 2, STEEL_LIGHT)
    draw.rectangle([0, 5, B - 1, B - 6], fill=SPARK_DARK if live else DEAD_DARK)
    for x in range(1, B, 5):
        draw.line([(x, 5), (x, B - 6)], fill=SPARK if live else DEAD)
    for x in range(3, B, 5):
        px(draw, x, 2, STEEL_LIGHT)
        px(draw, x, B - 3, STEEL)
    return picture


def cage_top_mesh(live):
    """Candidate T3: the mesh a cage is: steel strands every four pixels,
    the charge showing through the holes once it is live. The rails on the side belong to the
    side. Symo, 2026-09-09: the side texture on top 'makes no sense'."""
    picture = image()
    draw = ImageDraw.Draw(picture)
    draw.rectangle([0, 0, B - 1, B - 1], fill=SPARK_DARK if live else BODY)
    for k in range(0, B, 4):
        draw.line([(k, 0), (k, B - 1)], fill=STEEL)
        draw.line([(k + 1, 0), (k + 1, B - 1)], fill=STEEL_DARK)
        draw.line([(0, k), (B - 1, k)], fill=STEEL)
        draw.line([(0, k + 1), (B - 1, k + 1)], fill=STEEL_DARK)
    for k in range(0, B, 4):
        for j in range(0, B, 4):
            px(draw, k, j, STEEL_LIGHT)
            if live and (k + j) % 8 == 0:
                px(draw, k + 2, j + 2, SPARK)
    return picture


def cage_top(live):
    """The top of a ring: a bolted steel plate, the charge at its centre once live. Picked off
    the sheet over the mesh, which is noise at deck scale, and the seam, which is a grid of boxes."""
    picture = image()
    draw = ImageDraw.Draw(picture)
    draw.rectangle([0, 0, B - 1, B - 1], fill=STEEL)
    band(draw, 0, STEEL_LIGHT)
    band(draw, B - 1, STEEL_DARK)
    draw.line([(0, 0), (0, B - 1)], fill=STEEL_LIGHT)
    draw.line([(B - 1, 0), (B - 1, B - 1)], fill=STEEL_DARK)
    for spot in ((3, 3), (12, 3), (3, 12), (12, 12)):
        px(draw, spot[0], spot[1], INK)
        px(draw, spot[0] + 1, spot[1] + 1, STEEL_DARK)
    draw.rectangle([7, 7, 8, 8], fill=SPARK if live else DEAD_DARK)
    return picture


def cage_plate():
    """The picked plate without its bevel, which is for where the ring ends: from block to block
    the ring is one plate, with its bolts and its charge."""
    picture = cage_top(True)
    draw = ImageDraw.Draw(picture)
    draw.rectangle([0, 0, B - 1, B - 1], outline=STEEL)
    return picture


def cage_top_seam(live):
    """Candidate T2: the plate with an inset seam, the ring's own rail seen edge-on."""
    picture = cage_top(live)
    draw = ImageDraw.Draw(picture)
    draw.rectangle([2, 2, B - 3, B - 3], outline=STEEL_DARK)
    draw.rectangle([3, 3, B - 4, B - 4], outline=STEEL_LIGHT)
    return picture


def candidates():
    """The three tops on a ring seen from above, 4x and 1x, for Symo to pick from. T1 is shipped."""
    out = ROOT / "art" / "mockups" / "candidates" / "cage_top.png"
    looks = [("T1  bolted plate (shipped)", cage_top), ("T2  plate with seam", cage_top_seam),
             ("T3  mesh", cage_top_mesh)]
    ring = 7
    sheet = Image.new("RGBA", (len(looks) * (ring * B * 4 + ring * B + 48) + 24, ring * B * 4 + 60), (18, 19, 23, 255))
    draw = ImageDraw.Draw(sheet)
    for index, (name, make) in enumerate(looks):
        tile = Image.new("RGBA", (ring * B, ring * B), (20, 22, 26, 255))
        live = make(True)
        for z in range(ring):
            for x in range(ring):
                on_ring = x in (0, ring - 1) or z in (0, ring - 1)
                if on_ring:
                    tile.paste(live, (x * B, z * B))
        x = 24 + index * (ring * B * 4 + ring * B + 48)
        sheet.paste(tile.resize((tile.width * 4, tile.height * 4), Image.NEAREST), (x, 40))
        sheet.paste(tile, (x + tile.width * 4 + 16, 40))
        draw.text((x, 16), name + "   (formed, 4x then 1x)", fill=(226, 226, 230, 255))
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)
    return out


# ---------------------------------------------------------------- the decking


def plate():
    """Flat, like the casing's plain panel: anything with a direction turns a deck this big into
    corrugated iron."""
    picture = image()
    draw = ImageDraw.Draw(picture)
    draw.rectangle([0, 0, B - 1, B - 1], fill=DECK)
    px(draw, 4, 9, DECK_MID)
    px(draw, 11, 3, DECK_MID)
    return picture


def deck_edge():
    """The loose block and the unformed face: the plate with its own bevel, since nothing joins it."""
    picture = plate()
    draw = ImageDraw.Draw(picture)
    draw.rectangle([0, 0, B - 1, B - 1], outline=DECK_MID)
    band(draw, 0, DECK_LIGHT)
    band(draw, B - 1, DECK_DARK)
    return picture


def deck_seam():
    """Laid sheets: the joint between two sheets, which is what the deck mostly shows."""
    picture = plate()
    draw = ImageDraw.Draw(picture)
    band(draw, 8, DECK_INK, RIM, B - 2 * RIM)
    band(draw, 9, DECK_LIGHT, RIM, B - 2 * RIM)
    for x in range(RIM + 1, B - RIM, 5):
        px(draw, x, 7, DECK_DARK)
    return picture


def deck_bolts():
    picture = plate()
    draw = ImageDraw.Draw(picture)
    for spot in ((3, 3), (12, 3), (3, 12), (12, 12)):
        px(draw, spot[0], spot[1], DECK_INK)
        px(draw, spot[0] + 1, spot[1], DECK_DARK)
        px(draw, spot[0], spot[1] + 1, DECK_DARK)
    return picture


def deck_panel():
    """An inspection panel: its outline and four fixings. Never a filled square — a solid block of
    colour is the loudest thing on a floor and buys nothing."""
    picture = plate()
    draw = ImageDraw.Draw(picture)
    draw.rectangle([3, 3, 12, 12], outline=DECK_DARK)
    for spot in ((5, 5), (10, 5), (5, 10), (10, 10)):
        px(draw, spot[0], spot[1], DECK_INK)
    return picture


def deck_earth():
    picture = plate()
    draw = ImageDraw.Draw(picture)
    draw.rectangle([6, 6, 9, 9], fill=DECK_INK)
    draw.rectangle([7, 7, 8, 8], fill=EARTH)
    return picture


def check():
    """The strand leaving the top of one block is the strand entering the next: the bottom row
    moved on by the slope's one step is the top row. A lean that is not a whole multiple of the
    strand gap fails here rather than stepping at every seam of a sheet Symo has to read."""
    picture = cable(False)
    top = [picture.getpixel((x, 0)) for x in range(B)]
    bottom = [picture.getpixel(((x - 1) % B, B - 1)) for x in range(B)]
    assert top == bottom, "the cable does not tile upwards"
    # The ends of the rod and of the ring run on both ways, and end in a rim that leaves their middle alone.
    ends = bundle()
    for x in range(B):
        for y in range(B):
            assert ends.getpixel((x, y))[:3] == INK or x % 4 != 3 and y % 4 != 3, f"a strand of the bundle over its gap at {x},{y}"
    for name, plain, rim in (("bundle", ends, bundle_end()), ("cage", cage_plate(), cage_top(True))):
        for y in range(B):
            for x in range(B):
                if RIM <= min(x, y) and max(x, y) < B - RIM:
                    assert plain.getpixel((x, y)) == rim.getpixel((x, y)), f"the {name}'s end is not its plate at {x},{y}"
        edge = [plain.getpixel((n, B - 1)) != rim.getpixel((n, B - 1)) for n in range(B)]
        assert sum(edge) >= B * 3 // 4, f"the {name}'s end has no rim"
    assert len({cage_plate().getpixel((n, m)) for n in range(B) for m in (0, B - 1)}) == 1, "the cage's plate has an edge"


def bundle_end():
    """The bundle where the rod ends: a copper clamp round it."""
    return rimmed(bundle(), COPPER_LIGHT, COPPER_DARK, INK)


def main():
    check()
    written = [
        save(cable(False), "tesla_coil"),
        save(cable(True), "tesla_coil_formed"),
        save(cable_top(False), "tesla_coil_top"),
        save(bundle_end(), "tesla_coil_top_formed"),
        save(bundle(), "tesla_coil_top_panel"),
        save(cage(False), "capacitance_cage"),
        save(cage(True), "capacitance_cage_formed"),
        save(cage_top(False), "capacitance_cage_top"),
        save(cage_top(True), "capacitance_cage_top_formed"),
        save(cage_plate(), "capacitance_cage_top_panel"),
        save(deck_edge(), "polymer_decking"),
        save(deck_edge(), "polymer_decking_formed"),
        save(plate(), "polymer_decking_panel"),
        save(deck_seam(), "polymer_decking_panel_1"),
        save(deck_bolts(), "polymer_decking_panel_2"),
        save(deck_panel(), "polymer_decking_panel_3"),
        save(deck_earth(), "polymer_decking_panel_4"),
    ]
    for name in written:
        print(name)
    print(candidates())


if __name__ == "__main__":
    main()
