---
navigation:
  title: Einen Raum voller Maschinen versorgen
  parent: tutorials/index.md
  icon: actualgenerators:surge_bank
  position: 30
translated_from: "4f59b89a"
---

# Einen Raum voller Maschinen versorgen

Diese Anlage versorgt alle Maschinen in einem Raum aus einer einzigen Energiequelle. Der Transport von Energie kostet
nichts. Du brauchst deshalb keinen Energieinjektor.

Du brauchst:

- ein <ItemLink id="logic_pad" /> für die Energiequelle und eines für jede Maschine
- ein <ItemLink id="linking_tool" />
- eine <ItemLink id="config_card" />

<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:surge_bank" x="4" p:facing="north" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <Block id="actualgenerators:crystal_charger" x="0" z="1" p:facing="north" />
  <Block id="actualgenerators:crystal_charger" x="1" z="1" p:facing="north" />
  <Block id="actualgenerators:crystal_charger" x="2" z="1" p:facing="north" />
  <Pad x="0" y="1" z="1" side="down" receives="1" />
  <Pad x="1" y="1" z="1" side="down" receives="1" />
  <Pad x="2" y="1" z="1" side="down" receives="1" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    Dieses Pad nimmt Energie aus dem Stoßspeicher. Ein Stoßspeicher gibt Energie nur an seiner Vorderseite aus.
  </BoxAnnotation>
  <BoxAnnotation min="0 1 1" max="3 1.2 2" color="#dddddd">
    Diese Pads versorgen die Maschinen.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Platziere ein Pad an deinem Generator oder Energiespeicher. Wähle eine Seite, die Energie ausgibt.
2. Platziere ein Pad an jeder Maschine. Bei einem Multiblock gehört es an die Energie-Eingabeluke.
3. Erstelle mit dem Linkwerkzeug ein [Netzwerk](../logic-pads/networks.md) und füge jedes Pad mit dem Werkzeug hinzu.
4. Öffne das Pad an der Energiequelle. Schalte **Out** im Reiter **Energie** ein und stelle den Redstone-Modus auf
   **Immer**.
5. Öffne das Pad an einer Maschine. Schalte **In** im Reiter **Energie** ein.
6. Kopiere die Einstellungen dieses Pads mit der Konfigurationskarte auf die anderen Maschinen.

## Mehr Energie

Ein Pad ohne Upgrade sendet bis zu <Number of="logic_pads.energyPerTick[0]" unit="FE/t" />. Mit einem Eisenstufen-Upgrade
sind es <Number of="logic_pads.energyPerTick[1]" unit="FE/t" />. Nur das Pad an der Energiequelle braucht das
[Upgrade](../logic-pads/upgrades.md).

Reicht die Energie nicht für alle Maschinen, gib den wichtigsten eine höhere
[Priorität](../logic-pads/priority.md).

## Problemlösung

| Du siehst | Lösung |
|---|---|
| **Out** zeigt „wartet“ | Stelle den Redstone-Modus auf **Immer**. |
| Die Maschinen bekommen keine Energie | Prüfe, ob **Out** und **In** im Reiter **Energie** eingeschaltet sind, nicht im Reiter **Items**. |
| Die Maschinen bekommen zu wenig Energie | Lege ein Stufen-Upgrade in das Pad an der Quelle oder baue mehr Generatoren. |

## Siehe auch

- [Eine Einstellung für viele Maschinen](copying-pads.md)
- [Generatoren im Vergleich](../generators/index.md)
