# The cost ladder, the smaller energy ladder and the Extreme Temperature Casing (2026-12-15)

Symo read the bill (`design/energy-tiers.md` call 6) and found the machines too cheap to make.
Recipes are not save data and can change after the pack world's first day; the new block's id
is a frozen id (`frozen-ids.txt`).

## 1. What he said (2026-12-15, verbatim but for the local path)

"i thing i noticed pretty heavily in the [local path]/build/review/bill.html

that the machines are kinda cheap to craft, like the max tesla array only needing 13k copper as
base material is kinda very little, same for all the other multiblocks, modern industrialization
is waaaaaaay more exponential in the progression"

The bill then, largest and fully fitted, in raw items: Crude Blast Furnace 228, Electric Blast
Furnace 1,556, Refinery 786, Chemical Reactor 546, Geothermal Tap 746, Annihilation Furnace 985,
Tesla Array 19,972. Every shell block cost about one ingot of its tier's metal, so the ladder was
flat past the furnace.

## 2. The calls and his answers (through the question tool)

Round one:

1. **Where a tier's price sits**: "Both". The controller and the shell blocks both get dearer.
2. **How the price climbs**: "Chain (Recommended)". The option read: "A tier's blocks are
   crafted from the blocks of the tier below plus the tier's own product (silicon, polymer,
   lithium, tungsten)."
3. **The factor a tier**: "well the first or smallest tier shouldnt be that expensive (we also
   need to reduce power usage for the smallest tiers)  idk maybe 5x?"
4. **The one-block machines**: "By their gate (Recommended)". The option read: "Each takes the
   price of the tier whose gate unlocks it: the early generators and Crusher stay cheap, and
   Surge Bank, Photovore and Flux Coupler cost tier 3."

Round two:

5. **Power for the smallest tiers**: "Smaller ladder". The energy tiers become 20 / 100 / 500 /
   5,000 / 50,000 FE a tick (from 20 / 200 / 2k / 20k / 200k) and the plants stay at tier 3.
6. **The Annihilation Furnace's walls** were plain Machine Casing, the tier-1 block: "New casing
   block (Recommended)", its own tier-4 casing out of Geothermal Casing.
7. **Its name**: "Extreme Temperatur Casing smth like that". It is the **Extreme Temperature
   Casing**, id `extreme_temperature_casing`.

The order of the cost tiers was given to him in text and not objected to:

| Cost tier | Machines | Opened by |
|---|---|---|
| 1 | Crude Blast Furnace, Resonance Crusher, the six early generators, Crystal Charger, Energy Injector (and the pads) | steel and the frame |
| 2 | Electric Blast Furnace, Refinery, Chemical Reactor | the Crude Blast Furnace's steel |
| 3 | Geothermal Fissure Tap, Surge Bank, Photovore, Flux Coupler | the plants' products: silicon, Polymer, Circuit Board |
| 4 | Annihilation Furnace | the tap's Thermal Brine, through Corium |
| 5 | Tesla Array | the End-tier milestone |

The Crystal Charger is on tier 1: its gate is the frame. His one-block answer did not name it.

## 3. What was built

**The targets** were five times a tier from the Crude Blast Furnace, for the largest machine fully
fitted: tier 2 about 1.1k raw items, tier 3 about 5.7k, tier 4 about 28k, tier 5 about 140k.
Measured by `BillTests` (items gathered, fluids left out):

| Machine | Cost tier | Raw items before | Now | Time on bare machines, before / now |
|---|---|---|---|---|
| Crude Blast Furnace, 3x4x3 | 1 | 228 | 228 | 1.0 min / 1.0 min |
| Refinery, stop 3 | 2 | 786 | 1,039 | 2.4 h / 3.0 h |
| Chemical Reactor, stop 3 | 2 | 546 | 1,278 | 1.7 h / 3.5 h |
| Electric Blast Furnace, stop 3 | 2 | 1,556 | 1,556 | 3.3 h / 3.3 h |
| Geothermal Tap, 15x15 | 3 | 746 | 6,497 | 1.9 h / 7.0 h |
| Annihilation Furnace, 7x15x7 | 4 | 985 | 26,047 | 3.2 h / 35.3 h |
| Tesla Array, size 5 | 5 | 19,972 | 140,239 | 23.5 h / 192.3 h |

The one-block machines are priced alone, since their upgrades are the same for every machine and
would flatten the ladder: tier 1 costs 13 to 28 raw items (the crusher dearest), the Photovore 86,
the Surge Bank 91 and the Flux Coupler 92 (61 before its recipe was raised).

**The chain recipes** (`ModRecipeProvider`). Each tier's wall block is made of the tier below's
block plus the tier's own product:

- Distillation Tray (2): constantan, iron bars, silicon round a Machine Casing.
- Reactor Glass (2): silicon and glass round a Machine Casing.
- Geothermal Casing (1): Polymer, copper heating coils and magma round a Machine Casing.
- Extreme Temperature Casing (1): two Geothermal Casings, three tungsten ingots, four obsidian.
- Tesla Coil (8): copper and an echo shard round Extreme Temperature Casing.
- Capacitance Cage (4): aluminium and amethyst round Extreme Temperature Casing.
- Polymer Decking (4): Polymer and aluminium round Extreme Temperature Casing.
- The tap's controller takes two Geothermal Casings and two Polymer; the Annihilation Furnace's
  controller two Extreme Temperature Casings and two netherite ingots.
- The Surge Bank takes Polymer, a Circuit Board, two lead blocks, two constantan heating coils
  and a redstone block; the Photovore Reactor Glass, a glowstone block, silicon and a Circuit
  Board; the Flux Coupler a constantan heating coil, Polymer and Reactor Glass round its crystal
  and board.

**Lithium and Corium stay out of the wall blocks.** His option text for the new casing said
"Geothermal Casing plus lithium or corium". One Lithium Carbonate is four buckets of brine, about
five minutes of the largest tap, and the largest furnace has 407 casings: that is 34 hours of the
largest tap for the walls alone. The casing takes tungsten, the metal that stands the heat, and
the tier-3 product reaches the furnace through its Corium floor (25 buckets, 100 buckets of
brine). This is his to change.

**The smaller energy ladder** (`machine/EnergyTier.DEFAULTS`, read through
`EnergyTier.shipped()` by the config's default): the smallest bare Electric Blast Furnace now
draws 1,500 FE a tick, the Refinery 2,500 and the Reactor 500 (6,000, 10,000 and 2,000 before).
The largest fitted furnace on constantan draws 95.7M (382.7M before), against the 68M of a
stormed Tesla Array. The plants' buffers came down by the same factor of four, so each keeps its
seconds of work: `capacityPerInteriorBlock` is 100,000 for the furnace, 400,000 for the
Refinery and 200,000 for the Reactor.

**The Extreme Temperature Casing** is a `MultiblockCasingBlock` with a formed state. It joins the
hatches' surface and is the Annihilation Furnace's shell (`shellCasing()`), its guide structure
and its controller's rim. Its textures are a mockup, made from the Machine Casing on a "Scorch"
ramp of its own (`art/palette.gpl`) with glowing vents (`generate_item_mockups.py`). The
Annihilation Furnace's front moved onto the same ramp.

## 4. The gate

`BillTests.everyCostTierCostsSeveralTimesTheOneBelow` puts every machine on the ladder its
`COST_TIER` names, plus the Flux Coupler, which is carried and priced alone. There are two
ladders, one for multiblocks and one for single blocks. Each machine of a tier must cost at least
2.5 times the dearest machine of the nearest lower tier on its own ladder. The dearest of each
tier must cost at most 10 times that machine. These bounds are half and twice his five.

On the one-block ladder there is no tier 2, so tier 3 is measured against tier 1. A one-block
machine at 2.5 squared times the crusher would not fit a 3x3 grid.

The test logs one `[ladder]` row per machine and one `[bill-unit]` row for each item of ours,
giving what one of it costs. Three mutations made it red at once, each with its own message, and
nothing else went red:

- the Electric Blast Furnace moved to tier 1 ("refinery … costs under 2.5 times
  electric_blast_furnace");
- the Tesla Array moved to tier 4 ("costs over 10.0 times geothermal_tap");
- the Crystal Charger's entry removed ("crystal_charger has no cost tier").

When the Flux Coupler was added, a second run was red twice. The bogus name `no_such_thing` gave
"names no_such_thing, which is nothing of ours". The coupler's old recipe gave "flux_coupler
(cost tier 3, 61 items) costs under 2.5 times resonance_crusher".

## 5. The frame is the casing (2026-12-16)

His review of 2026-12-15: "i think we should remove the machine frame and replace it with the
machine casing". Asked what should happen to the cost (the frame was 8 steel, a casing is a
quarter of "4 steel round a Refractory Bricks block make 4"), he answered "wtf do you mean the
machine casing is 4 steel", which is no pick. Built as a plain swap: the frame item is gone and
every machine recipe has a Machine Casing in its middle. What one casing costs is his to change.

In the same commit the first machines got his recipe words of 2026-09-09
(`design/progression.md` 1): the Impact Dynamo amethyst or quartz, steel and copper; the
Enchantment Combustor nether bricks, an enchanting table and an enchanted book; the Resonance
Crusher a Magnet, sticky pistons, copper and steel; the pads, the Energy Injector and the
Linking Tool an ender pearl each. The Config Card of that sentence stays paper and redstone
(his "R2 stays", 2026-12-11).

The gate went red on it: "photovore (cost tier 3, 77 items) costs under 2.5 times
enchantment_combustor (cost tier 1, 57 items)". A machine alone is counted in whole crafts, so
one casing brings a craft of four and the bricks under it, and the first machines went from
13-28 gathered items to 42-57. The gate was not touched. The third rung's three one-blocks each
take four Geothermal Casings now, the rung's own block, which carry the Polymer:

| Machine | Was | Is |
|---|---|---|
| Photovore | 4 Reactor Glass, glowstone, 2 silicon, a board | 2 Reactor Glass (two silicon in each), glowstone, 4 Geothermal Casings, a board |
| Surge Bank | 4 Polymer, a board, 2 lead blocks, 2 constantan coils, a redstone block | 4 Geothermal Casings (four Polymer in each), a board, 2 lead blocks, 1 constantan coil |
| Flux Coupler | a constantan coil, 4 Polymer, 2 Reactor Glass, a board, the crystal | the coil, 4 Geothermal Casings, 2 Reactor Glass, a board, the crystal |

The `[ladder]` rows, gathered items for one machine alone, before the swap and after:

| Machine | Tier | Before | After |
|---|---|---|---|
| Corrosion Cell | 1 | 13 | 42 |
| Crystal Charger | 1 | 13 | 42 |
| Impact Dynamo | 1 | 23 | 44 |
| Hydrostatic Generator | 1 | 17 | 46 |
| Energy Injector | 1 | 19 | 48 |
| Spawner Siphon | 1 | 23 | 51 |
| Enchantment Combustor | 1 | 19 | 57 |
| Resonance Crusher | 1 | 28 | 57 |
| Photovore | 3 | 86 | 151 |
| Surge Bank | 3 | 91 | 157 |
| Flux Coupler | 3 | 92 | 164 |

The multiblocks moved by under one percent (the controller's middle only): the largest Crude
Blast Furnace 228, Refinery 1,030, Chemical Reactor 1,268, Electric Blast Furnace 1,546,
Geothermal Tap 6,491, Annihilation Furnace 26,041, Tesla Array 140,235.

Made in numbers, as the `[bill-unit]` rows have it (one of a thing at the scale of many, so a
casing counts as a quarter of its craft): a Machine Casing 2.2 gathered items where the frame
was 9.5, so a first machine made by the dozen is about 7 items cheaper than before, and a
third-rung one-block about 127 to 137 where it was 47 to 57.
