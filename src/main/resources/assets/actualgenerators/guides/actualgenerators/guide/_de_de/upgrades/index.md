---
navigation:
  title: Upgrades und Stufen
  icon: actualgenerators:speed_upgrade
  position: 100
item_ids:
  - actualgenerators:speed_upgrade
  - actualgenerators:overclock_upgrade
  - actualgenerators:stack_upgrade
  - actualgenerators:energy_upgrade
item_sections:
  which: [speed_upgrade, overclock_upgrade, stack_upgrade, energy_upgrade]
translated_from: "2cd27764"
---

# Upgrades und Stufen

Upgrades machen eine Maschine schneller oder erhöhen ihre Chargengröße oder ihren Energiepuffer. Die Chargengröße gibt
an, wie viele Items die Maschine auf einmal verarbeitet. Nicht jede Maschine nimmt jedes Upgrade an. Siehe
[Was wo passt](compatibility.md).

## <a name="which" />Welches Upgrade du brauchst

| Upgrade | Wirkung pro Stück | Energie pro Item | Maximum |
|---|---|---|---|
| Stapel-Upgrade | Chargengröße +<Number of="machines.batchPerStackUpgrade" /> | Gleich | <Number of="machines.maxStackUpgrades" /> |
| Geschwindigkeits-Upgrade | Geschwindigkeit +<Number of="machines.speedPerUpgrade * 100" unit="%" /> | Höher | <Number of="machines.maxSpeedUpgrades" /> |
| Übertaktungs-Upgrade | Mehr Geschwindigkeit nach dem Aufwärmen | Höher | <Number of="machines.maxOverclockUpgrades" /> |
| Energie-Upgrade | Energiepuffer +<Number of="machines.capacityPerEnergyUpgrade * 100" unit="%" />, Übertragung +<Number of="machines.transferPerEnergyUpgrade * 100" unit="%" /> | Gleich | <Number of="machines.maxEnergyUpgrades" /> |
| [Stufen-Upgrade](tiers.md) | Größere Zone und Chargengröße, schnellere Logik-Pads | Gleich | 1 |

- **Nimm zuerst Stapel-Upgrades**, wenn die Maschine immer genug Items hat. Der Verbrauch pro Item bleibt damit gleich.
- **Nimm Geschwindigkeits-Upgrades**, wenn die Maschine immer nur wenige Items auf einmal bekommt. Reicht das nicht, nimm
  Übertaktungs-Upgrades dazu.
- **Nimm Energie-Upgrades**, wenn die Maschine Energie nicht schnell genug aufnimmt oder abgibt. Mit
  <Number of="machines.maxEnergyUpgrades" /> davon hat die Übertragung keine Grenze mehr.

## Ein Upgrade einbauen

1. Öffne die Maschine und klicke oben rechts am Fenster auf den Reiter **Upgrades**.
2. Lege das Upgrade in seinen Slot.

Du kannst bei offenem Fenster auch Umschalt halten und auf das Upgrade in deinem Inventar klicken. Oder nimm das Upgrade
in die Hand, schleiche und klicke mit rechts auf die Maschine.

## Herstellung

<Row>
<RecipeFor id="stack_upgrade" />
<RecipeFor id="speed_upgrade" />
</Row>
<Row>
<RecipeFor id="overclock_upgrade" />
<RecipeFor id="energy_upgrade" />
</Row>

## Siehe auch

- [Geschwindigkeit und Übertaktung](speed-and-overclock.md)
- [Stufen](tiers.md)
