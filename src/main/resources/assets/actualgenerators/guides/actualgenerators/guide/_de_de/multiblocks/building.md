---
navigation:
  title: Multiblöcke bauen
  parent: multiblocks/index.md
  icon: actualgenerators:machine_casing
  position: 10
item_ids:
  - actualgenerators:machine_casing
  - actualgenerators:extreme_temperature_casing
item_sections:
  casings: [machine_casing, extreme_temperature_casing]
translated_from: "cacfdb70"
---

# Multiblöcke bauen

Jeder Multiblock hat einen Controller. Er zeigt dir eine Vorschau der Struktur und kann die Blöcke für dich setzen.

## Schritte

1. Setze den Controller. Er gehört in die Mitte der Vorderseite, in die unterste Ebene.
2. Klicke mit rechts auf den Controller. Stelle mit den Pfeilen unten im Fenster die Größe ein.
3. Klicke auf das Auge, um die Vorschau anzuzeigen. Sie markiert jeden fehlenden Block.
4. Halte den Mauszeiger über den Reiter **Bauen** am rechten Rand. Dort siehst du, welche Blöcke du brauchst.
5. Setze die Blöcke von Hand oder klicke auf den Reiter **Bauen**. Er nimmt die Blöcke aus deinem Inventar.
6. Ersetze einige der Gehäuse durch [Luken](hatches.md).

![Der Reiter Bauen mit der Liste der fehlenden Blöcke](../pictures/build-tab.png)

Die Maschine ist bereit, sobald der letzte Block gesetzt ist.

Der Controller des [Geothermischen Spaltzapfers](../generators/geothermal-fissure-tap.md) gehört an eine andere Stelle.
Welche das ist, liest du auf der Seite über den Spaltzapfer.

## Farben der Vorschau

| Farbe | Bedeutung |
|---|---|
| Durchsichtiger Block | Dieser Block fehlt. |
| Rot | Ein falscher Block ist im Weg. Entferne ihn. |
| Grün | Die Luke in deiner Hand passt hierhin. |
| Orange | Hier kommt Corium hin. |

## Der Reiter Bauen

Der Reiter **Bauen** setzt die Blöcke von unten nach oben. Wenn dir ein Block ausgeht, hole mehr davon und klicke noch
einmal auf den Reiter. Klickst du während des Bauens darauf, hält der Bau an.

- Er entfernt keine Blöcke, die im Weg sind.
- Er setzt keine Luken.
- Der Bau hält an, wenn du dich zu weit entfernst.

## Mit JEI planen

Lass dir in JEI die Verwendungen eines Controllers anzeigen und öffne die Seite **Multiblöcke**. Sie zeigt für jede
Größe die Materialien und den Ertrag. Gib unter **Ziel** ein, wie viel du herstellen willst. Dann zeigt sie dir die
kleinste Größe, die dafür reicht.

## <a name="casings" />Gehäuse

Die meisten Maschinen bestehen aus Maschinengehäusen. <ItemLink id="drilling_rig" /> und
<ItemLink id="particle_collider" /> benötigen Extremtemperaturgehäuse.

<Row>
<RecipeFor id="machine_casing" />
<RecipeFor id="extreme_temperature_casing" />
</Row>

## Siehe auch

- [Größe ändern und abbauen](resizing.md)
