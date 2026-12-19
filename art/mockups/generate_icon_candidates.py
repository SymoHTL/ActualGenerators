"""Candidates for three item icons Symo asked to have redone (2026-12-18: "we need to update:
pad icon, flux coupler icon, link range upgrade, ultimate tier upgrade should be purple"): the
Logic Pad, the Flux Coupler and the Link Range Upgrade. The tier upgrade is done, in
generate_item_mockups.py; its before and after stand in the last row.

Writes art/mockups/candidates/icons.png only: each item as it is now and three candidates, at
10x on a slot's grey and in a vanilla inventory slot at GUI scale 3 and 1, and a last row of
the items they lie beside. Nothing here writes a texture: the picked drawing goes into
generate_item_mockups.py, which owns all three.

What each answers:
  Logic Pad        its item model is the 3D slab, which the inventory shows edge-on at an angle:
                   a plate six pixels wide with the ring unreadable ("now" is that view worked
                   out here from the model's own numbers, not a screenshot). A, B and C are the
                   plate face-on: in the item's blue, as a pad on all sixteen channels, as a
                   pad on four.
  Flux Coupler     it shows the one blue Flux Crystal that no longer exists. A is the clip
                   empty, B holds the Lead Flux Crystal, C a crystal in the three chemistries.
  Link Range Upg.  a two-pixel mast in nickel on a slot's grey. A is a chip like the machine
                   upgrades (it goes in the Energy Injector now), B the aerial with an outline,
                   C a card like the Unbound Link Card it shares the slot row with.

check() refuses a candidate that is empty, uses a colour off the ramps and dyes below, or
whose outline does not stand off a slot's grey; `--selftest` shows it refusing each.

Run from the repository root: python art/mockups/generate_icon_candidates.py [--selftest]"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import generate_item_mockups as items  # noqa: E402  (the ramps, the pad's ring and plate)

OUT = Path("art/mockups/candidates/icons.png")
TEXTURES = Path("src/main/resources/assets/actualgenerators/textures")
N = 16
SLOT = (139, 139, 139)
CASING, NICKEL, FLUX, VOID, GOLD = items.CASING, items.NICKEL, items.FLUX, items.VOID, items.GOLD
SILVER = items.SILVER
GEMS = (items.LEAD_GEM, items.NICKEL_GEM, items.LITHIUM_GEM)
# The game's sixteen dyes by channel id (DyeColor's texture colours), which tint the ring.
DYES = [0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
        0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21]


def rgb(colour):
    return (colour >> 16 & 0xFF, colour >> 8 & 0xFF, colour & 0xFF)


def key(**ramps):
    """Characters to colours: digits are the casing, each named ramp five letters from its first."""
    table = {str(i): CASING[i] for i in range(5)}
    for first, ramp in ramps.items():
        for i in range(5):
            table[chr(ord(first) + i)] = ramp[i]
    return table


def paint(art, table):
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    px = img.load()
    assert len(art) == N and all(len(row) == N for row in art), [len(row) for row in art]
    for y, row in enumerate(art):
        for x, char in enumerate(row):
            if char != ".":
                px[x, y] = table[char] + (255,)
    return img


# ---------------------------------------------------------------- the Logic Pad

def pad_ring(channels):
    """The placed pad face-on, its ring shared by `channels` the way `PadLook` shares it:
    sixteen wedges clockwise from the top, lowest channel first."""
    img = items.pad_off().img.copy()
    px = img.load()
    for (x, y), grey in items.pad_body().items():
        wedge = items.pad_wedge(x, y)
        dye = rgb(DYES[channels[wedge * len(channels) // items.PAD_WEDGES]])
        px[items.PAD_AT + x, items.PAD_AT + y] = tuple(c * grey // 255 for c in dye) + (255,)
    return img


def pad_a():
    """Face-on, in the item's blue: the texture the slab already wears."""
    return items.pad_base().img.copy()


def pad_b():
    """Face-on, a pad on all sixteen channels."""
    return pad_ring(list(range(16)))


def pad_c():
    """Face-on, a pad on four channels: light blue, yellow, lime, red."""
    return pad_ring([3, 4, 5, 14])


def slab(size):
    """The Logic Pad's item model as the inventory shows it: block/logic_pad_item, a slab from
    (2, 2, 7) to (14, 14, 9), under block/block's gui transform (30 and 225 degrees, 0.625)."""
    texture = items.pad_base().img.load()
    lo, hi = (2.0, 2.0, 7.0), (14.0, 14.0, 9.0)
    ax, ay = math.radians(30), math.radians(225)

    def to_model(v):
        # The inverse of Rx(30) Ry(225): undo the tilt, then the turn.
        x, y, z = v
        y, z = y * math.cos(ax) + z * math.sin(ax), -y * math.sin(ax) + z * math.cos(ax)
        x, z = x * math.cos(ay) - z * math.sin(ay), x * math.sin(ay) + z * math.cos(ay)
        return (x, y, z)

    direction = to_model((0.0, 0.0, -1.0))
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out = img.load()
    for py in range(size):
        for px_ in range(size):
            sx = ((px_ + 0.5) / size * 16 - 8) / 0.625
            sy = (8 - (py + 0.5) / size * 16) / 0.625
            origin = tuple(8 + c for c in to_model((sx, sy, 100.0)))
            near, far, face = -1e9, 1e9, None
            for axis in range(3):
                if abs(direction[axis]) < 1e-9:
                    if not lo[axis] <= origin[axis] <= hi[axis]:
                        near, far = 1.0, 0.0
                    continue
                t0 = (lo[axis] - origin[axis]) / direction[axis]
                t1 = (hi[axis] - origin[axis]) / direction[axis]
                side = (axis, 0) if t0 < t1 else (axis, 1)
                if min(t0, t1) > near:
                    near, face = min(t0, t1), side
                far = min(far, max(t0, t1))
            if near > far or face is None:
                continue
            x, y, z = (origin[i] + direction[i] * near for i in range(3))
            if face == (2, 0):      # north
                u, v, light = 16 - x, 16 - y, 0.8
            elif face == (2, 1):    # south
                u, v, light = x, 16 - y, 0.8
            elif face[0] == 0:      # east and west
                u, v, light = (16 - z if face[1] else z), 16 - y, 0.6
            else:                   # up and down
                u, v, light = x, (z if face[1] else 16 - z), 1.0 if face[1] else 0.5
            r, g, b, a = texture[min(15, max(0, int(u))), min(15, max(0, int(v)))]
            out[px_, py] = (int(r * light), int(g * light), int(b * light), a)
    return img


# ---------------------------------------------------------------- the Flux Coupler

# The clip: two jaws on a bar. What stands between the jaws is each candidate's own.
CLIP = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "..00........00..",
    ".0430......0430.",
    ".0320......0320.",
    ".03200000000320.",
    ".03344444444320.",
    ".03222222222210.",
    ".01111111111110.",
    "..000000000000..",
    "................",
]


def over(base, art, table):
    """`art` laid over `base`: a '.' leaves what is there."""
    img = base.copy()
    px = img.load()
    for y, row in enumerate(art):
        for x, char in enumerate(row):
            if char != ".":
                px[x, y] = table[char] + (255,)
    return img


def coupler_a():
    """Empty: taller jaws, an arc of flux between their tips."""
    return paint([
        "................",
        "................",
        "..00........00..",
        ".0430......0430.",
        ".032c.e..e.c320.",
        ".032dd.dd.dd320.",
        ".032c..ee..c320.",
        ".0320......0320.",
        ".0320......0320.",
        ".0320......0320.",
        ".03200000000320.",
        ".03344444444320.",
        ".03222222222210.",
        ".01111111111110.",
        "..000000000000..",
        "................",
    ], key(a=FLUX))


GEM = [
    "................",
    ".......dc.......",
    "......decb......",
    ".....ddecbb.....",
    ".....ddecbb.....",
    ".....ddecba.....",
    ".....cdecba.....",
    ".....cdecba.....",
    ".....ccdcba.....",
    ".....bcdcba.....",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
]


def coupler_b():
    """Holding the Lead Flux Crystal, the first one a player has."""
    return over(paint(CLIP, key()), GEM, key(a=items.LEAD_GEM))


def coupler_c():
    """Holding a crystal in the three chemistries: lead, nickel, lithium, left to right."""
    img = paint(CLIP, key())
    px = img.load()
    for y, row in enumerate(GEM):
        for x, char in enumerate(row):
            if char != ".":
                gem = GEMS[0] if x <= 6 else GEMS[1] if x <= 8 else GEMS[2]
                px[x, y] = gem[ord(char) - ord("a")] + (255,)
    return img


# ---------------------------------------------------------------- the Link Range Upgrade

def range_a():
    """A chip like the four machine upgrades, its core a reach ring round a centre, in gold."""
    return paint([
        "................",
        "................",
        "..000000000000..",
        "..044444444440..",
        "h.032222222210.h",
        "..0320bbbb0210..",
        "..032b0000b210..",
        "h.032b0ee0b210.h",
        "..032b0000b210..",
        "..0320bbbb0210..",
        "h.032222222210.h",
        "..031111111110..",
        "..000000000000..",
        "................",
        "................",
        "................",
    ], key(a=GOLD, f=SILVER))


def range_b():
    """The aerial it is now, drawn with an outline and its signal as two arcs a side."""
    return paint([
        "................",
        "..b..........b..",
        ".b..c......c..b.",
        ".b.c...ee...c.b.",
        ".b.c..0dd0..c.b.",
        ".b..c.0000.c..b.",
        "..b...0ih0...b..",
        "......0ih0......",
        "......0ih0......",
        "......0ih0......",
        "......0ih0......",
        "....000ih000....",
        "....0ggihgf0....",
        "...0000000000...",
        "...0344444210...",
        "...0000000000...",
    ], key(a=FLUX, f=NICKEL))


def range_c():
    """A card like the Unbound Link Card, steel where that one is void, its reach as arcs."""
    img = paint([
        "................",
        "................",
        "....00000000....",
        "...0444444440...",
        "...0322222210...",
        "...0322222210...",
        "...0322222210...",
        "...0322222210...",
        "...0322222210...",
        "...0322222210...",
        "...0322222210...",
        "...0322222210...",
        "...0111111110...",
        "....00000000....",
        "................",
        "................",
    ], key())
    px = img.load()
    for y in range(4, 12):
        for x in range(5, 11):
            d = math.hypot(x - 5, 11 - y)
            if d < 1.5:
                px[x, y] = FLUX[4] + (255,)
            elif 2.6 <= d < 3.7:
                px[x, y] = FLUX[3] + (255,)
            elif 5.0 <= d < 6.1:
                px[x, y] = FLUX[2] + (255,)
    return img


ITEMS = [
    ("Logic Pad", "block/logic_pad", [pad_a, pad_b, pad_c]),
    ("Flux Coupler", "item/flux_coupler", [coupler_a, coupler_b, coupler_c]),
    ("Link Range Upgrade", "item/link_range_upgrade", [range_a, range_b, range_c]),
]
BESIDE = ["item/lead_flux_crystal", "item/nickel_flux_crystal", "item/lithium_flux_crystal",
          "item/energy_upgrade", "item/speed_upgrade", "item/overclock_upgrade", "item/stack_upgrade",
          "item/unbound_link_card", "item/config_card", "item/linking_tool", "item/filter",
          "item/netherite_tier_upgrade"]


# ---------------------------------------------------------------- the checks

def allowed():
    colours = {c for ramp in (CASING, NICKEL, FLUX, VOID, GOLD, SILVER) + GEMS for c in ramp}
    for dye in DYES:
        colours |= {tuple(c * grey // 255 for c in rgb(dye)) for grey in items.PAD_GREY.values()}
    plate = items.pad_off().img
    colours |= {px[:3] for px in plate.get_flattened_data() if px[3]}
    return colours


def outline(img):
    """The opaque pixels with a clear one, or the picture's edge, beside them."""
    px = img.load()
    edge = []
    for y in range(N):
        for x in range(N):
            if not px[x, y][3]:
                continue
            beside = ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1))
            if any(not (0 <= bx < N and 0 <= by < N) or not px[bx, by][3] for bx, by in beside):
                edge.append(px[x, y][:3])
    return edge


def luminance(colour):
    return 0.299 * colour[0] + 0.587 * colour[1] + 0.114 * colour[2]


# An outline pixel stands off a slot's grey when it is this much darker or lighter than it.
STANDS_OFF = 40
# This share of the outline has to; the rest may be a highlight that happens to be mid-grey.
SHARE = 0.75


def check(name, label, img):
    """What is wrong with one candidate, as lines; none means it may go on the sheet."""
    problems = []
    opaque = [px for px in img.get_flattened_data() if px[3]]
    if not opaque:
        return [f"{name} {label}: empty"]
    off = {px[:3] for px in opaque} - allowed()
    if off:
        problems.append(f"{name} {label}: {len(off)} colours off the ramps and the dyes")
    edge = outline(img)
    clear = sum(abs(luminance(c) - luminance(SLOT)) >= STANDS_OFF for c in edge)
    if clear < SHARE * len(edge):
        problems.append(f"{name} {label}: {clear} of {len(edge)} outline pixels stand off a slot's grey")
    return problems


def selftest():
    """Each case must come out as stated; a check that lets a bad one through fails here."""
    off = range_a()
    off.putpixel((8, 8), (1, 2, 3, 255))
    grey = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    for y in range(4, 12):
        for x in range(4, 12):
            grey.putpixel((x, y), NICKEL[2] + (255,))
    cases = [("a candidate as drawn passes", range_a(), False),
             ("a colour off the ramps is refused", off, True),
             ("an empty image is refused", Image.new("RGBA", (N, N), (0, 0, 0, 0)), True),
             ("a mid-grey shape with no outline is refused", grey, True)]
    failed = 0
    for what, img, refused in cases:
        ok = bool(check("selftest", "x", img)) == refused
        failed += not ok
        print(("ok   " if ok else "FAIL ") + what)
    raise SystemExit(1 if failed else 0)


# ---------------------------------------------------------------- the sheet

def slot(img, scale):
    """The item in a vanilla inventory slot at GUI scale `scale`; `img` may be drawn at that scale."""
    s = Image.new("RGBA", (18, 18), SLOT + (255,))
    d = ImageDraw.Draw(s)
    d.line([(0, 0), (17, 0)], fill=(55, 55, 55)); d.line([(0, 0), (0, 17)], fill=(55, 55, 55))
    d.line([(1, 17), (17, 17)], fill=(255, 255, 255)); d.line([(17, 1), (17, 17)], fill=(255, 255, 255))
    s = s.resize((18 * scale, 18 * scale), Image.NEAREST)
    drawn = img(16 * scale) if callable(img) else img.resize((16 * scale, 16 * scale), Image.NEAREST)
    s.alpha_composite(drawn, (scale, scale))
    return s


def texture(name):
    return Image.open(TEXTURES / f"{name}.png").convert("RGBA").crop((0, 0, N, N))


# The Nether Star's pale violet the Ultimate Tier Upgrade wore until 2026-12-18.
STAR_BEFORE = [(64, 40, 96), (112, 76, 160), (168, 128, 210), (216, 190, 240), (250, 240, 255)]


def tier_before():
    """The Ultimate Tier Upgrade as it was, drawn from the item script's own map."""
    return paint(items.TIER_ART, {str(i): STAR_BEFORE[i] for i in range(5)})


def cell(sheet, d, x, y, title, img, big, gui):
    d.text((x, y), title, fill=(20, 20, 20))
    tile = Image.new("RGBA", (16 * big, 16 * big), SLOT + (255,))
    tile.alpha_composite(img(16 * big) if callable(img) else img.resize((16 * big, 16 * big), Image.NEAREST))
    sheet.alpha_composite(tile, (x, y + 14))
    sheet.alpha_composite(slot(img, gui), (x, y + 20 + 16 * big))
    sheet.alpha_composite(slot(img, 2), (x + 18 * gui + 8, y + 20 + 16 * big))
    sheet.alpha_composite(slot(img, 1), (x + 18 * gui + 18 * 2 + 16, y + 20 + 16 * big))


def main():
    big, gui, cols = 10, 3, 4
    cw = 16 * big + 24
    rh = 16 * big + 18 * gui + 50
    sheet = Image.new("RGBA", (cols * cw + 16, (len(ITEMS) + 1) * rh + 16), (198, 198, 198, 255))
    d = ImageDraw.Draw(sheet)
    problems = []
    for r, (name, now, candidates) in enumerate(ITEMS):
        current = slab if name == "Logic Pad" else texture(now)
        cells = [("now", current)] + [(chr(65 + i), fn()) for i, fn in enumerate(candidates)]
        for c, (label, img) in enumerate(cells):
            if label != "now":
                problems += check(name, label, img)
            cell(sheet, d, 8 + c * cw, 8 + r * rh, f"{name} {label}", img, big, gui)
    y = 8 + len(ITEMS) * rh
    cell(sheet, d, 8, y, "Ultimate Tier Upgrade before", tier_before(), big, gui)
    cell(sheet, d, 8 + cw, y, "Ultimate Tier Upgrade now", texture("item/ultimate_tier_upgrade"), big, gui)
    d.text((8 + 2 * cw, y), "what they lie beside", fill=(20, 20, 20))
    for i, name in enumerate(BESIDE):
        sheet.alpha_composite(slot(texture(name), gui), (8 + 2 * cw + (i % 6) * 18 * gui, y + 14 + (i // 6) * 18 * gui))
    if problems:
        raise SystemExit("refused: " + "; ".join(problems))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(OUT)
    print(f"wrote {OUT}")


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        selftest()
    main()
