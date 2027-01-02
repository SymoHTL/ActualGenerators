---
navigation:
  title: Einfacher Hochofen
  parent: multiblocks/index.md
  icon: actualgenerators:crude_blast_furnace
  position: 40
item_ids:
  - actualgenerators:crude_blast_furnace
  - actualgenerators:refractory_bricks
item_sections:
  building: [refractory_bricks]
translated_from: "1eb40546"
---

# Einfacher Hochofen

Der Einfache Hochofen stellt <ItemLink id="steel_ingot" /> her. Er verbrennt Kohle und benötigt keine FE. Deshalb ist er
der erste Multiblock, den du bauen kannst.

<Multiblock id="crude_blast_furnace">
  <BlockAnnotationTemplate id="actualgenerators:crude_blast_furnace">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:item_input_hatch">
    Hier kommen Eisenstaub, Kalzitmischung und Kohle hinein.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:item_output_hatch">
    Hier nimmst du den Stahl heraus.
  </BlockAnnotationTemplate>
</Multiblock>

## <a name="building" />Bauen

1. Setze den Controller und öffne ihn. Stelle mit den Pfeilen unten die Höhe ein.
2. Baue die Wände, den Boden und die Decke aus Schamotteziegeln. Das Innere bleibt leer.
3. Ersetze zwei der Ziegel durch eine <ItemLink id="item_input_hatch" /> und eine <ItemLink id="item_output_hatch" />.

Unter [Multiblöcke bauen](building.md) steht mehr über die Vorschau und den Reiter **Bauen**.

## Stahl herstellen

Lege 2 Eisenstaub, 1 <ItemLink id="calcite_blend" /> und etwas Brennstoff in die Eingabeluke. Du erhältst 1 Stahlbarren.
Den ersten Staub kannst du mit einem <ItemLink id="hammer" /> herstellen.

Als Brennstoff eignen sich Kohle, Holzkohle und Kohleblöcke. Ein Stück Kohle reicht für
<Number of="1600 / crude_blast_furnace.fuelTicksPerItem" /> Stahlbarren.

Alle anderen Hochofenrezepte benötigen einen [Elektrischen Hochofen](electric-blast-furnace.md).

## Modus Schmelzen

Klicke im Fenster auf den Modus-Knopf, um zwischen zwei Modi zu wechseln:

- **Legierungen**: Der Hochofen stellt Stahl her.
- **Schmelzen**: Der Hochofen verarbeitet alles, was auch ein normaler Ofen verarbeitet, zum Beispiel Erze, Sand und Nahrung.

Ein Stück Kohle schmilzt <Number of="1600 / crude_blast_furnace.fuelTicksPerItem" /> Items, genau wie in einem normalen
Ofen. Eine Charge enthält nur eine Sorte Items. Für die geschmolzenen Items bekommst du keine Erfahrung.

## Größen

| Größe | Chargengröße | Zeit pro Charge Stahl | Zeit pro Charge beim Schmelzen |
|---|---|---|---|
| 3×<Number of="crude_blast_furnace.minHeight" />×3 | <Number of="crude_blast_furnace.minHeight - 2" /> | 400 Ticks | <Number of="crude_blast_furnace.smeltingTicks" unit="Ticks" /> |
| 3×<Number of="crude_blast_furnace.maxHeight" />×3 | <Number of="crude_blast_furnace.maxHeight - 2" /> | <Number of="400 * crude_blast_furnace.minHeight / crude_blast_furnace.maxHeight" unit="Ticks" /> | <Number of="crude_blast_furnace.smeltingTicks * crude_blast_furnace.minHeight / crude_blast_furnace.maxHeight" unit="Ticks" /> |

## Problemlösung

<Status ids="not_formed, no_fuel, too_little, ingredient_missing, no_recipe.alloys, no_recipe.smelting, no_item_input_hatch, no_item_output_hatch, no_room" />

## Herstellung

<Row>
<RecipeFor id="crude_blast_furnace" />
<RecipeFor id="refractory_bricks" />
</Row>

## Siehe auch

- [Dein erster Stahl](../start/first-steel.md)
- [Metalle und Stäube](../materials/metals.md)
