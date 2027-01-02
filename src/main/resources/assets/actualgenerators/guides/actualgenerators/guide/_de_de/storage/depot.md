---
navigation:
  title: Depot
  parent: storage/index.md
  icon: actualgenerators:depot
  position: 40
item_ids:
  - actualgenerators:depot
translated_from: "066ad637"
---

# Depot

Das Depot ist ein Multiblock, der Items in [Kisten](crate.md) lagert. Jede Kiste fasst nur eine Art von Item.

<Multiblock id="depot">
  <BlockAnnotationTemplate id="actualgenerators:depot">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:crate">
    Fasst eine Art von Item.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:flux_glass">
    Die Wände können aus Fluxglas, Maschinengehäuse oder Polymerbelag bestehen.
  </BlockAnnotationTemplate>
</Multiblock>

## Bauen

1. Setze den Controller, öffne ihn und wechsle zum Reiter **Bauen**. Dort stehen die Blöcke, die noch fehlen.
2. Klicke auf das Auge, um eine Vorschau der Struktur zu sehen. Mit **Bauen** setzt du die Blöcke aus deinem
   Inventar.
3. Setze eine Item-Eingabeluke und eine Item-Ausgabeluke ein. Sie können jedes Maschinengehäuse in der obersten oder
   untersten Ebene ersetzen.

Statt Maschinengehäuse kannst du auch Polymerbelag verwenden.

[Multiblöcke bauen](../multiblocks/building.md) erklärt diese Schritte genauer.

## Größen

| Größe | Kisten | Fassungsvermögen insgesamt |
|---|---|---|
| 3×3×3 | 1 | <Number of="crate.items" unit="Items" /> |
| 5×5×5 | 27 | <Number of="floor(crate.items * stores.largestSizeFactor ^ (27 / 343) + 0.5) * 27" unit="Items" /> |
| 7×7×7 | 125 | <Number of="floor(crate.items * stores.largestSizeFactor ^ (125 / 343) + 0.5) * 125" unit="Items" /> |
| 9×9×9 | 343 | <Number of="floor(crate.items * stores.largestSizeFactor + 0.5) * 343" unit="Items" /> |

Ein Band aus [Speicherringen](storage-rings.md) vervielfacht das Fassungsvermögen.

Wenn eine Kiste voll ist, füllt das Depot die nächste leere Kiste mit demselben Item. Wenn du das Depot abbaust, bleiben
die Items in den Kisten.

## Das Fenster benutzen

Das Fenster zeigt alle Items im Depot. Mit dem Suchfeld findest du Items nach ihrem Namen. Gib `@` und den Namen einer
Mod ein, um nur ihre Items zu sehen.

- Klicke auf ein Item, um einen Stapel zu nehmen. Mit einem Rechtsklick nimmst du einen halben Stapel.
- Halte Umschalt gedrückt und klicke auf ein Item, um einen Stapel in dein Inventar zu verschieben.
- Klicke mit einem Item auf die Liste, um es einzulagern.

## Barren, Blöcke und Klumpen

Ein Barren, sein Block und seine Klumpen zählen als eine Art von Item. Du kannst zum Beispiel Eisenblöcke einlagern und
Eisenklumpen herausnehmen.

Ausgabeluken, Rohre und Logik-Pads entnehmen Barren. Wenn du Blöcke oder Klumpen willst, lege einen
[Filter](../logic-pads/filters.md) dafür in die Item-Ausgabeluke.

## Problemlösung

<Status ids="not_formed" />

## Herstellung

<Row>
<RecipeFor id="depot" />
<RecipeFor id="flux_glass" />
</Row>

## Siehe auch

- [Kiste](crate.md)
- [Speicherringe](storage-rings.md)
- [Lager](index.md)
