"""Textures of the four world machines (design/world-storage-tools.md, sections 6 and 7): Block
Shifter, Pump, Harvester and Arc Pylon. Run from the repo root:

    python art/mockups/generate_world_machine_textures.py              the textures, after check(), and a sheet to read
    python art/mockups/generate_world_machine_textures.py --selftest   check() seen failing on broken textures

The looks are Symo's picks of 2026-12-22 and are imported from generate_world_machine_candidates.py,
not copied: "3: blueprint", "3 impeller but remove the copper pipe thingy", "2: reel", "1: small
coil". So the pump's flank has the casing's vents where the sheet had the pipe, and the ring on its
top is steel.

The Arc Pylon stands two blocks tall (Symo, 2026-12-23: "maybe we make the arc pylon 2 high?"): the small coil
he picked, drawn out into the wide low winding, the slim tall one and the ball of a real Tesla coil. It is no
full block: LOWER and UPPER are the models of its halves, and ModBlockStateProvider holds the same lists.
Every face takes the pixels it stands in front of (the game's own UV when a model names none), so
two boxes that end on one plane show the same picture there and cannot flicker.

check() is run before anything is written:
- every texture is 16x16, on its own ramps, and every ramp is in art/palette.gpl;
- the three full blocks have no hole, and wear one bevelled rim on every face;
- no two machines have nearly the same front, and nothing on the pump is a copper pipe;
- the pylon's boxes look the same from all four sides and stay in their half; it stands on the ground, and its
  two halves meet in the same outline;
- every face of every box lands on pixels that are there, on the side it is turned to;
- only the pylon's front carries the light that says which side is the front;
- the models in src/generated are made of LOWER and UPPER. Before datagen has written it once that line is
  printed as NOT RUN.
"""

import json
import sys
from math import hypot, sqrt
from pathlib import Path

from PIL import Image

from generate_ebf_textures import check_on_ramps, check_opaque, check_size
from generate_item_mockups import CASING, COPPER, FLUX, GOLD, HEAT, SCORCH, VOID, machine_casing
from generate_blast_furnace_textures import STEEL
from generate_new_machine_candidates import shaded, sprite
from generate_ore_textures import palette
from generate_world_machine_candidates import KEY, RAMPS, blueprint, chute_side, impeller, piston_side, reel, round_top, slot_top, vents

ROOT = Path(__file__).resolve().parents[2]
BLOCKS = ROOT / "src/main/resources/assets/actualgenerators/textures/block"
MODELS = ROOT / "src/generated/resources/assets/actualgenerators/models/block"
SHEET = ROOT / "art/mockups/candidates/world_machine_textures.png"
SIZE = 16
FULL = ("block_shifter", "pump", "harvester")
FACES = ("front", "side", "top", "bottom")
ANY = tuple(RAMPS.values()) + (CASING, COPPER, FLUX, GOLD, HEAT, SCORCH, STEEL, VOID)

# ---------------------------------------------------------------- the pylon's model

def around(across, along, low, high):
    """A box about the block's middle, and the same one a quarter turned."""
    box = (8 - across, low, 8 - along, 8 + across, high, 8 + along)
    turned = (8 - along, low, 8 - across, 8 + along, high, 8 + across)
    return [box] if box == turned else [box, turned]


LOWER = [
    # The casing foot and its bevel.
    *around(8, 8, 0, 3),
    *around(7, 7, 3, 4),
    # The wide winding, and the slim one that goes on in the upper half.
    *around(6, 4, 4, 7),
    *around(5, 5, 4, 7),
    *around(3, 2, 7, 16),
]
UPPER = [
    *around(3, 2, 0, 5),
    # The ball: every box that fits a ball of 5.6, the widest first.
    *around(6, 1, 9, 11),
    *around(5, 3, 8, 12),
    *around(5, 2, 7, 13),
    *around(4, 4, 7, 13),
    *around(4, 3, 6, 14),
    *around(3, 2, 5, 15),
    *around(1, 1, 4, 16),
]
HALVES = {"arc_pylon": LOWER, "arc_pylon_upper": UPPER}
BALL, HIGH = 5.6, 10  # how wide the ball is from its middle, and how high that hangs in the upper half
BOTH = [((x0, y0, z0, x1, y1, z1), half) for half, boxes in HALVES.items() for x0, y0, z0, x1, y1, z1 in boxes]


def ball(across, up):
    """The ball's shade at a pixel, seen from straight ahead and lit from the upper left."""
    front = sqrt(max(0, BALL ** 2 - across ** 2 - up ** 2))
    lit = (0.8 * up + 0.5 * front - 0.35 * across) / BALL
    return KEY["e" if lit > 0.72 else "d" if lit > 0.3 else "c" if lit > -0.25 else "b"]


def turns(x, up, reach):
    """A winding: a light turn and its shadow by turns, darker towards the right."""
    return KEY[("nm" if up % 2 else "lk")[x - 7.5 > reach / 3]]


def pylon_side(front=False):
    """The lower half: the foot, the wide winding, the slim one."""
    out = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))

    def dot(x, up, colour):
        out.putpixel((x, SIZE - 1 - up), tuple(colour) + (255,))

    for x in range(SIZE):
        for up, letter in enumerate("122"):
            dot(x, up, KEY[letter])
        if 0 < x < SIZE - 1:
            dot(x, 3, KEY["3"])
        for up in range(4, 7):
            if 2 <= x < 14:
                dot(x, up, turns(x, up, 6))
        for up in range(7, SIZE):
            if 5 <= x < 11:
                dot(x, up, turns(x, up, 3))
    if front:
        for x, letter in zip(range(6, 10), "NOON"):
            dot(x, 1, KEY[letter])
    return out


def pylon_upper_side():
    """The upper half: the end of the slim winding, and the ball on it."""
    out = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    for x, y in pixels(out):
        up = SIZE - 1 - y
        if hypot(x - 7.5, up - HIGH + 0.5) < BALL:
            out.putpixel((x, y), ball(x - 7.5, up - HIGH + 0.5) + (255,))
        elif up < 5 and 5 <= x < 11:
            out.putpixel((x, y), turns(x, up, 3) + (255,))
    return out


def pylon_coil():
    """The wide winding from above: its turns, and the slim one in the middle."""
    out = Image.new("RGBA", (SIZE, SIZE), KEY["1"] + (255,))
    for x, z in pixels(out):
        reach = max(abs(x - 7.5), abs(z - 7.5), (abs(x - 7.5) + abs(z - 7.5)) * 0.72)
        if 2.6 < reach < 6.6:
            light = x + z < 15
            out.putpixel((x, z), KEY["nm"[not light] if int(reach + 0.5) % 2 == 0 else "lk"[not light]] + (255,))
    return out


def pylon_top():
    """The ball from above; its underside takes the same disc."""
    out = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    for x, z in pixels(out):
        reach = hypot(x - 7.5, z - 7.5)
        if reach < BALL + 0.05:
            lit = (sqrt(max(0, BALL ** 2 - reach ** 2)) - 0.45 * (x + z - 15)) / BALL
            out.putpixel((x, z), KEY["e" if lit > 0.85 else "d" if lit > 0.45 else "c"] + (255,))
    return out


def pylon_foot():
    """The foot from above, dark where the winding goes into it."""
    out = Image.new("RGBA", (SIZE, SIZE), KEY["3"] + (255,))
    for x, z in pixels(out):
        edge, reach = min(x, z, 15 - x, 15 - z), hypot(x - 7.5, z - 7.5)
        if edge == 0 or reach < 4.4:
            out.putpixel((x, z), KEY["1"] + (255,))
        elif edge == 1:
            out.putpixel((x, z), KEY["4" if min(x, z) == 1 else "2"] + (255,))
    return out


def texture_of(half, box, side):
    """Which of its textures a face of a box wears, or None for one inside the pylon, where its halves meet."""
    if half == "arc_pylon_upper":
        return None if side == "down" and box[1] == 0 else {"up": "top", "down": "top"}.get(side, "upper_side")
    if side == "up":
        return None if box[4] == SIZE else "coil" if box[4] > 4 else "foot"
    return {"down": "bottom", "north": "front"}.get(side, "side")


def seen_by(box, side):
    """The pixels of its texture a box's face shows, as the game lays them when a model names none."""
    x0, y0, z0, x1, y1, z1 = box
    return {
        "up": (x0, z0, x1, z1),
        "down": (x0, 16 - z1, x1, 16 - z0),
        "north": (16 - x1, 16 - y1, 16 - x0, 16 - y0),
        "south": (x0, 16 - y1, x1, 16 - y0),
        "west": (z0, 16 - y1, z1, 16 - y0),
        "east": (16 - z1, 16 - y1, 16 - z0, 16 - y0),
    }[side]


# ---------------------------------------------------------------- the list, and its checks

def everything():
    """name -> image."""
    bottom = machine_casing().img
    out = {}
    for name, front, side, top in (("block_shifter", blueprint(), piston_side(), slot_top()),
                                   ("pump", impeller(), vents(), round_top("dc", "0")),
                                   ("harvester", reel(), chute_side(), slot_top())):
        for face, image in zip(FACES, (front, side, top, bottom)):
            out[f"{name}_{face}"] = image
    for face, image in (("front", pylon_side(True)), ("side", pylon_side()), ("foot", pylon_foot()), ("coil", pylon_coil()),
                        ("bottom", bottom), ("upper_side", pylon_upper_side()), ("top", pylon_top())):
        out[f"arc_pylon_{face}"] = image
    return {name: image.convert("RGBA") for name, image in out.items()}


def pixels(image):
    return [(x, y) for y in range(image.height) for x in range(image.width)]


def generated_boxes():
    """half -> the boxes of its generated model; None before datagen has written them."""
    if not all((MODELS / f"{half}.json").exists() for half in HALVES):
        return None
    return {half: [tuple(element["from"] + element["to"]) for element in json.loads((MODELS / f"{half}.json").read_text("utf8"))["elements"]]
            for half in HALVES}


def check(textures=None, colours=None, halves=None, model=None):
    textures, colours, halves = textures or everything(), colours or palette(), halves or HALVES
    worn = {image.getpixel(p)[:3] for image in textures.values() for p in pixels(image) if image.getpixel(p)[3]}
    for ramp in ANY:
        if worn & set(ramp):
            missing = [colour for colour in ramp if colour not in colours]
            assert not missing, f"a ramp with {missing[0]} is not in art/palette.gpl"
    rim = machine_casing().img.convert("RGBA")
    for name, image in textures.items():
        check_size(name, image)
        check_on_ramps(name, image, ANY)
        if name.startswith(FULL) or name.endswith(("_foot", "_coil", "_bottom")):
            check_opaque(name, image)
        if name.startswith(FULL):
            for p in pixels(image):
                if min(p) < 2 or max(p) > SIZE - 3:
                    inside = name.endswith("_side") and 1 <= p[0] <= 14 and name.startswith("block_shifter")
                    assert inside or image.getpixel(p) == rim.getpixel(p), f"{name} breaks the casing's rim at {p}"
    for one in FULL:
        for other in FULL:
            if one < other:
                a, b = textures[f"{one}_front"], textures[f"{other}_front"]
                apart = sum(a.getpixel(p) != b.getpixel(p) for p in pixels(a))
                assert apart >= 48, f"{one} and {other} have the same front but for {apart} pixels"
    for face in ("side", "top", "bottom"):
        copper = [p for p in pixels(rim) if textures[f"pump_{face}"].getpixel(p)[:3] in COPPER]
        assert not copper, f"pump_{face} has its copper pipe back at {copper[0]}"

    for half, boxes in halves.items():
        for box in boxes:
            x0, y0, z0, x1, y1, z1 = box
            assert (z0, y0, x0, z1, y1, x1) in boxes and x0 + x1 == 16 == z0 + z1, f"the pylon is not the same from all sides: {box}"
            assert min(box) >= 0 and max(box) <= 16, f"the pylon reaches out of its half: {box}"
            for side in ("up", "down", "north", "south", "west", "east"):
                face = texture_of(half, box, side)
                u0, v0, u1, v1 = seen_by(box, side)
                for u in range(u0, u1):
                    for v in range(v0, v1):
                        assert face is None or textures[f"arc_pylon_{face}"].getpixel((u, v))[3] == 255, \
                            f"the pylon's {side} face of {box} shows nothing at {u},{v}"
    assert min(box[1] for box in halves["arc_pylon"]) == 0, "the pylon floats"
    ends = [sorted((b[0], b[2], b[3], b[5]) for b in halves[half] if b[at] == edge) for half, at, edge in
            (("arc_pylon", 4, 16), ("arc_pylon_upper", 1, 0))]
    assert ends[0] == ends[1], f"the pylon's halves do not meet: {ends}"
    lit = {name: sum(textures[name].getpixel(p)[:3] in FLUX for p in pixels(rim)) for name in textures if name.startswith("arc_pylon")}
    assert lit["arc_pylon_front"] >= 4 and sum(lit.values()) == lit["arc_pylon_front"], f"the pylon's light is not on its front alone: {lit}"
    model = model or generated_boxes()
    if model is not None:
        for half, boxes in halves.items():
            assert sorted(model[half]) == sorted(boxes), f"the generated model {half} is not made of its boxes here"
    return textures


def selftest():
    def broken(name, spot, colour):
        textures = everything()
        textures[name].putpixel(spot, tuple(colour) + ((255,) if len(colour) == 3 else ()))
        return dict(textures=textures)

    def twins():
        textures = everything()
        textures["pump_front"] = textures["harvester_front"]
        return dict(textures=textures)

    cases = [
        ("the textures as they are", {}, None),
        ("a colour of nobody's", broken("pump_front", (8, 8), (1, 2, 3)), "off its ramps"),
        ("a hole in the shifter", broken("block_shifter_top", (8, 8), (0, 0, 0, 0)), "a hole in a block"),
        ("a bolt over the rim", broken("harvester_side", (0, 8), KEY["e"]), "breaks the casing's rim"),
        ("two machines with one front", twins(), "the same front"),
        ("the pump with its pipe", broken("pump_side", (8, 8), KEY["n"]), "its copper pipe back"),
        ("a box to one side", dict(halves=HALVES | {"arc_pylon": LOWER + [(5, 4, 8, 6, 5, 9)]}), "not the same from all sides"),
        ("a box out of its half", dict(halves=HALVES | {"arc_pylon_upper": UPPER + [(7, 7, 7, 9, 17, 9)]}), "reaches out of its half"),
        ("a pylon off the ground", dict(halves=HALVES | {"arc_pylon": [box for box in LOWER if box[1] > 0]}), "floats"),
        ("a winding that ends at the seam", dict(halves=HALVES | {"arc_pylon_upper": [box for box in UPPER if box[1] > 0]}), "halves do not meet"),
        ("a pixel gone out of the ball", broken("arc_pylon_upper_side", (8, 4), (0, 0, 0, 0)), "shows nothing at"),
        ("a light on the flank", broken("arc_pylon_side", (8, 14), KEY["O"]), "not on its front alone"),
        ("a model with a box less", dict(model=HALVES | {"arc_pylon": LOWER[1:]}), "is not made of its boxes"),
        ("a ramp the palette does not hold", dict(colours=[c for c in palette() if c != KEY["d"]]), "is not in art/palette.gpl"),
    ]
    good = True
    for name, arguments, meant in cases:
        try:
            check(**arguments)
            said = None
        except AssertionError as error:
            said = str(error)
        right = said is None if meant is None else said is not None and meant in said
        good &= right
        print(f"{'GREEN' if said is None else 'RED'}  {name}{'' if right else '  <-- WRONG: ' + str(said)}")
    return good


# ---------------------------------------------------------------- the sheet

def iso_pylon(textures, left, right):
    """Both halves of the pylon at the size and the angle `sprite` draws a block: `left` and `right` name the two sides in view."""
    solid = {(x, y + rise, z) for (x0, y0, z0, x1, y1, z1), half in BOTH for rise in (16 * (half == "arc_pylon_upper"),)
             for x in range(x0, x1) for y in range(y0, y1) for z in range(z0, z1)}
    image = Image.new("RGBA", (32, 48), (0, 0, 0, 0))
    top, foot, coil, upper = (textures[f"arc_pylon_{face}"] for face in ("top", "foot", "coil", "upper_side"))
    for x, y, z in sorted(solid, key=lambda p: (p[0] + p[2], p[1])):
        sx, sy, v = 15 + x - z, (x + z) // 2 + 31 - y, 15 - y % 16
        one, two = (upper, upper) if y > 15 else (textures[f"arc_pylon_{left}"], textures[f"arc_pylon_{right}"])
        above = (top if y > 15 else foot if y < 4 else coil).getpixel((x, z))
        south, east = one.getpixel((x, v)), two.getpixel((15 - z, v))
        for px, py, colour, by in ((sx, sy, above, 1), (sx + 1, sy, above, 1), (sx, sy + 1, south, 0.86), (sx + 1, sy + 1, east, 0.64)):
            if 0 <= px < 32 and 0 <= py < 48 and colour[3]:
                image.putpixel((px, py), shaded(colour, by))
    return image


def sheet(textures):
    """A row a machine: turned four ways, its faces, and all of it at 1x."""
    back, scale = (54, 54, 62, 255), 6
    page = Image.new("RGBA", (4 * 36 + 4 * 18 + 4, 4 * 36 + 16), back)
    for row, name in enumerate(FULL + ("arc_pylon",)):
        tall = name == "arc_pylon"
        faces = ("upper_side", "top", "coil", "foot") if tall else FACES
        for column, (left, right) in enumerate((("front", "side"), ("side", "front"), ("side", "side"), ("front", "side"))):
            if tall:
                block = iso_pylon(textures, left, right)
            else:
                front, side = textures[f"{name}_front"], textures[f"{name}_side"]
                block = sprite(textures[f"{name}_top"], front if left == "front" else side, front if right == "front" else side)
            if column == 3:
                # At the size a slot shows it.
                block = block.resize((block.width // 2, block.height // 2), Image.BOX)
            page.alpha_composite(block, (column * 36 + 2, row * 36 + 2))
        for column, face in enumerate(faces):
            page.alpha_composite(textures[f"{name}_{face}"], (4 * 36 + column * 18, row * 36 + 10))
        if tall:
            page.alpha_composite(textures["arc_pylon_front"], (4 * 36, row * 36 + 26))
            page.alpha_composite(textures["arc_pylon_side"], (4 * 36 + 18, row * 36 + 28))
    big = page.resize((page.width * scale, page.height * scale), Image.NEAREST)
    SHEET.parent.mkdir(parents=True, exist_ok=True)
    big.convert("RGB").save(SHEET)


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    textures = check()
    for name, image in textures.items():
        image.save(BLOCKS / f"{name}.png")
    sheet(textures)
    print(f"checked and wrote {len(textures)} textures and {SHEET.relative_to(ROOT).as_posix()}")
    if generated_boxes() is None:
        print("NOT RUN: the pylon's models against LOWER and UPPER, there are no generated ones yet")


if __name__ == "__main__":
    main()
