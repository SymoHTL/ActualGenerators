"""The hatches of every multiblock, the signs on their faces, the add-ons of its walls, the Crate and
the Flux Rack, in white ceramic (ceramic.py). Run from the repository root:

    python art/mockups/generate_ceramic_hatches.py                 the textures, after check()
    python art/mockups/generate_ceramic_hatches.py --selftest      check() seen failing on broken textures
    python art/mockups/generate_ceramic_hatches.py --sheet <file>  all of them in one picture, and no texture

A hatch says what it is by three signs, and the first two work without their color:
- its kind by the shape of its door: a diamond with a bolt for energy, a bay with a shutter and a parcel
  for items, a round porthole with a level for fluids;
- its way by an arrow behind the glass, down is in and up is out, on glass tinted in the side panel's own
  blue or orange;
- its grade by the door's collar in the grade's metal.
The Redstone Hatch has neither way nor grade; what it wears is a heap of redstone dust. An add-on has
neither as well, for nothing goes through it: the Collision Timer is a round clock in the collider's own light.

An add-on of a store goes where a hatch goes and is no door: a flat case of graphite with a bolt in each
corner, and behind its glass what it does. Two presses on a hot bar for Compression, rings round nothing
for Void, and three by three cells for Crafting.

In a standing wall a hatch or an add-on is only the door, with holes round it: the picture `_formed` lies on the
plate of whichever wall it is let into, so that one door fits every casing.

check() is run before anything is written:
- what ceramic.py asks of every picture, so the light of a formed door is on the door;
- a formed door leaves the wall's edge free, where the signs go as well, and has no hole in itself;
- a loose hatch has the edge every loose hatch has, every hatch shows that it works, and never on its edge;
  an add-on is held to the same;
- the signs of the ways lie on the outermost two pixels;
- a fuller Crate shows more, its edge does not change with it, and joined Crates run on into each other;
- a Flux Rack's four cells are alike and run on into the next rack, its bars are the same whatever is in
  them, a crystal at rest is darker than one that works, and the edge of a rack cuts no cell;
- no two pictures are the same.
"""

from ceramic import (AROUND, CLEAR, DOTS, HATCH, NOTHING, SIZE, add, check_colors, check_pictures, check_runs_on, columns, dot, lay, light, paint,
                     pixel_map, run, shining, swap, twice)

# ---------------------------------------------------------------- the hatches

# A kind's light.
KINDS = {"energy": "cyan", "item": "amber", "fluid": "teal"}
# A grade's metal, lit, body and shade.
GRADES = {
    "": ((108, 121, 144), (43, 50, 64), (25, 30, 40)),
    "iron_": ((222, 229, 238), (150, 161, 179), (88, 99, 118)),
    "gold_": ((255, 226, 118), (236, 172, 38), (150, 90, 14)),
    "diamond_": ((186, 255, 246), (64, 212, 206), (12, 112, 124)),
    "netherite_": ((214, 134, 88), (86, 72, 82), (42, 34, 42)),
    "ultimate_": ((255, 212, 112), (164, 102, 240), (84, 38, 156)),
}
# A way's arrow, lit, body and shade, at rest and at work, and the glass behind it. The body at rest is
# the color the side panel has for it.
IN, OUT = (62, 155, 216), (216, 129, 62)
ARROWS = {
    "input_": ({"P": (136, 206, 246), "Q": IN, "R": (30, 98, 156)}, {"P": (164, 220, 255), "Q": (84, 178, 252), "R": (40, 124, 214)}),
    "output_": ({"P": (248, 182, 122), "Q": OUT, "R": (150, 78, 28)}, {"P": (255, 214, 164), "Q": (255, 160, 78), "R": (222, 112, 36)}),
}
TINTS = {
    "input_": {"k": (9, 23, 44), "j": (18, 46, 82)},
    "output_": {"k": (42, 19, 8), "j": (74, 38, 18)},
}
# The door, ending on the block's thirteenth row: in, out. M N O are the collar, P Q R the arrow.
DOORS = {
    "energy": """
        .......MM....... .......MM.......
        ......MkyN...... ......MkkN......
        .....MkyykN..... .....MkPQkN.....
        ....MkyyyykN.... ....MkPQQRkN....
        ...MkkkyxkkkN... ...MkPQkkQRkN...
        ..MkkkyxkkkkkN.. ..MkkkkkkkkkkN..
        ..NkkkkkkkkkkO.. ..NkkkkkyykkkO..
        ...NkPQkkQRkO... ...NkkyyyykkO...
        ....NkPQQRkO.... ....NkkyxkkO....
        .....NkQRkO..... .....NyxkkO.....
        .......OO....... .......OO.......
        """,
    "item": """
        ..MMMMMMMMMMMN.. ..MMMMMMMMMMMN..
        ..MusPQkkQRsuO.. ..MuskkPQkksuO..
        ..MtskPQQRkstO.. ..MtskPQQRkstO..
        ..MsskkQRkkssO.. ..MssPQkkQRssO..
        ..NkkkkkkkkkkO.. ..NkkkkkkkkkkO..
        ..NkkkyyyxkkkO.. ..NkkkyyyxkkkO..
        ..NkkkxxxwkkkO.. ..NkkkxxxwkkkO..
        ..NkkkxxxwkkkO.. ..NkkkxxxwkkkO..
        ..NkkkwwwwkkkO.. ..NkkkwwwwkkkO..
        ..NOOOOOOOOOOO.. ..NOOOOOOOOOOO..
        """,
    "fluid": """
        ......MMMM...... ......MMMM......
        ....MMkkkkNN.... ....MMkkkkNN....
        ...MjPQkkQRkN... ...MjjkPQkkkN...
        ...MjkPQQRkkN... ...MjkPQQRkkN...
        ..MjkkkQRkkkkN.. ..MjkPQkkQRkkN..
        ..MkkkkkkkkkkO.. ..MkkkkkkkkkkO..
        ..NyyyyyyyyyyO.. ..NyyyyyyyyyyO..
        ..NxxzxxxxxxxO.. ..NxxzxxxxxxxO..
        ...NxxxxxxwwO... ...NxxxxxxwwO...
        ...NNxxwwwwOO... ...NNxxwwwwOO...
        ......OOOO...... ......OOOO......
        """,
}
DOOR_ENDS = 13

# A heap of redstone dust behind glass.
DUST = pixel_map([
    "................",
    "................",
    "...abbbbbbbba...",
    "...bkkkkkkkkb...",
    "...bkkkkkkkkb...",
    "...bkkkwwkkkb...",
    "...bkkwzywkkb...",
    "...bkwyxzywkb...",
    "...bwyxywxxwb...",
    "...bwxyzxywvb...",
    "...bvwxxwxvvb...",
    "...bkvvwvvvkb...",
    "...bcddddddcb...",
    "...abbbbbbbba...",
    "................",
    "................",
])
# In a wall its frame is open for one pixel on either side: there the wall's own plate shows.
DUST_DOOR = [row.replace("bwxyzxywvb", ".wxyzxywv.") for row in DUST]

# The add-ons, the door of each and its light: a clock with its four marks and two hands.
ADD_ONS = {
    "collision_timer": ("ion", pixel_map([
        "................",
        "................",
        ".....eeeedd.....",
        "...eekkyykkdd...",
        "...ekkkkkkkkd...",
        "..ekkkkkyykkkd..",
        "..ekkkkkyykkkd..",
        "..dykkkkyykkyd..",
        "..dykkkkzyyyyd..",
        "..dkkkkkkyyykc..",
        "..dkkkkkkkkkkc..",
        "...dkkkkkkkkc...",
        "...ddkkyykkcc...",
        ".....ddcccc.....",
        "................",
        "................",
    ])),
}
# What is let into a wall, by the end of its name.
DOOR_NAMES = ("hatch", "add_on", *ADD_ONS)


# A store's add-ons: one case, and in it what each of them does.
CASE = pixel_map([
    "................",
    "................",
    "...eeeeeeeeee...",
    "..ebbbbbbbbbbc..",
    "..ebkkkkkkkkbc..",
    "..ebkkkkkkkkbc..",
    "..ebkkkkkkkkbc..",
    "..ebkkkkkkkkbc..",
    "..ebkkkkkkkkbc..",
    "..ebkkkkkkkkbc..",
    "..ebkkkkkkkkbc..",
    "..ebkkkkkkkkbc..",
    "..ebbbbbbbbbbc..",
    "...cccccccccc...",
    "................",
    "................",
])
BOLTS = [(3, 3), (12, 3), (3, 12), (12, 12)]
STORE_ADD_ONS = dict(zip((("compression", "green"), ("void", "violet"), ("crafting", "orange")), columns("""
    kyyyyyyk kkyyyykk yykyykyy
    kkyyyykk kykkkkyk yxkyxkyx
    kkkyykkk ykkwwkkx kkkkkkkk
    zzzzzzzz ykwkkwkx yykzzkyy
    wwwwwwww ykwkkwkx yxkzykyx
    kkkxxkkk ykkwwkkx kkkkkkkk
    kkxxxxkk kxkkkkxk yykyykyy
    kxxxxxxk kkxxxxkk yxkyxkyx
    """), strict=True))


def add_ons(textures):
    for suffix, shell in (("", HATCH), ("_formed", NOTHING)):
        for (kind, hue), does in STORE_ADD_ONS.items():
            rows = lay(lay(shell, CASE), does, 4, 4)
            for x, y in BOLTS:
                rows = lay(rows, ["t"], x, y)
            add(textures, f"{kind}_add_on{suffix}", *(paint(rows, light(hue, work)) for work in (False, True)))


def hatch(kind, way, grade, shell):
    """At rest and at work, on a shell or, for a wall, on nothing."""
    door = columns(DOORS[kind])[list(ARROWS).index(way)]
    rows = lay(shell, door, 0, DOOR_ENDS - len(door))
    return [paint(rows, {**dict(zip("MNO", GRADES[grade])), **light(KINDS[kind], work), **ARROWS[way][work], **TINTS[way]}) for work in (False, True)]


def hatches(textures):
    for suffix, shell, dust in (("", HATCH, DUST), ("_formed", NOTHING, DUST_DOOR)):
        for kind in KINDS:
            for way in ARROWS:
                for grade in GRADES:
                    add(textures, f"{grade}{kind}_{way}hatch{suffix}", *hatch(kind, way, grade, shell))
        add(textures, f"redstone_hatch{suffix}", *(paint(lay(shell, dust), light("redstone", work)) for work in (False, True)))
        for name, (hue, door) in ADD_ONS.items():
            add(textures, f"{name}{suffix}", *(paint(lay(shell, door), light(hue, work)) for work in (False, True)))


# What a hatch's open face wears on its edge: corners alone where the hatch leaves the face to others,
# wedges between them where it works through it by itself. The wedges point into it or out of it.
SIGNS = columns("""
    ......PPPP...... .......QQ....... ......PPPP...... ................ ................
    .PPP...PP...PPP. .QQQ..QQQQ..QQQ. .PPP...PP...PPP. .PPP........PPP. .QQQ........QQQ.
    .P............P. .Q............Q. .P............P. .P............P. .Q............Q.
    .P............P. .Q............Q. .P............P. .P............P. .Q............Q.
    ................ ................ ................ ................ ................
    ................ ................ ................ ................ ................
    P..............P .Q............Q. .Q.............P ................ ................
    PP............PP QQ............QQ QQ............PP ................ ................
    PP............PP QQ............QQ QQ............PP ................ ................
    P..............P .Q............Q. .Q.............P ................ ................
    ................ ................ ................ ................ ................
    ................ ................ ................ ................ ................
    .P............P. .Q............Q. .Q............Q. .P............P. .Q............Q.
    .P............P. .Q............Q. .Q............Q. .P............P. .Q............Q.
    .PPP...PP...PPP. .QQQ..QQQQ..QQQ. .QQQ..QQQQ..QQQ. .PPP........PPP. .QQQ........QQQ.
    ......PPPP...... .......QQ....... .......QQ....... ................ ................
""")
SIGN_NAMES = ("input", "output", "both", "input_open", "output_open")

# ---------------------------------------------------------------- the Crate and the Flux Rack

# A Crate alone, and its plate where Crates join: the white runs on, with a bolt where four of them meet.
# The node at its corner is no wider than the edge, for an edge that runs on is read two pixels further
# along (ShellFace) and would show a wider one twice.
CRATE, CRATE_PANEL = columns("""
    cc555555555555cc d44444444444444d
    ce444444444444ec 4444444444444444
    5444444444444443 4444444444444444
    5444444444444443 4444444444444444
    5444444444444443 4444444444444444
    5444444444444443 4444444444444444
    5444444444444443 4444444444444444
    5444444444444443 4444444444444444
    5444444444444443 4444444444444444
    5444444444444443 4444444444444444
    5444444444444443 4444444444444444
    5444444444444443 4444444444444444
    5444444444444443 4444444444444444
    5444444444444443 4444444444444444
    ce333333333333ec 4444444444444444
    cc222222222222cc d44444444444444d
""")
# The window, empty and with one, two and three courses of goods in it.
GOODS = {"A": (255, 226, 150), "B": (238, 176, 66), "F": (170, 104, 26), "G": (104, 58, 14)}
CONTENTS = columns("""
    ................ ................ ................ ................
    ................ ................ ................ ................
    ...bbbbbbbbbb... ...bbbbbbbbbb... ...bbbbbbbbbb... ...bbbbbbbbbb...
    ..bkkkkkkkkkkb.. ..bkkkkkkkkkkb.. ..bkkkkkkkkkkb.. ..bkkkkkkkkkkb..
    ..bkkkkkkjjkkb.. ..bkkkkkkjjkkb.. ..bkkkkkkjjkkb.. ..bAAAAFAAAAFb..
    ..bkkkkkjjkkkb.. ..bkkkkkjjkkkb.. ..bkkkkkjjkkkb.. ..bBBBBGBBBBGb..
    ..bkkkkjjkkjkb.. ..bkkkkjjkkjkb.. ..bkkkkjjkkjkb.. ..bFFFGkFFFGkb..
    ..bkkkjjkkjkkb.. ..bkkkjjkkjkkb.. ..bAAAAFAAAAFb.. ..bAAAAFAAAAFb..
    ..bkkjjkkjkkkb.. ..bkkjjkkjkkkb.. ..bBBBBGBBBBGb.. ..bBBBBGBBBBGb..
    ..bkkjkkjkkkkb.. ..bkkjkkjkkkkb.. ..bFFFGkFFFGkb.. ..bFFFGkFFFGkb..
    ..bkkkkjkkkkkb.. ..bAAAAFAAAAFb.. ..bAAAAFAAAAFb.. ..bAAAAFAAAAFb..
    ..bkkkkkkkkkkb.. ..bBBBBGBBBBGb.. ..bBBBBGBBBBGb.. ..bBBBBGBBBBGb..
    ..bkkkkkkkkkkb.. ..bFFFGkFFFGkb.. ..bFFFGkFFFGkb.. ..bFFFGkFFFGkb..
    ...bbbbbbbbbb... ...bbbbbbbbbb... ...bbbbbbbbbb... ...bbbbbbbbbb...
    ................ ................ ................ ................
    ................ ................ ................ ................
""")

# A quarter of a Flux Rack: half a white bar all round, the black seat, and the crystal in it, which is
# bigger from lead to darmstadtium.
CELLS = dict(zip(("empty", "lead", "nickel", "silver", "lithium", "darmstadtium"), columns("""
    d333333d d333333d d333333d d333333d d333333d d333333d
    3aaaaaa5 3aaaaaa5 3aaaaaa5 3aaaaaa5 3aaaaaa5 3aaaaaa5
    3akkkka5 3akkkka5 3akykka5 3akyxka5 3akyxka5 3ayzxxa5
    3akccka5 3akyxka5 3azyxka5 3azyxwa5 3azyxwa5 3ayzxwa5
    3akbbka5 3ayyxwa5 3ayyxwa5 3ayyxwa5 3azyxwa5 3ayzxwa5
    3akkkka5 3axxwwa5 3axxwwa5 3akxwka5 3ayxwwa5 3axywwa5
    3accccc5 3accccc5 3accccc5 3accccc5 3accccc5 3accccc5
    d555555d d555555d d555555d d555555d d555555d d555555d
"""), strict=True))
CRYSTALS = list(CELLS)[1:]
# Where racks end: loose, and in a standing vault.
RACK, RACK_FORMED = columns("""
    bc555555555555cb b55555555555555b
    ceddddddddddddec 5dddddddddddddd3
    5dkkkka53akkkkd3 5dkkkka53akkkkd3
    5dkccka53akcckd3 5dkccka53akcckd3
    5dkbbka53akbbkd3 5dkbbka53akbbkd3
    5dkkkka53akkkkd3 5dkkkka53akkkkd3
    5dccccc53accccd3 5dccccc53accccd3
    5d55555dd55555d3 5d55555dd55555d3
    5d33333dd33333d3 5d33333dd33333d3
    5daaaaa53aaaaad3 5daaaaa53aaaaad3
    5dkkkka53akkkkd3 5dkkkka53akkkkd3
    5dkccka53akcckd3 5dkccka53akcckd3
    5dkbbka53akbbkd3 5dkbbka53akbbkd3
    5dkkkka53akkkkd3 5dkkkka53akkkkd3
    ceddddddddddddec 5dddddddddddddd3
    bc333333333333cb b33333333333333b
""")


def rack(crystal):
    """Four cells of one crystal."""
    return [row * 2 for row in CELLS[crystal]] * 2


def everything():
    """name -> image, all of them."""
    textures = {}
    hatches(textures)
    add_ons(textures)
    for name, rows in zip(SIGN_NAMES, SIGNS, strict=True):
        textures[f"hatch_marker_{name}"] = paint(rows, {"P": IN, "Q": OUT})
    for fill, rows in enumerate(CONTENTS):
        textures[f"crate_{fill}"] = paint(lay(CRATE, rows), GOODS)
        textures[f"crate_{fill}_panel"] = paint(lay(CRATE_PANEL, rows), GOODS)
    textures["flux_rack"] = paint(RACK)
    textures["flux_rack_formed"] = paint(RACK_FORMED)
    textures["flux_rack_empty"] = paint(rack("empty"))
    for crystal in CRYSTALS:
        # Here the picture without a suffix is the one at work, and `_dark` the one at rest.
        rest, work = twice(rack(crystal), (crystal,))
        textures |= {f"flux_rack_{crystal}": work, f"flux_rack_{crystal}_dark": rest, f"flux_rack_{crystal}_glow": shining(rest, work)}
    return textures


# ---------------------------------------------------------------- the checks

STUFFS = {**{f"the grade {grade or 'none'}": dict(zip("MNO", metal)) for grade, metal in GRADES.items()},
          **{f"the arrow {way}{'at work' if work else 'at rest'}": arrow for way, arrows in ARROWS.items() for work, arrow in enumerate(arrows)},
          **{f"the glass of {way}": tint for way, tint in TINTS.items()}, "the goods": GOODS}


def holes_in(image):
    """The clear pixels that no way of clear pixels joins with the picture's edge."""
    clear = {spot for spot in DOTS if not image.getpixel(spot)[3]}
    reached = [spot for spot in clear if min(spot) == 0 or max(spot) == SIZE - 1]
    clear -= set(reached)
    while reached:
        x, y = reached.pop()
        beside = clear & {(x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)}
        clear -= beside
        reached += beside
    return clear


def check(textures, stuffs=STUFFS):
    check_colors(stuffs)
    formed_doors = tuple(f"{door}_formed" for door in DOOR_NAMES)
    check_pictures(textures, lambda name: name.endswith(formed_doors) or name.startswith("hatch_marker"))
    blocks = {name: image for name, image in textures.items() if not name.endswith("_glow")}
    seen = {}
    for name, image in blocks.items():
        twin = seen.setdefault(image.tobytes(), name)
        assert twin == name, f"{name} is the same picture as {twin}"

    shell = paint(HATCH)
    for name, image in blocks.items():
        if name.endswith(DOOR_NAMES + formed_doors):
            formed = name.endswith("_formed")
            assert f"{name}_glow" in textures, f"nothing on {name} shows that it works"
            for spot in AROUND:
                assert not textures[f"{name}_glow"].getpixel(spot)[3], f"{name} shines on its edge, at {spot}"
                assert image.getpixel(spot) == (CLEAR if formed else shell.getpixel(spot)), \
                    f"{name} {'covers the edge of the wall' if formed else 'has an edge of its own'} at {spot}"
            assert not formed or not holes_in(image), f"{name}: a hole in the door at {min(holes_in(image))}"
        if name.startswith("hatch_marker"):
            inside = [spot for spot in DOTS if spot not in AROUND and image.getpixel(spot)[3]]
            assert not inside, f"{name} lies on the door at {inside[0]}"

    for suffix in ("", "_panel"):
        before = -1
        for fill in range(len(CONTENTS)):
            image, empty = textures[f"crate_{fill}{suffix}"], textures[f"crate_0{suffix}"]
            assert all(image.getpixel(spot) == empty.getpixel(spot) for spot in AROUND), f"crate_{fill}{suffix} has an edge of its own"
            shown = sum(image.getpixel(spot) != empty.getpixel(spot) for spot in DOTS)
            assert shown > before, f"crate_{fill}{suffix} shows no more than the one before"
            before = shown
            if suffix:
                check_runs_on(f"crate_{fill}{suffix}", image, textures[f"crate_{fill}"])

    empty = textures["flux_rack_empty"]
    seats = {(x + 8 * right, y + 8 * down) for x in range(2, 6) for y in range(2, 6) for right in (0, 1) for down in (0, 1)}
    for name in ["flux_rack_empty", *(f"flux_rack_{crystal}{suffix}" for crystal in CRYSTALS for suffix in ("", "_dark"))]:
        image = textures[name]
        for x, y in DOTS:
            here = image.getpixel((x, y))
            assert here == image.getpixel(((x + 8) % SIZE, y)) == image.getpixel((x, (y + 8) % SIZE)), f"{name}: its four cells are not alike at {x},{y}"
            assert (x, y) in seats or here == empty.getpixel((x, y)), f"{name}: bars of its own at {x},{y}"
        check_runs_on(name, image, textures["flux_rack_formed"])
    for crystal in CRYSTALS:
        lit, dark = (sum(map(sum, (textures[f"flux_rack_{crystal}{suffix}"].getpixel(spot)[:3] for spot in seats))) for suffix in ("", "_dark"))
        assert dark < lit, f"flux_rack_{crystal} is no brighter at work than at rest"
    for name in ("flux_rack", "flux_rack_formed"):
        cut = [spot for spot in DOTS if spot not in AROUND and textures[name].getpixel(spot) != empty.getpixel(spot)]
        assert not cut, f"{name}: its edge cuts a cell at {cut[0]}"


# Changes for `selftest`.

def lit_seam(textures):
    """A white line along the top of every Crate's plate."""
    for fill in range(len(CONTENTS)):
        for x in range(SIZE):
            dot(f"crate_{fill}_panel", x, 0, "5")(textures)


def one_box(textures):
    """A Crate two thirds full with one pixel in it."""
    textures["crate_2"] = textures["crate_0"].copy()
    dot("crate_2", 8, 8, "5")(textures)


def bolts(textures):
    """The same new bolt in all four cells of one rack."""
    for x in (0, 8):
        for y in (0, 8):
            dot("flux_rack_lead_dark", x, y, "5")(textures)


def exchanged(textures):
    """A crystal that is dark at work and lit at rest."""
    textures["flux_rack_nickel"], textures["flux_rack_nickel_dark"] = textures["flux_rack_nickel_dark"], textures["flux_rack_nickel"]


CASES = [
    ("a color the palette does not hold", "the goods: (1, 2, 3) is not", lambda textures: {"stuffs": {"the goods": {"A": (1, 2, 3)}}}),
    ("a light beside a door", "shines where its block has no pixel", dot("fluid_input_hatch_formed_glow", 2, 2, "5")),
    ("a hole in a loose hatch", "a hole in a block", dot("item_input_hatch", 8, 8, CLEAR)),
    ("two grades that look alike", "is the same picture as", swap("gold_item_input_hatch", lambda textures: textures["iron_item_input_hatch"])),
    ("a hatch that does not show it works", "shows that it works", lambda textures: textures.pop("energy_input_hatch_formed_glow") and None),
    ("a light on a hatch's edge", "shines on its edge", dot("redstone_hatch_glow", 0, 8, "5")),
    ("a door over the wall's edge", "covers the edge of the wall", dot("iron_fluid_output_hatch_formed", 8, 1, "b")),
    ("a loose hatch with an edge of its own", "has an edge of its own at", dot("iron_fluid_output_hatch", 8, 0, "b")),
    ("an add-on over the wall's edge", "collision_timer_formed covers the edge of the wall", dot("collision_timer_formed", 8, 1, "b")),
    ("an add-on that does not show it works", "nothing on collision_timer shows", lambda textures: textures.pop("collision_timer_glow") and None),
    ("a hole in a door", "a hole in the door", dot("energy_input_hatch_formed", 8, 9, CLEAR)),
    ("an add-on that does not show it works", "void_add_on_formed shows that it works", lambda textures: textures.pop("void_add_on_formed_glow") and None),
    ("an add-on over the wall's edge", "crafting_add_on_formed covers the edge of the wall", dot("crafting_add_on_formed", 1, 8, "b")),
    ("a sign on the door", "lies on the door", dot("hatch_marker_both", 2, 2, "5")),
    ("a full Crate's own edge", "crate_3 has an edge of its own", dot("crate_3", 0, 5, "b")),
    ("a Crate that shows no more", "shows no more than the one before", one_box),
    ("a line between joined Crates", "a line across every course", lit_seam),
    ("a cell unlike the others", "its four cells are not alike", dot("flux_rack_lead", 3, 3, "5")),
    ("bars of its own", "bars of its own", bolts),
    ("a crystal that is no brighter at work", "no brighter at work", exchanged),
    ("a rack whose edge cuts a cell", "its edge cuts a cell", dot("flux_rack_formed", 2, 2, "5")),
]


if __name__ == "__main__":
    run(everything, check, CASES)
