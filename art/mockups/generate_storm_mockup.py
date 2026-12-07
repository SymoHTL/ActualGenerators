"""Candidate looks for the Tesla Array's local storm cell.

Three ways of showing "there is a storm over this field and nowhere else", each drawn twice: from
outside the cell, where the edge is the thing to read, and from close up, where the array is.
Blocks are the real textures; sky, ground and weather are flat colour, which is all a mockup of a
weather effect can honestly be.

    python art/mockups/generate_storm_mockup.py
"""
import random
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
TEX = ROOT / "src/main/resources/assets/actualgenerators/textures/block"
OUT = ROOT / "art/mockups/candidates"

SKY_TOP = (104, 158, 206)
SKY_LOW = (168, 202, 232)
GROUND = (86, 106, 62)
DIRT = (94, 76, 54)
CLOUD = (52, 56, 70)
CLOUD_LIT = (86, 92, 112)
RAIN = (162, 190, 214)
BOLT = (236, 240, 255)
ARC = (168, 214, 255)

TOWER_HEIGHT = 5
FIELD = 9
SPACING = 4


def tex(name, size):
    return Image.open(TEX / f"{name}.png").convert("RGBA").resize((size, size), Image.NEAREST)


def sky(width, height):
    image = Image.new("RGBA", (width, height))
    draw = ImageDraw.Draw(image)
    for y in range(height):
        t = y / max(1, height - 1)
        draw.line([(0, y), (width, y)],
                  fill=tuple(round(a + (b - a) * t) for a, b in zip(SKY_TOP, SKY_LOW)))
    return image


def ground(image, px, ground_row):
    draw = ImageDraw.Draw(image)
    top = ground_row * px
    draw.rectangle([0, top, image.width, top + px], fill=GROUND)
    draw.rectangle([0, top + px, image.width, image.height], fill=DIRT)


def array(image, px, left, base_row):
    """The near side of the ring, three towers on it, cages on top."""
    casing = tex("machine_casing_formed", px)
    front = tex("tesla_array_front_formed", px)
    coil = tex("tesla_coil_formed", px)
    cage = tex("capacitance_cage_formed", px)
    controller = FIELD // 2 + 1

    for i in range(FIELD):
        image.alpha_composite(front if i == controller else casing, ((left + i) * px, base_row * px))
    for i in range(0, FIELD, SPACING):
        for step in range(TOWER_HEIGHT):
            image.alpha_composite(coil, ((left + i) * px, (base_row - 1 - step) * px))
        image.alpha_composite(cage, ((left + i) * px, (base_row - 1 - TOWER_HEIGHT) * px))


def cloud(image, px, cell_left, cell_right, row, thickness, rng):
    """A slab with soft ends: what the cell looks like from outside is its edge, so draw the edge."""
    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    span = cell_right - cell_left
    fade = max(3, span // 8)
    for i in range(span):
        x = cell_left + i
        edge = min(i, span - 1 - i)
        taper = min(1.0, (edge + 1) / fade)
        tall = max(1, round(thickness * taper))
        alpha = round(235 * min(1.0, taper * 1.2))
        for step in range(tall):
            shade = CLOUD_LIT if step == 0 or rng.random() < 0.18 else CLOUD
            top = (row + thickness - tall + step) * px
            draw.rectangle([x * px, top, x * px + px - 1, top + px - 1], fill=shade + (alpha,))
    image.alpha_composite(layer)


def rain(image, px, cell_left, cell_right, top_row, ground_row, rng, density=1.6):
    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    span = cell_right - cell_left
    fade = max(3, span // 8)
    for _ in range(round(span * (ground_row - top_row) * density)):
        i = rng.randrange(span)
        if rng.random() > min(1.0, (min(i, span - 1 - i) + 1) / fade):
            continue
        x = (cell_left + i) * px + rng.randrange(px)
        y = rng.randrange(top_row * px, ground_row * px)
        length = min(rng.randrange(px, px * 3), ground_row * px - y)
        draw.line([(x, y), (x - 1, y + length)], fill=RAIN + (rng.randrange(120, 210),))
    image.alpha_composite(layer)


def bolt(image, px, x, top, bottom, rng, colour=BOLT, width=2):
    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    points = [(x, top)]
    y = top
    while y < bottom:
        y = min(bottom, y + rng.randrange(px, px * 3))
        points.append((points[-1][0] + rng.randrange(-px, px + 1), y))
    draw.line(points, fill=colour + (90,), width=width * 3)
    draw.line(points, fill=colour + (255,), width=width)
    image.alpha_composite(layer)


def arcs(image, px, left, row, rng):
    """Option B: no weather at all, the cages just talk to each other."""
    for i in range(0, FIELD - SPACING, SPACING):
        start = ((left + i) * px + px // 2, row * px)
        end = ((left + i + SPACING) * px + px // 2, row * px)
        layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
        draw = ImageDraw.Draw(layer)
        points = [start]
        for step in range(1, 8):
            t = step / 8
            points.append((round(start[0] + (end[0] - start[0]) * t),
                           round(start[1] - px * 1.4 + rng.randrange(-px, px))))
        points.append(end)
        draw.line(points, fill=ARC + (110,), width=5)
        draw.line(points, fill=ARC + (255,), width=2)
        image.alpha_composite(layer)


def dome(image, px, cell_left, cell_right, ground_row, top, rng):
    """Option C: the cell's edge drawn as a line, the way the Linking Tool draws reach."""
    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    span = (cell_right - cell_left) * px
    box = [cell_left * px, ground_row * px - top, cell_right * px, ground_row * px + top]
    for start in range(180, 360, 6):
        draw.arc(box, start, start + 4, fill=(226, 238, 255, 190), width=3)
    image.alpha_composite(layer)


def panel(width, height, px, look, radius, seed):
    rng = random.Random(seed)
    image = sky(width * px, height * px)
    ground_row = height - 3
    base_row = ground_row - 1
    left = width // 2 - FIELD // 2
    cage_row = base_row - 1 - TOWER_HEIGHT
    cell_left = max(0, width // 2 - radius)
    cell_right = min(width, width // 2 + radius)
    thickness = max(3, height // 7)
    cloud_row = max(0, cage_row - 3 - thickness)

    ground(image, px, ground_row)
    if cell_left > 4:
        # Only where there is clear sky to show: in the close view the cell is all there is.
        ImageDraw.Draw(image).ellipse([px, px, px * 4, px * 4], fill=(255, 244, 196, 255))
    if look in ("A", "C"):
        cloud(image, px, cell_left, cell_right, cloud_row, thickness, rng)
        rain(image, px, cell_left, cell_right, cloud_row + thickness, ground_row, rng)
    if look == "C":
        dome(image, px, cell_left, cell_right, ground_row, (ground_row - cloud_row) * px, rng)
    array(image, px, left, base_row)
    if look == "B":
        arcs(image, px, left, cage_row, rng)
        for i in range(0, FIELD, SPACING * 2):
            bolt(image, px, (left + i) * px + px // 2, 0, cage_row * px, rng, ARC, 1)
    else:
        strike = left + SPACING * rng.randrange(0, 3)
        bolt(image, px, strike * px + px // 2, (cloud_row + thickness) * px, cage_row * px, rng)
    return image


LOOKS = {
    "A": "A  weather cell: a dark slab over the field, rain under it, bolts onto the cages",
    "B": "B  no weather: arcs between the cages and bolts into the sky, nothing else changes",
    "C": "C  weather cell with its edge drawn, the way the Linking Tool draws reach",
}


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    label = 22
    wide = panel(100, 30, 8, "A", 36, 1)
    close = panel(25, 15, 16, "A", 36, 1)
    sheet = Image.new("RGBA", (wide.width + close.width, (wide.height + label) * 3), (24, 24, 28, 255))
    draw = ImageDraw.Draw(sheet)
    for row, look in enumerate(LOOKS):
        y = row * (wide.height + label)
        draw.text((8, y + 6), LOOKS[look], fill=(226, 226, 232, 255))
        sheet.alpha_composite(panel(100, 30, 8, look, 36, row + 1), (0, y + label))
        sheet.alpha_composite(panel(25, 15, 16, look, 36, row + 1), (wide.width, y + label))
    sheet.save(OUT / "tesla_storm.png")
    print("wrote", OUT / "tesla_storm.png", sheet.size)


if __name__ == "__main__":
    main()
