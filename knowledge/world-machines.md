---
name: world-machines
description: "The Block Shifter, the Pump, the Harvester and the Arc Pylon as built: one box per machine whose edge is the tier's, a pass that looks a slice a tick and then sleeps until AreaWatch says something changed, the job and its outcomes, how a pool that never runs dry is told from a puddle, how a tree is told from a house, the pylon two blocks tall, the measured cost, and what the tests caught"
metadata:
  type: project
---

# The machines that work in the world

LIVING: when the code changes, this file changes in the same commit. Symo's picks word for word are
in `design/world-storage-tools.md` sections 5 to 7, what was built otherwise in section 8. The
rules stand in `.claude/rules/world-machines.md` beside their gates. Package `world/`.

## The classes

- `AreaMachineBlockEntity`: a `MachineBlockEntity` with a `WorkArea` (a size and an offset for
  x, y, z; the numbers a player set are kept, `area()` answers them cut to the tier's edge), a mode, a
  placer, up to nine output slots, a `MachineTank`, and what a Config Card carries (`learned()` as
  lines: `area=5,1,5,0,2,0`, `mode=drain`, the Shifter also `kind=minecraft:stone`). The edges are
  `world_machines.areaEdgePerTier` (5 / 9 / 13 / 17 / 25 / 33). Until a player sets an area it is the
  machine's `firstArea(front)`.
- `SearchingMachineBlockEntity`: the three that look for blocks. `ArcPylonBlockEntity` looks for
  mobs and is an `AreaMachineBlockEntity` alone.
- `machine/AreaWatch`: who watches which chunk (the multiblock controllers use it too). The game tells it of a change through `NeighborNotifyEvent`
  and `CropGrowEvent.Post`, and of bone meal; a change inside a machine's box is one look at one
  position (`noticed`). A change is not looked at in the tick it is told, only noted.
- `TreeFeller`: a tree from its lowest log up. `ArcPylonBlock`: foot and ball.
- Windows: `AreaMachineMenu` and `AreaMachineScreen` with the **Area** tab on the right edge;
  `AreaPreview` / `AreaPreviewRenderer` draw the box in the world, `ArcRenderer` the arcs an
  `ArcPayload` brings.

## A pass and a job

A pass goes layer by layer and chunk by chunk through the box, at most 1,024 positions a tick, a
section whose palette holds nothing of use counted as sixteen. It stops when it has a batch. The
batch is the job: its positions are fixed, its time runs as a share (`WHOLE_OPERATION`), and when it
is up each position answers `DONE`, `GONE`, `REFUSED`, `NO_ROOM` or `MORE` (a large tree is spread
over ticks, 64 blocks each). `NO_ROOM` waits asleep for a free slot. A refused position is asked
again after a minute; three refusals that still stand in one chunk and the machine takes the rest of
that chunk for refused as well (`RefusedPlaces`). A saved job names the place it was begun at: a
machine that comes back elsewhere drops it.

After a pass that found nothing the machine sleeps. It looks again when `AreaWatch` tells it, or
after 600 ticks for what the game tells nobody.

Measured (`AreaMachineTests.theLargestAreaIsLookedThroughInTwoSeconds`, 2026-12-23): a box of
33x33x33, 35,937 positions, is through in 23 ticks at 12 µs a tick; asleep it costs 30 ns a tick; a
block that changes inside the box costs 60 ns, one elsewhere in a watched chunk 43 ns.

## The Pump: what never runs dry

"Pump" leaves the world as it is, so it may only draw where the game would put the source back (the
rule of `FlowingFluid.getNewLiquid`, asked before instead of after): a fluid that makes sources, two
sources beside it, and something solid or another source under it, which is what a 2x2 or the middle
of three in a row has. Everything else counts only when its pool has more
than `endlessPoolSources` (10,000) sources, and is counted again every `lookAgainTicks`, a slice an
operation, for a pool can be drained. "Drain" goes from the top layer down and from the outside in,
so that a pool does not run into its own hole, and when the last source is gone the edges are told
so that the flowing rest dries.

Two defects the tests caught, both before the first commit: the size of small pools was counted by
walking the whole box once per puddle (now each pool is counted once a pass, known by its corner),
and flowing water stayed for up to thirty seconds after the last source (now the pump looks once more
at once).

## The Harvester: ripe, sown, felled

Ripe is what `CropBlock` says; the tag `harvested_at_full_age` names plants with an age of their own,
`harvested_as_column` sugar cane and its like; berries are picked and a melon taken off its stem. The
seed comes out of the drops; a plant whose drops hold none goes without one. A tree is logs with
their own leaves over them that stand on earth: a house of logs has none, a mangrove stands on roots
and a huge fungus on nylium, and those three are left alone. The sapling goes where the lowest log
was, four for a trunk of 2x2, whether the leaves dropped one or not, and only by the machine that made
the last cut. A tree begun is cut to its end, over a load and over an area set anew; one whose wood
reaches the edge of what is loaded waits whole. How a tree is told from the house
beside it is in [The tools and the Arc Suit](tools-and-suit.md).

## The Arc Pylon

Two blocks tall since Symo's "maybe we make the arc pylon 2 high?" (2026-12-23). The foot has the
block entity; `MachineBlock.mainPosOf(state, pos)` leads every click, wrench, card and break there, and
the Jade plugin leads the tooltip there (client only, nothing tests it). What dies while a pylon
strikes dies of it (`striking`; the arc names no attacker, for a named one is what every survivor
goes for): the drops go into its slots, the experience into its tank at 20 mB a point as Liquid
Experience (`c:experience`), and a click on the tank with an empty hand drinks it.

The kill is a player's, so blazes drop their rods, and no player's: `lastHurtByPlayer` is a stand-in of
its own (`NOBODY`). Until 2026-12-24 it was the placer's stand-in, which has the placer's
id, and the game keeps advancements and statistics by id: a placer who was online got "Monster Hunter"
for every mob. Claims are still asked as the placer.

A claim guards a player in two places. `AttackEntityEvent`, the placer's blow, is one. FTB Chunks lets that
one pass and judges the damage: `FTBChunks.onLivingHurt` looks whether the damage names a player, and at the
chunks both of them stand in (`pvp_mode`, default always). An arc that names nobody went through every claim
without PvP. So at a player, and only there, the arc names `NOBODY`, standing at the ball
(`ArcOfNobody`): no mob is struck by it, so none has anybody to go for, and who had hurt the player before is
put back, for their wolves. Damage that is refused counts as a claim's no: that player is left alone for
`AREA_REFUSED_TICKS`. The death message is the game's own, "was struck by lightning while fighting Arc
Pylon", with the block's name in it, so each player reads it in their language. A player who has just joined or
come back is no prey for three seconds (`isPrey`, `spawnInvulnerableTime`): the game refuses all damage then, and
the pylon took that for a claim's no and left them alone for a minute.

Four modes since 2026-12-24 (`design/world-storage-tools.md`, section 8): hostile, all, everything,
players. A struck player's items and experience lie where they died, so the pylon does not look at its
slots for a player: with full slots "Everything" goes on at players and spares the mobs, and the
window and Jade say "Output is full" though it is at work (`halt()` overridden; everywhere else a reason is said
only by a machine that stands still). PvP off means no player in any mode, with a line of its own when that
leaves it nobody (`Halt.PVP_OFF`).

`whatTheDeadLeaveIsInItsSlotsAndItsTank` was red once in a run (r284, "Expected the helmets it got to
be 1, but was 0") and green in every one since. The likely cause, not confirmed: the creeper stood at
the edge of the area and its helmet flew out. The mob stands beside the pylon now and the rig
says in its own words when the helmet rolled out.

## Fluids by a machine's own pass

These were the first one-block machines that push a tank. `MachineBlockEntity.autoIoFluids` does it at the
transfer interval, and every tick for a neighbour that takes only a tick's worth (`perTickFluid`), as
items and energy had it before. Gates: `PerTickStoreTests.everyTankThatPushesFillsAPipeAtThePipesRate`,
`PerTickStoreTests.everyTankThatPullsDrainsAPipeAtThePipesRate`.
