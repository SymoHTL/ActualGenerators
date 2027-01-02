---
navigation:
  title: Speed and Overclock
  parent: upgrades/index.md
  icon: actualgenerators:overclock_upgrade
  position: 10
---

# Speed and Overclock

Speed Upgrades and Overclock Upgrades both make a machine faster. The faster a machine works, the more energy it uses
for each item.

## The Difference

**Speed Upgrades** work immediately.

**Overclock Upgrades** increase the speed further, but the machine has to warm up first. It reaches full speed after
<Number of="machines.overclockRampTicks" unit="ticks" /> of work. It slows down again when it runs out of items or
energy. The **Overclock** bar in the window shows the progress.

## Energy Use

| Upgrades | Speed | FE/t | FE per item |
|---|---|---|---|
| None | ×1 | ×1 | ×1 |
| <Number of="machines.maxSpeedUpgrades" /> Speed | ×<Number of="1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades" /> | ×<Number of="(1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) ^ machines.energyExponent" /> | ×<Number of="(1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) ^ (machines.energyExponent - 1)" /> |
| <Number of="machines.maxSpeedUpgrades" /> Speed and <Number of="machines.maxOverclockUpgrades" /> Overclock | ×<Number of="(1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) * (1 + machines.overclockPerUpgrade * machines.maxOverclockUpgrades)" /> | ×<Number of="((1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) * (1 + machines.overclockPerUpgrade * machines.maxOverclockUpgrades)) ^ machines.energyExponent" /> | ×<Number of="((1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) * (1 + machines.overclockPerUpgrade * machines.maxOverclockUpgrades)) ^ (machines.energyExponent - 1)" /> |

Stack Upgrades and [tiers](tiers.md) do not increase the FE per item.

## The Speed Limit

A machine can finish one batch per tick at most. When it reaches this limit, more speed only wastes energy. Use Stack
Upgrades to process more items.

## Generators

The Corrosion Cell, the Photovore and the Enchantment Combustor also accept Speed and Overclock Upgrades. Their output
increases, but each item generates less energy.

With the maximum number of both upgrades, they consume items
<Number of="(1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) * (1 + machines.overclockPerUpgrade * machines.maxOverclockUpgrades)" />
times as fast. The output is only
<Number of="((1 + machines.speedPerUpgrade * machines.maxSpeedUpgrades) * (1 + machines.overclockPerUpgrade * machines.maxOverclockUpgrades)) ^ (1 - machines.generatorSpeedPenalty)" />
times as high.

## See also

- [Upgrades and Tiers](index.md)
- [What Fits Where](compatibility.md)
