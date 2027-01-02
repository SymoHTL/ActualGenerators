---
navigation:
  title: Chemiereaktor
  parent: multiblocks/index.md
  icon: actualgenerators:chemical_reactor
  position: 70
item_ids:
  - actualgenerators:chemical_reactor
  - actualgenerators:reactor_glass
  - actualgenerators:thermal_sludge_bucket
  - actualgenerators:ethylene_bucket
translated_from: "502e676b"
---

# Chemiereaktor

Der Chemiereaktor stellt <ItemLink id="polymer" />, <ItemLink id="circuit_board" />n,
[Corium](../materials/components.md) und Bohrschlamm für die [Bohranlage](drilling-rig.md) her.

<Multiblock id="chemical_reactor">
  <BlockAnnotationTemplate id="actualgenerators:chemical_reactor">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:machine_casing">
    Alle Kanten bestehen aus Maschinengehäusen. Hier kommen die Luken hin.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:reactor_glass">
    Die Wände zwischen den Kanten bestehen aus Reaktorglas.
  </BlockAnnotationTemplate>
</Multiblock>

## Bauen

1. Setze den Controller, stelle die Größe ein und baue die Struktur wie unter [Multiblöcke bauen](building.md)
   beschrieben.
2. Ersetze an den Kanten einige Maschinengehäuse durch eine Energie-Eingabeluke und die Luken aus der Tabelle.

| Produkt | Eingabeluken | Ausgabeluke |
|---|---|---|
| Polymer | Fluid | Item |
| Leiterplatte | Item | Item |
| Corium | Fluid | Fluid |
| Bohrschlamm | Item und Fluid | Fluid |

## Größen

| Größe | Chargengröße | Energie für eine volle Charge |
|---|---|---|
| 3×3×3 | 1 | <Number of="energy_tiers.energyPerTick[2]" unit="FE/t" /> |
| 5×5×5 | 27 | <Number of="energy_tiers.energyPerTick[2] * 27" unit="FE/t" /> |
| 7×7×7 | 125 | <Number of="energy_tiers.energyPerTick[2] * 125" unit="FE/t" /> |

## Rezepte

<Recipes type="reacting" />

Ethylen und Thermalschlamm kommen aus der [Raffinerie](refinery.md).

## Problemlösung

<Status ids="not_formed, no_power, no_energy_hatch, no_recipe, ingredient_missing, no_item_output_hatch, no_fluid_output_hatch, no_room" />

## Herstellung

<Row>
<RecipeFor id="chemical_reactor" />
<RecipeFor id="reactor_glass" />
</Row>

## Siehe auch

- [Luken](hatches.md)
- [Bauteile](../materials/components.md)
