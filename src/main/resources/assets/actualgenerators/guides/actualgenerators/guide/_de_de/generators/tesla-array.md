---
navigation:
  title: Tesla-Anlage
  parent: generators/index.md
  icon: actualgenerators:tesla_array
  position: 90
item_ids:
  - actualgenerators:tesla_array
  - actualgenerators:tesla_coil
  - actualgenerators:capacitance_cage
  - actualgenerators:polymer_decking
translated_from: "3ccba2f8"
---

# Tesla-Anlage

Die Tesla-Anlage ist der stärkste Generator der Mod. Sie erzeugt Tag und Nacht Energie unter freiem Himmel. Regen und
Gewitter erhöhen ihren Ertrag.

<Multiblock id="tesla_array">
  <BlockAnnotationTemplate id="actualgenerators:tesla_array">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:tesla_coil">
    Jede Teslaspule erzeugt Energie.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:polymer_decking">
    Der Boden. Du kannst jeden dieser Blöcke durch eine Luke ersetzen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:capacitance_cage">
    Der Käfig eines Turms.
  </BlockAnnotationTemplate>
</Multiblock>

## Bauen

1. Setze den Controller, öffne seinen Reiter **Bauen** und wähle eine Größe von 1 bis 5. Siehe
   [Multiblöcke bauen](../multiblocks/building.md).
2. Ersetze einen Polymerbelag im Boden durch eine Energie-Ausgabeluke.
3. Halte den Himmel über den Türmen frei. Ein Block über der Mitte eines Turms schaltet den ganzen Turm ab.

Du kannst die Anlage in jeder Höhe bauen. Die Kupferblöcke in den Türmen dürfen beliebig stark oxidiert sein.

## Größen

Jede Teslaspule erzeugt <Number of="tesla_array.energyPerCoil" unit="FE/t" />. Regen multipliziert den Ertrag mit
<Number of="tesla_array.rainPermille / 1000" />, ein Gewitter mit <Number of="tesla_array.stormPermille / 1000" />.

| Größe | Breite | Höhe | Spulen | Klares Wetter | Gewitter |
|---|---|---|---|---|---|
| 1 | 7 | 10 | 56 | <Number of="tesla_array.energyPerCoil * 56" unit="FE/t" /> | <Number of="tesla_array.energyPerCoil * 56 * tesla_array.stormPermille / 1000" unit="FE/t" /> |
| 2 | 19 | 18 | 512 | <Number of="tesla_array.energyPerCoil * 512" unit="FE/t" /> | <Number of="tesla_array.energyPerCoil * 512 * tesla_array.stormPermille / 1000" unit="FE/t" /> |
| 3 | 23 | 26 | 960 | <Number of="tesla_array.energyPerCoil * 960" unit="FE/t" /> | <Number of="tesla_array.energyPerCoil * 960 * tesla_array.stormPermille / 1000" unit="FE/t" /> |
| 4 | 31 | 34 | 2.560 | <Number of="tesla_array.energyPerCoil * 2560" unit="FE/t" /> | <Number of="tesla_array.energyPerCoil * 2560 * tesla_array.stormPermille / 1000" unit="FE/t" /> |
| 5 | 35 | 42 | 3.408 | <Number of="tesla_array.energyPerCoil * 3408" unit="FE/t" /> | <Number of="tesla_array.energyPerCoil * 3408 * tesla_array.stormPermille / 1000" unit="FE/t" /> |

Die Anlage muss sich erst [aufwärmen](index.md). Sie nimmt keine Upgrades an.

## Ein Gewitter auslösen

Ab Größe <Number of="tesla_array.stormSeedSize" /> kann die Anlage ihr eigenes Gewitter auslösen.

1. Setze Fluid-Eingabeluken in den Boden und fülle sie mit <Number of="tesla_array.stormSeedWater" unit="mB" /> Wasser.
   Eine Gold-Fluid-Eingabeluke fasst <Number of="multiblocks.hatchFluidCapacity[2]" unit="mB" />.
2. Warte, bis der Energiepuffer <Number of="tesla_array.stormSeedEnergy" unit="FE" /> enthält.
3. Klicke im Fenster des Controllers auf den Knopf mit dem Blitz.

Das Gewitter bleibt über der Anlage und dauert <Number of="tesla_array.stormTicks / 1200" unit="Minuten" />. Das nächste
Gewitter kannst du <Number of="tesla_array.stormSeedCooldownTicks / 1200" unit="Minuten" /> nach dem Beginn des letzten
auslösen.

Mit dem Knopf neben dem Blitz stellst du ein, dass Gewitter automatisch oder bei einem Redstone-Signal beginnen.

## Problemlösung

<Status ids="not_formed, no_sky, no_energy_hatch.generator, buffer_full" />

## Herstellung

<Row>
<RecipeFor id="tesla_array" />
<RecipeFor id="tesla_coil" />
<RecipeFor id="capacitance_cage" />
<RecipeFor id="polymer_decking" />
</Row>
