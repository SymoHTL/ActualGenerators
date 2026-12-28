"""Mockup textures for the Crude Blast Furnace and what it makes: the refractory brick wall
(the "strapped brick" of candidates/blast_furnace.png), the controller's front, and
the items -- the two new dusts and the blend. Run from the repo root:

    python art/mockups/generate_blast_furnace_textures.py

The loose brick block is a plain running bond; the formed texture and the connected panel are the
strapped bond, so a wall that has come together reads as one strapped surface and a loose block
does not. The strap rows sit on a course line and the bond repeats every four rows, so the tile
meets itself and its neighbours whichever way it is laid.

The steel ingot and the hammer were first drawn here and are not any more: a file has ONE
script that writes it, or the last one run wins and a pick is gone. The steel ingot is
generate_ore_textures.py's bar; the hammer, the magnet and the wrench are generate_holo_icons.py's. WOOD stays
here, and so does the name STEEL, which five scripts import from here; STEEL itself is defined
in generate_item_mockups.py, which cannot import from this script (this one imports from it).
"""

from generate_blast_furnace_candidates import MORTAR, REFRACTORY, running_bond
from generate_item_mockups import BLOCK_DIR, STEEL, Canvas, HEAT, SILVER, TRIM, metal_dust

COAL = [(14, 14, 16), (30, 30, 34), (50, 50, 56), (72, 72, 80), (98, 98, 108)]
CHALK = [(150, 150, 140), (190, 190, 180), (220, 220, 210), (238, 238, 230), (250, 250, 246)]
RED = [(96, 18, 18), (150, 30, 30), (200, 48, 44), (232, 88, 80), (248, 150, 140)]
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


def main():
    refractory_bricks()
    crude_blast_furnace_front(False)
    crude_blast_furnace_front(True)
    metal_dust("coal_dust", COAL)
    metal_dust("calcite_dust", CHALK)
    calcite_blend()
    print("wrote the blast furnace textures")


if __name__ == "__main__":
    main()
