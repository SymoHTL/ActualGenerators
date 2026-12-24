---
name: stores
description: "The Flux Vault, the Stratum Tank and the Depot as built: one cube for all three, hatches in floor and crown that hold nothing themselves, the controller's front as a door, the vault's formula and what it gives, one tank with several fluids, the Depot's table of slots kept along with every change, what makes an ingot and its block one kind, the layers drawn behind the glass, the measured cost, and what the tests caught"
metadata:
  type: project
---

# The stores

LIVING: when the code changes, this file changes in the same commit. Symo's picks word for word are in
`design/world-storage-tools.md` sections 5 to 9, what was built otherwise in section 10. The rules stand in
`.claude/rules/stores.md` beside their gates. Package `storage/`.

## What the three share

`StoreBlockEntity`, a `MultiblockControllerBlockEntity`: a cube of 3, 5, 7 or 9 (`maxSize`, up to 15). Floor and
crown are `Requirement.SHELL` in the store's own casing (vault Pressure Casing, tank Machine Casing, Depot
Polymer Decking), the walls `SPECIAL`: Flux Glass or that casing. Build lays the glass the player carries and
goes on with casing (`layable`, and `Need.instead` in the shopping list), then the racks or Crates they carry
(`interiorBlocks`); it asks for none. A store makes nothing: no upgrade, no tick of work, no sound.

**Doors.** `doorItems()` and `doorFluids()` of the controller are what its hatches work on. With one of them there,
a hatch has no slots or tank of its own: `HatchDoors.Items` and `HatchDoors.Fluids` stand in front of the store, let
through what the hatch's Filter lets through and only the hatch's way. What lay in a hatch when the store
formed goes over (`handOver`). `isDoor(side)` is the controller's front while the store stands, both ways.
Nothing limits a door: its grade makes no difference, the block beside it sets the pace, and an auto
hatch is served every tick for a neighbour that takes a tick's worth (`PerTickDoors`).

**The Filter in a hatch** came with the stores and is on every multiblock's item and fluid hatches: the last machine
slot of the window, save key `Filter`. Two output hatches with a Filter each sort a Refinery's products.

## The Flux Vault

A `FluxRackBlockEntity` has four cells, each with one Flux Crystal and its charge. When the vault stands it
counts the crystals and takes their charge over (`emptyInto`); a crystal taken out of a standing vault is empty.

    holds = (sum of 10 x each crystal's capacity) x 2 ^ (crystals / 200)

| Width | Racks | Crystals | Factor | Full of Lead | Full of Darmstadtium |
|---|---|---|---|---|---|
| 3 | 1 | 4 | x1.01 | 81.1 M | 20.8 G |
| 5 | 27 | 108 | x1.45 | 3.14 G | 804 G |
| 7 | 125 | 500 | x5.66 | 56.6 G | 14.5 T |
| 9 | 343 | 1,372 | x116 | 3.19 T | 816 T |

The charge is the controller's: it leaves on the item and is set back with `MachineEnergyStorage.bring`, which
does not cut it to the capacity. The capacity is 1 FE until the racks are counted, a tick later, and with
`setEnergy` the whole charge was gone in that tick (found by
`StoreTests.aVaultsChargeLeavesOnItsControllerAndComesBack`).

## The Stratum Tank

`LayeredTank` is one tank with up to eight fluids that share its room, heaviest first: from outside, a tank a fluid
and one empty one while another kind has a place. 256 buckets a block of space: 256, 6,912, 32,000 and 87,808.
`TankLayers.heights` says how high each stands, at least an eighth of a block, for the gauge and the world alike.

`StratumTankRenderer` draws the layers, and is no block entity renderer: that one would vanish whenever the
controller is behind the player. It lays a face only where the wall before it is glass, at most about
250 for the largest tank, works them out again when the tank changes, at most twice a second, and only writes
them out in a frame. Nothing tests the drawing.

## The Depot and its Crates

A Crate holds one kind, counted in its smallest form (`CrateContents`): 65,536 of an item, or that many ingots'
worth of a metal. `ItemFamily` decides what one kind is: nine of A make B **and** B gives nine A back, by the
crafting recipes of the world, a chain cut into threes. An item with a name or an enchantment is a kind
of its own. The table is written once after the recipes load and exists on the server only. The forms are shown
with the one that is worked with first (`formAt`: ingot, block, nugget), so whoever takes the first thing they see
gets ingots. A Crate's drawer hands out a stack a call, however much is in it.

**Nothing in a store is lost with its block.** `KeepsContents` is on the Crate, the rack, the vault and the tank: one
with something in it comes out as an item in creative too, broken by hand or taken out by a Build, a Resize or
a crouched hatch. No loot table that copies something onto the item asks whether it survives an explosion.

`DepotStock` is every Crate as one inventory: a slot for every form of every kind there is, and one empty slot
while a Crate is empty. It is written by one walk over the inside and kept along from then on. A kind whose
last item is gone keeps its slots until the next tick, so that whoever walks the slots does not have them
move under it.

## Cost

- `StoreTests.aFullDepotStaysCheap`, 2026-12-23: a Depot of 125 Crates with 136 slots answers an item it has no
  room for in 100 ns, and all its slots are read in 2 µs.
- An auto output hatch of that Depot asks its slots against the neighbour's in a pass (about 375 with every Crate
  a metal), and none while the neighbour has no room; an input hatch asks only the neighbour's.
- `BenchStationTests`, the largest of each with eight netherite hatches a way: 160,533 FE a tick through the
  vault (what the banks beside it give), 8,192,000 mB through the tank, 13,824 items through the Depot.

## What the tests caught

- **A check of a window's chrome counted what the window does not draw**: the energy bar, then the button of the side panel, of
  a store that has neither. `MachineFrameworkTests.assertWindow` asks the menu (`hasEnergyBar`, `hasSideConfig`).
- **A store stands a tick after it is laid.** Three bench stations and the showroom asked it in the tick they laid it
  and failed for that. What a store starts with goes into its hatches, racks or Crates; the store takes it over.
- **A store hatch served once a pass** would have been green in `OwnPassTests`: that a hatch keeps up with a cable
  is only seen by the four store cases of `PerTickStoreTests`.
- **What the acceptance judge found by reading, and no test had** (2026-12-23, each with its test now): a hatch of a
  kind the machine does not take came through the crouched swap, because only the spot was asked; a hatch's Filter was
  not asked when the hatch chose which recipe to pull for, so it chose one its Filter keeps out and pulled nothing; a
  product kept in by a Filter was called a full output; every loot table with `copy_components` had an explosion
  condition, so a creeper deleted a full vault; a Crate handed out thousands in one call, past the walk that forbids
  it, because that walk knew machines only.
- **A mean about a layer's height stayed green with the least height taken out**, until a case had a fluid
  thinner than that (`aTanksLayersFillItsHeight`).
