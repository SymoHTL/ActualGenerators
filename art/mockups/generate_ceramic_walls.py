"""Every wall a multiblock is built of, its parts (the glasses, the heating coils, the magnet coil, the storage rings, the
Tesla coil, the beam's tube, the drill pipe) and every controller, in white ceramic (ceramic.py). Run from the
repository root:

    python art/mockups/generate_ceramic_walls.py                 the textures, after check()
    python art/mockups/generate_ceramic_walls.py --selftest      check() seen failing on broken textures
    python art/mockups/generate_ceramic_walls.py --sheet <file>  all of them in one picture, and no texture

What the walls share is a white edge with a graphite line inside it, and the lamps. What tells them
apart is the stuff between the edges: white bands, the black tiles of a heat shield, steel sheet, fire
brick, a polymer deck, a graphite chimney with copper wound round it, a sight glass, crystal cells, a
blue cryostat, a glass tube, copper strands, an orange girder.

A wall is up to three kinds of picture (ShellFace, ConnectedCasingModel): `<name>` is the block alone,
`<name>_panel` the plate that runs on from block to block, `<name>_formed` the same plate with the edge
a wall has where it ends, and `<name>_panel_1` and up are the plate with a detail on it.

A Heating Coil that works is another picture altogether, since its wire cools towards the ends of a
run: `_hot` in the middle of one, `_hot_left_end`, `_hot_right_end`, and `_hot_alone` for a run of one.
What of them shines (`_hot_glow` and so on) is what differs from the coil at rest. A Magnet Coil has the same
four, though nothing in it is hot: its light goes out towards the ends. So has a Storage Ring, whose light goes
out where the band has a gap.

check() is run before anything is written:
- what ceramic.py asks of every picture;
- `check_ends`: a plate runs on into the next one with nothing on it that ends where a block ends, and
  where the wall ends it has an edge that runs on as well;
- `check_details`: a detail is its plate in the outermost two pixels, at rest and at work, shows
  something, and is no other detail over again;
- `check_runs`: a run of hot coils or of lit rings runs on from block to block, is as cold as at rest
  where it ends, and a coil's white posts do not shine;
- `check_rings`: no two rings have the same lines of light, so each is told from the others without its
  color, and nothing crosses a line;
- `check_pipe`: a groove of the Drill Pipe goes on round its eight sides, and its cut end and its bore
  are one color each, for four boxes lie across each other there;
- `check_derrick`, `check_beam`, `check_glass`: the girders meet at the corners and leave the lattice
  open; the beam is in the middle of its tube and meets itself at a bend; glass is seen through and its
  frame is closed;
- `check_projector`: a corner of a Containment Cell runs on into the magnets beside it and has its light;
- `check_controllers`: a controller in a wall has the edge of that wall, each has a light, and no two
  have nearly the same front.
"""

from ceramic import (AROUND, BASE, CLEAR, COPPER, DOTS, EDGE, HATCH, NOTHING, RAMPS, SIZE, a_line_a_block, add, apart, at_work, check_colors, check_pictures,
                     check_runs_on, dot, lay, light, lights, mix, paint, pixel_map, run, shining, swap)

# ---------------------------------------------------------------- the light in a wall

# One-letter lamps.
LAMPS = {"L": "cyan", "H": "heat", "Y": "amber"}


def both(rows, stuff=None, first=None, second=None, on=None):
    """A pixel map at rest and at work. Beside the letters of ceramic.lights: the lamps, and the four letters
    from f on, light in the air and not behind glass (a beam, a bolt), of which only a shade is left at rest."""
    pictures = []
    for work in (False, True):
        colors = lights(work, first, second)
        if first:
            deep, *steps = RAMPS[first]
            colors.update((letter, step if work else mix(deep, BASE["k"], part)) for letter, step, part in zip("fghi", steps, (0.7, 0.62, 0.54, 0.5)))
        colors.update((letter, light(hue, work)["x"]) for letter, hue in LAMPS.items())
        pictures.append(paint(rows, {**colors, **(stuff or {})}, on))
    return pictures


# ---------------------------------------------------------------- the edges

def framed(rows, lit, shade, foot):
    """The outermost line of pixels: lit above and left, in shade right and below."""
    middle = [lit + row[1:-1] + shade for row in rows[1:-1]]
    return [lit * (SIZE - 1) + shade, *middle, foot * (SIZE - 1) + shade]


def corners(rows, letters):
    """The same small corner at all four corners, turned; `letters` is (x, y) -> letter from the upper left."""
    rows = [list(row) for row in rows]
    for (x, y), letter in letters.items():
        for across in (x, SIZE - 1 - x):
            for down in (y, SIZE - 1 - y):
                rows[down][across] = letter
    return ["".join(row) for row in rows]


def rim(panel, lit="5", shade="3", line="d", corner="b", node="e"):
    """A plate where its wall ends: a white edge outside, a dark line inside it."""
    rows = framed(panel, lit, shade, shade)
    inner = SIZE - 2
    rows[1] = rows[1][0] + line * inner + rows[1][-1]
    rows[-2] = rows[-2][0] + line * inner + rows[-2][-1]
    rows[1:-1] = [row[0] + line + row[2:-2] + line + row[-1] for row in rows[1:-1]]
    return corners(rows, {(0, 0): corner, (1, 1): node})


def nodes(rows, node="c", inner="e", end="d", lit="5", shade="3", foot="2"):
    """A block alone, of any stuff: graphite nodes at its corners, its edges lit and in shade."""
    return corners(framed(rows, lit, shade, foot), {(0, 0): node, (1, 0): node, (0, 1): node, (2, 0): end, (0, 2): end, (1, 1): inner})


def wall(textures, name, panel, frame, details=(), **colors):
    """The plate, the plate with its edge, and its details."""
    add(textures, f"{name}_panel", *both(panel, **colors))
    add(textures, f"{name}_formed", *both(frame, **colors))
    for n, rows in enumerate(details, start=1):
        add(textures, f"{name}_panel_{n}", *both(rows, **colors))


# Parts that more than one wall has.
GAUGE = [".bbbb.", "b5554b", "b5d53b", "b55H3b", "b4333b", ".bbbb."]
WHEEL = [".OOOP.", "O.bb.P", "ObUubP", "ObutbP", "O.bb.P", ".PPPP."]
DIMPLE = ["A.", ".D"]


# ---------------------------------------------------------------- the casings

# White bands from edge to edge of a wall, one dark seam a block, lit below it and shaded above it. A
# row of one color from edge to edge has nothing on it that ends where a block ends.
CASING_PANEL = [letter * SIZE for letter in "444444443b544444"]
CASING_LAMP = ["LL"]  # in the seam, so that a row of them runs round the building
CASING_ALONE = pixel_map([
    "ccd5555555555dcc",
    "ce444444444444ec",
    "d44444444444443d",
    "5444444444444443",
    "5444444444444443",
    "5444444444444443",
    "5444444444444443",
    "5444444444444443",
    "5444444444444443",
    "3333333333333332",
    "bbbbbbbbbbbbbbbb",
    "5555555555555554",
    "4444444444444443",
    "d44444444444443d",
    "ce333333333333ec",
    "ccd2222222222dcc",
])

HEAT = {"A": (98, 90, 98), "B": (66, 60, 68), "C": (50, 45, 53), "D": (27, 24, 30)}
SHEET = {"A": (178, 189, 205), "B": (134, 146, 166), "C": (103, 114, 134), "D": (64, 73, 90), "O": (240, 132, 40), "P": (176, 78, 22)}
BRICK = {"A": (246, 232, 206), "B": (226, 202, 166), "C": (194, 162, 122), "D": (62, 52, 50), "E": (120, 86, 60)}
DECK = {"A": (214, 232, 230), "B": (176, 200, 199), "C": (146, 173, 174), "D": (92, 117, 121)}


def heat_tile(x, y):
    """Black tiles eight pixels high, half a tile apart from course to course, and one white cord a block."""
    down, joint = (y - 2) % 8, 4 if 2 <= y < 10 else 12
    if y == 8:
        return "2"
    if down == 7 or x == joint:
        return "D"
    return "A" if down == 0 or x == (joint + 1) % SIZE else "C" if down == 6 else "B"


def brick(x, y):
    """Four courses of cream fire brick between dark joints, half a brick apart."""
    down, joint = y % 4, 3 if y // 4 % 2 else 7
    if down == 3 or x % 8 == joint:
        return "D"
    if down < 2 and x % 8 == (joint + 1) % 8:
        return "A"
    return "C" if down < 2 and x % 8 == (joint - 1) % 8 else "ABC"[down]


def grip(x, y):
    """A flat matt sheet with a grip of short dashes."""
    return "C" if y == 3 and x % 8 in (2, 3, 4) or y == 11 and x % 8 in (6, 7, 0) else "B"


def drawn(letter):
    """A pixel map out of a function of x and y."""
    return ["".join(letter(x, y) for x in range(SIZE)) for y in range(SIZE)]


HEAT_PANEL, BRICKS = drawn(heat_tile), drawn(brick)
# Steel sheet with one weld.
SHEET_PANEL = [letter * SIZE for letter in "BBBBBBCABBBBBBBB"]
SHEET_TOP = lay(lay(["B" * SIZE] * SIZE, DIMPLE, 4, 4), DIMPLE, 10, 10)
# The bricks held by one steel strap.
BRICK_PANEL = BRICKS[:7] + ["u" * SIZE] + BRICKS[8:]
BRICK_ALONE = nodes(BRICKS, "b", "u", "s", "C", "E", "E")
BRICK_FRAME = rim(BRICK_PANEL, "u", "s", "b", "b", "t")
DECK_PANEL = drawn(grip)


def flange(panel):
    """The end of a sheet: a white flange with a bolt every half block."""
    rows = rim(panel, "5", "2", "4", "b", "d")
    rows[14] = rows[14][:2] + "3" * 12 + rows[14][14:]
    rows[2:14] = [row[:14] + "3" + row[15:] for row in rows[2:14]]
    for at in (3, 11):
        rows = lay(lay(rows, ["e"], at, 1), ["e"], at, 14)
    for at in (4, 11):
        rows = lay(lay(rows, ["e"], 1, at), ["e"], 14, at)
    return rows


def casings(textures):
    lamp = lay(CASING_PANEL, CASING_LAMP, 7, 10)
    add(textures, "machine_casing", *both(CASING_ALONE))
    wall(textures, "machine_casing", CASING_PANEL, lay(rim(CASING_PANEL), CASING_LAMP, 7, 10), (
        lay(lamp, ["33333333", "3......5", "3.....d5", "3.....d5", "3......5", "35555555"], 4, 2),  # a cover
        lay(lamp, ["2dddddd5", "35555553", "2dddddd5", "35555553"], 4, 3),  # slats
        lay(lamp, ["bbbbbbbb", "bkxxxxkb", "bbbbbbbb", "55555555"], 4, 3),  # a strip light
        lay(lamp, [".22.", "2bb5", "2bb5", ".55."], 6, 3),  # a port
    ), first="cyan")

    lamp = lay(HEAT_PANEL, ["HH"], 8, 9)
    add(textures, "extreme_temperature_casing", *both(lay(nodes(HEAT_PANEL), ["HH"], 8, 9), HEAT))
    wall(textures, "extreme_temperature_casing", HEAT_PANEL, lay(rim(HEAT_PANEL, line="D"), ["HH"], 8, 9), (
        lay(lamp, ["Ae", "DA"], 9, 4),  # a rivet
        lay(lamp, ["DDDDDD", "wwwwww", "DDDDDD", "wwwwww", "AAAAAA"], 7, 3),  # slots with the heat behind them
        lay(lamp, ["DDDDDD", "DBBBBA", "DBBBBA", "DAAAAA"], 7, 3),  # a cover
        lay(lamp, ["DDDD", "DyxD", "DxwD", "DDDD"], 8, 3),  # a peephole
    ), stuff=HEAT, first="heat")

    add(textures, "pressure_casing", *both(nodes(flange(SHEET_PANEL)), SHEET))
    add(textures, "pressure_casing_top", *both(nodes(flange(SHEET_TOP)), SHEET))
    wall(textures, "pressure_casing_top", SHEET_TOP, flange(SHEET_TOP), stuff=SHEET)
    wall(textures, "pressure_casing", SHEET_PANEL, flange(SHEET_PANEL), (
        lay(SHEET_PANEL, GAUGE, 5, 4),
        lay(SHEET_PANEL, WHEEL, 5, 4),
        lay(SHEET_PANEL, ["dddddddd", "d455554d", "d4dddd3d", "d433333d", "dddddddd"], 4, 4),  # a nameplate
        lay(SHEET_PANEL, ["bbbb", "bHHb", "bHHb", "bbbb"], 6, 5),  # a lamp
    ), stuff=SHEET)

    add(textures, "refractory_bricks", *both(BRICK_ALONE, BRICK))
    wall(textures, "refractory_bricks", BRICK_PANEL, BRICK_FRAME, (
        lay(BRICK_PANEL, ["BDDAB", "CBDDB", "CCBCD"], 5, 8),  # a crack
        lay(BRICK_PANEL, ["EEEEEE", "EaaaaE", "EEEEEE"], 5, 4),  # a vent
        lay(BRICK_PANEL, ["bUuuuuub", "buttttsb", "bttttssb", "bbbbbbbb"], 4, 6),  # a steel ledge
    ), stuff=BRICK)

    add(textures, "polymer_decking", *both(nodes(DECK_PANEL), DECK))
    wall(textures, "polymer_decking", DECK_PANEL, rim(DECK_PANEL, line="D"), (
        lay(DECK_PANEL, ["DDDDDDDDDDDD", "AAAAAAAAAAAA"], 2, 7),  # a seam between two sheets
        lay(DECK_PANEL, ["D....D", "A....A", "......", "......", "D....D", "A....A"], 5, 5),  # four eyes to lash a load to
        lay(DECK_PANEL, ["CCCCCCCC", "CBBBBBBA", "CBBBBBBA", "CBBBBBBA", "CBBBBBBA", "CBBBBBBA", "CAAAAAAA"], 4, 4),  # a hatch
        lay(DECK_PANEL, ["bbbb", "bYYb", "bYYb", "bbbb"], 6, 6),  # a lamp
    ), stuff=DECK)


# ---------------------------------------------------------------- the walls with something in them

# A graphite chimney, copper wound on white spools round it, and the salt that grows on it.
CHIMNEY = {"A": (92, 104, 126), "B": (52, 60, 76), "D": (30, 35, 47), "O": (236, 150, 92), "P": (196, 108, 58)}
SALT = {"S": (244, 238, 232), "T": (206, 190, 184), "R": (158, 132, 128)}
# The same read from either end: the mod lays it upright, lying, and round a corner.
RING = "BBD4OPwPPwPO4DBB"


def chimney(textures):
    stuff = {**CHIMNEY, "C": BASE["c"], **SALT}
    plate = ["B" * SIZE] * SIZE
    for x, y in ((3, 3), (11, 3), (3, 11), (11, 11)):
        plate = lay(plate, DIMPLE, x, y)
    add(textures, "geothermal_casing", *both(nodes([letter * SIZE for letter in RING]), stuff, "magma"))
    add(textures, "geothermal_casing_ring", *both([letter * SIZE for letter in RING], stuff, "magma"))
    add(textures, "geothermal_casing_ring_corner", *both(drawn(lambda x, y: RING[max(x, y)]), stuff, "magma"))
    add(textures, "geothermal_casing_plate", *both(plate, stuff))
    vent = ["DDDDDDDD", "wwwwwwww", "AAAAAAAA"] * 2
    hatch = ["DDDDDDDD", "DCCCCCCA", "DCCCCCCA", "DCCttCCA", "DCCCCCCA", "DCCCCCCA", "DAAAAAAA"]
    port = ["..4444..", ".45bb33.", "45bbbb32", "4bbvvb32", "4bbvvb32", "43bbbb22", ".33bb22.", "..2222.."]
    crust = ["..ST..ST..", "SSTTSSTTTR", ".TR.TTR.R.", "..R..R...."]
    for n, (rows, x, y) in enumerate(((vent, 4, 5), (hatch, 4, 5), (port, 4, 4), (crust, 3, 6)), start=1):
        add(textures, f"geothermal_casing_plate_{n}", *both(lay(plate, rows, x, y), stuff, "magma"))


# A white band with a sight glass all the way round.
BAND = [letter * SIZE for letter in "5443"]
PANES = [half * 2 for half in ("bbbbbbbb", "kkkkkkkb", "kjkkkkkb", "yyyyyyyb", "xxxxxxxb", "wwwwwwwb", "wwwwwwwb", "bbbbbbbb")]
TRAY = BAND + PANES + BAND


def tray(textures):
    add(textures, "distillation_tray", *both(nodes(TRAY), first="amber"))
    wall(textures, "distillation_tray", TRAY, rim(TRAY), (
        lay(TRAY, GAUGE, 5, 4),
        lay(TRAY, WHEEL, 5, 4),
        lay(TRAY, [".5444.", "54bb43", "4bkkb2", "4bkkb2", "43bb22", ".3222."], 5, 4),  # a porthole
        lay(TRAY, [".bb.", "bUub", "bUkb", "bHHb", "bHHb", "bHHb", "bHHb", ".bb."], 6, 4),  # a thermometer
    ), stuff=SHEET, first="amber")


# Crystal cells in a graphite lattice. The crystals never shine, the hits in them do.
CELLS = {"A": (118, 206, 226), "B": (52, 138, 172), "C": (28, 88, 120), "D": (18, 56, 82)}


def detector(textures):
    def cell(rows, across, down, letters):
        return lay(rows, letters, across * 4 + 1, down * 4 + 1)

    panel = ["b" * SIZE] * SIZE
    for down in range(4):
        for across in range(4):
            panel = cell(panel, across, down, ["BBC", "BCC", "CCD"] if (across + down) % 2 else ["ABB", "BBC", "BCC"])
    hit, near = ["988", "887", "877"], ["877", "777", "776"]
    add(textures, "detector", *both(nodes(panel), CELLS))
    wall(textures, "detector", panel, rim(panel), stuff=CELLS)
    # No particle, no hit: at rest these two are the plain crystals.
    for n, rows in enumerate((cell(cell(cell(panel, 1, 1, near), 2, 1, hit), 1, 2, hit), cell(cell(panel, 2, 1, near), 1, 2, near)), start=1):
        add(textures, f"detector_panel_{n}", textures["detector_panel"], both(rows, CELLS, second="amber")[1])
    readout = lay(panel, ["5444443", "4bbbbb3", "4bLLLb3", "4bbbbb3", "4bLbbb3", "4bbbbb3", "3333332"], 5, 5)
    for n, rows in enumerate((readout, cell(panel, 2, 2, ["Kbb", "bbb", "bba"])), start=3):
        add(textures, f"detector_panel_{n}", *both(rows, CELLS))


# A blue cryostat in white straps. Nothing on it shines.
CRYOSTAT = {"A": (108, 154, 240), "B": (50, 94, 200), "C": (36, 70, 160), "D": (18, 36, 96), "F": (164, 200, 250), "M": (216, 143, 92), "N": (138, 71, 41)}


MAGNET_PANEL = [letter * SIZE for letter in "BBBBBA542DCBBBBB"]


def magnet(textures):
    panel = MAGNET_PANEL
    top = lay(lay(["B" * SIZE] * SIZE, DIMPLE, 4, 4), DIMPLE, 10, 10)
    add(textures, "beam_magnet", *both(nodes(panel), CRYOSTAT))
    add(textures, "beam_magnet_top", *both(nodes(top), CRYOSTAT))
    wall(textures, "beam_magnet_top", top, rim(top, line="D"), stuff=CRYOSTAT)
    wall(textures, "beam_magnet", panel, rim(panel, line="D"), (
        lay(panel, [".4553.", "4bbbb2", "4bMNb2", "4bNNb2", "3bbbb1", ".2221."], 5, 4),  # a power lead
        lay(panel, [".5553.", "..42..", "..42..", ".bttb.", ".bssb."], 5, 4),  # a relief valve
        lay(panel, ["FFFFFFFF", "AFFAFAFA", ".FA.F.A.", ".A..A..."], 4, 9),  # frost
    ), stuff=CRYOSTAT)


# A corner of a Containment Cell: a magnet with a lens in it, in which the field begins.
LENS = [
    "..b5544b..",
    ".b5bbbb3b.",
    "b5bvwwvb2b",
    "5bvwxxwvb3",
    "4bwxyyxwb3",
    "4bwxyyxwb2",
    "4bvwxxwvb2",
    "b3bvwwvb1b",
    ".b2bbbb1b.",
    "..b3221b..",
]


def projector(textures):
    panel = [letter * SIZE for letter in "BBBBBA542DCBBBBB"]
    for name, rows in (("containment_projector", nodes(panel)), ("containment_projector_panel", panel)):
        add(textures, name, *both(lay(rows, LENS, 3, 3), CRYOSTAT, first="violet"))


# Black glass between two white rails, and in it the beam. Down the picture is across the tube.
TUBE = "5dJjfghiihgfkjd3"
GLASS_EDGE = {"J": (72, 94, 130)}


def tube(textures):
    def bend(x, y):
        """The corner from above: what is r pixels from the block's upper left corner is row r of the tube."""
        r = min(SIZE - 1, int(((x + 0.5) ** 2 + (y + 0.5) ** 2) ** 0.5))
        return TUBE[r] if r < SIZE - 1 or SIZE - 1 in (x, y) else "d"

    rows = [letter * SIZE for letter in TUBE]
    add(textures, "beam_tube", *both(nodes(rows), GLASS_EDGE, "ion"))
    add(textures, "beam_tube_formed", *both(rows, GLASS_EDGE, "ion"))
    add(textures, "beam_tube_bend", *both(drawn(bend), GLASS_EDGE, "ion"))


def cage(textures):
    """White rings, and lit windows between graphite bars."""
    side = ["5" * 16, "4" * 16, "3" * 16, "b" * 16, "yyyb" * 4, "xyxb" * 4, "xyxb" * 4, "wxwb" * 4, "wxwb" * 4, "wxwb" * 4, "wwwb" * 4, "b" * 16,
            "5" * 16, "4" * 16, "3" * 16, "d" * 16]
    top = ["4" * SIZE] * SIZE
    for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)):
        top = lay(top, ["d"], x, y)
    window = ["bbbb", "bxxb", "bxxb", "bbbb"]
    add(textures, "capacitance_cage", *both(nodes(side), first="cyan"))
    add(textures, "capacitance_cage_formed", *both(side, first="cyan"))
    add(textures, "capacitance_cage_top", *both(lay(nodes(top), window, 6, 6), first="cyan"))
    wall(textures, "capacitance_cage_top", top, rim(top))


# An orange girder with white nodes: one cross a block, and between its bars you look through.
GIRDER = {"A": (255, 164, 62), "B": (232, 116, 28), "C": (160, 66, 16), "D": (74, 28, 14)}
CROSS = pixel_map([
    "AC.............B",
    ".AC...........BC",
    "..AC.........BC.",
    "...AC.......BC..",
    "....AC.....BC...",
    ".....AC...BC....",
    "......AC.BC.....",
    ".......54C......",
    ".......42C......",
    "......BC.AC.....",
    ".....BC...AC....",
    "....BC.....AC...",
    "...BC.......AC..",
    "..BC.........AC.",
    ".BC...........AC",
    "BC.............A",
])
CROSS_FRAME = pixel_map([
    "5AAAAAAAAAAAAAA4",
    "AdCCCCCCCCCCCCdC",
    "ACAC.........BBC",
    "AC.AC.......BCBC",
    "AC..AC.....BC.BC",
    "AC...AC...BC..BC",
    "AC....AC.BC...BC",
    "AC.....54C....BC",
    "AC.....42C....BC",
    "AC....BC.AC...BC",
    "AC...BC...AC..BC",
    "AC..BC.....AC.BC",
    "AC.BC.......ACBC",
    "ACBC.........ABC",
    "AdBBBBBBBBBBBBdC",
    "4CCCCCCCCCCCCCC3",
])
# Alone it stands on two legs.
CROSS_ALONE = pixel_map([
    "5444444444444443",
    "4333333333333332",
    "ABC..........ABC",
    "ABCB........CABC",
    "ABC.B......C.ABC",
    "ABC..B....C..ABC",
    "ABC...B..C...ABC",
    "ABC....54....ABC",
    "ABC....42....ABC",
    "ABC...C..B...ABC",
    "ABC..C....B..ABC",
    "ABC.C......B.ABC",
    "ABCC........BABC",
    "ABC..........ABC",
    "444..........444",
    "322..........322",
])


def derrick(textures):
    add(textures, "derrick_frame", *both(CROSS_ALONE, GIRDER))
    wall(textures, "derrick_frame", CROSS, CROSS_FRAME, (
        lay(CROSS, ["AAAAAAAC", "ABBBBBBC", "AB5BB5BC", "ABBBBBBC", "ABBBBBBC", "AB5BB5BC", "ABBBBBBC", "CCCCCCCD"], 4, 4),  # a bolted gusset
        lay(CROSS, [".bbbb.", "b9887b", "b8877b", "b8776b", "b7766b", ".bbbb."], 5, 5),  # a lamp
    ), stuff=GIRDER, second="amber")


# Round steel with a wing that winds up it. The model (DrillPipeBlock) cuts its eight sides out of the first
# twelve columns, three pixels each: from one side to the next the wing climbs four, so after four sides it
# is a block higher and the same four go on where it left off. The last four columns are the metal of its
# cut end and, darker, its bore.
PIPE = {"A": (160, 173, 194), "B": (100, 113, 136), "C": (80, 91, 112), "D": (40, 47, 62), "O": (240, 132, 40), "P": (176, 78, 22),
        "M": (134, 96, 66), "N": (92, 62, 44)}
PIPE_SIDES, PIPE_BODY = range(12), range(3, 13)
PIPE_TURN, PIPE_CLIMB = 3, 4
CUT_END, BORE = range(6, 9), range(9, 13)


def pipe(textures):
    def wound(x, y):
        return (x + y * 3 // 4) % 6

    def plain(x, y):
        return "DDABBC"[wound(x, y)] if x in PIPE_SIDES else "a" if y in BORE else "B"

    def painted(x, y):
        return "OOP"[y - 6] if x in PIPE_SIDES and 6 <= y < 9 and plain(x, y) != "D" else plain(x, y)

    def muddy(x, y):
        if x in PIPE_SIDES and 3 <= y < 12 and wound(x, y) == 1:
            return "M"
        return "N" if x in PIPE_SIDES and 4 <= y < 13 and wound(x, y) == 0 else plain(x, y)

    def hole(x, y):
        """Where the string goes through the collar, lit on its far side."""
        out = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
        return "a" if out < 3.7 else "." if out >= 5 else "c" if x + y < 15 else "e"

    for name, letter in (("drill_pipe", plain), ("drill_pipe_1", painted), ("drill_pipe_2", muddy)):
        add(textures, name, *both(drawn(letter), PIPE))
    add(textures, "drill_pipe_collar", *both(lay(nodes(["4" * SIZE] * SIZE), drawn(hole))))


# Two copper strands that lean on graphite; sparks cross the gap while it works.
STRAND = {"A": (240, 160, 96), "B": (206, 118, 62), "C": (150, 78, 42), "D": (92, 46, 30)}


def tesla(textures):
    def strand(x, y):
        return "ABBCDaaa"[(x - y // 2) % 8]

    def gap(x, y):
        spark = (x - y // 2) % 8 == 6 and y % 8 < 3 and (x // 8 + y // 8) % 2 == 0
        return "xyx"[y % 8] if spark else strand(x, y)

    rows = drawn(gap)
    add(textures, "tesla_coil", *both(nodes(drawn(strand)), STRAND))
    add(textures, "tesla_coil_formed", *both(rows, STRAND, "cyan"))
    for n, detail in enumerate((
            lay(rows, ["4554", "5443", "4443", "4bb3", "4443", "4bb3", "4443", "4bb3", "3332", "d22d"], 6, 3),  # an insulator
            lay(rows, ["..DD..", ".DaaD.", "DaaaaD", ".DaaD.", "..DD.."], 5, 5),  # a scorch mark
            lay(rows, ["...y....", ".y.x..y.", "..xyxx..", "yxyzzyxy", "..xzyx..", ".x.y..x.", "...x...."], 4, 4),  # a discharge
            lay(rows, ["54444443", "4b4444b2", "33333332"], 4, 6),  # a clamp
    ), start=1):
        add(textures, f"tesla_coil_formed_{n}", *both(detail, STRAND, "cyan"))
    rings = nodes(["4" * SIZE] * SIZE)
    for n, letter in enumerate("bABaCb"):
        rings = lay(rings, [letter * (12 - 2 * n)] * (12 - 2 * n), 2 + n, 2 + n)
    add(textures, "tesla_coil_top", *both(rings, STRAND))
    top = ["ABCa" * 4, "BDCa" * 4, "CCDa" * 4, "a" * SIZE] * 4
    wall(textures, "tesla_coil_top", top, rim(top), stuff=STRAND)


# ---------------------------------------------------------------- the heating coils

# Eight rows of wire, twice a block, behind white posts: copper is one thick turn, constantan two thin
# ones. A coil's wire is metal at rest and its light at work.
WIRES = {
    "copper": ("akwxyxwk", {"w": "v", "x": "w"}, "heat",
               {"v": (72, 36, 26), "w": (122, 62, 36), "x": (186, 104, 60), "y": (232, 156, 104)}),
    "constantan": ("awyxawyx", {"x": "w"}, "white heat",
                   {"w": (138, 104, 98), "x": (192, 152, 142), "y": (234, 206, 194)}),
}
COIL_TOP = pixel_map([
    "1555555555555541",
    "5544444444444433",
    "54bbbbbbbbbbbb43",
    "54bwwwwwwwwwwb43",
    "54bwxxxxxxxxwb43",
    "54bwxaaaaaaxwb43",
    "54bwxawwwwaxwb43",
    "54bwxawyyxaxwb43",
    "54bwxawyxxaxwb43",
    "54bwxawxxwaxwb43",
    "54bwxaaaaaaxwb43",
    "54bwxxxxxxxxwb43",
    "54bwwwwwwwwwwb43",
    "54bbbbbbbbbbbb43",
    "4344444444444432",
    "1433333333333321",
])
# How hot the wire is, from where a run of coils ends inwards.
HEATED = (0, 0.15, 0.45, 0.7, 0.88)
RUNS = {"_hot": (False, False), "_hot_alone": (True, True), "_hot_left_end": (True, False), "_hot_right_end": (False, True)}
POSTS = range(6, 10)


def runs(textures, name, cold, fire):
    """The four pictures of a block in a run at work, each with its light: in the middle, at either end, alone."""
    for run_of, (left, right) in RUNS.items():
        hot = fire.copy()
        for x, y in DOTS:
            inwards = min(x if left else SIZE, SIZE - 1 - x if right else SIZE)
            if inwards < len(HEATED):
                hot.putpixel((x, y), mix(cold.getpixel((x, y))[:3], fire.getpixel((x, y))[:3], HEATED[inwards]) + (255,))
        textures[f"{name}{run_of}"], textures[f"{name}{run_of}_glow"] = hot, shining(cold, hot)


def coils(textures):
    for metal, (turns, notches, hue, colors) in WIRES.items():
        name = f"{metal}_heating_coil"

        def strand(x, y):
            letter = turns[y % 8]
            return notches.get(letter, letter) if (x + y % 8) % 4 == 0 else letter

        wire = drawn(strand)
        # One white post in the middle of a block: at its edge it would show where blocks end.
        rows = [row[:6] + "b53b" + row[10:] for row in wire]
        alone = ["ccd5555555555dcc", *("4b" + row[2:14] + "b3" for row in wire[1:15]), "ccd2222222222dcc"]
        cold, fire = paint(rows, colors), paint(rows, light(hue, True))
        textures[name], textures[f"{name}_formed"] = paint(alone, colors), cold
        for n, detail in enumerate((
                lay(rows, ["54444443", "4b4444b2", "44444442", "44444442", "4b4444b2", "32222221"], 4, 5),  # a plate over the post
                lay(rows, ["dddddddd", "ettttttd", "ssssssss"], 4, 6),  # a crossbar
                lay(rows, [".bbbb.", "b5554b", "b5bY3b", "b4333b", ".bbbb."], 5, 5),  # a gauge
        ), start=1):
            textures[f"{name}_formed_{n}"] = both(detail, colors)[0]
        runs(textures, name, cold, fire)
        textures[f"{name}_top"] = paint(COIL_TOP, colors)
        # In a chimney of coils the white of the edge is gone, and the turns alone are left.
        inside = ["".join("b" if letter in "12345" else letter for letter in row) for row in COIL_TOP]
        textures[f"{name}_top_formed"] = paint(inside, colors)


# ---------------------------------------------------------------- the magnet coil

# What keeps a tuning fork swinging: an electromagnet, and nothing in it is warm. Copper wire between two white
# flanges on a core of iron sheets; the core is seen in a window in the middle of a block, and the slit in it and
# the gaps between the turns shine while it works. The wire stays copper. One block high, so it runs on sideways alone.
MAGNET_WIRE = {"A": (236, 150, 92), "B": (196, 108, 58), "C": (122, 62, 36)}
MAGNET_LIGHT = "arc"
IRON_SHEETS = {"I": "dddc", "i": "cccb"}
SPOOL = "I53bABwABwABb53i"
CORE = "bdyxcb"
SPOOL_TOP = pixel_map([
    "1555555555555541",
    "5544444444444433",
    "54bbbbbbbbbbbb43",
    "54bABAAABAAABb43",
    "54bBCBBBCBBBCb43",
    "54bABddddddABb43",
    "54bABdcdcdcABb43",
    "54bBCdcdcdcBCb43",
    "54bABdcdcdcABb43",
    "54bABdcdcdcABb43",
    "54bBCbbbbbbBCb43",
    "54bABAAABAAABb43",
    "54bBCBBBCBBBCb43",
    "54bbbbbbbbbbbb43",
    "4344444444444432",
    "1433333333333321",
])


def magnet_coil(textures):
    def spool(x, y):
        letter = SPOOL[y]
        if letter in "AB" and (x + y) % 4 == 0:
            return "BC"["AB".index(letter)]
        return IRON_SHEETS[letter][x % 4] if letter in IRON_SHEETS else letter

    wire = drawn(spool)
    rows = [row[:5] + ("b" * len(CORE) if y in (3, 12) else CORE) + row[5 + len(CORE):] if 3 <= y <= 12 else row for y, row in enumerate(wire)]
    alone = ["ccd5555555555dcc", *("4b" + row[2:14] + "b3" for row in rows[1:15]), "ccd2222222222dcc"]
    cold, fire = both(rows, MAGNET_WIRE, MAGNET_LIGHT)
    textures["magnet_coil"], textures["magnet_coil_formed"] = both(alone, MAGNET_WIRE, MAGNET_LIGHT)[0], cold
    for n, detail in enumerate((
            lay(rows, ["54444443", "4bb44bb2", "4bAAAAb2", "4bb44bb2", "32222221"], 4, 5),  # the two ends of the wire on a terminal plate
            lay(rows, ["dddddddd", "ettttttd", "ssssssss"], 4, 6),  # a clamp round the turns
            lay(rows, [".bbbb.", "b5554b", "b5bU3b", "b4333b", ".bbbb."], 5, 5),  # a gauge
    ), start=1):
        textures[f"magnet_coil_formed_{n}"] = both(detail, MAGNET_WIRE, MAGNET_LIGHT)[0]
    runs(textures, "magnet_coil", cold, fire)
    textures["magnet_coil_top"] = paint(SPOOL_TOP, MAGNET_WIRE)
    inside = ["".join("b" if letter in "12345" else letter for letter in row) for row in SPOOL_TOP]
    textures["magnet_coil_top_formed"] = paint(inside, MAGNET_WIRE)


# ---------------------------------------------------------------- the storage rings

# A band of the grade's metal between white edges, its light in black channels that run round the store without
# a seam, and one white clamp a block, which never cuts a line of light. One line is Steel, two Tungsten, three
# Darmstadtium; Exotic Matter is one broad field that the clamps hold, with nothing in its middle but sparks.
RING_METALS = {
    "steel": {"A": (206, 212, 222), "B": (160, 168, 180), "C": (118, 126, 138), "D": (44, 48, 56)},
    "tungsten": {"A": (156, 176, 194), "B": (102, 120, 138), "C": (66, 80, 96), "D": (22, 27, 34)},
    "darmstadtium": {"A": (172, 224, 214), "B": (92, 172, 170), "C": (44, 122, 126), "D": (14, 44, 48)},
    "exotic_matter": {"A": BASE["e"], "B": BASE["c"], "C": BASE["b"], "D": BASE["a"]},
}
CLAMP = ["b5443b"]
RINGS = {
    "steel": ("54DABCDyxDABCD43", "arc", [(5, 2, CLAMP * 3 + ["b4332b", "bbbbbb"]), (5, 9, ["bbbbbb", "b5544b"] + CLAMP * 2 + ["b4332b"])]),
    "tungsten": ("54DyxDABBCDyxD43", "orange", [(4, 5, ["bbbbbbbb", "b544443b", "b4bbbb3b", "b4bbbb3b", "b333332b", "bbbbbbbb"])]),
    "darmstadtium": ("54DyDADyxDADyD43", "teal", [(5, 4, ["bbbbbb", "b5443b", "bbbbbb"]), (5, 9, ["bbbbbb", "b5443b", "bbbbbb"])]),
    "exotic_matter": ("54DwxyzDDzyxwD43", "violet", [(5, 2, ["b5443b", "b4332b", ".bbbb."]), (5, 11, [".bbbb.", "b5443b", "b4332b"]),
                                                     (2, 7, ["z"]), (12, 8, ["z"]), (9, 7, ["x"]), (6, 8, ["x"])]),
}


def rings(textures):
    for metal, (lines, hue, parts) in RINGS.items():
        name = f"{metal}_storage_ring"
        colors = RING_METALS[metal]
        band = [letter * SIZE for letter in lines]
        for x, y, part in parts:
            band = lay(band, part, x, y)
        cold, fire = (paint(band, {**colors, **light(hue, work)}) for work in (False, True))
        textures[f"{name}_formed"] = cold
        runs(textures, name, cold, fire)
        textures[name] = paint(nodes(band), {**colors, **light(hue, False)})
        plate = lay(lay(["B" * SIZE] * SIZE, DIMPLE, 4, 4), DIMPLE, 10, 10)
        textures[f"{name}_top"] = paint(nodes(plate), colors)
        textures[f"{name}_top_formed"] = paint(plate, colors)


# ---------------------------------------------------------------- the glasses

FLUX_GLASS = pixel_map([
    "ccd5555555555dcc",
    "ce............ec",
    "d..............d",
    "5........55....3",
    "5.......55..5..3",
    "5......55..5...3",
    "5.....55..5....3",
    "5....55..5.....3",
    "5...55..5......3",
    "5..............3",
    "5..............3",
    "5..............3",
    "5..............3",
    "d..............d",
    "ce............ec",
    "ccd3333333333dcc",
])
STEEL = {"A": BASE["u"], "B": BASE["e"], "C": BASE["s"], "F": (190, 232, 226)}
GLINT = ["......55", ".....55.", "....55.5", "...55.5.", "..55.5..", ".55.5...", "55.5...."]
SMALL_GLINT = ["..5", ".5.", "5.."]


def glasses(textures):
    """Flux Glass in a white frame, Reactor Glass in a steel one with bolts."""
    def tinted(rows):
        return [row.replace("5", "F") for row in rows]

    small = lay(lay(NOTHING, SMALL_GLINT, 3, 3), SMALL_GLINT, 9, 9)
    add(textures, "flux_glass", *both(FLUX_GLASS))
    wall(textures, "flux_glass", NOTHING, rim(NOTHING), (lay(NOTHING, GLINT, 4, 4), small))
    frame = rim(NOTHING, "B", "C", "b", "b", "A")
    add(textures, "reactor_glass", *both(lay(nodes(frame, "b", "A", "C", "B", "C", "C"), tinted(GLINT), 4, 4), STEEL))
    wall(textures, "reactor_glass", NOTHING, frame, (
        lay(NOTHING, tinted(GLINT), 4, 4),  # a glint
        lay(NOTHING, ["FF", ".", ".", "FF", ".", ".", "FF", ".", ".", "FF"], 4, 3),  # a level's marks
        tinted(small),
        lay(NOTHING, [".AAB.", "AbbbC", "AbCbC", "BbbbC", ".CCC."], 6, 6),  # a fitting
    ), stuff=STEEL)


# ---------------------------------------------------------------- the controllers

# The wall a controller stands in: its shell alone, its shell in the wall, and their stuff.
SHELLS = {
    "machine_casing": (HATCH, rim(CASING_PANEL), {}),
    "extreme_temperature_casing": (nodes(HEAT_PANEL), rim(HEAT_PANEL, line="D"), HEAT),
    "pressure_casing": (nodes(["B" * SIZE] * SIZE), flange(SHEET_PANEL), SHEET),
    "refractory_bricks": (BRICK_ALONE, BRICK_FRAME, BRICK),
    "polymer_decking": (nodes(DECK_PANEL), rim(DECK_PANEL, line="D"), DECK),
    "beam_magnet": (nodes(MAGNET_PANEL), rim(MAGNET_PANEL, line="D"), CRYOSTAT),
}
# The Tesla Array stands in a deck, and is white like any machine while it is no part of one.
ALONE_IN = {"tesla_array": "machine_casing"}
# A tuning fork on its handle was a machine of one block before it was a controller: loose it is generate_ceramic_machines.py's.
FORMED_ONLY = ("resonance_crusher",)

# Its wall, its lights, and the twelve by twelve pixels inside the edge.
CONTROLLERS = {
    # A flask, the brew bubbling in it.
    "chemical_reactor": ("machine_casing", "lime", None, [
        "abbbbbbbbbba",
        "bkkkU55ukkkb",
        "bkkkUkkukkkb",
        "bkkkUkkukkkb",
        "bkkkUykukkkb",
        "bkkUkkykukkb",
        "bkkUyyyyukkb",
        "bkUxxxzxxukb",
        "bkUxzxxxwukb",
        "bUxxxxwwwwub",
        "bUuuuuuuuutb",
        "abbbbbbbbbba",
    ]),
    # An arch of brick, a grate, fire.
    "crude_blast_furnace": ("refractory_bricks", "heat", None, [
        "....DDDD....",
        "..DDAAAADD..",
        ".DAADDDDBBD.",
        ".DADkkkkDBD.",
        "DADkkvvkkDCD",
        "DADkvwwvkDCD",
        "DADvwxxwvDCD",
        "DBDvxyyxvDCD",
        "DBDwyzzywDCD",
        "DBDsususuDCD",
        "DCDkskskkDCD",
        "DDDDDDDDDDDD",
    ]),
    # The door you look into, and the desk beside it.
    "electric_blast_furnace": ("machine_casing", "heat", None, [
        ".abbbba.....",
        "bvvusvvb.bbb",
        "bvvusvvb.bxb",
        "bvwuswvb.bkb",
        "bwwtswwb.bkb",
        "bwxyyxwb.bbb",
        "bxxzzxxb.bxb",
        "bxyzzyxb.bbb",
        "byyzzyyb.bxb",
        "byzzzzyb.bbb",
        "abbbbbba....",
        "............",
    ]),
    # Three shelves of crates under strip lights.
    "depot": ("machine_casing", "amber", None, [
        "abbbbbbbbbba",
        "bxxxxxxxxxxb",
        "bk44kkkkCDkb",
        "bk33kCDkDEkb",
        "bxxxxxxxxxxb",
        "bCDDk44kkkkb",
        "bDDEk33kWXkb",
        "bxxxxxxxxxxb",
        "bk444kkCDDkb",
        "bk434kkDDEkb",
        "bk333kkDEEkb",
        "abbbbbbbbbba",
    ]),
    # The bit bites into rock.
    "drilling_rig": ("extreme_temperature_casing", "ochre", None, [
        "abbbbbbbbbba",
        "bkkkkuskkkkb",
        "bkk544443kkb",
        "bkkUutsuskkb",
        "bkkutsUutkkb",
        "bkkktsUukkkb",
        "bkkkUutskkkb",
        "bykkkUskkkyb",
        "bxykkutkkyxb",
        "bwxykzzkyxwb",
        "bwwxyyyyxwwb",
        "abbbbbbbbbba",
    ]),
    # The round door of a vault, the charge behind its spokes.
    "flux_vault": ("pressure_casing", "cyan", None, [
        "...bbbbbb...",
        ".bb555444bb.",
        ".b5cccccc3b.",
        "b5cuxxxxtc3b",
        "b5cxuccsxc3b",
        "b4cxcyzcxc3b",
        "b4cxcxycxc2b",
        "b4cxtccsxc2b",
        "b3ctxxxxsc2b",
        ".b3cccccc2b.",
        ".bb332222bb.",
        "...bbbbbb...",
    ]),
    # Crystals grow in a tall window.
    "growth_chamber": ("pressure_casing", "green", None, [
        "..abbbbbba..",
        ".bkkkkkkkkb.",
        "bkkkkkzkkkkb",
        "bkkkkzyxkkkb",
        "bkkkkzyxkkkb",
        "bkykkzyxkkkb",
        "bzyxkzyxkykb",
        "bzyxkzyxzyxb",
        "bzyxkzyxzyxb",
        "bzyxwzyxzyxb",
        ".bvwwwwwwvb.",
        "..abbbbbba..",
    ]),
    # Two beams meet, and the tracks fly apart.
    "particle_collider": ("extreme_temperature_casing", "ion", "amber", [
        "ccabbbbbbacc",
        "cbkkkkkkkkbc",
        "bkwkkykk8kkb",
        "bkkwkyk8kkkb",
        "bkkkxy7kkkkb",
        "wxyyyzzyyyxw",
        "wxyyyzzyyyxw",
        "bkkkk7yxkkkb",
        "bkkk8kykwkkb",
        "bkk8kkykkwkb",
        "cbkkkkkkkkbc",
        "ccabbbbbbacc",
    ]),
    # A black ball, the ring of light round it, and its disc seen from the side.
    "containment_cell": ("beam_magnet", "violet", None, [
        "abbbbbbbbbba",
        "bkkkkkkkkkkb",
        "bkkkwxxwkkkb",
        "bkkwykkywkkb",
        "bkkxkkkkxkkb",
        "bwxykkkkyxwb",
        "bxyzzzzzzyxb",
        "bkwwxyyxwwkb",
        "bkkkwkkwkkkb",
        "bkkkkwwkkkkb",
        "bkkkkkkkkkkb",
        "abbbbbbbbbba",
    ]),
    # A column with a cut drawn off at every tray.
    "refinery": ("machine_casing", "teal", None, [
        "abbbbbbbbbba",
        "bkkkk54kkkkb",
        "bkkk5yy3kkkb",
        "bkkk5yyyyykb",
        "bkkk5tt3kykb",
        "bkxxxxx3kykb",
        "bkxk5xx3kykb",
        "bkxk5tt3kykb",
        "b5x35ww35y3b",
        "b5x35ww35y3b",
        "b4324332432b",
        "abbbbbbbbbba",
    ]),
    # Fluids lie on each other in one tank.
    "stratum_tank": ("machine_casing", "still water", "amber", [
        ".abbbbbbbba.",
        "ab44444433ba",
        "bkkkkkkkkkkb",
        "b8988888877b",
        "b7877777766b",
        "byzyyyyyyxxb",
        "bxyxxxxxxwwb",
        "bxyxxxxxxwwb",
        "bwxwwwwwwvvb",
        "bvwvvvvvvvvb",
        "ab33333322ba",
        ".abbbbbbbba.",
    ]),
    # The tower and its toroid; it throws bolts.
    "tesla_array": ("polymer_decking", "storm", None, [
        "abbbbbbbbbba",
        "bkkkkkkkkkkb",
        "bk55444432kb",
        "bk43333322kb",
        "bhkkkCEkkkhb",
        "bghkCDDEkhgb",
        "bkgkkCEkkgkb",
        "bghkCDDEkhgb",
        "bfkkkCEkkkfb",
        "bkfkCDDEkfkb",
        "bk54444442kb",
        "abbbbbbbbbba",
    ]),
    # A tuning fork, and the ore that shakes apart between its prongs.
    "resonance_crusher": ("machine_casing", "orange", None, [
        "abbbbbbbbbba",
        "bkUtkkkkUtkb",
        "bwUtkCDkUtwb",
        "bxUtCxDDUtxb",
        "bxUtDDxEUtxb",
        "bwUtkDEkUtwb",
        "bkUukkkkutkb",
        "bkkUuuuttkkb",
        "bkkkkUtkkkkb",
        "bkkkkUtkkkkb",
        "bkkkkUtkkkkb",
        "abbbbbbbbbba",
    ]),
    # A mountain cut open: the chamber, the throat, the cap on top.
    "geothermal_tap": ("machine_casing", "magma", None, [
        "abbbbbbbbbba",
        "bkkkk54kkkkb",
        "bkkk5443kkkb",
        "bkkkkyxkkkkb",
        "bkkkexxdkkkb",
        "bkkeeyxddkkb",
        "bkkeexxdddkb",
        "bkeeeyxddddb",
        "beeewxxwdddb",
        "beewxyyxwddb",
        "bewxyzzyxwdb",
        "abbbbbbbbbba",
    ]),
}


def controllers(textures):
    for name, (casing, first, second, rows) in CONTROLLERS.items():
        # A brick arch is of the wall's own brick; on every other face C D E and V W X are copper.
        stuff = BRICK if casing == "refractory_bricks" else COPPER
        for suffix, (shell, shell_stuff) in (("", SHELLS[ALONE_IN.get(name, casing)][::2]), ("_formed", SHELLS[casing][1:])):
            if name in FORMED_ONLY and not suffix:
                continue
            add(textures, f"{name}_front{suffix}", *both(lay(NOTHING, rows, 2, 2), stuff, first, second, on=paint(shell, shell_stuff)))

    # The Geothermal Fissure Tap has sides, a top and an underside of its own.
    stuff = {**COPPER, **CHIMNEY, "C": BASE["c"]}
    side = lay(HATCH, ["bOwxPb"] * 12, 5, 2)
    for y in (3, 7, 11):
        side = lay(side, ["bbbbbb", "544443"], 5, y)
    top = lay(HATCH, ["abbbbbbbbbba"] + ["bkkkkkkkkkkb"] * 10 + ["abbbbbbbbbba"], 2, 2)
    top = lay(lay(top, ["OOOOOOOOOO", "PPPPPPPPPP"], 3, 7), ["OP"] * 10, 7, 3)
    top = lay(top, [".5443.", "54bb43", "4bxxb2", "4bxwb2", "43bb22", ".3222."], 5, 5)
    bottom = lay(nodes(["c" * SIZE] * SIZE), ["bbbbbbbbbb"] + ["b........b"] * 8 + ["bbbbbbbbbb"], 3, 3)
    bottom = lay(bottom, ["..v.....", "..wv....", "...wv...", "..vxwv..", "...vxw..", "....vwv.", ".....vv.", "......v."], 4, 4)
    for face, rows in (("side", side), ("top", top), ("bottom", bottom)):
        add(textures, f"geothermal_tap_{face}", *both(rows, stuff, "magma"))


def everything():
    """name -> image, all of them."""
    textures = {}
    for part in (casings, chimney, tray, detector, magnet, projector, tube, cage, derrick, pipe, tesla, coils, magnet_coil, rings, glasses, controllers):
        part(textures)
    return textures


# ---------------------------------------------------------------- the checks

STUFFS = {"the heat shield": HEAT, "the steel sheet": SHEET, "the fire brick": BRICK, "the deck": DECK, "the chimney": CHIMNEY, "the salt": SALT,
          "the crystal cells": CELLS, "the cryostat": CRYOSTAT, "the tube's glass": GLASS_EDGE, "the girder": GIRDER, "the drill pipe": PIPE,
          "the Tesla coil": STRAND, "the magnet's wire": MAGNET_WIRE, "Reactor Glass": STEEL, **{f"the {metal} wire": wire[3] for metal, wire in WIRES.items()},
          **{f"the {metal} ring": colors for metal, colors in RING_METALS.items()}}

# What a block shows whole, edge and all: the pictures a wall of them is laid with.
WHOLE = ("geothermal_casing_plate", "tesla_coil_formed", *(f"{metal}_heating_coil{state}" for metal in WIRES for state in ("_formed", "_hot")))
# What is one block high, or has its own top and foot: it runs on sideways alone.
BANDS = ("distillation_tray_panel", "geothermal_casing_ring", "beam_tube_formed", "capacitance_cage_formed", "magnet_coil_formed", "magnet_coil_hot",
         *(f"{metal}_storage_ring{state}" for metal in RINGS for state in ("_formed", "_hot")))
# A wall whose lamp is on the picture with the edge and not on the plate.
LAMP_AT_THE_END = ("machine_casing", "extreme_temperature_casing")


def plates(textures):
    """The walls that have a plate and an edge, by name."""
    return [name.removesuffix("_panel") for name in textures if name.endswith("_panel") and name != "containment_projector_panel"]


def check_ends(textures):
    for name in WHOLE + BANDS[1:]:
        check_runs_on(name, textures[name], upwards=name in WHOLE)
    for name in plates(textures):
        plate, end = textures[f"{name}_panel"], textures[f"{name}_formed"]
        upwards = f"{name}_panel" not in BANDS
        if name != "derrick_frame":  # check_derrick has its own question: its bars cross the block's edge at a slant
            check_runs_on(f"{name}_panel", plate, end, upwards)
        edge = [spot for spot in DOTS if 0 in spot[:1 + upwards] or SIZE - 1 in spot[:1 + upwards]]
        closed = sum(plate.getpixel(spot) != end.getpixel(spot) for spot in edge)
        assert closed * 4 >= len(edge) * 3, f"{name}_formed has no edge where the wall ends: {closed} of {len(edge)} pixels are not the plate's"
        middle = [spot for spot in DOTS if spot not in AROUND and plate.getpixel(spot) != end.getpixel(spot)]
        assert not middle or name in LAMP_AT_THE_END, f"{name}_formed is not its plate at {middle[0]}"


def details_of(textures):
    """The picture under every detail -> its details."""
    details = {}
    for name in textures:
        under, _, number = name.rpartition("_")
        if number.isdigit():
            details.setdefault(under, []).append(name)
    return details


def check_details(textures):
    for under, names in details_of(textures).items():
        seen = []
        for name in names:
            pictures = [(textures[name], textures[under]), (at_work(textures, name), at_work(textures, under))]
            changed = [spot for spot in DOTS if any(own.getpixel(spot) != plain.getpixel(spot) for own, plain in pictures)]
            if under == "drill_pipe":
                outside = [(x, y) for x, y in changed if x not in PIPE_SIDES or y not in PIPE_BODY]
            else:
                outside = [spot for spot in changed if spot in AROUND]
            assert not outside, f"{name} is not {under} at {outside[0]}"
            assert len(changed) >= 6, f"{name} shows nothing: {len(changed)} pixels"
            looks = [own.tobytes() for own, _ in pictures]
            assert looks not in seen, f"{name} is another detail over again"
            seen.append(looks)


def check_projector(textures):
    """A corner of a cell runs on into the magnets beside it, and no two pictures of a magnet show a lens."""
    plate, own = textures["beam_magnet_panel"], textures["containment_projector_panel"]
    off = [spot for spot in AROUND if plate.getpixel(spot) != own.getpixel(spot)]
    assert not off, f"containment_projector_panel is not beam_magnet_panel at {off[0]}"
    assert "containment_projector_panel_glow" in textures, "containment_projector_panel: no light in its lens"


def column(image, x):
    return [image.getpixel((x, y)) for y in range(SIZE)]


def row(image, y):
    return [image.getpixel((x, y)) for x in range(SIZE)]


def check_runs(textures):
    heated = [f"{metal}_heating_coil" for metal in WIRES]
    for name in (*heated, "magnet_coil", *(f"{metal}_storage_ring" for metal in RINGS)):
        cold, hot = textures[f"{name}_formed"], textures[f"{name}_hot"]
        for run_of, ends in RUNS.items():
            image, light_of = textures[f"{name}{run_of}"], textures.get(f"{name}{run_of}_glow")
            assert light_of, f"{name}{run_of} does not shine"
            posts = [spot for spot in DOTS if name in heated and spot[0] in POSTS and light_of.getpixel(spot)[3]]
            assert not posts, f"{name}{run_of}: a post shines at {posts[0]}"
            for x, cools in zip((0, SIZE - 1), ends):
                assert column(image, x) == column(cold if cools else hot, x), \
                    f"{name}{run_of} {'is still hot where it ends' if cools else 'does not run on into the next hot coil'}, at column {x}"


def check_magnet(textures):
    """A magnet is no heater: nothing that shines on it is warm, and its copper looks at work as it does at rest."""
    for run_of in RUNS:
        light_of = textures[f"magnet_coil{run_of}_glow"]
        warm = [spot for spot in DOTS if light_of.getpixel(spot)[3] and light_of.getpixel(spot)[0] >= light_of.getpixel(spot)[2]]
        assert not warm, f"magnet_coil{run_of} glows as a heater does, at {warm[0]}"


def check_rings(textures):
    lines = {}
    for metal in RINGS:
        name = f"{metal}_storage_ring"
        burning = textures[f"{name}_hot_glow"]
        shape = tuple(bool(burning.getpixel((0, y))[3]) for y in range(SIZE))
        whole = [all(dot[3] for dot in row(burning, y)) for y in range(SIZE)]
        for y in range(1, SIZE):
            if shape[y] and not shape[y - 1]:
                rows = range(y, next(end for end in range(y, SIZE) if not shape[end]))
                assert any(whole[at] for at in rows), f"{name}: something crosses its light in row {y}"
        assert shape not in lines, f"{name} has the lines of {lines.get(shape)}"
        lines[shape] = name


def check_pipe(textures):
    """Eight sides are cut out of one picture and four boxes make each end: no groove may step, no end flicker."""
    image = textures["drill_pipe"]
    for x in PIPE_SIDES:
        for y in range(SIZE):
            beside = ((x + PIPE_TURN) % len(PIPE_SIDES), (y - PIPE_CLIMB) % SIZE)
            assert image.getpixel((x, y)) == image.getpixel(beside), f"drill_pipe: a groove breaks off between {(x, y)} and {beside}"
    for what, rows in (("cut end", CUT_END), ("bore", BORE)):
        colors = {image.getpixel((x, y)) for y in rows for x in range(len(PIPE_SIDES), SIZE)}
        assert len(colors) == 1, f"drill_pipe: its {what} is {len(colors)} colors, and four boxes lie across each other there"


def check_derrick(textures):
    panel = textures["derrick_frame_panel"]
    for n in range(SIZE):
        for spot in ((n, n), (n, SIZE - 1 - n)):
            assert panel.getpixel(spot)[3], f"derrick_frame_panel: the cross is broken at {spot}"
    assert not a_line_a_block(panel, True) and not a_line_a_block(panel, False), "derrick_frame_panel: a line at every block's edge"
    legs = [(x, y) for x, y in AROUND if x < EDGE or x >= SIZE - EDGE]
    for suffix, solid in (("", legs), ("_formed", AROUND)):  # alone it has two legs, in a wall an edge all round
        gone = [spot for spot in solid if not textures[f"derrick_frame{suffix}"].getpixel(spot)[3]]
        assert not gone, f"derrick_frame{suffix}: a hole in a leg at {gone[0]}"
    for suffix in ("", "_formed", "_panel"):
        open_ = sum(not textures[f"derrick_frame{suffix}"].getpixel(spot)[3] for spot in DOTS)
        assert open_ * 3 >= SIZE * SIZE, f"derrick_frame{suffix} is no lattice: {open_} pixels open"


def check_beam(textures):
    straight, bend = textures["beam_tube_formed"], textures["beam_tube_bend"]
    end = column(straight, 0)
    assert end[4:12] == end[4:12][::-1], "beam_tube_formed: the beam is not in the middle of the tube"
    ring, corner = column(textures["geothermal_casing_ring"], 0), textures["geothermal_casing_ring_corner"]
    assert ring == ring[::-1], "geothermal_casing_ring is not the same from both ends"
    for name, image, meant in (("beam_tube_bend", bend, end), ("geothermal_casing_ring_corner", corner, ring)):
        assert column(image, 0) == meant == row(image, 0), f"{name} does not meet the straight piece at both of its ends"


def check_glass(textures):
    for name in ("flux_glass", "reactor_glass"):
        assert not textures[f"{name}_panel"].getbbox(), f"{name}_panel: something stands between two panes"
        for suffix in ("", "_formed"):
            gaps = [spot for spot in DOTS if (min(spot) == 0 or max(spot) == SIZE - 1) and not textures[f"{name}{suffix}"].getpixel(spot)[3]]
            assert not gaps, f"{name}{suffix}: a gap in the frame at {gaps[0]}"
        for pane in (name, f"{name}_formed", *details_of(textures)[f"{name}_panel"]):
            open_ = sum(not textures[pane].getpixel(spot)[3] for spot in DOTS)
            assert open_ * 3 >= SIZE * SIZE, f"{pane} hides what is behind it: {open_} pixels open"


def check_controllers(textures):
    for name, (casing, *_) in CONTROLLERS.items():
        alone, stuff = SHELLS[ALONE_IN.get(name, casing)][::2]
        for front, around, whose in ((f"{name}_front", paint(alone, stuff), "a controller's alone"),
                                     (f"{name}_front_formed", textures[f"{casing}_formed"], f"{casing}_formed's")):
            if name in FORMED_ONLY and not front.endswith("_formed"):
                continue
            assert f"{front}_glow" in textures, f"nothing on {front} shows that it works"
            off = [spot for spot in AROUND if textures[front].getpixel(spot) != around.getpixel(spot)]
            assert not off, f"{front}: its edge is not {whose} at {off[0]}"
        for other in CONTROLLERS:
            same = apart(textures[f"{name}_front_formed"], textures[f"{other}_front_formed"])
            assert name == other or same >= 48, f"{name} and {other} have the same front but for {same} pixels"


def see_through(name):
    return name.startswith(("derrick_frame", "flux_glass", "reactor_glass"))


def check(textures, stuffs=STUFFS):
    check_colors(stuffs)
    check_pictures(textures, see_through)
    check_pipe(textures)
    check_derrick(textures)
    check_beam(textures)
    check_glass(textures)
    check_ends(textures)
    check_details(textures)
    check_runs(textures)
    check_magnet(textures)
    check_rings(textures)
    check_projector(textures)
    check_controllers(textures)


# Changes for `selftest`.

def line(name, y, color, across=True):
    """A line right across a picture, or up it."""
    def change(textures):
        for n in range(SIZE):
            dot(name, *((n, y) if across else (y, n)), color)(textures)
    return change


def same_as(name, other):
    """One picture in another's place."""
    return swap(name, lambda textures: textures[other].copy())


CASES = [
    ("a color the palette does not hold", "the deck: (1, 2, 3) is not", lambda textures: {"stuffs": {"the deck": {"A": (1, 2, 3)}}}),
    ("a hole in a wall", "a hole in a block", dot("beam_magnet_formed", 5, 5, CLEAR)),
    ("light in the open lattice", "shines where its block has no pixel", dot("derrick_frame_panel_2_glow", 8, 2, "5")),
    ("a picture of another size", "not 16x16", swap("detector", lambda textures: textures["detector"].crop((0, 0, 16, 8)))),
    ("a strap across every course", "a line across every course", line("polymer_decking_panel", 15, "5")),
    ("a band up every block", "a line up every block", line("beam_magnet_panel", 0, "5", across=False)),
    ("a dash that stops at the block's edge", "polymer_decking_panel does not run on sideways", dot("polymer_decking_panel", 0, 11, "5")),
    ("a course that does not meet the next", "extreme_temperature_casing_panel does not run on upwards", dot("extreme_temperature_casing_panel", 7, 15, "5")),
    ("a coil that does not run on", "copper_heating_coil_formed does not run on sideways", dot("copper_heating_coil_formed", 15, 4, "5")),
    ("a wall without an edge", "pressure_casing_formed has no edge", same_as("pressure_casing_formed", "pressure_casing_panel")),
    ("an end with another middle", "beam_magnet_formed is not its plate", dot("beam_magnet_formed", 8, 8, "b")),
    ("a detail over the edge", "machine_casing_panel_1 is not machine_casing_panel", dot("machine_casing_panel_1", 1, 8, "b")),
    ("mud over the pipe's end", "drill_pipe_2 is not drill_pipe", dot("drill_pipe_2", 1, 2, "b")),
    ("a detail that shows nothing", "shows nothing: 0 pixels", same_as("polymer_decking_panel_2", "polymer_decking_panel")),
    ("one detail twice", "over again", same_as("beam_magnet_panel_2", "beam_magnet_panel_1")),
    ("a hot coil without its light", "does not shine", lambda textures: textures.pop("copper_heating_coil_hot_alone_glow") and None),
    ("a post that shines", "a post shines", dot("constantan_heating_coil_hot_glow", 8, 8, "5")),
    ("a run that is hot at its end", "is still hot where it ends", same_as("copper_heating_coil_hot_left_end", "copper_heating_coil_hot")),
    ("a run that is cold in its middle", "does not run on into the next hot coil", same_as("copper_heating_coil_hot_left_end", "copper_heating_coil_hot_alone")),
    ("a magnet coil that does not run on", "magnet_coil_formed does not run on sideways", dot("magnet_coil_formed", 15, 4, "5")),
    ("a magnet coil that is hot", "glows as a heater does", dot("magnet_coil_hot_glow", 2, 4, (255, 140, 28))),
    ("a ring whose light a clamp crosses", "something crosses its light", dot("darmstadtium_storage_ring_hot_glow", 8, 3, CLEAR)),
    ("a ring whose light is hot at a gap", "steel_storage_ring_hot_right_end is still hot", same_as("steel_storage_ring_hot_right_end", "steel_storage_ring_hot")),
    ("two rings with the same lines", "has the lines of steel_storage_ring", same_as("tungsten_storage_ring_hot_glow", "steel_storage_ring_hot_glow")),
    ("a groove that stops at one side", "a groove breaks off", dot("drill_pipe", 4, 0, "5")),
    ("a pipe's cut end in two colors", "its cut end is 2 colors", dot("drill_pipe", 13, 7, "5")),
    ("a pixel out of the cross", "the cross is broken", dot("derrick_frame_panel", 3, 3, CLEAR)),
    ("a corner that does not run on", "containment_projector_panel is not beam_magnet_panel", dot("containment_projector_panel", 15, 3, "5")),
    ("a corner without a light", "no light in its lens", lambda textures: textures.pop("containment_projector_panel_glow") and None),
    ("a girder along every block", "derrick_frame_panel: a line at every block's edge", line("derrick_frame_panel", 0, "5")),
    ("a hole in the derrick's leg", "a hole in a leg", dot("derrick_frame", 0, 9, CLEAR)),
    ("the lattice filled in", "is no lattice", swap("derrick_frame", lambda textures: paint(["B" * SIZE] * SIZE, GIRDER))),
    ("the beam a pixel off", "the beam is not in the middle", line("beam_tube_formed", 6, "K")),
    ("the bend's beam a pixel out at its end", "beam_tube_bend does not meet the straight piece", dot("beam_tube_bend", 0, 6, "K")),
    ("a chimney's ring upside down", "is not the same from both ends", line("geothermal_casing_ring", 3, "b")),
    ("a bar between two panes", "something stands between two panes", dot("flux_glass_panel", 8, 8, "5")),
    ("a gap in a frame", "a gap in the frame", dot("reactor_glass", 0, 9, CLEAR)),
    ("a pane that hides everything", "hides what is behind it", swap("flux_glass", lambda textures: textures["machine_casing"].copy())),
    ("a controller that does not show it works", "shows that it works", lambda textures: textures.pop("refinery_front_formed_glow") and None),
    ("a front over the wall's edge", "its edge is not extreme_temperature_casing_formed's", dot("drilling_rig_front_formed", 1, 1, "5")),
    ("two controllers with one front", "have the same front", same_as("refinery_front_formed", "chemical_reactor_front_formed")),
]


if __name__ == "__main__":
    run(everything, check, CASES)
