# A shift-click the block never heard of

**The trap.** Vanilla's shift-click (`AbstractContainerMenu.moveItemStackTo`, read in the
NeoForge 21.1.249 sources) changes stacks in place. It shrinks the stack it moves out of, grows
the one it merges into, and then calls `Slot.setChanged()`. NeoForge's `SlotItemHandler` does
not override `setChanged`, so the base call goes to an empty container and nobody hears it. The
handler's `onContentsChanged` never runs, the block entity is never marked, and its chunk is
saved without the change. A click that empties a slot goes through `slot.set`, which does reach
the handler, so only a PARTIAL move was lost:

- Shift-clicking part of a stack out of a machine, a hatch or a pad's range slot (the player's
  inventory had room for some of it) left the block's chunk unmarked. After a save and a load,
  the block had the whole stack back while the player kept what they took: a dupe.
- Shift-clicking onto a slot that already held the item grew it without a word, so the block
  could lose the added items the same way. A pad's range upgrade topped up like that never
  reached `PadFace.changed`, so its network was not told either.

The same move merges into any slot that already holds the same item, and asks `mayPlace` only
of empty slots. An output slot holding dust took dust out of the player's inventory.

**The story (2026-12-09).** It was found by reading vanilla's move while checking the save fix
(`oversized-stacks-in-saves.md`), before anybody saw it in game. Every window of ours had it.
The pad window's filter and upgrade slots already overrode `setChanged`, but only to publish
the pad's label to the network, which a pad without a label skips.

**What holds it now.** `menu/BlockSlot` is the slot over a block's own items. Its `setChanged`
hands the stack back to the handler (`setStackInSlot`), and the handler tells the block. Its
`getMaxStackSize(stack)` offers no room for an item the slot refuses. `MachineMenu.MachineSlot`,
`TierSlot`, `UpgradeSlot` and the pad's `FilterSlot` and `UpgradeSlot` extend it, and through
`MachineSlot` so do every result slot and every hatch slot.

The cost: a click that sets a slot whole now tells the handler twice (`SlotItemHandler.set`
calls the handler, then `setChanged`). That happens once per click, never per tick.

**The gate.** `MachineFrameworkTests.everyWindowTellsItsBlockWhatAShiftClickMoved` places every
block of ours that has a block entity and opens its window with a player's click. It also opens
a pad on a barrel from above. In every slot of the block it makes two shift-clicks:

- out of a full slot, into an inventory with room for one item;
- in from the inventory onto one item already in the slot.

Each click is checked three ways:

- the chunk is marked whenever the block's save changed;
- a slot that refuses the item has no more of it than before;
- the window and the cursor hold as many of the item as before.

Every finding is logged as a `[shift-click]` line. The failure message carries only the count
and the first finding, because a gametest's message goes into a book that takes 1,024
characters. The first red run hit that limit and logged an error for the book instead.

**Seen red.**

- `shift_red.log`, before the fix: 211 of 245 clicks in 46 windows went wrong (the pad window
  was not in the walk yet).
- Green after the fix, with the pad window added: 307 of 307 tests, 297 clicks in 47 windows.
- Mutation (`shift_mut.log`), both lines of `BlockSlot` taken out at once: 213 of 297 clicks
  went wrong. The pad's range slot was red both ways. Thirteen findings in six machines were a
  refusing slot that a shift-click topped up (crusher, Corrosion Cell, Enchantment Combustor,
  Crystal Charger, Impact Dynamo, Electric Blast Furnace).

**Not covered.** The item-hosted windows (the filter, the Flux Coupler) are not blocks and use
plain slots over a `SimpleContainer`, whose `setChanged` does reach its listener. A new window
whose slots extend `SlotItemHandler` directly is caught only if a block of ours opens it.

## The hand, 2026-12-15: sixty-four into a slot of 1,024

Symo, after 58 minutes in the client: "i cant put more than a stack into machines which can stack
to multiple slots". The same class one click over. `SlotItemHandler.getMaxStackSize(ItemStack)`
offers the handler ONE stack of the item and calls what it took the slot's size, so a click put
sixty-four into a slot that holds 1,024 and no more; with more than a stack already in it the
room came out negative, and a click with one more of the item grew the stack on the cursor. And
two of vanilla's clicks move a slot's whole stack whatever its size: a number key or the off-hand
key (`SWAP`) and a click with another item on the cursor (`PICKUP`), which would put 1,024 of an
item into the player's inventory, where a stack over ninety-nine cannot be saved.

`BlockSlot.getMaxStackSize(stack)` asks the handler with as much as the handler says a slot holds
and never answers under what is in it; `remove` gives a stack at most; a menu with block slots
calls `BlockSlot.clickedPastAStack` first in `clicked`: on a slot holding more than a stack the
key moves one stack into an empty hotbar or off-hand slot and the swap does nothing.

Gate `MachineFrameworkTests.everySlotTakesByHandWhatItHoldsAndGivesAStackAtATime`: every slot of
every window a block of ours opens, the block fitted to hold more than a stack, every kind of
click. Red before the fix: "542 of 1787 clicks on 113 slots past a stack went wrong", 55 windows.
Two faults of the rig on the way: a plain `ItemStackHandler` says `getSlotLimit` 99 and takes the
item's stack (the Crystal Charger's), so the rig asks per item; and a fill item that is one of
the fitted upgrades is gathered off the upgrade slots by a double click, so the fill is never
one of them.
