"""How often a formed wall wears each of its tiles, held to what the game does. This script draws
nothing and writes nothing: the detail tiles are generate_ceramic_walls.py's since 2026-12-30, and
the sheet they first stood on is art/mockups/candidates/shell_variants.png. What is kept here is
the rule of that sheet that no
picture shows, the shares: each block's model says how often each of its tiles is picked (the plain
tile first), so the glass's sensor port can be rare. `pick()` is a copy of ShellPattern.middleFor
(Mth.murmurHash3Mixer and BlockPos.asLong of 1.21.1, read in the NeoForge 21.1.249 sources).

Run from the repo root, after a change to a wall's shares or tiles and after `./gradlew runData`:

    python art/mockups/generate_shell_variants.py              check()
    python art/mockups/generate_shell_variants.py --selftest   check() on broken input

check():
- a block's shares are one a tile, each above nought, and add up to a hundred;
- its model as datagen wrote it picks by those shares, and every tile the model names is on disk;
- pick() is the game's: it gives the tile the game's own lines gave at the positions JAVA_PICKS
  lists, run in jshell on 2026-12-09 (ShellPatternTests pins ShellPattern to the same table).

--selftest runs check() on five things broken from outside and prints RED only when check()
failed on the assertion meant for it.
"""

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BLOCKS = ROOT / "src/main/resources/assets/actualgenerators/textures/block"
MODELS = ROOT / "src/generated/resources/assets/actualgenerators/models/block"

SHARES = (55, 17, 12, 10, 6)  # the casing's and the deck's shares (ModBlockStateProvider.CASING_SHARES)

# The formed model -> how many blocks in a hundred wear each of its tiles, the plain one first. Details are
# few, so that a wall does not look busy, and the sensor port is rare.
WALLS = {
    "machine_casing_formed": SHARES,
    "polymer_decking_formed": SHARES,
    "refractory_bricks_formed": (60, 15, 15, 10),
    "copper_heating_coil_formed": (70, 12, 10, 8),
    "constantan_heating_coil_formed": (70, 12, 10, 8),
    "distillation_tray_formed": (40, 15, 15, 15, 15),
    "reactor_glass_formed": (55, 18, 13, 12, 2),
    "tesla_coil_formed": (90, 3, 3, 1, 3),
    "geothermal_casing_plate": (70, 10, 8, 7, 5),
}


# ---------------------------------------------------------------- the game's pick

def mix(value):
    """Mth.murmurHash3Mixer, on 32-bit ints."""
    def signed(v):
        v &= 0xFFFFFFFF
        return v - (1 << 32) if v & 0x80000000 else v
    value = signed(value)
    value ^= (value & 0xFFFFFFFF) >> 16
    value = signed(value * -2048144789)
    value ^= (value & 0xFFFFFFFF) >> 13
    value = signed(value * -1028477387)
    return signed(value ^ ((value & 0xFFFFFFFF) >> 16))


def as_long(x, y, z):
    """BlockPos.asLong: x in 26 bits at 38, z in 26 at 12, y in 12 at 0, as a signed long."""
    packed = ((x & ((1 << 26) - 1)) << 38) | (y & ((1 << 12) - 1)) | ((z & ((1 << 26) - 1)) << 12)
    return packed - (1 << 64) if packed & (1 << 63) else packed


def roll(x, y, z, mixer=mix):
    """ConnectedCasingModel's roll for a position: 0 to 99."""
    packed = as_long(x, y, z)
    folded = (packed ^ ((packed & ((1 << 64) - 1)) >> 32)) & 0xFFFFFFFF
    folded = folded - (1 << 32) if folded & 0x80000000 else folded
    return mixer(folded) % 100


def pick(x, y, z, shares=SHARES, mixer=mix):
    """ConnectedCasingModel.middleFor: 0 the plain tile, 1 and up a detail tile."""
    left = roll(x, y, z, mixer)
    for tile, share in enumerate(shares):
        left -= share
        if left < 0:
            return tile
    return 0


# x, y, z -> the tile the game's own code picked (jshell, 2026-12-09, five middles)
JAVA_PICKS = {(0, 0, 0): 0, (1, 64, -3): 0, (-5, 70, 12): 1, (100, -20, -100): 3,
              (-30000000, 319, 29999999): 2, (7, 8, 9): 0, (3, 65, 0): 3, (12, -64, -7): 1}

# ---------------------------------------------------------------- check

def model_of(name):
    return json.loads((MODELS / f"{name}.json").read_text(encoding="utf-8"))


def check(walls=None, model=model_of, picker=pick):
    for name, shares in (walls or WALLS).items():
        assert min(shares) > 0 and sum(shares) == 100, \
            f"{name}: the shares {shares} are not each above nought, adding up to a hundred"
        written = model(name)
        assert written.get("shares") == list(shares), \
            f"{name}: the game's model picks by {written.get('shares')}, the sheet by {list(shares)}"
        tiles = [path for key, path in written["textures"].items() if key.startswith("variant_")]
        assert len(shares) == len(tiles) + 1, \
            f"{name}: {len(shares)} shares for the plain tile and {len(tiles)} details"
        for path in tiles:
            tile = path.rpartition("/")[2]
            assert (BLOCKS / f"{tile}.png").is_file(), f"{name}: its tile {tile}.png is not on disk"

    for (x, y, z), tile in JAVA_PICKS.items():
        got = picker(x, y, z)
        assert got == tile, f"pick{(x, y, z)} is {got}, not the game's pick {tile}"


def selftest():
    def walls(**changed):
        return {**WALLS, **changed}

    def models(name, change):
        def read(asked):
            written = model_of(asked)
            if asked == name:
                change(written)
            return written
        return read

    def other_constant(value):
        return mix(value ^ 1)

    cases = [
        ("the glass's shares adding up to 101", dict(walls=walls(reactor_glass_formed=(55, 18, 13, 12, 3))),
         "adding up to a hundred"),
        ("the Tesla coil's shares not its model's", dict(walls=walls(tesla_coil_formed=(89, 4, 3, 1, 3))), "picks by"),
        ("a model with one detail tile less than its shares",
         dict(model=models("refractory_bricks_formed", lambda m: m["textures"].pop("variant_3"))), "shares for the plain"),
        ("a model naming a tile nobody drew", dict(model=models(
            "refractory_bricks_formed", lambda m: m["textures"].update(variant_3="actualgenerators:block/not_drawn"))),
         "not on disk"),
        ("the pick's mixer changed", dict(picker=lambda x, y, z: pick(x, y, z, mixer=other_constant)),
         "not the game's pick"),
    ]
    good = True
    for label, broken, expected in cases:
        try:
            check(**broken)
        except AssertionError as error:
            meant = expected in str(error)
            print(("RED  " if meant else "WRONG") + f" {label}: {error}")
            good &= meant
        else:
            print(f"GREEN {label}: check() passed broken input")
            good = False
    return good


def main():
    if "--selftest" in sys.argv:
        sys.exit(0 if selftest() else 1)
    check()
    print(f"checked the shares of {len(WALLS)} walls; nothing is written")


if __name__ == "__main__":
    main()
