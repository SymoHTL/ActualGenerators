---
navigation:
  title: Upgrades and Tiers
  icon: actualgenerators:speed_upgrade
  position: 100
item_ids:
  - actualgenerators:speed_upgrade
  - actualgenerators:overclock_upgrade
  - actualgenerators:stack_upgrade
  - actualgenerators:energy_upgrade
item_sections:
  which: [speed_upgrade, overclock_upgrade, stack_upgrade, energy_upgrade]
---

# Upgrades and Tiers

Upgrades make a machine faster or increase its batch size or energy buffer. The batch size is the number of items it processes at once. Not every machine
accepts every upgrade. See [What Fits Where](compatibility.md).

## <a name="which" />Which Upgrade to Use

| Upgrade | Effect of each one | Energy per item | Maximum |
|---|---|---|---|
| Stack Upgrade | Batch size +<Number of="machines.batchPerStackUpgrade" /> | Same | <Number of="machines.maxStackUpgrades" /> |
| Speed Upgrade | Speed +<Number of="machines.speedPerUpgrade * 100" unit="%" /> | Higher | <Number of="machines.maxSpeedUpgrades" /> |
| Overclock Upgrade | More speed after a warm-up | Higher | <Number of="machines.maxOverclockUpgrades" /> |
| Energy Upgrade | Energy buffer +<Number of="machines.capacityPerEnergyUpgrade * 100" unit="%" />, transfer +<Number of="machines.transferPerEnergyUpgrade * 100" unit="%" /> | Same | <Number of="machines.maxEnergyUpgrades" /> |
| [Tier Upgrade](tiers.md) | Larger work area and batch size, faster Logic Pads | Same | 1 |

- **Use Stack Upgrades first** if the machine always has enough items. They do not increase the energy per item.
- **Use Speed Upgrades** if the machine only gets a few items at a time. Add Overclock Upgrades if you need more speed.
- **Use Energy Upgrades** if the machine does not receive or output energy fast enough. With
  <Number of="machines.maxEnergyUpgrades" /> of them, the transfer rate has no limit.

## Installing an Upgrade

1. Open the machine and click the **Upgrades** tab at the top right of the window.
2. Put the upgrade into its slot.

You can also Shift-click the upgrade in your inventory while the window is open. Another way is to hold the upgrade,
sneak and right-click the machine.

## Crafting

<Row>
<RecipeFor id="stack_upgrade" />
<RecipeFor id="speed_upgrade" />
</Row>
<Row>
<RecipeFor id="overclock_upgrade" />
<RecipeFor id="energy_upgrade" />
</Row>

## See also

- [Speed and Overclock](speed-and-overclock.md)
- [Tiers](tiers.md)
