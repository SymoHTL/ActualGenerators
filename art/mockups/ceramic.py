"""White ceramic, the look of every block since 2026-12-30, and what the three scripts that draw it
share: the colors, a light that is on and one that is off, how a block becomes one or two pictures,
and the checks that hold for all of them. It draws and writes nothing by itself: the machines are
generate_ceramic_machines.py's, the hatches, the Crate and the Flux Rack generate_ceramic_hatches.py's,
the walls and the controllers generate_ceramic_walls.py's.

The rules of the drawing:
1. A shell is cool white ceramic: a lit edge up and left, a blue shade down and right, its corners
   rounded over graphite.
2. Graphite carries: it shows in the seams and round every opening. A machine stands on a graphite
   foot; a loose part of a multiblock has graphite nodes at its corners instead.
3. A machine works behind black glass, and the shape of the glass and of what is in it is the machine.
4. Color is light: it is behind glass or in a lamp, in the machine's own color, and it burns only
   while the machine works.

So a block is up to two files. `<name>.png` is the block at rest, its lights off: their color is still
there, darker and grayer. `<name>_glow.png` holds the pixels that shine while its machine works, in
their burning colors, and is clear everywhere else; the game lays it over the first at full
brightness, and only then. What never shines has no second file.

Every color is in art/palette.gpl, but for the ones mixed here out of two of them: a light that is
off (`light`) and a wire that cools towards its end (generate_ceramic_walls.py).
"""

import sys
from pathlib import Path

from PIL import Image

from generate_ore_textures import palette
from holo_glass import LIGHTS

ROOT = Path(__file__).resolve().parents[2]
BLOCKS = ROOT / "src/main/resources/assets/actualgenerators/textures/block"
SIZE = 16
EDGE = 2  # how many pixels of a formed face are its edge (ShellFace.RIM)
CLEAR = (0, 0, 0, 0)
DOTS = [(x, y) for y in range(SIZE) for x in range(SIZE)]
AROUND = [(x, y) for x, y in DOTS if min(x, y) < EDGE or max(x, y) >= SIZE - EDGE]

# One letter a color, the same in every pixel map.
BASE = {
    # Ceramic, light to dark: a cold white whose shades go to blue, so that they are shade and never dirt.
    "5": (250, 253, 255), "4": (228, 235, 246), "3": (195, 206, 224), "2": (157, 169, 192), "1": (112, 124, 150),
    # Graphite, dark to light.
    "a": (12, 15, 22), "b": (25, 30, 40), "c": (43, 50, 64), "d": (69, 79, 98), "e": (108, 121, 144),
    # Black glass: deep, body, sheen.
    "k": (8, 11, 19), "K": (17, 24, 38), "j": (38, 52, 76),
    # The steel of tools and rods, dark to light.
    "s": (62, 72, 88), "t": (116, 129, 149), "u": (174, 187, 204), "U": (236, 242, 248),
}

# A light's five steps: the glass it is in, three of its own color, white-hot. The first ones are the
# item icons' too (holo_glass.py), and so is each Flux Crystal's: in the rack it has the item's color.
RAMPS = {
    **{hue: LIGHTS[hue] for hue in ("violet", "cyan", "teal", "heat", "pink", "lead", "nickel", "silver", "lithium", "darmstadtium")},
    "indigo": ((30, 24, 96), (66, 58, 196), (104, 104, 250), (176, 182, 255), (246, 246, 255)),
    "ion": ((26, 28, 104), (64, 82, 222), (118, 142, 255), (190, 208, 255), (249, 251, 255)),
    "arc": ((16, 30, 96), (36, 80, 190), (92, 172, 255), (188, 228, 255), (250, 253, 255)),
    "storm": ((14, 40, 112), (36, 98, 226), (96, 170, 255), (188, 224, 255), (250, 253, 255)),
    "water": ((8, 28, 84), (18, 66, 164), (52, 132, 250), (138, 192, 255), (238, 247, 255)),
    "still water": ((12, 40, 96), (28, 92, 190), (74, 150, 238), (164, 208, 255), (242, 250, 255)),
    "sea": ((6, 56, 82), (12, 122, 164), (34, 192, 236), (146, 234, 255), (240, 253, 255)),
    "soul": ((8, 54, 62), (22, 124, 130), (84, 220, 208), (184, 255, 240), (244, 255, 252)),
    "green": ((10, 58, 30), (30, 130, 64), (84, 212, 112), (178, 248, 178), (246, 255, 240)),
    "leaf": ((10, 56, 24), (28, 128, 50), (74, 206, 84), (176, 248, 160), (246, 255, 236)),
    "lime": ((44, 63, 6), (106, 148, 20), (174, 221, 58), (226, 250, 150), (251, 255, 232)),
    "yellow": ((78, 64, 6), (182, 148, 10), (252, 218, 36), (255, 242, 138), (255, 254, 230)),
    "gold": ((86, 54, 8), (170, 112, 24), (236, 178, 60), (255, 222, 130), (255, 250, 226)),
    "amber": ((84, 48, 10), (178, 110, 24), (246, 184, 70), (255, 226, 150), (255, 250, 236)),
    "ochre": ((78, 48, 14), (166, 108, 34), (230, 168, 72), (252, 216, 142), (255, 248, 228)),
    "orange": ((86, 36, 4), (188, 82, 12), (255, 140, 28), (255, 200, 108), (255, 246, 220)),
    # Hotter than heat: the second furnace coil's.
    "white heat": ((120, 52, 14), (232, 122, 38), (255, 190, 88), (255, 236, 178), (255, 253, 240)),
    "magma": ((86, 18, 10), (188, 48, 20), (246, 104, 40), (255, 184, 88), (255, 244, 210)),
    "redstone": ((70, 8, 10), (150, 18, 20), (228, 44, 34), (255, 128, 104), (255, 232, 222)),
    "coral": ((78, 16, 20), (172, 40, 44), (246, 92, 82), (255, 160, 144), (255, 236, 228)),
    "rose": ((84, 12, 44), (184, 34, 92), (244, 84, 146), (255, 172, 206), (255, 244, 249)),
}

# Copper C D E and its verdigris V W X.
COPPER = {"C": (240, 176, 120), "D": (208, 122, 68), "E": (150, 76, 42), "V": (140, 214, 184), "W": (78, 164, 132), "X": (40, 104, 86)}


# ---------------------------------------------------------------- drawing

def pixel_map(rows):
    """Sixteen rows of sixteen letters, or the script stops here and says which row is not."""
    wrong = [(y, len(row)) for y, row in enumerate(rows) if len(row) != SIZE]
    assert len(rows) == SIZE and not wrong, f"a pixel map of {len(rows)} rows, the wrong ones and their lengths: {wrong}"
    return rows


def columns(text):
    """Pixel maps written side by side with a space between them: the rows of each."""
    return [list(rows) for rows in zip(*(line.split() for line in text.strip().splitlines()), strict=True)]


NOTHING = pixel_map(["." * SIZE] * SIZE)

# A loose hatch or controller: graphite nodes at the corners of one clean plate.
HATCH = pixel_map([
    "ccd5555555555dcc",
    "ce444444444444ec",
    "d44444444444443d",
    "5444444444444443",
    "5444444444444443",
    "5444444444444443",
    "5444444444444443",
    "5444444444444443",
    "5444444444444443",
    "5444444444444443",
    "5444444444444443",
    "5444444444444443",
    "4444444444444443",
    "d44444444444443d",
    "ce333333333333ec",
    "ccd2222222222dcc",
])


def lay(under, over, x0=0, y0=0):
    """A smaller map on a bigger one; '.' leaves what is there."""
    rows = [list(row) for row in under]
    for y, row in enumerate(over):
        for x, letter in enumerate(row):
            if letter != ".":
                rows[y0 + y][x0 + x] = letter
    return ["".join(row) for row in rows]


def paint(rows, colors=None, on=None):
    """A pixel map on a copy of a picture, or on nothing; '.' leaves what is there."""
    image = on.copy() if on is not None else Image.new("RGBA", (SIZE, SIZE), CLEAR)
    known = {**BASE, **(colors or {})}
    for y, row in enumerate(pixel_map(rows)):
        for x, letter in enumerate(row):
            if letter != ".":
                image.putpixel((x, y), known[letter] + (255,))
    return image


def mix(color, other, part):
    """`part` of the way from one color to another."""
    return tuple(round(a * (1 - part) + b * part) for a, b in zip(color, other))


def light(hue, work):
    """v w x y z, a light's five steps: burning, or off, each a step and a half darker and grayer."""
    if work:
        return dict(zip("vwxyz", RAMPS[hue]))
    deep, low, body, _, _ = RAMPS[hue]
    glass = BASE["K"]
    return {"v": mix(deep, glass, 0.45), "w": mix(deep, glass, 0.10), "x": mix(low, glass, 0.35),
            "y": mix(low, glass, 0.08), "z": mix(body, glass, 0.18)}


def lights(work, first=None, second=None):
    """The letters of up to two lights in one picture: v w x y z the first, 0 6 7 8 9 the second.
    v and 0 are tinted glass here and the same at rest and at work."""
    colors = {}
    for letters, hue in (("vwxyz", first), ("06789", second)):
        if hue:
            steps = {**light(hue, work), "v": RAMPS[hue][0]}
            colors.update((letter, steps[step]) for letter, step in zip(letters, "vwxyz"))
    return colors


def twice(rows, hues=(), stuff=None, on=None):
    """A pixel map at rest and at work; `stuff` holds the colors that are no light."""
    return [paint(rows, {**lights(work, *hues), **(stuff or {})}, on) for work in (False, True)]


def shining(rest, work):
    """The light alone: the pixels that are another color at work than at rest."""
    image = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    for dot in DOTS:
        if rest.getpixel(dot) != work.getpixel(dot):
            image.putpixel(dot, work.getpixel(dot))
    return image


def apart(one, other):
    """How many pixels of two pictures are not the same."""
    return sum(one.getpixel(spot) != other.getpixel(spot) for spot in DOTS)


def add(textures, name, rest, work=None):
    """A block's picture, and its light if anything on it shines."""
    textures[name] = rest
    glow = shining(rest, work or rest)
    if glow.getbbox():
        textures[f"{name}_glow"] = glow


def at_work(textures, name):
    """A block as it is seen while its machine works."""
    image = textures[name].copy()
    if f"{name}_glow" in textures:
        image.alpha_composite(textures[f"{name}_glow"])
    return image


def joined(own, plate, left, right, up, down):
    """One face as the game cuts it (ShellFace): the middle is the block's own, an edge is the plate's
    where the wall goes on, and where a rim runs on past the block's corner it is cut from further
    along itself: half a block along the top and the foot, two pixels up a side."""
    image = own.copy()
    end = SIZE - EDGE
    for on, box in ((up, (EDGE, 0, end, EDGE)), (down, (EDGE, end, end, SIZE)), (left, (0, EDGE, EDGE, end)), (right, (end, EDGE, SIZE, end))):
        if on:
            image.paste(plate.crop(box), box)
    for on_v, on_u, x, y in ((up, left, 0, 0), (up, right, end, 0), (down, left, 0, end), (down, right, end, end)):
        source, u, v = own, x, y
        if on_v and on_u:
            source = plate
        elif on_u:
            u += SIZE // 2 if x == 0 else -SIZE // 2
        elif on_v:
            v += EDGE if y == 0 else -EDGE
        image.paste(source.crop((u, v, u + EDGE, v + EDGE)), (x, y))
    return image


# ---------------------------------------------------------------- the checks every script runs

def check_colors(stuffs):
    """Every color drawn with is in art/palette.gpl: this file's own, and `stuffs`, name -> its letters."""
    known = palette({})
    own = {**{name: dict(zip("vwxyz", ramp)) for name, ramp in RAMPS.items()}, "ceramic, graphite, glass and steel": BASE, "copper": COPPER}
    for name, letters in {**own, **stuffs}.items():
        colors = letters.values()
        missing = [color for color in colors if color not in known]
        assert not missing, f"{name}: {missing[0]} is not in art/palette.gpl"


def check_pictures(textures, see_through=lambda name: False):
    """Every picture is 16x16 without a half-clear pixel, a block nobody looks through has no hole, and
    a light lies on the block it belongs to and shows something."""
    for name, image in textures.items():
        assert image.size == (SIZE, SIZE), f"{name} is {image.width}x{image.height}, not 16x16"
        solid = {dot: image.getpixel(dot)[3] for dot in DOTS}
        half = [dot for dot, alpha in solid.items() if alpha not in (0, 255)]
        assert not half, f"{name}: a half-clear pixel at {half[0]}"
        if name.endswith("_glow"):
            rest = textures.get(name.removesuffix("_glow"))
            assert rest is not None, f"{name} is the light of no block"
            assert any(solid.values()), f"{name}: a light that shows nothing"
            outside = [dot for dot in DOTS if solid[dot] and not rest.getpixel(dot)[3]]
            assert not outside, f"{name} shines where its block has no pixel, at {outside[0]}"
        elif not see_through(name):
            holes = [dot for dot in DOTS if not solid[dot]]
            assert not holes, f"{name}: a hole in a block at {holes[0]}"


def a_line_a_block(image, rows):
    """The measure of ConnectedTextureTests.hasALineABlock: a line right across a plate in the quarter
    next to its edge that is not there half a block further on as well."""
    lines = set()
    for at in range(SIZE):
        here = [image.getpixel((n, at) if rows else (at, n)) for n in range(SIZE)]
        before = [image.getpixel((n, at - 1 & 15) if rows else (at - 1 & 15, n)) for n in range(SIZE)]
        if sum(a != b for a, b in zip(here, before)) >= 12 and max(map(here.count, here)) >= 12:
            lines.add(at)
    return any((at < 4 or at >= 12) and (at + 8) % SIZE not in lines for at in lines)


SOFT = 50  # two shades this close, their three channels together, show no edge


def check_runs_on(name, plate, own=None, upwards=True):
    """A wall three blocks by three, laid as the game lays it, does not show where its blocks end: what
    changes color across the border of two blocks changes the same way somewhere inside a block, in the
    plate or, where `own` gives the wall an edge, along that edge."""
    ways = (("sideways", True), ("upwards", False)) if upwards else (("sideways", True),)
    wall = Image.new("RGBA", (3 * SIZE, 3 * SIZE), CLEAR)
    for x in range(3):
        for y in range(3):
            tile = joined(own, plate, x > 0, x < 2, y > 0, y < 2) if own else plate
            wall.paste(tile, (x * SIZE, y * SIZE))

    def beside(image, across):
        for x in range(image.width):
            for y in range(image.height):
                before = (x - 1, y) if across else (x, y - 1)
                if min(before) >= 0:
                    yield (x, y), (image.getpixel(before), image.getpixel((x, y)))

    for way, across in ways:
        assert not a_line_a_block(plate, not across), f"{name}: a line {'up every block' if across else 'across every course'}"
        inside = {pair for image in (plate, own or plate) for _, pair in beside(image, across)}
        for dot, (one, other) in beside(wall, across):
            if dot[0 if across else 1] % SIZE == 0 and sum(abs(a - b) for a, b in zip(one, other)) > SOFT:
                assert (one, other) in inside, f"{name} does not run on {way}: {one[:3]} meets {other[:3]} at {dot}"


# ---------------------------------------------------------------- running a script

def dot(name, x, y, color):
    """A change for `selftest`: one pixel of one picture, by a letter of BASE or a color of its own."""
    def change(textures):
        textures[name].putpixel((x, y), BASE[color] + (255,) if color in BASE else color)
    return change


def swap(name, make):
    """A change for `selftest`: another picture in this one's place, made out of all of them."""
    def change(textures):
        textures[name] = make(textures)
    return change


def selftest(everything, check, cases):
    """Every check on pictures broken on purpose, red for the reason the case is about. A case is what
    is broken, what check() has to say, and the change, which may hand check() another argument as well."""
    good = True
    for label, meant, change in [("the textures as they are", None, lambda textures: None), *cases]:
        textures = everything()
        more = change(textures) or {}
        try:
            check(textures, **more)
            said = None
        except AssertionError as error:
            said = str(error)
        right = said is None if meant is None else said is not None and meant in said
        good &= right
        print(f"{'GREEN' if said is None else 'RED  '} {label}{'' if said is None else ': ' + said}{'' if right else '  <-- WRONG'}")
    return good


def sheet(textures, file, across=20, scale=4):
    """Every picture at rest and under it the same at work, to be read, never a file of the repository."""
    names = [name for name in textures if not name.endswith("_glow")]
    cell = SIZE + 2
    page = Image.new("RGBA", (across * cell, -(-len(names) // across) * 2 * cell), (40, 40, 46, 255))
    for n, name in enumerate(names):
        for work, image in enumerate((textures[name], at_work(textures, name))):
            page.alpha_composite(image, (n % across * cell + 1, (n // across * 2 + work) * cell + 1))
    page.resize((page.width * scale, page.height * scale), Image.NEAREST).convert("RGB").save(file)


def write(textures):
    """The pictures into the mod's textures; a light that went out takes its file along."""
    for name, image in textures.items():
        image.save(BLOCKS / f"{name}.png")
        if f"{name}_glow" not in textures:
            (BLOCKS / f"{name}_glow.png").unlink(missing_ok=True)


def run(everything, check, cases):
    """What each of the three scripts does: `--selftest`, `--sheet <file>`, or check() and the textures."""
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest(everything, check, cases) else 1)
    textures = everything()
    check(textures)
    if "--sheet" in sys.argv:
        sheet(textures, sys.argv[sys.argv.index("--sheet") + 1])
        return
    write(textures)
    print(f"checked and wrote {len(textures)} textures")
