---
navigation:
  title: Pad-Upgrades
  parent: logic-pads/index.md
  position: 150
translated_from: "6e31c296"
---

# Pad-Upgrades

Mit einem Stufen-Upgrade sendet ein Logik-Pad schneller. Jedes Pad hat einen Slot dafür.

Nimm das Upgrade in die Hand, schleiche und klicke mit rechts auf das Pad. Du kannst es auch im Fenster des Pads in den Slot
legen. Hat das Pad schon eine niedrigere Stufe, bekommst du das alte Upgrade zurück.

## Höchstmenge pro Tick

| Upgrade | Items | Fluide und Chemikalien (mB) | Energie (FE) |
|---|---|---|---|
| Keines | <Number of="logic_pads.itemsPerSecond[0] / 20" /> | <Number of="logic_pads.millibucketsPerTick[0]" /> | <Number of="logic_pads.energyPerTick[0]" /> |
| <ItemLink id="iron_tier_upgrade" /> | <Number of="logic_pads.itemsPerSecond[1] / 20" /> | <Number of="logic_pads.millibucketsPerTick[1]" /> | <Number of="logic_pads.energyPerTick[1]" /> |
| <ItemLink id="gold_tier_upgrade" /> | <Number of="logic_pads.itemsPerSecond[2] / 20" /> | <Number of="logic_pads.millibucketsPerTick[2]" /> | <Number of="logic_pads.energyPerTick[2]" /> |
| <ItemLink id="diamond_tier_upgrade" /> | <Number of="logic_pads.itemsPerSecond[3] / 20" /> | <Number of="logic_pads.millibucketsPerTick[3]" /> | <Number of="logic_pads.energyPerTick[3]" /> |
| <ItemLink id="netherite_tier_upgrade" /> | <Number of="logic_pads.itemsPerSecond[4] / 20" /> | <Number of="logic_pads.millibucketsPerTick[4]" /> | <Number of="logic_pads.energyPerTick[4]" /> |
| <ItemLink id="ultimate_tier_upgrade" /> | <Number of="logic_pads.itemsPerSecond[5] / 20" /> | <Number of="logic_pads.millibucketsPerTick[5]" /> | <Number of="logic_pads.energyPerTick[5]" /> |

Nur das sendende Pad benötigt ein Upgrade. Empfangende Pads haben keine Höchstmenge, und **Push** hat auch keine.

Um die [Reichweite](networks.md) deiner Pads zu erhöhen, lege Upgrades in den [Energieinjektor](energy-injector.md).

## Siehe auch

- [Menge und Takt](amount-and-delay.md)
- [Stufen](../upgrades/tiers.md)
- [Labels](labels.md)
