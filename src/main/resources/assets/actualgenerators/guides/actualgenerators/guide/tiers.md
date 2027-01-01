---
navigation:
  title: Tiers
  icon: actualgenerators:netherite_tier_upgrade
  position: 40
item_ids:
  - actualgenerators:iron_tier_upgrade
  - actualgenerators:gold_tier_upgrade
  - actualgenerators:diamond_tier_upgrade
  - actualgenerators:netherite_tier_upgrade
  - actualgenerators:ultimate_tier_upgrade
---

# Tiers

A tier upgrades the block itself. Iron, gold, diamond, netherite, and ultimate past them, made
with a Nether Star and Darmstadtium: one tier item goes into the
machine's tier slot (the first row behind its window's Upgrades tab) or a pad's tier slot, and the
block is a better block.

Sneak and use a tier upgrade on a machine or a pad to fit it. A higher tier swaps in and hands the
fitted one back to you; a lower or equal one is refused. One tier per block.

## Why a tier is not an upgrade

Upgrades are traded against energy: speed costs power superlinearly, so a fast machine is an
expensive machine. A tier raises the base stats **at the same FE per operation**. A netherite
crusher works twelve times as fast and crushes three times as much per operation, and each
operation still costs what it did on an untiered block. FE per tick rises with the tier, but
linearly, the way batching does, never the way speed upgrades do.

The top of the ladder is where it is for a reason: a netherite machine with every speed and
overclock upgrade in it finishes an operation **every tick**, which is the fastest a machine in
this mod ever goes. Past that only batch raises throughput, which is what ultimate buys: the
same speed as netherite and twice its batch, so twice the work at the same FE an item.

That is the ladder every pack already teaches, and it is why the ladder is worth climbing.

## On a machine

| Tier | Speed | Batch |
|------|-------|-------|
| none | x1 | x1 |
| iron | x2 | x1 |
| gold | x4 | x2 |
| diamond | x8 | x2 |
| netherite | x12 | x3 |
| ultimate | x12 | x6 |

Batch, never a second processing line. A machine does one operation a tick at most, whatever its
tier; a tier makes the operation bigger and shorter, so a netherite machine costs the server
exactly what an iron one does. The slots grow with the batch too, so it can be fed and emptied as
fast as it works; see [upgrades](upgrades.md). The FE buffer and the face rate grow with the batch
and the tier's speed together, so a fitted machine holds the same seconds of work as a bare one.

## On a machine that works in the world

The Block Shifter, the Pump, the Harvester and the Arc Pylon are the exception: on these four
[World Machines](world-machines.md) a tier makes the largest area larger and the batch bigger. An operation
takes as long as without one; only the upgrades shorten it.

| Tier | Longest edge of the area | Batch |
|------|------|------|
| none | 5 blocks | x1 |
| iron | 9 | x2 |
| gold | 13 | x4 |
| diamond | 17 | x6 |
| netherite | 25 | x10 |
| ultimate | 33 | x14 |

## What refuses a tier

Generators refuse tiers. They have no fuel to trade for the speed, and a free multiplier on FE is
not a tier, it is a bug. The Surge Bank, Crystal Charger and Energy Injector refuse them too:
there is nothing on them for a tier to speed up. A multiblock takes none either: its size is its grade.

## On a pad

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

Left alone, a pad moves exactly its tier's rate; set a smaller Amount or a longer Delay and it
moves less (see [the four numbers](pad-numbers.md)). Nothing else about the pad changes.

## Crafting the ladder

Each rung is four of the material round the rung below, so the metal in an iron tier is never
lost when a machine goes up to gold. Iron sits round a Machine Casing. From gold up a rung also
takes one thing a later machine makes: gold a Polymer, diamond a Circuit Board, netherite a
tungsten ingot (see [the Refinery and the Reactor](refinery-and-reactor.md)). Ultimate is the
netherite tier, a Nether Star and a Darmstadtium Ingot out of the
[Particle Collider](particle-collider.md).

<RecipeFor id="actualgenerators:iron_tier_upgrade" />
<RecipeFor id="actualgenerators:gold_tier_upgrade" />
<RecipeFor id="actualgenerators:diamond_tier_upgrade" />
<RecipeFor id="actualgenerators:netherite_tier_upgrade" />
<RecipeFor id="actualgenerators:ultimate_tier_upgrade" />

All the multipliers and rates are server config, per tier.
