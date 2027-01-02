---
navigation:
  title: Spawner-Siphon
  parent: generators/index.md
  icon: actualgenerators:spawner_siphon
  position: 50
item_ids:
  - actualgenerators:spawner_siphon
translated_from: "c104a695"
---

# Spawner-Siphon

Der Spawner-Siphon erzeugt Energie aus einem Spawner. Solange der Siphon an ihm sitzt, erzeugt der Spawner keine
Kreaturen.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:spawner" x="1" y="0" z="0" />
  <Block id="actualgenerators:spawner_siphon" x="0" y="0" z="0" p:facing="north" />
  <BlockAnnotationTemplate id="actualgenerators:spawner_siphon">
    Der Siphon muss den Spawner berühren. Die Seite ist egal.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="spawner_siphon">
  <Fact label="Energie pro Kreatur" of="spawner_siphon.energyPerSpawn" unit="FE" />
  <Fact label="Normaler Spawner" of="spawner_siphon.energyPerSpawn * 4 / 500" unit="FE/t" />
  <Fact label="Energiepuffer" of="spawner_siphon.capacity" unit="FE" />
  <Fact label="Übertragung" of="spawner_siphon.transferRate" unit="FE/t" />
</Facts>
</Row>

## So benutzt du ihn

Suche einen Spawner in einem Verlies, einer Mine oder einer Netherfestung. Setze den Siphon direkt daneben. Er
benötigt keinen Brennstoff.

Der Siphon erzeugt <Number of="spawner_siphon.energyPerSpawn" unit="FE" /> für jede Kreatur, die der Spawner sonst
erzeugt hätte. Mit manchen Mods kannst du Spawner verbessern. Der Siphon erzeugt dann mehr Energie.

Ein Siphon pro Spawner reicht aus. Mehrere Siphons am selben Spawner teilen sich seine Energie.

Wenn du den Siphon abbaust, arbeitet der Spawner wieder.

## Gut zu wissen

- Der Siphon muss sich erst [aufwärmen](index.md), bevor er seinen vollen Ertrag erreicht.
- Im Schwierigkeitsgrad Friedlich liefern die Spawner der meisten Monster keine Energie.
- Er nimmt nur Energie-Upgrades an. Sie vergrößern den Energiepuffer und erhöhen die Übertragung.

## Problemlösung

<Status ids="no_spawner, buffer_full, peaceful" />

## Herstellung

<RecipeFor id="spawner_siphon" />

## Siehe auch

- [Eine Mobfarm](../tutorials/mob-farm.md)
- [Generatoren im Vergleich](index.md)
