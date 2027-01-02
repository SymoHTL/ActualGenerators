---
navigation:
  title: Netzwerke
  parent: logic-pads/index.md
  icon: actualgenerators:linking_tool
  position: 20
item_ids:
  - actualgenerators:linking_tool
  - actualgenerators:link_range_upgrade
  - actualgenerators:unbound_link_card
item_sections:
  reach: [link_range_upgrade, unbound_link_card]
translated_from: "9726f620"
---

# Netzwerke

Logik-Pads senden nur an Pads im selben Netzwerk. Mit dem Linkwerkzeug erstellst du Netzwerke und fügst Pads hinzu.

## Einem Netzwerk beitreten

1. Nimm das Linkwerkzeug und klicke mit rechts auf ein Pad oder einen <ItemLink id="energy_injector" />.
2. Um ein Netzwerk zu erstellen, tippe einen Namen ein und klicke auf **Neu**. Um einem beizutreten, klicke es in der
   Liste an.
3. Klicke mit rechts auf das nächste Pad und drücke Enter. Damit kommt es in dasselbe Netzwerk.

![Die Liste der Netzwerke](../pictures/network-picker.png)

Um ein Netzwerk zu verlassen, öffne das Pad und klicke zweimal mit rechts auf den Namen des Netzwerks.

Halte das Linkwerkzeug in der Hand. Dann siehst du Pads in der Nähe und die Namen ihrer Netzwerke auch durch Wände.

## Zugriff

Ein neues Netzwerk ist privat. Um das zu ändern, öffne ein Pad und klicke auf den Namen des Netzwerks.

| Einstellung | Wer das Netzwerk nutzen darf |
|---|---|
| **Privat** | Du und die Spieler, die du einlädst |
| **Team** | Dein FTB-Team und die Spieler, die du einlädst (benötigt FTB Teams) |
| **Offen** | Alle |

## <a name="reach" />Reichweite

Der Mittelpunkt eines Netzwerks ist die durchschnittliche Position seiner Pads. Pads, die zu weit davon entfernt sind,
arbeiten nicht mehr. Upgrades in einem Energieinjektor des Netzwerks erhöhen die Reichweite. Jedes Reichweiten-Upgrade
verdoppelt sie.

| Upgrades | Reichweite |
|---|---|
| Keine | <Number of="logic_pads.baseRange" unit="Blöcke" /> |
| 1 Reichweiten-Upgrade | <Number of="logic_pads.baseRange * 2" unit="Blöcke" /> |
| 4 Reichweiten-Upgrades | <Number of="logic_pads.baseRange * 16" unit="Blöcke" /> |
| <Number of="logic_pads.maxRangeUpgrades" /> Reichweiten-Upgrades | Die ganze Dimension |
| 1 Ungebundene Linkkarte | Alle Dimensionen |

Hat ein Netzwerk mehrere Energieinjektoren, zählt nur die größte Reichweite. Pads und Energieinjektoren arbeiten nur, solange
ihre Chunks geladen sind.

## Herstellung

<Row>
<RecipeFor id="linking_tool" />
<RecipeFor id="link_range_upgrade" />
<RecipeFor id="unbound_link_card" />
</Row>

## Siehe auch

- [Dein erstes Netzwerk](../start/first-network.md)
- [Kanäle](channels.md)
