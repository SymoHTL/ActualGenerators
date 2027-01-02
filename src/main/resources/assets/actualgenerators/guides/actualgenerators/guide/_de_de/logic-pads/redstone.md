---
navigation:
  title: Redstone
  parent: logic-pads/index.md
  position: 80
translated_from: "7fd89d3b"
---

# Redstone

Ein Redstone-Signal kann ein Pad ein- oder ausschalten. Pads können Redstone-Signale auch über das Netzwerk senden.

## Redstone-Modi

**In**, **Out** und **Push** haben je einen Knopf für den Redstone-Modus.

| Modus | Wirkung |
|---|---|
| **Immer** | Ignoriert Redstone. Das ist die Voreinstellung für **In** und **Push**. |
| **Mit Signal** | Arbeitet nur mit einem Redstone-Signal. Das ist die Voreinstellung für **Out**. |
| **Kein Signal** | Arbeitet nur ohne Redstone-Signal. |

Das Signal muss am Pad ankommen, nicht am Block dahinter.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="1" z="1" p:facing="up" />
  <Pad x="1" z="0" side="south" sends="1" />
  <Block id="minecraft:stone_bricks" x="0" z="1" />
  <Block id="minecraft:lever" x="0" z="0" p:face="wall" p:facing="north" p:powered="true" />
  <BoxAnnotation min="0 0 0.4" max="1 1 1" color="#dddddd">
    Der Hebel ist neben dem Pad. Deshalb bekommt das Pad ein Signal.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Ein Redstone-Signal senden

Öffne an beiden Pads den Reiter **Redstone** und wähle denselben Kanal. Ein Pad liest das Signal. Schalte dort **Out** ein.
Das andere Pad gibt das Signal aus. Schalte dort **In** ein. Es versorgt seinen Block mit dem Signal, wie ein Hebel. Das
kostet keine FE und funktioniert ohne Energieinjektor.

**Out** kann drei Dinge lesen:

| Knopf | Signalstärke |
|---|---|
| **Signal** | Das Redstone-Signal am Pad, zum Beispiel von einem Hebel |
| **Komparator** | Was ein Komparator an diesem Block ausgeben würde. Bei einer Truhe hängt das davon ab, wie voll sie ist. |
| **Bestand** | Wie viele Items der Block enthält. Trage bei **Voll** die Menge ein, die Stärke 15 ergibt. |

Lege bei **Bestand** einen [Filter](filters.md) in den Reiter, um nur bestimmte Items zu zählen.

Wenn mehrere Pads auf demselben Kanal senden, zählt das stärkste Signal.

## Siehe auch

- [Ein kabelloser Hebel](../tutorials/redstone-link.md)
- [In, Out und Push](in-out-push.md)
