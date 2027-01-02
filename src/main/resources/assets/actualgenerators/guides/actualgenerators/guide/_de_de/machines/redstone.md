---
navigation:
  title: Redstone-Modi
  parent: machines/index.md
  icon: minecraft:lever
  position: 20
translated_from: "f9adcb77"
---

# Redstone-Modi

Du kannst eine Maschine mit einem Redstone-Signal ein- und ausschalten. Öffne die Maschine und klicke auf den Knopf mit
dem Hebel, um den Modus zu ändern. Ein Linksklick wechselt zum nächsten Modus, ein Rechtsklick zum vorigen.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:stone" x="0" y="0" z="0" />
  <Block id="minecraft:stone" x="1" y="0" z="0" />
  <Block id="minecraft:lever" x="0" y="1" z="0" p:face="floor" p:facing="north" p:powered="true" />
  <Block id="actualgenerators:block_shifter" x="1" y="1" z="0" p:facing="north" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

| Modus | Die Maschine arbeitet |
|---|---|
| Ignoriert | immer |
| Braucht Signal | nur, solange sie ein Redstone-Signal bekommt |
| Braucht kein Signal | nur, solange sie **kein** Redstone-Signal bekommt |

## Wenn eine Maschine aus ist

Die Maschine verbraucht keine Energie und keine Items, und sie stellt nichts her. Das Fenster zeigt den Grund:

<Status ids="redstone.with_signal, redstone.without_signal" />

Auto-Eingang, Auto-Ausgang, Trichter und Rohre bewegen weiterhin Items, Fluide und Energie.

## Multiblöcke

Leite das Signal zum Controller. Du kannst auch eine Redstone-Luke einsetzen und sie auf **Steuerung** stellen. Siehe
[Luken](../multiblocks/hatches.md).

## Blöcke ohne Redstone-Modus

Lagerblöcke wie der Stoßspeicher und das Depot haben keinen Redstone-Modus, der Energieinjektor auch nicht. Logik-Pads
haben [ihre eigenen Redstone-Modi](../logic-pads/redstone.md).
