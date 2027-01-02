---
navigation:
  title: Pad Upgrades
  parent: logic-pads/index.md
  position: 150
---

# Pad Upgrades

A tier upgrade makes a Logic Pad send faster. Each pad has one slot for it.

Sneak and right-click the pad with the upgrade, or put it into the slot in the pad's window. If the pad already has a
lower tier, you get the old upgrade back.

## Maximum Rate per Tick

| Upgrade | Items | Fluids and chemicals (mB) | Energy (FE) |
|---|---|---|---|
| None | <Number of="logic_pads.itemsPerSecond[0] / 20" /> | <Number of="logic_pads.millibucketsPerTick[0]" /> | <Number of="logic_pads.energyPerTick[0]" /> |
| <ItemLink id="iron_tier_upgrade" /> | <Number of="logic_pads.itemsPerSecond[1] / 20" /> | <Number of="logic_pads.millibucketsPerTick[1]" /> | <Number of="logic_pads.energyPerTick[1]" /> |
| <ItemLink id="gold_tier_upgrade" /> | <Number of="logic_pads.itemsPerSecond[2] / 20" /> | <Number of="logic_pads.millibucketsPerTick[2]" /> | <Number of="logic_pads.energyPerTick[2]" /> |
| <ItemLink id="diamond_tier_upgrade" /> | <Number of="logic_pads.itemsPerSecond[3] / 20" /> | <Number of="logic_pads.millibucketsPerTick[3]" /> | <Number of="logic_pads.energyPerTick[3]" /> |
| <ItemLink id="netherite_tier_upgrade" /> | <Number of="logic_pads.itemsPerSecond[4] / 20" /> | <Number of="logic_pads.millibucketsPerTick[4]" /> | <Number of="logic_pads.energyPerTick[4]" /> |
| <ItemLink id="ultimate_tier_upgrade" /> | <Number of="logic_pads.itemsPerSecond[5] / 20" /> | <Number of="logic_pads.millibucketsPerTick[5]" /> | <Number of="logic_pads.energyPerTick[5]" /> |

Only the pad that sends needs an upgrade. Receiving pads have no limit, and neither does **Push**.

To extend the [reach](networks.md) of your pads, put upgrades into the [Energy Injector](energy-injector.md) instead.

## See also

- [Amount and Delay](amount-and-delay.md)
- [Tiers](../upgrades/tiers.md)
- [Labels](labels.md)
