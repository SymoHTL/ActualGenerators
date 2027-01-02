"""The mod's icon: an arc in the gap between two electrodes, a generator at work.

One drawing of 16 x 16, written twice: as the texture of the creative tab's icon, and as the logo
the mods list and a store page show, every pixel of it eighteen wide. Nothing is smoothed, so the
logo is the icon and reads the same at 16 pixels as at 288.

The plates are white ceramic, the coils copper, the arc the blue of the mod's own sparks. The
outline is ink, which a dark ground swallows: what has to be seen on one is drawn bright.

Writes the texture, the logo, and art/mockups/candidates/logo.png: the icon at 16, 32, 64 and 128
on the mods list's dark and on a store page's white, and in a creative tab, in front and behind.

check() is run before anything is written:
- the icon is 16 x 16, no pixel of it is half clear, and it is as wide as it is tall, in the middle;
- every color is in art/palette.gpl;
- it is the same left as right, but for the light, which comes from the left;
- nine tenths of its edge, or what is beside it, stands out on the dark, on the white and on both tabs;
- the logo is the icon, pixel for pixel.

Run from the repository root: python art/mockups/generate_logo_candidates.py [--selftest]"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw

from generate_item_mockups import Canvas
from generate_ore_textures import palette

ICON = Path("src/main/resources/assets/actualgenerators/textures/item/icon/creative_tab.png")
LOGO = Path("src/main/resources/actualgenerators.png")
OUT = Path("art/mockups/candidates/logo.png")
SIZE = 16
# Screen pixels of the logo a pixel of the icon.
ENLARGED = 18

COLORS = {
    "k": (16, 19, 28),
    "g": (150, 160, 184), "w": (210, 217, 233), "W": (248, 250, 255),
    "o": (122, 62, 30), "C": (200, 112, 56), "c": (240, 166, 104),
    "B": (87, 199, 240), "b": (206, 248, 255),
}
ART = (
    "..kkkkkkkkkkkk..",
    "..kWWWWWwwwwgk..",
    "..kkkkkkkkkkkk..",
    "....kcCCCCok....",
    ".....kkkkkk.....",
    "...B..BbbB..B...",
    "....BBbWWbBB....",
    "..B.BbWWWWbB.B..",
    "...BBbWWWWbBB...",
    "....BBbWWbBB....",
    "...B..BbbB..B...",
    ".....kkkkkk.....",
    "....kcCCCCok....",
    "..kkkkkkkkkkkk..",
    "..kWWWWwwwwggk..",
    "..kkkkkkkkkkkk..",
)

# The grounds it is seen on: the mods list, a store page, a tab that is open and one that is not.
DARK, WHITE, TAB, TAB_BEHIND = (27, 27, 31), (255, 255, 255), (198, 198, 198), (139, 139, 139)
GROUNDS = {"the dark": DARK, "the white": WHITE, "a tab": TAB, "a tab behind": TAB_BEHIND}


def icon(art=ART, colors=None):
    canvas = Canvas(SIZE)
    for y, row in enumerate(art):
        for x, letter in enumerate(row):
            if letter != ".":
                canvas.dot(x, y, (colors or COLORS)[letter])
    return canvas.img


def enlarged(picture, by=ENLARGED):
    return picture.resize((picture.width * by, picture.height * by), Image.NEAREST)


def bright(color):
    """Relative luminance, 0 to 1."""
    parts = [c / 255 for c in color[:3]]
    r, g, b = (c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in parts)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def contrast(one, other):
    high, low = sorted((bright(one), bright(other)), reverse=True)
    return (high + 0.05) / (low + 0.05)


def apart(one, other):
    """How far two colors are from each other, 0 to 441."""
    return sum((a - b) ** 2 for a, b in zip(one[:3], other[:3])) ** 0.5


def seen(pixels, drawn, ground):
    """The share of the drawing's edge that is told from the ground: the ink on a light one, and on a
    dark one, which swallows the ink, what the ink goes round."""
    def stands(at):
        return contrast(pixels[at], ground) >= 1.5 or apart(pixels[at], ground) >= 90

    edge = shown = 0
    for x, y in drawn:
        if any(at not in drawn for at in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1))):
            edge += 1
            shown += any(stands((x + dx, y + dy)) for dx in (-1, 0, 1) for dy in (-1, 0, 1) if (x + dx, y + dy) in drawn)
    return shown / edge


def check(picture, logo, colors=None):
    """Why this may not be the mod's icon, or nothing."""
    if picture.size != (SIZE, SIZE):
        return [f"the icon is {picture.width}x{picture.height}, not {SIZE} square"]
    wrong = []
    pixels = picture.load()
    everywhere = [(x, y) for y in range(SIZE) for x in range(SIZE)]
    drawn = {(x, y) for x, y in everywhere if pixels[x, y][3]}
    if not drawn:
        return ["nothing is drawn"]
    if any(pixels[at][3] not in (0, 255) for at in drawn):
        wrong.append("a pixel is half clear")
    known = palette() if colors is None else colors
    strangers = sorted({pixels[at][:3] for at in drawn} - known)
    if strangers:
        wrong.append(f"{strangers[0]} is not in art/palette.gpl")
    lopsided = [(x, y) for x, y in drawn if (SIZE - 1 - x, y) not in drawn]
    if lopsided:
        wrong.append(f"the pixel {min(lopsided)} has none across from it")
    for name, ground in GROUNDS.items():
        share = seen(pixels, drawn, ground)
        if share < 0.9:
            wrong.append(f"only {share:.0%} of its edge is seen on {name}")
    if logo.size != (SIZE * ENLARGED, SIZE * ENLARGED) or logo.tobytes() != enlarged(picture).tobytes():
        wrong.append("the logo is not the icon enlarged")
    return wrong


def tab(picture, scale, ground, edge=(255, 255, 255), shade=(85, 85, 85)):
    """A creative tab as the game draws it, 26 x 30, with the icon in it."""
    tile = Image.new("RGBA", (26 * scale, 30 * scale), (0, 0, 0, 255))
    draw = ImageDraw.Draw(tile)
    width, height = tile.size
    draw.rectangle([scale, scale, width - scale - 1, height], fill=ground)
    draw.rectangle([scale, scale, 2 * scale - 1, height], fill=edge)
    draw.rectangle([scale, scale, width - scale - 1, 2 * scale - 1], fill=edge)
    draw.rectangle([width - 2 * scale, 2 * scale, width - scale - 1, height], fill=shade)
    tile.alpha_composite(enlarged(picture, scale), (5 * scale, 8 * scale))
    return tile


def sheet(picture):
    sizes = (128, 64, 32, 16)
    row = 128 + 24
    column = sum(size + 24 for size in sizes)
    page = Image.new("RGBA", (column + 24 + 4 * 130, 2 * row), DARK + (255,))
    page.paste(WHITE + (255,), (0, row, column, 2 * row))
    page.paste((58, 58, 64, 255), (column, 0, page.width, 2 * row))
    for line in range(2):
        x = 12
        for size in sizes:
            page.alpha_composite(enlarged(picture, size // SIZE), (x, line * row + (row - size) // 2))
            x += size + 24
        x = column + 24
        for scale in (4, 3, 2, 1):
            shown = tab(picture, scale, *((TAB,) if line == 0 else (TAB_BEHIND, (190, 190, 190), (60, 60, 60))))
            page.alpha_composite(shown, (x, line * row + row - shown.height - 12))
            x += shown.width + 24
    return page


def selftest():
    good = icon()

    def painted(at, color):
        picture = good.copy()
        picture.putpixel(at, color)
        return picture

    def case(picture, logo=None):
        return check(picture, logo or enlarged(picture))

    grey = {letter: (190, 190, 190) for letter in COLORS}
    cases = [
        ("the icon as drawn", case(good), None),
        ("a picture of another size", case(good.resize((32, 32), Image.NEAREST)), "not 16 square"),
        ("nothing drawn", case(Image.new("RGBA", (SIZE, SIZE))), "nothing is drawn"),
        ("a half-clear pixel", case(painted((7, 7), (248, 250, 255, 128))), "half clear"),
        ("a color the palette does not hold", case(painted((7, 7), (255, 0, 255, 255))), "not in art/palette.gpl"),
        ("a spark on one side only", case(painted((2, 7), (0, 0, 0, 0))), "has none across from it"),
        ("all of it the grey of a tab", case(icon(colors=grey)), "of its edge is seen on a tab"),
        ("all of it ink", case(icon(colors={letter: COLORS["k"] for letter in COLORS})), "of its edge is seen on the dark"),
        ("a logo smoothed", case(good, good.resize((SIZE * ENLARGED, SIZE * ENLARGED), Image.BILINEAR)), "not the icon enlarged"),
        ("a logo of another picture", case(good, enlarged(painted((7, 7), (0, 0, 0, 0)))), "not the icon enlarged"),
    ]
    failed = 0
    for label, wrong, expected in cases:
        ok = not wrong if expected is None else any(expected in line for line in wrong)
        failed += not ok
        print(("ok   " if ok else "FAIL ") + label + (": " + "; ".join(wrong) if wrong else ""))
    return 1 if failed else 0


def main():
    if "--selftest" in sys.argv:
        return selftest()
    picture = icon()
    logo = enlarged(picture)
    wrong = check(picture, logo)
    if wrong:
        print("\n".join(wrong))
        return 1
    for path, drawn in ((ICON, picture), (LOGO, logo), (OUT, sheet(picture))):
        path.parent.mkdir(parents=True, exist_ok=True)
        drawn.save(path)
        print(f"wrote {path}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
