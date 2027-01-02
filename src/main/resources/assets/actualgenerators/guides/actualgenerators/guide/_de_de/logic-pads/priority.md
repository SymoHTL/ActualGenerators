---
navigation:
  title: Priorität und Verteilung
  parent: logic-pads/index.md
  position: 70
translated_from: "c37e0104"
---

# Priorität und Verteilung

Wenn mehrere Pads auf demselben Kanal empfangen, bestimmen **Priorität** und **Verteilung**, welches Pad zuerst etwas bekommt.

## Priorität

Pads mit höherer Priorität empfangen zuerst. Ein Pad mit niedrigerer Priorität bekommt nur, wofür die anderen keinen Platz
haben. Die Einstellung steht im Feld **In**. Sie beginnt bei 0 und kann negativ sein.

**Beispiel:** Zwei Truhen empfangen auf demselben Kanal. Die Haupttruhe hat Priorität 0, die Überlauftruhe hat Priorität -1.
Die Überlauftruhe bekommt nur dann Items, wenn die Haupttruhe voll ist.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="4" z="1" p:facing="up" />
  <Pad x="4" z="0" side="south" sends="1" />
  <Block id="minecraft:barrel" x="2" z="1" p:facing="up" />
  <Pad x="2" z="0" side="south" receives="1" />
  <Block id="minecraft:barrel" x="0" z="1" p:facing="up" />
  <Pad x="0" z="0" side="south" receives="1" />
  <BoxAnnotation min="4 0 0.8" max="5 1 1" color="#dddddd">
    Sendet die Items.
  </BoxAnnotation>
  <BoxAnnotation min="2 0 0.8" max="3 1 1" color="#dddddd">
    Hauptlager mit Priorität 0. Es wird zuerst gefüllt.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0.8" max="1 1 1" color="#dddddd">
    Überlauflager mit Priorität -1. Es wird zuletzt gefüllt.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Verteilung

Die Verteilung bestimmt, wie ein Pad seine Items auf Empfänger mit **gleicher** Priorität aufteilt. Du änderst sie am
sendenden Pad mit dem Knopf **Ziel** im Feld **Out**. **Push** hat einen eigenen Knopf **Ziel**.

| Knopf | Wirkung |
|---|---|
| **Nächste** | Der Block, der am nächsten ist, wird zuerst gefüllt. Das ist die Voreinstellung. |
| **Reihum** | Jede Sendung geht an den nächsten Empfänger in der Reihe. |
| **Zufall** | Jede Sendung geht an einen zufälligen Empfänger. |
| **Gleich** | Jede Sendung wird gleichmäßig auf alle Empfänger verteilt. |

Um eine Reihe von Maschinen gleichmäßig zu versorgen, nimm **Reihum** oder **Gleich**.

## Siehe auch

- [Ein Lager sortieren](../tutorials/sorting.md)
- [Max](keep.md)
