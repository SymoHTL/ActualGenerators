---
navigation:
  title: Kanäle
  parent: logic-pads/index.md
  position: 30
translated_from: "8cb103c2"
---

# Kanäle

Ein Kanal verbindet die Pads, die zusammengehören. Ein Pad sendet nur an Pads, die denselben Kanal nutzen. Jedes Netzwerk
hat 16 Kanäle.

In diesem Beispiel kommen Erz und Kohle an verschiedene Seiten desselben Ofens. Beide haben einen eigenen Kanal.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:furnace" x="1" z="1" p:lit="true" />
  <Pad x="1" y="1" z="1" side="down" receives="1" />
  <Pad x="0" z="1" side="east" receives="2" />
  <Block id="minecraft:barrel" x="4" z="1" p:facing="up" />
  <Pad x="4" z="0" side="south" sends="1" />
  <Block id="minecraft:barrel" x="5" z="1" p:facing="up" />
  <Pad x="5" z="0" side="south" sends="2" />
  <BoxAnnotation min="4 0 0.8" max="5 1 1" color="#dddddd">
    Sendet Erz auf Kanal 1.
  </BoxAnnotation>
  <BoxAnnotation min="5 0 0.8" max="6 1 1" color="#dddddd">
    Sendet Kohle auf Kanal 2.
  </BoxAnnotation>
  <BoxAnnotation min="1 1 1" max="2 1.2 2" color="#dddddd">
    Empfängt das Erz auf Kanal 1 und legt es von oben in den Ofen.
  </BoxAnnotation>
  <BoxAnnotation min="0.8 0 1" max="1 1 2" color="#dddddd">
    Empfängt die Kohle auf Kanal 2 und legt sie in den Slot für Brennstoff.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

Mit nur einem Kanal käme auch Kohle in den Slot für das Erz.

Nimm auch dann zwei Kanäle, wenn ein Pad eine Maschine leert und ein anderes Pad sie füllt. Auf demselben Kanal bekäme
die Maschine ihre eigenen Produkte zurück.

## Einen Kanal auswählen

![Das Fenster eines Pads](../pictures/pad-window.png)

Die 16 Zahlen oben im Fenster eines Pads sind die Kanäle. Klicke auf eine Zahl, um den Kanal zu öffnen. Im Textfeld am Ende
der Reihe gibst du dem Kanal einen Namen.

Die Reiter darunter zeigen, was der Kanal transportieren kann: **Items**, **Fluide**, **Energie** und **Redstone**. Mit
Mekanism gibt es auch den Reiter **Chemikalien**.

Ein Kanal kann alles davon gleichzeitig transportieren. Jeder Reiter hat auf jedem Kanal eigene Einstellungen. Achte beim
Einrichten eines Pads darauf, dass der richtige Kanal und der richtige Reiter offen sind.

## Siehe auch

- [In, Out und Push](in-out-push.md)
- [Filter](filters.md)
