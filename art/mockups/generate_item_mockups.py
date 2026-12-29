"""Generates the 16x16 textures of the machines and the first three dusts from the shared
palette, and holds the ramps and the Canvas the other scripts draw with. The technical items
and the Logic Pad are generate_holo_icons.py's.

These are placeholders that keep datagen and code unblocked -- they are meant to be
redrawn by hand in Aseprite. Run from the repo root:

    python art/mockups/generate_item_mockups.py

Light comes from the upper left: highlights on top and left edges, shadow on the
bottom and right, no anti-aliasing, no colours outside art/palette.gpl.
"""

from pathlib import Path

from PIL import Image

OUT_DIR = Path("src/main/resources/assets/actualgenerators/textures/item")
BLOCK_DIR = Path("src/main/resources/assets/actualgenerators/textures/block")

# Ramps mirror art/palette.gpl, darkest first.
CASING = [(26, 29, 36), (45, 51, 62), (66, 74, 88), (92, 102, 118), (124, 136, 153)]
NICKEL = [(74, 70, 62), (110, 105, 93), (148, 143, 128), (186, 181, 166), (219, 216, 204)]
SILVER = [(84, 92, 104), (122, 132, 145), (160, 171, 183), (199, 208, 218), (232, 238, 244)]
COPPER = [(92, 45, 28), (138, 71, 41), (184, 105, 61), (216, 143, 92), (235, 179, 130)]
VERDIGRIS = [(32, 74, 62), (46, 105, 86), (66, 139, 112), (94, 172, 141), (130, 200, 170)]
FLUX = [(10, 48, 70), (16, 88, 128), (26, 138, 190), (62, 194, 236), (146, 236, 255)]
HEAT = [(74, 20, 14), (128, 40, 20), (186, 74, 28), (228, 122, 44), (250, 180, 84)]
# The Extreme Temperature Casing: steel burnt dark, a warm brown-grey under the heat's glow.
SCORCH = [(30, 24, 24), (52, 42, 40), (76, 62, 58), (104, 86, 78), (140, 118, 104)]
VOID = [(40, 20, 60), (64, 34, 92), (96, 56, 132), (132, 88, 172), (176, 138, 212)]
GOLD = [(92, 64, 10), (140, 102, 20), (196, 152, 36), (232, 196, 76), (250, 232, 150)]
TRIM = [(38, 36, 38), (64, 61, 62), (92, 88, 89), (122, 118, 118), (156, 152, 151)]
# What the Crude Blast Furnace makes, cooler and darker than Silver. Defined here because the
# frame and the filter are steel; generate_blast_furnace_textures.py imports it from here.
STEEL = [(44, 48, 56), (78, 84, 94), (118, 126, 138), (160, 168, 180), (206, 212, 222)]

SIZE = 16
TRANSPARENT = (0, 0, 0, 0)


class Canvas:
    def __init__(self, size=SIZE):
        self.size = size
        self.img = Image.new("RGBA", (size, size), TRANSPARENT)
        self.px = self.img.load()

    def dot(self, x, y, colour):
        if 0 <= x < self.size and 0 <= y < self.size:
            self.px[x, y] = colour if len(colour) == 4 else colour + (255,)

    def rect(self, x0, y0, x1, y1, colour):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.dot(x, y, colour)

    def hline(self, x0, x1, y, colour):
        self.rect(x0, y, x1, y, colour)

    def vline(self, x, y0, y1, colour):
        self.rect(x, y0, x, y1, colour)

    def paint(self, art, ramp, ox=0, oy=0):
        """Draws a pixel map: each digit indexes the ramp darkest-first, '.' leaves it clear.

        Shapes small enough to see all at once are easier to judge written out than derived
        from rules -- a heap of powder has no formula, it just has to look like one.
        """
        for y, row in enumerate(art):
            for x, char in enumerate(row):
                if char != ".":
                    self.dot(ox + x, oy + y, ramp[int(char)])

    def paint_ramps(self, art, ramps, ox=0, oy=0):
        """paint() over several ramps in one map: `ramps` maps five characters, darkest first,
        to a ramp, so "01234" can be the steel and "abcde" the flux of the same drawing."""
        key = {ch: ramp[i] for chars, ramp in ramps.items() for i, ch in enumerate(chars)}
        for y, row in enumerate(art):
            for x, char in enumerate(row):
                if char != ".":
                    self.dot(ox + x, oy + y, key[char])

    def save(self, name, directory=OUT_DIR):
        directory.mkdir(parents=True, exist_ok=True)
        self.img.save(directory / f"{name}.png")
        print(f"wrote {directory / name}.png")


def machine_casing(ramp=CASING):
    """The shared machine shell every block face starts from: bevelled panel with rivets."""
    c = Canvas()
    c.rect(0, 0, 15, 15, ramp[1])
    c.rect(1, 1, 14, 14, ramp[2])
    c.hline(1, 14, 1, ramp[3])
    c.vline(1, 1, 14, ramp[3])
    c.hline(1, 14, 14, ramp[0])
    c.vline(14, 1, 14, ramp[0])
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        c.dot(x, y, ramp[4])
    return c


def corrosion_cell_side():
    c = machine_casing()
    # Cooling vents.
    for y in (5, 8, 11):
        c.rect(4, y, 11, y, CASING[0])
        c.hline(4, 11, y - 1, CASING[3])
    c.save("corrosion_cell_side", BLOCK_DIR)


def corrosion_cell_front():
    c = machine_casing()
    # The reaction window: copper on the left oxidising to verdigris on the right.
    c.rect(3, 4, 12, 11, CASING[0])
    c.rect(4, 5, 11, 10, COPPER[1])
    for x in range(4, 12):
        ramp = COPPER if x < 6 else (COPPER if x < 8 else VERDIGRIS)
        shade = 3 if x < 6 else (2 if x < 8 else 2)
        c.vline(x, 5, 10, ramp[shade])
    for x in range(10, 12):
        c.vline(x, 5, 10, VERDIGRIS[3])
    # Glass edge highlights.
    c.hline(4, 11, 5, NICKEL[4])
    c.hline(4, 11, 10, CASING[0])
    c.save("corrosion_cell_front", BLOCK_DIR)


def corrosion_cell_top():
    c = machine_casing()
    # Input hopper grate.
    c.rect(4, 4, 11, 11, CASING[0])
    for y in range(5, 11, 2):
        for x in range(5, 11, 2):
            c.dot(x, y, CASING[3])
            c.dot(x + 1, y, CASING[1])
    c.save("corrosion_cell_top", BLOCK_DIR)


def corrosion_cell_bottom():
    c = machine_casing()
    # Output chute.
    c.rect(5, 5, 10, 10, CASING[0])
    c.rect(6, 6, 9, 9, CASING[1])
    c.hline(6, 9, 6, CASING[2])
    c.save("corrosion_cell_bottom", BLOCK_DIR)


def hydrostatic_generator_side():
    c = machine_casing()
    # Sight glass: the water level you are being paid for, running up the side.
    c.rect(5, 3, 10, 12, CASING[0])
    c.rect(6, 4, 9, 11, FLUX[1])
    c.rect(6, 4, 9, 5, FLUX[2])
    c.hline(6, 9, 4, FLUX[3])
    # Level marks etched either side of the glass.
    for y in (5, 8, 11):
        c.dot(4, y, NICKEL[3])
        c.dot(11, y, NICKEL[1])
    c.save("hydrostatic_generator_side", BLOCK_DIR)


def hydrostatic_generator_front():
    c = machine_casing()
    # Pressure dial, needle swung hard over to the right.
    c.rect(4, 4, 11, 11, CASING[0])
    c.rect(5, 5, 10, 10, NICKEL[2])
    c.hline(5, 10, 5, NICKEL[4])
    c.hline(5, 10, 10, NICKEL[1])
    # Face ticks.
    c.dot(6, 6, CASING[1])
    c.dot(9, 6, CASING[1])
    c.dot(6, 9, CASING[1])
    c.dot(9, 9, CASING[1])
    # Needle and hub.
    c.dot(7, 8, FLUX[0])
    c.dot(8, 8, FLUX[0])
    c.dot(9, 7, FLUX[1])
    c.rect(7, 7, 8, 7, CASING[0])
    c.save("hydrostatic_generator_front", BLOCK_DIR)


def hydrostatic_generator_top():
    c = machine_casing()
    # Intake: open to the column standing on it.
    c.rect(3, 3, 12, 12, CASING[0])
    c.rect(4, 4, 11, 11, FLUX[1])
    c.rect(5, 5, 10, 10, FLUX[2])
    c.hline(5, 10, 5, FLUX[3])
    # Grate bars across the intake.
    for x in (6, 9):
        c.vline(x, 4, 11, CASING[1])
    c.save("hydrostatic_generator_top", BLOCK_DIR)


def hydrostatic_generator_bottom():
    c = machine_casing()
    # Turbine housing.
    c.rect(4, 4, 11, 11, CASING[0])
    c.rect(5, 5, 10, 10, CASING[1])
    c.rect(6, 6, 9, 9, NICKEL[1])
    c.dot(7, 7, NICKEL[3])
    c.dot(8, 8, NICKEL[3])
    c.dot(8, 7, CASING[0])
    c.dot(7, 8, CASING[0])
    c.save("hydrostatic_generator_bottom", BLOCK_DIR)


def photovore_side():
    c = machine_casing()
    # Ribbed vine-like housing: it is closer to a plant than to a machine.
    for y in range(3, 13, 3):
        c.hline(3, 12, y, VERDIGRIS[1])
        c.hline(3, 12, y + 1, VERDIGRIS[2])
    c.vline(7, 3, 13, VERDIGRIS[3])
    c.vline(8, 3, 13, VERDIGRIS[0])
    c.save("photovore_side", BLOCK_DIR)


def photovore_front():
    c = machine_casing()
    # The eye it grazes with, half open and lit from inside.
    c.rect(3, 4, 12, 11, CASING[0])
    c.rect(4, 5, 11, 10, VERDIGRIS[1])
    # Iris.
    c.rect(6, 6, 9, 9, HEAT[1])
    c.rect(7, 7, 8, 8, HEAT[3])
    c.dot(7, 7, HEAT[4])
    # Lids.
    c.hline(4, 11, 5, VERDIGRIS[3])
    c.hline(4, 11, 10, VERDIGRIS[0])
    c.save("photovore_front", BLOCK_DIR)


def photovore_top():
    c = machine_casing()
    # Petals folded back around a bright centre.
    c.rect(4, 4, 11, 11, VERDIGRIS[1])
    c.rect(5, 5, 10, 10, VERDIGRIS[2])
    c.rect(6, 6, 9, 9, HEAT[2])
    c.rect(7, 7, 8, 8, HEAT[4])
    for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)):
        c.dot(x, y, VERDIGRIS[3])
    c.save("photovore_top", BLOCK_DIR)


def photovore_bottom():
    c = machine_casing()
    # Root plate.
    c.rect(4, 4, 11, 11, CASING[0])
    for y in range(5, 11, 2):
        c.hline(5, 10, y, VERDIGRIS[0])
        c.hline(5, 10, y + 1, VERDIGRIS[1])
    c.save("photovore_bottom", BLOCK_DIR)


def impact_dynamo_side():
    c = machine_casing()
    # Shock absorbers: stacked plates squeezed between two heavy rails.
    c.vline(3, 3, 12, NICKEL[1])
    c.vline(12, 3, 12, NICKEL[1])
    for y in (4, 6, 8, 10):
        c.rect(4, y, 11, y, NICKEL[3])
        c.rect(4, y + 1, 11, y + 1, CASING[0])
    c.save("impact_dynamo_side", BLOCK_DIR)


def impact_dynamo_front():
    c = machine_casing()
    # Pressure readout, needle buried at the top of the scale after a hit.
    c.rect(4, 5, 11, 10, CASING[0])
    c.rect(5, 6, 10, 9, NICKEL[1])
    for x in range(5, 11):
        shade = 1 if x < 7 else (3 if x < 9 else 4)
        c.vline(x, 6, 6, HEAT[shade])
    c.hline(5, 10, 9, CASING[1])
    # Impact marks hammered into the plate below.
    c.dot(6, 12, CASING[0])
    c.dot(9, 12, CASING[0])
    c.dot(7, 13, CASING[0])
    c.save("impact_dynamo_front", BLOCK_DIR)


def impact_dynamo_top():
    c = machine_casing()
    # The anvil face: a scarred steel plate that things land on.
    c.rect(2, 2, 13, 13, NICKEL[1])
    c.rect(3, 3, 12, 12, NICKEL[2])
    c.hline(3, 12, 3, NICKEL[4])
    c.vline(3, 3, 12, NICKEL[3])
    c.hline(3, 12, 12, NICKEL[0])
    c.vline(12, 4, 12, NICKEL[0])
    # Dents, off centre so the plate does not read as a pattern.
    for x, y in ((5, 6), (6, 7), (9, 5), (10, 9), (7, 10)):
        c.dot(x, y, NICKEL[0])
        c.dot(x + 1, y, NICKEL[3])
    c.save("impact_dynamo_top", BLOCK_DIR)


def impact_dynamo_bottom():
    c = machine_casing()
    # Salvage chute, wide enough to read as an opening.
    c.rect(4, 4, 11, 11, CASING[0])
    c.rect(5, 5, 10, 10, CASING[1])
    c.rect(6, 6, 9, 9, CASING[0])
    c.hline(5, 10, 5, CASING[2])
    c.save("impact_dynamo_bottom", BLOCK_DIR)


def spawner_siphon_side():
    c = machine_casing()
    # Cage bars with something dark behind them.
    c.rect(3, 3, 12, 12, VOID[0])
    for x in (4, 7, 10):
        c.vline(x, 3, 12, CASING[3])
        c.vline(x + 1, 3, 12, CASING[1])
    c.hline(3, 12, 3, CASING[4])
    c.hline(3, 12, 12, CASING[0])
    c.save("spawner_siphon_side", BLOCK_DIR)


def spawner_siphon_front():
    c = machine_casing()
    # The tap itself: a funnel drawing a spawn down into the machine.
    c.rect(3, 3, 12, 12, CASING[0])
    for i, y in enumerate(range(4, 9)):
        inset = i
        c.rect(4 + inset, y, 11 - inset, y, VOID[4 - min(i, 4)])
    c.rect(7, 9, 8, 11, VOID[1])
    c.dot(7, 9, VOID[3])
    # Cage corners kept, so it still reads as a spawner part.
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        c.dot(x, y, CASING[4])
    c.save("spawner_siphon_front", BLOCK_DIR)


def spawner_siphon_top():
    c = machine_casing()
    # Containment ring around a dark core.
    c.rect(4, 4, 11, 11, CASING[0])
    c.rect(5, 5, 10, 10, VOID[1])
    c.rect(6, 6, 9, 9, VOID[0])
    c.dot(7, 7, VOID[3])
    c.dot(8, 8, VOID[2])
    for x, y in ((5, 5), (10, 5), (5, 10), (10, 10)):
        c.dot(x, y, VOID[4])
    c.save("spawner_siphon_top", BLOCK_DIR)


def spawner_siphon_bottom():
    c = machine_casing()
    # Anchor plate with the same dark seam running through it.
    c.rect(4, 4, 11, 11, CASING[0])
    c.rect(5, 5, 10, 10, CASING[1])
    c.hline(5, 10, 7, VOID[2])
    c.hline(5, 10, 8, VOID[1])
    c.save("spawner_siphon_bottom", BLOCK_DIR)


def enchantment_combustor_side():
    c = machine_casing()
    # Glyph columns burning down the flanks.
    for i, y in enumerate(range(3, 13, 3)):
        c.hline(4, 11, y, VOID[2])
        for x in range(4, 12, 2):
            c.dot(x, y, FLUX[3 - (i % 2)])
    c.vline(3, 3, 12, VOID[0])
    c.vline(12, 3, 12, VOID[0])
    c.save("enchantment_combustor_side", BLOCK_DIR)


def enchantment_combustor_front():
    c = machine_casing()
    # A book held open in a furnace mouth, pages coming apart into sparks.
    c.rect(3, 4, 12, 11, CASING[0])
    c.rect(4, 5, 11, 10, VOID[0])
    # Two pages with a spine down the middle.
    c.rect(4, 6, 7, 9, NICKEL[3])
    c.rect(8, 6, 11, 9, NICKEL[2])
    c.vline(7, 5, 10, VOID[2])
    c.vline(8, 5, 10, VOID[1])
    # The lettering lifting off the pages.
    for y in (6, 8):
        c.dot(5, y, FLUX[3])
        c.dot(10, y, FLUX[2])
    c.dot(6, 5, FLUX[4])
    c.dot(9, 5, FLUX[3])
    c.save("enchantment_combustor_front", BLOCK_DIR)


def enchantment_combustor_top():
    c = machine_casing()
    # Feed slot, lit from below by whatever is burning.
    c.rect(4, 4, 11, 11, CASING[0])
    c.rect(5, 5, 10, 10, VOID[1])
    c.rect(6, 7, 9, 8, VOID[3])
    c.hline(6, 9, 7, FLUX[3])
    for x, y in ((5, 5), (10, 10)):
        c.dot(x, y, VOID[4])
    c.save("enchantment_combustor_top", BLOCK_DIR)


def enchantment_combustor_bottom():
    c = machine_casing()
    # Ash chute: what is left of an enchantment falls out here.
    c.rect(4, 4, 11, 11, CASING[0])
    c.rect(5, 5, 10, 10, CASING[1])
    c.rect(6, 6, 9, 9, VOID[0])
    c.dot(7, 8, VOID[2])
    c.dot(8, 7, VOID[2])
    c.save("enchantment_combustor_bottom", BLOCK_DIR)


def machine_casing_block(formed=False, ramp=CASING, name="machine_casing", brace=None):
    """The wall block of every multiblock. Loose, the casing with a cross brace; formed, the
    bevelled plate whose rim the connected model shows where a structure ends (its middle is
    drawn from the panel tiles, so it stays plain). The Extreme Temperature Casing is the same
    block on the Scorch ramp, its brace a seam of heat (`brace`, two shades of a glow ramp)."""
    c = machine_casing(ramp)
    if formed:
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
            c.dot(x, y, HEAT[3])
    else:
        dark, light = brace or (ramp[1], ramp[3])
        c.hline(3, 12, 7, dark)
        c.hline(3, 12, 8, light)
        c.vline(7, 3, 12, dark)
        c.vline(8, 3, 12, light)
        c.rect(7, 7, 8, 8, ramp[0] if brace is None else HEAT[4])
    c.save(name + "_formed" if formed else name, BLOCK_DIR)


def geothermal_casing_block():
    """The plate block under a tap, loose: the casing panel with copper fins across it."""
    c = machine_casing()
    for y in (4, 7, 10):
        c.hline(3, 12, y, COPPER[3])
        c.hline(3, 12, y + 1, COPPER[1])
    c.vline(7, 3, 12, COPPER[2])
    c.vline(8, 3, 12, COPPER[1])
    c.save("geothermal_casing", BLOCK_DIR)


def machine_casing_panel(ramp=CASING, name="machine_casing"):
    """The plain plate of a formed wall: what a casing shows between the rims, and most of the
    wall's middles. Flat on purpose; the detail tiles carry the interest."""
    c = Canvas()
    c.rect(0, 0, 15, 15, ramp[2])
    c.save(name + "_panel", BLOCK_DIR)


def machine_casing_panel_detail(index, ramp=CASING, name="machine_casing", vent=None):
    """One of the detail tiles a formed wall's middles are picked from by position: bolts, a
    vent, a recessed panel, a pilot light. Each sits inside the rim, so it never meets a seam.
    `vent` gives the vent's slits a glow (the Extreme Temperature Casing's, HEAT)."""
    c = Canvas()
    c.rect(0, 0, 15, 15, ramp[2])
    if index == 1:
        for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)):
            c.dot(x, y, ramp[4])
            c.dot(x + 1, y + 1, ramp[1])
    elif index == 2:
        for y in (5, 8, 11):
            c.hline(3, 12, y, ramp[0] if vent is None else vent[1])
            c.hline(3, 12, y + 1, ramp[1] if vent is None else vent[0])
    elif index == 3:
        c.rect(3, 3, 12, 12, ramp[1])
        c.rect(4, 4, 11, 11, ramp[2])
        c.hline(4, 11, 4, ramp[3])
        c.vline(4, 4, 11, ramp[3])
    else:
        c.rect(6, 6, 9, 9, ramp[0])
        c.rect(7, 7, 8, 8, HEAT[3])
    c.save("%s_panel_%d" % (name, index), BLOCK_DIR)


# The fins of the plate's rings: three light fins between dark grooves, edge to edge. The rows
# read the same from either side (row k is row 15 - k), so a piece laid any way round meets its
# neighbour and every corner of a ring lines up.
FIN_ROWS = {3: HEAT[1], 4: HEAT[3], 5: HEAT[3], 6: HEAT[1], 7: HEAT[3], 8: HEAT[3], 9: HEAT[1],
            10: HEAT[3], 11: HEAT[3], 12: HEAT[1]}


def geothermal_casing_plate():
    """The plain plate between the rings, and under the cap: flat, four rivets."""
    c = Canvas()
    c.rect(0, 0, 15, 15, CASING[2])
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        c.dot(x, y, CASING[3])
    c.save("geothermal_casing_plate", BLOCK_DIR)


def geothermal_casing_ring():
    """A straight piece of a ring: three hot fins running left to right, edge to edge, so they
    run on into the next block and round the plate's side as well."""
    c = Canvas()
    c.rect(0, 0, 15, 15, CASING[2])
    for y, colour in FIN_ROWS.items():
        c.hline(0, 15, y, colour)
    c.save("geothermal_casing_ring", BLOCK_DIR)


def geothermal_casing_ring_corner():
    """A corner of a ring: the fins bend round the top-left corner, the one that faces the centre."""
    c = Canvas()
    c.rect(0, 0, 15, 15, CASING[2])
    for y in range(16):
        for x in range(16):
            k = max(x, y)
            if k in FIN_ROWS:
                c.dot(x, y, FIN_ROWS[k])
    c.save("geothermal_casing_ring_corner", BLOCK_DIR)


# The Tesla coil and the capacitance cage were first drawn here and are not any more: their
# textures are generate_tesla_textures.py's, and a file has ONE script that
# writes it (check_texture_owners.py).


def tesla_array_front(formed=False):
    """The controller's face. In a standing array it is let into the deck it stands in, rim and
    all: Polymer Decking, whose textures are generate_tesla_textures.py's."""
    c = machine_casing()
    if formed:
        c.img.paste(Image.open(BLOCK_DIR / "polymer_decking_formed.png").convert(c.img.mode))
    tesla_array_gauge(c, formed)
    c.save("tesla_array_front_formed" if formed else "tesla_array_front", BLOCK_DIR)


def tesla_array_gauge(c, formed):
    """What is let into that face: the field gauge over a spark gap, and the seeding valve under it."""
    c.rect(3, 3, 12, 9, CASING[0])
    c.rect(4, 4, 11, 8, FLUX[0])
    # The gradient the array reads, drawn as a line climbing to the right.
    for x in range(4, 12):
        c.dot(x, 8 - (x - 4) // 2, FLUX[4] if formed else FLUX[3])
    c.dot(11, 4, FLUX[4] if formed else FLUX[2])
    c.rect(4, 11, 11, 12, CASING[1])
    for x in (5, 7, 9):
        c.dot(x, 11, COPPER[3])
        c.dot(x, 12, COPPER[1])
    if formed:
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
            c.dot(x, y, HEAT[3])


# Thermal's way: the colour of the panel's face buttons on the face itself.
MARKER_INPUT = (62, 155, 216)
MARKER_OUTPUT = (216, 129, 62)


def hatch_marker(mode):
    """A one-pixel frame a pixel in from the edge, in the mode's colour; "both" is split along
    the diagonal, input in the upper right and output in the lower left, like the panel; of a face
    that is left to others ("_open") only the frame's four corners, in the colour of the way."""
    c = Canvas()
    for y in range(1, 15):
        for x in range(1, 15):
            if x in (1, 14) or y in (1, 14):
                if mode.endswith("_open") and (4 < x < 11 or 4 < y < 11):
                    continue
                if mode.startswith("input"):
                    colour = MARKER_INPUT
                elif mode.startswith("output"):
                    colour = MARKER_OUTPUT
                else:
                    colour = MARKER_INPUT if x >= y else MARKER_OUTPUT
                c.dot(x, y, colour)
    c.save("hatch_marker_" + mode, BLOCK_DIR)


def hatch(name, art, ramp, formed=False):
    """A casing with an opening and one glyph in it: what the hatch lets through. Formed, the rim burns."""
    c = machine_casing()
    c.rect(3, 3, 12, 12, HEAT[1] if formed else CASING[0])
    if formed:
        c.rect(4, 4, 11, 11, CASING[0])
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
            c.dot(x, y, HEAT[3])
    c.paint(art, ramp, 4, 4)
    c.save(name + "_formed" if formed else name, BLOCK_DIR)


ITEM_HATCH_ART = [
    "........",
    "33333333",
    "32222223",
    "32222223",
    "31111113",
    "31111113",
    "00000000",
    "........",
]
ENERGY_HATCH_ART = [
    "....33..",
    "...34...",
    "..344...",
    ".3444333",
    "3334443.",
    "...443..",
    "...43...",
    "..33....",
]
REDSTONE_HATCH_ART = [
    "........",
    "..1111..",
    ".111111.",
    ".112211.",
    ".112211.",
    ".111111.",
    "..1111..",
    "....0...",
]


def item_hatch(formed=False):
    # A tray with a lip: things go in here.
    hatch("item_hatch", ITEM_HATCH_ART, NICKEL, formed)


def energy_hatch(formed=False):
    # A bolt.
    hatch("energy_hatch", ENERGY_HATCH_ART, FLUX, formed)


def redstone_hatch(formed=False):
    # A torch head seen straight on: dark red round a lit centre.
    hatch("redstone_hatch", REDSTONE_HATCH_ART, HEAT, formed)


FLUID_HATCH_ART = [
    "...33...",
    "...33...",
    "..3333..",
    ".344333.",
    ".344333.",
    ".333333.",
    "..3333..",
    "...11...",
]


def fluid_hatch(formed=False):
    # A drop, lit on its upper left.
    hatch("fluid_hatch", FLUID_HATCH_ART, VERDIGRIS, formed)


# What the Geothermal Fissure Tap looks down on: rock with a glow in its cracks. It was Corium's
# own ramp until Corium got its look of 2026-12-16; the tap's glass and bore keep it.
MAGMA = [(30, 14, 10), (58, 26, 16), (128, 40, 20), (228, 122, 44), (250, 200, 96)]

# Corium: a melt that turns over, bright where a cell wells up, a void skin where two cells meet
# and sink: the two accents of the Annihilation Furnace's front in one fluid. The frames are one slow
# breath, printed by `generate_corium_candidates.py --maps` and pasted here: this script is the
# one that writes the texture, and a frame touched by hand is held to corium_check().
CORIUM = [(20, 8, 30), (58, 20, 80), (150, 36, 120), (240, 110, 40), (255, 200, 84), (255, 248, 220)]
CORIUM_FRAMES = [
    [
        "4443313444430333",
        "4544303444431334",
        "5544313344330344",
        "5443210233322344",
        "4432123112322344",
        "3322334332121233",
        "2123444432133203",
        "1234555432233321",
        "1234555431333302",
        "3134454331333203",
        "3223444331333133",
        "4313344320332234",
        "4302333320221334",
        "3221321123212333",
        "1222113333331221",
        "3333223444332223",
    ],
    [
        "4444313444430333",
        "5554303444431344",
        "5544313344330345",
        "5543210233322345",
        "4432123112322344",
        "3322344332121234",
        "2123444432133203",
        "1234555432233321",
        "1234555431333302",
        "3134554431343203",
        "3223444331333133",
        "4313344320332234",
        "4302333320221334",
        "3221321123212333",
        "1222113333331221",
        "3333223444432223",
    ],
    [
        "4444313455430334",
        "5554303455431344",
        "5554313444430345",
        "5544210233322345",
        "4432123112322344",
        "4322344332121234",
        "2123455432133203",
        "1245555432233321",
        "1245555431343302",
        "3134555431343203",
        "3223454431333134",
        "4313444320332234",
        "4302333320221334",
        "3221321123212333",
        "1222113333331221",
        "3333223444432223",
    ],
    [
        "4454313455430344",
        "5554303455431345",
        "5554313444430345",
        "5554210234422345",
        "5442123112322345",
        "4322344332121234",
        "2124555432133203",
        "1245555432234321",
        "1245555431344302",
        "3134555431344203",
        "4224455431333134",
        "4313444320332234",
        "4302343320221334",
        "3221321123212333",
        "1222113334331221",
        "3344223444432223",
    ],
    [
        "4554313455430344",
        "5554303455431345",
        "5555413445430345",
        "5554210234422345",
        "5542123112322345",
        "4322344432121234",
        "2124555542133203",
        "1245555532234321",
        "1245555431344302",
        "3134555431344203",
        "4224555431343134",
        "4313444420332235",
        "4302343320221344",
        "3221321123212333",
        "1222113344331221",
        "3344223445432223",
    ],
    [
        "4454313455430344",
        "5554303455431345",
        "5554313444430345",
        "5554210234422345",
        "5442123112322345",
        "4322344332121234",
        "2124555432133203",
        "1245555432234321",
        "1245555431344302",
        "3134555431344203",
        "4224455431333134",
        "4313444320332234",
        "4302343320221334",
        "3221321123212333",
        "1222113334331221",
        "3344223444432223",
    ],
    [
        "4444313455430334",
        "5554303455431344",
        "5554313444430345",
        "5544210233322345",
        "4432123112322344",
        "4322344332121234",
        "2123455432133203",
        "1245555432233321",
        "1245555431343302",
        "3134555431343203",
        "3223454431333134",
        "4313444320332234",
        "4302333320221334",
        "3221321123212333",
        "1222113333331221",
        "3333223444432223",
    ],
    [
        "4444313444430333",
        "5554303444431344",
        "5544313344330345",
        "5543210233322345",
        "4432123112322344",
        "3322344332121234",
        "2123444432133203",
        "1234555432233321",
        "1234555431333302",
        "3134554431343203",
        "3223444331333133",
        "4313344320332234",
        "4302333320221334",
        "3221321123212333",
        "1222113333331221",
        "3333223444432223",
    ],
]
CORIUM_ART = CORIUM_FRAMES[2]
CORIUM_FRAMETIME = 5


def corium_check():
    """Every frame is 16 by 16 on the ramp, uses all of it, and is no harder across the tile's
    edge than along the hardest line inside it, both ways."""
    wrong = []
    for f, art in enumerate(CORIUM_FRAMES):
        if len(art) != SIZE or any(len(row) != SIZE for row in art):
            wrong.append(f"corium frame {f}: not {SIZE} by {SIZE}")
            continue
        if set("".join(art)) != set("0123456789"[:len(CORIUM)]):
            wrong.append(f"corium frame {f}: uses the tones {sorted(set(''.join(art)))}, not the whole ramp")
            continue
        for down in (False, True):
            def steps(i, j):
                return sum(abs(int(art[i][k] if down else art[k][i]) - int(art[j][k] if down else art[k][j])) >= 2
                           for k in range(SIZE))
            inside = max(steps(i, i + 1) for i in range(SIZE - 1))
            if steps(SIZE - 1, 0) > inside:
                wrong.append(f"corium frame {f}: {steps(SIZE - 1, 0)} hard steps across the "
                             f"{'top' if down else 'side'} edge, {inside} at most inside")
    if wrong:
        raise SystemExit("\n".join(wrong))


def corium_strip(name, size, frame):
    """An animated sprite: the frames one under another, and the .mcmeta that says how fast."""
    strip = Image.new("RGBA", (size, size * len(CORIUM_FRAMES)), TRANSPARENT)
    for f, art in enumerate(CORIUM_FRAMES):
        strip.paste(frame(art).img, (0, f * size))
    BLOCK_DIR.mkdir(parents=True, exist_ok=True)
    strip.save(BLOCK_DIR / f"{name}.png")
    (BLOCK_DIR / f"{name}.png.mcmeta").write_text(
        '{"animation": {"frametime": %d, "interpolate": true}}\n' % CORIUM_FRAMETIME, encoding="utf-8", newline="\n")
    print(f"wrote {BLOCK_DIR / name}.png and its .mcmeta")


def corium_still():
    corium_check()

    def frame(art):
        c = Canvas()
        c.paint(art, CORIUM)
        return c

    corium_strip("corium_still", SIZE, frame)


def corium_flow():
    """The flowing sprite is 32 wide like lava's: the still melt, tiled, the other copies turned so the seam hides."""
    def frame(art):
        c = Canvas(32)
        c.paint(art, CORIUM, 0, 0)
        c.paint([row[::-1] for row in art], CORIUM, 16, 0)
        c.paint(art[::-1], CORIUM, 0, 16)
        c.paint([row[::-1] for row in art[::-1]], CORIUM, 16, 16)
        return c

    corium_strip("corium_flow", 32, frame)


def geothermal_tap_side():
    c = machine_casing()
    # The bore pipe, running down into the floor, glowing where the heat comes up.
    c.rect(6, 2, 9, 13, CASING[0])
    c.rect(7, 2, 8, 13, COPPER[2])
    c.vline(7, 2, 13, COPPER[3])
    for y in (4, 8, 12):
        c.hline(6, 9, y, COPPER[1])
    c.rect(7, 11, 8, 13, HEAT[3])
    c.dot(7, 13, HEAT[4])
    c.save("geothermal_tap_side", BLOCK_DIR)


def geothermal_tap_front(formed=False):
    """The wellhead: a heat dial above a sight glass of corium. Formed, the rim burns like every shell block's."""
    c = machine_casing()
    c.rect(4, 3, 11, 8, CASING[0])
    c.rect(5, 4, 10, 7, NICKEL[2])
    c.hline(5, 10, 4, NICKEL[4])
    c.dot(6, 6, HEAT[2])
    c.dot(7, 5, HEAT[3])
    c.dot(8, 5, HEAT[3])
    c.dot(9, 6, HEAT[2])
    c.rect(7, 6, 8, 6, CASING[0])
    c.rect(4, 9, 11, 13, CASING[0])
    c.rect(5, 10, 10, 12, MAGMA[1])
    c.hline(5, 10, 12, MAGMA[3])
    c.dot(7, 11, MAGMA[3])
    c.dot(8, 10, MAGMA[2])
    if formed:
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
            c.dot(x, y, HEAT[3])
        c.hline(5, 10, 12, MAGMA[4])
        c.dot(6, 6, HEAT[3])
        c.dot(9, 6, HEAT[3])
        c.dot(7, 5, HEAT[4])
        c.dot(8, 5, HEAT[4])
    c.save("geothermal_tap_front_formed" if formed else "geothermal_tap_front", BLOCK_DIR)


def geothermal_tap_top():
    c = machine_casing()
    # The valve wheel on the wellhead.
    c.rect(4, 4, 11, 11, CASING[0])
    c.rect(5, 5, 10, 10, COPPER[1])
    c.rect(6, 6, 9, 9, CASING[0])
    c.rect(7, 7, 8, 8, COPPER[3])
    c.vline(7, 4, 11, COPPER[2])
    c.hline(4, 11, 7, COPPER[2])
    c.vline(8, 4, 11, COPPER[3])
    c.hline(4, 11, 8, COPPER[3])
    c.save("geothermal_tap_top", BLOCK_DIR)


def geothermal_tap_bottom():
    c = machine_casing()
    # The bore mouth: the fissure it sits over, heat coming up through it.
    c.rect(3, 3, 12, 12, CASING[0])
    c.rect(4, 4, 11, 11, MAGMA[0])
    c.paint([
        "1..1....",
        ".12.1...",
        "..23.1..",
        "1.2432.1",
        ".1.343.1",
        "..1.2.1.",
        ".1..1...",
        "1...1..1",
    ], MAGMA, 4, 4)
    c.save("geothermal_tap_bottom", BLOCK_DIR)


def annihilation_furnace_front(formed):
    """The controller: a viewing port on to the void inside, set in the Extreme Temperature
    Casing it stands in. Formed, the rim burns."""
    c = machine_casing(SCORCH)
    c.rect(3, 3, 12, 12, SCORCH[0])
    c.paint([
        "00000000",
        "01111110",
        "01222210",
        "01233210",
        "01233210",
        "01222210",
        "01111110",
        "00000000",
    ], VOID, 4, 4)
    if formed:
        for x in range(4, 12):
            c.dot(x, 4, HEAT[3])
            c.dot(x, 11, HEAT[2])
        for y in range(5, 11):
            c.dot(4, y, HEAT[3])
            c.dot(11, y, HEAT[2])
        c.dot(7, 7, HEAT[4])
        c.dot(8, 8, HEAT[4])
    c.save("annihilation_furnace_front_formed" if formed else "annihilation_furnace_front", BLOCK_DIR)


def surge_bank_side():
    """Stacked cells down the flank, the way a battery reads at a glance."""
    c = machine_casing()
    for i, y in enumerate((3, 6, 9)):
        c.rect(4, y, 11, y + 1, FLUX[3 - i])
        c.hline(4, 11, y, FLUX[4 - i])
        c.hline(4, 11, y + 1, FLUX[1])
    c.rect(4, 12, 11, 12, CASING[0])
    c.save("surge_bank_side", BLOCK_DIR)


def surge_bank_front():
    """A charge window, full at the bottom and fading out towards the top."""
    c = machine_casing()
    c.rect(3, 3, 12, 12, CASING[0])
    c.rect(4, 4, 11, 11, FLUX[0])
    for i, y in enumerate((10, 9, 8, 7, 6, 5)):
        shade = 4 if i < 2 else (3 if i < 4 else 2)
        c.rect(4, y, 11, y, FLUX[shade])
    c.hline(4, 11, 11, FLUX[4])
    # Terminal marks either side of the window.
    for y in (5, 10):
        c.dot(3, y, CASING[4])
        c.dot(12, y, CASING[4])
    c.save("surge_bank_front", BLOCK_DIR)


def surge_bank_top():
    """Two terminal posts and the bus bar between them."""
    c = machine_casing()
    c.rect(3, 7, 12, 8, CASING[0])
    c.hline(3, 12, 7, CASING[3])
    for x in (4, 11):
        c.rect(x - 1, 4, x + 1, 6, CASING[3])
        c.rect(x - 1, 9, x + 1, 11, CASING[3])
        c.dot(x, 5, FLUX[3])
        c.dot(x, 10, FLUX[3])
    c.save("surge_bank_top", BLOCK_DIR)


def surge_bank_bottom():
    c = machine_casing()
    c.rect(3, 3, 12, 12, CASING[1])
    c.rect(5, 5, 10, 10, CASING[0])
    c.dot(7, 7, FLUX[2])
    c.dot(8, 8, FLUX[2])
    c.save("surge_bank_bottom", BLOCK_DIR)


# The five Flux Crystals: the cut gem in its chemistry's color, seated in a cup of the
# metal it is made with. Darkest first, like every ramp here. The silver one's gem is amber,
# the darmstadtium one's violet.
LEAD_METAL = [(33, 36, 46), (52, 57, 71), (74, 80, 96), (99, 106, 122), (131, 138, 154)]
# The Particle Collider's metal: a teal no other metal here wears.
DARMSTADTIUM = [(14, 44, 48), (24, 78, 84), (44, 122, 126), (92, 172, 170), (172, 224, 214)]
LITHIUM_METAL = [(104, 100, 128), (150, 146, 176), (194, 192, 214), (224, 224, 238), (248, 248, 255)]
LEAD_GEM = [(24, 26, 52), (44, 48, 96), (72, 80, 148), (112, 124, 196), (176, 188, 240)]
NICKEL_GEM = [(10, 58, 40), (18, 100, 64), (36, 150, 92), (86, 204, 132), (176, 244, 196)]
SILVER_GEM = [(74, 40, 10), (128, 74, 16), (196, 124, 32), (238, 178, 76), (255, 228, 162)]
LITHIUM_GEM = [(84, 14, 48), (140, 26, 76), (200, 48, 104), (240, 104, 150), (255, 190, 214)]
DARMSTADTIUM_GEM = [(44, 12, 84), (84, 26, 140), (132, 48, 204), (180, 108, 240), (226, 188, 255)]


def crystal_charger_side():
    """A crystal held in a clamp, with the coils that pour charge into it."""
    c = machine_casing()
    c.rect(4, 3, 11, 12, CASING[1])
    c.rect(6, 5, 9, 10, FLUX[2])
    c.rect(7, 6, 8, 9, FLUX[3])
    c.dot(7, 7, FLUX[4])
    for y in (5, 7, 9):
        c.dot(4, y, FLUX[3])
        c.dot(11, y, FLUX[1])
    c.hline(5, 10, 4, CASING[3])
    c.hline(5, 10, 11, CASING[0])
    c.save("crystal_charger_side", BLOCK_DIR)


def crystal_charger_front():
    """The working chamber: a crystal mid-charge between two emitter plates."""
    c = machine_casing()
    c.rect(3, 3, 12, 12, CASING[0])
    c.rect(4, 4, 11, 11, FLUX[0])
    c.rect(6, 5, 9, 10, FLUX[1])
    c.rect(7, 6, 8, 9, FLUX[3])
    c.dot(7, 7, FLUX[4])
    for y in range(5, 11):
        c.dot(4, y, FLUX[2] if y % 2 == 0 else FLUX[1])
        c.dot(11, y, FLUX[2] if y % 2 else FLUX[1])
    c.save("crystal_charger_front", BLOCK_DIR)


def crystal_charger_top():
    """The hopper mouth crystals drop through."""
    c = machine_casing()
    c.rect(4, 4, 11, 11, CASING[1])
    c.rect(5, 5, 10, 10, CASING[0])
    c.rect(6, 6, 9, 9, FLUX[1])
    c.rect(7, 7, 8, 8, FLUX[3])
    c.hline(5, 10, 5, CASING[3])
    c.save("crystal_charger_top", BLOCK_DIR)


def crystal_charger_bottom():
    c = machine_casing()
    c.rect(4, 4, 11, 11, CASING[1])
    c.rect(6, 6, 9, 9, CASING[0])
    c.dot(7, 7, FLUX[2])
    c.dot(8, 8, FLUX[2])
    c.save("crystal_charger_bottom", BLOCK_DIR)


def resonance_crusher_side():
    """The shaker housing: heavy ribs, and the resonance rings running through them."""
    c = machine_casing()
    c.rect(3, 3, 12, 12, CASING[1])
    for x in (4, 7, 10):
        c.vline(x, 4, 11, CASING[3])
        c.vline(x + 1, 4, 11, CASING[0])
    # The wave travelling down the flank, brightest where it is loudest.
    for x, y in ((3, 8), (4, 7), (5, 6), (6, 7), (7, 8), (8, 9), (9, 10), (10, 9), (11, 8), (12, 7)):
        c.dot(x, y, VOID[3])
    c.save("resonance_crusher_side", BLOCK_DIR)


def resonance_crusher_front():
    """The tuning dial: a scale, a needle, and the crushing chamber behind glass."""
    c = machine_casing()
    c.rect(3, 3, 12, 12, CASING[0])
    c.rect(4, 4, 11, 11, VOID[0])
    # Scale marks across the top of the dial.
    for x in range(4, 12, 2):
        c.dot(x, 5, VOID[2])
    # The needle, leaning to where this material rings.
    for x, y in ((7, 9), (8, 8), (8, 7), (9, 6)):
        c.dot(x, y, VOID[4])
    c.dot(7, 10, NICKEL[3])
    # Ore rattling loose in the bottom of the chamber.
    c.dot(5, 10, NICKEL[2])
    c.dot(10, 10, NICKEL[1])
    c.hline(4, 11, 11, VOID[1])
    c.save("resonance_crusher_front", BLOCK_DIR)


def resonance_crusher_top():
    """The feed throat, with the hammer plate at the bottom of it."""
    c = machine_casing()
    c.rect(3, 3, 12, 12, CASING[0])
    c.rect(4, 4, 11, 11, CASING[1])
    c.rect(5, 5, 10, 10, CASING[0])
    for y in (6, 8, 10):
        c.hline(5, 10, y, NICKEL[1])
    c.hline(5, 10, 5, CASING[3])
    c.save("resonance_crusher_top", BLOCK_DIR)


def resonance_crusher_bottom():
    """The chute the dust falls out of."""
    c = machine_casing()
    c.rect(4, 4, 11, 11, CASING[1])
    c.rect(5, 6, 10, 9, CASING[0])
    c.hline(5, 10, 6, CASING[3])
    for x in (6, 9):
        c.dot(x, 8, NICKEL[2])
    c.save("resonance_crusher_bottom", BLOCK_DIR)


# The heap every dust is poured as; the ramp tells the metals apart.
METAL_DUST_ART = (
    "................",
    "................",
    "................",
    "................",
    "......43........",
    ".....3432.......",
    "....334221......",
    "....3322211.....",
    "...334222211....",
    "...3224222111...",
    "..33222212110...",
    "..324222211110..",
    ".1211211110100..",
    ".1.00000000.0.1.",
    "................",
    "................",
)


def metal_dust(name, ramp):
    """A heap of crushed metal, lit from the upper left.

    The peak sits left of centre and the right shoulder runs out further than the left, because a
    symmetrical mound reads as a triangle rather than as something that was poured. Grains are
    placed by hand instead of scattered by rule: an even sprinkle turns into a visible lattice at
    this size, which is exactly what a powder must not look like.
    """
    c = Canvas()
    c.paint(METAL_DUST_ART, ramp)
    c.save(name)


metal_dust.ART = METAL_DUST_ART


def energy_injector_side():
    """Casing with a coil band: it holds a charge for a network rather than doing work."""
    c = machine_casing()
    c.rect(2, 6, 13, 9, CASING[0])
    for x in range(3, 13, 2):
        c.vline(x, 6, 9, FLUX[2])
        c.vline(x + 1, 6, 9, FLUX[0])
    c.hline(3, 12, 6, FLUX[3])
    c.save("energy_injector_side", BLOCK_DIR)


def energy_injector_front():
    """A broadcast dish: what the pads on a network are actually drawing from."""
    c = machine_casing()
    c.rect(4, 4, 11, 11, CASING[0])
    c.rect(5, 5, 10, 10, FLUX[0])

    dish = [
        "..0000..",
        ".012210.",
        "01233210",
        "01234210",
        "01234210",
        "01233210",
        ".012210.",
        "..0000..",
    ]
    c.paint(dish, FLUX, 4, 4)
    c.dot(7, 7, FLUX[4])
    c.dot(8, 8, FLUX[4])
    c.save("energy_injector_front", BLOCK_DIR)


def energy_injector_top():
    c = machine_casing()
    c.rect(5, 5, 10, 10, CASING[0])
    c.rect(6, 6, 9, 9, FLUX[1])
    c.hline(6, 9, 6, FLUX[3])
    c.dot(7, 7, FLUX[4])
    c.save("energy_injector_top", BLOCK_DIR)


def energy_injector_bottom():
    c = machine_casing()
    c.rect(4, 4, 11, 11, CASING[1])
    c.hline(4, 11, 4, CASING[2])
    for x, y in ((5, 5), (10, 5), (5, 10), (10, 10)):
        c.dot(x, y, CASING[3])
    c.save("energy_injector_bottom", BLOCK_DIR)


def main():
    metal_dust("iron_dust", SILVER)
    metal_dust("copper_dust", COPPER)
    metal_dust("gold_dust", GOLD)

    corrosion_cell_side()
    corrosion_cell_front()
    corrosion_cell_top()
    corrosion_cell_bottom()

    hydrostatic_generator_side()
    hydrostatic_generator_front()
    hydrostatic_generator_top()
    hydrostatic_generator_bottom()

    photovore_side()
    photovore_front()
    photovore_top()
    photovore_bottom()

    impact_dynamo_side()
    impact_dynamo_front()
    impact_dynamo_top()
    impact_dynamo_bottom()

    spawner_siphon_side()
    spawner_siphon_front()
    spawner_siphon_top()
    spawner_siphon_bottom()

    enchantment_combustor_side()
    enchantment_combustor_front()
    enchantment_combustor_top()
    enchantment_combustor_bottom()

    surge_bank_side()
    surge_bank_front()
    surge_bank_top()
    surge_bank_bottom()

    resonance_crusher_side()
    resonance_crusher_front()
    resonance_crusher_top()
    resonance_crusher_bottom()

    crystal_charger_side()
    crystal_charger_front()
    crystal_charger_top()
    crystal_charger_bottom()
    energy_injector_side()
    energy_injector_front()
    energy_injector_top()
    energy_injector_bottom()

    machine_casing_block()
    machine_casing_block(True)
    item_hatch()
    item_hatch(True)
    energy_hatch()
    energy_hatch(True)
    redstone_hatch()
    redstone_hatch(True)
    fluid_hatch()
    fluid_hatch(True)
    geothermal_casing_block()
    machine_casing_panel()
    for index in (1, 2, 3, 4):
        machine_casing_panel_detail(index)
    geothermal_casing_plate()
    geothermal_casing_ring()
    geothermal_casing_ring_corner()
    for mode in ('input', 'output', 'both', 'input_open', 'output_open'):
        hatch_marker(mode)
    tesla_array_front()
    tesla_array_front(True)
    annihilation_furnace_front(False)
    annihilation_furnace_front(True)
    # The Annihilation Furnace's own wall.
    machine_casing_block(False, SCORCH, "extreme_temperature_casing", (HEAT[0], HEAT[2]))
    machine_casing_block(True, SCORCH, "extreme_temperature_casing")
    machine_casing_panel(SCORCH, "extreme_temperature_casing")
    for index in (1, 2, 3, 4):
        machine_casing_panel_detail(index, SCORCH, "extreme_temperature_casing", (HEAT[0], HEAT[2]))
    corium_still()
    corium_flow()
    geothermal_tap_side()
    geothermal_tap_front()
    geothermal_tap_front(True)
    geothermal_tap_top()
    geothermal_tap_bottom()


if __name__ == "__main__":
    main()
