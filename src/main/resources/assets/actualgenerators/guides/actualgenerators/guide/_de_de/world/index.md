---
navigation:
  title: Maschinen für die Welt
  icon: actualgenerators:block_shifter
  position: 70
translated_from: "2829bfe7"
---

# Maschinen für die Welt

Diese Maschinen bearbeiten eine Zone in ihrer Umgebung.

| Maschine | Was sie tut |
|---|---|
| <ItemLink id="block_shifter" /> | Baut Blöcke ab, setzt oder ersetzt sie und sammelt Fluide |
| <ItemLink id="pump" /> | Sammelt Wasser, Lava und andere Fluide |
| <ItemLink id="harvester" /> | Erntet Feldpflanzen und Bäume und pflanzt sie neu an |
| <ItemLink id="arc_pylon" /> | Tötet Kreaturen und sammelt ihre Beute und Erfahrung |

## Die Zone einstellen

Öffne den Reiter **Zone** auf der rechten Seite des Fensters.

![Der Reiter Zone eines Blockversetzers](../pictures/area-tab.png)

- **Größe** legt fest, wie lang die Zone in jeder Richtung ist.
- **Versatz** verschiebt die Zone.
- Das Auge zeigt den Umriss der Zone in der Welt.

Klicke auf einen Pfeil, um einen Wert um 1 Block zu ändern. Mit Rechtsklick oder mit Umschalt änderst du ihn um 4 Blöcke.

## Stufen-Upgrades

Ein Stufen-Upgrade erhöht die maximale Größe, den maximalen Versatz und die Chargengröße. Die Chargengröße gibt an, wie
viele Blöcke, Pflanzen oder Lichtbögen die Maschine auf einmal schafft.

| Stufe | Maximale Größe | Chargengröße |
|---|---|---|
| Keine | <Number of="world_machines.areaEdgePerTier[0]" unit="Blöcke" /> | ×<Number of="world_machines.atOncePerTier[0]" /> |
| Eisen | <Number of="world_machines.areaEdgePerTier[1]" unit="Blöcke" /> | ×<Number of="world_machines.atOncePerTier[1]" /> |
| Gold | <Number of="world_machines.areaEdgePerTier[2]" unit="Blöcke" /> | ×<Number of="world_machines.atOncePerTier[2]" /> |
| Diamant | <Number of="world_machines.areaEdgePerTier[3]" unit="Blöcke" /> | ×<Number of="world_machines.atOncePerTier[3]" /> |
| Netherit | <Number of="world_machines.areaEdgePerTier[4]" unit="Blöcke" /> | ×<Number of="world_machines.atOncePerTier[4]" /> |
| Ultimativ | <Number of="world_machines.areaEdgePerTier[5]" unit="Blöcke" /> | ×<Number of="world_machines.atOncePerTier[5]" /> |

Stufen-Upgrades ändern die Zeit pro Charge nicht, Geschwindigkeits- und Übertaktungs-Upgrades verkürzen sie. Größere Chargen
verbrauchen mehr Energie pro Tick.

## Filter

Lege einen <ItemLink id="filter" /> in den Slot **Filter**, um festzulegen, was eine Maschine für die Welt bearbeitet. Ohne
Filter bearbeitet sie alles. Klicke mit rechts auf den Filter im Slot, um ihn zu ändern.

| Maschine | Was in den Filter kommt |
|---|---|
| Blockversetzer | Blöcke zum Abbauen (**In**) und Setzen (**Out**), Fluide zum Sammeln |
| Pumpe | Das Fluid oder ein Eimer davon |
| Erntemaschine | Pflanze, Samen oder Ertrag, beim Baum Stamm oder Setzling |
| Lichtbogenmast | Die Kreatur (Knopf **Kreatur**) |

Der zweite Filterslot von Blockversetzer, Erntemaschine und Lichtbogenmast bestimmt, welche Beute sie behalten. **Alle andere
Beute zerstören sie.**

Du kannst auch einen Filter in die Hand nehmen, schleichen und mit rechts auf einen Block oder eine Kreatur klicken. Der [Photovore](../generators/photovore.md) und der
[Aufpralldynamo](../generators/impact-dynamo.md) haben ebenfalls einen Filterslot.

## Ausgabe

Was sie sammeln, lagern sie in ihren eigenen Slots oder Tanks. Schalte **Auto-Ausgang** ein, um es in Truhen, Tanks oder Rohre
daneben zu leiten.

## Geschützte Gebiete

Eine Maschine für die Welt hat dieselben Rechte wie der Spieler, der sie platziert hat. Im geschützten Gebiet eines
anderen Spielers steht sie still und zeigt „Fremdes Gebiet“ an.

## Problemlösung

<Status ids="looking, nothing_to_break, no_power" />

## Siehe auch

- [Filter](../logic-pads/filters.md)
- [Stufen](../upgrades/tiers.md)
- [Eine automatische Farm](../tutorials/crop-farm.md)
- [Eine Mobfarm](../tutorials/mob-farm.md)
