"""Candidates for the three new machines (design/new-machines.md): the Autoclave, the Deep Drill
and the Collider. For each, three looks of the block that is its own and three shapes, every
shape at the three stops of its one slider in isometric, drawn from the block textures. Run
from the repo root:

    python art/mockups/generate_new_machine_candidates.py              check(), three sheets
    python art/mockups/generate_new_machine_candidates.py --selftest   check() on broken input

The counts under each picture are counted off the blocks that were drawn, and the design note
quotes them; check() holds them to NOTE below, which is the note's table. Shape A of the
Autoclave and of the Collider are drawn as Symo changed them after he had them in the game
(2026-12-23): every controller in the floor, and the Collider's box three blocks every way.

check() asserts what a sheet would otherwise have to be read for:
- every ramp is in art/palette.gpl and every pixel of a look or a front is on a ramp;
- a look continues the way it claims to (sideways, upwards or both), or closes its own frame;
- the lattice has holes and its legs do not; nothing else has a hole;
- a shape reads the same from all four sides but for the controller, and the Collider but for
  its chamber, which reads the same from left and right;
- every block of a shape hangs together with the rest, face to face;
- the beam's way is one closed loop: every block of it has two neighbours on it;
- the counts are the note's.

--selftest runs check() on ten mutations put in from outside and prints RED only when check()
failed on the assertion meant for it.
"""

import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

from generate_blast_furnace_textures import STEEL
from generate_ebf_candidates import INK, MUTED, PANEL, texture
from generate_item_mockups import CASING, COPPER, Canvas, FLUX, GOLD, HEAT, SCORCH, SILVER, VOID
from generate_ore_textures import palette
from generate_refinery_reactor_candidates import GLASS, pixels

CANDIDATES = Path("art/mockups/candidates")
BLUE = [(18, 34, 96), (30, 58, 150), (48, 92, 200), (88, 136, 232), (150, 190, 248)]

RAMPS = {"Casing": CASING, "Steel": STEEL, "Copper": COPPER, "Glass": GLASS, "Heat": HEAT, "Gold": GOLD,
         "Flux": FLUX, "Void": VOID, "Silver": SILVER, "Scorch": SCORCH, "Blue": BLUE}

# One letter a shade for the pixel maps, darkest first.
KEY = {}
for letters, name in (("01234", "Casing"), ("abcde", "Steel"), ("klmno", "Copper"), ("pqrst", "Glass"),
                      ("ABCDE", "Heat"), ("FGHIJ", "Gold"), ("KLMNO", "Flux"), ("PQRST", "Void"),
                      ("UVWXY", "Silver"), ("vwxyz", "Blue")):
    for letter, shade in zip(letters, RAMPS[name]):
        KEY[letter] = shade


def tile(rows):
    """Sixteen rows of sixteen, or of eight laid twice; '.' is a hole."""
    c = Canvas()
    assert len(rows) == 16, f"{len(rows)} rows are not a tile"
    for y, row in enumerate(rows):
        assert len(row) in (8, 16), f"row {y} is {len(row)} wide"
        for x in range(16):
            char = row[x % len(row)]
            if char != ".":
                c.dot(x, y, KEY[char])
    return c.img


# ---------------------------------------------------------------- the Autoclave's wall, three looks

def flanged():
    """Look 1: a plain drum with one bolted flange a course."""
    return tile([
        "eeeeeeee",
        "dddddddd",
        "dddebddd",
        "dddbaddd",
        "cccccccc",
        "aaaaaaaa",
        "bbbbbbbb",
        "bbbbbbbb",
        "bbbbbbbb",
        "bbbbbbbb",
        "bbbbbbbb",
        "bbbbbbbb",
        "bbbbbbbb",
        "bbbbbbbb",
        "bbbbbbbb",
        "aaaaaaaa",
    ])


def hooped():
    """Look 2: thick hoops round a dark drum, two a block."""
    return tile([
        "aaaaaaaa",
        "bbbbbbbb",
        "eeeeeeee",
        "dddddddd",
        "dddddddd",
        "cccccccc",
        "aaaaaaaa",
        "bbbbbbbb",
    ] * 2)


def riveted():
    """Look 3: a forged plate in its own frame, eight rivets round it."""
    return tile([
        "aaaaaaaaaaaaaaaa",
        "adddddddddddddba",
        "adccccccccccccba",
        "adcebccebccebcba",
        "adcbaccbaccbacba",
        "adccccccccccccba",
        "adccccccccccccba",
        "adcebccccccebcba",
        "adcbaccccccbacba",
        "adccccccccccccba",
        "adccccccccccccba",
        "adcebccebccebcba",
        "adcbaccbaccbacba",
        "adccccccccccccba",
        "abbbbbbbbbbbbbba",
        "aaaaaaaaaaaaaaaa",
    ])


def lid(ramp):
    """What a drum or a magnet shows from above: a plain plate, a bolt in two corners."""
    c = Canvas()
    c.rect(0, 0, 15, 15, ramp[2])
    for x, y in ((3, 3), (11, 11)):
        c.dot(x, y, ramp[4])
        c.dot(x + 1, y, ramp[1])
        c.dot(x, y + 1, ramp[1])
        c.dot(x + 1, y + 1, ramp[0])
    return c.img


# ---------------------------------------------------------------- the derrick's girder, three looks

def lattice(light, mid, dark, bolt):
    """Two legs and a cross between them, meeting the next block above and below."""
    rows = [
        "1231111111111123",
        "123222222222212 ".replace(" ", "3"),
        "12312......21123",
        "123.12....21.123",
        "123..12..21..123",
        "1b3...1221...1b3",
        "123...3bb3...123",
        "123...1221...123",
        "123..21..12..123",
        "123.21....12.123",
        "12321......12123",
        "1232........2123",
        "123..........123",
        "1b3..........1b3",
        "123..........123",
        "123..........123",
    ]
    key = {"1": light, "2": mid, "3": dark, "b": bolt}
    c = Canvas()
    for y, row in enumerate(rows):
        for x, char in enumerate(row):
            if char != ".":
                c.dot(x, y, key[char])
    return c.img


def steel_lattice():
    """Look 1: bare steel."""
    return lattice(STEEL[3], STEEL[2], STEEL[0], STEEL[4])


def painted_lattice():
    """Look 2: painted rig yellow."""
    return lattice(GOLD[3], GOLD[2], GOLD[0], STEEL[4])


def red_lattice():
    """Look 3: painted the orange of a mast light."""
    return lattice(HEAT[3], HEAT[2], HEAT[0], STEEL[4])


def girder_top(side):
    """What a girder shows from above: its frame, open in the middle."""
    light, dark = side.getpixel((0, 2)), side.getpixel((2, 2))
    c = Canvas()
    for x in range(16):
        for y in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            if edge < 2:
                c.dot(x, y, light[:3])
            elif edge == 2:
                c.dot(x, y, dark[:3])
    return c.img


def drill_pipe():
    """The string down the middle: a steel pipe with a collar, on a dark ground."""
    return tile([
        "0000abbbbbba0000",
        "0000bdeedcba0000",
        "0000bdeedcba0000",
        "0000bdeedcba0000",
        "0000bdeedcba0000",
        "0000bdeedcba0000",
        "000abbbbbbbba000",
        "000beddddccba000",
        "000beddddccba000",
        "000abbbbbbbba000",
        "0000bdeedcba0000",
        "0000bdeedcba0000",
        "0000bdeedcba0000",
        "0000bdeedcba0000",
        "0000bdeedcba0000",
        "0000bdeedcba0000",
    ])


# ---------------------------------------------------------------- the ring's magnet, three looks

def wound():
    """Look 1: copper wound round a steel yoke."""
    return tile([
        "eeeeeeee",
        "dddddddd",
        "bbbbbbbb",
        "aaaaaaaa",
        "onmlonml",
        "onmlonml",
        "nmlknmlk",
        "nmlknmlk",
        "nmlknmlk",
        "nmlknmlk",
        "mlkkmlkk",
        "mlkkmlkk",
        "aaaaaaaa",
        "dddddddd",
        "cccccccc",
        "aaaaaaaa",
    ])


def cryostat():
    """Look 2: a blue cooled tank with a silver flange, as the real ones wear."""
    return tile([
        "vvvvvvvv",
        "yyyyyyyy",
        "zzzzzzzz",
        "yyyyyyyy",
        "xxxxxxxx",
        "xxxxxxxx",
        "VVVVVVVV",
        "YYYYYYYY",
        "XXXXXXXX",
        "VVVVVVVV",
        "xxxxxxxx",
        "wwwwwwww",
        "wwwwwwww",
        "wwwwwwww",
        "vvvvvvvv",
        "vvvvvvvv",
    ])


def superconductor():
    """Look 3: violet conductor bars between silver clamps."""
    return tile([
        "XXXXXXXX",
        "VVVVVVVV",
        "UUUUUUUU",
        "PTSRPTSR",
        "PSRQPSRQ",
        "PSRQPSRQ",
        "PSRQPSRQ",
        "YYYYYYYY",
        "WWWWWWWW",
        "UUUUUUUU",
        "PTSRPTSR",
        "PSRQPSRQ",
        "PSRQPSRQ",
        "PRQQPRQQ",
        "WWWWWWWW",
        "UUUUUUUU",
    ])


def detector():
    """The chamber's wall: scintillator crystals in a rack, four by four."""
    return tile([
        "00000000",
        "0OON0NNM",
        "0ONN0NMM",
        "0NNM0MML",
        "00000000",
        "0NNM0OON",
        "0NMM0ONN",
        "0MML0NNM",
    ] * 2)


# ---------------------------------------------------------------- the controllers' fronts

def front(picture, bar="FFFF", over="machine_casing_formed"):
    """The mod's own front: the formed casing, a dark window, the machine's picture in it and
    the blue bar under it."""
    c = Canvas()
    c.img.paste(texture(over), (0, 0))
    c.rect(4, 3, 11, 10, CASING[0])
    for y, row in enumerate(picture):
        assert len(row) == 8, f"a front's row {y} is not eight wide"
        for x, char in enumerate(row):
            if char != ".":
                c.dot(4 + x, 3 + y, KEY[char])
    c.dot(4, 12, CASING[0])
    c.dot(5, 12, FLUX[4])
    c.hline(6, 10, 12, FLUX[3])
    return c.img


def autoclave_front():
    """A crystal growing in the brine."""
    return front([
        "bbbbbbbb",
        "k..Y...k",
        "k.YXY..k",
        "kmYXWmmk",
        "klYXWWlk",
        "klXXWWYk",
        "klXWWXWk",
        "kkkkkkkk",
    ])


def drill_front():
    """The bit, going down."""
    return front([
        "..bdcb..",
        "..bdcb..",
        ".bedccb.",
        ".HGHGHG.",
        ".IHIHIH.",
        "..HGHG..",
        "3..IH..3",
        "23.G..32",
    ])


def collider_front():
    """Two beams that meet."""
    return front([
        "........",
        "P..O...P",
        ".P..Y.P.",
        "LMNYYNML",
        "LMNYYNML",
        ".P.Y..P.",
        "P...O..P",
        "........",
    ])


class Look:
    """A block's look and the ways it continues: "sideways", "upwards", both, or None for one
    that closes its own frame."""

    def __init__(self, label, draw, claims, holes=False):
        self.label, self.draw, self.claims, self.holes = label, draw, claims, holes


# ---------------------------------------------------------------- the shapes: block by block

def box(width, tall, deep, y0=0):
    """Every surface position of a box."""
    return {(x, y0 + y, z) for x in range(width) for y in range(tall) for z in range(deep)
            if x in (0, width - 1) or y in (0, tall - 1) or z in (0, deep - 1)}


def upright(stop):
    """A: a vessel standing up, rounder the larger it is, a strip of glass up the middle of
    every side."""
    side, tall = 2 * stop + 1, 2 * stop + 2
    mid = side // 2
    blocks = {}
    inside = 0
    for x in range(side):
        for z in range(side):
            corner = min(x, side - 1 - x) + min(z, side - 1 - z)
            cut = stop - 1
            if corner < cut:
                continue
            walled = min(x, z, side - 1 - x, side - 1 - z) == 0 or side == 7 and corner == 2
            for y in range(tall):
                if walled or y in (0, tall - 1):
                    glass = 0 < y < tall - 1 and (x == mid or z == mid)
                    blocks[x, y, z] = "glass" if glass else "own"
                else:
                    inside += 1
    blocks[mid, 0, side - 1] = "controller"
    return blocks, inside


def lying(stop):
    """B: a drum lying down with the controller for its door, glass along both flanks."""
    side, deep = 2 * stop + 1, 2 * stop + 3
    mid = side // 2
    blocks = {}
    for x, y, z in box(side, side, deep):
        glass = y == mid and x in (0, side - 1) and 0 < z < deep - 1
        blocks[x, y, z] = "glass" if glass else "own"
    blocks[mid, mid, deep - 1] = "controller"
    return blocks, (side - 2) ** 2 * (deep - 2)


def tubes(stop):
    """C: a rack of glass tubes on a floor, one, four or nine, each with its cap."""
    side = 2 * stop + 1
    blocks = {(x, 0, z): "own" for x in range(side) for z in range(side)}
    for x in range(1, side, 2):
        for z in range(1, side, 2):
            for y in (1, 2, 3):
                blocks[x, y, z] = "glass"
            blocks[x, 4, z] = "own"
    blocks[side // 2, 0, side - 1] = "controller"
    return blocks, 3 * stop * stop


def square(width, centre):
    """The rim of a square round a centre."""
    half = width // 2
    return {(centre + dx, centre + dz) for dx in range(-half, half + 1) for dz in range(-half, half + 1)
            if half in (abs(dx), abs(dz))}


def corners(width, centre):
    half = width // 2
    return {(centre + dx * half, centre + dz * half) for dx in (-1, 1) for dz in (-1, 1)}


def rig(base, widths, floor=1):
    """A derrick: a floor of casing, then for every width a storey of two courses of legs and
    one of beams all round, the crown of casing on top and the pipe down the middle."""
    centre = base // 2
    blocks = {}
    for y in range(floor):
        for x in range(base):
            for z in range(base):
                if floor == 1 or y in (0, floor - 1) or x in (0, base - 1) or z in (0, base - 1):
                    blocks[x, y, z] = "casing"
    y = floor
    widths = list(widths)
    for storey, width in enumerate(widths):
        for course in range(3):
            spots = corners(width, centre)
            if course == 2:
                # The beams carry the next storey's legs where it is narrower.
                spots = square(width, centre) | corners(widths[min(storey + 1, len(widths) - 1)], centre)
            for x, z in spots:
                blocks[x, y, z] = "own"
            y += 1
    half = widths[-1] // 2
    for d in range(-half, half + 1):
        # A tower wider than its crown carries it on two beams across.
        blocks[centre + d, y - 1, centre] = blocks[centre, y - 1, centre + d] = "own"
    for x in range(centre - 1, centre + 2):
        for z in range(centre - 1, centre + 2):
            blocks[x, y, z] = "casing"
    for deep in range(y):
        blocks[centre, deep, centre] = "pipe"
    blocks[centre, floor // 2, base - 1] = "controller"
    return blocks


def tapered(stop):
    """A: the oil derrick, a storey narrower every three blocks."""
    base = 2 * stop + 3
    return rig(base, range(base, 1, -2)), stop * stop


def straight(stop):
    """B: a straight tower as wide as its floor."""
    base = 2 * stop + 1
    return rig(base, [base] * (stop + 1)), stop * stop


def housed(stop):
    """C: a closed machine house with a slim mast on it."""
    base = 2 * stop + 3
    return rig(base, [3] * (stop + 1), floor=3), stop * stop


RADIUS = {1: 6, 2: 10, 3: 14}


def way(radius):
    """The beam's way: a rounded octagon, one block wide, every block touching the next."""
    flat = round(radius * 0.42)
    cut = radius + flat
    cells = set()
    for x in range(-radius, radius + 1):
        for z in range(-radius, radius + 1):
            ax, az = abs(x), abs(z)
            if (ax == radius and az <= flat) or (az == radius and ax <= flat):
                cells.add((x, z))
            elif ax < radius and az < radius and ax >= flat and az >= flat and ax + az in (cut, cut - 1):
                cells.add((x, z))
    return cells


def beside(cells):
    """Everything within one block of the way and not on it, corners included."""
    return {(x + dx, z + dz) for x, z in cells for dx in (-1, 0, 1) for dz in (-1, 0, 1)} - cells


def chamber(blocks, radius, tall):
    """The detector where the beams meet, at the front of the ring: casing on every edge of the
    box, detector in its faces, the controller in the middle of the front."""
    for spot in [p for p in blocks if abs(p[0]) <= 2 and abs(p[2] - radius) <= 2]:
        del blocks[spot]
    for x, y, z in box(5, tall, 5):
        edges = (x in (0, 4)) + (y in (0, tall - 1)) + (z in (0, 4))
        blocks[x - 2, y, z + radius - 2] = "casing" if edges >= 2 else "detector"
    for x in (-2, 2):
        blocks[x, 1, radius] = "glass"
    blocks[0, 1, radius + 2] = "controller"
    return blocks


def housing(blocks, radius):
    """The box the beams meet in as it is built: three blocks every way, a strip of detector up
    the front, over the top and down the back, the controller under the strip."""
    for spot in [p for p in blocks if abs(p[0]) <= 1 and abs(p[2] - radius) <= 1]:
        del blocks[spot]
    for x, y, z in box(3, 3, 3):
        if (x, y, z) != (1, 1, 1):
            blocks[x - 1, y, z + radius - 1] = "detector" if x == 1 and y > 0 else "casing"
    for x in (-1, 1):
        blocks[x, 1, radius] = "glass"
    blocks[0, 0, radius + 1] = "controller"
    return blocks


def arches(stop):
    """A: a glass tube on a floor of casing with magnets arched over it: one every third block
    of a straight, and on the slants a bend of three with three of glass between."""
    radius = RADIUS[stop]
    cells = way(radius)
    blocks = {(x, 0, z): "casing" for x, z in cells}
    for x, z in cells:
        blocks[x, 1, z] = "glass"
    for x, z in cells:
        ax, az = abs(x), abs(z)
        if min(ax, az) % 3 == 0 if max(ax, az) == radius else (ax - az) % 6 in (0, 1, 5):
            blocks[x, 2, z] = "own"
            for spot in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)):
                if spot not in cells:
                    for y in (0, 1, 2):
                        blocks[spot[0], y, spot[1]] = "own"
    return housing(blocks, radius), stop * stop


def tunnel(stop):
    """B: a closed tunnel of magnets three wide and three tall, the beam out of sight."""
    radius = RADIUS[stop]
    cells = way(radius)
    blocks = {}
    for x, z in cells:
        blocks[x, 0, z] = blocks[x, 2, z] = "own"
        blocks[x, 1, z] = "glass"
    for x, z in beside(cells):
        for y in (0, 1, 2):
            blocks[x, y, z] = "own"
    return chamber(blocks, radius, 5), stop * stop


def flat(stop):
    """C: one block high, the glass between two rails of magnets, to be let into the ground."""
    radius = RADIUS[stop]
    cells = way(radius)
    blocks = {(x, 1, z): "glass" for x, z in cells}
    for x, z in beside(cells):
        blocks[x, 1, z] = "own"
    return chamber(blocks, radius, 3), stop * stop


class Machine:
    """A machine's sheet: its own block's looks, the shapes, what fills the rest of a shape and
    how large the pictures are."""

    def __init__(self, key, title, own, looks, shapes, scale, lines):
        self.key, self.title, self.own, self.looks = key, title, own, looks
        self.shapes, self.scale, self.lines = shapes, scale, lines


SIDEWAYS, BOTH = ("sideways",), ("sideways", "upwards")

MACHINES = [
    Machine("autoclave", "Autoclave", "pressure casing", [
        Look("1 bolted flanges", flanged, SIDEWAYS),
        Look("2 hoops", hooped, BOTH),
        Look("3 riveted plate", riveted, None),
    ], [
        ("A upright vessel", upright, "a strip of Reactor Glass up every side"),
        ("B lying drum", lying, "the controller is its door"),
        ("C rack of tubes", tubes, "1, 4 or 9 glass tubes on a floor"),
    ], 0.75, "own"),
    Machine("deep_drill", "Deep Drill", "derrick frame", [
        Look("1 bare steel", steel_lattice, ("upwards",), holes=True),
        Look("2 rig yellow", painted_lattice, ("upwards",), holes=True),
        Look("3 orange", red_lattice, ("upwards",), holes=True),
    ], [
        ("A tapered derrick", tapered, "narrower every three blocks"),
        ("B straight tower", straight, "as wide as its floor"),
        ("C house and mast", housed, "a closed box with a slim mast"),
    ], 0.75, "own"),
    Machine("collider", "Collider", "beam magnet", [
        Look("1 copper windings", wound, SIDEWAYS),
        Look("2 blue cryostat", cryostat, SIDEWAYS),
        Look("3 violet conductor", superconductor, SIDEWAYS),
    ], [
        ("A arches over a glass tube", arches, "you see the beam between the magnets"),
        ("B closed tunnel", tunnel, "magnets all round, three wide and three tall"),
        ("C flat ring", flat, "one block high, to walk over"),
    ], 0.625, "own"),
]

# design/new-machines.md, section 4: machine, shape letter, then per stop width, height, depth, lot,
# and how many blocks of each kind but the controller.
NOTE = {
    ("autoclave", "A"): [(3, 4, 3, 2, {"own": 25, "glass": 8}), (5, 6, 5, 36, {"own": 73, "glass": 16}), (7, 8, 7, 126, {"own": 145, "glass": 24})],
    ("autoclave", "B"): [(3, 3, 5, 3, {"own": 35, "glass": 6}), (5, 5, 7, 45, {"own": 119, "glass": 10}), (7, 7, 9, 175, {"own": 251, "glass": 14})],
    ("autoclave", "C"): [(3, 5, 3, 3, {"own": 9, "glass": 3}), (5, 5, 5, 12, {"own": 28, "glass": 12}), (7, 5, 7, 27, {"own": 57, "glass": 27})],
    ("deep_drill", "A"): [(5, 8, 5, 1, {"casing": 32, "pipe": 7, "own": 44}), (7, 11, 7, 4, {"casing": 56, "pipe": 10, "own": 80}), (9, 14, 9, 9, {"casing": 88, "pipe": 13, "own": 124})],
    ("deep_drill", "B"): [(3, 8, 3, 1, {"casing": 16, "pipe": 7, "own": 32}), (5, 11, 5, 4, {"casing": 32, "pipe": 10, "own": 76}), (7, 14, 7, 9, {"casing": 56, "pipe": 13, "own": 136})],
    ("deep_drill", "C"): [(5, 10, 5, 1, {"casing": 72, "pipe": 9, "own": 32}), (7, 13, 7, 4, {"casing": 128, "pipe": 12, "own": 48}), (9, 16, 9, 9, {"casing": 200, "pipe": 15, "own": 64})],
    ("collider", "A"): [(15, 3, 15, 1, {"casing": 63, "glass": 47, "own": 125, "detector": 5}), (23, 3, 23, 4, {"casing": 95, "glass": 79, "own": 181, "detector": 5}), (31, 3, 31, 9, {"casing": 127, "glass": 111, "own": 325, "detector": 5})],
    ("collider", "B"): [(15, 5, 16, 1, {"own": 338, "glass": 45, "casing": 44, "detector": 51}), (23, 5, 24, 4, {"own": 600, "glass": 77, "casing": 44, "detector": 51}), (31, 5, 32, 9, {"own": 856, "glass": 109, "casing": 44, "detector": 51})],
    ("collider", "C"): [(15, 3, 16, 1, {"glass": 45, "own": 84, "detector": 27, "casing": 36}), (23, 3, 24, 4, {"glass": 77, "own": 150, "detector": 27, "casing": 36}), (31, 3, 32, 9, {"glass": 109, "own": 214, "detector": 27, "casing": 36})],
}


def size_of(blocks):
    spans = []
    for axis in range(3):
        values = [spot[axis] for spot in blocks]
        spans.append(max(values) - min(values) + 1)
    return tuple(spans)


def tally(blocks):
    counts = {}
    for kind in blocks.values():
        if kind != "controller":
            counts[kind] = counts.get(kind, 0) + 1
    return counts


# ---------------------------------------------------------------- what a sheet need not be read for

def check(machines=None, ramps=None, note=None, route=None):
    machines, ramps, route = machines or MACHINES, ramps or RAMPS, route or way
    note = NOTE if note is None else note

    in_file = palette({})
    for name, ramp in ramps.items():
        missing = [colour for colour in ramp if colour not in in_file]
        assert len(ramp) == 5 and not missing, f"the {name} ramp is not in art/palette.gpl: {missing}"
    allowed = {colour for ramp in ramps.values() for colour in ramp}

    for name, image in (("the Autoclave's front", autoclave_front()), ("the drill's front", drill_front()),
                        ("the Collider's front", collider_front()), ("the drill pipe", drill_pipe()),
                        ("the detector", detector())):
        stray = {p[:3] for p in pixels(image)} - allowed
        assert not stray, f"{name} wears a colour off the ramps: {sorted(stray)}"
        assert all(p[3] == 255 for p in pixels(image)), f"{name} has a hole in it"

    for machine in machines:
        for look in machine.looks:
            image = look.draw()
            assert image.size == (16, 16), f"{look.label} is not a 16x16 tile"
            stray = {p[:3] for p in pixels(image) if p[3]} - allowed
            assert not stray, f"{look.label} wears a colour off the ramps: {sorted(stray)}"
            holes = [(x, y) for x in range(16) for y in range(16) if image.getpixel((x, y))[3] == 0]
            if look.holes:
                assert holes and all(2 < x < 13 for x, _ in holes), f"{look.label}: a leg of the lattice is broken"
            else:
                assert not holes, f"{look.label} has a hole in it"
            if look.claims is None:
                ring = {image.getpixel((x, y))[:3] for x in range(16) for y in range(16)
                        if x in (0, 15) or y in (0, 15)}
                assert len(ring) == 1, f"{look.label} does not close its own frame"
            elif look.holes:
                legs = [[image.getpixel((x, y)) for x in (0, 2, 13, 15)] for y in range(16)]
                assert all(row == legs[0] for row in legs), f"{look.label} does not continue upwards"
            else:
                for claim, dx, dy in (("sideways", 8, 0), ("upwards", 0, 8)):
                    if claim in look.claims:
                        assert all(image.getpixel((x, y)) == image.getpixel(((x + dx) % 16, (y + dy) % 16))
                                   for x in range(16) for y in range(16)), f"{look.label} does not continue {claim}"

        for label, shape, _ in machine.shapes:
            rows = []
            for stop in (1, 2, 3):
                blocks, lot = shape(stop)
                where = f"{machine.title} {label}, stop {stop}"
                width, tall, deep = size_of(blocks)
                xs, zs = [p[0] for p in blocks], [p[2] for p in blocks]
                left, right, back, near = min(xs), max(xs), min(zs), max(zs)
                kinds = {spot: "own" if kind == "controller" else kind for spot, kind in blocks.items()}
                front_at = next(spot for spot, kind in blocks.items() if kind == "controller")
                for (x, y, z), kind in kinds.items():
                    mirrored = kinds.get((left + right - x, y, z))
                    if (x, y, z) != front_at:
                        assert mirrored == kind, f"{where} is not the same from left and right at {x},{y},{z}"
                    if machine.key != "collider" and width == deep and front_at not in (
                            (x, y, z), (left + z - back, y, near - (x - left))):
                        turned = kinds.get((left + z - back, y, near - (x - left)))
                        assert turned == kind, f"{where} does not read the same from all four sides at {x},{y},{z}"
                seen, todo = set(), [front_at]
                while todo:
                    x, y, z = todo.pop()
                    if (x, y, z) in seen or (x, y, z) not in blocks:
                        continue
                    seen.add((x, y, z))
                    todo += [(x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)]
                assert len(seen) == len(blocks), f"{where} has {len(blocks) - len(seen)} blocks that touch nothing"
                rows.append((width, tall, deep, lot, tally(blocks)))
            want = note.get((machine.key, label[0]))
            assert want == rows, f"{machine.title} {label}: the counts are not the note's:\n    {rows},"

    for stop, radius in RADIUS.items():
        cells = route(radius)
        for x, z in cells:
            beside_it = sum(spot in cells for spot in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)))
            assert beside_it == 2, f"the beam's way at stop {stop} is no loop: {beside_it} neighbours at {x},{z}"


def selftest():
    def with_look(key, label, draw):
        out = []
        for m in MACHINES:
            looks = [Look(l.label, draw, l.claims, l.holes) if m.key == key and l.label == label else l for l in m.looks]
            out.append(Machine(m.key, m.title, m.own, looks, m.shapes, m.scale, m.lines))
        return out

    def with_shape(key, letter, shape):
        out = []
        for m in MACHINES:
            shapes = [(l, shape, t) if m.key == key and l[0] == letter else (l, s, t) for l, s, t in m.shapes]
            out.append(Machine(m.key, m.title, m.own, m.looks, shapes, m.scale, m.lines))
        return out

    def dotted(draw, x, y, colour):
        def drawn():
            image = draw().copy()
            image.putpixel((x, y), colour)
            return image
        return drawn

    def changed(shape, spot, kind):
        def drawn(stop):
            blocks, lot = shape(stop)
            if kind is None:
                blocks.pop(spot, None)
            else:
                blocks[spot] = kind
            return blocks, lot
        return drawn

    cases = [
        ("a pixel of the flange recoloured", dict(machines=with_look(
            "autoclave", "1 bolted flanges", dotted(flanged, 15, 7, STEEL[4] + (255,)))), "does not continue sideways"),
        ("a pixel of the hoops off every ramp", dict(machines=with_look(
            "autoclave", "2 hoops", dotted(hooped, 3, 3, (1, 2, 3, 255)))), "off the ramps"),
        ("the riveted plate's rim broken", dict(machines=with_look(
            "autoclave", "3 riveted plate", dotted(riveted, 0, 7, STEEL[4] + (255,)))), "does not close its own frame"),
        ("a hole in a leg of the lattice", dict(machines=with_look(
            "deep_drill", "1 bare steel", dotted(steel_lattice, 1, 7, (0, 0, 0, 0)))), "a leg of the lattice is broken"),
        ("a glass block on one side of the vessel only", dict(machines=with_shape(
            "autoclave", "A", changed(upright, (0, 1, 0), "glass"))), "not the same from left and right"),
        ("a casing hung in the air over the derrick", dict(machines=with_shape(
            "deep_drill", "A", lambda stop: ({**tapered(stop)[0], (stop + 1, 40, stop + 1): "casing"}, stop * stop))),
         "touch nothing"),
        ("one derrick frame more on the floor's middle line", dict(machines=with_shape(
            "deep_drill", "A", changed(tapered, (2, 1, 0), "own"))),
         "does not read the same from all four sides"),
        ("a Blue shade changed in the script, not in the file", dict(ramps={
            **RAMPS, "Blue": [(19, 34, 96)] + BLUE[1:]}), "not in art/palette.gpl"),
        ("the beam's way with a gap in it", dict(route=lambda radius: way(radius) - {(radius, 0)}), "is no loop"),
        ("a stop's count one off in the note", dict(note={
            **NOTE, ("collider", "C"): [NOTE["collider", "C"][0][:3] + (99,) + NOTE["collider", "C"][0][4:]]
            + NOTE["collider", "C"][1:]}), "are not the note's"),
    ]
    good = True
    for label, kwargs, because in cases:
        try:
            check(**kwargs)
        except AssertionError as problem:
            red, why = because in str(problem), str(problem).splitlines()[0]
        else:
            red, why = False, "check() passed it"
        good &= red
        print(("RED   " if red else "GREEN ") + label + ": " + why)
    return good


# ---------------------------------------------------------------- drawing

U = 16


def shaded(pixel, by):
    return tuple(int(c * by) for c in pixel[:3]) + (pixel[3],)


def sprite(top, left, right, holes=False):
    """A block seen from the front left as a 32x32 picture: the +z face on the left, the +x
    face on the right. A block with holes shows the insides of its far faces through them."""
    image = Image.new("RGBA", (2 * U, 2 * U), (0, 0, 0, 0))

    def put(x, y, pixel):
        if pixel[3] and 0 <= x < 2 * U and 0 <= y < 2 * U:
            image.putpixel((x, y), pixel)

    if holes:
        for c in range(U):
            for r in range(U):
                put(U + c, c // 2 + r, shaded(left.getpixel((c, r)), 0.40))
                put(c, 7 - c // 2 + r, shaded(right.getpixel((c, r)), 0.34))
    for c in range(U):
        for r in range(U):
            put(c, 8 + c // 2 + r, shaded(left.getpixel((c, r)), 0.86))
            put(U + c, 15 - c // 2 + r, shaded(right.getpixel((c, r)), 0.64))
    for tx in range(U):
        for ty in range(U):
            pixel = top.getpixel((tx, ty))
            for more in (0, 1):
                put(U - 1 + tx - ty + more, (tx + ty) // 2, pixel)
    return image


def marked(front_face):
    """The controller's front with a bright edge, in the pictures only, so it is found at once."""
    image = front_face.copy()
    for n in range(16):
        for spot in ((n, 0), (n, 15), (0, n), (15, n), (n, 1), (n, 14), (1, n), (14, n)):
            image.putpixel(spot, GOLD[3] + (255,))
    return image


def beam(glass, ways):
    """A block of the tube while the machine runs: the beam goes from its middle to every side
    named in `ways` (1 east, 2 west, 4 south, 8 north)."""
    top, side = glass.copy(), glass.copy()
    for n in range(16):
        for across, colour in ((6, FLUX[2]), (7, FLUX[4]), (8, FLUX[4]), (9, FLUX[2])):
            if ways & 1 and n >= 7 or ways & 2 and n <= 8:
                top.putpixel((n, across), colour + (255,))
            if ways & 4 and n >= 7 or ways & 8 and n <= 8:
                if top.getpixel((across, n))[:3] != FLUX[4]:
                    top.putpixel((across, n), colour + (255,))
            side.putpixel((n, across), colour + (255,))
    return sprite(top, side, side)


def sprites(machine, look):
    own = look.draw()
    casing = texture("extreme_temperature_casing_formed")
    glass = texture("reactor_glass_formed")
    fronts = {"autoclave": autoclave_front, "deep_drill": drill_front, "collider": collider_front}
    around = {"autoclave": own, "deep_drill": casing, "collider": casing}[machine.key]
    pipe = drill_pipe()
    tops = {flanged: STEEL, hooped: STEEL, wound: STEEL, cryostat: BLUE, superconductor: SILVER}
    top = girder_top(own) if look.holes else lid(tops[look.draw]) if look.draw in tops else own
    return {
        "own": sprite(top, own, own, look.holes),
        "casing": sprite(casing, casing, casing),
        "glass": sprite(glass, glass, glass),
        **{("beam", ways): beam(glass, ways) for ways in range(16)},
        "pipe": sprite(pipe, pipe, pipe),
        "detector": sprite(detector(), detector(), detector()),
        "controller": sprite(around, marked(fronts[machine.key]()), around),
    }


SOLID = {"casing", "glass", "detector", "controller"}


def iso(blocks, drawn, scale, own_solid, beams=False):
    spots = blocks.keys()
    lowest = min((x + z) * U // 2 - y * U for x, y, z in spots)
    leftmost = min((x - z) * U for x, y, z in spots)
    right = max((x - z) * U for x, y, z in spots) + 2 * U
    bottom = max((x + z) * U // 2 - y * U for x, y, z in spots) + 2 * U
    image = Image.new("RGBA", (right - leftmost, bottom - lowest), (0, 0, 0, 0))
    solid = SOLID | ({"own"} if own_solid else set())
    for x, y, z in sorted(spots, key=lambda p: (p[0] + p[2], p[1])):
        if all(blocks.get(n) in solid for n in ((x + 1, y, z), (x, y + 1, z), (x, y, z + 1))):
            continue
        kind = blocks[x, y, z]
        if kind == "glass" and beams:
            kind = ("beam", sum(bit for bit, spot in ((1, (x + 1, y, z)), (2, (x - 1, y, z)), (4, (x, y, z + 1)),
                                                      (8, (x, y, z - 1))) if blocks.get(spot) in ("glass", "detector")))
        image.alpha_composite(drawn[kind],
                              ((x - z) * U - leftmost, (x + z) * U // 2 - y * U - lowest))
    if scale == 1:
        return image
    return image.resize((round(image.width * scale), round(image.height * scale)), Image.LANCZOS)


def wall(image, across, down, scale):
    out = Image.new("RGBA", (16 * across, 16 * down), (0, 0, 0, 0))
    for i in range(across):
        for j in range(down):
            out.paste(image, (16 * i, 16 * j))
    return out.resize((out.width * scale, out.height * scale), Image.NEAREST)


NAMES = {"own": None, "casing": "extreme temp. casing", "glass": "reactor glass", "pipe": "drill pipe", "detector": "detector"}


def counted(machine, blocks):
    names = {**NAMES, "own": machine.own}
    counts = tally(blocks)
    return [f"{counts[kind]} {names[kind]}" for kind in ("own", "casing", "glass", "detector", "pipe") if kind in counts]


def sheet(machine, shape_look):
    """The looks across the top, the shapes under them, every picture with its size."""
    small, large, head = (ImageFont.load_default(size=n) for n in (13, 16, 22))
    margin, gap = 28, 34
    pictures = []
    drawn = sprites(machine, machine.looks[shape_look])
    for label, shape, line in machine.shapes:
        row = [(shape(stop), iso(shape(stop)[0], drawn, machine.scale,
                                  not machine.looks[shape_look].holes, machine.key == "collider"))
               for stop in (1, 2, 3)]
        pictures.append((label, line, row))
    wide = machine.key == "collider"
    column = max(max(150, p.width) + 0 for _, _, row in pictures for _, p in row)
    row_w = [sum(max(150, p.width) for _, p in row) + 2 * gap for _, _, row in pictures]
    row_h = [max(p.height for _, p in row) + 118 for _, _, row in pictures]
    looks_h = 250
    if wide:
        size = (max(2 * margin + max(row_w), 1420), 60 + looks_h + sum(row_h))
    else:
        size = (2 * margin + sum(row_w) + 2 * gap * 2, 60 + looks_h + max(row_h))
    page = Image.new("RGBA", size, PANEL)
    draw = ImageDraw.Draw(page)
    draw.text((margin, 14), f"{machine.title}: the {machine.own}, three looks", fill=INK, font=head)
    x = margin
    for look in machine.looks:
        image = look.draw()
        draw.text((x, 52), look.label, fill=INK, font=large)
        block = iso({(0, 0, 0): "own"}, sprites(machine, look), 1, False)
        page.alpha_composite(block.resize((96, 96), Image.NEAREST), (x, 84))
        patch = wall(image, 3, 3, 3)
        page.alpha_composite(patch, (x + 116, 78))
        page.alpha_composite(wall(image, 3, 3, 1), (x + 116 + patch.width + 10, 78))
        x += 116 + patch.width + 10 + 48 + 2 * gap
    if x + 330 < size[0] or wide:
        draw.text((x, 52), "controller's front" + (", detector" if wide else ""), fill=INK, font=large)
        fronts = {"autoclave": autoclave_front, "deep_drill": drill_front, "collider": collider_front}
        page.alpha_composite(fronts[machine.key]().resize((96, 96), Image.NEAREST), (x, 84))
        if wide:
            page.alpha_composite(detector().resize((96, 96), Image.NEAREST), (x + 110, 84))
    top = 60 + looks_h
    draw.text((margin, top - 48), "The shape, small / middle / large (drawn in look "
                                    f"{machine.looks[shape_look].label[0]}; yellow edge: the controller)",
              fill=INK, font=head)
    x0, y0 = margin, top
    for index, (label, line, row) in enumerate(pictures):
        draw.text((x0, y0), label, fill=INK, font=large)
        draw.text((x0 + draw.textlength(label, font=large) + 12, y0 + 3), line, fill=MUTED, font=small)
        floor = y0 + row_h[index] - 90
        x = x0
        for (blocks, lot), picture in row:
            cell = max(150, picture.width)
            page.alpha_composite(picture, (x + (cell - picture.width) // 2, floor - picture.height))
            width, tall, deep = size_of(blocks)
            draw.text((x, floor + 6), f"{width} x {deep}, {tall} tall", fill=INK, font=small)
            for n, text in enumerate(counted(machine, blocks)):
                draw.text((x, floor + 22 + 14 * n), text, fill=MUTED, font=small)
            x += cell + gap
        if wide:
            y0 += row_h[index]
        else:
            x0 += row_w[index] + 2 * gap
    out = CANDIDATES / f"new_{machine.key}.png"
    page.save(out)
    print(f"wrote {out} {page.size}")


def main():
    if "--counts" in sys.argv:
        for machine in MACHINES:
            for label, shape, _ in machine.shapes:
                rows = [(*size_of(shape(s)[0]), shape(s)[1], tally(shape(s)[0])) for s in (1, 2, 3)]
                print(f"    ({machine.key!r}, {label[0]!r}): {rows},")
        return
    check()
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    for machine, look in zip(MACHINES, (0, 1, 1)):
        sheet(machine, look)


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    main()
