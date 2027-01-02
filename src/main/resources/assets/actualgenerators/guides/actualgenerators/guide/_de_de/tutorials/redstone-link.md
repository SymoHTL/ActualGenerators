---
navigation:
  title: Ein kabelloser Hebel
  parent: tutorials/index.md
  icon: minecraft:lever
  position: 70
translated_from: "7231302a"
---

# Ein kabelloser Hebel

Diese Anlage überträgt ein Redstone-Signal ohne Redstone-Staub an einen anderen Ort. Einen Energieinjektor brauchst du
dafür nicht.

Du brauchst:

- 2× <ItemLink id="logic_pad" />
- ein <ItemLink id="linking_tool" />
- einen Hebel

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:stone_bricks" x="5" z="1" />
  <Block id="minecraft:stone_bricks" x="4" z="1" />
  <Block id="minecraft:lever" x="5" z="0" p:face="wall" p:facing="north" p:powered="true" />
  <Pad x="4" z="0" side="south" sends="1" />
  <Block id="minecraft:redstone_lamp" x="0" z="1" p:lit="true" />
  <Pad x="0" z="0" side="south" receives="1" />
  <BoxAnnotation min="4 0 0.5" max="6 1 1" color="#dddddd">
    Der Hebel ist neben diesem Pad. Das Pad sendet sein Signal.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0.8" max="1 1 1" color="#dddddd">
    Dieses Pad schaltet die Lampe ein.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Platziere ein Pad an einer Wand und direkt daneben einen Hebel.
2. Platziere das zweite Pad an der Lampe, Tür oder Maschine, die du steuern willst.
3. Erstelle mit dem Linkwerkzeug ein [Netzwerk](../logic-pads/networks.md) und füge beide Pads hinzu.
4. Öffne das erste Pad. Schalte **Out** im Reiter **Redstone** ein. Es steht schon auf **Signal**.
5. Öffne das zweite Pad. Schalte **In** im Reiter **Redstone** ein.

Der Hebel steuert jetzt die Lampe. Knöpfe, Druckplatten und Redstone-Staub funktionieren auch.

## Mehrere Maschinen ausschalten

1. Platziere ein Pad an jeder Maschine und schalte **In** im Reiter **Redstone** ein.
2. Öffne jede Maschine und klicke auf den Redstone-Knopf, bis dort **Braucht Signal** steht.

Der Hebel schaltet jetzt alle diese Maschinen ein und aus.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| Nichts passiert | Prüfe, ob der Hebel direkt neben dem Pad ist und beide Pads denselben Kanal benutzen. |
| Die Lampe ist immer an | Ein anderes Pad sendet auf demselben Kanal ein Signal. Benutze einen anderen Kanal. |

## Siehe auch

- [Redstone](../logic-pads/redstone.md)
- [Redstone-Modi](../machines/redstone.md)
