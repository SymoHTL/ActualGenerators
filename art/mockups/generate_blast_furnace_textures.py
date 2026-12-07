"""Mockup textures for the Crude Blast Furnace and what it makes: the refractory brick wall
(Symo's pick, C "strapped brick" from candidates/blast_furnace.png), the controller's front, and
the items -- steel, the two new dusts, the blend, the magnet, the hammer, the wrench. Run from the repo root:

    python art/mockups/generate_blast_furnace_textures.py

The loose brick block is a plain running bond; the formed texture and the connected panel are the
strapped bond, so a wall that has come together reads as one strapped surface and a loose block
does not. The strap rows sit on a course line and the bond repeats every four rows, so the tile
meets itself and its neighbours whichever way it is laid.
"""

from generate_blast_furnace_candidates import MORTAR, REFRACTORY, running_bond
from generate_item_mockups import BLOCK_DIR, Canvas, HEAT, SILVER, TRIM, metal_dust

COAL = [(14, 14, 16), (30, 30, 34), (50, 50, 56), (72, 72, 80), (98, 98, 108)]
CHALK = [(150, 150, 140), (190, 190, 180), (220, 220, 210), (238, 238, 230), (250, 250, 246)]
STEEL = [(44, 48, 56), (78, 84, 94), (118, 126, 138), (160, 168, 180), (206, 212, 222)]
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


INGOT = (
    "................",
    "................",
    "................",
    "................",
    "........4444....",
    "......443333....",
    "....4433333322..",
    "..44333333222...",
    ".4333333222.1...",
    ".433332222.1....",
    ".43322221.1.....",
    ".322221.11......",
    ".12111.1........",
    "..1111..........",
    "................",
    "................",
)


def steel_ingot():
    c = Canvas()
    c.paint(INGOT, STEEL)
    c.save("steel_ingot")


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


HAMMER = (
    "................",
    "....44444.......",
    "....43333.......",
    "....433332......",
    "....433332......",
    "....322222......",
    "....322221......",
    "....311111......",
    "........3.......",
    "........3.......",
    "........2.......",
    "........2.......",
    "........2.......",
    "........1.......",
    "........1.......",
    "................",
)


def hammer():
    """An iron head on a stick, the shape every mod's hammer has had since IC2's."""
    c = Canvas()
    for y, row in enumerate(HAMMER):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            c.dot(x, y, (STEEL if y < 8 else WOOD)[int(ch)])
    c.save("hammer")


WRENCH = (
    "................",
    "...........4..4.",
    "...........4..4.",
    "...........4334.",
    "..........43334.",
    ".........433332.",
    "........43332...",
    ".......43332....",
    "......43332.....",
    ".....43332......",
    "....43332.......",
    "...43332........",
    "..43332.........",
    ".43332..........",
    ".3322...........",
    "................",
)


def wrench():
    """An open jaw on a diagonal bar, the shape IC2 gave every wrench since."""
    c = Canvas()
    for y, row in enumerate(WRENCH):
        for x, ch in enumerate(row):
            if ch != ".":
                c.dot(x, y, STEEL[int(ch)])
    c.save("wrench")


def main():
    refractory_bricks()
    crude_blast_furnace_front(False)
    crude_blast_furnace_front(True)
    steel_ingot()
    metal_dust("coal_dust", COAL)
    metal_dust("calcite_dust", CHALK)
    calcite_blend()
    magnet()
    hammer()
    wrench()
    print("wrote the blast furnace textures")


if __name__ == "__main__":
    main()
