"""Mockup textures for the Electric Blast Furnace (design/electric-blast-furnace.md): the two
heating coils, the controller's front and Silicon. The metals the furnace makes (tungsten,
aluminium) and the constantan ingot are generate_ore_textures.py's, since every ingot, dust and
metal block of the mod is written there. Run from the repo root:

    python art/mockups/generate_ebf_textures.py             the textures, after check()
    python art/mockups/generate_ebf_textures.py --preview   and build/ebf_textures_preview.png
    python art/mockups/generate_ebf_textures.py --selftest  check() seen failing on broken textures

The coil is Symo's pick of 2026-12-09, look 2 "wound on formers" (`helix` in
generate_ebf_candidates.py, imported, not copied), wound in copper and, for the second grade,
in constantan (his pick the same day; the ramp is the ore script's CONSTANTAN). The block is a
cube column like the Tesla coil: side and top, loose and formed. Loose, it wears a frame, so a
heap of loose coils is blocks; formed, the frame goes and the windings run on from block to
block round a course. The top is the end of a former: the wire as a ring round the ceramic,
the bore in its middle.

The controller stands in the base course of machine casing, so its front is the casing plate
(`machine_casing()`, the same rim and rivets) with a port in it on to the coil course behind:
one former of the coil, cold on a loose block and glowing once the furnace stands, and under
it a lamp strip for the supply. Silicon is a broken lump of the metal: flat facets, a lit
ridge, angular all round. Applied Energistics, Refined Storage and Ender IO all draw theirs
as a round disc or ball, so a lump with corners is the opposite of every silicon in the pack.

check() is run before anything is written:
- every texture is 16x16;
- every colour is on one of the texture's own ramps, and every ramp is in art/palette.gpl or
  named as not yet in it (generate_ore_textures.palette prints those with the lines to add);
- a formed coil side repeats every four pixels sideways and every eight upwards, so a course
  of coils has no seam (16 is a multiple of both, so the last column leads into the first);
- a loose coil side and top close their own frame;
- every block texture is opaque, and the item has no half-clear pixel;
- the controller's rim, the two pixels the connected model shows where nothing formed stands
  beside it, is the rim of the casing it stands among (machine_casing_formed.png formed,
  machine_casing.png loose), so it reads as a casing block at a wall's edge.

Seen red on 2026-12-09, each mutation put into a copy of this file and check() run on it (the
file itself green beside them): silicon() on a Canvas(17) ("silicon is 17x17"); coil_top()
ringing the wire in (200, 100, 50) ("off its ramps"); a dot of the wire's light shade at
(15, 4) on the formed side ("does not repeat sideways"); the port's recess drawn from x = 1
("rim is not machine_casing's"); a clear pixel at (0, 0) of the top ("a hole in a block"); a
pixel of the silicon at half alpha ("half-clear"); Silicon left out of NOT_LISTED ("not in
art/palette.gpl"); coil_top() without its frame when loose ("does not close its frame").
--selftest runs the same checks on textures broken in code and prints RED for each.
"""

import sys
from pathlib import Path

from PIL import Image, ImageDraw

from generate_ebf_candidates import GAP, REFRACTORY, frame, helix
from generate_item_mockups import CASING, COPPER, FLUX, HEAT, TRIM, Canvas, machine_casing
from generate_ore_textures import CONSTANTAN, UNLISTED, palette

ROOT = Path(__file__).resolve().parents[2]
BLOCKS = ROOT / "src/main/resources/assets/actualgenerators/textures/block"
ITEMS = ROOT / "src/main/resources/assets/actualgenerators/textures/item"
PREVIEW = ROOT / "build/ebf_textures_preview.png"
SIZE = 16

# Dark blue-grey, the brightest shade the metal's sheen. Not in art/palette.gpl yet.
SILICON = [(16, 20, 30), (34, 42, 58), (58, 70, 92), (96, 112, 138), (168, 186, 212)]
NOT_LISTED = {**UNLISTED, "Silicon": SILICON}

# The wire's ramp: helix winds in its three darkest shades. Constantan is wound one shade up its
# own ramp: in its dark half, beside copper's, the two grades were one colour at wall scale
# (the first preview, 2026-12-09), and a player tells the furnace's heat by its coils.
COILS = {"copper": COPPER, "constantan": CONSTANTAN[1:]}
COIL_RAMPS = (REFRACTORY, CASING, TRIM)

# The port shows one former of the coil course: the wire's three dark shades and the former's
# three, glowing (formed) or cold in the dark (loose).
# The wire burns brighter than the former it is wound on, so the winding still reads.
HOT = {COPPER[2]: HEAT[4], COPPER[1]: HEAT[4], COPPER[0]: HEAT[3],
       REFRACTORY[4]: HEAT[1], REFRACTORY[3]: HEAT[1], REFRACTORY[2]: HEAT[0]}
COLD = {COPPER[2]: COPPER[0], COPPER[1]: COPPER[0], COPPER[0]: COPPER[0],
        REFRACTORY[4]: REFRACTORY[2], REFRACTORY[3]: REFRACTORY[1], REFRACTORY[2]: REFRACTORY[1]}
FRONT_RAMPS = (CASING, COPPER, REFRACTORY, HEAT, FLUX)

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


# ---------------------------------------------------------------- the coils


def coil_side(metal, formed):
    return helix(formed, COILS[metal])


def coil_top(metal, formed):
    """The end of a former: the wire a ring two pixels wide round the ceramic, lit from the upper
    left, and the former's bore in the middle."""
    ramp = COILS[metal]
    c = Canvas()
    c.rect(0, 0, 15, 15, GAP)
    c.rect(2, 2, 13, 13, ramp[1])
    c.hline(2, 13, 2, ramp[2])
    c.vline(2, 2, 13, ramp[2])
    c.hline(3, 13, 13, ramp[0])
    c.vline(13, 3, 13, ramp[0])
    c.rect(4, 4, 11, 11, REFRACTORY[3])
    c.hline(4, 11, 4, REFRACTORY[4])
    c.vline(4, 4, 11, REFRACTORY[4])
    c.hline(5, 11, 11, REFRACTORY[2])
    c.vline(11, 5, 11, REFRACTORY[2])
    c.rect(7, 7, 8, 8, GAP)
    if not formed:
        frame(c)
    return c


# ---------------------------------------------------------------- the controller


def front(formed):
    """The casing plate with a port on to the coil course, and the supply's lamp strip under it."""
    c = machine_casing()
    c.rect(3, 3, 12, 10, CASING[0])
    course = helix(True).img.crop((0, 1, 8, 7))
    shade = HOT if formed else COLD
    for y in range(course.height):
        for x in range(course.width):
            c.dot(4 + x, 4 + y, shade[course.getpixel((x, y))[:3]])
    c.rect(4, 12, 11, 12, CASING[0])
    for x in range(5, 11):
        c.dot(x, 12, FLUX[3] if formed else FLUX[1])
    c.dot(5, 12, FLUX[4] if formed else FLUX[2])
    if formed:
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
            c.dot(x, y, HEAT[3])
    return c


# ---------------------------------------------------------------- silicon


def silicon():
    c = Canvas()
    c.paint(SILICON_ART, SILICON)
    return c


# ---------------------------------------------------------------- the list, and its checks


def everything():
    """name -> (directory, image, the ramps it may wear)."""
    out = {}
    for metal, ramp in COILS.items():
        ramps = (ramp,) + COIL_RAMPS
        for formed in (False, True):
            tail = "_formed" if formed else ""
            out[f"{metal}_heating_coil{tail}"] = (BLOCKS, coil_side(metal, formed).img, ramps)
            out[f"{metal}_heating_coil_top{tail}"] = (BLOCKS, coil_top(metal, formed).img, ramps)
    out["electric_blast_furnace_front"] = (BLOCKS, front(False).img, FRONT_RAMPS)
    out["electric_blast_furnace_front_formed"] = (BLOCKS, front(True).img, FRONT_RAMPS)
    out["silicon"] = (ITEMS, silicon().img, (SILICON,))
    return out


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
        assert not missing, f"a ramp with {missing[0]} is not in art/palette.gpl nor named as not yet in it"


def check_repeats(name, image, sideways=4, upwards=8):
    """A formed side drawn on a period that divides 16 meets its neighbour as it meets itself."""
    for x, y in pixels(image):
        here = image.getpixel((x, y))
        assert here == image.getpixel(((x + sideways) % SIZE, y)), f"{name} does not repeat sideways at {x},{y}"
        assert here == image.getpixel((x, (y + upwards) % SIZE)), f"{name} does not repeat upwards at {x},{y}"


def check_frame(name, image):
    ring = [(x, y) for x, y in pixels(image) if x in (0, SIZE - 1) or y in (0, SIZE - 1)]
    stray = [p for p in ring if image.getpixel(p)[:3] not in TRIM]
    assert not stray, f"{name} does not close its frame at {stray[0]}"


def check_opaque(name, image):
    holes = [p for p in pixels(image) if image.getpixel(p)[3] != 255]
    assert not holes, f"{name}: a hole in a block at {holes[0]}"


def check_item_alpha(name, image):
    half = [p for p in pixels(image) if image.getpixel(p)[3] not in (0, 255)]
    assert not half, f"{name}: a half-clear pixel at {half[0]}"


def check_rim(name, image, casing_name):
    """The two-pixel rim the connected model draws where nothing formed stands is the casing's own."""
    casing = Image.open(BLOCKS / f"{casing_name}.png").convert("RGBA")
    for x, y in pixels(image):
        if min(x, y) < 2 or max(x, y) > SIZE - 3:
            assert image.getpixel((x, y)) == casing.getpixel((x, y)), \
                f"{name}: rim is not {casing_name}'s at {x},{y}"


def check(textures=None):
    textures = textures or everything()
    check_ramps_listed({tuple(r) for _, _, ramps in textures.values() for r in ramps}, palette(NOT_LISTED))
    for name, (directory, image, ramps) in textures.items():
        check_size(name, image)
        check_on_ramps(name, image, ramps)
        if directory == BLOCKS:
            check_opaque(name, image)
        else:
            check_item_alpha(name, image)
        if "heating_coil" in name:
            if name.endswith("_formed"):
                if "_top" not in name:
                    check_repeats(name, image)
            else:
                check_frame(name, image)
    check_rim("electric_blast_furnace_front", textures["electric_blast_furnace_front"][1], "machine_casing")
    check_rim("electric_blast_furnace_front_formed", textures["electric_blast_furnace_front_formed"][1],
              "machine_casing_formed")
    return textures


def selftest():
    """Every check on a texture broken on purpose, red for the reason the case is about."""
    cases = []

    def fails(label, call, because):
        try:
            call()
        except AssertionError as problem:
            cases.append((label, because in str(problem), str(problem)))
        else:
            cases.append((label, False, "passed a broken texture"))

    side = coil_side("copper", True).img
    fails("a texture not 16x16", lambda: check_size("tall", Image.new("RGBA", (16, 17))), "not 16x16")
    stray = side.copy()
    stray.putpixel((5, 3), FLUX[3] + (255,))
    fails("a colour off the texture's ramps", lambda: check_on_ramps(
        "stray", stray, (COPPER,) + COIL_RAMPS), "off its ramps")
    fails("a ramp in neither the palette nor the list", lambda: check_ramps_listed(
        [((1, 2, 3), (4, 5, 6))], palette({})), "is not in art/palette.gpl")
    seam = side.copy()
    for y in range(SIZE):
        seam.putpixel((15, y), seam.getpixel((14, y)))
    fails("a seam in a formed coil side", lambda: check_repeats("seam", seam), "does not repeat sideways")
    open_frame = coil_top("copper", True).img
    fails("a loose coil without its frame", lambda: check_frame("open", open_frame), "does not close its frame")
    hole = coil_top("copper", False).img.copy()
    hole.putpixel((0, 0), (0, 0, 0, 0))
    fails("a hole in a block", lambda: check_opaque("hole", hole), "a hole in a block")
    half = silicon().img.copy()
    half.putpixel((7, 7), SILICON[2] + (128,))
    fails("a half-clear pixel in an item", lambda: check_item_alpha("half", half), "half-clear")
    wide = front(True)
    wide.rect(1, 3, 12, 10, CASING[0])
    fails("a port that runs into the rim", lambda: check_rim(
        "wide", wide.img, "machine_casing_formed"), "rim is not")

    for label, red, why in cases:
        print(("RED  " if red else "GREEN ") + label + ": " + why)
    return all(red for _, red, _ in cases)


# ---------------------------------------------------------------- the sheet to look at

BACKGROUND = (40, 40, 46, 255)
SLOT = (139, 139, 139, 255)
INK = (232, 232, 236, 255)
ACROSS = 5


def label(draw, xy, text):
    draw.text(xy, text, fill=INK)


def course_wall(coil, controller, scale):
    """Top to bottom: casing cap, coil, brick, coil, brick, casing base with the controller in
    the middle: every way a coil course meets the courses round it. The real textures."""
    casing = Image.open(BLOCKS / "machine_casing_formed.png").convert("RGBA")
    brick = Image.open(BLOCKS / "refractory_bricks_formed.png").convert("RGBA")
    rows = [casing, coil, brick, coil, brick, casing]
    image = Image.new("RGBA", (SIZE * ACROSS, SIZE * len(rows)))
    for j, row in enumerate(rows):
        for i in range(ACROSS):
            image.paste(row, (SIZE * i, SIZE * j))
    image.paste(controller, (SIZE * (ACROSS // 2), SIZE * (len(rows) - 1)))
    return image.resize((image.width * scale, image.height * scale), Image.NEAREST)


def preview(textures):
    shown = [(name, image, directory == ITEMS) for name, (directory, image, _) in textures.items()]
    for name in ("tungsten_dust", "tungsten_ingot", "aluminum_dust", "aluminum_ingot", "constantan_ingot"):
        shown.append((name, Image.open(ITEMS / f"{name}.png").convert("RGBA"), True))
    for name in ("tungsten_block", "aluminum_block"):
        shown.append((name, Image.open(BLOCKS / f"{name}.png").convert("RGBA"), False))

    cell_w, cell_h, per_row = 220, 128 + 22, 6
    walls_top = 30 + ((len(shown) + per_row - 1) // per_row) * (cell_h + 10) + 20
    wall_w = SIZE * ACROSS * 3
    wall_h = SIZE * 6 * 3
    sheet = Image.new("RGBA", (max(per_row * cell_w + 20, 2 * (wall_w + SIZE * ACROSS + 40) + 20),
                               walls_top + 24 + wall_h + 20), BACKGROUND)
    draw = ImageDraw.Draw(sheet)
    label(draw, (10, 8), "Every new texture at 8x and 1x (items on a slot's grey). Mockups; the ingots, "
                         "dusts and blocks are generate_ore_textures.py's.")
    for index, (name, image, item) in enumerate(shown):
        x = 10 + (index % per_row) * cell_w
        y = 30 + (index // per_row) * (cell_h + 10)
        cell = Image.new("RGBA", (SIZE, SIZE), SLOT if item else BACKGROUND)
        cell.alpha_composite(image)
        sheet.alpha_composite(cell.resize((128, 128), Image.NEAREST), (x, y))
        sheet.alpha_composite(cell, (x + 128 + 6, y))
        label(draw, (x, y + 131), name)
    label(draw, (10, walls_top), "A wall, 3x and 1x, top to bottom: casing, coil, brick, coil, brick, casing with "
                                 "the formed controller. Copper coils, then constantan.")
    x = 10
    for metal in COILS:
        coil = textures[f"{metal}_heating_coil_formed"][1]
        controller = textures["electric_blast_furnace_front_formed"][1]
        sheet.alpha_composite(course_wall(coil, controller, 3), (x, walls_top + 24))
        sheet.alpha_composite(course_wall(coil, controller, 1), (x + wall_w + 10, walls_top + 24))
        x += wall_w + SIZE * ACROSS + 40
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)
    return PREVIEW


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    textures = check()
    for name, (directory, image, _) in textures.items():
        directory.mkdir(parents=True, exist_ok=True)
        image.save(directory / f"{name}.png")
    print(f"checked and wrote {len(textures)} textures")
    if "--preview" in sys.argv:
        print(preview(textures))


if __name__ == "__main__":
    main()
