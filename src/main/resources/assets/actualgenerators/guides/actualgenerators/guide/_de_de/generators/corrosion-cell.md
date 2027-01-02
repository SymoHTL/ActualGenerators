---
navigation:
  title: Korrosionszelle
  parent: generators/index.md
  icon: actualgenerators:corrosion_cell
  position: 10
item_ids:
  - actualgenerators:corrosion_cell
translated_from: "7613946f"
---

# Korrosionszelle

Die Korrosionszelle erzeugt Energie, indem sie Kupferblöcke oxidiert. Jeder Durchgang oxidiert einen Block um eine
Stufe. Danach bekommst du den Block zurück.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:hopper" x="0" y="2" z="0" p:facing="down" />
  <Block id="actualgenerators:corrosion_cell" x="0" y="1" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="0" y="0" z="0" p:facing="west" />
  <Block id="minecraft:barrel" x="-1" y="0" z="0" p:facing="up" />
  <BoxAnnotation min="0 2 0" max="1 3 1" color="#dddddd">
    Kupferblöcke kommen von oben hinein.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0" max="1 1 1" color="#dddddd">
    Oxidierte Blöcke kommen unten heraus.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="corrosion_cell">
  <Fact label="Ertrag" of="corrosion_cell.energyPerTick" unit="FE/t" />
  <Fact label="Zeit pro vollem Block" of="corrosion_cell.ticksPerStage" unit="Ticks" />
  <Fact label="Energie pro vollem Block" of="corrosion_cell.energyPerTick * corrosion_cell.ticksPerStage" unit="FE" />
  <Fact label="Energiepuffer" of="corrosion_cell.capacity" unit="FE" />
  <Fact label="Übertragung" of="corrosion_cell.transferRate" unit="FE/t" />
</Facts>
</Row>

## Kupferblöcke

Du kannst alle Blöcke aus Kupfer verwenden, die oxidieren können. Das sind zum Beispiel Kupferblöcke, geschnittene
Kupferblöcke und Kupferroste. Kupferbarren, gewachste Blöcke und vollständig oxidierte Blöcke funktionieren nicht.

Du kannst einen neuen Block dreimal in die Zelle legen:

1. Der Kupferblock wird zum angelaufenen Kupferblock.
2. Der angelaufene Kupferblock wird zum verwitterten Kupferblock.
3. Der verwitterte Kupferblock wird zum oxidierten Kupferblock.

Alle drei Stufen eines Kupferblocks zusammen liefern
<Number of="3 * corrosion_cell.energyPerTick * corrosion_cell.ticksPerStage" unit="FE" />.

Blöcke mit weniger Kupfer sind schneller fertig und liefern weniger Energie. Zum Beispiel liefern 4 geschnittene
Kupferblöcke so viel wie 1 Kupferblock. Auch Stufen, Treppen, Roste, Birnen, Türen und Falltüren liefern weniger.

## Upgrades

Mit Stapel-Upgrades verarbeitet die Zelle mehrere Blöcke auf einmal. Der Ertrag steigt, und jeder Block liefert genauso
viel Energie wie ohne Upgrades.

Geschwindigkeits- und Übertaktungs-Upgrades erhöhen den Ertrag ebenfalls, aber jeder Block liefert weniger Energie.

## Problemlösung

<Status ids="no_input, buffer_full, no_room" />

## Herstellung

<RecipeFor id="corrosion_cell" />

## Siehe auch

- [Dein erster Strom](../start/first-power.md)
- [Generatoren im Vergleich](index.md)
- [Geschwindigkeit und Übertaktung](../upgrades/speed-and-overclock.md)
