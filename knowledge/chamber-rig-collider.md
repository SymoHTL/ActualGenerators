---
name: chamber-rig-collider
description: "The Growth Chamber, the Drilling Rig and the Particle Collider as built: three plants whose shapes are data (PlantShape), the chamber that listens for shaking, the rig's depth, its chunk's ores and the shared chunk, the collider's beam as a stored tick count, their recipes in one record, the gates and what the first runs caught"
metadata:
  type: project
---

# The Growth Chamber, the Drilling Rig and the Particle Collider

LIVING: when the code changes, this file changes in the same commit. The sheet Symo picked from and
his picks word for word are in `design/new-machines.md` section 4. The rules stand in `.claude/rules/multiblocks.md`
beside their gates.

## Three plants whose shape is data

- All three are a `ChemicalPlantBlockEntity`: the lot, the hatches, the upgrades, the window and
  the calculator are the Refinery's (`refinery-and-reactor.md`). `ShapedPlantBlockEntity` stands
  between: it answers every question about a shape out of one `PlantShape` a stop.
- `processing/PlantShape` holds the nine shapes, each worked out once: `chamber(stop)`,
  `rig(stop)`, `ring(stop)`. A spot is a `Part` (CASING, GLASS, FRAME, PIPE, MAGNET, TUBE,
  DETECTOR, INSIDE) or null, and null is `Requirement.FREE`: anything may stand there.
- Coordinates are local (x from the left, z from the controller's wall back);
  `ShapedPlantBlockEntity.partAt` turns them for a controller facing any way.
- The sheet's script draws the same shapes and its table `NOTE` is what the Java is held to: gate
  `NewMachineTests.everyShapeHasTheBlocksOfTheSheetHePickedFrom`.
- The controller sits in the floor of all three, in the middle of the front, since 2026-12-23 (Symo:
  "every multiblock heart/brain block needs to be on the bottommost middle (crystal grower is y +1)").
  Until then it stood one block above the floor in the chamber and the collider. A structure laid the
  old way does not form any more; what its controller holds stays in it.
- **The collider's box is 3×3×3** since 2026-12-23 (Symo: "the supercollider should have a way smaller
  "housing""; it was five blocks every way): casing, with a strip of five Detectors up the front, over
  the top and down the back, the controller under the strip. The rings are 15×3×15, 23×3×23 and
  31×3×31. The box had been a good part of the cost, so the ring fell under two and a half Annihilation
  Furnaces (61,830 raw items) and `BillTests.everyCostTierCostsSeveralTimesTheOneBelow` went red: a
  Beam Magnet is wound round a Beam Tube now, and the largest ring costs 66,583.
- `landmarks` tells the stops apart cheaply: the casing of the floor, the farthest from the
  controller first. A floor laid for the next size has all of a smaller one's, so every stop that
  matches is tried (`multiblocks.md`, "does not hide the smaller one").

| | Own blocks | Walls | Energy tier | Doors |
|---|---|---|---|---|
| Growth Chamber | Reactor Glass | Pressure Casing | 4 | items both ways, fluid in |
| Drilling Rig | Derrick Frame, Drill Pipe | Extreme Temperature Casing | 4 | fluid in, items out |
| Particle Collider | Beam Magnet, Beam Tube, Detector | Extreme Temperature Casing | 5 | items both ways |

## One recipe record, five kinds

`recipe/ChemicalRecipe` has the kinds REFINING, REACTING, GROWING, DRILLING and COLLIDING, two
fields only one kind uses (`beam` in TeV, `vein` with a weight and dimensions), and one type each.
The network form of a recipe grew with them, so `ModNetwork`'s registrar is "3".

## A fluid on the controller's item

A batch called off while its hatch is full leaves its fluid on the controller's item
(`ModDataComponents.FLUIDS`). A refinery placed back delivers it to its output hatches as a
finished lot. The chamber and the rig take no fluid output hatch, so there it is kept apart
(`carried`, save key `CarriedFluids`) and poured into the input hatches as they have room, before
the next batch is taken; broken again, it is on the item again. A rig pours once it is down.

## The chamber wants quiet

- It is a `GameEventListener`: a chunk section hands it the game events within `quietRadius` (16)
  and it looks at nothing itself. What shakes it: a piston's or a working Drilling Rig's
  `BLOCK_ACTIVATE` / `BLOCK_DEACTIVATE`, `EXPLODE`, and `HIT_GROUND` of a falling block.
- A piston on its way BACK tells the game as `moving_piston`, not as a piston: both are listened
  for (the first version heard only the push).
- A shake sets the lot back by `shakePercent` of the whole (10) and not again for
  `shakeIntervalTicks` (100). Nothing that went in is lost.
- The rig sends its event every forty working ticks (`RUMBLE_TICKS`).

## The rig

- It drills down first: `ticksPerBlock` (20) for each block from its floor to the bottom of the
  world, at the FE of its lot. Depth is a number it keeps; no block of the world is touched.
- `ChunkOres.under(level, chunk)` is what lies there: up to four ores out of the drilling recipes
  of the chunk's dimension, drawn by weight from the world's seed. Nothing is saved for it. The
  Thermal Probe prints the same list.
- `ChunkOres.order` spreads the shares evenly: 50 / 25 / 15 / 10 is an order of twenty lots.
- The chunk is the one under the pipe (`chunkBelow`), which a wide rig on a border does not stand
  in with its controller.
- Rigs with a batch in hand in one chunk share it: a lot started beside n others takes n+1 times as
  long at that part of the FE. One held by redstone in the middle of a batch counts, or two rigs
  switched in turn would each have the chunk alone.
- Whose turn it is is a place in the order, so the order is worked out before the turn goes on
  (`delivered`): a rig loaded in the middle of a batch had none yet and began again at the first ore.
- An ore is a recipe a rig can run (`ChunkOres.canBringUp`: a vein, mud in, an item out, nothing
  else). A data pack's with an item ingredient would have stopped the rig for good at its turn.
- The ores are worked out again when the recipes, the chunk or the config's shares change. HAZARD:
  the last has no gate, a gametest sets no config value.

## The beam

- `beam` is ticks of driving, up to `climbTicks` (1,200), as of the game time `drivenAt`. Its speed
  now is worked out from the two, so an idle collider needs no tick to coast down.
- A tick it was not driven costs `fallFactor` (5) ticks of driving.
- The TeV is that share of the ring's top (2, 7, 14: `beamTops`). Under the speed the lot asks for,
  the lot is paid for and does not move (`driven` returns false).
- A ring rebuilt smaller in the middle of a batch it can no longer reach the beam for says "ring too
  small", draws nothing and keeps the batch; the larger ring goes on with it, and a broken
  controller gives it back.
- The beam falls by game time, so it falls while the chunk is unloaded too: about twelve seconds
  from the top to nothing. The agent's call, Symo's to change.
- A ring faster than the recipe asks for runs it at top over beam times the pace and the FE.
- The largest ring, fully fitted, on a 2 TeV recipe would draw 2.3 billion FE a tick; a rate is an
  int, so it is held at 2,147,483,647 and that lot is about 6 % cheaper.

## The test rigs

- `MultiblockRigs.buildPlant`, `plantController` and `PlantHatches` serve all five plants; the
  guide's structures are built from the same spots (`ModGuideStructureProvider.shaped`).
- `EnergyBalanceTests.underWay` puts a rig at the bottom, a collider's beam at the top and a chamber
  out of earshot by loading an edited save: a balance row reads the work, not the way to it. The
  way has its own tests in `NewMachineTests`.
- Two rigs of neighbouring tests never share a chunk because the FIELD template is wider than one.
  A test that builds two in one field works out where the chunk's border is.

## What a review found after the first green round (2026-12-22)

Nine things, each read in the code and then seen red by a test of its own (r201) before the fix:
the fluid on the item, the ring too small, the floor of the next size, the turn after a load, the
recipe with no door, the held rig, the piston's way back, a shake that costs nothing announced as
one (`shakePercent` 0), and the config's shares read once (that one without a test). Two of them
were hidden behind another red or behind a function called alone, and were seen red by mutation
(r203), with a carried fluid lost when the controller is broken a second time.

## What the first two runs caught (2026-12-22)

Thirteen real reds out of about 595 tests. In the machines: three window lines wider than their box
in one of the two languages, a recipe page whose "5,000 FE/t" was two pixels wider than its box, a
rig that cost less than two and a half chambers (`BillTests.everyCostTierCostsSeveralTimesTheOneBelow`),
and a calculator button that went one way only (a recipe that needs a larger ring took the size up
and nothing took it down). The rest were the new tests' own: `relativePos` again
(`gametest-traps.md`), a floor taken to be one lower than it is, two rigs looked at on the tick
between two of their operations, and a window check inside a wait (the same file, the last entry).
