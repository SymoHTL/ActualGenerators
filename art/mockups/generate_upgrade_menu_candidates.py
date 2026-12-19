"""Where the upgrades go: three ways to take them out of the machine's body, for Symo to pick.

Symo, 2026-12-16: "EBF upgrade slots ok yes multiblock non-energy generators should also have the
upgrades, upgrades will have to move into a mekanism inspired menu tho". Eight cells composed from
the real machine sheet (`textures/gui/machine.png`) and the item textures:

    1  today: the tier slot in the body, one slot a type in the bottom row
    2  the tab shut, the same for A, B and C: nothing of an upgrade in the body
    3  A  tab and panel: one typed slot a row beside the window, the machine in view
    4  B  Mekanism's own: a list of types, the picked type's numbers, ONE slot for any upgrade
    5  C  a page in the window: the typed slots in two columns where the body was
    6  A on a multiblock (the Electric Blast Furnace, formed)
    7  A on a passive generator (energy upgrades only)
    8  what each click does

The text is set in Consolas at ten pixels because its advance (5.5 px) is the game font's on
average: a line that fits here fits in the game. Every number is a sample. Run from the repo root:

    python art/mockups/generate_upgrade_menu_candidates.py
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
SHEET = ROOT / "src/main/resources/assets/actualgenerators/textures/gui/machine.png"
ITEMS = ROOT / "src/main/resources/assets/actualgenerators/textures/item"
CANDIDATES = ROOT / "art/mockups/candidates"

WIDTH, HEIGHT = 176, 194
LEFT = 138    # room left of the window for A's panel
RIGHT = 30    # room right of it for the Build tab
SCALE = 2

EDGE = (0x37, 0x37, 0x37, 255)
BLACK = (0, 0, 0, 255)
WHITE = (255, 255, 255, 255)
SHADE = (0x55, 0x55, 0x55, 255)
PANEL = (0xC6, 0xC6, 0xC6, 255)
ROW = (0xB4, 0xB4, 0xB4, 255)
ACCENT = (0x6F, 0xA8, 0xDC, 255)
INK = (0x40, 0x40, 0x40, 255)
MUTED = (0x70, 0x70, 0x70, 255)
BUYS = (0x1E, 0x7A, 0x34, 255)
COSTS = (0xA0, 0x20, 0x20, 255)
BUTTON = (0x8B, 0x8B, 0x8B, 255)
PAPER = (226, 226, 230, 255)
BACK = (18, 19, 23, 255)

HINT = {"energy": 0, "speed": 1, "overclock": 2, "stack": 3}
BUILD_GLYPH = ["..###..", ".#####.", ".#####.", "...#...", "...#...", "...#...", "...#..."]
SIDES_GLYPH = ["#######", "#.....#", "#.###.#", "#.###.#", "#.###.#", "#.....#", "#######"]
TORCH_GLYPH = ["...#...", "..###..", "...#...", "...#...", "...#...", "...#...", "...#..."]

# (key, item texture or None, count in the slot, name, "in / most", what it buys and costs)
CRUSHER = [
    ("tier", "gold_tier_upgrade", None, "Gold tier", None, [("4x speed", BUYS), ("4x batch", BUYS)]),
    ("energy", "energy_upgrade", 2, "Energy", "2 / 8", [("3x buffer", BUYS)]),
    ("speed", "speed_upgrade", 4, "Speed", "4 / 8", [("3.2x", BUYS), ("5.1x power", COSTS)]),
    ("overclock", None, 0, "Overclock", "0 / 4", [("none fitted", MUTED)]),
    ("stack", "stack_upgrade", 8, "Stack", "8 / 8", [("9x batch", BUYS), ("9x power", COSTS)]),
]
FURNACE = [
    ("energy", "energy_upgrade", 4, "Energy", "4 / 8", [("5x buffer", BUYS)]),
    ("speed", "speed_upgrade", 2, "Speed", "2 / 8", [("1.7x", BUYS), ("2.2x power", COSTS)]),
    ("overclock", None, 0, "Overclock", "0 / 4", [("none fitted", MUTED)]),
    ("stack", None, 0, "Stack", "0 / 8", [("none fitted", MUTED)]),
]
PASSIVE = [("energy", "energy_upgrade", 3, "Energy", "3 / 8", [("4x buffer", BUYS)])]

SHEET_IMAGE = Image.open(SHEET).convert("RGBA")


class Cell:
    """One window at 1x with room either side; text is kept apart and set after the upscale."""

    def __init__(self, title):
        self.img = Image.new("RGBA", (LEFT + WIDTH + RIGHT, HEIGHT), (0, 0, 0, 0))
        self.draw = ImageDraw.Draw(self.img)
        self.texts = []
        self.blit((0, 0, WIDTH, HEIGHT), 0, 0)
        self.text(8, 6, title)
        self.text(8, 100, "Inventory")

    def rect(self, x, y, w, h, fill):
        self.draw.rectangle((LEFT + x, y, LEFT + x + w - 1, y + h - 1), fill=fill)

    def blit(self, box, x, y):
        self.img.alpha_composite(SHEET_IMAGE.crop(box), (LEFT + x, y))

    def text(self, x, y, s, colour=INK, bold=False, right=False, shadow=False):
        self.texts.append((LEFT + x, y, s, colour, bold, right, shadow))

    def panel(self, x, y, w, h):
        self.rect(x, y, w, h, BLACK)
        self.rect(x + 1, y + 1, w - 2, h - 2, PANEL)
        self.rect(x + 1, y + 1, w - 3, 1, WHITE)
        self.rect(x + 1, y + 1, 1, h - 3, WHITE)
        self.rect(x + 2, y + h - 2, w - 3, 1, SHADE)
        self.rect(x + w - 2, y + 2, 1, h - 3, SHADE)

    def glyph(self, rows, x, y, colour):
        for row, line in enumerate(rows):
            for column, mark in enumerate(line):
                if mark == "#":
                    self.rect(x + column, y + row, 1, 1, colour)

    def button(self, x, y, w, h, fill=BUTTON, label=None, glyph=None, ink=WHITE):
        self.rect(x, y, w, h, EDGE)
        self.rect(x + 1, y + 1, w - 2, h - 2, fill)
        if glyph:
            self.glyph(glyph, x + (w - 7) // 2, y + (h - 7) // 2, ink)
        if label:
            self.text(x + w // 2 - round(len(label) * 2.75), y + (h - 8) // 2, label, ink)

    def slot(self, x, y, item=None, count=None, hint=None):
        """A slot whose inside starts at (x, y): the frame off the sheet, then what lies in it."""
        self.blit((176, 154, 194, 172), x - 1, y - 1)
        if item:
            self.img.alpha_composite(Image.open(ITEMS / f"{item}.png").convert("RGBA"), (LEFT + x, y))
            if count and count > 1:
                self.text(x + 17, y + 9, str(count), WHITE, right=True, shadow=True)
        elif hint is not None:
            sx = 240 if hint == "tier" else 176 + 16 * HINT[hint]
            self.blit((sx, 136, sx + 16, 152), x, y)

    def icon(self, name, x, y, alpha=255):
        tile = Image.open(ITEMS / f"{name}.png").convert("RGBA")
        if alpha < 255:
            tile.putalpha(tile.split()[3].point(lambda a: a * alpha // 255))
        self.img.alpha_composite(tile, (LEFT + x, y))

    def energy(self, share):
        h = round(53 * share)
        self.blit((176, 16 + 53 - h, 188, 69), 152, 18 + 53 - h)

    def no_energy(self):
        self.rect(151, 17, 15, 56, PANEL)

    def ramp(self, share):
        self.blit((176, 198, 224, 216), 83, 77)
        self.blit((176, 180, 176 + round(46 * share), 196), 84, 78)

    def chassis(self, sides=True):
        if sides:
            self.button(133, 77, 18, 18, glyph=SIDES_GLYPH)
        self.button(151, 77, 18, 18, glyph=TORCH_GLYPH, ink=(0xE0, 0x40, 0x30, 255))

    def tab(self, open_=False):
        """The upgrade tab on the window's left edge, tucked under it the way the Build tab is."""
        self.panel(-24, 8, 28, 24)
        if open_:
            self.rect(-22, 10, 22, 20, ACCENT)
        self.icon("speed_upgrade", -20, 12)
        self.blit((0, 8, 4, 32), 0, 8)

    def build_tab(self):
        self.panel(172, 108, 28, 24)
        self.glyph(BUILD_GLYPH, 176 + 8, 108 + 8, INK)
        self.blit((172, 108, 176, 132), 172, 108)

    def render(self, fonts):
        big = self.img.resize((self.img.width * SCALE, self.img.height * SCALE), Image.NEAREST)
        draw = ImageDraw.Draw(big)
        for x, y, s, colour, bold, right, shadow in self.texts:
            font = fonts["bold" if bold else "game"]
            at = (x * SCALE, (y + 7) * SCALE)
            anchor = "rs" if right else "ls"
            if shadow:
                draw.text((at[0] + SCALE, at[1] + SCALE), s, fill=(0x3F, 0x3F, 0x3F, 255), font=font, anchor=anchor)
            draw.text(at, s, fill=colour, font=font, anchor=anchor)
        return big


def figures_row(cell, x, y, parts):
    """Short figures side by side, each in its own colour."""
    for s, colour in parts:
        cell.text(x, y, s, colour)
        x += round((len(s) + 1) * 5.5)


def crusher_body(cell, with_slots):
    if with_slots:
        cell.slot(8, 34, "gold_tier_upgrade")
    cell.slot(44, 34, "raw_lead", 37)
    cell.blit((200, 0, 224, 13), 69, 36)
    cell.blit((176, 0, 176 + 15, 13), 69, 36)
    cell.slot(116, 34, "lead_dust", 52)
    cell.text(8, 56, "Frequency: 412 Hz")
    cell.text(8, 66, "Draws 320 FE/t")
    cell.energy(0.62)
    cell.ramp(0.45)
    cell.chassis()
    if with_slots:
        for index, (key, item, count, *_rest) in enumerate(CRUSHER[1:]):
            cell.slot(8 + 18 * index, 78, item, count, hint=key)


def today():
    cell = Cell("Resonance Crusher")
    crusher_body(cell, True)
    return cell


def shut():
    cell = Cell("Resonance Crusher")
    crusher_body(cell, False)
    cell.tab()
    return cell


def beside(cell, rows):
    """A: the panel hangs left of the window; the tab's spot is its top right corner."""
    width, row_h = 130, 24
    x, y = -4 - width, 8
    cell.panel(x, y, width, 24 + row_h * len(rows) + 4)
    cell.text(x + 6, y + 8, "Upgrades", bold=True)
    cell.rect(x + width - 22, y + 2, 20, 20, ACCENT)
    cell.icon("speed_upgrade", x + width - 20, y + 4)
    for index, (key, item, count, name, fitted, figures) in enumerate(rows):
        ry = y + 24 + row_h * index
        cell.slot(x + 6, ry + 3, item, count, hint=key)
        cell.text(x + 30, ry + 2, name if fitted is None else f"{name}  {fitted}")
        figures_row(cell, x + 30, ry + 12, figures)


def option_a():
    cell = Cell("Resonance Crusher")
    crusher_body(cell, False)
    beside(cell, CRUSHER)
    return cell


def option_b():
    cell = Cell("Upgrades")
    cell.no_energy()
    cell.tab(open_=True)
    cell.rect(7, 16, 76, 82, EDGE)
    for index, (key, item, count, name, fitted, figures) in enumerate(CRUSHER):
        ry = 17 + 16 * index
        picked = key == "speed"
        cell.rect(8, ry, 74, 16, ACCENT if picked else ROW)
        if index:
            cell.rect(8, ry, 74, 1, EDGE)
        cell.icon(item or f"{key}_upgrade", 9, ry, 255 if item else 90)
        cell.text(28, ry + 4, name, WHITE if picked else (INK if item else MUTED))
    cell.text(88, 18, "Speed", bold=True)
    cell.text(88, 29, "4 / 8 fitted")
    cell.text(88, 42, "3.2x speed", BUYS)
    cell.text(88, 52, "5.1x power", COSTS)
    cell.button(88, 79, 44, 16, label="Remove")
    cell.slot(151, 79, hint="tier")
    return cell


def option_c():
    cell = Cell("Upgrades")
    cell.no_energy()
    cell.tab(open_=True)
    for index, (key, item, count, name, fitted, figures) in enumerate(CRUSHER):
        cx = 8 if index < 3 else 92
        cy = 19 + 26 * (index % 3)
        cell.slot(cx + 1, cy + 4, item, count, hint=key)
        cell.text(cx + 26, cy + 3, name)
        if fitted:
            cell.text(cx + 26, cy + 13, fitted, INK if item else MUTED)
    return cell


def furnace():
    cell = Cell("Electric Blast Furnace")
    cell.text(12, 26, "Formed  5 x 7 x 5")
    cell.text(12, 40, "Heat 3  constantan")
    cell.text(12, 54, "Lot of 96  62%")
    cell.energy(0.8)
    cell.chassis(sides=False)
    cell.build_tab()
    beside(cell, FURNACE)
    return cell


def passive():
    cell = Cell("Hydrostatic Turbine")
    cell.text(12, 26, "Water above: 24")
    cell.text(12, 40, "Makes 180 FE/t")
    cell.energy(0.35)
    cell.ramp(0.8)
    cell.chassis()
    beside(cell, PASSIVE)
    return cell


CELLS = [
    ("1  Today", ["the tier slot in the body, a slot a type in the bottom row",
                  "(a multiblock shows them where its preview row was)"], today),
    ("2  The tab shut: A, B and C alike", ["nothing of an upgrade in the body; the bottom row is free",
                                           "the tab is on the left edge, Mekanism's place"], shut),
    ("3  A  tab and panel  (recommended)", ["one typed slot a row beside the window, the machine in view",
                                            "each row: what is in, what it buys (green), what it costs (red)"],
     option_a),
    ("4  B  Mekanism's own", ["a list of types, the picked type's numbers, Remove,",
                              "and ONE slot that takes any upgrade"], option_b),
    ("5  C  a page in the window", ["the same typed slots where the body was: a name and a count,",
                                    "the numbers stay in the tooltip; the machine is hidden"], option_c),
    ("6  A on a multiblock", ["the Electric Blast Furnace, formed: four rows, no tier;",
                              "the tab is there only while the box stands"], furnace),
    ("7  A on a passive generator", ["energy upgrades only: one row"], passive),
]

LEGEND = [
    ("What a click does", None),
    ("In all three the tier and the upgrades leave the body, so the", PAPER),
    ("bottom row is free on every machine and a multiblock keeps", PAPER),
    ("its size row and its upgrades at once.", PAPER),
    ("", None),
    ("The tab: a click opens it, a click on the same spot shuts it.", PAPER),
    ("", None),
    ("A  Slots are slots: put an upgrade in its row, take it out.", PAPER),
    ("   Shift-click an upgrade in the inventory: it goes to its row.", PAPER),
    ("   Open beside the side panel on the right, both at once.", PAPER),
    ("   Keeps today's rule: one slot a type, each with its limit.", PAPER),
    ("", None),
    ("B  Click a type: its numbers. Put any upgrade in the one slot:", PAPER),
    ("   it is fitted. Remove: one back, right click all back.", PAPER),
    ("   Retires 'one slot a type'. Two clicks to read a second type.", PAPER),
    ("", None),
    ("C  As A, in the window. No room for the numbers, and the slots", PAPER),
    ("   and the readout of the machine are off screen while it is open.", PAPER),
    ("", None),
    ("Hovering a slot gives the tooltip it has today.", PAPER),
    ("Every number here is a sample.", PAPER),
]


def composite():
    fonts = {
        "game": ImageFont.truetype("C:/Windows/Fonts/consola.ttf", 10 * SCALE),
        "bold": ImageFont.truetype("C:/Windows/Fonts/consolab.ttf", 10 * SCALE),
        "head": ImageFont.truetype("C:/Windows/Fonts/arialbd.ttf", 9 * SCALE),
        "note": ImageFont.truetype("C:/Windows/Fonts/arial.ttf", 7 * SCALE),
    }
    gap, caption = 10, 34
    cell_w = (LEFT + WIDTH + RIGHT + gap) * SCALE
    cell_h = (caption + HEIGHT + gap) * SCALE
    top = 22 * SCALE
    out = Image.new("RGBA", (cell_w * 2 + gap * SCALE, top + cell_h * 4), BACK)
    draw = ImageDraw.Draw(out)
    draw.text((gap * SCALE, 6 * SCALE), "Where the upgrades go: out of the machine's body, behind a tab. Pick A, B or C.",
              fill=PAPER, font=fonts["head"])
    for index in range(8):
        x = gap * SCALE + (index % 2) * cell_w
        y = top + (index // 2) * cell_h
        if index < len(CELLS):
            heading, notes, build = CELLS[index]
            draw.text((x, y), heading, fill=PAPER, font=fonts["head"])
            for line, note in enumerate(notes):
                draw.text((x, y + (12 + 9 * line) * SCALE), note, fill=(170, 172, 180, 255), font=fonts["note"])
            out.alpha_composite(build().render(fonts), (x, y + caption * SCALE))
        else:
            for line, (s, colour) in enumerate(LEGEND):
                if colour is None:
                    draw.text((x, y + line * 10 * SCALE), s, fill=PAPER, font=fonts["head"])
                else:
                    draw.text((x, y + (4 + line * 10) * SCALE), s, fill=colour, font=fonts["note"])
    CANDIDATES.mkdir(parents=True, exist_ok=True)
    path = CANDIDATES / "upgrade-menu.png"
    out.save(path)
    return path, out.size


if __name__ == "__main__":
    print(*composite())
