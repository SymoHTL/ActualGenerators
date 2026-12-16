"""Candidates for the weakest item mockups: the Wrench, the Linking Tool and the Filter (Symo's
pick of 2026-12-13, "Claude polishes first": a scripted pass over the weakest mockups, sent as
candidate sheets for him to pick from). The Machine Frame was the fourth; the item went on
2026-12-16 (the Machine Casing stands where it stood), so its three drawings are kept below and
no longer on the sheet.

Writes art/mockups/candidates/tools.png only: each item as it is now and three candidates, at
10x on a slot's grey and in a vanilla inventory slot at GUI scale 3 and 1. Nothing here writes a
texture: the picked drawing goes into the script that owns that texture (generate_item_mockups.py
for the linking tool and the filter, generate_blast_furnace_textures.py for the
wrench). Shapes are masks shaded with the light from the upper left and the outline darkest on
the lower right, as art/palette.gpl says; check() refuses a candidate with a colour off the
ramps below or with nothing drawn, and `--selftest` shows it refusing both.

Run from the repository root: python art/mockups/generate_tool_candidates.py [--selftest]"""
import sys
import math
from pathlib import Path
from PIL import Image, ImageDraw

REPO = Path(".")
OUT = Path("art/mockups/candidates/tools.png")
CASING = [(26, 29, 36), (45, 51, 62), (66, 74, 88), (92, 102, 118), (124, 136, 153)]
NICKEL = [(74, 70, 62), (110, 105, 93), (148, 143, 128), (186, 181, 166), (219, 216, 204)]
FLUX = [(10, 48, 70), (16, 88, 128), (26, 138, 190), (62, 194, 236), (146, 236, 255)]
VOID = [(40, 20, 60), (64, 34, 92), (96, 56, 132), (132, 88, 172), (176, 138, 212)]
STEEL = [(44, 48, 56), (78, 84, 94), (118, 126, 138), (160, 168, 180), (206, 212, 222)]
RED = [(96, 18, 18), (150, 30, 30), (200, 48, 44), (232, 88, 80), (248, 150, 140)]
TRIM = [(38, 36, 38), (64, 61, 62), (92, 88, 89), (122, 118, 118), (156, 152, 151)]
RAMPS = dict(m=STEEL, a=FLUX, v=VOID, r=RED, c=CASING, n=NICKEL, t=TRIM)
N = 16


def blank():
    return [[None] * N for _ in range(N)]


def put(g, x, y, r):
    if 0 <= x < N and 0 <= y < N:
        g[y][x] = r


def disc(g, cx, cy, rad, r, hole=0.0):
    for y in range(N):
        for x in range(N):
            d = math.hypot(x + .5 - cx, y + .5 - cy)
            if hole <= d <= rad:
                put(g, x, y, r)


def clear(g, pred):
    for y in range(N):
        for x in range(N):
            if pred(x + .5, y + .5):
                g[y][x] = None


def bar(g, x0, y0, x1, y1, w, r):
    """Every pixel whose centre lies within w/2 of the segment."""
    dx, dy = x1 - x0, y1 - y0
    L2 = dx * dx + dy * dy
    for y in range(N):
        for x in range(N):
            px, py = x + .5, y + .5
            t = max(0, min(1, ((px - x0) * dx + (py - y0) * dy) / L2)) if L2 else 0
            if math.hypot(px - (x0 + t * dx), py - (y0 + t * dy)) <= w / 2:
                put(g, x, y, r)


def rows(g, art, ox=0, oy=0):
    """Hand map on top: a letter is a region (auto-shaded), letter+digit pairs are not used;
    an upper-case letter is that region's ramp at a fixed shade given by FIXED."""
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            if ch != ".":
                put(g, ox + x, oy + y, ch)


def shade(g):
    """Region letters to colours. A region pixel whose lower or right neighbour is empty is the
    outline (darkest); one whose upper or left neighbour is empty is the lit edge; the rest are
    the body, a shade darker beside the outline. Upper-case letters and digits pass through as
    fixed shades: 'A'..'E' = accent ramp 0..4 of the region named in FIX."""
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    px = img.load()
    def at(x, y):
        return g[y][x] if 0 <= x < N and 0 <= y < N else None
    edge = blank()
    for y in range(N):
        for x in range(N):
            r = g[y][x]
            if r is None or not isinstance(r, str) or len(r) != 1 or not r.islower():
                continue
            dr = at(x + 1, y) != r or at(x, y + 1) != r
            ul_empty = at(x - 1, y) is None or at(x, y - 1) is None
            dr_empty = at(x + 1, y) is None or at(x, y + 1) is None
            if dr_empty:
                edge[y][x] = "out"
            elif ul_empty:
                edge[y][x] = "lit2" if (at(x - 1, y) is None and at(x, y - 1) is None) else "lit"
            elif dr:
                edge[y][x] = "seam"
    for y in range(N):
        for x in range(N):
            r = g[y][x]
            if r is None:
                continue
            if isinstance(r, tuple):
                px[x, y] = r + (255,)
                continue
            ramp = RAMPS[r]
            e = edge[y][x]
            if e == "out":
                s = 0
            elif e == "lit2":
                s = 4
            elif e == "lit":
                s = 3
            elif e == "seam":
                s = 1
            else:
                s = 2
                if edge_near(edge, x, y):
                    s = 1
            px[x, y] = ramp[s] + (255,)
    return img


def edge_near(edge, x, y):
    for dx, dy in ((1, 0), (0, 1)):
        xx, yy = x + dx, y + dy
        if 0 <= xx < N and 0 <= yy < N and edge[yy][xx] == "out":
            return True
    return False


def fix(img, pts):
    px = img.load()
    for (x, y), c in pts.items():
        px[x, y] = c + (255,)
    return img

# ---------------------------------------------------------------- machine frame

def cage(back_fill=None):
    """A cage in cabinet projection, coloured by hand: the front square in 2-pixel bars lit on
    the top and left, the back square and struts one pixel and darker because they are farther."""
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    px = img.load()
    def p(x, y, c):
        px[x, y] = c + (255,)
    F, B, S = 1, 5, 4          # front square x/y 1..10 and 5..14, back offset (+4, -4)
    fx0, fy0, fx1, fy1 = 1, 5, 10, 14
    bx0, by0, bx1, by1 = fx0 + S, fy0 - S, fx1 + S, fy1 - S
    if back_fill:
        for y in range(by0, by1 + 1):
            for x in range(bx0, bx1 + 1):
                p(x, y, back_fill)
    for x in range(bx0, bx1 + 1):
        p(x, by0, STEEL[3]); p(x, by1, STEEL[1])
    for y in range(by0, by1 + 1):
        p(bx0, y, STEEL[2]); p(bx1, y, STEEL[1])
    p(bx0, by0, STEEL[4])
    for i in range(1, S):
        p(fx0 + i, fy0 - i, STEEL[3])
        p(fx1 + i, fy0 - i, STEEL[2])
        p(fx1 + i, fy1 - i, STEEL[1])
    for x in range(fx0, fx1 + 1):
        p(x, fy0, STEEL[4]); p(x, fy0 + 1, STEEL[2])
        p(x, fy1, STEEL[0]); p(x, fy1 - 1, STEEL[2])
    for y in range(fy0, fy1 + 1):
        p(fx0, y, STEEL[4] if y < fy1 else STEEL[0]); p(fx0 + 1, y, STEEL[2] if fy0 < y < fy1 else px[fx0 + 1, y][:3])
        p(fx1, y, STEEL[0]); p(fx1 - 1, y, STEEL[1] if fy0 < y < fy1 else px[fx1 - 1, y][:3])
    p(fx0 + 1, fy0 + 1, STEEL[3])
    for (x, y) in ((fx0, fy0), (fx1 - 1, fy0), (fx0, fy1 - 1), (fx1 - 1, fy1 - 1)):
        pass
    p(fx0, fy0, NICKEL[4]); p(fx1, fy0, NICKEL[3]); p(fx0, fy1, NICKEL[2]); p(fx1, fy1, NICKEL[1])
    return img


def frame_a():
    """A cage in cabinet projection: front square, back square, four struts."""
    return cage()


def frame_b():
    """Front on: three-pixel bevelled bars, a bolt at each corner, one diagonal brace."""
    g = blank()
    for y in range(1, 15):
        for x in range(1, 15):
            if x <= 3 or x >= 12 or y <= 3 or y >= 12:
                put(g, x, y, "m")
    img = shade(g)
    px = img.load()
    for i in range(4, 12):
        px[i, i] = STEEL[3] + (255,)
        if i + 1 < 12:
            px[i + 1, i] = STEEL[1] + (255,)
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        px[x, y] = NICKEL[4] + (255,)
    return img


def frame_c():
    """The cage of A with its back panel dark, so it reads as a box waiting for its insides."""
    return cage(back_fill=CASING[0])

# ---------------------------------------------------------------- wrench

def spanner_head(g, cx, cy, rad, ux, uy, slot, r):
    disc(g, cx, cy, rad, r)
    clear(g, lambda x, y: ((x - cx) * ux + (y - cy) * uy) > 0.2 and abs(-(x - cx) * uy + (y - cy) * ux) < slot)


def wrench_a():
    """A double open-end spanner on the diagonal."""
    g = blank()
    bar(g, 4.2, 11.8, 11.8, 4.2, 2.6, "m")
    s = 1 / math.sqrt(2)
    spanner_head(g, 11.6, 4.4, 3.7, s, -s, 1.15, "m")
    spanner_head(g, 4.0, 12.0, 3.1, -s, s, 0.95, "m")
    return shade(g)


def wrench_b():
    """One open jaw, a long handle with a red grip and a hanging hole."""
    g = blank()
    s = 1 / math.sqrt(2)
    bar(g, 2.6, 13.4, 11.8, 4.2, 2.8, "m")
    spanner_head(g, 11.6, 4.4, 3.8, s, -s, 1.15, "m")
    bar(g, 2.4, 13.6, 6.4, 9.6, 3.2, "r")
    img = shade(g)
    return fix(img, {(3, 12): (26, 29, 36)})


def wrench_c():
    """A combination spanner: an open jaw at the head, a closed ring at the tail."""
    g = blank()
    s = 1 / math.sqrt(2)
    bar(g, 4.2, 11.8, 11.8, 4.2, 2.6, "m")
    spanner_head(g, 11.6, 4.4, 3.7, s, -s, 1.15, "m")
    disc(g, 3.9, 12.1, 3.0, "m")
    clear(g, lambda x, y: math.hypot(x - 3.9, y - 12.1) < 1.2)
    return shade(g)


# ---------------------------------------------------------------- linking tool

def link_a():
    """A wand: steel rod, void grip, a flux crystal at the tip, two sparks."""
    g = blank()
    bar(g, 2.2, 13.8, 10.0, 6.0, 2.2, "m")
    bar(g, 2.2, 13.8, 5.4, 10.6, 2.6, "v")
    img = shade(g)
    crystal = {(11, 2): FLUX[4], (10, 3): FLUX[4], (11, 3): FLUX[3], (12, 3): FLUX[2],
               (9, 4): FLUX[3], (10, 4): FLUX[3], (11, 4): FLUX[2], (12, 4): FLUX[2], (13, 4): FLUX[1],
               (10, 5): FLUX[2], (11, 5): FLUX[2], (12, 5): FLUX[1], (11, 6): FLUX[0],
               (14, 1): FLUX[3], (8, 1): FLUX[2], (14, 7): FLUX[2]}
    return fix(img, crystal)


def ring_px(cx, cy, a_in, a_out, b_in, b_out):
    out = []
    for y in range(N):
        for x in range(N):
            u = ((x + .5 - cx) + (y + .5 - cy)) / math.sqrt(2)
            v = ((x + .5 - cx) - (y + .5 - cy)) / math.sqrt(2)
            eo = (u / a_out) ** 2 + (v / b_out) ** 2
            ei = (u / a_in) ** 2 + (v / b_in) ** 2
            if eo <= 1.0 and ei > 1.0:
                out.append((x, y, u, v))
    return out


def link_b():
    """Two chain links, one steel and one lit, on a short void handle."""
    g = blank()
    bar(g, 1.8, 14.2, 4.0, 12.0, 2.6, "v")
    img = shade(g)
    px = img.load()
    def ring(cx, cy, ramp):
        for x, y, u, v in ring_px(cx, cy, 1.45, 2.95, 2.0, 3.55):
            lit = -(u) * 0.2 + (-(x + y) + (cx + cy)) * 0.25
            k = 4 if lit > 0.9 else 3 if lit > 0.1 else 2 if lit > -0.7 else 1 if lit > -1.4 else 0
            px[x, y] = ramp[k] + (255,)
    ring(11.0, 5.0, FLUX)
    ring(6.2, 9.8, STEEL)
    # the lit link passes over the steel one at its lower end, so they read as interlocked
    for x, y, u, v in ring_px(11.0, 5.0, 1.45, 2.95, 2.0, 3.55):
        if v < -1.9:
            lit = -(u) * 0.2 + (-(x + y) + (11.0 + 5.0)) * 0.25
            px[x, y] = FLUX[3 if lit > 0 else 2] + (255,)
    return img


def link_c():
    """Today's drawing tidied: a stubby tool with an open jaw and a lit lens below it."""
    g = blank()
    bar(g, 2.4, 13.6, 9.0, 7.0, 2.6, "n")
    bar(g, 2.4, 13.6, 5.0, 11.0, 2.8, "v")
    s = 1 / math.sqrt(2)
    spanner_head(g, 11.2, 4.8, 3.4, s, -s, 1.1, "n")
    img = shade(g)
    return fix(img, {(8, 7): FLUX[4], (9, 7): FLUX[3], (8, 8): FLUX[3], (9, 8): FLUX[2], (7, 8): FLUX[1], (8, 9): FLUX[1]})


# ---------------------------------------------------------------- filter

def filter_a():
    """A funnel with a mesh across its mouth."""
    g = blank()
    for y in range(2, 10):
        half = 7 - (y - 2) * 0.62
        for x in range(N):
            if abs(x + .5 - 8) <= half:
                put(g, x, y, "m")
    for y in range(10, 15):
        for x in (7, 8):
            put(g, x, y, "m")
    img = shade(g)
    px = img.load()
    for y in range(3, 9):
        for x in range(2, 14):
            if px[x, y][3] and (x + y) % 3 == 0 and px[x, y][:3] not in (STEEL[0],):
                px[x, y] = FLUX[1] + (255,)
    for x in range(1, 15):
        if px[x, 2][3]:
            px[x, 2] = STEEL[4] + (255,)
    return img


def filter_b():
    """A round sieve: a steel rim, a mesh, one lit cell."""
    g = blank()
    disc(g, 8, 8, 7.2, "m", hole=5.3)
    img = shade(g)
    px = img.load()
    for y in range(N):
        for x in range(N):
            d = math.hypot(x + .5 - 8, y + .5 - 8)
            if d < 5.3:
                px[x, y] = (STEEL[1] if (x % 3 == 1 or y % 3 == 1) else CASING[0]) + (255,)
    for (x, y), c in {(6, 5): FLUX[4], (5, 6): FLUX[3]}.items():
        px[x, y] = c + (255,)
    px[5, 5] = FLUX[3] + (255,)
    px[6, 6] = FLUX[2] + (255,)
    return img


def filter_c():
    """A cartridge: a framed plate with a pull tab and a 3 by 3 of holes, one lit."""
    g = blank()
    for y in range(3, 15):
        for x in range(2, 14):
            put(g, x, y, "n")
    for x in range(6, 10):
        put(g, x, 1, "n"); put(g, x, 2, "n")
    img = shade(g)
    px = img.load()
    for gy in range(3):
        for gx in range(3):
            x0, y0 = 4 + gx * 3, 5 + gy * 3
            for (dx, dy), c in {(0, 0): CASING[0], (1, 0): CASING[1], (0, 1): CASING[1], (1, 1): NICKEL[3]}.items():
                px[x0 + dx, y0 + dy] = c + (255,)
    for (dx, dy), c in {(0, 0): FLUX[2], (1, 0): FLUX[3], (0, 1): FLUX[3], (1, 1): FLUX[4]}.items():
        px[7 + dx, 8 + dy] = c + (255,)
    px[7, 2] = CASING[0] + (255,); px[8, 2] = CASING[0] + (255,)
    return img


ITEMS = [
    ("wrench", [wrench_a, wrench_b, wrench_c]),
    ("linking_tool", [link_a, link_b, link_c]),
    ("filter", [filter_a, filter_b, filter_c]),
]


def on_palette(img):
    allowed = {c for ramp in RAMPS.values() for c in ramp}
    bad = {px[:3] for px in img.get_flattened_data() if px[3] and px[:3] not in allowed}
    return bad


def check(name, label, img):
    """What is wrong with one candidate, as lines; none means it may go on the sheet."""
    problems = []
    bad = on_palette(img)
    if bad:
        problems.append(f"{name} {label}: {len(bad)} colours off the palette")
    if not any(p[3] for p in img.get_flattened_data()):
        problems.append(f"{name} {label}: empty")
    return problems


def selftest():
    """Each case must come out as stated; a check that lets either through fails here."""
    off = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    off.putpixel((3, 3), (1, 2, 3, 255))
    cases = [
        ("a candidate as drawn passes", wrench_a(), False),
        ("a colour off the ramps is refused", off, True),
        ("an empty image is refused", Image.new("RGBA", (N, N), (0, 0, 0, 0)), True),
    ]
    failed = 0
    for what, img, refused in cases:
        got = bool(check("selftest", "x", img))
        ok = got == refused
        failed += not ok
        print(("ok   " if ok else "FAIL ") + what)
    raise SystemExit(1 if failed else 0)


def slot(img, scale):
    """The item in a vanilla inventory slot at GUI scale `scale`."""
    s = Image.new("RGBA", (18, 18), (139, 139, 139, 255))
    d = ImageDraw.Draw(s)
    d.line([(0, 0), (17, 0)], fill=(55, 55, 55)); d.line([(0, 0), (0, 17)], fill=(55, 55, 55))
    d.line([(1, 17), (17, 17)], fill=(255, 255, 255)); d.line([(17, 1), (17, 17)], fill=(255, 255, 255))
    s.alpha_composite(img, (1, 1))
    return s.resize((18 * scale, 18 * scale), Image.NEAREST)


def main():
    big = 10; gui = 3
    cols = 4
    cw = 16 * big + 24
    rh = 16 * big + 18 * gui + 50
    sheet = Image.new("RGBA", (cols * cw + 16, len(ITEMS) * rh + 16), (198, 198, 198, 255))
    d = ImageDraw.Draw(sheet)
    problems = []
    for r, (name, fns) in enumerate(ITEMS):
        cur = Image.open(REPO / f"src/main/resources/assets/actualgenerators/textures/item/{name}.png").convert("RGBA")
        imgs = [("now", cur)] + [(chr(65 + i), fn()) for i, fn in enumerate(fns)]
        for c, (label, img) in enumerate(imgs):
            if label != "now":
                problems += check(name, label, img)
            x = 8 + c * cw; y = 8 + r * rh
            d.text((x, y), f"{name} {label}", fill=(20, 20, 20))
            tile = Image.new("RGBA", (16, 16), (139, 139, 139, 255))
            tile.alpha_composite(img)
            sheet.alpha_composite(tile.resize((16 * big, 16 * big), Image.NEAREST), (x, y + 14))
            sheet.alpha_composite(slot(img, gui), (x, y + 20 + 16 * big))
            sheet.alpha_composite(slot(img, 1), (x + 18 * gui + 8, y + 20 + 16 * big))
    if problems:
        raise SystemExit("refused: " + "; ".join(problems))
    sheet.save(OUT)
    print(f"wrote {OUT}")


if "--selftest" in sys.argv:
    selftest()
main()
