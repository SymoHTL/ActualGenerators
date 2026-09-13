"""Candidates for the basic Blast Furnace: three refractory brick looks at wall scale beside the
machine casing (a wall is a hundred blocks, so a tile is judged as a wall), and the box at its
smallest, a middle size and its biggest in isometric with the controller marked. Run from the
repo root:

    python art/mockups/generate_blast_furnace_candidates.py

Fire bricks are buff, and the palette has no buff ramp; A and C use a proposed "Refractory" ramp
(to be added to art/palette.gpl if picked), B stays inside the nickel ramp.
"""

from pathlib import Path

from PIL import Image, ImageDraw

from generate_item_mockups import Canvas, NICKEL, TRIM, machine_casing
from generate_tesla_shapes import CONTROLLER, cube

CANDIDATES = Path("art/mockups/candidates")
REFRACTORY = [(88, 58, 34), (140, 98, 58), (188, 146, 96), (216, 182, 134), (238, 214, 176)]
MORTAR = [TRIM[0], TRIM[1], TRIM[2]]


def running_bond(ramp, mortar, band=False):
    """Four courses of bricks, each course offset by half a brick, so the tile continues across a
    wall. Digits index the brick ramp; 'm' is mortar; 'b' is the iron band."""
    rows = [
        "m4333333m4333332",
        "m3222222m3222221",
        "m3222222m3222221",
        "mmmmmmmmmmmmmmmm",
        "3332m43333332m43",
        "2221m32222221m32",
        "2221m32222221m32",
        "mmmmmmmmmmmmmmmm",
        "m4333333m4333332",
        "m3222222m3222221",
        "m3222222m3222221",
        "mmmmmmmmmmmmmmmm",
        "3332m43333332m43",
        "2221m32222221m32",
        "2221m32222221m32",
        "mmmmmmmmmmmmmmmm",
    ]
    if band:
        rows[7] = "bbbbbbbbbbbbbbbb"
        rows[8] = "BBBBBBBBBBBBBBBB"
    c = Canvas()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == "m":
                c.dot(x, y, mortar[1] if (x + y) % 5 else mortar[0])
            elif ch == "b":
                c.dot(x, y, TRIM[3] if x % 4 else TRIM[4])
            elif ch == "B":
                c.dot(x, y, TRIM[1])
            else:
                c.dot(x, y, ramp[int(ch)])
    return c


def ashlar(ramp, mortar):
    """Two courses of big blocks, bevelled, the look of a cast refractory panel wall. The second
    course's block spans the tile's edge, so the wall has no seam."""
    c = Canvas()
    c.rect(0, 0, 15, 15, mortar[0])

    def block(x0, x1, y0, y1, left_edge=True, right_edge=True):
        c.rect(x0, y0, x1, y1, ramp[2])
        c.hline(x0, x1, y0, ramp[3])
        c.hline(x0, x1, y1, ramp[1])
        if left_edge:
            c.vline(x0, y0, y1, ramp[3])
        if right_edge:
            c.vline(x1, y0, y1, ramp[1])

    block(1, 14, 1, 6)
    block(9, 15, 9, 14, right_edge=False)
    block(0, 6, 9, 14, left_edge=False)
    return c


def wall(tile, across=6, down=4, scale=4):
    img = Image.new("RGBA", (16 * across, 16 * down))
    for i in range(across):
        for j in range(down):
            img.paste(tile, (16 * i, 16 * j))
    return img.resize((img.width * scale, img.height * scale), Image.NEAREST)


def mean(tile):
    px = [p[:3] for p in tile.getdata() if p[3] > 0]
    return tuple(sum(c[i] for c in px) // len(px) for i in range(3))


def box(w, h, d, colour, u=7, v=7):
    """The shell of a w x h x d box, controller in the bottom row of the front (south, +z) wall."""
    blocks = []
    for x in range(w):
        for y in range(h):
            for z in range(d):
                if x in (0, w - 1) or y in (0, h - 1) or z in (0, d - 1):
                    controller = (y == 0 and z == d - 1 and x == w // 2)
                    blocks.append((x, y, z, CONTROLLER if controller else colour))
    width = (w + d) * u + 2
    height = (w + d) * u // 2 + (h + 1) * v + 2
    image = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    origin_x = (d - 1) * u
    origin_y = (h - 1) * v + v
    for x, y, z, col in sorted(blocks, key=lambda b: (b[0] + b[2], b[1])):
        sx = (x - z) * u + origin_x
        sy = (x + z) * u // 2 - y * v + origin_y
        cube(draw, sx, sy, u, v, col)
    return image


def main():
    looks = [
        ("A fire brick", running_bond(REFRACTORY, MORTAR)),
        ("B cast blocks", ashlar(NICKEL, MORTAR)),
        ("C strapped brick", running_bond(REFRACTORY, MORTAR, band=True)),
        ("machine casing, for contrast", machine_casing()),
    ]
    scale = 4
    walls = [(label, wall(c.img, scale=scale)) for label, c in looks]
    column = walls[0][1].width + 24
    sheet = Image.new("RGBA", (column * len(walls) + 24, walls[0][1].height + 60 + 9 * 7 + 100), (60, 60, 66, 255))
    draw = ImageDraw.Draw(sheet)
    for i, (label, img) in enumerate(walls):
        x = 24 + i * column
        draw.text((x, 8), label, fill=(240, 240, 240, 255))
        sheet.paste(img, (x, 28), img)
        tile = looks[i][1].img
        sheet.paste(tile, (x + img.width - 16, 8), tile)
    for label, c in looks[:3]:
        c.img.save(CANDIDATES / f"blast_furnace_{label[0].lower()}.png")

    y0 = walls[0][1].height + 60
    draw.text((24, y0 - 20), "the box: 3x4x3 smallest, 4x6x4, 5x9x5 biggest; orange is the controller (front wall, bottom row)",
              fill=(240, 240, 240, 255))
    colour = mean(looks[0][1].img)
    x = 24
    for w, h, d in ((3, 4, 3), (4, 6, 4), (5, 9, 5)):
        img = box(w, h, d, colour)
        sheet.paste(img, (x, y0 + (9 * 7 + 60) - img.height), img)
        x += img.width + 40
    out = CANDIDATES / "blast_furnace.png"
    sheet.save(out)
    print(f"wrote {out} {sheet.size}")


if __name__ == "__main__":
    main()
