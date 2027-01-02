---
navigation:
  title: Keep
  parent: logic-pads/index.md
  position: 50
---

# Keep

**Keep** sets how many of each item a block should hold. **In** and **Out** each have their own value.

| Card | Effect |
|---|---|
| **In** | The pad stops filling the block when it holds this many of an item. |
| **Out** | The pad leaves this many of each item in the block and sends the rest. |

0 turns Keep off.

## Examples

- **Keep 1 on In** gives a machine exactly one catalyst and never a second one.
- **Keep 64 on In** keeps a chest stocked with 64 of each item.
- **Keep 16 on Out** always leaves 16 of each item in the chest.

Keep counts the whole block behind the pad, not only one slot. For fluids and chemicals it counts buckets. Energy
has no Keep.

If a pad has both **In** and **Out** on, set Keep on **Out** higher than Keep on **In**. The pad then never sends back what it received.

## See also

- [Filters](filters.md) can set a different Keep for a single item.
- [A Stocked Chest](../tutorials/stocked-chest.md)
