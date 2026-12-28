"""Mockup textures for the Growth Chamber, the Drilling Rig and the Particle Collider: their walls loose, formed, as the plate that runs on into the next
block and with details, and the three controllers' fronts. The Darmstadtium Ingot is
generate_ore_textures.py's, with every other ingot, the Scintillator Crystal generate_holo_icons.py's. Run from the repo root:

    python art/mockups/generate_new_machine_textures.py             the textures, after check(), and a sheet to read
    python art/mockups/generate_new_machine_textures.py --selftest  check() seen failing on broken textures

The looks are the vessel's bolted flanges, the derrick in orange and the magnets in a blue
cryostat, drawn by generate_new_machine_candidates.py and imported from there, not copied. What
this script adds is what the sheet did not show, the connected textures. Every face of a
formed shell is nine quads (client/ConnectedCasingModel): the rim two pixels wide comes from the
PANEL where a formed block stands past that edge and from the block's own FORMED texture where
nothing does; its middle is the panel or one of the detail tiles, picked by position as often as
ModBlockStateProvider's shares say. So:
- the drum is one plate with the bolts of its lid, over every course and round every fold of the
  vessel, and wears its bolted flanges where the vessel ends: over the top, along the foot, round
  the windows, with a strap down either side (until 2026-12-28 each course had flanges of its own,
  a line across the wall at every block). The loose block keeps both flanges;
- the magnet is the cryostat's blue with one hoop round its middle, run on sideways, and the
  cryostat's two silver bands where the ring ends, for the same reason;
- both wear a lid of their own from above, one plate with that strap round the edge of the whole of
  it (`_top_panel` and `_top_formed`), so the top joins as the walls do;
- the derrick's panel is the cross alone, which runs on corner to corner into the next block;
  legs and beams are the rim, so they stand along the edges of the lattice and nowhere inside it;
- the detector is a rack of crystals four pixels apart, so it has no seam;
- the drill pipe is no cube but a 3D model: its
  picture is cut up by datagen's model, ModBlockStateProvider.pipe, whose words say which pixels go
  where; the collar is the plate that holds it in the derrick's floor and under its crown;
- the beam tube is laid in pieces like the tap's rings: a straight and a bend, each a whole face.

check() is run before anything is written:
- every texture is 16x16 and on its own ramps, and every ramp is in art/palette.gpl;
- only the lattice has holes, its rim has none, and at least a third of its panel is open;
- the drum, the magnet and the detector close their frame while they are loose;
- a panel meets the next block: the hoop repeats sideways, the cross and the rack both ways; the
  drum's plate is one colour round all four edges and the magnet's above and below its hoop, so no course shows; a lid's plate is one colour along its four edges, too;
- what ends has a rim: the formed drum, magnet and lids differ from their plate all round, are
  their plate inside it, and the rim repeats every half block, the step ShellFace runs it on by;
- a detail tile is its panel outside the middle ten pixels, shows something, and no two are alike;
- the pipe's seam and its shoulder run round all its sides in rows of one colour, or steps would show
  where two sides meet; what is drawn by four boxes lying across each other (shoulder, cut end, bore)
  is one colour each, or it would flicker; its details keep to the pipe between the joints;
- the tube's straight reads the same from both of its long sides and the bend's two ends are the
  straight's end, so the beam has no step however the pieces are turned;
- the fronts carry their wall's two-pixel rim.

--selftest breaks a texture in code for each check and prints RED when check() failed on the
assertion meant for it.
"""

import sys
from math import hypot
from pathlib import Path

from PIL import Image

from generate_ebf_textures import check_on_ramps, check_opaque, check_size
from generate_new_machine_candidates import (BLUE, KEY, RAMPS, autoclave_front, collider_front, cryostat, detector, drill_front,
                                             flanged, lid, red_lattice, tile)
from generate_blast_furnace_textures import STEEL
from generate_item_mockups import CASING, COPPER, FLUX, GOLD, HEAT, SCORCH, SILVER, VOID
from generate_ore_textures import palette
from generate_refinery_reactor_candidates import GLASS

ROOT = Path(__file__).resolve().parents[2]
BLOCKS = ROOT / "src/main/resources/assets/actualgenerators/textures/block"
SHEET = ROOT / "art/mockups/candidates/new_machine_textures.png"
SIZE = 16
CLEAR = (0, 0, 0, 0)
INNER = range(3, 13)


def rgba(image):
    return image.convert("RGBA")


def dot(image, x, y, colour):
    image.putpixel((x, y), tuple(colour) + (255,))


def ringed(tile, colour):
    """A loose block: the tile with a dark line round it."""
    out = tile.copy()
    for n in range(SIZE):
        for x, y in ((n, 0), (n, SIZE - 1), (0, n), (SIZE - 1, n)):
            dot(out, x, y, colour)
    return out


def ended(tile, light, dark, rim):
    """The end of a wall: a strap down either side, lit from the left, and over them the rows of
    `rim`, eight pixels that repeat, along the top and the foot."""
    out = tile.copy()
    for y in range(SIZE):
        for x, colour in ((0, light), (1, dark), (SIZE - 2, light), (SIZE - 1, dark)):
            dot(out, x, y, colour)
    for y, row in rim.items():
        for x in range(SIZE):
            dot(out, x, y, KEY[row[x % len(row)]])
    return out


def lipped(tile, light, dark):
    """The end of a lid: the same strap all round it."""
    out = tile.copy()
    for inset, colour in ((0, light), (1, dark)):
        for n in range(inset, SIZE - inset):
            for x, y in ((n, inset), (n, SIZE - 1 - inset), (inset, n), (SIZE - 1 - inset, n)):
                dot(out, x, y, colour)
    return out


def detail(base, ox, oy, rows):
    """The base with a detail drawn on it from a map; '.' keeps what is there."""
    out = base.copy()
    for y, row in enumerate(rows):
        for x, char in enumerate(row):
            if char != ".":
                dot(out, ox + x, oy + y, KEY[char])
    return out


# ---------------------------------------------------------------- the vessel

FLANGE = {0: "eeeeeeee", 1: "dddbaddd", 14: "dddbaddd", 15: "aaaaaaaa"}


def drum():
    """The loose block: a length of the vessel between its two flanges."""
    return ringed(rgba(flanged()), STEEL[0])


def plate(bolts=True):
    """The vessel's side: one steel plate, with the bolts of its lid. A detail stands in their place."""
    out = Image.new("RGBA", (SIZE, SIZE), STEEL[1] + (255,))
    for x, y in ((3, 3), (11, 11)) if bolts else ():
        for dx, dy, shade in ((0, 0, 3), (1, 0, 2), (0, 1, 0), (1, 1, 0)):
            dot(out, x + dx, y + dy, STEEL[shade])
    return out


def drum_details():
    """A pressure gauge, a valve wheel, a patch riveted over the plate, a pilot light."""
    base = plate(False)
    return [
        detail(base, 5, 7, (".aeea.",
                            "eYYYYd",
                            "eYaYYd",
                            "eYYBYd",
                            "dYYYYb",
                            ".dbba.")),
        detail(base, 5, 7, (".DDDD.",
                            "D.dc.C",
                            "Ddeedb",
                            "DcddcB",
                            "C.cb.B",
                            ".CBBB.")),
        detail(base, 3, 7, ("eeeeeeeeed",
                            "edccccccda",
                            "ecbccccbca",
                            "ecccccccca",
                            "edccccccda",
                            "daaaaaaaaa")),
        detail(base, 6, 8, ("aaaa",
                            "aDEa",
                            "aCDa",
                            "aaaa")),
    ]


# ---------------------------------------------------------------- the derrick

def cross():
    """The lattice with neither leg nor beam: two bars from corner to corner and a bolt where they meet."""
    out = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    for y in range(SIZE):
        for x in range(SIZE):
            if (x + y) % SIZE in (SIZE - 1, 0):
                dot(out, x, y, HEAT[2] if (x + y) % SIZE else HEAT[0])
    for y in range(SIZE):
        for x in range(SIZE):
            if (x - y) % SIZE in (0, 1):
                dot(out, x, y, HEAT[0] if (x - y) % SIZE else HEAT[3])
    for x, y, colour in ((7, 7, STEEL[4]), (8, 7, STEEL[3]), (7, 8, STEEL[3]), (8, 8, STEEL[1])):
        dot(out, x, y, colour)
    return out


def girder():
    """The cross in its legs and beams: what a block of the derrick shows where nothing stands beside it."""
    out = cross()
    for n in range(SIZE):
        for x, y, colour in ((0, n, HEAT[3]), (1, n, HEAT[0]), (SIZE - 2, n, HEAT[2]), (SIZE - 1, n, HEAT[0])):
            dot(out, x, y, colour)
    # The beams over the legs: a corner is drawn along a beam that goes on, too, and has to be beam there.
    for n in range(SIZE):
        for x, y, colour in ((n, 1, HEAT[0]), (n, SIZE - 2, HEAT[2]), (n, SIZE - 1, HEAT[0]), (n, 0, HEAT[3])):
            dot(out, x, y, colour)
    return out


def girder_details():
    """A gusset plate bolted over the crossing, and a work lamp hung in it."""
    base = cross()
    return [
        detail(base, 4, 4, (".DDDDDD.",
                            "DDDDDDDC",
                            "DDeDDeDC",
                            "DDDDDDDC",
                            "DDDDDDDC",
                            "DDeDDeDC",
                            "DDDDDDCB",
                            ".CCCCCB.")),
        detail(base, 5, 5, (".aaaa.",
                            "abJJba",
                            "aJJJJa",
                            "aJJJIa",
                            "abIIba",
                            ".aaaa.")),
    ]


# ---------------------------------------------------------------- the pipe

# The columns the four sides are in, three each, and what of their height a detail may change; and the rows of what is
# one colour, right of the sides.
PIPE_SIDES = range(0, 12)
PIPE_BODY = range(3, 13)
PIPE_PATCHES = {"cut end": range(6, 9), "bore": range(9, 13)}
# From one side to the next a groove climbs four pixels: after four sides, half way round, it is a block higher, and the
# picture of the same four sides goes on where it left off. Two grooves, half a block apart.
PIPE_SIDE = 3
PIPE_CLIMB = 4
PIPE_GROOVE = "aac"


def pipe_groove(x, y):
    """How deep in its groove a pixel of the sides is: 0 and 1 are the groove, 2 its lit edge, the rest is the land."""
    return (y + PIPE_CLIMB * x // PIPE_SIDE) % 8


def pipe():
    """Dark steel with grooves winding up the string, as the heavy pipe over a drill bit has them."""
    rows = []
    for y in range(SIZE):
        sides = "".join((PIPE_GROOVE + "bbbbb")[pipe_groove(x, y)] for x in PIPE_SIDES)
        rows.append(sides + ("0000" if y in PIPE_PATCHES["bore"] else "bbbb"))
    return rgba(tile(rows))


def pipe_details():
    """A ring of the derrick's paint on the lands, and mud that stayed in the grooves."""
    base = pipe()
    ring = ["".join("." if pipe_groove(x, y) < 2 else paint for x in PIPE_SIDES) for y, paint in ((6, "D"), (7, "C"), (8, "B"))]
    mud = ["".join({0: "k", 1: "l"}.get(pipe_groove(x, y), ".") for x in PIPE_SIDES) for y in range(4, 11)]
    return [detail(base, 0, 6, ring), detail(base, 0, 4, mud)]


def pipe_collar():
    """The plate that fills the block round the pipe: bolted down at its corners, dark where the pipe goes through."""
    return rgba(tile([
        "eddddddddddddddc",
        "dccccccccccccccb",
        "dcebccccccccebcb",
        "dcbaccccccccbacb",
        "dcccccaaaacccccb",
        "dcccaa1111aacccb",
        "dccca111111acccb",
        "dcca11111111accb",
        "dcca11111111accb",
        "dccca111111acccb",
        "dcccaa1111aacccb",
        "dcccccaaaacccccb",
        "dcebccccccccebcb",
        "dcbaccccccccbacb",
        "dccccccccccccccb",
        "cbbbbbbbbbbbbbba",
    ]))


# ---------------------------------------------------------------- the ring

BAND = {0: "YYYYYYYY", 1: "vvvvvvvv", 14: "YYYYYYYY", 15: "vvvvvvvv"}


def tank():
    """The loose block: the cryostat between its two silver bands."""
    return ringed(rgba(cryostat()), BLUE[0])


def hooped():
    """The cryostat's side as the ring runs on: its blue, and one silver hoop round the middle."""
    out = Image.new("RGBA", (SIZE, SIZE), BLUE[2] + (255,))
    for y, colour in ((6, SILVER[3]), (7, SILVER[2]), (8, SILVER[0]), (9, BLUE[1])):
        for x in range(SIZE):
            dot(out, x, y, colour)
    return out


def tank_details():
    """A cable port, a relief valve, frost on the cold side."""
    base = hooped()
    frost = base.copy()
    for x, y in ((3, 11), (4, 11), (5, 11), (6, 11), (8, 11), (9, 11), (10, 11), (12, 11), (4, 12), (5, 12), (9, 12), (10, 12), (5, 10), (10, 10)):
        dot(frost, x, y, BLUE[4])
    for x, y in ((4, 10), (9, 10), (6, 12), (11, 11)):
        dot(frost, x, y, BLUE[3])
    return [
        detail(base, 5, 3, (".YYYX.",
                            "YaaaaV",
                            "YaonaV",
                            "XanmaV",
                            "XaaaaU",
                            ".VVUU.")),
        detail(base, 6, 9, (".YX.", "YYXV", ".XV.", "XWVU")),
        frost,
    ]


LIT = {"O": "J", "N": "J", "M": "I", "L": "H"}  # a crystal of the rack a particle went through
DEAD = {"O": "3", "N": "2", "M": "1", "L": "1"}


def rack():
    return rgba(detector())


def crystals(cells, shades):
    """The rack with some of its crystals in other shades; a cell is one crystal, 0 to 3 either way."""
    out = rack()
    swap = {KEY[a]: KEY[b] for a, b in shades.items()}
    for cx, cy in cells:
        for y in range(4 * cy + 1, 4 * cy + 4):
            for x in range(4 * cx + 1, 4 * cx + 4):
                colour = out.getpixel((x, y))[:3]
                dot(out, x, y, swap.get(colour, colour))
    return out


def rack_details():
    """A shower caught by four crystals, a track through two, a readout board, one crystal gone dark."""
    board = detail(rack(), 4, 5, ("33333332",
                                  "32222221",
                                  "32N2N2N1",
                                  "32222221",
                                  "32oo2oo1",
                                  "21111111"))
    return [crystals(((1, 1), (2, 1), (1, 2), (2, 2)), LIT), crystals(((1, 2), (2, 1)), LIT), board, crystals(((2, 2),), DEAD)]


def rack_framed():
    """The rack where the wall ends: a steel edge round it."""
    out = rack()
    for n in range(SIZE):
        dot(out, n, 0, STEEL[3])
        dot(out, 0, n, STEEL[3])
    for n in range(SIZE):
        dot(out, n, SIZE - 1, STEEL[0])
        dot(out, SIZE - 1, n, STEEL[0])
    return out


BEAM = {6: FLUX[2], 7: FLUX[4], 8: FLUX[4], 9: FLUX[2]}


def tube_shade(across, along):
    """The tube's shade so far across it, counted from a rail: rail, glass, the beam in the middle, glass, rail."""
    if across <= 0 or across >= SIZE - 1:
        return STEEL[3]
    if across in (1, SIZE - 2):
        return STEEL[1]
    if across in BEAM:
        return BEAM[across]
    if across in (5, 10):
        return GLASS[3]
    # A glint on the glass, away from the ends so that no two pieces have to agree on it.
    return GLASS[2] if 4 <= along <= 6 and across in (3, 12) else GLASS[1]


def tube_straight(lit=True):
    out = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    for y in range(SIZE):
        for x in range(SIZE):
            colour = tube_shade(y, x)
            dot(out, x, y, colour if lit or colour not in BEAM.values() else GLASS[0])
    return out


def tube_bend():
    """From the left edge to the top one, round the top-left corner."""
    out = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    for y in range(SIZE):
        for x in range(SIZE):
            if x == 0 or y == 0:
                colour = tube_shade(max(x, y), 0)
            elif max(x, y) == SIZE - 1:
                colour = STEEL[3]
            else:
                colour = tube_shade(min(SIZE - 3, int(hypot(x + 0.5, y + 0.5))), 0)
            dot(out, x, y, colour)
    dot(out, SIZE - 2, 0, STEEL[1])
    dot(out, 0, SIZE - 2, STEEL[1])
    return out


# ---------------------------------------------------------------- the controllers' fronts

WINDOW = (4, 3, 11, 10)  # what front() draws its picture in, and the bar under it at y 12


def switched_off(colour):
    """The same shade two steps down its ramp: a picture nobody has switched on."""
    for ramp in RAMPS.values():
        if colour in ramp:
            return ramp[max(0, ramp.index(colour) - 2)]
    return colour


def on_wall(drawn, wall, lit):
    """A front of the sheet, its window and its bar, let into the wall its controller stands in."""
    out = wall.copy()
    x0, y0, x1, y1 = WINDOW
    for y in list(range(y0, y1 + 1)) + [12]:
        for x in range(x0, x1 + 1):
            if y == 12 and x == x1:
                continue
            colour = drawn.getpixel((x, y))[:3]
            dot(out, x, y, colour if lit else switched_off(colour))
    return out



# ---------------------------------------------------------------- the list, and its checks

DRUM = (STEEL, SILVER, HEAT, COPPER)
LATTICE = (HEAT, STEEL, GOLD)
PIPE = (CASING, STEEL, HEAT, COPPER)
TANK = (BLUE, SILVER, STEEL, COPPER)
RACK = (CASING, FLUX, GOLD, STEEL, COPPER)
TUBE = (GLASS, STEEL, FLUX)
FRONT = (STEEL, SILVER, HEAT, COPPER, CASING, FLUX, VOID, GOLD, SCORCH)


def wall(name):
    return rgba(Image.open(BLOCKS / f"{name}.png"))


def everything():
    """name -> (directory, image, the ramps it may wear)."""
    out = {}

    def block(name, image, ramps):
        out[name] = (BLOCKS, image, ramps)

    drum_loose, drum_formed = drum(), ended(plate(), STEEL[3], STEEL[0], FLANGE)
    block("pressure_casing", drum_loose, DRUM)
    block("pressure_casing_formed", drum_formed, DRUM)
    block("pressure_casing_panel", plate(), DRUM)
    block("pressure_casing_top", ringed(rgba(lid(STEEL)), STEEL[0]), DRUM)
    block("pressure_casing_top_formed", lipped(rgba(lid(STEEL)), STEEL[3], STEEL[0]), DRUM)
    block("pressure_casing_top_panel", rgba(lid(STEEL)), DRUM)
    block("derrick_frame", rgba(red_lattice()), LATTICE)
    block("derrick_frame_formed", girder(), LATTICE)
    block("derrick_frame_panel", cross(), LATTICE)
    block("drill_pipe", pipe(), PIPE)
    block("drill_pipe_collar", pipe_collar(), PIPE)
    block("beam_magnet", tank(), TANK)
    block("beam_magnet_formed", ended(hooped(), SILVER[3], SILVER[0], BAND), TANK)
    block("beam_magnet_panel", hooped(), TANK)
    block("beam_magnet_top", ringed(rgba(lid(BLUE)), BLUE[0]), TANK)
    block("beam_magnet_top_formed", lipped(rgba(lid(BLUE)), SILVER[3], SILVER[0]), TANK)
    block("beam_magnet_top_panel", rgba(lid(BLUE)), TANK)
    block("detector", rack_framed(), RACK)
    block("detector_formed", rack_framed(), RACK)
    block("detector_panel", rack(), RACK)
    block("beam_tube", tube_straight(False), TUBE)
    block("beam_tube_formed", tube_straight(), TUBE)
    block("beam_tube_bend", tube_bend(), TUBE)
    for name, details, ramps in (("pressure_casing_panel", drum_details(), DRUM), ("derrick_frame_panel", girder_details(), LATTICE),
                                 ("drill_pipe", pipe_details(), PIPE), ("beam_magnet_panel", tank_details(), TANK),
                                 ("detector_panel", rack_details(), RACK)):
        for number, image in enumerate(details, 1):
            block(f"{name}_{number}", image, ramps)
    extreme, extreme_formed = wall("extreme_temperature_casing"), wall("extreme_temperature_casing_formed")
    for name, drawn, loose, formed in (("growth_chamber", autoclave_front(), drum_loose, drum_formed),
                                       ("drilling_rig", drill_front(), extreme, extreme_formed),
                                       ("particle_collider", collider_front(), extreme, extreme_formed)):
        block(f"{name}_front", on_wall(rgba(drawn), loose, False), FRONT)
        block(f"{name}_front_formed", on_wall(rgba(drawn), formed, True), FRONT)
    return out


HOLED = ("derrick_frame",)
CLOSED = {"pressure_casing": STEEL, "beam_magnet": BLUE, "detector": STEEL}
FRONTS = {"growth_chamber": "pressure_casing", "drilling_rig": "extreme_temperature_casing", "particle_collider": "extreme_temperature_casing"}


def pixels():
    return [(x, y) for y in range(SIZE) for x in range(SIZE)]


def details_of(textures):
    """panel name -> its detail tiles' names."""
    found = {}
    for name in textures:
        base, _, number = name.rpartition("_")
        if number.isdigit():
            found.setdefault(base, []).append(name)
    return found


def check_meets(textures):
    """A panel's edge is what the next block's edge runs on from: the plate is one colour there, the
    hoop and the rack repeat, the cross reaches the corner it leaves by at the corner it comes in."""
    for name, sides in (("pressure_casing_panel", True), ("beam_magnet_panel", False)):
        image = textures[name][1]
        for x, y in pixels():
            if y not in INNER or sides and x not in INNER:
                assert image.getpixel((x, y)) == image.getpixel((0, 0)), f"{name} draws a line at every block's edge, at {x},{y}"
    for name in ("beam_magnet_panel", "detector_panel"):
        image = textures[name][1]
        for x, y in pixels():
            assert image.getpixel((x, y)) == image.getpixel(((x + 8) % SIZE, y)), f"{name} does not repeat sideways at {x},{y}"
    image = textures["detector_panel"][1]
    for x, y in pixels():
        assert image.getpixel((x, y)) == image.getpixel((x, (y + 8) % SIZE)), f"detector_panel does not repeat upwards at {x},{y}"
    image = textures["derrick_frame_panel"][1]
    for x, y in pixels():
        inside = 7 <= x <= 8 and 7 <= y <= 8
        on = (x - y) % SIZE in (0, 1) or (x + y) % SIZE in (SIZE - 1, 0)
        assert (image.getpixel((x, y))[3] > 0) == (on or inside), f"derrick_frame_panel: the cross is broken at {x},{y}"


def check_pipe(textures):
    """Eight sides are cut out of one picture and four boxes make each end: no groove may step, no end flicker."""
    image = textures["drill_pipe"][1]
    for x in PIPE_SIDES:
        for y in range(SIZE):
            beside = ((x + PIPE_SIDE) % len(PIPE_SIDES), (y - PIPE_CLIMB) % SIZE)
            assert image.getpixel((x, y)) == image.getpixel(beside), f"drill_pipe: a groove breaks off between {x},{y} and {beside[0]},{beside[1]}"
    for what, rows in PIPE_PATCHES.items():
        colours = {image.getpixel((x, y)) for y in rows for x in range(PIPE_SIDES[-1] + 1, SIZE)}
        assert len(colours) == 1, f"drill_pipe: its {what} is {len(colours)} colours, and four boxes lie across each other there"


def check_lids(textures):
    for name in ("pressure_casing_top", "beam_magnet_top"):
        plate, ended = textures[f"{name}_panel"][1], textures[f"{name}_formed"][1]
        edge = [p for p in pixels() if min(p) == 0 or max(p) == SIZE - 1]
        colours = {plate.getpixel(p) for p in edge}
        assert len(colours) == 1, f"{name}_panel does not run on into the next lid: {len(colours)} colours along its edge"
        assert not [p for p in edge if ended.getpixel(p) in colours], f"{name}_formed has no strap where the lid ends"
        inner = [p for p in pixels() if 2 <= min(p) and max(p) <= SIZE - 3 and plate.getpixel(p) != ended.getpixel(p)]
        assert not inner, f"{name}_formed is not its plate at {inner[0]}"


def check_ends(textures):
    """Where a wall ends it has its rim, and nothing of the rim stands inside it."""
    for name in ("pressure_casing", "beam_magnet"):
        plain, end = textures[f"{name}_panel"][1], textures[f"{name}_formed"][1]
        for x, y in pixels():
            here = end.getpixel((x, y))
            if 2 <= x <= SIZE - 3 and 2 <= y <= SIZE - 3:
                assert here == plain.getpixel((x, y)), f"{name}_formed is not its plate at {x},{y}"
            elif y in (0, SIZE - 1):
                assert here != plain.getpixel((x, y)), f"{name}_formed has no rim at {x},{y}"
            elif x in (0, SIZE - 1) and y in INNER:
                # The strap crosses the hoop, whose light row is the strap's own silver: one line, and not the plate's.
                assert here == end.getpixel((x, 3)) != plain.getpixel((x, 3)), f"{name}_formed has no strap at {x},{y}"
        for n in range(2, SIZE // 2 - 2):
            for m in (0, 1, SIZE - 2, SIZE - 1):
                assert end.getpixel((n, m)) == end.getpixel((n + 8, m)) and end.getpixel((m, n)) == end.getpixel((m, n + 8)), \
                    f"{name}_formed: its rim does not come again half a block on, at {n}"


def check_tube(textures):
    straight, bend = textures["beam_tube_formed"][1], textures["beam_tube_bend"][1]
    for x, y in pixels():
        assert straight.getpixel((x, y)) == straight.getpixel((x, SIZE - 1 - y)), f"beam_tube_formed is not its own mirror image at {x},{y}"
    for n in range(SIZE):
        end = straight.getpixel((0, n))
        assert end == straight.getpixel((SIZE - 1, n)), f"beam_tube_formed's two ends differ at {n}"
        assert bend.getpixel((0, n)) == end, f"beam_tube_bend's left end is not the straight's at {n}"
        assert bend.getpixel((n, 0)) == end, f"beam_tube_bend's top end is not the straight's at {n}"


def check(textures=None, colours=None):
    textures = textures or everything()
    colours = colours or palette()
    for name, (_, image, ramps) in textures.items():
        check_size(name, image)
        check_on_ramps(name, image, ramps)
        for ramp in ramps:
            missing = [colour for colour in ramp if colour not in colours]
            assert not missing, f"{name}: a ramp with {missing[0]} is not in art/palette.gpl"
        if not name.startswith(HOLED):
            check_opaque(name, image)
    for name in ("derrick_frame", "derrick_frame_formed"):
        image = textures[name][1]
        shut = [p for p in pixels() if min(p) < 2 or max(p) > SIZE - 3]
        assert all(image.getpixel(p)[3] == 255 for p in shut if name != "derrick_frame" or p[0] < 2 or p[0] > SIZE - 3), \
            f"{name}: a hole in a leg"
    for name in ("derrick_frame", "derrick_frame_formed", "derrick_frame_panel"):
        open_ = sum(1 for p in pixels() if textures[name][1].getpixel(p)[3] == 0)
        assert open_ * 3 >= SIZE * SIZE, f"{name} is no lattice: {open_} pixels open"
    for name, ramp in CLOSED.items():
        image = textures[name][1]
        stray = [p for p in pixels() if (min(p) == 0 or max(p) == SIZE - 1) and image.getpixel(p)[:3] not in ramp]
        assert not stray, f"{name} does not close its frame at {stray[0]}"
    check_meets(textures)
    check_lids(textures)
    check_ends(textures)
    check_pipe(textures)
    for panel, names in details_of(textures).items():
        plain = textures[panel][1]
        seen = []
        for name in names:
            image = textures[name][1]
            changed = [p for p in pixels() if image.getpixel(p) != plain.getpixel(p)]
            across, up = (PIPE_SIDES, PIPE_BODY) if panel == "drill_pipe" else (INNER, INNER)
            outside = [p for p in changed if p[0] not in across or p[1] not in up]
            assert not outside, f"{name} is not {panel} at {outside[0]}"
            assert len(changed) >= 6, f"{name} shows nothing: {len(changed)} pixels"
            assert image.tobytes() not in seen, f"{name} is another detail over again"
            seen.append(image.tobytes())
    check_tube(textures)
    for machine, casing in FRONTS.items():
        for suffix in ("", "_formed"):
            front = textures[f"{machine}_front{suffix}"][1]
            around = textures[f"{casing}{suffix}"][1] if f"{casing}{suffix}" in textures else wall(f"{casing}{suffix}")
            for p in pixels():
                if min(p) < 2 or max(p) > SIZE - 3:
                    assert front.getpixel(p) == around.getpixel(p), f"{machine}_front{suffix}: rim is not {casing}{suffix}'s at {p}"
    return textures


def selftest():
    """Every check on a texture broken on purpose, red for the reason the case is about."""

    def broken(name, change):
        textures = everything()
        directory, image, ramps = textures[name]
        image = image.copy()
        image = change(image) or image
        textures[name] = (directory, image, ramps)
        return dict(textures=textures)

    def spot(x, y, colour):
        return lambda image: image.putpixel((x, y), tuple(colour) + (255,) if len(colour) == 3 else colour)

    cases = [
        ("a colour of nobody's on the drum", broken("pressure_casing_panel", spot(8, 8, (1, 2, 3))), "off its ramps"),
        ("a hole in the magnet", broken("beam_magnet_formed", spot(5, 5, CLEAR)), "a hole in a block"),
        ("a hole in the derrick's leg", broken("derrick_frame_formed", spot(0, 9, CLEAR)), "a hole in a leg"),
        ("the lattice filled in", broken("derrick_frame_panel", lambda image: Image.new("RGBA", (SIZE, SIZE), HEAT[2] + (255,))), "is no lattice"),
        ("the loose drum without its line", broken("pressure_casing", spot(0, 8, SILVER[4])), "does not close its frame"),
        ("a flange across every course of the drum", broken("pressure_casing_panel", lambda image: rgba(flanged())), "draws a line at every block's edge"),
        ("a band along every block of the magnet", broken("beam_magnet_panel", spot(9, 15, SILVER[3])), "draws a line at every block's edge"),
        ("a hoop with a gap", broken("beam_magnet_panel", spot(4, 7, BLUE[2])), "does not repeat sideways"),
        ("the drum's end without its flange", broken("pressure_casing_formed", lambda image: plate()), "has no rim"),
        ("the magnet's end without its strap", broken("beam_magnet_formed", spot(0, 8, SILVER[0])), "has no strap"),
        ("a flange with one bolt more", broken("pressure_casing_formed", spot(3, 1, STEEL[4])), "does not come again half a block on"),
        ("the magnet's end with another middle", broken("beam_magnet_formed", spot(8, 3, SILVER[4])), "is not its plate"),
        ("a pixel out of the cross", broken("derrick_frame_panel", spot(3, 3, CLEAR)), "the cross is broken"),
        ("a detail over the rim", broken("pressure_casing_panel_1", spot(1, 8, STEEL[4])), "is not pressure_casing_panel at"),
        ("a detail that shows nothing", broken("detector_panel_4", lambda image: rack()), "shows nothing"),
        ("one detail twice", broken("beam_magnet_panel_2", lambda image: tank_details()[0]), "over again"),
        ("a groove that stops at one side", broken("drill_pipe", spot(4, 0, STEEL[4])), "a groove breaks off"),
        ("a pipe's cut end in two colours", broken("drill_pipe", spot(13, 7, STEEL[4])), "its cut end is 2 colours"),
        ("mud over the pipe's end", broken("drill_pipe_2", spot(1, 2, COPPER[0])), "is not drill_pipe at"),
        ("the beam a pixel off in the straight", broken("beam_tube_formed", spot(8, 6, GLASS[1])), "not its own mirror image"),
        ("the bend's beam a pixel out at its end", broken("beam_tube_bend", spot(0, 6, GLASS[1])), "left end is not the straight's"),
        ("a front over the wall's rim", broken("drilling_rig_front_formed", spot(1, 1, STEEL[4])), "rim is not extreme_temperature_casing_formed's"),
        ("the drum's lid with a bolt on its edge", broken("pressure_casing_top_panel", spot(0, 8, STEEL[4])), "does not run on into the next lid"),
        ("the magnet's lid without its strap", broken("beam_magnet_top_formed", lambda image: rgba(lid(BLUE))), "has no strap"),
        ("the strapped lid with another middle", broken("beam_magnet_top_formed", spot(8, 8, SILVER[4])), "is not its plate"),
        ("a ramp the palette does not hold", dict(colours=[c for c in palette() if c != BLUE[2]]), "is not in art/palette.gpl"),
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


# ---------------------------------------------------------------- the sheet: walls as the game joins them

def joined(textures, name, left, right, up, down, middle=0, frame=None):
    """A formed face: the panel's rim where a block stands, the block's own where none does."""
    panel = textures[f"{name}_panel"][1]
    own = frame or textures[f"{name}_formed"][1]
    centre = frame or (panel if middle == 0 else textures[f"{name}_panel_{middle}"][1])
    out = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    for x, y in pixels():
        u = left if x < 2 else right if x > 13 else None
        v = up if y < 2 else down if y > 13 else None
        source = own if u is False or v is False else centre if u is None and v is None else panel
        out.putpixel((x, y), source.getpixel((x, y)))
    return out


def sheet(textures):
    scale, back = 6, (40, 40, 46, 255)
    names = list(textures)
    columns = 12
    rows = (len(names) + columns - 1) // columns
    wall_tall = 4
    image = Image.new("RGBA", (columns * 18, rows * 18 + 4 + wall_tall * 18), back)
    for index, name in enumerate(names):
        image.alpha_composite(textures[name][1], (index % columns * 18 + 1, index // columns * 18 + 1))
    top = rows * 18 + 4
    x = 1
    for name, across in (("pressure_casing", 3), ("beam_magnet", 3), ("detector", 3), ("derrick_frame", 3)):
        details = len(details_of(textures)[f"{name}_panel"])
        for column in range(across):
            for row in range(4):
                middle = (column * 3 + row * 5) % 7
                tile = joined(textures, name, column > 0, column < across - 1, row > 0, row < 3, middle if middle <= details else 0)
                image.alpha_composite(tile, (x + column * SIZE, top + row * SIZE))
        x += across * SIZE + 3
    image = image.resize((image.width * scale, image.height * scale), Image.NEAREST)
    SHEET.parent.mkdir(parents=True, exist_ok=True)
    image.convert("RGB").save(SHEET)


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    textures = check()
    for name, (directory, image, _) in textures.items():
        directory.mkdir(parents=True, exist_ok=True)
        image.save(directory / f"{name}.png")
    sheet(textures)
    print(f"checked and wrote {len(textures)} textures and {SHEET.relative_to(ROOT).as_posix()}")


if __name__ == "__main__":
    main()
