---
navigation:
  title: Erntemaschine
  parent: world/index.md
  icon: actualgenerators:harvester
  position: 30
item_ids:
  - actualgenerators:harvester
translated_from: "916594be"
---

# Erntemaschine

Die Erntemaschine erntet reife Feldpflanzen und Bäume in ihrer [Zone](index.md) und pflanzt sie neu an.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:farmland" x="0" z="0" p:moisture="7" />
  <Block id="minecraft:farmland" x="1" z="0" p:moisture="7" />
  <Block id="minecraft:farmland" x="2" z="0" p:moisture="7" />
  <Block id="minecraft:farmland" x="0" z="1" p:moisture="7" />
  <Block id="minecraft:dirt" x="1" z="1" />
  <Block id="minecraft:farmland" x="2" z="1" p:moisture="7" />
  <Block id="minecraft:farmland" x="0" z="2" p:moisture="7" />
  <Block id="minecraft:farmland" x="1" z="2" p:moisture="7" />
  <Block id="minecraft:farmland" x="2" z="2" p:moisture="7" />
  <Block id="minecraft:wheat" x="0" y="1" z="0" p:age="1" />
  <Block id="minecraft:wheat" x="1" y="1" z="0" p:age="1" />
  <Block id="minecraft:wheat" x="2" y="1" z="0" p:age="7" />
  <Block id="minecraft:wheat" x="0" y="1" z="1" p:age="1" />
  <Block id="minecraft:wheat" x="2" y="1" z="1" p:age="7" />
  <Block id="minecraft:wheat" x="0" y="1" z="2" p:age="7" />
  <Block id="minecraft:wheat" x="1" y="1" z="2" p:age="7" />
  <Block id="minecraft:wheat" x="2" y="1" z="2" p:age="7" />
  <Block id="actualgenerators:harvester" x="1" y="1" z="1" p:facing="north" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="harvester">
  <Fact label="Standardzone" text="5×3×5 um sie herum" />
  <Fact label="Zeit pro Pflanze" of="harvester.baseTicks" unit="Ticks" />
  <Fact label="Verbrauch" of="energy_tiers.energyPerTick[0]" unit="FE/t" />
  <Fact label="Energiepuffer" of="harvester.capacity" unit="FE" />
  <Fact label="Übertragung" of="harvester.transferRate" unit="FE/t" />
</Facts>
</Row>

Stelle sie auf dieselbe Höhe wie die Pflanzen. Wenn du nichts umstellst, kommt die Ernte unten heraus.

## Unterstützte Pflanzen

| Pflanze | Was die Erntemaschine tut |
|---|---|
| Feldpflanzen, Netherwarzen, Kakaobohnen | Erntet sie und pflanzt sie neu an |
| Süßbeeren, Leuchtbeeren | Pflückt die Beeren |
| Melonen, Kürbisse | Erntet die Frucht und lässt die Pflanze stehen |
| Zuckerrohr, Kaktus, Bambus | Lässt den untersten Block stehen |
| Bäume | Fällt den ganzen Baum und pflanzt neue Setzlinge |

Bei Melonen und Kürbissen müssen die Pflanze und die Frucht in der Zone liegen.

Items, die am Boden liegen, sammelt sie nicht auf.

## Bäume

Ein Baum wird gefällt, wenn sein unterster Stammblock in der Zone liegt. Die Erntemaschine entfernt auch die Blätter.
Für einen Baum verbraucht sie so viel Energie wie für eine einzige Feldpflanze.

**Halte Gebäude aus Holz von den Blättern fern.** Die Erntemaschine kann sonst auch Stämme derselben Holzart abbauen, die an
die Blätter stoßen.

Riesige Pilze im Nether fällt sie nicht.

## Filter

Lege einen [Filter](index.md) in den ersten Filterslot, um festzulegen, welche Pflanzen die Erntemaschine erntet. Füge die
Pflanze, ihren Samen oder ihren Ertrag hinzu. Bei einem Baum fügst du den Stamm oder den Setzling hinzu. Pflanzen, die der
Filter nicht erlaubt, bleiben stehen.

Lege einen Filter in den zweiten Slot, um festzulegen, welcher Ertrag bleibt, zum Beispiel Weizen ohne die Samen. **Ertrag, den
dieser Filter nicht erlaubt, wird zerstört.** Die Erntemaschine pflanzt trotzdem alles neu an.

## Problemlösung

<Status ids="nothing_ripe, no_power, no_room, filter_leaves_nothing, claimed" />

## Herstellung

<RecipeFor id="harvester" />

## Siehe auch

- [Eine automatische Farm](../tutorials/crop-farm.md)
- [Maschinen für die Welt](index.md)
