---
navigation:
  title: What to Build Next
  parent: start/index.md
  icon: actualgenerators:tesla_array
  position: 40
---

# What to Build Next

Each stage gives you the materials for the next one.

| Stage | Build | What you get |
|---|---|---|
| 1 | [Crude Blast Furnace](../multiblocks/crude-blast-furnace.md) | Steel and Machine Casings |
| 2 | [Resonance Crusher](../machines/resonance-crusher.md), your first [generators](../generators/index.md), [Logic Pads](../logic-pads/index.md) | More ingots from ores, energy, wireless transfer |
| 3 | [Electric Blast Furnace](../multiblocks/electric-blast-furnace.md) | Silicon, Constantan, Aluminum, Tungsten |
| 4 | [Refinery](../multiblocks/refinery.md), [Chemical Reactor](../multiblocks/chemical-reactor.md) | Polymer from sugar, Circuit Boards |
| 5 | [Geothermal Fissure Tap](../generators/geothermal-fissure-tap.md), [Growth Chamber](../multiblocks/growth-chamber.md) | Thermal Brine, Lithium Carbonate, crystals |
| 6 | [Annihilation Furnace](../generators/annihilation-furnace.md), [Drilling Rig](../multiblocks/drilling-rig.md) | Much more energy, ores from bedrock |
| 7 | [Particle Collider](../multiblocks/particle-collider.md) | Darmstadtium for Ultimate Tier Upgrades |
| 8 | [Tesla Array](../generators/tesla-array.md) | The endgame generator |

You can build the Tesla Array without a Particle Collider.

## Preparing for Stage 3

The smallest Electric Blast Furnace uses up to <Number of="3 * energy_tiers.energyPerTick[2]" unit="FE/t" />. A
Corrosion Cell generates only <Number of="corrosion_cell.energyPerTick" unit="FE/t" />, so build a stronger generator
first:

- A [Spawner Siphon](../generators/spawner-siphon.md) generates
  <Number of="spawner_siphon.energyPerSpawn * 4 / 500" unit="FE/t" /> from a normal monster spawner.
- An [Enchantment Combustor](../generators/enchantment-combustor.md) generates
  <Number of="enchantment_combustor.energyPerEnchantmentLevel" unit="FE" /> for each enchantment level of an item.

## See also

- [Tutorials](../tutorials/index.md)
- [Generators Compared](../generators/index.md)
