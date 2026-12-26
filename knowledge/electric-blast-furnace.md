---
name: electric-blast-furnace
description: "The Electric Blast Furnace as built: three stops of courses, heat from the worst coil, recipes by heat, FE per item flat across coils, the first controller with upgrade slots, a lot that keeps its charge and its heat, and the gates that walk it"
metadata:
  type: project
---

# The Electric Blast Furnace

LIVING: when the code it describes changes, this file changes in the same commit. Symo's picks
and the numbers they were picked on are `design/electric-blast-furnace.md` (section 8 is what
he said and what was built); the rules stand in `.claude/rules/multiblocks.md` beside their gates.

## The shape (`processing/ElectricBlastFurnaceBlockEntity`, the lot in `processing/LotMachineBlockEntity`)

- One slider with three stops, the Tesla Array's way: `sliders()` is WIDTH alone, its values
  are stops (1 to 3), and `bounds(stop, _, _)` is the box `side(stop)` = 2N+1 square and
  `tall(stop)` = 2N+3 tall round the controller (bottom course, middle of the front wall).
  `minSize`/`maxSize` answer in BLOCKS, because `reach()` is measured in them;
  `standingSize(WIDTH)` answers the stop. A check that compares the two (the bench's
  `notTheLargest`) reads the stop instead (`stop() == MAX_STOP`).
- `locate` names every stop whose eight corners are shell, biggest first, and `find` takes the
  first that stands whole.
- Courses: `requirementAt` is SHELL in the bottom and top course (casing, the hatches it takes,
  the controller) and SPECIAL in every course between. `coilCourse` = an even course up from
  the casing, so brick first and brick last and stop N has N coil rings. `specialCasing(min,
  max, pos)` is what the hologram and a build lay (copper coil or Refractory Bricks);
  `specialAccepts` takes either grade of coil in a coil course (`#actualgenerators:heating_coils`)
  and only bricks in a brick course. A rebuild keeps any coil that stands where a coil goes
  (`keepsInRebuild` asks `specialAccepts`), so a constantan furnace resized stays constantan.
- Hatches: energy INPUT, item both ways, redstone. No fluid hatch while no recipe takes a fluid
  (Symo's call 8 a).

## Heat and the work

- `HeatingCoilBlock` is a `MultiblockCasingBlock` with an `IntSupplier` heat from server config
  (`electric_blast_furnace.copperCoilHeat` 2, `constantanCoilHeat` 3). The furnace's heat is the
  worst coil standing, recomputed in `onStructureValidated` (every look at the box, so a coil
  swapped for another grade counts at once): at most three courses of 24 at stop 3, and only
  when the structure is looked at, never a tick.
- `commit` takes the first recipe of `blast_smelting` at or under the heat whose charge the
  input hatches cover and whose products fit the output hatches; the lot is `min(maxBatch,
  coverage, room)`; `maxBatch` = interior x the stack upgrades' batch. The charge leaves the
  hatches into `charge`, the products wait in `pending`.
- `lotTicksFor(ticks, heat)` = recipe ticks x recipe heat / furnace heat, one definition for the
  commit, the tests and the balance note. FE a working tick is `energyPerItemTickPerHeat` x the
  LOT's heat (`lotHeat`, fixed at commit) x the lot, through the chassis' upgrade arithmetic.
  So an item costs the same on either coil (20 x recipe heat x recipe ticks, within the
  rounding of the ticks) and a coil swapped mid-lot changes neither its price nor its length.
- Consume first; no FE, no step; the step that reaches the duration clears `charge` (the work is
  paid for) and delivers; products that no longer fit wait and cost nothing. Broken mid-lot,
  `dropContents` spills `charge` if the work is not done and `pending` if it is.
  The bug this answers, found while writing the test (2026-12-09): spilling `pending` always
  would have sold a 1,575-steel lot for one tick of FE.

## Upgrades: the first controller with slots

- `acceptsUpgrade` is true for all four on this controller and on the Refinery and the Chemical
  Reactor (`ChemicalPlantBlockEntity`), false on every other one; no controller takes a tier.
  Gate: `ElectricBlastFurnaceTests.onlyTheElectricControllersTakeUpgrades`
  (walks every registered `MultiblockControllerBlock`).
- The slots sit where every controller's preview row sits (`MULTIBLOCK_ROW`), so they are only
  THERE once the box stands: `MachineMenu.upgradeSlotsShown()` (true on a chassis,
  `formed()` on a controller) feeds `UpgradeSlot.isActive()` and `mayPlace()`; the screen skips
  inactive slots for frames and tooltips; a shift-click cannot fill a slot that is not shown.
  Upgrades stay in the controller while it stands unformed, and spill when it is broken.
- The buffer follows the work like any chassis (`workFactor()` = maxBatch): 8,000 FE a block of
  interior, times the energy upgrades' factor, times the stack batch. 113,400,000 FE fully
  fitted at stop 3.

## The window (`menu/ElectricBlastFurnaceMenu`, `client/ElectricBlastFurnaceScreen`)

Three lines (heat, the box, the lot), the progress arrow, the energy bar; standing, the
upgrade tab with its panel of four rows (`hasUpgradeTab()`, `design/upgrade-panel.md`), the ramp
(`hasRamp() = formed()`) and the Resize tab; not standing, the preview row. `extraChrome()`
formed is the Build tab alone.

## Gates

- `ElectricBlastFurnaceTests`: every stop forms from the rig and a walk over every position of
  every stop's box checks the hologram's block, the course's block taken and the other three
  refused (`assertEveryPositionTakesItsCourse`); a wrong block in each kind of course; the worst
  coil is the heat; tungsten waits on copper without taking or spending anything and starts on
  constantan; a steel's FE on both coils within 1 %; a lot without power waits and a break
  gives the charge back; the window's Build lays every course out of the inventory in exact
  counts and the formed window is checked whole (`MachineFrameworkTests.assertWindowFits`); a
  resize from stop 1 to 2 takes down 24 and lays 112; the upgrade gate above.
- `EnergyBalanceTests.electricBlastFurnaceRate` (stop 1, copper) and
  `electricBlastFurnaceLargestRate` (stop 3, constantan): the first multiblock CONSUMER rows,
  with the pull and edge readings through an energy input hatch (`MultiblockRigs.furnacePower`,
  its store behind the back wall).
- `CraftingTests.everythingTheModAddsCanBeMade` counts a heat 2 recipe once the furnace, casing,
  bricks, an energy input hatch, both item hatches and the first coil grade hot enough are had.
- `BenchStations.ElectricFurnace` (stop 3, constantan, fitted) and its `BenchStationTests` line.
- Every mutation they were proved red with is in the commit that added them.

## Traps met on the way

- A consumer that found no power backs off `idleRecheckTicks` like every machine; a test that
  hands it power by `setEnergy` waits that long before it can see it move.
- `MachineFrameworkTests.assertWindow` counts a text line's box and the menu's chrome; a box
  listed in both (the Annihilation Furnace's heat line) is one thing, so the check drops exact
  duplicates (`distinct()`), never near ones.
