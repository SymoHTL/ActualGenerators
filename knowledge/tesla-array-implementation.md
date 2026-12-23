---
name: tesla-array-implementation
description: "TeslaShape, sizes and rating, every rod on the deck (the size 5 that could not form), the storm that delivered 7 % past its hatch, the End bill, cloud seeding, the local storm cell and its renderer; Symo's picks are design/tesla-array.md"
metadata:
  type: project
---

# The Tesla Array as built

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

- **The Tesla Array is the third shape: one huge coil on a hexagonal deck** (`generator/
  TeslaShape` + `TeslaArrayBlock*`, Symo 2026-09-08: "1 big tesla coil in the middle, gets wider
  and higher ... it should only have 1 size slider and that is just size/scale ... and then there
  will also be added like 6 around it in a hexagon", the sixteen 1x1 posts of the first shape
  being "weird"). **`TeslaShape` is the whole geometry and everything else asks it**: the mockup
  (`art/mockups/generate_tesla_shapes.py`), the finder, the hologram, the guide scene
  (`ModGuideStructureProvider.array`) and the test rig (`MultiblockRigs.buildArray`) all draw from
  one function, so a player who builds what the hologram shows builds what the tests build.
  One slider, five stops (`sliders()` = WIDTH alone, `sliderMin`/`sliderMax` 1..5 -- a range of
  its own, because `minSize`/`maxSize` stay in BLOCKS for `reach()`), each its own width so a
  formed array reads its size back off its floor (`sizeAcross`). The floor is a flat-top hexagon
  of `POLYMER_DECKING` (SHELL, hence `shellCasing()`; Symo: "the whole bottom layer should be that
  ... electrically insulated ... currently uncraftable", so it is exempt in `CraftingTests` and
  **the array cannot be built in survival until there is a plastic to press it from**). On it
  stand RODS: square-cut towers with their corners cut off (`rodCells`, x^2+z^2 <= (side/2-0.2)^2;
  Symo: "the coils themself need to have like their corners cut to more assemble a circular rod"),
  `TESLA_COIL` round the outside and copper up the middle (`isShell` per cell; Symo: "only the
  outside should be the coil blocks, inside it should be like copper blocks"), ringed with
  `CAPACITANCE_CAGE` at the top. The core takes `ModTags.Blocks.TESLA_CORE`, all eight copper
  blocks weathered and waxed, through the new `specialAccepts(min, max, pos, state)` hook -- an
  array that went green with age and came apart would be a bug. The middle rod stands on a plinth
  two blocks wider and a third as tall, laid first and overwritten, and **its winding counts as
  the rod's** so the per-rod sky check covers it. Size 1 is that rod alone; from size 2 six
  satellites at the hexagon's corners, two thirds the height.
  **Every rod stands on the deck** -- gate `TeslaArrayTests.
  everyRodStandsOnTheDeckAndTheShapeIsItsOwnMirrorImage` (every stop, no world: each rod column
  has decking under it and the shape is its own mirror image east-west and north-south). The
  six corners are laid by halves and mirrors, never by an angle: `(ring, 0)`, `(ring / 2,
  rise)` and their mirrors, the half of an odd ring cut toward the middle. Rounded from a cosine,
  half of an odd ring landed a block further out on three corners than on the fourth; at sizes 4
  and 5 one diagonal satellite was a block off its mirror image, and at size 5 three coil
  columns stood past the edge of the deck, in the air. Whatever lays an array from its floor up
  never laid them, so **the largest array could not form**, and nothing knew: no test had built
  above size 2 until the bench world's station built size 5 (2026-12-08, "stands minecraft:air
  where the shape wants special"). Seen red on the old arithmetic ("size 5: 3 rod columns with
  no decking under them"). The deck, the box, the block counts and the coil count did not
  change; three satellites at each of sizes 4 and 5 moved one block inward, so an array of
  those sizes built to the old hologram unforms until those three are moved. A call made
  without asking, `design/tesla-array.md`.
  Rating = coil with sky x `energyPerCoil` (1,000) x weather, so only the WINDING is
  paid for and a wider rod earns its circumference: 56k / 512k / 960k / 2.56M / 3.4M FE/t at the
  five sizes, x20 in a storm. **Height buys nothing** (`altitudeFactor` and its two config values
  are gone, Symo 2026-09-08: "we should remove the height efficiency thingy"): a rating that was
  mostly altitude meant the array was only worth building on a mountain or up a pillar of
  scaffolding, and neither is a design. Weather is rain 2x / storm 20x -- a storm is what the array is for and seeding is
  how it gets one -- and a rod with anything not replaceable over it counts for nothing, all of
  it (`skyClear` walks from the rod's top to the MOTION_BLOCKING heightmap, one lookup per rod,
  seven at the most, re-read on GAME TIME rather than ticks of work: an idle array backs off to
  the idle interval and the sky still moves). No upgrades, no tier; `maxBatch()` = coils, so
  buffer and hatch rate follow the size.
  **The buffer holds one second of a storm** (`capacityPerCoil` 400k against 1,000 x 20 a
  coil, at every size: 22.4M FE at size 1, 204.8M at size 2, 1,363.2M at size 5, under the int
  line, so another mod reads it to the FE). Until 2026-12-09 it was 25k, four fifths of ONE
  storm tick, and for three months "x20 in a storm" was a figure worked out, never measured.
  Measured on 2026-12-08 (`EnergyBalanceTests.teslaArrayStormRate`, a size 2 under its own
  seeded storm): the array MADE its 10,240,000 FE/t, and 737,195 FE/t of it, 7 %, arrived past
  its energy output hatch: the hatch pushed every tenth tick, the buffer was full after two,
  `tickWork` stops on a full buffer and the machine backed off for twenty ticks. A storm was
  worth 1.4 times a clear sky to anyone who let the hatch do the pushing. Three things answer
  it, the first two the framework's and both in `energy-and-balance.md`: a machine whose
  buffer cannot take another tick like the last gets its pass now
  (`MachineBlockEntity.hurryTransferIfBufferIsTight`); room made in a full buffer wakes the
  machine that stopped on it (`onBufferHasRoom`); and the buffer itself grew, on Symo's "3
  also raise the buffer" (the number and the two not taken: `design/tesla-array.md`). What
  the buffer still decides: something that comes for the power less often than every tick (a
  pad with a Delay) gets one buffer a visit at the most, a second of storm, and an energy
  hatch's grade lends 16M to 8,192M FE on top.
  Blocks: 120 / 1,024 / 2,004 / 5,720 / 8,306, of which
  5..215 are cages -- **the End-tier bill is therefore on the CONTROLLER** (one nether star and
  one bottle of dragon's breath, once), never per cage, and coils and cages are bulk recipes.
  **Cloud seeding is the endgame lever** (Symo: "it's like cloudseeding ... needs a huge amount of
  water ... big cooldown so the player doesnt damage the climate", plus "activate permanently when
  its ready or with a redstone signal"): water in its fluid INPUT hatches (`inputTanks()`; a
  plain hatch holds eight buckets, so a seeding wants a graded one or several), `stormSeedWater` 64
  buckets and `stormSeedEnergy` 10M FE out of the buffer -- which must stay under the buffer of the
  smallest array allowed to seed (`stormSeedSize` 2: 512 coils x `capacityPerCoil` 400k) or
  nothing can ever fire -- then a `stormSeedCooldownTicks` 48k hold-off. The hold-off rides on the
  controller's item (`ModDataComponents.NEXT_SEED`, the game time it may seed again, copied by its
  loot table and read back on placing, never more than one cooldown ahead): until 2026-12-12 a
  controller broken and placed back was a new block entity, and a rebuild after every storm kept
  the array at x20 all the time instead of half (gate
  `TeslaArrayTests.aControllerBrokenAndPlacedBackSeedsNoSooner`). `SeedMode` OFF / WHEN_READY /
  WITH_SIGNAL (a rising edge of `isPowered()`) beside the bolt button.
  **The seeded storm is the array's OWN CELL, never the world's weather** (Symo: "99% of players
  dont want to have a storm that often ... make the storm local to the field + like 2 chunks"):
  `stormUntil` on the controller, saved and on the update tag, `stormRadius()` = field +
  `stormRadiusChunks` 2, `stormTicks` 24k against the 48k cooldown so a seeded field is at x20
  half the time. `weatherFactor()` takes the cell OR a natural world storm. Everything seen of it
  is `client/TeslaStormRenderer` (`AFTER_WEATHER`, after vanilla's own cloud layer and rain --
  the slab writes no depth (`COLOR_WRITE`), so drawn any earlier the world's clouds paint straight
  over a cell a hundred blocks below them, which Symo saw; `ModRenderTypes.CLOUD`, one batch):
  a tiled cloud slab with a soft rim and a walled edge, rain streaks round the camera while it
  stands inside, and bolts onto the cages. **Vanilla's `LightningBolt` is not usable for a local
  storm**: its thunder plays at volume 10000 and the entity is tracked ~256 blocks, so the whole
  server would hear and see it -- the bolts are drawn and sounded here instead, rolled from game
  time and the array's position (`boltAge`/`boltSeed`/`hash`), so they cost no state and no
  packet. A bolt is a bright core
  (`BOLT_WIDTH` 0.55) under a halo three times as wide, ten segments wandering `BOLT_WANDER` 3.2
  off the line, and `BOLT_FORKS` 3 branches out and down that fade -- Symo's "make the fake
  lightning bigger"; the first take was a twelve-centimetre scratch. Three `ClientConfig` switches (`STORM_CLOUD/RAIN/BOLTS`).
  **`Level.isThundering()` is the INTERPOLATED thunder level and climbs over ~100 ticks**, so the
  guard, `weatherFactor()` and the tests all read `level.getLevelData().isThundering()`, the
  world's own flag: a seeding pays on the tick the storm lands, not a hundred ticks later.
  Gametests need `@GameTest(skyAccess = true)`, or the gametest box's barrier ceiling roofs every
  tower; the two seeding paths live in ONE test because the weather is global and tests run at once.
