"""Mockup textures for the Crude Blast Furnace and what it makes: the refractory brick wall
(Symo's pick, C "strapped brick" from candidates/blast_furnace.png), the controller's front, and
the items -- the two new dusts, the blend, the magnet, the wrench. Run from the repo root:

    python art/mockups/generate_blast_furnace_textures.py

The loose brick block is a plain running bond; the formed texture and the connected panel are the
strapped bond, so a wall that has come together reads as one strapped surface and a loose block
does not. The strap rows sit on a course line and the bond repeats every four rows, so the tile
meets itself and its neighbours whichever way it is laid.

The steel ingot and the hammer were first drawn here and are not any more: a file has ONE
script that writes it, or the last one run wins and a pick is gone. The steel ingot is
generate_ore_textures.py's bar, the hammer generate_steel_and_hammer.py's pick. WOOD stays
here, and so does the name STEEL, which five scripts import from here; STEEL itself is defined
in generate_item_mockups.py, whose Machine Frame and Filter are steel and which cannot import
from this script (this one imports from it). The wrench is Symo's pick B of
candidates/tools.png (2026-12-13).
"""

from generate_blast_furnace_candidates import MORTAR, REFRACTORY, running_bond
from generate_item_mockups import BLOCK_DIR, CASING, STEEL, Canvas, HEAT, SILVER, TRIM, metal_dust

COAL = [(14, 14, 16), (30, 30, 34), (50, 50, 56), (72, 72, 80), (98, 98, 108)]
CHALK = [(150, 150, 140), (190, 190, 180), (220, 220, 210), (238, 238, 230), (250, 250, 246)]
RED = [(96, 18, 18), (150, 30, 30), (200, 48, 44), (232, 88, 80), (248, 150, 140)]
BLUE = [(18, 34, 96), (30, 58, 150), (48, 92, 200), (88, 136, 232), (150, 190, 248)]
WOOD = [(58, 38, 20), (94, 62, 32), (134, 92, 48), (170, 124, 70), (204, 160, 104)]


def refractory_bricks():
    running_bond(REFRACTORY, MORTAR).save("refractory_bricks", BLOCK_DIR)
    strapped = running_bond(REFRACTORY, MORTAR, band=True)
    strapped.save("refractory_bricks_formed", BLOCK_DIR)
    strapped.save("refractory_bricks_panel", BLOCK_DIR)


def crude_blast_furnace_front(formed):
    """The controller: an iron-framed tap hole in the brick. Formed, the hole glows."""
    c = running_bond(REFRACTORY, MORTAR, band=formed)
    # The frame, then the opening.
    c.rect(4, 4, 11, 12, TRIM[2])
    c.hline(4, 11, 4, TRIM[3])
    c.vline(4, 4, 12, TRIM[3])
    c.hline(4, 11, 12, TRIM[0])
    c.vline(11, 4, 12, TRIM[0])
    for x in range(4, 12, 2):
        c.dot(x, 4, TRIM[4])
        c.dot(x, 12, TRIM[1])
    c.rect(5, 5, 10, 11, COAL[0] if not formed else HEAT[0])
    if formed:
        c.paint([
            "011110",
            "122221",
            "123321",
            "123321",
            "122221",
            "011110",
        ], HEAT, 5, 5)
        c.dot(7, 8, HEAT[4])
    else:
        c.paint([
            "100001",
            "011110",
            "011110",
            "011110",
            "011110",
            "100001",
        ], COAL, 5, 5)
    c.save("crude_blast_furnace_front_formed" if formed else "crude_blast_furnace_front", BLOCK_DIR)


def calcite_blend():
    """The chalk heap with coal ground through it: eight parts chalk to one of coal, and it shows."""
    c = Canvas()
    c.paint(metal_dust.ART, CHALK)
    for x, y in ((6, 6), (9, 8), (4, 10), (11, 10), (7, 11), (12, 12), (3, 12), (8, 9)):
        c.dot(x, y, COAL[1])
    c.save("calcite_blend")


MAGNET = (
    "................",
    "................",
    "...4444..4444...",
    "...4334..4334...",
    "...3223..3223...",
    "...3223..3223...",
    "...3223..3223...",
    "...2112..2112...",
    "...2112..2112...",
    "...2112..2112...",
    "...21122211.2...",
    "...2111111112...",
    "....21111112....",
    ".....211112.....",
    "................",
    "................",
)


def magnet():
    """A horseshoe: the two poles red and blue, the way every drawing of one since 1900 has them."""
    c = Canvas()
    # Painted twice: the left leg red, the right leg blue, the bend steel.
    for y, row in enumerate(MAGNET):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            level = int(ch)
            if y <= 6:
                ramp = RED if x < 8 else BLUE
            else:
                ramp = STEEL
            c.dot(x, y, ramp[level])
    c.save("magnet")


WRENCH = (
    "................",
    ".........4330...",
    "........4210....",
    "........310...0.",
    "........3210.40.",
    "........3222310.",
    "........3111110.",
    ".......4100000..",
    ".....VUS0.......",
    "....VTSR........",
    "...VTTSR........",
    "..VTTSR.........",
    ".VTfSR..........",
    ".USSR...........",
    ".RRR............",
    "................",
)


def wrench():
    """One open jaw on a steel shaft and a red grip with a hole to hang it by."""
    c = Canvas()
    c.paint_ramps(WRENCH, {"01234": STEEL, "RSTUV": RED, "fghij": CASING})
    c.save("wrench")


def main():
    refractory_bricks()
    crude_blast_furnace_front(False)
    crude_blast_furnace_front(True)
    metal_dust("coal_dust", COAL)
    metal_dust("calcite_dust", CHALK)
    calcite_blend()
    magnet()
    wrench()
    print("wrote the blast furnace textures")


if __name__ == "__main__":
    main()
