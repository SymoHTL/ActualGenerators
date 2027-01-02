---
navigation:
  title: Metalle und Stäube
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
translated_from: "76c4c51c"
---

# Metalle und Stäube

Blei, Nickel, Silber, Wolfram und Aluminium gewinnst du aus [Erzen](ores.md). Stahl und Konstantan werden aus anderen
Metallen hergestellt.

## Barren

| Barren | Zutaten | Maschine |
|---|---|---|
| Blei, Nickel, Silber | Erz, Rohmetall oder Staub | Ofen oder Schmelzofen |
| Stahl | 2 Eisenstaub, 1 Kalzitmischung | <ItemLink id="crude_blast_furnace" /> |
| 2 Konstantan | 1 Kupferbarren, 1 Nickelbarren | <ItemLink id="electric_blast_furnace" /> |
| Aluminium | 1 Rohbauxit oder Aluminiumstaub, 1 Kohlestaub | <ItemLink id="electric_blast_furnace" /> |
| Wolfram | 1 Rohwolframit oder Wolframstaub, 1 Kohlestaub | <ItemLink id="electric_blast_furnace" /> mit <ItemLink id="constantan_heating_coil" />n |

In einem Ofen lassen sich Bauxit und Wolframit nicht schmelzen. Der Elektrische Hochofen stellt auch Stahl her.

## Stäube

Der <ItemLink id="resonance_crusher" /> macht aus 1 Erz oder Rohmetall 2 Staub. In der Werkbank macht ein
<ItemLink id="hammer" /> aus 1 Barren oder Rohmetall 1 Staub. Bei Rohkupfer und Rohgold funktioniert das nicht.

Beide machen auch aus Kohle oder Holzkohle Kohlestaub und aus Kalzit Kalzitstaub. Kalzit findest du in Amethystgeoden.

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
