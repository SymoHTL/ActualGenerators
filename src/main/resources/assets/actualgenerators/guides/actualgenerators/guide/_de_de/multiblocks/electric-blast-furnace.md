---
navigation:
  title: Elektrischer Hochofen
  parent: multiblocks/index.md
  icon: actualgenerators:electric_blast_furnace
  position: 50
item_ids:
  - actualgenerators:electric_blast_furnace
  - actualgenerators:copper_heating_coil
  - actualgenerators:constantan_heating_coil
item_sections:
  heat: [copper_heating_coil, constantan_heating_coil]
translated_from: "ac220ead"
---

# Elektrischer Hochofen

Der Elektrische Hochofen läuft mit FE. Er stellt <ItemLink id="silicon" />, <ItemLink id="constantan_ingot" />,
<ItemLink id="aluminum_ingot" /> und <ItemLink id="tungsten_ingot" /> her. Bei <ItemLink id="steel_ingot" /> ist er
doppelt so schnell wie ein <ItemLink id="crude_blast_furnace" />. Er kann auch die Arbeit vieler normaler Öfen
übernehmen.

<Multiblock id="electric_blast_furnace">
  <BlockAnnotationTemplate id="actualgenerators:copper_heating_coil">
    Bessere Spulen erreichen eine höhere Hitzestufe.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:electric_blast_furnace">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:energy_input_hatch">
    Hier kommt die Energie hinein.
  </BlockAnnotationTemplate>
</Multiblock>

## Bauen

1. Baue die Struktur wie unter [Multiblöcke bauen](building.md) beschrieben.
2. Baue eine Energie-Eingabeluke, eine Item-Eingabeluke und eine Item-Ausgabeluke ein. Sie können jedes Maschinengehäuse
   in der untersten oder obersten Ebene ersetzen.

## Größen

Größere Strukturen verarbeiten mehr Items pro Charge.

| Größe | Spulenebenen | Chargengröße |
|---|---|---|
| 3×5×3 | 1 | 3 |
| 5×7×5 | 2 | 45 |
| 7×9×7 | 3 | 175 |

## <a name="heat" />Hitze

Jedes Rezept benötigt eine bestimmte Hitzestufe. Kupfer-Heizspulen erreichen Hitze 2, Konstantan-Heizspulen erreichen
Hitze 3. Mischst du beide, hat der Hochofen Hitze 2. Ist er heißer, als das Rezept es verlangt, arbeitet er schneller.

Mit Kupfer-Heizspulen verbraucht der Hochofen <Number of="energy_tiers.energyPerTick[2]" unit="FE/t" /> für jedes Item
der Charge. Mit Konstantan-Heizspulen verbraucht er
<Number of="energy_tiers.energyPerTick[2] * electric_blast_furnace.constantanCoilHeat / electric_blast_furnace.copperCoilHeat" unit="FE/t" />,
arbeitet aber schneller. Die Energie pro Item ist dieselbe.

<Row>
<RecipeFor id="copper_heating_coil" />
<RecipeFor id="constantan_heating_coil" />
</Row>

## Modus Schmelzen

Klicke im Fenster auf den Modus-Knopf, um zwischen zwei Modi zu wechseln:

- **Legierungen**: Der Hochofen verarbeitet die Rezepte, die weiter unten stehen.
- **Schmelzen**: Der Hochofen verarbeitet alles, was auch ein normaler Ofen verarbeitet, zum Beispiel Erze, Sand und Nahrung.

| | Kupfer-Heizspulen | Konstantan-Heizspulen |
|---|---|---|
| Zeit pro Charge | <Number of="floor((electric_blast_furnace.smeltingTicks + electric_blast_furnace.copperCoilHeat - 1) / electric_blast_furnace.copperCoilHeat)" unit="Ticks" /> | <Number of="floor((electric_blast_furnace.smeltingTicks + electric_blast_furnace.constantanCoilHeat - 1) / electric_blast_furnace.constantanCoilHeat)" unit="Ticks" /> |
| Energie pro Item | <Number of="floor((electric_blast_furnace.smeltingTicks + electric_blast_furnace.copperCoilHeat - 1) / electric_blast_furnace.copperCoilHeat) * energy_tiers.energyPerTick[2]" unit="FE" /> | <Number of="floor((electric_blast_furnace.smeltingTicks + electric_blast_furnace.constantanCoilHeat - 1) / electric_blast_furnace.constantanCoilHeat) * energy_tiers.energyPerTick[2] * electric_blast_furnace.constantanCoilHeat / electric_blast_furnace.copperCoilHeat" unit="FE" /> |

- Eine Charge enthält nur eine Sorte Items. Liegen mehrere Sorten in den Eingabeluken, kommen sie abwechselnd an die
  Reihe.
- Eine Charge, die schon läuft, wird noch fertig, bevor der Modus wechselt.
- Für die geschmolzenen Items bekommst du keine Erfahrung.
- Mit **Auto-Eingang** nehmen die Eingabeluken alles auf, was sich schmelzen lässt. Lege einen <ItemLink id="filter" />
  in eine Luke, um festzulegen, was sie aufnimmt.

## Rezepte

<Recipes type="blast_smelting" />

## Problemlösung

<Status ids="not_formed, no_power, too_cold, ingredient_missing, no_recipe.alloys, no_recipe.smelting, no_item_input_hatch, no_item_output_hatch, no_room" />

## Herstellung

<RecipeFor id="electric_blast_furnace" />
