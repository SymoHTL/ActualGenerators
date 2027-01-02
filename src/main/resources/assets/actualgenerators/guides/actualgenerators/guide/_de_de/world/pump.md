---
navigation:
  title: Pumpe
  parent: world/index.md
  icon: actualgenerators:pump
  position: 20
item_ids:
  - actualgenerators:pump
translated_from: "220eb3e0"
---

# Pumpe

Die Pumpe sammelt Wasser, Lava und andere Fluide aus ihrer [Zone](index.md) und lagert sie in ihrem Tank. Stelle sie über dem
Fluid auf und versorge sie mit Energie.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:stone_bricks" x="0" z="0" />
  <Block id="minecraft:stone_bricks" x="1" z="0" />
  <Block id="minecraft:stone_bricks" x="2" z="0" />
  <Block id="minecraft:stone_bricks" x="3" z="0" />
  <Block id="minecraft:stone_bricks" x="0" z="1" />
  <Block id="minecraft:stone_bricks" x="3" z="1" />
  <Block id="minecraft:stone_bricks" x="0" z="2" />
  <Block id="minecraft:stone_bricks" x="3" z="2" />
  <Block id="minecraft:stone_bricks" x="0" z="3" />
  <Block id="minecraft:stone_bricks" x="1" z="3" />
  <Block id="minecraft:stone_bricks" x="2" z="3" />
  <Block id="minecraft:stone_bricks" x="3" z="3" />
  <Block id="minecraft:water" x="1" z="1" />
  <Block id="minecraft:water" x="2" z="1" />
  <Block id="minecraft:water" x="1" z="2" />
  <Block id="minecraft:water" x="2" z="2" />
  <Block id="actualgenerators:pump" x="2" y="1" z="2" p:facing="north" />
  <BoxAnnotation min="1 0 1" max="3 1 3" color="#5599ff">
    Ein Wasserbecken von 2×2 wird nie leer.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="pump">
  <Fact label="Standardzone" text="5×5×5 unter ihr" />
  <Fact label="Zeit pro Eimer" of="pump.baseTicks" unit="Ticks" />
  <Fact label="Verbrauch" of="energy_tiers.energyPerTick[0]" unit="FE/t" />
  <Fact label="Tank" of="pump.tank / 1000" unit="Eimer" />
  <Fact label="Energiepuffer" of="pump.capacity" unit="FE" />
  <Fact label="Übertragung" of="pump.transferRate" unit="FE/t" />
</Facts>
</Row>

## Modi

Klicke auf den Modus-Knopf, um den Modus zu wechseln.

**Pumpen** sammelt das Fluid, ohne das Becken zu leeren. Das geht nur bei Becken, die nie leer werden:

- Wasser, das sich selbst nachfüllt, zum Beispiel ein Becken von 2×2
- ein Becken mit Wasser oder Lava aus mindestens <Number of="pump.endlessPoolSources" /> verbundenen Quellblöcken, zum
  Beispiel ein Lavasee im Nether

**Leeren** pumpt das Becken ganz leer, Ebene für Ebene von oben nach unten. Lege volle Blöcke, zum Beispiel Erde, in den
Slot, um die Löcher zu füllen. Ist der Slot leer, bleiben die Löcher offen. Leeren holt auch das Wasser aus gefluteten Blöcken.

## Tank

Der Tank enthält immer nur ein Fluid. Du kannst das Fluid an jeder Seite der Pumpe entnehmen. Mit Stapel- und
Stufen-Upgrades wird der Tank größer.

## Filter

Ein [Filter](index.md) bestimmt, welche Fluide die Pumpe sammelt. Füge das Fluid oder einen Eimer davon hinzu. Erlaubt
der Filter kein Wasser, lässt **Leeren** das Wasser in gefluteten Blöcken.

## Problemlösung

<Status ids="no_power, not_endless, no_source, no_room, cannot_stand, filter_leaves_nothing, claimed" />

## Herstellung

<RecipeFor id="pump" />

## Siehe auch

- [Maschinen für die Welt](index.md)
- [Schichttank](../storage/stratum-tank.md)
