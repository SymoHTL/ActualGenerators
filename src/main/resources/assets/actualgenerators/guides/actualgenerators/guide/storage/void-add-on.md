---
navigation:
  title: Void Add-on
  parent: storage/add-ons.md
  icon: actualgenerators:void_add_on
  position: 20
item_ids:
  - actualgenerators:void_add_on
---

# Void Add-on

The Void Add-on destroys incoming items or fluids that do not fit into a [Depot](depot.md) or a
[Stratum Tank](stratum-tank.md). Pipes and machines keep running when the storage is full.

<BlockImage id="void_add_on" scale="4" />

## Modes

| Mode | Function |
|---|---|
| **When Full** | Destroys incoming items or fluids when there is no room left for their type |
| **Above** a number | Keeps that amount of each type and destroys what comes in above it |

Put a [Filter](../logic-pads/filters.md) into the slot to choose what the add-on can destroy. Without a Filter, it can
destroy every type.

## What It Never Destroys

- Items and fluids that are already stored
- A type that is not stored yet. The storage does not accept that type when it is full.
- Items and fluids that you put in by hand

The **Statistics** tab of the storage shows how much was destroyed.

## Crafting

<RecipeFor id="void_add_on" />

## See also

- [Storage Add-ons](add-ons.md)
- [Filters](../logic-pads/filters.md)
