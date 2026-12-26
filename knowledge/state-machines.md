---
name: state-machines
description: "LIVING, 2026-12-26: the questions every state machine of the mod is read against (what leads out, what wakes it, what stays set, what is saved half-way, whose place it means), what each one had wrong, and the helpers that hold what several of them share"
metadata:
  type: project
---

# The state machines, read against one list

Symo, 2026-12-26: "review all state machines, maybe move repeated code into helper methods and all that". A machine here is
a block entity with a job that lasts longer than a tick: what it is doing, why it stands still, what it owes.

## The questions

1. **What leads out of each state?** A state only one event can end is stuck when that event does not come. Name the event
   for every one, and what happens when the thing it waits for is gone.
2. **What wakes it?** Asleep, blocked, refused, out of room: each has a change that ends it, and the change has to be told.
3. **What stays set from the job before?** Every way a job ends (done, called off, area set anew, block taken down) clears
   the same fields.
4. **What does a save in the middle keep?** Two fields that only mean something together are still saved each on its own;
   the reader sorts out a half.
5. **Which place does it mean?** A saved position is an absolute one. A machine another mod carried elsewhere with its data
   must not go on working at its old place.
6. **What says why?** The reason in the window is the state's own, not the one looked at last.
7. **Is the tick held by redstone the same as no tick?** What works off an event has to ask too.

## The one-block machines

| Machine | What was wrong | Now |
|---|---|---|
| Impact Dynamo | full or without a slot it said "no impact"; held by redstone it caught blocks all the same | says which; catches nothing while held |
| Photovore | the 32 nearest lights were refused: it never saw the one behind them, and said there was no light | refused lights are left out, and it says "claimed" when they are all there is |
| Arc Pylon | a tank over its size had less than no room, which was taken off the experience as a gain | `MachineTank.room()` is never negative |
| Harvester | a tree half cut when the chunk went, or when its area was set anew, kept its stump and got no sapling | the cut is saved and carried through |
| Harvester | the sapling of the tree before went under a tree that names none; a trunk somebody else took got a sapling | a sapling belongs to one cut, and is set when that cut is done |
| Harvester, tools | a tree over the edge of what is loaded made the chunk next door | it waits whole |
| Pump | a pool once counted endless was endless for good | counted again in slices, every `lookAgainTicks` |
| Pump | with its tank full it said another fluid was in the way | says it only of another fluid |
| Block Shifter | what it was learning went on after the operation ended | ends with it |
| All four of the world | a job saved at one place was carried out from another | the job names the place it was begun at (`JobAt`) |
| All four of the world | a chunk with three refusals was left alone as long as any new one came | each chunk is counted from the refusals that still stand |
| Surge Bank | two banks side by side level out all the time, and each took that for use: neither ever leaked | use is told on from bank to bank, levelling is no use |

## The multiblocks

A box, its hatches and its lot are three states that end each other: a box that no longer stands lets its hatches go, and a
lot goes on when a box stands again.

| Where | What was wrong | Now |
|---|---|---|
| Looking for the box | only casings, hatches and a neighbour turned to air told the controller: an array whose copper core was laid last, or a furnace whose middle was dug out from afar, never stood | the controller remembers the one place that kept it from standing and is told of a change there |
| Build | a press with nothing left to lay did nothing | it looks again |
| A half taken down | the box half down went on being remembered after its last wall was dug out by hand: the controller could not be turned for good | asked of the blocks, not of the memory |
| Loading | a CONTROL hatch in a chunk that came later was not read until its signal changed | read at every look |
| Loading | a place in a chunk that is only in memory was read, filled and emptied; what went there could be lost or doubled | left alone, and the look made up for once the chunk is back |
| Loading | a box at the edge of what is loaded was looked for in the chunk next door, which the server read or made on the spot | the count ends at the edge |
| A controller moved by another mod | it stood at once, for the box at its old place | a box that does not hold the controller is dropped |
| A lot | begun in a large box and finished in a small one it cost more a tick than the buffer holds: it stood still for good | the buffer is as large as the lot needs until that ends |
| A lot | two results were promised the same empty slot; the second had no room when the lot was done | room is counted for all results together (`HatchItemView.roomFor`) |
| Hatch, Crate | what a store gave beyond what was asked and found no room was gone | it goes back where it came from (`Movers.pullSlot`) |
| Hologram | one of a resize that only adds went on being drawn after it was built | gone when another box stands. HAZARD: client only, no gate |

What a hatch view counts is walked hatch by hatch, not slot by slot from the first (`HatchItemView.handlers`): with h hatches
of s slots that is h x s steps a count where it was up to h x h x s.

## The pads and their networks

| Where | What was wrong | Now |
|---|---|---|
| A pad at the edge of a chunk | the block it sits on can be in a chunk that is only in memory: what went there could be lost or doubled | the pad is away while its block is |
| A network's list | a pad that came back with another network's id stayed on the old list as well | a network keeps only what says it is on it |
| A network's list | pads of a chunk that went and came back between two passes were missing until something else woke the network | what a pass left out is looked for by the next |
| A pass | a wake that came during the pass was written over by the pass's own "next at" | the network runs again on the next tick |
| Redstone | the level a pad last read was not saved, and was read only at the next change beside it | saved, and read when it loads |
| A network at the edge of what is loaded | a chest it filled told the comparators beside it, two blocks on through a wall, and that loaded the chunk beyond at every send | it works in no chunk of the last ring, where the game ticks no machine either |
| Redstone out | telling the blocks around a pad or a redstone hatch read them, and at the edge of what is loaded that loaded the chunk beyond, at every beat of a clock | told when everything around is there; the level itself is set at once |
| Delay | a shorter Delay waited out the old one first | counts from the last send |
| An injector | pasted with its data it was linked, and on no network's list | it signs on like a pad |
| AE2 patterns | a pad out of its network's reach held up the pads that were in it | only a pad in reach takes a pattern |
| The pad's window | on the client the number steppers asked for the first channel and the first tab | the open ones |
| The picker | a press sent a row number: on a list that had moved on it met another network | a press names the list it was made on |
| The picker, the overview | stayed open after the pad or injector they were opened at was gone | close with it |
| A Filter in the off hand | an entry the server turned down went on being shown | sent again |
| A typed label | one this window did not know took the settings over the pads that wore it | takes the label's settings for this pad alone. HAZARD: client only, no gate |
| A typed label | given twice in one window it was new to it both times, and what was set in between was put back unasked | the window knows what was given in it, and asks which way |
| The overview | could show a pad that is on another network by now, with its label and channels | only the network's own |

By design a pad does not hear another pad's redstone: `LogicPadBlockEntity` mutes them all while one of them reads, or two
pads beside each other would hold each other on for good.

## What they share

- `MachineBlockEntity`: `mayRun()` (redstone), `slots(count, takes)`, `loadSlots`, `spillAll`, `contentsChanged()`.
- `machine/InOutMachineBlockEntity`: a machine with slots in and slots out.
- `machine/LeftAlone` (what was refused, for a minute) and `world/RefusedPlaces` (the same with the rule of three a chunk).
- `SearchingMachineBlockEntity.whyNotTake`: may this block be taken, asked in one order by all four.
- `processing/ItemLot` and `processing/LotMachineBlockEntity`: a multiblock that takes a lot whole, works it and owes its
  products.
- `machine/LiveChunks`: `isThere`, `entityAt`, `isThereBetween`: is this place in a chunk that is really there.
- `machine/AreaWatch.Watch`: one box of the world a machine is told about; the searching machines and the controllers use it.
- `machine/Largest.thatFits`: the largest number that still fits, by halving.
- `machine/Movers.pullSlot`: takes from a foreign slot what goes in, and puts back what did not.
- `logistics/LinkedPlace`: the pad or the injector a window was opened at, and whether it still stands.
- `recipe/LotRecipe`: what a recipe of a multiblock answers the game with; `BlastSmeltingRecipe.runsAt(heat)`: whether a
  furnace runs it.
- `MachineBlock.pour` and `MachineBlock.openWindow`: a bucket and a plain click, for machines and hatches alike.
- `FluxCrystalItem.rung`: a crystal's place in the ladder.
- The windows: `.claude/rules/windows.md`.
- `MultiblockControllerBlockEntity.run`: how far a row of one kind goes on, for every shape's `locate`.

Twice on purpose: what a machine writes into its save. The keys are frozen by class (`checkSaveKeysAreFrozen`), so each
class keeps its own few lines.

Looked at and left: a Spawner Siphon held by redstone keeps its share of the spawner. Giving the share up would let a
redstone clock have one spawner pay two siphons in full.
