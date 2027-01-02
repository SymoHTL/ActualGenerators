---
navigation:
  title: Electric Blast Furnace
  parent: multiblocks/index.md
  icon: actualgenerators:electric_blast_furnace
  position: 50
item_ids:
  - actualgenerators:electric_blast_furnace
  - actualgenerators:copper_heating_coil
  - actualgenerators:constantan_heating_coil
---

# Electric Blast Furnace

The Electric Blast Furnace runs on FE. It makes <ItemLink id="silicon" />, <ItemLink id="constantan_ingot" />,
<ItemLink id="aluminum_ingot" /> and <ItemLink id="tungsten_ingot" />, and it produces
<ItemLink id="steel_ingot" /> twice as fast as the <ItemLink id="crude_blast_furnace" />. It can also do the work of many
vanilla furnaces.

<Multiblock id="electric_blast_furnace">
  <BlockAnnotationTemplate id="actualgenerators:copper_heating_coil">
    Better coils reach a higher heat level.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:electric_blast_furnace">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:energy_input_hatch">
    Receives the FE.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller, right-click it and choose the size.
2. Click the eye to preview the structure. Hover over the **Build** tab to see which blocks you need.
3. Click the **Build** tab to place the blocks from your inventory, or place them by hand.
4. Add an Energy Input Hatch, an Item Input Hatch and an Item Output Hatch. They can replace any Machine Casing
   in the top or bottom layer.

[Building Multiblocks](building.md) explains these steps in detail.

## Sizes

Larger sizes process more items per batch.

| Size | Coil layers | Batch size |
|---|---|---|
| 3×5×3 | 1 | 3 |
| 5×7×5 | 2 | 45 |
| 7×9×7 | 3 | 175 |

## Heat

Each recipe requires a heat level. Copper Heating Coils reach heat 2, and Constantan Heating Coils reach heat 3.
If you mix both, the furnace has heat 2. A furnace that is hotter than the recipe requires works faster.

With copper coils, the furnace uses <Number of="energy_tiers.energyPerTick[2]" unit="FE/t" /> for each item in the
batch. With constantan coils, it uses
<Number of="energy_tiers.energyPerTick[2] * electric_blast_furnace.constantanCoilHeat / electric_blast_furnace.copperCoilHeat" unit="FE/t" />
but works faster. The energy per item is the same.

<Row>
<RecipeFor id="copper_heating_coil" />
<RecipeFor id="constantan_heating_coil" />
</Row>

## Smelting Mode

Click the mode button in the window to switch between two modes:

- **Alloys**: the furnace makes the recipes listed below.
- **Smelting**: the furnace smelts everything that a vanilla furnace smelts, such as ores, sand and food.

| | Copper Heating Coils | Constantan Heating Coils |
|---|---|---|
| Time per batch | <Number of="floor((electric_blast_furnace.smeltingTicks + electric_blast_furnace.copperCoilHeat - 1) / electric_blast_furnace.copperCoilHeat)" unit="ticks" /> | <Number of="floor((electric_blast_furnace.smeltingTicks + electric_blast_furnace.constantanCoilHeat - 1) / electric_blast_furnace.constantanCoilHeat)" unit="ticks" /> |
| Energy per item | <Number of="floor((electric_blast_furnace.smeltingTicks + electric_blast_furnace.copperCoilHeat - 1) / electric_blast_furnace.copperCoilHeat) * energy_tiers.energyPerTick[2]" unit="FE" /> | <Number of="floor((electric_blast_furnace.smeltingTicks + electric_blast_furnace.constantanCoilHeat - 1) / electric_blast_furnace.constantanCoilHeat) * energy_tiers.energyPerTick[2] * electric_blast_furnace.constantanCoilHeat / electric_blast_furnace.copperCoilHeat" unit="FE" /> |

- A batch contains only one kind of item. If the input hatches hold several kinds, the furnace takes turns.
- A batch that has already started is finished before the mode changes.
- You do not get experience for the smelted items.
- With **Auto-input** on, the input hatches take in everything that can be smelted. Add a <ItemLink id="filter" /> to a hatch
  to choose what it takes in.

## Recipes

<Recipes type="blast_smelting" />

## Troubleshooting

<Status ids="not_formed, no_power, too_cold, no_recipe.alloys, no_recipe.smelting, no_item_input_hatch, no_item_output_hatch, no_room" />

## Crafting

<RecipeFor id="electric_blast_furnace" />
