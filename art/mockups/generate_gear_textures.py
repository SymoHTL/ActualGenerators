"""

    python art/mockups/generate_gear_textures.py              check(), 21 textures, one sheet
    python art/mockups/generate_gear_textures.py --selftest   check() on broken input

The suit is the game's iron armour on the Steel ramp with copper laid round it.

check() asserts what a sheet would otherwise have to be read for:
- every texture is there, 16x16 for an item and 64x32 for a worn layer;
- no two crystals make the same picture of the chestplate, and none looks like the empty one;
- a band round the suit goes the whole way round, and nothing is laid where the armour has a hole.
"""

import sys

from PIL import Image, ImageDraw, ImageFont

import generate_gear_candidates as gear
from generate_item_mockups import DARMSTADTIUM_GEM, SILVER_GEM
from generate_new_machine_candidates import CANDIDATES, INK, KEY, MUTED, PANEL
from generate_ore_textures import ROOT, vanilla

TEXTURES = ROOT / "src/main/resources/assets/actualgenerators/textures"
LOOK = "wound"
gear.CRYSTALS.update({"Silver": SILVER_GEM, "Darmstadtium": DARMSTADTIUM_GEM})
CRYSTALS = ("empty", "Lead", "Nickel", "Silver", "Lithium", "Darmstadtium")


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
        out[where.format("arc_chestplate")] = gear.icon(LOOK, "chestplate", crystal)
        for layer in (1, 2):
            out[f"models/armor/arc_suit_{name}_layer_{layer}"] = worn(layer, crystal)
    for piece in ("helmet", "leggings", "boots"):
        out[f"item/arc_{piece}"] = gear.icon(LOOK, piece, "empty")
    return out


# ---------------------------------------------------------------- check()

def check(textures=None):
    textures = textures or drawn()
    assert len(textures) == 21, f"{len(textures)} textures instead of 21"
    for name, image in textures.items():
        size = (64, 32) if name.startswith("models/") else (16, 16)
        assert image.size == size, f"{name} is {image.size}"
    seen = {"empty": textures["item/arc_chestplate"]}
    for crystal in CRYSTALS[1:]:
        image = textures[f"item/arc_chestplate/{crystal.lower()}_flux_crystal"]
        for other, theirs in seen.items():
            assert gear.apart(image, theirs) >= 3, f"the arc_chestplate looks the same with {crystal} and {other}"
        seen[crystal] = image
    copper = {tuple(KEY[letter]) for letter in "klmno"}
    for crystal in CRYSTALS:
        for layer, box, _ in BANDS:
            image = textures[f"models/armor/arc_suit_{crystal.lower()}_layer_{layer}"]
            for x in range(box[0], box[2]):
                for y in range(box[1], box[3]):
                    assert image.getpixel((x, y))[:3] in copper, f"a band is open at {x}, {y} of layer {layer} ({crystal})"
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

    def over_a_hole():
        return {"worn": worn(1, "Lead", [(1, (0, 0, 4, 1), ["nn"])])}

    cases = [
        ("the textures as they are", drawn, None),
        ("a texture missing", broken(lambda textures: textures.pop("item/arc_boots")), "instead of 21"),
        ("an item of the wrong size", put("item/arc_boots", lambda t: Image.new("RGBA", (32, 16))), "is (32, 16)"),
        ("a chestplate that hides its crystal", put("item/arc_chestplate/silver_flux_crystal",
                                                    lambda t: t["item/arc_chestplate/lead_flux_crystal"]), "looks the same with"),
        ("a band that is open", put("models/armor/arc_suit_lead_layer_1",
                                    lambda t: cut(t["models/armor/arc_suit_lead_layer_1"], 50, 22)), "a band is open"),
        ("something laid over a hole", over_a_hole, "has a hole"),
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
    page = Image.new("RGBA", (1120, 540), PANEL)
    draw = ImageDraw.Draw(page)
    draw.text((28, 14), "Arc Suit: the textures the game gets", fill=INK, font=head)
    for column, crystal in enumerate(CRYSTALS):
        draw.text((190 + 150 * column, 52), crystal, fill=MUTED, font=small)
    y = 74
    draw.text((28, y + 26), "Arc Chestplate", fill=INK, font=small)
    for column, crystal in enumerate(CRYSTALS):
        image = textures["item/arc_chestplate" + ("" if crystal == "empty" else f"/{crystal.lower()}_flux_crystal")]
        gear.slot(draw, page, image, 190 + 150 * column, y, 4)
        gear.slot(draw, page, image, 268 + 150 * column, y + 54, 1)
    y = 168
    draw.text((28, y + 60), "Worn", fill=INK, font=small)
    for column, crystal in enumerate(CRYSTALS):
        for n, view in enumerate(figures(textures, crystal)):
            page.alpha_composite(view.resize((64, 128), Image.NEAREST), (180 + 150 * column + 70 * n, y))
    for column, name in enumerate(("arc_helmet", "arc_leggings", "arc_boots")):
        x, y = 28 + 134 * column, 328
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
