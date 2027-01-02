---
navigation:
  title: Eindämmungszelle
  parent: multiblocks/index.md
  icon: actualgenerators:containment_cell
  position: 120
item_ids:
  - actualgenerators:containment_cell
translated_from: "7cca9fc3"
---

# Eindämmungszelle

Die Eindämmungszelle hält ein [Schwarzes Loch](black-hole.md) in einem Kraftfeld fest. Sie ist ein einzelnes Item, das
die ganze Struktur für dich baut.

<GameScene zoom="4" interactive={true}>
  <ImportStructure src="../structures/containment_cell.snbt" />
  <BlockAnnotationTemplate id="actualgenerators:containment_cell">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:redstone_hatch">
    Gibt die Größe des Schwarzen Lochs als Redstone-Signal aus.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:energy_input_hatch">
    Luken können den Rand des Sockels ersetzen.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

<Facts>
  <Fact label="Größe" text="5×5×5" />
  <Fact label="Verbrauch" of="black_hole.cellEnergyPerTick" unit="FE/t" />
  <Fact label="Energiepuffer" of="black_hole.cellEnergyPerTick * black_hole.cellTicksHeld" unit="FE" />
</Facts>

## Die Zelle aufstellen

Nimm die Eindämmungszelle in die Hand und klicke mit rechts auf ein freies Schwarzes Loch. Die Zelle baut sich in 40
Ticks um das Schwarze Loch herum auf. Blöcke im Weg werden abgebaut und fallen vor der Zelle auf den Boden.

Das Schwarze Loch darf nicht größer als <Number of="black_hole.cellHoldsAtMost" unit="%" /> sein. Lässt sich ein Block
nicht entfernen, zeigt eine Meldung, welcher es ist.

## Energie

Die Zelle hat am Anfang einen vollen Energiepuffer. Er reicht für <Number of="black_hole.cellTicksHeld" unit="Ticks" />.
Schließe in dieser Zeit Energie an: Nimm eine Energie-Eingabeluke in die Hand, schleiche und klicke mit rechts auf den
Rand des Sockels. Die Energie in der Zelle lässt sich nicht entnehmen.

Die Zelle verbraucht Energie, solange ihr Chunk geladen ist.

## Das Schwarze Loch füttern

Items, Pfeile und Kiesel fliegen durch das Kraftfeld. Spieler und Kreaturen kommen nicht durch. Wirf Items in die Zelle
oder baue eine Item-Eingabeluke in den Sockel ein. Die Luke stoppt, sobald das Schwarze Loch
<Number of="black_hole.cellFedUpTo" unit="%" /> erreicht.

## Wie das Schwarze Loch ausbricht

In diesen Fällen wird die Zelle zerstört und das Schwarze Loch ist wieder frei:

- Der Energiepuffer ist leer.
- Ein Block der Zelle wird zerstört.
- Das Schwarze Loch ist größer als <Number of="black_hole.cellBreaksAbove" unit="%" /> und bleibt es
  <Number of="black_hole.cellBreakTicks" unit="Ticks" /> lang.

Du kannst es mit einer weiteren Zelle wieder einfangen.

## Redstone-Signal

Die Zelle hat an jeder Seite ihres Sockels eine [Redstone-Luke](hatches.md). Ihr Signal zeigt die Größe des Schwarzen
Lochs. Ohne Schwarzes Loch gibt es kein Signal.

| Größe | Signal |
|---|---|
| 30% | 5 |
| 50% | 8 |
| 80% | 12 |
| 90% | 13 |
| 100% | 15 |

## Die Zelle entfernen

Wenn das Schwarze Loch weg ist, nimm einen Schraubenschlüssel in die Hand. Schleiche und klicke mit rechts auf die
Zelle. Du bekommst die Eindämmungszelle zurück.

## Problemlösung

<Status ids="no_power, no_energy_hatch, too_large, no_hole" />

## Herstellung

<RecipeFor id="containment_cell" />
