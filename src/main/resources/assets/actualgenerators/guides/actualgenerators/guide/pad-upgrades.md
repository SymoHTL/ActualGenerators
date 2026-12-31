---
navigation:
  title: Pad upgrades
  parent: logic-pads.md
  position: 50
---

# Pad upgrades

A pad has one upgrade slot, with a faded picture of what it takes: a [tier upgrade](tiers.md). It
is **per pad**: a pad in a gap with a second pad on its other face upgrades each separately.

How far a pad may stand from its network's center is not the pad's to upgrade. Reach belongs to
the network and is fitted in its Energy Injector; see [the injector and the tool](injector-and-tool.md).

Drop the tier upgrade in its slot, or sneak and use it on the pad. Does the pad wear a
[label](labels-and-cards.md), every other pad with that label gets one too, out of your inventory, and
taking it out of one takes it out of all of them.

## Tier

A [tier upgrade](tiers.md) in the slot raises how much the pad moves at its fastest, of
every kind. A higher tier swaps in and hands the fitted one back.

| Tier | Items | Fluids, chemicals | Energy | Shortest Delay |
|------|-------|-------------------|--------|----------------|
| none | 0.4 /t | 256 mB/t | 2,048 FE/t | 20 ticks |
| iron | 2 /t | 1,024 mB/t | 32,768 FE/t | 15 ticks |
| gold | 8 /t | 4,096 mB/t | 524,288 FE/t | 10 ticks |
| diamond | 32 /t | 16,384 mB/t | 8,388,608 FE/t | 5 ticks |
| netherite | 128 /t | 65,536 mB/t | 134,217,728 FE/t | 1 tick |
| ultimate | 512 /t | 262,144 mB/t | 2,147,483,647 FE/t | 1 tick |

A pad sends once every so many ticks and carries the rate of all of them in that one send: an
untiered pad eight items every 20 ticks, a gold one 80 every ten. Left alone, a pad waits its
tier's shortest Delay, and only items on netherite and ultimate start at five ticks, which costs
the server less; set Delay to one there for a send every tick. A shorter wait carries less a
send, so the rate stays the tier's.

A pad whose Amount and Delay were left alone follows its tier on its own; see
[the four numbers](pad-numbers.md).
