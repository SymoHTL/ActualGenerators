"""Candidate looks for Corium, the melt on the Annihilation Furnace's floor. Symo, 2026-12-15:
"we need a new texture for corium matching its engame vibe". Three looks beside the one shipped,
each at 1x, at 8x, tiled three by three, as the 32x32 flowing sprite, between two Extreme
Temperature Casings as it lies in the furnace, and its glow at its dimmest and brightest (the
pick breathes: eight frames, slow). Run from the repo root:

    python art/mockups/generate_corium_candidates.py

Every look is plates of crust between seams of glow, laid out from a handful of seed points on a
torus, so a tile meets itself on every side by construction; `check()` still counts the jumps
across the seam against the worst column inside the tile, for the day a map is touched by hand.
The pick's maps are printed with `--maps` and pasted into `generate_item_mockups.py`, the one
script that writes the shipped texture.
"""

import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

from generate_item_mockups import Canvas

CANDIDATES = Path("art/mockups/candidates")
CASING = Path("src/main/resources/assets/actualgenerators/textures/block/extreme_temperature_casing_formed.png")
SIZE = 16
FRAMES = 8

# The look shipped until 2026-12-16, kept here by value so the sheet still shows where it came from.
BEFORE = [(30, 14, 10), (58, 26, 16), (128, 40, 20), (228, 122, 44), (250, 200, 96)]
BEFORE_ART = [
    "1100111011100011",
    "1011122111011101",
    "0112331121101110",
    "1123321101110011",
    "1122111011332111",
    "0111100112443211",
    "1101101112332110",
    "1100111011221011",
    "0111011101110111",
    "1122111101011122",
    "1233211011101233",
    "1123321110111122",
    "0112211123211011",
    "1101101233321101",
    "1110011122211011",
    "0110110111101110",
]

# Darkest first: three tones of crust (the third is crust lit by the glow beside it), then the
# glow from its edge to its core.
VOID_MELT = [(14, 8, 24), (30, 16, 46), (62, 26, 92), (128, 44, 168), (232, 112, 240), (255, 236, 255)]
WHITE_HEAT = [(40, 14, 8), (96, 30, 10), (196, 70, 14), (244, 140, 30), (255, 206, 84), (255, 248, 214)]
CHERENKOV = [(4, 8, 14), (12, 20, 32), (10, 48, 84), (16, 112, 176), (70, 208, 248), (220, 252, 255)]
# The two accents of the Annihilation Furnace's front in one melt: a void skin over a heat core.
VOID_HEART = [(20, 8, 30), (58, 20, 80), (150, 36, 120), (240, 110, 40), (255, 200, 84), (255, 248, 220)]

# Seeds on the torus, each with a weight: a heavier seed pushes its neighbours' borders out, so
# the plates come out in different sizes and the seams do not read as a net.
PLATES = [(3.0, 3.0, 1.6), (11.0, 1.5, 0.0), (14.5, 7.5, 0.9), (7.5, 8.0, 0.0), (11.5, 13.0, 1.8), (3.0, 12.5, 0.4)]
CELLS = [(1.0, 2.5, 1.2), (9.0, 1.0, 0.3), (5.5, 8.5, 1.5), (12.0, 9.5, 0.0), (15.5, 11.5, 0.2)]
SHARDS = [(2.5, 4.0, 0.8), (8.0, 2.5, 0.0), (13.5, 4.5, 0.5), (5.5, 9.0, 0.0), (11.0, 9.5, 1.2), (0.5, 11.0, 0.0),
          (4.0, 14.5, 0.6), (10.0, 15.0, 0.0)]


def torus(a, b):
    d = abs(a - b)
    return min(d, SIZE - d)


def signed(a, b):
    """From b to a the short way round the torus."""
    return (a - b + SIZE / 2) % SIZE - SIZE / 2


def borders(x, y, seeds):
    """How far the middle of a pixel is inside its own plate: the weighted distance to the
    second nearest seed less that to the nearest, round the torus. Nought on a border."""
    d = sorted(math.hypot(torus(x + 0.5, sx), torus(y + 0.5, sy)) - w for sx, sy, w in seeds)
    return d[1] - d[0]


def hot(x, y, cx, cy):
    """Where the melt below is hot, 0 to 1: one wide zone round (cx, cy) and a lesser one, both
    whole on the torus. The seams open over it and close away from it."""
    u = 2 * math.pi * (x + 0.5 - cx) / SIZE
    v = 2 * math.pi * (y + 0.5 - cy) / SIZE
    return max(0.0, min(1.0, 0.45 + 0.4 * math.cos(u + 0.9 * math.sin(v)) + 0.3 * math.cos(v - 0.6 * math.sin(u))))


def speck(x, y):
    """A fixed scatter for the crust's darkest tone: no lattice, the same on every run."""
    return (x * 7 + y * 13 + (x * y) % 5) % 6 == 0


def plates(pulse):
    """Wide plates of crust adrift on the melt: the seams glow where it is hot below and close
    to a dim line where it is not."""
    rows = []
    for y in range(SIZE):
        row = ""
        for x in range(SIZE):
            m = borders(x, y, PLATES)
            t = (0.3 + 1.5 * hot(x, y, 9.0, 6.0)) * pulse
            if m < 0.4 * t - 0.12:
                row += "5"
            elif m < 0.8 * t:
                row += "4"
            elif m < 1.35 * t:
                row += "3"
            elif m < 2.3 * t:
                row += "2"
            else:
                row += "0" if speck(x, y) else "1"
        rows.append(row)
    return rows


def cells(pulse):
    """The other way round, as a melt that turns over looks from above: every cell bright in
    its middle where it wells up, a dark skin where two cells meet and sink."""
    rows = []
    for y in range(SIZE):
        row = ""
        for x in range(SIZE):
            m = borders(x, y, CELLS)
            h = hot(x, y, 3.0, 6.0)
            if m < 0.55:
                row += "0" if speck(x, y) else "1"
            elif m < 1.3:
                row += "2"
            elif m < (3.6 - 1.2 * h) / pulse:
                row += "3"
            elif m < (6.4 - 2.6 * h) / pulse:
                row += "4"
            else:
                row += "5"
        rows.append(row)
    return rows


def shards(pulse):
    """Black glass: hair fissures everywhere, wide and bright over the hot zone, their light
    spreading under the glass, a gloss streak on every shard."""
    rows = []
    for y in range(SIZE):
        row = ""
        for x in range(SIZE):
            m = borders(x, y, SHARDS)
            t = max(0.3, 1.6 * hot(x, y, 7.0, 9.0) - 0.2) * pulse
            if m < 0.3 * t - 0.1:
                row += "5"
            elif m < 0.6 * t:
                row += "4"
            elif m < 1.2 * t:
                row += "3"
            elif m < 2.6 * t:
                row += "2"
            else:
                # the streak is measured from the shard's own seed, so it is whole on every
                # shard and on every side of the tile
                sx, sy, _ = min(SHARDS, key=lambda s: math.hypot(torus(x + 0.5, s[0]), torus(y + 0.5, s[1])) - s[2])
                lit = signed(x + 0.5, sx) + signed(y + 0.5, sy)
                row += "1" if -2.6 <= lit < -1.4 else "0"
        rows.append(row)
    return rows


LOOKS = [
    ("A void melt", plates, VOID_MELT),
    ("B white heat", cells, WHITE_HEAT),
    ("C cherenkov", shards, CHERENKOV),
    ("D void heart", cells, VOID_HEART),
]


def pulse_of(frame):
    """A slow breath: the seams at their narrowest on frame 0, widest half way round."""
    return 0.85 + 0.4 * (1 - math.cos(2 * math.pi * frame / FRAMES)) / 2


def tile(art, ramp):
    c = Canvas()
    c.paint(art, ramp)
    return c.img


def flow(art, ramp):
    """The flowing sprite as the shipped one is made: the still tile and its three mirror images."""
    c = Canvas(32)
    c.paint(art, ramp, 0, 0)
    c.paint([row[::-1] for row in art], ramp, 16, 0)
    c.paint(art[::-1], ramp, 0, 16)
    c.paint([row[::-1] for row in art[::-1]], ramp, 16, 16)
    return c.img


def jumps(art, x0, x1, down=False):
    """How many pixels along the line between two columns (or rows) step two ramp places or more."""
    count = 0
    for i in range(SIZE):
        a = int(art[x0][i] if down else art[i][x0])
        b = int(art[x1][i] if down else art[i][x1])
        count += abs(a - b) >= 2
    return count


def check(label, art):
    """The seam is no harder than the hardest line inside the tile, both ways, and no tone is unused."""
    wrong = []
    for down in (False, True):
        inside = max(jumps(art, i, i + 1, down) for i in range(SIZE - 1))
        seam = jumps(art, SIZE - 1, 0, down)
        if seam > inside:
            wrong.append(f"{label}: {seam} hard steps across the {'top' if down else 'side'} seam, {inside} at most inside")
    used = set("".join(art))
    if used != set("012345"):
        wrong.append(f"{label}: uses the tones {sorted(used)}, not all six")
    glow = sum(ch in "45" for row in art for ch in row)
    if not 16 <= glow <= 190:
        wrong.append(f"{label}: {glow} glowing pixels of 256")
    return wrong


def main():
    wrong = []
    scale = 8
    casing = Image.open(CASING).convert("RGBA")
    columns = [("before", None, BEFORE)] + LOOKS
    width = 16 * scale + 16 * 3 * 4 + 32 * 4 + 5 * 16 * 4 + 2 * 16 * scale + 140
    row_height = 16 * scale * 2 - 40
    image = Image.new("RGBA", (width, 30 + row_height * len(columns)), (60, 60, 66, 255))
    draw = ImageDraw.Draw(image)
    for x, text in ((20, "1x and 8x"), (190, "tiled 3x3"), (400, "flowing"), (550, "in the furnace"),
                    (890, "dimmest"), (1030, "brightest")):
        draw.text((x, 6), text, fill=(200, 200, 200, 255))
    for i, (label, look, ramp) in enumerate(columns):
        y = 30 + i * row_height
        frames = [BEFORE_ART] * FRAMES if look is None else [look(pulse_of(f)) for f in range(FRAMES)]
        art = frames[FRAMES // 4]
        if look is not None:
            for f, frame in enumerate(frames):
                wrong += check(f"{label} frame {f}", frame)
        still = tile(art, ramp)
        draw.text((20, y), label, fill=(240, 240, 240, 255))
        image.paste(still, (130, y), still)
        image.paste(still.resize((16 * scale, 16 * scale), Image.NEAREST), (20, y + 20))
        wall = Image.new("RGBA", (48, 48))
        for tx in range(3):
            for ty in range(3):
                wall.paste(still, (tx * 16, ty * 16))
        image.paste(wall.resize((48 * 4, 48 * 4), Image.NEAREST), (190, y + 20))
        image.paste(flow(art, ramp).resize((32 * 4, 32 * 4), Image.NEAREST), (400, y + 20))
        floor = Image.new("RGBA", (80, 32))
        for tx in range(5):
            floor.paste(casing, (tx * 16, 0))
            floor.paste(casing if tx in (0, 4) else still, (tx * 16, 16))
        image.paste(floor.resize((80 * 4, 32 * 4), Image.NEAREST), (550, y + 20))
        for x, f in ((890, 0), (1030, FRAMES // 2)):
            image.paste(tile(frames[f], ramp).resize((16 * scale, 16 * scale), Image.NEAREST), (x, y + 20))
        if look is not None:
            still.save(CANDIDATES / f"corium_{label[0].lower()}.png")
            if "--maps" in sys.argv:
                print(label)
                for f, frame in enumerate(frames):
                    print(f"  frame {f}")
                    for row in frame:
                        print(f'    "{row}",')
    if wrong:
        sys.exit("\n".join(wrong))
    out = CANDIDATES / "corium.png"
    image.save(out)
    print(f"wrote {out} {image.size}")


if __name__ == "__main__":
    main()
