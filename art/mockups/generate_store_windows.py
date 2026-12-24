"""The windows of the three stores (design/world-storage-tools.md, section 9), drawn at the pixels they
would have in the game: the game's own font and slots, the machines' own window. Run from the repo
root, with the client jar the Gradle build has already fetched:

    python art/mockups/generate_store_windows.py

A line that runs out of its window or into another line stops the script, so what fits here fits
there. The names and numbers are the design note's.
"""

from generate_recipe_viewer_candidates import (ACCENT, ASSETS, BACK, BUTTON, EDGE, FONT, GOOD, INK, MUTED, NOTE, PANEL, PAPER,
                                               Page, S, SHADE, SHEET, WHITE, cube, game)
from pathlib import Path

from PIL import Image, ImageDraw

from generate_store_textures import CONTENTS, everything, rack_tile

OUT = ASSETS.parents[5] / "art/mockups/candidates/store_windows.png"
WIDTH, HIGHEST = 176, 240
BRINE, SLUDGE, ETHANOL = (0x90, 0x4E, 0x2C), (0x40, 0x30, 0x24), (0xD2, 0xC0, 0x84)
WATER, LAVA, ETHYLENE, HYDROGEN = (0x3F, 0x76, 0xE4), (0xE0, 0x62, 0x14), (0xC8, 0xE4, 0xF0), (0xE8, 0xE8, 0xF4)
XP = (0x8C, 0xD8, 0x30)
FIELD = (0x20, 0x20, 0x20, 255)


class Window(Page):
    """A machine's window of any height, with the bay of tabs off its right edge."""

    def __init__(self, title, height):
        assert height <= HIGHEST, f"{title}: {height} pixels do not fit a 1080p screen"
        super().__init__(WIDTH + 28, height)
        self.img = Image.new("RGBA", (WIDTH + 36, height + 8), (0, 0, 0, 0))
        self.draw = ImageDraw.Draw(self.img)
        self.height = height
        self.counts = []
        self.sheet((0, 0, WIDTH, 12), 0, 0)
        row = SHEET.crop((0, 12, 6, 13)), SHEET.crop((170, 12, WIDTH, 13))
        for y in range(12, height - 86):
            self.paste(row[0], 0, y)
            self.rect(6, y, WIDTH - 12, 1, PANEL)
            self.paste(row[1], 170, y)
        self.sheet((0, 194 - 86, WIDTH, 194), 0, height - 86)
        self.line(8, 6, title)
        self.line(8, height - 94, "Inventory")

    def line(self, x, y, s, colour=INK, align="left"):
        w = FONT.width(s)
        at = x - w if align == "right" else x
        assert at >= 7 and at + w <= WIDTH - 6, f"'{s}' runs out of the window: {at}..{at + w}"
        self.text(x, y, s, colour, align)

    def tab(self, y, picture, height=24):
        """A tab of the bay, its picture in the middle of it."""
        x = WIDTH - 1
        self.rect(x, y, 25, height, EDGE)
        self.rect(x, y + 1, 24, height - 2, PANEL)
        self.rect(x, y + 1, 23, 1, WHITE)
        self.rect(x + 1, y + height - 2, 23, 1, SHADE)
        self.paste(picture, x + 4, y + (height - 16) // 2)

    def count(self, x, y, s):
        """What a slot holds, at two thirds of the font's size: five of its figures stay inside the slot."""
        assert FONT.width(s) * 2 <= 17 * S, f"'{s}' is wider than its slot"
        self.counts.append((x, y, s))

    def big(self):
        out = super().big()
        for x, y, s in self.counts:
            at = (x + 17) * S - FONT.width(s) * 2, (y + 17) * S - 15
            FONT.draw(out, at[0] + 2, at[1] + 2, s, EDGE, 2)
            FONT.draw(out, at[0], at[1], s, WHITE, 2)
        return out


def small_cube(tile):
    """A block as an inventory shows it, small enough for a slot."""
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    big = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    for x in range(16):
        for y in range(16):
            r, g, b, a = tile.getpixel((x, y))
            for by, spots in ((1.0, [(15 + x - y, (x + y) // 2), (16 + x - y, (x + y) // 2)]), (0.8, [(x, 8 + x // 2 + y)]),
                              (0.6, [(16 + x, 15 - x // 2 + y)])):
                for spot in spots:
                    if 0 <= spot[0] < 32 and 0 <= spot[1] < 32:
                        big.putpixel(spot, (int(r * by), int(g * by), int(b * by), a))
    out.paste(big.resize((16, 16), Image.BOX))
    return out


def item(name):
    path = ASSETS / "item" / f"{name}.png"
    return Image.open(path).convert("RGBA").crop((0, 0, 16, 16)) if path.exists() else game(f"item/{name}")


def block(name):
    return small_cube(game(f"block/{name}"))


BUILD = item("machine_casing") if (ASSETS / "item/machine_casing.png").exists() else small_cube(
    Image.open(ASSETS / "block/machine_casing.png").convert("RGBA"))


def fluid(window, x, y, w, h, colour):
    still = game("block/water_still").crop((0, 0, 16, 16)).convert("L")
    tile = Image.new("L", (w, h))
    for ty in range(h - 16, -16, -16):
        for tx in range(0, w, 16):
            tile.paste(still, (tx, ty))
    parts = [tile.point(lambda v, c=c: min(255, v * c // 170)) for c in colour]
    window.paste(Image.merge("RGBA", parts + [Image.new("L", (w, h), 255)]), x, y)


def tank():
    w = Window("Stratum Tank", 214)
    rows = [("Hydrogen", 900, HYDROGEN), ("Ethylene", 1_250, ETHYLENE), ("Ethanol", 3_400, ETHANOL), ("Water", 12_000, WATER),
            ("Experience", 640, XP), ("Brine", 7_800, BRINE), ("Lava", 2_010, LAVA)]
    room, top, tall = 32_000, 20, 82
    w.rect(8, top - 1, 42, tall + 2, EDGE)
    w.rect(9, top, 40, tall, FIELD)
    under = top + tall
    for name, amount, colour in reversed(rows):
        high = max(3, round(tall * amount / room))
        under -= high
        fluid(w, 9, under, 40, high, colour)
        w.rect(9, under, 40, 1, tuple(min(255, c + 60) for c in colour) + (255,))
    for y in range(top + 8, top + tall, 8):
        w.rect(9, y, 5 if (y - top) % 16 else 9, 1, EDGE)
    for n, (name, amount, colour) in enumerate(rows):
        y = top + n * 10
        w.rect(54, y, 8, 8, EDGE)
        w.rect(55, y + 1, 6, 6, colour + (255,))
        w.line(66, y, name)
        w.line(168, y, f"{amount:,}", align="right")
    w.line(54, top + 73, f"{sum(a for _, a, _ in rows):,} / {room:,} B", MUTED)
    w.tab(108, BUILD)
    return w, "Stratum Tank, 7x7x7", ["A bucket on a line of the list takes that fluid, a full one on the", "tank pours in. The heaviest lies lowest, as in the world."]


def vault():
    w = Window("Flux Vault", 194)
    frame = everything()["flux_rack_formed"][0]
    counts, holds = (0, 100, 100, 100, 200), (0.02, 0.08, 0.32, 1.28, 5.12)
    times = 2 ** (sum(counts) / 200)
    room = sum(c * h for c, h in zip(counts, holds)) * times / 1000
    stored, flow = 3.12, 3.4
    w.line(8, 19, f"{stored} TFE / {room:.2f} TFE")
    w.rect(8, 30, 160, 12, EDGE)
    w.rect(9, 31, 158, 10, FIELD)
    for n in range(round(158 * stored / room)):
        w.paste(SHEET.crop((176, 30, 188, 31)).rotate(90, expand=True).crop((0, 0, 1, 10)).resize((1, 10)), 9 + n, 31)
    w.line(8, 46, "+3.4M FE/t", GOOD)
    w.line(168, 46, f"full in {(room - stored) * 1e6 / flow / 72_000:.0f} h", MUTED, "right")
    for n, ((name, _), count) in enumerate(zip(CONTENTS[1:], counts)):
        x = 8 + n * 32
        if count:
            w.paste(small_cube(rack_tile(frame, [name] * 4)), x, 58)
            w.line(x + 17, 63, str(count))
        else:
            w.paste(small_cube(rack_tile(frame, [f"{name}_dark"] * 4)), x, 58)
            w.line(x + 17, 63, "0", MUTED)
    w.line(8, 80, f"{sum(counts)} crystals together: x{times:.2f}")
    w.tab(108, BUILD)
    return w, "Flux Vault, 7x7x7", ["What its racks hold, and what their number makes of it", "(double for every two hundred)."]


GOODS = [("i", "iron_ingot", "65k"), ("b", "iron_block", "7k"), ("i", "iron_nugget", "589"), ("i", "gold_ingot", "12k"), ("i", "redstone", "48k"),
         ("i", "coal", "31k"), ("i", "diamond", "940"), ("i", "emerald", "212"), ("i", "quartz", "9k"),
         ("b", "cobblestone", "65k"), ("b", "deepslate", "65k"), ("b", "dirt", "22k"), ("b", "sand", "18k"), ("b", "gravel", "4k"),
         ("i", "lead_ingot", "6k"), ("i", "nickel_ingot", "3k"), ("i", "silver_ingot", "1k"), ("i", "steel_ingot", "15k"),
         ("i", "darmstadtium_ingot", "720"), ("i", "bone", "2k"), ("i", "string", "5k"), ("i", "gunpowder", "1k"), ("i", "leather", "88"),
         ("i", "wheat", "7k"), ("i", "wheat_seeds", "9k"), ("i", "carrot", "3k"), ("i", "potato", "3k"),
         ("i", "apple", "640"), ("i", "egg", "96"), ("i", "feather", "1k"), ("i", "ender_pearl", "310"), ("i", "blaze_rod", "145"),
         ("i", "slime_ball", "2k"), ("i", "glowstone_dust", "6k"), ("i", "lapis_lazuli", "14k"), ("i", "copper_ingot", "39k"),
         ("b", "oak_planks", "11k"), ("b", "stone", "28k"), ("b", "netherrack", "33k"), ("b", "obsidian", "1k"), ("b", "glass", "2k")]


def depot():
    w = Window("Depot", 232)
    w.rect(8, 17, 160, 12, EDGE)
    w.rect(9, 18, 158, 10, FIELD)
    w.line(12, 19, "Search", (0x90, 0x90, 0x90, 255))
    top = 32
    for n in range(8 * 5):
        x, y = 8 + n % 8 * 18, top + n // 8 * 18
        w.slot(x, y)
        if n < len(GOODS):
            kind, name, count = GOODS[n]
            w.paste(item(name) if kind == "i" else block(name), x + 1, y + 1)
            w.count(x, y, count)
    w.rect(156, top, 12, 90, EDGE)
    w.rect(157, top + 1, 10, 88, (0x8B, 0x8B, 0x8B, 255))
    w.rect(158, top + 2, 8, 52, PANEL)
    w.line(8, 125, "41 of 125 Crates in use", MUTED)
    w.tab(108, BUILD)
    return w, "Depot, 7x7x7", ["Click: a stack in the hand. Right click: half of one. Shift: into the", "inventory. A click with something in the hand puts it in."]


def not_standing():
    w = Window("Flux Vault", 194)
    w.line(8, 26, "Not built")
    w.line(8, 40, "Holds 125 racks at this size", MUTED)
    w.line(8, 54, "Hatches: floor and crown only", MUTED)
    w.button(8, 77, 18, 18, "")
    w.rect(13, 84, 8, 4, WHITE)
    w.rect(15, 85, 4, 2, EDGE)
    w.rect(28, 77, 54, 18, EDGE)
    w.rect(29, 78, 52, 16, PANEL)
    w.line(33, 83, "Size 7")
    w.rect(71, 78, 10, 8, BUTTON)
    w.rect(71, 87, 10, 7, BUTTON)
    w.text(74, 78, "+", WHITE, shadow=True)
    w.text(74, 87, "-", WHITE, shadow=True)
    w.button(86, 77, 82, 18, "")
    w.text(90, 83, "Walls: Corners", WHITE, shadow=True)
    w.tab(108, BUILD)
    return w, "Before it stands (all three)", ["The Walls button goes Glass, Corners, Casing. Build lays what it", "says; laid by hand, any wall block may be either one."]


def hatch():
    w = Window("Fluid Output Hatch", 194)
    w.line(8, 19, "Stratum Tank", ACCENT)
    w.rect(150, 17, 18, 55, EDGE)
    w.rect(151, 18, 16, 53, FIELD)
    fluid(w, 151, 18 + 53 - 28, 16, 28, ETHANOL)
    w.slot(8, 36)
    w.paste(item("filter") if (ASSETS / "item/filter.png").exists() else item("paper"), 9, 37)
    w.line(30, 41, "Only Ethanol")
    w.line(8, 60, "3,400 B in the tank", MUTED)
    return w, "A hatch with a Filter in it", ["The Filter the pads use. Empty slot: every fluid. The same slot", "in the item hatches."]


def main():
    windows = [tank(), vault(), depot(), not_standing(), hatch()]
    gap, wide = 14, (WIDTH + 36) * S
    rows = [max(w.height for w, _, _ in windows[at:at + 3]) * S + 52 + 3 * gap for at in (0, 3)]
    page = Image.new("RGBA", (3 * wide + 4 * gap, sum(rows) + gap), BACK)
    for n, (window, title, lines) in enumerate(windows):
        x, y = gap + n % 3 * (wide + gap), gap + sum(rows[:n // 3])
        FONT.draw(page, x + 12, y, title, PAPER, 2)
        for k, line in enumerate(lines):
            FONT.draw(page, x + 12, y + 24 + k * 13, line, NOTE, 1)
        page.alpha_composite(window.big(), (x, y + 52))
    page.convert("RGB").save(OUT)
    print(f"wrote {OUT.name} {page.size}")


if __name__ == "__main__":
    main()
