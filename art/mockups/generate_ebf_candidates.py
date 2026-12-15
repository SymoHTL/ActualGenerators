"""Candidates for the Electric Blast Furnace: three looks of the heating coil block, each as a
loose block, at wall scale between the real Machine Casing and Refractory Bricks in every way a
coil is laid (one course between bricks, two courses stacked, a course on casing) and the same
wall at 1x; and three ways to lay the three blocks into the furnace, each at all three stops of
its one slider in isometric with the controller marked. Run from the repo root:

    python art/mockups/generate_ebf_candidates.py

The sizes are Symo's (design/blast-furnace.md, section 9): "one slider with three stops, each
stop two blocks taller and one wider to each side than the last". The counts under each box are
counted from the same function that draws it, and design/electric-blast-furnace.md quotes them.

check() asserts what the sheet would otherwise have to be read for: every coil look stays on
the palette's ramps and continues across a wall both ways (or closes its own frame), and every
layout at every stop is a closed shell that reads the same from all four sides, with the
controller on a casing position and casing left over for the hatches. Seen red on 2026-12-09,
seven mutations, each put in from outside and taken out again: a rod pixel recoloured ("1 rods
does not continue sideways"), a former pixel knocked out ("2 wound on formers does not continue
upwards"), a row in a colour off the ramps, a hole in the guard's frame ("does not close its
own frame"), brick posts on one side only ("B posts at 3x3x4 does not read the same from all
four sides"), a stop one taller instead of two, and brick where the controller stands.
"""

from pathlib import Path

from PIL import Image, ImageDraw

from generate_item_mockups import Canvas, CASING, COPPER, TRIM
from generate_tesla_shapes import shaded

TEX = Path("src/main/resources/assets/actualgenerators/textures/block")
CANDIDATES = Path("art/mockups/candidates")

# art/palette.gpl, "Refractory", darkest first.
REFRACTORY = [(88, 58, 34), (140, 98, 58), (188, 146, 96), (216, 182, 134), (238, 214, 176)]
GAP = CASING[0]
MARK = (62, 194, 236)  # Flux 4: the controller, a colour no block of the furnace wears

PANEL = (60, 60, 66, 255)
INK = (240, 240, 240, 255)
MUTED = (196, 196, 202, 255)


# ---------------------------------------------------------------- the coil block, three looks

def frame(c):
    """A loose block's edge: lit from the upper left like every block of ours."""
    c.hline(0, 15, 0, TRIM[3])
    c.vline(0, 0, 15, TRIM[3])
    c.hline(0, 15, 15, TRIM[1])
    c.vline(15, 0, 15, TRIM[1])


def rods(formed):
    """Look 1: four bare rods across a dark slot, a turn mark every fourth pixel, staggered
    from rod to rod. Every row repeats every four pixels and the stagger every eight rows, so
    a wall of them has no seam."""
    c = Canvas()
    for y in range(16):
        band, row = divmod(y, 4)
        turn = (2 * band) % 4
        for x in range(16):
            turned = x % 4 == turn
            if row == 0:
                colour = COPPER[3] if turned else COPPER[4]
            elif row == 1:
                colour = COPPER[1] if turned else COPPER[2]
            elif row == 2:
                colour = GAP
            else:
                colour = CASING[1]
            c.dot(x, y, colour)
    if not formed:
        frame(c)
    return c


def helix(formed, metal=COPPER):
    """Look 2: two pale ceramic formers a block, each wound with dark copper wire. The wire is
    a stroke two pixels wide that moves a pixel sideways a row; the former is lit along its top.
    The wire is the ramp's dark half: on the first sheet it was the light half, and wire, former
    and the bricks beside them were one peach band. `metal` is the wire's ramp: Symo picked
    this look on 2026-12-09, and generate_ebf_textures.py winds it in copper and constantan."""
    former = [4, 4, 3, 3, 2, 2]
    wire = [(2, 1), (2, 1), (1, 0), (1, 0), (1, 0), (0, 0)]
    c = Canvas()
    for y in range(16):
        row = y % 8
        for x in range(16):
            if row in (0, 7):
                c.dot(x, y, GAP)
                continue
            start = (row - 1) % 4
            light, dark = wire[row - 1]
            if x % 4 == start:
                c.dot(x, y, metal[light])
            elif x % 4 == (start + 1) % 4:
                c.dot(x, y, metal[dark])
            else:
                c.dot(x, y, REFRACTORY[former[row - 1]])
    if not formed:
        frame(c)
    return c


def guarded(formed):
    """Look 3: a casing frame round a dark window with three elements on ceramic ends. Each
    block carries its own frame, loose or in a wall, so a wall of them is a grid of windows."""
    c = Canvas()
    c.rect(0, 0, 15, 15, CASING[2])
    c.hline(0, 15, 0, CASING[3])
    c.vline(0, 0, 15, CASING[3])
    c.hline(0, 15, 15, CASING[1])
    c.vline(15, 0, 15, CASING[1])
    c.rect(2, 2, 13, 13, GAP)
    for top in (3, 7, 11):
        c.hline(3, 12, top, COPPER[3])
        c.hline(3, 12, top + 1, COPPER[1])
        for x in (2, 13):
            c.dot(x, top, REFRACTORY[3])
            c.dot(x, top + 1, REFRACTORY[2])
    return c


# label, the drawing, the (sideways, upwards) repeat that makes it seamless; None = framed
LOOKS = [
    ("1 rods", rods, (4, 8)),
    ("2 wound on formers", helix, (4, 8)),
    ("3 guarded element", guarded, None),
]


# ---------------------------------------------------------------- the furnace, three layouts

def courses(side, tall, x, y, z):
    """A: casing base and cap, and between them whole courses, brick and coil in turn."""
    if y in (0, tall - 1):
        return "casing"
    return "coil" if y % 2 == 0 else "brick"


def posts(side, tall, x, y, z):
    """B: casing base and cap, brick posts up the four corners, coil panels between them."""
    if y in (0, tall - 1):
        return "casing"
    return "brick" if x in (0, side - 1) and z in (0, side - 1) else "coil"


def cage(side, tall, x, y, z):
    """C: every edge of the box is casing; coil fills the four sides, brick the hearth and roof."""
    edges = (x in (0, side - 1)) + (y in (0, tall - 1)) + (z in (0, side - 1))
    if edges >= 2:
        return "casing"
    return "brick" if y in (0, tall - 1) else "coil"


# label, the layout, (side, height) at stops 1 to 3, what to say beside it
LAYOUTS = [
    ("A courses", courses, [(3, 5), (5, 7), (7, 9)],
     ["casing base and cap; between them whole courses, brick and coil in turn",
      "stop N has N coil rings; every course is one block; hatches in the base and cap"]),
    ("B posts", posts, [(3, 4), (5, 6), (7, 8)],
     ["casing base and cap; brick posts up the four corners, coil panels between",
      "the most coil; hatches in the base and cap"]),
    ("C cage", cage, [(3, 4), (5, 6), (7, 8)],
     ["a casing frame along every edge; coil in the four sides, brick hearth and roof",
      "the most casing; hatches anywhere on the frame, the corner posts included"]),
]


def on_surface(side, tall, x, y, z):
    return x in (0, side - 1) or y in (0, tall - 1) or z in (0, side - 1)


def controller(side, tall):
    """The bottom row of the front (south, +z) wall, centred: where every box of ours has it."""
    return side // 2, 0, side - 1


def tally(layout, side, tall):
    counts = {"casing": 0, "brick": 0, "coil": 0}
    for x in range(side):
        for y in range(tall):
            for z in range(side):
                if on_surface(side, tall, x, y, z):
                    counts[layout(side, tall, x, y, z)] += 1
    counts["casing"] -= 1  # the controller stands on one
    counts["batch"] = (side - 2) * (side - 2) * (tall - 2)
    return counts


# ---------------------------------------------------------------- what the sheet need not be read for

def check():
    allowed = set(CASING) | set(COPPER) | set(TRIM) | set(REFRACTORY)
    for label, look, repeat in LOOKS:
        for formed in (False, True):
            tile = look(formed).img
            assert tile.size == (16, 16), f"{label} is not a 16x16 tile"
            stray = {p[:3] for p in tile.getdata()} - allowed
            assert not stray, f"{label} wears a colour off the palette's ramps: {sorted(stray)}"
            assert all(p[3] == 255 for p in tile.getdata()), f"{label} has a hole in it"
        tile = look(True).img
        if repeat is None:
            ring = [tile.getpixel((x, y))[:3] for x in range(16) for y in range(16)
                    if x in (0, 15) or y in (0, 15)]
            assert all(p in CASING for p in ring), f"{label} does not close its own frame"
            continue
        sideways, upwards = repeat
        for x in range(16):
            for y in range(16):
                here = tile.getpixel((x, y))
                assert here == tile.getpixel(((x + sideways) % 16, y)), f"{label} does not continue sideways"
                assert here == tile.getpixel((x, (y + upwards) % 16)), f"{label} does not continue upwards"

    for label, layout, stops, _ in LAYOUTS:
        last = None
        for side, tall in stops:
            size = f"{label} at {side}x{side}x{tall}"
            if last is not None:
                assert (side, tall) == (last[0] + 2, last[1] + 2), f"{size} is not one wider to each side and two taller"
            last = (side, tall)
            for x in range(side):
                for y in range(tall):
                    for z in range(side):
                        if not on_surface(side, tall, x, y, z):
                            continue
                        here = layout(side, tall, x, y, z)
                        assert here in ("casing", "brick", "coil"), f"{size} has a hole in its shell"
                        turned = layout(side, tall, z, y, side - 1 - x)
                        mirrored = layout(side, tall, side - 1 - x, y, z)
                        assert here == turned == mirrored, f"{size} does not read the same from all four sides"
            assert layout(side, tall, *controller(side, tall)) == "casing", f"{size} has no casing where the controller stands"
            counts = tally(layout, side, tall)
            assert counts["coil"] > 0 and counts["brick"] > 0, f"{size} leaves out one of its three blocks"
            assert counts["casing"] >= 5, f"{size} has no room for an energy, two item and two fluid hatches"
            assert counts["batch"] >= 1, f"{size} has nothing inside"


# ---------------------------------------------------------------- drawing

def texture(name):
    image = Image.open(TEX / f"{name}.png").convert("RGBA")
    assert image.size == (16, 16), f"{name}.png is not a 16x16 tile"
    return image


def mean(tile):
    pixels = [p[:3] for p in tile.getdata() if p[3] > 0]
    return tuple(sum(p[i] for p in pixels) // len(pixels) for i in range(3))


ACROSS = 5


def wall(tile, scale):
    """Every way a coil is laid, top to bottom: casing, brick, COIL between bricks, brick, two
    COIL courses stacked with the lower one on casing, casing."""
    casing = texture("machine_casing_formed")
    brick = texture("refractory_bricks_formed")
    rows = [casing, brick, tile, brick, tile, tile, casing]
    image = Image.new("RGBA", (16 * ACROSS, 16 * len(rows)))
    for j, row in enumerate(rows):
        for i in range(ACROSS):
            image.paste(row, (16 * i, 16 * j))
    return image.resize((image.width * scale, image.height * scale), Image.NEAREST)


def block(draw, sx, sy, u, v, colour):
    """One block as three faces with its edges drawn, so the courses of a wall can be counted."""
    top = [(sx + u, sy), (sx + 2 * u, sy + u // 2), (sx + u, sy + u), (sx, sy + u // 2)]
    left = [(sx, sy + u // 2), (sx + u, sy + u), (sx + u, sy + u + v), (sx, sy + u // 2 + v)]
    right = [(sx + u, sy + u), (sx + 2 * u, sy + u // 2), (sx + 2 * u, sy + u // 2 + v),
             (sx + u, sy + u + v)]
    draw.polygon(left, fill=shaded(colour, 0.66), outline=shaded(colour, 0.42))
    draw.polygon(right, fill=shaded(colour, 0.84), outline=shaded(colour, 0.54))
    draw.polygon(top, fill=colour, outline=shaded(colour, 0.70))


def iso(layout, side, tall, colours, u=10, v=10):
    blocks = []
    for x in range(side):
        for y in range(tall):
            for z in range(side):
                if on_surface(side, tall, x, y, z):
                    kind = "controller" if (x, y, z) == controller(side, tall) else layout(side, tall, x, y, z)
                    blocks.append((x, y, z, colours[kind]))
    image = Image.new("RGBA", (2 * side * u + 2, side * u + (tall + 1) * v + 2), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    origin_x = (side - 1) * u
    origin_y = tall * v
    # Painter's order: away from the eye first, then upwards.
    for x, y, z, colour in sorted(blocks, key=lambda b: (b[0] + b[2], b[1])):
        block(draw, (x - z) * u + origin_x, (x + z) * u // 2 - y * v + origin_y, u, v, colour)
    return image


def main():
    check()
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    margin, gap, scale = 24, 24, 3
    look_w = 16 * ACROSS * scale + 10 + 16 * ACROSS
    sheet_w = 2 * margin + len(LOOKS) * look_w + (len(LOOKS) - 1) * gap
    wall_h = 16 * 7 * scale
    looks_bottom = 110 + wall_h
    row_h = 232
    sheet = Image.new("RGBA", (sheet_w, looks_bottom + 70 + len(LAYOUTS) * row_h), PANEL)
    draw = ImageDraw.Draw(sheet)

    draw.text((margin, 10), "Electric Blast Furnace, the heating coil block: three looks. Small pair: loose, and as it "
                            "stands in a wall. Wall (3x, and 1x beside it), top to bottom:", fill=INK)
    draw.text((margin, 24), "machine casing, brick, COIL between bricks, brick, two COIL courses stacked, casing. "
                            "The casing and the bricks are the mod's real textures.", fill=MUTED)
    for index, (label, look, _) in enumerate(LOOKS):
        x = margin + index * (look_w + gap)
        draw.text((x, 46), label, fill=INK)
        loose = look(False).img.resize((48, 48), Image.NEAREST)
        formed = look(True).img.resize((48, 48), Image.NEAREST)
        sheet.paste(loose, (x + 130, 44))
        sheet.paste(formed, (x + 130 + 56, 44))
        look(True).img.save(CANDIDATES / f"ebf_coil_{label[0]}.png")
        sheet.paste(wall(look(True).img, scale), (x, 110))
        sheet.paste(wall(look(True).img, 1), (x + 16 * ACROSS * scale + 10, 110))

    colours = {
        "casing": mean(texture("machine_casing_formed")),
        "brick": mean(texture("refractory_bricks_formed")),
        "coil": COPPER[2],
        "controller": MARK,
    }
    y = looks_bottom + 22
    draw.text((margin, y), "The furnace, three ways to lay it, each at its three stops (one slider; a stop is one wider "
                           "to each side and two taller). Seen from the front left.", fill=INK)
    x = margin
    for name, text in (("casing", "machine casing (a hatch replaces one)"), ("brick", "refractory bricks"),
                       ("coil", "heating coil"), ("controller", "the controller")):
        draw.rectangle([x, y + 18, x + 10, y + 28], fill=colours[name], outline=MUTED)
        draw.text((x + 16, y + 18), text, fill=MUTED)
        x += 40 + 6 * len(text)

    table = []
    for index, (label, layout, stops, lines) in enumerate(LAYOUTS):
        top = looks_bottom + 70 + index * row_h
        bottom = top + row_h - 30
        draw.text((margin, top), label, fill=INK)
        x = margin
        for side, tall in stops:
            picture = iso(layout, side, tall, colours)
            sheet.alpha_composite(picture, (x, bottom - picture.height))
            x += picture.width + 22
        text_x = margin + 420
        for offset, line in enumerate(lines):
            draw.text((text_x, top + 22 + 14 * offset), line, fill=MUTED)
        for stop, (side, tall) in enumerate(stops, start=1):
            counts = tally(layout, side, tall)
            row = (f"stop {stop}:  {side}x{side} footprint, {tall} tall   batch {counts['batch']:>3}   "
                   f"{counts['casing']:>3} casing   {counts['brick']:>3} brick   {counts['coil']:>3} coil")
            draw.text((text_x, top + 64 + 16 * (stop - 1)), row, fill=INK)
            table.append(f"{label}  {row}")

    out = CANDIDATES / "ebf.png"
    sheet.save(out)
    print(f"wrote {out} {sheet.size}")
    for row in table:
        print(row)


if __name__ == "__main__":
    main()
