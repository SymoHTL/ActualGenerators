"""Candidates for the steel ingot and the hammer, and the shipping of the picks.

Symo, 2026-09-09 (in game): "we also need new textures for the steel ingot and for the hammer".
The first steel ingot was a flat blob with a ragged tail and the hammer a box on a stick. Three
of each, drawn as pixel maps, on one sheet at 8x with the 1x beside it:

    python art/mockups/generate_steel_and_hammer.py            -> candidates/steel_hammer.png
    python art/mockups/generate_steel_and_hammer.py --ship B    -> textures/item/hammer.png

Ingots: A a bar seen from the front-left, vanilla's slant, a light top edge; B the same bar a
course thicker with a brushed streak across the top face; C a longer, flatter slab. Hammers: A a
six-by-six sledge head on a diagonal handle, vanilla's tool diagonal; B a longer, flatter head
with the handle wrapped under it; C a straight-down head on a vertical handle, a mallet.

He picked C and C. The ingot's pick was overtaken on 2026-12-08, when the ores brought three
more ingots: "bro the ingots have to be actual minecraft style ingots???", and of the steel
slab I had left alone, "nono touch it". The steel ingot is the same bar as the other three
now, drawn and checked by generate_ore_textures.py, and this script ships the hammer only;
the three ingot candidates stay on the sheet as the record of what was on offer.
"""

import sys
from pathlib import Path

from PIL import Image

from generate_blast_furnace_textures import STEEL, WOOD
from generate_item_mockups import Canvas

ROOT = Path(__file__).resolve().parents[2]
ITEMS = ROOT / "src/main/resources/assets/actualgenerators/textures/item"
CANDIDATES = ROOT / "art/mockups/candidates"

# The strap round B's handle and the wrap on C's: a darker leather.
LEATHER = [(40, 26, 14), (66, 42, 22), (96, 62, 34), (124, 84, 48), (150, 108, 68)]

INGOTS = {
    "A": (
        "................",
        "................",
        "................",
        "................",
        "......44444444..",
        ".....433333332..",
        "....4333333322..",
        "...43333333222..",
        "...22222222221..",
        "...2222222221...",
        "...222222221....",
        "...11111111.....",
        "................",
        "................",
        "................",
        "................",
    ),
    "B": (
        "................",
        "................",
        "................",
        ".......4444444..",
        "......43333332..",
        ".....4333433322.",
        "....433433332222",
        "...4334333322221",
        "...3333333222221",
        "...222222222221.",
        "...22222222221..",
        "...2222222221...",
        "...1111111111...",
        "................",
        "................",
        "................",
    ),
    "C": (
        "................",
        "................",
        "................",
        "................",
        "................",
        ".....4444444444.",
        "....43334333332.",
        "...4333433333322",
        "..43334333333222",
        "..22222222222221",
        "..2222222222221.",
        "..111111111111..",
        "................",
        "................",
        "................",
        "................",
    ),
}

# Digits index the ramp; 'w' rows are the handle (wood), 'l' the leather, digits in the head steel.
HAMMERS = {
    "A": (
        "................",
        "........444444..",
        "........433332..",
        "........433332..",
        "........433332..",
        "........322221..",
        "........311111..",
        ".........w......",
        "........ww......",
        ".......ww.......",
        "......ww........",
        ".....ww.........",
        "....ww..........",
        "...ww...........",
        "..w.............",
        "................",
    ),
    "B": (
        "................",
        "......44444444..",
        "......43333332..",
        "......43333332..",
        "......32222221..",
        "......31111111..",
        "........ll......",
        ".......ll.......",
        "......ww........",
        ".....ww.........",
        "....ww..........",
        "...ww...........",
        "..ww............",
        ".ww.............",
        "................",
        "................",
    ),
    "C": (
        "................",
        "...4444444444...",
        "...4333333332...",
        "...4333333332...",
        "...3222222221...",
        "...3111111111...",
        ".......ww.......",
        ".......ww.......",
        ".......ll.......",
        ".......ll.......",
        ".......ll.......",
        ".......ww.......",
        ".......ww.......",
        ".......ww.......",
        ".......ww.......",
        "................",
    ),
}


def ingot(letter):
    c = Canvas()
    c.paint(INGOTS[letter], STEEL)
    return c


def hammer(letter):
    """The head in steel, the handle in wood, its grip in leather; the handle shades down its length."""
    c = Canvas()
    rows = HAMMERS[letter]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "w":
                # Lighter towards the head, darker towards the end, and the right edge of a
                # two-wide handle a shade darker than its left.
                level = 3 if y < 10 else 2
                if x + 1 < 16 and row[x + 1] != "w":
                    level -= 1
                c.dot(x, y, WOOD[level])
            elif ch == "l":
                level = 3 if x + 1 < 16 and row[x + 1] == "l" else 2
                c.dot(x, y, LEATHER[level])
            else:
                c.dot(x, y, STEEL[int(ch)])
    return c


def sheet():
    scale = 8
    cell = 16 * scale + 16 + 8
    out = Image.new("RGBA", (cell * 3 + 16, cell * 2 + 40), (18, 19, 23, 255))
    for row, (kind, make) in enumerate((("ingot", ingot), ("hammer", hammer))):
        for column, letter in enumerate("ABC"):
            img = make(letter).img
            x = 16 + column * cell
            y = 32 + row * cell
            out.alpha_composite(img.resize((16 * scale, 16 * scale), Image.NEAREST), (x, y))
            out.alpha_composite(img, (x + 16 * scale + 4, y))
            out.alpha_composite(img.resize((32, 32), Image.NEAREST), (x + 16 * scale + 4, y + 20))
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    path = CANDIDATES / "steel_hammer.png"
    out.save(path)
    return path


def ship(hammer_pick):
    hammer(hammer_pick).img.save(ITEMS / "hammer.png")
    print(f"shipped hammer {hammer_pick}")


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "--ship":
        ship(sys.argv[2].upper())
    else:
        print(sheet())
