"""Mockup textures for two items the Refinery and the Chemical Reactor make: Polymer and Lithium Carbonate; the Circuit Board is
generate_holo_icons.py's. The Distillation Tray, the Reactor Glass and the two controllers' fronts
were drawn here and are generate_ceramic_walls.py's since 2026-12-30. Run from the repo root:

    python art/mockups/generate_chemical_plant_textures.py             the textures, after check()
    python art/mockups/generate_chemical_plant_textures.py --selftest  check() seen failing on broken textures

Polymer is the pressed sheet, candidate C of art/mockups/candidates/polymer.png; Lithium Carbonate is poured as every dust of the mod is
(generate_ore_textures.dust) on a cold white of its own, so it is not the pink rock salt beside it.

check() is run before anything is written: every texture is 16x16, every colour on its own ramp
with no half-clear pixel, and every ramp in art/palette.gpl. --selftest breaks a texture in code
for each and prints RED when check() failed on the assertion meant for it.
"""

import sys
from pathlib import Path

from generate_ebf_textures import check_item_alpha, check_on_ramps, check_ramps_listed, check_size
from generate_item_mockups import Canvas
from generate_ore_textures import dust, palette

ROOT = Path(__file__).resolve().parents[2]
ITEMS = ROOT / "src/main/resources/assets/actualgenerators/textures/item"

# A cold white, lavender in its shade, so the powder is not the rock salt's pink.
LITHIUM = [(104, 100, 128), (150, 146, 176), (194, 192, 214), (224, 224, 238), (248, 248, 255)]
# The four greys of the Polymer Decking and one highlight, so the item and its block are one family.
POLYMER = [(108, 114, 124), (150, 156, 165), (176, 182, 190), (203, 208, 214), (232, 236, 240)]


def polymer():
    """A flat pressed sheet, the plate a deck tile is cut from."""
    c = Canvas()
    art = [
        "..444444444444..",
        ".43333333333331.",
        "4333333333333331",
        "4333344333333331",
        "4333443333333331",
        "4334433333333331",
        "4333333333333331",
        "4333333333333331",
        "4333333333333331",
        "4333333333333321",
        ".13333333333331.",
        "..111111111111..",
    ]
    c.paint(art, POLYMER, 0, 2)
    c.paint(["0"], POLYMER, 15, 4)
    return c


def everything():
    """name -> (image, the ramp it wears)."""
    return {"polymer": (polymer().img, POLYMER), "lithium_carbonate": (dust(LITHIUM), LITHIUM)}


def check(textures=None):
    textures = textures or everything()
    check_ramps_listed([ramp for _, ramp in textures.values()], palette({}))
    for name, (image, ramp) in textures.items():
        check_size(name, image)
        check_on_ramps(name, image, (ramp,))
        check_item_alpha(name, image)
    return textures


def selftest():
    """Every check on a texture broken on purpose, red for the reason the case is about."""

    def broken(name, change=None, ramp=None):
        textures = everything()
        image, own = textures[name]
        image = image.copy()
        textures[name] = (change(image) if change else image, ramp or own)
        return textures

    def dot(colour):
        def put(image):
            image.putpixel((8, 8), colour)
            return image
        return put

    cases = [
        ("a dust one row too tall", broken("lithium_carbonate", lambda image: image.crop((0, 0, 16, 17))), "not 16x16"),
        ("a grain off its ramp", broken("lithium_carbonate", dot((200, 100, 50, 255))), "off its ramps"),
        ("the polymer at half alpha", broken("polymer", dot(POLYMER[1] + (128,))), "half-clear"),
        ("a ramp the palette does not hold", broken("polymer", ramp=[(1, 2, 3)]), "not in art/palette.gpl"),
    ]
    good = True
    for label, textures, meant in cases:
        try:
            check(textures)
        except AssertionError as error:
            red = meant in str(error)
            print(f"{'RED' if red else 'WRONG RED'}: {label}: {error}")
            good &= red
        else:
            print(f"GREEN (should be red): {label}")
            good = False
    return good


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    textures = check()
    ITEMS.mkdir(parents=True, exist_ok=True)
    for name, (image, _) in textures.items():
        image.save(ITEMS / f"{name}.png")
    print(f"checked and wrote {len(textures)} textures")


if __name__ == "__main__":
    main()
