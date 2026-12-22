"""Candidates for the four world machines (design/world-storage-tools.md, section 6): the
breaker and placer, the arc field, the pump and the harvester, three looks each, beside the
areas a tier opens and the two small pools the pump works on. Run from the repo root:

    python art/mockups/generate_world_machine_candidates.py              check(), one sheet
    python art/mockups/generate_world_machine_candidates.py --selftest   check() on broken input

check() asserts what a sheet would otherwise have to be read for:
- every pixel of a look is on a ramp, a full block's faces have no hole, a model stays inside
  its block and stands on the ground;
- no two looks of one machine are nearly the same front;
- the areas are odd (a machine stands in the middle of one) and each is larger than the last;
- the pools: in 2x2 every source comes back when it is taken, in 3x1 only the middle one, which
  is the game's own rule (two sources beside it).

--selftest runs check() on mutations put in from outside and prints RED only when check() failed
on the assertion meant for it.
"""

import math
import sys

from PIL import Image, ImageDraw, ImageFont

from generate_item_mockups import NICKEL, VERDIGRIS, machine_casing
from generate_blast_furnace_textures import RED
from generate_new_machine_candidates import (CANDIDATES, INK, KEY, MUTED, PANEL, RAMPS, pixels, shaded, sprite,
                                             texture)

RAMPS = {**RAMPS, "Verdigris": VERDIGRIS, "Nickel": NICKEL, "Red": RED}
KEY = {**KEY, **dict(zip("fghij", VERDIGRIS)), **dict(zip("56789", NICKEL)), **dict(zip("!$%&/", RED))}

AREAS = (("no tier", 5, KEY["c"]), ("iron", 9, KEY["Y"]), ("gold", 13, KEY["I"]), ("diamond", 17, KEY["N"]),
         ("netherite", 25, KEY["B"]), ("ultimate", 33, KEY["S"]))
POOLS = {"2 x 2": ((0, 0), (1, 0), (0, 1), (1, 1)), "3 x 1": ((0, 0), (1, 0), (2, 0))}
RETURNS = {"2 x 2": 4, "3 x 1": 1}


# ---------------------------------------------------------------- fronts

def on_casing(rows, over=None):
    """A 12x12 picture in the middle of the machine's casing; '.' leaves the casing."""
    c = over or machine_casing()
    assert len(rows) == 12, f"{len(rows)} rows are not a front"
    for y, row in enumerate(rows):
        assert len(row) == 12, f"row {y} of a front is {len(row)} wide"
        for x, char in enumerate(row):
            if char != ".":
                c.dot(2 + x, 2 + y, KEY[char])
    return c.img


def drawn_by(rule):
    """The same picture worked out pixel by pixel: rule(x, y, dx, dy, radius) names the letter."""
    rows = []
    for y in range(12):
        row = ""
        for x in range(12):
            dx, dy = x - 5.5, y - 5.5
            row += rule(x, y, dx, dy, math.hypot(dx, dy))
        rows.append(row)
    return on_casing(rows)


def jaws():
    """Four steel jaws with teeth, closing on a block of stone."""
    def rule(x, y, dx, dy, radius):
        across, down = min(x, 11 - x), min(y, 11 - y)
        depth = min(across, down)
        if depth >= 4:
            return "898778676565"[(x - 4) + (y - 4) * 3 if x < 7 else 11]
        if across == down:
            return "0"
        if depth == 3:
            return "0" if (x + y) % 2 else "e" if down < across and y < 6 else "c"
        if down < across:
            return ("e" if depth == 0 else "d") if y < 6 else ("a" if depth == 0 else "b")
        return "d" if x < 6 else "b"
    return drawn_by(rule)


def cutter():
    """A toothed steel wheel on a gold hub."""
    def rule(x, y, dx, dy, radius):
        lit = -(dx + dy) / max(radius, 0.1)
        turn = (math.atan2(dy, dx) / (2 * math.pi) * 8 + 0.25) % 1
        if radius < 1.6:
            return "J" if dx < 0 and dy < 0 else "H" if lit > 0 else "G"
        if 2.0 < radius < 3.0:
            return "b"
        if radius < 4.4:
            return "e" if lit > 0.8 else "d" if lit > -0.5 else "c"
        if radius < 6.0 and turn < 0.5:
            return "d" if lit > 0 else "b"
        return "0"
    return drawn_by(rule)


def blueprint():
    """The block it is about to set, drawn in light."""
    return on_casing([
        "000000000000",
        "00000OO00000",
        "000OOLLOO000",
        "0OOLLLLLLOO0",
        "0NOOLLLLOON0",
        "0NKKOOOOKKN0",
        "0NKKKNNKKKN0",
        "0NKKKNNKKKN0",
        "0NNKKNNKKNN0",
        "000NNNNNN000",
        "00000NN00000",
        "000000000000",
    ])


def arc_window():
    """An arc between an electrode and a copper foot, behind a dark window."""
    return on_casing([
        "0000cdec0000",
        "0000bdcb0000",
        "00000OO00000",
        "0000ON000000",
        "000ON0000000",
        "000NOOOO0000",
        "000000NOO000",
        "0L0000ON0000",
        "00000ON00L00",
        "00000OO00000",
        "0000lnml0000",
        "000klmmlk000",
    ])


def valve():
    """A red hand wheel on a steel pipe."""
    def rule(x, y, dx, dy, radius):
        lit = -(dx + dy) / max(radius, 0.1)
        if radius < 0.8:
            return "J" if lit > 0 else "H"
        if 4.0 < radius < 5.6:
            return "/" if lit > 0.8 else "&" if lit > 0 else "%" if lit > -0.8 else "$"
        if radius < 4.1 and (abs(dx) < 0.6 or abs(dy) < 0.6):
            return "&" if dx < 0 or dy < 0 else "%"
        if 4 <= y <= 7 and radius > 5.5:
            return "edca"[y - 4]
        return "0"
    return drawn_by(rule)


def porthole():
    """A bolted steel ring with the water standing behind it."""
    def rule(x, y, dx, dy, radius):
        lit = -(dx + dy) / max(radius, 0.1)
        if radius > 6.1:
            return "."
        if radius > 4.4:
            bolt = min(abs(dx), abs(dy)) < 0.6
            return ("e" if bolt else "d") if lit > 0.2 else ("a" if bolt else "b")
        level = (4, 4, 4, 5, 5, 4, 4, 5, 5, 4, 4, 4)[x]
        if y < level:
            return "0" if (x, y) != (4, 3) else "q"
        if y == level:
            return "z"
        return "y" if y < 7 else "x" if y < 9 else "w"
    return drawn_by(rule)


def impeller():
    """Three steel blades in a round housing."""
    def rule(x, y, dx, dy, radius):
        lit = -(dx + dy) / max(radius, 0.1)
        if radius > 6.1:
            return "."
        if radius > 4.9:
            return "n" if lit > 0.3 else "m" if lit > -0.6 else "k"
        if radius < 1.3:
            return "e" if lit > 0 else "c"
        turn = (math.atan2(dy, dx) / (2 * math.pi) * 3 + radius * 0.13) % 1
        return "e" if turn < 0.16 else "d" if turn < 0.36 else "b" if turn < 0.46 else "v" if turn < 0.75 else "w"
    return drawn_by(rule)


def sickle():
    """A sickle round three ears of wheat."""
    def rule(x, y, dx, dy, radius):
        blade = math.hypot(x - 5.6, y - 4.9) < 5.3 and math.hypot(x - 6.9, y - 6.2) > 4.6
        if blade and not (y > 8 and x > 4):
            return "e" if math.hypot(x - 5.6, y - 4.9) > 4.3 else "c"
        if (x, y) in ((2, 9), (3, 9), (3, 10), (4, 10), (4, 11), (5, 11), (3, 11)):
            return "m" if y < 11 else "l"
        for stalk, top in ((6, 5), (8, 3), (10, 6)):
            if x == stalk and y >= top:
                return "J" if y == top else "I" if y < top + 4 else "G"
            if x == stalk - 1 and top < y < top + 4 and (y - top) % 2:
                return "H"
        return "0"
    return drawn_by(rule)


def reel():
    """A steel reel turning over standing corn."""
    return on_casing([
        "deeeeeeeeeec",
        "d00c0000c00b",
        "d00c0000c00b",
        "deeeeeeeeeec",
        "dbbbbbbbbbbb",
        "d0JcJ0J0cJ0b",
        "dJIcIJIJcIJb",
        "eIHeHIHIeHIc",
        "0IGIGIGIGIG0",
        "0H0H0H0H0H00",
        "0G0G0G0G0G00",
        "lklklklklklk",
    ])


def sprout():
    """A seedling under a pane of glass."""
    return on_casing([
        "0qqqqqqqqqq0",
        "q0000000000q",
        "q0s0000iji0q",
        "q0s000ijih0q",
        "qiji00ihg00q",
        "qhiji0hg000q",
        "q0ghihg0000q",
        "q000gih0000q",
        "q0000hg0000q",
        "q0000hg0000q",
        "qlmlklmlkllq",
        "0kkkkkkkkkk0",
    ])


# ---------------------------------------------------------------- sides and tops, one pair a machine

def vents():
    c = machine_casing()
    for y in (5, 8, 11):
        c.hline(4, 11, y - 1, KEY["3"])
        c.hline(4, 11, y, KEY["0"])
    return c.img


def piston_side():
    """Two steel rods running back from the head."""
    c = machine_casing()
    for y in (4, 9):
        c.hline(1, 14, y, KEY["e"])
        c.hline(1, 14, y + 1, KEY["c"])
        c.hline(1, 14, y + 2, KEY["a"])
    c.rect(6, 3, 9, 12, KEY["1"])
    c.vline(6, 3, 12, KEY["3"])
    return c.img


def coil_side():
    """Copper turns behind three slots."""
    c = machine_casing()
    c.rect(3, 4, 12, 11, KEY["0"])
    for y, letters in ((5, "nm"), (7, "nm"), (9, "ml")):
        for x in range(4, 12):
            c.dot(x, y, KEY[letters[x % 2]])
            c.dot(x, y + 1, KEY["k"])
    return c.img


def pipe_side():
    """A copper pipe running down the flank."""
    c = machine_casing()
    for x, letter in zip(range(5, 11), "lnomlk"):
        c.vline(x, 1, 14, KEY[letter])
    for y in (4, 11):
        c.hline(4, 11, y, KEY["n"])
        c.hline(4, 11, y + 1, KEY["k"])
    return c.img


def chute_side():
    """A slatted chute."""
    c = machine_casing()
    c.rect(4, 4, 11, 11, KEY["0"])
    for y in (5, 7, 9):
        c.hline(5, 10, y, KEY["H"])
        c.hline(5, 10, y + 1, KEY["F"])
    return c.img


def slot_top():
    c = machine_casing()
    c.rect(4, 4, 11, 11, KEY["1"])
    c.rect(5, 6, 10, 9, KEY["0"])
    c.hline(5, 10, 6, KEY["3"])
    return c.img


def round_top(ring, middle):
    c = machine_casing()
    for x in range(16):
        for y in range(16):
            radius = math.hypot(x - 7.5, y - 7.5)
            if radius < 2.6:
                c.dot(x, y, KEY[middle])
            elif radius < 5.2:
                c.dot(x, y, KEY[ring[0] if x + y < 15 else ring[1]])
    return c.img


# ---------------------------------------------------------------- models that are no full block

def coil_model():
    """The mod's own coil in one block: a casing foot, a copper winding, a steel ball on top."""
    voxels = {}
    for x in range(16):
        for z in range(16):
            edge = min(x, z, 15 - x, 15 - z)
            for y in range(4):
                if edge >= (0 if y < 3 else 1):
                    voxels[x, y, z] = KEY["3" if y == 3 else "2" if y else "1"]
            reach = math.hypot(x - 7.5, z - 7.5)
            for y in range(4, 8):
                if reach < 3.3:
                    voxels[x, y, z] = KEY["n" if y % 2 else "l"]
            for y in range(7, 16):
                if math.hypot(reach, y - 11) < 4.7:
                    lit = (0.8 * (y - 11) + 0.5 * (z - 7.5) - 0.35 * (x - 7.5)) / 4.7
                    voxels[x, y, z] = KEY["e" if lit > 0.72 else "d" if lit > 0.3 else "c" if lit > -0.25 else "b"]
    return voxels


def cage_inside():
    voxels = {}
    for x in range(1, 15):
        for z in range(1, 15):
            for y in range(1, 3):
                voxels[x, y, z] = KEY["2"]
            reach = math.hypot(x - 7.5, z - 7.5)
            for y in range(3, 7):
                if reach < 2.3:
                    voxels[x, y, z] = KEY["n" if y % 2 else "l"]
            for y in range(6, 13):
                if math.hypot(reach, y - 9.2) < 3.6:
                    voxels[x, y, z] = KEY["O" if y > 10 else "N" if y > 8 else "M"]
    return voxels


def modelled(voxels):
    """A voxel model at the angle and the size `sprite` draws a block at."""
    image = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    for x, y, z in sorted(voxels, key=lambda p: (p[0] + p[2], p[1])):
        colour = voxels[x, y, z] + (255,)
        sx, sy = 15 + x - z, (x + z) // 2 + 15 - y
        for px, py, by in ((sx, sy, 1), (sx + 1, sy, 1), (sx, sy + 1, 0.86), (sx + 1, sy + 1, 0.64)):
            if 0 <= px < 32 and 0 <= py < 32:
                image.putpixel((px, py), shaded(colour, by))
    return image


def elevation(voxels):
    """The same model from straight ahead."""
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x, y, z in sorted(voxels, key=lambda p: p[2]):
        image.putpixel((x, 15 - y), voxels[x, y, z] + (255,))
    return image


def pane():
    """A cage's face: a casing frame round clear glass with one streak of light."""
    image = Image.new("RGBA", (16, 16), KEY["s"] + (34,))
    for x in range(16):
        for y in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            if edge == 0:
                image.putpixel((x, y), KEY["1"] + (255,))
            elif edge == 1:
                image.putpixel((x, y), KEY["3" if min(x, y) == 1 else "0"] + (255,))
            elif x + y in (10, 11) and x < 8:
                image.putpixel((x, y), KEY["t"] + (150,))
    return image


def caged():
    image = modelled(cage_inside())
    image.alpha_composite(sprite(pane(), pane(), pane()))
    return image


def caged_front():
    image = Image.new("RGBA", (16, 16), KEY["0"] + (255,))
    image.alpha_composite(elevation(cage_inside()))
    image.alpha_composite(pane())
    return image


class Look:
    def __init__(self, label, front, block=None, voxels=None):
        self.label, self.front, self.block, self.voxels = label, front, block, voxels


class Machine:
    def __init__(self, title, line, side, top, looks):
        self.title, self.line, self.side, self.top, self.looks = title, line, side, top, looks

    def block(self, look):
        return look.block() if look.block else sprite(self.top(), look.front(), self.side())


MACHINES = [
    Machine("Breaker and placer", "breaks, places or swaps every block of its area", piston_side, slot_top,
            [Look("1  jaws", jaws), Look("2  cutter wheel", cutter), Look("3  blueprint", blueprint)]),
    Machine("Arc field", "strikes the mobs of its area, the arc jumps on", coil_side,
            lambda: round_top("dc", "N"),
            [Look("1  a small coil (no full block)", lambda: elevation(coil_model()),
                  lambda: modelled(coil_model()), coil_model),
             Look("2  arc behind a window", arc_window),
             Look("3  glass cage", caged_front, caged, cage_inside)]),
    Machine("Pump", "Pump: endless pools, left standing.  Drain: takes the fluid away", pipe_side,
            lambda: round_top("nl", "0"),
            [Look("1  valve wheel", valve), Look("2  porthole", porthole), Look("3  impeller", impeller)]),
    Machine("Harvester", "cuts what is ripe and replants it on the spot", chute_side, slot_top,
            [Look("1  sickle", sickle), Look("2  reel", reel), Look("3  seedling", sprout)]),
]


def comes_back(pool, spot):
    """The game's rule: a source that is taken comes back where two sources stand beside it."""
    x, z = spot
    return sum(beside in pool for beside in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1))) >= 2


# ---------------------------------------------------------------- check()

def check(machines=None, areas=None, pools=None):
    machines, areas, pools = machines or MACHINES, areas or AREAS, pools or POOLS
    allowed = {colour for ramp in RAMPS.values() for colour in ramp}
    for machine in machines:
        fronts = []
        for look in machine.looks:
            where = f"{machine.title}, look {look.label}"
            image = look.front()
            assert image.size == (16, 16), f"{where} is not a 16x16 front"
            if look.voxels:
                model = look.voxels()
                assert all(0 <= n < 16 for spot in model for n in spot), f"{where} reaches out of its block"
                assert min(y for _, y, _ in model) <= 1, f"{where} floats"
                stray = set(model.values()) - allowed
            else:
                assert all(p[3] == 255 for p in pixels(image)), f"{where} has a hole in it"
                stray = {p[:3] for p in pixels(image)} - allowed
            assert not stray, f"{where} wears a colour off the ramps: {sorted(stray)}"
            for other, theirs in fronts:
                apart = sum(a != b for a, b in zip(pixels(image), pixels(theirs)))
                assert apart >= 48, f"{where} and look {other} are the same picture but for {apart} pixels"
            fronts.append((look.label, image))
        for part in (machine.side(), machine.top()):
            assert {p[:3] for p in pixels(part)} <= allowed, f"{machine.title}: a side is off the ramps"
    sizes = [size for _, size, _ in areas]
    assert all(size % 2 for size in sizes), f"an area has no middle: {sizes}"
    assert sizes == sorted(set(sizes)), f"a dearer tier opens no larger area: {sizes}"
    for name, pool in pools.items():
        back = sum(comes_back(pool, spot) for spot in pool)
        assert back == RETURNS[name], f"in the {name} pool {back} sources come back, not {RETURNS[name]}"


def selftest():
    def with_look(look):
        return [Machine("Mutant", "", piston_side, slot_top, [Look("1", jaws), look])]

    def off_the_ramps():
        image = jaws()
        image.putpixel((5, 5), (1, 2, 3, 255))
        return image

    def with_a_hole():
        image = cutter()
        image.putpixel((5, 5), (0, 0, 0, 0))
        return image

    def nearly_the_same():
        image = jaws()
        for x in range(4, 12):
            image.putpixel((x, 4), KEY["J"] + (255,))
        return image

    def model(**moved):
        voxels = {(8, 0, 8): KEY["e"]}
        return lambda: Look("2", cutter, None, lambda: {tuple(moved["to"]): KEY["e"]} if "to" in moved else voxels)

    cases = [
        ("the sheet as it is", {}, None),
        ("a colour off the ramps", {"machines": with_look(Look("2", off_the_ramps))}, "off the ramps"),
        ("a hole in a full block", {"machines": with_look(Look("2", with_a_hole))}, "has a hole in it"),
        ("two looks nearly the same", {"machines": with_look(Look("2", nearly_the_same))}, "the same picture"),
        ("a model out of its block", {"machines": with_look(model(to=(8, 16, 8))())}, "reaches out of its block"),
        ("a model that floats", {"machines": with_look(model(to=(8, 5, 8))())}, "floats"),
        ("an even area", {"areas": [("a", 5, None), ("b", 8, None)]}, "has no middle"),
        ("an area no larger", {"areas": [("a", 5, None), ("b", 5, None)]}, "no larger area"),
        ("a pool with a gap", {"pools": {"3 x 1": ((0, 0), (1, 0), (3, 0))}}, "sources come back"),
    ]
    good = True
    for name, broken, message in cases:
        try:
            check(**broken)
            said = None
        except AssertionError as error:
            said = str(error)
        right = said is None if message is None else said is not None and message in said
        good &= right
        print(f"{'GREEN' if said is None else 'RED'}  {name}{'' if right else '  <-- WRONG: ' + str(said)}")
    return good


# ---------------------------------------------------------------- the sheet

def sheet():
    small, large, head = (ImageFont.load_default(size=n) for n in (13, 16, 22))
    margin, cell, row_h = 28, 330, 190
    page = Image.new("RGBA", (2 * margin + 3 * cell + 420, 64 + 4 * row_h + 10), PANEL)
    draw = ImageDraw.Draw(page)
    draw.text((margin, 14), "World machines: three looks each", fill=INK, font=head)
    for row, machine in enumerate(MACHINES):
        y = 64 + row * row_h
        draw.text((margin, y), machine.title, fill=INK, font=large)
        draw.text((margin + draw.textlength(machine.title, font=large) + 12, y + 3), machine.line, fill=MUTED,
                  font=small)
        for column, look in enumerate(machine.looks):
            x = margin + column * cell
            draw.text((x, y + 26), look.label, fill=INK, font=small)
            block, front = machine.block(look), look.front()
            page.alpha_composite(block.resize((128, 128), Image.NEAREST), (x, y + 44))
            page.alpha_composite(front.resize((96, 96), Image.NEAREST), (x + 142, y + 60))
            page.alpha_composite(block, (x + 252, y + 66))
            page.alpha_composite(front, (x + 260, y + 112))
    x, y = margin + 3 * cell + 20, 64
    draw.text((x, y), "Largest area by tier, seen from above", fill=INK, font=large)
    draw.text((x, y + 22), "x, y and z each set in the window, up to:", fill=MUTED, font=small)
    unit, middle = 7, (x + 16 * 7 + 3, y + 48 + 16 * 7 + 3)
    for name, size, colour in reversed(AREAS):
        half = size * unit // 2
        draw.rectangle((middle[0] - half, middle[1] - half, middle[0] + half, middle[1] + half),
                       fill=shaded(colour + (255,), 0.45), outline=colour)
    draw.rectangle((middle[0] - 3, middle[1] - 3, middle[0] + 3, middle[1] + 3), fill=INK)
    for n, (name, size, colour) in enumerate(AREAS):
        top = y + 56 + 34 * n
        draw.rectangle((x + 256, top + 2, x + 268, top + 14), fill=shaded(colour + (255,), 0.45), outline=colour)
        draw.text((x + 276, top), f"{name}", fill=INK, font=small)
        draw.text((x + 276, top + 15), f"{size} blocks", fill=MUTED, font=small)
    y = 64 + 2 * row_h
    draw.text((x, y), "The pump on a small pool, set to Pump", fill=INK, font=large)
    draw.text((x, y + 22), "blue: it takes this one, the water comes back", fill=MUTED, font=small)
    draw.text((x, y + 38), "dark: it leaves this one standing", fill=MUTED, font=small)
    at = x
    for name, pool in POOLS.items():
        for px, pz in pool:
            taken = comes_back(pool, (px, pz))
            left, top = at + px * 44, y + 86 + pz * 44
            draw.rectangle((left, top, left + 42, top + 42), fill=KEY["x"] if taken else KEY["v"], outline=KEY["z"])
        draw.text((at, y + 64), name, fill=INK, font=small)
        at += 150
    out = CANDIDATES / "world_machines.png"
    page.save(out)
    print(f"wrote {out} {page.size}")


def main():
    check()
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    sheet()


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    main()
