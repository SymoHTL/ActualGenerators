---
navigation:
  title: Filters
  parent: logic-pads/index.md
  icon: actualgenerators:filter
  position: 90
item_ids:
  - actualgenerators:filter
---

# Filters

A Filter controls which items, fluids or chemicals a pad moves. Without a Filter, everything passes.

## Using a Filter

1. Open the pad and choose the channel and the tab.
2. Put a Filter into the **Filter** slot at the bottom of the window.
3. Right-click the Filter in the slot to open it.
4. Add an [entry](filter-entries.md), such as an item or a tag.
5. Set the entry to **Allow** or **Block**.

![The window of a Filter with one entry open](../pictures/filter-window.png)

Each channel has its own Filter slot for items, one for fluids and one for chemicals. Energy has no Filter.

## Settings of an Entry

| Button | Effect |
|---|---|
| **Allow** | Only things that match an **Allow** entry can pass. |
| **Block** | Things that match can never pass, even if another entry allows them. |
| **In** | The entry applies to what the pad puts into its block. |
| **Out** | The entry applies to what the pad takes out of its block. |
| **Push** | The entry applies to what the block pushes into the pad. |

A new entry has **In**, **Out** and **Push** turned on.

## Examples

- **Send only ingots:** Add the tag `c:ingots` and set it to **Allow**.
- **Send everything except Cobblestone:** Add Cobblestone and set it to **Block**.

## Filling and Copying a Filter

- Sneak and right-click a chest, tank or machine with a Filter to add everything inside it to the list.
- Sneak and right-click any other block with a Filter to add the block to the list.
- Sneak and right-click a mob with a Filter to add the mob to the list.
- Craft a Filter together with an empty one to copy it.
- Craft a Filter alone to clear it.

[Hatches](../multiblocks/hatches.md) for items and fluids also have a Filter slot. So do the
[world machines](../world/index.md), the [Photovore](../generators/photovore.md) and the
[Impact Dynamo](../generators/impact-dynamo.md).

## Crafting

<RecipeFor id="filter" />

## See also

- [Filter Entries](filter-entries.md)
- [Sorting a Storage Room](../tutorials/sorting.md)
