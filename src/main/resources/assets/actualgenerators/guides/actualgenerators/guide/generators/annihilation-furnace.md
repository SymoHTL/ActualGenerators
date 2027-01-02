---
navigation:
  title: Annihilation Furnace
  parent: generators/index.md
  icon: actualgenerators:annihilation_furnace
  position: 80
item_ids:
  - actualgenerators:annihilation_furnace
---

# Annihilation Furnace

The Annihilation Furnace generates energy by destroying blocks. Harder blocks generate more energy. It needs Corium
or lava on its floor to work.

<Multiblock id="annihilation_furnace">
  <BlockAnnotationTemplate id="actualgenerators:annihilation_furnace">
    The controller. Right-click it with a Corium Bucket or a Lava Bucket to heat the furnace.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:item_input_hatch">
    Receives the blocks.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:energy_output_hatch">
    Outputs the FE.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller and build the structure with its **Build** tab. See
   [Building Multiblocks](../multiblocks/building.md).
2. Add an Item Input Hatch and an Energy Output Hatch.
3. Right-click the controller with a <ItemLink id="corium_bucket" /> until the whole floor is filled. Each bucket
   fills one block.

Corium heats the furnace to <Number of="annihilation_furnace.heatStrongPermille / 10" unit="%" />, lava only to
<Number of="annihilation_furnace.heatWeakPermille / 10" unit="%" />. The fluid is not used up. Take it back with an empty
bucket.

## Energy per Block

| Block | Energy at 100% |
|---|---|
| Torch | <Number of="annihilation_furnace.minEnergyPerBlock" unit="FE" /> |
| Cobblestone | <Number of="annihilation_furnace.energyPerHardness * 2" unit="FE" /> |
| Deepslate | <Number of="annihilation_furnace.energyPerHardness * 3" unit="FE" /> |
| Obsidian | <Number of="min(annihilation_furnace.energyPerHardness * 50, annihilation_furnace.maxEnergyPerBlock)" unit="FE" /> |

The furnace accepts blocks only. Ingots, tools, food, seeds, Shulker Boxes and filled Crates do not work.

## Efficiency

The furnace loses efficiency if more than one batch of blocks waits in its Item Input Hatches. With full hatches, each
block generates only <Number of="annihilation_furnace.loadFloorPermille / 10" unit="%" /> of its energy.

Use [Keep](../logic-pads/keep.md) on a Logic Pad to limit the number of blocks in the hatch.

## Sizes

The output is for Cobblestone at 100% efficiency.

| Size | Buckets | Batch size | Output |
|---|---|---|---|
| 3×7×3 | 1 | <Number of="5 * annihilation_furnace.itemsPerInteriorBlock" /> | <Number of="5 * annihilation_furnace.itemsPerInteriorBlock * 2 * annihilation_furnace.energyPerHardness / annihilation_furnace.ticksPerOperation" unit="FE/t" /> |
| 5×7×5 | 9 | <Number of="45 * annihilation_furnace.itemsPerInteriorBlock" /> | <Number of="45 * annihilation_furnace.itemsPerInteriorBlock * 2 * annihilation_furnace.energyPerHardness / annihilation_furnace.ticksPerOperation" unit="FE/t" /> |
| 7×15×7 | 25 | <Number of="325 * annihilation_furnace.itemsPerInteriorBlock" /> | <Number of="325 * annihilation_furnace.itemsPerInteriorBlock * 2 * annihilation_furnace.energyPerHardness / annihilation_furnace.ticksPerOperation" unit="FE/t" /> |

The furnace accepts no upgrades.

## Troubleshooting

<Status ids="not_formed, no_heat.floor, no_input.hatch, no_item_input_hatch, no_energy_hatch.generator, buffer_full" />

## Crafting

<RecipeFor id="annihilation_furnace" />

## See also

- [Chemical Reactor](../multiblocks/chemical-reactor.md), which makes Corium
- [Hatches](../multiblocks/hatches.md)
