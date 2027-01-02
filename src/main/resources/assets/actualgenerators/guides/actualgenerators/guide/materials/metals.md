---
navigation:
  title: Metals and Dusts
  parent: materials/index.md
  icon: actualgenerators:tungsten_ingot
  position: 20
item_ids:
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
---

# Metals and Dusts

Lead, nickel, silver, tungsten and aluminum come from [ores](ores.md). Steel and constantan are made from other metals.

## Ingots

| Ingot | Ingredients | Machine |
|---|---|---|
| Lead, Nickel, Silver | Ore, raw metal or dust | Furnace or Blast Furnace |
| Steel | 2 Iron Dust, 1 Calcite Blend | <ItemLink id="crude_blast_furnace" /> |
| 2 Constantan | 1 Copper Ingot, 1 Nickel Ingot | <ItemLink id="electric_blast_furnace" /> |
| Aluminum | 1 Raw Bauxite or Aluminum Dust, 1 Coal Dust | <ItemLink id="electric_blast_furnace" /> |
| Tungsten | 1 Raw Wolframite or Tungsten Dust, 1 Coal Dust | <ItemLink id="electric_blast_furnace" /> with <ItemLink id="constantan_heating_coil" />s |

Furnaces cannot smelt bauxite or wolframite. The Electric Blast Furnace also makes steel.

## Dusts

The <ItemLink id="resonance_crusher" /> makes 2 dusts from 1 ore or raw metal. In a crafting grid, a
<ItemLink id="hammer" /> makes 1 dust from 1 ingot or raw metal. It does not work on raw copper and raw gold.

Both also turn coal or charcoal into Coal Dust, and calcite into Calcite Dust. Calcite generates in amethyst geodes.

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
