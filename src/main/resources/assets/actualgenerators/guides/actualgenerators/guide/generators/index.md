---
navigation:
  title: Generators
  icon: actualgenerators:corrosion_cell
  position: 30
---

# Generators

Every generator uses a different source of energy. Most of them are single blocks. The last three in the table are
[multiblocks](../multiblocks/index.md).

Start with the [Corrosion Cell](corrosion-cell.md). It is cheap and only needs copper blocks to run.

## Generators Compared

The output applies to generators without upgrades.

| Generator | Energy source | Output | Upgrades |
|---|---|---|---|
| [Corrosion Cell](corrosion-cell.md) | Copper blocks that oxidize | <Number of="corrosion_cell.energyPerTick" unit="FE/t" /> | All |
| [Hydrostatic Generator](hydrostatic-generator.md) | A column of water | Up to <Number of="hydrostatic_generator.energyPerColumnBlock * hydrostatic_generator.maxColumn" unit="FE/t" /> | Energy |
| [Photovore](photovore.md) | Light sources | <Number of="photovore.energyPerLightLevel * 14 / photovore.grazeTicks" /> to <Number of="photovore.energyPerLightLevel * 15 * photovore.preciousPermille / 1000 / photovore.grazeTicks" unit="FE/t" /> | All |
| [Impact Dynamo](impact-dynamo.md) | Falling blocks | Up to <Number of="impact_dynamo.energyPerBlockFallen * impact_dynamo.maxFallDistance" unit="FE" /> per block | Energy |
| [Spawner Siphon](spawner-siphon.md) | A monster spawner | <Number of="spawner_siphon.energyPerSpawn * 4 / 500" unit="FE/t" /> | Energy |
| [Enchantment Combustor](enchantment-combustor.md) | Enchanted items | <Number of="enchantment_combustor.energyPerEnchantmentLevel / enchantment_combustor.ticksPerItem" unit="FE/t" /> per level | All except Stack |
| [Geothermal Fissure Tap](geothermal-fissure-tap.md) | Heat below the chunk | <Number of="floor(geothermal_tap.energyPerTickAt15x15 * 25 * 25 / 225 / 225)" /> to <Number of="geothermal_tap.energyPerTickAt15x15" unit="FE/t" /> | None |
| [Annihilation Furnace](annihilation-furnace.md) | Blocks, which it destroys | <Number of="5 * 2 * annihilation_furnace.energyPerHardness / annihilation_furnace.ticksPerOperation" /> to <Number of="325 * 2 * annihilation_furnace.energyPerHardness / annihilation_furnace.ticksPerOperation" unit="FE/t" /> with Cobblestone | None |
| [Tesla Array](tesla-array.md) | Open sky and weather | <Number of="tesla_array.energyPerCoil * 56" /> to <Number of="tesla_array.energyPerCoil * 3408" unit="FE/t" />, more in rain and thunderstorms | None |

## Using the Energy

Single-block generators output energy on every side. Turn on **Auto-output** in the
[side configuration](../machines/sides.md) to power a machine right beside the generator. For machines farther away,
use cables or [Logic Pads](../tutorials/powering-machines.md).

Multiblocks output energy through an Energy Output Hatch.

## Warm-up

The Hydrostatic Generator, Impact Dynamo, Spawner Siphon, Geothermal Fissure Tap and Tesla Array have to warm up.

They start at <Number of="machines.generatorWarmupFloor * 100" unit="%" /> of their full output and reach 100% after
<Number of="machines.overclockRampTicks" unit="ticks" /> of work. The warm-up drops again when the generator stops.
