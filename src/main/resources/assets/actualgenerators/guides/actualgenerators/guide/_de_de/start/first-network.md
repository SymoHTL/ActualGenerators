---
navigation:
  title: Dein erstes Netzwerk
  parent: start/index.md
  icon: actualgenerators:logic_pad
  position: 30
translated_from: "d616ef2b"
---

# Dein erstes Netzwerk

Logik-Pads transportieren Items, Fluide und Energie ohne Rohre zwischen Blöcken. Auf dieser Seite verbindest du zwei
Truhen.

Du brauchst:

- 2× <ItemLink id="logic_pad" />
- einen <ItemLink id="energy_injector" />, der die Energie für den Transport liefert
- ein <ItemLink id="linking_tool" />, mit dem du Pads zu einem Netzwerk hinzufügst
- einen Generator, der schon Energie erzeugt hat

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:chest" x="4" p:facing="north" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <Block id="minecraft:chest" x="0" p:facing="north" />
  <Pad x="0" z="-1" side="south" receives="1" />
  <Block id="actualgenerators:energy_injector" x="2" z="2" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="3" z="2" p:facing="north" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    **Out** ist eingeschaltet. Dieses Pad nimmt Items aus der Truhe.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 -0.2" max="1 1 0" color="#dddddd">
    **In** ist eingeschaltet. Dieses Pad legt die Items in die Truhe.
  </BoxAnnotation>
  <BlockAnnotationTemplate id="actualgenerators:energy_injector">
    Nimmt Energie aus dem Generator daneben.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Nimm ein Logik-Pad in die Hand. Schleiche und klicke mit rechts auf eine Truhe, um das Pad zu platzieren. Mach
   dasselbe bei der anderen Truhe.
2. Platziere den Energieinjektor direkt neben deinem Generator.
3. Mach mit dem Linkwerkzeug einen Rechtsklick auf das erste Pad. Gib einen Namen ein und klicke auf **Neu**.
4. Mach mit dem Werkzeug einen Rechtsklick auf das zweite Pad und drücke Enter. Mach dasselbe beim Energieinjektor.
5. Klicke mit rechts auf das Pad an der ersten Truhe. Schalte **Out** im Reiter **Items** ein und stelle den
   Redstone-Modus auf **Immer**.
6. Klicke mit rechts auf das Pad an der zweiten Truhe und schalte **In** ein.

![Das Fenster eines Pads mit dem Reiter Items und dem Feld Out](../pictures/pad-out.png)

Die Items wandern jetzt von der ersten Truhe in die zweite.

Pads funktionieren bis zu <Number of="logic_pads.baseRange" unit="Blöcke" /> vom Mittelpunkt ihres Netzwerks entfernt.
[Upgrades](../logic-pads/networks.md) vergrößern diese Reichweite.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| **Out** zeigt „wartet“ | Stelle den Redstone-Modus von **Out** auf **Immer**. |
| „kein Netz“ | Mach mit dem Linkwerkzeug einen Rechtsklick auf das Pad. |
| „zu weit“ | Platziere die Pads näher beieinander. |
| Die Pads sind richtig eingestellt, aber nichts bewegt sich | Prüfe, ob der Energieinjektor Energie hat. |

## Siehe auch

- [Mehrere Öfen versorgen](../tutorials/supplying-furnaces.md)
- [Logik-Pads](../logic-pads/index.md)
