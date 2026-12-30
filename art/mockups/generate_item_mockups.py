"""Generates the 16x16 textures of the first three dusts and Corium's two sprites from the shared
palette, and holds the ramps and the Canvas the other scripts draw with. The technical items and
the Logic Pad are generate_holo_icons.py's; the machines and the walls were first drawn here and
are the three generate_ceramic_*.py's since 2026-12-30.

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
    """The machine shell the blocks were drawn on until 2026-12-30: a bevelled panel with rivets. The
    logo and the older candidate sheets still start from it."""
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


# The Flux Crystals: the cut gem in its chemistry's color, seated in a cup of the
# metal it is made with. Darkest first, like every ramp here.
LEAD_METAL = [(33, 36, 46), (52, 57, 71), (74, 80, 96), (99, 106, 122), (131, 138, 154)]
# The Particle Collider's metal: a teal no other metal here wears.
DARMSTADTIUM = [(14, 44, 48), (24, 78, 84), (44, 122, 126), (92, 172, 170), (172, 224, 214)]
LITHIUM_METAL = [(104, 100, 128), (150, 146, 176), (194, 192, 214), (224, 224, 238), (248, 248, 255)]
LEAD_GEM = [(24, 26, 52), (44, 48, 96), (72, 80, 148), (112, 124, 196), (176, 188, 240)]
NICKEL_GEM = [(10, 58, 40), (18, 100, 64), (36, 150, 92), (86, 204, 132), (176, 244, 196)]
LITHIUM_GEM = [(84, 14, 48), (140, 26, 76), (200, 48, 104), (240, 104, 150), (255, 190, 214)]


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


def main():
    metal_dust("iron_dust", SILVER)
    metal_dust("copper_dust", COPPER)
    metal_dust("gold_dust", GOLD)
    corium_still()
    corium_flow()


if __name__ == "__main__":
    main()
