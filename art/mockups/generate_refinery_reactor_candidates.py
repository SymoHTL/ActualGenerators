"""Candidates for the Refinery and the Chemical Reactor (design/refinery-and-reactor.md, calls
1 to 3): three looks of the Distillation Tray and three of the Reactor Glass, each loose and
formed and laid the way the machine lays it beside the real Machine Casing; the four new
fluids; and three ways to lay each machine, every one at the three stops of its one slider
in isometric with the controller marked. Run from the repo root:

    python art/mockups/generate_refinery_reactor_candidates.py              check(), the sheet
    python art/mockups/generate_refinery_reactor_candidates.py --selftest   check() on broken input

Modelled on generate_ebf_candidates.py, whose controller(), iso(), the loose frame and the
sheet's colours are imported, not copied. The counts under each box are counted by the same
function that draws it, and the design note quotes them; check() holds them to the note.

check() asserts what the sheet would otherwise have to be read for:
- every ramp a look or fluid wears is in art/palette.gpl, and every pixel is on its own ramps;
- a tray continues sideways (it is a course that runs all the way round the column), a glass
  that joins into one window continues both ways, the porthole closes its own frame; a
  "continues" is a shift the tile equals itself under, and a claim needs a shift that moves
  that way (a period of 16 proves nothing, so none is accepted);
- a loose block closes its frame;
- a fluid is opaque and two tones of its own ramp, and continues both ways;
- every layout at every stop is a closed shell that reads the same from all four sides, with
  the controller on a casing position and room for five hatches; in the Refinery every tray
  course is one whole course with casing above and below;
- the counts are the note's, stop by stop.

--selftest runs check() on thirteen mutations put in from outside, each a changed copy of
what check() reads (a look, a layout, a ramp, the stops, the controller's place, the fluid
drawing), and prints RED only when check() failed on the assertion meant for it. Seen red on
2026-12-09, all thirteen: the sight-glass band with one pixel at its right edge recoloured
("does not continue sideways"); the framed pane laid with its frame on ("does not continue
both ways"); the framed pane shaded top to bottom with only a sideways shift to show ("claims
to continue upwards"); the ribbed band with a pixel off every ramp ("off its ramps"); a Glass
shade changed in the script and not in the file ("not in art/palette.gpl"); the formed
porthole with a glass pixel in its rim ("does not close its own frame"); a loose bubble-cap
tray drawn without its frame ("a loose block does not close its frame"); the squat tank with
glass on its front only ("does not read the same from all four sides"); the column with two
tray courses stacked ("not one course between two casing courses"); Refinery A's stop 2 one
block shorter ("are not the note's"); the controller in the middle of the front wall ("no
casing where the controller stands"); Thermal Brine in three tones ("not two tones"); a hole
in Ethylene ("not opaque"). Two more the same day in a copy of this file, to see check()
read the module's own tables: column() laying trays on the odd courses ("the counts (3, 7,
5, 33, 24) are not the note's") and GLASS[0] one off ("not in art/palette.gpl").

A tray is drawn as eight columns laid twice (band()), so an edit to its map cannot break its
period; the sideways assertion guards a drawing that is changed after band(), as the first
mutation does.
"""

import sys
from pathlib import Path

from PIL import Image, ImageDraw

from generate_blast_furnace_textures import STEEL
from generate_ebf_candidates import INK, MARK, MUTED, PANEL, controller, frame, iso, mean, on_surface, texture
from generate_item_mockups import Canvas, CASING, COPPER, HEAT, TRIM
from generate_ore_textures import palette

CANDIDATES = Path("art/mockups/candidates")

# art/palette.gpl, darkest first. Glass is pale with a cold green cast, so it is neither the
# casing's blue-grey nor Flux, the controller's mark; the four fluids are the note's colours.
GLASS = [(46, 66, 70), (82, 112, 116), (128, 164, 166), (180, 212, 210), (228, 244, 240)]
ETHANOL = [(122, 104, 56), (170, 150, 92), (210, 192, 132), (232, 218, 168), (248, 240, 206)]
ETHYLENE = [(132, 158, 178), (170, 194, 212), (202, 222, 236), (224, 238, 248), (242, 250, 255)]
BRINE = [(70, 32, 18), (108, 52, 28), (146, 78, 42), (180, 110, 64), (210, 148, 100)]
SLUDGE = [(16, 11, 8), (30, 21, 15), (46, 33, 24), (64, 48, 35), (88, 68, 50)]

RAMPS = {"Casing": CASING, "Trim": TRIM, "Copper": COPPER, "Heat": HEAT, "Steel": STEEL,
         "Glass": GLASS, "Ethanol": ETHANOL, "Ethylene": ETHYLENE, "Thermal Brine": BRINE,
         "Thermal Sludge": SLUDGE}

# One letter a shade, for the pixel maps: digits the casing, a-e steel, k-o copper,
# p-t glass, u-y ethanol, darkest first.
KEY = {}
for letters, ramp in (("01234", CASING), ("abcde", STEEL), ("klmno", COPPER), ("pqrst", GLASS),
                      ("uvwxy", ETHANOL)):
    for letter, colour in zip(letters, ramp):
        KEY[letter] = colour


def band(rows):
    """A tray course from sixteen rows of eight: laid twice across, so the tile repeats every
    eight pixels sideways and meets the next tray of the ring as it meets itself."""
    c = Canvas()
    for y, row in enumerate(rows):
        assert len(row) == 8, f"row {y} of a band is not eight wide"
        for x in range(16):
            c.dot(x, y, KEY[row[x % 8]])
    return c


def loose(c, formed):
    if not formed:
        frame(c)
    return c


# ---------------------------------------------------------------- the tray, three looks

def bubble_caps(formed):
    """Look 1: two staggered rows of copper caps on the dark tray deck, each dome lit on its
    upper left with the slotted skirt under it, between the casing's own lips."""
    return loose(band([
        "11111111",
        "33333333",
        "22222222",
        "1onm1111",
        "onnml111",
        "mmllk111",
        "k1k1k111",
        "11111onm",
        "l111onnm",
        "k111mmll",
        "k111k1k1",
        "11111111",
        "22222222",
        "22222222",
        "00000000",
        "11111111",
    ]), formed)


def sight_glass(formed):
    """Look 2: a casing band with a slot of glass along it, two windows a block, and in every
    window the liquid's level: glass above, a lit meniscus, the liquid darkening below. Rivets
    in the band above and below; the slot's top wall in shadow, its bottom and right lit."""
    return loose(band([
        "11111111",
        "33333333",
        "22222222",
        "22241222",
        "00000002",
        "0tssss32",
        "0ssrrr32",
        "0xxxxx32",
        "0wwwww32",
        "0vvvvv32",
        "03333332",
        "22222222",
        "22241222",
        "22222222",
        "00000000",
        "11111111",
    ]), formed)


def ribbed(formed):
    """Look 3: plain steel ribs round the column, four of them, each lit on top."""
    return loose(band([
        "11111111",
        "33333333",
        "aaaaaaaa",
        "dddddddd",
        "cccccccc",
        "aaaaaaaa",
        "dddddddd",
        "cccccccc",
        "aaaaaaaa",
        "dddddddd",
        "cccccccc",
        "aaaaaaaa",
        "dddddddd",
        "cccccccc",
        "00000000",
        "11111111",
    ]), formed)


# ---------------------------------------------------------------- the reactor glass, three looks

def rim(c, sides):
    """The thin steel frame of a pane, on the sides named: lit on top and left, dark on the
    bottom and right. Loose, a pane wears it all round; in a window only where the window ends."""
    if "top" in sides:
        c.hline(0, 15, 0, STEEL[3])
    if "left" in sides:
        c.vline(0, 0, 15, STEEL[3])
    if "bottom" in sides:
        c.hline(0, 15, 15, STEEL[1])
    if "right" in sides:
        c.vline(15, 0, 15, STEEL[1])
    return c


ALL_SIDES = ("top", "left", "bottom", "right")


def framed_pane(formed):
    """Look 1: light glass with a double glint. Each streak is a diagonal that leaves a block
    where the next one picks it up, so panes laid together are one window with long streaks
    across it; the steel frame goes only where the window ends. A shade band beside the glints
    was tried first and turned the window into hatching."""
    c = Canvas()
    for y in range(16):
        for x in range(16):
            c.dot(x, y, GLASS[4] if (x + y) % 16 in (2, 3, 6) else GLASS[3])
    return c if formed else rim(c, ALL_SIDES)


# A round window of eight in a steel flange of twelve, lit from the upper left: the flange's
# outer edge light there and dark opposite, its inner edge the other way round (the glass sits
# in it), four rivets on its diagonals, two glints on the glass. The first, drawn from a rule,
# had a two-pixel flange whose lower right sank into the plate and read as an open C.
PORTHOLE = [
    "1111111111111111",
    "1333333333333301",
    "132222dddd222201",
    "1322ddbbbbdd2201",
    "132debrrrrbea201",
    "132dbrstssrda201",
    "13dbrststssrda01",
    "13dbrtstssssda01",
    "13dbrstsssssda01",
    "13dbrsssssssda01",
    "132dbrsssssda201",
    "132dedrsssdea201",
    "1322aaddddaa2201",
    "132222aaaa222201",
    "1000000000000001",
    "1111111111111111",
]


def porthole(formed):
    """Look 2: a casing plate (the formed casing's rim and bevel, without its bolts) with a
    round window in a riveted flange. Every block is its own porthole, loose or in a wall."""
    c = Canvas()
    for y, row in enumerate(PORTHOLE):
        for x, char in enumerate(row):
            c.dot(x, y, KEY[char])
    return c


def wired(formed):
    """Look 3: glass with a square wire mesh in it, two cells a block, and one glint streak.
    Mesh and streak both meet the next block as they meet themselves."""
    c = Canvas()
    for y in range(16):
        for x in range(16):
            if x % 8 == 4 or y % 8 == 4:
                colour = GLASS[1]
            elif (x + y) % 16 in (1, 2):
                colour = GLASS[4]
            else:
                colour = GLASS[3]
            c.dot(x, y, colour)
    return c if formed else rim(c, ALL_SIDES)


class Look:
    """A block's look: how it is drawn, the ramps it may wear, the shifts its formed tile equals
    itself under, the ways it claims to continue (None: it closes its own frame), the ramp its
    loose frame is in, and whether a window of it wears the steel rim where it ends."""

    def __init__(self, label, draw, ramps, shifts, claims, edge, rimmed=False):
        self.label, self.draw, self.ramps, self.shifts = label, draw, ramps, shifts
        self.claims, self.edge, self.rimmed = claims, edge, rimmed


TRAYS = [
    Look("1 bubble caps", bubble_caps, ("Casing", "Copper", "Trim"), [(8, 0)], ("sideways",), "Trim"),
    Look("2 sight-glass band", sight_glass, ("Casing", "Glass", "Ethanol", "Trim"), [(8, 0)],
         ("sideways",), "Trim"),
    Look("3 ribbed band", ribbed, ("Casing", "Steel", "Trim"), [(8, 0)], ("sideways",), "Trim"),
]
GLASSES = [
    Look("1 framed pane", framed_pane, ("Glass", "Steel"), [(1, -1)], ("sideways", "upwards"), "Steel",
         rimmed=True),
    Look("2 riveted porthole", porthole, ("Casing", "Steel", "Glass"), None, None, "Casing"),
    Look("3 wired glass", wired, ("Glass", "Steel"), [(8, 8)], ("sideways", "upwards"), "Steel", rimmed=True),
]


# ---------------------------------------------------------------- the four fluids

# A still surface: four short wave strokes, lit (arched crests were tried first and tiled into
# fish scales); the lower half is the upper laid eight across, so the
# tile equals itself shifted (8, 8) and a tank of it has no seam either way.
RIPPLE_TOP = [
    "................",
    ".11111..........",
    "......111.......",
    "................",
    "...........11...",
    "1............111",
    "................",
    "................",
]
RIPPLE = RIPPLE_TOP + [row[8:] + row[:8] for row in RIPPLE_TOP]


def fluid(ramp, base, crest):
    c = Canvas()
    for y, row in enumerate(RIPPLE):
        for x, char in enumerate(row):
            c.dot(x, y, ramp[crest] if char == "1" else ramp[base])
    return c


# name, ramp name, the surface's shade, the crests' shade
FLUIDS = [
    ("Ethanol", "Ethanol", 2, 3),
    ("Ethylene", "Ethylene", 2, 3),
    ("Thermal Brine", "Thermal Brine", 2, 3),
    ("Thermal Sludge", "Thermal Sludge", 1, 2),
]


def fluid_tile(entry, ramps):
    name, ramp, base, crest = entry
    return fluid(ramps[ramp], base, crest).img


# ---------------------------------------------------------------- the two machines, three layouts each

def column(side, tall, x, y, z):
    """Casing base and cap; between them casing and the machine's own block in turn, casing
    first and last: its block is always one course between two casing courses, and a hatch
    fits in every casing course up the column."""
    if y in (0, tall - 1):
        return "casing"
    return "special" if y % 2 == 0 else "casing"


def vessel(side, tall, x, y, z):
    """Casing on every edge of the box, the machine's own block in the faces."""
    edges = (x in (0, side - 1)) + (y in (0, tall - 1)) + (z in (0, side - 1))
    return "casing" if edges >= 2 else "special"


def squat(side, tall, x, y, z):
    """Casing top and bottom, one course of the machine's own block between."""
    return "casing" if y in (0, tall - 1) else "special"


class Layout:
    def __init__(self, label, rule, stops, lines):
        self.label, self.rule, self.stops, self.lines = label, rule, stops, lines


# machine, its own block, whether that block is always one course between two casing courses,
# the layouts
MACHINES = [
    ("Refinery", "tray", True, [
        Layout("A column", column, [(3, 7), (5, 9), (7, 11)],
               ["2N+1 square, 2N+5 tall: two blocks taller than the furnace's box at every stop",
                "casing base and cap, casing and tray courses in turn; hatches in every casing course"]),
        Layout("B the furnace's box", column, [(3, 5), (5, 7), (7, 9)],
               ["2N+1 square, 2N+3 tall: the Electric Blast Furnace's box",
                "the same courses, tray where its coils are"]),
        Layout("C a 3x3 column", column, [(3, 5), (3, 7), (3, 9)],
               ["3x3 always; the stops are height only",
                "the same courses; the lot barely grows"]),
    ]),
    ("Reactor", "glass", False, [
        Layout("A vessel", vessel, [(3, 3), (5, 5), (7, 7)],
               ["a cube, 2N+1 every way: casing on every edge, reactor glass in the faces",
                "hatches on the edges; stop 1 is one block of glass a face"]),
        Layout("B the furnace's box", column, [(3, 5), (5, 7), (7, 9)],
               ["the Electric Blast Furnace's box, glass courses where its coils are",
                "hatches in every casing course"]),
        Layout("C squat tank", squat, [(3, 3), (5, 3), (7, 3)],
               ["2N+1 square, 3 tall: casing top and bottom, one glass course",
                "hatches in the top and bottom"]),
    ]),
]

# The note's table (design/refinery-and-reactor.md, section 3): machine, layout letter, then
# per stop side, tall, batch, casing (the controller's one taken off), the machine's own block.
NOTE = {
    ("Refinery", "A"): [(3, 7, 5, 41, 16), (5, 9, 63, 113, 48), (7, 11, 225, 217, 96)],
    ("Refinery", "B"): [(3, 5, 3, 33, 8), (5, 7, 45, 97, 32), (7, 9, 175, 193, 72)],
    ("Refinery", "C"): [(3, 5, 3, 33, 8), (3, 7, 5, 41, 16), (3, 9, 7, 49, 24)],
    ("Reactor", "A"): [(3, 3, 1, 19, 6), (5, 5, 27, 43, 54), (7, 7, 125, 67, 150)],
    ("Reactor", "B"): [(3, 5, 3, 33, 8), (5, 7, 45, 97, 32), (7, 9, 175, 193, 72)],
    ("Reactor", "C"): [(3, 3, 1, 17, 8), (5, 3, 9, 49, 16), (7, 3, 25, 97, 24)],
}


def tally(rule, side, tall):
    counts = {"casing": 0, "special": 0}
    for x in range(side):
        for y in range(tall):
            for z in range(side):
                if on_surface(side, tall, x, y, z):
                    counts[rule(side, tall, x, y, z)] += 1
    counts["casing"] -= 1  # the controller stands on one
    counts["batch"] = (side - 2) * (side - 2) * (tall - 2)
    return counts


# ---------------------------------------------------------------- what the sheet need not be read for

def pixels(tile):
    return [tile.getpixel((x, y)) for y in range(tile.height) for x in range(tile.width)]


def ring(tile):
    return [tile.getpixel((x, y))[:3] for x in range(16) for y in range(16) if x in (0, 15) or y in (0, 15)]


def way(shift):
    dx, dy = shift[0] % 16, shift[1] % 16
    return "both ways" if dx and dy else "sideways" if dx else "upwards"


def check_continues(label, tile, shifts, claims):
    for dx, dy in shifts:
        for x in range(16):
            for y in range(16):
                assert tile.getpixel((x, y)) == tile.getpixel(((x + dx) % 16, (y + dy) % 16)), \
                    f"{label} does not continue {way((dx, dy))}: not the same shifted by {(dx, dy)} at {x},{y}"
    if "sideways" in claims:
        assert any(dx % 16 for dx, _ in shifts), f"{label} claims to continue sideways and repeats on no sideways shift"
    if "upwards" in claims:
        assert any(dy % 16 for _, dy in shifts), f"{label} claims to continue upwards and repeats on no upwards shift"


def check(trays=None, glasses=None, fluids=None, machines=None, ramps=None, where=None, drawn=None):
    trays, glasses = trays or TRAYS, glasses or GLASSES
    fluids, machines = fluids or FLUIDS, machines or MACHINES
    ramps, where, drawn = ramps or RAMPS, where or controller, drawn or fluid_tile

    in_file = palette({})
    for name, ramp in ramps.items():
        missing = [colour for colour in ramp if colour not in in_file]
        assert len(ramp) == 5 and not missing, f"the {name} ramp is not in art/palette.gpl: {missing}"

    for look in trays + glasses:
        allowed = {colour for name in look.ramps for colour in ramps[name]}
        for formed in (False, True):
            tile = look.draw(formed).img
            assert tile.size == (16, 16), f"{look.label} is not a 16x16 tile"
            stray = {p[:3] for p in pixels(tile)} - allowed
            assert not stray, f"{look.label} wears a colour off its ramps: {sorted(stray)}"
            assert all(p[3] == 255 for p in pixels(tile)), f"{look.label} has a hole in it"
        assert all(p in ramps[look.edge] for p in ring(look.draw(False).img)), \
            f"{look.label}: a loose block does not close its frame"
        tile = look.draw(True).img
        if look.claims is None:
            assert all(p in CASING for p in ring(tile)), f"{look.label} does not close its own frame"
        else:
            check_continues(look.label, tile, look.shifts, look.claims)

    for entry in fluids:
        name, ramp = entry[0], entry[1]
        tile = drawn(entry, ramps)
        assert tile.size == (16, 16), f"{name} is not a 16x16 tile"
        assert all(p[3] == 255 for p in pixels(tile)), f"{name} is not opaque"
        tones = {p[:3] for p in pixels(tile)}
        assert len(tones) == 2, f"{name} is not two tones but {len(tones)}"
        assert tones <= set(ramps[ramp]), f"{name} wears a colour off its ramps: {sorted(tones - set(ramps[ramp]))}"
        check_continues(name, tile, [(8, 8)], ("sideways", "upwards"))

    for machine, own, one_course, layouts in machines:
        for layout in layouts:
            label = f"{machine} {layout.label}"
            assert len(layout.stops) == 3, f"{label} has not three stops"
            for stop, (side, tall) in enumerate(layout.stops):
                size = f"{label} at {side}x{side}x{tall}"
                rule = layout.rule
                for x in range(side):
                    for y in range(tall):
                        for z in range(side):
                            if not on_surface(side, tall, x, y, z):
                                continue
                            here = rule(side, tall, x, y, z)
                            assert here in ("casing", "special"), f"{size} has a hole in its shell"
                            turned = rule(side, tall, z, y, side - 1 - x)
                            mirrored = rule(side, tall, side - 1 - x, y, z)
                            assert here == turned == mirrored, f"{size} does not read the same from all four sides"
                            if one_course and here == "special":
                                course = {rule(side, tall, a, y, b) for a in range(side) for b in range(side)
                                          if on_surface(side, tall, a, y, b)}
                                assert 0 < y < tall - 1 and course == {"special"} and \
                                    rule(side, tall, x, y - 1, z) == rule(side, tall, x, y + 1, z) == "casing", \
                                    f"{size}: a {own} course is not one course between two casing courses"
                assert rule(side, tall, *where(side, tall)) == "casing", f"{size} has no casing where the controller stands"
                counts = tally(rule, side, tall)
                assert counts["casing"] >= 5, f"{size} has no room for an energy, two item and two fluid hatches"
                assert counts["special"] > 0 and counts["batch"] >= 1, f"{size} leaves out its {own} or its inside"
                got = (side, tall, counts["batch"], counts["casing"], counts["special"])
                want = NOTE[(machine, layout.label[0])][stop]
                assert got == want, f"{size}: the counts {got} are not the note's {want}"


def selftest():
    """check() on input broken on purpose, RED when it fails for the reason the case is about."""
    def replaced(looks, label, **changes):
        out = []
        for look in looks:
            if look.label == label:
                look = Look(**{**vars(look), **changes})
            out.append(look)
        return out

    def recoloured(draw, x, y, colour, formed_only=True):
        def drawn(formed):
            c = draw(formed)
            if formed or not formed_only:
                c.dot(x, y, colour)
            return c
        return drawn

    def machines_with(machine, letter, **changes):
        out = []
        for name, own, one_course, layouts in MACHINES:
            if name == machine:
                layouts = [Layout(**{**vars(l), **changes}) if l.label[0] == letter else l for l in layouts]
            out.append((name, own, one_course, layouts))
        return out

    def brine_three_tones(entry, ramps):
        tile = fluid_tile(entry, ramps)
        if entry[0] == "Thermal Brine":
            tile = tile.copy()
            tile.putpixel((0, 0), BRINE[4] + (255,))
        return tile

    def ethylene_hole(entry, ramps):
        tile = fluid_tile(entry, ramps)
        if entry[0] == "Ethylene":
            tile = tile.copy()
            tile.putpixel((3, 3), (0, 0, 0, 0))
        return tile

    def shaded_down(formed):
        c = Canvas()
        for y in range(16):
            c.hline(0, 15, y, GLASS[3] if y < 8 else GLASS[2])
        return c if formed else rim(c, ALL_SIDES)

    cases = [
        ("a pixel at the sight-glass band's right edge recoloured", dict(trays=replaced(
            TRAYS, "2 sight-glass band", draw=recoloured(sight_glass, 15, 7, ETHANOL[2]))),
         "does not continue sideways"),
        ("the framed pane laid with its frame on", dict(glasses=replaced(
            GLASSES, "1 framed pane", draw=lambda formed: framed_pane(False))), "does not continue both ways"),
        ("the framed pane shaded top to bottom, a sideways shift all it shows", dict(glasses=replaced(
            GLASSES, "1 framed pane", draw=shaded_down, shifts=[(1, 0)])), "claims to continue upwards"),
        ("a pixel of the ribbed band off every ramp", dict(trays=replaced(
            TRAYS, "3 ribbed band", draw=recoloured(ribbed, 6, 6, (200, 100, 50), formed_only=False))),
         "off its ramps"),
        ("a Glass shade changed in the script, not in the file", dict(ramps={
            **RAMPS, "Glass": GLASS[:2] + [(129, 164, 166)] + GLASS[3:]}), "not in art/palette.gpl"),
        ("a glass pixel in the porthole's rim", dict(glasses=replaced(
            GLASSES, "2 riveted porthole", draw=recoloured(porthole, 0, 7, GLASS[3]))),
         "does not close its own frame"),
        ("a loose bubble-cap tray without its frame", dict(trays=replaced(
            TRAYS, "1 bubble caps", draw=lambda formed: bubble_caps(True))),
         "a loose block does not close its frame"),
        ("the squat tank with glass on its front only", dict(machines=machines_with(
            "Reactor", "C", rule=lambda s, t, x, y, z: "special" if 0 < y < t - 1 and z == s - 1 else "casing")),
         "does not read the same from all four sides"),
        ("the column with two tray courses stacked", dict(machines=machines_with(
            "Refinery", "A", rule=lambda s, t, x, y, z: "casing" if y in (0, t - 1) or y % 3 == 0 else "special")),
         "not one course between two casing courses"),
        ("Refinery A's stop 2 one block shorter", dict(machines=machines_with(
            "Refinery", "A", stops=[(3, 7), (5, 8), (7, 11)])), "are not the note's"),
        ("the controller in the middle of the front wall", dict(where=lambda s, t: (s // 2, t // 2, s - 1)),
         "no casing where the controller stands"),
        ("Thermal Brine in three tones", dict(drawn=brine_three_tones), "not two tones"),
        ("a hole in Ethylene", dict(drawn=ethylene_hole), "not opaque"),
    ]

    results = []
    for label, kwargs, because in cases:
        try:
            check(**kwargs)
        except AssertionError as problem:
            results.append((label, because in str(problem), str(problem)))
        else:
            results.append((label, False, "check() passed it"))

    for label, red, why in results:
        print(("RED   " if red else "GREEN ") + label + ": " + why)
    return all(red for _, red, _ in results)


# ---------------------------------------------------------------- drawing

ACROSS = 9


def wall(tile, scale):
    """The column as it stands, top to bottom: casing, casing, TRAY, casing, TRAY, casing,
    casing; nine blocks of the ring across."""
    casing = texture("machine_casing_formed")
    rows = [casing, casing, tile, casing, tile, casing, casing]
    image = Image.new("RGBA", (16 * ACROSS, 16 * len(rows)))
    for j, row in enumerate(rows):
        for i in range(ACROSS):
            image.paste(row, (16 * i, 16 * j))
    return image.resize((image.width * scale, image.height * scale), Image.NEAREST)


def face(look, n, scale):
    """A face of the vessel n blocks across: a ring of casing, glass inside. A glass that joins
    wears its steel rim only where the window ends."""
    casing = texture("machine_casing_formed")
    image = Image.new("RGBA", (16 * n, 16 * n))
    for i in range(n):
        for j in range(n):
            if i in (0, n - 1) or j in (0, n - 1):
                image.paste(casing, (16 * i, 16 * j))
                continue
            c = look.draw(True)
            if look.rimmed:
                sides = [side for side, edge in (("top", j == 1), ("left", i == 1), ("bottom", j == n - 2),
                                                 ("right", i == n - 2)) if edge]
                rim(c, sides)
            image.paste(c.img, (16 * i, 16 * j))
    return image.resize((image.width * scale, image.height * scale), Image.NEAREST)


def main():
    check()
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    margin, gap = 24, 24
    col_w = 16 * ACROSS * 3 + 10 + 16 * ACROSS
    sheet_w = 2 * margin + 3 * col_w + 2 * gap
    tray_top = 110
    glass_head = tray_top + 16 * 7 * 3 + 28
    glass_top = glass_head + 104
    fluid_head = glass_top + 362 + 28
    layouts_head = fluid_head + 120
    row_h = 236
    sheet = Image.new("RGBA", (sheet_w, layouts_head + 64 + 3 * row_h), PANEL)
    draw = ImageDraw.Draw(sheet)

    draw.text((margin, 10), "Refinery, the Distillation Tray: three looks. Small pair: loose, and as it stands in the "
                            "column. Wall (3x, and 1x beside it), top to bottom:", fill=INK)
    draw.text((margin, 24), "casing, casing, TRAY, casing, TRAY, casing, casing; a tray course runs all the way round, "
                            "so it continues sideways. The casing is the mod's real texture.", fill=MUTED)
    for index, look in enumerate(TRAYS):
        x = margin + index * (col_w + gap)
        draw.text((x, 46), look.label, fill=INK)
        sheet.paste(look.draw(False).img.resize((48, 48), Image.NEAREST), (x + 150, 44))
        sheet.paste(look.draw(True).img.resize((48, 48), Image.NEAREST), (x + 150 + 56, 44))
        look.draw(True).img.save(CANDIDATES / f"refinery_tray_{look.label[0]}.png")
        sheet.paste(wall(look.draw(True).img, 3), (x, tray_top))
        sheet.paste(wall(look.draw(True).img, 1), (x + 16 * ACROSS * 3 + 10, tray_top))

    draw.text((margin, glass_head), "Chemical Reactor, the Reactor Glass: three looks. Small pair: loose, and as it "
                                    "stands in a face. A vessel's face at stop 3 (7x7, 5x5 glass) and stop 2 (5x5, 3x3 "
                                    "glass), 3x, and both at 1x below.", fill=INK)
    draw.text((margin, glass_head + 14), "1 and 3 join into one window, with the steel rim only where the window "
                                         "ends; 2 is a porthole a block. The casing is the mod's real texture.",
              fill=MUTED)
    for index, look in enumerate(GLASSES):
        x = margin + index * (col_w + gap)
        draw.text((x, glass_head + 42), look.label, fill=INK)
        sheet.paste(look.draw(False).img.resize((48, 48), Image.NEAREST), (x + 150, glass_head + 40))
        sheet.paste(look.draw(True).img.resize((48, 48), Image.NEAREST), (x + 150 + 56, glass_head + 40))
        look.draw(True).img.save(CANDIDATES / f"reactor_glass_{look.label[0]}.png")
        sheet.paste(face(look, 7, 3), (x, glass_top))
        sheet.paste(face(look, 5, 3), (x + 346, glass_top))
        sheet.paste(face(look, 7, 1), (x + 346, glass_top + 250))
        sheet.paste(face(look, 5, 1), (x + 346 + 122, glass_top + 250))

    draw.text((margin, fluid_head), "The four fluids, still, 16x16 at 3x and laid 3x3 at 1x as a tank draws them; "
                                    "two tones of one ramp each, opaque. The ramps beside them are new in "
                                    "art/palette.gpl.", fill=INK)
    for index, entry in enumerate(FLUIDS):
        x = margin + index * 300
        y = fluid_head + 24
        tile = fluid_tile(entry, RAMPS)
        draw.text((x, y), entry[0], fill=INK)
        sheet.paste(tile.resize((48, 48), Image.NEAREST), (x, y + 18))
        tank = Image.new("RGBA", (48, 48))
        for i in range(3):
            for j in range(3):
                tank.paste(tile, (16 * i, 16 * j))
        sheet.paste(tank, (x + 58, y + 18))
        for shade, colour in enumerate(RAMPS[entry[1]]):
            draw.rectangle([x + 118 + 14 * shade, y + 18, x + 128 + 14 * shade, y + 28], fill=colour, outline=MUTED)
        draw.text((x + 118, y + 34), f"{entry[1]} 1-5", fill=MUTED)

    casing_colour = mean(texture("machine_casing_formed"))
    table = []
    half = (sheet_w - 2 * margin) // 2
    for block_index, (machine, own, _, layouts) in enumerate(MACHINES):
        left = margin + block_index * half
        colours = {"casing": casing_colour, "special": ETHANOL[2] if own == "tray" else GLASS[3],
                   "controller": MARK}
        draw.text((left, layouts_head), f"The {machine}, three ways to lay it, each at its three stops (one slider). "
                                        "Seen from the front left.", fill=INK)
        x = left
        for name, text in (("casing", "machine casing (a hatch replaces one)"),
                           ("special", "distillation tray" if own == "tray" else "reactor glass"),
                           ("controller", "the controller")):
            draw.rectangle([x, layouts_head + 18, x + 10, layouts_head + 28], fill=colours[name], outline=MUTED)
            draw.text((x + 16, layouts_head + 18), text, fill=MUTED)
            x += 40 + 6 * len(text)
        for index, layout in enumerate(layouts):
            top = layouts_head + 64 + index * row_h
            bottom = top + row_h - 20
            draw.text((left, top), layout.label, fill=INK)
            x = left
            for side, tall in layout.stops:
                picture = iso(layout.rule, side, tall, colours)
                sheet.alpha_composite(picture, (x, bottom - picture.height))
                x += picture.width + 22
            text_x = left + 380
            for offset, line in enumerate(layout.lines):
                draw.text((text_x, top + 22 + 14 * offset), line, fill=MUTED)
            for stop, (side, tall) in enumerate(layout.stops, start=1):
                counts = tally(layout.rule, side, tall)
                row = (f"stop {stop}:  {side}x{side} footprint, {tall:>2} tall   batch {counts['batch']:>3}   "
                       f"{counts['casing']:>3} casing   {counts['special']:>3} {own}")
                draw.text((text_x, top + 64 + 16 * (stop - 1)), row, fill=INK)
                table.append(f"{machine:<8} {layout.label:<20} {row}")

    out = CANDIDATES / "refinery_reactor.png"
    sheet.save(out)
    print(f"wrote {out} {sheet.size}")
    for row in table:
        print(row)


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    main()
