---
name: energy-and-balance
description: "FE in longs and ints, the FE-capability fraction past two billion, the balance-row meter of EnergyBalanceTests and Symo's ladder of where a new machine lands before it is built"
metadata:
  type: project
---

# Energy, balance rows and the ladder

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in CLAUDE.md beside their gates; this is the map and the story.

- **Energy amounts are `long`, rates stay `int`**: buffers, stored charge and crystal capacity count
  in longs (late game goes past two billion); FE/t and transfer rates stay ints, since a rate that
  large is not a real balance. The FE capability view clamps to `Integer.MAX_VALUE` as every other
  mod does. Menu sync: a long travels as four 16-bit slices (`huge`/`piece`), an int as a pair.
- **Every machine has a balance row** (`EnergyBalanceTests`): its FE/t measured in world, bare and
  with every upgrade it accepts plus the top tier if it takes one, logged behind `[balance]` --
  `grep -o "\[balance\].*" gametest.log | sort` is the whole table, which is where a config
  number gets retuned from. The meter is the same everywhere: pin the buffer at half full, count
  what the machine put in or took out each tick (nothing fills, nothing starves, positive is made
  and negative is spent), top the inputs up and empty the outputs every tick, and hold the ramp at
  the top so a generator reads at its rating. It lands within a tick of the real figure (a 5k FE/t
  charger reads 4,875 over 40 ticks). A new machine adds its own row; one paid in lumps -- the
  dynamo's landings, the injector's per-item toll, a block that only holds power -- logs what it is
  worth per lump instead of a per-tick lie, and the Tesla Array, which a test box cannot stand high
  enough to pay, logs its measured zero and the per-tower figure beside it. The assertions are only
  "still makes" or "still spends": asserting on the numbers would break the build on every
  deliberate balance change, which is the opposite of the point.
  **The ladder (Symo's, 2026-09-07/08) is where a new machine lands BEFORE it is built**, stated
  bare and fitted in its design note: early generators tens to hundreds FE/t bare (hydrostatic
  32, corrosion cell 33, photovore 180, a vanilla spawner 400); mid a few thousand fitted
  (combustor 3,750, photovore 4,120, tap 7,500 at 5x5); late tens of thousands to a few hundred
  thousand (tap 67k at 15x15, a maxed Apotheosis spawner 80k, the furnace 250k on obsidian at
  3x7x3); endgame millions (the array 56k to 3.4M, x20 in a storm; the furnace 16M at 7x15x7 on
  obsidian). Consumers: the crusher fully fitted about 1M FE/t at 27 items a tick, the charger
  5M; Mekanism ultimate's ~43k FE an item is the reference for a processing machine. Buffers
  hold seconds of the work; hatches and a full energy slot are uncapped. The first table
  (corrosion cell 97 fitted, array 0) cost four messages of corrections.
- **The FE capability reads the FRACTION past two billion** (`MachineEnergyStorage.
  getEnergyStored` scales what is held by `Integer.MAX_VALUE / capacity` once the capacity is
  bigger than an int): a plain clamp read "full" from two billion up whatever the buffer held,
  and ten energy hatches "all say they are full" in Jade. Jade itself gets the LONGS
  (`compat/jade/MachineEnergyView`, an `IServerExtensionProvider` + client provider at priority
  0, before Jade's own at 9999, for `MachineBlockEntity` and energy hatches through their
  controller), so its bar shows the real figures; other mods reading the capability see the
  right fraction of an int.
