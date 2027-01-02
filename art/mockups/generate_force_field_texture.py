"""The force field of a Containment Cell: a pane of light that is seen through, and the brighter line where two
panes meet or one ends on the base. Run from the repository root:

    python art/mockups/generate_force_field_texture.py              check(), then both textures
    python art/mockups/generate_force_field_texture.py --selftest   check() seen failing on broken pictures

`containment_field.png` is a strip of pictures with its .mcmeta: three waves that run through each other, each a whole
number of times across a block, up a block and through the strip. So a pane runs on into the next one on every side,
and the last picture into the first. `containment_field_edge.png` is one picture, bright along its top.

check() is run before anything is written: both are what a pane may be, seen through everywhere, in colors of
art/palette.gpl; the steps across the border of two panes, and from the last picture to the first, are no larger than
those inside; and the line runs on sideways and is gone at its foot.
"""

import json
import math
import sys

from PIL import Image

from ceramic import BLOCKS, RAMPS, SIZE, selftest
from generate_ore_textures import palette

FRAMES, TICKS = 16, 3
# Across a block, up a block, through the strip.
WAVES = ((1, 2, 1), (2, -1, -1), (-1, 1, 2))
DEEP, BODY, CREST = RAMPS["ion"][2], RAMPS["violet"][2], RAMPS["violet"][3]
# What a place of the waves looks like, from trough to crest: up to where, its color, how much of it is there of 255.
STEPS = ((0.24, DEEP, 20), (0.42, DEEP, 30), (0.58, BODY, 42), (0.74, BODY, 58), (1.01, CREST, 78))
LINE = ((CREST, 210), (BODY, 130), (BODY, 70), (DEEP, 30))


def height(x, y, frame):
    """Nought in the deepest trough, one on the highest crest."""
    waves = sum(math.sin(2 * math.pi * (a * x / SIZE + b * y / SIZE + c * frame / FRAMES)) for a, b, c in WAVES)
    return (waves / len(WAVES) + 1) / 2


def field():
    image = Image.new("RGBA", (SIZE, SIZE * FRAMES))
    for frame in range(FRAMES):
        for y in range(SIZE):
            for x in range(SIZE):
                at = height(x, y, frame)
                color, there = next((color, there) for to, color, there in STEPS if at < to)
                # A hologram's rows: every fourth is a shade fainter.
                image.putpixel((x, SIZE * frame + y), (*color, there - (8 if y % 4 == 3 else 0)))
    return image


def edge():
    image = Image.new("RGBA", (SIZE, SIZE))
    for y, (color, there) in enumerate(LINE):
        for x in range(SIZE):
            image.putpixel((x, y), (*color, there))
    return image


def everything():
    return {"containment_field": field(), "containment_field_edge": edge()}


def step(one, other):
    """How far two pixels are apart as they are seen, over black."""
    return max(abs(a * one[3] - b * other[3]) for a, b in zip(one[:3], other[:3])) / 255


def pixels(image):
    return [image.getpixel((x, y)) for y in range(image.height) for x in range(image.width)]


def check(textures):
    known = palette({})
    for name, image in textures.items():
        for pixel in pixels(image):
            assert not pixel[3] or pixel[:3] in known, f"{name}: {pixel[:3]} is not in art/palette.gpl"
    image = textures["containment_field"]
    assert image.size == (SIZE, SIZE * FRAMES), f"containment_field is {image.size}, not {FRAMES} pictures"
    there = [pixel[3] for pixel in pixels(image)]
    most = max(there)
    assert most <= 100 and min(there) > 0, f"containment_field is not seen through everywhere, or is not there: {most}"

    def at(x, y, frame):
        return image.getpixel((x % SIZE, frame % FRAMES * SIZE + y % SIZE))

    for what, (right, down, later) in {"sideways": (1, 0, 0), "upwards": (0, 1, 0), "from the last picture to the first": (0, 0, 1)}.items():
        inside, across = 0, 0
        for frame in range(FRAMES):
            for y in range(SIZE):
                for x in range(SIZE):
                    far = step(at(x, y, frame), at(x + right, y + down, frame + later))
                    if x + right == SIZE or y + down == SIZE or frame + later == FRAMES:
                        across = max(across, far)
                    else:
                        inside = max(inside, far)
        assert across <= inside, f"containment_field does not run on {what}: a step of {across:.0f} where there are none over {inside:.0f}"

    line = textures["containment_field_edge"]
    for y in range(SIZE):
        assert len({line.getpixel((x, y)) for x in range(SIZE)}) == 1, f"containment_field_edge: row {y} does not run on"
    fades = [line.getpixel((0, y))[3] for y in range(SIZE)]
    assert fades == sorted(fades, reverse=True) and fades[0] > most and not fades[SIZE // 2], "containment_field_edge is not bright at its top and gone at its foot"


def dot(name, spot, color):
    def change(textures):
        textures[name].putpixel(spot, color)
    return change


def shifted(textures):
    """A wave that is not a whole one across a block."""
    for frame in range(FRAMES):
        for y in range(SIZE):
            for x in range(SIZE):
                there = 20 + 4 * x
                textures["containment_field"].putpixel((x, SIZE * frame + y), (*DEEP, there))


def stops(textures):
    """A strip that ends bright and begins dark."""
    for frame in range(FRAMES):
        for y in range(SIZE):
            for x in range(SIZE):
                textures["containment_field"].putpixel((x, SIZE * frame + y), (*DEEP, 20 + 4 * frame))


CASES = [
    ("a color nobody wrote down", "is not in art/palette.gpl", dot("containment_field", (3, 3), (1, 2, 3, 40))),
    ("a pane nobody looks through", "is not seen through everywhere", dot("containment_field", (3, 3), (*DEEP, 255))),
    ("a pane that ends where its block ends", "does not run on sideways", shifted),
    ("a light that jumps", "from the last picture to the first", stops),
    ("a line with a gap", "row 0 does not run on", dot("containment_field_edge", (7, 0), (0, 0, 0, 0))),
    ("a line at the wrong end", "is not bright at its top", lambda textures: textures.update(containment_field_edge=textures["containment_field_edge"].transpose(Image.FLIP_TOP_BOTTOM))),
]


if __name__ == "__main__":
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest(everything, check, CASES) else 1)
    made = everything()
    check(made)
    for name, image in made.items():
        image.save(BLOCKS / f"{name}.png")
    (BLOCKS / "containment_field.png.mcmeta").write_text(json.dumps({"animation": {"frametime": TICKS, "interpolate": True}}, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(f"checked and wrote {len(made)} textures")
