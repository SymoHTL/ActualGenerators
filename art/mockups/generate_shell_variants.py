"""The detail tiles of the shell blocks that had none, and the Heating Coils' glowing tiles:
this script draws them, writes them into the mod's textures and lays the sheet Symo picked them
from. The Refractory Bricks, both Heating Coils, the Tesla coil and the Geothermal Tap's plate are
in the game; the Distillation Tray and the Reactor Glass are drawn on the sheet only, until their
blocks exist. Symo, 2026-12-09: "the new machines look bland no? for all the others we have like
rando mdesigns and stuff"; on the first sheet: "1 everything is fine except the sight hole / 2
everything fine but the hot turns need to groups together / 3 everything but only on the bottom
most layer otherwise the plain one only / 4 everything fine, sensor port low probability / 5 add
then show me as you did now / 6 yes solid"; on the second: "1 all good but still way to many in
the preview you show me / 2 good, maybe also a bit less overall / 3 wdym i dont see it / 4 go";
and on the brighter glow: "now they are too bright go back to the ones sfrom before otherwise
good" (design/refinery-and-reactor.md section 8). The machine casing and the polymer decking
already drew the middle of a formed face from a handful of detail tiles, picked per block by a
hash of its position (ConnectedCasingModel, `variants`); these blocks do the same, with rules
ShellPattern added for them:

- shares: each block's model says how often each of its tiles is picked (the plain tile first),
  so the glass's sensor port can be rare; the casing's 55/17/12/10/6 stays its own;
- hot runs (the Heating Coils): whether a coil glows is a hash of a CELL of two to four blocks
  along its course, so hot coils come in runs; a glowing coil draws its whole face from one of
  four hot tiles, the glow running on to an edge where the next block of the course glows too
  (or where the course turns a corner) and fading out before an edge where it does not;
- lowest course (the Distillation Tray, not built yet): the detail tiles only where the block two
  below is not a tray, which in the Refinery's column is its lowest tray course.

Run from the repo root, after any change to a tile it starts from (the textures it writes start
from the plain tiles other scripts write), then `./gradlew runData`, then this again:

    python art/mockups/generate_shell_variants.py              the textures, check(), the sheet
    python art/mockups/generate_shell_variants.py --selftest   check() on broken input

It writes `<texture>_1` and up for each block's detail tiles and, for a coil, `<coil>_glow`,
`_glow_right_end`, `_glow_left_end` and `_glow_alone`; no other script writes those files.

The sheet (art/mockups/candidates/shell_variants.png) shows each block's tiles at 8x with their
shares, the coils' four hot tiles, and the machines as the game would lay them, today and with
the detail tiles: the Electric Blast Furnace (both coils), the Refinery and the Chemical Reactor
from the front at their largest stop, the Tesla Array's middle tower from the south at stop 5,
and the Geothermal Tap's plate from above at its largest. The middle of every block is picked by
`pick()`, a copy of ShellPattern.middleFor (Mth.murmurHash3Mixer and BlockPos.asLong of 1.21.1,
read in the NeoForge 21.1.249 sources), and which coils glow by `hot()`, a copy of
ShellPattern.glows; the casing in those faces wears its own four detail tiles.

The model draws only the middle twelve pixels of a detail tile (the rim is the block's own), so
a detail tile is the plain tile with something put on it inside that middle. check():
- every ramp the tiles wear is in art/palette.gpl, and every pixel of every tile is on the
  block's own ramps; every tile is opaque, but for a pane, which has no half-clear pixel;
- a detail tile is the plain tile outside its middle ten pixels (columns and rows 3 to 12), so
  what runs across a block's edge reaches the detail as it reaches the plain tile;
- a detail tile shows something (at least six pixels not the plain tile's), and no two tiles of
  a block are the same;
- a block's shares are one a tile, each above nought, and add up to a hundred;
- a hot tile meets its neighbour: its first and last columns are the run's middle tile's where
  the glow runs on past that edge and the plain coil's where it does not, and its top and bottom
  rows are the plain coil's;
- hot coils come in runs: along a course no run is one block long, and between a sixth and two
  fifths of the coils glow;
- on the Refinery's front at every stop, no tray above the lowest tray course wears a detail;
- pick() and hot() are the game's: they give the tile and the glow the game's own lines gave
  at the positions JAVA_PICKS and JAVA_GLOWS list, run in jshell on 2026-12-09 (ShellPatternTests
  pins ShellPattern to the same tables);
- every block in the game has its model as datagen wrote it, picking by the sheet's shares and
  glowing where the sheet's coils glow; and every texture this script writes is on disk as it
  draws it now (a plain tile redrawn by its own script since, and these are stale).

--selftest runs check() on fourteen mutations put in from outside and prints RED only when
check() failed on the assertion meant for it.
"""

import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

import generate_tesla_textures as tesla
from generate_blast_furnace_textures import STEEL
from generate_ebf_candidates import INK, MUTED, REFRACTORY, courses
from generate_ebf_textures import COILS
from generate_item_mockups import CASING, COPPER, HEAT, TRIM
from generate_ore_textures import CONSTANTAN, SALT, palette
from generate_refinery_reactor_candidates import ETHANOL, GLASS, column, vessel

ROOT = Path(__file__).resolve().parents[2]
BLOCKS = ROOT / "src/main/resources/assets/actualgenerators/textures/block"
SHEET = ROOT / "art/mockups/candidates/shell_variants.png"
MODELS = ROOT / "src/generated/resources/assets/actualgenerators/models/block"

TESLA = [tesla.INK, tesla.COPPER_DARK, tesla.COPPER, tesla.COPPER_LIGHT]
SPARK = [tesla.SPARK_DARK, tesla.SPARK]

RAMPS = {"Casing": CASING, "Steel": STEEL, "Copper": COPPER, "Glass": GLASS, "Ethanol": ETHANOL,
         "Heat": HEAT, "Refractory": REFRACTORY, "Trim": TRIM, "Constantan": CONSTANTAN,
         "Tesla": TESLA, "Spark": SPARK, "Salt": SALT}

# One letter a shade for the detail maps, darkest first; '.' keeps the plain tile's pixel, and
# V to Y are the shades of the coil's own wire (copper, or constantan one shade up).
KEY = {}
for letters, ramp in (("01234", CASING), ("abcde", STEEL), ("klmno", COPPER), ("pqrst", GLASS),
                      ("FGHIJ", HEAT), ("ABCDE", REFRACTORY), ("PQRST", TRIM), ("fghi", TESLA),
                      ("uv", SPARK), ("KLMNO", SALT)):
    for letter, colour in zip(letters, ramp):
        KEY[letter] = colour

INNER = range(3, 13)
SHARES = (55, 17, 12, 10, 6)  # the casing's and the deck's shares (ModBlockStateProvider.CASING_SHARES)


def load(name):
    return Image.open(BLOCKS / f"{name}.png").convert("RGBA")


# ---------------------------------------------------------------- the details

def mapped(ox, oy, rows, metal=None):
    """A detail drawn from a map: its top-left corner at (ox, oy) of the tile."""
    def put(base):
        tile = base.copy()
        for y, row in enumerate(rows):
            for x, char in enumerate(row):
                if char == ".":
                    continue
                colour = metal[ord(char) - ord("V")] if char in "VWXY" else KEY[char]
                tile.putpixel((ox + x, oy + y), colour + (255,))
        return tile
    return put


def recoloured(box, change):
    """A detail that shades what is there: `change` maps a pixel's colour (and place) to a new one."""
    x0, y0, x1, y1 = box

    def put(base):
        tile = base.copy()
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                colour = tile.getpixel((x, y))[:3]
                tile.putpixel((x, y), change(colour, x, y) + (255,))
        return tile
    return put


def darkened(ox, oy, rows, ramp):
    """A burn drawn from a map: '+' takes a pixel of `ramp` one shade down, '#' two, and what is
    not on the ramp (a spark) goes to its darkest."""
    def put(base):
        tile = base.copy()
        for y, row in enumerate(rows):
            for x, char in enumerate(row):
                if char == ".":
                    continue
                colour = tile.getpixel((ox + x, oy + y))[:3]
                by = 2 if char == "#" else 1
                shade = ramp[max(ramp.index(colour) - by, 0)] if colour in ramp else ramp[0]
                tile.putpixel((ox + x, oy + y), shade + (255,))
        return tile
    return put


def both(*parts):
    """A detail drawn in steps, each step a detail of the one before."""
    def put(base):
        for part in parts:
            base = part(base)
        return base
    return put


def scorched(colour, x, y):
    """A brick two shades darker, burnt by the furnace behind it."""
    if colour in REFRACTORY:
        return REFRACTORY[max(REFRACTORY.index(colour) - 2, 0)]
    return colour


BRICKS = [
    ("cracked brick", mapped(5, 4, [
        ".AA.....",
        ".EEAA...",
        "...EEAA.",
    ])),
    ("scorched brick", recoloured((5, 4, 12, 6), scorched)),
    ("band tensioner", mapped(5, 6, [
        "ddddddc",
        "decccdb",
        "dcbcbcb",
        "cbbbbba",
    ])),
]


def coil_details(metal):
    return [
        ("clamp", mapped(5, 5, [
            "dddddc",
            "decceb",
            "dccccb",
            "dccccb",
            "decceb",
            "cbbbba",
        ])),
        ("lead", mapped(6, 5, [
            "YYYX",
            "YaXW",
            "YXXW",
            "YXXW",
            "YaXW",
            "XWWV",
        ], metal)),
        ("thermocouple", mapped(7, 3, [
            "..S.",
            "..S.",
            "..S.",
            "3332",
            "3J12",
            "2221",
            "..R.",
            "..R.",
            "..R.",
            "..Q.",
        ])),
    ]


TRAY = [
    ("gauge", mapped(5, 4, [
        ".bbbb.",
        "beeeHb",
        "bee0eb",
        "be0eeb",
        "beeeeb",
        ".bbbb.",
    ])),
    ("handwheel", mapped(5, 3, [
        "..III..",
        ".I.c.H.",
        "I..c..G",
        "IccecbG",
        "H..b..G",
        ".H.b.G.",
        "..GGG..",
    ])),
    ("draw-off nozzle", mapped(5, 4, [
        ".nmml.",
        "nmmmlk",
        "mm00lk",
        "ml00kk",
        "lllkkk",
        ".kkkk.",
    ])),
    ("thermometer", mapped(6, 3, [
        "ddc",
        "dsb",
        "dsb",
        "dHb",
        "dHb",
        "dHb",
        "dHb",
        "dHb",
        "dIb",
        "cbb",
    ])),
]

GLASS_DETAILS = [
    # Glints since 2026-12-23, when the pane became clear: bubbles hung in the air there.
    ("double glint", mapped(4, 4, [
        ".....t",
        "....t.",
        "...t.s",
        "..t.s.",
        ".t.s..",
        "t.s...",
    ])),
    ("graduations", mapped(3, 4, [
        "qqq",
        "...",
        "qq.",
        "...",
        "qqq",
        "...",
        "qq.",
        "...",
        "qqq",
    ])),
    ("short glint", mapped(3, 3, [
        "..s......",
        ".s.......",
        "s........",
        ".........",
        ".........",
        ".........",
        "........t",
        ".......t.",
        "......t..",
        ".....t...",
    ])),
    ("sensor port", mapped(4, 4, [
        ".dddc.",
        "dcbbca",
        "db00ba",
        "db00ba",
        "dcbbca",
        ".aaaa.",
    ])),
]

TESLA_DETAILS = [
    ("standoff", mapped(5, 3, [
        ".CDC..",
        ".EDBf.",
        "CEDBBf",
        ".EDBf.",
        ".EDBf.",
        "CEDBBf",
        ".EDBf.",
        ".EDBf.",
        "CEDBBf",
        ".BBBf.",
    ])),
    ("arc burn", both(darkened(4, 4, [
        "..+##+..",
        ".##++##.",
        "+#+..+#+",
        "##....##",
        "+#+..+#+",
        ".##++##.",
        "..+##+..",
    ], TESLA), mapped(7, 7, ["i"]))),
    ("corona", mapped(4, 3, [
        "......u.",
        "......v.",
        "...v....",
        "..uvu...",
        ".vvtvv..",
        "..uvu...",
        "...v....",
        "........",
        "u.......",
        "v.......",
    ])),
    ("clamp band", mapped(4, 6, [
        "dddddddc",
        "decccceb",
        "dccccccb",
        "cbbbbbba",
    ])),
]

PLATE_DETAILS = [
    ("vent slots", mapped(4, 3, [
        "11111111",
        "FGGGGGGF",
        "33333333",
        "........",
        "11111111",
        "FGGGGGGF",
        "33333333",
        "........",
        "11111111",
        "FGGGGGGF",
    ])),
    ("inspection hatch", mapped(4, 4, [
        ".333333.",
        "34222241",
        "32222221",
        "32200221",
        "32222221",
        "34222241",
        ".111111.",
    ])),
    ("brine pipe", mapped(4, 4, [
        "..cccc..",
        ".cddddb.",
        "cdbaabdb",
        "cdaFFadb",
        "cdaFFadb",
        "cdbaabdb",
        ".bddddb.",
        "..bbbb..",
    ])),
    ("salt crust", mapped(3, 6, [
        "K.NO..NOK.",
        "MLMNONMLML",
        "KLKLMLKLK.",
        ".K..K..K..",
    ])),
]


# ---------------------------------------------------------------- the hot runs

FADE = (0, 0, 0, 1, 1)  # the glow's strength in the columns from an edge it does not run past
RUN_KINDS = (("middle", True, True), ("right end", True, False), ("left end", False, True), ("run of one", False, False))
# The same four as the game names them (ConnectedCasingModel.GLOW_TILES).
GLOW_FILES = (("glow", True, True), ("glow_right_end", True, False), ("glow_left_end", False, True), ("glow_alone", False, False))


def hot_run(metal, plain, reach_min, reach_max, fade=FADE):
    """The coil glowing: every pixel of its wire HEAT two shades up from its own shade, one up
    where the glow fades, none in the columns `fade` says nought for; the glow reaches an edge
    (u-min is the left one) where the run goes on past it. A stronger glow that also lit the
    pale strand and the gap between the windings was tried and sent back (Symo, 2026-12-09:
    "now they are too bright go back to the ones sfrom before otherwise good")."""
    tile = plain.copy()
    for x in range(16):
        left = 2 if reach_min or x >= len(fade) else fade[x]
        right = 2 if reach_max or 15 - x >= len(fade) else fade[15 - x]
        strength = min(left, right)
        for y in range(16):
            colour = tile.getpixel((x, y))[:3]
            if strength and colour in metal:
                tile.putpixel((x, y), HEAT[min(4, metal.index(colour) + strength)] + (255,))
    return tile


# ---------------------------------------------------------------- the blocks

class Block:
    """A shell block: its name, its plain tile (what the model draws where no detail is), the
    ramps it may wear, its details and how often each tile is picked; `metal` for a coil whose
    runs glow, `lowest_every` for a block that wears details only where the block that many
    below is not itself. In the game: `texture` names its detail tiles (`<texture>_1` and up),
    `glow` its glowing ones (`<glow>_glow` and the rest), `model` the formed model datagen writes.
    `clear` for a pane, whose plain tile one sees through."""

    def __init__(self, name, plain, ramps, details, shares=SHARES, metal=None, lowest_every=None, fade=FADE,
                 texture=None, glow=None, model=None, clear=False):
        self.name, self.plain, self.ramps, self.details = name, plain, ramps, details
        self.shares, self.metal, self.lowest_every, self.fade = shares, metal, lowest_every, fade
        self.texture, self.glow, self.model, self.clear = texture, glow, model, clear

    def tiles(self):
        plain = self.plain()
        return [plain] + [draw(plain) for _, draw in self.details]

    def hot_tiles(self):
        """The four hot tiles by which edges the glow reaches: (u-min, u-max) -> tile."""
        if self.metal is None:
            return {}
        plain = self.plain()
        return {(lo, hi): hot_run(self.metal, plain, lo, hi, self.fade) for _, lo, hi in RUN_KINDS}

    def written(self):
        """The textures this block has in the game, by file name, as this script draws them."""
        files = {}
        if self.texture is not None:
            for i, tile in enumerate(self.tiles()[1:], start=1):
                files[f"{self.texture}_{i}"] = tile
        if self.glow is not None:
            hot_tiles = self.hot_tiles()
            for suffix, lo, hi in GLOW_FILES:
                files[f"{self.glow}_{suffix}"] = hot_tiles[(lo, hi)]
        return files

    def but(self, **changes):
        fields = dict(shares=self.shares, metal=self.metal, lowest_every=self.lowest_every, fade=self.fade,
                      texture=self.texture, glow=self.glow, model=self.model, clear=self.clear)
        fields.update(changes)
        return Block(self.name, self.plain, self.ramps, changes.get("details", self.details),
                     **{k: v for k, v in fields.items() if k != "details"})


COIL_RAMPS = ("Refractory", "Casing", "Steel", "Trim", "Heat")
BLOCKS_WITH_DETAILS = [
    Block("Refractory Bricks", lambda: load("refractory_bricks_panel"),
          ("Refractory", "Trim", "Steel", "Heat"), BRICKS, shares=(60, 15, 15, 10),
          texture="refractory_bricks_panel", model="refractory_bricks_formed"),
    Block("Copper Heating Coil", lambda: load("copper_heating_coil_formed"),
          ("Copper",) + COIL_RAMPS, coil_details(COILS["copper"]), shares=(70, 12, 10, 8), metal=COILS["copper"],
          texture="copper_heating_coil_formed", glow="copper_heating_coil", model="copper_heating_coil_formed"),
    Block("Constantan Heating Coil", lambda: load("constantan_heating_coil_formed"),
          ("Constantan",) + COIL_RAMPS, coil_details(COILS["constantan"]), shares=(70, 12, 10, 8),
          metal=COILS["constantan"], texture="constantan_heating_coil_formed", glow="constantan_heating_coil",
          model="constantan_heating_coil_formed"),
    Block("Distillation Tray", lambda: load("distillation_tray_panel"),
          ("Casing", "Glass", "Ethanol", "Trim", "Steel", "Heat", "Copper"), TRAY,
          shares=(40, 15, 15, 15, 15), lowest_every=2,
          texture="distillation_tray_panel", model="distillation_tray_formed"),
    Block("Reactor Glass", lambda: load("reactor_glass_panel"),
          ("Glass", "Steel", "Casing"), GLASS_DETAILS, shares=(55, 18, 13, 12, 2),
          texture="reactor_glass_panel", model="reactor_glass_formed", clear=True),
    Block("Tesla Coil", lambda: load("tesla_coil_formed"),
          ("Tesla", "Spark", "Refractory", "Steel", "Glass"), TESLA_DETAILS, shares=(90, 3, 3, 1, 3),
          texture="tesla_coil_formed", model="tesla_coil_formed"),
    Block("Geothermal Plate", lambda: load("geothermal_casing_plate"),
          ("Casing", "Steel", "Heat", "Salt"), PLATE_DETAILS, shares=(70, 10, 8, 7, 5),
          texture="geothermal_casing_plate", model="geothermal_casing_plate"),
]


# ---------------------------------------------------------------- the game's pick

def mix(value):
    """Mth.murmurHash3Mixer, on 32-bit ints."""
    def signed(v):
        v &= 0xFFFFFFFF
        return v - (1 << 32) if v & 0x80000000 else v
    value = signed(value)
    value ^= (value & 0xFFFFFFFF) >> 16
    value = signed(value * -2048144789)
    value ^= (value & 0xFFFFFFFF) >> 13
    value = signed(value * -1028477387)
    return signed(value ^ ((value & 0xFFFFFFFF) >> 16))


def as_long(x, y, z):
    """BlockPos.asLong: x in 26 bits at 38, z in 26 at 12, y in 12 at 0, as a signed long."""
    packed = ((x & ((1 << 26) - 1)) << 38) | (y & ((1 << 12) - 1)) | ((z & ((1 << 26) - 1)) << 12)
    return packed - (1 << 64) if packed & (1 << 63) else packed


def roll(x, y, z, mixer=mix):
    """ConnectedCasingModel's roll for a position: 0 to 99."""
    packed = as_long(x, y, z)
    folded = (packed ^ ((packed & ((1 << 64) - 1)) >> 32)) & 0xFFFFFFFF
    folded = folded - (1 << 32) if folded & 0x80000000 else folded
    return mixer(folded) % 100


def pick(x, y, z, middles=5, shares=SHARES, mixer=mix):
    """ConnectedCasingModel.middleFor: 0 the plain tile, 1 and up a detail tile."""
    left = roll(x, y, z, mixer)
    tile = 0
    for share in shares:
        left -= share
        if left < 0 or tile == middles - 1:
            return tile
        tile += 1
    return 0


# x, y, z -> the tile the game's own code picked (jshell, 2026-12-09, five middles)
JAVA_PICKS = {(0, 0, 0): 0, (1, 64, -3): 0, (-5, 70, 12): 1, (100, -20, -100): 3,
              (-30000000, 319, 29999999): 2, (7, 8, 9): 0, (3, 65, 0): 3, (12, -64, -7): 1}

# x, y, z -> whether a coil there glows by the game's own lines (jshell, 2026-12-09, the rule of
# ShellPattern.glows); ShellPatternTests.GLOWS is the same table.
JAVA_GLOWS = {(0, 0, 0): True, (1, 64, -3): True, (-5, 70, 12): False, (100, -20, -100): False,
              (-30000000, 319, 29999999): False, (7, 8, 9): True, (3, 65, 0): True, (12, -64, -7): True,
              (-1, 66, 0): False, (-2, 66, 0): False, (-3, 66, 0): False, (4, 67, -1): False,
              (5, 67, -1): False, (-17, 64, -9): False, (250, 90, -251): True, (6, 64, 0): False,
              (2, 71, 0): False, (3, 71, 0): False, (-8, -30, 40): False, (40, 72, -40): False,
              (-12, 64, -7): True, (-9, -50, 0): True, (-11, 64, -7): True, (-10, 64, -7): True}

HOT_SHARE = 30  # of a hundred cells, how many glow (ShellPattern.GLOW_SHARE)
UNITS = (2, 3, 4)  # how many blocks of a course a cell is, by course


def hot(x, y, z, share=HOT_SHARE, units=UNITS, mixer=mix):
    """Whether the coil at this position glows: its course (y) picks a cell length out of
    `units` and an offset, and the cell it falls in along x and z is rolled like a block."""
    course = mixer(y ^ 0x6A09E667)
    unit = units[course % len(units)]
    offset = ((course & 0xFFFFFFFF) >> 8) % unit
    return roll((x + offset) // unit, y, (z + offset) // unit, mixer) < share


# ---------------------------------------------------------------- laying a face

def middle_of(block, rule, side, tall, x, y, z, picker=pick):
    """The tile a special block of `rule` wears at (x, y, z) of the box laid at x 0.., y 64..:
    its pick, or the plain tile where the block `lowest_every` below is the same block."""
    n = block.lowest_every
    if n is not None and y - n >= 0 and rule(side, tall, x, y - n, z) == rule(side, tall, x, y, z):
        return 0
    return picker(x, 64 + y, z, middles=len(block.details) + 1, shares=block.shares)


# ---------------------------------------------------------------- check

def pixels(tile):
    return [tile.getpixel((x, y)) for y in range(16) for x in range(16)]


def column_of(tile, x):
    return [tile.getpixel((x, y)) for y in range(16)]


def check(blocks=None, ramps=None, picker=None, hot_fn=None):
    blocks, ramps, picker, hot_fn = blocks or BLOCKS_WITH_DETAILS, ramps or RAMPS, picker or pick, hot_fn or hot
    in_file = palette({})
    for name, ramp in ramps.items():
        missing = [colour for colour in ramp if colour not in in_file]
        assert not missing, f"the {name} ramp is not in art/palette.gpl: {missing}"

    for block in blocks:
        allowed = {colour for name in block.ramps for colour in ramps[name]}
        tiles = block.tiles()
        plain = tiles[0]
        shares = block.shares
        assert len(shares) == len(tiles) and min(shares) > 0 and sum(shares) == 100, \
            f"{block.name}: the shares {shares} are not one a tile, each above nought, adding up to a hundred"
        hot_tiles = block.hot_tiles()
        labelled = list(zip(["plain"] + [label for label, _ in block.details], tiles))
        labelled += [(f"hot, {label}", hot_tiles[(lo, hi)]) for label, lo, hi in RUN_KINDS if hot_tiles]
        for label, tile in labelled:
            where = f"{block.name}, {label}"
            assert tile.size == (16, 16), f"{where} is not a 16x16 tile"
            assert all(p[3] == 255 or block.clear and p[3] == 0 for p in pixels(tile)), f"{where} has a hole in it"
            stray = {p[:3] for p in pixels(tile) if p[3]} - allowed
            assert not stray, f"{where} wears a colour off its ramps: {sorted(stray)}"
        for (label, _), tile in zip(block.details, tiles[1:]):
            where = f"{block.name}, {label}"
            outside = [(x, y) for y in range(16) for x in range(16)
                       if (x not in INNER or y not in INNER) and tile.getpixel((x, y)) != plain.getpixel((x, y))]
            assert not outside, f"{where} changes the tile outside its middle at {outside[0]}"
            changed = sum(1 for a, b in zip(pixels(tile), pixels(plain)) if a != b)
            assert changed >= 6, f"{where} shows nothing: {changed} pixels not the plain tile's"
        for i in range(len(tiles)):
            for j in range(i + 1, len(tiles)):
                assert pixels(tiles[i]) != pixels(tiles[j]), f"{block.name}: tiles {i} and {j} are the same"
        if hot_tiles:
            through = hot_tiles[(True, True)]
            for label, lo, hi in RUN_KINDS:
                tile = hot_tiles[(lo, hi)]
                for x, reaches in ((0, lo), (15, hi)):
                    meets = through if reaches else plain
                    assert column_of(tile, x) == column_of(meets, x), \
                        f"{block.name}, hot {label}: a seam at column {x}, not the {'run' if reaches else 'plain coil'}'s"
                for y in (0, 15):
                    assert [tile.getpixel((x, y)) for x in range(16)] == [plain.getpixel((x, y)) for x in range(16)], \
                        f"{block.name}, hot {label}: row {y} is not the plain coil's, so the course above or below meets a seam"

    # Hot coils come in runs, along x on a north or south wall and along z on an east or west one.
    glowing = total = 0
    for y in range(-64, 320, 7):
        for line in ([(x, y, 5) for x in range(-60, 61)], [(5, y, z) for z in range(-60, 61)]):
            flags = [hot_fn(*pos) for pos in line]
            glowing += sum(flags)
            total += len(flags)
            run = 0
            for i, flag in enumerate(flags + [False]):
                if flag:
                    run += 1
                    continue
                starts = i - run
                assert run != 1 or starts == 0 or i == len(flags), f"a hot run of one block at {line[starts]}"
                run = 0
    assert total / 6 <= glowing <= total * 2 / 5, f"{glowing} of {total} coils glow, not a sixth to two fifths"

    # The tray wears its details on the Refinery's lowest tray course only, at every stop.
    tray = next((b for b in blocks if b.name == "Distillation Tray"), None)
    if tray is not None:
        for stop in (1, 2, 3):
            side, tall = 2 * stop + 1, 2 * stop + 5
            trays = [(x, y) for x in range(side) for y in range(tall) if column(side, tall, x, y, 0) == "special"]
            lowest = min(y for _, y in trays)
            above = [(x, y) for x, y in trays if y > lowest and middle_of(tray, column, side, tall, x, y, 0, picker) > 0]
            assert not above, f"a tray above the lowest course wears a detail at stop {stop}, {above[0]}"

    for (x, y, z), tile in JAVA_PICKS.items():
        got = picker(x, y, z)
        assert got == tile, f"pick{(x, y, z)} is {got}, not the game's pick {tile}"
    for (x, y, z), lit in JAVA_GLOWS.items():
        assert hot_fn(x, y, z) == lit, f"hot{(x, y, z)} is {not lit}, not the game's glow {lit}"

    # What the game has: the model datagen wrote, and the textures as drawn now.
    for block in blocks:
        if block.model is not None:
            model = json.loads((MODELS / f"{block.model}.json").read_text(encoding="utf-8"))
            assert model.get("shares") == list(block.shares), \
                f"{block.name}: the game's model {block.model} picks by {model.get('shares')}, the sheet by {list(block.shares)}"
            assert bool(model.get("glows")) == (block.glow is not None), \
                f"{block.name}: the game's model {block.model} {'does not glow' if block.glow else 'glows'}"
        for name, tile in block.written().items():
            path = BLOCKS / f"{name}.png"
            assert path.exists() and pixels(load(name)) == pixels(tile), \
                f"{path.name} is not what this script draws now: run it (its plain tile may have been redrawn since)"


def selftest():
    def broken(index, detail):
        blocks = list(BLOCKS_WITH_DETAILS)
        block = blocks[index]
        blocks[index] = block.but(details=[detail] + block.details[1:])
        return blocks

    def changed(index, **changes):
        blocks = list(BLOCKS_WITH_DETAILS)
        blocks[index] = blocks[index].but(**changes)
        return blocks

    def off_ramp(base):
        tile = base.copy()
        tile.putpixel((7, 7), (200, 100, 50, 255))
        return tile

    def half_clear(base):
        tile = base.copy()
        tile.putpixel((7, 7), base.getpixel((7, 7))[:3] + (128,))
        return tile

    cases = [
        ("a detail at the rim", dict(blocks=broken(0, ("x", mapped(2, 7, ["e"])))), "outside its middle"),
        ("a colour off the ramps", dict(blocks=broken(1, ("x", off_ramp))), "off its ramps"),
        ("a detail of nothing", dict(blocks=broken(3, ("x", mapped(5, 5, ["...."])))), "shows nothing"),
        ("two details the same", dict(blocks=broken(4, GLASS_DETAILS[1])), "are the same"),
        ("a hole", dict(blocks=broken(2, ("x", half_clear))), "a hole"),
        ("a Heat shade not in the file", dict(ramps={**RAMPS, "Heat": HEAT[:4] + [(250, 180, 85)]}),
         "not in art/palette.gpl"),
        ("the mixer's first constant changed",
         dict(picker=lambda x, y, z, **kw: pick(x, y, z, mixer=lambda v: mix(v ^ 1), **kw)), "not the game's pick"),
        ("the glass's shares adding up to 101", dict(blocks=changed(4, shares=(55, 18, 13, 12, 3))), "adding up to a hundred"),
        ("a hot tile glowing at an edge it does not run past", dict(blocks=changed(1, fade=(1, 1, 1, 1, 1))), "a seam"),
        ("coils glowing one by one", dict(hot_fn=lambda x, y, z: hot(x, y, z, units=(1,))), "a hot run of one"),
        ("tray details on every course", dict(blocks=changed(3, lowest_every=None)), "above the lowest course"),
        ("the glow's mixer changed", dict(hot_fn=lambda x, y, z: hot(x, y, z, mixer=lambda v: mix(v ^ 1))),
         "not the game's glow"),
        ("the Tesla coil's shares not its model's", dict(blocks=changed(5, shares=(89, 4, 3, 1, 3))), "picks by"),
        ("the Tesla coil's details in another order than on disk",
         dict(blocks=changed(5, details=TESLA_DETAILS[1:] + TESLA_DETAILS[:1])), "not what this script draws"),
    ]
    green = True
    for label, kwargs, expected in cases:
        try:
            check(**kwargs)
        except AssertionError as error:
            ok = expected in str(error)
            print(("RED  " if ok else "WRONG") + f" {label}: {error}")
            green &= ok
        else:
            print(f"GREEN {label}: check() passed broken input")
            green = False
    return green


# ---------------------------------------------------------------- the faces

CASING_FRAME = "machine_casing_formed"
CASING_PANEL = "machine_casing_panel"


def casing_tiles():
    return [load(CASING_PANEL)] + [load(f"{CASING_PANEL}_{i}") for i in range(1, 5)]


def face_tile(frame, panel, middle, joined):
    """A formed face as the model draws it: nine pieces, the middle from `middle`, an edge
    from the block's own frame where nothing formed stands past it, else from its plate, a
    corner from the frame when either of its edges is open. `joined` is (u-min, u-max, v-min,
    v-max): left, right, up and down on a wall, west, east, north and south on a top."""
    tile = Image.new("RGBA", (16, 16))
    bands = [(0, 2), (2, 14), (14, 16)]
    for bu, (u0, u1) in enumerate(bands):
        for bv, (v0, v1) in enumerate(bands):
            along_u = None if bu == 1 else joined[0 if bu == 0 else 1]
            along_v = None if bv == 1 else joined[2 if bv == 0 else 3]
            if along_u is None and along_v is None:
                source = middle
            elif along_u is False or along_v is False:
                source = frame
            else:
                source = panel
            tile.paste(source.crop((u0, v0, u1, v1)), (u0, v0))
    return tile


def machine_face(rule, side, tall, special, detailed, controller=None, columns=None):
    """A face of a machine at a stop, laid at x 0.., y 64.., z 0..-(side-1) as the game lays it:
    `columns` are its (x, z) from left to right as seen from outside, the south face (z = 0) when
    not given. `special` maps the rule's names other than casing to a Block, `detailed` says
    whether they wear their detail tiles and hot runs yet (the casing always wears its own)."""
    columns = columns or [(x, 0) for x in range(side)]
    casing = casing_tiles()
    frame = load(CASING_FRAME)
    image = Image.new("RGBA", (len(columns) * 16, tall * 16))
    for i, (x, z) in enumerate(columns):
        for y in range(tall):
            kind = rule(side, tall, x, y, z)
            joined = (i > 0, i < len(columns) - 1, y < tall - 1, y > 0)
            if kind == "casing":
                tile = face_tile(frame, casing[0], casing[pick(x, 64 + y, z)], joined)
            else:
                block = special[kind]
                tiles = block.tiles()
                if detailed and block.metal is not None and hot(x, 64 + y, z):
                    # The glow runs on past an edge where the course's next coil glows, or where
                    # the course turns the box's corner.
                    def reaches(j):
                        if not 0 <= j < len(columns):
                            return True
                        nx, nz = columns[j]
                        return rule(side, tall, nx, y, nz) == kind and hot(nx, 64 + y, nz)
                    tile = block.hot_tiles()[(reaches(i - 1), reaches(i + 1))]
                else:
                    middle = tiles[middle_of(block, rule, side, tall, x, y, z)] if detailed else tiles[0]
                    tile = face_tile(tiles[0], tiles[0], middle, joined)
            if controller is not None and (x, z, y) == controller[0]:
                tile = face_tile(controller[1], casing[0], controller[1], joined)
            image.paste(tile, (i * 16, (tall - 1 - y) * 16))
    return image


def walls(side):
    """The four walls of a box laid at x 0.., z 0..-(side-1), each from outside, left to right:
    south, east, north, west, as one walks round it."""
    far = -(side - 1)
    return [("south", [(x, 0) for x in range(side)]),
            ("east", [(side - 1, z) for z in range(0, far - 1, -1)]),
            ("north", [(x, far) for x in range(side - 1, -1, -1)]),
            ("west", [(0, z) for z in range(far, 1)])]


def unrolled(rule, side, tall, special, detailed, controller=None):
    """The four walls side by side, a gap between them, so a run round a corner shows."""
    faces = [machine_face(rule, side, tall, special, detailed, controller, columns) for _, columns in walls(side)]
    image = Image.new("RGBA", (sum(f.width for f in faces) + 4 * (len(faces) - 1), tall * 16), BACK)
    x = 0
    for face in faces:
        image.paste(face, (x, 0))
        x += face.width + 4
    return image


def rod_cells(side):
    """TeslaShape.rodCells round (0, 0): a round rod on a square grid."""
    half = side // 2
    limit = (side / 2.0 - 0.2) ** 2
    return {(x, z) for x in range(-half, half + 1) for z in range(-half, half + 1) if x * x + z * z <= limit}


def tesla_tower(detailed, stop=5):
    """The Tesla Array's middle tower from the south at a stop, each column of the picture the
    south face of the front-most coil block: the plinth (TeslaShape: the middle's side plus two,
    a third of its height) and the coil over it, standing on the deck at y 64."""
    coil = BLOCKS_WITH_DETAILS[5]
    tiles = coil.tiles()
    side, height = 2 * stop + 1, 8 * stop
    parts = [(rod_cells(side + 2), height // 3), (rod_cells(side), height)]
    width = side + 2
    tall = sum(h for _, h in parts)
    image = Image.new("RGBA", (width * 16, tall * 16), BACK)
    y = 0
    for cells, h in parts:
        for _ in range(h):
            for x in range(-(width // 2), width // 2 + 1):
                fronts = [z for cx, z in cells if cx == x]
                if not fronts:
                    continue
                z = max(fronts)
                middle = tiles[pick(x, 65 + y, z, middles=len(tiles), shares=coil.shares)] if detailed else tiles[0]
                tile = face_tile(tiles[0], tiles[0], middle, (True, True, True, True))
                image.paste(tile, ((x + width // 2) * 16, (tall - 1 - y) * 16))
            y += 1
    return image


def coil_piece(dx, dz, half):
    """CoilPiece.at."""
    ring = max(abs(dx), abs(dz))
    if ring == 0 or (half - ring) % 2 == 1:
        return "plain"
    if abs(dx) == ring and abs(dz) == ring:
        return ("se" if dz > 0 else "ne") if dx > 0 else ("sw" if dz > 0 else "nw")
    return "ring_x" if abs(dz) == ring else "ring_z"


# How each piece of the ring lays its top texture (ModBlockStateProvider.coil and TopMap, the
# picture north up): nw as drawn, ne mirrored, se turned half round, sw flipped, swap transposed.
LAID = {"nw": None, "ne": Image.FLIP_LEFT_RIGHT, "se": Image.ROTATE_180, "sw": Image.FLIP_TOP_BOTTOM,
        "swap": Image.TRANSPOSE}
PIECES = {"ring_x": ("geothermal_casing_ring", "nw"), "ring_z": ("geothermal_casing_ring", "swap"),
          "se": ("geothermal_casing_ring_corner", "nw"), "ne": ("geothermal_casing_ring_corner", "sw"),
          "nw": ("geothermal_casing_ring_corner", "se"), "sw": ("geothermal_casing_ring_corner", "ne")}


def tap_plate(detailed, side=15):
    """The Geothermal Tap from above, north up, at a plate `side` across (the config's largest is
    15): the plate at y 63, the 3x3 casing cap at y 64. The controller stands in the plate's edge
    and wears the ring's top like the plate beside it, so from above it is not to be told apart."""
    plate = BLOCKS_WITH_DETAILS[6]
    tiles = plate.tiles()
    casing = casing_tiles()
    frame = load(CASING_FRAME)
    half = side // 2
    image = Image.new("RGBA", (side * 16, side * 16))
    for x in range(side):
        for z in range(side):
            dx, dz = x - half, z - half
            if abs(dx) <= 1 and abs(dz) <= 1:
                joined = (dx > -1, dx < 1, dz > -1, dz < 1)
                middle = casing[pick(x, 64, z)]
                tile = face_tile(frame, casing[0], middle, joined)
            else:
                piece = coil_piece(dx, dz, half)
                if piece == "plain":
                    middle = tiles[pick(x, 63, z, middles=len(tiles), shares=plate.shares)] if detailed else tiles[0]
                    tile = face_tile(tiles[0], tiles[0], middle, (True, True, True, True))
                else:
                    name, laid = PIECES[piece]
                    tile = load(name) if LAID[laid] is None else load(name).transpose(LAID[laid])
            image.paste(tile, (x * 16, z * 16))
    return image


# ---------------------------------------------------------------- the sheet

BACK = (40, 40, 46, 255)
MAX_WIDTH = 1800


def write_textures(blocks=None):
    for block in blocks or BLOCKS_WITH_DETAILS:
        for name, tile in block.written().items():
            tile.save(BLOCKS / f"{name}.png")


def main():
    write_textures()
    check()
    bricks, copper, constantan, tray, glass, coil, plate = BLOCKS_WITH_DETAILS
    ebf_front = load("electric_blast_furnace_front_formed")
    machines = [
        ("Electric Blast Furnace, stop 3, copper coils", 4,
         lambda d: machine_face(courses, 7, 9, {"brick": bricks, "coil": copper}, d, ((3, 0, 0), ebf_front))),
        ("Electric Blast Furnace, stop 3, constantan coils", 4,
         lambda d: machine_face(courses, 7, 9, {"brick": bricks, "coil": constantan}, d, ((3, 0, 0), ebf_front))),
        ("Electric Blast Furnace, stop 3, copper: the four walls walked round (south, east, north, west)", 2,
         lambda d: unrolled(courses, 7, 9, {"brick": bricks, "coil": copper}, d, ((3, 0, 0), ebf_front))),
        ("Refinery, stop 3 (controller not drawn yet)", 4,
         lambda d: machine_face(column, 7, 11, {"special": tray}, d)),
        ("Chemical Reactor, stop 3 (controller not drawn yet)", 4,
         lambda d: machine_face(vessel, 7, 7, {"special": glass}, d)),
        ("Tesla Array, stop 5: the middle tower from the south, plinth and coil, the bottom 16 courses", 3,
         lambda d: (lambda t: t.crop((0, t.height - 16 * 16, t.width, t.height)))(tesla_tower(d))),
        ("Tesla Array, stop 5: the whole middle tower", 1, tesla_tower),
        ("Geothermal Tap, a 15-wide plate from above, north up", 3, tap_plate),
    ]
    tile_scale, pad = 8, 16
    sections = []
    for block in BLOCKS_WITH_DETAILS:
        labels = ["plain"] + [f"{i} {label}" for i, (label, _) in enumerate(block.details, start=1)]
        row = [(tile, f"{label} ({share} %)") for tile, label, share in zip(block.tiles(), labels, block.shares)]
        title = block.name
        if block.lowest_every:
            title += ": details on the lowest tray course only"
        sections.append((title, [(t.resize((16 * tile_scale,) * 2, Image.NEAREST), label) for t, label in row]))
        if block.metal is not None:
            hot_tiles = block.hot_tiles()
            sections.append((f"{block.name}: a glowing coil, by where its run goes on ({HOT_SHARE} % of cells glow, "
                             f"a cell 2 to 4 blocks of a course)",
                             [(hot_tiles[(lo, hi)].resize((16 * tile_scale,) * 2, Image.NEAREST), label)
                              for label, lo, hi in RUN_KINDS]))
    for title, scale, draw_face in machines:
        today, detailed = draw_face(False), draw_face(True)
        panels = [(today.resize((today.width * scale, today.height * scale), Image.NEAREST), f"today, {scale}x"),
                  (detailed.resize((detailed.width * scale, detailed.height * scale), Image.NEAREST),
                   f"with the details, {scale}x")]
        if scale > 1:
            panels += [(today, "today, 1x"), (detailed, "with, 1x")]
        sections.append((title, panels))

    def lay(draw):
        y = pad
        width = 0
        for title, panels in sections:
            if draw:
                draw.text((pad, y), title, fill=INK)
            y += 16
            x, line_h = pad, 0
            for image, label in panels:
                if x > pad and x + image.width > MAX_WIDTH:
                    x, y, line_h = pad, y + line_h + 20, 0
                if draw:
                    sheet.paste(image, (x, y))
                    draw.text((x, y + image.height + 2), label, fill=MUTED)
                x += image.width + 16
                width = max(width, x)
                line_h = max(line_h, image.height)
            y += line_h + 30
        return width + pad, y

    width, height = lay(None)
    sheet = Image.new("RGBA", (width, height), BACK)
    lay(ImageDraw.Draw(sheet))
    sheet.save(SHEET)
    print(f"wrote {SHEET.relative_to(ROOT)} ({width} x {height})")


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    main()
