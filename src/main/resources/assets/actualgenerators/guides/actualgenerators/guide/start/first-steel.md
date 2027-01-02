---
navigation:
  title: Your First Steel
  parent: start/index.md
  icon: actualgenerators:steel_ingot
  position: 10
---

# Your First Steel

You make your first <ItemLink id="steel_ingot" /> in a Crude Blast Furnace. This multiblock burns coal and needs no
energy.

You need:

- 32 <ItemLink id="refractory_bricks" />, 6 of them for the controller
- a <ItemLink id="crude_blast_furnace" />, which is the controller
- an <ItemLink id="item_input_hatch" /> and an <ItemLink id="item_output_hatch" />
- a <ItemLink id="hammer" />, Coal and Calcite. Calcite generates in amethyst geodes.

Make Calcite Dust first. The Refractory Bricks require it.

<Multiblock id="crude_blast_furnace" />

## Building the Furnace

1. Place the controller and right-click it.
2. Click the **Build** tab on the right edge of the window. It places the Refractory Bricks from your inventory.
3. Sneak and right-click one of the bricks with the Item Input Hatch and another one with the Item Output Hatch. Each
   hatch replaces its brick.

## Making Steel

1. Put the Hammer and an Iron Ingot into a crafting grid to make Iron Dust. Make Coal Dust and Calcite Dust the same way,
   from Coal and Calcite.
2. Craft 1 Coal Dust and 1 Calcite Dust into 8 <ItemLink id="calcite_blend" />.
3. Right-click the Item Input Hatch. Insert 2 Iron Dust and 1 Calcite Blend for each Steel Ingot.
4. Insert coal or charcoal as fuel. One coal is enough for
   <Number of="floor(1600 / crude_blast_furnace.fuelTicksPerItem)" /> Steel Ingots.
5. Take the steel out of the Item Output Hatch.

Craft the steel into <ItemLink id="machine_casing" />. Almost every machine requires one.

<Row>
<RecipeFor id="refractory_bricks" />
<RecipeFor id="crude_blast_furnace" />
<RecipeFor id="machine_casing" />
</Row>

## Troubleshooting

<Status ids="not_formed, no_fuel, no_input, no_room" />

## See also

- [Your First Power](first-power.md)
- [Crude Blast Furnace](../multiblocks/crude-blast-furnace.md)
