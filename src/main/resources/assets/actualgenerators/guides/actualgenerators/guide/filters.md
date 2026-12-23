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
on the tab you have open, at the end of its row of switches. No filter, or a blank one, lets everything through.
The item and fluid [hatches](multiblocks.md) of a multiblock have a slot for one too.

<RecipeFor id="actualgenerators:filter" />

## One list, one button

The window is a list of entries, one per row, with one button over it: **Add an entry**. Click it
and it becomes two: **Item or fluid** and **Tag**. Either opens the entry's page in the same window,
and Back is the list again. A row shows the entry's picture and name, an IN and an OUT mark for the
directions it counts in, an A or a B for allow or block, and a × that removes it. Click a row to open
its page. The wheel scrolls; a list holds sixty-four.

## An item or fluid entry

The page has a slot. Click it with an item in hand and that is the entry; right click and the entry
is the **fluid** inside the item, so a water bucket right-clicked in is a water entry. Ingredients
drag straight out of JEI onto the slot. An entry is an item or a fluid, never both; the channel's
kind decides which entries the pad reads.

With Mekanism, a right click with an item that holds a **chemical** makes an entry of that chemical,
and a chemical drags out of JEI like a fluid. A tag works on chemicals too; there is no NBT to match.

Under the slot, the item's data is text you can edit: its components as they are saved, one per
line. Change a line, delete one, or type components onto an item that had none, then **Apply**;
text that is not a component list is refused with the reason and nothing changes. Beside the slot
is the choice: **Ignore NBT** (the default: the item is the item, whatever it is named or enchanted
with) or **Match NBT** (a stack must carry every component the entry was set with, and may carry
more, so a "Rock"-named cobblestone entry passes a "Rock" with lore on it and not a plain one).
Applying data switches Match on for you. That is Pipez's rule.

## A tag entry

The page has the same slot and, under it, a box to **type a tag by name**: `c:ingots`,
`#minecraft:logs`, with or without the hash, and Enter sets it. A tag the game knows nothing under
still works as an entry, shown with a hash where the picture would be. Or set an item in the slot
and every tag the item has is listed under the box; click one. Either way the entry stands for
**everything under that tag**, and its picture walks through everything the tag holds, one a
second, so you see what it lets through. A tag entry reads no NBT.

## Three switches on every entry

**IN** and **OUT** say which of the pad's two jobs the entry counts for: what the pad receives, what
it sends, or both (a fresh entry is on both). **Allow** or **Block** says what the entry does:

- An **Allow** entry is a whitelist line. Once a kind has any Allow entries for a direction, only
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

Crouch and use a filter on a chest, a barrel, a tank or a machine: every item, fluid and chemical in
it goes on the list as an entry, after what is there already. Anything already on the list goes on
once, and the list stops at sixty-four.

Crouch and use it on a pad and the pad's filter goes on the end of it: the one on the channel and
tab the pad's window last showed, else its first. A blank filter becomes a copy; a set one keeps
its list. Holding a stack of filters, one comes off it with the list and the rest stay as they were.

With JEI, drag an item or a fluid onto the filter slot in a pad's window: it goes on the end of
the filter in that slot without opening it. On the fluids tab a bucket or a tank goes on as the
fluid inside it, and on the chemicals tab as the chemical.

## Copying and blanking

Craft a set filter with a blank one to get two set ones. A set filter alone in the grid comes out
blank, and so does one whose window's **Reset** tab (the arrow on the window's right edge) is
clicked twice within three seconds: every entry comes off and the filter stays where it was. Blanks carry no data and stack. Filters saved by older versions of the mod, with a mode per
direction or with mod, damaged and enchanted entries, load as they were.
