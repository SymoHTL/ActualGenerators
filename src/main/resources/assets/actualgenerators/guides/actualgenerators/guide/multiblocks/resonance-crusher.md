---
navigation:
  title: Resonance Crusher
  parent: multiblocks/index.md
  icon: actualgenerators:resonance_crusher
  position: 45
item_ids:
  - actualgenerators:resonance_crusher
  - actualgenerators:magnet_coil
item_sections:
  crafting: [magnet_coil]
---

# Resonance Crusher

The Resonance Crusher grinds ores and raw metals into dust. Each dust smelts into one ingot, so you get more ingots from
your ores.

Aluminum Dust and Tungsten Dust need an [Electric Blast Furnace](electric-blast-furnace.md). All other metal dusts smelt
in a normal furnace. Coal Dust and Calcite Dust cannot be smelted.

<Multiblock id="resonance_crusher">
  <BlockAnnotationTemplate id="actualgenerators:resonance_crusher">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:magnet_coil">
    The bottom layer of each prong is made of Magnet Coils.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:machine_casing">
    Hatches can replace any Machine Casing.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller, set the size and build the structure as shown in [Building Multiblocks](building.md).
2. Add an Energy Input Hatch, an Item Input Hatch and an Item Output Hatch. They can replace any Machine Casing.

Keep the space between the prongs empty.

## Sizes

Larger sizes process more items per batch.

| Size | Batch size | Energy for a full batch |
|---|---|---|
| 3×4×1 | 9 | <Number of="energy_tiers.energyPerTick[0] * 9" unit="FE/t" /> |
| 5×7×1 | 45 | <Number of="energy_tiers.energyPerTick[0] * 45" unit="FE/t" /> |
| 7×11×3 | 175 | <Number of="energy_tiers.energyPerTick[0] * 175" unit="FE/t" /> |

A batch contains only one material. Most batches take <Number of="resonance_crusher.ticksPerOperation" unit="ticks" />.
Raw metals take 200 ticks, and blocks of raw metal take 600 ticks.

## Calibration

The crusher has to calibrate the first time it processes a new material. This run processes one item and takes
<Number of="resonance_crusher.calibrationMultiplier" /> times as long.

After that, metal ores, raw metals and blocks of raw metal take
<Number of="resonance_crusher.tunedOreSavingPermille / 10" unit="%" /> less time and energy. Every other item, such as
Coal Ore or Cobblestone, has a <Number of="resonance_crusher.tunedBonusPermille / 10" unit="%" /> chance to give one extra
result.

The crusher keeps its calibrations when you pick it up. You can copy them to another crusher with a
[Config Card](../tools/config-card.md).

## Recipes

| Input | Output |
|---|---|
| Iron, Gold, Lead, Nickel or Silver Ore | 2 dusts of that metal |
| Bauxite Ore | 2 Aluminum Dust |
| Wolframite Ore | 2 Tungsten Dust |
| Copper Ore | 5 Copper Dust |
| 3 of a raw metal | 4 dusts of that metal |
| 1 block of a raw metal | 12 dusts of that metal |
| Coal, Diamond, Emerald or Nether Quartz Ore | 2 Coal, Diamonds, Emeralds or Nether Quartz |
| Redstone Ore | 8 Redstone Dust |
| Lapis Lazuli Ore | 12 Lapis Lazuli |
| Rock Salt | 2 Salt |
| Calcite | 1 Calcite Dust |
| Coal or Charcoal | 1 Coal Dust |
| Cobblestone | 1 Gravel |
| Gravel | 1 Sand |

## Upgrades

The crusher accepts all four [upgrades](../upgrades/index.md).

## Troubleshooting

<Status ids="not_formed, no_item_input_hatch, no_item_output_hatch, no_energy_hatch, no_power, no_room, no_recipe" />

## <a name="crafting" />Crafting

<Row>
<RecipeFor id="resonance_crusher" />
<RecipeFor id="magnet_coil" />
</Row>

## See also

- [More Ingots from Ores](../tutorials/ore-processing.md)
- [Metals and Dusts](../materials/metals.md)
