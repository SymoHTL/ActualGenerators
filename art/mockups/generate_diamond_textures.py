"""Lonsdaleite and the diamonds it is grown out of, the Quark Glue, and the black hole a recipe shows
where others show an item. Run from the repository root:

    python art/mockups/generate_diamond_textures.py                 the textures, after check()
    python art/mockups/generate_diamond_textures.py --selftest      check() seen failing on broken textures
    python art/mockups/generate_diamond_textures.py --sheet <file>  all of them in one picture, and no texture

- A Compressed Diamond is nine cut stones in one frame, a Double Compressed Diamond as many as fit, and in
  a Triple Compressed Diamond they have run into one. Each is darker than the one before.
- Lonsdaleite is diamond whose layers lie in a hexagon: a six-sided crystal with its layers to be seen,
  brown-yellow as the stones out of meteorites are, and never the cut stone of the game. Its block shows
  one such face.
- A nugget is the game's in our color, as every piece is the game already has (generate_ore_textures.py).
- Quark Glue is three quarks, one of each color, that nothing pulls out of their glue.
- The black hole is its shadow, the thin ring of light round it, and the disc that falls in, seen from
  the side: bent up over the shadow and under it.

check() is run before anything is written:
- every color is in art/palette.gpl, or on its ramp where the game's picture was colored;
- a block has no hole; each Compressed Diamond is darker than the one before by a good step, and no two
  have the same pattern;
- the crystal is as wide as it is tall, its outline is closed, and it has more brown in it than blue;
- the shadow of the black hole is as round as it can be and nothing lies on it but the disc.
"""

import sys
from pathlib import Path

from PIL import Image

from generate_ore_textures import check_on_ramp, check_palette, luminance, opaque, palette, recolour, the_games

ROOT = Path(__file__).resolve().parents[2]
TEXTURES = ROOT / "src/main/resources/assets/actualgenerators/textures"
BLOCKS, ITEMS, GUI = (TEXTURES / kind for kind in ("block", "item", "gui"))
SIZE = 16
CLEAR = (0, 0, 0, 0)

# Ramps mirror art/palette.gpl, darkest first.
COMPRESSED = [(10, 58, 74), (18, 98, 116), (34, 146, 160), (92, 206, 206), (206, 252, 246)]
DOUBLE = [(10, 44, 84), (14, 62, 108), (26, 94, 148), (70, 152, 200), (176, 232, 250)]
TRIPLE = [(4, 8, 26), (10, 18, 50), (18, 36, 88), (48, 80, 156), (150, 184, 244)]
LONSDALEITE = [(98, 74, 40), (164, 134, 82), (206, 182, 130), (236, 220, 178), (255, 252, 238)]
# The glue, and its three quarks: red, green and blue, as physicists name them.
GLUE = {"0": (96, 74, 128), "1": (150, 128, 184), "2": (200, 184, 224), "3": (232, 224, 246), "4": (255, 255, 255),
        "r": (196, 40, 44), "R": (255, 112, 96), "g": (34, 138, 62), "G": (120, 226, 120), "b": (38, 78, 200), "B": (124, 170, 255)}
# The hole: nothing, the glow of what falls in, white-hot at the ring.
HOLE = {"k": (0, 0, 0), "1": (86, 36, 4), "2": (188, 82, 12), "3": (255, 140, 28), "4": (255, 200, 108), "5": (255, 246, 220)}

STONES = """
    0000000000000000
    0443304433044330
    0433204332043320
    0332103321033210
    0321103211032110
    0000000000000000
    0443304433044330
    0433204332043320
    0332103321033210
    0321103211032110
    0000000000000000
    0443304433044330
    0433204332043320
    0332103321033210
    0321103211032110
    0000000000000000
"""
MANY = """
    0000000000000000
    0430430430430430
    0310310310310310
    0000000000000000
    0430430430430430
    0310310310310310
    0000000000000000
    0430430430430430
    0310310310310310
    0000000000000000
    0430430430430430
    0310310310310310
    0000000000000000
    0430430430430430
    0310310310310310
    0000000000000000
"""
ONE = """
    0000000000000000
    0433333333333320
    0344444444444210
    0343333333332110
    0343222222212110
    0343244443212110
    0343243332212110
    0343243432212110
    0343243322212110
    0343222222212110
    0343222222212110
    0342111111112110
    0341111111111110
    0321111111111110
    0211111111111110
    0000000000000000
"""

GEM = """
    .......00.......
    .....004300.....
    ...0044433300...
    ..004444333300..
    .04444422333330.
    .03344244233220.
    .03332443322220.
    .03332433312220.
    .03332333212220.
    .03332332212220.
    .03311233111220.
    .01111121111110.
    ..001111111100..
    ...0011111100...
    .....001100.....
    .......00.......
"""
FACE = """
    0000000000000000
    0222222442222210
    0222244334422210
    0224433333344210
    0243333113333410
    0233311221133310
    0233124442213310
    0233124332213310
    0233124322213310
    0233122222213310
    0233311221133210
    0223333113333210
    0112233333322110
    0111122332211110
    0111111221111110
    0000000000000000
"""
QUARKS = """
    ................
    ......0000......
    ....00344200....
    ...0344332210...
    ..033RR3222210..
    ..03RRr32BB210..
    ..03Rrr4BBb210..
    ..022rr4Bbb210..
    ..0222244bb210..
    ..0222GG422110..
    .03222GGg222110.
    .02222Ggg221110.
    0322222gg2211110
    0222201111011110
    .000.0110..0000.
    ......00........
"""
SHADOW = """
    ................
    ......2222......
    ....23333332....
    ...2355555532...
    ..2355kkkk5532..
    ..355kkkkkk553..
    .235kkkkkkkk532.
    .235kkkkkkkk532.
    2345555555555432
    .12344444444321.
    ..355kkkkkk553..
    ..2355kkkk5532..
    ...2355555532...
    ....23333332....
    ......2222......
    ................
"""


def drawn(art, colors):
    """A pixel map in those colors: a ramp's shades by their number, or a letter each."""
    rows = [row.strip() for row in art.strip().splitlines()]
    wrong = [(y, len(row)) for y, row in enumerate(rows) if len(row) != SIZE]
    assert len(rows) == SIZE and not wrong, f"a pixel map of {len(rows)} rows, the wrong ones and their lengths: {wrong}"
    colors = colors if isinstance(colors, dict) else {str(shade): color for shade, color in enumerate(colors)}
    image = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter != ".":
                image.putpixel((x, y), colors[letter] + (255,))
    return image


DIAMONDS = ("compressed_diamond", "double_compressed_diamond", "triple_compressed_diamond")


def everything():
    """name -> (directory, image), all of them."""
    return {
        "compressed_diamond": (BLOCKS, drawn(STONES, COMPRESSED)),
        "double_compressed_diamond": (BLOCKS, drawn(MANY, DOUBLE)),
        "triple_compressed_diamond": (BLOCKS, drawn(ONE, TRIPLE)),
        "lonsdaleite_block": (BLOCKS, drawn(FACE, LONSDALEITE)),
        "lonsdaleite": (ITEMS, drawn(GEM, LONSDALEITE)),
        "lonsdaleite_nugget": (ITEMS, recolour(the_games("iron_nugget", "item"), LONSDALEITE)),
        "quark_glue": (ITEMS, drawn(QUARKS, GLUE)),
        "black_hole": (GUI, drawn(SHADOW, HOLE)),
    }


# ---------------------------------------------------------------- the checks

def brightness(image):
    spots = opaque(image)
    return sum(luminance(image.getpixel(spot)[:3]) for spot in spots) / len(spots)


def pattern(image):
    """Where a picture is brighter than itself on average: the same for one pattern in two colors."""
    even = brightness(image)
    return [luminance(image.getpixel((x, y))[:3]) > even for y in range(SIZE) for x in range(SIZE)]


def check(textures):
    colours = palette({})
    for name, (folder, image) in textures.items():
        assert image.size == (SIZE, SIZE), f"{name}: {image.size}"
        if name.endswith("_nugget"):
            check_on_ramp(name, image, LONSDALEITE)
        else:
            check_palette(name, image, colours)
        assert folder != BLOCKS or len(opaque(image)) == SIZE * SIZE, f"{name}: a hole in a full block"
    diamonds = [textures[name][1] for name in DIAMONDS]
    for name, lighter, darker in zip(DIAMONDS[1:], diamonds, diamonds[1:]):
        assert brightness(darker) < 0.8 * brightness(lighter), f"{name} is no darker than what it is made of"
        apart = sum(a != b for a, b in zip(pattern(lighter), pattern(darker)))
        assert apart > 40, f"{name} has the pattern of what it is made of: {apart} pixels apart"
    gem = textures["lonsdaleite"][1]
    spots = opaque(gem)
    wide, tall = (max(spot[axis] for spot in spots) - min(spot[axis] for spot in spots) + 1 for axis in (0, 1))
    assert abs(wide - tall) <= 2, f"lonsdaleite is {wide} by {tall}"
    rim = [(x, y) for x, y in spots if any((x + dx, y + dy) not in spots for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    light = [spot for spot in rim if gem.getpixel(spot)[:3] not in LONSDALEITE[:1]]
    assert not light, f"lonsdaleite: its outline is open at {light[0]}"
    red, _, blue = (sum(gem.getpixel(spot)[channel] for spot in spots) for channel in range(3))
    assert red > 1.2 * blue, "lonsdaleite is as blue as the game's diamond"
    hole = textures["black_hole"][1]
    black = [spot for spot in opaque(hole) if hole.getpixel(spot)[:3] == HOLE["k"]]
    across, down = (sorted({spot[axis] for spot in black}) for axis in (0, 1))
    assert abs(len(across) - (down[-1] - down[0] + 1)) <= 1, f"the shadow of the black hole is {len(across)} by {down[-1] - down[0] + 1}"
    assert all(hole.getpixel((SIZE - 1 - x, y)) == hole.getpixel((x, y)) for x in range(SIZE) for y in range(SIZE)), "the black hole is not as wide to the left as to the right"


def selftest():
    """Each check on a texture broken on purpose; red only for the reason the case is about."""
    def put(name, spot, color):
        return lambda textures: textures[name][1].putpixel(spot, color)

    def swap(name, image):
        return lambda textures: textures.update({name: (textures[name][0], image(textures))})

    cases = [
        ("a color outside the palette", "not in art/palette.gpl", put("quark_glue", (5, 5), (1, 2, 3, 255))),
        ("a hole in a block", "a hole in a full block", put("lonsdaleite_block", (5, 5), CLEAR)),
        ("a nugget beside its ramp", "off its ramp", put("lonsdaleite_nugget", (8, 8), (255, 0, 255, 255))),
        ("a diamond no darker", "no darker than what it is made of", swap("double_compressed_diamond", lambda textures: textures["compressed_diamond"][1])),
        ("a diamond with the pattern of the one before", "has the pattern of what it is made of",
         swap("double_compressed_diamond", lambda textures: drawn(STONES, TRIPLE))),
        ("a flat crystal", "lonsdaleite is", lambda textures: [textures["lonsdaleite"][1].putpixel((x, y), CLEAR) for x in range(SIZE) for y in range(6)]),
        ("an open outline", "its outline is open", put("lonsdaleite", (1, 6), LONSDALEITE[4] + (255,))),
        ("a blue crystal", "as blue as the game's diamond", swap("lonsdaleite", lambda textures: drawn(GEM, LONSDALEITE[:1] + COMPRESSED[1:]))),
        ("a flat shadow", "the shadow of the black hole is", lambda textures: [textures["black_hole"][1].putpixel((x, y), HOLE["5"] + (255,)) for x in range(SIZE) for y in range(6)]),
        ("a crooked hole", "not as wide to the left", put("black_hole", (0, 8), HOLE["5"] + (255,))),
    ]
    good = True
    for label, because, broken in cases:
        textures = everything()
        broken(textures)
        try:
            check(textures)
        except AssertionError as problem:
            red, why = because in str(problem), str(problem)
        else:
            red, why = False, "passed a broken texture"
        good &= red
        print(("RED  " if red else "GREEN ") + label + ": " + why)
    return good


def sheet(textures, path):
    """Each at 1x and at 8x on the game's slot gray, a block as a wall of three by three as well."""
    cells = [image for _, image in textures.values()]
    out = Image.new("RGBA", (16 + len(cells) * 152, 340), (139, 139, 139, 255))
    for index, (folder, image) in enumerate(textures.values()):
        left = 16 + index * 152
        out.alpha_composite(image, (left, 8))
        out.alpha_composite(image.resize((128, 128), Image.NEAREST), (left, 32))
        if folder == BLOCKS:
            wall = Image.new("RGBA", (48, 48))
            for x in range(3):
                for y in range(3):
                    wall.alpha_composite(image, (16 * x, 16 * y))
            out.alpha_composite(wall.resize((144, 144), Image.NEAREST), (left, 176))
    out.convert("RGB").save(path)


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    everything_drawn = everything()
    if "--sheet" in sys.argv:
        sheet(everything_drawn, sys.argv[sys.argv.index("--sheet") + 1])
        sys.exit()
    check(everything_drawn)
    for texture, (directory, picture) in everything_drawn.items():
        directory.mkdir(parents=True, exist_ok=True)
        picture.save(directory / f"{texture}.png")
    print(f"{len(everything_drawn)} textures written")
