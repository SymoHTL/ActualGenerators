---
navigation:
  title: Eine Einstellung für viele Maschinen
  parent: tutorials/index.md
  icon: actualgenerators:config_card
  position: 60
translated_from: "c6d56d33"
---

# Eine Einstellung für viele Maschinen

Eine Konfigurationskarte kopiert ein Logik-Pad und bringt es an vielen Maschinen auf einmal an.

Du brauchst:

- eine <ItemLink id="config_card" />
- ein <ItemLink id="logic_pad" /> für jede Maschine
- einen <ItemLink id="filter" /> und ein Stufen-Upgrade für jedes Pad, falls das erste Pad sie hat

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:furnace" x="0" y="0" z="0" />
  <Block id="minecraft:furnace" x="1" y="0" z="0" />
  <Block id="minecraft:furnace" x="2" y="0" z="0" />
  <Block id="minecraft:furnace" x="3" y="0" z="0" />
  <Block id="minecraft:furnace" x="0" y="0" z="2" />
  <Block id="minecraft:furnace" x="1" y="0" z="2" />
  <Block id="minecraft:furnace" x="2" y="0" z="2" />
  <Block id="minecraft:furnace" x="3" y="0" z="2" />
  <Pad x="3" y="1" z="0" side="down" receives="1" />
  <DiamondAnnotation pos="3.5 1.5 0.5" color="#00e000">
    Die erste Maschine und das Pad, das du kopiert hast.
  </DiamondAnnotation>
  <DiamondAnnotation pos="0.5 1.5 2.5" color="#00e000">
    Die letzte Maschine an der gegenüberliegenden Ecke.
  </DiamondAnnotation>
  <BoxAnnotation min="0 0 0" max="4 1 3" color="#dddddd">
    Jeder Ofen in dieser Zone bekommt das gleiche Pad.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Richte das Pad an der ersten Maschine ein. Wähle Netzwerk, Kanal und alle anderen Einstellungen.
2. Schleiche und mach mit der Konfigurationskarte einen Rechtsklick auf dieses Pad, um es zu kopieren.
3. Mach mit der Karte einen Rechtsklick auf die erste Maschine, nicht auf ihr Pad.
4. Schau auf die letzte Maschine an der gegenüberliegenden Ecke. Die Größe der Zone steht über der Schnellzugriffsleiste.
5. Mach auch dort einen Rechtsklick. Ein Fenster öffnet sich.
6. Prüfe im Fenster die Maschine und die Seite. Klicke dann auf **Anbringen**.

![Das Fenster der Konfigurationskarte mit zwei gewählten Ecken](../pictures/pad-area.png)

Die Zone kann mehrere Reihen und Etagen umfassen, bis zu <Number of="logic_pads.areaBlocks" unit="Blöcke" />. Mit einem
Klick kannst du bis zu <Number of="logic_pads.areaPads" unit="Pads" /> anbringen oder abnehmen.

Das Fenster zeigt, wie viele Pads, Filter und Upgrades du brauchst und hast. Sie kommen zuerst aus deinem Inventar. Der
Rest kommt aus dem ME- oder RS-System, mit dem [deine Karte](../tools/config-card.md) oder dein Netzwerk verbunden ist.

## Die Pads wieder abnehmen

Wähle dieselbe Zone und klicke auf **Abnehmen**. Das entfernt nur die Pads im Netzwerk der Karte. Du bekommst
sie samt Inhalt zurück.

## Alle Pads später ändern

Gib dem ersten Pad ein [Label](../logic-pads/labels.md), bevor du es kopierst. Pads mit demselben Label teilen sich ihre
Einstellungen. Du änderst dann nur noch eines.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| „Fehlt: 20 Logik-Pads und 4 Filter“ | Besorge diese Items. |
| „Reicht für 5 von 8 Pads“ | Besorge die fehlenden Items. Oder klicke auf **Anbringen**, um schon 5 Pads anzubringen. |
| „3 Pads außer Reichweite“ | Lege ein [Reichweiten-Upgrade](../logic-pads/networks.md) in deinen Energieinjektor. |
| „Bei 2 darfst du nicht bauen“ | Diese Stellen liegen im geschützten Gebiet eines anderen Spielers. Bitte ihn um Erlaubnis. |
| „Zu groß“ | Wähle eine kleinere Zone. |
| „Das Netzwerk der Karte ist weg“ | Kopiere ein Pad, das in einem Netzwerk ist. |
| „Karte enthält ein Maschinen-Setup“ | Schleiche und klicke mit rechts auf das Pad, nicht auf die Maschine dahinter. |

Ein Rechtsklick mit der Karte in die Luft löscht die Ecken.

## Siehe auch

- [Einstellungen kopieren und teilen](../logic-pads/sharing-setups.md)
- [Eine Wand aus Maschinen](machine-wall.md)
- [Mehrere Öfen versorgen](supplying-furnaces.md)
