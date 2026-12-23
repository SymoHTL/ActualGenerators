"""The four item icons Symo sent back, as they are in the game after his answers of 2026-12-19
("flux coupler should be B but then have the crystal texture inside of it when a crystal is
inside of it, link range C but make it the same proportions as the dimension card, ultimate
now sstill not purple enough", and then, of the three turned plates this sheet showed: "the pad
icons are all trash, take the current one make it a bit bigger but make it less blue since it
isnt blue ingame"; and of the coupler: "the flux coupler is not the one i picked from before
tho", then, with candidate A's picture, "yeah but the empty one isnt the one i picked earlier i
picked this one"), each beside what it was.

Writes art/mockups/candidates/icons.png only: every picture at 10x on a slot's grey and in a
vanilla inventory slot at GUI scale 3, 2 and 1, and a last row of the items they lie beside.
Nothing here writes a texture: the drawings are generate_item_mockups.py's, which owns them.

  Logic Pad        the pad is a block, so its icon is its model. "before" is the slab at a
                   block's size with its ring in the mod's blue. "now" is READ off the model
                   datagen wrote and the texture it names: the same slab at the same angle,
                   larger, its ring the colour a placed pad shows on its first channel. Worked
                   out here from the model's own numbers, not a screenshot.
  Flux Coupler     two picks of the first sheet of 2026-12-19, both kept here as drawn then:
                   empty it is A (taller jaws, an arc of flux between their tips), holding a
                   crystal it is B (the clip with a shard standing in it) in that crystal's
                   own colours. The pictures in the game must be those two pixel for pixel.
  Link Range Upg.  his pick C, the card with the arcs, on the Unbound Link Card's own body (one
                   function draws both); that card stands beside it.
  Ultimate Tier    the Nether Star's violet (until 12-18), the palette's Void (12-18), and a
                   ramp of its own.

check() refuses a flat picture that is empty, uses a colour off the ramps, or whose outline
does not stand off a slot's grey; pad_check() refuses a pad that is a block's size in a slot or
mostly blue (the old one is both); `--selftest` shows each refusing.

Run from the repository root: python art/mockups/generate_icon_candidates.py [--selftest]"""
import json
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import generate_item_mockups as items  # noqa: E402  (the ramps and the drawings themselves)

OUT = Path("art/mockups/candidates/icons.png")
PAD_MODEL = Path("src/generated/resources/assets/actualgenerators/models/block/logic_pad_item.json")
TEXTURES = Path("src/main/resources/assets/actualgenerators/textures")
N = 16
SLOT = (139, 139, 139)
CASING, NICKEL, FLUX, VOID = items.CASING, items.NICKEL, items.FLUX, items.VOID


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

# A model face's shade as the game bakes it, and its name by (axis, far side).
LIGHT = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}
FACES = {(0, 0): "west", (0, 1): "east", (1, 0): "down", (1, 1): "up", (2, 0): "north", (2, 1): "south"}


def auto_uv(face, lo, hi):
    """The uv the game gives a face that names none (BlockElement.uvsByFace)."""
    (x0, y0, z0), (x1, y1, z1) = lo, hi
    return {"down": (x0, 16 - z1, x1, 16 - z0), "up": (x0, z0, x1, z1),
            "north": (16 - x1, 16 - y1, 16 - x0, 16 - y0), "south": (x0, 16 - y1, x1, 16 - y0),
            "west": (z0, 16 - y1, z1, 16 - y0), "east": (16 - z1, 16 - y1, 16 - z0, 16 - y0)}[face]


def local(face, point, lo, hi):
    """Where on its face a point is, 0 to 1 from the face's top left as seen from outside."""
    (x, y, z), (x0, y0, z0), (x1, y1, z1) = point, lo, hi
    fx, fy, fz = (x - x0) / (x1 - x0), (y - y0) / (y1 - y0), (z - z0) / (z1 - z0)
    return {"north": (1 - fx, 1 - fy), "south": (fx, 1 - fy), "east": (1 - fz, 1 - fy),
            "west": (fz, 1 - fy), "up": (fx, fz), "down": (fx, 1 - fz)}[face]


def box(size, lo, hi, rotation, scale, texture):
    """One model element in `texture` (a sixteen-pixel picture, loaded) as an inventory slot
    shows it: the item transform's rotation about x then y (degrees) and its scale, ray-cast at
    `size` pixels. Every face takes the uv the game gives a face that names none."""
    ax, ay = math.radians(rotation[0]), math.radians(rotation[1])

    def to_model(v):
        # The inverse of Rx Ry: undo the tilt, then the turn.
        x, y, z = v
        y, z = y * math.cos(ax) + z * math.sin(ax), -y * math.sin(ax) + z * math.cos(ax)
        x, z = x * math.cos(ay) - z * math.sin(ay), x * math.sin(ay) + z * math.cos(ay)
        return (x, y, z)

    direction = to_model((0.0, 0.0, -1.0))
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out = img.load()
    for py in range(size):
        for px_ in range(size):
            sx = ((px_ + 0.5) / size * 16 - 8) / scale
            sy = (8 - (py + 0.5) / size * 16) / scale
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
            name = FACES[face]
            u0, v0, u1, v1 = auto_uv(name, lo, hi)
            a, b = local(name, tuple(origin[i] + direction[i] * near for i in range(3)), lo, hi)
            u, v = u0 + (u1 - u0) * a, v0 + (v1 - v0) * b
            r, g, b_, alpha = texture[min(15, max(0, int(u))), min(15, max(0, int(v)))]
            light = LIGHT[name]
            out[px_, py] = (int(r * light), int(g * light), int(b_ * light), alpha)
    return img


# The slab the pad's item has always been, and a block's own place in a slot (the parent
# minecraft:block/block), which it had until 2026-12-19.
PAD_SLAB = ((2, 2, 7), (14, 14, 9))
BLOCK_GUI = ((30, 225), 0.625)


def pad_blue():
    """The pad's texture until 2026-12-19: the ring in the mod's blue."""
    plate = items.pad_plate()
    plate.paint(items.PAD_RING, FLUX, items.PAD_AT, items.PAD_AT)
    return plate.img


def pad_view(texture, rotation, scale, slab=PAD_SLAB):
    loaded = texture.load()
    return lambda size: box(size, slab[0], slab[1], rotation, scale, loaded)


def pad_before():
    return pad_view(pad_blue(), *BLOCK_GUI)


def pad_now():
    """The pad as the game draws it in a slot: its element, its transform and its texture are
    read off the model datagen wrote and the committed file that model names, not copied here."""
    model = json.loads(PAD_MODEL.read_text())
    (element,) = model["elements"]
    gui = model["display"]["gui"]
    faces = element["faces"]
    if len(faces) != 6 or any(face != {"texture": "#pad"} for face in faces.values()):
        raise SystemExit(f"{PAD_MODEL}: a face this script does not draw: {faces}")
    tilt, turn, roll = gui["rotation"]
    if roll or len(set(gui["scale"])) != 1 or gui.get("translation"):
        raise SystemExit(f"{PAD_MODEL}: a slot transform this script does not draw: {gui}")
    name = model["textures"]["pad"].split(":", 1)[1]
    texture = Image.open(TEXTURES / f"{name}.png").convert("RGBA")
    return pad_view(texture, (tilt, turn), gui["scale"][0], (tuple(element["from"]), tuple(element["to"])))


# The pad in a slot of sixteen is at least this tall (a block's own size left it ten), and no
# more than this share of it is blue (the old ring made it three quarters).
PAD_TALL = 12
PAD_BLUE = 0.25


def blue(pixel):
    return pixel[2] - pixel[0] > 80


def pad_check(label, view):
    """What is wrong with one view of the pad, as lines."""
    px = view(N).load()
    seen = [px[x, y] for y in range(N) for x in range(N) if px[x, y][3]]
    ys = [y for y in range(N) for x in range(N) if px[x, y][3]]
    if not seen:
        return [f"Logic Pad {label}: empty"]
    problems = []
    tall = max(ys) - min(ys) + 1
    if tall < PAD_TALL:
        problems.append(f"Logic Pad {label}: {tall} tall in a slot of {N}, under {PAD_TALL}")
    share = sum(blue(pixel) for pixel in seen) / len(seen)
    if share > PAD_BLUE:
        problems.append(f"Logic Pad {label}: {share:.0%} of it is blue, and no placed pad is")
    return problems


# ---------------------------------------------------------------- the Flux Coupler

def coupler_before():
    """The coupler until 2026-12-19: a frame round the one blue crystal that no longer exists."""
    c = items.Canvas()
    c.rect(3, 5, 12, 13, CASING[2])
    c.rect(4, 6, 11, 12, CASING[1])
    c.hline(3, 12, 13, CASING[0])
    c.hline(4, 11, 6, CASING[3])
    c.rect(6, 2, 9, 3, FLUX[2])
    c.rect(5, 4, 10, 8, FLUX[2])
    c.rect(6, 3, 8, 7, FLUX[3])
    c.vline(7, 3, 7, FLUX[4])
    c.rect(9, 4, 10, 8, FLUX[1])
    c.hline(5, 10, 9, FLUX[0])
    c.dot(12, 11, CASING[3])
    c.dot(13, 12, CASING[3])
    c.dot(13, 13, CASING[2])
    return c.img


# Candidate B of the first sheet of 2026-12-19, kept here as he picked it: the clip, and a shard
# of the Lead Flux Crystal standing in it. The coupler holding that crystal must be this.
B_CLIP = [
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
B_SHARD = [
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
B_LEAD = [(24, 26, 52), (44, 48, 96), (72, 80, 148), (112, 124, 196), (176, 188, 240)]


def coupler_b():
    table = {str(i): CASING[i] for i in range(5)}
    table.update({"abcde"[i]: B_LEAD[i] for i in range(5)})
    art = ["".join(s if s != "." else c for c, s in zip(clip, shard)) for clip, shard in zip(B_CLIP, B_SHARD)]
    return paint(art, table)


A_EMPTY = [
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
]
A_FLUX = [(10, 48, 70), (16, 88, 128), (26, 138, 190), (62, 194, 236), (146, 236, 255)]


def coupler_a():
    table = {str(i): CASING[i] for i in range(5)}
    table.update({"abcde"[i]: A_FLUX[i] for i in range(5)})
    return paint(A_EMPTY, table)


def coupler_is_a():
    """What is wrong between the coupler with nothing in it and A as picked, as lines."""
    empty = items.coupler_empty().img
    picked = coupler_a()
    off = [(x, y) for y in range(N) for x in range(N) if empty.getpixel((x, y)) != picked.getpixel((x, y))]
    return [f"Flux Coupler with nothing in it: {len(off)} pixels are not A's, the first at {off[0]}"] if off else []


def coupler_is_b():
    """What is wrong between the coupler holding the lead crystal and B as picked, as lines."""
    held = items.coupler_holding(items.LEAD_GEM).img
    picked = coupler_b()
    off = [(x, y) for y in range(N) for x in range(N) if held.getpixel((x, y)) != picked.getpixel((x, y))]
    return [f"Flux Coupler holding the lead crystal: {len(off)} pixels are not B's, the first at {off[0]}"] if off else []


# ---------------------------------------------------------------- the Link Range Upgrade

def range_before():
    """The upgrade until 2026-12-19: an aerial in nickel."""
    c = items.Canvas()
    c.rect(4, 12, 11, 14, CASING[1])
    c.rect(5, 12, 10, 13, CASING[3])
    c.hline(5, 10, 12, CASING[4])
    c.hline(4, 11, 14, CASING[0])
    c.vline(7, 3, 12, NICKEL[1])
    c.vline(8, 3, 12, NICKEL[3])
    for y, half in ((5, 2), (7, 3), (9, 4)):
        c.hline(8 - half, 7 + half, y, NICKEL[2])
        c.dot(8 - half, y, NICKEL[0])
        c.dot(7 + half, y, NICKEL[0])
    for x, y, shade in ((7, 2, 4), (8, 2, 4), (5, 1, 2), (10, 1, 2), (4, 0, 1), (11, 0, 1)):
        c.dot(x, y, FLUX[shade])
    return c.img


# ---------------------------------------------------------------- the Ultimate Tier Upgrade

# The Nether Star's pale violet the Ultimate Tier Upgrade wore until 2026-12-18.
STAR = [(64, 40, 96), (112, 76, 160), (168, 128, 210), (216, 190, 240), (250, 240, 255)]


def tier(ramp):
    return paint(items.TIER_ART, {str(i): ramp[i] for i in range(5)})


# ---------------------------------------------------------------- the checks

def allowed():
    ramps = [CASING, NICKEL, FLUX, VOID, STAR, items.ULTIMATE]
    for _, gem, metal in items.FLUX_CRYSTALS:
        ramps += [gem, metal]
    return {c for ramp in ramps for c in ramp}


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


def check(label, img):
    """What is wrong with one flat picture, as lines; none means it may go on the sheet."""
    problems = []
    opaque = [px for px in img.get_flattened_data() if px[3]]
    if not opaque:
        return [f"{label}: empty"]
    off = {px[:3] for px in opaque} - allowed()
    if off:
        problems.append(f"{label}: {len(off)} colours off the ramps")
    edge = outline(img)
    clear = sum(abs(luminance(c) - luminance(SLOT)) >= STANDS_OFF for c in edge)
    if clear < SHARE * len(edge):
        problems.append(f"{label}: {clear} of {len(edge)} outline pixels stand off a slot's grey")
    return problems


def selftest():
    """Each case must come out as stated; a check that lets a bad one through fails here."""
    card = items.link_range_card().img
    off = card.copy()
    off.putpixel((8, 8), (1, 2, 3, 255))
    grey = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    for y in range(4, 12):
        for x in range(4, 12):
            grey.putpixel((x, y), NICKEL[2] + (255,))

    def with_shard(rows):
        kept = items.COUPLER_SHARD
        items.COUPLER_SHARD = rows
        try:
            items.coupler_check()
            return coupler_is_b()
        except AssertionError as refused:
            return [str(refused)]
        finally:
            items.COUPLER_SHARD = kept

    def with_empty(rows):
        kept = items.COUPLER_EMPTY
        items.COUPLER_EMPTY = rows
        try:
            items.coupler_check()
            return coupler_is_a()
        except AssertionError as refused:
            return [str(refused)]
        finally:
            items.COUPLER_EMPTY = kept

    empty = items.COUPLER_EMPTY
    no_arc = [row.translate(str.maketrans("abcde", ".....")) if any(ch in row for ch in "abcde") else row
              for row in empty]
    short_jaws = empty[:2] + ["................"] + empty[3:]
    shard = items.COUPLER_SHARD
    into_the_bar = shard[:10] + [shard[9]] + shard[11:]
    squat = shard[:1] + ["................"] * 3 + shard[4:]

    cases = [("a picture as drawn passes", check("x", card), False),
             ("a colour off the ramps is refused", check("x", off), True),
             ("an empty picture is refused", check("x", Image.new("RGBA", (N, N), (0, 0, 0, 0))), True),
             ("a mid-grey shape with no outline is refused", check("x", grey), True),
             ("the pad as the game draws it passes", pad_check("now", pad_now()), False),
             ("the pad at a block's size is refused",
              pad_check("small", pad_view(Image.open(TEXTURES / "block/logic_pad.png").convert("RGBA"), *BLOCK_GUI)), True),
             ("the pad with its ring in the mod's blue is refused",
              pad_check("blue", pad_view(pad_blue(), BLOCK_GUI[0], 0.85)), True),
             ("the coupler's shard as drawn is B's", with_shard(shard), False),
             ("a shard that covers the clip's bar is refused", with_shard(into_the_bar), True),
             ("a shard shorter than B's is refused", with_shard(squat), True),
             ("the empty coupler as drawn is A's", with_empty(empty), False),
             ("an empty coupler with no arc is refused", with_empty(no_arc), True),
             ("an empty coupler whose jaws are a pixel shorter than A's is refused", with_empty(short_jaws), True)]
    failed = 0
    for what, problems, refused in cases:
        ok = bool(problems) == refused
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


BESIDE = ["item/lead_flux_crystal", "item/nickel_flux_crystal", "item/silver_flux_crystal",
          "item/lithium_flux_crystal", "item/darmstadtium_flux_crystal",
          "item/energy_upgrade", "item/speed_upgrade", "item/overclock_upgrade", "item/stack_upgrade",
          "item/unbound_link_card", "item/config_card", "item/linking_tool", "item/filter",
          "item/netherite_tier_upgrade"]


def rows():
    crystals = [(name.split("_")[0], items.coupler_holding(gem).img) for name, gem, metal in items.FLUX_CRYSTALS]
    return [
        [("Logic Pad before", pad_before()), ("now", pad_now()),
         ("placed, on no channel (beside)", texture("block/logic_pad_off")),
         ("placed, first channel (beside)", texture("block/logic_pad"))],
        [("Flux Coupler before", coupler_before()), ("A, as picked", coupler_a()), ("B, as picked", coupler_b()),
         ("empty", items.coupler_empty().img)]
        + [(f"holding a {name} crystal", img) for name, img in crystals],
        [("Link Range Upgrade before", range_before()), ("now", items.link_range_card().img),
         ("the Unbound Link Card", texture("item/unbound_link_card"))],
        [("Ultimate Tier until 12-18", tier(STAR)), ("on 12-18, the Void", tier(VOID)),
         ("now", tier(items.ULTIMATE))],
    ]


def cell(sheet, d, x, y, title, img, big, gui):
    d.text((x, y), title, fill=(20, 20, 20))
    tile = Image.new("RGBA", (16 * big, 16 * big), SLOT + (255,))
    tile.alpha_composite(img(16 * big) if callable(img) else img.resize((16 * big, 16 * big), Image.NEAREST))
    sheet.alpha_composite(tile, (x, y + 14))
    sheet.alpha_composite(slot(img, gui), (x, y + 20 + 16 * big))
    sheet.alpha_composite(slot(img, 2), (x + 18 * gui + 8, y + 20 + 16 * big))
    sheet.alpha_composite(slot(img, 1), (x + 18 * gui + 18 * 2 + 16, y + 20 + 16 * big))


def main():
    big, gui, cols = 10, 3, 7
    cw = 16 * big + 24
    rh = 16 * big + 18 * gui + 50
    table = rows()
    sheet = Image.new("RGBA", (cols * cw + 16, len(table) * rh + 18 * gui * 2 + 40), (198, 198, 198, 255))
    d = ImageDraw.Draw(sheet)
    items.coupler_check()
    problems = coupler_is_a() + coupler_is_b()
    for r, row in enumerate(table):
        for c, (title, img) in enumerate(row):
            if not any(word in title for word in ("before", "until", "beside")):
                problems += pad_check(title, img) if callable(img) else check(title, img)
            cell(sheet, d, 8 + c * cw, 8 + r * rh, title, img, big, gui)
    y = 8 + len(table) * rh
    d.text((8, y), "what they lie beside", fill=(20, 20, 20))
    for i, name in enumerate(BESIDE):
        sheet.alpha_composite(slot(texture(name), gui), (8 + i * 18 * gui, y + 14))
    if problems:
        raise SystemExit("refused: " + "; ".join(problems))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(OUT)
    print(f"wrote {OUT}")


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        selftest()
    main()
