"""Mockup textures for the Refinery and the Chemical Reactor (design/refinery-and-reactor.md):
the Distillation Tray and the Reactor Glass loose, formed and as the plain panel, the two
controllers' fronts, and the three items the plants make (Polymer, Lithium Carbonate, Circuit
Board). The four detail tiles of the tray and the glass (`<name>_panel_1` to `_4`) are
generate_shell_variants.py's, drawn on the panel this script writes. Run from the repo root:

    python art/mockups/generate_chemical_plant_textures.py             the textures, after check()
    python art/mockups/generate_chemical_plant_textures.py --selftest  check() seen failing on broken textures

The looks are Symo's picks of 2026-12-09 (design section 8, call 3): tray look 2, the sight-glass
band (`sight_glass` in generate_refinery_reactor_candidates.py, imported, not copied), and glass
look 1, the framed pane: its steel frame (`rim`, the same) round a clear pane since 2026-12-23
("reactor glass should also be see through"; the pane he picked was painted glass). Polymer is the pressed sheet, candidate C of
art/mockups/candidates/polymer.png (design/materials-research.md); Lithium Carbonate is poured as
every dust of the mod is (generate_ore_textures.dust) on a cold white of its own, so it is not
the pink rock salt beside it; the Circuit Board is a green board with a dark chip, copper traces
and contact fingers along its lower edge.

Every face of a formed shell is nine quads (client/ConnectedCasingModel): the rim two pixels
wide comes from the PANEL where a formed block stands past that edge and from the block's own
FORMED texture where nothing does. So:
- the tray's panel is the band that runs on round the column; its formed texture is the band
  with the machine casing's own formed rim, which shows only at the column's four corners and
  there meets the rim of the casing courses above and below;
- the glass's panel is the pane that joins into one window, which is nothing at all; its formed
  texture is the steel frame round it, the window's end; loose it wears the frame and a glint;
- the controllers' fronts are the casing plate with a port, the casing's rim on them, as the
  Electric Blast Furnace's: the Refinery shows two sight tubes on a manifold, filled once the
  column stands; the Reactor a porthole on the vessel, the liquid and its bubbles in it once
  formed. Both light the lamp strip under the port when formed.

check() is run before anything is written:
- every texture is 16x16 and every colour on one of its own ramps, and every ramp is in
  art/palette.gpl or named as not yet in it (generate_ore_textures.palette prints the lines);
- every block texture but the glass is opaque, and neither the glass nor an item has a half-clear pixel;
- the loose tray and the glass, loose and formed, close their frame (TRIM for the tray, steel for the glass);
- the tray's panel repeats every eight pixels sideways, so a course has no seam;
- one sees through the glass: its panel is clear all over and its framed pane is open for at least
  two thirds of itself;
- the tray's formed texture and both fronts carry the machine casing's two-pixel rim
  (machine_casing_formed.png formed, machine_casing.png loose).

--selftest breaks a texture in code for each check and prints RED when check() failed on the
assertion meant for it. Seen red on 2026-12-23, all nine: the tray's panel with (15, 6)
recoloured ("does not repeat sideways"); the loose glass without its rim ("does not close its
frame"); the Refinery's formed port drawn from x = 1 ("rim is not machine_casing_formed's"); a
clear pixel in the formed tray ("a hole in a block"); the chip at half alpha ("half-clear");
a ramp neither in art/palette.gpl nor let through ("not in art/palette.gpl"); the reactor
front's bubble on (200, 100, 50) ("off its ramps"); a pixel in the glass's panel ("not clear");
the formed glass painted ("one does not see through").
"""

import sys
from pathlib import Path

from PIL import Image

from generate_ebf_candidates import frame
from generate_ebf_textures import SILICON, check_item_alpha, check_on_ramps, check_opaque, check_size
from generate_blast_furnace_textures import STEEL
from generate_item_mockups import CASING, COPPER, FLUX, HEAT, TRIM, Canvas, machine_casing
from generate_ore_textures import UNLISTED, dust, palette
from generate_polymer_candidates import POLYMER, sheet
from generate_refinery_reactor_candidates import ALL_SIDES, ETHANOL, ETHYLENE, GLASS, rim, sight_glass

ROOT = Path(__file__).resolve().parents[2]
BLOCKS = ROOT / "src/main/resources/assets/actualgenerators/textures/block"
ITEMS = ROOT / "src/main/resources/assets/actualgenerators/textures/item"
SIZE = 16

# A cold white, lavender in its shade, so the powder is not the rock salt's pink.
LITHIUM = [(104, 100, 128), (150, 146, 176), (194, 192, 214), (224, 224, 238), (248, 248, 255)]
# The board's green, the solder mask, darkest first.
PCB = [(14, 40, 24), (26, 70, 40), (40, 104, 58), (70, 142, 84), (120, 186, 120)]
# Ramps let through while not in art/palette.gpl (palette() prints the lines that would add them).
NOT_LISTED = {**UNLISTED, "Silicon": SILICON}

TRAY_RAMPS = (CASING, GLASS, ETHANOL, TRIM, STEEL)
GLASS_RAMPS = (GLASS, STEEL)
FRONT_RAMPS = (CASING, STEEL, GLASS, ETHANOL, ETHYLENE, FLUX, HEAT)


# ---------------------------------------------------------------- the shell blocks


def with_rim(tile, casing_name):
    """The tile with the casing's two-pixel rim laid over its edges."""
    casing = Image.open(BLOCKS / f"{casing_name}.png").convert("RGBA")
    out = tile.copy()
    for y in range(SIZE):
        for x in range(SIZE):
            if min(x, y) < 2 or max(x, y) > SIZE - 3:
                out.putpixel((x, y), casing.getpixel((x, y)))
    return out


def tray_panel():
    return sight_glass(True).img.convert("RGBA")


def tray_loose():
    return sight_glass(False).img.convert("RGBA")


def tray_formed():
    return with_rim(tray_panel(), "machine_casing_formed")


def glass_panel():
    """A pane between panes: one sees through it."""
    return Canvas().img.convert("RGBA")


def glass_framed():
    """The window's end: its steel frame."""
    return rim(Canvas(), ALL_SIDES).img.convert("RGBA")


def glass_loose():
    """One pane in its frame with a double glint, or a block in a hand would be a frame of nothing."""
    c = rim(Canvas(), ALL_SIDES)
    for x, y, long, colour in ((4, 9, 6, GLASS[4]), (6, 9, 4, GLASS[3])):
        for n in range(long):
            c.dot(x + n, y - n, colour)
    return c.img.convert("RGBA")


# ---------------------------------------------------------------- the controllers


def lamp(c, formed):
    """The supply's lamp strip under the port, as on the Electric Blast Furnace's front."""
    c.rect(4, 12, 11, 12, CASING[0])
    for x in range(5, 11):
        c.dot(x, 12, FLUX[3] if formed else FLUX[1])
    c.dot(5, 12, FLUX[4] if formed else FLUX[2])
    if formed:
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
            c.dot(x, y, HEAT[3])


def refinery_front(formed):
    """Two sight tubes on a manifold in a recess of the casing plate: dark glass on a loose
    block, the column's ethanol standing in them with a lit meniscus once it is formed."""
    c = machine_casing()
    c.rect(3, 3, 12, 10, CASING[0])
    c.hline(4, 11, 4, STEEL[3])
    c.hline(4, 11, 9, STEEL[1])
    for left in (5, 9):
        for x in (left, left + 1):
            for y in range(5, 9):
                if formed:
                    colour = (GLASS[3], ETHANOL[4], ETHANOL[2], ETHANOL[1])[y - 5]
                else:
                    colour = GLASS[1]
                c.dot(x, y, colour)
        c.dot(left, 5, GLASS[4] if formed else GLASS[2])
    lamp(c, formed)
    return c


# The porthole: a steel flange lit on its top and left, dark on its bottom and right, and the
# window inside it (W).
PORTHOLE = (
    "...dddd...",
    "..dWWWWb..",
    ".dWWWWWWb.",
    ".dWWWWWWb.",
    ".dWWWWWWb.",
    ".dWWWWWWb.",
    "..dWWWWb..",
    "...bbbb...",
)


def reactor_front(formed):
    """A porthole on the vessel: dark glass on a loose block; formed, vapour above the liquid,
    its surface lit, two bubbles rising."""
    c = machine_casing()
    window = []
    for y, row in enumerate(PORTHOLE):
        for x, char in enumerate(row):
            at = (3 + x, 2 + y)
            if char == "d":
                c.dot(*at, STEEL[3])
            elif char == "b":
                c.dot(*at, STEEL[1])
            elif char == "W":
                window.append(at)
    top = min(y for _, y in window)
    for x, y in window:
        if not formed:
            c.dot(x, y, GLASS[1])
            continue
        depth = y - top
        c.dot(x, y, (GLASS[3], GLASS[3], ETHYLENE[4], ETHYLENE[2], ETHYLENE[2], ETHYLENE[1])[depth])
    first = min(x for x, y in window if y == top)
    c.dot(first, top, GLASS[4] if formed else GLASS[2])
    if formed:
        c.dot(7, 6, ETHYLENE[4])
        c.dot(9, 7, ETHYLENE[3])
    lamp(c, formed)
    return c


# ---------------------------------------------------------------- the items


def polymer():
    return sheet().img


def lithium_carbonate():
    return dust(LITHIUM)


def circuit_board():
    """A green board lit on its top and left, a dark chip with its pin-one mark, copper traces
    to two pads, and contact fingers along the lower edge."""
    c = Canvas()
    c.rect(1, 3, 14, 12, PCB[2])
    c.hline(1, 14, 3, PCB[3])
    c.vline(1, 3, 12, PCB[3])
    c.hline(1, 14, 12, PCB[0])
    c.vline(14, 3, 12, PCB[0])
    # traces, then the chip over them
    c.hline(3, 6, 7, COPPER[3])
    c.vline(3, 5, 7, COPPER[3])
    c.dot(3, 5, COPPER[4])
    c.hline(10, 12, 6, COPPER[3])
    c.vline(12, 6, 9, COPPER[3])
    c.dot(12, 9, COPPER[4])
    c.rect(6, 5, 10, 9, SILICON[1])
    c.hline(6, 10, 5, SILICON[3])
    c.vline(10, 6, 9, SILICON[0])
    c.dot(7, 6, SILICON[4])
    for x in (7, 9):
        c.dot(x, 4, STEEL[4])
        c.dot(x, 10, STEEL[4])
    for x in (3, 5, 7, 9, 11):
        c.dot(x, 11, COPPER[4])
    return c.img


# ---------------------------------------------------------------- the list, and its checks


def everything():
    """name -> (directory, image, the ramps it may wear)."""
    return {
        "distillation_tray": (BLOCKS, tray_loose(), TRAY_RAMPS),
        "distillation_tray_formed": (BLOCKS, tray_formed(), TRAY_RAMPS),
        "distillation_tray_panel": (BLOCKS, tray_panel(), TRAY_RAMPS),
        "reactor_glass": (BLOCKS, glass_loose(), GLASS_RAMPS),
        "reactor_glass_formed": (BLOCKS, glass_framed(), GLASS_RAMPS),
        "reactor_glass_panel": (BLOCKS, glass_panel(), GLASS_RAMPS),
        "refinery_front": (BLOCKS, refinery_front(False).img, FRONT_RAMPS),
        "refinery_front_formed": (BLOCKS, refinery_front(True).img, FRONT_RAMPS),
        "chemical_reactor_front": (BLOCKS, reactor_front(False).img, FRONT_RAMPS),
        "chemical_reactor_front_formed": (BLOCKS, reactor_front(True).img, FRONT_RAMPS),
        "polymer": (ITEMS, polymer(), (POLYMER,)),
        "lithium_carbonate": (ITEMS, lithium_carbonate(), (LITHIUM,)),
        "circuit_board": (ITEMS, circuit_board(), (PCB, COPPER, SILICON, STEEL)),
    }


def pixels(image):
    return [(x, y) for y in range(image.height) for x in range(image.width)]


def check_ramps_listed(ramps, colours):
    for ramp in ramps:
        missing = [colour for colour in ramp if colour not in colours]
        assert not missing, f"a ramp with {missing[0]} is not in art/palette.gpl nor named as not yet in it"


def check_closes(name, image, ramp):
    ring = [(x, y) for x, y in pixels(image) if x in (0, SIZE - 1) or y in (0, SIZE - 1)]
    stray = [p for p in ring if image.getpixel(p)[:3] not in ramp]
    assert not stray, f"{name} does not close its frame at {stray[0]}"


def check_sideways(name, image, period):
    for x, y in pixels(image):
        assert image.getpixel((x, y)) == image.getpixel(((x + period) % SIZE, y)), \
            f"{name} does not repeat sideways at {x},{y}"


def check_clear(textures):
    painted = [p for p in pixels(textures["reactor_glass_panel"][1]) if textures["reactor_glass_panel"][1].getpixel(p)[3]]
    assert not painted, f"reactor_glass_panel is not clear at {painted[0]}"
    for name in ("reactor_glass", "reactor_glass_formed"):
        image = textures[name][1]
        open_ = sum(1 for p in pixels(image) if image.getpixel(p)[3] == 0)
        assert open_ * 3 >= SIZE * SIZE * 2, f"one does not see through {name}: {open_} pixels open"


def check_rim(name, image, casing_name):
    casing = Image.open(BLOCKS / f"{casing_name}.png").convert("RGBA")
    for x, y in pixels(image):
        if min(x, y) < 2 or max(x, y) > SIZE - 3:
            assert image.getpixel((x, y)) == casing.getpixel((x, y)), \
                f"{name}: rim is not {casing_name}'s at {x},{y}"


def check(textures=None, not_listed=None, extra=None):
    textures = textures or everything()
    ramps = {tuple(r) for _, _, ramps in textures.values() for r in ramps}
    if extra is not None:
        ramps.add(tuple(extra))
    check_ramps_listed(ramps, palette(NOT_LISTED if not_listed is None else not_listed))
    for name, (directory, image, ramps) in textures.items():
        check_size(name, image)
        check_on_ramps(name, image, ramps)
        if directory == BLOCKS and not name.startswith("reactor_glass"):
            check_opaque(name, image)
        else:
            check_item_alpha(name, image)
    check_closes("distillation_tray", textures["distillation_tray"][1], TRIM)
    check_closes("reactor_glass", textures["reactor_glass"][1], STEEL)
    check_closes("reactor_glass_formed", textures["reactor_glass_formed"][1], STEEL)
    check_sideways("distillation_tray_panel", textures["distillation_tray_panel"][1], 8)
    check_clear(textures)
    check_rim("distillation_tray_formed", textures["distillation_tray_formed"][1], "machine_casing_formed")
    for plant in ("refinery", "chemical_reactor"):
        check_rim(f"{plant}_front", textures[f"{plant}_front"][1], "machine_casing")
        check_rim(f"{plant}_front_formed", textures[f"{plant}_front_formed"][1], "machine_casing_formed")
    return textures


def selftest():
    """Every check on a texture broken on purpose, red for the reason the case is about."""

    def broken(name, change):
        textures = everything()
        directory, image, ramps = textures[name]
        image = image.copy()
        change(image)
        textures[name] = (directory, image, ramps)
        return textures

    def dot(xy, colour):
        return lambda image: image.putpixel(xy, colour)

    def no_rim(image):
        image.paste(glass_panel(), (0, 0))

    def port_from_one(image):
        for y in range(3, 11):
            image.putpixel((1, y), CASING[0] + (255,))

    cases = [
        ("the tray's band with one pixel recoloured", dict(textures=broken(
            "distillation_tray_panel", dot((15, 6), CASING[4] + (255,)))), "does not repeat sideways"),
        ("the loose glass without its rim", dict(textures=broken("reactor_glass", no_rim)), "does not close its frame"),
        ("the Refinery's port drawn from x 1", dict(textures=broken("refinery_front_formed", port_from_one)),
         "rim is not machine_casing_formed's"),
        ("a clear pixel in the formed tray", dict(textures=broken(
            "distillation_tray_formed", dot((5, 5), (0, 0, 0, 0)))), "a hole in a block"),
        ("the chip at half alpha", dict(textures=broken(
            "circuit_board", dot((8, 7), SILICON[1] + (128,)))), "half-clear"),
        ("a ramp neither in the palette nor let through", dict(textures=broken(
            "circuit_board", lambda image: None), not_listed=NOT_LISTED, extra=[(1, 2, 3)]),
         "not in art/palette.gpl"),
        ("a bubble off its ramps", dict(textures=broken(
            "chemical_reactor_front_formed", dot((7, 6), (200, 100, 50, 255)))), "off its ramps"),
        ("a pixel in the glass's panel", dict(textures=broken(
            "reactor_glass_panel", dot((8, 8), GLASS[0] + (255,)))), "is not clear"),
        ("the formed glass painted", dict(textures=broken(
            "reactor_glass_formed", lambda image: image.paste(GLASS[3] + (255,), (1, 1, SIZE - 1, SIZE - 1)))),
         "one does not see through"),
    ]
    green = True
    for label, arguments, meant in cases:
        try:
            check(**arguments)
        except AssertionError as error:
            red = meant in str(error)
            print(f"{'RED' if red else 'WRONG RED'}: {label}: {error}")
            green &= red
            continue
        print(f"GREEN (should be red): {label}")
        green = False
    return green


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    textures = check()
    for name, (directory, image, _) in textures.items():
        directory.mkdir(parents=True, exist_ok=True)
        image.save(directory / f"{name}.png")
    print(f"checked and wrote {len(textures)} textures")


if __name__ == "__main__":
    main()
