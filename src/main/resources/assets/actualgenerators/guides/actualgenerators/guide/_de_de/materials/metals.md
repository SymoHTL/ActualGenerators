---
navigation:
  title: Metalle und Stäube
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
translated_from: "e794cff0"
---

# Metalle und Stäube

Blei, Nickel, Silber, Wolfram und Aluminium gewinnst du aus [Erzen](ores.md). Stahl und Konstantan werden aus anderen
Metallen hergestellt.

## <a name="ingots" />Barren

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

| Barren | Zutaten | Maschine |
|---|---|---|
| Blei, Nickel, Silber | Erz, Rohmetall oder Staub | Ofen oder Schmelzofen |
| Stahl | 2 Eisenstaub, 1 Kalzitmischung | <ItemLink id="crude_blast_furnace" /> |
| 2 Konstantan | 1 Kupferbarren, 1 Nickelbarren | <ItemLink id="electric_blast_furnace" /> |
| Aluminium | 1 Rohbauxit oder Aluminiumstaub, 1 Kohlestaub | <ItemLink id="electric_blast_furnace" /> |
| Wolfram | 1 Rohwolframit oder Wolframstaub, 1 Kohlestaub | <ItemLink id="electric_blast_furnace" /> mit <ItemLink id="constantan_heating_coil" />n |

In einem Ofen lassen sich Bauxit und Wolframit nicht schmelzen. Der Elektrische Hochofen stellt auch Stahl her.

Neun Barren ergeben einen Block, und ein Block ergibt neun Barren.

## <a name="dusts" />Stäube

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

Der <ItemLink id="resonance_crusher" /> macht aus 3 Rohmetallen 4 Staub. Aus Kupfererz macht er 5 Staub, aus
jedem anderen Metallerz 2 Staub. In der Werkbank macht ein
<ItemLink id="hammer" /> aus 1 Barren oder Rohmetall 1 Staub. Bei Rohkupfer und Rohgold funktioniert das nicht.

Eisen-, Kupfer-, Gold-, Blei-, Nickel- und Silberstaub schmilzt du in einem normalen Ofen. Aluminium- und Wolframstaub
benötigen einen <ItemLink id="electric_blast_furnace" />.

Der Brecher und der Hammer machen auch aus Kohle oder Holzkohle Kohlestaub und aus Kalzit Kalzitstaub. Kalzit findest du in
Amethystgeoden.

<Row>
<RecipeFor id="coal_dust" />
<RecipeFor id="calcite_dust" />
<RecipeFor id="calcite_blend" />
</Row>

## Verwendung

| Metall | Verwendet für |
|---|---|
| Blei | <ItemLink id="surge_bank" />, <ItemLink id="flux_vault" />, <ItemLink id="lead_flux_crystal" /> |
| Nickel | Konstantan, <ItemLink id="nickel_flux_crystal" />, <ItemLink id="darmstadtium_ingot" /> |
| Silber | <ItemLink id="link_range_upgrade" />, <ItemLink id="pressure_casing" />, <ItemLink id="silver_flux_crystal" /> |
| Stahl | <ItemLink id="machine_casing" />, [Werkzeuge und Lichtbogenrüstung](../tools/index.md) |
| Konstantan | <ItemLink id="constantan_heating_coil" />, <ItemLink id="distillation_tray" /> |
| Aluminium | <ItemLink id="capacitance_cage" />, <ItemLink id="polymer_decking" /> |
| Wolfram | <ItemLink id="extreme_temperature_casing" />, <ItemLink id="netherite_tier_upgrade" />, <ItemLink id="drilling_rig" /> |

## Siehe auch

- [Dein erster Stahl](../start/first-steel.md)
- [Metalle anderer Mods](other-mods.md)
