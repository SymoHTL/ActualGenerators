---
navigation:
  title: Compression Add-on
  parent: storage/add-ons.md
  icon: actualgenerators:compression_add_on
  position: 10
item_ids:
  - actualgenerators:compression_add_on
---

# Compression Add-on

The Compression Add-on makes a [Depot](depot.md) count all forms of a material as one type of item. Its nuggets, ingots
and blocks are such forms.

<BlockImage id="compression_add_on" scale="4" />

Without this add-on, each item needs a Crate of its own. Nuggets, ingots and blocks are three different items.

With it, all forms share their Crates. You can store iron blocks and take out iron nuggets, for example.

The same applies to every item that you can craft nine to one and back, such as redstone. The compressed blocks of other
mods count as well. One type has up to 12 forms.

The Depot refuses a compressed block that is worth more items than it has room for.

## Choosing the Form

Pipes, Logic Pads and storage systems see only the ingots at first. To change this:

1. Open the Depot and click the eye next to the search box.
2. Click an item to switch to its next form. Right-click it to go back one form.

**All forms** lists each form with a part of the total amount. For example, 100 iron ingots appear as 11 blocks and
1 ingot.

This setting does not change what you can store. A [Filter](../logic-pads/filters.md) in a hatch or a Logic Pad still
takes out the form that you set there.

## Removing the Add-on

You lose nothing when you remove the add-on. The Depot then shows the metal as ingots. A few nuggets that do not make a
whole ingot can remain in a Crate. They come out last.

## Crafting

<RecipeFor id="compression_add_on" />

## See also

- [Storage Add-ons](add-ons.md)
- [Depot](depot.md)
