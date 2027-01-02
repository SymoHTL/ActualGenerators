---
navigation:
  title: Eine automatische Farm
  parent: tutorials/index.md
  icon: minecraft:wheat
  position: 140
translated_from: "5ef87e4e"
---

# Eine automatische Farm

Eine Erntemaschine erntet ein Feld ab und bepflanzt es neu. Diese Anlage schickt die Ernte in eine Truhe und versorgt die
Erntemaschine mit Energie.

Du brauchst:

- eine <ItemLink id="harvester" />
- jeweils ein <ItemLink id="logic_pad" /> für die Erntemaschine, die Truhe und den Generator
- einen <ItemLink id="energy_injector" /> mit Energie
- ein <ItemLink id="linking_tool" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:water" x="0" z="0" />
  <Block id="minecraft:farmland" x="1" z="0" p:moisture="7" />
  <Block id="minecraft:farmland" x="2" z="0" p:moisture="7" />
  <Block id="minecraft:farmland" x="0" z="1" p:moisture="7" />
  <Block id="minecraft:dirt" x="1" z="1" />
  <Block id="minecraft:farmland" x="2" z="1" p:moisture="7" />
  <Block id="minecraft:farmland" x="0" z="2" p:moisture="7" />
  <Block id="minecraft:farmland" x="1" z="2" p:moisture="7" />
  <Block id="minecraft:farmland" x="2" z="2" p:moisture="7" />
  <Block id="minecraft:wheat" x="1" y="1" z="0" p:age="2" />
  <Block id="minecraft:wheat" x="2" y="1" z="0" p:age="7" />
  <Block id="minecraft:wheat" x="0" y="1" z="1" p:age="2" />
  <Block id="minecraft:wheat" x="2" y="1" z="1" p:age="7" />
  <Block id="minecraft:wheat" x="0" y="1" z="2" p:age="7" />
  <Block id="minecraft:wheat" x="1" y="1" z="2" p:age="7" />
  <Block id="minecraft:wheat" x="2" y="1" z="2" p:age="7" />
  <Block id="actualgenerators:harvester" x="1" y="1" z="1" p:facing="north" />
  <Pad x="1" y="2" z="1" side="down" sends="1" receives="1" />
  <Block id="minecraft:chest" x="5" y="0" z="1" p:facing="north" />
  <Pad x="5" y="0" z="0" side="south" receives="1" />
  <BoxAnnotation min="1 2 1" max="2 2.2 2" color="#dddddd">
    Dieses Pad schickt die Ernte weg und empfängt Energie.
  </BoxAnnotation>
  <BoxAnnotation min="5 0 0.8" max="6 1 1" color="#dddddd">
    Dieses Pad legt die Ernte in die Truhe.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Platziere die Erntemaschine in der Mitte eines Feldes von 5×5 Blöcken, auf derselben Höhe wie die Pflanzen. Bepflanze
   das Feld beim ersten Mal selbst.
2. Öffne die Erntemaschine und klicke auf den Knopf **Seitenkonfiguration**. Klicke im Reiter **Items** auf **O** (Oben),
   bis die Seite auf **Ausgang** steht.
3. Platziere ein Pad oben auf der Erntemaschine, eines an der Truhe und eines an deinem Generator. Füge alle Pads und den
   Energieinjektor zu einem Netzwerk hinzu.
4. Öffne das Pad an der Erntemaschine. Schalte **Out** im Reiter **Items** ein und stelle den Redstone-Modus auf
   **Immer**. Schalte **In** im Reiter **Energie** ein.
5. Öffne das Pad an der Truhe. Schalte **In** im Reiter **Items** ein.
6. Öffne das Pad am Generator. Schalte **Out** im Reiter **Energie** ein und stelle den Redstone-Modus auf **Immer**.

## Ohne Logik-Pads

Platziere eine Truhe auf der Erntemaschine. Stelle **O** auf **Ausgang**, wie in Schritt 2. Schalte dann im Reiter
**Items** den **Auto-Ausgang** ein. Platziere einen Generator neben der Erntemaschine und schalte seinen **Auto-Ausgang**
für Energie ein.

## Größere Felder und Bäume

Ein [Stufen-Upgrade](../upgrades/tiers.md) erlaubt eine größere [Zone](../world/index.md). Stelle die neue Größe im Reiter
**Zone** ein. Dieselbe Anlage funktioniert auch für eine Baumfarm.

## Problemlösung

<Status ids="nothing_ripe, no_room, no_power" />

## Siehe auch

- [Erntemaschine](../world/harvester.md)
- [Ein Lager sortieren](sorting.md)
