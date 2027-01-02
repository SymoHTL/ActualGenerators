---
navigation:
  title: Kristallzuchtkammer
  parent: multiblocks/index.md
  icon: actualgenerators:growth_chamber
  position: 80
item_ids:
  - actualgenerators:growth_chamber
  - actualgenerators:pressure_casing
  - actualgenerators:scintillator_crystal
item_sections:
  recipes: [scintillator_crystal]
translated_from: "bb3cbb16"
---

# Kristallzuchtkammer

Die Kristallzuchtkammer züchtet Kristalle wie Netherquarz, Amethystscherben, <ItemLink id="scintillator_crystal" />e,
[Fluxkristalle](../storage/flux-crystals.md) und [Lonsdaleit](../materials/lonsdaleite.md).

<Multiblock id="growth_chamber">
  <BlockAnnotationTemplate id="actualgenerators:growth_chamber">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:pressure_casing">
    Luken können diesen Block ersetzen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:fluid_input_hatch">
    Hier kommt Thermalsole oder Corium hinein.
  </BlockAnnotationTemplate>
</Multiblock>

## Bauen

1. Setze den Controller, stelle die Größe ein und baue die Struktur wie unter [Multiblöcke bauen](building.md)
   beschrieben.
2. Ersetze einige Druckgehäuse durch Luken. Du brauchst eine Energie-Eingabeluke, eine Fluid-Eingabeluke, eine
   Item-Eingabeluke und eine Item-Ausgabeluke.

## Größen

| Größe | Chargengröße | Energie für eine volle Charge |
|---|---|---|
| 3×4×3 | 2 | <Number of="energy_tiers.energyPerTick[3] * 2" unit="FE/t" /> |
| 5×6×5 | 36 | <Number of="energy_tiers.energyPerTick[3] * 36" unit="FE/t" /> |
| 7×8×7 | 126 | <Number of="energy_tiers.energyPerTick[3] * 126" unit="FE/t" /> |

## <a name="recipes" />Rezepte

<Recipes type="growing" />

<ItemLink id="lonsdaleite" /> benötigt Corium. Alle anderen Rezepte benötigen Thermalsole aus dem
[Geothermischen Spaltzapfer](../generators/geothermal-fissure-tap.md). Für Diamanten, Smaragde und Lapislazuli
funktioniert die Sole anderer Mods nicht.

<ItemLink id="scintillator_crystal" />e brauchst du für den [Teilchenbeschleuniger](particle-collider.md), für
Ultimative Stufen-Upgrades und für Ultimative Luken.

Lonsdaleit kannst du in jeder Größe züchten. Das Corium dafür passt nicht in eine einfache Fluid-Eingabeluke. Nimm eine
<ItemLink id="gold_fluid_input_hatch" /> oder eine bessere.

Fluxkristalle verlieren ihre Energie, wenn du sie hier verarbeitest. Entlade sie vorher in einem
[Kristalllader](../machines/crystal-charger.md).

## Erschütterungen

Erschütterungen im Umkreis von <Number of="growth_chamber.quietRadius" unit="Blöcken" /> werfen das Wachstum um
<Number of="growth_chamber.shakePercent" />% zurück. Du verlierst dabei keine Items. Erschütterungen entstehen durch:

- Kolben
- Explosionen
- fallende Blöcke beim Aufprall
- eine laufende <ItemLink id="drilling_rig" />

## Problemlösung

<Status ids="not_formed, no_power, no_energy_hatch, no_recipe, ingredient_missing, too_little, no_item_input_hatch, no_item_output_hatch, no_room" />

## Herstellung

<Row>
<RecipeFor id="growth_chamber" />
<RecipeFor id="pressure_casing" />
</Row>

## Siehe auch

- [Fluxkristalle](../storage/flux-crystals.md)
- [Luken](hatches.md)
