"""Mockups for the ores, their raw lumps, dusts, ingots and storage blocks (design/ores.md),
and the steel and constantan ingots, which are the same ingot as the others. Wolframite and
bauxite are ores; what is made of them is named for the metal (tungsten_dust, aluminum_ingot,
aluminum_block), the id spelt as the c: tag spells it.

    python art/mockups/generate_ore_textures.py              the textures, after check()
    python art/mockups/generate_ore_textures.py --preview    and build/ore-preview/*.png to look at
    python art/mockups/generate_ore_textures.py --candidates and the sheets to pick from (ore styles, ingots)
    python art/mockups/generate_ore_textures.py --selftest   check() seen failing on broken textures

An ore block is two layers in the model: the game's own stone or deepslate underneath, by
reference, and one of the overlays written here on top. So an overlay is grains on a clear
ground, the same file for both rocks, and no pixel of the game's stone is in this repo. The
preview lays the overlays on the game's textures read out of the dev environment's jar; it
goes under build/ (ignored by git) and is never committed.

Two ore styles are kept, ORE_PICK says which is written. "nuggets" is the game's own way of
drawing an ore: lumps wider than tall, bright along the top, a few specks between; the ores
differ in colour and in how the lumps are laid. "shapes" was the first sheet, a grain shape per
mineral (cubes, beads, threads, blades, nodules), which Symo found weird. Grains are pixel maps
placed by hand (a scatter by rule turns into a lattice at 16x). Light from the upper left.

check() is run before anything is written:
- an overlay keeps its border clear, so no grain is cut by a block's edge, and leaves most of
  the rock showing;
- a full block texture is drawn on a torus: drawn shifted, it is the first drawing rolled, so
  there is no seam for a wall to show;
- no two grains share a pixel, and no colour is outside art/palette.gpl;
- a recoloured texture (METAL_PICK) has every colour ON its metal's ramp: between two
  neighbouring shades of it, never beside it;
- every *_ingot.png in the mod's item textures is one this script writes: an ingot drawn
  somewhere else is an ingot that does not look like the others (three rounds, 2026-12-08);
- a ramp of UNLISTED that art/palette.gpl does not hold yet is let through, and every run
  prints its name and the lines to add (tungsten, aluminium and constantan, 2026-12-09: the
  session that drew them was not to write the palette file).

The ingots, the raw lumps and both kinds of block are the game's own iron ingot, raw iron, iron
block and raw iron block in our colours, which is what the game does itself (its gold and
copper ingots have the iron ingot's outline, pixel for pixel) and what nearly every mod does.
The four are read out of the dev environment's jar when this runs, so writing needs
`./gradlew build` to have run once; without the jar nothing is written and the script says so.
What was drawn by hand first is kept as METAL_PICK = "drawn". The ore overlays, the dusts and
the salt are drawn here either way.
"""

import sys
import zipfile
from io import BytesIO
from pathlib import Path

from PIL import Image

from generate_blast_furnace_textures import STEEL
from generate_item_mockups import METAL_DUST_ART, NICKEL, SILVER

ROOT = Path(__file__).resolve().parents[2]
BLOCKS = ROOT / "src/main/resources/assets/actualgenerators/textures/block"
ITEMS = ROOT / "src/main/resources/assets/actualgenerators/textures/item"
PALETTE = ROOT / "art/palette.gpl"
PREVIEW = ROOT / "build/ore-preview"
SIZE = 16
CLEAR = (0, 0, 0, 0)

# Ramps mirror art/palette.gpl, darkest first.
LEAD = [(33, 36, 46), (52, 57, 71), (74, 80, 96), (99, 106, 122), (131, 138, 154)]
WOLFRAMITE = [(22, 18, 20), (44, 34, 36), (74, 58, 56), (116, 94, 86), (168, 146, 134)]
BAUXITE = [(88, 30, 30), (130, 48, 40), (168, 74, 54), (200, 116, 84), (228, 176, 140)]
SALT = [(150, 112, 108), (192, 152, 146), (222, 190, 184), (240, 220, 214), (252, 244, 240)]
# The Electric Blast Furnace's metals (design/electric-blast-furnace.md). Tungsten is a blue
# steel, apart from lead's violet and steel's grey; aluminium a pale silver gone towards cyan,
# so its dust is not iron dust's twin (iron wears Silver); constantan, copper and nickel, a
# pale salmon between the two. generate_ebf_textures.py winds its second coil in CONSTANTAN.
TUNGSTEN = [(22, 27, 34), (40, 50, 62), (66, 80, 96), (102, 120, 138), (156, 176, 194)]
ALUMINUM = [(102, 114, 122), (144, 158, 166), (182, 196, 202), (210, 222, 226), (236, 244, 246)]
CONSTANTAN = [(92, 54, 46), (138, 86, 72), (182, 124, 104), (216, 164, 142), (240, 204, 186)]
# The Particle Collider's metal (design/new-machines.md): a teal no other metal here wears.
DARMSTADTIUM = [(14, 44, 48), (24, 78, 84), (44, 122, 126), (92, 172, 170), (172, 224, 214)]
# Ramps drawn with before their lines are in art/palette.gpl: palette() lets their colours
# through and says so on every run, with the lines to add, until the file has them.
UNLISTED = {"Tungsten": TUNGSTEN, "Aluminium": ALUMINUM, "Constantan": CONSTANTAN}

RAMPS = {"lead": LEAD, "nickel": NICKEL, "silver": SILVER, "wolframite": WOLFRAMITE, "bauxite": BAUXITE}
# What a metal is made into is named for the metal, not for its ore: wolframite gives tungsten
# and bauxite aluminum (the id spelt as the c: tag spells it). Each gets a dust, an ingot and a block.
METAL_RAMPS = {"lead": LEAD, "nickel": NICKEL, "silver": SILVER, "tungsten": TUNGSTEN, "aluminum": ALUMINUM}
INGOT_METALS = tuple(METAL_RAMPS)
# Every ingot of the mod is one bar; steel, constantan and darmstadtium have no ore, so they are
# here for their ingot alone (no dust, no block).
INGOT_RAMPS = {**METAL_RAMPS, "steel": STEEL, "constantan": CONSTANTAN, "darmstadtium": DARMSTADTIUM}
# lift and glints of a dust that would otherwise be another dust's twin
DUST_LOOK = {"silver": (1, ((5, 7), (8, 9), (4, 10), (10, 11), (7, 6)))}

# --- grains -------------------------------------------------------------------------------

CUBE3 = ("443.", "4320", "3210", ".000")
CUBE2 = ("43.", "320", ".00")
FLAKE = ("32",)

BEAD3 = (".4..", "4320", ".20.")
BEAD2 = ("43", "31")
BEAD_PAIR = ("43..", "3143", "..31")
SPECK = ("4",)

# Threads lie along the bedding, a pixel thick: a diagonal wire read as a letter at wall scale.
THREAD_A = (".444....", "4...43..", "......32")
THREAD_B = ("43....", "..443.", ".....3")
THREAD_C = ("...44", "443..")

# The pale edge is the whole upper side: most wolframite lies in deepslate, dark on dark.
BLADE6 = ("....44", "...410", "..410.", ".410..", "410...", "10....")
BLADE4 = ("..44", ".410", "410.", "10..")
BLADE_BACK = ("14...", "014..", ".014.", "..013", "...01")
CHIP = ("31", "10")

NODULE5 = (".443..", "443320", "433220", "332210", ".22100", "..000.")
NODULE4 = (".43.", "4332", "3221", ".210")
NODULE2 = ("43", "32")

# Style "nuggets": the way the game draws an ore. Five or six lumps, each wider than it is tall
# (the rock lies in beds), bright along the top and dark along the foot, light from the upper
# left; a few specks between them. Every ore is built of the same family of lumps; which ones it
# uses and how it lays them is its own (lead heavy, nickel small and many, silver long with
# glints, wolframite dark under a pale edge, bauxite big and close).
N_LONG = (".3443.", "343322", ".22110")
N_WIDE = ("3443.", "23321", ".2110")
N_MID = (".443", "3221")
N_TALL = ("344.", "2321", ".110")
N_SMALL = ("34.", "221")
N_PAIR = ("32",)
N_DOT = ("3",)
N_GLINT = ("4",)

NUGGETS = {
    "lead": (
        (N_LONG, 1, 1), (N_MID, 9, 2), (N_TALL, 11, 6), (N_WIDE, 4, 6), (N_SMALL, 1, 10),
        (N_LONG, 6, 11), (N_DOT, 13, 11), (N_PAIR, 2, 13), (N_DOT, 8, 4),
    ),
    "nickel": (
        (N_MID, 1, 1), (N_TALL, 7, 1), (N_SMALL, 12, 3), (N_SMALL, 3, 5), (N_MID, 8, 6),
        (N_TALL, 1, 9), (N_SMALL, 12, 9), (N_MID, 6, 10), (N_SMALL, 10, 13), (N_PAIR, 3, 13),
        (N_DOT, 6, 8), (N_DOT, 13, 6),
    ),
    "silver": (
        (N_LONG, 2, 1), (N_MID, 10, 2), (N_SMALL, 1, 6), (N_WIDE, 6, 6), (N_MID, 11, 9),
        (N_TALL, 2, 10), (N_LONG, 7, 12), (N_GLINT, 13, 6), (N_GLINT, 5, 5), (N_GLINT, 1, 13),
    ),
    "wolframite": (
        (N_WIDE, 1, 1), (N_LONG, 8, 2), (N_MID, 3, 6), (N_TALL, 9, 7), (N_LONG, 1, 10),
        (N_MID, 9, 12), (N_DOT, 7, 9), (N_PAIR, 13, 11), (N_DOT, 7, 4),
    ),
    "bauxite": (
        (N_LONG, 1, 1), (N_WIDE, 9, 1), (N_TALL, 5, 5), (N_LONG, 9, 7), (N_WIDE, 1, 8),
        (N_TALL, 6, 10), (N_MID, 11, 12), (N_SMALL, 1, 12), (N_DOT, 7, 3),
    ),
}

# Style "shapes": a grain shape per mineral (cubes, beads, threads, blades, nodules). The first
# sheet; Symo, 2026-12-08: "the ores also look kinda weird".
SHAPES = {
    "lead": (
        (CUBE3, 2, 1), (CUBE2, 10, 2), (CUBE2, 6, 6), (CUBE3, 10, 8),
        (CUBE2, 1, 9), (CUBE3, 5, 11), (FLAKE, 13, 6), (FLAKE, 12, 13),
    ),
    "nickel": (
        (BEAD_PAIR, 2, 2), (BEAD2, 9, 1), (BEAD3, 11, 4), (BEAD_PAIR, 6, 7), (BEAD2, 2, 8),
        (BEAD3, 1, 11), (BEAD_PAIR, 10, 11), (BEAD2, 6, 12), (BEAD2, 7, 3), (SPECK, 13, 9),
        (SPECK, 4, 6),
    ),
    "silver": (
        (THREAD_A, 2, 2), (THREAD_B, 9, 1), (THREAD_C, 9, 5), (THREAD_B, 1, 7),
        (THREAD_A, 6, 10), (THREAD_C, 2, 12), (SPECK, 12, 8), (SPECK, 4, 5), (SPECK, 10, 14),
    ),
    "wolframite": (
        (BLADE6, 1, 1), (BLADE4, 8, 1), (BLADE_BACK, 9, 6), (BLADE4, 2, 8),
        (BLADE6, 5, 9), (CHIP, 12, 12), (CHIP, 13, 2),
    ),
    "bauxite": (
        (NODULE5, 1, 1), (NODULE4, 9, 2), (NODULE5, 8, 8), (NODULE4, 2, 9),
        (NODULE2, 13, 6), (NODULE2, 6, 13), (NODULE2, 7, 6),
    ),
}

ORE_STYLES = {"nuggets": NUGGETS, "shapes": SHAPES}
# What is written into the mod. Mine until Symo picks from the candidates sheet.
ORE_PICK = "nuggets"
OVERLAYS = ORE_STYLES[ORE_PICK]

# The ingot. Symo, 2026-12-08: "the ingots dont look like ingots", then "bro the ingots have to
# be actual minecraft style ingots???". So: the game's idiom, drawn here as a box in the game's
# own view (lying aslant, rising to the right, seen from above its near long side), the top lit,
# a bright ridge where the top meets the sides, the long side in shade, a dark outline. The
# first sheet used the steel ingot's slab; a second try was a striped ribbon. The slab itself
# (his pick C of 2026-09-09) I had left as it was, and said so: "nono touch it". So steel too.
INGOT_BAR = (
    "................",
    "................",
    "................",
    "..........111...",
    ".......1113331..",
    "....11133333331.",
    ".111333333333440",
    ".143333333444220",
    ".124333444222110",
    ".122444222111110",
    ".012222111111000",
    "..01111111000...",
    "...0111000......",
    "....000.........",
    "................",
    "................",
)

# Third round, the same day: "1 question basically every mod just picks iron and changes its
# color, why dont we do that?" There was no reason not to: the rule is against copying another
# MOD's art, and the game's own gold and copper ingots are its iron ingot recoloured. So
# "recolour" is the game's iron ingot with each of its greys put where it falls on the metal's
# ramp, and "drawn" is the bar above. He was shown both, and the raw lumps and the blocks done
# the same way beside the drawn ones as an offer: "ALL". So the one pick covers the ingot, the
# raw lump, the block and the raw block of every metal.
METAL_STYLES = ("recolour", "drawn")
METAL_PICK = "recolour"

# --- full blocks --------------------------------------------------------------------------

FACET5 = ("44443", "43332", "43332", "43322", "32221")
FACET4 = ("4443", "4332", "4322", "3221")
FACET3 = ("443", "432", "321")
FACET_WIDE = ("444443", "433332", "433322", "322221")
FACET2 = ("43", "32")
GRIT = ("1",)

ROCK_SALT = (
    (FACET5, 1, 1), (FACET_WIDE, 8, 0), (FACET4, 13, 5), (FACET3, 3, 7), (FACET5, 7, 5),
    (FACET4, 1, 11), (FACET_WIDE, 6, 11), (FACET3, 13, 10), (FACET3, 14, 14),
    (FACET2, 6, 2), (FACET2, 4, 15), (FACET2, 0, 9),
    (GRIT, 6, 0), (GRIT, 14, 3), (GRIT, 6, 9), (GRIT, 12, 9), (GRIT, 5, 13), (GRIT, 12, 15),
    (GRIT, 0, 4), (GRIT, 11, 4),
)

LUMP6 = (".4443.", "443332", "433322", "433221", "332211", ".2211.")
LUMP5 = (".443.", "44332", "43322", "33221", ".221.")
LUMP4 = (".43.", "4332", "3221", ".21.")
LUMP2 = ("43", "32")
PIT = ("0",)

RAW_BLOCK = (
    (LUMP6, 0, 0), (LUMP5, 6, 1), (LUMP5, 11, 0), (LUMP4, 12, 5), (LUMP6, 5, 6),
    (LUMP5, 0, 6), (LUMP5, 11, 9), (LUMP4, 1, 11), (LUMP5, 5, 12), (LUMP2, 10, 14),
    (LUMP2, 13, 14), (PIT, 6, 5), (PIT, 11, 7), (PIT, 12, 8), (PIT, 0, 11), (PIT, 5, 11),
    (PIT, 10, 13), (PIT, 12, 14), (PIT, 0, 15), (PIT, 15, 4), (PIT, 0, 5),
)

# The Block of Salt: sixteen small cubes, a few of them a shade down so it is not graph paper.
SALT_CUBE = ("4443", "4332", "4332", "3221")
SALT_CUBE_DULL = ("3332", "3221", "3221", "2110")
SALT_DULL_CELLS = {(1, 0), (3, 1), (0, 2), (2, 3)}

# A raw lump: one body for all five, each wearing its own ore's grains.
RAW_BODY = (
    "................",
    "................",
    ".....0000.......",
    "....0332200.....",
    "...033222110....",
    "..03322221110...",
    "..03222221110...",
    ".032222211110...",
    ".0322222111100..",
    ".0222221111100..",
    ".0222211111000..",
    "..01111110000...",
    "...00111000.....",
    ".....0000.......",
    "................",
    "................",
)
RAW_GRAINS = {
    "lead": ((CUBE3, 3, 4), (CUBE2, 8, 5), (CUBE2, 5, 8)),
    "nickel": ((BEAD3, 3, 4), (BEAD2, 8, 5), (BEAD2, 4, 8), (BEAD2, 8, 9), (SPECK, 6, 7)),
    "silver": ((THREAD_A, 3, 5), (THREAD_B, 4, 8), (SPECK, 9, 4)),
    "wolframite": ((BLADE6, 2, 4), (BLADE4, 7, 6)),
    "bauxite": ((NODULE4, 3, 4), (NODULE4, 7, 7), (NODULE2, 8, 4)),
}


# --- drawing ------------------------------------------------------------------------------


class Overlap(Exception):
    pass


def place(image, grains, ramp, wrap, shift=(0, 0)):
    """Lays the grains down; two grains on one pixel, or a grain off an unwrapped edge, raise."""
    px = image.load()
    taken = {}
    for index, (art, gx, gy) in enumerate(grains):
        for dy, row in enumerate(art):
            for dx, ch in enumerate(row):
                if ch == ".":
                    continue
                x, y = gx + dx + shift[0], gy + dy + shift[1]
                if wrap:
                    x, y = x % SIZE, y % SIZE
                elif not (0 <= x < SIZE and 0 <= y < SIZE):
                    raise Overlap(f"grain {index} leaves the tile at {x},{y}")
                if (x, y) in taken:
                    raise Overlap(f"grains {taken[(x, y)]} and {index} share pixel {x},{y}")
                taken[(x, y)] = index
                px[x, y] = ramp[int(ch)] + (255,)
    return image


def overlay(metal, grains=None, style=None):
    grains = grains or ORE_STYLES[style or ORE_PICK][metal]
    return place(Image.new("RGBA", (SIZE, SIZE), CLEAR), grains, RAMPS[metal], wrap=False)


def tile(grains, ramp, ground, shift=(0, 0), wrap=True):
    return place(Image.new("RGBA", (SIZE, SIZE), ramp[ground] + (255,)), grains, ramp, wrap, shift)


def rock_salt(shift=(0, 0)):
    return tile(ROCK_SALT, SALT, 2, shift)


def raw_block(metal, shift=(0, 0), style=None):
    if (style or METAL_PICK) == "recolour":
        return recolour(the_games("raw_iron_block", "block"), RAMPS[metal])
    return tile(RAW_BLOCK, RAMPS[metal], 1, shift)


def salt_block(shift=(0, 0)):
    cubes = [(SALT_CUBE_DULL if (cx, cy) in SALT_DULL_CELLS else SALT_CUBE, cx * 4, cy * 4)
             for cy in range(4) for cx in range(4)]
    return tile(cubes, SALT, 2, shift)


def metal_block(metal, style=None):
    """A cast block: a bevel all round and two grooves across, the way the game casts its own."""
    ramp = METAL_RAMPS[metal]
    if (style or METAL_PICK) == "recolour":
        return recolour(the_games("iron_block", "block"), ramp)
    image = Image.new("RGBA", (SIZE, SIZE), ramp[3] + (255,))
    px = image.load()
    for i in range(SIZE):
        px[i, 0] = ramp[4] + (255,)
        px[0, i] = ramp[4] + (255,)
    for i in range(SIZE):
        px[i, SIZE - 1] = ramp[1] + (255,)
        px[SIZE - 1, i] = ramp[1] + (255,)
    px[SIZE - 1, 0] = ramp[3] + (255,)
    px[0, SIZE - 1] = ramp[3] + (255,)
    px[SIZE - 1, SIZE - 1] = ramp[0] + (255,)
    for groove in (5, 10):
        for x in range(1, SIZE - 1):
            px[x, groove] = ramp[2] + (255,)
            px[x, groove + 1] = ramp[4] + (255,)
    for x in range(1, SIZE - 1):
        px[x, SIZE - 2] = ramp[2] + (255,)
    for y in range(1, SIZE - 1):
        px[SIZE - 2, y] = ramp[2] + (255,)
    return image


def raw_item(metal, style=None):
    ramp = RAMPS[metal]
    if (style or METAL_PICK) == "recolour":
        return recolour(the_games("raw_iron", "item"), ramp)
    image = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    place(image, ((RAW_BODY, 0, 0),), ramp, wrap=False)
    grains = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    place(grains, RAW_GRAINS[metal], ramp, wrap=False)
    image.alpha_composite(grains)
    return image


def luminance(rgb):
    return 0.299 * rgb[0] + 0.587 * rgb[1] + 0.114 * rgb[2]


def on_ramp(ramp, share):
    """The colour a share (0 darkest, 1 brightest) of the way up a ramp, between its two nearest shades."""
    at = share * (len(ramp) - 1)
    low = min(int(at), len(ramp) - 2)
    return tuple(round(a + (b - a) * (at - low)) for a, b in zip(ramp[low], ramp[low + 1]))


def recolour(source, ramp):
    """A texture of the game's in a ramp of ours: its darkest shade becomes the ramp's darkest, its
    brightest the brightest, and every shade between lands as far up the ramp as it was bright."""
    lights = [luminance(source.getpixel(spot)[:3]) for spot in opaque(source)]
    dark, bright = min(lights), max(lights)
    out = Image.new("RGBA", source.size, CLEAR)
    for spot in opaque(source):
        pixel = source.getpixel(spot)
        out.putpixel(spot, on_ramp(ramp, (luminance(pixel[:3]) - dark) / (bright - dark)) + (pixel[3],))
    return out


def the_games(name, kind):
    """A texture of the game's that something written here is made FROM: without it there is nothing to write."""
    image = vanilla(name, kind)
    if image is None:
        sys.exit(f"NOT WRITTEN: {kind}/{name}.png is not under build/moddev/artifacts; run ./gradlew build once")
    return image


def ingot(metal, style=None):
    if (style or METAL_PICK) == "recolour":
        return recolour(the_games("iron_ingot", "item"), INGOT_RAMPS[metal])
    return place(Image.new("RGBA", (SIZE, SIZE), CLEAR), ((INGOT_BAR, 0, 0),), INGOT_RAMPS[metal], wrap=False)


def dust(ramp, lift=0, glints=()):
    """The heap every dust of the mod is poured as. Iron dust has worn the Silver ramp since the
    first dusts, so silver's heap is drawn a shade up with glints on it: the two must not be twins."""
    art = tuple("".join(ch if ch == "." else str(min(4, int(ch) + lift)) for ch in row) for row in METAL_DUST_ART)
    image = place(Image.new("RGBA", (SIZE, SIZE), CLEAR), ((art, 0, 0),), ramp, wrap=False)
    for x, y in glints:
        image.putpixel((x, y), ramp[4] + (255,))
    return image


# --- the checks ---------------------------------------------------------------------------


def palette(unlisted=UNLISTED):
    """The colours of art/palette.gpl, and of every ramp in `unlisted` the file does not hold
    yet: those are let through and named on every run, with the lines that would add them."""
    colours = set()
    for line in PALETTE.read_text(encoding="utf-8").splitlines():
        parts = line.split()
        if len(parts) >= 3 and all(p.isdigit() for p in parts[:3]):
            colours.add(tuple(int(p) for p in parts[:3]))
    for name, ramp in unlisted.items():
        if not set(ramp) <= colours:
            print(f"NOT IN art/palette.gpl: the {name} ramp, let through until these lines are added:")
            print(f"# --- {name} ---")
            for shade, (r, g, b) in enumerate(ramp, start=1):
                print(f"{r:>3} {g:>3} {b:>3}\t{name} {shade}")
            colours |= set(ramp)
    return colours


def opaque(image):
    return [(x, y) for y in range(SIZE) for x in range(SIZE) if image.getpixel((x, y))[3] != 0]


def check_overlay(name, image):
    pixels = opaque(image)
    on_the_ring = [p for p in pixels if p[0] in (0, SIZE - 1) or p[1] in (0, SIZE - 1)]
    assert not on_the_ring, f"{name}: a grain on the block's edge at {on_the_ring[0]}"
    assert 40 <= len(pixels) <= 110, f"{name}: {len(pixels)} pixels of grain, the rock has to show (40 to 110)"


def check_tile(name, draw):
    plain = draw((0, 0))
    assert len(opaque(plain)) == SIZE * SIZE, f"{name}: a hole in a full block"
    for shift in ((5, 7), (11, 3)):
        moved = draw(shift)
        for y in range(SIZE):
            for x in range(SIZE):
                expected = plain.getpixel(((x - shift[0]) % SIZE, (y - shift[1]) % SIZE))
                assert moved.getpixel((x, y)) == expected, f"{name}: a seam, pixel {x},{y} at shift {shift}"


def check_palette(name, image, colours):
    for x, y in opaque(image):
        rgb = image.getpixel((x, y))[:3]
        assert rgb in colours, f"{name}: colour {rgb} at {x},{y} is not in art/palette.gpl"


def check_on_ramp(name, image, ramp):
    """Every colour of a recoloured texture lies between two neighbouring shades of its ramp."""
    for x, y in opaque(image):
        rgb = image.getpixel((x, y))[:3]
        near = min(max(abs(c - o) for c, o in zip(rgb, on_ramp(ramp, step / 400))) for step in range(401))
        assert near <= 1, f"{name}: colour {rgb} at {x},{y} is off its ramp by {near}"


def recoloured():
    """name -> the ramp it was recoloured onto; a texture not in here is drawn from the palette."""
    if METAL_PICK != "recolour":
        return {}
    out = {f"{metal}_ingot": ramp for metal, ramp in INGOT_RAMPS.items()}
    for metal, ramp in RAMPS.items():
        out[f"raw_{metal}"] = ramp
        out[f"raw_{metal}_block"] = ramp
    for metal in INGOT_METALS:
        out[f"{metal}_block"] = METAL_RAMPS[metal]
    return out


def check_every_ingot_is_ours(on_disk, written):
    """An ingot texture nobody here writes was drawn somewhere else, and not as the game's ingot."""
    for name in sorted(on_disk):
        assert name in written, (f"{name}.png is an ingot this script does not write: "
                                 "add its metal to INGOT_RAMPS, an ingot has one shape")


def everything():
    """name -> (directory, image); also the list check() walks."""
    out = {}
    for metal in RAMPS:
        out[f"{metal}_ore"] = (BLOCKS, overlay(metal))
        out[f"raw_{metal}_block"] = (BLOCKS, raw_block(metal))
        out[f"raw_{metal}"] = (ITEMS, raw_item(metal))
    for metal in INGOT_METALS:
        out[f"{metal}_block"] = (BLOCKS, metal_block(metal))
        out[f"{metal}_ingot"] = (ITEMS, ingot(metal))
        out[f"{metal}_dust"] = (ITEMS, dust(METAL_RAMPS[metal], *DUST_LOOK.get(metal, ())))
    out["steel_ingot"] = (ITEMS, ingot("steel"))
    out["constantan_ingot"] = (ITEMS, ingot("constantan"))
    out["darmstadtium_ingot"] = (ITEMS, ingot("darmstadtium"))
    out["rock_salt"] = (BLOCKS, rock_salt())
    out["salt_block"] = (BLOCKS, salt_block())
    out["salt"] = (ITEMS, dust(SALT))
    return out


def check():
    colours = palette()
    textures = everything()
    for metal in RAMPS:
        for style in ORE_STYLES:
            check_overlay(f"{metal}_ore ({style})", overlay(metal, style=style))
            check_palette(f"{metal}_ore ({style})", overlay(metal, style=style), colours)
        check_tile(f"raw_{metal}_block (drawn)", lambda shift, m=metal: raw_block(m, shift, "drawn"))
        check_palette(f"raw_{metal}_block (drawn)", raw_block(metal, style="drawn"), colours)
        check_palette(f"raw_{metal} (drawn)", raw_item(metal, "drawn"), colours)
    check_tile("rock_salt", rock_salt)
    check_tile("salt_block", salt_block)
    for metal in INGOT_METALS:
        check_palette(f"{metal}_block (drawn)", metal_block(metal, "drawn"), colours)
    for metal in INGOT_RAMPS:
        check_palette(f"{metal}_ingot (drawn)", ingot(metal, "drawn"), colours)
    check_every_ingot_is_ours({path.stem for path in ITEMS.glob("*_ingot.png")}, textures)
    ramps = recoloured()
    for name, (_, image) in textures.items():
        assert image.size == (SIZE, SIZE), f"{name}: {image.size}"
        if name in ramps:
            check_on_ramp(name, image, ramps[name])
        else:
            check_palette(name, image, colours)
    return textures


def selftest():
    """Each check on a texture broken on purpose; a check that passes one is not a check."""
    colours = palette()
    cases = []

    def fails(label, call, because):
        """Red only for the reason the case is about: a case that dies of something else proves nothing."""
        try:
            call()
        except (AssertionError, Overlap) as problem:
            cases.append((label, because in str(problem), str(problem)))
        else:
            cases.append((label, False, "passed a broken texture"))

    fails("a grain on the edge", lambda: check_overlay(
        "edge", overlay("lead", SHAPES["lead"] + ((FLAKE, 14, 7),))), "on the block's edge")
    fails("two grains on one pixel", lambda: overlay("lead", SHAPES["lead"] + ((CUBE2, 3, 2),)), "share pixel")
    fails("an overlay that hides the rock", lambda: check_overlay(
        "full", place(Image.new("RGBA", (SIZE, SIZE), CLEAR), ((RAW_BODY, 0, 0),), LEAD, wrap=False)),
        "the rock has to show")

    def clipped(shift):
        """A tile whose grains stop at the edge instead of coming round: the seam check_tile is for."""
        image = Image.new("RGBA", (SIZE, SIZE), SALT[2] + (255,))
        px = image.load()
        for art, gx, gy in ROCK_SALT:
            for dy, row in enumerate(art):
                for dx, ch in enumerate(row):
                    x, y = gx + dx + shift[0], gy + dy + shift[1]
                    if ch != "." and 0 <= x < SIZE and 0 <= y < SIZE:
                        px[x, y] = SALT[int(ch)] + (255,)
        return image

    fails("a full block cut at its edge", lambda: check_tile("clipped", clipped), "a seam")
    stray = rock_salt()
    stray.putpixel((3, 3), (255, 0, 255, 255))
    fails("a colour outside the palette", lambda: check_palette("stray", stray, colours), "not in art/palette.gpl")
    greys = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    for x in range(SIZE):
        greys.putpixel((x, 4), (x * 17, x * 17, x * 17, 255))
    beside = recolour(greys, LEAD)
    check_on_ramp("sixteen greys in lead", beside, LEAD)
    red, green, blue = beside.getpixel((9, 4))[:3]
    beside.putpixel((9, 4), (red + 6, green, blue, 255))
    fails("a recoloured shade beside its ramp", lambda: check_on_ramp("beside", beside, LEAD), "off its ramp")

    fails("an ingot drawn somewhere else", lambda: check_every_ingot_is_ours(
        {"lead_ingot", "tin_ingot"}, everything()), "an ingot this script does not write")

    for label, red, why in cases:
        print(("RED  " if red else "GREEN ") + label + ": " + why)
    return all(red for _, red, _ in cases)


# --- the sheet to look at -----------------------------------------------------------------


def vanilla(name, kind="block"):
    """The game's own texture out of the dev environment, for the preview only."""
    for jar in sorted((ROOT / "build/moddev/artifacts").glob("*client-extra*.jar")):
        with zipfile.ZipFile(jar) as archive:
            path = f"assets/minecraft/textures/{kind}/{name}.png"
            if path in archive.namelist():
                return Image.open(BytesIO(archive.read(path))).convert("RGBA")
    return None


def wall(image, scale, blocks=3):
    out = Image.new("RGBA", (SIZE * blocks, SIZE * blocks))
    for by in range(blocks):
        for bx in range(blocks):
            out.alpha_composite(image, (bx * SIZE, by * SIZE))
    return out.resize((SIZE * blocks * scale, SIZE * blocks * scale), Image.NEAREST)


def sheet(cells, name, background=(18, 19, 23, 255)):
    """cells: rows of images; laid out with a gap, written to build/ore-preview."""
    gap = 8
    width = max(sum(i.width + gap for i in row) for row in cells) + gap
    height = sum(max(i.height for i in row) + gap for row in cells) + gap
    out = Image.new("RGBA", (width, height), background)
    y = gap
    for row in cells:
        x = gap
        for image in row:
            out.alpha_composite(image, (x, y))
            x += image.width + gap
        y += max(i.height for i in row) + gap
    PREVIEW.mkdir(parents=True, exist_ok=True)
    path = PREVIEW / f"{name}.png"
    out.save(path)
    return path


def preview(textures):
    stone, deepslate = vanilla("stone"), vanilla("deepslate")
    if stone is None or deepslate is None:
        print("NOT PREVIEWED on the game's rock: no client-extra jar under build/moddev/artifacts; grey stands in")
        stone = stone or Image.new("RGBA", (SIZE, SIZE), (125, 125, 125, 255))
        deepslate = deepslate or Image.new("RGBA", (SIZE, SIZE), (80, 80, 82, 255))
    paths = []
    rows = []
    for metal in RAMPS:
        grains = textures[f"{metal}_ore"][1]
        row = []
        for rock in (stone, deepslate):
            block = rock.copy()
            block.alpha_composite(grains)
            row += [wall(block, 4), wall(block, 1)]
        rows.append(row)
    paths.append(sheet(rows, "ores"))
    names = ["rock_salt", "salt_block"] + [f"raw_{m}_block" for m in RAMPS] + [f"{m}_block" for m in INGOT_METALS]
    rows = [[wall(textures[n][1], 4), wall(textures[n][1], 1)] for n in names]
    paths.append(sheet([sum(rows[:5], []), sum(rows[5:], [])], "blocks"))
    slot = (139, 139, 139, 255)
    item_names = ([f"raw_{m}" for m in RAMPS] + [f"{m}_dust" for m in INGOT_METALS]
                  + [f"{m}_ingot" for m in INGOT_METALS] + ["salt"])
    big, small = [], []
    for n in item_names:
        cell = Image.new("RGBA", (SIZE, SIZE), slot)
        cell.alpha_composite(textures[n][1])
        big.append(cell.resize((SIZE * 6, SIZE * 6), Image.NEAREST))
        small.append(cell)
    paths.append(sheet([big, small], "items"))
    return paths


def label(text, width):
    from PIL import ImageDraw
    image = Image.new("RGBA", (width, 12), (18, 19, 23, 255))
    ImageDraw.Draw(image).text((0, 0), text, fill=(220, 220, 220, 255))
    return image


# A vein the way it sits in a cave wall: seven blocks of ore in six by four of rock.
VEIN = {(1, 0), (2, 0), (1, 1), (2, 1), (3, 1), (3, 2), (4, 2)}


def vein(rock, grains, scale):
    out = Image.new("RGBA", (SIZE * 6, SIZE * 4))
    for by in range(4):
        for bx in range(6):
            out.alpha_composite(rock, (bx * SIZE, by * SIZE))
            if (bx, by) in VEIN:
                out.alpha_composite(grains, (bx * SIZE, by * SIZE))
    return out.resize((out.width * scale, out.height * scale), Image.NEAREST)


def candidates():
    """The sheets Symo picks from: every ore style as a vein in both rocks, every ingot in every metal.
    Under build/ only: the game's own stone, deepslate and iron ingot are on them."""
    stone, deepslate = vanilla("stone"), vanilla("deepslate")
    if stone is None or deepslate is None:
        print("NOT SHOWN on the game's rock: no client-extra jar under build/moddev/artifacts; grey stands in")
        stone = stone or Image.new("RGBA", (SIZE, SIZE), (125, 125, 125, 255))
        deepslate = deepslate or Image.new("RGBA", (SIZE, SIZE), (80, 80, 82, 255))
    letters = dict(zip(ORE_STYLES, "AB"))
    paths = []
    for style in ORE_STYLES:
        rows = [[label(f"{letters[style]}  {style}: in stone, in deepslate, and both at the game's own size", 600)]]
        for metal in RAMPS:
            grains = overlay(metal, style=style)
            rows.append([vein(stone, grains, 3), vein(deepslate, grains, 3), vein(stone, grains, 1),
                         vein(deepslate, grains, 1)])
        paths.append(sheet(rows, f"candidates_ores_{letters[style]}"))
    slot = (139, 139, 139, 255)

    def in_slot(image):
        cell = Image.new("RGBA", (SIZE, SIZE), slot)
        cell.alpha_composite(image)
        return [cell.resize((SIZE * 6, SIZE * 6), Image.NEAREST), cell]

    said = {"recolour": "the game's iron one in our colours", "drawn": "drawn by hand"}

    def titled(letter, style, what):
        written = " (written)" if style == METAL_PICK else ""
        return [label(f"{letter}  {what}, {said[style]}{written}", 600)]

    rows = []
    for letter, style in zip("AB", METAL_STYLES):
        rows.append(titled(letter, style, f"ingots ({', '.join(INGOT_RAMPS)})"))
        rows.append([])
        for metal in INGOT_RAMPS:
            rows[-1] += in_slot(ingot(metal, style))
    rows.append([label("the game's own iron, gold and copper ingots", 600)])
    rows.append([])
    for other in ("iron_ingot", "gold_ingot", "copper_ingot"):
        theirs = vanilla(other, "item")
        if theirs is not None:
            rows[-1] += in_slot(theirs)
    paths.append(sheet(rows, "candidates_ingots"))

    rows = []
    for letter, style in zip("AB", METAL_STYLES):
        rows.append(titled(letter, style, "raw lumps"))
        rows.append([])
        for metal in RAMPS:
            rows[-1] += in_slot(raw_item(metal, style))
    paths.append(sheet(rows, "candidates_raw_lumps"))

    rows = []
    for letter, style in zip("AB", METAL_STYLES):
        rows.append(titled(letter, style, "blocks, then raw blocks"))
        rows.append([])
        for metal in INGOT_METALS:
            rows[-1] += [wall(metal_block(metal, style), 2), wall(metal_block(metal, style), 1)]
        rows.append([])
        for metal in RAMPS:
            rows[-1] += [wall(raw_block(metal, style=style), 2), wall(raw_block(metal, style=style), 1)]
    paths.append(sheet(rows, "candidates_blocks"))
    return paths


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    textures = check()
    for name, (directory, image) in textures.items():
        directory.mkdir(parents=True, exist_ok=True)
        image.save(directory / f"{name}.png")
    print(f"checked and wrote {len(textures)} textures")
    if "--preview" in sys.argv:
        for path in preview(textures):
            print(path)
    if "--candidates" in sys.argv:
        for path in candidates():
            print(path)


if __name__ == "__main__":
    main()
