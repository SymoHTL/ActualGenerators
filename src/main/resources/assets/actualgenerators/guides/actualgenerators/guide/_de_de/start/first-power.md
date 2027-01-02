---
navigation:
  title: Dein erster Strom
  parent: start/index.md
  icon: actualgenerators:corrosion_cell
  position: 20
translated_from: "ed8476a1"
---

# Dein erster Strom

Die Korrosionszelle ist ein guter erster Generator. Sie erzeugt <Number of="corrosion_cell.energyPerTick" unit="FE/t" />,
indem sie Kupferblöcke oxidieren lässt.

FE ist die Einheit für Energie. FE/t bedeutet FE pro Tick, und eine Sekunde hat 20 Ticks.

Du brauchst:

- eine <ItemLink id="corrosion_cell" />
- Kupferblöcke, die nicht gewachst sind
- eine Maschine, die Energie benötigt, zum Beispiel einen <ItemLink id="resonance_crusher" /> mit einer Energie-Eingabeluke

<GameScene zoom="4" interactive={true}>
  <ImportStructure src="../structures/resonance_crusher_1.snbt" />
  <Block id="actualgenerators:energy_input_hatch" x="2" y="0" z="0" p:facing="north" p:formed="true" />
  <Block id="actualgenerators:item_output_hatch" x="2" y="2" z="0" p:facing="north" p:formed="true" />
  <Block id="actualgenerators:corrosion_cell" x="3" y="0" z="0" p:facing="north" />
  <BlockAnnotationTemplate id="actualgenerators:corrosion_cell">
    Erzeugt Energie und gibt sie an die Luke daneben ab.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:energy_input_hatch">
    Nimmt an jeder Außenseite Energie an.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Salz finden

Für die Korrosionszelle brauchst du <ItemLink id="salt" />. Du bekommst es, wenn du <ItemLink id="rock_salt" /> mit einer beliebigen Spitzhacke abbaust.
Steinsalz kommt im Stein zwischen Y 0 und Y 192 vor, am häufigsten um Y 96.

## Aufbau

1. Platziere die Korrosionszelle direkt neben der Maschine. Bei einem Multiblock gehört sie neben die
   Energie-Eingabeluke.
2. Lege Kupferblöcke in die Korrosionszelle.
3. Klicke in ihrem Fenster auf den Knopf **Seitenkonfiguration** und wähle den Reiter **Energie**.
4. Schalte den **Auto-Ausgang** ein. Das ist der Knopf mit der Aufschrift **Out**.

![Die Seitenkonfiguration der Korrosionszelle mit eingeschaltetem Auto-Ausgang](../pictures/side-auto-output.png)

Jeder Durchgang oxidiert einen Kupferblock um eine Stufe. Du kannst den Block wieder einlegen, bis er ganz oxidiert ist.
Alle drei Stufen zusammen erzeugen <Number of="3 * corrosion_cell.energyPerTick * corrosion_cell.ticksPerStage" unit="FE" />.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| Die Maschine bekommt keine Energie | Schalte in der Korrosionszelle den **Auto-Ausgang** im Reiter **Energie** ein. |
| „Ausgang ist voll“ | Nimm die oxidierten Blöcke aus der Korrosionszelle. |
| „Energiepuffer voll“ | Die Maschine ist voll mit Energie oder nicht angeschlossen. Prüfe den **Auto-Ausgang**. |

<RecipeFor id="corrosion_cell" />

## Siehe auch

- [Dein erstes Netzwerk](first-network.md)
- [Generatoren im Vergleich](../generators/index.md)
- [Seiten und automatische Ausgabe](../machines/sides.md)
