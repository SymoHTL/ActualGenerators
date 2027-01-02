---
navigation:
  title: Hydrostatischer Generator
  parent: generators/index.md
  icon: actualgenerators:hydrostatic_generator
  position: 20
item_ids:
  - actualgenerators:hydrostatic_generator
translated_from: "8c58ad56"
---

# Hydrostatischer Generator

Der Hydrostatische Generator erzeugt Energie aus einer Wassersäule, die über ihm steht. Er verbraucht das Wasser nicht.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:hydrostatic_generator" x="1" y="0" z="1" p:facing="north" />
  <Block id="minecraft:water" x="1" y="1" z="1" />
  <Block id="minecraft:water" x="1" y="2" z="1" />
  <Block id="minecraft:water" x="1" y="3" z="1" />
  <Block id="minecraft:glass" x="0" y="1" z="1" />
  <Block id="minecraft:glass" x="2" y="1" z="1" />
  <Block id="minecraft:glass" x="1" y="1" z="0" />
  <Block id="minecraft:glass" x="1" y="1" z="2" />
  <Block id="minecraft:glass" x="0" y="2" z="1" />
  <Block id="minecraft:glass" x="2" y="2" z="1" />
  <Block id="minecraft:glass" x="1" y="2" z="0" />
  <Block id="minecraft:glass" x="1" y="2" z="2" />
  <Block id="minecraft:glass" x="0" y="3" z="1" />
  <Block id="minecraft:glass" x="2" y="3" z="1" />
  <Block id="minecraft:glass" x="1" y="3" z="0" />
  <Block id="minecraft:glass" x="1" y="3" z="2" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="hydrostatic_generator">
  <Fact label="Ertrag pro Wasserblock" of="hydrostatic_generator.energyPerColumnBlock" unit="FE/t" />
  <Fact label="Maximale Höhe" of="hydrostatic_generator.maxColumn" unit="Blöcke" />
  <Fact label="Maximaler Ertrag" of="hydrostatic_generator.energyPerColumnBlock * hydrostatic_generator.maxColumn" unit="FE/t" />
  <Fact label="Energiepuffer" of="hydrostatic_generator.capacity" unit="FE" />
  <Fact label="Übertragung" of="hydrostatic_generator.transferRate" unit="FE/t" />
</Facts>
</Row>

## Die Wassersäule bauen

1. Setze den Generator und baue darüber einen Schacht, zum Beispiel aus Glas.
2. Fülle den Schacht mit Wasser. Beginne mit dem Block direkt über dem Generator.
3. Achte darauf, dass **jeder** Block im Schacht eine Wasserquelle ist.

Fließendes Wasser zählt nicht. Ein einziger Eimer Wasser ganz oben reicht deshalb nicht aus. Mit Wasser geflutete Blöcke
zählen als Wasser.

Die Säule endet am ersten Block, der kein Wasser ist. Jeder Generator benötigt seine eigene Säule.

## Ertrag

Je höher die Säule ist, desto mehr Energie erzeugt der Generator. Er muss sich erst [aufwärmen](index.md), bevor er
seinen vollen Ertrag erreicht.

Er nimmt nur Energie-Upgrades an. Sie vergrößern den Energiepuffer und erhöhen die Übertragung, aber nicht den Ertrag.

## Problemlösung

<Status ids="no_water, buffer_full" />

## Herstellung

<RecipeFor id="hydrostatic_generator" />

## Siehe auch

- [Generatoren im Vergleich](index.md)
- [Einen Raum voller Maschinen versorgen](../tutorials/powering-machines.md)
