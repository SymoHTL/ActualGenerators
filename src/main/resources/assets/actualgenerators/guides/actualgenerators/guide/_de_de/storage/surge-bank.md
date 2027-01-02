---
navigation:
  title: Stoßspeicher
  parent: storage/index.md
  icon: actualgenerators:surge_bank
  position: 10
item_ids:
  - actualgenerators:surge_bank
translated_from: "2f400002"
---

# Stoßspeicher

Der Stoßspeicher ist ein schneller Energiepuffer. Er speichert FE für Maschinen, die kurzzeitig viel Energie benötigen.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:surge_bank" x="0" y="0" z="0" p:facing="north" />
  <DiamondAnnotation pos="0.5 0.5 0" color="#ff8800">
    Die Vorderseite gibt Energie aus.
  </DiamondAnnotation>
  <DiamondAnnotation pos="0 0.5 0.5" color="#00aaff">
    Die anderen Seiten nehmen Energie an.
  </DiamondAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="surge_bank">
  <Fact label="Fassungsvermögen" of="surge_bank.capacity" unit="FE" />
  <Fact label="Übertragung" of="surge_bank.transferRate" unit="FE/t" />
</Facts>
</Row>

Standardmäßig gibt die Vorderseite Energie aus, und alle anderen Seiten nehmen Energie an. Das kannst du in der
[Seitenkonfiguration](../machines/sides.md) ändern.

Stoßspeicher, die sich berühren, teilen sich ihre Energie.

## Energieverlust

Wenn ein Stoßspeicher <Number of="surge_bank.leakIdleTicks" unit="Ticks" /> lang nicht benutzt wird, verliert er danach
<Number of="surge_bank.leakPermillePerSecond / 200" />% seiner Energie pro Tick.

Verwende einen [Fluxtresor](flux-vault.md), um Energie für lange Zeit zu lagern.

**Ein Stoßspeicher verliert seine ganze Energie, wenn du ihn abbaust, auch mit dem Schraubenschlüssel.**

## Herstellung

<RecipeFor id="surge_bank" />

## Siehe auch

- [Einen Raum voller Maschinen versorgen](../tutorials/powering-machines.md)
- [Fluxtresor](flux-vault.md)
