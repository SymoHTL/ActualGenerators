# Multiblocks: rounds two to six (2026-09-06)

Symo's multiblock requests rounds two to five (preview, 3x7x3 furnace, Corium, hatch windows, efficiency; the tap as a multiblock, fluid hatch, tank click-to-fill, Thermal Probe; the tap as a flat plate with a 3x3 cap of Geothermal Casing, guide scenes) built 2026-09-06; round six's fourth take accepted in game 2026-09-06, earlier rounds seen in game with it; calls made without asking. Symo's asks and picks as built, verbatim where it matters; where it lives in code is in `.claude/rules/multiblocks.md`.

Round two, built 2026-09-06 from Symo's verbatim request: "i want really good multiblocks, so we
either need a visualization tool or the core multiblock itself needs a preview button, also i
think the furnance should be 3x3x7 minimum where 7 is the height ... we should add a new fluid
that is like super hot which the player can get as a byproduct from the geothermal generator in
small amounts, this liquid will then have to be placed on the lowest part in the furnance / also
we need an actual multiblock texture that gets used when the multiblock is formed, the redstone
and item ports should also have a simple GUI, for the redstone it should have different modes
that report different things, like mekanism / also the furnance should have an efficiency
rating, which is based on the heating liquid used inside like our new fluid, and how many items
are in the furnance, since having to much items would slow it down". The fluid was named
**Corium** (Symo picked it from a list). Round two was run once in the client, log clean.

Round three, same day, verbatim: "i think the corium production is buggy it make 1mb and then
never more, also the geothermal thingy should be a multiblock, also the UI need to be able to
fill any container, also just clicking the UI bar with a bucket or container should fill it, we
need this kind of QOL," + "also an item where the player can read the geothermal heat of a junk
before would be nice too". Built: the bug (FluidTank.fill reads the capacity field), the tap as
a box controller with a Fluid Hatch, click-the-tank-with-a-container on every machine window,
the Thermal Probe.

Round four, same day, verbatim: "GeothermalTapBlock should be like a flat multiblock, like 5x5
then 3x3 ontop, the controller has to be in the top 3x3 on a face, and below the top 3x3,
instead of machine casing there is like ssome other special casing for the geothermal thingy,
we also need better previews in the guideme". Built: the tap as a plate of **Geothermal Casing**
(odd, 5 to config max 15 on a side) with a 3x3 Machine Casing cap centred on top and the tap in
the middle of a cap side (the one exception to "every multiblock heart/brain block needs to be on the
bottommost middle" of 2026-12-23: "it would otherwisse always be in its own way when resizing",
2026-12-24); the framework grew shape hooks (`requirementAt`, `locate`, `bounds`,
`specialCasing`, `sizeStep`, `previewLabel`) so the finder, hologram, guide scenes and rigs
share one answer; the guide got GuideME `<GameScene>` scenes from datagen'd SNBT
(`ModGuideStructureProvider`). Run once in the client 2026-09-06: the preview crashed it (lines
buffer taken before the filled tiles), then Symo reported the tank readout, the corium price,
preview sizes not sticking, small pockets and single-chunk draw; all fixed the same day (round
five), NOT yet run in a client since.

Decisions I made without asking, to raise if he objects:
- Efficiency scales what a lot PAYS, not how long it takes ("would slow it down" could mean
  duration). One-line switch in `AnnihilationFurnaceBlockEntity.commit()`.
- Corium on the floor never cools or is consumed; a bucket per floor block, once.
- Item, energy and fluid hatches open the CONTROLLER's window rather than a window of their own.
- Preview is a client-side hologram of translucent tiles, not a textured ghost model; teal tiles
  for the machine's own casing.
- Corium = 1 mB per 100,000 FE the tap makes (config; Symo's number, was 1000 and "too easy");
  a 3x7x3 furnace needs one bucket, a 7x15x7 twenty-five.
- The tap's rating is 20 FE/t per plate block by default (5x5 = 500, 15x15 = 4500), tank 8000 mB
  and buffer 40k per plate block, depth measured at the PLATE, so a plate on bedrock is the
  intended build; the tap's height is fixed at two; hatches go in the cap only; the plate must
  be odd so the cap is centred (an even config max rounds down).
- Geothermal Casing recipe: four from copper ingots and Machine Casing round a magma block.
- The guide scenes show the smallest formed structure with one hatch of each kind it takes,
  isometric camera yaw 225 pitch 30, interactive.
- The probe reads the chunk the player STANDS in, on the action bar; no range, no block target.
- Pockets 500M..2B FE (were 20M..80M; Symo: "greatly increased", the numbers are mine), regen
  50 FE/t (was 2). A plate across several chunks draws an even share from each pocket, then the
  shortfall from whichever has heat (his ask: "tap all 4 chunks"); the gauge sums them.
- The preview size lives on the controller (saved, synced, a menu button per step) and is set to
  whatever forms, so unforming previews the plate that stood; the on/off switch stays client-side.
- Round six (2026-09-06 evening, verbatim: "we currently dont have a way for the multiblocks to
  pull or push items/fluid/energy in/out, also the textures on a formed multiblock should be
  connected and form a somewhat realistic look for the individual machine, the current preview
  feature is nice but i would like it to render the actual block the player needs to build, and
  for the hatches the places they can be placed should be highlighted, and wrong blocks should be
  marked red, also i noticed some blocks have side configs for capabilities they dont even
  support, like the surge bank, also the surge bank itself should default to autoinput and
  autooutput"). Calls made: a hatch has THREE states cycled by an empty-hand crouch-click (open /
  pull / push), no hatch window, plain click still the controller's; the connected look is a
  custom baked model reading neighbours' FORMED (two touching structures merge visually); ghosts
  at alpha 150/255 with a gold frame on EVERY shell position, built or not; pockets, corium and
  the bank's auto flags as above.
- Symo's verdict on that build (same evening, verbatim): "the pull push mechanic is awful wtf
  are you thinking, preview: the wrong blocks should render through walls, the gold outline for
  the hatches is just confusing ass hell, when i have a hatch in my hand there should be a green
  outline where i could place it, even if there is already another multiblock block there, the
  connected textures look nice but the hatches should also be included in the connected texture,
  they should feel connected, for the geothermal fissue the geothermal casing should be connected
  radially not in a line since that looks different depending on the angle you are looking it, it
  should be radial like a copper spule". Take two: hatch panel (mode + IN/OUT) in the controller's
  window opened from the hatch; red through walls; gold gone, green frames with a hatch in hand
  and the hatch swaps into a casing; hatches in the connected model with their own centre; the
  plate a coil (COIL block state set by the tap). Untested in game; the corner rotation table in
  `ModBlockStateProvider.coil` is a guess to check in game.

**Why:** the requests bundled many features and Symo was away; these are the cheapest readings
that satisfy the words, and each is a one-line or config change if he wanted the other.

**How to apply:** when he reports back from the client, expect feedback on these first. Client-
only parts nobody has seen from rounds three and four: the tap window's preview row (steps by
two) swapping for the ramp bar once formed, the plate hologram, the Geothermal Casing and fluid
hatch textures, the guide scenes (the `<GameScene>` markup was checked against the GuideME jar's
strings, never rendered), the tank tooltip and cursor click, the probe texture. See
CLAUDE.md ("Run the client and do the thing before calling it done") before offering to run it.
