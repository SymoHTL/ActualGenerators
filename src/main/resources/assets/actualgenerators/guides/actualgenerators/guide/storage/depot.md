---
navigation:
  title: Depot
  parent: storage/index.md
  icon: actualgenerators:depot
  position: 40
item_ids:
  - actualgenerators:depot
---

# Depot

The Depot is a multiblock that stores items in [Crates](crate.md). Each Crate holds one type of item.

<Multiblock id="depot">
  <BlockAnnotationTemplate id="actualgenerators:depot">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:crate">
    Holds one type of item.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:flux_glass">
    The walls can be Flux Glass, Machine Casing or Polymer Decking.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller, open it and go to the **Build** tab. It lists the blocks that are still missing.
2. Click the eye to preview the structure, or **Build** to place the blocks from your inventory.
3. Add an Item Input Hatch and an Item Output Hatch. They can replace any Machine Casing in the top or bottom
   layer.

You can use Polymer Decking in place of Machine Casing.

[Building Multiblocks](../multiblocks/building.md) explains these steps in detail.

## Sizes

| Size | Crates | Total capacity |
|---|---|---|
| 3×3×3 | 1 | <Number of="crate.items" unit="items" /> |
| 5×5×5 | 27 | <Number of="floor(crate.items * stores.largestSizeFactor ^ (27 / 343) + 0.5) * 27" unit="items" /> |
| 7×7×7 | 125 | <Number of="floor(crate.items * stores.largestSizeFactor ^ (125 / 343) + 0.5) * 125" unit="items" /> |
| 9×9×9 | 343 | <Number of="floor(crate.items * stores.largestSizeFactor + 0.5) * 343" unit="items" /> |

A band of [Storage Rings](storage-rings.md) multiplies the capacity.

When a Crate is full, the Depot uses the next empty Crate for the same item. When you break the Depot, the items
stay in the Crates.

## Using the Window

The window lists all items in the Depot. Use the search box to find items by name, or type `@` and a mod name.

- Click an item to take a stack. Right-click it to take half a stack.
- Shift-click an item to move a stack into your inventory.
- Click the list with an item to store it.

## Add-ons

[Storage Add-ons](add-ons.md) are blocks in the top or bottom layer that give the Depot a new function:

- The [Compression Add-on](compression-add-on.md) counts nuggets, ingots and blocks of a metal as one type.
- The [Void Add-on](void-add-on.md) destroys incoming items that no longer fit.
- The [Crafting Add-on](crafting-add-on.md) lets you craft with the items in the Depot.

## Troubleshooting

<Status ids="not_formed" />

## Crafting

<Row>
<RecipeFor id="depot" />
<RecipeFor id="flux_glass" />
</Row>

## See also

- [Crate](crate.md)
- [Storage Rings](storage-rings.md)
- [Storage Add-ons](add-ons.md)
- [Storage](index.md)
