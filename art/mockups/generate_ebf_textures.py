"""Mockup texture for Silicon, and the checks of a texture the
other scripts import. The metals the Electric Blast Furnace makes (tungsten, aluminium) and the
constantan ingot are generate_ore_textures.py's; its two heating coils and its controller were
drawn here and are generate_ceramic_walls.py's since 2026-12-30. Run from the repo root:

    python art/mockups/generate_ebf_textures.py             the texture, after check()
    python art/mockups/generate_ebf_textures.py --selftest  check() seen failing on broken textures

Silicon is a broken lump of the metal: flat facets, a lit ridge, angular all round. Applied
Energistics, Refined Storage and Ender IO all draw theirs as a round disc or ball, so a lump with
corners is the opposite of every silicon in the pack.

check() is run before anything is written:
- the texture is 16x16, and no pixel of it is half clear;
- every colour is on its ramp, and the ramp is in art/palette.gpl.

--selftest runs the same checks on textures broken in code and prints RED for each.
"""

import sys
from pathlib import Path

from PIL import Image

from generate_item_mockups import FLUX, Canvas
from generate_ore_textures import palette

ROOT = Path(__file__).resolve().parents[2]
ITEMS = ROOT / "src/main/resources/assets/actualgenerators/textures/item"
SIZE = 16

# Dark blue-grey, the brightest shade the metal's sheen.
SILICON = [(16, 20, 30), (34, 42, 58), (58, 70, 92), (96, 112, 138), (168, 186, 212)]

# A broken lump: the top facet lit with a bright rim, the ridges under it catching the light,
# a fracture face in front, the right and the underside in shade.
SILICON_ART = (
    "................",
    "................",
    ".......0000000..",
    "......04443320..",
    ".....043333320..",
    "....04333332110.",
    "...034433321110.",
    "...032244211110.",
    "..032222321110..",
    "..032234321110..",
    ".032233321110...",
    ".021123321110...",
    "..0111332100....",
    "..00013200......",
    ".....000........",
    "................",
)


def silicon():
    c = Canvas()
    c.paint(SILICON_ART, SILICON)
    return c


# ---------------------------------------------------------------- its checks


def pixels(image):
    return [(x, y) for y in range(image.height) for x in range(image.width)]


def check_size(name, image):
    assert image.size == (SIZE, SIZE), f"{name} is {image.width}x{image.height}, not 16x16"


def check_on_ramps(name, image, ramps):
    allowed = {colour for ramp in ramps for colour in ramp}
    for x, y in pixels(image):
        pixel = image.getpixel((x, y))
        if pixel[3]:
            assert pixel[:3] in allowed, f"{name}: colour {pixel[:3]} at {x},{y} is off its ramps"


def check_ramps_listed(ramps, colours):
    for ramp in ramps:
        missing = [colour for colour in ramp if colour not in colours]
        assert not missing, f"a ramp with {missing[0]} is not in art/palette.gpl"


def check_item_alpha(name, image):
    half = [p for p in pixels(image) if image.getpixel(p)[3] not in (0, 255)]
    assert not half, f"{name}: a half-clear pixel at {half[0]}"


def check(image=None, ramp=SILICON):
    image = image or silicon().img
    check_ramps_listed([ramp], palette({}))
    check_size("silicon", image)
    check_on_ramps("silicon", image, (ramp,))
    check_item_alpha("silicon", image)
    return image


def selftest():
    """Every check on a texture broken on purpose, red for the reason the case is about."""

    def painted(colour):
        image = silicon().img.copy()
        image.putpixel((7, 7), colour)
        return image

    cases = [
        ("a texture not 16x16", dict(image=Image.new("RGBA", (16, 17))), "not 16x16"),
        ("a colour off the texture's ramp", dict(image=painted(FLUX[3] + (255,))), "off its ramps"),
        ("a ramp the palette does not hold", dict(ramp=[(1, 2, 3)]), "is not in art/palette.gpl"),
        ("a half-clear pixel", dict(image=painted(SILICON[2] + (128,))), "half-clear"),
    ]
    good = True
    for label, broken, because in cases:
        try:
            check(**broken)
        except AssertionError as problem:
            red = because in str(problem)
            print(("RED  " if red else "WRONG ") + label + ": " + str(problem))
            good &= red
        else:
            print("GREEN " + label + ": check() passed a broken texture")
            good = False
    return good


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    image = check()
    ITEMS.mkdir(parents=True, exist_ok=True)
    image.save(ITEMS / "silicon.png")
    print("checked and wrote silicon")


if __name__ == "__main__":
    main()
