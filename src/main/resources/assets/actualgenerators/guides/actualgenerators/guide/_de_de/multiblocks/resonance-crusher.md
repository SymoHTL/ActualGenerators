---
navigation:
  title: Resonanzbrecher
  parent: multiblocks/index.md
  icon: actualgenerators:resonance_crusher
  position: 45
item_ids:
  - actualgenerators:resonance_crusher
  - actualgenerators:magnet_coil
item_sections:
  crafting: [magnet_coil]
translated_from: "0963492c"
---

# Resonanzbrecher

Der Resonanzbrecher zermahlt Erze und Rohmetalle zu Staub. Jeder Staub schmilzt zu einem Barren. So bekommst du mehr
Barren aus deinen Erzen.

Aluminiumstaub und Wolframstaub benötigen einen [Elektrischen Hochofen](electric-blast-furnace.md). Der Staub aller
anderen Metalle schmilzt in einem normalen Ofen. Kohlestaub und Kalzitstaub lassen sich nicht schmelzen.

<Multiblock id="resonance_crusher">
  <BlockAnnotationTemplate id="actualgenerators:resonance_crusher">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:magnet_coil">
    Die unterste Ebene jedes Zinkens besteht aus Magnetspulen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:machine_casing">
    Luken können jedes Maschinengehäuse ersetzen.
  </BlockAnnotationTemplate>
</Multiblock>

## Bauen

1. Setze den Controller, stelle die Größe ein und baue die Struktur wie unter [Multiblöcke bauen](building.md)
   beschrieben.
2. Baue eine Energie-Eingabeluke, eine Item-Eingabeluke und eine Item-Ausgabeluke ein. Sie können jedes Maschinengehäuse
   ersetzen.

Lass den Platz zwischen den Zinken frei.

## Größen

Größere Strukturen verarbeiten mehr Items pro Charge.

| Größe | Chargengröße | Energie für eine volle Charge |
|---|---|---|
| 3×4×1 | 9 | <Number of="energy_tiers.energyPerTick[0] * 9" unit="FE/t" /> |
| 5×7×1 | 45 | <Number of="energy_tiers.energyPerTick[0] * 45" unit="FE/t" /> |
| 7×11×3 | 175 | <Number of="energy_tiers.energyPerTick[0] * 175" unit="FE/t" /> |

Eine Charge enthält nur ein Material. Die meisten Chargen dauern
<Number of="resonance_crusher.ticksPerOperation" unit="Ticks" />. Rohmetalle dauern 200 Ticks und Blöcke aus Rohmetall
600 Ticks.

## Kalibrierung

Der Brecher muss sich kalibrieren, wenn er ein Material zum ersten Mal verarbeitet. Dieser Durchgang verarbeitet ein
Item und dauert <Number of="resonance_crusher.calibrationMultiplier" />-mal so lange.

Danach brauchen Metallerze, Rohmetalle und Blöcke aus Rohmetall
<Number of="resonance_crusher.tunedOreSavingPermille / 10" unit="%" /> weniger Zeit und Energie. Alle anderen Items, zum
Beispiel Steinkohle oder Bruchstein, liefern mit einer Chance von
<Number of="resonance_crusher.tunedBonusPermille / 10" unit="%" /> ein zusätzliches Ergebnis.

Der Brecher behält seine Kalibrierungen, wenn du ihn abbaust. Mit einer [Konfigurationskarte](../tools/config-card.md)
kannst du sie auf einen anderen Brecher kopieren.

## Rezepte

| Eingabe | Ausgabe |
|---|---|
| Eisen-, Gold-, Blei-, Nickel- oder Silbererz | 2 Staub dieses Metalls |
| Bauxiterz | 2 Aluminiumstaub |
| Wolframiterz | 2 Wolframstaub |
| Kupfererz | 5 Kupferstaub |
| 3 Stück eines Rohmetalls | 4 Staub dieses Metalls |
| 1 Block eines Rohmetalls | 12 Staub dieses Metalls |
| Steinkohle, Diamanterz, Smaragderz oder Netherquarzerz | 2 Kohle, Diamanten, Smaragde oder Netherquarz |
| Redstone-Erz | 8 Redstone-Staub |
| Lapislazulierz | 12 Lapislazuli |
| Steinsalz | 2 Salz |
| Kalzit | 1 Kalzitstaub |
| Kohle oder Holzkohle | 1 Kohlestaub |
| Bruchstein | 1 Kies |
| Kies | 1 Sand |

## Upgrades

Der Brecher nimmt alle vier [Upgrades](../upgrades/index.md) an.

## Problemlösung

<Status ids="not_formed, no_item_input_hatch, no_item_output_hatch, no_energy_hatch, no_power, no_room, no_recipe" />

## <a name="crafting" />Herstellung

<Row>
<RecipeFor id="resonance_crusher" />
<RecipeFor id="magnet_coil" />
</Row>

## Siehe auch

- [Mehr Barren aus Erzen](../tutorials/ore-processing.md)
- [Metalle und Stäube](../materials/metals.md)
