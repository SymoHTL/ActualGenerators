---
paths:
  - "src/main/java/**/machine/multiblock/**"
  - "src/main/java/**/processing/*Furnace*.java"
  - "src/main/java/**/processing/*Plant*.java"
  - "src/main/java/**/processing/*Re*or*.java"
  - "src/main/java/**/processing/Refinery*.java"
  - "src/main/java/**/processing/GrowthChamber*.java"
  - "src/main/java/**/processing/DrillingRig*.java"
  - "src/main/java/**/processing/ParticleCollider*.java"
  - "src/main/java/**/processing/ChunkOres.java"
  - "src/main/java/**/generator/AnnihilationFurnace*.java"
  - "src/main/java/**/generator/GeothermalTap*.java"
  - "src/main/java/**/generator/Tesla*.java"
  - "src/main/java/**/generator/HeatPockets.java"
  - "src/main/java/**/generator/CoriumBlock.java"
  - "src/main/java/**/client/ConnectedCasingModel.java"
  - "src/main/java/**/client/MultiblockPreview*.java"
  - "src/main/java/**/client/TeslaStormRenderer.java"
  - "src/main/java/**/menu/MultiblockControllerMenu.java"
  - "src/main/java/**/menu/HatchMenu.java"
  - "src/main/java/**/gametest/*Furnace*.java"
  - "src/main/java/**/gametest/Multiblock*.java"
  - "src/main/java/**/gametest/Hatch*.java"
  - "src/main/java/**/gametest/AutoIoTests.java"
  - "src/main/java/**/gametest/BuildInterruptionTests.java"
  - "src/main/java/**/gametest/ChemicalPlantTests.java"
  - "src/main/java/**/gametest/NewMachineTests.java"
  - "src/main/java/**/gametest/GeothermalTapTests.java"
  - "src/main/java/**/gametest/TeslaArrayTests.java"
  - "src/main/java/**/gametest/ShellPatternTests.java"
---

# Multiblocks and hatches

Code maps: `knowledge/multiblocks.md`, `knowledge/hatches.md`, `knowledge/connected-textures.md`, and one
per machine (named below). `.claude/rules/machines.md` applies to controllers too.

## The framework

- **A multiblock is a shell with ONE controller, and its size is the grade**: every edge between `minSize`
  and `maxSize` per extent, interior volume the batch (`workFactor`). The shape is the controller's
  (`bounds`, `locate`, `requirementAt`, `specialCasing`, `sizeStep`), and the finder, the hologram, the guide
  scenes and the test rigs (`MultiblockRigs`) all ask those hooks. The largest size is never under the
  smallest whatever the config says.
- **"The multiblock" means every block of it, controller included.**
- **The controller sits in the lowest course, in the middle of the front** of whatever stands there (Symo,
  2026-12-23), a ring's too. The one exception is the Geothermal Fissure Tap, in the middle of its cap's
  front side: in the plate's edge it is in its own way when the plate is resized (Symo, 2026-12-24). Gate:
  `MultiblockPlanTests.everyControllerIsInTheMiddleOfTheFrontOfTheLowestCourse` (walks `MultiblockPlan.all`).
- **Never polled.** A look is owed after `shellChanged`, a chunk load, and a change `AreaWatch` tells of: anywhere in a
  standing box, or at the one place that kept a box from standing (`Lack`). It walks the SHAPE, not the box. Gates:
  `TeslaArrayTests.aLookAtAStandingArrayWalksItsShapeNotItsBox`, `MultiblockStateTests.anArrayWhoseCoreIsLaidLastStands`,
  `aBoxStandsOnceItsMiddleIsDugOut`.
- **A place whose chunk is not there is left alone, never read as empty and never loaded** (`LiveChunks`, `isThere`): a
  `locate` counts through `run`, a hatch or Crate is reached through `LiveChunks.entityAt`, and a look that met such a
  chunk is made up for (`lookOwed`). Gates: `HardeningTests.aBoxAtTheEdgeOfWhatIsLoadedLoadsNothing`,
  `MultiblockStateTests.aLookPutOffForAChunkIsMadeUpForOnceItIsBack`, `aHatchThatOnlyStaysInMemoryGivesAndTakesNothing`.
- **What stands goes on standing while it is whole, and grows with what is laid beside it** (`watches`,
  `validate`, `standsBetween`). Gates: `MultiblockPlanTests.theShoppingListIsWhatBuildTakes`,
  `GeothermalTapTests.aStandingTapGrowsWithAPlateWidenedByHand`.
- **A walk over a structure on a press comes out of the controller's budget** (`WALKS_AT_ONCE`,
  `TICKS_PER_WALK`); a press past it waits, one for each player, and is answered in turn; one whose turn comes
  while something is being built says so and is dropped, never the build. Gates:
  `AnnihilationFurnaceTests.aPressThatWalksTheBoxIsAnsweredAtTheControllersPace`,
  `everyPlayersWaitingPressIsAnswered`, `aWaitingPressOfSomebodyWhoLeftStartsNothing`.
- **Upgrades**: the Electric Blast Furnace and the plants (Refinery, Chemical Reactor, Growth Chamber,
  Drilling Rig, Particle Collider) take the four upgrade items and no tier; every other controller takes
  none. The slots and their tab are there only while the box stands (`upgradeSlotsShown`, `hasUpgradeTab`).
  Gate: `ElectricBlastFurnaceTests.onlyTheElectricControllersTakeUpgrades`.
- Controllers have no slots, no tank and no faces that move anything: hatches are the only doors. The one exception is
  a store, whose front is a door both ways (`.claude/rules/stores.md`).

## A batch

- **A controller broken while it works gives back what it took, never what it would have made**: items to
  the floor in `dropContents`, fluids into their hatches in `onRemovedFromWorld` BEFORE `super`. Burnt fuel
  stays burnt. A new controller that makes items gets a test that breaks it mid-batch. Gates:
  `MachineFrameworkTests.everyControllerThatMakesItemsHasATestThatBreaksItWhileItWorks`,
  `CrudeBlastFurnaceTests.aFurnaceBrokenWhileItWorksGivesTheChargeBackAndNoSteel`, and
  `aLotWaitsWithoutPowerAndABreakGivesTheChargeBack` of `ElectricBlastFurnaceTests` and
  `ChemicalPlantTests`.
- **What a controller carries on its item goes to a door the machine HAS**: the output hatches where it takes
  a fluid output hatch, else back into the input hatches (`carried`). Gates:
  `ChemicalPlantTests.aLotsFluidWithNowhereToGoLeavesOnTheControllerBrokenByHand`,
  `ChemicalPlantTests.aLotsFluidWithNowhereToGoLeavesOnTheControllerBrokenByTheWorld`,
  `NewMachineTests.aChambersFluidOnItsItemGoesBackIntoItsInputs`,
  `NewMachineTests.aRigsMudOnItsItemGoesBackIntoItsInputs`.
- **A batch is sized by what the hatches can hand over for every ingredient AT ONCE** (`handsOver`). Gate:
  `CrudeBlastFurnaceTests.aLotIsSizedByWhatTheHatchesCanHandOverNotByEachIngredientAlone`.
- **A machine runs only recipes it has a door for every result of** (`BlastSmeltingRecipe.itemsOnly`). Gate:
  `CrudeBlastFurnaceTests.aFurnaceRunsNoRecipeWithAFluidItHasNoHatchFor`.
- **A batch the machine can no longer make draws nothing.** Gate:
  `NewMachineTests.aRingMadeTooSmallForItsBatchWaitsAndDrawsNothing`.
- **A hatch tells its controller when a hand changed it.** Gate:
  `CrudeBlastFurnaceTests.aChargePutIntoTheHatchByHandLightsAFurnaceThatStoodIdle`. A controller names its
  reason through `whyNothingMatches`, `whyNoRoom`, `whyFull`, `whyUnpaid`.

## Hatches

- **A hatch goes ONE way** (`HatchDirection`): input and output blocks of every kind and grade, converting
  shapelessly, the same items in the recipe pair (hopper above the door for input, below it for output). A
  hatch is a machine face set up in the machine's own side panel: faces open its own way or OFF, faces into
  the structure BLOCKED and handing out no capability, one auto flag shown as IN or OUT, no redstone mode. A
  controller says which it takes (`acceptsHatch`). Picks: `design/hatch-directions-and-windows.md`,
  `design/hatch-grades-and-resize.md`. Gates: `AutoIoTests`, `HatchTierTests`.
- Grades: an energy grade LENDS the buffer, an item or fluid grade HOLDS. A buffer is never clamped when its
  capacity shrinks. An output hatch's slots only give by hand. A hatch's tank calls `setCapacity` before
  `fill`.
- **A hatch crafted into another keeps what it carries** (`HatchRecipe`), and a recipe that makes two of it or takes two
  loaded ones takes neither. Gates: `CraftingTests.aHatchCraftedIntoAnotherKeepsWhatItCarries`,
  `HardeningTests.whatAHatchCarriesGoesIntoOneHatch`.
- **Every item and fluid hatch has one slot for the pads' Filter**: an input hatch reads its receiving side, an output
  hatch its sending side, for pipes and hands as for its own pull and push (`HatchBlockEntity.lets`). It is the LAST
  machine slot of the window. What it keeps out is not on offer when the hatch chooses a recipe to pull for, and a
  product it keeps in is `Halt.FILTERED`, not a full output (`whyNoRoom`). Gates:
  `HatchIntakeTests.depotPullsOnlyWhatItUses`, `HatchIntakeTests.aFilterInAnInputHatchLeavesTheOtherRecipesOut`,
  `HatchIntakeTests.anOutputFilterThatKeepsTheProductInIsNamed`.
- **A crouched hatch swaps into a standing structure only where it takes one, and only of a kind it has a use for**
  (`whoTakesNoHatchAt`): the wall stays and the player is told which. Gates:
  `MultiblockPlanTests.aHatchTheMachineHasNoUseForIsRefused` (every controller, every kind of hatch),
  `StoreTests.aStandingStoreTakesHatchesInItsFloorAndTopOnly`,
  `ElectricBlastFurnaceTests.aHatchGoesIntoNoCoilOfAStandingFurnace`.
- **An item input hatch's own pull takes only what a recipe of its controller uses** (`HatchIntake`, built in
  `buildIntake`): one recipe a pass, whole multiples, one empty slot kept for every ingredient not there yet.
  Pipes, pads and hands put in anything. Gates: `HatchIntakeTests`, with
  `everyControllerWithAnItemInputHatchHasAnIntakeTest`.

## Build and Resize

- **A controller builds and resizes itself from its tab** (`startBuild`, `buildTick`, `startRebuild`): blocks
  out of the PLAYER'S inventory, whole courses from the ground, every block asking permission as the real
  player (`placeFor`), what is in the way skipped and counted, never broken. A resize takes down only the
  structure's own blocks, top course first, after the popover showed the plan, and refuses while anything
  foreign stands in the new footprint. Every press answers. Gates in `AnnihilationFurnaceTests`:
  `aBuildAsksPermissionForEveryBlock`, `aRebuildTakesDownOnlyItsOwnBlocksAndLaysTheRest`,
  `theSlidersKeepTheirSizeWhenTheWindowIsReopened`, `theWindowsBuildButtonLaysTheBox` and the helper
  `assertLaidFromTheGround`.
- **A size that reaches past the world's top or bottom is refused before a block moves**: Build paid for every block
  it could not lay up there. Gates: `AnnihilationFurnaceTests.aBoxThatReachesOutOfTheWorldTakesNoBlockAndSaysSo`,
  `AnnihilationFurnaceTests.aResizeThatReachesOutOfTheWorldLeavesTheBoxStanding`.
- **The tab says what the size still takes** (`needs`, `needLines`), walked by the client at most once a
  second and only while shown. Build takes what the list counts, a renamed block included. Gates:
  `MultiblockPlanTests.theShoppingListIsWhatBuildTakes`,
  `MultiblockPlanTests.buildLaysTheBlocksAPlayerHasNamed`.
- **A build that loses its player stops, says why, and the next press finishes it** (dead, another
  dimension, past `BUILD_REACH`; `halfDown` is saved). Gates: `BuildInterruptionTests`; `-Pcompat` only
  `FtbChunksClaimTests.aBuilderKickedFromTheTeamLaysNothingMoreAndTheOwnerFinishesIt`.

## Hologram

- Worked out when it changes, never per frame (`MultiblockPreviewRenderer.Picture`; the world re-read every
  `CHECK_INTERVAL`, ghosts baked once into a `VertexBuffer`). A clock sentinel is `now - CHECK_INTERVAL`,
  never `Long.MIN_VALUE`. Ghosts are the block's own model, red through walls on what is in the way, green
  frames only where the HELD hatch fits. The switch is client-only, the SIZE is the controller's.
- HAZARD, client code without a gate: the shell cache keeps the entries of the previews still shown; a press
  that starts a build and the resize popover coming up switch the hologram on (the message says "marked red");
  the popover is remembered for the session (`MultiblockPreview.isResizing`).

## Connected textures

- **Formed blocks are one connected surface, hatches and controller included** (`ConnectedCasingModel`): the
  centre is the block's own `_formed` texture, the rim a `_panel` plate where a formed neighbour stands. No
  block state, no block entity. A wall's detail tiles and the coils' glow are decided in `ShellPattern` and
  nowhere else; each block kind has its own `shares` (a hundred in all, `wrongShares`). Gate:
  `ShellPatternTests`, and by hand the art scripts (`.claude/rules/art.md`).
- **Every block of every standing multiblock runs on into the next one, tops and ends too**, and a hatch
  wears the plate of every wall it goes into. Gates in `ConnectedTextureTests`, over all plans and sizes:
  `everyBlockOfAStandingMultiblockRunsOnIntoTheNext`, `everyHatchWearsThePlateOfEveryWallItGoesInto`,
  `aHatchIsRimmedAsTheWallItIsLetInto` (`ShellPattern.wallOf`, the edge of the structure included),
  `theGuideShowsWhatBuildLays`. HAZARD: they read the models' JSON; what the client draws from it is not run.
- **Glass is seen through** (`LatticeBlock`, `noOcclusion`, a translucent model of its own surface). Gate:
  `ConnectedTextureTests.reactorGlassIsSeenThrough`.
- **`getModelData` reads no block more than two from its own**: Sodium's chunk slice holds no more. Gate for
  a hatch's look round itself: `ConnectedTextureTests.aHatchLooksNoFurtherThanTwoBlocks`. HAZARD for the rest: no
  gate; a recording `BlockGetter` in a gametest would be one.

## Each multiblock

- **Annihilation Furnace**: shell is the Extreme Temperature Casing; runs on heat and pays by efficiency
  (heat x load scales what a batch PAYS, never its duration); the floor is poured through the controller, and
  Corium on it never cools. **The floor has whole buckets only**: a container that moves less in a click, asked
  itself and not through `FluidUtil`'s trial (any amount is a success there), changes nothing and is told why.
  Gate: `AnnihilationFurnaceTests.aContainerThatMovesNoWholeBucketLeavesAFurnacesFloorAsItWas`. A floor block
  the fluid has only spread to still lacks its bucket. Gate:
  `AnnihilationFurnaceTests.aFloorTheCoriumSpreadOverTakesTheBucketsItLacks`.
- **Crude Blast Furnace** (`knowledge/crude-blast-furnace.md`): 3x3 of Refractory Bricks, three or four tall,
  no FE at all, fire a burn-tick pool from any coal, consume-first, makes steel and nothing else. It stokes
  before it takes the batch, so a fuel that is also an ingredient is not counted twice (HAZARD: no shipped
  recipe does that, so no test). Gate for its reasons:
  `CrudeBlastFurnaceTests.aFurnaceThatDoesNotLightSaysWhatItWaitsFor`.
- **Electric Blast Furnace** (`knowledge/electric-blast-furnace.md`): one slider of three stops; casing at the
  bottom and top course, brick and coil courses between; its heat is the WORST coil; a batch keeps the heat it
  started at; an item costs the same on any coil. No fluid hatch until a recipe takes a fluid. Gate:
  `ElectricBlastFurnaceTests.formsAtEveryStopWithItsCoursesAndTheWorstCoilIsItsHeat`.
- **Refinery and Chemical Reactor** (`ChemicalPlantBlockEntity`, `knowledge/refinery-and-reactor.md`): when
  the hatches hold what two recipes take, the one with the most kinds of input runs. Gate:
  `ChemicalPlantTests.everyRecipeRunsThroughTheHatchesAndGivesExactlyItsResults`.
- **Growth Chamber, Drilling Rig, Particle Collider** (`PlantShape`, `ShapedPlantBlockEntity`,
  `knowledge/chamber-rig-collider.md`): the Refinery with a shape that is data. The chamber hears game events
  (`GameEventListener`, never a scan) and a shake costs growth; the rig touches no block of the world and
  brings up its chunk's own ores (`ChunkOres`); the beam is a count of ticks as of a game time, so an idle ring
  needs no tick. Their mechanics cost time, never items. Gate: `NewMachineTests`.
- **Geothermal Fissure Tap** (`knowledge/corium-and-geothermal-tap.md`): a plate rated by area and depth, paid
  out of the heat pockets of every chunk it lies in (`HeatPockets`, one `SavedData` a level, nothing ticks); a
  chunk without a pocket makes nothing.
- **Corium** never makes new sources, hits ten times as hard as lava with lava's source and cadence, burns a
  dropped item as lava does, spares the fireproof, lights no block and does nothing to water. Gate:
  `CoriumTests`.
- **Tesla Array** (`TeslaShape` is the whole geometry, `knowledge/tesla-array-implementation.md`): one slider,
  five stops; rating = coil with sky x `energyPerCoil` x weather. The storm is the array's OWN cell, drawn
  client-side (`TeslaStormRenderer`), never the world's weather. `Level.isThundering` is interpolated: read
  `level.getLevelData()`. The seeding cooldown rides on the controller's item (`NEXT_SEED`). Gates in
  `TeslaArrayTests`: `everyRodStandsOnTheDeckAndTheShapeIsItsOwnMirrorImage`,
  `aControllerBrokenAndPlacedBackSeedsNoSooner`, and `EnergyBalanceTests.teslaArrayStormRate`.
- **A hatch in a wall two boxes share works for one of them**, and goes on doing so while that one stands
  (`worksForAnother`): the other counts, serves and reads it nowhere (`ownHatch`). A box taken down has the boxes that
  share its walls look again (`lookAgain`). Gate:
  `HardeningTests.aHatchInASharedWallGoesOnForTheOther`.
- **Ore shares out of the config are scaled to at most 1,000** (`ChunkOres.scaled`), for they are laid out in a list.
  Gate: `HardeningTests.oreSharesOfAnySizeFitTheList`.
