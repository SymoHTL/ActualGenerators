---
navigation:
  title: Metals and Dusts
  parent: materials/index.md
  icon: actualgenerators:tungsten_ingot
  position: 20
item_ids:
  - actualgenerators:iron_dust
  - actualgenerators:copper_dust
  - actualgenerators:gold_dust
  - actualgenerators:lead_ingot
  - actualgenerators:lead_block
  - actualgenerators:lead_dust
  - actualgenerators:nickel_ingot
  - actualgenerators:nickel_block
  - actualgenerators:nickel_dust
  - actualgenerators:silver_ingot
  - actualgenerators:silver_block
  - actualgenerators:silver_dust
  - actualgenerators:aluminum_ingot
  - actualgenerators:aluminum_block
  - actualgenerators:aluminum_dust
  - actualgenerators:tungsten_ingot
  - actualgenerators:tungsten_block
  - actualgenerators:tungsten_dust
  - actualgenerators:steel_ingot
  - actualgenerators:constantan_ingot
  - actualgenerators:coal_dust
  - actualgenerators:calcite_dust
  - actualgenerators:calcite_blend
item_sections:
  ingots: [lead_ingot, nickel_ingot, silver_ingot, aluminum_ingot, tungsten_ingot, steel_ingot, constantan_ingot,
    lead_block, nickel_block, silver_block, aluminum_block, tungsten_block]
  dusts: [iron_dust, copper_dust, gold_dust, lead_dust, nickel_dust, silver_dust, aluminum_dust, tungsten_dust,
    coal_dust, calcite_dust, calcite_blend]
---

# Metals and Dusts

Lead, nickel, silver, tungsten and aluminum come from [ores](ores.md). Steel and constantan are made from other metals.

## <a name="ingots" />Ingots

<ItemGrid>
  <ItemIcon id="lead_ingot" />
  <ItemIcon id="nickel_ingot" />
  <ItemIcon id="silver_ingot" />
  <ItemIcon id="aluminum_ingot" />
  <ItemIcon id="tungsten_ingot" />
  <ItemIcon id="steel_ingot" />
  <ItemIcon id="constantan_ingot" />
  <ItemIcon id="lead_block" />
  <ItemIcon id="nickel_block" />
  <ItemIcon id="silver_block" />
  <ItemIcon id="aluminum_block" />
  <ItemIcon id="tungsten_block" />
</ItemGrid>

| Ingot | Ingredients | Machine |
|---|---|---|
| Lead, Nickel, Silver | Ore, raw metal or dust | Furnace or Blast Furnace |
| Steel | 2 Iron Dust, 1 Calcite Blend | <ItemLink id="crude_blast_furnace" /> |
| 2 Constantan | 1 Copper Ingot, 1 Nickel Ingot | <ItemLink id="electric_blast_furnace" /> |
| Aluminum | 1 Raw Bauxite or Aluminum Dust, 1 Coal Dust | <ItemLink id="electric_blast_furnace" /> |
| Tungsten | 1 Raw Wolframite or Tungsten Dust, 1 Coal Dust | <ItemLink id="electric_blast_furnace" /> with <ItemLink id="constantan_heating_coil" />s |

Furnaces cannot smelt bauxite or wolframite. The Electric Blast Furnace also makes steel.

Nine ingots make a block, and a block makes nine ingots.

## <a name="dusts" />Dusts

<ItemGrid>
  <ItemIcon id="iron_dust" />
  <ItemIcon id="copper_dust" />
  <ItemIcon id="gold_dust" />
  <ItemIcon id="lead_dust" />
  <ItemIcon id="nickel_dust" />
  <ItemIcon id="silver_dust" />
  <ItemIcon id="aluminum_dust" />
  <ItemIcon id="tungsten_dust" />
  <ItemIcon id="coal_dust" />
  <ItemIcon id="calcite_dust" />
  <ItemIcon id="calcite_blend" />
</ItemGrid>

The <ItemLink id="resonance_crusher" /> makes 4 dusts from 3 raw metals. It makes 5 dusts from Copper Ore and 2 dusts from
every other metal ore. In a crafting grid, a <ItemLink id="hammer" /> makes 1 dust from 1 ingot or raw metal. It does not work on raw copper and raw gold.

Smelt Iron, Copper, Gold, Lead, Nickel and Silver Dust in a normal furnace. Aluminum and Tungsten Dust need an
<ItemLink id="electric_blast_furnace" />.

The crusher and the Hammer also turn coal or charcoal into Coal Dust, and calcite into Calcite Dust. Calcite generates in
amethyst geodes.

<Row>
<RecipeFor id="coal_dust" />
<RecipeFor id="calcite_dust" />
<RecipeFor id="calcite_blend" />
</Row>

## Uses

| Metal | Used for |
|---|---|
| Lead | <ItemLink id="surge_bank" />, <ItemLink id="flux_vault" />, <ItemLink id="lead_flux_crystal" /> |
| Nickel | Constantan, <ItemLink id="nickel_flux_crystal" />, <ItemLink id="darmstadtium_ingot" /> |
| Silver | <ItemLink id="link_range_upgrade" />, <ItemLink id="pressure_casing" />, <ItemLink id="silver_flux_crystal" /> |
| Steel | <ItemLink id="machine_casing" />, [tools and the Arc Suit](../tools/index.md) |
| Constantan | <ItemLink id="constantan_heating_coil" />, <ItemLink id="distillation_tray" /> |
| Aluminum | <ItemLink id="capacitance_cage" />, <ItemLink id="polymer_decking" /> |
| Tungsten | <ItemLink id="extreme_temperature_casing" />, <ItemLink id="netherite_tier_upgrade" />, <ItemLink id="drilling_rig" /> |

## See also

- [Your First Steel](../start/first-steel.md)
- [Metals of Other Mods](other-mods.md)
