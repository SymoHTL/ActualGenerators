"""The holo glass style of every technical item icon: the part that works is colored glass with a bright edge,
held in dark metal; a module is a hologram over a projector. The colors, the letters a
pixel map is written in, and what an icon is measured with. It writes nothing; generate_holo_icons.py does.

A map is sixteen rows of sixteen letters, '.' is clear:
  0 to 6   the metal, dark to light
  a to e   the light, deep to white-hot; x is a glass line a shade deeper than b, what makes a hologram look scanned
  p to t   a second light, or a tool's leather grip;  H i h copper, dark to light;  m the gunmetal's dark rim
  G n      a green yes and a red no"""

import math

from PIL import Image

SIZE = 16
CLEAR = (0, 0, 0, 0)
VANILLA, DARK = (0x8B, 0x8B, 0x8B), (0x12, 0x15, 0x1A)  # the two slots an icon lies in: the game's and our windows'


def ramp(text):
    return [tuple(int(shade[i:i + 2], 16) for i in (0, 2, 4)) for shade in text.split()]


LIGHTS = {
    "cyan": ramp("0D3A52 1B7FAE 4FC3F0 9BE4FF F2FCFF"),
    "blue": ramp("0B2560 1F55BE 4A90F2 A6CEFF F2F8FF"),
    "white": ramp("33404F 8493A5 C9D6E2 EDF3F8 FFFFFF"),
    "steel": ramp("2A3442 55657A 93A5BA D5E0EC FFFFFF"),
    "teal": ramp("0A3F3A 17857A 35CDB8 97F5E4 F0FFFC"),
    "green": ramp("0C3F1E 1F8A42 4FCB6B A4F3AE F1FFF0"),
    "lime": ramp("2C3F06 6A9414 AEDD3A E8FCA8 FBFFE8"),
    "yellow": ramp("4F3604 B07A10 F5C638 FFE88A FFFBE6"),
    "orange": ramp("4A200C A5521E F08A3C FFC07A FFF3DC"),
    "heat": ramp("4A1608 B23A12 F2702A FFB35C FFF1D0"),
    "magnet": ramp("4A140C A8321A EC5A34 FF9E78 FFE9DC"),
    "red": ramp("4A0F12 A3262A E8504C FF9A8C FFE9E3"),
    "pink": ramp("520C3C B02A86 EC62C0 FFB4E6 FFF2FB"),
    "violet": ramp("2F1A5E 6A44C4 A583F5 D6C4FF FAF6FF"),
    "purple": ramp("35125C 7A33BE B974F5 DFB8FF FBF3FF"),
    # The five Flux Crystals, a step of brightness between any two: they share one shape, and not everyone sees the colours.
    "lead": ramp("20265A 4C57B8 8896F2 C4CFFF F4F6FF"),
    "nickel": ramp("0A3A28 22905A 52C880 AEF2C2 F2FFF4"),
    "silver": ramp("54300A D08C28 F8C258 FFEAB2 FFFAEC"),
    "lithium": ramp("4A0C2A B02459 E0508A FFA2C6 FFF4F8"),
    "darmstadtium": ramp("260C52 5A1FA6 9A45E6 BE84FF FBF3FF"),
    # The stone, not the gem: as `generate_diamond_textures.py` has it.
    "lonsdaleite": ramp("624A28 A48652 CEB682 ECDCB2 FFFCEE"),
    # The five tiers.
    "iron": ramp("3A3F48 7C858F B9C2CB E3E9EE FFFFFF"),
    "gold": ramp("5C400A 8C6614 E0A82A FFD968 FFF6CC"),
    "diamond": ramp("0B4A50 1A8C92 3FD6D2 97F7EE F2FFFE"),
    "netherite": ramp("1F1A1D 40363B 6E5E65 AA979E F4ECEF"),
    "ultimate": ramp("28064E 6A1CB4 A244F2 D594FF FAEEFF"),
    # Glass with no light in it: a tool without its crystal.
    "out": ramp("10151C 232D3A 3F4C5E 66778D 93A4B8"),
}
METALS = {
    "housing": ramp("0A0D12 1E2530 3A4555 6C7C92 8E9DB0 E6EDF4"),
    "plate": ramp("0B0E13 1C232D 333E4C 5A697E 8E9DB0 F0F5FA FFFFFF"),
    "gunmetal": ramp("0B0E13 1C232D 333E4C 55647A 8797AD F0F5FA"),
    # A crystal's foot: in deep shade, because a stack's white number stands on it.
    "ceramic": ramp("1E2530 3A4454 8390A2 414956 4F5662 5B606B"),
}
COPPER = ramp("5C2D1C C9753F F0AE74")
GRIP = ramp("5C2D1C 8A4729 B8693D D88F5C F3BE8E")
RIM = ramp("2F3846")[0]
YES, NO = ramp("A4F3AE E8504C")


def between(first, second, share):
    """`share` hundredths of the way from one colour to the other."""
    return tuple((p * (100 - share) + q * share) // 100 for p, q in zip(first, second))


def table(metal, light, second=None):
    """The colour of each letter."""
    letters = {str(i): shade for i, shade in enumerate(METALS[metal])}
    letters.update(zip("abcde", LIGHTS[light]))
    letters.update(zip("pqrst", LIGHTS[second] if second else GRIP))
    if metal == "housing":
        # Glass is deeper than a lamp, so that its bright edge stands off it and the whole off a light slot.
        letters["b"] = between(letters["b"], letters["a"], 20)
        letters["q"] = between(letters["q"], letters["p"], 40)
    letters["x"] = between(letters["b"], letters["a"], 40)
    return {**letters, "m": RIM, "G": YES, "n": NO, **dict(zip("Hih", COPPER))}


def painted(rows, letters):
    image = Image.new("RGBA", (len(rows[0]), len(rows)), CLEAR)
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter != ".":
                image.putpixel((x, y), letters[letter] + (255,))
    return image


# ---------------------------------------------------------------- what an icon is measured with

def pixels(image):
    """Where a pixel is and what it is, clear ones too."""
    return {(x, y): image.getpixel((x, y)) for y in range(image.height) for x in range(image.width)}


def seen(image):
    return {at for at, colour in pixels(image).items() if colour[3]}


def luminance(colour):
    parts = [v / 255 / 12.92 if v <= 10 else ((v / 255 + .055) / 1.055) ** 2.4 for v in colour[:3]]
    return .2126 * parts[0] + .7152 * parts[1] + .0722 * parts[2]


def lightness(colour):
    """How light a colour looks, 0 to 100 (CIE L*)."""
    y = luminance(colour)
    return 116 * y ** (1 / 3) - 16 if y > .008856 else 903.3 * y


def contrast(first, second):
    a, b = luminance(first), luminance(second)
    return (max(a, b) + .05) / (min(a, b) + .05)


def stands_out(image, ground, ratio=3, to=SIZE):
    """The share of the outline, down to the row `to`, that is told from the slot: there, or in the two pixels inside it, is one
    with that contrast."""
    there = seen(image)
    rim = [(x, y) for x, y in there if y < to and not {(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)} <= there]
    clear = {at for at in there if contrast(image.getpixel(at), ground) >= ratio}
    near = [(i, j) for i in range(-2, 3) for j in range(-2, 3)]
    return sum(any((x + i, y + j) in clear for i, j in near) for x, y in rim) / len(rim)


def on(image, ground):
    flat = Image.new("RGBA", image.size, ground + (255,))
    flat.alpha_composite(image)
    return flat.convert("RGB")


def apart(first, second, step=60):
    """How many pixels of two icons in our dark slot are clearly not the same: `step` apart, the three channels added up."""
    one, other = on(first, DARK), on(second, DARK)
    return sum(sum(abs(p - q) for p, q in zip(one.getpixel((x, y)), other.getpixel((x, y)))) >= step
               for y in range(SIZE) for x in range(SIZE))


# ---------------------------------------------------------------- a slab in a slot

def slab(texture, size, model):
    """A model of one box as a slot shows it, ray-cast at `size` pixels: its element and its transform are read off the JSON
    datagen wrote, uvs and all. `texture` is the sixteen-pixel picture every face wears."""
    (element,) = model["elements"]
    gui = model["display"]["gui"]
    low, high, scale = element["from"], element["to"], gui["scale"][0]
    tilt, turn = math.radians(gui["rotation"][0]), math.radians(gui["rotation"][1])

    def back(v):
        """Out of the slot into the model: the tilt undone, then the turn."""
        x, y, z = v
        y, z = y * math.cos(tilt) + z * math.sin(tilt), -y * math.sin(tilt) + z * math.cos(tilt)
        return x * math.cos(turn) - z * math.sin(turn), y, x * math.sin(turn) + z * math.cos(turn)

    names = {(0, 0): "west", (0, 1): "east", (1, 0): "down", (1, 1): "up", (2, 0): "north", (2, 1): "south"}
    shades = {"up": 1, "down": .5, "north": .8, "south": .8, "east": .6, "west": .6}
    ray = back((0, 0, -1))
    image = Image.new("RGBA", (size, size), CLEAR)
    for py in range(size):
        for px in range(size):
            start = [8 + c for c in back((((px + .5) / size * 16 - 8) / scale, (8 - (py + .5) / size * 16) / scale, 100))]
            near, far, face = -1e9, 1e9, None
            for axis in range(3):
                first, last = ((edge[axis] - start[axis]) / ray[axis] for edge in (low, high))
                if min(first, last) > near:
                    near, face = min(first, last), names[axis, int(first > last)]
                far = min(far, max(first, last))
            if near > far:
                continue
            fx, fy, fz = ((start[i] + ray[i] * near - low[i]) / (high[i] - low[i]) for i in range(3))
            across, down = {"north": (1 - fx, 1 - fy), "south": (fx, 1 - fy), "east": (1 - fz, 1 - fy), "west": (fz, 1 - fy),
                            "up": (fx, fz), "down": (fx, 1 - fz)}[face]
            u0, v0, u1, v1 = element["faces"][face].get("uv") or own_uv(face, low, high)
            u, v = min(15, int(u0 + (u1 - u0) * across)), min(15, int(v0 + (v1 - v0) * down))
            colour = texture.getpixel((u, v))
            image.putpixel((px, py), tuple(int(c * shades[face]) for c in colour[:3]) + (colour[3],))
    return image


def own_uv(face, low, high):
    """The uv the game gives a face that names none."""
    (x0, y0, z0), (x1, y1, z1) = low, high
    return {"down": (x0, 16 - z1, x1, 16 - z0), "up": (x0, z0, x1, z1), "north": (16 - x1, 16 - y1, 16 - x0, 16 - y0),
            "south": (x0, 16 - y1, x1, 16 - y0), "west": (z0, 16 - y1, z1, 16 - y0), "east": (16 - z1, 16 - y1, 16 - z0, 16 - y0)}[face]
