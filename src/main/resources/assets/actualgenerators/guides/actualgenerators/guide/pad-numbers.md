---
navigation:
  title: The four numbers
  parent: logic-pads.md
  position: 20
---

# The four numbers

A card that is on has its numbers in it, per pad, per channel and per kind: **Keep** and **Priority** on In's,
**Keep**, **Amount** and **Delay** on Out's. Push has none. Each is a name, a minus, a value and a plus. The two buttons step by one, by
eight with shift or a right click, by sixty-four with ctrl; one that can go no further is not there. Counts step by the kind's unit: an item,
a bucket, a thousand FE.

A large number is written short, `12k` for 12,345: point at it to read all of it.

A value drawn in dark gray is one the pad's tier decided; one drawn in white is a number you set.

## Typing a number

Click the value (or its name) and type. Enter sets it, Escape leaves it as it was, and a value
that does not work out turns red and stays put. Sums, brackets and suffixes all work:

- `400k`, `1.5M`, `2G`: thousands, millions, billions. `B` is buckets and works on a fluid or a
  chemical only: `2B` is 2000 mB.
- `64*3`, `(2k+500)/2`, `-3`: the four operators, brackets, a sign.
- `2s`: seconds, for Delay. `40t` is the same thing in ticks.
- Units are ignored: `500 mB` and `20 FE` read as 500 and 20. With a capital M it is millions of buckets: `2M B` or `2MB`.

Whatever you type is clamped exactly as the buttons would clamp it.

## Priority

Where this pad stands in the queue of receivers for this kind: higher is offered first. It
orders receivers only, never senders, and it comes first under every [spread](channels.md): a
lower priority gets something only once every receiver above it is full. Steps
both ways and goes negative, because "behind everything else" is a thing you want to say.
Default 0.

## Keep

A number of each item type, counted over the whole block behind the pad. In and Out each have one of their
own:

- **In's**: the pad stops filling its block once it holds this many of an item. This is what makes
  a catalyst loop work: a crafter that uses a rune without consuming it needs exactly one rune and
  never a second.
- **Out's**: the pad leaves this many of each item behind and ships only the surplus.

Zero is no limit for In and nothing left behind for Out. With both on, Out's Keep above In's moves nothing out of
what In brought. A Keep can be as high as 2,000,000,000 items or 2,000,000 buckets. Energy has no count and so no keep.

In a Crate or a Depot the nuggets, ingots and blocks of a metal are one amount, and a Keep counts it in what the pad brings: Keep 64 stops
blocks of iron at 64 blocks, whether they lie there as blocks or came in as 576 ingots.

## Amount

The most this pad sends in **one send**. Left alone it follows the pad's
tier: four items, 2,560 mB, 20,480 FE for an untiered pad, and more with a [tier](tiers.md) in
the pad. Step it down to make a pad trickle where the network would pour; step
it back up to the limit (or type anything at or above it) and it follows the tier again, so a tier
fitted later is felt at once.

Only sending is held to it: a receiving pad takes all a send brings that its block has room
for, and what is pushed in through a pad is not counted either. To hold a receiver
of items, of a fluid or of a chemical back, use Keep. A chemical's Amount and Delay are a fluid's.

## Delay

Ticks between this pad's sends of this kind. Left alone it is the tier's own wait: ten ticks for
an untiered pad; five for items from iron up, one for fluids and energy from netherite up. Step
it up to make a pad send less often, or down to send less at a time more often: down to one tick
wherever the tier moves a whole item, bucket or 1,000 FE a tick (items and fluids from iron up,
energy always), three ticks for items and four for fluids on an untiered pad.

## Rate

**Rate = Amount / Delay.** Hover over Out's head to see what yours come to; the head itself says what really went
through. Left alone, a pad moves exactly its tier's rate: an untiered pad four
items every ten ticks, 0.4 a tick; a netherite pad 640 items every five ticks, 128 a tick, or 128 every tick with Delay at 1. There is no third knob
and no hidden interval underneath: every link keeps its own clock, and a network sleeps until the
next sender on it is due. A sender that had nothing to move looks again two seconds later, or as
soon as something wakes its network, and holds up no other sender meanwhile; an idle network costs
next to nothing.

Energy has an Amount and a Delay, and no keep. Redstone has one number, **Full**, on Out's card:
what the stock source calls fifteen. See [Redstone over the network](redstone.md).
