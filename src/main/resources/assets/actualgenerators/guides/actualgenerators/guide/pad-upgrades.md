---
navigation:
  title: Pad upgrades
  parent: logic-ports.md
  position: 50
item_ids:
  - actualgenerators:link_range_upgrade
  - actualgenerators:unbound_link_card
---

# Pad upgrades

Three slots along the top of the pad window, each with a faded picture of what it takes. Upgrades
are **per pad**: a pad in a gap with a second pad on its other face upgrades each separately.

Drop an upgrade in its slot, or crouch and use it on the pad: range upgrades go in up to the full
count, and a full slot says so. On a pad wearing a [label](labels-and-cards.md), the upgrade reaches every
pad wearing the label, each taking its own out of your inventory.

## Range Upgrade

<RecipeFor id="actualgenerators:link_range_upgrade" />

Each one adds a configured number of blocks to how far from the network's centre this pad may
sit. A pad holding the full count also reaches across dimensions, which is the only way a pad in
the Nether joins a network centred in the Overworld.

## Unbound Link Card

<RecipeFor id="actualgenerators:unbound_link_card" />

Unlimited reach inside one dimension, the centre's, and never out of it. A network tolerates
exactly one: the slot refuses a second card outright rather than taking it and quietly ignoring it.

## Tier

A [tier upgrade](tiers.md) in the third slot raises how much the pad moves at its fastest, of
every kind. A higher tier swaps in and hands the fitted one back.

| Tier | Items | Fluids | Energy |
|------|-------|--------|--------|
| none | 0.4 /t | 256 mB/t | 2,048 FE/t |
| iron | 1.6 /t | 1,024 mB/t | 32,768 FE/t |
| gold | 6.4 /t | 4,096 mB/t | 524,288 FE/t |
| diamond | 25.6 /t | 16,384 mB/t | 8,388,608 FE/t |
| netherite | 102.4 /t | 65,536 mB/t | 134,217,728 FE/t |
| ultimate | 409.6 /t | 262,144 mB/t | 2,147,483,647 FE/t |

Items go in lots: one send every ten ticks on an untiered pad and every five from iron up, so
four items a send untiered and 2,048 on ultimate. Fluids and energy go every ten, eight, five,
two, one and one ticks. Those waits are each tier's Delay floor.

A pad whose Amount and Delay were left alone follows its tier on its own; see
[the four numbers](pad-numbers.md).
