---
navigation:
  title: Filtereinträge
  parent: logic-pads/index.md
  position: 100
translated_from: "19468750"
---

# Filtereinträge

Jeder Eintrag eines [Filters](filters.md) steht für ein einzelnes Item oder für eine ganze Gruppe von Items.

| Eintrag | Passt zu | Beispiel |
|---|---|---|
| **Item** | Einem Item oder einem Fluid | Eisenbarren |
| **Tag** | Allem mit diesem Tag | `c:ingots` |
| **Mod** | Allem aus einer Mod | Minecraft |
| **Name** | Allem mit diesem Text im Namen oder in der ID | `iron` |
| **Kreatur** | Einer Art von Kreatur, für einen [Lichtbogenmast](../world/arc-pylon.md) | Wither |

Um ein Fluid hinzuzufügen, nimm einen vollen Eimer und klicke mit rechts auf den Slot eines **Item**-Eintrags. Wenn JEI
installiert ist, kannst du Items und Fluide auch in den Slot ziehen.

Um eine Kreatur hinzuzufügen, klicke auf **Kreatur** und wähle sie aus der Liste. Du kannst die Liste nach Name oder ID
durchsuchen. Sie enthält auch die Kreaturen anderer Mods.

In einem Eintrag vom Typ **Name** steht `*` für beliebigen Text. `*_ingot` passt zu allem, was auf „_ingot“ endet. Nimm
auf einem Server den englischen Namen oder die ID.

## Optionen

Jeder Eintrag kann eigene Optionen haben. Einige davon stehen hinter dem Knopf **Mehr**.

| Option | Wirkung |
|---|---|
| **Max** | Ersetzt für diesen Eintrag das [Max](keep.md) des Pads |
| **Menge** | Begrenzt, wie viel davon das Pad auf einmal sendet |
| **Slots** | Der Eintrag gilt nur für diese Slots des Blocks, zum Beispiel `1-9, 12` |
| **Verzaubert** | Passt nur zu verzauberten oder nur zu unverzauberten Items |
| **Haltbarkeit** | Passt nur zu Items, deren übrige Haltbarkeit in Prozent zwischen diesen Werten liegt |
| **NBT** | Das Item muss dieselben Daten haben, zum Beispiel dieselben Verzauberungen oder denselben eigenen Namen |

**Daten** zeigt die Daten des Items. Du kannst sie dort auch ändern.

**Beispiel:** Eine Maschine benötigt 64 Kohle und 1 Lohenrute. Füge für beides einen eigenen Eintrag hinzu. Stelle **Max** bei
der Kohle auf 64 und bei der Lohenrute auf 1. Ein einziges Pad mit eingeschaltetem **In** hält dann beides vorrätig.

## Siehe auch

- [Filter](filters.md)
- [Eine Truhe mit Vorrat](../tutorials/stocked-chest.md)
