---
navigation:
  title: Eindämmungszelle
  parent: multiblocks/index.md
  icon: actualgenerators:containment_cell
  position: 120
item_ids:
  - actualgenerators:containment_cell
  - actualgenerators:containment_base
  - actualgenerators:containment_projector
item_sections:
  crafting: [containment_base, containment_projector]
translated_from: "4a333e24"
---

# Eindämmungszelle

Die Eindämmungszelle hält ein [Schwarzes Loch](black-hole.md) in einem Kraftfeld fest. Sie ist ein einzelnes Item, das
die ganze Struktur für dich baut.

<GameScene zoom="4" interactive={true}>
  <ImportStructure src="../structures/containment_cell.snbt" />
  <BlockAnnotationTemplate id="actualgenerators:containment_cell">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen. Er gibt auch die Größe des Schwarzen Lochs aus.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:redstone_hatch">
    Gibt die Größe des Schwarzen Lochs als Redstone-Signal aus.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:energy_input_hatch">
    Nimmt Energie an.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:item_input_hatch">
    Nimmt Items für das Schwarze Loch an.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

<Facts>
  <Fact label="Größe" text="5×5×5" />
  <Fact label="Verbrauch" of="black_hole.cellEnergyPerTick" unit="FE/t" />
  <Fact label="Energiepuffer" of="black_hole.cellEnergyPerTick * black_hole.cellTicksHeld" unit="FE" />
</Facts>

## Die Zelle aufstellen

Klicke mit der Eindämmungszelle rechts auf ein freies Schwarzes Loch. Die Zelle baut sich in 40
Ticks um das Schwarze Loch herum auf. Blöcke im Weg werden abgebaut und fallen vor der Zelle auf den Boden.

Das Schwarze Loch darf nicht größer als <Number of="black_hole.cellHoldsAtMost" unit="%" /> sein. Lässt sich ein Block
nicht entfernen, zeigt eine Meldung, welcher es ist.

## Luken

Jede Seite des Sockels hat eine Energie-Eingabeluke, eine [Redstone-Luke](hatches.md) und eine Item-Eingabeluke. Vorne
sitzt statt der Redstone-Luke der Controller. Die Luken sind fest eingebaut.

## Energie

Der Energiepuffer ist am Anfang voll und reicht für <Number of="black_hole.cellTicksHeld" unit="Ticks" />.
Schließe in dieser Zeit Energie an eine Energie-Eingabeluke an. Die Energie in der Zelle lässt
sich nicht entnehmen.

Die Zelle verbraucht Energie, solange ihr Chunk geladen ist.

## Das Schwarze Loch füttern

Items, Pfeile und Kiesel fliegen durch das Kraftfeld. Spieler und Kreaturen kommen nicht durch. Wirf Items in die Zelle
oder leite sie in eine Item-Eingabeluke. Mit dem **Auto-Eingang** holt die Luke Items aus dem Behälter neben ihr. Die
Luken stoppen, sobald das Schwarze Loch
<Number of="black_hole.cellFedUpTo" unit="%" /> erreicht.

## Wie das Schwarze Loch ausbricht

In diesen Fällen wird die Zelle zerstört und das Schwarze Loch ist wieder frei:

- Der Energiepuffer ist leer.
- Ein Block der Zelle wird zerstört.
- Das Schwarze Loch ist größer als <Number of="black_hole.cellBreaksAbove" unit="%" /> und bleibt es
  <Number of="black_hole.cellBreakTicks" unit="Ticks" /> lang.

Du kannst es mit einer weiteren Zelle wieder einfangen.

## Redstone-Signal

Das Signal der Redstone-Luken und des Controllers zeigt die Größe des Schwarzen Lochs. Ohne Schwarzes Loch gibt es kein Signal.

| Größe | Signal |
|---|---|
| 30% | 5 |
| 50% | 8 |
| 80% | 12 |
| 90% | 13 |
| 100% | 15 |

## Die Zelle entfernen

Wenn das Schwarze Loch weg ist, schleiche und klicke mit einem Schraubenschlüssel rechts auf die Zelle. Du bekommst sie
zurück.

## Problemlösung

<Status ids="no_power, too_large, no_hole" />

## <a name="crafting" />Herstellung

<Row>
<RecipeFor id="containment_projector" />
<RecipeFor id="containment_base" />
<RecipeFor id="containment_cell" />
</Row>
