---
navigation:
  title: Filters
  parent: logic-pads.md
  position: 30
item_ids:
  - actualgenerators:filter
---

# Filters

A **Filter** is an item. Set it up in its own window, then drop it into the pad's filter slot: one
slot per channel and kind (items, fluids, Mekanism's chemicals, and the redstone tab's stock), shown
on the tab you have open, below In, Out and Push. No filter, or a blank one, lets everything through.
What the Filter in the slot holds is shown at the bottom right of the pad's window, the blocked entries with a
red cross. Click there, or right-click the Filter in the slot with an empty hand, to open its window; Esc or **To the pad** leads
back. One player at a time can have it open.
The item and fluid [hatches](multiblocks.md) of a multiblock have a slot for one too.

<RecipeFor id="actualgenerators:filter" />

## A list, and the entry you click

At the left of the window is the list, a row for each entry; at the right the entry you clicked. With none open the
four ways to add one stand there: **Item**, **Tag**, **Mod** and **Name**. A row shows the entry's picture and name, under
it Allow or Block, an arrow for each of In, Out and Push it counts for and the numbers it has, and a × that removes it
(twice, when the entry has item data or something set under More). Point at a row to read everything it asks for. The wheel
scrolls; a list holds 270 entries. **Add an entry** at the top right, or Esc, closes the open entry.

## An item or fluid entry

The entry has a slot. Click it with an item in hand and that is the entry; right click and the entry
is the **fluid** inside the item, so a water bucket right-clicked in is a water entry. Ingredients
drag straight out of JEI onto the slot. An entry is an item or a fluid, never both; the channel's
kind decides which entries the pad reads.

With Mekanism, a right click with an item that holds a **chemical** makes an entry of that chemical,
and a chemical drags out of JEI like a fluid. A tag works on chemicals too; there is no NBT to match.

**Data** opens the item's data in the list's place, as text you can edit: its components as they are saved, one per
line. Change a line, delete one, or type components onto an item that had none, then **Apply**;
text that is not a component list is refused with the reason and nothing changes. Beside Allow and Block
is the **NBT** button. Off, as it starts, the item is the item, whatever it is named or enchanted
with. On, a stack must carry every component the entry was set with, and may carry
more, so a "Rock"-named cobblestone entry passes a "Rock" with lore on it and not a plain one.
Applying data switches it on for you. That is Pipez's rule.

## A tag entry

The entry has the same slot, and in the list's place a box opens to **type a tag by name**: `c:ingots`,
`#minecraft:logs`, with or without the hash, and Enter sets it. A word is enough: the tags that have it
in their name are listed as you type, and Enter takes the closest one. A tag the game knows nothing under
still works as an entry, shown with a hash where the picture would be. Or set an item in the slot
and every tag the item has is listed under the box; click one. Either way the entry stands for
**everything under that tag**, the button with its name opens the tags again, and its picture walks through everything the tag holds, one a
second, so you see what it lets through. A tag entry reads no NBT.

## A mod entry

**Everything from one mod.** Type a part of the mod's name; the closest one comes first, and Enter or a
click picks it. An item in the slot offers its own mod.

## A name entry

**Everything with this word in its name.** It looks in the name and in the id, and capitals make no difference:

- `iron`: everything with iron in its name.
- `*_ingot`: what ends in `_ingot`. A star stands for anything, and then the whole name has to fit.
- `raw*|*ore`: one or the other.

Under the box stands what the name finds. The **Tooltip** button also looks in enchantments, potion effects and
lore, so `mending` finds the book. A server reads names in its own language, mostly English, so with a game
in another language use the English word or the id.

## More: numbers and conditions of one entry

**Keep** and **Amount** stand on the open entry, the rest behind **More**, and what is set there is listed under that button. An
empty box asks for nothing, and only the boxes that mean something for the entry are there: one that counts for Push
alone has no Keep, no Amount and no slots.

- **Keep**: how much of it stays. An In pad fills the block up to this much of it, an Out pad leaves this much
  behind, a pattern pushed in stops at it too. It stands in for the pad's own Keep, for this entry alone, and
  counts the whole block. So one pad can hold 64 coal, 16 redstone and one blaze rod in a machine, each
  with an entry of its own.
- **Amount**: the most of it one send carries. For Out only, and never more than the pad's tier carries.
- **Slots**: `1-9, 12`. The entry applies only to these slots of the block, whether the pad takes out of it or
  puts in. The first slot is 1. A **Block** entry with slots keeps the thing out of those slots and lets it into the rest.
- **Mod** and **Name**: a tag, a mod or a name can ask for these as well, and every condition has to hold: the
  tag `c:ingots` with the mod Mekanism is Mekanism's ingots alone.
- **Enchanted**: any, only enchanted, or only unenchanted.
- **Durability**: from and to, in percent of what is left. A tool below 10 percent can go to a repair chest.

When several entries fit one thing, the first one that has a Keep gives the Keep, the first one that has an
Amount gives the Amount, and the slots of all of them count together. An ME or Refined Storage system has no slots,
and those of a [Depot](stores.md) change with what is in it: there the slots of an Allow entry do not count, and a Block for
some slots blocks nothing. A [hatch](multiblocks.md) reads what an entry lets through, and none
of its numbers.

## Four switches on every entry

**In**, **Out** and **Push** are the three cards of the pad's own window, and an entry counts for any of them
(a fresh entry for all three):

- **In**: what the pad puts into its block.
- **Out**: what the pad takes out of its block by itself.
- **Push**: what a pipe, a machine or an AE2 Pattern Provider pushes into the pad to be sent on.

A push is asked about twice: by the entries for Push on the pad it goes into, and by the entries for In on the pad
it comes out of. So a pad on a Pattern Provider can let every pattern through and still take nothing but
ingots out of the Provider by itself.

**Allow** or **Block** says what the entry does:

- An **Allow** entry is a whitelist line. Once a kind has any Allow entries for In, for Out or for Push, only
  what one of them matches passes that way. A kind with no Allow entries passes everything of
  that kind.
- A **Block** entry is a blacklist line: what it matches never passes, whatever else is on the
  list. Block wins over Allow.

So one filter can allow `#c:ingots` and block iron ingots, or receive only cobblestone and send
everything but cobblestone.

## The stock filter

The redstone tab has a filter slot of its own. It is not a gate, since nothing moves on that tab:
the **stock** source counts what the filter lets through both ways, in and out, in the block behind
the pad. See [Redstone over the network](redstone.md).

## Listing what is in a chest

Sneak and use a filter on a chest, a barrel, a tank or a machine: every item, fluid and chemical in
it goes on the list as an entry, after what is there already. Anything already on the list goes on
once, and the list stops at 270.

Sneak and use it on a pad and the pad's filter goes on the end of it: the one on the channel and
tab the pad's window last showed, else its first. A blank filter becomes a copy; a set one keeps
its list. Holding a stack of filters, one comes off it with the list and the rest stay as they were.

With JEI, drag an item or a fluid onto the filter slot in a pad's window: it goes on the end of
the filter in that slot without opening it. On the fluids tab a bucket or a tank goes on as the
fluid inside it, and on the chemicals tab as the chemical.

## Copying and blanking

Craft a set filter with a blank one to get two set ones. A set filter alone in the grid comes out
blank, and so does one whose window's **Reset** tab (the arrow on the window's right edge) is
clicked twice within three seconds: every entry comes off and the filter stays where it was. Blanks carry no data and stack. When a mod leaves the pack, an entry for one of its
things stays, shown as a question mark with the thing's id: it lets nothing through, and works again once the mod is
back. Filters saved by older versions of the mod, with a mode per
direction or with mod, damaged and enchanted entries, load as they were.
