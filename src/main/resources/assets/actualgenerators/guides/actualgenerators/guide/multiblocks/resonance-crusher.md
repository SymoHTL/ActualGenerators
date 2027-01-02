---
navigation:
  title: Resonance Crusher
  parent: multiblocks/index.md
  icon: actualgenerators:resonance_crusher
  position: 45
item_ids:
  - actualgenerators:resonance_crusher
  - actualgenerators:iron_dust
  - actualgenerators:copper_dust
  - actualgenerators:gold_dust
---

# Resonance Crusher

The Resonance Crusher turns one ore into two dusts. Smelt them to get twice as many ingots.

Aluminum Dust and Tungsten Dust need an [Electric Blast Furnace](electric-blast-furnace.md). All other dusts smelt in a
normal furnace.

<Multiblock id="resonance_crusher">
  <BlockAnnotationTemplate id="actualgenerators:resonance_crusher">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:copper_heating_coil">
    The bottom layer of each prong is made of Copper Heating Coils.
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

A batch takes <Number of="resonance_crusher.ticksPerOperation" unit="ticks" /> and contains only one material.

## Calibration

The crusher has to calibrate the first time it processes a new material. This run processes one item and takes
<Number of="resonance_crusher.calibrationMultiplier" /> times as long.

After that, each item of this material has a <Number of="resonance_crusher.tunedBonusPermille / 10" unit="%" /> chance to give
one extra result.

The crusher keeps its calibrations when you pick it up. You can copy them to another crusher with a
[Config Card](../tools/config-card.md).

## Recipes

| Input | Output |
|---|---|
| Iron, Gold, Lead, Nickel or Silver Ore | 2 dusts of that metal |
| Bauxite Ore | 2 Aluminum Dust |
| Wolframite Ore | 2 Tungsten Dust |
| Copper Ore | 3 Copper Dust |
| Any raw metal | 2 dusts of that metal |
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

## Crafting

<RecipeFor id="resonance_crusher" />

## See also

- [Doubling Your Ores](../tutorials/ore-processing.md)
- [Metals and Dusts](../materials/metals.md)
