"""Textures of the three stores (design/world-storage-tools.md, sections 7 and 9): the crystal rack
in its five metals, a glass one sees through in three looks, the Crate, and the three controllers'
fronts, each laid the way the game joins them. Run from the repo root:

    python art/mockups/generate_store_textures.py              check(), then the two sheets to pick from
    python art/mockups/generate_store_textures.py --selftest   check() seen failing on broken textures

The picks of 2026-12-22 this draws: "3 cell rack with connectable textures", the steel box with a
window, and "C but the walls can be casing too (top and bottom have to be casings) hatches only
allowed at teh top and the bottom". The names in here are working names until he has picked them, so
no block texture is written yet, only the sheets.

A formed face is nine quads (client/ConnectedCasingModel): a rim two pixels wide, from the PANEL
where the wall runs on and from the block's own FORMED texture where it ends, and a middle that is
the panel or one of the detail tiles.
- A rack's cells stand eight pixels apart, bars and all, and the rim covers bars only: a wall of
  racks is one lattice, whichever way it is laid, and its edge cuts no cell.
- The glass is clear where there is nothing on it. Reactor Glass is "not see through" by his own
  word, so a store that shows what is in it needs a glass of its own.
- A rack joins racks of its own metal, a pane joins panes, a Crate joins Crates.

check() holds what a sheet would otherwise have to be read for:
- every texture is 16x16 and on its own ramps, and every ramp is in art/palette.gpl;
- a rack's panel repeats every eight pixels both ways, its rim leaves all sixteen pixels of all four
  cells alone, and no two metals look alike;
- a rack has no hole; a pane is at least two thirds open in its panel, and its frame has no gap;
- the lattice glass draws ONE line where two panes meet, the wired glass repeats both ways;
- a detail tile is its panel outside the middle twelve pixels, shows something, and no two are alike;
- a fuller Crate shows more, and its rim is the same at every level;
- a front carries its wall's two-pixel rim;
- a store's hatches stand in its floor and its crown only, and floor and crown are casing.

--selftest breaks one thing for each check and prints RED when check() failed on the assertion
meant for it.
"""

import sys
from functools import lru_cache
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

from generate_blast_furnace_textures import STEEL
from generate_ebf_textures import check_on_ramps, check_opaque, check_size
from generate_item_mockups import (CASING, COPPER, Canvas, DARMSTADTIUM, DARMSTADTIUM_GEM, FLUX, GOLD, LEAD_GEM, LEAD_METAL,
                                   LITHIUM_GEM, LITHIUM_METAL, NICKEL, NICKEL_GEM, SILVER, SILVER_GEM)
from generate_new_machine_candidates import INK, MUTED, PANEL, RAMPS, texture
from generate_new_machine_textures import CLEAR, SIZE, detail, dot, joined, on_wall, pixels, rgba
from generate_ore_textures import palette
from generate_refinery_reactor_candidates import GLASS
from generate_storage_candidates import (BRINE, ETHANOL, LAYERS, LIGHT, SLUDGE, STOPS, fluid_side, fluid_top, goods, one_face,
                                         tank_front, warehouse_front)

ROOT = Path(__file__).resolve().parents[2]
CANDIDATES = ROOT / "art/mockups/candidates"
CELLS = [n for n in range(SIZE) if n % 8 in (2, 3, 4, 5)]
RIM = [n for n in range(SIZE) if n < 2 or n > SIZE - 3]
METALS = (("lead", LEAD_GEM, LEAD_METAL), ("nickel", NICKEL_GEM, NICKEL), ("silver", SILVER_GEM, SILVER),
          ("lithium", LITHIUM_GEM, LITHIUM_METAL), ("darmstadtium", DARMSTADTIUM_GEM, DARMSTADTIUM))
LOOKS = ("framed", "lattice", "wired")
RACK_SHARES = (64, 14, 12, 10)
GLASS_SHARES = {"framed": (78, 13, 9), "lattice": (78, 13, 9), "wired": (100,)}


# ---------------------------------------------------------------- the rack

def cell_shade(x, y):
    """A cell's shade at x, y of its four by four: lit from the upper left, a glint in the corner."""
    if (x, y) in ((0, 0), (1, 0), (0, 1)):
        return 4
    if x == 0 or y == 0:
        return 3
    return 1 if x == 3 or y == 3 else 2 if x + y > 2 else 3


def rack_panel(gem, metal, lit=True):
    """Bars two pixels wide every eight, half of each on either side of a joint; between them a
    dark seat with a cell of four by four in it."""
    out = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    for x, y in pixels():
        u, v = x % 8, y % 8
        if u in (0, 7) or v in (0, 7):
            bright = (u == 7 or v == 7) and not (u == 0 or v == 0)
            crossing = u in (0, 7) and v in (0, 7)
            colour = metal[4 if u == 7 and v == 7 else 1 if crossing else 3 if bright else 2]
        elif u in (1, 6) or v in (1, 6):
            colour = metal[0]
        else:
            shade = cell_shade(u - 2, v - 2)
            colour = gem[shade] if lit else gem[max(shade - 2, 0)]
        dot(out, x, y, colour)
    return out


def rack_framed(gem, metal, lit=True):
    """The rack where the lattice ends: its outer bar closed, lit above and to the left."""
    out = rack_panel(gem, metal, lit)
    last = SIZE - 1
    for n in range(SIZE):
        dot(out, n, last, metal[0])
        dot(out, last, n, metal[0])
    for n in range(SIZE - 1):
        dot(out, n, 0, metal[4])
        dot(out, 0, n, metal[4])
    for n in range(1, last):
        dot(out, n, last - 1, metal[1])
        dot(out, last - 1, n, metal[1])
    for n in range(1, last - 1):
        dot(out, n, 1, metal[2])
        dot(out, 1, n, metal[2])
    return out


def rack_loose(gem, metal):
    """Standing in no vault: the same rack with its cells dark and a bolt in every corner."""
    out = rack_framed(gem, metal, False)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        dot(out, x, y, STEEL[4])
        dot(out, x + (1 if x == 1 else -1), y, metal[1])
    return out


def rack_details(gem, metal):
    """A copper bus from cell to cell, a cell at full glow, a readout on the crossing."""
    base = rack_panel(gem, metal)
    bus = base.copy()
    for n in range(3, 13):
        dot(bus, n, 7, COPPER[4 if n in (3, 12) else 3])
        dot(bus, n, 8, COPPER[1])
    for y in (6, 9):
        for x in (3, 4, 11, 12):
            dot(bus, x, y, COPPER[2])
    glow = base.copy()
    for x in range(10, 14):
        for y in range(2, 6):
            dot(glow, x, y, gem[4] if (x, y) not in ((13, 5), (13, 4), (12, 5)) else gem[3])
    board = detail(base, 5, 5, ("444444",
                                "4OO0N0",
                                "400000",
                                "4N0NN0",
                                "400000",
                                "111111"))
    return [bus, glow, board]


# ---------------------------------------------------------------- the glass

def clear():
    return Image.new("RGBA", (SIZE, SIZE), CLEAR)


def steel_edge(tile):
    """A window's frame: two pixels of steel all round, lit above and to the left."""
    out = tile.copy()
    last = SIZE - 1
    for n in range(SIZE):
        for x, y, colour in ((n, 0, STEEL[4]), (0, n, STEEL[4]), (n, 1, STEEL[2]), (1, n, STEEL[2])):
            dot(out, x, y, colour)
    for n in range(SIZE):
        for x, y, colour in ((n, last, STEEL[0]), (last, n, STEEL[0])):
            dot(out, x, y, colour)
    for n in range(1, last):
        for x, y, colour in ((n, last - 1, STEEL[2]), (last - 1, n, STEEL[2])):
            dot(out, x, y, colour)
    for n in range(2, last - 1):
        dot(out, n, 1, STEEL[1])
        dot(out, 1, n, STEEL[1])
    return out


def streak(tile, x, y, long, colour):
    """A glint running up to the right from x, y."""
    for n in range(long):
        dot(tile, x + n, y - n, colour)


def streaks(tile):
    """The two glints of a pane: a double one, and a short one low in a corner."""
    first, second = tile.copy(), tile.copy()
    streak(first, 4, 9, 6, GLASS[4])
    streak(first, 6, 9, 4, GLASS[3])
    streak(second, 8, 12, 4, GLASS[4])
    streak(second, 3, 5, 3, GLASS[3])
    return [first, second]


def glass(look):
    """(loose, formed, panel, details) of one look."""
    panel = clear()
    if look == "lattice":
        # One line a joint: a pane draws its right and its lower one, its neighbours the others.
        for n in range(SIZE):
            dot(panel, SIZE - 1, n, STEEL[1])
            dot(panel, n, SIZE - 1, STEEL[1])
    if look == "wired":
        for x, y in pixels():
            if (x + y) % 8 == 3 or (x - y) % 8 == 4:
                dot(panel, x, y, STEEL[1])
    details = [] if look == "wired" else streaks(panel)
    formed = steel_edge(panel)
    loose = steel_edge(details[0] if details else panel)
    return loose, formed, panel, details


# ---------------------------------------------------------------- the Crate

def crate(level, rim="closed"):
    """A steel box with a window on what is in it; its rim closed, or running on into the next Crate."""
    c = Canvas()
    c.rect(0, 0, 15, 15, STEEL[2])
    c.rect(2, 2, 13, 13, STEEL[1])
    c.hline(2, 13, 13, STEEL[3])
    c.vline(13, 2, 13, STEEL[3])
    c.rect(3, 3, 12, 12, CASING[0])
    goods(c, level)
    if rim == "closed":
        c.hline(0, 15, 0, STEEL[4])
        c.vline(0, 0, 15, STEEL[4])
        c.hline(0, 15, 15, STEEL[0])
        c.vline(15, 0, 15, STEEL[0])
        for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
            c.dot(x, y, STEEL[4])
    else:
        # A seam down the middle of the joint and a rivet where four meet.
        c.hline(0, 15, 15, STEEL[1])
        c.vline(15, 0, 15, STEEL[1])
        c.dot(15, 15, STEEL[4])
        c.dot(0, 0, STEEL[0])
    return c.img


# ---------------------------------------------------------------- the fronts

def vault_front():
    """Four cells of a rack behind a dark window, four chemistries."""
    c = Canvas()
    c.rect(4, 3, 11, 10, CASING[0])
    for x, y, gem in ((5, 4, LEAD_GEM), (8, 4, NICKEL_GEM), (5, 7, SILVER_GEM), (8, 7, DARMSTADTIUM_GEM)):
        c.rect(x, y, x + 2, y + 2, gem[2])
        c.hline(x, x + 1, y, gem[4])
        c.dot(x, y + 1, gem[3])
        c.hline(x, x + 2, y + 2, gem[0])
        c.vline(x + 2, y, y + 2, gem[0])
    c.dot(4, 12, CASING[0])
    c.dot(5, 12, FLUX[4])
    c.hline(6, 10, 12, FLUX[3])
    return c.img


WALLS = {"tank": "machine_casing", "vault": "pressure_casing", "depot": "polymer_decking"}
FRONTS = {"tank": tank_front, "vault": vault_front, "depot": warehouse_front}


# ---------------------------------------------------------------- everything

def everything():
    """name -> (image, its ramps)."""
    out = {}
    for name, gem, metal in METALS:
        ramps = (gem, metal, STEEL)
        out[f"{name}_rack"] = (rack_loose(gem, metal), ramps)
        out[f"{name}_rack_formed"] = (rack_framed(gem, metal), ramps)
        out[f"{name}_rack_panel"] = (rack_panel(gem, metal), ramps)
        for n, image in enumerate(rack_details(gem, metal), 1):
            out[f"{name}_rack_panel_{n}"] = (image, ramps + (COPPER, CASING, FLUX))
    for look in LOOKS:
        loose, formed, panel, details = glass(look)
        for suffix, image in (("", loose), ("_formed", formed), ("_panel", panel),
                              *((f"_panel_{n}", image) for n, image in enumerate(details, 1))):
            out[f"{look}_glass{suffix}"] = (image, (GLASS, STEEL))
    for level in range(4):
        out[f"crate_{level}"] = (crate(level), (STEEL, CASING, GOLD, COPPER))
        out[f"crate_{level}_panel"] = (crate(level, "open"), (STEEL, CASING, GOLD, COPPER))
    for store, wall in WALLS.items():
        ramps = tuple(RAMPS.values()) + (CASING, FLUX, STEEL, GOLD, COPPER, BRINE, ETHANOL, SLUDGE, LEAD_GEM, NICKEL_GEM,
                                         SILVER_GEM, DARMSTADTIUM_GEM)
        for suffix in ("", "_formed"):
            out[f"{store}_front{suffix}"] = (on_wall(rgba(FRONTS[store]()), texture(f"{wall}{suffix}"), bool(suffix)), ramps)
    return out


# ---------------------------------------------------------------- a store, block by block

WAYS = ("glass", "corners", "casing")


def store_blocks(edge, way):
    """What stands where, by his shape: floor and crown of casing with the hatches in them, walls of
    glass, of glass between corner posts, or of casing, and the controller over the floor's front."""
    last, middle = edge - 1, edge // 2
    blocks = {}
    for x in range(edge):
        for y in range(edge):
            for z in range(edge):
                if not (0 in (x, y, z) or last in (x, y, z)):
                    blocks[x, y, z] = "inside"
                elif y in (0, last):
                    blocks[x, y, z] = "casing"
                elif way == "casing" or way == "corners" and x in (0, last) and z in (0, last):
                    blocks[x, y, z] = "casing"
                else:
                    blocks[x, y, z] = "glass"
    blocks[middle, 1, last] = "controller"
    for spot in ((middle, 0, last), (last, 0, middle), (middle, last, last), (last, last, middle)):
        blocks[spot] = "hatch"
    return blocks


def check_store(blocks, edge, where):
    last = edge - 1
    assert len(blocks) == edge ** 3, f"{where}: {len(blocks)} blocks do not fill the box"
    for (x, y, z), kind in blocks.items():
        if y in (0, last):
            assert kind in ("casing", "hatch"), f"{where}: {kind} in the floor or the crown at {x},{y},{z}"
        else:
            assert kind != "hatch", f"{where}: a hatch in a wall at {x},{y},{z}"
    assert list(blocks.values()).count("controller") == 1, f"{where}: not one controller"


# ---------------------------------------------------------------- check()

def details_of(textures, panel):
    return [name for name in textures if name.startswith(f"{panel}_") and name[len(panel) + 1:].isdigit()]


def check(textures=None, colours=None, stores=None):
    textures = textures or everything()
    colours = colours or palette()
    for name, (image, ramps) in textures.items():
        check_size(name, image)
        # A front is let into its wall: what is not the front's is the wall's, which its own script checks.
        around = texture(name.replace(name.split("_")[0] + "_front", WALLS[name.split("_")[0]])) if "_front" in name else None
        check_on_ramps(name, image, ramps + ((tuple({around.getpixel(p)[:3] for p in pixels()}),) if around else ()))
        for ramp in ramps:
            missing = [colour for colour in ramp if colour not in colours]
            assert not missing, f"{name}: a ramp with {missing[0]} is not in art/palette.gpl"
        if "_glass" not in name:
            check_opaque(name, image)

    seen = {}
    for metal, _, _ in METALS:
        panel, formed = (textures[f"{metal}_rack_{kind}"][0] for kind in ("panel", "formed"))
        for x, y in pixels():
            here = panel.getpixel((x, y))
            assert here == panel.getpixel(((x + 8) % SIZE, y)) == panel.getpixel((x, (y + 8) % SIZE)), \
                f"{metal}_rack_panel does not repeat every eight pixels at {x},{y}"
            if x in CELLS and y in CELLS:
                assert here == formed.getpixel((x, y)), f"{metal}_rack_formed: its rim cuts a cell at {x},{y}"
        assert panel.tobytes() not in seen, f"{metal}'s rack looks like {seen.get(panel.tobytes())}'s"
        seen[panel.tobytes()] = metal

    for look in LOOKS:
        panel, formed = (textures[f"{look}_glass_{kind}"][0] for kind in ("panel", "formed"))
        open_ = sum(panel.getpixel(p)[3] == 0 for p in pixels())
        assert open_ * 3 >= SIZE * SIZE * 2, f"{look} glass hides what is behind it: {open_} pixels open"
        for x, y in pixels():
            if x in RIM or y in RIM:
                assert formed.getpixel((x, y))[3] == 255, f"{look}_glass_formed: a gap in the frame at {x},{y}"
    lattice = textures["lattice_glass_panel"][0]
    for n in range(SIZE - 1):
        lines = [bool(lattice.getpixel(p)[3]) for p in ((0, n), (SIZE - 1, n), (n, 0), (n, SIZE - 1))]
        assert lines == [False, True, False, True], f"lattice glass draws more or less than one line a joint at {n}"
    wired = textures["wired_glass_panel"][0]
    for x, y in pixels():
        assert wired.getpixel((x, y)) == wired.getpixel(((x + 8) % SIZE, y)) == wired.getpixel((x, (y + 8) % SIZE)), \
            f"wired glass does not repeat at {x},{y}"

    for panel in [name for name in textures if name.endswith("_panel")]:
        plain, tiles = textures[panel][0], []
        for name in details_of(textures, panel):
            image = textures[name][0]
            changed = [p for p in pixels() if image.getpixel(p) != plain.getpixel(p)]
            outside = [p for p in changed if p[0] in RIM or p[1] in RIM]
            assert not outside, f"{name} is not {panel} at {outside[0]}"
            assert len(changed) >= 6, f"{name} shows nothing: {len(changed)} pixels"
            assert image.tobytes() not in tiles, f"{name} is another detail over again"
            tiles.append(image.tobytes())

    for suffix in ("", "_panel"):
        before = None
        for level in range(4):
            image = textures[f"crate_{level}{suffix}"][0]
            dark = sum(image.getpixel(p)[:3] == CASING[0] for p in pixels())
            assert before is None or dark < before, f"crate_{level}{suffix} shows no more than the last"
            before = dark
            for p in pixels():
                if p[0] in RIM or p[1] in RIM:
                    assert image.getpixel(p) == textures[f"crate_0{suffix}"][0].getpixel(p), \
                        f"crate_{level}{suffix}: a rim of its own at {p}"

    for store, wall in WALLS.items():
        for suffix in ("", "_formed"):
            around = texture(f"{wall}{suffix}")
            for p in pixels():
                if p[0] in RIM or p[1] in RIM:
                    assert textures[f"{store}_front{suffix}"][0].getpixel(p) == around.getpixel(p), \
                        f"{store}_front{suffix}: its rim is not {wall}{suffix}'s at {p}"

    for edge in STOPS:
        for way in WAYS:
            check_store((stores or store_blocks)(edge, way), edge, f"walls of {way}, {edge} on a side")
    return textures


def selftest():
    def broken(name, change):
        textures = everything()
        image, ramps = textures[name]
        image = image.copy()
        image = change(image) or image
        textures[name] = (image, ramps)
        return dict(textures=textures)

    def spot(x, y, colour):
        return lambda image: image.putpixel((x, y), tuple(colour) + (255,) if len(colour) == 3 else colour)

    def moved(kind, place):
        def blocks(edge, way):
            out = store_blocks(edge, way)
            out[place(edge)] = kind
            return out
        return dict(stores=blocks)

    cases = [
        ("the textures as they are", {}, None),
        ("a colour of nobody's in a cell", broken("lead_rack_panel", spot(3, 3, (1, 2, 3))), "off its ramps"),
        ("a hole in a rack", broken("silver_rack_formed", spot(4, 4, CLEAR)), "a hole in a block"),
        ("a cell a shade off its neighbour", broken("nickel_rack_panel", spot(11, 3, NICKEL_GEM[0])), "does not repeat every eight"),
        ("a rim over a cell", broken("lithium_rack_formed", spot(2, 5, LITHIUM_METAL[4])), "its rim cuts a cell"),
        ("two metals alike", broken("silver_rack_panel", lambda image: None) | {"textures": {
            **everything(), "silver_rack_panel": (rack_panel(LEAD_GEM, LEAD_METAL), (LEAD_GEM, LEAD_METAL)),
            "silver_rack_formed": (rack_framed(LEAD_GEM, LEAD_METAL), (LEAD_GEM, LEAD_METAL))}}, "looks like lead's"),
        ("a pane filled in", broken("framed_glass_panel", lambda image: Image.new("RGBA", (SIZE, SIZE), GLASS[3] + (255,))),
         "hides what is behind it"),
        ("a gap in the frame", broken("wired_glass_formed", spot(1, 7, CLEAR)), "a gap in the frame"),
        ("two lines a joint", broken("lattice_glass_panel", spot(0, 5, STEEL[1])), "one line a joint"),
        ("a wire that stops", broken("wired_glass_panel", spot(3, 0, CLEAR)), "wired glass does not repeat"),
        ("a glint over the rim", broken("framed_glass_panel_1", spot(1, 8, GLASS[4])), "is not framed_glass_panel at"),
        ("a detail that shows nothing", broken("lead_rack_panel_2", lambda image: rack_panel(LEAD_GEM, LEAD_METAL)), "shows nothing"),
        ("one detail twice", broken("lead_rack_panel_2", lambda image: rack_details(LEAD_GEM, LEAD_METAL)[0]), "over again"),
        ("a Crate that fills to nothing", broken("crate_2", lambda image: crate(1)), "shows no more than the last"),
        ("a Crate with a rim of its own", broken("crate_2", spot(0, 7, STEEL[0])), "a rim of its own"),
        ("a front over its wall's rim", broken("vault_front_formed", spot(1, 1, GOLD[4])), "its rim is not pressure_casing_formed's"),
        ("a ramp the palette does not hold", dict(colours=[c for c in palette() if c != LEAD_GEM[2]]), "is not in art/palette.gpl"),
        ("glass in the crown", moved("glass", lambda edge: (0, edge - 1, 1)), "glass in the floor or the crown"),
        ("a hatch in a wall", moved("hatch", lambda edge: (0, 1, 1)), "a hatch in a wall"),
        ("a second controller", moved("controller", lambda edge: (0, 1, 1)), "not one controller"),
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


# ---------------------------------------------------------------- laying them as the game does

@lru_cache(None)
def drawn():
    """Ours and the walls' as `joined` reads them: name -> (directory, image)."""
    out = {name: (None, image) for name, (image, _) in everything().items()}
    for wall, details in (("machine_casing", 4), ("pressure_casing", 4), ("polymer_decking", 4)):
        for suffix in ("_formed", "_panel", *(f"_panel_{n}" for n in range(1, details + 1))):
            out[f"{wall}{suffix}"] = (None, texture(f"{wall}{suffix}"))
    return out


def middle_of(spot, shares):
    """Which middle tile a block wears: as often as its share, by a hash of where it stands."""
    x, y, z = spot
    at = ((x * 73856093) ^ (y * 19349663) ^ (z * 83492791)) * 2654435761 % 2 ** 32 / 2 ** 32 * 100
    for number, share in enumerate(shares):
        if at < share:
            return number
        at -= share
    return 0


# Per face as it is drawn: the neighbours past its left, right, upper and lower edge.
EDGES = {"left": ((-1, 0, 0), (1, 0, 0), (0, 1, 0), (0, -1, 0)), "right": ((0, 0, 1), (0, 0, -1), (0, 1, 0), (0, -1, 0)),
         "top": ((-1, 0, 0), (1, 0, 0), (0, 0, -1), (0, 0, 1))}
OUTWARD = {"left": (0, 0, 1), "right": (1, 0, 0), "top": (0, 1, 0)}


def plus(spot, way):
    return tuple(a + b for a, b in zip(spot, way))


@lru_cache(None)
def face(name, front, on, middle, which):
    """One face laid out of its nine quads and set into the picture's slant."""
    textures = dict(drawn())
    if name.startswith("crate_"):
        textures[f"{name}_formed"] = textures[name]
    tile = joined(textures, name, *on, middle=middle, frame=textures[front][1] if front else None)
    return one_face(which, tile, LIGHT[which])


class Picture:
    """Blocks set on a grid and drawn from the front left; `kinds` says what each is."""

    def __init__(self, kinds, walls, look="framed", fluid=False):
        self.kinds, self.walls, self.look, self.fluid = kinds, walls, look, fluid
        self.edge = max(max(spot) for spot in kinds) + 1

    def block(self, spot):
        """(texture, front texture or None, shares, group it joins)"""
        kind = self.kinds[spot]
        if kind in ("casing", "hatch", "controller"):
            return self.walls, None, (55, 17, 12, 10, 6), "wall"
        if kind == "glass":
            return f"{self.look}_glass", None, GLASS_SHARES[self.look], "glass"
        return kind, None, RACK_SHARES if kind.endswith("_rack") else (100,), kind.split("_")[0]

    def runs_on(self, spot, way):
        """Whether the face runs on past this edge: a wall into anything formed, the rest into its own."""
        other = plus(spot, way)
        if other not in self.kinds or self.kinds[other] == "fluid":
            return False
        mine, theirs = self.block(spot)[3], self.block(other)[3]
        return mine == "wall" and theirs in ("wall", "glass") or mine == theirs

    def draw(self):
        edge = self.edge
        image = Image.new("RGBA", (32 * edge, 32 * edge + 16), CLEAR)
        for spot in sorted(self.kinds, key=lambda p: (p[0] + p[2], p[1])):
            x, y, z = spot
            at = ((x - z + edge - 1) * 16, (x + z) * 8 + (edge - 1 - y) * 16)
            if self.kinds[spot] == "fluid":
                inside, course = (edge - 2) * 16, y - 1
                surface = sum(share for _, share in LAYERS) * inside
                if z == edge - 2:
                    image.alpha_composite(fluid_side("left", course, inside), at)
                if x == edge - 2:
                    image.alpha_composite(fluid_side("right", course, inside), at)
                if course * 16 < surface <= course * 16 + 16:
                    image.alpha_composite(fluid_top(round(16 - (surface - course * 16))), at)
                continue
            name, _, shares, group = self.block(spot)
            for which in ("top", "left", "right"):
                beside = self.kinds.get(plus(spot, OUTWARD[which]))
                if beside is not None and beside not in ("glass", "fluid"):
                    continue
                if beside == "glass" and self.kinds[spot] == "glass":
                    continue
                front = None
                if self.kinds[spot] == "controller" and which == "left":
                    front = next(f"{store}_front_formed" for store, wall in WALLS.items() if wall == name)
                on = tuple(self.runs_on(spot, way) for way in EDGES[which])
                image.alpha_composite(face(name, front, on, middle_of(spot, shares), which), at)
        return image


def filled(store, edge, way):
    """A store with something in it."""
    blocks = store_blocks(edge, way)
    names = [name for name, _, _ in METALS]
    for (x, y, z), kind in blocks.items():
        if kind != "inside":
            continue
        if store == "tank":
            blocks[x, y, z] = "fluid"
        elif store == "vault":
            course = {3: 4, 5: (0, 1, 3)[(y - 1) % 3], 7: (y - 1) % 5, 9: (0, 0, 1, 2, 2, 3, 4)[(y - 1) % 7]}[edge]
            blocks[x, y, z] = f"{names[course]}_rack"
        else:
            blocks[x, y, z] = f"crate_{(x * 5 + y * 3 + z * 7 + x * z) % 4}"
    return blocks


def hatched(picture_of, blocks, walls, hatch):
    """The hatches' own faces, laid over the finished picture's floor and crown."""
    edge = picture_of.edge
    image = picture_of.draw()
    for spot, kind in blocks.items():
        if kind != "hatch":
            continue
        x, y, z = spot
        at = ((x - z + edge - 1) * 16, (x + z) * 8 + (edge - 1 - y) * 16)
        for which in ("top", "left", "right"):
            if plus(spot, OUTWARD[which]) in blocks:
                continue
            on = [picture_of.runs_on(spot, way) for way in EDGES[which]]
            tile = joined(drawn(), walls, *on, frame=texture(f"{hatch}_formed"))
            image.alpha_composite(one_face(which, tile, LIGHT[which]), at)
    return image


HATCH = {"tank": "fluid_hatch", "vault": "energy_hatch", "depot": "item_hatch"}


def store_picture(store, edge, way, look="framed"):
    blocks = filled(store, edge, way)
    return hatched(Picture(blocks, WALLS[store], look), blocks, WALLS[store], HATCH[store])


def flat_wall(name, across, tall, shares, behind=None, seed=0):
    """A wall seen from straight ahead, `behind` drawn through it."""
    out = Image.new("RGBA", (across * SIZE, tall * SIZE), CLEAR)
    if behind:
        out.alpha_composite(behind)
    textures = dict(drawn())
    for x in range(across):
        for y in range(tall):
            tile = joined(textures, name, x > 0, x < across - 1, y > 0, y < tall - 1, middle_of((x + seed, y, seed), shares))
            out.alpha_composite(tile, (x * SIZE, y * SIZE))
    return out


# ---------------------------------------------------------------- the sheets

def fonts():
    return (ImageFont.load_default(size=n) for n in (14, 18, 24))


def stores_sheet(textures):
    small, large, head = fonts()
    margin, gap = 28, 22
    wide = sum(32 * edge for edge in STOPS) + 3 * gap
    tall = 32 * 9 + 16
    row = tall + 70
    page = Image.new("RGBA", (2 * margin + 2 * wide + 60, 100 + 3 * row), PANEL)
    draw = ImageDraw.Draw(page)
    draw.text((margin, 16), "The three stores at 3, 5, 7 and 9 blocks a side, floor and crown of casing with the hatches in them",
              fill=INK, font=head)
    titles = {"tank": "Stratum Tank  (Machine Casing)", "vault": "Flux Vault  (Pressure Casing)", "depot": "Depot  (Polymer Decking)"}
    for column, line in enumerate(("walls of glass", "corner posts of casing, glass between")):
        draw.text((margin + column * (wide + 60), 56), line, fill=INK, font=large)
    for r, store in enumerate(WALLS):
        y = 92 + r * row
        draw.text((margin, y), titles[store], fill=MUTED, font=large)
        for column, way in enumerate(("glass", "corners")):
            x = margin + column * (wide + 60)
            for edge in STOPS:
                image = store_picture(store, edge, way)
                page.alpha_composite(image, (x, y + 30 + tall - image.height))
                x += image.width + gap
    out = CANDIDATES / "stores_built.png"
    page.convert("RGB").save(out)
    print(f"wrote {out.relative_to(ROOT).as_posix()} {page.size}")


def blocks_sheet(textures):
    small, large, head = fonts()
    page = Image.new("RGBA", (1840, 1400), PANEL)
    draw = ImageDraw.Draw(page)
    margin = 28

    def big(image, x, y, scale=4):
        page.alpha_composite(image.resize((image.width * scale, image.height * scale), Image.NEAREST), (x, y))

    draw.text((margin, 14), "The Flux Crystal racks", fill=INK, font=head)
    draw.text((margin, 46), "loose, one alone in a vault, and a wall of them (below: as large as it is in the game at 1x)", fill=MUTED, font=small)
    for n, (name, _, _) in enumerate(METALS):
        x = margin + n * 356
        draw.text((x, 70), name.capitalize(), fill=INK, font=large)
        big(textures[f"{name}_rack"][0], x, 96)
        big(textures[f"{name}_rack_formed"][0], x, 168)
        wall = flat_wall(f"{name}_rack", 4, 4, RACK_SHARES, seed=n + 1)
        big(wall, x + 74, 96)
        page.alpha_composite(wall, (x, 240))
    y = 380
    draw.text((margin, y), "Glass one can see through, three looks", fill=INK, font=head)
    goods_behind = Image.new("RGBA", (6 * SIZE, 4 * SIZE), CLEAR)
    goods_behind.alpha_composite(flat_wall("lead_rack", 3, 2, RACK_SHARES))
    goods_behind.alpha_composite(flat_wall("silver_rack", 3, 2, RACK_SHARES), (3 * SIZE, 0))
    goods_behind.alpha_composite(flat_wall("nickel_rack", 3, 2, RACK_SHARES), (0, 2 * SIZE))
    goods_behind.alpha_composite(flat_wall("darmstadtium_rack", 3, 2, RACK_SHARES), (3 * SIZE, 2 * SIZE))
    lines = {"framed": "1  a steel frame round the whole window", "lattice": "2  a thin line at every block",
             "wired": "3  wired glass"}
    for n, look in enumerate(LOOKS):
        x = margin + n * 600
        draw.text((x, y + 36), lines[look], fill=INK, font=large)
        big(textures[f"{look}_glass"][0], x, y + 64)
        big(flat_wall(f"{look}_glass", 6, 4, GLASS_SHARES[look], goods_behind), x + 74, y + 64)
        page.alpha_composite(store_picture("vault", 5, "glass", look), (x, y + 334))
        page.alpha_composite(store_picture("depot", 5, "glass", look), (x + 176, y + 334))
        page.alpha_composite(store_picture("tank", 5, "glass", look), (x + 352, y + 334))
    y = 930
    draw.text((margin, y), "The Crate: empty, a third, two thirds, full; alone, and stacked in a Depot", fill=INK, font=head)
    for level in range(4):
        big(textures[f"crate_{level}"][0], margin + level * 74, y + 40)
        page.alpha_composite(textures[f"crate_{level}"][0], (margin + level * 74, y + 112))
    stack = Image.new("RGBA", (5 * SIZE, 3 * SIZE), CLEAR)
    textures_ = dict(drawn())
    for x in range(5):
        for z in range(3):
            level = (x * 5 + z * 3 + x * z) % 4
            textures_[f"crate_{level}_formed"] = textures_[f"crate_{level}"]
            stack.alpha_composite(joined(textures_, f"crate_{level}", x > 0, x < 4, z > 0, z < 2), (x * SIZE, z * SIZE))
    big(stack, margin + 330, y + 40)
    page.alpha_composite(stack, (margin + 670, y + 40))
    draw.text((margin + 860, y), "The controllers", fill=INK, font=head)
    for n, store in enumerate(WALLS):
        big(textures[f"{store}_front"][0], margin + 860 + n * 170, y + 40, 5)
        big(textures[f"{store}_front_formed"][0], margin + 860 + n * 170, y + 130, 5)
    y = 1180
    draw.text((margin, y), "Walls all of casing: allowed too, and nothing shows", fill=INK, font=head)
    for n, store in enumerate(WALLS):
        page.alpha_composite(store_picture(store, 5, "casing"), (margin + n * 200, y + 40))
    out = CANDIDATES / "store_blocks.png"
    page.convert("RGB").save(out)
    print(f"wrote {out.relative_to(ROOT).as_posix()} {page.size}")


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    textures = check()
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    blocks_sheet(textures)
    stores_sheet(textures)


if __name__ == "__main__":
    main()
