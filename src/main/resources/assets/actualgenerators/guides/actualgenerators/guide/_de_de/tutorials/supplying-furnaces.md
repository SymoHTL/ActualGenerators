---
navigation:
  title: Mehrere Öfen versorgen
  parent: tutorials/index.md
  icon: minecraft:furnace
  position: 20
translated_from: "f2da2a0d"
---

# Mehrere Öfen versorgen

Diese Anlage schickt Erz aus einem Fass in mehrere Öfen.

Du brauchst:

- ein <ItemLink id="logic_pad" /> für das Fass und eines für jeden Ofen
- einen <ItemLink id="energy_injector" /> mit Energie
- ein <ItemLink id="linking_tool" />
- eine <ItemLink id="config_card" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="4" p:facing="up" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <Block id="minecraft:furnace" x="0" z="1" p:lit="true" />
  <Block id="minecraft:furnace" x="1" z="1" p:lit="true" />
  <Block id="minecraft:furnace" x="2" z="1" p:lit="true" />
  <Pad x="0" y="1" z="1" side="down" receives="1" />
  <Pad x="1" y="1" z="1" side="down" receives="1" />
  <Pad x="2" y="1" z="1" side="down" receives="1" />
  <Block id="actualgenerators:energy_injector" x="3" z="3" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    Dieses Pad nimmt Items aus dem Fass und schickt sie ins Netzwerk.
  </BoxAnnotation>
  <BoxAnnotation min="0 1 1" max="3 1.2 2" color="#dddddd">
    Diese Pads legen Items von oben in die Öfen. Oben ist bei einem Ofen die Eingangsseite.
  </BoxAnnotation>
  <BoxAnnotation min="3 0 3" max="4 1 4" color="#dddddd">
    Der Energieinjektor liefert die Energie für den Transport.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Schleiche und platziere mit Rechtsklick ein Pad am Fass und eines **oben** auf jedem Ofen. Lege Brennstoff in die Öfen.
2. Erstelle mit dem Linkwerkzeug ein [Netzwerk](../logic-pads/networks.md). Füge dann jedes Pad und den Energieinjektor mit dem Werkzeug hinzu.
3. Öffne das Pad am Fass. Schalte **Out** im Reiter **Items** ein und stelle den Redstone-Modus auf **Immer**.
4. Öffne das Pad an einem Ofen und schalte **In** im selben Reiter ein.
5. Kopiere die Einstellungen dieses Pads mit einer <ItemLink id="config_card" /> auf die anderen Öfen.

![Das Feld Out des Pads am Fass](../pictures/pad-out.png)

## Problemlösung

| Du siehst | Lösung |
|---|---|
| **Out** zeigt „wartet“ | Das Pad wartet auf ein Redstone-Signal. Stelle den Redstone-Modus auf **Immer**. |
| „Kein Netzwerk“ | Füge das Pad mit dem Linkwerkzeug zu deinem Netzwerk hinzu. |
| In den Öfen kommt nichts an | Prüfe, ob die Pads oben auf den Öfen sind und denselben Kanal benutzen. |

## Siehe auch

- [Kanäle](../logic-pads/channels.md)
- [Filter](../logic-pads/filters.md)
- [Eine Einstellung für viele Maschinen](copying-pads.md)
