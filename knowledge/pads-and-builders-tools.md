---
name: pads-and-builders-tools
description: "2026-12-16: pads laid by Building Gadgets 2 and Construction Sticks. A plate set into the world as a bare state held no pad, and the stick aimed at a pad's edge stood the next pad on the pad. What each tool calls (read from its classes), the rules a pad now keeps however it arrives, who owns a pad nobody placed, what a pad moved with its data does, how to drive both tools on a test server, what ran (both real tools, on the -Pcompat server) and what was never run. 2026-12-18: the Cut and Paste Gadget itself: a row of machines cut out lost every pad five ticks before the gadget reached it; a pad now waits on the gadget's stand-in block (tag pad_host_stand_ins); how the gadget cuts and pastes, read from its classes, and which reading was wrong"
metadata:
  type: project
---

# Pads and the builder's tools

Symo, 2026-12-16: "does placing the pads work with like a building gadget/builders stick? like on
a big wall of machines or smth?" and then "how can you fix them tho? with like compatibility
code? like how". Nobody had tried it. The gametest rigs put a pad down with `helper.setBlock` and
`addFace`, which is exactly the step a tool leaves out, so 462 green tests said nothing about it.

There is no compat code and no dependency. Both tools place a block through calls every block
has, in an order of their own; the fix is the pad answering those calls rightly whoever makes
them.

## What the two tools call

Read from the classes of the pack's jars (Construction Sticks 1.4.1, Building Gadgets 2 1.3.9).

**Construction Sticks.** `ItemStick.useOn` builds a `StickJob`. What it lays is the block item in
the OFF hand, else the item of the block looked at. From the spot in front of the clicked face it
walks the plane and keeps every spot whose block BEHIND it is the same block as the one looked
at, up to the stick's limit (iron 27). For each: a place context whose clicked block is the SPOT
ITSELF and whose face is the one the player looks at, `canPlace`, `getStateForPlacement`,
`canSurvive`, its block-entity list (the pack's config refuses `chiselsandbits`, `mekanism`,
`waystones`; a pad is allowed), a refusal where an entity stands in the spot, then
`setBlockAndUpdate` and `setPlacedBy`. A spot farther than `MaxRange` (100 in the pack's config)
from the player's FEET is refused. A container opens on a plain click, so on a wall of machines
the stick is used crouching.

Read off those calls, `onPlace` runs before `setPlacedBy`, the other way round from a hand. It
does not: the stick is an item use, and NeoForge wraps every item use in its block capture
(`CommonHooks.onPlaceItemIntoWorld` sets `Level.captureBlockSnapshots`, `LevelChunk.setBlockState`
then leaves `onPlace` out, and the hook calls it for every captured block after `useOn` returns).
So the real stick arrives in a hand's order, `setPlacedBy` first. It showed in a mutation: with
the claim of a pad that "arrived this tick" taken out, the class test that imitates the call
order went red and both tests with the real stick stayed green. The call order is still what a
tool gets that places from a tick or a packet, with no item use round it.

**Building Gadgets 2.** `BaseGadget.use` casts a ray from the eyes (32 blocks in the pack).
Crouched, the building gadget takes the state it looks at, with every property but a short deny
list (ages, `waterlogged`, `lit`, `open`): a pad's six plate booleans are KEPT. Uncrouched, its
mode collects spots; the surface mode keeps a spot when the gadget's state `canSurvive` there and
the block behind the spot EQUALS the block looked at. The spots are QUEUED; a handler on the
server tick (`ServerTickHandler`) finds the player by id in the server's player list (no such
player: the build is dropped) and, per spot, asks the state's `canSurvive` AGAIN (a spot that
fails goes on a retry list), takes the state's loot drops out of the inventory (one pad a
plate) and 50 FE, puts a render block down and, some ticks later, sets the real state with
`setBlockAndUpdate`. It never calls `setPlacedBy`, and its place event fires on the block below
before anything stands. The cut and paste gadget sets the state and loads the saved block-entity
data into it in the same tick.

Within reach, a plain click with either tool on a barrel opens the barrel, as with any item.

## What was wrong

Six class tests, written first and all red (`PadPlacementTests`, each with its own message):

- A pad state set into the world held no pad: the block entity makes a `PadFace` only in
  `setPlacedBy` and from a save. A gadget-laid plate was a plate nothing could be done with.
- Aimed at the EDGE of a plate (the stick along a row of pads; a hand, too), the new pad faced
  the plate: a pad standing on a pad, with nothing behind it.
- A click on a plate could add a pad on the far side of that plate's own block.
- A pad's data loaded into a pad block that already stood (the gadget's paste, `/data merge`)
  changed the faces and told the network nothing.
- A pad nobody placed had no placer for good, so a network never took it off when its linker
  lost access.

## The rules now

- A plate that arrives as a bare state holds a pad for every plate it shows
  (`LogicPadBlock.onPlace`, `LogicPadBlockEntity.matchState`; again from `onLoad`).
- A pad stands on a machine, never on a pad (`LogicPadBlock.canStandOn`). Aimed at a plate's
  edge the new pad goes beside it, on the block behind its OWN spot (`facingAt`); aimed at a
  plate's front nothing goes; a click on a plate never adds a pad on that block's far side.
- `canSurvive` is strict: at least one plate, and something to stand on behind each. The gadget
  asks it before it takes a pad out of the inventory, so it never pays for a plate that would
  fall off. The cost: a cut and paste of a pad block to a place where a host is missing drops
  the pads as items there.
- `setPlacedBy` makes the pad when none is there (a hand, and the real stick), and otherwise
  claims only a pad with no placer that arrived in the same tick (`PadFace.arrivedAt`: a tool
  that sets the state outside an item use and names the placer after); then it applies the card
  in the off hand as a hand placement does.
- A pad nobody placed is the first player's who links it, by the picker or by pasted settings
  (`LinkNetworkManager.join(face, id, by)`); the same for an Energy Injector.
- A pad moved or copied WITH its data (the gadget's cut and paste, `/clone`) stays on its
  network at the new place; the trust boundary is the claim, as for any block a tool moves.
  Data loaded over a standing pad drops nothing of what stood there (a `/data merge` that
  changes nothing would otherwise make items); a face in the data that the state does not show
  comes off onto the floor with what it held (`loadedWhereItStands`).
- A pad cut out of the world with its data leaves its network without a word. The next pass
  drops it from the record and works the centre out again (`loadedPads`), so the pads left
  behind are not measured from a place where nothing stands.
- `updateShape` is unchanged: a pad whose host BECOMES a pad block stays
  (`aPadOnABlockWithNothingBehindItStaysWhenThatBlockBecomesAnother`).

## What a tool cannot do

- The stick cannot put a second pad into a block that already holds one: its own check asks
  `canBeReplaced` with a context for stone. By hand it goes.
- The gadget lays block by block; a pad whose machine is not there yet costs nothing and is
  tried again on a later tick. A "build to me" line away from a wall could stand a pad on the
  gadget's own render block; not handled.
- Whether the gadget takes a FILLED hatch item for a bare hatch state was not looked at.

## Driving the tools on a test server (`BuildersToolTests`, `-Pcompat`)

- The stick: `player.gameMode.useItemOn` with the stick in the main hand, crouched.
- The gadget: `player.gameMode.useItem`, with the player moved so the eyes are on the block. Its
  ray uses a partial tick of nought, which reads the position and rotation of the tick BEFORE:
  `moveTo` sets both, and the head needs `setYHeadRot` and `yHeadRotO` as well.
- The gadget's mode and range are data components (`buildinggadgets2:gadget_mode`,
  `gadget_range`); a client sets them in the gadget's screen and the server has no gesture for
  it, so the test sets them by registry id. The state it took is `gadget_blockstate`. Its charge
  goes in through the item energy capability.
- The real block comes some ticks after the use: wait for it, never count ticks.
- Two things a test player lacks, each of which made a first run red for the rig and not for the
  pads. The stick measures its range from where the player STANDS, and `LogicPadTests.testPlayer`
  stands wherever the constructor put it: `standBy` moves it to the rig. The gadget's tick
  handler looks the player up in the server's player list, where a test player is not:
  `knownToTheServer` puts it into `PlayerList.playersByUUID` by reflection and a
  `GameTestListener` takes it out when the test passes or fails. A real join
  (`placeNewPlayer`) greets every mod through a mock connection and makes the player creative,
  which pays for nothing.
- The two jars the run resolves are the pack's by sha1 (`gradle.properties`,
  `compat_curse_mods`).

## The Cut and Paste Gadget (2026-12-18)

What Building Gadgets 2 does, read from its classes (2.x at the pack's version) and then seen
on the `-Pcompat` server unless a line says READ:

- **Cut.** The box between the two corners, top layer first, each layer in the game's own
  order (x fastest, then z). One position a tick under sixty positions, five a tick from
  there, up to fifty for the largest cuts. One position: the block entity's whole save is
  kept, the block entity is removed (so the block's `onRemove` finds nothing to drop), the
  block becomes air without a neighbour update, and then a RENDER BLOCK
  (`buildinggadgets2:render_block`) stands there for twenty ticks, shrinking, before it
  becomes air. A block in `c:relocation_not_supported` is left where it is.
- **Paste.** Use on a block lays the box above it, in the cut's order. One position: if the
  state cannot survive there yet it goes to the back of the queue ONCE (`retryList`), so a
  pad whose machine is not laid yet is laid after it. A render block with the target state
  and the saved data stands for twenty ticks, then `setRealBlock`: `canSurvive` again (a
  state that fails here is dropped as its loot and its saved data is thrown away), then the
  block is set and `loadCustomOnly` puts the data into its fresh block entity.
- **What that did to pads.** Cutting hosts before pads (pads on the south face of a row, or
  under their machines): every pad was told its block had become another block, looked again
  `SETTLE_TICKS` (5) later, found a render block that offers nothing and came off, a tick
  before the gadget reached the first of them. Nothing was lost and the row arrived bare:
  `[compat] gadget wall (row of six, pads south): 6 pads; 6 came off during the cut; after
  the paste 0 stand with 0 upgrades in them, 6 pads and 6 upgrades lie about or are carried`.
  A pad that comes off is a plain pad item: what it held lies beside it, its settings are
  gone.
- **The fix.** A stand-in is not the new block yet. `PadFace.lostItsHost` answers "no" while
  the block behind the face is in `actualgenerators:pad_host_stand_ins` (datagen, one optional
  entry, the gadget's render block; a pack adds its own). The pad is told again when the
  stand-in becomes air (it comes off, as before) or a block (the old rule: it stays if the
  block offers something or the pad never served anything). After, the same
  row: `0 came off during the cut; after the paste 6 stand with 6 upgrades in them, 0 pads
  and 0 upgrades lie about or are carried`.
  The gate is the row rig (`-Pcompat` only); no test of the plain run can reach the line,
  the tag being empty without the gadget.
- **What is still as it was.** A pad the gadget reaches more than twenty ticks after its
  machine sees the stand-in become air and comes off as an item with what it held. SEEN
  2026-12-18 on a floor of twenty-four barrels with the pads UNDER them (the gadget takes the
  barrels' layer first, a position a tick, so pad i is reached at tick 24 + i and its
  barrel's stand-in is air at i + 20): `[compat] gadget wall (floor of 24, pads underneath):
  24 pads; 24 came off during the cut; after the paste 0 stand with 0 upgrades in them, 24
  pads and 24 upgrades lie about or are carried`. Nothing is lost; the settings are. The rig
  `aCutAndPasteGadgetLosesNothingOfTwentyFourPadsUnderTheirBarrels` holds the "nothing is
  lost" half. READ, not seen: the same for a single row of 21 to 29 machines with their pads
  behind them in the gadget's order, or more than a hundred positions at five a tick. Pads
  the gadget reaches BEFORE their machines (on top, or on a side it walks first) are not
  touched by it. The fix would be a pad that, its host gone from stand-in to air, waits a
  bounded time for the gadget before it comes off (the gap is the size of the layer minus
  twenty ticks at a position a tick); it leaves a pad hanging on nothing for that long after
  any stand-in goes to air, so the wait and its length are Symo's pick. Not built. The Exchanging Gadget
  stands the same render block where it swaps a block, so a pad on a chest exchanged for a
  barrel should now stay (READ; no rig).
- **A reading that was wrong.** Pads on TOP of a floor of machines are laid before their
  machines, and the read said every pad laid more than twenty ticks early is dropped bare
  and its filter and upgrades destroyed. The rig did not show it, before the fix or after: `floor of 24,
  pads on top: 24 pads; 0 came off during the cut; after the paste 24 stand with 24 upgrades
  in them, 0 pads and 0 upgrades lie about or are carried`.
  The retry above is why; it was not read until the rig stayed green. The rig stays as the
  gate that nothing a pad holds is lost in a paste.
- **Driving it on a test server.** The gadget's mode and corners are data components
  (`buildinggadgets2:gadget_mode` `buildinggadgets2:cut` / `paste`, `copy_start_pos`,
  `copy_end_pos`); a use sets the start, a crouched use the end, and the cut itself is the
  packet's `GadgetCutPaste.cutAndStore(player, gadget)`, called by reflection. A paste is a
  use looking DOWN at the block under the new place; a test without sky has a barrier
  ceiling one above the room, so the eyes go inside the room, and the floor of a template is
  its layer 1. After a paste the gadget is back in cut mode. The one-barrel rig drives the
  gestures; the wall rigs set the corners as components.
- **Two lines put a pasted pad on its network**, and either alone does: `loadedWhereItStands`
  (the data loaded into the standing block entity) and `onLoad`'s refresh, which NeoForge
  runs on the block-entity pass AFTER the paste. The one-barrel rig stays green with either
  taken out; it takes both out at once to make it red.

## What ran, and what did not

2026-12-16, `-Pcompat`: "All 549 required tests passed", among them `BuildersToolTests`. An iron
Construction Stick, crouch-used on the front of one barrel of a row with pads in the off hand,
laid a pad on every barrel, each the player's; used on the top edge of a pad with a Config Card
in the off hand it laid the next course, on the card's network and label. A Building Gadget that
copied a pad, in surface mode, used on a bare barrel of a wall of six, laid a pad in front of
every barrel, one pad out of the inventory each, FE spent, nobody's until the player linked one,
and the wall then carried cobblestone.

Seen red, each with its own message: the six class tests before the fix; `canSurvive` made
lenient (two tests), `replaced` left out, the centre not worked out again on a new pad and after
a cut (one each); `matchState` switched off (the gadget test: "shows a plate and holds no pad
for it"); `facingAt` switched off (the stick's course test: "laid no pad ... minecraft:air is
there"); the claim of a pad that arrived this tick left out (the class test only, see above);
no placer written at all (the stick's row test, "3 wrong: ... has the placer null, not the
player", and the hand's; the course test stays green there, rightly: the card in the off hand
puts the pad on a network, and a pad nobody placed is its first linker's).

2026-12-18, `-Pcompat`: "All 580 required tests passed", with three rigs of the Cut and
Paste Gadget in `BuildersToolTests`: one barrel and its pad cut and pasted two blocks on (the
pad on its network, receiving only, its placer's, the network counting it again, a second lot
arriving); a row of six barrels with a pad and an iron tier upgrade each (every pad standing
again with its upgrade in); a floor of twenty-four with the pads on top (every pad and
upgrade accounted for).

Seen red, each with its own message: the row rig before the fix and again with the stand-in
ask taken out of `lostItsHost` ("of 6 pads 0 stand on their barrel again, 0 with the upgrade
in"); the one-barrel rig with `loadedWhereItStands` and `onLoad`'s refresh both taken out
("the network counts 1 pads with both standing again"; green with either one alone, two runs).
Never red: the floor rig, which guards a loss the gadget's own retry prevents.

2026-12-18, later, `-Pcompat`: "All 581 required tests passed", with the fourth rig, the floor
of twenty-four with the pads UNDER the barrels. Written to say every pad stands again, it was
red on its first run with its own message ("of 24 pads 0 stand on their barrel again, 0 with
the upgrade in"): the limit above, seen. It now holds only that nothing is lost, and that
half is red with the upgrades left out of `LogicPadBlockEntity.dropContents` ("Expected the
upgrades lying about after the cut, one for each of the 24 pads that came off while it ran
... to be 24, but was 0"; six tests of `PadLifecycleTests` red beside it for the same line).

NOT RUN: either tool in a game client; a stick or gadget in a claim (the claim tests ask
through the same place event, `FtbChunksClaimTests`); a single ROW long enough for the
stand-in to run out (a floor is seen, above); the Exchanging Gadget on a pad's block. READ
off Building Gadgets 2 for that last one: the gadget leaves a block with a block entity alone
unless its "affect tiles" setting is on (`BaseMode.isExchangingValid`), so as it comes it
swaps no machine under a pad.
