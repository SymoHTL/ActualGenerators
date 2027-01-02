---
navigation:
  title: Filter Entries
  parent: logic-pads/index.md
  position: 100
---

# Filter Entries

Each entry of a [Filter](filters.md) matches a single item or a whole group of items.

| Entry | Matches | Example |
|---|---|---|
| **Item** | One item or one fluid | Iron Ingot |
| **Tag** | Everything with this tag | `c:ingots` |
| **Mod** | Everything from one mod | Minecraft |
| **Name** | Everything with this text in its name or ID | `iron` |
| **Mob** | One type of mob, for an [Arc Pylon](../world/arc-pylon.md) | Wither |

To add a fluid, right-click the slot of an **Item** entry with a filled bucket. If JEI is installed, you can also drag
items and fluids into the slot.

To add a mob, click **Mob** and choose it from the list. You can search the list by name or ID. It contains the mobs of
other mods too.

In a **Name** entry, `*` stands for any text. `*_ingot` matches everything that ends in "_ingot". On a server, use the
English name or the ID.

## Options

Each entry can have its own options. Some of them are behind the **More** button.

| Option | Effect |
|---|---|
| **Keep** | Replaces the [Keep](keep.md) of the pad for this entry |
| **Amount** | Limits how much of it the pad sends at once |
| **Slots** | The entry applies only to these slots of the block, such as `1-9, 12` |
| **Enchanted** | Matches only enchanted or only unenchanted items |
| **Durability** | Matches only items whose remaining durability, in percent, is between these two values |
| **NBT** | The item must have the same data, such as its enchantments or its custom name |

**Data** shows the data of the item. You can edit it there.

**Example:** A machine needs 64 Coal and 1 Blaze Rod. Add one entry for each and set its **Keep** to 64 or 1. A single
pad with **In** turned on then keeps both in stock.

## See also

- [Filters](filters.md)
- [A Stocked Chest](../tutorials/stocked-chest.md)
