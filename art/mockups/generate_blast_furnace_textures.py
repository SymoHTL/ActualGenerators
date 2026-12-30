"""Mockup textures for what the Crude Blast Furnace makes: the two new dusts and the blend. Run
from the repo root:

    python art/mockups/generate_blast_furnace_textures.py

Its brick wall and its front were drawn here too (the strapped brick, C of candidates/blast_furnace.png)
and are generate_ceramic_walls.py's since 2026-12-30.

The steel ingot and the hammer were first drawn here and are not any more: a file has ONE
script that writes it, or the last one run wins and a pick is gone. The steel ingot is
generate_ore_textures.py's bar; the hammer, the magnet and the wrench are generate_holo_icons.py's. WOOD stays
here, and so does the name STEEL, which four scripts import from here; STEEL itself is defined
in generate_item_mockups.py, which cannot import from this script (this one imports from it).
"""

from generate_item_mockups import STEEL, Canvas, metal_dust

COAL = [(14, 14, 16), (30, 30, 34), (50, 50, 56), (72, 72, 80), (98, 98, 108)]
CHALK = [(150, 150, 140), (190, 190, 180), (220, 220, 210), (238, 238, 230), (250, 250, 246)]
RED = [(96, 18, 18), (150, 30, 30), (200, 48, 44), (232, 88, 80), (248, 150, 140)]
WOOD = [(58, 38, 20), (94, 62, 32), (134, 92, 48), (170, 124, 70), (204, 160, 104)]


def calcite_blend():
    """The chalk heap with coal ground through it: eight parts chalk to one of coal, and it shows."""
    c = Canvas()
    c.paint(metal_dust.ART, CHALK)
    for x, y in ((6, 6), (9, 8), (4, 10), (11, 10), (7, 11), (12, 12), (3, 12), (8, 9)):
        c.dot(x, y, COAL[1])
    c.save("calcite_blend")


def main():
    metal_dust("coal_dust", COAL)
    metal_dust("calcite_dust", CHALK)
    calcite_blend()
    print("wrote the blast furnace textures")


if __name__ == "__main__":
    main()
