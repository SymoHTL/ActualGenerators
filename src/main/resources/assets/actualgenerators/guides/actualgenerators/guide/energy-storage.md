---
navigation:
  title: Storing energy
  icon: actualgenerators:lead_flux_crystal
  position: 70
item_ids:
  - actualgenerators:surge_bank
  - actualgenerators:lead_flux_crystal
  - actualgenerators:nickel_flux_crystal
  - actualgenerators:silver_flux_crystal
  - actualgenerators:lithium_flux_crystal
  - actualgenerators:darmstadtium_flux_crystal
  - actualgenerators:crystal_charger
  - actualgenerators:flux_coupler
---

# Storing energy

## Surge Bank

<BlockImage id="actualgenerators:surge_bank" scale="4" />

A big buffer built for bursts: it takes and gives FE fast, and it leaks a little while it sits
idle, whatever redstone says. Fill it before the load comes, not instead of a generator. What keeps a charge for good is the
[Flux Vault](stores.md).

<RecipeFor id="actualgenerators:surge_bank" />

## Flux Crystals

A **Flux Crystal** is a battery item with a fixed capacity, exposing the ordinary Forge Energy item
capability, so any mod's battery slot or charger works with it. There are five, each made out of
two of the one before and four times its size and rate:

| Crystal | Holds | Moves |
|---|---|---|
| Lead Flux Crystal | 2,000,000 FE | 20,000 FE/t |
| Nickel Flux Crystal | 8,000,000 FE | 80,000 FE/t |
| Silver Flux Crystal | 32,000,000 FE | 320,000 FE/t |
| Lithium Flux Crystal | 128,000,000 FE | 1,280,000 FE/t |
| Darmstadtium Flux Crystal | 512,000,000 FE | 5,120,000 FE/t |

A full one and an empty one of the same crystal are otherwise identical items, so each stacks; two
kinds never share a stack. A crystal in a crafting recipe is used up with whatever charge it holds,
so craft with empty ones.

The crystal's own transfer rate is the base speed of everything that draws on it, so a better
crystal is a faster one wherever you use it.

<RecipeFor id="actualgenerators:lead_flux_crystal" />

<RecipeFor id="actualgenerators:nickel_flux_crystal" />

<RecipeFor id="actualgenerators:silver_flux_crystal" />

<RecipeFor id="actualgenerators:lithium_flux_crystal" />

<RecipeFor id="actualgenerators:darmstadtium_flux_crystal" />

Crystals are optional everywhere. Energy travels through [Logic Pads](logic-pads.md); crystals are
for carrying it in a pocket, or for autocrafting it, since an empty-to-full pattern is a recipe like
any other.

## Crystal Charger

<BlockImage id="actualgenerators:crystal_charger" scale="4" />

Charges crystals from its buffer, or discharges them into it; the mode button flips it round. It
works on one crystal at a time while its rate is under a crystal a tick, and on as many as its rate
fills in a tick past that, up to ten with a full slot of energy upgrades. Each batch comes out as it
finishes, so a stack trickles out rather than landing in a lump. A partly charged crystal goes in and comes out normalized. The crystal leaves the
input slot before an FE moves and its charge is written back exactly, so breaking the block mid-charge
can neither mint energy nor lose it.

It fills every crystal to that crystal's own size, one kind at a time: while finished crystals of
another kind sit in the output slot it waits for room and says so.

Energy upgrades only: a lossless transfer has no speed to buy, only throughput.

<RecipeFor id="actualgenerators:crystal_charger" />

## Flux Coupler

The **Flux Coupler** charges every energy item in your inventory, any mod's, out of the crystal in
its working slot. Right click opens its window: an input slot for crystals, the working slot it
feeds itself from, an output slot where the empties stack, an energy upgrade slot, and an on/off
button. It has no buffer of its own and spends nothing unless something is asking.

It hands out charge at the rate of the crystal in its working slot, so a Darmstadtium Flux
Crystal charges your gear 256 times as fast as a Lead one. Empties of two kinds do not share the
output slot: take the old empties out before you load another kind, or the coupler stops with the
spent crystal still in its working slot.

An [Uplink Module](tools-and-suit.md) in the slot beside the energy upgrades charges the crystal in the working slot out of
your networks' [Energy Injectors](injector-and-tool.md) while you are in range of their pads, just as it charges a tool, but from anywhere in your
inventory. An empty crystal is enough then: put one into the input slot, and it stays in the working slot instead of being handed out.
You can take it out there, too.

With Curios installed the coupler has a slot of its own there and works in it. Right-click it in that slot to open its window. It also
charges what you wear in the other Curios slots.

A Flux Crystal is also what runs the mod's own [tools and the Arc Suit](tools-and-suit.md), and the coupler
charges the one inside them.

<RecipeFor id="actualgenerators:flux_coupler" />
