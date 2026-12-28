"""The Arc Suit in its three looks: the boxes it is worn as, their textures, what of them glows, and the icon
of every piece. Bulwark is the base look; Vector and Stormcaller are the customizations a player can choose.
Run from the repo root:

    python art/mockups/generate_arc_suit.py              check(), then every file
    python art/mockups/generate_arc_suit.py --selftest   check() on broken input

It writes, for each look:
- assets/actualgenerators/arc_suit/<look>.json: the boxes (item/gear/SuitShape reads them, client/ArcSuitModel bakes them), so a box
  and its place in the texture come out of one line here;
- textures/models/armor/arc_suit_<look>_<crystal>.png, "empty" without a crystal, and <...>_glow.png with what shines in the dark;
- textures/item/arc_<piece>/<look>_<crystal>.png, 16x16.

Coordinates are the player model's: one unit is one texel, y runs down, the face looks towards -z, the right arm is at -x. A box
belongs to a part (head, body, arm, leg) and moves with it. A limb's box is written for the RIGHT limb and mirrored to the left.

Letters: 0 to 6 metal from dark to light, a to e the crystal's light (c, d and e shine), p to t copper.
"""

import json
import math
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/actualgenerators"

PIECES = ("helmet", "chestplate", "leggings", "boots")
PARTS = ("head", "body", "right_arm", "left_arm", "right_leg", "left_leg")
WIDTH, HEIGHT = 128, 64
SHINES = "cde"
FACES = ("front", "back", "right", "left", "top", "bottom")
# No box stands higher than this over the neck, so nobody in the suit reaches into the ceiling of a passage two blocks high:
# a player is drawn at 15/16, so two blocks are 34.1 texels, of which 24 are below the neck.
HIGHEST = -10.1
# How far the game lays a skin's outer layer round the body, and round the head.
SKIN, HAT = 0.25, 0.5


def ramp(text):
    return [tuple(int(shade[i:i + 2], 16) for i in (0, 2, 4)) for shade in text.split()]


LIGHTS = {
    "lead": ramp("1E2250 454EA8 7C88E8 B9C2FF F4F6FF"),
    "nickel": ramp("0A3A28 24965C 56CC84 B0F4C4 F2FFF4"),
    "silver": ramp("4A280A C47C20 EEB24C FFE4A2 FFFAEC"),
    "lithium": ramp("540E30 C83068 F06896 FFBED6 FFF4F8"),
    "darmstadtium": ramp("35125C 7A33BE B974F5 DFB8FF FBF3FF"),
}
CRYSTALS = tuple(LIGHTS)
# Without a crystal: dark glass as worn, and as an icon light enough to be read in a slot.
OUT = ramp("0E1116 181D24 262D37 333C48 414C5A")
OUT_ICON = ramp("1C222B 323C48 55616F 7D8B9B A9B6C4")
COPPER = ramp("2E170D 6E3620 B0633A DE935E F8CBA4")


# ---------------------------------------------------------------- a box

def grid(w, h, letter):
    return [[letter] * w for _ in range(h)]


def plate(w, h):
    """Metal: a light upper edge, softer sides, darker below, a dark foot."""
    rows = grid(w, h, "3")
    for y in range(h):
        for x in range(w):
            if y >= (h + 1) // 2 and h > 2:
                rows[y][x] = "2"
            if w > 2 and x in (0, w - 1) and y < h - 1:
                rows[y][x] = "4" if y < (h + 1) // 2 else "3"
    if h > 2:
        rows[h - 1] = ["1"] * w
    rows[0] = ["5" if 0 < x < w - 1 or w < 4 else "4" for x in range(w)]
    return rows


def under(w, h):
    """The cloth below the plates, in dark ribs."""
    return [["0" if y % 3 == 2 else "1"] * w for y in range(h)]


def glass(w, h):
    """Glass of hard light: a bright rim round a deep middle."""
    rows = grid(w, h, "b")
    for y in range(h):
        for x in range(w):
            if x in (0, w - 1) or y in (0, h - 1):
                rows[y][x] = "c"
            elif y > h // 2:
                rows[y][x] = "a"
    rows[0] = ["d"] * w
    return rows


def coil(w, h):
    return [["s" if y % 2 == 0 else "q"] * w for y in range(h)]


def light(w, h):
    rows = grid(w, h, "d")
    for y in range(h):
        for x in range(w):
            if 0 < x < w - 1 and 0 < y < h - 1 or w < 3 and h < 3:
                rows[y][x] = "e"
    return rows


KINDS = {"plate": plate, "under": under, "glass": glass, "coil": coil, "light": light}


class Box:
    """One box of the suit. `faces`: front, back, right, left, top, bottom and side (right and left) as rows of letters, a dot
    keeping what the kind paints. A right side is written as it is seen, its right edge ahead; a left one mirrors it."""

    def __init__(self, piece, part, at, size, kind="plate", grow=0.0, turn=None, pivot=None, name="", **faces):
        self.piece, self.part, self.at, self.size, self.kind, self.grow = piece, part, tuple(map(float, at)), size, kind, grow
        self.turn, self.pivot, self.name, self.faces = turn, tuple(map(float, pivot or at)), name, faces
        self.uv = None

    def paint(self, face):
        w, h, d = self.size
        width, height = {"front": (w, h), "back": (w, h), "right": (d, h), "left": (d, h), "top": (w, d), "bottom": (w, d)}[face]
        if face == "top" and self.kind == "plate":
            rows = grid(width, height, "3")
            rows[-1] = ["4"] * width
            for row in rows:
                row[0] = row[-1] = "4"
        elif face == "bottom" and self.kind in ("plate", "under"):
            rows = grid(width, height, "0")
        else:
            rows = [list(row) for row in (KINDS[self.kind](width, height) if self.kind in KINDS else grid(width, height, self.kind))]
        mine = self.faces.get(face) or (self.faces.get("side") if face in ("right", "left") else None)
        if mine is None:
            return rows
        mine = mine.split()
        if face == "left" and "left" not in self.faces:
            mine = [row[::-1] for row in mine]
        assert len(mine) == height and all(len(row) == width for row in mine), \
            f"{self.name}: the {face} is {width}x{height}, its map {[len(row) for row in mine]}"
        for y, row in enumerate(mine):
            for x, letter in enumerate(row):
                if letter != ".":
                    rows[y][x] = letter
        return rows

    def spots(self):
        """Where each face lies in the box's own unfolded texture, as the game unfolds one."""
        w, h, d = self.size
        return {"top": (d, 0, w, d), "bottom": (d + w, 0, w, d), "right": (0, d, d, h), "front": (d, d, w, h),
                "left": (d + w, d, d, h), "back": (2 * d + w, d, w, h)}

    def shining(self):
        return [face for face in FACES if any(letter in SHINES for row in self.paint(face) for letter in row)]


def plain(value):
    """A whole number without its point, and no nought below nought."""
    value = round(value, 3) + 0.0
    return int(value) if value == int(value) else value


class Look:
    def __init__(self, name, metal):
        self.name, self.metal, self.boxes = name, ramp(metal), []

    def add(self, piece, part, at, size, kind="plate", pair=False, **more):
        """`part` arm or leg: on the right one and mirrored on the left one. `pair`: on the head or the body, and mirrored."""
        part = {"arm": "right_arm", "leg": "right_leg"}.get(part, part)
        self.boxes.append((Box(piece, part, at, size, kind, **more), pair or part.startswith("right_")))

    def pack(self):
        """Lays the unfolded boxes on one picture, the tall ones first, each on the lowest free place."""
        taken = [[False] * WIDTH for _ in range(HEIGHT)]
        for box, _ in sorted(self.boxes, key=lambda entry: (-(entry[0].size[1] + entry[0].size[2]), -sum(entry[0].size))):
            w, h, d = box.size
            wide, high = 2 * (w + d), h + d
            box.uv = next(((x, y) for y in range(HEIGHT - high + 1) for x in range(WIDTH - wide + 1)
                           if not any(taken[j][i] for j in range(y, y + high) for i in range(x, x + wide))), None)
            assert box.uv, f"{self.name}: no room in the texture for {box.name}"
            for j in range(box.uv[1], box.uv[1] + high):
                taken[j][box.uv[0]:box.uv[0] + wide] = [True] * wide
        return self

    def listing(self):
        """Every box as the game bakes it, the mirrored ones written out."""
        out = []
        for box, twice in self.boxes:
            for left in (False, True) if twice else (False,):
                flip = -1 if left else 1
                row = {"piece": box.piece, "part": box.part.replace("right_", "left_") if left else box.part, "name": box.name,
                       "from": [-(box.at[0] + box.size[0]) if left else box.at[0], *box.at[1:]], "size": list(box.size),
                       "uv": list(box.uv), "grow": box.grow, "mirror": left, "shines": box.shining()}
                if box.turn:
                    row["pivot"] = [flip * box.pivot[0], *box.pivot[1:]]
                    row["turn"] = [box.turn[0], flip * box.turn[1], flip * box.turn[2]]
                out.append({key: [plain(value) for value in values] if key in ("from", "pivot") else values for key, values in row.items()})
        return out

    def letters(self, lights):
        return {**{str(i): shade for i, shade in enumerate(self.metal)}, **dict(zip("abcde", lights)), **dict(zip("pqrst", COPPER))}

    def textures(self, crystal):
        """The picture, and what of it shines. What shines is laid over the picture and added to it, so below it the picture is all but
        black: the two together are the colour that is written here."""
        letters = self.letters(LIGHTS.get(crystal, OUT))
        lit = crystal in LIGHTS
        picture, glow = (Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0)) for _ in range(2))
        for box, _ in self.boxes:
            for face, (fx, fy, _, _) in box.spots().items():
                for y, row in enumerate(box.paint(face)):
                    for x, letter in enumerate(row):
                        at = (box.uv[0] + fx + x, box.uv[1] + fy + y)
                        shines = lit and letter in SHINES
                        shade = tuple(v // 2 for v in letters["a"]) if shines else letters[letter]
                        picture.putpixel(at, shade + (255,))
                        if shines:
                            glow.putpixel(at, letters[letter] + (255,))
        return picture, glow if lit else None


# ---------------------------------------------------------------- the three looks

def cloth(look):
    """Below the plates the suit is closed: it goes round the skin with its outer layer, and round a slim arm as round a wide one."""
    look.add("chestplate", "body", (-4, 0, -2), (8, 12, 4), "under", grow=0.36, name="cloth, trunk")
    look.add("chestplate", "arm", (-3, -2, -2), (4, 12, 4), "under", grow=0.31, name="cloth, arm")
    look.add("leggings", "leg", (-2, 0, -2), (4, 12, 4), "under", grow=0.33, name="cloth, leg")


def bulwark():
    """A walking tank: broad shoulders, one slit of light, a reactor in the chest and two power packs on the back."""
    s = Look("bulwark", "0C0F14 191F28 2B3543 3F4C5E 66778E A9B8CA F0F5FA")
    cloth(s)
    s.add("helmet", "head", (-4, -8, -4), (8, 8, 8), grow=0.6, name="helmet",
          front="33333333 33333333 11111111 cdeeeedc 11111111 22222222 21111112 11111111",
          side="33333333 33333333 33333111 333331cd 22222111 22222222 22222221 11111111",
          back="45555554 43333334 43333334 32222223 32222223 21111112 12222221 11111111")
    s.add("helmet", "head", (-4.5, -9, -5.4), (9, 3, 4), name="brow", front="455555554 344444443 122222221", turn=(.12, 0, 0), pivot=(0, -7, -4))
    s.add("helmet", "head", (-2.5, -3, -5.7), (5, 3, 2), name="jaw", front="45554 31213 12121")
    s.add("helmet", "head", (-5.6, -4.4, -4.9), (2, 5, 5), pair=True, name="cheek", side="44444 33333 33333 .2222 ..111",
          front="44 33 33 22 11", top="33 33 33 33 33", turn=(0, .12, 0), pivot=(-4.6, -2, 0))
    s.add("helmet", "head", (-1, -10, -4), (2, 2, 9), name="ridge")
    s.add("chestplate", "body", (-5, -.5, -3.3), (10, 6, 6), name="breastplate",
          front="5555555555 4333333334 4333333334 3322222233 1222222221 1111111111",
          back="5555555555 4333333334 4322222234 3222222223 3211111123 1111111111")
    s.add("chestplate", "body", (-3, 1, -4.2), (6, 5, 1), name="reactor", front="455554 41dd13 3deed3 31dd13 122221")
    s.add("chestplate", "body", (-3.5, 5.6, -2.8), (7, 3, 5), name="belly plate", front="4444444 3222223 1111111")
    s.add("chestplate", "body", (-5, -2.8, 1.8), (10, 4, 2), grow=.07, name="collar, back")
    s.add("chestplate", "body", (-6, -2.2, -2.6), (2, 3, 6), pair=True, name="collar, side")
    s.add("chestplate", "arm", (-5, -4, -3.5), (6, 5, 7), name="shoulder", turn=(0, 0, .14), pivot=(-1, -2, 0),
          side="4555554 3333333 3333333 2cddc22 1111111", front="455555 333334 233333 222223 111111")
    s.add("chestplate", "arm", (-4, 1, -3), (5, 2, 6), name="shoulder, lower plate")
    s.add("chestplate", "arm", (-3.5, 4.2, -2.5), (5, 5, 5), grow=.1, name="forearm", side="45554 33333 2cdc2 22222 11111")
    s.add("chestplate", "body", (-3, 0, 3), (6, 8, 2), name="back unit", back="455554 433334 4cddc4 433334 322223 3cddc3 322223 111111")
    s.add("chestplate", "body", (-5.15, .4, 3), (2, 7, 3), pair=True, name="power pack", back="55 cd 11 cd 11 cd 11",
          side="555 cdd 111 cdd 111 cdd 111")
    s.add("leggings", "body", (-4, 9.4, -2), (8, 3, 4), grow=.6, name="belt", front="45555554 32444423 11111111")
    s.add("leggings", "leg", (-3.4, -.6, -2.8), (2, 5, 6), name="hip plate", side="455554 333333 3cddc3 222222 111111",
          turn=(0, 0, .1), pivot=(-2, 0, 0))
    s.add("leggings", "leg", (-2, .8, -3), (4, 4, 2), name="thigh plate")
    s.add("leggings", "leg", (-2, 4.8, -3.6), (4, 3, 2), name="knee", front="4554 2dd2 1111")
    # Boots of a deep diver: a wide cap over the toes with a slit like the visor's.
    s.add("boots", "leg", (-2.9, 6.8, -2.8), (5, 4, 5), grow=.05, name="shin", front="45554 33333 22222 11111", back="45554 33333 21d12 11111")
    s.add("boots", "leg", (-3.2, 9.4, -3), (5, 3, 6), name="foot", side="455554 333333 111111")
    s.add("boots", "leg", (-3.6, 9, -5.2), (6, 3, 3), name="toe cap", front="455554 1cddc1 122221", side="454 33d 111")
    return s


def vector():
    """A test pilot: a glass visor, a shield of hard light over each shoulder, folded vanes on the back."""
    s = Look("vector", "0B0E13 161B23 303B49 4C5A6C 7D8DA1 C3CFDC F8FBFE")
    cloth(s)
    s.add("helmet", "head", (-4, -8, -4), (8, 8, 8), grow=.6, name="helmet",
          side="45555555 dddddddd 33333333 33333333 22222222 22222222 22222222 11111111",
          back="45555554 dddddddd 33333333 33333333 22222222 22222222 12222221 11111111")
    s.add("helmet", "head", (-4, -8, -5), (8, 8, 4), grow=.68, name="faceplate", top="33333333 33333333 43333334 55555555",
          front="45555554 dddddddd bbbbbccb bbbbccbb abbbbbba 4abbbba4 34511543 12333321",
          side="4555 dddd 1bbb 1bbb 1abb 2222 2222 1111")
    s.add("helmet", "head", (-1, -9.4, -5), (2, 2, 10), name="ridge", front="55 dd", back="44 33")
    s.add("helmet", "head", (-5.3, -7.2, -1), (1, 3, 8), pair=True, name="fin", turn=(.14, -.12, 0), pivot=(-4.8, -5, 0),
          side="45555555 3cdddddd 11222222")
    s.add("chestplate", "body", (-4.5, -.5, -2.9), (9, 6, 6), name="breastplate",
          front="d5555555d 3d33333d3 33d333d33 322222223 222222222 111111111",
          back="455555554 433333334 433333334 322222223 222222222 111111111")
    s.add("chestplate", "body", (-1.5, 1, -3.7), (3, 3, 1), "light", name="core", front="ddd ded ddd")
    s.add("chestplate", "body", (-3, 5.8, -2.7), (6, 4, 1), name="belly plate", front="45dd54 32dd23 32dd23 11dd11")
    s.add("chestplate", "arm", (-3.8, -3.2, -2.6), (5, 5, 5), name="shoulder", turn=(0, 0, .12), pivot=(-1, -2, 0))
    s.add("chestplate", "arm", (-5.7, -4.6, -3.5), (1, 8, 7), "glass", name="shield of light", turn=(0, -.4, .2), pivot=(-4.6, -3, 0),
          side="ddddddd dbbbbbd cbbbbbd cbbbbbd cabbbbd caabbbd caaaabd ccccccd")
    s.add("chestplate", "arm", (-3.5, 4.2, -2.5), (5, 5, 5), name="forearm", side="45554 3ddd3 33333 22222 11111")
    s.add("chestplate", "body", (-1.5, .2, 2.6), (3, 8, 2), name="spine", back="454 3d3 3d3 3d3 2d2 2d2 2d2 111")
    s.add("chestplate", "body", (-4.6, .2, 3.4), (3, 11, 1), pair=True, name="folded vane", turn=(.2, 0, .2), pivot=(-3, 0, 3.4),
          front="454 333 333 333 333 222 222 222 222 222 111", back="454 3d3 3d3 3d3 3d3 2d2 2d2 2d2 2d2 2d2 111", side="5 3 3 3 3 2 2 2 2 2 1")
    s.add("leggings", "body", (-4, 9.8, -2), (8, 2, 4), grow=.5, name="belt", front="45555554 11111111")
    s.add("leggings", "leg", (-2.8, .4, -2.9), (4, 5, 5), name="thigh plate", front="4554 3333 3333 2222 1111", side="45d54 33d33 33d33 22d22 11111")
    s.add("leggings", "leg", (-2, 5.2, -3.3), (4, 3, 2), name="knee", front="4554 2dd2 1111")
    # Boots of a runner on light: a slim shin, a sole that shines, a fin swept back from the heel.
    s.add("boots", "leg", (-2, 7.2, -2), (4, 4, 4), grow=.5, name="shin", front="4554 3dd3 2dd2 1dd1", side="4554 3333 2222 1111")
    s.add("boots", "leg", (-2.6, 9.3, -4), (5, 2, 7), name="foot", front="45554 13331", side="4555555 1333333")
    s.add("boots", "leg", (-2.1, 11.2, -3.4), (4, 1, 6), "d", name="sole of light")
    s.add("boots", "leg", (-3.4, 5.6, 1), (1, 3, 6), name="heel fin", turn=(.35, 0, 0), pivot=(-2.7, 9, 1), side="555555 4ddddd 111111")
    return s


def stormcaller():
    """Someone who tames lightning: a bolt instead of a face, copper, two tesla coils over the shoulders."""
    s = Look("stormcaller", "0D0E11 1B1E23 2E333B 454C56 6D7784 ADB7C2 F4F7FA")
    cloth(s)
    s.add("helmet", "head", (-4, -8, -4), (8, 8, 8), grow=.6, name="helmet",
          front="33333333 33333333 11111111 11111111 11111111 11111111 22222222 11111111",
          side="45555554 33333333 33333333 22222222 22222222 22222222 22222222 11111111")
    s.add("helmet", "head", (-4, -7.4, -5.3), (8, 7, 2), grow=.3, name="faceplate",
          front="45555554 3333333d 3333dded 3eddd333 dd222222 22222222 12111121")
    s.add("helmet", "head", (-3, -9.4, -4.4), (6, 2, 8), name="cap")
    s.add("helmet", "head", (-5.6, -6, -2), (1, 4, 4), pair=True, name="ear disc", side="4554 4dd4 3dd3 1111")
    s.add("chestplate", "body", (-4.5, -.5, -3), (9, 7, 6), name="breastplate",
          front="455555554 433333334 433333334 322222223 322222223 222222222 111111111")
    s.add("chestplate", "body", (-2.5, .8, -4), (5, 5, 1), name="chest coil", front="1ssr1 sdddr sdedr rdddq 1rqq1", side="s r r r q")
    s.add("chestplate", "arm", (-4, -3.4, -3), (5, 5, 6), name="shoulder", turn=(0, 0, .1), pivot=(-1, -2, 0))
    s.add("chestplate", "arm", (-5.6, -3, -2.5), (1, 5, 5), name="insulator, inner", turn=(0, 0, .1), pivot=(-1, -2, 0),
          side="45554 43334 43334 32223 11111")
    s.add("chestplate", "arm", (-6.8, -2.6, -2), (2, 4, 4), name="insulator, outer", turn=(0, 0, .1), pivot=(-1, -2, 0),
          side="4554 4dd4 3dd3 1111")
    s.add("chestplate", "arm", (-3.5, 4, -2.5), (5, 5, 5), grow=.05, name="forearm", side="45554 33333 srrrs 22222 11111",
          front="45554 33333 srrrs 22222 11111", back="45554 33333 srrrs 22222 11111")
    s.add("chestplate", "body", (-4, -.6, 3), (8, 9, 3), name="back unit",
          back="45555554 43333334 3cd33dc3 43333334 32222223 2cd22dc2 32222223 22222222 11111111")
    lean = dict(pair=True, turn=(-.3, 0, -.6), pivot=(-3.2, 0, 4.8))
    s.add("chestplate", "body", (-4.7, -7, 3.3), (3, 7, 3), "coil", name="tesla coil", **lean)
    s.add("chestplate", "body", (-5.7, -8, 2.3), (5, 1, 5), name="coil head", side="55555", front="55555", back="55555", **lean)
    s.add("chestplate", "body", (-4.2, -10, 3.8), (2, 2, 2), "light", name="spark", **lean)
    s.add("leggings", "body", (-4, 9.4, -2), (8, 3, 4), grow=.6, name="belt", front="45555554 22ssss22 11111111")
    s.add("leggings", "leg", (-2.9, .2, -2.8), (5, 5, 5), name="thigh plate")
    s.add("leggings", "leg", (-2, 5, -3.4), (4, 3, 2), name="knee", front="4554 rddr 1111")
    # Boots that earth the wearer: copper wound round the shin between two discs, and a rod down the outer side
    # with a spark on it.
    s.add("boots", "leg", (-2.9, 6.6, -2.7), (5, 1, 5), grow=.12, name="upper disc", side="55555", front="55555", back="55555")
    s.add("boots", "leg", (-2.5, 7.7, -2.4), (4, 2, 4), "coil", grow=.3, name="winding")
    s.add("boots", "leg", (-2.9, 9.8, -4), (5, 2, 7), grow=.05, name="foot", front="45554 11111")
    s.add("boots", "leg", (-4.1, 6.4, -.9), (1, 5, 1), "s", name="earthing rod", top="e", side="d s r r q", front="d s r r q", back="d s r r q")
    return s


LOOKS = tuple(make().pack() for make in (bulwark, vector, stormcaller))


# ---------------------------------------------------------------- the icons: left halves, mirrored

def rows(text):
    return text.split()


ICONS = {
    "bulwark": {
        "helmet": rows("""
            ........ .......5 ...45555 ..455444 ..433333 ..422222 ..311111 ..cddeee
            ..311111 .4442455 .4332414 .4332414 .4332313 ..332313 ...22111 ........"""),
        "chestplate": rows("""
            ......44 .4555455 45555144 43333134 4333314d 4cdd31de 322221de 1111114d
            .1113322 ....2211 ....4555 ....3333 ....2222 .....111 ........ ........"""),
        "leggings": rows("""
            ........ ..455555 ..433344 ..322222 .4433331 .4333331 .4cd333. .322222.
            ..11111. ..4554.. ..3dd3.. ..2222.. ..1111.. ..2222.. ..1111.. ........"""),
        "boots": rows("""
            ........ ........ ...4554. ...4333. ...3222. ...1111. ...4554. ...3333.
            .455333. 4555432. cdddd22. 3222221. 1111111. ........ ........ ........"""),
    },
    "vector": {
        "helmet": rows("""
            ........ ....4445 ..445555 .4322222 .4333333 d4dddddd d32bbbbb 432bbbbb
            .32bbbbb .322abbb .3322aaa .3223333 ..222115 ..222222 ...11111 ........"""),
        "chestplate": rows("""
            ........ dd...455 cbd45555 cad43333 cad4333d cad333de cad322de cad1122d
            .cc11111 ....455d ....322d ....322d ....2222 .....111 ........ ........"""),
        "leggings": rows("""
            ........ ..455555 ..222222 ..d45541 ..d3333. ..d3333. ..d2222. ..11111.
            ..4554.. ..2dd2.. ..1111.. ..2222.. ..1111.. ..1111.. ........ ........"""),
        "boots": rows("""
            ........ ........ ...4554. ...4dd3. ...3dd3. ...3dd2. ...2dd2. ...1111.
            ..45554. .443333. 4333332. 2222221. ........ cdddddc. ........ ........"""),
    },
    "stormcaller": {
        "helmet": rows("""
            ........ ....4455 ...42222 ..422222 ..455555 ..433333 43433333 4d433333
            4d322222 31322222 .1322222 ..322222 ..222222 ..121112 ...11111 ........"""),
        "chestplate": rows("""
            .ee..... 4554.... .sss.... ..qqq... ...ss455 44554455 4d433433 4d4331ss
            31332sdd .1222rde ..111rdd ....1qrr ....4555 ....2222 .....111 ........"""),
        "leggings": rows("""
            ........ ..455555 ..222sss ..455441 ..43333. ..43333. ..32222. ..11111.
            ..4554.. ..rddr.. ..1111.. ..2222.. ..1111.. ..1111.. ........ ........"""),
        "boots": rows("""
            ........ ........ e....... d.45554. s..sssr. r..qqq.. s..sssr. r..qqq..
            s..sssr. r.45554. q433333. .322222. .111111. ........ ........ ........"""),
    },
}
# What is not the same on both sides: the glint in the visor, and the bolt.
OVER = {
    ("vector", "helmet"): {(11, 7): "c", (10, 7): "c", (10, 8): "c", (9, 8): "c"},
    ("stormcaller", "helmet"): {(x, y): letter for y, row in {5: "...........de...", 6: "........dded....", 7: "....dedddd......",
                                                             8: "...ded.........."}.items() for x, letter in enumerate(row) if letter != "."},
}
DARK_SLOT, GAME_SLOT = (0x12, 0x15, 0x1A), (0x8B, 0x8B, 0x8B)
RIM = {**dict.fromkeys("23456", "1"), **dict.fromkeys("qrst", "p")}


def contrast(one, other):
    def brightness(colour):
        part = [v / 255 / 12.92 if v <= 10 else ((v / 255 + .055) / 1.055) ** 2.4 for v in colour[:3]]
        return .2126 * part[0] + .7152 * part[1] + .0722 * part[2]
    a, b = brightness(one), brightness(other)
    return (max(a, b) + .05) / (min(a, b) + .05)


def icon(look, piece, crystal):
    """A piece as an item, its outline settled so that it stands clear of a dark slot and of the game's grey one."""
    letters = look.letters(LIGHTS.get(crystal, OUT_ICON))
    half = ICONS[look.name][piece]
    assert len(half) == 16 and all(len(row) == 8 for row in half), f"the map of the {look.name} {piece} is no 8x16"
    at = {(x, y): letter for y, row in enumerate(half) for x, letter in enumerate(row + row[::-1]) if letter != "."}
    at.update(OVER.get((look.name, piece), {}))

    def seen(x, y, ground):
        """Whether the outline there, or what is within two pixels of it, stands off this ground."""
        return any(contrast(letters[at[i, j]], ground) >= 3 for i in range(x - 2, x + 3) for j in range(y - 2, y + 3) if (i, j) in at)

    # The side away from the light gets a dark rim. A stroke one pixel wide keeps its colour, and what shines has none.
    shape = dict(at)
    for (x, y), letter in shape.items():
        right, below, left, above = ((x + 1, y) in at, (x, y + 1) in at, (x - 1, y) in at, (x, y - 1) in at)
        if not (right and below) and (right or left) and (below or above):
            at[x, y] = RIM.get(letter, letter)
    edge = [(x, y) for x, y in sorted(at, key=lambda p: (p[1], p[0]))
            if not all(q in at for q in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)))]
    for x, y in edge:
        if seen(x, y, DARK_SLOT):
            continue
        foot = (x, y + 1) not in at and (x, y - 1) in at
        if not foot and ((x - 1, y) not in at or (x, y - 1) not in at):
            spots = [(x, y)]
        elif not foot and (x + 1, y) not in at:
            # A lone dark pixel on the right is a corner; only a run of them is an edge that is lost.
            spots = [(x - 1, y)] if any((x, j) in at and (x + 1, j) not in at and not seen(x, j, DARK_SLOT) for j in (y - 1, y + 1)) else []
        else:
            a = b = x
            while at.get((a - 1, y - 1)) in ("1", "2", "3") and (a - 2, y - 1) in at:
                a -= 1
            while at.get((b + 1, y - 1)) in ("1", "2", "3") and (b + 2, y - 1) in at:
                b += 1
            spots = [(i, y - 1) for i in range(a, b + 1)]
        for spot in spots:
            if at.get(spot) in ("1", "2", "3"):
                at[spot] = "4"
    for x, y in edge:
        if (x + 1, y) in at and (x, y + 1) in at or seen(x, y, GAME_SLOT):
            continue
        at[x, y] = "a" if at[x, y] in "bcde" else "1" if at[x, y] in "3456" else at[x, y]
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for spot, letter in at.items():
        image.putpixel(spot, letters[letter] + (255,))
    return image


# ---------------------------------------------------------------- what the game gets

def drawn(looks=LOOKS):
    """Every file by its path under assets/actualgenerators: a picture, or the list of a look's boxes."""
    out = {}
    for look in looks:
        out[f"arc_suit/{look.name}.json"] = look.listing()
        for crystal in ("empty", *CRYSTALS):
            picture, glow = look.textures(crystal)
            out[f"textures/models/armor/arc_suit_{look.name}_{crystal}.png"] = picture
            if glow:
                out[f"textures/models/armor/arc_suit_{look.name}_{crystal}_glow.png"] = glow
            for piece in PIECES:
                out[f"textures/item/arc_{piece}/{look.name}_{crystal}.png"] = icon(look, piece, crystal)
    return out


def written(boxes):
    """A line a box, so that a change of one is one line in the history."""
    lines = ",\n    ".join(json.dumps(box) for box in boxes)
    return f'{{\n  "texture": [{WIDTH}, {HEIGHT}],\n  "boxes": [\n    {lines}\n  ]\n}}\n'


# ---------------------------------------------------------------- check()

def turned(point, turn):
    """ModelPart.translateAndRotate: about x first, then y, then z."""
    x, y, z = point
    a, b, c = turn
    y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
    x, z = x * math.cos(b) + z * math.sin(b), z * math.cos(b) - x * math.sin(b)
    return x * math.cos(c) - y * math.sin(c), x * math.sin(c) + y * math.cos(c), z


def corners(box):
    pivot, turn = box.get("pivot", (0, 0, 0)), box.get("turn", (0, 0, 0))
    for n in range(8):
        point = [span(box, i)[n >> i & 1] for i in range(3)]
        yield tuple(a + b for a, b in zip(turned([p - q for p, q in zip(point, pivot)], turn), pivot))


def span(box, axis):
    return box["from"][axis] - box["grow"], box["from"][axis] + box["size"][axis] + box["grow"]


def in_one_plane(one, other):
    """Two faces that look the same way within a twentieth of a texel of each other flicker where they lie over one another."""
    if any(one.get(key) != other.get(key) for key in ("part", "turn", "pivot")):
        return False
    for axis in range(3):
        over = [min(span(one, i)[1], span(other, i)[1]) - max(span(one, i)[0], span(other, i)[0]) for i in range(3) if i != axis]
        if min(over) > .05 and any(abs(span(one, axis)[end] - span(other, axis)[end]) < .04 for end in (0, 1)):
            return True
    return False


def silhouette(boxes, piece):
    """What a piece covers of the right leg, from ahead and from the side, in half texels."""
    out = set()
    for box in boxes:
        if box["piece"] == piece and box["part"] == "right_leg":
            at = list(corners(box))
            for axis in (0, 2):
                for a in range(-12, 12):
                    for y in range(0, 28):
                        if min(p[axis] for p in at) < a / 2 + .25 < max(p[axis] for p in at) and min(p[1] for p in at) < y / 2 + .25 < max(p[1] for p in at):
                            out.add((axis, a, y))
    return out


def outline(image, ground):
    """The share of an icon's rim that stands off this ground, itself or within two pixels."""
    full = {(x, y): image.getpixel((x, y)) for x in range(16) for y in range(16) if image.getpixel((x, y))[3]}
    rim = [(x, y) for x, y in full if any(q not in full for q in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)))]
    return sum(any(contrast(full[i, j], ground) >= 3 for i in range(x - 2, x + 3) for j in range(y - 2, y + 3) if (i, j) in full)
               for x, y in rim) / len(rim)


def apart(one, other):
    return sum(one.getpixel((x, y)) != other.getpixel((x, y)) for x in range(one.width) for y in range(one.height))


def check(files=None):
    files = files or drawn()
    names = [look.name for look in LOOKS]
    lists = {name: files[f"arc_suit/{name}.json"] for name in names}
    assert len(files) == len(names) * (1 + 11 + 24), f"{len(files)} files instead of {len(names) * 36}"
    for name, boxes in lists.items():
        pieces = {box["piece"] for box in boxes}
        assert pieces == set(PIECES), f"{name} has nothing for {set(PIECES) - pieces}"
    for n, name in enumerate(names):
        for other in names[:n]:
            differ = len(silhouette(lists[name], "boots") ^ silhouette(lists[other], "boots"))
            assert differ >= 60, f"the boots of {name} and {other} have nearly the same shape: {differ} half texels apart"
    for name, boxes in lists.items():
        used = {}
        for box in boxes:
            w, h, d = box["size"]
            u, v = box["uv"]
            assert 0 <= u and 0 <= v and u + 2 * (w + d) <= WIDTH and v + h + d <= HEIGHT, f"{name}: the {box['name']} lies outside its texture"
            for x in range(u, u + 2 * (w + d)):
                for y in range(v, v + h + d):
                    assert used.setdefault((x, y), box["name"]) == box["name"], f"{name}: {box['name']} and {used[x, y]} share a place in the texture"
        pictures = {crystal: files[f"textures/models/armor/arc_suit_{name}_{crystal}.png"] for crystal in ("empty", *CRYSTALS)}
        for crystal, picture in pictures.items():
            assert picture.size == (WIDTH, HEIGHT), f"{name}, {crystal}: the texture is {picture.size}"
            for box in boxes:
                w, h, d = box["size"]
                for fx, fy, fw, fh in Box(None, None, (0, 0, 0), (w, h, d)).spots().values():
                    assert all(picture.getpixel((box["uv"][0] + fx + x, box["uv"][1] + fy + y))[3] == 255 for x in range(fw) for y in range(fh)), \
                        f"{name}, {crystal}: a hole in the {box['name']}"
        for n, crystal in enumerate(CRYSTALS):
            glow = files[f"textures/models/armor/arc_suit_{name}_{crystal}_glow.png"]
            assert glow.size == (WIDTH, HEIGHT), f"{name}, {crystal}: what shines is {glow.size}"
            shining = {(x, y) for x in range(WIDTH) for y in range(HEIGHT) if glow.getpixel((x, y))[3]}
            told = set()
            for box in boxes:
                spots = Box(None, None, (0, 0, 0), box["size"]).spots()
                for face in box["shines"]:
                    fx, fy, fw, fh = spots[face]
                    told |= {(box["uv"][0] + fx + x, box["uv"][1] + fy + y) for x in range(fw) for y in range(fh)}
            assert shining and shining <= told, f"{name}, {crystal}: something shines on a face that is not drawn a second time"
            for other in CRYSTALS[:n]:
                assert apart(glow, files[f"textures/models/armor/arc_suit_{name}_{other}_glow.png"]) > 50, f"{name} shines alike with {crystal} and {other}"
        # In its own space a part's height is the player's, but for the arms, which hang two below the neck.
        for box in boxes:
            top = min(y for _, y, _ in corners(box)) + (2 if "arm" in box["part"] else 0)
            assert "leg" in box["part"] or top >= HIGHEST, f"{name}: the {box['name']} stands {-top:.1f} over the neck, more than {-HIGHEST}"
        # The skin and its outer layer stay below, a wide arm and a slim one.
        for part, at, size, least in (("head", (-4, -8, -4), (8, 8, 8), HAT), ("body", (-4, 0, -2), (8, 12, 4), SKIN),
                                      ("right_arm", (-3, -2, -2), (4, 12, 4), SKIN), ("right_leg", (-2, 0, -2), (4, 12, 4), SKIN)):
            assert any(box["part"] == part and "turn" not in box and all(span(box, i)[0] <= at[i] - least - .05 and span(box, i)[1] >= at[i] + size[i] + least + .05
                                                                         for i in range(3)) for box in boxes), f"{name}: the skin of the {part} shows"
    every = [(name, box) for name, boxes in lists.items() for box in boxes]
    for n, (name, one) in enumerate(every):
        for theirs, other in every[n + 1:]:
            # Two looks meet on one wearer in different pieces only.
            if name == theirs or one["piece"] != other["piece"]:
                assert not in_one_plane(one, other), f"the {one['name']} of {name} and the {other['name']} of {theirs} lie in one plane"
    for piece in PIECES:
        icons = {(name, crystal): files[f"textures/item/arc_{piece}/{name}_{crystal}.png"] for name in names for crystal in ("empty", *CRYSTALS)}
        for (name, crystal), image in icons.items():
            assert image.size == (16, 16), f"the icon of the {name} {piece} is {image.size}"
            for ground in (DARK_SLOT, GAME_SLOT):
                assert outline(image, ground) >= .85, f"the icon of the {name} {piece} ({crystal}) melts into a slot: {outline(image, ground):.2f}"
            for (theirs, their_crystal), other in icons.items():
                if (name, crystal) < (theirs, their_crystal):
                    least = 3 if name == theirs else 60
                    assert apart(image, other) >= least, f"the icons of the {piece} are alike: {name} {crystal}, {theirs} {their_crystal}"
    return files


def selftest():
    def broken(change):
        def make():
            files = drawn()
            change(files)
            return files
        return make

    def box(files, look, name):
        return next(one for one in files[f"arc_suit/{look}.json"] if one["name"] == name)

    def edit(look, name, **what):
        return broken(lambda files: box(files, look, name).update(what))

    def paint(path, x, y, colour):
        return broken(lambda files: files[path].putpixel((x, y), colour))

    def corner(look, name):
        one = box(drawn(), look, name)
        return one["uv"][0] + one["size"][2], one["uv"][1] + one["size"][2]

    armor, item = "textures/models/armor/arc_suit_", "textures/item/arc_"
    cases = [
        ("the files as they are", drawn, None),
        ("a glow missing", broken(lambda files: files.pop(armor + "vector_lead_glow.png")), "instead of 108"),
        ("a look without boots", broken(lambda files: files["arc_suit/vector.json"].__setitem__(
            slice(None), [one for one in files["arc_suit/vector.json"] if one["piece"] != "boots"])), "has nothing for {'boots'}"),
        ("a box outside the texture", edit("bulwark", "ridge", uv=[120, 60]), "lies outside its texture"),
        ("two boxes on one place", broken(lambda files: box(files, "bulwark", "ridge").update(uv=box(files, "bulwark", "knee")["uv"])), "share a place"),
        ("a hole in a plate", paint(armor + "bulwark_lead.png", *corner("bulwark", "breastplate"), (0, 0, 0, 0)), "a hole in the breastplate"),
        ("a light nobody draws", edit("bulwark", "reactor", shines=["back"]), "not drawn a second time"),
        ("two crystals alike", broken(lambda files: files.update({armor + "vector_nickel_glow.png": files[armor + "vector_lead_glow.png"]})), "shines alike"),
        ("a coil in the ceiling", edit("stormcaller", "spark", **{"from": [-4.2, -13, 3.8]}), "over the neck"),
        ("a hat that shows", edit("vector", "helmet", grow=.4), "the skin of the head shows"),
        ("two plates in one plane", edit("bulwark", "collar, back", grow=0), "lie in one plane"),
        ("two pairs of boots alike", broken(lambda files: files["arc_suit/vector.json"].__setitem__(
            slice(None), [one for one in files["arc_suit/vector.json"] if one["piece"] != "boots"]
            + [one for one in files["arc_suit/bulwark.json"] if one["piece"] == "boots"])), "nearly the same shape"),
        ("an icon that melts into the slot", broken(lambda files: files.update(
            {item + "boots/vector_lead.png": Image.new("RGBA", (16, 16), DARK_SLOT + (255,))})), "melts into a slot"),
        ("an icon that hides its look", broken(lambda files: files.update(
            {item + "helmet/vector_lead.png": files[item + "helmet/bulwark_lead.png"]})), "are alike"),
    ]
    good = True
    for name, make, message in cases:
        try:
            check(make())
            said = None
        except AssertionError as error:
            said = str(error)
        right = said is None if message is None else said is not None and message in said
        good &= right
        print(f"{'GREEN' if said is None else 'RED'}  {name}{'' if right else '  <-- WRONG: ' + str(said)}")
    return good


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    files = check()
    for name, what in files.items():
        path = ASSETS / name
        path.parent.mkdir(parents=True, exist_ok=True)
        if isinstance(what, Image.Image):
            what.save(path)
        else:
            path.write_text(written(what), encoding="utf-8", newline="\n")
    print(f"checked and wrote {len(files)} files")
    for look in LOOKS:
        boxes = look.listing()
        faces = sum(len(box["shines"]) for box in boxes)
        print(f"{look.name}: {len(boxes)} boxes, {', '.join(f'{sum(box["piece"] == piece for box in boxes)} {piece}' for piece in PIECES)};"
              f" {faces} faces are drawn a second time for their light")


if __name__ == "__main__":
    main()
