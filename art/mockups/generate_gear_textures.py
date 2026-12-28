"""

    python art/mockups/generate_gear_textures.py              check(), 52 textures, one sheet
    python art/mockups/generate_gear_textures.py --selftest   check() on broken input

The suit is the game's iron armour on the Steel ramp with copper laid round it. The modules, five of the suit's and eight of
the tools', are the agent's: one thing each on the same copper socket.

check() asserts what a sheet would otherwise have to be read for:
- every texture is there, 16x16 for an item and 64x32 for a worn layer;
- no two crystals make the same picture of a tool, and none looks like the empty one;
- what a tool works with is at the top of the sprite or on its upper left: in a hand that side is away from the player;
- a band round the suit goes the whole way round, and nothing is laid where the armour has a hole;
- a module is in one piece on the shared socket, and no two are nearly the same picture.
"""

import sys

from PIL import Image, ImageDraw, ImageFont

import generate_gear_candidates as gear
from generate_item_mockups import DARMSTADTIUM, DARMSTADTIUM_GEM, NICKEL_GEM, SILVER_GEM
from generate_new_machine_candidates import CANDIDATES, INK, KEY, MUTED, PANEL, pixels
from generate_ore_textures import ROOT, vanilla

TEXTURES = ROOT / "src/main/resources/assets/actualgenerators/textures"
LOOK = "wound"
gear.CRYSTALS.update({"Silver": SILVER_GEM, "Darmstadtium": DARMSTADTIUM_GEM})
CRYSTALS = ("empty", "Lead", "Nickel", "Silver", "Lithium", "Darmstadtium")
TOOLS = {"tuning_drill": gear.fork, "arc_cutter": gear.bow, "arc_caster": gear.rifle}
KEY.update(dict(zip("56789", DARMSTADTIUM)))
KEY.update(dict(zip("$%&*+", NICKEL_GEM)))  # leaves

SOCKET = ["...kmnoonnmlk...", "....l.m..m.l...."]
MODULES = {
    "sight": [
        "................",
        "................",
        "................",
        "..abbba..abbba..",
        ".abwxybddbwxyba.",
        "abwxyzybbwxyzyba",
        "abvwxyxbbvwxyxba",
        "abvvwxwbbvvwxwba",
        ".abvvwbaabvvwba.",
        "..aabaa..aabaa..",
        ".....abbbba.....",
        "......abba......",
        "......abba......",
        *SOCKET,
        "................",
    ],
    "breather": [
        "................",
        "......dccb......",
        "....edddccba....",
        "...eddddcccba...",
        "...dppppppppb...",
        "...dpstsrrqpb...",
        "...cpssrrqqpb...",
        "...cprrrqqqpa...",
        "...cppppppppa...",
        "...cdcdcbcbca...",
        "...cacacacaba...",
        "....bcbbbaba....",
        ".....abbbba.....",
        *SOCKET,
        "................",
    ],
    "flight": [
        "................",
        "87............76",
        "987..........765",
        "8987........7765",
        "68987..dc..77655",
        ".68998dccb88765.",
        "..688deccba766..",
        "...67dnonlb65...",
        "....6dnnmlb5....",
        ".....ccmlbb.....",
        ".....bccbba.....",
        "......bbba......",
        "......abba......",
        *SOCKET,
        "................",
    ],
    "servo": [
        "................",
        ".......dc.......",
        "...ed..dc..cb...",
        "...dddcddccbb...",
        "....ddddcccb....",
        "...dddnonmccb...",
        ".eddcno10mlcbba.",
        ".dccbnm01llcbaa.",
        "...cccmmllbbb...",
        "....cccccbbb....",
        "...cccbccbbba...",
        "...cb..cb..ba...",
        ".......ba.......",
        *SOCKET,
        "................",
    ],
    "damper": [
        "................",
        "..eeeeedddddcc..",
        "..cccccbbbbbba..",
        ".....baab.......",
        "...eddccbbaa....",
        "......bbccddc...",
        "...aabbccdde....",
        "...eddccbbaa....",
        "......bbccddc...",
        "...aabbccdde....",
        "...eddccbbaa....",
        "......bbcc......",
        "..dddddccccccb..",
        *SOCKET,
        "................",
    ],
    # The tools' own.
    "booster": [
        "................",
        "........JIH.....",
        ".......JIH......",
        "......JIIH......",
        ".dc..JIIH...cb..",
        ".dc.JIIIIIH.cb..",
        ".dcb.GHIIHG.bb..",
        ".ddb...JIH..ba..",
        "..dcb.JIH..bba..",
        "..ddccIHccbbba..",
        "...ddccccbbba...",
        ".....cbbbba.....",
        "......abba......",
        *SOCKET,
        "................",
    ],
    "magnet": [
        "................",
        "..edd......ddc..",
        "..dcc......ccb..",
        "..DCB......CBA..",
        "..DCB......CBA..",
        "..DCB......CBA..",
        "..DCB......CBA..",
        "..DCCB....CCBA..",
        "...DCCBBBBCCB...",
        "...DCCCCCCCBA...",
        "....CCCBBBBA....",
        "......BBAA......",
        "......abba......",
        *SOCKET,
        "................",
    ],
    "wide_field": [
        "................",
        ".edddddddddddcc.",
        ".d877b8877b776b.",
        ".d776b7776b766b.",
        ".dbbbbbbbbbbbbb.",
        ".c877b9998b776b.",
        ".c776b9988b766b.",
        ".cbbbbbbbbbbbba.",
        ".c877b8877b776a.",
        ".c776b7776b766a.",
        ".cbbbbaaaaaaaaa.",
        "......cbba......",
        "......abba......",
        *SOCKET,
        "................",
    ],
    "induction": [
        "................",
        "......EJJE......",
        "......DEED......",
        "..onnnnnnnmmml..",
        "..nm..DEED..lk..",
        "..nmmmmmmmlllk..",
        "......DEED......",
        "..onnnnnnnmmml..",
        "..nm..CDDC..lk..",
        "..nmmmmmmmlllk..",
        "......CDDC......",
        "......BCCB......",
        "......abba......",
        *SOCKET,
        "................",
    ],
    "seeder": [
        "................",
        "..........++*...",
        "..++*....+**&...",
        ".+***&..+**&%...",
        ".+**&&%.**&%....",
        "..*&&%$l&%$.....",
        "...%%$kml$......",
        ".......ml.......",
        ".......ml.......",
        "..433333332221..",
        "..3llmllkllkk1..",
        "...3222221110...",
        "......abba......",
        *SOCKET,
        "................",
    ],
    "live_edge": [
        "................",
        ".......OO.......",
        "......OedO......",
        "..N...OedcN.....",
        "...N.OeddcN..N..",
        "...NNOeddcbNN...",
        ".....OeddcbN....",
        "..NNNOeddcbM....",
        ".N...NedccbMN...",
        ".....NedccbM.N..",
        ".....NedccbM....",
        "....lmnnnmmlk...",
        "......abba......",
        *SOCKET,
        "................",
    ],
    "focus": [
        "................",
        ".......ed.......",
        ".....ddedcc.....",
        "....dd.dc.bb....",
        "...dd......bb...",
        "...d..CDDC..b...",
        ".eddccDJJDccbbb.",
        ".ddcccDJJDcbbba.",
        "...c..CDDC..b...",
        "...cc......bb...",
        "....cc.cb.ba....",
        ".....ccbbaa.....",
        "......abba......",
        *SOCKET,
        "................",
    ],
    "stun": [
        "................",
        "..ed........dc..",
        "..ddTT..T...cb..",
        "..dc..TTSTTTcb..",
        "..dc....T...cb..",
        "..dcTT.TT.TTcb..",
        "..dc.TST.TS.cb..",
        "..443333332221..",
        "..432222221110..",
        "..43PQRRSSQ110..",
        "..332222211100..",
        ".....221110.....",
        "......abba......",
        *SOCKET,
        "................",
    ],
}

# What goes round the worn suit: (layer, box, the letters down its rows). The boxes are the game's
# own map of a player: 4 sides beside each other, 8 wide for the head and 4 for a limb.
BANDS = [
    (1, (0, 9, 32, 10), ["nm"]),
    (1, (40, 21, 56, 24), ["mm", "oo", "mm"]),
    (1, (0, 28, 16, 29), ["ln"]),
    (2, (0, 22, 16, 23), ["ln"]),
    (2, (0, 24, 16, 25), ["ln"]),
]
GEMS = {1: [(11, 11, ")"), (12, 11, "="), (23, 24, "]"), (24, 24, ")"), (23, 25, ")"), (24, 25, "=")], 2: []}


def worn(layer, crystal, bands=None):
    """One of the two layers the game wraps round a player."""
    image = gear.plated(vanilla(f"iron_layer_{layer}", "models/armor"), gear.PLATE[LOOK])
    spots = [(x, y, rows[y - box[1]][x % 2]) for on, box, rows in bands or BANDS if on == layer
             for y in range(box[1], box[3]) for x in range(box[0], box[2])]
    return gear.laid(image, spots + GEMS[layer], crystal)


def drawn():
    """Every texture by its path under textures/."""
    out = {}
    for crystal in CRYSTALS:
        name = crystal.lower()
        where = "item/{}" if crystal == "empty" else "item/{}/" + name + "_flux_crystal"
        for tool, rows in TOOLS.items():
            out[where.format(tool)] = gear.painted(rows(), crystal)
        out[where.format("arc_chestplate")] = gear.icon(LOOK, "chestplate", crystal)
        for layer in (1, 2):
            out[f"models/armor/arc_suit_{name}_layer_{layer}"] = worn(layer, crystal)
    for piece in ("helmet", "leggings", "boots"):
        out[f"item/arc_{piece}"] = gear.icon(LOOK, piece, "empty")
    for module, rows in MODULES.items():
        assert len(rows) == 16 and all(len(row) == 16 for row in rows), f"the {module} module's map is no 16x16"
        out[f"item/{module}_module"] = gear.painted(rows, "empty")
    return out


# ---------------------------------------------------------------- check()

def check(textures=None):
    textures = textures or drawn()
    assert len(textures) == 52, f"{len(textures)} textures instead of 52"
    for name, image in textures.items():
        size = (64, 32) if name.startswith("models/") else (16, 16)
        assert image.size == size, f"{name} is {image.size}"
    for tool in (*TOOLS, "arc_chestplate"):
        seen = {"empty": textures[f"item/{tool}"]}
        for crystal in CRYSTALS[1:]:
            image = textures[f"item/{tool}/{crystal.lower()}_flux_crystal"]
            for other, theirs in seen.items():
                assert gear.apart(image, theirs) >= 3, f"{tool} looks the same with {crystal} and {other}"
            seen[crystal] = image
    lit = [(x, y) for y in range(16) for x in range(16)
           if textures["item/arc_cutter"].getpixel((x, y)) != textures["item/arc_cutter/lead_flux_crystal"].getpixel((x, y))]
    assert len(lit) > 10 and all(x + y < 15 for x, y in lit), f"the Arc Cutter's blade looks at the player: {lit}"
    copper = {tuple(KEY[letter]) for letter in "klmno"}
    for crystal in CRYSTALS:
        for layer, box, _ in BANDS:
            image = textures[f"models/armor/arc_suit_{crystal.lower()}_layer_{layer}"]
            for x in range(box[0], box[2]):
                for y in range(box[1], box[3]):
                    assert image.getpixel((x, y))[:3] in copper, f"a band is open at {x}, {y} of layer {layer} ({crystal})"
    modules = {module: textures[f"item/{module}_module"] for module in MODULES}
    socket = gear.painted(SOCKET, "empty")
    for module, image in modules.items():
        assert gear.pieces_of(image) == 1, f"the {module} module falls into {gear.pieces_of(image)} pieces"
        assert pixels(image.crop((0, 13, 16, 15))) == pixels(socket), f"the {module} module stands on another socket"
        for other, theirs in modules.items():
            assert other == module or gear.apart(image, theirs) >= 60, f"the modules {module} and {other} are nearly the same picture"
    return textures


def selftest():
    def broken(change):
        def make():
            textures = drawn()
            change(textures)
            return textures
        return make

    def put(name, image):
        return broken(lambda textures: textures.__setitem__(name, image(textures)))

    def cut(image, x, y):
        image = image.copy()
        image.putpixel((x, y), (0, 0, 0, 0))
        return image

    def split(textures):
        image = textures["item/servo_module"].copy()
        for x in range(16):
            image.putpixel((x, 12), (0, 0, 0, 0))
        return image

    def over_a_hole():
        return {"worn": worn(1, "Lead", [(1, (0, 0, 4, 1), ["nn"])])}

    cases = [
        ("the textures as they are", drawn, None),
        ("a texture missing", broken(lambda textures: textures.pop("item/arc_boots")), "instead of 52"),
        ("an item of the wrong size", put("item/arc_boots", lambda t: Image.new("RGBA", (32, 16))), "is (32, 16)"),
        ("a tool that hides its crystal", put("item/arc_cutter/silver_flux_crystal",
                                              lambda t: t["item/arc_cutter/lead_flux_crystal"]), "looks the same with"),
        ("a cutter with its blade towards the player", broken(lambda textures: textures.update(
            {name: image.transpose(Image.TRANSPOSE).transpose(Image.ROTATE_180) for name, image in textures.items() if "arc_cutter" in name})),
         "looks at the player"),
        ("a band that is open", put("models/armor/arc_suit_lead_layer_1",
                                    lambda t: cut(t["models/armor/arc_suit_lead_layer_1"], 50, 22)), "a band is open"),
        ("something laid over a hole", over_a_hole, "has a hole"),
        ("a module in two pieces", put("item/servo_module", split), "falls into"),
        ("a module without its socket", put("item/sight_module", lambda t: cut(t["item/sight_module"], 7, 13)), "another socket"),
        ("two modules alike", put("item/servo_module", lambda t: t["item/sight_module"]), "nearly the same picture"),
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


# ---------------------------------------------------------------- the sheet

def figures(textures, crystal):
    """The suit on a player from ahead and from behind, cut out of the two layers the game gets."""
    views = []
    for behind in (False, True):
        page = Image.new("RGBA", (16, 32), (0, 0, 0, 0))
        draw = ImageDraw.Draw(page)
        draw.rectangle((4, 0, 11, 7), fill=KEY["2"] if behind else KEY["W"])
        draw.rectangle((0, 8, 15, 19), fill=KEY["1"])
        draw.rectangle((4, 20, 11, 31), fill=KEY["1"])
        outer, inner = (textures[f"models/armor/arc_suit_{crystal.lower()}_layer_{n}"] for n in (1, 2))
        limb, trunk, head = (12, 32, 24) if behind else (4, 20, 8)

        def part(layer, box, *to):
            cut_out = layer.crop(box)
            page.alpha_composite(cut_out, to[0])
            if len(to) > 1:
                page.alpha_composite(cut_out.transpose(Image.FLIP_LEFT_RIGHT), to[1])

        part(inner, (limb, 20, limb + 4, 32), (4, 20), (8, 20))
        part(inner, (trunk, 20, trunk + 8, 32), (4, 8))
        part(outer, (limb, 20, limb + 4, 32), (4, 20), (8, 20))
        part(outer, (trunk, 20, trunk + 8, 32), (4, 8))
        part(outer, (40 + limb, 20, 44 + limb, 32), (0, 8), (12, 8))
        part(outer, (head, 8, head + 8, 16), (4, 0))
        views.append(page)
    return views


def sheet(textures):
    small, head = (ImageFont.load_default(size=n) for n in (13, 20))
    page = Image.new("RGBA", (1120, 1010), PANEL)
    draw = ImageDraw.Draw(page)
    draw.text((28, 14), "Tools, Arc Suit and modules: the textures the game gets", fill=INK, font=head)
    for column, crystal in enumerate(CRYSTALS):
        draw.text((190 + 150 * column, 52), crystal, fill=MUTED, font=small)
    for row, tool in enumerate((*TOOLS, "arc_chestplate")):
        y = 74 + row * 84
        draw.text((28, y + 26), tool.replace("_", " ").title(), fill=INK, font=small)
        for column, crystal in enumerate(CRYSTALS):
            image = textures[f"item/{tool}" + ("" if crystal == "empty" else f"/{crystal.lower()}_flux_crystal")]
            gear.slot(draw, page, image, 190 + 150 * column, y, 4)
            gear.slot(draw, page, image, 268 + 150 * column, y + 54, 1)
    y = 420
    draw.text((28, y + 60), "Worn", fill=INK, font=small)
    for column, crystal in enumerate(CRYSTALS):
        for n, view in enumerate(figures(textures, crystal)):
            page.alpha_composite(view.resize((64, 128), Image.NEAREST), (180 + 150 * column + 70 * n, y))
    for column, name in enumerate(("arc_helmet", "arc_leggings", "arc_boots", *(f"{module}_module" for module in MODULES))):
        x, y = 28 + 134 * (column % 8), 580 + 210 * (column // 8)
        draw.text((x, y), name.replace("_", " ").title(), fill=INK, font=small)
        gear.slot(draw, page, textures[f"item/{name}"], x, y + 22, 6)
        gear.slot(draw, page, textures[f"item/{name}"], x, y + 138, 2)
        gear.slot(draw, page, textures[f"item/{name}"], x + 44, y + 156, 1)
    out = CANDIDATES / "gear_textures.png"
    page.convert("RGB").save(out)
    print(f"wrote {out.as_posix()} {page.size}")


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    textures = check()
    for name, image in textures.items():
        path = TEXTURES / f"{name}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        image.save(path)
    print(f"checked and wrote {len(textures)} textures")
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    sheet(textures)


if __name__ == "__main__":
    main()
