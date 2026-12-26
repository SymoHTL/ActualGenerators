---
name: pack-compat-run
description: "The gametests among the pack's real mods (`runGameTestServer -Pcompat`): what CompatTests covers (an AE2 pattern provider pushing into a pad among it and a whole AE2 crafting job through pads and a crusher, FTB Chunks claims, a dank in its dock), how to read the [compat] table, what the pack's tags and recipes do with our materials, what another mod's block needs before a test can talk to it, the Dank dock that changes its inventory without telling the capability system, the Ender IO capacitor bank that crashes the server on a chunk unload, and what the run does NOT cover"
metadata:
  type: project
---

# The compat run: the pads against the pack's own jars

LIVING: when `CompatTests` or `compat_mods` changes, this file changes in the same commit.
The first half of the story (stand-ins, no other mod loaded) is `pads-and-foreign-inventories.md`.

`./gradlew runGameTestServer -Pcompat` puts the mods named in `compat_mods` (gradle.properties,
Modrinth `slug:version`, at the versions FTB Continuum 2 1.2.0 ships since 2026-12-20, the
day Symo named that pack as the one he plays; Infinity Legacy II 4.3's from 2026-12-12 and
ATM10 8.7's before that; "FTB Continuum 2" below) on the run as `localRuntime`, never on
the compile classpath, and sets the system property that registers `gametest/CompatTests`. The
class has no `@GameTestHolder`: a plain run does not carry it, and where it is registered
`everyModOfThePackIsInTheRoom` fails for every expected mod that is missing. Its game directory
is `run/gametest-compat`; `./gradlew runClient -Pcompat` is a dev client with the same mods in
`run/compat-client`. Nothing in `CompatTests` is compiled against another mod: a block is
fetched by registry id, placed by a player's click and spoken to through the capabilities a
pad uses.

In the run today, from Modrinth (`compat_mods`): Sophisticated Storage, Functional Storage,
Industrial Foregoing, AE2, Refined Storage, Mekanism, Applied Mekanistics (since 2026-12-26, for
chemicals in an ME system), Create, Powah, Ender IO, Immersive
Engineering, Modern Industrialization, RFTools Power, Pipez, Logistics Network. From
CurseForge through cursemaven (`compat_curse_mods`, `curse.maven:<slug>-<project id>:<file
id>`, since 2026-12-12), the pack's mods that are not on Modrinth and two that are: FTB Chunks
(with FTB Library, FTB Teams and Architectury), Flux Networks, Dank Storage, ProjectE, LaserIO,
Just Dire Things, Entangled (with SuperMartijn642's Core Lib and Config Lib) and Apothic
Spawners (with Placebo); since the same evening DimStorage (EdivadLib), Draconic Evolution
(CodeChicken Lib, Brandon's Core), Super Factory Manager, Integrated Dynamics and Integrated
Tunnels (Cyclops Core, Common Capabilities), Oritech (GeckoLib, Athena), RFTools Storage and
XNet. Every one of those jars was checked by sha1 against the jar in the
pack's own instance; a file id that is not the pack's is a different mod for this run's
purpose. The libraries the Modrinth mods need come with them.
2026-12-12, at Infinity Legacy II's versions: 460 required tests green, the 394 of the plain
run among those mods plus 62 of `CompatTests` and 4 of `FtbChunksClaimTests`. 2026-12-16: 549
green, with Construction Sticks and Building Gadgets 2 added and the three tests of
`BuildersToolTests`, the two real tools laying pads (`pads-and-builders-tools.md`).
2026-12-18: 580 green, 88 of them only in this run, with rigs for RFTools Storage, XNet
and Building Gadgets' Cut and Paste Gadget (one barrel, a row of six, a floor of twenty-four);
581 later that day, 89 only in this run, with a floor of twenty-four whose pads are under
the barrels.

The rigs were broken on purpose in `LinkTransfer` once each, 2026-12-12, and restored:
asking a deep slot only once per send turned the Mekanism bin's, the Sophisticated limited
barrel's and our own deep-slot "gives" red, but not Modern Industrialization's barrels, which
hand a whole send in one call; capping a send at 64 items turned every barrel and bin rig red,
MI's included; asking a source for one FE more than the budget turned the Immersive creative
capacitor red only once a second Energy Injector stood on the network (one injector's 32 M FE
keeps the budget under `Integer.MAX_VALUE`, so the pad never asked the top tier). The same run
turned up a picker bug of ours: with the four hundred tests' networks left behind, the overview
test's eye sat past row 64 and was read as a delete (`knowledge/windows-and-ui.md`, "A list's
buttons have their ids to themselves").

## What the tests do

- Whole-stack stores take a send and give it back: Sophisticated chest, barrel and shulker
  box, Create's item vault, AE2's sky stone chest.
- A nearly full pooled store costs no items (`aSophisticatedBarrelWithRoomForTenCostsNoItems`).
- Deep slots give and take a whole send every send: a Functional drawer, a Mekanism bin, a
  Sophisticated limited barrel; a send out of the 4,096 slots of an armory cabinet stays cheap
  (a `[perf]` row, 75 µs that day).
- Fluids there and back: Mekanism, Create, Ender IO and AE2 tanks, a Functional fluid drawer;
  a lava filter finds the lava behind the water in a two-fluid drawer.
- Energy there and back: a Powah cell, an Ender IO capacitor bank; a Mekanism cube gives from
  its front and takes on its back.
- The door: a Powah cell and a Mekanism cube push their charge through a pad on their own.
- A machine: a Mekanism smelter fed and emptied through pads on its faces; Industrial
  Foregoing's Resourceful Furnace the same way, its sending pads filtered (section "A machine
  that hands its inputs back").
- Just Dire Things (2026-12-17): the inventory holder takes a send and gives it back; a
  generator is fuelled through the pad on its face and the same pad sends what it makes to a
  battery two blocks off (`[compat] the Just Dire generator` row: 7 coal in the generator,
  600 FE in the battery at the first look).
- Another mod's pipes on OUR faces, laid by a player's clicks, nothing of ours set to move on
  its own: a Resonance Crusher between a Pipez item pipe pulling out of a barrel of raw iron
  above it and one pulling out of its bottom into a barrel below, powered by a Pipez energy
  pipe pulling out of a creative Powah cell; the dust arrives below, no ore is pulled out of
  the bottom face, nothing lands on the floor. And a Pipez fluid pipe pulling out of one of our
  fluid output hatches, placed carrying four buckets of water, into a fluid input hatch: every
  millibucket arrives. Broken on purpose 2026-12-12 and restored: a face of ours that hands out
  no item (`SidedItemHandler.extractItem`) and none of its fluid (`SidedFluidHandler.drain`)
  turned each red with its own message ("iron dust arrives in the barrel under the crusher",
  "all the water arrives", 0 of 4,000). The energy pipe was not broken on its own: without
  power the crusher test fails at the same line as without the item face.
- The same with Mekanism (2026-12-12): a Resonance Crusher between two basic logistical
  transporters set to pull (one out of a barrel of raw iron above it, one out of its bottom
  into a barrel below) and powered by a basic universal cable pulling out of a creative Powah
  cell; a basic mechanical pipe emptying one of our fluid output hatches into a fluid input
  hatch. The same two faces broken on purpose turned both red with their own messages (9 of
  the run's tests failed with them). And a Surge Bank pushing into a basic universal cable
  into a basic energy cube, read against a second line where a creative cell feeds the same
  cable and cube: the bank delivered 330 FE/t where the line carries 3,200. The cable takes its
  rate a TICK and refuses the second call, so a pass every tenth tick carried a tenth of it,
  and every face and hatch of ours did the same (`knowledge/machine-framework.md`, "A door whose
  other side takes a tick's worth a tick"). Fixed with `machine/PerTickDoors`: 3,200 of
  3,200. With the fix broken (`PerTickDoors.after` never adding a door) the bank's test was red
  at 320 FE/t with its own message, beside the four `PerTickStoreTests` readings of the time at
  10 %.
- Flux Networks (2026-12-13, `aSurgeBankFeedsAFluxNetworkAndAFluxPointFillsABank`): a Surge Bank
  fed by a creative cell pushes into a Flux Plug, and a Flux Point on the same network fills a
  second Surge Bank through its back; the networks are made with `FluxNetworkData.createNetwork`
  and the devices joined with `TileFluxDevice.connect`, the calls Flux's own window makes. 20,000
  FE/t arrive, a bank's face rate, the same as a second line fed by the creative cell alone. A
  plug takes a whole pass into its buffer (800,000 FE a tick as the pack ships it), so this is
  not a per-tick door. Green on its first run; a pass cut to one tick's worth did not turn it red
  (the bank's buffer then fills and the tight-buffer hurry brings every pass forward), and a
  bank that takes half its face rate a call did, with "fills at 10000 FE/t, where a bank's face
  moves 20000 FE/t" (both lines fell to 10,000, so the test reads the face rate as well as the
  plain line).
- LaserIO (2026-12-13, `aSurgeBankFeedsALaserNodeAndALinkedNodeFillsABank`): a Surge Bank fed by
  a creative cell has its front at a laser node with an energy card set to extract on that side;
  a second node, linked by `BaseLaserBE.handleConnection` (the wrench's call), has one set to
  insert on its side toward a second bank's back. The cards go into the node's side slots
  (`nodeSideCaches[side].itemHandler`, what its window fills), with nothing else set: an energy
  card moves up to `max_fe_tick`, 1,000,000 as the pack ships it, every tick. 20,000 FE/t
  arrive, a bank's face rate, the same as the line fed by the creative cell alone. The node
  PULLS out of the bank: with the bank's `extractEnergy` halved the row read 10,000 against the
  plain line's 20,000 and was red with its own message, while the Flux row beside it stayed at
  20,000 (there the bank pushes, and the tight-buffer hurry makes up for a halved call).
- Super Factory Manager (2026-12-13, `aSuperFactoryManagerFeedsPowersAndEmptiesACrusherAndAHatch`):
  a manager and a line of its cables, beside them a barrel of 64 raw iron, a Resonance Crusher,
  a barrel for the dust, a creative Powah cell, a fluid output hatch placed with four buckets of
  water and a fluid input hatch. The labels go onto the disk through `LabelPositionHolder` (what
  the label gun writes), the program through `DiskItem.setProgram` (what the disk's editor
  writes), and the disk into the manager's slot. The program names no side, so SFM asks every
  block with a null side (`SideQualifier.DEFAULT`): ore into the crusher and the crusher into the
  dust barrel `EVERY 20 TICKS`, the water across `EVERY 20 TICKS`, `fe::` from the cell to the
  crusher `EVERY TICK` (the pack's `sfm-server.toml` allows a trigger under 20 ticks only when
  it moves energy alone). Our blocks with no side: a machine takes into its inputs and gives
  from its outputs (`SidedItemHandler`, the face config not asked), a hatch keeps its null side
  open, the energy and the tank are the block's own. Read: all 64 ore taken, 2 dust out by the
  time the water had all arrived, 99,960 FE in the crusher, no ore past the crusher, none on the
  floor. Green on its first run; with `SidedItemHandler.extractItem` letting the input slots
  give, the manager carried all 64 ore through the crusher into the dust barrel and the test was
  red with its own message ("no ore is carried out of the crusher's inputs into the dust barrel
  ... was 64"; that check stands first in the wait, so a wait that runs out says it). A pad has
  no door for a null side (`LogicPadBlockEntity.passthrough(null)` is null): SFM moves nothing
  through one.
- Networks: an AE2 and a Refined Storage interface take a send into their network; with no
  network behind them nothing is lost. And out of AE2
  (`anAe2InterfaceSetToStockHandsTheNetworksGoodsToAPad`): a player opens the interface with an
  empty hand and clicks its first config slot with 64 cobblestone on the cursor (the server
  half of AE2's own click packet, `AEBaseMenu.doAction`), the pad on the interface sends, and
  all 192 the rig put into the network come out into the barrel, none left in the interface.
  Green on its first run, and a send of one item a pass did not turn it red (192 sends fit
  its time); with the config click taken out it was red with "every item comes out of the
  network through the interface into the barrel", 0 of 192, and restored. The same out of
  Refined Storage (`aRefinedStorageInterfaceSetToExportHandsTheNetworksGoodsToAPad`): the
  barrel's 192 go into the network through the interface, the player's click sets its first
  export slot to 64 cobblestone (the server half of RS's slot packet,
  `handleResourceSlotChange`), and the pad turned round sends all 192 back. Green on its
  first run; with the click taken out, red with the same message, 0 of 192, and restored.
- An AE2 pattern provider pushing into a pad's open door (Symo, 2026-12-08: "did you test
  with ae2 pattern provider pushing into it?"). One `pushPattern` of 100 cobblestone and 3
  iron ingot arrives whole at the receiver behind the network, all of it in the call. With one
  free slot in the receiver (since 2026-12-13, the whole-pattern push) the pad refuses the
  pattern: nothing moves, the provider keeps nothing and stays free, and with a second slot free
  the same pattern goes whole (before, 64 arrived and 36 waited in the provider's own send
  list). The provider is driven
  by reflection (`PatternProviderLogic.pushPattern`, a processing pattern from
  `PatternDetailsHelper`); with the door shut both tests fail at "the provider pushes its
  pattern into the pad".
- And a whole AE2 crafting job (2026-12-13,
  `anAe2CraftingJobCrushesItsOreThroughThePadsAndGetsItsDustBack`): the provider on an ad-hoc
  network with a creative energy cell, a drive holding a 1k cell and one 1k crafting storage as
  the CPU, a processing pattern of one raw iron for two iron dust; the provider's pad a door on
  one channel to a pad on a Resonance Crusher's top, and a receiver on a second channel on which
  a pad under the crusher sends. Eight raw iron go into the network, four dust are asked for as
  a terminal asks (`beginCraftingCalculation`, then `submitJob` with no requester and no CPU
  named): done 525 ticks after it was submitted, 4 dust and 6 ore in the network, nothing in the
  provider or on the floor. With the door's real insert taking nothing (its simulation still
  promising) it was red with its own message, "the crafting job finishes: 0 dust in the network,
  ... busy true". Three things the rig needed: the calculation reads the network's stock as it
  was last cached, once a tick, so ore put in on the tick of the request is missing; a request
  whose `ICraftingSimulationRequester.getGridNode` is null builds no crafting tree at all and
  reports the whole order missing (the rig gives it the provider's node, a terminal gives its
  own); and a job with no requester has no link, so it is done when no CPU is busy.
- His twenty Metallurgic Infusers as four (2026-12-13,
  `anAe2JobOfFourAlloysGoesOnePatternEachToFourInfusersWithTwoPadsEach`, his question in
  `design/pads-and-ae2-patterns.md`): a provider with blocking on and two pads, one on its south
  face on an I/O network and one on its top on an infusing network; every infuser has a pad on
  the face that takes copper and not redstone (I/O, also sending the alloy back), one on the
  infusion face (infusing) and output pads on the rest, all six faces (the infusion face is the
  bottom as Mekanism ships it, so the infusers stand one block over the floor); a pattern of one
  copper ingot and one redstone for an infused alloy (Mekanism 10.7's recipe; the rig asked for
  iron first, which the input slot takes for other recipes and which makes nothing with
  redstone), a job for four. Red before the change with "0 alloy in the network" (no face took
  the whole pattern, so AE2 never pushed); green after, every infuser fed one pattern and never
  more than one copper at once.
- Infinity Legacy II's others (2026-12-12): an Immersive crate and a Modern Industrialization
  configurable chest take a send and give it back; MI's bronze barrel (2,048 a slot) and
  quantum barrel (one slot of `Integer.MAX_VALUE`) give and take a whole send every send; MI's
  bronze tank and nine-tank configurable tank take fluid and give it back; an Immersive barrel
  takes through a pad on its lid and gives through a pad underneath; an Immersive capacitor
  takes charge on its top; an RFTools cell takes charge on a face its Smart Wrench set to
  input (`wrench`, a standing click with the other mod's own wrench); an Immersive creative
  capacitor fills a receiver at the ultimate tier, `Integer.MAX_VALUE` asked and answered,
  with nothing in the sum overflowing.
- FTB Chunks' claims (`FtbChunksClaimTests`, each in a batch of its own whose `@AfterBatch`
  gives every claim back): a stranger's config card sets up no pad in the owner's claim and the
  owner's does; a stranger's Photovore eats no light in the owner's claim and the owner's own
  Photovore does; a stranger's Build lays nothing in a claim whose blocks everyone may use (so
  the window opens) and the owner's lays the box; a stranger's bucket neither pours on nor takes
  from the floor of a furnace in such a claim and the owner's does both (2026-12-23). Broken on
  purpose 2026-12-12 (the bucket 2026-12-23: a pour and a take that ask nobody), each red with
  its own message: the card's claim check answering yes (`ConfigCardItem.mayTouch`), the
  Photovore asking `mayInteract` only, the build skipping the place event, and the Photovore's
  stand-in made the game's own fake player instead of one with its placer's id (red for the
  owner's Photovore and for `PhotovoreTests.eatsNothingItsPlacerMayNotBreak`).
- Stores of the pack's CurseForge mods there and back: a ProjectE alchemical chest; a dank in
  its dock; an Entangled block bound to a barrel, the send landing in the barrel.
- The second half of the pack's CurseForge mods there and back (2026-12-12 evening): a
  DimStorage dimensional chest and tank, a Draconium chest (unpowered, so its own furnace
  leaves the cobblestone alone), an Oritech tank, an Integrated Dynamics battery. Their other
  blocks are table rows; Oritech's small storage block takes FE on five faces and gives on its
  front only, so it has no there-and-back rig. All five were green on their first run;
  broken on purpose in `LinkTransfer` (a send of one item, one millibucket, no FE) each was red
  with its own "all of it arrives" or "charge arrives", and restored.
- Apothic Spawners: the Spawner Siphon reads a spawner a player raised with a fermented
  spider eye (more than vanilla's four a spawn) and is rated by it; a spawner a nether star
  made run without a player near it spawns nothing while a siphon stands beside it.
- The other movers' stations of the bench world do the matched job
  (`pipezDoesTheMatchedJobAtItsStation`, `logisticsNetworkDoesTheMatchedJobAtItsStation`):
  the pipe benchmark's hall, 50 barrels into 250, stood up by `BenchStations.prove` and
  failed under 90 % of 3,200 items a tick. They test the RIG, not the pads: a station that
  moves nothing would put a meaningless row into a bench run (`bench-world.md`).
- RFTools Storage's modular storage (2026-12-18,
  `anRfToolsModularStorageTakesASendOnceItsModuleIsInAndLocked`): a send to a pad on it moves
  nothing while it has no module (ten empty slots, every insert refused), and nothing with a
  module in either: the face's handler refuses every insert and extract until the storage's
  LOCK is on (`ModularStorageTileEntity.isLocked`, the padlock in its window; the server
  command the window sends is `storage.settings`). Module in through the block's window, lock
  on: the lot arrives and comes back. That is the other mod's design, not a pad's; a player
  who links a modular storage and sees nothing move has the lock to press. Seen red first:
  the arrival assertion, on the run before the rig pressed the lock. Its two "nothing moved
  yet" phases were green from their first run and are not mutated.
- XNet as a mover on OUR faces (2026-12-18,
  `aCrusherIsFedPoweredAndEmptiedByAnXNetControllersChannels`): a controller with three
  channels (ore in from a barrel above, FE into a side, dust out into a barrel below) runs a
  Resonance Crusher. The row: `[compat] xnet on the crusher: 0 ore left above, 2 dust below,
  100000 FE in the crusher; the controller offers 8 faces, the pad on a connector among
  them: true`. The last figure says the controller LISTS a pad block standing on a connector
  among the blocks it can serve; nothing was moved through that pad, so whether XNet moves
  anything through a pad's door is not known. What the rig had to learn about XNet's window
  data (read from its classes, then seen): the coloured connectors and cables are ITEMS, the
  blocks are `xnet:connector` and `xnet:netcable`; the controller is driven by the commands
  its window sends (`controller.createChannel`, `createConnector`, `updateConnector`,
  `updateChannel`); an item connector's update needs all eighteen filter slots
  (`flt0`..`flt17`, empty stacks) and its speed as a STRING. Seen red with our face handing
  out no output slot (`SidedItemHandler`): "iron dust arrives in the barrel under the
  crusher"; green with the INPUT slots handed out too, the crusher's bottom face offering
  none either way.
- A report, not a gate: `theTableOfWhatThePacksRecipesDoWithOurMaterials` (the next section).

## The table

`theTableOfWhatEachBlockPutsBehindAFace` logs one `[compat]` row per block, placed facing
south: `grep -a -o "\[compat\].*" <log> | sort`. A row reads `id state | faces: what`, where
`-` is the capability asked for no side and `DUNSWE` the six sides; faces with the same answer
share a group. The rigs were built from these rows, and a row that changes with a mod's version
is the first thing to read when a compat test turns red. What the rows said that shaped a rig:

- Mekanism shows everything to no side and ONE slot to each side (its side config), and the
  no-side energy view can be read and not written: a rig charges a Mekanism block through a
  real side.
- Network blocks show nothing until they are on a network: AE2's energy cell, every Refined
  Storage storage block, importer, exporter and external storage, Pipez pipes, Mekanism's
  entangloporter, Sophisticated Storage's IO block. Both storage controllers show 0 slots
  with nothing linked.
- Immersive Engineering's barrels hand their tank to the top and the bottom and to no side,
  and as placed the top only takes and the bottom only gives (its `IOSideConfig`; a hammer
  changes it). Its capacitors take on the top only and give on no face until a hammer says
  so; the creative capacitor gives on every face.
- The table's `in` and `out` are `canReceive()` and `canExtract()`, which a block may answer
  without meaning it: an RFTools cell reads `in` on all six faces and, as placed, takes on
  none (every face NONE until its Smart Wrench sets one). gt98 was red on exactly that.
- Modern Industrialization's `lv_storage_unit` shows nothing on any face as placed; not looked
  into, no rig.
- Industrial Foregoing 3.6.38, the 1.21 line, registers no black hole unit, tank or
  controller: the lang and the models ship, the blocks do not. Five of its machines are in the
  table instead (items, one or two tanks and a 10,000 FE buffer on every face); no rig of them.
- Flux Networks' plug and point show 0 of 800,000 FE on every face with no network; its
  storage and controller show nothing: a plug moves nothing until it is on a network. The rig
  (`aSurgeBankFeedsAFluxNetworkAndAFluxPointFillsABank`, above) makes one through
  `FluxNetworkData.createNetwork`, which Flux's own window calls.
- Dank Storage's dock shows 0 slots until a dank is in it, and a dank that was never opened
  has no frequency and so no store: the rig opens it once (a right-click in the air), then
  docks it with a plain click.
- LaserIO's laser node shows its 25 card slots (8 each) on every face: a pad set to take from a
  node takes its cards, as a hopper under it would. Its connector shows nothing.
- ProjectE: the alchemical chest 104 slots, the condenser 91; collectors, relays and the dark
  matter furnace show fewer slots to each side than to no side; the transmutation table shows
  nothing.
- Just Dire Things: the experience holder one tank of `Integer.MAX_VALUE`, the inventory
  holder 41 slots, its generators 1,000,000 and 5,000,000 FE that only give.
- An Entangled block shows nothing until it is bound, then what its bound block shows.
- Depth: an oak drawer 2,048 a slot, a compacting drawer 41,472, an ultimate bin 262,144, an
  XP obelisk's tank `Integer.MAX_VALUE`; an AE2 or RS interface is nine slots and nine tanks.

## Our materials in the pack: tags and recipes

`theTableOfWhatThePacksRecipesDoWithOurMaterials` logs three kinds of `[compat]` row: `tag`
(every `c:` item tag an item of ours is in, the other mods' items beside it), `takes` (every
recipe of another mod that takes an item of ours, by type, with what it gives) and `makes`
(every recipe of another mod whose result is in one of those tags). A recipe is read through
its ingredient list, or, when it has none, by asking it whether it matches one stack of each
of our materials; a recipe whose input is not one stack is counted by its type in the last
row ("not read"), and so is one whose result cannot be read ("no result to read": most of
Ender IO's, Mekanism's chemical ones). On 2026-12-12 it read 11,411 of the run's recipes.
It asserts only that the walk saw something (a shared tag, a recipe taking our lead ingot).

What it found at Infinity Legacy II's versions, 2026-12-12:
- Every metal tag of ours is shared: lead and silver with Immersive Engineering, Mekanism
  (lead) and Modern Industrialization; nickel and constantan with IE (and MI for nickel);
  aluminium with IE and MI; tungsten with MI alone; steel with IE, Mekanism and MI.
  `c:dusts/salt` holds Mekanism's salt and MI's salt dust beside ours, `c:ores/salt` MI's salt
  ore; `c:silicon` holds AE2's, Ender IO's and Refined Storage's.
- No furnace or blast-furnace recipe of the run takes our raw bauxite, raw wolframite, their
  ores or our aluminium and tungsten dust: the "stop at the raw lump" of `design/ores.md`
  holds for OUR items. Other mods' machines and hammers take them: Create's crushing wheels,
  Ender IO's SAG mill, MI's macerator, packer and blast furnace, IE's hand hammer and its
  crusher and arc furnace. IE's hammer, crusher and arc furnace give OUR tungsten dust and
  ingot (IE picks the tag's first item where it has none of its own).
- So the re-gated recipes' aluminium, steel and silicon are within reach without our blast
  furnaces in this pack: IE's aluminium ore smelts in a furnace, IE's coke-fired blast furnace
  makes steel, AE2's silicon is smelted. Tungsten comes from IE's arc furnace or MI's late
  machines. That is the rule "Tags over items" doing what it is for (`.claude/rules/content.md`, "Progression
  gating: hybrid ... rushable"); written down so nobody reads it as a leak to fix.
- Not read: the pack's KubeJS scripts (Infinity Legacy II changes recipes with them, aluminium
  among them; they are not in the run) and every mod of the pack not in the run.
- With Oritech in the run (2026-12-12 evening), a block of our raw nickel crafted alone gave
  nine of Oritech's raw nickel: Oritech's uncrafting recipe takes `c:storage_blocks/raw_nickel`,
  which holds our block, and the game takes the first recipe that matches in its recipe map,
  whose order is not ours to set. `OreTests.nineMakeABlockAndTheBlockGivesNineBack` now asks
  three things: nine make a block of the tag, OUR recipe gives nine of ours, and whichever
  recipe the game picks gives nine of the same `c:` tag; a pick that is not ours is a
  `[compat]` row ("another mod's recipe over ... is picked"). Tags over items.
- A recipe with no ingredient list is read by asking it about one stack; some of Oritech's
  (its coolers and generators) say yes to any stack. The table asks a barrier first and counts
  a recipe that takes one as "takes anything", not read.

### Almost Unified in Infinity Legacy II (read from the pack's config and AU's classes, not run)

The pack runs Almost Unified 1.4.2 (`config/almostunified/`): `mod_priorities` minecraft,
kubejs, alltheores, crafttweaker, create, immersiveengineering, mekanism, modern_industrialization,
oritech, and `actualgenerators` not among them; the unified tags are `c:dusts`, `c:gears`,
`c:gems`, `c:ingots`, `c:nuggets`, `c:ores`, `c:plates`, `c:raw_materials`, `c:rods`,
`c:storage_blocks` (and `raw_`), `c:wires` of each material in `placeholders.json` (lead, nickel,
silver, tungsten, aluminum, steel, constantan among them; salt is not);
`recipe_viewer_hiding: true`, `loot_unification: false`, `world_gen_unification: true`. What
that does to us in his world, as far as reading tells:

- Every recipe RESULT in one of those tags becomes the dominant mod's item. AllTheOres 3.2.0
  is in the pack (`mods/`, CurseForge 405593) and third in the list after minecraft and
  kubejs, so that is AllTheOres' lead, nickel, silver, aluminium, constantan and steel, and
  Modern Industrialization's tungsten (AllTheOres has none). Our machines take tags (the
  generated recipes read: `c:raw_materials/aluminum` and `/tungsten`, `c:dusts/iron`,
  `c:storage_blocks/tungsten`, `c:ingots/tungsten`, `c:ingots/aluminum`), so they run on those.
- Our items of those tags are hidden in JEI.
- AU's world-gen unifier (`unification/worldgen/WorldGenUnifier.handleTargetState`) removes
  every ore target whose block is not its tag's dominant one, and a feature left with no
  target. Our lead, nickel, silver, wolframite (`c:ores/tungsten`) and bauxite
  (`c:ores/aluminum`) veins would not be laid; Rock Salt would (salt is not in
  `placeholders.json`).
- The metals are still in his world: AllTheOres lays its lead, nickel, silver and aluminium
  ores by biome modifier in the overworld, the nether and the end; Modern Industrialization
  lays its tungsten ore in the overworld (`neoforge/biome_modifier/ore_generator_tungsten`
  and `deepslate_...`, nothing in the pack turns them off); the pack's mining dimension
  (`kubejs/server_scripts/atm/mining_dimension_generation.js`) lays Allthemodium's tungsten
  ore where MI's would be. So every recipe of ours can be fed, and only our metal ore blocks
  never exist there.
- Loot is not unified, so our ores' drops (where an ore of ours already stands) stay ours.
- Adding `actualgenerators` to `mod_priorities` before `alltheores` in his world's config
  would turn it round. His pick, 2026-12-12: "Pack as shipped" (`design/ores.md`, "In
  Infinity Legacy II").

## What another mod's block needs before a test can talk to it

Each of these was a red or crashed run:

- **A player's placement.** A block put down with `setBlock` is not the block a player gets:
  Mekanism's sides come from the item. `place` clicks with the item, crouching for the two
  whose item does something else on a plain click (`PLACED_CROUCHING`).
- **A profile cache on the server.** The gametest server has none and Mekanism runs into a
  null there; the compat run puts one on by reflection.
- **A connection on the test player.** Refined Storage and Mekanism need one on the player
  who places; the mock player gets a connection that swallows every packet.
- **A tick between two network blocks.** Refined Storage refuses a network block placed beside
  one that was placed in the same tick.
- **Distance for energy.** A Powah cell pushes into every neighbour that takes energy, so an
  energy rig stands apart from the source (`APART`) or its charge is back before it is counted.
- **The floor.** Helper-relative y 1 is the platform's floor layer and below it is air: a rig
  that pours anything closes the block underneath.
- **A player of exactly `ServerPlayer`, logged into FTB Teams, for a claim.** Architectury,
  which FTB Chunks asks, counts every subclass of `ServerPlayer` as a fake player, and the
  pack's `fake_players: "check"` then judges the test player as a fake one. The FTB tests make
  exact `ServerPlayer`s, give them a connection and log them into FTB Teams
  (`TeamManagerImpl.playerLoggedIn`) before they claim or act.
- **The other mod's own gesture first.** FTB Chunks cancels a stranger's crouch-click with a
  hatch on a claimed wall at the right-click itself (a hatch is a block item), before our swap
  runs; so the swap's claim check is tested through the events (`HatchTierTests`), not under
  FTB. The config card's paste never reaches FTB at all: it is a payload
  (`ApplyPadConfigPayload`), so `ConfigCardItem.mayTouch` is the only check it meets.
- **The right face, not the first that fits.** A Mekanism machine's energy slot takes redstone
  (Mekanism burns it for power) and keeps it while the buffer is full, so "the face that takes
  redstone and not the metal" can be the energy face: the infuser rig fed every infuser its
  pattern there and none made an alloy (2026-12-13, "iron/redstone/alloy in the infusers 1/1/0"
  four times). The infusing face is the one that also takes coal (`CompatTests.faceThatTakes`),
  and on an infuser that is the bottom. And read the other mod's recipe before the pattern: the
  same rig then asked for iron + redstone, which Mekanism 10.7 does not make into anything (its
  infused alloy is copper), and the redstone was turned into infusion and sat there.

`powah:reactor_starter` was in the table once and could not be placed by one click; it was
taken out, the cause not looked into.

## A block that changes its inventory without telling: the Dank dock

The dock rig was red on its first two runs with 0 of 192 arrived, and the dank's frequency was
fine. A dock hands out an empty store until a dank is in it and the dank's store once it is,
and it says so only by changing its own block state (`setBlockAndUpdate`, its tier), never by
`invalidateCapabilities`. NeoForge invalidates a position's capabilities when the block or
its block entity changes, not when the state of the same block does; a pad's
`BlockCapabilityCache` made before the dank went in kept the empty store for good. In a world
that is a pad on a dock that never moves anything, with nothing to say why.

Since 2026-12-12 a block update at the block behind a pad drops that face's caches
(`LogicPadBlock.neighborChanged` → `LogicPadBlockEntity.blockBehindChanged`), and the next pass
asks the block again. A block that changes its capability with no block update at all is
still read as cached; nothing short of a poll would see it. The class test is
`ForeignInventoryTests.aBlockThatOffersAnotherStoreAfterABlockUpdateIsAskedAgain`: a stand-in
swaps its store with only a block update (`ForeignInventories.swapQuietly`), the send has to
arrive in the new store, and once the stand-in offers nothing again nothing more may go into
the old one. Seen red before the fix: "Expected ... 192, but was 0".

## A block that outlives its chunk: the Ender IO capacitor bank

One compat run in four died on 2026-12-08 with the server down and no test named:
`IllegalStateException: Do not call getCapability on an invalid cache or from the invalidation
listener!` out of Ender IO's `CapacitorBankBlockEntity.getValidPushTargets`. The same tree
passed on the next run. No pad is in that stack, and no cache of ours can throw it: all six of
ours are made with the four-argument `BlockCapabilityCache.create`, whose owner is always
valid.

What happens, read in Ender IO 8.2.14-beta's bytecode (the run is on the pack's 8.2.11-beta
since 2026-12-12, which was not read: treat it as having the same) and NeoForge 21.1.249's source: a
capacitor bank joins a level-wide network of banks and leaves it only when the BLOCK is broken
(`CapacitorBankBlock.onRemove`). Its block entity does nothing on `setRemoved` or on a chunk
unload, so a bank whose chunk unloads is still ticked by that network. Each bank keeps six
energy caches whose owner is "this block entity is not removed". A bank on a chunk border
whose own chunk and the neighbouring chunk unload in the same tick ends with a removed owner
and a cache that was told about the second unload: NeoForge leaves such a cache unusable for
good, and the network's next tick asks it. How many chunks unload in one tick depends on the
tick's time budget, which is why it was one run in four. The rig's bank stood at chunk-local
x 15, and a finished gametest batch lets go of fifty rigs' chunks at once.

Upstream it is [Team-EnderIO/EnderIO#1512](https://github.com/Team-EnderIO/EnderIO/issues/1512),
open, reported against Ender IO 9.0.7-alpha on Minecraft 26.1.2; that it is in 8.2.14-beta on
1.21.1 as well is this file's finding, not the issue's.

On our side: `CompatTests.place` notes every block named in `OUTLIVES_ITS_CHUNK` (the three
capacitor banks), and `nothingOutlivesItsBatch`, an `@AfterBatch` function, breaks them before
the batch's chunks are released. It logs `[rig] broken before the batch's chunks go: N of M
placed`. It names those three blocks and no others on purpose: every other foreign block in a
rig still goes through the chunk unload it would see in a world.

HAZARD: no gate. The crash is a race inside another mod; eight runs with the take-down had no
crash, and eight clean runs at one in four happen by luck one time in ten. If a compat run
dies with that exception again, read which block entity is in the stack before anything else.

In a pack world the same crash needs none of our blocks: with Ender IO 8.2.14-beta a
capacitor bank on a chunk border can take the server down when its chunks unload. Until Ender
IO fixes it, banks stand off chunk borders (F3+G shows them) or in loaded chunks.

## Logistics Network: in the room, with nothing behind a face

Logistics Network 1.21.1-1.16.2 (Modrinth `logisticsnetwork`, mod id `logisticsnetworks`) is in
`compat_mods` since 2026-12-08, on Symo's word ("2 pull it"), for the comparison run
(`pipe-benchmark.md`). Infinity Legacy II does not ship it, nor Refined Storage: both stay
for the comparison and for packs that have them. Its licence is all rights reserved: the jar is a
local dev runtime download and is never redistributed or copied from.

`CompatTests` has no rig of it against a PAD and needs none: its node is an ENTITY that sits
on another mod's block, so it puts nothing behind a face a pad could be on. What the compat
run does check is that it loaded (`everyModOfThePackIsInTheRoom`), that the other tests stay
green with its optional mixins into Create and Functional Storage applied, and that its
station of the bench world moves the matched job
(`logisticsNetworkDoesTheMatchedJobAtItsStation`).

What a rig for it needs is in `PipeBenchmark.LogisticsNetwork`, all by reflection: a node is
placed by a crouch-click with `logisticsnetworks:logistics_node` on the barrel, the network
comes from `NetworkRegistry.get(overworld).createNetwork`, a channel carries nothing until it
is enabled, a source is a channel on EXPORT, and a new channel is batch 8, delay 20, PRIORITY
(16 is the cap of an un-upgraded node, not what it is set to).

## A machine that hands its inputs back: Industrial Foregoing's furnace

Found 2026-12-17 by the rig that fed the Mekanism smelter, run on Industrial Foregoing's
Resourceful Furnace (1.21-3.6.38 on Titanium 4.0.43): a pad on five faces, each told to take
ore and to send on a second channel. No ingot arrived in 1,200 ticks. The ore had gone in and
come straight out again into the barrel meant for ingots.

Why, read off the two jars: the furnace's input and output inventories are both open on
every face as it ships, and Titanium's face handler lets a slot be extracted unless the
inventory sets an output filter. The furnace sets none on its input (it sets "takes nothing"
on its output and a slot limit of ONE on each of its three input slots). So anything that
pulls from any face gets the ore back. It hands out nothing at all for no side, so a rig
looks into it through its front (`CompatTests.lookedInto`).

This is the other mod's design, and every pipe meets it; a player answers it with a filter
on what pulls, or by shutting the input on that face in the furnace's own side panel. With a
Filter that allows the ingot alone on each sending pad the same rig delivers
(`anIndustrialForegoingFurnaceIsFedAndEmptiedThroughPadsThatFilterWhatTheySend`: 2 ore in the
barrel, 3 in the machine, 3 ingots delivered at the first look). The behaviour itself is held
by `anIndustrialForegoingFurnaceGivesItsOreBackToASendingPadWithNoFilter` (3 ore carried
past): red there means Industrial Foregoing changed and this section is out of date.

Seen red: the unfiltered rig, twice, "no ingot has arrived in the barrel at the other end";
the held behaviour with the filter put on (mutation `iffilter`); the generator rig with its
pad's energy role off (mutation `nogenpad`). A rig whose wait can time out says where
everything is (`whereTheOreIs`): the first red run said only that no ingot arrived, and the
second cost seven minutes to learn what the first could have printed.

## The pack's NeoForge: 21.1.236

Since a54bd31 (2026-12-12) the build, every run and CI are on the pack's versions
(`gradle.properties`, `knowledge/integrations.md`), so the compat run is on 21.1.236 too and
the loader range is `[21.1.236,)` (gate `checkTheLoaderRangeStartsWhereItWasBuilt`). The story of
how that was found: the dev build was on NeoForge 21.1.249 while Infinity Legacy II 4.3 runs
21.1.236. A `-P` override runs the other version for one call. On its own that run dies in mod loading, before its first test, because the dev
JEI (19.51) asks for 21.1.238 or later; the `doLast` of `runGameTestServer` reports it as "never
got as far as its tests" instead of a pass. With the pack's own versions beside it,
`-Pneo_version=21.1.236 -Pjei_version=19.27.0.346 "-Pjade_version=15.10.5+neoforge"
-Pguideme_version=21.1.17`, the mod compiles against them and all 349 gametests passed on
2026-12-12, as they did with `-Pbare` on 21.1.236; the compat run followed the same evening
(467 green) and the versions became the build's.

## FTB Continuum 2 1.2.0 (2026-12-20)

He stopped playing it on 2026-12-23. The files this section names under `pack/continuum-2/`, their rule
file and their three build checks left the repo the day after; the last commit with them is 32338e0
(`git show 32338e0:pack/continuum-2/RUN_GUIDE.md`). What the runs showed holds for any pack like it.

Symo, 2026-12-20: "ok the pack i am going to play TOMORROW is FTB continuum 2, we will not be
able to add it officially sadly but i still want to add my mod". The pack was not installed
on the PC, so nothing here is read off an instance: the versions and file ids are the ones
FTB's public manifest names (pack 136, version 1.2.0, id 100679; Minecraft 1.21.1, NeoForge
21.1.268, 339 mod jars, 300 of them on a server), and no jar was checked by sha1.

- **The mod at the pack's versions**: the plain run with `-Pneo_version=21.1.268
  -Pjei_version=19.76.1.484 "-Pjade_version=15.11.0+neoforge" -Pguideme_version=21.1.22`
  compiled and passed all 509 tests. The build stays on Infinity Legacy II's versions and
  the jar's floor stays NeoForge 21.1.236 (moving them is Symo's call); JEI from 19.76 on
  names a config library of its own, so the JEI repository in `build.gradle` serves the
  group `net.mezzdev.config` too.
- **`compat_mods` and `compat_curse_mods` are at Continuum 2's versions.** What Infinity
  Legacy II carried and Continuum 2 does not stays in the run as a rig of its own: Functional
  Storage, Powah, RFTools Power, Pipez, Logistics Network, Dank Storage, ProjectE, DimStorage,
  Apothic Spawners, RFTools Storage and XNet. Thirty-eight jars of Continuum 2 came in beside
  them: KubeJS and Rhino, FTB Materials, FTB Unearthed, PneumaticCraft, Modular Routers,
  Actually Additions, NuclearCraft Neoteric (with its radiation library), Sophisticated
  Backpacks, XyCraft (core, machines, world), ExtendedAE and AdvancedAE (Glodium), RFTools
  Builder and Utility, Translocators (CB Multipart), PackagedAuto, Mekanistic Routers, Create
  Crafts and Additions, Create: The Factory Must Grow, Energy Meter, Flux Pylons, Pocket
  Storage, Trash Cans, Replication, Hostile Neural Networks, Excessive Utilities, Irregular
  Implements (aaron), and Kiwi, Lychee, Patchouli, Kotlin for Forge and Curios, which the
  others ask for. Two runs died in mod loading until the last four and the radiation library
  were in (the log's "requires" lines name them).
- **Two tests of ours assumed a bare game** and were red among those mods; both are fixed
  as tests, the mod was right both times:
  - `CoriumTests.coriumBurnsWhatStandsInItTenTimesAsHardAsLava` asserted that lava's first
    hit takes 4.0 off a pig. Among the pack's mods it took 4.8. The test now measures lava
    beside the Corium and holds Corium to `corium.damagePerHit` over lava's own figure times
    what lava did: ten times lava's hit wherever it runs. Which mod raises fire damage by a
    fifth is not proven; Excessive Utilities has a server value `oilyFireDamageFactor` of
    1.2 ("when you have the Oily potion applied") and the pig had no such effect, so the
    figure matches and the cause is a guess.
  - `CraftingTests.everythingTheModAddsCanBeMade` threw on a recipe whose type is in no
    registry (`advanced_ae:quantum_infusion`, AdvancedAE's own). The walk skips a recipe
    with no type key, and the materials table names it by its recipe.
- **Rigs** (one line each, by registry id): items there and back through PneumaticCraft's
  reinforced chest, NuclearCraft's storage container, XyCraft's Soaryn box, Excessive
  Utilities' slightly larger chest and ExtendedAE's ingredient buffer; a fluid through
  PneumaticCraft's small tank, TFMG's steel tank, NuclearCraft's barrel and RFTools
  Utility's tank; energy through Create Additions' modular accumulator, NuclearCraft's
  lithium ion battery and TFMG's accumulator. All green on their first run but one, so none
  has a mutation of its own: they are the shared helpers (`itemsThereAndBack`,
  `fluidThereAndBack`, `energyThereAndBack`), whose mutations are the ones at the top of
  this page.
- **A slot's limit is not what it takes**: ExtendedAE's ingredient buffer says each of its
  36 slots holds `Integer.MAX_VALUE` and took a stack in each, 2,304 of 4,096 sent. The two
  deep-slot rigs written off its table row were red for the rig; it is a there-and-back
  store. The pad lost nothing: what the buffer refused stayed where it was.
- **Not placeable by a click, so not in the table**: a Sophisticated backpack (its item is
  no block item) and FTB Unearthed's core (it wants its frame).
- **New table rows** (what stands behind a face): PneumaticCraft reinforced chest 36 slots,
  smart chest 72, small tank 32,000 mB, its dynamo and flux compressor energy on one face;
  Actually Additions' Lava Factory `energy 0/300000 in`, its phantom item face nothing until
  bound; ExtendedAE's oversize interface 36 slots of 1,584; Create Additions' modular
  accumulator 2,000,000 FE both ways; TFMG's accumulator 2,500,000, its steel tank 8,000 mB;
  NuclearCraft's barrel 128,000 mB, storage container 27 slots, lithium ion battery
  32,000,000 FE, its RTGs out only; XyCraft's Soaryn box 27 slots, its void container one
  face of everything at the largest int; the trash cans at the largest int; RFTools Utility's
  tank 32,000 mB; Replication's matter tank and Irregular Implements' chests nothing through
  a capability.
- **Our materials**: FTB Materials has an item in every `c:` tag of ours (dusts, ingots,
  ores, raw materials, storage blocks, salt, silicon), so every recipe of ours takes the
  pack's own metal. 19,655 recipes read; 377 `takes` rows (Modern Industrialization 84,
  NuclearCraft 81, the game's own types 80, Oritech 49, Create 32, Ender IO 29, Mekanism 17)
  and 214 `makes` rows: the pack makes every tagged metal of ours without us, steel
  included. Four of our blocks crafted alone give ANOTHER mod's nine: lead and aluminium
  TFMG's ingots, silver NuclearCraft's, raw nickel Oritech's (the game picks the first
  recipe over the tag; same tag, so they go into our recipes all the same).
- **Lava and obsidian among the pack's mods**, read from the jars' default recipes and one
  class, for the Annihilation Furnace (500,000 FE an obsidian today): Industrial
  Foregoing's stonework turns 1,000 mB of lava into an obsidian, Oritech's cooler into two,
  Modern Industrialization's vacuum freezer into one at 2 EU a tick; PneumaticCraft and
  NuclearCraft make it too. Actually Additions' Lava Factory makes a lava block for 150,000
  FE, hard-coded (`TileEntityLavaFactoryController`, the constant beside `ENERGY_USE`; its
  buffer is the 300,000 of the table row). 150,000 FE in, two obsidian out, 1,000,000 FE
  back: a loop that pays for itself unless an obsidian is worth under 75,000 FE. The
  proposal that follows from it is `design/continuum-2-balance.md`; no number was changed
  for the pack without Symo's pick.
- **NOT covered for Continuum 2**: its KubeJS scripts, configs and datapacks (not read:
  they may change any recipe above, the Lava Factory's included, and they carry the era tag
  of every item); its world (FTB Team Bases, Lost Cities and FTB Unearthed are in it, so
  whether our ores are in the ground there is not known; our recipes take the tags); a
  client (JEI 19.76, Jade 15.11 and GuideME 21.1.22 are compiled against and run on a
  server, nothing was looked at); the jar in the pack itself.

### The whole server set, once (2026-12-20, local, nothing of it committed)

The same run with every server mod of the pack on the command line (`-Pcompat_curse_mods`
and `-Pcompat_mods` given whole: the committed list plus the pack's other server jars, 288
CurseForge ids and CC: Tweaked from Modrinth). About thirteen minutes. What it took:

- **Three jars had to stay out or come in**: CC: Tweaked is not on CurseForge's maven and
  came from Modrinth; the Doctor Who Mod throws a config error that only a dev run sees;
  Integrated Terminals ships gametest classes that name Integrated Crafting, which the pack
  does not carry, and the test registry loads them.
- **A rig crashed the server**: a test player with no connection, and the pack's companion
  mod sending to whoever broke a block (`gametest-traps.md`). Every test player has a
  connection since.
- **The failures are not in the log**: Iron's Artifice takes the test reporter
  (`gametest-traps.md`); they are in `run/gametest-compat/build/gametest-report.xml`.

Among about 290 of the pack's mods the server came up and ran all 610 tests without a crash,
four runs out of four. Eleven were red in the first two, in five groups; after the rig of
group 4 was put right, ten (the last run: 600 green):

1. **Five AE2 tests** (an interface takes a send, an interface set to stock, both crafting
   jobs, the showroom's mods): the pack's ERA gate. Its companion mod
   (`ftbcontinuum2companion`) splits the dimensions into three eras and mixes into AE2's
   network storage: an insert or an extract of an item of a later era than the era of
   whoever acts moves nothing. An item's era is the lowest era tag it carries
   (`ftb:era/prehistoric`, `ftb:era/modern`, `ftb:era/future` in the pack as installed), an untagged item is of the future by the
   jar's default, the tags are in the pack's files and not in any jar, and the test level is
   the overworld, the first era: so nothing went into a network, cobblestone included. Not a
   fault of the pads; with the pack's tags the rigs would move what the era allows. What the
   eras mean for the mod is `design/continuum-2-balance.md`, section 6.
2. **Three tests of a build whose player dies**: red at the rig's own precondition ("a
   death drops what is carried: 48 carried, 0 on the ground, 0 kept"). Graveless puts a dead
   player's things in a grave. What the tests are for (the build stops, the next press
   finishes it) was not reached.
3. **The builder kicked from the team**: `PartyTeam.kick` threw inside FTB Teams
   ("Cannot invoke Player.getServer() because player is null"): something in the pack
   listens to the kick and asks for the player, and the rig's kicked player is not online.
   The listener was not traced.
4. **A controller broken and placed back**: the test player looked north by the time it
   placed (it is made looking south and the rig never turned it), so the controller looked
   south and the array was looked for on the wrong side. What turned it was not found; a
   real player's look is the client's. The rig says which way its player looks since
   (`TeslaArrayTests.placeBack`) and its message names every block that stands otherwise;
   green in both runs after.
5. **The world's weather in the End**: a real finding, below.

- **One run of the four had five more reds, all the FTB Chunks claim tests, all one error**:
  `TeamManagerImpl.playerLoggedIn` threw out of FTB Chunks' login packet, "Cannot invoke
  StreamCodec.encode because codec is null" in Architectury's `NetworkAggregator.
  collectPackets`. Architectury keeps its packet types and codecs in plain `HashMap`s
  (read off the jar) that every mod using it fills while the mods are constructed, and
  NeoForge constructs mods in parallel: a put lost between two threads is the reading, not
  proven. Nothing of ours is in it but the rig's call. On a real server it would show as
  that error when a player logs in, until a restart. A run with those five red and that
  line in the log is run again before anything is looked for.
- **GuideME 21.1.22 against the 21.1.17 the guide check reads** (`checkTheGuidePagesParse`
  refuses any other version, so a build with `-Pguideme_version` is red by design): the
  newer jar has every class of the older, one tag compiler more (`OptionalSectionCompiler`)
  and one optional key more in a page's navigation (`max_depth`); of the 71 compiler and
  scene classes compared by checksum only `Frontmatter`, `FrontmatterNavigation` and
  `SubPagesCompiler` differ. So a page that parses in 21.1.17 parses in 21.1.22; read, not
  seen in a client.
- **The jar is the same jar**: `./gradlew build` with the pack's JEI and Jade on the
  command line leaves `build/libs` untouched (the jar task is up to date), so the plain
  build's jar is what goes into the pack.
- **The End has skylight in this pack.** VanillaBackport brings the End's sky flashes of
  1.21.9 and sets `hasSkyLight` on the End's dimension type in a mixin
  (`end_flashes/DimensionTypeMixin`). The Tesla Array asked "has the dimension skylight" for
  "has the sky weather", so an array in the End was paid the overworld's rain and storm, the
  defect `theWorldsWeatherPaysOnlyWhereTheSkyHasWeather` was written for, back by another
  door. The game itself has it from 1.21.9 on.

### The same run with our script for the pack in (2026-12-20)

His picks for the pack are one KubeJS server script, `pack/continuum-2/kubejs/server_scripts/
actualgenerators.js` (obsidian into the block tag `actualgenerators:annihilation_refused`, the
Unbound Link Card's recipe removed and the card hidden; `design/continuum-2-balance.md`,
section 7). It was proved by copying it into `run/gametest-compat/kubejs/server_scripts/` and
running the whole server set once more, the fifth such run without a crash:
`logs/kubejs/server.log` said "Loaded script server_scripts:actualgenerators.js", no
"Couldn't load tag actualgenerators" line stood in `latest.log`, and thirteen tests were red:
the ten above and exactly the three the script is for, each with its own message (obsidian
worth 0 where 500,000 was expected, the obsidian balance row at 0.0 FE/t, the card with no
recipe).

- **A script left in `run/gametest-compat/kubejs/` makes every later compat run red by
  design.** The folder is not in git and nothing cleans it: delete the copy when the run is
  read.
- **One unknown id in a KubeJS `event.add` list drops the whole tag** (the game refuses a tag
  with a missing entry), and then the furnace burns shulker boxes too. The script's list
  names only blocks the pack has; the run guide says so beside the list.
- The pack as installed (its era tags, its dimensions, what of ours waits for which era) is
  `design/continuum-2-balance.md`, section 8. How the jar and the script go into a server and
  a client is in its `RUN_GUIDE.md`.

### The whole server set on the polish branch (2026-12-21)

The tree that became f9a1554 (priority before every spread, the label's missing filter,
German, the freeze) went through the whole server set once, our script NOT in: 635 cases, ten
red, the pack's own ten named above and no other, no crash. The plain `-Pcompat` run at the
pack's four versions said "All 635 required tests passed". The jar of that tree is the one
set aside for his first session; a later commit on the branch (the paste doors of a label's
filter) had the default, the bare and the `-Pcompat` run and not this one.

### Both scripts in, and the cut-out pad fix (2026-12-21)

The second script, `actualgenerators_eras.js`, puts every item of ours into one of the pack's
three era tags and writes three recipes again (`design/continuum-2-balance.md`, section 9).
The tree with it and the fix for a lacking pad cut out of the world went through the whole
server set with BOTH scripts copied in (copies deleted afterwards): `logs/kubejs/server.log`
said "Loaded 3/3 KubeJS server scripts" with 0 errors and 0 warnings, the item tags "added
144 objects" (our 143 items and the hidden card), the recipes "Added 3 recipes, removed 4
recipes" with 0 failed, and no "Couldn't load tag ftb:era" line stood in `latest.log`. 648
cases, twelve red: the pack's own nine (one AE2 job test that was red in earlier runs was
green in this one; why was not looked into) and the first script's three. None from the era
script: `everythingTheModAddsCanBeMade` named the card and nothing else. The same tree
without the scripts: "All 648 required tests passed" under `-Pcompat` at the pack's four
versions, "All 547" under `-Pbare` and in the default run.

- **One unknown id drops a whole era tag, and that tag is the PACK'S**: every item the pack
  put into `ftb:era/modern` would lose its era with ours. The era script filters its ids
  through `Item.exists` and logs "no such item, left out of its era"; the build's gate
  `checkThePackScriptGivesEveryItemOneEra` kept the lists the mod's own.
- In this server the era tags held our items only (the pack's datapack that fills them is
  not among the mods), so what the pack DOES with an item of each era was not seen.

### FTB Materials: the pack's unifier, and why 648 green tests missed it (2026-12-21)

Symo, an hour into his first session: "why are the dusts not changed to the ones of the
modpack when availible??" The pack unifies with FTB Materials (`ftb-materials-21.1.4.jar`),
not Almost Unified. At recipe load it rewrites every recipe's JSON: a `"tag"` on its list
becomes `"item"` with the pack's one item, an `"id"` or `"item"` on its list becomes the
pack's item, and `c:ores/<x>` becomes `ftbmaterials:ores/<x>`. The list is
`config/ftbmaterials/unifier-db.json` plus every file of `config/ftbmaterials/unifier/`.
Our items were on no list, so our recipes took the pack's dust and steel and made our own,
which went into nothing: the first machine's steel could not be made into a Machine Casing.

- **The whole-server-set run had the mod and not its list.** `run/gametest-compat/config/`
  holds only what the mods write on a first start; `unifier-db.json` is the PACK'S file, so
  FTB Materials loaded an empty list and changed nothing. Every pack-compat run so far said
  nothing about unification. Before such a run: copy the instance's `config/ftbmaterials/`
  (and `ftbmaterials-startup.snbt`) into `run/gametest-compat/config/`, with our
  `unifier/actualgenerators.json` in it. Then the tests that put OUR dust or steel into a
  machine are red by design, and `everythingTheModAddsCanBeMade` should name the 42 replaced
  items and nothing else. NOT RUN yet.
- The same goes for any pack config a mod reads its behaviour from: a run among the pack's
  JARS is not a run of the PACK. `design/continuum-2-balance.md` section 8 read the pack's
  KubeJS and era tags; `config/` was not walked.
- The fix: `design/continuum-2-balance.md` section 10; how it went into a server, section 6 of
  the `RUN_GUIDE.md`.

### An era tag is not a gate: the pack's ladder and our steel (2026-12-21)

Symo, a few hours into the first session: "we need more fixes, our steel is way easier, the
resonance crusher is also broken (in terms of gating/easy access earlier) and many things
more i didnt even see yet". The balance note had read the pack and written "Steel is a
Prehistoric item in the pack ... nothing to do", and the era script had put the Machine
Casing, the Resonance Crusher and the Hydrostatic Generator into the Prehistoric list.

- **The mistake: the item's era was compared, never the route to it.** `ftb:era/...` tags
  decide what an AE2 network, the Time Vault and a quest hand over. Nothing about MAKING
  reads them. The pack's steel is a Prehistoric item at the end of a quest line (bronze,
  boiler, coke, Steam Blast Furnace, seven iron dust an ingot); ours was two iron dust and a
  blend in a box of bricks, and the casing of every machine of ours was that steel.
- **How to read a pack for this**: for everything of ours that makes or opens something,
  find the pack's own recipe for the same thing (`kubejs/server_scripts/recipes/`, the mods'
  default recipes, a walk over the data pack's recipes for what makes the item) and the QUEST it stands
  behind (`config/ftbquests/quests/chapters/`), then compare the first machine on each route
  and what a unit costs. The pack removes what it does not want: 145
  `minecraft:smelting` removals for dusts in `mi_materials.js`, `neoforge:none` files for
  every other mod's ores in `datapacks/ftb.zip`. Each of those is a rule our mod broke
  beside it.
- **The pack's root `datapacks/` folder is a data pack source** (FTB Obsidian,
  `Obsidian.DATA_PACKS_PATH`; read off the class, not run): that is where `ftb.zip` sits and
  where our ores-off pack goes. A biome modifier is read at server start, so a restart and
  not a `/reload`.
- **The pack's item for a tag is not always the unifier list's**: `c:silicon` is
  `ftbmaterials:silicon_gem` in `unifier-db.json`, and the pack's `silicon.js` then puts
  Modern Industrialization's Silicon Ingot wherever the gem is taken or made. The materials
  fix of the same morning mapped our Silicon onto the dead gem.
- The fix, his four picks and the calls inside them: `design/continuum-2-balance.md` section
  11; its gate was `checkThePackGatesFitTheMod`; how it went into a server: section 6 of the
  `RUN_GUIDE.md`. NOT RUN in a server by us.
  With the gates script in a whole-server-set run, the tests that make our steel, tungsten
  or silicon, craft a casing out of bare steel or smelt a dust are red by design; which ones
  is not recorded yet.

### A removal is read both ways: the Hammer, the crusher's gems and its bonus (2026-12-22)

Symo, a day into the pack: "does the resonance cursher have the diamong recepie removed?"
and then "remove diamond and emerald and set the bonus to 0, also remove hammer recepies".

- **The comparison had read the recipe and not the config.** The option he picked on
  2026-12-21 said the crusher's two diamonds an ore were "the pack's own electric rate". A
  tuned crusher pays `tunedBonusPermille` on top (250 as shipped), and a raw ore gave two
  dust where the pack's macerator gives one and a half. A yield of ours is the recipe times
  every config key that multiplies it.
- **That key is not a script's.** KubeJS reaches recipes and tags; a balance number of ours
  is the server's `config/actualgenerators-server.toml`, one line he edits with the server
  stopped. Nothing in `pack/continuum-2/` can carry it.
- **A recipe taken out is read both ways**: what still MAKES each thing it made, and what
  TAKES that thing. With the Hammer's recipes out, our Calcite Dust comes out of the crusher
  only, the crusher needs a Machine Casing, the casing a Refractory Bricks block, and the
  bricks calcite dust. No loop, because the bricks take the tag `c:dusts/calcite` and Modern
  Industrialization's Calcite Dust is in it: the pack lays Calcite Ore in
  `ore_vein/prehistoric/lapis.json` and `mi_materials.js` crushes it in two macerator steps
  at 2 EU a tick (read off the files, not seen in a game). The gate reads the first half
  since that day (an item a removal made is still made, the unifier's, or hidden); the
  second half, a taker left with no route, is read by hand.
- **A gate's failure branch runs only when it fails.** The new check was green, and both
  mutations were red with `No signature of method: java.lang.String.positive()`: its message
  line began with a `+`, which Groovy reads as a new statement. A green run never reaches
  that line. The red counted on the second try, with the check's own message.
- NOT RUN in a server or a game. `design/continuum-2-balance.md` section 11, the addendum.

## NOT covered

- Every mod of Infinity Legacy II with a store, a mover or a claim is in the run since
  2026-12-12 evening. Table rows only, no rig: Integrated Tunnels (it moves nothing until its
  network is set up through that mod's own part data; left out on 2026-12-18 as the least
  news for the most rig, our faces being served by six other movers already), Oritech's
  small storage and machines, and of Just Dire Things everything but the inventory holder
  and the first generator.
- Almost Unified is not in the run: what it does in the pack is read from its config and its
  classes ("Almost Unified in Infinity Legacy II" above), never seen.
- Industrial Foregoing's machines but the Resourceful Furnace: table rows only.
- Other mods' pipes and cables on OUR machines' faces beyond Pipez, Mekanism, Flux Networks,
  LaserIO, Super Factory Manager and XNet: Integrated Tunnels, Oritech's pipes, Create's funnels. A pipe that takes its
  rate a tick is read by the stand-ins of `PerTickStoreTests`, not by those mods.
- Whether the building gadget takes a FILLED hatch item for a bare hatch state, and the
  Exchanging Gadget on a block that wears a pad (`pads-and-builders-tools.md`).
- CI does not run it: the run downloads the pack's jars and is local only (`.claude/rules/pads.md`, HAZARD).
- Anything a client shows: the run is a server.
- The pack's own KubeJS recipe changes, and recipes the materials report cannot read (counted
  per type in its last row).
