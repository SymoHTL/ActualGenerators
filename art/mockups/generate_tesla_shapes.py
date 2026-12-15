"""The Tesla Array's shape, after Symo picked D with three changes (2026-09-08).

One size slider, five stops. The whole bottom layer is Polymer Decking. In the middle a coil that
gets wider and taller with the slider, standing on a plinth two blocks wider than itself; from the
second stop, six satellites round it on a hexagon -- the smallest build is the middle coil alone,
because "the ones on the side are not in the default (minimum setup)".

Every tower is a ROD, not a post: the corners are cut, so a three-across tower is a plus and a
nine-across one is very nearly a circle. Symo: "the coils themself need to have like their corners
cut to more assemble a circular rod".

These functions are the design. Whatever stands here gets ported to Java as-is.

    python art/mockups/generate_tesla_shapes.py
"""
import math
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
TEX = ROOT / "src/main/resources/assets/actualgenerators/textures/block"
OUT = ROOT / "art/mockups/candidates"

SCALES = (1, 2, 3, 4, 5)
PANEL = (26, 26, 30)
INK = (228, 228, 234)
MUTED = (150, 150, 162)


# ---------------------------------------------------------------- the design

def centre_side(s):
    """Three across at the smallest, eleven at the biggest."""
    return 2 * s + 1


def centre_coils(s):
    """Size three is the old array's twenty-four coils and a cage exactly."""
    return 8 * s


def satellite_side(s):
    """Never one across: a field of 1x1 posts is what this redesign got rid of."""
    return 3 if s <= 3 else 5


def satellite_coils(s):
    """Two thirds of the middle, so the middle is plainly the machine and these frame it."""
    return centre_coils(s) * 2 // 3


def has_satellites(s):
    """The smallest build is the middle coil alone."""
    return s >= 2


def ring_radius(s):
    return centre_side(s) // 2 + satellite_side(s) // 2 + 3 + s


def floor_radius(s):
    if not has_satellites(s):
        return centre_side(s) // 2 + 3
    return ring_radius(s) + satellite_side(s) // 2 + 1


def rod_cells(cx, cz, side):
    """A round rod on a square grid: the corners of the bounding square are cut off."""
    half = side // 2
    limit = (side / 2 - 0.2) ** 2
    return {(cx + x, cz + z) for x in range(-half, half + 1) for z in range(-half, half + 1)
            if x * x + z * z <= limit}


def hex_inside(x, z, radius):
    """A flat-top hexagon: corners east and west, flat walls north and south."""
    apothem = radius * math.sqrt(3) / 2
    if abs(z) > apothem:
        return False
    if abs(x) <= radius / 2:
        return True
    return abs(z) <= apothem * (radius - abs(x)) / (radius / 2)


def hex_floor(radius):
    reach = int(math.ceil(radius))
    return {(x, z) for x in range(-reach, reach + 1) for z in range(-reach, reach + 1)
            if hex_inside(x, z, radius)}


def ring_positions(radius):
    """The six corners of a hexagon, as TeslaShape.compute lays them: by halves and mirrors.

    Rounded from an angle, half of an odd radius landed a block further out on three corners
    than on the fourth, and at size 5 that stood three coil columns past the edge of the deck.
    """
    half = radius // 2
    rise = int(math.floor(radius * math.sqrt(3) / 2 + 0.5))
    return [(radius, 0), (half, rise), (-half, rise), (-radius, 0), (-half, -rise), (half, -rise)]


def is_shell(cells, cell):
    """A rod is a winding round a core: the outside is coil, whatever it wraps is not."""
    x, z = cell
    return any((x + dx, z + dz) not in cells
               for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def rod(cx, cz, side, coils, capped, into):
    """One rod: coil round the outside, copper up the middle, a cage on top if it wears one."""
    cells = rod_cells(cx, cz, side)
    for cell in cells:
        into[cell] = (coils, capped, is_shell(cells, cell))
    return into


def build(s):
    """The floor, and every tower on it as {(x, z): (coils, cage on top, coil rather than core)}."""
    floor = hex_floor(floor_radius(s))
    towers = {}
    rod(0, 0, centre_side(s) + 2, centre_coils(s) // 3, False, towers)
    rod(0, 0, centre_side(s), centre_coils(s), True, towers)
    if has_satellites(s):
        for x, z in ring_positions(ring_radius(s)):
            rod(x, z, satellite_side(s), satellite_coils(s), True, towers)
    return floor, towers


# ---------------------------------------------------------------- drawing

def mean_colour(name):
    """The real texture's average, so a flat voxel still wears the block's own colour."""
    image = Image.open(TEX / f"{name}.png").convert("RGBA")
    pixels = [p for p in image.getdata() if p[3] > 0]
    return tuple(sum(c[i] for c in pixels) // len(pixels) for i in range(3))


PLATING = (198, 202, 209)
CONTROLLER = (206, 148, 62)
COPPER = (192, 107, 81)


def shaded(colour, factor):
    return tuple(min(255, round(c * factor)) for c in colour)


def cube(draw, sx, sy, u, v, colour):
    """One block, drawn as three faces: lit on top, and two walls falling away from it."""
    top = [(sx + u, sy), (sx + 2 * u, sy + u // 2), (sx + u, sy + u), (sx, sy + u // 2)]
    left = [(sx, sy + u // 2), (sx + u, sy + u), (sx + u, sy + u + v), (sx, sy + u // 2 + v)]
    right = [(sx + u, sy + u), (sx + 2 * u, sy + u // 2), (sx + 2 * u, sy + u // 2 + v),
             (sx + u, sy + u + v)]
    draw.polygon(left, fill=shaded(colour, 0.62))
    draw.polygon(right, fill=shaded(colour, 0.80))
    draw.polygon(top, fill=colour)


def iso(floor, towers, u=6, v=6):
    """The structure as a voxel model, which is the only view a shape can be judged from."""
    coil = mean_colour("tesla_coil_formed")
    cage = mean_colour("capacitance_cage_formed")

    blocks = []
    controller = (0, max(z for _, z in floor))
    for x, z in floor:
        blocks.append((x, 0, z, CONTROLLER if (x, z) == controller else PLATING))
    for (x, z), (coils, capped, shell) in towers.items():
        for step in range(coils):
            blocks.append((x, step + 1, z, coil if shell else COPPER))
        if capped:
            blocks.append((x, coils + 1, z, cage))

    xs = [x for x, _, _, _ in blocks]
    zs = [z for _, _, z, _ in blocks]
    ys = [y for _, y, _, _ in blocks]
    x0, x1, z0, z1, y1 = min(xs), max(xs), min(zs), max(zs), max(ys)
    width = (x1 - x0 + z1 - z0 + 2) * u + 2
    height = (x1 - x0 + z1 - z0 + 2) * u // 2 + (y1 + 2) * v + 2
    image = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    origin_x = -x0 * u + (z1) * u
    origin_y = y1 * v + v

    # Painter's order: away from the eye first, then upwards, so the near tower stands in front.
    for x, y, z, colour in sorted(blocks, key=lambda b: (b[0] + b[2], b[1])):
        sx = (x - z) * u + origin_x
        sy = (x + z) * u // 2 - y * v + origin_y
        cube(draw, sx, sy, u, v, colour)
    return image


def plan(floor, towers, px):
    """From above, small: what a player lays out on the ground."""
    xs = [x for x, _ in floor]
    zs = [z for _, z in floor]
    x0, x1, z0, z1 = min(xs), max(xs), min(zs), max(zs)
    image = Image.new("RGBA", ((x1 - x0 + 1) * px, (z1 - z0 + 1) * px), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    coil = mean_colour("tesla_coil_formed")
    controller = (0, z1)
    for x, z in floor:
        colour = CONTROLLER if (x, z) == controller else PLATING
        draw.rectangle([(x - x0) * px, (z - z0) * px, (x - x0 + 1) * px - 1, (z - z0 + 1) * px - 1],
                       fill=colour, outline=shaded(colour, 0.9))
    for (x, z), (_, _, shell) in towers.items():
        colour = coil if shell else COPPER
        draw.rectangle([(x - x0) * px, (z - z0) * px, (x - x0 + 1) * px - 1, (z - z0 + 1) * px - 1],
                       fill=colour, outline=shaded(colour, 0.7))
    return image


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    cells = []
    for s in SCALES:
        floor, towers = build(s)
        wide = max(x for x, _ in floor) - min(x for x, _ in floor) + 1
        tall = max(height for height, _, _ in towers.values()) + 2
        coils = sum(height for height, _, shell in towers.values() if shell)
        cores = sum(height for height, _, shell in towers.values() if not shell)
        cages = sum(1 for _, capped, _ in towers.values() if capped)
        caption = (f"size {s}:  {wide} across,  {tall} tall  |  {coils} coil,  {cores} copper,  "
                   f"{cages} cage,  {len(floor)} decking")
        cells.append((iso(floor, towers, 5, 5), plan(floor, towers, 3), caption))

    gap = 18
    across = 3
    cell_w = max(max(i.width, p.width) for i, p, _ in cells) + gap
    cell_h = max(i.height + p.height for i, p, _ in cells) + gap + 28
    rows = (len(cells) + across - 1) // across
    sheet = Image.new("RGBA", (cell_w * across + gap, cell_h * rows + gap + 34), PANEL + (255,))
    draw = ImageDraw.Draw(sheet)
    draw.text((gap, gap), "Tesla Array, design D as picked: hex floor of Polymer Decking, a rod coil "
                          "on a plinth in the middle, six satellites from size 2, corners cut off "
                          "every tower", fill=INK)
    for index, (picture, plan_image, caption) in enumerate(cells):
        x = gap + (index % across) * cell_w
        y = gap + 34 + (index // across) * cell_h
        bottom = y + cell_h - 26
        sheet.alpha_composite(picture, (x, bottom - picture.height - plan_image.height - 4))
        sheet.alpha_composite(plan_image, (x, bottom - plan_image.height))
        draw.text((x, bottom + 4), caption, fill=MUTED)
    sheet.save(OUT / "tesla_shape_final.png")
    print("wrote", OUT / "tesla_shape_final.png", sheet.size)


if __name__ == "__main__":
    main()
