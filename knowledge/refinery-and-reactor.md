---
name: refinery-and-reactor
description: "The Refinery and the Chemical Reactor as built: two plants on one controller class, their shapes at three stops, a lot of items and fluids taken consume-first, the recipe pick, the brine-to-Corium chain, the window, the looks, the gates that walk them and what the first runs caught"
metadata:
  type: project
---

# The Refinery and the Chemical Reactor

LIVING: when the code changes, this file changes in the same commit. Symo's picks and the numbers
he picked from are in `design/refinery-and-reactor.md` (section 8 records what he said and what
was built). The rules stand in `.claude/rules/multiblocks.md` beside their gates.

## One controller class, two shapes

- `processing/ChemicalPlantBlockEntity` is the shared class. It is the Electric Blast Furnace's lot
  without the heat, and it takes fluids on both sides. `RefineryBlockEntity` and
  `ChemicalReactorBlockEntity` add only:
  - the shape: `sideAt`, `tallAt`, `requirementAt`, `specialCasing` and `specialAccepts`;
  - the block the plant is built of (`ownBlock`);
  - the FE per operation tick, from server config `refinery` / `chemical_reactor`
    `energyPerOperationTick` (10 and 20);
  - the recipe kind.
- One slider, three stops (`MIN_STOP` 1, `MAX_STOP` 3), like the Electric Blast Furnace. The
  controller stands in the middle of the front wall's bottom course.
- The Refinery is a column 2N+1 square and 2N+5 tall:
  - casing in the two bottom and the two top courses;
  - between them, Distillation Tray and casing courses in turn, a tray course first.
  - `RefineryBlockEntity.trayCourse(fromBottom, tall)` is the one place that says which course is
    trays.
  - Its lot is the interior: 5, 63 and 225.
- The Reactor is a cube 2N+1 on every side:
  - casing on its twelve edges (`ChemicalReactorBlockEntity.onEdge`: two or more coordinates on
    a face);
  - Reactor Glass in its six faces, see-through since 2026-12-23 (Symo: "reactor glass should also be
    see through"; it was solid by his call 3 of 2026-12-09). The Growth Chamber's strips are the same.
  - Its lot is 1, 27 and 125.
- Hatches go where the shape puts casing. Both plants take an energy INPUT hatch, item and fluid
  hatches both ways, and a redstone hatch (`acceptsHatch`).
- They take the four upgrade items (call 9, the Electric Blast Furnace's way). They take no tier.
  Stack upgrades multiply the lot: 9× at the most, so 2,025 for the largest Refinery.

## The lot

- It is consume-first, like both furnaces:
  - When a lot starts, its charge (items and fluids) leaves the input hatches.
  - Room for the products in the output hatches is checked first. For tanks this is a binary
    search over copies of the output tanks.
  - The products go in when the work is done.
- FE is `energyPerOperationTick × lot` every working tick, so an item costs the same at every
  stop. Without FE the lot waits and loses nothing. The wake comes through `pay`, like every
  consumer.
- **The recipe pick** (`commit`): `RecipeManager.getRecipesFor` sorts by the result item's
  description id, which says nothing about which recipe was meant. The plant re-sorts the
  matches, stably, so the recipe asking for the most kinds of input comes first.
  - Sugar and water make ethanol, even though water alone makes salt.
  - Gate: `ChemicalPlantTests.everyRecipeRunsThroughTheHatchesAndGivesExactlyItsResults` (its
    ethanol plant).
  - Once the sugar runs out, leftover water becomes salt, 1,000 mB a salt. That is meant
    (Symo, 2026-12-11, design section 8 call 11: "not my problem the player doesnt have enough
    sugar"); no selector.
- **A broken controller gives the lot back.** While the work is not done, the charge comes back;
  once it is done, the products do.
  - Items drop on the floor (`dropContents`).
  - Fluids go into the hatches they came from or were bound for (`onRemovedFromWorld`, BEFORE
    `super`). The block calls `onRemovedFromWorld` first, and the multiblock's `detach` in
    `super` lets go of the hatches. The first version filled the tanks in `dropContents` and
    poured 1,250 mB of water into nothing.
  - What no hatch has room for leaves on the controller's item (`ModDataComponents.FLUIDS`,
    `MachineBlockEntity.fluidsLeavingWithTheBlock`, the same whether a pickaxe or the world
    breaks it), and the controller placed back puts it into its output hatches
    (`handBackFluids`, `fillAndKeepTheRest`). The version before filled what fitted and voided
    the rest: input hatches topped up by pads, or a shell block broken first so the hatch
    lists were empty (2026-12-12, `knowledge/review-2026-12-12.md`).
  - Gates: `aLotWaitsWithoutPowerAndABreakGivesTheChargeBack`,
    `aLotsFluidWithNowhereToGoLeavesOnTheControllerBrokenByHand` and `...BrokenByTheWorld`.

## The chain

- Recipes are `actualgenerators:refining` and `actualgenerators:reacting` (`recipe/ChemicalRecipe`,
  one record, the kind set by the serializer).
- There are seven lines, all in design section 4:
  - sugar + water → ethanol;
  - ethanol → ethylene + water;
  - Thermal Brine → Thermal Sludge + salt + Lithium Carbonate;
  - water → salt;
  - ethylene → Polymer;
  - Thermal Sludge → Corium;
  - Polymer + glass pane + copper → Circuit Board.
- The Geothermal Tap brings up **Thermal Brine** where it used to bring up Corium (call 5 a,
  `GeothermalTapBlockEntity.collectBrine`). Corium now comes out of the Reactor, four buckets of
  brine to one. Hatches that already hold Corium keep it.
- The fluids (`registry/ModFluids`): Ethanol, Ethylene, Thermal Brine and Thermal Sludge, each
  with a bucket and a fluid block like Corium's (call 7 c).
  - Tags: `c:ethanol`, `c:ethylene`, `c:brine` (`ModFluidTagsProvider`).
  - Which of these the pack's other mods use is not yet checked against the pack.
- The craftable walk follows fluids now (`CraftingTests`):
  - Water and lava are had.
  - A fluid of ours is had once a recipe that makes it can run.
  - Brine is had once the tap, its plate and a fluid output hatch are.
  - A fluid that is had means its bucket is had.
  - So Polymer Decking and the Corium bucket are reached from the ground up. The decking's
    exemption and the Corium bucket's hand-out are gone.

## The window, JEI, Jade

- `menu/ChemicalPlantMenu` is the Electric Blast Furnace's window without the heat line. It has
  no slots and no tank (the hatches are the doors). Its lines are:
  1. the lot (`Batch`);
  2. the box's size;
  3. `Making <product>` while a lot runs.
- The second line stops at the progress arrow (57 px), so the shortest line goes there.
  "Batch 8,888,888" put there did not fit. Gate:
  - `theWindowsBuildButtonLaysEveryBlock` measures the standing window;
  - the recipe test measures each plant's window while its lot runs, so every product's name is
    read.
- JEI: `compat/jei/ChemicalCategory`, one page per kind.
- Jade: the "Making" line (`MachineStatusProvider`, keys `Making` / `MakingFluid`).

## The looks

- `art/mockups/generate_chemical_plant_textures.py` writes:
  - the tray and the glass, loose, formed and as panel;
  - both controllers' fronts;
  - Polymer, Lithium Carbonate and the Circuit Board.

  Its `check()` and `--selftest` (8 cases, each seen red) guard it.
- The detail tiles are `generate_shell_variants.py`'s, like every wall:
  - Tray: 40 / 15 / 15 / 15 / 15, on its lowest course only, every other course plain. This is
    `ShellPattern.middleFor(level, pos, state, shares, lowestCourseOnly)`. Gate:
    `ShellPatternTests.aTrayWearsItsDetailsOnItsLowestCourseOnly`.
  - Glass: 55 / 18 / 13 / 12 / 2.

## Gates

- `ChemicalPlantTests`:
  - every position at every stop takes its block, and a wrong block in each kind of course is
    refused;
  - every recipe runs through the hatches and gives exactly its results;
  - the lot waits without power, and a break gives the charge back;
  - Build lays exact counts and the window fits;
  - a resize takes down only what the new stop does not want.
- `EnergyBalanceTests` rows: `refinery`, `refinery_largest`, `chemical_reactor` and
  `reactor_largest` (bare, max, pull, edge).
- `BenchStationTests.theLargestRefineryRefinesAtItsStation` and
  `theLargestChemicalReactorReactsAtItsStation`.
- `ElectricBlastFurnaceTests.onlyTheElectricControllersTakeUpgrades`, which covers both plants.
- `MachineFrameworkTests.noWindowDrawsTwoThingsInTheSamePlace` includes both windows.

The rigs are `gametest/MultiblockRigs.buildPlant` and `PlantHatches`:
- items in the middle of the west and east walls' bottom course;
- fluids above them (the Refinery's second course, the Reactor's top edge);
- a second fluid output in the back wall's top course;
- energy in the back wall's bottom course.

The plant tests use the 24×22×24 `field` template: the largest Refinery is 11 tall.
