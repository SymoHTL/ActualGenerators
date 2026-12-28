"""Candidates for the tools and the armour: the
Resonant Drill, the Arc Saw, the Coil Gun and the Flux armour, three looks each, with the Flux
Crystal that is set into them showing in its own colour. Run from the repo root:

    python art/mockups/generate_gear_candidates.py              check(), one sheet
    python art/mockups/generate_gear_candidates.py --selftest   check() on broken input

The armour is the game's iron armour with its shades on our ramps, the rule for every piece the
game already has (.claude/rules/art.md, "A piece the game already has is the game's piece in our colours"),
and what makes it ours laid on top.

check() asserts what a sheet would otherwise have to be read for:
- a tool is 16x16, in one piece, fills a slot from corner to corner and is no full square;
- every pixel is on a ramp (the armour's between two neighbours of one);
- a tool with a crystal in it differs from the empty one, and no two crystals look alike;
- no two looks of one thing are nearly the same picture;
- nothing is laid on the armour where the armour has a hole.

--selftest runs check() on mutations put in from outside and prints RED only when check() failed
on the assertion meant for it.
"""

import math
import sys

from PIL import Image, ImageDraw, ImageFont

from generate_item_mockups import LEAD_GEM, LITHIUM_GEM, NICKEL_GEM
from generate_new_machine_candidates import CANDIDATES, INK, KEY, MUTED, PANEL, RAMPS, pixels
from generate_ore_textures import luminance, on_ramp, vanilla

EMPTY = RAMPS["Casing"]
CRYSTALS = {"empty": None, "Lead": LEAD_GEM, "Nickel": NICKEL_GEM, "Lithium": LITHIUM_GEM}
GEM = "[(=)]"  # the five letters that take the colour of the crystal inside, darkest first
LADDERS = ["01234", "abcde", "klmno", "pqrst", "ABCDE", "FGHIJ", "KLMNO", "PQRST", "UVWXY", "vwxyz", GEM]


# ---------------------------------------------------------------- drawing

def painted(rows, crystal):
    """Rows of letters as an image; the gem's letters take the crystal's ramp, or dark glass."""
    gem = CRYSTALS[crystal] or [EMPTY[0], EMPTY[0], EMPTY[1], EMPTY[1], EMPTY[2]]
    letters = {**KEY, **dict(zip(GEM, gem))}
    image = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter != ".":
                image.putpixel((x, y), tuple(letters[letter]) + (255,))
    return image


def diagonal(rule, keep="NO)]"):
    """A tool from the bottom left corner to the top right one. rule(along, across) names the
    letter: along runs 0 to 15 from the hand to the tip, across is under 0 on the lit side. The
    silhouette's shaded edge gets its own ramp's darkest shade, the lit edge one shade less; the
    letters of keep, what glows or cuts, stay as they are."""
    grid = [[rule((x + 15 - y) / 2, x + y - 15) for x in range(16)] for y in range(16)]

    def there(x, y):
        return 0 <= x < 16 and 0 <= y < 16 and grid[y][x] != "."

    out = [row[:] for row in grid]
    for y in range(16):
        for x in range(16):
            letter = grid[y][x]
            if letter == "." or letter in keep:
                continue
            ladder = next(ladder for ladder in LADDERS if letter in ladder)
            at = ladder.index(letter)
            if not there(x + 1, y) or not there(x, y + 1):
                out[y][x] = ladder[0]
            elif not there(x - 1, y) or not there(x, y - 1):
                out[y][x] = ladder[max(at - 1, 0)]
    return ["".join(row) for row in out]


def shade(ladder, across, half):
    """Lit from the top left: the letter of a round bar this far off its middle."""
    return ladder[max(1, min(4, round(2.6 - 2.0 * across / max(half, 1))))]


def grip(along, across, ladder="01234"):
    """The part a hand closes round: a bar with three rings."""
    if along > 5 or abs(across) > 1.5 or along < 0.4:
        return "."
    return ladder[1] if int(along * 2) % 3 == 0 else shade(ladder, across, 1.5)


# ---------------------------------------------------------------- Resonant Drill

def cone():
    """A spiral cone on a cased motor."""
    def rule(along, across):
        if along >= 9.5:
            half = (15.6 - along) * 0.8
            if abs(across) > half:
                return "."
            return "b" if (along * 2 + across * 0.5) % 4 < 1.4 else shade("abcde", across, half)
        if along >= 8.5:
            return shade("klmno", across, 5) if abs(across) <= 5 else "."
        if along >= 4.5:
            if abs(across) > 4:
                return "."
            if 5.8 <= along <= 7.4 and abs(across) <= 1:
                return ")" if across < 0 else "=" if across == 0 else "("
            return shade("01234", across, 4)
        return grip(along, across)
    return diagonal(rule)


def fork():
    """A tuning fork: two steel tines, and what rings between them."""
    def rule(along, across):
        if along >= 8:
            if 2.5 <= abs(across) <= 5 and along <= 13.4:
                return shade("abcde", across - math.copysign(3.8, across), 1.3)
            if abs(across) <= 1.2 and 8.6 <= along <= 13 and int(along * 2 + 1) % 4 < 2:
                return "]" if across < 0.5 else ")"
            return "."
        if along >= 6.4:
            return shade("abcde", across, 5) if abs(across) <= 5 - max(0, 7 - along) * 2 else "."
        if along >= 4.4:
            if abs(across) > 2.5:
                return "."
            return ")" if across < 0 else "=" if across < 2 else "("
        return grip(along, across)
    return diagonal(rule)


def core():
    """A hollow core bit with a toothed copper rim."""
    def rule(along, across):
        if along >= 12.4:
            return ("n" if across < 0 else "l") if abs(across) <= 5 and int(across) % 3 != 0 and along < 13.6 else "."
        if along >= 11.4:
            return shade("klmno", across, 5) if abs(across) <= 5 else "."
        if along >= 7.6:
            if abs(across) > 4:
                return "."
            return "a" if int(along * 2) % 4 == 0 else shade("abcde", across, 4)
        if along >= 4.4:
            if abs(across) > 5:
                return "."
            if 5.2 <= along <= 6.8 and abs(across) <= 2:
                return ")" if across < 0 else "=" if across < 2 else "("
            return shade("01234", across, 5)
        return grip(along, across)
    return diagonal(rule)


# ---------------------------------------------------------------- Arc Saw

def chain():
    """A bar with a toothed chain round it."""
    def rule(along, across):
        if along >= 7.4:
            tip = max(0, along - 13) * 2
            if along > 14.5 or abs(across) > 4 - tip:
                return "."
            if abs(across) > 2.4 - tip * 0.5:
                return "Y" if int(along * 2 + (across > 0)) % 3 == 0 else "0" if abs(across) <= 3 - tip else "."
            return "e" if across < -1 else "d" if across < 1 else "c"
        if along >= 3.6:
            if abs(across) > (4 if along < 4.2 or along > 6.8 else 5):
                return "."
            if 4.6 <= along <= 6 and abs(across) <= 2:
                return "]" if across < 0 else ")" if across < 2 else "="
            return "0" if along > 6.8 else shade("ABCDE", across, 5)
        return grip(along, across)
    return diagonal(rule, "NO)]Y")


def disc():
    """A round toothed blade at the end of a cased arm."""
    def rule(along, across):
        dx, dy = along - 10, across / 2
        radius, turn = math.hypot(dx, dy) * 1.414, math.atan2(dy, dx) / (2 * math.pi) * 9 % 1
        if radius < 1.2:
            return "]"
        if radius < 2.3:
            return ")" if across < 0 else "="
        if radius < 3.1:
            return "0"
        if radius < 4.7:
            lit = -across - dx * 0.4
            return "e" if lit > 2.5 else "d" if lit > 0 else "c" if lit > -3 else "b"
        if radius < 5.9 and turn < 0.45:
            return "Y" if across < 0 else "W"
        if 3.8 <= along < 7.4 and abs(across) <= 2.5:
            return shade("01234", across, 2.5)
        return grip(along, across)
    return diagonal(rule, "NO)]YW")


def bow():
    """A bow saw whose blade is an arc between two electrodes. The blade is on the upper left of the diagonal, as the edge
    of the game's axes is: in a hand that side is away from the player."""
    def rule(along, across):
        off = across + 4 + (0, 1, 2, 1, 0, -1, 0, 1)[int(along * 1.0) % 8]
        if 5.4 < along < 13 and abs(off) <= 1:
            return "]" if abs(off) < 1 else ")"
        if 4 <= along <= 14.6 and 3 <= across <= 5:
            return shade("abcde", across - 4, 1)
        if (4 <= along <= 5.4 or 13 <= along <= 14.6) and -5 <= across <= 3:
            return shade("klmno", across, 5) if across < -2 else shade("abcde", across, 4)
        return grip(along, across)
    return diagonal(rule)


# ---------------------------------------------------------------- Coil Gun

def rifle():
    """A long barrel through three copper coils."""
    def rule(along, across):
        if along >= 14 and abs(across) <= 1:
            return "]"
        for middle in (7, 10, 13):
            if abs(along - middle) <= 0.5 and abs(across) <= 3:
                return "o" if across < -1 else "n" if across < 1 else "l"
        if along >= 5.5 and abs(across) <= 1:
            return "e" if across < 0 else "c" if across == 0 else "b"
        if 3 <= along < 6 and abs(across) <= 3:
            return ")" if 4 <= along <= 5 and abs(across) <= 1 else shade("01234", across, 3)
        if 3.4 <= along <= 5 and 3 < across <= 7:
            return "1"
        if 0.4 <= along < 3 and 0 <= across <= 3:
            return shade("01234", across - 1.5, 1.5)
        return "."
    return diagonal(rule, "NO)]on")


def pistol():
    """A short grip under one steel ball."""
    def rule(along, across):
        ball = math.hypot(along - 11.6, across / 2) * 1.414
        if ball < 3.9:
            lit = -across - (along - 11.6) * 0.3
            return "e" if lit > 2.4 else "d" if lit > 0 else "c" if lit > -3 else "b"
        if 3 <= along < 9.6:
            if 6.4 <= along <= 8.6 and abs(across) <= 3:
                return shade("klmno", across, 3) if int(along * 2) % 2 else shade("klmno", across + 1.5, 3)
            if abs(across) <= 2.5:
                return ")" if 4.4 <= along <= 5.6 and abs(across) <= 1 else shade("01234", across, 2.5)
        if 2.6 <= along <= 5.2 and 2.5 < across <= 8.6:
            return "2" if across < 5 else "1"
        return "."
    return diagonal(rule)


def rails():
    """Two steel rails and the charge between them."""
    def rule(along, across):
        if along >= 6.6:
            if along <= 14.4 and 2 <= abs(across) <= 4:
                return shade("abcde", across - math.copysign(3, across), 1)
            if along <= 13.6 and abs(across) <= 1.2:
                return "]" if int(along * 2) % 3 else "("
            return "."
        if along >= 3.4:
            if abs(across) <= 4:
                return ")" if 4.4 <= along <= 5.4 and abs(across) <= 1 else shade("klmno" if along > 5.6 else "01234", across, 4)
            if along <= 5 and 4 < across <= 7.6:
                return "1"
            return "."
        return shade("01234", across - 1, 2.4) if along >= 0.8 and -1 <= across <= 3 else "."
    return diagonal(rule)


# ---------------------------------------------------------------- Flux armour

PIECES = ("helmet", "chestplate", "leggings", "boots")
HELD = {  # what is laid on the icons: (x, y, letter)
    "plated": {
        "helmet": [(5, 5, ")"), (6, 5, "="), (7, 5, "="), (8, 5, "="), (9, 5, "="), (10, 5, "(")],
        "chestplate": [(7, 7, "]"), (8, 7, ")"), (7, 8, ")"), (8, 8, "="), (7, 9, "="), (8, 9, "("), (5, 6, "="),
                       (10, 6, "("), (6, 7, "="), (9, 7, "(")],
        "leggings": [(5, 3, "="), (10, 3, "("), (4, 7, ")"), (4, 8, "="), (4, 9, "="), (11, 7, "="), (11, 8, "("),
                     (11, 9, "(")],
        "boots": [(4, 6, ")"), (4, 7, "="), (10, 6, ")"), (10, 7, "="), (4, 10, "="), (11, 10, "=")],
    },
    "wound": {
        "helmet": [(x, 4, "nm"[x % 2]) for x in range(5, 11)] + [(7, 5, ")"), (8, 5, "=")],
        "chestplate": [(x, y, "omk"[y - 3]) for y in (3, 4, 5) for x in (2, 3, 12, 13)]
                      + [(7, 8, "]"), (8, 8, ")"), (7, 9, ")"), (8, 9, "=")]
                      + [(x, 11, "nl"[x % 2]) for x in range(4, 12)],
        "leggings": [(x, y, "nl"[x % 2]) for y in (8, 10) for x in (4, 5, 10, 11)] + [(7, 3, ")"), (8, 3, "=")],
        "boots": [(x, 6, "nl"[x % 2]) for x in (4, 5, 10, 11)] + [(4, 9, ")"), (11, 9, "=")],
    },
    "seamed": {
        "helmet": [(7, y, ")") for y in (4, 5, 6)] + [(8, y, "=") for y in (4, 5, 6)],
        "chestplate": [(5, y, "=") for y in range(7, 13)] + [(10, y, "(") for y in range(7, 13)]
                      + [(x, 6, "=") for x in (5, 6, 9, 10)] + [(7, 7, "]"), (8, 7, ")")],
        "leggings": [(5, y, "=") for y in range(3, 11)] + [(10, y, "(") for y in range(3, 11)],
        "boots": [(5, y, "=") for y in range(4, 10)] + [(11, y, "(") for y in range(4, 10)],
    },
}
WORN = {  # the same on the figure, 16 wide and 32 high, seen from ahead
    "plated": [(x, 2, "=") for x in range(5, 11)]
              + [(7, 12, "]"), (8, 12, ")"), (7, 13, ")"), (8, 13, "="), (6, 11, "="), (9, 11, "("), (5, 10, "="),
                 (10, 10, "("), (1, 10, ")"), (14, 10, "="), (5, 23, "="), (10, 23, "("), (5, 24, "="), (10, 24, "("),
                 (5, 29, ")"), (10, 29, "=")],
    "wound": [(x, 1, "nm"[x % 2]) for x in range(4, 12)] + [(7, 3, ")"), (8, 3, "=")]
             + [(x, y, "om"[y % 2]) for y in (9, 10, 11) for x in (0, 1, 2, 13, 14, 15)]
             + [(7, 12, "]"), (8, 12, ")"), (7, 13, ")"), (8, 13, "=")]
             + [(x, y, "nl"[x % 2]) for y in (22, 24) for x in range(4, 12)] + [(x, 28, "nl"[x % 2]) for x in range(4, 12)],
    "seamed": [(7, y, ")") for y in range(0, 4)] + [(8, y, "=") for y in range(0, 4)]
              + [(5, y, "=") for y in range(9, 18)] + [(10, y, "(") for y in range(9, 18)] + [(6, 9, "="), (9, 9, "(")]
              + [(7, 11, "]"), (8, 11, ")")] + [(5, y, "=") for y in range(21, 31)] + [(10, y, "(") for y in range(21, 31)],
}
PLATE = {"plated": RAMPS["Casing"], "wound": RAMPS["Steel"], "seamed": RAMPS["Silver"]}


def plated(source, ramp):
    """The game's iron on a ramp of ours, a share a shade; dark casing keeps its lightest shades."""
    image = source.copy()
    shades = sorted({luminance(p[:3]) for p in pixels(source) if p[3]})
    for x in range(image.width):
        for y in range(image.height):
            r, g, b, a = source.getpixel((x, y))
            if a:
                share = (luminance((r, g, b)) - shades[0]) / max(shades[-1] - shades[0], 1e-6)
                image.putpixel((x, y), on_ramp(ramp, share) + (255,))
    return image


def laid(image, spots, crystal):
    out = image.copy()
    for x, y, letter in spots:
        assert image.getpixel((x, y))[3], f"laid at {x}, {y}, where the armour has a hole"
        out.alpha_composite(painted([letter], crystal), (x, y))
    return out


def icon(look, piece, crystal):
    return laid(plated(vanilla(f"iron_{piece}", "item"), PLATE[look]), HELD[look][piece], crystal)


def figure(look, crystal):
    """A player from ahead with all four pieces on, cut out of the game's two armour layers."""
    outer, inner = (plated(vanilla(f"iron_layer_{n}", "models/armor"), PLATE[look]) for n in (1, 2))
    page = Image.new("RGBA", (16, 32), (0, 0, 0, 0))
    draw = ImageDraw.Draw(page)
    skin, cloth = KEY["W"], KEY["1"]
    draw.rectangle((4, 0, 11, 7), fill=skin)
    draw.rectangle((0, 8, 15, 19), fill=cloth)
    draw.rectangle((4, 20, 11, 31), fill=cloth)
    for x in (5, 9):
        draw.line((x, 4, x + 1, 4), fill=KEY["Y"])
        draw.point((x + (x == 5), 4), fill=KEY["0"])

    def part(layer, box, to):
        cut = layer.crop(box)
        page.alpha_composite(cut, to)
        return cut

    leg = part(inner, (4, 20, 8, 32), (4, 20))
    page.alpha_composite(leg.transpose(Image.FLIP_LEFT_RIGHT), (8, 20))
    part(inner, (20, 20, 28, 32), (4, 8))
    boot = part(outer, (4, 20, 8, 32), (4, 20))
    page.alpha_composite(boot.transpose(Image.FLIP_LEFT_RIGHT), (8, 20))
    part(outer, (20, 20, 28, 32), (4, 8))
    arm = part(outer, (44, 20, 48, 32), (0, 8))
    page.alpha_composite(arm.transpose(Image.FLIP_LEFT_RIGHT), (12, 8))
    part(outer, (8, 8, 16, 16), (4, 0))
    return laid(page, WORN[look], crystal)


TOOLS = {
    "Resonant Drill": ("mines, 1 x 1, 3 x 3 or a whole vein", [("1  spiral cone", cone), ("2  tuning fork", fork),
                                                              ("3  core bit", core)]),
    "Arc Saw": ("fells a whole tree, mows leaves and plants", [("1  chain", chain), ("2  disc", disc),
                                                              ("3  arc in a bow", bow)]),
    "Coil Gun": ("an arc that jumps from mob to mob", [("1  long, three coils", rifle), ("2  short, one ball", pistol),
                                                       ("3  two rails", rails)]),
}
ARMOUR = [("1  dark casing, the crystal in the chest", "plated"), ("2  steel, wound in copper", "wound"),
          ("3  silver, lit seams", "seamed")]


# ---------------------------------------------------------------- check()

def pieces_of(image):
    """How many separate pieces a picture falls into, corners counting as touching."""
    left = {(x, y) for x in range(image.width) for y in range(image.height) if image.getpixel((x, y))[3]}
    count = 0
    while left:
        count += 1
        edge = [left.pop()]
        while edge:
            x, y = edge.pop()
            for spot in [(x + dx, y + dy) for dx in (-1, 0, 1) for dy in (-1, 0, 1)]:
                if spot in left:
                    left.remove(spot)
                    edge.append(spot)
    return count


def apart(one, other):
    return sum(a != b for a, b in zip(pixels(one), pixels(other)))


def between_two(colour, ramp):
    return any(all(min(a, b) - 1 <= c <= max(a, b) + 1 for a, b, c in zip(low, high, colour))
               for low, high in zip(ramp, ramp[1:]))


def check(tools=None, icons=icon, figures=figure):
    allowed = {tuple(c) for ramp in [*RAMPS.values(), LEAD_GEM, NICKEL_GEM, LITHIUM_GEM] for c in ramp}
    for name, (_, looks) in (tools or TOOLS).items():
        seen = []
        for label, rows in looks:
            where = f"{name}, look {label}"
            drawn = {crystal: painted(rows(), crystal) for crystal in CRYSTALS}
            image = drawn["Lithium"]
            assert image.size == (16, 16), f"{where} is no 16x16 item"
            stray = {p[:3] for picture in drawn.values() for p in pixels(picture) if p[3]} - allowed
            assert not stray, f"{where} wears a colour off the ramps: {sorted(stray)}"
            assert pieces_of(image) == 1, f"{where} falls into {pieces_of(image)} pieces"
            left, top, right, bottom = image.getbbox()
            assert right - left >= 13 and bottom - top >= 13, f"{where} is small in its slot: {image.getbbox()}"
            assert sum(p[3] > 0 for p in pixels(image)) <= 150, f"{where} is a full square"
            for a in drawn:
                for b in drawn:
                    assert a >= b or apart(drawn[a], drawn[b]) >= 3, f"{where} looks the same with {a} and {b}"
            for other, theirs in seen:
                assert apart(image, theirs) >= 60, f"{where} and look {other} are nearly the same picture"
            seen.append((label, image))
    for part, picture in [(piece, lambda look, c, p=piece: icons(look, p, c)) for piece in PIECES] + [("figure", figures)]:
        seen = []
        for label, look in ARMOUR:
            image = picture(look, "Lithium")
            for p in pixels(image):
                assert not p[3] or p[:3] in allowed or part == "figure" \
                    or any(between_two(p[:3], ramp) for ramp in PLATE.values()), \
                    f"the {part} of look {label} wears a colour off the ramps: {p}"
            assert apart(image, picture(look, "Nickel")) >= 2, f"the {part} of look {label} does not show its crystal"
            for other, theirs in seen:
                assert apart(image, theirs) >= 40, f"the {part} of looks {other} and {label} is nearly the same picture"
            seen.append((label, image))


def selftest():
    def with_tool(rows):
        return {"tools": {"Mutant": ("", [("1", cone), ("2", rows)])}}

    def changed(rows, x, y, letter):
        rows = [list(row) for row in rows]
        rows[y][x] = letter
        return ["".join(row) for row in rows]

    def in_two():
        rows = fork()
        return ["".join("." if 6 <= (x + 15 - y) / 2 <= 7.5 else c for x, c in enumerate(row)) for y, row in enumerate(rows)]

    def blank(letters):
        return lambda: ["".join("2" if c in letters else c for c in row) for row in fork()]

    def off_the_ramps(look, piece, crystal):
        image = icon(look, piece, crystal)
        image.putpixel((8, 7), (0, 255, 0, 255))
        return image

    def over_a_hole(look, piece, crystal):
        return laid(icon(look, piece, crystal), [(0, 0, "e")], crystal)

    def one_look(look, piece, crystal):
        return icon("plated", piece, crystal)

    def no_crystal(look, piece, crystal):
        return icon(look, piece, "Lithium")

    cases = [
        ("the sheet as it is", {}, None),
        ("a tool in two pieces", with_tool(in_two), "falls into"),
        ("a small tool", with_tool(lambda: ["." * 16] * 6 + [row[:6] + "." * 10 for row in cone()[6:]]), "small in its slot"),
        ("a full square", with_tool(lambda: ["2" * 15 + ")"] * 16), "full square"),
        ("a tool that hides its crystal", with_tool(blank(GEM)), "looks the same with"),
        ("two looks nearly the same", with_tool(lambda: changed(cone(), 8, 8, "J")), "nearly the same picture"),
        ("armour off the ramps", {"icons": off_the_ramps}, "off the ramps"),
        ("something laid over a hole", {"icons": over_a_hole}, "has a hole"),
        ("armour in one look", {"icons": one_look}, "nearly the same picture"),
        ("armour that hides its crystal", {"icons": no_crystal}, "does not show its crystal"),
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

def slot(draw, page, image, x, y, by):
    """A picture in a slot of the game's inventory, by times as large."""
    size = 18 * by
    draw.rectangle((x, y, x + size - 1, y + size - 1), fill=(139, 139, 139))
    draw.rectangle((x, y, x + size - 1, y + by - 1), fill=(55, 55, 55))
    draw.rectangle((x, y, x + by - 1, y + size - 1), fill=(55, 55, 55))
    page.alpha_composite(image.resize((image.width * by, image.height * by), Image.NEAREST), (x + by, y + by))


def sheet():
    small, large, head = (ImageFont.load_default(size=n) for n in (13, 16, 22))
    margin, cell, row_h = 28, 372, 192
    page = Image.new("RGBA", (2 * margin + 3 * cell - 20, 64 + 3 * row_h + 306), PANEL)
    draw = ImageDraw.Draw(page)
    draw.text((margin, 14), "Tools and armour: three looks each, the crystal inside shows in its colour", fill=INK, font=head)
    for row, (name, (line, looks)) in enumerate(TOOLS.items()):
        y = 64 + row * row_h
        draw.text((margin, y), name, fill=INK, font=large)
        draw.text((margin + draw.textlength(name, font=large) + 12, y + 3), line, fill=MUTED, font=small)
        for column, (label, rows) in enumerate(looks):
            x = margin + column * cell
            draw.text((x, y + 26), label, fill=INK, font=small)
            page.alpha_composite(painted(rows(), "Lithium").resize((128, 128), Image.NEAREST), (x, y + 46))
            for n, crystal in enumerate(CRYSTALS):
                left, top = x + 144 + 92 * (n % 2), y + 46 + 66 * (n // 2)
                slot(draw, page, painted(rows(), crystal), left, top, 2)
                slot(draw, page, painted(rows(), crystal), left + 42, top + 18, 1)
                draw.text((left, top + 39), crystal, fill=MUTED, font=small)
    y = 64 + 3 * row_h
    draw.text((margin, y), "Flux armour", fill=INK, font=large)
    draw.text((margin + draw.textlength("Flux armour", font=large) + 12, y + 3),
              "four pieces, modules in each; the chestplate's crystal says how much it stops", fill=MUTED, font=small)
    for column, (label, look) in enumerate(ARMOUR):
        x = margin + column * cell
        draw.text((x, y + 26), label, fill=INK, font=small)
        page.alpha_composite(figure(look, "Lithium").resize((112, 224), Image.NEAREST), (x + 4, y + 50))
        for n, piece in enumerate(PIECES):
            slot(draw, page, icon(look, piece, "Lithium"), x + 136 + 78 * (n % 2), y + 50 + 78 * (n // 2), 4)
            slot(draw, page, icon(look, piece, "Lithium"), x + 136 + 20 * n, y + 214, 1)
        for n, crystal in enumerate(CRYSTALS):
            page.alpha_composite(figure(look, crystal).resize((32, 64), Image.NEAREST), (x + 226 + 30 * n, y + 210))
    out = CANDIDATES / "gear.png"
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
