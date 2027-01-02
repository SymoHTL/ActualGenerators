---
navigation:
  title: Kompressions-Erweiterung
  parent: storage/add-ons.md
  icon: actualgenerators:compression_add_on
  position: 10
item_ids:
  - actualgenerators:compression_add_on
translated_from: "77cd7a0e"
---

# Kompressions-Erweiterung

Mit der Kompressions-Erweiterung zählt ein [Depot](depot.md) alle Formen eines Materials als eine Sorte. Solche Formen sind
zum Beispiel Klumpen, Barren und Blöcke.

<BlockImage id="compression_add_on" scale="4" />

Ohne diese Erweiterung braucht jedes Item eine eigene Kiste. Klumpen, Barren und Blöcke sind dann drei verschiedene Items.

Mit ihr teilen sich alle Formen ihre Kisten. Du kannst zum Beispiel Eisenblöcke einlagern und Eisenklumpen herausnehmen.

Das gilt für jedes Item, das du neun zu eins und wieder zurück verarbeiten kannst, etwa Redstone. Auch die komprimierten
Blöcke anderer Mods zählen dazu. Eine Sorte hat bis zu 12 Formen.

Das Depot nimmt einen komprimierten Block nicht an, wenn er mehr Items wert ist, als noch hineinpassen.

## Die Form wählen

Rohre, Logik-Pads und Lagersysteme sehen zuerst nur die Barren. So änderst du das:

1. Öffne das Depot und klicke auf das Auge neben dem Suchfeld.
2. Klicke auf ein Item, um zur nächsten Form zu wechseln. Mit einem Rechtsklick gehst du eine Form zurück.

**Alle Formen** zeigt jede Form mit einem Teil der gesamten Menge. 100 Eisenbarren erscheinen zum Beispiel als 11 Blöcke und
1 Barren.

Diese Einstellung ändert nicht, was du einlagern kannst. Ein [Filter](../logic-pads/filters.md) in einer Luke oder einem
Logik-Pad entnimmt weiterhin die Form, die du dort festlegst.

## Die Erweiterung entfernen

Du verlierst nichts, wenn du die Erweiterung entfernst. Das Depot zeigt das Metall dann als Barren. Ein paar Klumpen, die
keinen ganzen Barren ergeben, können in einer Kiste übrig bleiben. Sie kommen zuletzt heraus.

## Herstellung

<RecipeFor id="compression_add_on" />

## Siehe auch

- [Lager-Erweiterungen](add-ons.md)
- [Depot](depot.md)
