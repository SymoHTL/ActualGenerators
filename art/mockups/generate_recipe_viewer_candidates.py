"""The recipe viewer's pages: what they are now, two ways to draw them, and the calculator page.

Symo, 2026-12-22: "1 JEI multiblock tier calculator / 2 JEI genereally better UI, compare ours
with like mekansim and so on". Drawn from the real machine sheet, the real item and block
textures and the game's own font (read out of the client jar the build already has), at the
pages' real pixel sizes, three times up:

    1  today, for the Refinery, the Crusher and the Electric Blast Furnace
    2  A  the machine's window: gauges, the energy bar, the arrow at the recipe's own speed
    3  B  the compact row: FE a tick and seconds on top, small squares under them
    4  the calculator, 1: one size at a time, the box beside it, a Blocks and an Output tab
    5  the calculator, 2: every size side by side

Every figure is worked out below from the shipped defaults. Run from the repo root:

    python art/mockups/generate_recipe_viewer_candidates.py [--compare <Mekanism jar> <out.png>]

With --compare it also draws Mekanism's own reaction page from that jar's textures, into the
file named and nowhere else: another mod's textures never land in this repository.
"""

import io
import json
import sys
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/actualgenerators/textures"
OUT = ROOT / "art/mockups/candidates/recipe-viewer.png"
CLIENT = Path.home() / ".gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar"
S = 3

PAPER = (226, 226, 230, 255)
BACK = (18, 19, 23, 255)
NOTE = (170, 172, 180, 255)
PANEL = (0xC6, 0xC6, 0xC6, 255)
EDGE = (0x37, 0x37, 0x37, 255)
WHITE = (255, 255, 255, 255)
SHADE = (0x55, 0x55, 0x55, 255)
INK = (0x40, 0x40, 0x40, 255)
MUTED = (0x70, 0x70, 0x70, 255)
ACCENT = (0x6F, 0xA8, 0xDC, 255)
BUTTON = (0x8B, 0x8B, 0x8B, 255)
STEPPER = (0x7A, 0x6A, 0x55, 255)
GOOD = (0x1E, 0x7A, 0x34, 255)
FLUIDS = {"brine": (0x90, 0x4E, 0x2C), "sludge": (0x2E, 0x22, 0x18), "ethylene": (0xC8, 0xE4, 0xF0)}

GAME = zipfile.ZipFile(CLIENT)


def game(path):
    return Image.open(io.BytesIO(GAME.read(f"assets/minecraft/textures/{path}.png"))).convert("RGBA")


def texture(name):
    folder, file = name.split("/")
    path = ASSETS / folder / f"{file}.png"
    return Image.open(path).convert("RGBA") if path.exists() else game(name)


SHEET = Image.open(ASSETS / "gui/machine.png").convert("RGBA")


class Font:
    """The game's font off its own sheets: every line here is as wide as it is in the game."""

    def __init__(self):
        self.glyphs = {" ": (None, 3)}
        providers = json.loads(GAME.read("assets/minecraft/font/include/default.json"))["providers"]
        for provider in providers:
            sheet = game(provider["file"].removeprefix("minecraft:").removesuffix(".png"))
            rows = provider["chars"]
            w, h = sheet.width // len(rows[0]), sheet.height // len(rows)
            for row, line in enumerate(rows):
                for column, char in enumerate(line):
                    if char in self.glyphs or char == "\0":
                        continue
                    tile = sheet.crop((column * w, row * h, (column + 1) * w, (row + 1) * h))
                    box = tile.getchannel("A").getbbox()
                    if box:
                        self.glyphs[char] = (tile.crop((0, 0, box[2], h)), box[2], provider["ascent"])

    def width(self, text):
        return sum(self.glyphs[c][1] + 1 for c in text) - 1 if text else 0

    def draw(self, img, x, y, text, colour, scale=1):
        for char in text:
            glyph = self.glyphs[char]
            if glyph[0] is not None:
                tile = glyph[0]
                top = y + (7 - glyph[2]) * scale
                tile = tile.resize((tile.width * scale, tile.height * scale), Image.NEAREST)
                ink = Image.new("RGBA", tile.size, colour)
                ink.putalpha(tile.getchannel("A").point(lambda a: 255 if a > 100 else 0))
                img.alpha_composite(ink, (x, top))
            x += (glyph[1] + 1) * scale


FONT = Font()


class Page:
    """One page of the viewer at its own pixel size, on the viewer's grey with its thin border."""

    def __init__(self, width, height):
        self.w, self.h = width, height
        self.img = Image.new("RGBA", (width + 8, height + 8), PANEL)
        self.draw = ImageDraw.Draw(self.img)
        self.draw.rectangle((0, 0, width + 7, height + 7), outline=(0xA0, 0xA0, 0xA0, 255))
        self.late = []
        self.lines = []

    def rect(self, x, y, w, h, fill):
        self.draw.rectangle((x + 4, y + 4, x + 3 + w, y + 3 + h), fill=fill)

    def paste(self, img, x, y):
        self.img.alpha_composite(img, (x + 4, y + 4))

    def sheet(self, box, x, y):
        self.paste(SHEET.crop(box), x, y)

    def text(self, x, y, s, colour=INK, align="left", shadow=False):
        w = FONT.width(s)
        x = x - w if align == "right" else x - w // 2 if align == "centre" else x
        if x < 0 or x + w > self.w:
            raise ValueError(f"'{s}' runs out of its page: {x}..{x + w} of {self.w}")
        if not shadow:
            for other, ox, oy, ow in self.lines:
                if x < ox + ow and ox < x + w and y < oy + 8 and oy < y + 8:
                    raise ValueError(f"'{s}' stands in '{other}'")
            self.lines.append((s, x, y, w))
        if shadow:
            FONT.draw(self.img, x + 5, y + 5, s, (0x3F, 0x3F, 0x3F, 255))
        FONT.draw(self.img, x + 4, y + 4, s, colour)

    def slot(self, x, y, item=None, count=None):
        """A slot whose frame starts at (x, y); a count sits on the item as in every inventory."""
        self.sheet((176, 154, 194, 172), x, y)
        if item:
            self.item(item, x + 1, y + 1)
        if count and count > 1:
            self.text(x + 18, y + 10, str(count), WHITE, "right", shadow=True)  # as the game: a pixel off the frame

    def item(self, name, x, y):
        self.paste(cube(name[5:]) if name.startswith("cube/") else texture(name), x, y)

    def fluid(self, name, x, y, w, h):
        still = game("block/water_still").crop((0, 0, 16, 16))
        r, g, b = FLUIDS[name]
        tile = Image.new("RGBA", (w, h))
        for ty in range(h - 16, -16, -16):
            for tx in range(0, w, 16):
                tile.paste(still, (tx, ty))
        grey = tile.convert("L")
        self.paste(Image.merge("RGBA", [grey.point(lambda v, c=c: min(255, v * c // 170)) for c in (r, g, b)]
                               + [Image.new("L", (w, h), 255)]), x, y)

    def gauge(self, x, y, fluid=None, share=1.0):
        self.sheet((208, 16, 226, 71), x, y)
        if fluid:
            h = round(53 * share)
            self.fluid(fluid, x + 1, y + 1 + 53 - h, 16, h)

    def energy(self, x, y, share=1.0):
        self.rect(x, y, 14, 55, EDGE)
        h = round(53 * share)
        self.sheet((176, 16 + 53 - h, 188, 69), x + 1, y + 1 + 53 - h)

    def arrow(self, x, y, share):
        self.sheet((200, 0, 224, 13), x, y)
        self.sheet((176, 0, 176 + round(24 * share), 13), x, y)

    def button(self, x, y, w, h, label, fill=BUTTON, ink=WHITE):
        self.rect(x, y, w, h, EDGE)
        self.rect(x + 1, y + 1, w - 2, h - 2, fill)
        self.text(x + (w - FONT.width(label) + 1) // 2 , y + (h - 7) // 2, label, ink)

    def stepper(self, x, y, w, label, value=None):
        self.button(x, y, 11, 11, "-", STEPPER)
        self.button(x + w - 11, y, 11, 11, "+", STEPPER)
        self.text(x + w // 2, y + 2, label, INK, "centre")

    def big(self):
        img = self.img.resize((self.img.width * S, self.img.height * S), Image.NEAREST)
        for x, y, picture in self.late:
            img.alpha_composite(picture, ((x + 4) * S, (y + 4) * S))
        return img


def shade(img, k):
    r, g, b, a = img.split()
    return Image.merge("RGBA", [c.point(lambda v: int(v * k)) for c in (r, g, b)] + [a])


def box_picture(front, side, top, width, height):
    """A box out of its three face pictures, the way the game shows a block in a slot."""
    across, tall, deep = front.width, front.height, side.width
    scale = min(width / ((across + deep) * 0.866), height / ((across + deep) * 0.5 + tall))
    c, half = 0.866 * scale, 0.5 * scale
    out = Image.new("RGBA", (round(width), round(height)))
    mid, foot = deep * c, 0
    ox = (width - (across + deep) * c) / 2
    oy = (height - (across + deep) * half - tall * scale) / 2

    def face(img, a, b, e, d, f, g):
        """Texture (u, v) lands at (a*u + b*v + e, d*u + f*v + g): asked backwards by PIL."""
        det = a * f - b * d
        inverse = (f / det, -b / det, (b * g - f * e) / det, -d / det, a / det, (d * e - a * g) / det)
        layer = img.transform(out.size, Image.AFFINE, inverse, Image.NEAREST)
        out.alpha_composite(layer)

    face(shade(top, 1.0), c, -c, ox + mid, half, half, oy)
    face(shade(side, 0.62), c, 0, ox, half, scale, oy + deep * half)
    face(shade(front, 0.82), c, 0, ox + mid, -half, scale, oy + deep * half + across * half)
    return out


def cube(name):
    """A block as its item: one block, sixteen pixels."""
    names = {"refinery": ("refinery_front", "machine_casing"), "electric_blast_furnace": ("electric_blast_furnace_front", "machine_casing"),
             "resonance_crusher": ("resonance_crusher_front", "resonance_crusher_side")}
    front, side = names.get(name, (name, name))
    top = {"resonance_crusher": "resonance_crusher_top", "copper_heating_coil": "copper_heating_coil_top",
           "constantan_heating_coil": "constantan_heating_coil_top"}.get(name, side)
    tiles = [texture(f"block/{n}").crop((0, 0, 16, 16)) for n in (front, side, top)]
    return box_picture(tiles[0], tiles[1], tiles[2], 64, 64).resize((16, 16), Image.LANCZOS)


def refinery_box(side, tall, width, height):
    casing, tray = texture("block/machine_casing_panel"), texture("block/distillation_tray_panel")
    door = {(side // 2, 1): "refinery_front_formed", (0, 1): "fluid_input_hatch_formed", (side - 1, 1): "energy_input_hatch_formed"}

    def wall(doors):
        img = Image.new("RGBA", (side * 16, tall * 16))
        for up in range(tall):
            tile = tray if 1 < up < tall - 2 and up % 2 == 0 else casing
            for across in range(side):
                own = doors.get((across, up))
                img.paste(texture(f"block/{own}") if own else tile, (across * 16, (tall - 1 - up) * 16))
        return img

    top = Image.new("RGBA", (side * 16, side * 16))
    for a in range(side):
        for b in range(side):
            top.paste(casing, (a * 16, b * 16))
    return box_picture(wall({(side // 2, 1): "item_output_hatch_formed"}), wall(door), top, width * S, height * S)


# ------------------------------------------------------------------ the figures

def refinery(stop, speed=0, stack=0, ticks=400, tier=500):
    """The shipped defaults: half a speed an upgrade, power the square of the speed, two lots a stack."""
    side, tall = 2 * stop + 1, 2 * stop + 5
    inside = (side - 2) ** 2 * (tall - 2)
    trays = sum(1 for up in range(tall) if 1 < up < tall - 2 and up % 2 == 0) * 4 * (side - 1)
    casing = side * side * tall - inside - trays - 1
    fast = 1 + 0.5 * speed
    lot = inside * (1 + 2 * stack)
    long = -(-ticks // fast)
    return {"size": f"{side}×{tall}×{side}", "lot": lot, "fe": round(tier * fast ** 2 * lot), "ticks": long,
            "trays": trays, "casing": casing, "a_minute": lot * 1200 / long, "side": side, "tall": tall}


def n(value):
    return f"{round(value):,}"


def short(value):
    for size, mark in ((1e9, "G"), (1e6, "M"), (1e3, "k")):
        if value >= size * 10 or (size > 1e3 and value >= size):
            return f"{value / size:.4g}{mark}"
    return n(value)


# ------------------------------------------------------------------ 1 today

def today(rows, inputs, outputs, line):
    page = Page(174, 4 + rows * 18 + 3 + 11)
    for column, cells in ((4, inputs), (104, outputs)):
        for row, (what, amount) in enumerate(cells):
            page.slot(column, 4 + 18 * row, None if what in FLUIDS else what)
            if what in FLUIDS:
                page.fluid(what, column + 1, 5 + 18 * row, 16, 16)
            page.text(column + 20, 9 + 18 * row, amount)
    middle = 4 + (rows * 18 - 17) // 2
    page.paste(game("gui/sprites/container/furnace/burn_progress").resize((24, 16)), 75, middle)
    page.text(4, 4 + rows * 18 + 3, line)
    return page


# ------------------------------------------------------------------ 2 A, the window

def window_refinery():
    page = Page(174, 92)
    page.gauge(26, 4, "brine")
    page.text(35, 61, "4 B", INK, "centre")
    page.text(75, 12, "20 s", INK, "centre")
    page.arrow(63, 24, 0.6)
    page.text(75, 42, "500 FE/t", INK, "centre")
    page.slot(103, 13, "item/salt", 4)
    page.slot(103, 31, "item/lithium_carbonate")
    page.gauge(125, 4, "sludge", 0.25)
    page.text(134, 61, "1 B", INK, "centre")
    page.energy(156, 4)
    at = refinery(2)
    page.rect(0, 73, 174, 1, (0xA0, 0xA0, 0xA0, 255))
    page.stepper(4, 77, 66, at["size"])
    page.text(170, 79, f"×{at['lot']} · {n(at['fe'])} FE/t", INK, "right")
    return page


def window_crusher():
    page = Page(174, 62)
    page.slot(44, 20, "item/raw_nickel")
    page.text(80, 12, "5 s", INK, "centre")
    page.arrow(68, 23, 0.6)
    page.text(80, 40, "20 FE/t", INK, "centre")
    page.slot(98, 20, "item/nickel_dust", 2)
    page.energy(156, 4)
    return page


def window_furnace():
    page = Page(174, 92)
    page.slot(26, 20, "item/raw_wolframite")
    page.slot(44, 20, "item/coal_dust")
    page.text(80, 12, "60 s", INK, "centre")
    page.arrow(68, 23, 0.6)
    page.text(80, 40, "750 FE/t", INK, "centre")
    page.slot(98, 20, "item/tungsten_ingot")
    page.item("cube/constantan_heating_coil", 26, 51)
    page.text(45, 56, "Heat 3 or hotter", INK)
    page.energy(156, 4)
    page.rect(0, 73, 174, 1, (0xA0, 0xA0, 0xA0, 255))
    page.stepper(4, 77, 66, "5×7×5")
    page.text(170, 79, "×45 · 33,750 FE/t", INK, "right")
    return page


# ------------------------------------------------------------------ 3 B, the compact row

def compact(inputs, outputs, fe, seconds, extra=None, rows=2):
    page = Page(150, 18 + rows * 18 + 4)
    page.sheet((180, 40, 184, 48), 4, 4)
    page.text(12, 5, fe, INK)
    page.text(146, 5, seconds, INK, "right")
    if extra:
        page.item(extra, 78, 0)
    for left, cells in ((8, inputs), (92, outputs)):
        for index, (what, amount) in enumerate(cells):
            x, y = left + 18 * (index % 3), 18 + 18 * (index // 3)
            if what in FLUIDS:
                page.slot(x, y)
                page.fluid(what, x + 1, y + 1, 16, 16)
                page.text(x + 18, y + 10, amount, WHITE, "right", shadow=True)
            else:
                page.slot(x, y, what, int(amount))
    page.arrow(65, 21, 0.6)
    return page


# ------------------------------------------------------------------ 4 and 5, the calculator

def calculator(tab):
    at = refinery(2, speed=2, stack=1)
    page = Page(174, 132)
    page.rect(4, 4, 74, 76, EDGE)
    page.rect(5, 5, 72, 74, (0x2A, 0x2C, 0x33, 255))
    page.late.append((6, 6, refinery_box(at["side"], at["tall"], 70, 72)))
    page.stepper(4, 83, 74, at["size"])
    for row, (icon, value) in enumerate((("speed_upgrade", "2 / 4"), ("stack_upgrade", "1 / 4"))):
        y = 97 + 17 * row
        page.item(f"item/{icon}", 4, y)
        page.stepper(22, y + 3, 56, value)
    for index, name in enumerate(("Blocks", "Output")):
        page.button(84 + 45 * index, 4, 43, 13, name, ACCENT if name == tab else BUTTON)
    if tab == "Blocks":
        lines = [("cube/refinery", 1), ("cube/machine_casing", at["casing"] - 4), ("cube/distillation_tray", at["trays"]),
                 ("cube/energy_input_hatch", 1), ("cube/diamond_fluid_input_hatch", 2), ("cube/item_output_hatch", 1)]
        for index, (what, count) in enumerate(lines):
            page.slot(84 + 22 * (index % 4), 22 + 19 * (index // 4), what, count)
        page.text(84, 64, "Walls, made of", INK)
        # Two trays a craft: four constantan, two silicon and a casing. Four casings a craft: four steel.
        crafts = -(-(at["trays"] + 2) // 2)
        steel = 4 * -(-(at["casing"] - 4 + crafts + 1) // 4)
        for index, (what, count) in enumerate((("item/steel_ingot", steel), ("item/silicon", 2 * crafts),
                                               ("item/constantan_ingot", 4 * crafts))):
            page.slot(84 + 22 * index, 75, what, count)
        page.text(84, 100, "Click an item for", MUTED)
        page.text(84, 110, "its recipe", MUTED)
        return page
    rate = at["a_minute"]
    page.slot(84, 21, "item/lithium_carbonate")
    page.button(105, 24, 11, 11, "<", STEPPER)
    page.button(118, 24, 11, 11, ">", STEPPER)
    page.text(133, 26, "2 of 4", MUTED)
    for row, (label, value) in enumerate((("At once", n(at["lot"])), ("Every", f"{at['ticks'] / 20:g} s"),
                                          ("Draws", f"{short(at['fe'])} FE/t"))):
        page.text(84, 43 + 10 * row, label, MUTED)
        page.text(170, 43 + 10 * row, value, INK, "right")
    page.rect(84, 74, 86, 1, (0xA0, 0xA0, 0xA0, 255))
    page.text(84, 78, "A minute", MUTED)
    for row, (label, value) in enumerate((("Brine in", f"{short(rate * 4)}B"), ("Sludge", f"{short(rate)}B"),
                                          ("Salt", short(rate * 4)), ("Lithium", short(rate)))):
        page.text(84, 88 + 10 * row, label, INK)
        page.text(170, 88 + 10 * row, value.replace("kB", "k B").replace("B", " B") if value.endswith("B") else value,
                  GOOD if row else INK, "right")
    return page


def table():
    page = Page(174, 132)
    sizes = [refinery(stop) for stop in (1, 2, 3)]
    left = (88, 129, 170)
    for x, at in zip(left, sizes):
        page.late.append((x - 34, 2, refinery_box(at["side"], at["tall"], 30, 34)))
        page.text(x, 38, at["size"], INK, "right")
    rows = [("At once", [n(s["lot"]) for s in sizes]), ("FE/t", [short(s["fe"]) for s in sizes]),
            ("Every", ["20 s"] * 3), ("Lithium", [short(s["a_minute"]) for s in sizes])]
    for row, (label, values) in enumerate(rows):
        y = 50 + 11 * row
        if row % 2 == 0:
            page.rect(2, y - 2, 170, 11, (0xBA, 0xBA, 0xBA, 255))
        page.text(4, y, label, MUTED)
        for x, value in zip(left, values):
            page.text(x, y, value, INK, "right")
    page.text(4, 94, "Lithium: a minute, on this recipe", MUTED)
    for row, (what, key) in enumerate((("cube/machine_casing", "casing"), ("cube/distillation_tray", "trays"))):
        y = 102 + 15 * row
        page.item(what, 4, y - 1)
        for x, at in zip(left, sizes):
            page.text(x, y + 4, n(at[key]), INK, "right")
    return page


# ------------------------------------------------------------------ Mekanism's, for the eye only

def mekanism(jar):
    z = zipfile.ZipFile(jar)

    def tile(name):
        return Image.open(io.BytesIO(z.read(f"assets/mekanism/gui/{name}.png"))).convert("RGBA")

    def nine(name, w, h):
        img = tile(name)
        k = img.width // 2
        out = Image.new("RGBA", (w, h), img.getpixel((k, k)))
        draw = ImageDraw.Draw(out)
        for d in range(k):
            draw.line((d, d, w - 1 - d, d), fill=img.getpixel((k, d)))
            draw.line((d, d, d, h - 1 - d), fill=img.getpixel((d, k)))
            draw.line((d, h - 1 - d, w - 1 - d, h - 1 - d), fill=img.getpixel((k, img.height - 1 - d)))
            draw.line((w - 1 - d, d, w - 1 - d, h - 1 - d), fill=img.getpixel((img.width - 1 - d, k)))
        return out

    page = Page(170, 62)
    ox, oy = -3, -15 + 1
    for x, fluid, share in ((5, "brine", 1.0), (28, "ethylene", 0.7)):
        page.paste(nine("gauge/red", 18, 60), x + ox, 15 + oy)
        h = round(58 * share)
        page.fluid(fluid, x + ox + 1, 16 + oy + 58 - h, 16, h)
        page.paste(tile("gauge/standard"), x + ox + 1, 16 + oy)
    page.paste(tile("slot/input"), 53 + ox, 39 + oy)
    page.item("item/polymer", 54 + ox, 40 + oy)
    page.paste(tile("progress/right").crop((0, 0, 32, 12)), 77 + ox, 43 + oy)
    page.paste(tile("progress/right").crop((0, 12, 20, 24)), 77 + ox, 43 + oy)
    page.paste(tile("slot/output"), 115 + ox, 39 + oy)
    page.item("item/silicon", 116 + ox, 40 + oy)
    page.paste(tile("slot/power"), 140 + ox, 21 + oy)
    page.paste(tile("slot/overlay_power"), 140 + ox, 21 + oy)
    page.paste(nine("gauge/blue", 18, 30), 140 + ox, 45 + oy)
    page.fluid("sludge", 141 + ox, 58 + oy, 16, 16)
    page.paste(tile("gauge/small"), 141 + ox, 46 + oy)
    page.paste(nine("bar/base", 6, 54), 163 + ox, 21 + oy)
    page.paste(tile("bar/vertical_power"), 164 + ox, 22 + oy)
    return page


# ------------------------------------------------------------------ the sheet

def sheet(jar=None):
    brine = [("brine", "4,000 mB")]
    split = [("item/salt", "x4"), ("item/lithium_carbonate", "x1"), ("sludge", "1,000 mB")]
    rows = [
        ("1  Ours today", "a picture, an amount beside it, one line of text; the arrow always runs three seconds", [
            today(3, brine, split, "500 FE/t · 20 s"),
            today(1, [("item/raw_nickel", "x1")], [("item/nickel_dust", "x2")], "20 FE/t · 5 s"),
            today(2, [("item/raw_wolframite", "x1"), ("item/coal_dust", "x1")], [("item/tungsten_ingot", "x1")], "Heat 3 · 60 s")]),
    ]
    if jar:
        rows.append(("Mekanism's (drawn from its own textures, only for comparing)",
                     "the machine's window itself: tall gauges, red in, blue out, the power bar; amounts only on hover", [mekanism(jar)]))
    rows += [
        ("2  A  our window as the page  (my pick)",
         "gauges fill, the arrow takes the recipe's real time, the bar's tooltip gives the FE of one run; "
         "the strip at the foot steps through the sizes", [window_refinery(), window_crusher(), window_furnace()]),
        ("3  B  one compact row, as Modern Industrialization does it",
         "more recipes on a screen, no gauges, no size strip", [
             compact(brine[:0] + [("brine", "4 B")], [("item/salt", "4"), ("item/lithium_carbonate", "1"), ("sludge", "1 B")],
                     "500 FE/t", "20 s", rows=1),
             compact([("item/raw_nickel", "1")], [("item/nickel_dust", "2")], "20 FE/t", "5 s", rows=1),
             compact([("item/raw_wolframite", "1"), ("item/coal_dust", "1")], [("item/tungsten_ingot", "1")], "750 FE/t", "60 s",
                     extra="cube/constantan_heating_coil", rows=1)]),
        ("4  The calculator, one size at a time  (my pick)",
         "a page for every multiblock: press - and + for the size and the upgrades; Blocks is what it takes, Output is what it does",
         [calculator("Blocks"), calculator("Output")]),
        ("5  The calculator, all sizes side by side", "no buttons, no upgrades: a table", [table()]),
    ]
    pad = 14 * S
    pictures = [(head, note, [page.big() for page in pages]) for head, note, pages in rows]
    width = max(sum(p.width + pad for p in pages) for _, _, pages in pictures) + pad
    height = sum(max(p.height for p in pages) + 60 + pad for _, _, pages in pictures) + pad
    out = Image.new("RGBA", (width, height), BACK)
    y = pad
    for head, note, pages in pictures:
        FONT.draw(out, pad, y, head, PAPER, 3)
        FONT.draw(out, pad, y + 30, note, NOTE, 2)
        x = pad
        for page in pages:
            out.alpha_composite(page, (x, y + 54))
            x += page.width + pad
        y += max(p.height for p in pages) + 60 + pad
    return out


if __name__ == "__main__":
    OUT.parent.mkdir(parents=True, exist_ok=True)
    sheet().save(OUT)
    print(OUT.relative_to(ROOT))
    if len(sys.argv) == 4 and sys.argv[1] == "--compare":
        sheet(sys.argv[2]).save(sys.argv[3])
        print(sys.argv[3])
