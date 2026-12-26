---
name: corium-and-geothermal-tap
description: "Corium the fluid, the tap as a plate controller over per-chunk heat pockets, brine (once corium) collection into fluid output hatches, and tanks as framework"
metadata:
  type: project
---

# Corium and the Geothermal Fissure Tap

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

- **Corium and the Geothermal Fissure Tap** (`ModFluids`, `generator/GeothermalTapBlockEntity`,
  `HeatPockets`; Symo: "a new fluid that is like super hot which the player can get as a
  byproduct from the geothermal generator in small amounts"). Corium is a `BaseFlowingFluid` in
  `minecraft:lava` (burns, glows, lava's rules everywhere) that never makes new sources
  (`canConvertToSource(false)`), with a `LiquidBlock` (`CORIUM`, skipped by the pickaxe tag
  loop, particle-only model) and a plain `BucketItem` (NeoForge gives every exact `BucketItem`
  the fluid item capability itself; the bucket model is `neoforge:item/bucket` through
  `DynamicFluidContainerModelBuilder`). Since 2026-12-09 the tap brings up **Thermal Brine**
  and Corium is the Chemical Reactor's, out of the Thermal Sludge the Refinery leaves of the
  brine, four buckets of brine to one (Symo's call 5 a, `knowledge/refinery-and-reactor.md`); the
  bucket's exemption in `everythingTheModAddsCanBeMade` went when the walk learned fluids. Registration order is
  FLUID before BLOCK, so `new LiquidBlock(ModFluids.CORIUM.get(), props)` inside the block
  supplier is safe; `ModFluids.register` runs first in the mod ctor. **The tap is a multiblock
  controller** (Symo: "the geothermal thingy should be a multiblock", then "like a flat
  multiblock, like 5x5 then 3x3 ontop"; `GeothermalTapBlock extends MultiblockControllerBlock`,
  plate 5..`GEOTHERMAL_MAX_SIZE` on a side, odd, height 2, the controller in the middle of a
  side of the cap, the one controller that is not in the lowest course): a passive generator (warm-up ramp,
  no upgrades, no tier) rated `ratingAtFullDepth(plates())` x `depthFactor(y,
  minBuildHeight)`, where the rating at full depth is `energyPerTickAt15x15` (67,500) x
  (plates / 225) squared (Symo, 2026-12-15: "way to strong for early game, it needs to scale
  better"; 833 at 5x5, 3,201 at 7x7, 8,748 at 9x9; `design/energy-tiers.md`; before that
  `energyPerTick` 300 a plate block, 7,500 at 5x5, now defined and unread) (full within `fullDepth` of the floor, nothing at `reach`, y = the PLATE
  `structure().min().getY()`, so a plate on bedrock earns the rating), nothing at all unformed;
  `maxBatch()` = plates so the buffer, hatch rate and tank follow the plate through
  `workFactor()`. Hatches go in the cap. Paid out of the pockets of EVERY chunk the plate lies
  in (`tappedChunks`, up to four, cached per structure; a tick draws the rating or the buffer's
  room, whichever is less (`drawFor`; before 2026-12-11 the tick that filled the buffer threw the
  rest of its draw away, gate `aTapDrawsNoMoreThanItsBufferHasRoomFor`), and `drawShared` takes an
  even share from each and then the shortfall from whichever has it, so a dry chunk costs only its share; the
  gauge sums them; Symo: "when the fissure is placed in like 4 chunks (cross intersection) it
  should be able to tap all 4 chunks"): `HeatPockets` is one `SavedData` per level, a
  pocket rolled once per chunk from the seed (`pocketChancePercent`, `pocketMinEnergy..
  pocketMaxEnergy`), drawn by `draw`, regrown lazily from the elapsed ticks at
  `pocketRegenPerTick` -- nothing ticks, a chunk nobody taps costs nothing, and a chunk with no
  pocket makes NOTHING (relocate). The **Thermal Probe** (`ThermalProbeItem`, `use()`, action
  bar) reads a chunk's pocket before anything is built; Symo: "an item where the player can
  read the geothermal heat of a junk before". Every FE made adds to a fee and every
  `energyPerBrineMillibucket` of it is a millibucket of Thermal Brine in the fluid OUTPUT
  hatches' tanks (`collectBrine` fills `outputTanks()`; until 2026-12-09 it was Corium, through
  `energyPerCoriumMillibucket`; the tap has had no tank of its own since the
  hatch windows of 2026-09-11, and its window shows none). A hatch's tank overrides `fill` to
  `setCapacity` first, because `FluidTank.fill` reads the FIELD and an overridden
  `getCapacity()` alone shipped a tank that took one millibucket and never another (Symo's "it
  make 1mb and then never more"); a window's tank draws from the SYNCED amount
  (`HatchMenu.tankFluid`), never the client BE's copy, which is refreshed on chunk load and
  hardly ever after and "reports wrong values". Corium is dear: the setting was 100k FE a
  millibucket of Corium (Symo: "make it like 100 000 FE per mb", a big plate makes it too easy)
  and is 100k a millibucket of brine now, so a millibucket of Corium is 400k FE of tap work; full hatch
  tanks stop collecting; energy hatches hand the buffer out OUTPUT-only. **Tanks are
  framework**: `MachineBlockEntity.fluidTank()`
  (null for the many without one) is gated per face by `fluidsForSide(side)` through
  `SidedFluidHandler` and exposed as `Capabilities.FluidHandler.BLOCK` for every machine type;
  `MachineBlock.useItemOn` lets a bucket fill or empty the tank BEFORE the window opens and
  falls through to the window when nothing moved; a menu says `hasTank()`, `tankCapacity()`
  and `tankFluid()` (the hatch builds the stack from the synced amount, never from the client's
  stale BE copy) and `MachineScreen.renderTank` draws it at `MachineLayout.TANK_FILL` beside
  the gauge with the fluid's own sprite (`Chrome.drawFluidColumn`), tooltip and all. **A
  container on the cursor clicked on the tank fills or empties it** (Symo: "the UI need to be
  able to fill any container, also just clicking the UI bar with a bucket or container should
  fill it"): `MachineMenu.BUTTON_TANK` -> `moveFluidThroughCursor`, `FluidUtil.
  tryFillContainerAndStow` then `tryEmptyContainerAndStow` with a `PlayerMainInvWrapper` so a
  stack of buckets fills one into the inventory; the carried stack is replaced by the server's
  answer. A gametest that closes a window with something on the cursor must `setCarried(EMPTY)`
  first: `removed()` hands the cursor back through the connection the mock player lacks.
  `MachineMenu.extraChrome()` is where a window lists the boxes it draws beyond the shared
  chrome; the layout test adds it and `tank()`. Gametests: `GeothermalTapTests` set the chunk's
  pocket outright (`HeatPockets.set`), build boxes through `MultiblockRigs` and use a far-off
  `ChunkPos` for the pocket arithmetic, since every test shares the one server; the bucket test
  loads two and a half buckets into the tank through `saveWithoutMetadata`/`loadWithComponents`
  rather than waiting an hour of warm-up.

## What Corium does to what stands in it (2026-12-17)

Symo: "can we make corium do like 10x the damage lava does? (still fire damange no fire
spreading and no lava x water behaviour jsut damange)". Reading the game first showed it did
NO damage at all: `Entity.isInLava()` asks for NeoForge's lava fluid TYPE, and Corium is in
the `minecraft:lava` tag but is a type of its own, so `lavaHurt` never ran for it. Nothing had
tested it; a pig in a pit would have.

- `generator/CoriumBlock` (the fluid's `LiquidBlock`), `entityInside`: an entity in the
  fluid that is not fire-immune is set alight for fifteen seconds and hurt `corium.damagePerHit` (40, lava 4) with
  lava's own damage source, so Fire Resistance and fire-immune mobs take nothing, armour and
  Fire Protection count as they do for lava, and the hits come at lava's pace (the game's
  half second between hurts). A dropped item burns as it does in lava and a netherite one does not (an item
  entity of a fire-resistant item is fire-immune), since 2026-12-19: until then items were
  spared, the agent's reading of "jsut damange", and a Corium floor under a mob farm killed
  ten times as fast as lava and kept every drop (Symo, 2026-12-18: "is extremely OP now for
  mob farming, i sadly think it has to burn items"). Read, not seen: what a broken controller
  spills beside the Annihilation Furnace's Corium floor can now burn.
- It lights nothing: `LavaFluid` is what sets fire on a random tick, and Corium is a
  `BaseFlowingFluid`, which asks for no random tick. It meets no water: obsidian and
  cobblestone are NeoForge fluid interactions registered for the lava TYPE.
- Cost: `entityInside` is called by the game for an entity whose box touches the block, so
  nothing ticks and nothing scans; a call is two checks and a hurt.
- Gates: `CoriumTests.coriumBurnsWhatStandsInItTenTimesAsHardAsLava` (a pig in Corium, one in
  lava, one in Corium under Fire Resistance, cobblestone and a netherite ingot dropped into
  each; seen red with items spared: "cobblestone dropped into Corium is still there after two
  seconds") and
  `coriumLightsNothingAndDoesNotMeetWater` (planks round each source and 400 random ticks,
  water beside each; lava is the control in both halves, so a rig that could not see fire or
  obsidian is red too). Seen red: the damage switched off gives "not both hurt yet: the pig in
  Corium has lost 0.0, the pig in lava 80.0"; lava in Corium's place gives "fires Corium lit
  over its planks in 400 random ticks to be 0, but was 8" and "a Corium source with water set
  beside it became Block{minecraft:obsidian}". The rig's own two faults (a pit with no floor,
  fire counted while its planks were cleared) are in `gametest-traps.md`.
