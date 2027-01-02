---
navigation:
  title: Multiblocks
  icon: actualgenerators:electric_blast_furnace
  position: 40
---

# Multiblocks

A multiblock is a large machine made of many blocks. One of them is the controller, which opens the machine's
window. Items, fluids and energy go in and out through [hatches](hatches.md).

[Building Multiblocks](building.md) explains how to build one.

## Machines

Sizes are width × height × depth. Larger sizes have a larger batch size. The batch size is the number of items a machine processes at once.

| Multiblock | What it does | Sizes |
|---|---|---|
| [Crude Blast Furnace](crude-blast-furnace.md) | Makes steel and smelts items with coal | 3×<Number of="crude_blast_furnace.minHeight" />×3, 3×<Number of="crude_blast_furnace.maxHeight" />×3 |
| [Resonance Crusher](resonance-crusher.md) | Makes more ingots from your ores | 3×4×1, 5×7×1, 7×11×3 |
| [Electric Blast Furnace](electric-blast-furnace.md) | Makes steel, silicon, constantan, aluminum and tungsten, and smelts items | 3×5×3, 5×7×5, 7×9×7 |
| [Refinery](refinery.md) | Separates Thermal Brine and makes ethanol and ethylene | 3×7×3, 5×9×5, 7×11×7 |
| [Chemical Reactor](chemical-reactor.md) | Makes polymer, circuit boards, Corium and Drilling Mud | 3×3×3, 5×5×5, 7×7×7 |
| [Growth Chamber](growth-chamber.md) | Grows quartz, amethyst, Flux Crystals and Lonsdaleite | 3×4×3, 5×6×5, 7×8×7 |
| [Drilling Rig](drilling-rig.md) | Produces raw ores that never run out | 5×8×5, 7×11×7, 9×14×9 |
| [Particle Collider](particle-collider.md) | Makes darmstadtium, gold and Quark Glue, duplicates Nether Stars | 15×3×15, 23×3×23, 31×3×31 |

All of them except the Crude Blast Furnace accept [upgrades](../upgrades/index.md).

A [Black Hole](black-hole.md) is not a machine, but you need a multiblock to create it and a
[Containment Cell](containment-cell.md) to hold it.

## Generators

| Multiblock | What it does | Sizes |
|---|---|---|
| [Geothermal Fissure Tap](../generators/geothermal-fissure-tap.md) | Generates energy from heat deep underground | 5×2×5 to <Number of="geothermal_tap.maxSize" />×2×<Number of="geothermal_tap.maxSize" /> |
| [Tesla Array](../generators/tesla-array.md) | Generates energy from the weather, most of it in thunderstorms | 7 to 35 blocks wide |

## Storage

| Multiblock | What it does | Sizes |
|---|---|---|
| [Flux Vault](../storage/flux-vault.md) | Stores energy | 3×3×3 to <Number of="flux_vault.maxSize" />×<Number of="flux_vault.maxSize" />×<Number of="flux_vault.maxSize" /> |
| [Stratum Tank](../storage/stratum-tank.md) | Stores several fluids | 3×3×3 to <Number of="stratum_tank.maxSize" />×<Number of="stratum_tank.maxSize" />×<Number of="stratum_tank.maxSize" /> |
| [Depot](../storage/depot.md) | Stores large amounts of items | 3×3×3 to <Number of="depot.maxSize" />×<Number of="depot.maxSize" />×<Number of="depot.maxSize" /> |
