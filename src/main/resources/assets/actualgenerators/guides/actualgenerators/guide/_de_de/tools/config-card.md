---
navigation:
  title: Konfigurationskarte
  parent: tools/index.md
  icon: actualgenerators:config_card
  position: 30
item_ids:
  - actualgenerators:config_card
translated_from: "219c055b"
---

# Konfigurationskarte

Die Konfigurationskarte kopiert die Einstellungen einer Maschine auf andere Maschinen. Das geht auch mit
[Logik-Pads](../logic-pads/sharing-setups.md).

<ItemImage id="config_card" scale="4" />

## Eine Maschine kopieren

1. Schleiche und klicke mit rechts auf die Maschine, die du kopieren willst.
2. Klicke mit der Karte in der Hand mit rechts auf eine andere Maschine. Ein Fenster öffnet sich.
3. Wähle **Nur diese** oder **Alle verbundenen** und klicke dann auf **Einrichten**.

[Eine Wand aus Maschinen](../tutorials/machine-wall.md) zeigt ein Beispiel und erklärt das Fenster.

Halte die Karte in der Zweithand, während du Maschinen derselben Art platzierst. Dann wird jede sofort eingerichtet.

## Was kopiert wird

| Einstellung | Maschinen |
|---|---|
| Seitenkonfiguration, Auto-Eingang und Auto-Ausgang | Alle Maschinen mit einstellbaren Seiten |
| Redstone-Modus | Alle Maschinen |
| Upgrades und Stufe | Alle Maschinen mit Upgrade-Slots |
| Gelernte Rezepte | Resonanzbrecher |
| Zone und Modus | [Maschinen für die Welt](../world/index.md) |
| Gelernte Blockarten | Blockversetzer |
| Gewählte Größe | [Multiblöcke](../multiblocks/index.md) |
| Filter | [Maschinen für die Welt](../world/index.md), [Luken](../multiblocks/hatches.md) |
| Redstone-Signal | [Luken](../multiblocks/hatches.md) |
| Netzwerk, <ItemLink id="link_range_upgrade" /> und <ItemLink id="unbound_link_card" /> | [Energieinjektor](../logic-pads/energy-injector.md) |

Jeder kopierte Filter verbraucht einen leeren <ItemLink id="filter" />.

Werkzeuge, Bücher, Erzkarten und Blöcke in den Slots einer Maschine werden nicht kopiert. Das Fenster zeigt, was nicht auf der Karte ist.

Bei einer Maschine anderer Art überträgt die Karte nur die Einstellungen, die beide Maschinen haben.

## Items aus einem ME- oder RS-System

Upgrades, Filter und Logik-Pads kommen zuerst aus deinem Inventar. Eine verknüpfte Karte nimmt den Rest aus deinem Lagersystem.

- **Applied Energistics 2:** Lege die Karte in den Verknüpfungs-Slot eines Drahtlosen ME-Zugangspunkts.
- **Refined Storage:** Nimm die Karte in die Hand, schleiche und klicke mit rechts auf einen Block des Netzwerks.

Du musst in Funkreichweite des Systems sein. Der Tooltip der Karte zeigt die Verknüpfung.

## Karte leeren

| Aktion | Wirkung |
|---|---|
| Rechtsklick in die Luft | Löscht die Einstellungen. Die Verknüpfung bleibt. |
| Schleichen und Rechtsklick in die Luft | Löst die Verknüpfung. Die Einstellungen bleiben. |

## Herstellung

<RecipeFor id="config_card" />

## Siehe auch

- [Eine Einstellung für viele Maschinen](../tutorials/copying-pads.md)
- [Seiten und automatische Ausgabe](../machines/sides.md)
