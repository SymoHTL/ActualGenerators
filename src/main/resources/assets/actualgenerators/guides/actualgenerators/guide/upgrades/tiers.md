---
navigation:
  title: Tiers
  parent: upgrades/index.md
  icon: actualgenerators:netherite_tier_upgrade
  position: 20
item_ids:
  - actualgenerators:iron_tier_upgrade
  - actualgenerators:gold_tier_upgrade
  - actualgenerators:diamond_tier_upgrade
  - actualgenerators:netherite_tier_upgrade
  - actualgenerators:ultimate_tier_upgrade
---

# Tiers

A Tier Upgrade lets a block do more work without using more energy per item. You can use it on the
[Resonance Crusher](../machines/resonance-crusher.md), on the four [World Machines](../world/index.md) and on
[Logic Pads](../logic-pads/index.md).

## Installing a Tier

Sneak and right-click the block with the Tier Upgrade, or put it into the tier slot in the window. A block can only
have one tier. If you install a higher tier, you get the old one back.

## Resonance Crusher

| Tier | Speed | Batch size |
|---|---|---|
| None | ×<Number of="machines.tierSpeedMultiplier[0]" /> | ×<Number of="machines.tierBatchMultiplier[0]" /> |
| Iron | ×<Number of="machines.tierSpeedMultiplier[1]" /> | ×<Number of="machines.tierBatchMultiplier[1]" /> |
| Gold | ×<Number of="machines.tierSpeedMultiplier[2]" /> | ×<Number of="machines.tierBatchMultiplier[2]" /> |
| Diamond | ×<Number of="machines.tierSpeedMultiplier[3]" /> | ×<Number of="machines.tierBatchMultiplier[3]" /> |
| Netherite | ×<Number of="machines.tierSpeedMultiplier[4]" /> | ×<Number of="machines.tierBatchMultiplier[4]" /> |
| Ultimate | ×<Number of="machines.tierSpeedMultiplier[5]" /> | ×<Number of="machines.tierBatchMultiplier[5]" /> |

## World Machines

A tier gives a World Machine a larger area and a larger batch size. It does not make the machine faster.

| Tier | Maximum length of a side | Batch size |
|---|---|---|
| None | <Number of="world_machines.areaEdgePerTier[0]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[0]" /> |
| Iron | <Number of="world_machines.areaEdgePerTier[1]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[1]" /> |
| Gold | <Number of="world_machines.areaEdgePerTier[2]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[2]" /> |
| Diamond | <Number of="world_machines.areaEdgePerTier[3]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[3]" /> |
| Netherite | <Number of="world_machines.areaEdgePerTier[4]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[4]" /> |
| Ultimate | <Number of="world_machines.areaEdgePerTier[5]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[5]" /> |

## Logic Pads

A higher tier increases the amount that a pad moves. Without a tier, a pad moves
<Number of="logic_pads.itemsPerSecond[0] / 20" unit="items/t" />. With an Ultimate Tier Upgrade, it moves
<Number of="logic_pads.itemsPerSecond[5] / 20" unit="items/t" />. [Pad Upgrades](../logic-pads/upgrades.md) lists all
tiers.

## Crafting

You need the previous tier to craft the next one.

<Row>
<RecipeFor id="iron_tier_upgrade" />
<RecipeFor id="gold_tier_upgrade" />
</Row>
<Row>
<RecipeFor id="diamond_tier_upgrade" />
<RecipeFor id="netherite_tier_upgrade" />
</Row>
<RecipeFor id="ultimate_tier_upgrade" />
