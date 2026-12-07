"""Placeholder textures for Polymer Decking, the Tesla Array's insulated floor.

Three tiles, the same set every shell block needs: the loose block, the one it wears while the
structure stands, and the panel the connected model lays where a formed neighbour joins it. A
pale polymer plate with a bevel, bolted at the corners, and a moulded diamond in the middle so a
big floor of it does not read as one flat colour.

Mockups. Symo redraws the finals.

    python art/mockups/generate_decking_texture.py
"""
from pathlib import Path

from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/actualgenerators/textures/block"

FACE = (188, 191, 198)
LIGHT = (215, 218, 224)
DARK = (146, 150, 159)
DEEP = (118, 122, 131)
BOLT = (98, 102, 112)
LIVE = (108, 176, 196)


def plate(face, light, dark, deep, diamond=True):
    tile = Image.new("RGBA", (16, 16), face + (255,))
    draw = ImageDraw.Draw(tile)
    draw.line([(0, 0), (15, 0)], fill=light + (255,))
    draw.line([(0, 0), (0, 15)], fill=light + (255,))
    draw.line([(0, 15), (15, 15)], fill=deep + (255,))
    draw.line([(15, 0), (15, 15)], fill=deep + (255,))
    draw.rectangle([2, 2, 13, 13], outline=dark + (255,))
    if diamond:
        draw.polygon([(8, 4), (12, 8), (8, 12), (4, 8)], outline=dark + (255,))
        draw.point((8, 8), fill=deep + (255,))
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        draw.point((x, y), fill=BOLT + (255,))
    return tile


def main():
    plate(FACE, LIGHT, DARK, DEEP).save(OUT / "polymer_decking.png")

    # Formed: the same plate with the seam lit, so a standing structure reads as one surface.
    formed = plate(FACE, LIGHT, DARK, DEEP)
    draw = ImageDraw.Draw(formed)
    draw.line([(7, 4), (7, 11)], fill=LIVE + (255,))
    draw.line([(8, 4), (8, 11)], fill=LIVE + (255,))
    draw.point((7, 3), fill=LIGHT + (255,))
    draw.point((8, 3), fill=LIGHT + (255,))
    formed.save(OUT / "polymer_decking_formed.png")

    # The panel the connected model lays between two formed blocks: no bevel, it is mid-surface.
    plate(FACE, FACE, DARK, DARK, diamond=False).save(OUT / "polymer_decking_panel.png")
    print("wrote polymer_decking, _formed and _panel to", OUT)


if __name__ == "__main__":
    main()
