---
navigation:
  title: Crude Blast Furnace
  parent: multiblocks/index.md
  icon: actualgenerators:crude_blast_furnace
  position: 40
item_ids:
  - actualgenerators:crude_blast_furnace
  - actualgenerators:refractory_bricks
item_sections:
  building: [refractory_bricks]
---

# Crude Blast Furnace

The Crude Blast Furnace makes <ItemLink id="steel_ingot" />. It burns coal and does not need FE, so it is the first
multiblock you can build.

<Multiblock id="crude_blast_furnace">
  <BlockAnnotationTemplate id="actualgenerators:crude_blast_furnace">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:item_input_hatch">
    Put Iron Dust, Calcite Blend and coal in here.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:item_output_hatch">
    Take the steel out here.
  </BlockAnnotationTemplate>
</Multiblock>

## <a name="building" />Building

1. Place the controller and open it. Set the height with the arrows at the bottom.
2. Build the walls, the floor and the roof from Refractory Bricks. The inside stays empty.
3. Replace two of the bricks with an <ItemLink id="item_input_hatch" /> and an <ItemLink id="item_output_hatch" />.

[Building Multiblocks](building.md) explains the preview and the **Build** tab.

## Making Steel

Put 2 Iron Dust, 1 <ItemLink id="calcite_blend" /> and some fuel into the input hatch to get 1 Steel Ingot. You can
make the first dusts with a <ItemLink id="hammer" />.

Coal, charcoal and blocks of coal work as fuel. One piece of coal is enough for
<Number of="1600 / crude_blast_furnace.fuelTicksPerItem" /> Steel Ingots.

All other blast furnace recipes require an [Electric Blast Furnace](electric-blast-furnace.md).

## Smelting Mode

Click the mode button in the window to switch between two modes:

- **Alloys**: the furnace makes steel.
- **Smelting**: the furnace smelts everything that a vanilla furnace smelts, such as ores, sand and food.

One piece of coal smelts <Number of="1600 / crude_blast_furnace.fuelTicksPerItem" /> items, the same as in a vanilla furnace.
A batch contains only one kind of item. You do not get experience for the smelted items.

## Sizes

| Size | Batch size | Steel, per batch | Smelting, per batch |
|---|---|---|---|
| 3×<Number of="crude_blast_furnace.minHeight" />×3 | <Number of="crude_blast_furnace.minHeight - 2" /> | 400 ticks | <Number of="crude_blast_furnace.smeltingTicks" unit="ticks" /> |
| 3×<Number of="crude_blast_furnace.maxHeight" />×3 | <Number of="crude_blast_furnace.maxHeight - 2" /> | <Number of="400 * crude_blast_furnace.minHeight / crude_blast_furnace.maxHeight" unit="ticks" /> | <Number of="crude_blast_furnace.smeltingTicks * crude_blast_furnace.minHeight / crude_blast_furnace.maxHeight" unit="ticks" /> |

## Troubleshooting

<Status ids="not_formed, no_fuel, too_little, ingredient_missing, no_recipe.alloys, no_recipe.smelting, no_item_input_hatch, no_item_output_hatch, no_room" />

## Crafting

<Row>
<RecipeFor id="crude_blast_furnace" />
<RecipeFor id="refractory_bricks" />
</Row>

## See also

- [Your First Steel](../start/first-steel.md)
- [Metals and Dusts](../materials/metals.md)
