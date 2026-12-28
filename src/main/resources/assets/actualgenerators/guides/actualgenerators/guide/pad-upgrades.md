---
navigation:
  title: Pad upgrades
  parent: logic-pads.md
  position: 50
---

# Pad upgrades

A pad has one upgrade slot, with a faded picture of what it takes: a [tier upgrade](tiers.md). It
is **per pad**: a pad in a gap with a second pad on its other face upgrades each separately.

How far a pad may stand from its network's centre is not the pad's to upgrade. Reach belongs to
the network and is fitted in its Energy Injector; see [the injector and the tool](injector-and-tool.md).

Drop the tier upgrade in its slot, or crouch and use it on the pad. Does the pad wear a
[label](labels-and-cards.md), every other pad with that label gets one too, out of your inventory, and
taking it out of one takes it out of all of them.

## Tier

A [tier upgrade](tiers.md) in the slot raises how much the pad moves at its fastest, of
every kind. A higher tier swaps in and hands the fitted one back.

| Tier | Items | Fluids, chemicals | Energy |
|------|-------|-------------------|--------|
| none | 0.4 /t | 256 mB/t | 2,048 FE/t |
| iron | 2 /t | 1,024 mB/t | 32,768 FE/t |
| gold | 8 /t | 4,096 mB/t | 524,288 FE/t |
| diamond | 32 /t | 16,384 mB/t | 8,388,608 FE/t |
| netherite | 128 /t | 65,536 mB/t | 134,217,728 FE/t |
| ultimate | 512 /t | 262,144 mB/t | 2,147,483,647 FE/t |

Left alone, items go in sends: one send every ten ticks on an untiered pad and every five from
iron up, so four items a send untiered and 2,560 on ultimate. Fluids and energy go every ten,
eight, five, two, one and one ticks. Those are the waits a pad starts with. Delay can be set
shorter, down to one tick wherever the tier moves a whole item, bucket or 1,000 FE a tick: items
from iron up, fluids from iron up, energy on every tier. A shorter wait carries less a send, so
the rate stays the tier's.

A pad whose Amount and Delay were left alone follows its tier on its own; see
[the four numbers](pad-numbers.md).
