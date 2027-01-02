---
navigation:
  title: Raffinerie
  parent: multiblocks/index.md
  icon: actualgenerators:refinery
  position: 60
item_ids:
  - actualgenerators:refinery
  - actualgenerators:distillation_tray
  - actualgenerators:thermal_brine_bucket
  - actualgenerators:ethanol_bucket
translated_from: "789a5e6f"
---

# Raffinerie

Die Raffinerie stellt Ethanol und Ethylen her. Außerdem trennt sie Thermalsole aus dem
[Geothermischen Spaltzapfer](../generators/geothermal-fissure-tap.md) in Salz, <ItemLink id="lithium_carbonate" /> und
Thermalschlamm.

<Multiblock id="refinery">
  <BlockAnnotationTemplate id="actualgenerators:refinery">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:distillation_tray">
    Ebenen mit Destillationsböden wechseln sich mit Ebenen aus Maschinengehäusen ab.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:fluid_output_hatch">
    Jede Luke fasst nur ein Fluid.
  </BlockAnnotationTemplate>
</Multiblock>

## Bauen

1. Setze den Controller, stelle die Größe ein und baue die Struktur wie unter [Multiblöcke bauen](building.md)
   beschrieben.
2. Ersetze einige Maschinengehäuse durch eine Energie-Eingabeluke und eine Fluid-Eingabeluke.
3. Baue für jedes Fluid, das im Rezept entsteht, eine Fluid-Ausgabeluke ein.
4. Baue für Zucker eine Item-Eingabeluke ein. Für Salz und Lithiumcarbonat brauchst du stattdessen eine
   Item-Ausgabeluke.

## Größen

| Größe | Ebenen mit Destillationsböden | Chargengröße | Energie für eine volle Charge |
|---|---|---|---|
| 3×7×3 | 2 | 5 | <Number of="energy_tiers.energyPerTick[2] * 5" unit="FE/t" /> |
| 5×9×5 | 3 | 63 | <Number of="energy_tiers.energyPerTick[2] * 63" unit="FE/t" /> |
| 7×11×7 | 4 | 225 | <Number of="energy_tiers.energyPerTick[2] * 225" unit="FE/t" /> |

## Rezepte

<Recipes type="refining" />

Wenn der Zucker ausgeht, macht die Raffinerie aus dem Wasser Salz. Baue sie ohne Item-Ausgabeluke, um das zu verhindern.

## Vom Zucker zum Polymer

1. Stelle aus Zucker und Wasser Ethanol her.
2. Leite das Ethanol in eine Fluid-Eingabeluke, um Ethylen herzustellen.
3. Stelle aus dem Ethylen <ItemLink id="polymer" /> her. Dafür brauchst du einen [Chemiereaktor](chemical-reactor.md).

## Problemlösung

<Status ids="not_formed, no_power, no_energy_hatch, no_recipe, ingredient_missing, no_fluid_output_hatch, no_item_output_hatch, no_room" />

## Herstellung

<Row>
<RecipeFor id="refinery" />
<RecipeFor id="distillation_tray" />
</Row>

## Siehe auch

- [Luken](hatches.md)
- [Bauteile](../materials/components.md)
