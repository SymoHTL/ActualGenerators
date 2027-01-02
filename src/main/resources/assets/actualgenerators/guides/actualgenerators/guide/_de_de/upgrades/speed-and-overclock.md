---
navigation:
  title: Geschwindigkeit und Übertaktung
  parent: upgrades/index.md
  icon: actualgenerators:overclock_upgrade
  position: 10
translated_from: "dfa8e4f7"
---

# Geschwindigkeit und Übertaktung

Geschwindigkeits-Upgrades und Übertaktungs-Upgrades machen eine Maschine schneller. Je schneller sie arbeitet, desto mehr
Energie verbraucht sie für jedes Item.

## Der Unterschied

**Geschwindigkeits-Upgrades** wirken sofort.

**Übertaktungs-Upgrades** erhöhen die Geschwindigkeit weiter, aber die Maschine muss sich erst aufwärmen. Sie erreicht ihre
volle Geschwindigkeit, wenn sie <Number of="machines.overclockRampTicks" unit="Ticks" /> gearbeitet hat. Gehen ihr die Items
oder die Energie aus, wird sie wieder langsamer. Der Balken **Übertaktung** im Fenster zeigt den Fortschritt.

## Energieverbrauch

| Upgrades | Geschwindigkeit | FE/t | FE pro Item |
|---|---|---|---|
| Keine | ×1 | ×1 | ×1 |
| <Number of="machines.maxSpeedUpgrades" /> Geschwindigkeit | ×<Number of="1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades" /> | ×<Number of="(1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) ^ machines.energyExponent" /> | ×<Number of="(1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) ^ (machines.energyExponent - 1)" /> |
| <Number of="machines.maxSpeedUpgrades" /> Geschwindigkeit und <Number of="machines.maxOverclockUpgrades" /> Übertaktung | ×<Number of="(1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) * (1 + machines.overclockPerUpgrade * machines.maxOverclockUpgrades)" /> | ×<Number of="((1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) * (1 + machines.overclockPerUpgrade * machines.maxOverclockUpgrades)) ^ machines.energyExponent" /> | ×<Number of="((1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) * (1 + machines.overclockPerUpgrade * machines.maxOverclockUpgrades)) ^ (machines.energyExponent - 1)" /> |

Stapel-Upgrades und [Stufen](tiers.md) erhöhen die FE pro Item nicht.

## Die Höchstgeschwindigkeit

Eine Maschine schafft höchstens eine Charge pro Tick. Ab dieser Grenze verschwendet mehr Geschwindigkeit nur Energie. Nimm
Stapel-Upgrades, um mehr Items zu verarbeiten.

## Generatoren

Auch die Korrosionszelle, der Photovore und der Verzauberungsbrenner nehmen Geschwindigkeits- und Übertaktungs-Upgrades
an. Ihr Ertrag steigt, aber jedes Item liefert weniger Energie.

Mit der Höchstzahl beider Upgrades verbrauchen sie Items
<Number of="(1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) * (1 + machines.overclockPerUpgrade * machines.maxOverclockUpgrades)" />-mal
so schnell. Der Ertrag ist aber nur
<Number of="((1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) * (1 + machines.overclockPerUpgrade * machines.maxOverclockUpgrades)) ^ (1 - machines.generatorSpeedPenalty)" />-mal
so hoch.

## Siehe auch

- [Upgrades und Stufen](index.md)
- [Was wo passt](compatibility.md)
