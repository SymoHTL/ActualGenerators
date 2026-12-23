# Battery chemistries: the crystal's tiers

Symo's asks and picks for the Flux Crystal's tiers. What is built stands in
`knowledge/generators-and-machines.md`; this file is what he said and chose.

## 1. His words

- 2026-09-09 (`design/progression.md`, section 1): "Crystal Charger and Flux Crystal: lithium
  would be good, but lithium is geothermal-tier at the earliest, so either an earlier battery
  chemistry or a lithium ore."
- 2026-09-09, later (section 6, call 7): "Battery chemistries as the crystal tiers; **lithium is
  brine-only**, no ore."
- The gates of that file: steel unlocks "lead for the first battery tier"; brine unlocks "the
  Li-ion crystal tier, nickel for the mid tier". Its materials table: lead "the first battery
  tier", nickel "the mid battery tier", lithium "Li-ion crystal tier, energy hatch grades".
- 2026-12-18, asked whether it goes into 0.1: "battery chemistries i want".

Overtaken by that: `design/re-gating.md` section 4's default "no crystal tiers in 0.1", and the
line of `design/materials-research.md` "Amethyst stays the crystal ... if lithium is wanted at
all".

## 2. What stands today (read in the code, 2026-12-18)

One item, `flux_crystal`: 5,000,000 FE, 50,000 FE/t, four amethyst shards round a redstone
block. The standard FE item capability at a stack of one; crystals at the same charge stack.
The Crystal Charger moves 100,000 FE/t bare and fills ten crystals a tick fitted. The Flux
Coupler's recipe takes one crystal. A crystal in a crafting grid is used up, charged or not.

## 3. Taken from what he already said (not asked again)

- **Three tiers, lead first.** His gates say "lead for the first battery tier", so the crystal
  we have IS the first tier and gains lead; there is no fourth, lead-free crystal under it.
  Nickel is the second, lithium the third. His to change.
- **Chain.** A crystal is crafted out of the tier below plus its own metal (his "Chain" for the
  wall blocks, `design/cost-ladder.md`). The crystals that go in are used up with their charge,
  as every crystal in a grid is today.
- **Lithium is Lithium Carbonate** out of the Refinery's brine, nothing else.
- Every tier is its own item on the one class, with its own capacity and rate in the server
  config. The Charger takes every tier. The Coupler holds every tier and its recipe takes the
  first one, so its bill stays where the cost ladder put it.
- A better crystal is a faster one everywhere (`FluxCrystalItem.transferRate(stack)` was
  written for it).

## 4. His calls (asked 2026-12-18)

1. **Capacity and rate a rung.** From today's 5,000,000 FE and 50,000 FE/t:
   - (a) ten times a rung: 5M / 50M / 500M FE, 50k / 500k / 5M FE/t (recommended: a tier above
     is worth more than a handful of the tier below, and the top one sits beside the pack's
     large cells)
   - (b) five times a rung: 5M / 25M / 125M FE, 50k / 250k / 1.25M FE/t
   - (c) his figures
2. **Names** (the first replaces "Flux Crystal"):
   - (a) Lead Flux Crystal, Nickel Flux Crystal, Lithium Flux Crystal (recommended: short, and
     the metal is the word a player searches)
   - (b) Lead-Acid Flux Crystal, Nickel-Iron Flux Crystal, Lithium-Ion Flux Crystal
   - (c) Lead-Acid Cell, Nickel-Iron Cell, Lithium-Ion Cell (drops "crystal"; the Crystal
     Charger would want a new name with it)
3. **Recipes.** Lead: today's recipe with a lead ingot in each corner. Above it:
   - (a) two of the tier below (recommended, his "at least two of the tier below plus the tier's
     own gate items"): Nickel = 2 Lead crystals, 4 nickel ingots, 1 Polymer. Lithium = 2 Nickel
     crystals, 2 Lithium Carbonate, 1 Circuit Board.
   - (b) four of the tier below, the same metals and gate items (nearer the "5x" of the cost
     ladder; a Lithium crystal is then sixteen Lead ones)
   - (c) one of the tier below, the same metals and gate items
4. **The look**, sheet `build/review/battery-crystals.png` (drawn by a throwaway script from
   the mod's own colour ramps; mockups, his to redraw):
   - A: the whole crystal in the metal's colour (slate, pale nickel, white)
   - B: a crystal in the chemistry's colour (indigo, green, crimson) seated in a cup of the
     metal (recommended: the only one of the three drawn that reads at 1x in a chest)
   - A collar and cap of the metal on today's cyan crystal was drawn and left out of the sheet:
     at 1x the three could not be told apart.

## 5. His answers (2026-12-18, the question tool)

1. Ladder: "x10 a rung (Recommended)". Lead 5,000,000 FE at 50,000 FE/t, Nickel 50,000,000 at
   500,000, Lithium 500,000,000 at 5,000,000.
2. Names: "Lead / Nickel / Lithium Flux Crystal (Recommended)".
3. Recipes: "Two (Recommended)". Lead = four amethyst round a redstone block with a lead ingot
   in each corner. Nickel = 2 Lead crystals, 4 nickel ingots, 1 Polymer. Lithium = 2 Nickel
   crystals, 2 Lithium Carbonate, 1 Circuit Board.
4. Look: "B: chemistry colour (Recommended)": indigo, green and crimson, each in a cup of its
   metal.

## 6. What the build then touches

`FluxCrystalItem` (capacity and rate per item), `ModItems` (three items, the capability for
each), `ServerConfig` (a section a tier), the recipes and their advancements, lang, item models
and one texture script, the Charger's need maths and its buffer comment, the Coupler's recipe
and slots, the JEI info line, the creative tab, the guide's `energy-storage.md`, the README, the
CHANGELOG, `pack-makers.md`, `frozen-ids.txt`, and the rule in `.claude/rules/items.md` "Flux Crystals are
ONE item", retired with a walker over every crystal item as its gate (each tier in the
Charger, in the Coupler, in every recipe, saved and loaded).

## 7. As built (2026-12-18)

- Items `lead_flux_crystal`, `nickel_flux_crystal`, `lithium_flux_crystal`, one class
  (`FluxCrystalItem`), each reading its own config section of the same name (`capacity`,
  `transferRate`). The id `flux_crystal` and the config section `flux_crystal` are gone (nothing
  was frozen; his rename pick of 2026-12-16 "Ids, text and Java classes" taken for the id).
- Recipes as picked. Lead: amethyst round a redstone block, a lead ingot (`c:ingots/lead`) in
  each corner. Nickel: a Lead crystal left and right of a Polymer, a nickel ingot in each
  corner. Lithium: a Nickel crystal left and right of a Circuit Board, Lithium Carbonate above
  and below. The Flux Coupler takes the Lead crystal where it took "the" crystal. The crystals
  that go into a recipe are used up with whatever charge they hold.
- Look B off the sheet, pixel for pixel, written by `art/mockups/generate_item_mockups.py`
  (`flux_crystals()`); the three gem ramps are in `art/palette.gpl`. Mockups, his to redraw.
- Calls made in the build without asking, his to change: the item bar keeps the flux cyan on
  all three; the tooltip stays the one stored-energy line (the sizes and rates are the guide's
  table); the three share the one JEI note; the creative tab lists them smallest first.
- What follows from the sizes: a Lithium crystal takes 5,000 ticks (a little over four
  minutes) in a bare Crystal Charger and ten ticks in a fitted one; a fitted Charger fills ten
  Lead crystals or one Nickel crystal a tick. A Charger works one kind at a time and waits
  for room while another kind's finished crystals sit in its output. The Coupler's output slot
  holds empties of one kind; with another kind there it stops with the spent crystal in hand.
- Gate: `FluxCrystalTests` (a walk over every crystal the registry holds). Not seen in a
  client; the click list is in `TODO.md`.

## 8. Five of them, four times a step (2026-12-23)

Sections 3 to 7 are the three crystals of 2026-12-18. Symo, 2026-12-22: "i think the current crystals
also scale too fast/high", then "maybe we need more crytal tiers", and off the options "5, with
Silver (Recommended)" and "4x" (`design/world-storage-tools.md`, section 7). As built:

| Crystal | Holds | Moves | Made of, at the grid | In a Growth Chamber |
|---|---|---|---|---|
| Lead | 2,000,000 FE | 20,000 FE/t | as before | no |
| Nickel | 8,000,000 FE | 80,000 FE/t | as before | as before |
| Silver | 32,000,000 FE | 320,000 FE/t | 2 Nickel crystals, 4 silver ingots in the corners, a Silicon between | 2 Nickel crystals, 4 silver dust |
| Lithium | 128,000,000 FE | 1,280,000 FE/t | as before, out of 2 Silver crystals | 2 Silver crystals, 2 Lithium Carbonate |
| Darmstadtium | 512,000,000 FE | 5,120,000 FE/t | 2 Lithium crystals, 2 Darmstadtium Ingots above and below, a Scintillator Crystal between | 2 Lithium crystals, 2 Darmstadtium Ingots |

Calls of the agent inside those picks, his to change: the Silicon and the Scintillator Crystal, the
two chamber recipes, the two gems' colours (amber for Silver, violet for Darmstadtium; the cups are
the metals'), and the German names (Silber-Fluxkristall, Darmstadtium-Fluxkristall).

A world whose config is older keeps its three numbers: Lead 5M, Nickel 50M, Lithium 500M beside a
Silver of 32M and a Darmstadtium of 512M. The keys keep their names, their meaning did not change;
whoever has such a file sets the three by hand.

Gate: `FluxCrystalTests.everyCrystalIsAnFeBatteryOfItsOwnSizeAndRate` (every crystal four times
the one below as shipped, its rate a hundredth of what it holds).
