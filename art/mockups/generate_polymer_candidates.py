"""Candidate icons for Polymer, the item Polymer Decking is pressed from: three looks, each at
1x and 8x and beside the decking block at 8x, so the colour family reads together. Run from
the repo root:

    python art/mockups/generate_polymer_candidates.py

The ramp is the decking's own four greys plus one highlight, so the item and the block it makes
sit in one family. The pick is redrawn by hand later like every other mockup.
"""

from pathlib import Path

from PIL import Image, ImageDraw

from generate_item_mockups import Canvas

CANDIDATES = Path("art/mockups/candidates")
DECKING = Path("src/main/resources/assets/actualgenerators/textures/block/polymer_decking.png")
POLYMER = [(108, 114, 124), (150, 156, 165), (176, 182, 190), (203, 208, 214), (232, 236, 240)]


def pellets():
    """A heap of round pellets, the form plastic is delivered in."""
    c = Canvas()
    bead = ["232",
            "343",
            "121"]
    # Back row first so the front beads overlap it.
    for x, y in ((3, 9), (7, 9), (11, 9), (5, 6), (9, 6), (7, 3), (1, 11), (13, 11), (5, 11), (9, 11)):
        c.paint(bead, POLYMER, x, y)
    c.paint(["01111111111110"], POLYMER, 1, 14)
    return c


def granules():
    """The same heap as finer grain: 2x2 beads with one highlight, a few left out so it is a heap and not a lattice."""
    c = Canvas()
    bead = ["34",
            "12"]
    rows = {12: (1, 3, 5, 7, 9, 11, 13), 10: (2, 4, 6, 8, 10, 12), 8: (3, 5, 7, 11), 6: (4, 6, 8, 10),
            4: (5, 9), 2: (6, 8)}
    for y, xs in rows.items():
        for x in xs:
            c.paint(bead, POLYMER, x, y)
    c.paint(["01111111111111"], POLYMER, 1, 14)
    return c


def sheet():
    """A flat pressed sheet, the plate a deck tile is cut from."""
    c = Canvas()
    art = [
        "..444444444444..",
        ".43333333333331.",
        "43333333333333 1".replace(" ", "3"),
        "4333344333333331",
        "4333443333333331",
        "4334433333333331",
        "4333333333333331",
        "4333333333333331",
        "4333333333333331",
        "4333333333333321",
        ".13333333333331.",
        "..111111111111..",
    ]
    c.paint(art, POLYMER, 0, 2)
    c.paint(["0"], POLYMER, 15, 4)
    return c


def bar():
    """A cast bar, the ingot's silhouette in plastic."""
    c = Canvas()
    art = [
        ".......444444444",
        "......4333333331",
        ".....43333333311",
        "....43333333311.",
        "...43333333311..",
        "..43333333311...",
        ".43333333311....",
        ".1111111111.....",
    ]
    c.paint(art, POLYMER, 0, 4)
    # a gloss line along the top edge
    c.paint(["44444"], POLYMER, 8, 5)
    return c


def main():
    looks = [("A pellets", pellets()), ("B granules", granules()), ("C sheet", sheet()), ("D bar", bar())]
    scale = 8
    decking = Image.open(DECKING).convert("RGBA").resize((16 * scale, 16 * scale), Image.NEAREST)
    column = 16 * scale * 2 + 40
    image = Image.new("RGBA", (column * len(looks) + 20, 16 * scale + 90), (60, 60, 66, 255))
    draw = ImageDraw.Draw(image)
    for i, (label, canvas) in enumerate(looks):
        x = 20 + i * column
        draw.text((x, 8), label, fill=(240, 240, 240, 255))
        image.paste(canvas.img, (x, 28), canvas.img)
        big = canvas.img.resize((16 * scale, 16 * scale), Image.NEAREST)
        image.paste(big, (x, 52), big)
        image.paste(decking, (x + 16 * scale + 8, 52), decking)
        draw.text((x + 16 * scale + 8, 36), "beside decking", fill=(200, 200, 200, 255))
        canvas.img.save(CANDIDATES / f"polymer_{label[0].lower()}.png")
    out = CANDIDATES / "polymer.png"
    image.save(out)
    print(f"wrote {out} {image.size}")


if __name__ == "__main__":
    main()
