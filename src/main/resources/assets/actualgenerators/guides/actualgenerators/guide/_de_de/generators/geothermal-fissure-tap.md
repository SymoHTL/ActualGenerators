---
navigation:
  title: Geothermischer Spaltzapfer
  parent: generators/index.md
  icon: actualgenerators:geothermal_tap
  position: 70
item_ids:
  - actualgenerators:geothermal_tap
  - actualgenerators:thermal_probe
  - actualgenerators:geothermal_casing
item_sections:
  finding-heat: [thermal_probe]
translated_from: "730ccd00"
---

# Geothermischer Spaltzapfer

Der Geothermische Spaltzapfer erzeugt Energie aus der Hitze unter einem Chunk. Baue ihn nahe an der untersten Ebene der
Welt, in einem Chunk mit einer Hitzetasche.

<Multiblock id="geothermal_tap">
  <BlockAnnotationTemplate id="actualgenerators:geothermal_tap">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:geothermal_casing">
    Die Platte. Eine größere Platte erzeugt mehr Energie.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:energy_output_hatch">
    Gibt FE aus.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:fluid_output_hatch">
    Gibt Thermalsole aus.
  </BlockAnnotationTemplate>
</Multiblock>

## <a name="finding-heat" />Hitze finden

Mach einen Rechtsklick mit einer <ItemLink id="thermal_probe" />, um den Chunk zu prüfen, in dem du stehst. Sie zeigt,
wie viel Hitze übrig ist und wie tief du bauen musst. Sie nennt auch die Erze, die eine
[Bohranlage](../multiblocks/drilling-rig.md) dort finden kann.

Etwa <Number of="geothermal_tap.pocketChancePercent" unit="%" /> aller Chunks haben eine Hitzetasche mit
<Number of="geothermal_tap.pocketMinEnergy" /> bis <Number of="geothermal_tap.pocketMaxEnergy" unit="FE" />. Eine
angezapfte Hitzetasche füllt sich mit nur <Number of="geothermal_tap.pocketRegenPerTick" unit="FE/t" /> wieder auf. Alle
Spaltzapfer in einem Chunk teilen sich seine Hitzetasche. Reicht eine Platte über mehrere Chunks, nutzt sie jede
Hitzetasche darunter.

## Höhe

Der Spaltzapfer liefert den vollen Ertrag, wenn die Platte höchstens
<Number of="geothermal_tap.fullDepth" unit="Blöcke" /> über der untersten Ebene der Welt liegt. In der Oberwelt ist das
Y <Number of="geothermal_tap.fullDepth - 64" /> oder tiefer. Bei Y <Number of="geothermal_tap.reach - 64" /> oder höher
erzeugt er nichts.

## Bauen

1. Setze den Controller und baue die Struktur mit seinem Reiter **Bauen**. Siehe
   [Multiblöcke bauen](../multiblocks/building.md).
2. Ersetze ein Maschinengehäuse in der obersten Ebene durch eine Energie-Ausgabeluke.
3. Setze dort auch eine Fluid-Ausgabeluke ein, wenn du Thermalsole auffangen willst.

## Größen

Die Platte kann 5×5 bis 15×15 Blöcke groß sein. Jede Seitenlänge muss eine ungerade Zahl sein.

| Platte | Ertrag | Zeit pro Eimer Thermalsole |
|---|---|---|
| 5×5 | <Number of="floor(geothermal_tap.energyPerTickAt15x15 * 25 * 25 / 225 / 225)" unit="FE/t" /> | <Number of="floor(0.5 + 1000 * geothermal_tap.energyPerBrineMillibucket / floor(geothermal_tap.energyPerTickAt15x15 * 25 * 25 / 225 / 225) / (25 / 225) ^ (geothermal_tap.brineAreaPower - 2))" unit="Ticks" /> |
| 9×9 | <Number of="floor(geothermal_tap.energyPerTickAt15x15 * 81 * 81 / 225 / 225)" unit="FE/t" /> | <Number of="floor(0.5 + 1000 * geothermal_tap.energyPerBrineMillibucket / floor(geothermal_tap.energyPerTickAt15x15 * 81 * 81 / 225 / 225) / (81 / 225) ^ (geothermal_tap.brineAreaPower - 2))" unit="Ticks" /> |
| 15×15 | <Number of="geothermal_tap.energyPerTickAt15x15" unit="FE/t" /> | <Number of="floor(0.5 + 1000 * geothermal_tap.energyPerBrineMillibucket / geothermal_tap.energyPerTickAt15x15)" unit="Ticks" /> |

Der Spaltzapfer muss sich erst [aufwärmen](index.md). Er nimmt keine Upgrades an.

## Thermalsole

Während der Spaltzapfer Energie erzeugt, fördert er auch Thermalsole. Ein kleiner Spaltzapfer erzeugt wenig Energie,
liefert aber trotzdem eine brauchbare Menge Thermalsole.

Eine [Raffinerie](../multiblocks/refinery.md) macht aus der Thermalsole Salz, Lithiumcarbonat und Thermalschlamm. Mit
der Sole anderer Mods funktioniert das nicht. Wenn die Fluid-Ausgabeluke voll ist oder fehlt, geht die Thermalsole
verloren.

## Problemlösung

<Status ids="not_formed, no_pocket, no_heat.depth, pocket_spent, no_energy_hatch.generator, buffer_full" />

## Herstellung

<Row>
<RecipeFor id="geothermal_tap" />
<RecipeFor id="geothermal_casing" />
<RecipeFor id="thermal_probe" />
</Row>
