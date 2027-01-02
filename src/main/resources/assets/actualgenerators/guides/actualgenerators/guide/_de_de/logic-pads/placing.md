---
navigation:
  title: Pads platzieren
  parent: logic-pads/index.md
  position: 10
translated_from: "64123170"
---

# Pads platzieren

Schleiche und klicke mit rechts auf eine Seite eines Blocks, um ein Logik-Pad daran anzubringen. Das Pad erreicht den
Block nur über diese Seite.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:furnace" x="1" z="0" p:lit="true" />
  <Block id="minecraft:stone_bricks" x="1" z="1" />
  <Block id="minecraft:barrel" x="1" y="1" z="1" p:facing="up" />
  <Pad x="1" y="1" z="0" side="down" receives="1" />
  <Pad x="1" y="1" z="0" side="south" sends="1" />
  <BoxAnnotation min="1 1 0" max="2 1.2 1" color="#dddddd">
    Dieses Pad liegt oben auf dem Ofen.
  </BoxAnnotation>
  <BoxAnnotation min="1 1.2 0.8" max="2 2 1" color="#dddddd">
    Dieses Pad hängt am Fass. Beide Pads teilen sich den Platz eines Blocks.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

- **Die Seite ist wichtig.** Ein Pad oben auf dem Ofen legt die Items hinein, die geschmolzen werden sollen. Ein Pad an
  der Seite legt Brennstoff hinein. Ein Pad an der Unterseite holt das Ergebnis heraus.
- **In den Platz eines Blocks passen bis zu sechs Pads**, eines für jede Richtung. Eine Lücke von einem Block zwischen
  zwei Maschinen reicht für die Pads beider Maschinen.
- **Bei einer Reihe von Maschinen** schleichst du und klickst mit rechts auf die Kante eines Pads, das schon hängt. Das
  nächste Pad kommt daneben, an die nächste Maschine.
- **Wenn du den Block hinter einem Pad abbaust**, fällt das Pad mit seinen Filtern und seinem Upgrade zu Boden.

## Was ein Pad anzeigt

| Du siehst | Bedeutung |
|---|---|
| Farbiger Ring | Die Farben der Kanäle, die dieses Pad nutzt |
| Dunkler Ring | In, Out und Push sind alle aus |
| Hellrote Ecken | Das Pad arbeitet nur mit einem Redstone-Signal, oder es ist pausiert |
| Dunkelrote Ecken | Das Pad steht still, solange es ein Redstone-Signal bekommt |

Die Ecken zeigen die Einstellung des Pads. Sie ändern sich nicht, wenn das Signal an- oder ausgeht.

## Siehe auch

- [Netzwerke](networks.md)
- [Redstone](redstone.md)
- [Seiten und automatische Ausgabe](../machines/sides.md)
