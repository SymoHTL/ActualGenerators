---
name: multiblocks
description: "Boxes and shape hooks, hatch views, controller windows, the hologram and its caches, revalidation, FORMED, building and rebuilding with permission, the Annihilation Furnace's heat and floor, ghost-block previews"
metadata:
  type: project
---

# The multiblock framework

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

- **Every press answers.** A button whose only effect is somewhere else in the world is
  indistinguishable from a broken one: `startBuild` says what it started, what is in the way or
  that there is nothing to do, and a second press stops a running build. The gametest presses the
  MENU BUTTON (`theWindowsBuildButtonLaysTheBox`), never `startBuild`, per "test the gesture".
- **A controller builds itself** (`MultiblockControllerBlockEntity.startBuild/buildTick`, the
  Build tab off the window's right edge, `MachineLayout.BUILD_TAB` in a `BAY_WIDTH` bay like the
  pad's export tabs; Symo 2026-09-08: "i dont necessarly want to add an autobuild feature but i
  think its mandatory", 8,306 blocks being what the biggest array asks for). It walks the same
  `requirementAt` the finder does, so it can only ever build something that would form; the
  blocks come out of the PLAYER'S INVENTORY and nothing else is spent (Symo's picks: inventory
  only, free, `blocksPlacedPerTick` 16). What is standing in the way is skipped and counted
  (`buildBlocked`), never broken -- so a box on flat ground wants its footprint dug out first,
  which is the price of not eating somebody's base. The list of positions is worked out ONCE per
  press and never saved (fifty thousand positions is not a per-tick walk); the build holds the
  `ServerPlayer` rather than a UUID, because a gametest's player is in no player list. The list is
  sorted by height and worked from its end, so a box goes up **course by course from the ground**
  the way anybody builds one (Symo's ask, 2026-09-08).
  **The tab says what the size still takes** (Symo's pick of 2026-12-22, "Build shopping list"):
  `needs(width, height, depth)` reads the positions Build reads and counts what is not right yet
  a block kind, foreign blocks in the way included, and what a resize would take down first as
  coming back; `MultiblockControllerMenu.needLines` writes "carried / needed", green or red. The
  sizes are handed in because the CLIENT asks (its copy of the controller has the structure and
  the half-down box, and does not follow the sliders: only the window's data does). The walk is
  fifty thousand positions for the biggest array, so `MultiblockPreviewRow` keeps the answer for
  a second and only while the tooltip is up. Gate `MultiblockPlanTests.
  theShoppingListIsWhatBuildTakes`: a player with exactly what it asks for builds the smallest
  box and then resizes it, on every controller, with an empty inventory at the end of both.
  **What stands stays while it is whole, and is looked at again when something is laid beside
  it** (2026-12-22). A formed controller looked only at changes INSIDE its box, so a resize that
  takes nothing down (the tap: a wider plate under the same cap) laid its last plate, said it was
  done and stayed the old size until the chunk was loaded again; and a chunk loaded with a row
  half laid put the tap out, because `locate` found no even plate. Nobody had reported it; the
  shopping list's walk over every controller did ("geothermal_tap: the next size does not stand
  out of what the list asked for, 0 left to lay"). `watches` takes in the blocks right beside the
  box, a finished build looks once more, and `validate` keeps the standing box when the finder
  finds nothing and the box is still whole (`standsBetween`) and still a size the config allows.
  Gates: that test and `GeothermalTapTests.aStandingTapGrowsWithAPlateWidenedByHand`.
  **A box that only looks like the larger one does not hide the smaller one in it** (2026-12-22).
  `locate` named ONE box, the largest whose landmarks stood, and where a machine's landmarks are
  its floor, a small one built on a floor laid for the next size was never looked for: a Growth
  Chamber and a Tesla Array of the first size did not stand (found by a review reading the code;
  the array had it since it was built). `locate` is a lazy stream now, largest first, and `find`
  takes the first box that stands; a controller whose first box stands asks for no other. Up to
  five shapes are cached for it (`SHAPES_KEPT`) and all but the standing one are dropped. Gate
  `MultiblockPlanTests.theSmallestStopStandsOnTheFloorOfTheNext` (every controller that comes in
  stops, found by a walk; red: "growth_chamber does not stand, tesla_array does not stand").
  A larger box laid round a smaller standing one by hand puts the smaller out first, always:
  every controller's next size takes away a block of the standing one, but the tap's, whose plate
  grows ring by ring and is seen from beside (asked by a judge on 2026-12-22, no bug).
  **Every block asks permission, or it is a griefing tool** (`placeFor`: `level.mayInteract`
  for spawn and the border, `player.mayUseItemAt` for adventure mode, then `AsPlayer.place`: a
  `BlockSnapshot`, a `setBlock` nobody is told of, and `EventHooks.onBlockPlace` -- restoring the
  snapshot and counting `buildRefused` when it comes back cancelled). **A box that reaches past the
  world's top or bottom is refused outright** (`refusedOutsideTheWorld`, before Build and before a
  Resize takes anything down): `setBlock` answers false up there and nobody asked it, so a furnace
  pressed at the build limit took 64 casings and laid none of them (the acceptance judge,
  2026-12-23). A plain `setBlock` fires NO event, so a claim
  mod would never hear it: FTB Chunks cancels `BlockEvent.EntityPlaceEvent` at `HIGHEST`
  (`NeoEventListeners.blockPlace` -> `FTBChunks.blockPlace`, which checks
  `entity instanceof ServerPlayer` against that chunk's team), which is why a build carries the
  REAL player and never a fake one -- a fake player is something a claim's owner has to allow
  separately and most never do. A refused chunk is remembered and skipped whole, so a structure
  clipping a neighbour's claim does not try a thousand times.
  `aBuildAsksPermissionForEveryBlock` cancels the event itself and is the rig.
  **A standing structure is resized from the same tab** (`MultiblockControllerBlockEntity.
  startRebuild`, `BUTTON_REBUILD` 501, `rebuildWanted()`/`standingSize(extent)` synced as
  `DATA_REBUILD`; Symo 2026-09-09: "leave the slider in but add a little confirmation dialog
  ... it then only breaks the blocks the multiblock had"): while something stands the bay tab
  reads Resize and opens a POPOVER in the window (`MultiblockPreviewRow.renderOverlay`, boxes
  `REBUILD_PANEL/LINE/HINT/BUTTON`, `CANCEL_BUTTON`, the eye and steppers on their usual spots
  under it, drawn through the new `MachineScreen.renderOverlay` hook so it sits over the slots;
  it owns the window while up, the label popover's way). Rebuild = the standing structure's OWN
  blocks the new shape does not want where they are come down first, top course first, each
  through `takeDownFor` (`mayInteract` + `CommonHooks.fireBlockBreak` with the real player, a
  refused chunk skipped whole) and into the player's inventory, then the normal build from the
  ground. Never a controller, never anything foreign: `partOf(structure, pos, state)` is what
  the OLD structure was built of (shell, hatch, or what a special spot takes -- the array's
  copper), re-checked as each block comes down. **The window asks for the plan before it asks
  the player** (`BUTTON_REBUILD_PLAN` 502 → `planRebuild`, synced as `DATA_PLAN_DOWN/UP/
  BLOCKED`, sent when the popover opens and after every step; every walk a press makes, Build,
  Resize and Plan, comes out of the controller's budget of `WALKS_AT_ONCE` 8 with one back every
  `TICKS_PER_WALK` 5, and a press past it waits and is answered then, one press for each player in
  the order they came (one for all until 2026-12-24, when a second player's press threw the
  first one's away), a Plan never pushing out the same player's waiting Build or Resize; a
  waiting Build whose turn comes while something is being built says "It is being built
  already", 2026-12-12): the popover reads "25 down, 97
  up", or in red "17 in the way, clear first", and `startRebuild` REFUSES while anything foreign
  stands in the new footprint (a structure taken apart round a block it cannot form round is a
  structure lost; Symo: "it also didnt inform me about the blocks in the way and just started
  building"). The hologram draws over a standing box too (`Picture.done` keeps a picture that
  started formed until the box has come apart and stood again): amber (`DOWN_*`) on the standing
  structure's own blocks that come down (`Shell.own`, the shell and special spots cached per
  structure, re-read every `CHECK_INTERVAL` like the shape -- the array's is eight thousand),
  red only on what is foreign. The buffer keeps what it held through the unform (see "Hatches
  come in grades"). `aRebuildTakesDownOnlyItsOwnBlocksAndLaysTheRest` and
  `theSlidersKeepTheirSizeWhenTheWindowIsReopened` are the rigs.
  **A build or a resize that loses its player** (2026-12-16; Symo's review: "what happens when
  a player leaves while it is building? or gets kicked from a team while building all of that
  needs to be thourogly tested too"). Nothing had tested it, and reading `buildTick` found
  three defects, each then seen red in `BuildInterruptionTests` before the fix. (1) The stop
  asked `isRemoved()`, and a player who dies is not removed for twenty ticks: the build went on
  (the test read "Out of casings" as the last thing a dead player was told), and a resize's
  take-down handed the old walls to an inventory that had just been dropped. The check is
  `isAlive()`. (2) A resize that stopped after its first block for ANY reason (logout, death,
  walking off, a portal, a server stop, a claim refusing, running out of blocks, a second
  press) left old walls inside the new box: the structure no longer stood, so the next press
  was a plain build, the old walls were foreign to it, and it answered "9 blocks in the way"
  for good ("138 of 129 casings stand, 9 in the way" in the test). The controller now keeps
  the old box's corners from the first block down (`halfDown`, save key `HalfDown`, cleared in
  `validate` once anything stands, or by `rebuildPlan` once none of its walls is left) and
  `startBuild` on an unformed controller plans from it: the rest comes down first, for whoever
  presses, each block asked as that player. It is saved because in single player a logout IS
  a server stop. It is not refused for foreign blocks the way a fresh resize is: the structure
  is already apart. (3) No stop said why; a player walked back to half a box and no word.
  `build.stopped` for a dead player, `build.tooFar` for another dimension or past
  `reach() + BUILD_REACH`, nothing to one who has disconnected. What the tests are: seven
  losses times a build, a resize one tick in (16 of 25 old walls down) and a resize three
  ticks in (laying), each asserting nothing moves after the loss, standing + carried + on the
  ground is what was given, the last key told, and that the next press finishes the box. The
  test player records what it is told (`LogicPadTests.heard`). Not covered: the trip through
  a real portal (the test sets the player's level), and a controller BROKEN while a resize is
  part-way forgets the old box with its block entity, so those old walls are dug by hand.
  Under FTB Chunks the kick is a real one, through FTB Teams' own `createParty`, `invite`,
  `join` and `kick` (`FtbChunksClaimTests.aBuilderKickedFromTheTeamLaysNothingMoreAndThe
  OwnerFinishesIt`): the kicked builder's next block is refused, the build ends with "You may
  not build there", and the owner's press finishes it.
  **What is in the way is shown when the press is made** (same review: "why do i not see the
  blocks i need to excavate for the autobuild when i press the button?"). The hologram always
  marked foreign blocks red, walls and interior, but only while the eye was on, and Build
  answered "3 blocks in the way; dig them out first" with nothing to dig by. A press that
  starts a build and the resize popover coming up now switch the hologram on
  (`MultiblockPreviewRow.clickBuildTab`); Cancel and closing the popover switch it off only
  while nothing is in the way; the message says "marked red". Which controllers have the
  popover up is kept for the session beside the hologram's switch (`MultiblockPreview.
  isResizing`, since 2026-12-19), so a window shut with Escape and opened again shows the
  popover and its Cancel and asks the server for the plan once more: before, the outline
  stayed and the popover was gone (Symo, 2026-12-18: "the outline only disappears after
  repoening the menu and pressing cancel, the resize menu should remember that it was open").
  Client code, no gate (`.claude/rules/multiblocks.md`, HAZARD).
- **Multiblocks are boxes, and the box is the grade** (`machine/multiblock/`, Symo: "structure
  size replaces tiers", "like Modern Industrialization ... like Extreme Reactors, ports for
  energy, I/O, redstone", "i want really good multiblocks"). A hollow cuboid of the
  controller's `shellCasing()` (`machine_casing`; the Annihilation Furnace's
  `extreme_temperature_casing` since 2026-12-15, `design/cost-ladder.md`;
  `MultiblockCasingBlock`, no BE, never ticks, `PushReaction.BLOCK`) with ONE
  `MultiblockControllerBlock` in the front wall facing out, every edge between `minSize(extent)`
  and `maxSize(extent)` PER EXTENT (`Extent` WIDTH/HEIGHT/DEPTH; the furnace is 3..7 wide and
  deep and 7..15 tall, Symo's "3x3x7 minimum where 7 is the height"), not necessarily a cube.
  `MultiblockControllerBlockEntity` finds it by walking the row and column through itself and
  the depth from a wall corner (`locate`, overridable), then checks the whole bounding box once
  (`find`) against `requirementAt(min, max, pos)`: SHELL (machine casing / hatch / the
  controller), SPECIAL (`specialCasing()`), INTERIOR (`interiorAccepts(pos, state, floor)`, air
  by default) or FREE (not part of the structure). **The shape is the controller's**: `bounds(w,
  h, d)` says where a structure of a size stands on it, and the finder, `markShell`, the
  hologram (`MultiblockPreviewRenderer`, teal for SPECIAL), `previewLabel`, `sizeStep` (the
  tap's plate steps by two) and the guide scenes (`ModGuideStructureProvider`, SNBT into
  `guides/.../structures/`, `<GameScene><ImportStructure/>` in the pages) all draw from those
  hooks. The tap is a PLATE (Symo: "like 5x5 then 3x3 ontop, the controller has to be in the
  top 3x3 on a face, and below the top 3x3, instead of machine casing there is some other
  special casing"): `GEOTHERMAL_CASING` (a second `MultiblockCasingBlock`) 5..15 on a side and
  odd, a 3×3 machine-casing cap centred on top, the controller in the middle of a
  cap side facing out (for one day, 2026-12-23, in the plate's front edge with every other controller at
  the bottom; back by his word of 2026-12-24, "i think the tap has to be the one exclusion since it would
  otherwisse always be in its own way when resizing"); height fixed at 2. `onStructureValidated` runs on EVERY validation, so a box that
  did not change still gets its floor re-read. Interior volume
  is the batch (`AnnihilationFurnaceBlockEntity.maxBatch`), so `workFactor()` scales the buffer
  and hatch rate for free; controllers refuse every upgrade and the tier. The controller's own
  faces move nothing (`SideConfig` all DISABLED, `MachineMenu.hasSideConfig()` false hides the
  panel): **hatches are the only doors, and a hatch HOLDS what passes through it** (`HatchBlock`,
  one class, `HatchKind` ITEM/ENERGY/REDSTONE/FLUID, one BE type `HATCH`; `HatchBlockEntity` is
  a machine chassis with slots or a tank of its own, see "A hatch is a machine with its own
  window"). The controller works from views over its hatches (`HatchItemView`
  `inputItems()/outputItems()`, `HatchFluidView` `inputTanks()/outputTanks()`, the lists
  re-sorted on every `attach`, the view objects made once so a held reference stays good, a
  removed hatch skipped); an energy hatch hands out a proxy to the controller's buffer
  (`EnergyProxy` over `hatchEnergy()`) that looks the controller up on every call, so a
  controller in an unloaded chunk answers empty. **Controller windows share `MultiblockControllerMenu`**
  (no side config, `extraChrome()` = `MachineLayout.MULTIBLOCK_ROW`, `structure()/formed()/
  minSize/maxSize`) and the client-only `MultiblockPreviewRow` (the eye and three steppers,
  boxes `MachineLayout.PREVIEW_BUTTON/stepper(extent)`), held by composition because the tap's
  screen is a `GeneratorScreen`; a window that shows something else in the row once the box
  stands overrides `extraChrome()` for the formed case (the tap swaps the row for the ramp bar,
  which shares its pixels). The preview renderer asks the controller (`interiorAccepts`, public,
  and `floorTakesFluid()`, furnace only) rather than guessing: a fluid where a box wants air
  draws red, and the orange floor slab is drawn only where a floor fluid is wanted. Test rigs
  build through `gametest/MultiblockRigs` (`buildBox`, `controllerPos`), one convention for
  every controller. **A click on an item, energy or fluid hatch opens the HATCH's OWN window**
  (`HatchMenu`, see "A hatch is a machine with its own window"; its controller line opens the
  controller's, and `MachineMenu.stillValid` allows `4 + controller.reach()` for a controller
  so a window opened from a far hatch does not close at once); a
  redstone hatch has a window of its own (`RedstoneHatchMenu`/`RedstoneHatchScreen`, six rows,
  one `HatchSignal`: CONTROL feeds the controller's `readPower()`; FORMED / WORKING / ENERGY /
  ITEMS / EFFICIENCY REPORT the controller as 0..15 through `HatchBlock.getSignal`, refreshed
  by `refreshSignals()` after every `serverTick`, `emit` notifying neighbours only on change).
  **A hatch never feeds its own box**: `signalAround` skips `HatchBlock` neighbours, or a
  reporting hatch beside the controller (or beside a CONTROL hatch) would latch it, the redstone
  lamp lesson again. `MultiblockControllerBlock.neighborChanged` reads `readPower()`, not the
  chassis' own. **"Loaded enough to look" is the STRUCTURE's box, not a square of `reach()`**
  (`areaLoaded(level, min, max)`, its four horizontal corners; checked on the box `locate` found
  and, for a standing structure, on its own): the array's reach is thirty-seven, and asking
  whether chunks two over were loaded before looking at a nine-block hexagon under its feet made
  every array gametest flaky. A `locate` that walks far (`TeslaArrayBlockEntity.floorStands`)
  guards its reads with `level.isLoaded` rather than dragging chunks in. **The hologram is worked out when it
  changes, never per frame** (`MultiblockPreviewRenderer.Picture`; Symo, 2026-09-08: "i have 30
  fps when the preview for max size is rendered ... yes you could jusst turn of the preview but i
  want it performant so you will have to make it performant"). The biggest array is eight thousand
  ghost blocks inside a box of fifty-seven thousand positions, and drawing that many block models
  sixty times a second is what cost the frames. Three caches, in the order they matter: the SHAPE
  (which positions the structure cares about and what it wants at each) is walked once per
  controller and size, so the air around a hexagonal deck -- most of that box -- is never looked
  at again; the world under it is re-read every `CHECK_INTERVAL` 10 ticks over those positions
  alone (~8k lookups, under a millisecond); and the ghosts are baked ONCE into a `VertexBuffer`
  (`bake`, the render type's own `format()` so the shader matches, positions relative to the box
  corner, drawn with `type.setupRenderState()` + `RenderSystem.getShader()`) and drawn in ONE
  call, rebuilt only when the set of missing blocks changes. Two things it shipped wrong and Symo
  saw in game: the event's `PoseStack` is a FRESH IDENTITY one, the camera lives in
  `event.getModelViewMatrix()`, and a `VertexBuffer` drawn against the pose rode the camera
  (`drawWithShader` wants what vanilla's `renderSectionLayer` passes: the model-view matrix
  translated by corner minus camera); and a clock started at `Long.MIN_VALUE` wraps when
  subtracted from game time, so "due now" read as "checked a moment ago" and nothing was ever
  read -- a sentinel is set to `now - CHECK_INTERVAL`, never to the edge of the type. A block placed shows up within half a
  second, which is what a chunk rebuild costs anyway. The green hatch frames are the one thing
  still drawn a box at a time: a standing structure's shell is cached per structure (`shellOf`,
  `Shell`) and `DRAW_RANGE` is 16 -- a hatch goes where the player can reach, and four thousand
  line boxes do not. Every buffer is closed when its preview goes (`forget`), or the GPU keeps
  them. **The read keeps a verdict per block state** (`Picture.seen/verdict`, `ownSeen/ownDown`):
  the geometry behind "is this right" and "does this come down" runs only where the block at a
  spot is another state, never eight thousand times a read; the red and amber boxes are baked
  like the ghosts (`bakeMarks`, `drawMarks`, rebuilt when the set changes); the hatch frames come
  from a list worked out when the camera is in another block (`Near`) over `DRAW_RANGE` 8,
  where a hatch is actually placed from (sixteen drew eight hundred boxes a frame on the deck).
  The storm slab is baked the same way (`TeslaStormRenderer.Slab`, re-baked every
  `SLAB_REBAKE` 5 ticks for the drift; per frame one draw call). Every renderer pushes a
  profiler section (`actualgenerators_multiblock_preview`, `_storm`, `_link_overlay`), so
  Shift+F3's pie under gameRenderer > level says what each costs; Symo's "fps hitches" report
  (2026-09-09) is what these are for.
  **A look walks the SHAPE, not the box** (`MultiblockControllerBlockEntity.Shape`, `shapeOf`:
  the non-FREE positions of the located box and their requirement, packed, kept until the box
  is another one; `find` and `markShell` iterate it): a standing array is looked at again for
  every hatch swapped into it, and walking the fifty-seven-thousand-position box for its eight
  thousand blocks was seven times the work on the server thread.
  `aLookAtAStandingArrayWalksItsShapeNotItsBox` logs the look and the walk behind `[perf]`.
  **Never polled**: `revalidate` is a flag checked in `serverTick`; set by
  `onLoad`, `shellChanged` (casing/hatch/controller placed or broken within reach, via the
  static per-level `LOADED` map, cleared on `LevelEvent.Unload`), `besideShellChanged`
  (unformed: a shell block's neighbour turned to air; formed: anything INSIDE the box changed,
  `Structure.isInside`, which is how a poured floor is re-read; a redstone clock on a casing
  matches neither and costs nothing) and `ChunkEvent.Load` for a chunk the box reaches into
  (`MultiblockEvents`). `validate` keeps its state while a chunk in reach is unloaded.
  **`FORMED` is on every shell block** (`MultiblockCasingBlock.FORMED`, the same property on
  hatches and the controller; `markShell` on attach and detach with
  `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE`, so no neighbour storm and the hatch BEs stay): formed
  casings and hatches wear `*_formed` textures (`ModBlockStateProvider.shell`), Symo's "actual
  multiblock texture that gets used when the multiblock is formed". **The preview's switch is
  client-only, its SIZE is the controller's** (`previewSize/setPreviewSize`, saved, synced as
  `MultiblockControllerMenu.DATA_PREVIEW`, stepped by `previewButton` ids from
  `BUTTON_PREVIEW_START`, set to the structure that forms so an unformed one previews what
  stood; Symo: "the preview values dont stick when i turn the preview on off or form / unform
  the multiblock"; `MultiblockPreview`, `MultiblockPreviewRenderer` on `AFTER_TRANSLUCENT_BLOCKS`,
  which takes the LINES buffer after the filled tiles: the shared `BufferSource` ends one render
  type's buffer when another is asked for, and a lines buffer taken first crashed the client with
  "Not building!"):
  the eye button and three W/H/D steppers in the controller's window
  (`AnnihilationFurnaceMenu.PREVIEW_BUTTON/stepper`, listed in `extraChrome()` so the layout
  test sees them) draw the box the controller would accept from where it stands, controller in
  the BOTTOM row of the front wall with the wall centred on it (`corner = at - right x
  width/2`): blue tiles where casing goes, orange slabs where the floor wants a fluid, red where
  something is in the way. Nothing reaches the server; the gametest rigs (`buildBox`,
  `controllerPos`) use the same convention, so a player who builds what the hologram shows
  builds what the tests build. Annihilation Furnace: FE per item = hardness x
  `energyPerHardness`, clamped to `minEnergyPerBlock`/`maxEnergyPerBlock`; only `BlockItem`s,
  hardness < 0 and the `annihilation_refused` block tag (shulker boxes) refused; consume-first,
  the lot's FE paid out evenly over `ticksPerOperation` (`payOut`, the last tick clears the
  remainder), a full buffer stalls rather than loses. **It runs on heat and pays by
  efficiency** (Symo: "the furnace should have an efficiency rating, which is based on the
  heating liquid used inside like our new fluid, and how many items are in the furnace"): the
  floor (y = min + 1) takes a heating fluid, `heatOf(FluidState)` = the
  `annihilation_heat/strong` fluid tag (Corium, `heatStrongPermille` 1000) or
  `annihilation_heat/weak` (lava, 400); `heatPermille` is the SOURCES on the floor averaged over
  `floorArea()` (flowing counts for forming, never for heat); `loadPermille(held)` is 1000 up to
  one batch held (`held()` = `inputItems().count()`) and falls in a straight line to
  `loadFloorPermille` (250) with every input hatch stuffed (`inputItems().capacity()`);
  `efficiencyPermille()` = heat x load / 1000 and
  scales what a lot PAYS (`pending = total x efficiency / 1000`, read in `commit()` before the
  extraction), never its duration -- a one-line switch if Symo wants the other. Zero heat:
  `commit()` refuses and nothing is consumed. **The floor is poured through the controller**
  (`AnnihilationFurnaceBlock.useItemOn`, formed only: a heating fluid in hand goes on to the
  first floor block without a source, an empty container takes the first source back; whole
  buckets only). "Without a source" and not "of air": Corium poured in the middle of a 3x3 floor
  runs over the whole of it in a few seconds, and until 2026-12-23 the second bucket was then told
  the floor is full with one of nine down (the acceptance judge again; gate
  `AnnihilationFurnaceTests.aFloorTheCoriumSpreadOverTakesTheBucketsItLacks`). A container that
  promises a bucket and moves none keeps its place in the hand (gate
  `AnnihilationFurnaceTests.aClickOnAFurnacesFloorNeverCostsAContainer`).
  The container is asked first whether a whole bucket goes through it in one click
  (`movesAClick`), then the world is asked and changed as the player (`AsPlayer`), then the
  container is worked for real by `FluidUtil` against the private `Bucketful`, one block of floor as
  a tank; the other way round one container of a stack is lost when the world says no.
  **`FluidUtil`'s own trial is no such question: it calls ANY amount moved a success.** For a day
  the furnace asked that, and Mekanism's Gauge Dropper, which takes 250 mB a click, emptied the
  floor and stayed empty (found by the acceptance judge on 2026-12-23, never merged; gates
  `AnnihilationFurnaceTests.aContainerThatMovesNoWholeBucketLeavesAFurnacesFloorAsItWas` and,
  `-Pcompat` only, `MekanismChemicalTests.aGaugeDropperLeavesTheLavaOnAFurnacesFloor`). Until
  2026-12-23 nobody asked: a stranger's bucket took the floor out of a claim that lets everyone
  use its blocks. The neighbours are told, so the casing's `besideShellChanged` re-reads the heat.
  Corium placed on the floor
  stays; it does not cool. Rigs: 3x7x3 is batch 5 over one floor block, 5x7x5 is 45 over nine.
- **The preview is ghost blocks** (`MultiblockPreviewRenderer.ghost`: the block's own baked model
  through `Sheets.translucentCullBlockSheet()` behind a `Ghost` vertex consumer that fixes the
  alpha the block renderer hard-codes; Symo: "render the actual block the player needs to
  build"), red THROUGH WALLS on what is in the way (`ModRenderTypes.FILLED_SEE_THROUGH`,
  `addChainedFilledBoxVertices`, ended with the depth test off by hand; Symo: "the wrong blocks
  should render through walls"), orange on a floor that wants a fluid, and with a hatch in
  either hand a green frame on every SHELL spot of every preview and of every formed structure
  the client knows (`MultiblockControllerBlockEntity.clientControllers()`, registered on load
  like the pads; the structure rides the update tag). The gold frames on every shell spot were
  "confusing ass hell" and are gone. Buffers: ghosts and tiles first, the lines buffer after
  them, the see-through fill last (see "Not building!").
