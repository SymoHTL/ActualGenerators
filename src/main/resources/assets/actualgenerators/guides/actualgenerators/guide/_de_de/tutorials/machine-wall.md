---
navigation:
  title: Eine Wand aus Maschinen
  parent: tutorials/index.md
  icon: actualgenerators:corrosion_cell
  position: 65
translated_from: "5f9910f4"
---

# Eine Wand aus Maschinen

Eine Konfigurationskarte kopiert die Einstellungen und Upgrades einer Maschine auf eine ganze Wand aus Maschinen.

Du brauchst:

- eine <ItemLink id="config_card" />
- eine Maschine mit den gewünschten Einstellungen und Upgrades
- die gleichen Upgrades für jede weitere Maschine

<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:corrosion_cell" x="0" y="0" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="1" y="0" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="2" y="0" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="0" y="1" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="1" y="1" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="2" y="1" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="5" y="0" z="0" p:facing="north" />
  <DiamondAnnotation pos="5.5 1.5 0.5" color="#00e000">
    Die Maschine, die du kopiert hast.
  </DiamondAnnotation>
  <BoxAnnotation min="0 0 0" max="3 2 1" color="#dddddd">
    Diese Maschinen berühren sich. Ein Klick richtet alle ein.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Richte die erste Maschine ein. Wähle ihre Seiten und den Redstone-Modus und setze ihre Upgrades ein.
2. Schleiche und mach mit der Konfigurationskarte einen Rechtsklick auf diese Maschine, um sie zu kopieren.
3. Platziere die anderen Maschinen direkt nebeneinander.
4. Mach mit der Karte einen Rechtsklick auf eine davon. Ein Fenster öffnet sich.
5. Klicke auf **Alle verbundenen** und dann auf **Einrichten**.

![Das Fenster der Konfigurationskarte an einer Wand aus sechs Maschinen](../pictures/machine-card.png)

Die Maschinen müssen vom selben Typ sein und sich Seite an Seite berühren. Diagonal zählt nicht. Ein Klick richtet
höchstens <Number of="logic_pads.cardMachines" unit="Maschinen" /> ein.

## Das Fenster

- **Kopiert:** Klicke auf ein Symbol, wenn du diesen Teil nicht kopieren willst. Die Karte merkt sich deine Auswahl.
- **Upgrades:** Das Fenster zeigt, wie viele du brauchst und wie viele du hast. Sie kommen zuerst aus deinem Inventar,
  dann aus einem [verbundenen Lagersystem](../tools/config-card.md).
- **Zurück:** Upgrades, die vorher in den Maschinen waren.

Auch wenn du nicht genug Upgrades hast, bekommen alle Maschinen die Einstellungen. Zuerst bekommt die angeklickte
Maschine ihre Upgrades, danach die Maschinen in ihrer Nähe.

Fehlt einer Maschine für die Welt ihr Filter, bekommt sie Zone und Modus nicht. So arbeitet sie nicht ohne den Filter.

## Problemlösung

| Du siehst in Rot | Lösung |
|---|---|
| „Nicht genug für 3 Maschinen“ | Besorge die Upgrades aus der Zeile darunter oder mach ohne sie weiter. |
| „Bei 2 darfst du nicht bauen“ | Diese Maschinen stehen im geschützten Gebiet eines anderen Spielers. Bitte ihn um Erlaubnis. |
| „2 in fremden Netzwerken“ | Diese Energieinjektoren gehören zu einem Netzwerk, das du nicht benutzen darfst. |
| „Kein Zugriff auf das Netzwerk der Karte“ | Der Besitzer des Netzwerks muss dir [Zugriff geben](../logic-pads/networks.md). |
| „ME-System: außer Reichweite“ | Geh näher an einen Drahtlosen ME-Zugangspunkt. |

## Siehe auch

- [Konfigurationskarte](../tools/config-card.md)
- [Eine Einstellung für viele Maschinen](copying-pads.md)
