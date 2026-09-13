"""The hatch's own window: what a player sees on a plain click on an item, fluid or energy hatch.

Symo, 2026-09-09 (in game): "the hatches item and fluid NEED to have their own UI because i cant
even input coal without automations and i dont want to be able to do it over the main UI since
the player could add basically 50 hatches to every multiblock". Four windows composed from the
real machine sheet (`textures/gui/machine.png`) and the side panel as `MachineScreen` draws it:

    1  Item Input Hatch on a Crude Blast Furnace: the fuel slot and the three charge slots
    2  Item Output Hatch on the same furnace: the two product slots
    3  Fluid Input Hatch on a Tesla Array: the water tank, a bucket click fills it
    4  Energy Output Hatch on an Annihilation Furnace: the buffer, nothing to put in by hand

Every window has the same bones: the hatch's name as the title, the controller's line under it
(its name and size; a click opens the controller's window), the side panel out at once with the
one toggle a directional hatch can use, and the player's inventory. Run from the repo root:

    python art/mockups/generate_hatch_window.py
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
SHEET = ROOT / "src/main/resources/assets/actualgenerators/textures/gui/machine.png"
ITEMS = ROOT / "src/main/resources/assets/actualgenerators/textures/item"
CANDIDATES = ROOT / "art/mockups/candidates"

WIDTH, HEIGHT = 176, 194
PANEL_X, PANEL_Y, PANEL_W, PANEL_H = WIDTH + 4, 8, 62, 96
FACE = 18
SCALE = 3

EDGE = (0x37, 0x37, 0x37, 255)
PANEL = (0xC6, 0xC6, 0xC6, 255)
GREY = (0x8B, 0x8B, 0x8B, 255)
ACCENT = (0x6F, 0xA8, 0xDC, 255)
ON = (0x5E, 0xAC, 0x8D, 255)
INPUT = (0x3E, 0x9B, 0xD8, 255)
OUTPUT = (0xD8, 0x81, 0x3E, 255)
BLOCKED = (0x50, 0x50, 0x50, 255)
INK = (0x40, 0x40, 0x40, 255)
MUTED = (0x70, 0x70, 0x70, 255)
WATER = (0x3F, 0x76, 0xE4, 255)
ENERGY = (0xD8, 0x4A, 0x2A, 255)

# The cross: (column, row) per relative side, as MachineScreen.faceCell lays it.
CELLS = {"top": (1, 0), "left": (0, 1), "front": (1, 1), "right": (2, 1), "bottom": (1, 2), "back": (2, 2)}
LABELS = {"top": "T", "left": "L", "front": "F", "right": "R", "bottom": "D", "back": "B"}


def sheet():
    return Image.open(SHEET).convert("RGBA")


def slot_frame(img, x, y):
    """One inventory slot frame, lifted off the sheet so the machine slots match the baked ones."""
    img.paste(sheet().crop((7, 111, 25, 129)), (x, y))


def hint(img, x, y, name, alpha=90):
    """A faded item as the empty slot's hint, the way upgrade slots are hinted."""
    icon = Image.open(ITEMS / f"{name}.png").convert("RGBA")
    faded = icon.copy()
    faded.putalpha(icon.split()[3].point(lambda a: a * alpha // 255))
    img.alpha_composite(faded, (x + 1, y + 1))


def window(title, controller, body, direction, kind_tab):
    img = Image.new("RGBA", (WIDTH + 4 + PANEL_W + 2, HEIGHT), (0, 0, 0, 0))
    img.paste(sheet().crop((0, 0, WIDTH, HEIGHT)), (0, 0))
    draw = ImageDraw.Draw(img)
    if kind_tab != "E":
        # No energy in an item or fluid hatch: the baked meter is painted over, as MachineScreen does.
        draw.rectangle((151, 17, 164, 71), fill=PANEL)
    body(img, draw)

    # The side panel, out at once, the way a hatch's opens.
    px, py = PANEL_X, PANEL_Y
    draw.rectangle((px - 1, py - 1, px + PANEL_W, py + PANEL_H), fill=EDGE)
    draw.rectangle((px, py, px + PANEL_W - 1, py + PANEL_H - 1), fill=PANEL)
    draw.rectangle((px + 2, py + 2, px + 19, py + 15), fill=ACCENT)
    open_colour = INPUT if direction == "in" else OUTPUT
    for side, (column, row) in CELLS.items():
        fx, fy = px + 4 + column * FACE, py + 20 + row * FACE
        draw.rectangle((fx, fy, fx + FACE - 2, fy + FACE - 2), fill=EDGE)
        blocked = side != "front"
        draw.rectangle((fx + 1, fy + 1, fx + FACE - 3, fy + FACE - 3), fill=BLOCKED if blocked else open_colour)
    # One toggle: IN on an input hatch, OUT on an output one, in its usual spot.
    tx = px + 4 + (0 if direction == "in" else 28)
    ty = py + 76
    draw.rectangle((tx, ty, tx + 25, ty + 15), fill=EDGE)
    draw.rectangle((tx + 1, ty + 1, tx + 24, ty + 14), fill=ON)
    return img, {"title": title, "controller": controller, "toggle": (tx, ty, "IN" if direction == "in" else "OUT"),
                 "kind": (px + 2, py + 2, kind_tab), "faces": {s: (px + 4 + c * FACE, py + 20 + r * FACE) for s, (c, r) in CELLS.items()}}


def item_input(img, draw):
    slot_frame(img, 25, 33)
    hint(img, 25, 33, "coal_dust")
    for i in range(3):
        slot_frame(img, 61 + i * 18, 33)
    hint(img, 61, 33, "iron_dust")


def item_output(img, draw):
    for i in range(2):
        slot_frame(img, 61 + i * 18, 33)
    hint(img, 61, 33, "steel_ingot")


def fluid_input(img, draw):
    # The tank where MachineScreen draws it, water in it, the bucket click on the column.
    draw.rectangle((107, 17, 124, 71), fill=EDGE)
    draw.rectangle((108, 18, 123, 70), fill=(0x2A, 0x2A, 0x2A, 255))
    draw.rectangle((108, 41, 123, 70), fill=WATER)
    for y in range(18, 71, 6):
        draw.line((108, y, 111, y), fill=(0x50, 0x50, 0x50, 255))


def energy_output(img, draw):
    draw.rectangle((152, 18 + 20, 163, 70), fill=ENERGY)


def text(draw, font, x, y, s, colour=INK):
    draw.text((x * SCALE, y * SCALE), s, fill=colour, font=font)


def composite():
    specs = [
        ("Item Input Hatch", "Crude Blast Furnace  3x4x3", item_input, "in", "I",
         [("Fuel", 25, 24, MUTED), ("Charge", 61, 24, MUTED), ("Fire lit   batch 2", 8, 56, INK)]),
        ("Item Output Hatch", "Crude Blast Furnace  3x4x3", item_output, "out", "I",
         [("Products", 61, 24, MUTED), ("Fire lit   batch 2", 8, 56, INK)]),
        ("Fluid Input Hatch", "Tesla Array  size 3", fluid_input, "in", "F",
         [("Water  36,000 / 64,000 mB", 8, 56, INK), ("Click the tank with a bucket", 8, 66, MUTED)]),
        ("Energy Output Hatch", "Annihilation Furnace  5x7x5", energy_output, "out", "E",
         [("1.2M / 16.4M FE", 8, 56, INK), ("Nothing to put in by hand", 8, 66, MUTED)]),
    ]
    gap = 12
    cell_w = (WIDTH + 4 + PANEL_W + 2 + gap) * SCALE
    cell_h = (HEIGHT + gap + 10) * SCALE
    out = Image.new("RGBA", (cell_w * 2 + gap * SCALE, cell_h * 2 + 40 * SCALE), (18, 19, 23, 255))
    font = ImageFont.truetype("C:/Windows/Fonts/arial.ttf", 7 * SCALE)
    small = ImageFont.truetype("C:/Windows/Fonts/arial.ttf", 6 * SCALE)
    head = ImageFont.truetype("C:/Windows/Fonts/arialbd.ttf", 8 * SCALE)
    draw_out = ImageDraw.Draw(out)
    draw_out.text((6 * SCALE, 4 * SCALE), "The hatch's own window: title = the hatch, line 1 = the controller (click: its window), "
                  "side panel out at once with ONE toggle, the player's inventory under it",
                  fill=(226, 226, 230, 255), font=small)
    for index, (title, controller, body, direction, tab, lines) in enumerate(specs):
        img, marks = window(title, controller, body, direction, tab)
        big = img.resize((img.width * SCALE, img.height * SCALE), Image.NEAREST)
        draw = ImageDraw.Draw(big)
        text(draw, head, 8, 5, marks["title"])
        text(draw, font, 8, 14, marks["controller"] + "  >", (0x20, 0x50, 0x90, 255))
        for s, x, y, colour in lines:
            text(draw, font if colour == INK else small, x, y, s, colour)
        tx, ty, label = marks["toggle"]
        text(draw, small, tx + (6 if label == "IN" else 3), ty + 4, label, (255, 255, 255, 255))
        kx, ky, k = marks["kind"]
        text(draw, small, kx + 6, ky + 3, k, (255, 255, 255, 255))
        for side, (fx, fy) in marks["faces"].items():
            text(draw, small, fx + 5, fy + 5, LABELS[side], (0x20, 0x20, 0x20, 255) if side == "front" else (0x70, 0x70, 0x70, 255))
        x = (index % 2) * cell_w + gap * SCALE
        y = 40 * SCALE + (index // 2) * cell_h
        draw_out.text((x, y - 10 * SCALE), f"{index + 1}  {title}", fill=(226, 226, 230, 255), font=head)
        out.alpha_composite(big, (x, y))
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    path = CANDIDATES / "hatch_windows.png"
    out.save(path)
    return path


if __name__ == "__main__":
    print(composite())
