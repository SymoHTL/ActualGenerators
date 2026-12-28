"""Candidates for the three stores: the layered tank,
the crystal vault and the warehouse. Three shapes for each at the four stops of its slider, seen
through their glass with something in them, and under them the blocks that stand inside. Run from
the repo root:

    python art/mockups/generate_storage_candidates.py              check(), one sheet
    python art/mockups/generate_storage_candidates.py --counts     the counts of every shape
    python art/mockups/generate_storage_candidates.py --selftest   check() on broken input

check() asserts what a sheet would otherwise have to be read for:
- the counts are the design note's (NOTE), and shell and inside together fill the whole box;
- a shape reads the same from all four sides but for the controller, and glass shows on each;
- every pixel of a block is on a ramp of art/palette.gpl and no full block has a hole;
- the three crystals of one look differ, and a crate shows more at every level.

--selftest runs check() on mutations put in from outside and prints RED only when check() failed
on the assertion meant for it.
"""

import math
import sys
from functools import lru_cache

from PIL import Image, ImageDraw, ImageFont

from generate_item_mockups import (CASING, COPPER, Canvas, FLUX, GOLD, LEAD_GEM, LEAD_METAL, LITHIUM_GEM,
                                   LITHIUM_METAL, NICKEL, NICKEL_GEM, STEEL)
from generate_new_machine_candidates import (CANDIDATES, INK, KEY, MUTED, PANEL, RAMPS, front, marked, pixels,
                                             shaded, texture)
from generate_ore_textures import palette

U = 16
STOPS = (3, 5, 7, 9)
SCALE = 0.6

SLUDGE = [(16, 11, 8), (30, 21, 15), (46, 33, 24), (64, 48, 35), (88, 68, 50)]
BRINE = [(70, 32, 18), (108, 52, 28), (146, 78, 42), (180, 110, 64), (210, 148, 100)]
ETHANOL = [(122, 104, 56), (170, 150, 92), (210, 192, 132), (232, 218, 168), (248, 240, 206)]
CRYSTALS = (("Lead", LEAD_GEM, LEAD_METAL), ("Nickel", NICKEL_GEM, NICKEL), ("Lithium", LITHIUM_GEM, LITHIUM_METAL))
RAMPS = {**RAMPS, "Nickel": NICKEL, "Sludge": SLUDGE, "Brine": BRINE, "Ethanol": ETHANOL, "Lead gem": LEAD_GEM,
         "Nickel gem": NICKEL_GEM, "Lithium gem": LITHIUM_GEM, "Lead metal": LEAD_METAL,
         "Lithium metal": LITHIUM_METAL}
# What the drawn tank holds, from the floor up: a ramp and its share of the inside's height.
LAYERS = ((BRINE, 0.30), (RAMPS["Blue"], 0.34), (ETHANOL, 0.20))


# ---------------------------------------------------------------- the shapes

def shell(edge):
    last = edge - 1
    return [(x, y, z) for x in range(edge) for y in range(edge) for z in range(edge)
            if 0 in (x, y, z) or last in (x, y, z)]


def framed(edge):
    """A: casing along the twelve edges, glass between them."""
    last = edge - 1
    return {spot: "casing" if sum(n in (0, last) for n in spot) >= 2 else "glass" for spot in shell(edge)}


def slotted(edge):
    """B: casing all round, a strip of glass up the middle of every side."""
    last, middle, half = edge - 1, edge // 2, 0 if edge < 7 else 1
    blocks = {}
    for x, y, z in shell(edge):
        along = x if z in (0, last) else z
        strip = 0 < y < last and abs(along - middle) <= half
        blocks[x, y, z] = "glass" if strip else "casing"
    return blocks


def banded(edge):
    """C: a floor and a crown of casing, glass walls between them."""
    return {(x, y, z): "casing" if y in (0, edge - 1) else "glass" for x, y, z in shell(edge)}


SHAPES = (("A", "casing frame, glass faces", framed), ("B", "casing, a glass strip up each side", slotted),
          ("C", "casing floor and crown, glass walls", banded))

# casing, glass, controller, inside; the design note's table quotes these.
NOTE = {
    "A": [(20, 5, 1, 1), (44, 53, 1, 27), (68, 149, 1, 125), (92, 293, 1, 343)],
    "B": [(22, 3, 1, 1), (86, 11, 1, 27), (158, 59, 1, 125), (302, 83, 1, 343)],
    "C": [(18, 7, 1, 1), (50, 47, 1, 27), (98, 119, 1, 125), (162, 223, 1, 343)],
}


def built(shape, edge):
    blocks = dict(shape(edge))
    blocks[edge // 2, 1, edge - 1] = "controller"
    return blocks


def counts(blocks, edge):
    kinds = list(blocks.values())
    return (*(kinds.count(kind) for kind in ("casing", "glass", "controller")), (edge - 2) ** 3)


# ---------------------------------------------------------------- the blocks that stand inside

def flux_crystal_art(gem, metal):
    """The Flux Crystal as it was when this sheet was made: a cut gem in a cup of its metal."""
    c = Canvas()
    body = (
        (7, 2, 8, 2),
        (6, 3, 9, 3),
        (5, 4, 10, 5),
        (4, 6, 11, 9),
        (5, 10, 10, 11),
        (6, 12, 9, 12),
        (7, 13, 8, 13),
    )
    for x0, y0, x1, y1 in body:
        c.rect(x0, y0, x1, y1, gem[2])

    # Facets: a lit left shoulder, a shadowed right one, and a highlight down the middle.
    c.rect(6, 4, 7, 5, gem[3])
    c.rect(5, 6, 6, 9, gem[3])
    c.rect(9, 6, 10, 9, gem[1])
    c.rect(8, 10, 9, 11, gem[1])
    c.vline(7, 3, 12, gem[4])
    c.dot(8, 4, gem[4])
    c.dot(8, 9, gem[4])

    # Girdle, so the silhouette does not bleed into a bright inventory background.
    c.hline(7, 8, 13, gem[0])
    c.dot(4, 6, gem[0])
    c.dot(4, 9, gem[0])
    c.dot(11, 6, gem[0])
    c.dot(11, 9, gem[0])

    # The cup: the gem's lower three rows in the metal, lit from the top left like the gem, and
    # the two ends of the girdle above it turned into the cup's rim.
    c.rect(5, 10, 10, 11, metal[2])
    c.rect(6, 12, 9, 12, metal[1])
    c.rect(7, 13, 8, 13, metal[0])
    c.rect(5, 10, 6, 10, metal[4])
    c.rect(7, 10, 8, 10, metal[3])
    c.dot(10, 10, metal[1])
    c.dot(5, 11, metal[3])
    c.dot(10, 11, metal[0])
    c.dot(9, 11, metal[1])
    c.dot(4, 9, metal[1])
    c.dot(11, 9, metal[0])
    return c


def cased_gem(gem, metal):
    """Look 2: a glass cube in a frame of its metal, the crystal in the middle of it."""
    c = Canvas()
    c.rect(0, 0, 15, 15, metal[1])
    c.rect(1, 1, 14, 14, gem[0])
    c.hline(0, 15, 0, metal[3])
    c.vline(0, 0, 15, metal[3])
    c.hline(0, 15, 15, metal[0])
    c.vline(15, 1, 15, metal[0])
    c.img.alpha_composite(flux_crystal_art(gem, metal).img)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        c.dot(x, y, metal[4])
    return c.img


def racked(gem, metal):
    """Look 3: four cells in a rack of its metal."""
    c = Canvas()
    c.rect(0, 0, 15, 15, metal[2])
    c.hline(0, 15, 0, metal[4])
    c.vline(0, 0, 15, metal[3])
    c.hline(0, 15, 15, metal[0])
    c.vline(15, 0, 15, metal[1])
    for x in (2, 9):
        for y in (2, 9):
            c.rect(x - 1, y - 1, x + 5, y + 5, metal[0])
            c.rect(x, y, x + 4, y + 4, gem[2])
            c.hline(x, x + 4, y, gem[3])
            c.vline(x, y, y + 4, gem[3])
            c.dot(x + 1, y + 1, gem[4])
            c.dot(x + 2, y + 1, gem[4])
            c.hline(x + 1, x + 4, y + 4, gem[1])
            c.vline(x + 4, y + 1, y + 4, gem[1])
    c.hline(1, 14, 8, metal[1])
    c.vline(8, 1, 14, metal[1])
    return c.img


@lru_cache(None)
def standing(which):
    """Look 1: the gem itself, standing in a cradle of its metal."""
    _, gem, metal = CRYSTALS[which]
    voxels = {}
    for x in range(16):
        for z in range(16):
            across = max(abs(x - 7.5), abs(z - 7.5))
            if across < 6:
                voxels[x, 0, z] = metal[1]
            if across < 5:
                voxels[x, 1, z] = metal[3]
            claw = 3.4 < abs(x - 7.5) < 5 and 3.4 < abs(z - 7.5) < 5
            for y in range(2, 6):
                if claw:
                    voxels[x, y, z] = metal[4 if y == 5 else 2]
            for y in range(2, 16):
                wide = 1.2 + (y - 2) * 0.8 if y < 6 else 4.4 if y < 11 else 4.4 - (y - 10) * 0.85
                off = abs(x - 7.5) + abs(z - 7.5)
                if off < wide * 1.42 and across < wide:
                    lit = z - x
                    shade = 4 if y > 12 and lit >= 0 else 3 if lit > 1 else 2 if lit > -3 else 1
                    voxels[x, y, z] = gem[shade]
    return modelled(voxels)


def modelled(voxels):
    image = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    for x, y, z in sorted(voxels, key=lambda p: (p[0] + p[2], p[1])):
        colour = voxels[x, y, z] + (255,)
        sx, sy = 15 + x - z, (x + z) // 2 + 15 - y
        for px, py, by in ((sx, sy, 1), (sx + 1, sy, 1), (sx, sy + 1, 0.86), (sx + 1, sy + 1, 0.64)):
            if 0 <= px < 32 and 0 <= py < 32:
                image.putpixel((px, py), shaded(colour, by))
    return image


def steel_crate(level):
    """Look 1: a steel box, its window filling up with goods."""
    c = Canvas()
    c.rect(0, 0, 15, 15, STEEL[1])
    c.hline(0, 15, 0, STEEL[3])
    c.vline(0, 0, 15, STEEL[3])
    c.hline(0, 15, 15, STEEL[0])
    c.vline(15, 0, 15, STEEL[0])
    c.rect(1, 1, 14, 14, STEEL[2])
    c.rect(3, 3, 12, 12, CASING[0])
    goods(c, level)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        c.dot(x, y, STEEL[4])
    return c.img


def goods(c, level):
    """Boxes in a window of 10x10, three to a row, one row a level."""
    for row in range(level):
        top = 10 - 3 * row
        for n, x in enumerate((3, 6, 9)):
            wide = 2 if n < 2 else 3
            ramp = GOLD if (n + row) % 2 else COPPER
            c.rect(x, top, x + wide, top + 2, ramp[2])
            c.hline(x, x + wide, top, ramp[3])
            c.vline(x + wide, top, top + 2, ramp[1])
            c.hline(x, x + wide, top + 2, ramp[1])
    if level == 3:
        c.hline(3, 12, 3, GOLD[1])


def plank_crate(level):
    """Look 2: boards and steel corners, a blue gauge down the middle."""
    c = Canvas()
    for y in range(16):
        c.hline(0, 15, y, COPPER[(2, 2, 2, 0)[y % 4]])
        if y % 4 == 0:
            c.hline(0, 15, y, COPPER[3])
    for x0, y0 in ((0, 0), (12, 0), (0, 12), (12, 12)):
        c.rect(x0, y0, x0 + 3, y0 + 3, STEEL[2])
        c.hline(x0, x0 + 3, y0, STEEL[3])
        c.hline(x0, x0 + 3, y0 + 3, STEEL[0])
    c.rect(6, 2, 9, 13, STEEL[1])
    c.rect(7, 3, 8, 12, CASING[0])
    if level:
        c.rect(7, 13 - (0, 3, 7, 10)[level], 8, 12, FLUX[3])
        c.hline(7, 8, 13 - (0, 3, 7, 10)[level], FLUX[4])
    return c.img


def mesh_crate(level):
    """Look 3: an open steel mesh with the goods behind it."""
    c = Canvas()
    c.rect(0, 0, 15, 15, CASING[0])
    c.rect(3, 3, 12, 12, CASING[0])
    goods(c, level)
    for n in (0, 15):
        c.hline(0, 15, n, STEEL[2 if n == 0 else 0])
        c.vline(n, 0, 15, STEEL[2 if n == 0 else 0])
    c.rect(1, 1, 14, 2, STEEL[3])
    c.rect(1, 13, 14, 14, STEEL[1])
    c.rect(1, 1, 2, 14, STEEL[3])
    c.rect(13, 2, 14, 14, STEEL[1])
    for x in (5, 8, 11):
        c.vline(x - 1, 3, 12, STEEL[2])
    return c.img


CRYSTAL_LOOKS = (("1  standing gem", None), ("2  in a glass cube", cased_gem), ("3  cell rack", racked))
CRATE_LOOKS = (("1  steel box, window", steel_crate), ("2  boards, blue gauge", plank_crate),
               ("3  open mesh", mesh_crate))


# ---------------------------------------------------------------- the controllers' fronts

def tank_front():
    """Three fluids, one on the other."""
    c = Canvas()
    c.img.paste(front([
        "00000000",
        "00000000",
        "00000000",
        "00000000",
        "00000000",
        "00000000",
        "00000000",
        "00000000",
    ]))
    for y, ramp, shade in ((4, ETHANOL, 4), (5, ETHANOL, 2), (6, RAMPS["Blue"], 4), (7, RAMPS["Blue"], 2),
                           (8, RAMPS["Blue"], 1), (9, BRINE, 3), (10, BRINE, 1)):
        c.hline(5, 10, y, ramp[shade])
    return c.img


def vault_front():
    """A lattice of crystals."""
    c = Canvas()
    c.img.paste(front(["00000000"] * 8))
    for x, y, gem in ((5, 4, LEAD_GEM), (8, 4, NICKEL_GEM), (5, 7, NICKEL_GEM), (8, 7, LITHIUM_GEM)):
        c.rect(x, y, x + 1, y + 1, gem[3])
        c.dot(x, y, gem[4])
        c.dot(x + 1, y + 1, gem[1])
        c.hline(x, x + 1, y + 2, gem[0])
    return c.img


def warehouse_front():
    """Boxes stacked on a shelf."""
    return front([
        "00000000",
        "00IIH000",
        "00IHG000",
        "0ddddddd",
        "nnm0IIHH",
        "nml0IHHG",
        "nml0HHGG",
        "dddddddd",
    ])


# ---------------------------------------------------------------- drawing

def one_face(which, tile, by, down=0):
    """One face of a block as a 32x32 picture: 'top', 'left' (+z) or 'right' (+x)."""
    image = Image.new("RGBA", (2 * U, 2 * U + 16), (0, 0, 0, 0))
    for a in range(U):
        for b in range(U):
            pixel = tile.getpixel((a, b))
            if not pixel[3]:
                continue
            pixel = shaded(pixel, by)
            if which == "left":
                image.putpixel((a, 8 + a // 2 + b), pixel)
            elif which == "right":
                image.putpixel((U + a, 15 - a // 2 + b), pixel)
            else:
                for more in (0, 1):
                    x = U - 1 + a - b + more
                    if x < 2 * U:
                        image.putpixel((x, (a + b) // 2 + down), pixel)
    return image


LIGHT = {"top": 1, "left": 0.86, "right": 0.64}


@lru_cache(None)
def solid_block(name):
    top, side = (texture(f"{name}_top_formed") if name == "pressure_casing" else texture(f"{name}_formed"),
                 texture(f"{name}_formed"))
    image = Image.new("RGBA", (32, 48), (0, 0, 0, 0))
    for which, tile in (("top", top), ("left", side), ("right", side)):
        image.alpha_composite(one_face(which, tile, LIGHT[which]))
    return image


def cube(tile, ahead=None, top=None):
    image = Image.new("RGBA", (32, 48), (0, 0, 0, 0))
    for which, face in (("top", top or tile), ("left", ahead or tile), ("right", tile)):
        image.alpha_composite(one_face(which, face, LIGHT[which]))
    return image


@lru_cache(None)
def pane(which):
    """Glass as it is seen through: a thin seam round the block, a streak, and hardly a tint."""
    tile = Image.new("RGBA", (16, 16), KEY["s"] + (26,))
    for n in range(16):
        for spot in ((n, 0), (0, n)):
            tile.putpixel(spot, KEY["s"] + (90,))
        for spot in ((n, 15), (15, n)):
            tile.putpixel(spot, KEY["q"] + (90,))
    for x in range(3, 8):
        tile.putpixel((x, 11 - x), KEY["t"] + (120,))
        tile.putpixel((x + 1, 11 - x), KEY["t"] + (70,))
    return one_face(which, tile, LIGHT[which])


def layer_at(height, inside):
    """The ramp that stands `height` pixels over the floor of an inside of `inside` pixels."""
    under = 0
    for ramp, share in LAYERS:
        under += share * inside
        if height < under:
            return ramp, height + 1 >= under
    return None, False


@lru_cache(None)
def fluid_side(which, course, inside):
    tile = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for row in range(16):
        ramp, surface = layer_at(course * 16 + 15 - row, inside)
        if ramp:
            for x in range(16):
                shade = 4 if surface else 3 if (x * 5 + row * 3) % 23 == 0 else 2
                tile.putpixel((x, row), ramp[shade] + (255,))
    return one_face(which, tile, LIGHT[which])


@lru_cache(None)
def fluid_top(down):
    tile = Image.new("RGBA", (16, 16), LAYERS[-1][0][4] + (255,))
    for x in range(16):
        for y in range(16):
            if (x * 7 + y * 5) % 19 == 0:
                tile.putpixel((x, y), LAYERS[-1][0][3] + (255,))
    return one_face("top", tile, 1, down)


@lru_cache(None)
def crystal_block(look, which):
    if look == 0:
        image = Image.new("RGBA", (32, 48), (0, 0, 0, 0))
        image.alpha_composite(standing(which))
        return image
    _, gem, metal = CRYSTALS[which]
    return cube(CRYSTAL_LOOKS[look][1](gem, metal))


@lru_cache(None)
def crate_block(look, level):
    face = CRATE_LOOKS[look][1](level)
    lid = Canvas()
    ramp = COPPER if look == 1 else STEEL
    lid.rect(0, 0, 15, 15, ramp[2])
    lid.hline(0, 15, 0, ramp[3])
    lid.vline(0, 0, 15, ramp[3])
    lid.hline(0, 15, 15, ramp[1])
    lid.vline(15, 0, 15, ramp[1])
    lid.rect(3, 3, 12, 12, ramp[1])
    lid.rect(4, 4, 12, 12, ramp[3 if look != 1 else 2])
    return cube(face, None, lid.img)


class Store:
    def __init__(self, title, line, casing, ahead, inside):
        self.title, self.line, self.casing, self.ahead, self.inside = title, line, casing, ahead, inside


def fluids(edge, x, y, z):
    """The faces of the fluid at one block of the inside, for the sides one can see."""
    inside, course, last = (edge - 2) * 16, y - 1, edge - 2
    surface = sum(share for _, share in LAYERS) * inside
    faces = []
    if z == last:
        faces.append(fluid_side("left", course, inside))
    if x == last:
        faces.append(fluid_side("right", course, inside))
    if course * 16 < surface <= course * 16 + 16:
        faces.append(fluid_top(round(16 - (surface - course * 16))))
    return faces


def crystals(edge, x, y, z):
    kinds = (2,) if edge == 3 else (0, 1, 2)
    return [crystal_block(1, kinds[(x + z + y // 2) % len(kinds)])]


def crates(edge, x, y, z):
    return [crate_block(0, 2 if edge == 3 else (x * 5 + y * 3 + z * 7) % 4)]


STORES = [
    Store("Layered tank", "any hatch gives any fluid; the layers are only how it looks", "machine_casing", tank_front,
          fluids),
    Store("Crystal vault", "filled with Flux Crystals set as blocks", "pressure_casing", vault_front, crystals),
    Store("Warehouse", "filled with crates, one kind of item each", "polymer_decking", warehouse_front, crates),
]


def picture(store, shape, edge):
    blocks = built(shape, edge)
    size = 32 * edge
    image = Image.new("RGBA", (size, size + 16), (0, 0, 0, 0))
    last = edge - 1
    casing = solid_block(store.casing)
    around = texture(f"{store.casing}_formed")
    controller = cube(around, marked(store.ahead()))

    def put(sprite, x, y, z):
        image.alpha_composite(sprite, ((x - z + last) * U, (x + z) * U // 2 + (last - y) * U))

    spots = [(x, y, z) for x in range(edge) for y in range(edge) for z in range(edge)]
    for x, y, z in sorted(spots, key=lambda p: (p[0] + p[2], p[1])):
        kind = blocks.get((x, y, z))
        if kind is None:
            for sprite in store.inside(edge, x, y, z):
                put(sprite, x, y, z)
        elif kind == "glass":
            for which, near in (("top", y == last), ("left", z == last), ("right", x == last)):
                if near:
                    put(pane(which), x, y, z)
        else:
            hidden = all(blocks.get(n) in ("casing", "controller") for n in
                         ((x + 1, y, z), (x, y + 1, z), (x, y, z + 1)))
            if not hidden:
                put(controller if kind == "controller" else casing, x, y, z)
    return image.resize((round(image.width * SCALE), round(image.height * SCALE)), Image.LANCZOS)


# ---------------------------------------------------------------- check()

def check(shapes=None, crystal_looks=None, crate_looks=None, fronts=None, ramps=None):
    shapes, ramps = shapes or SHAPES, ramps or RAMPS
    crystal_looks, crate_looks = crystal_looks or CRYSTAL_LOOKS, crate_looks or CRATE_LOOKS
    in_file = palette({})
    for name, ramp in ramps.items():
        missing = [colour for colour in ramp if colour not in in_file]
        assert len(ramp) == 5 and not missing, f"the {name} ramp is not in art/palette.gpl: {missing}"
    allowed = {colour for ramp in ramps.values() for colour in ramp}

    for label, _, shape in shapes:
        rows = []
        for edge in STOPS:
            where = f"shape {label}, {edge} on a side"
            blocks, last = built(shape, edge), edge - 1
            assert len(blocks) + (edge - 2) ** 3 == edge ** 3, f"{where}: shell and inside do not fill the box"
            plain = shape(edge)
            for (x, y, z), kind in plain.items():
                assert plain.get((z, y, last - x)) == kind, f"{where} does not read the same from all four sides"
            assert any(kind == "glass" and spot[0] == last for spot, kind in blocks.items()), \
                f"{where}: nothing shows what is inside"
            rows.append(counts(blocks, edge))
        assert NOTE.get(label) == rows, f"shape {label}: the counts are not the note's:\n    {rows},"

    def full(name, image):
        assert image.size == (16, 16), f"{name} is not a 16x16 tile"
        assert all(p[3] == 255 for p in pixels(image)), f"{name} has a hole in it"
        stray = {p[:3] for p in pixels(image)} - allowed
        assert not stray, f"{name} wears a colour off the ramps: {sorted(stray)}"

    for name, image in fronts or [(store.title, store.ahead()) for store in STORES]:
        full(f"{name}'s front", image)
    for label, draw in crystal_looks:
        if draw is None:
            tiles = [standing(which) for which in range(3)]
        else:
            tiles = [draw(gem, metal) for _, gem, metal in CRYSTALS]
            for tile in tiles:
                full(f"crystal look {label}", tile)
        for n in range(3):
            apart = sum(a != b for a, b in zip(pixels(tiles[n]), pixels(tiles[(n + 1) % 3])))
            assert apart > 100, f"crystal look {label}: two crystals look the same"
    for label, draw in crate_looks:
        before = None
        for level in range(4):
            tile = draw(level)
            full(f"crate look {label}", tile)
            dark = sum(p[:3] == CASING[0] for p in pixels(tile))
            assert before is None or dark < before, f"crate look {label}: level {level} shows no more than the last"
            before = dark


def selftest():
    def with_hole(edge):
        blocks = framed(edge)
        del blocks[1, 1, 0]
        return blocks

    def one_sided(edge):
        blocks = framed(edge)
        blocks[0, 1, 1] = "casing"
        return blocks

    def shut(edge):
        return {spot: "casing" for spot in shell(edge)}

    def hollow(gem, metal):
        image = racked(gem, metal)
        image.putpixel((4, 4), (0, 0, 0, 0))
        return image

    def odd(level):
        image = steel_crate(level)
        image.putpixel((1, 5), (1, 2, 3, 255))
        return image

    cases = [
        ("the sheet as it is", {}, None),
        ("a wall with a block missing", {"shapes": [("A", "", with_hole)]}, "do not fill the box"),
        ("a shape with one side of its own", {"shapes": [("A", "", one_sided)]}, "from all four sides"),
        ("a shape without glass", {"shapes": [("A", "", shut)]}, "nothing shows what is inside"),
        ("another shape's counts", {"shapes": [("A", "", banded)]}, "not the note's"),
        ("a crystal with a hole", {"crystal_looks": [("3", hollow)]}, "has a hole in it"),
        ("three crystals alike", {"crystal_looks": [("3", lambda gem, metal: racked(LEAD_GEM, LEAD_METAL))]},
         "two crystals look the same"),
        ("a colour off the ramps", {"crate_looks": [("1", odd)]}, "off the ramps"),
        ("a crate that shows nothing", {"crate_looks": [("1", lambda level: steel_crate(1))]}, "no more than the last"),
        ("a ramp the palette lacks", {"ramps": {"Mutant": [(1, 2, 3)] * 5}}, "is not in art/palette.gpl"),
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
    margin, gap = 28, 14
    wide = [round(32 * edge * SCALE) for edge in STOPS]
    column = sum(wide) + 3 * gap + 40
    tall = round((32 * 9 + 16) * SCALE)
    row_h = tall + 66
    page = Image.new("RGBA", (2 * margin + 3 * column - 40, 60 + 3 * row_h + 370), PANEL)
    draw = ImageDraw.Draw(page)
    draw.text((margin, 14), "Stores: three shapes each, at 3, 5, 7 and 9 blocks on a side "
                            "(yellow edge: the controller)", fill=INK, font=head)
    for row, store in enumerate(STORES):
        y = 60 + row * row_h
        draw.text((margin, y), store.title, fill=INK, font=large)
        draw.text((margin + draw.textlength(store.title, font=large) + 12, y + 3), store.line, fill=MUTED, font=small)
        for n, (label, line, shape) in enumerate(SHAPES):
            x = margin + n * column
            draw.text((x, y + 24), f"{label}  {line}", fill=INK if row == 0 else MUTED, font=small)
            for edge, width in zip(STOPS, wide):
                image = picture(store, shape, edge)
                page.alpha_composite(image, (x, y + 44 + tall - image.height))
                x += width + gap
    y = 60 + 3 * row_h + 6
    draw.text((margin, y), "The Flux Crystal as a block (Lead, Nickel, Lithium)", fill=INK, font=large)
    for n, (label, _) in enumerate(CRYSTAL_LOOKS):
        x = margin + n * 330
        draw.text((x, y + 24), label, fill=INK, font=small)
        for which in range(3):
            block = crystal_block(n, which).crop((0, 0, 32, 32))
            page.alpha_composite(block.resize((96, 96), Image.NEAREST), (x + which * 88, y + 44))
            page.alpha_composite(block, (x + which * 40, y + 144))
    y += 184
    draw.text((margin, y), "The crate (empty, a third, two thirds, full)", fill=INK, font=large)
    for n, (label, _) in enumerate(CRATE_LOOKS):
        x = margin + n * 420
        draw.text((x, y + 24), label, fill=INK, font=small)
        for level in range(4):
            block = crate_block(n, level).crop((0, 0, 32, 32))
            page.alpha_composite(block.resize((96, 96), Image.NEAREST), (x + level * 94, y + 44))
            page.alpha_composite(block, (x + level * 40, y + 144))
    x = margin + 3 * 330 + 60
    y -= 184
    draw.text((x, y), "Controllers' fronts", fill=INK, font=large)
    for n, store in enumerate(STORES):
        page.alpha_composite(store.ahead().resize((96, 96), Image.NEAREST), (x + n * 116, y + 44))
        page.alpha_composite(store.ahead(), (x + n * 116, y + 148))
        draw.text((x + n * 116, y + 24), store.title, fill=INK, font=small)
    out = CANDIDATES / "stores.png"
    page.save(out)
    print(f"wrote {out} {page.size}")


def main():
    if "--counts" in sys.argv:
        for label, _, shape in SHAPES:
            print(f"    {label!r}: {[counts(built(shape, edge), edge) for edge in STOPS]},")
        return
    check()
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    sheet()


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    main()
