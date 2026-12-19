"""The placed Logic Pad's looks, as one sheet to pick from (second round).

Symo, 2026-12-15: "they dont change their texture color like we already discussed?" (the split
ring, his pick 3c of design/pad-window.md), "redstone settings should change the texture same
for if the pad is paused", "we should add small arrows to the linking tool that show what the
pad does/would do". His reply to the first sheet, 2026-12-16: "paused and needs redstone signal
should be the same, so remove 2 completely, for the redstone stuff ignored should be no visual
change, needs redstone should be rather bright red in all 4 corners and a dark red when it needs
low redstone (we dont switch any texture based on if a redstone signal is applied or smth since
that could lead to lag), for the channels can you show me what it would look like if we split
the whole thing up by the max channels?  4, T1 without the squares tho,"

So: no pause look of its own, the corners by the redstone SETTING and never by the signal, the
tool's triangles without squares, and the ring three ways for him to pick from. His pick,
2026-12-16: "1, B but could we like make it like A but like get it to display up to all 16
channels? how would that work? would it be performant? [...] 2, also B ofc 3, T1". Round three
is that: B's sixteen pieces of the ring, shared out by A's rule with no cap (SHARED).

The pad is composed the way the game will: the committed plate (`pad_base`) with the overlays of
`pad_parts`, each multiplied by its tint, so what the sheet shows is what the model can do.

    PYTHONPATH=art/mockups python art/mockups/generate_pad_look_candidates.py

Writes art/mockups/candidates/pad-looks.png. `check()` runs first and refuses a sheet whose
looks cannot be told apart.
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

from generate_item_mockups import CASING, PAD_AT, PAD_EYE, pad_base, pad_check, pad_parts, pad_plate

OUT = Path("art/mockups/candidates")
BLOCKS = Path("src/main/resources/assets/actualgenerators/textures/block")

# The sixteen channels: the dyes' colours, as the pad window's palette shows them.
DYES = [0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
        0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21]
NAMES = ["white", "orange", "magenta", "light blue", "yellow", "lime", "pink", "gray",
         "light gray", "cyan", "purple", "blue", "brown", "green", "red", "black"]

PLATE = CASING[2]
EYE_OFF = CASING[0]
WHITE = (255, 255, 255)
NEEDS_SIGNAL = (255, 58, 40)
NEEDS_NONE = (132, 26, 22)
TOO_CLOSE = 90
LIFT = 0.3

BG = (24, 26, 31)
INK = (236, 238, 242)
MUTED = (150, 156, 168)
PICK = (140, 220, 150)

# The three ways to split: (wedges of the ring, what it is).
SLICES, SIXTEEN, GRID = "slices", "sixteen", "grid"
# His pick: B's sixteen pieces, shared out among the channels in use the way A shares its twelve.
SHARED = "shared"
# The grid: the whole plate in sixteen cells of three pixels, and how a cell is shaded.
CELL = [[255, 236, 212], [236, 212, 190], [212, 190, 168]]


def rgb(colour):
    return (colour >> 16) & 255, (colour >> 8) & 255, colour & 255


def mix(a, b, share):
    """`share` of the way from a to b."""
    return tuple(round(x + (y - x) * share) for x, y in zip(a, b))


def ring_tint(channel):
    """A channel's colour on the ring: the dye's own, lifted where it would be the plate's.

    Gray dye is the plate's steel to within a shade; a ring in it reads as an empty ring.
    """
    colour = rgb(DYES[channel])
    return mix(colour, WHITE, LIFT) if distance(colour, PLATE) < TOO_CLOSE else colour


def tints(channels=(), split=SLICES, corners=None):
    """What each overlay is tinted for a pad on these channels.

    `split`: SLICES (one slice a channel, up to four, lowest first, a white eye past four),
    SIXTEEN (the ring in sixteen fixed pieces, one a channel) or GRID. `corners`: None (redstone
    ignored), "none" (needs no signal) or "signal" (needs a signal, or the pad is paused).
    """
    on = sorted(set(channels))
    look = {}
    if split == SLICES:
        shown = on[:4]
        for wedge in range(12):
            look[f"logic_pad_wedge_{wedge}"] = ring_tint(shown[wedge * len(shown) // 12]) if shown else PLATE
        look["logic_pad_eye"] = WHITE if len(on) > 4 else EYE_OFF
    elif split == SIXTEEN:
        for wedge in range(16):
            look[f"logic_pad_wedge_{wedge}"] = ring_tint(wedge) if wedge in on else PLATE
        look["logic_pad_eye"] = EYE_OFF
    elif split == SHARED:
        for wedge in range(16):
            look[f"logic_pad_wedge_{wedge}"] = ring_tint(on[wedge * len(on) // 16]) if on else PLATE
        look["logic_pad_eye"] = EYE_OFF
    look["logic_pad_corners"] = {None: PLATE, "none": NEEDS_NONE, "signal": NEEDS_SIGNAL}[corners]
    return look


def pad(channels=(), split=SLICES, corners=None):
    """The sixteen-pixel pad texture as the game would draw it in this state."""
    look = tints(channels, split, corners)
    if split == GRID:
        image = pad_plate().img.copy()
        px = image.load()
        for channel in range(16):
            colour = ring_tint(channel) if channel in channels else PLATE
            for dy in range(3):
                for dx in range(3):
                    x, y = channel % 4 * 3 + dx, channel // 4 * 3 + dy
                    if (x in (0, 11)) and (y in (0, 11)):
                        continue  # the mounting screw stays
                    px[PAD_AT + x, PAD_AT + y] = tuple(c * CELL[dy][dx] // 255 for c in colour) + (255,)
        # In a corner cell the corners' own tint is that cell's colour while redstone is ignored.
        parts = {"logic_pad_corners": pad_parts()["logic_pad_corners"]} if corners else {}
    else:
        image = pad_base().img.copy()
        px = image.load()
        parts = pad_parts(12 if split == SLICES else 16)
        # The eye was a part of its own while A lit it past four channels.
        parts["logic_pad_eye"] = {at: 255 for at in PAD_EYE}
    for name, spots in parts.items():
        tint = look[name]
        for (x, y), grey in spots.items():
            px[PAD_AT + x, PAD_AT + y] = tuple(c * grey // 255 for c in tint) + (255,)
    return image


def on_block(texture, pad_image):
    """A machine's face with the pad's plate on it: the plate is the texture's pixels 2 to 13."""
    face = Image.open(BLOCKS / f"{texture}.png").convert("RGBA").crop((0, 0, 16, 16))
    face.paste(pad_image.crop((2, 2, 14, 14)), (2, 2))
    return face


def distance(a, b):
    return sum(abs(x - y) for x, y in zip(a, b))


def check():
    """A look that cannot be told from another is not a look."""
    pad_check(12)
    pad_check(16)
    wrong = []
    # Every channel reads against the plate, the empty ring and every other channel.
    closest = (999, "")
    for a in range(16):
        if distance(ring_tint(a), PLATE) < 40:
            wrong.append(f"{NAMES[a]} is the plate's colour")
        for b in range(a + 1, 16):
            apart = distance(ring_tint(a), ring_tint(b))
            if apart < closest[0]:
                closest = (apart, f"{NAMES[a]} and {NAMES[b]}")
    if closest[0] < 60:
        wrong.append(f"{closest[1]} are {closest[0]} apart on the ring")
    # Slices: clockwise from the top, lowest first.
    two = tints(channels=(11, 1))
    if two["logic_pad_wedge_0"] != ring_tint(1) or two["logic_pad_wedge_11"] != ring_tint(11):
        wrong.append("two channels: the lower one is not the slice right of the top")
    for count in (1, 2, 3, 4):
        look = tints(channels=tuple(range(count)))
        sizes = {}
        for name, spots in pad_parts(12).items():
            if "wedge" in name:
                sizes[look[name]] = sizes.get(look[name], 0) + len(spots)
        if len(sizes) != count or max(sizes.values()) - min(sizes.values()) > 2:
            wrong.append(f"{count} channels: slices of {sorted(sizes.values())} pixels")
    # Sixteen: every piece is there to be seen, and every channel changes the picture its own way.
    smallest = min(len(spots) for name, spots in pad_parts(16).items() if "wedge" in name)
    if smallest < 3:
        wrong.append(f"a sixteenth of the ring is {smallest} pixels")
    # Shared: every channel in use has a slice, the slices a piece apart at most, lowest first.
    for count in range(1, 17):
        look = tints(channels=tuple(range(count)), split=SHARED)
        pieces = [look[f"logic_pad_wedge_{wedge}"] for wedge in range(16)]
        held = [pieces.count(ring_tint(channel)) for channel in range(count)]
        if min(held) < 1 or max(held) - min(held) > 1:
            wrong.append(f"shared, {count} channels: slices of {held} pieces")
        if pieces != sorted(pieces, key=[ring_tint(channel) for channel in range(count)].index):
            wrong.append(f"shared, {count} channels: not clockwise from the lowest")
    if tints(channels=tuple(range(16)), split=SHARED) != tints(channels=tuple(range(16)), split=SIXTEEN):
        wrong.append("shared: all sixteen is not B's picture")
    for split in (SLICES, SIXTEEN, GRID, SHARED):
        seen = {}
        for channel in range(16):
            picture = pad(channels=(channel,), split=split).tobytes()
            if picture in seen:
                wrong.append(f"{split}: {NAMES[channel]} looks like {NAMES[seen[picture]]}")
            seen[picture] = channel
        if pad(split=split).tobytes() in seen:
            wrong.append(f"{split}: a channel looks like no channel")
        plain = pad(channels=(1, 11), split=split)
        for name in ("none", "signal"):
            if plain.tobytes() == pad(channels=(1, 11), split=split, corners=name).tobytes():
                wrong.append(f"{split}: corners '{name}' look like redstone ignored")
    for name, red in (("needs a signal", NEEDS_SIGNAL), ("needs no signal", NEEDS_NONE)):
        if distance(red, PLATE) < 150:
            wrong.append(f"the corners' red for '{name}' is {distance(red, PLATE)} from the plate")
    if distance(NEEDS_SIGNAL, NEEDS_NONE) < 150:
        wrong.append("the corners' two reds are too close")
    if wrong:
        raise SystemExit("pad looks: " + "; ".join(wrong))
    return closest


FONT = ImageFont.load_default(size=15)
SMALL = ImageFont.load_default(size=13)
HEAD = ImageFont.load_default(size=20)


class Sheet:
    """Rows of pictures with a caption under each, a title over each row."""

    def __init__(self, width):
        self.width = width
        self.rows = []

    def title(self, text, colour=INK, font=HEAD):
        self.rows.append(("title", text, colour, font))

    def note(self, text, colour=MUTED):
        self.rows.append(("title", text, colour, SMALL))

    def row(self, cells, gap=28):
        self.rows.append(("cells", cells, gap))

    def render(self):
        height = 24
        for row in self.rows:
            if row[0] == "title":
                height += row[3].size + 10
            else:
                height += max(image.height for image, _ in row[1]) + 16 * max(
                    len(caption.split("\n")) for _, caption in row[1]) + 30
        sheet = Image.new("RGBA", (self.width, height), BG + (255,))
        draw = ImageDraw.Draw(sheet)
        y = 24
        for row in self.rows:
            if row[0] == "title":
                draw.text((24, y), row[1], fill=row[2], font=row[3])
                y += row[3].size + 10
                continue
            x = 24
            tall = max(image.height for image, _ in row[1])
            for image, caption in row[1]:
                sheet.paste(image, (x, y + tall - image.height), image)
                for n, line in enumerate(caption.split("\n")):
                    colour = PICK if "recommended" in line or "picked" in line else MUTED
                    draw.text((x, y + tall + 6 + n * 16), line, fill=colour, font=SMALL)
                width = max([image.width] + [int(draw.textlength(line, font=SMALL))
                                             for line in caption.split("\n")])
                x += width + row[2]
            y += tall + 16 * max(len(caption.split("\n")) for _, caption in row[1]) + 30
        return sheet


def big(image, scale):
    return image.resize((image.width * scale, image.height * scale), Image.NEAREST)


def wall(states, scale, textures=("machine_casing",)):
    """Machines side by side, a pad on each."""
    picture = Image.new("RGBA", (16 * len(states), 16), (0, 0, 0, 0))
    for n, state in enumerate(states):
        picture.paste(on_block(textures[n % len(textures)], pad(**state)), (16 * n, 0))
    return big(picture, scale)


def triangle(draw, x, y, size, up, colour):
    if up:
        draw.polygon([(x, y + size), (x + size, y + size), (x + size / 2, y)], fill=colour)
    else:
        draw.polygon([(x, y), (x + size, y), (x + size / 2, y + size)], fill=colour)


TAG = (12, 13, 16, 190)
TAG_INK = (12, 13, 16)


def tool_view(squares):
    """A pad with the Linking Tool held: the frame and name it has today, and the arrows.

    The pad sends on orange, does both on lime and receives on blue. A pause is the whole
    pad's, so the second picture is the same pad paused: every triangle dim.
    """
    scale = 8
    paused = squares == "paused"
    block = big(on_block("machine_casing", pad(channels=(1, 5, 11), split=SHARED, corners="signal" if paused else None)), scale)
    picture = Image.new("RGBA", (block.width + 140, block.height + 84), (0, 0, 0, 0))
    left, top = 70, 84
    picture.paste(block, (left, top))
    draw = ImageDraw.Draw(picture)
    network = (120, 200, 255)
    # The frame the overlay draws round the plate today.
    draw.rectangle((left + 2 * scale - 1, top + 2 * scale - 1, left + 14 * scale, top + 14 * scale),
                   outline=network)
    name = "Smeltery"
    wide = int(draw.textlength(name, font=FONT))
    centre = left + block.width // 2
    draw.rectangle((centre - wide // 2 - 5, 4, centre + wide // 2 + 5, 26), fill=TAG)
    draw.text((centre - wide // 2, 6), name, fill=network, font=FONT)
    does = [(1, True, False), (5, True, True), (11, False, True)]
    strength = 0.38 if paused else 1.0
    step = 44 if squares is True else 26
    x = centre - (len(does) * step - 8) // 2
    draw.rectangle((x - 8, 32, x + len(does) * step, 72), fill=TAG)
    for channel, sends, receives in does:
        colour = mix(TAG_INK, overlay_ink(channel), strength)
        at = x
        if squares is True:
            draw.rectangle((x, 46, x + 11, 57), fill=colour)
            at = x + 17
        if sends:
            triangle(draw, at, 36, 14, True, colour)
        if receives:
            triangle(draw, at, 54, 14, False, colour)
        x += step
    return picture


def overlay_ink(channel):
    """A channel's colour as text over the world: a dark dye is lifted so it reads on a name tag."""
    colour = rgb(DYES[channel])
    light = 0.299 * colour[0] + 0.587 * colour[1] + 0.114 * colour[2]
    return colour if light >= 110 else mix(colour, WHITE, (110 - light) / (255 - light))


def main():
    check()
    sheet = Sheet(1560)
    sheet.title("Logic Pad in the world, round 3: your pick")
    sheet.note("B's sixteen pieces of the ring, shared out like A: the channels the pad does something on share "
               "the ring, lowest first, clockwise from the top. Nothing changes with a redstone SIGNAL. "
               "The item keeps its blue ring.")

    sheet.title("1. One to sixteen channels")
    counts = [((), "no channel"), ((14,), "1: red"), ((1, 11), "2: orange, blue"), ((1, 5, 10), "3"),
              ((0, 4, 9, 15), "4"), ((0, 1, 4, 5, 9), "5"), ((0, 1, 2, 3, 4, 5), "6")]
    more = [(tuple(range(8)), "8"), (tuple(range(0, 16, 3)) + (1, 2, 4, 5), "10"), (tuple(range(12)), "12"),
            (tuple(range(14)), "14"), (tuple(range(16)), "all sixteen")]
    for line in (counts, more):
        sheet.row([(wall([{"channels": channels, "split": SHARED}], 8), caption) for channels, caption in line])
    sheet.note("Beside it, B as it was on the last sheet (a fixed place for each channel), same channels:")
    sheet.row([(wall([{"channels": channels, "split": SIXTEEN}], 5), caption) for channels, caption in counts + more],
              gap=14)

    sheet.title("2. Redstone and pause: the four corners")
    sheet.note("By the setting of the actions that are switched on, never by the signal. Ignored: nothing. "
               "Needs a signal, or the pad is paused: bright red. Needs no signal: dark red.")
    sheet.row([(wall([{"channels": (1, 11), "split": SHARED}], 8), "ignored"),
               (wall([{"channels": (1, 11), "split": SHARED, "corners": "signal"}], 8), "needs a signal,\nor paused"),
               (wall([{"channels": (1, 11), "split": SHARED, "corners": "none"}], 8), "needs no signal")])

    sheet.title("3. Linking Tool held: T1")
    sheet.row([(tool_view(False), "sends on orange, both on lime, receives on blue"),
               (tool_view("paused"), "the same pad, paused\n(dim, and the corners red)")], gap=60)

    sheet.title("At game size")
    line = [{}] + [{"channels": channels} for channels, _ in counts[1:] + more] + [
        {"channels": (1, 11), "corners": "signal"}, {"channels": (1, 11), "corners": "none"}]
    faces = ("machine_casing", "crystal_charger_side")
    states = [dict(state, split=SHARED) for state in line]
    sheet.row([(wall(states, 1, faces), "1x"), (wall(states, 2, faces), "2x"), (wall(states, 3, faces), "3x")])
    sheet.row([(wall(states, 4, faces), "4x  (none, 1, 2, 3, 4, 5, 6, 8, 10, 12, 14, 16, needs a signal, needs no signal)")])

    OUT.mkdir(parents=True, exist_ok=True)
    # Flattened: a half-clear name tag pasted with its own mask leaves the sheet half-clear there.
    picture = sheet.render().convert("RGB")
    picture.save(OUT / "pad-looks.png")
    print(f"wrote {OUT / 'pad-looks.png'} {picture.size}")


if __name__ == "__main__":
    main()
