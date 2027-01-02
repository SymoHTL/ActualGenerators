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
four [World Machines](../world/index.md) and on [Logic Pads](../logic-pads/index.md).

<ItemGrid>
  <ItemIcon id="iron_tier_upgrade" />
  <ItemIcon id="gold_tier_upgrade" />
  <ItemIcon id="diamond_tier_upgrade" />
  <ItemIcon id="netherite_tier_upgrade" />
  <ItemIcon id="ultimate_tier_upgrade" />
</ItemGrid>

## Installing a Tier

Sneak and right-click the block with the Tier Upgrade, or put it into the tier slot in the window. A block can only
have one tier. If you install a higher tier, you get the old one back.

## World Machines

A tier gives a World Machine a larger area and a larger batch size. It does not make the machine faster.

[World Machines](../world/index.md) lists all values.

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
