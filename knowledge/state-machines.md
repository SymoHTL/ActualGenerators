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

## What they share

- `MachineBlockEntity`: `mayRun()` (redstone), `slots(count, takes)`, `loadSlots`, `spillAll`, `contentsChanged()`.
- `machine/InOutMachineBlockEntity`: a machine with slots in and slots out.
- `machine/LeftAlone` (what was refused, for a minute) and `world/RefusedPlaces` (the same with the rule of three a chunk).
- `SearchingMachineBlockEntity.whyNotTake`: may this block be taken, asked in one order by all four.
- `processing/ItemLot` and `processing/LotMachineBlockEntity`: a multiblock that takes a lot whole, works it and owes its
  products.

Looked at and left: a Spawner Siphon held by redstone keeps its share of the spawner. Giving the share up would let a
redstone clock have one spawner pay two siphons in full.
