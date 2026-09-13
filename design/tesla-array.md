# Tesla Array: Symo's picks (2026-09-07 to 09-08)

Symo's picks for the Tesla Array: the 2026-09-07 tower field (coil look, cloud seeding, End bill), the 2026-09-08 rebuild into one huge coil on a hexagonal deck with one size slider, and the same evening's four asks after it worked in game (no altitude, S2 rod and P3 decking textures, storm drawn after the weather, bigger bolts). Symo's asks and picks as built, verbatim where it matters; where it lives in code is in CLAUDE.md.

Built 2026-09-07, untested in game (Symo said not to start the client). Design note plus three
candidate sheets went first, per `knowledge/design-before-build.md`; the sheets are
`art/mockups/candidates/tesla_coil.png`, `tesla_toroid.png`, `tesla_array.png`, and the finished
look is `tesla_array_built.png`.

His picks, in his words where it matters:
- **Spacing**: a tower on every fourth block. The denser option read as a hedge in the render.
  (Dead — see the rebuild below. The look picks survived it; the layout did not.)
- **Coil**: the winding (copper turns round a steel core). **Top load**: the cage, not the ring,
  sphere or plate.
- **Cloud seeding**: "summons its own storms, button in the UI (its like cloudseeding) and it
  also needs a huge amount of water, it has also a big cooldonw so the player doesnt damage the
  climate of his world :), it should however also be able to activate permanentaly when its
  ready or with a redstone signal".
- **The End-tier gate**: "netherstar for the tip, echo shard for the coils and also dragons
  breath for the tip". Taken literally per block at first; now on the CONTROLLER (see below).

Calls I made without asking: altitude worth nothing at sea level and everything at y 192 (he
removed it the day the array worked, see below), and a size 2 array before it may seed at all
(still in, server config).

**Balance and the local storm, 2026-09-07 (later the same day).** FE per tower went 200 to 40,000
and the storm multiplier 4x to 20x on his ask ("make the tesla thigny way stronger when the
weather is lightning"); rain went to 2x so the ladder reads 1 / 2 / 20. Then: "i am 99% sure 99%
of players dont want to have a storm that often, could we make the storm like local to the field
+ like 2 chunks? maybe render it custom? without costing basically any performance". So a seeding
no longer touches world weather at all -- the array holds its own cell (`stormUntil`,
`stormRadiusChunks` 2) and the whole storm is drawn client-side in `TeslaStormRenderer`. His picks
from `art/mockups/candidates/tesla_storm.png`: look **A**, the weather cell (cloud slab with a
soft rim, rain inside it, bolts onto the cages) over the arcs-only and drawn-edge options; the
cell lasts **24,000 ticks against the 48,000 cooldown**, so a seeded field is at 20x half the
time; and, when told vanilla's `LightningBolt` leaks its thunder (volume 10000) and flash (~256
blocks tracking) far past the cell, he took **our own drawn bolt** over the free one. He asked
what strikes cost before choosing -- answer the cost question with numbers, he decides on them.

**The rebuild, 2026-09-08.** The field of sixteen 1x1 posts was the thing he disliked on sight:
"the structure kinda looks weird because there are like 16 1x1 pillars, i think we should switch
the whole multiblock a bit around, 1 big tesla coil in the middle, gets wider and higher, i think
generally for the tesla multiblock it should only have 1 size slider and that is just size/scale
... and then there will also be added like 6 around it in a hexagon or smth, make multiple designs
which i can also preview the different sizes then i pick one". Four designs went as an isometric
voxel sheet; he picked **D** with three changes: "the ones on the side are not in the default
(minimum setup)", "the coils themself need to have like their corners cut to more assemble a
circular rod", five sizes, and the floor called **Polymer Decking**. Then, seeing the render:
"i think only the outside should be the coil blocks, inside it should be like copper blocks or
smth, or maybe oxidized copper". Also from the same message: clouds 20-30 blocks higher
(`CLOUD_GAP` 8 to 32) and the whole bottom layer a new insulating block, "currently uncraftable".

He built the biggest size in game on 2026-09-08 ("works now"). Consequences he has not commented
on, worth raising if he does not mention them:
- **Polymer Decking has no recipe, so the array cannot be built in survival at all** until there
  is a plastic to press it from. His explicit call; it is exempt in `CraftingTests` by name.
- Cage counts went 5..215 per array, so **the nether star and dragon's breath moved to the
  controller** (once) and cages became a bulk recipe. He wrote the old bill per cage.
- Sizes are 120 / 1,024 / 2,004 / 5,720 / 8,306 blocks and 56k / 512k / 960k / 2.56M / 3.4M FE/t
  (x20 in a seeded storm). Size 5 is 3.4x the old maximum for forty times the blocks.

**2026-09-08, after "works now".** Getting there took a Build button whose id clashed with the seed
button (`knowledge/read-the-constants-first.md`) and a preview that had to be baked into one vertex buffer
before size 5 ran at more than 30 fps ("preview working good fps"). Then four asks in one message,
all built, **none yet seen in game**:
- **Build from bottom to top**: the controller lays whole courses from the ground up (the wanted
  list sorted by height, popped from its end); `assertLaidFromTheGround` in
  `AnnihilationFurnaceTests` guards it.
- **"we should remove the height efficiency thingy"**: `altitudeFactor` and the two height config
  values are gone; the rating is coils with sky x `energyPerCoil` x weather, and the window's
  readout is two lines.
- **"vanilla clouds render 'over' our custom ones"**: `TeslaStormRenderer` moved to
  `AFTER_WEATHER`. The slab writes no depth, so anything drawn before vanilla's cloud layer is
  painted over by it.
- **"make the fake lightning bigger"**: a bright core 0.55 wide under a halo three times as wide,
  ten segments wandering 3.2, three forks. The first take was a scratch.
- **New connected textures**, picked off candidate sheets: the rod is **C at lean S2** (two thick
  copper strands leaning eight pixels a block, the gap between them, so one texture tiles both
  ways; S2v with a four-pixel lean would need two faces by course and stays on the sheet), the
  decking is **P3 "with less full boxes"** (a flat plate plus seam / bolts / outlined panel /
  earth-point detail tiles, picked per block like the casing's; his ask was "smth like
  casing_F_random_details.png"). `art/mockups/generate_tesla_textures.py` writes them. What
  failed on the way: the first coil candidates read as brickwork, a striped plate read as
  corrugated iron at deck scale, and C's strands stepped at the seams while the lean was not a
  multiple of the strand gap. He reads a sheet at wall scale, so lay it at 3-4x AND 1x.

Related: `design/multiblock-rounds.md` for the framework the array's shape hooks into,
`knowledge/design-before-build.md` for why the sheet goes first, `knowledge/read-the-constants-first.md` for the
button hunt.
