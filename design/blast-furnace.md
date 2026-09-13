# The basic Blast Furnace

The first machine of the progression (`progression.md`, gate 0): a coal-fired box of refractory
bricks that makes steel, sinters magnets, and casts the frames, casings and hatches every other
machine is built from. No FE anywhere in it. This is the design note; nothing is built until
Symo has answered section 9.

## 1. What it mirrors

A real blast furnace is a tall shaft: the charge (ore, coke, flux) goes in at the top, air is
blown in at the bottom, iron is tapped at the hearth. Height is throughput. In the mod it is the
Annihilation Furnace's shape turned to making things: a hollow box, wider for a bigger charge,
taller for a faster one. Modern Industrialization's bronze-age machines and Mekanism's
metallurgic infuser are the reference for where it sits: the thing you build before the first
real machine, and keep because it is what makes machine parts.

## 2. The structure

- Shell: **Refractory Bricks**, a new `MultiblockCasingBlock`, crafted (bricks round calcite dust,
  eight at a time), so the first furnace needs nothing the furnace makes.
- Controller in the bottom row of the front wall, the wall centred on it, like the Annihilation
  Furnace. The controller's recipe puts a vanilla blast furnace between refractory bricks and
  iron: the small furnace is what you build the big one round.
- Width and depth 3 to 5, height 4 to 9 (config), interior air, no special blocks, no floor fluid.
  Interior volume is the batch (`maxBatch`), the way the Annihilation Furnace counts it; **height
  is the draft**: ticks per operation are the recipe's ticks scaled by the smallest height over
  the box's height, so a 9-tall furnace runs 2.25 times as fast as a 4-tall one. Size replaces
  tiers, and the two extents do two different things.
- Hatches: item hatches (charge in, product out) and the redstone hatch. **No energy hatch and no
  fluid hatch**: the controller says which kinds it takes (a new `acceptsHatch(kind)` hook the
  finder asks, so a wrong hatch counts as a foreign block and the hologram marks it red, rather
  than attaching and doing nothing).
- The controller carries its own slots too, so the smallest furnace runs with no hatch at all: a
  fuel slot, three charge slots, two product slots. Hatches are automation, not a requirement.

## 3. Fire

A fuel slot in the controller, fed by hand or through an item hatch. Fuel is the block tag
`actualgenerators:blast_fuel`: coal, charcoal, coal blocks. The burn is a pool of ticks like a
vanilla furnace's, drawn only while an operation runs (nothing burns while the furnace waits),
and an operation costs `fuelTicksPerItem` times its batch: at 200 a piece of coal covers eight
items. No fuel, no fire, and the window says so.

## 4. Recipes

A datapack recipe type of our own, `actualgenerators:blast_smelting` (not `blasting`, which is
vanilla's): up to three ingredients with counts, a result, an optional byproduct with a chance,
ticks, and a **heat** rank. The brick furnace fires anything of heat 1; heat 2 is the Electric
Blast Furnace's (silicon, tungsten, aluminium, the alloys), so both furnaces read one recipe
list and a pack author adds a recipe once.

| Recipe | In | Out | Ticks |
|---|---|---|---|
| Steel | 2 iron dust + 1 calcite blend | 1 steel ingot, slag 1 in 4 | 400 |
| Magnet | 4 iron dust + 1 redstone dust | 1 magnet | 400 |
| Machine Frame | 8 steel ingots | 1 frame | 800 |
| Machine Casing | 4 steel ingots + 1 refractory bricks | 4 casing | 400 |
| Hatches, graded | casing + the kind's item + the grade's metal | 1 hatch | 400 |
| Lead, nickel, silver | 1 dust | 1 ingot | 200 |

Per section 5 of `progression.md`, the plain hatches stay a crafting recipe on iron so the first
furnace can be automated without steel; the graded ones are furnace recipes. The Machine Frame's
crafting recipe goes away: the frame is cast here or nowhere, which is the gate.

**Reversed in game, 2026-09-09 night** (Symo: "the hatches, machine frame and machine casing and
magnet should not get crafted in the fucking blast furnace"): the furnace makes steel and nothing
else in this table; the magnet (4 iron dust round redstone), the frame (8 steel in a ring), the
casing (4 steel round refractory bricks, 4 at a time) and the graded hatches (4 of the metal
round the rung below) are crafting recipes. Steel being the furnace's is the gate.

Slag is a question (section 9): real steelmaking makes it, the Annihilation Furnace would eat it,
and it could be the filler of refractory bricks later.

## 5. Balance

Bare 3x4x3 (interior 1x2x1, batch 2): two steel every 20 s, which is Mekanism's metallurgic
infuser making one steel every 20 s twice over, for a furnace that cost bricks and a piece of
coal. The biggest 5x9x5 (interior 3x7x3, batch 63, height factor 4/9): 63 steel every 8.9 s,
about seven a second, at a coal every 1.1 s. Every number is config: `minSize`, `maxSize`,
`minHeight`, `maxHeight`, `fuelTicksPerItem`, and the recipe's own ticks. The balance row logs
steel per second bare and at the biggest box.

## 6. The window

`MultiblockControllerMenu` with the multiblock row (the eye, the three steppers, the Build and
Resize tab) as every controller has, and:

- The fuel slot on the left with a flame gauge over it (a burn pool is what a flame means in
  every furnace since 2010), three charge slots, the progress arrow, two product slots.
- Readout lines in the menu's boxes, width-tested like every window: "Fire: burning / out",
  "Batch: N", "Draft: x1.5".
- No side panel (the controller's own faces move nothing; the hatches have theirs).
- No upgrades, no tier slot: the box is the grade.

## 7. Textures and the guide

- `refractory_bricks` block: loose and `_formed`, a `_panel` for the connected surface and the
  detail variants the casing has (bolted plate, vent, recessed panel, pilot light become a
  fire-brick course, a tap hole, a sooted patch, a peep hole). Candidates in
  `art/mockups/candidates/blast_furnace.png`: three brick looks at wall scale beside the machine
  casing for contrast, and the box at its smallest, a middle size and its biggest in isometric.
- Controller front, loose and formed, joining the brick wall.
- Items: steel ingot, iron / coal / calcite dust (iron dust exists), calcite blend, magnet, slag,
  the hammer.
- A guide page: what it makes, the shape, the draft, the fire, the recipe table; the structure
  scene through `ModGuideStructureProvider` like the other three.
- JEI: a category for `blast_smelting` like `CrushingCategory`, showing the heat rank.

## 8. Tests

`BlastFurnaceTests`: the box forms at 3x4x3 and 5x9x5 and not at 3x3x3; a wrong hatch kind is a
foreign block; steel from dust and blend with the fuel drawn only while working; the draft
factor; the balance row; the window in the layout and text tests; `everythingTheModAddsCanBeCrafted`
learns that a furnace recipe counts as a recipe (it walks recipe types by ingredient already).

## 9. Symo's calls, answered (2026-09-09, night)

1. Name: **Crude Blast Furnace**.
2. Sizes: **3x3 footprint, 3 or 4 tall, no bigger**. Processing multiblocks stay small; the
   generators are the big ones. Interior 1 or 2 blocks, so batch 1 or 2.
3. Height as draft: yes; a 4-tall runs a third faster than a 3-tall.
4. Slag: not discussed before, so not built. (It is real steelmaking's waste, the silica and lime
   melt skimmed off the iron; it would only be a byproduct item with a use, and no recipe needs one
   yet.)
5. **The controller has no slots of its own.** Hatches are the only doors, fuel included: coal in
   an item hatch feeds the burn pool. So the first grade of hatch has to be cheap, and it is also
   bad: the crude hatch is iron and bricks round the kind's item, and lends sixteen items, a
   bucket, a sliver of buffer. Better grades are cast in the furnace.
6. Fuel: **any coal** (`#minecraft:coals`, and coal blocks for nine).
7. Look: **C, strapped brick**. The Refractory ramp is in the palette now.

Also from the same message, for the builds after this one:

- **Every new multiblock takes several inputs**: two fluids, an item and a fluid, and so on. The
  recipe type built here carries lists of item and fluid ingredients and of item and fluid
  results, even though the crude furnace matches items only, so the Refinery and the Reactor
  read the same shape.
- **The EBF is shaped like the Tesla Array**: one slider with three stops, each stop two blocks
  taller and one wider to each side than the last (to be drawn at all three sizes in its own note
  and confirmed).
