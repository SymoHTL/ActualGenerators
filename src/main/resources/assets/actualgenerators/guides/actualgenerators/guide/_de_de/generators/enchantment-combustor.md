---
navigation:
  title: Verzauberungsbrenner
  parent: generators/index.md
  icon: actualgenerators:enchantment_combustor
  position: 60
item_ids:
  - actualgenerators:enchantment_combustor
translated_from: "3153bc43"
---

# Verzauberungsbrenner

Der Verzauberungsbrenner erzeugt Energie, indem er Verzauberungen von Items entfernt. Du bekommst das Item ohne seine
Verzauberungen zurück. Aus einem verzauberten Buch wird ein normales Buch.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:hopper" x="0" y="2" z="0" p:facing="down" />
  <Block id="actualgenerators:enchantment_combustor" x="0" y="1" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="0" y="0" z="0" p:facing="west" />
  <Block id="minecraft:barrel" x="-1" y="0" z="0" p:facing="up" />
  <BoxAnnotation min="0 2 0" max="1 3 1" color="#dddddd">
    Verzauberte Items kommen von oben hinein.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0" max="1 1 1" color="#dddddd">
    Die Items kommen unten ohne ihre Verzauberungen heraus.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="enchantment_combustor">
  <Fact label="Energie pro Stufe" of="enchantment_combustor.energyPerEnchantmentLevel" unit="FE" />
  <Fact label="Zeit pro Item" of="enchantment_combustor.ticksPerItem" unit="Ticks" />
  <Fact label="Energiepuffer" of="enchantment_combustor.capacity" unit="FE" />
  <Fact label="Übertragung" of="enchantment_combustor.transferRate" unit="FE/t" />
</Facts>
</Row>

## Energie pro Item

Zähle die Stufen aller Verzauberungen auf dem Item zusammen. Jede Stufe liefert
<Number of="enchantment_combustor.energyPerEnchantmentLevel" unit="FE" />. Der Brenner benötigt für jedes Item gleich
viel Zeit. Mehr Stufen bedeuten deshalb einen höheren Ertrag.

| Item | Stufen | Energie | Ertrag |
|---|---|---|---|
| Buch mit Reparatur | 1 | <Number of="enchantment_combustor.energyPerEnchantmentLevel" unit="FE" /> | <Number of="enchantment_combustor.energyPerEnchantmentLevel / enchantment_combustor.ticksPerItem" unit="FE/t" /> |
| Buch mit Schärfe V | 5 | <Number of="enchantment_combustor.energyPerEnchantmentLevel * 5" unit="FE" /> | <Number of="enchantment_combustor.energyPerEnchantmentLevel * 5 / enchantment_combustor.ticksPerItem" unit="FE/t" /> |
| Spitzhacke mit Effizienz V, Glück III und Haltbarkeit III | 11 | <Number of="enchantment_combustor.energyPerEnchantmentLevel * 11" unit="FE" /> | <Number of="enchantment_combustor.energyPerEnchantmentLevel * 11 / enchantment_combustor.ticksPerItem" unit="FE/t" /> |

Verzauberte Items vom Angeln, aus Überfällen und aus Mobfarmen sind ein guter Brennstoff.

## Upgrades

Geschwindigkeits- und Übertaktungs-Upgrades erhöhen den Ertrag, aber jedes Item liefert weniger Energie.
Energie-Upgrades vergrößern den Energiepuffer und erhöhen die Übertragung. Stapel-Upgrades nimmt der Brenner nicht an.

## Problemlösung

<Status ids="no_input, buffer_full, no_room" />

## Herstellung

<RecipeFor id="enchantment_combustor" />

## Siehe auch

- [Generatoren im Vergleich](index.md)
- [Geschwindigkeit und Übertaktung](../upgrades/speed-and-overclock.md)
