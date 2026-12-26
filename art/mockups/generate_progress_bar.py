"""The progress bar of every window and recipe page: green stripes that point the way (Symo, 2026-12-26).

    python art/mockups/generate_progress_bar.py             says whether the window sheet holds these pieces
    python art/mockups/generate_progress_bar.py --selftest  proves each check red

The sheet is `textures/gui/machine.png`; `generate_item_mockups.py` writes it, with these three pieces
in it. `client/Chrome.java` draws them (`progress`, `way`) and nothing else does.
"""
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SHEET = ROOT / "src/main/resources/assets/actualgenerators/textures/gui/machine.png"
WIDTH, HEIGHT = 24, 13
FULL, EMPTY, WAY = (176, 0), (200, 0), (224, 0)
# The bar is slimmer than its box, as a gauge lying down.
BAR = 9
STRIPE = 3

CLEAR = (0, 0, 0, 0)
EDGE = (0x37, 0x37, 0x37, 255)
GROUND = (0x8B, 0x8B, 0x8B, 255)
WHITE = (0xFF, 0xFF, 0xFF, 255)
DARK = (0x3F, 0x9A, 0x5E, 255)
LIGHT = (0x74, 0xCF, 0x8F, 255)


def empty():
    """The trough: a slot's frame, lying down."""
    image = Image.new("RGBA", (WIDTH, HEIGHT), CLEAR)
    top = (HEIGHT - BAR) // 2
    for y in range(BAR):
        for x in range(WIDTH):
            colour = GROUND
            if y == 0 or x == 0:
                colour = EDGE
            if y == BAR - 1 or x == WIDTH - 1:
                colour = WHITE
            if (x, y) in ((WIDTH - 1, 0), (0, BAR - 1)):
                colour = GROUND
            image.putpixel((x, top + y), colour)
    return image


def full():
    image = empty()
    top = (HEIGHT - BAR) // 2
    for y in range(1, BAR - 1):
        for x in range(1, WIDTH - 1):
            colour = LIGHT if (x + abs(y - BAR // 2)) % (2 * STRIPE) < STRIPE else DARK
            if y == 1:
                colour = tuple(min(255, part + 22) for part in colour[:3]) + (255,)
            if y == BAR - 2:
                colour = tuple(int(part * 0.82) for part in colour[:3]) + (255,)
            image.putpixel((x, top + y), colour)
    return image


def way():
    """Where nothing is worked on and a thing only moves on: the arrow alone."""
    image = Image.new("RGBA", (WIDTH, HEIGHT), CLEAR)
    middle = HEIGHT // 2
    for x in range(4, 14):
        for y in range(middle - 1, middle + 2):
            image.putpixel((x, y), GROUND)
    for x in range(14, 20):
        half = 19 - x
        for y in range(middle - half, middle + half + 1):
            image.putpixel((x, y), GROUND)
    return image


def pieces():
    return {FULL: full(), EMPTY: empty(), WAY: way()}


def problems(sheet, wanted):
    found = []
    for (x, y), piece in wanted.items():
        if sheet.crop((x, y, x + WIDTH, y + HEIGHT)).tobytes() != piece.tobytes():
            found.append(f"the piece at {x}, {y} is not what this script draws")
    bar, trough = wanted[FULL], wanted[EMPTY]
    same = [(x, y) for x in range(WIDTH) for y in range(HEIGHT)
            if (bar.getpixel((x, y))[3] == 0) != (trough.getpixel((x, y))[3] == 0)]
    if same:
        found.append(f"the full bar and its trough differ in shape at {same[0]}")
    columns = [tuple(bar.getpixel((x, y)) for y in range(HEIGHT)) for x in range(1, WIDTH - 1)]
    if any(one == two for one, two in zip(columns, columns[1:])):
        found.append("two columns side by side look alike, so a step of the bar cannot be seen as a stripe")
    middle, outer = HEIGHT // 2, HEIGHT // 2 - 2
    if any(bar.getpixel((x, middle)) != bar.getpixel((x - 2, outer)) for x in range(3, WIDTH - 1)):
        found.append("the stripes do not point to the right, the way the work goes")
    return found


def written(sheet):
    sheet = sheet.copy()
    for place, piece in pieces().items():
        sheet.paste(piece, place)
    return sheet


def selftest():
    good = written(Image.open(SHEET).convert("RGBA"))
    assert not problems(good, pieces()), "a sheet just written is refused"
    touched = good.copy()
    touched.putpixel((FULL[0] + 5, FULL[1] + 6), WHITE)
    assert problems(touched, pieces()), "a pixel painted over is not seen"
    odd = pieces()
    odd[FULL].putpixel((3, 0), DARK)
    assert any("shape" in line for line in problems(written(good), odd)), "a bar of another shape is not seen"
    plain = pieces()
    for x in range(1, WIDTH - 1):
        for y in range(3, HEIGHT - 3):
            plain[FULL].putpixel((x, y), DARK)
    assert any("alike" in line for line in problems(good, plain)), "a bar without stripes is not seen"
    back = pieces()
    back[FULL] = back[FULL].transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    assert any("point" in line for line in problems(good, back)), "stripes that point back are not seen"
    print("selftest: a painted pixel, another shape, a bar without stripes and one that points back are each seen")


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        selftest()
    else:
        wrong = problems(Image.open(SHEET).convert("RGBA"), pieces())
        print("\n".join(wrong) or "the progress bar is the script's")
        sys.exit(1 if wrong else 0)
