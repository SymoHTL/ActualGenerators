---
navigation:
  title: Pad upgrades
  parent: logic-ports.md
  position: 50
---

# Pad upgrades

A pad has one upgrade slot, with a faded picture of what it takes: a [tier upgrade](tiers.md). It
is **per pad**: a pad in a gap with a second pad on its other face upgrades each separately.

How far a pad may stand from its network's centre is not the pad's to upgrade. Reach belongs to
the network and is fitted in its Energy Injector; see [the injector and the tool](injector-and-tool.md).

Drop the tier upgrade in its slot, or crouch and use it on the pad. On a pad wearing a
[label](labels-and-cards.md), the upgrade reaches every pad wearing the label, each taking its own
out of your inventory.

## Tier

A [tier upgrade](tiers.md) in the slot raises how much the pad moves at its fastest, of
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
