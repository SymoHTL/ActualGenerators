# Pads on storage systems

Symo, 2026-12-24: "if we put a pad on a thingy that is a AE2 or refined storage "ingest" block we should skip the
buffer and directly tell them to add it based on their rules ofc (prio and all that)". For the other way he picked "Only
what the filter allows". The design is `design/pads-many-machines.md`, 4; the rule is in `.claude/rules/pads.md`.

## What was there before

A pad saw an Interface as any other block, through its item handler: nine slots. What it put in lay there until the
Interface's own tick handed it on, so a full buffer stopped a send while the system had room, and Keep counted nine slots
that are empty most of the time (it never held anything back). Out saw only what the Interface was set to stock.

AE2 also offers `ME_STORAGE` on the block. With something set to be stocked that is the nine slots again
(`InterfaceLogic.getInventory` hands out its local storage), so the pads do not ask it: they take the grid from the
Interface's node and its storage service. Refined Storage has no such capability; its network comes from the node.

## The pieces

- `SystemStore`: one system as the pads need it: put in, take out, how many, and a list of what there is. `identity()` is
  the grid or the network's storage, so two Interfaces are known to be one store: no send from one to the other, one plan
  for a pattern, one refusal a send.
- `SystemStores`: who is asked (`ask`), and the shared list. A class of a mod that changed under us throws a
  `LinkageError` once, is written down once and is not asked again: the pad falls back to the block's slots.
- `SystemItems`, `SystemFluids`: the system dressed as the handler every mover already knows. Into it: empty slots, all of
  them the same way in (one for a send, 81 for a pattern, since a plan seats every part in a slot of its own). Out of it:
  a slot for every thing the filter names.
- `SystemViews`: what one pad keeps of it. The match of filter against list is worked out again only when either changed.
- `compat/ae2/MeSystems`, `compat/refinedstorage/RefinedStorageCompat`: the two mods. A third is one more class with a
  `Source`, and a line where the mod is known to be loaded.

## What bit, or would have

- **AE2's list is expensive.** `getCachedInventory()` adds up every cell again when it is asked after a tick has ended. So
  one list serves all pads of a system for 40 ticks, and "how many of this one thing" is a pretended extract. A thing that
  arrives in the system for the first time can be up to 40 ticks late for an Out pad; the count of a thing on the list
  is always live. Measured by `aSystemOfFiveThousandKindsIsListedOnceForAllItsPads` (its `[perf]` row).
- **A system never runs out of the first thing.** A chest's first slot empties and the second has its turn. A million iron
  do not empty, and gold behind it would never leave. Each send starts one thing further on, and looks at 256 at
  most; with more named things the next send goes on behind them.
- **Held is not what comes out.** A Refined Storage disk on "Insert only" and an ME network whose power has run out
  both have a count and give nothing. `held` is for Keep and for the reading in the window; whatever pays or moves pretends an `extract`.
- **A stock of hundreds of kinds jumped.** The reading in the window asked 256 kinds a time and went on with the next 256, so with an
  Allow entry for a whole mod the number changed at every look. Over 256 kinds the counts of the shared list are added
  up, once a list; below that each is asked live.
- **What "everybody" may do.** On a public network anyone may set the filter of a pad, so an Allow entry there would open
  the owner's whole system. Public pads keep to the Interface's own slots.
- **A Pattern Provider must stay a block.** AE2 unlocks "Until primary crafting result is returned" when the result comes in
  through the provider's own return slots. It is no `InterfaceLogicHost`, so nothing had to be written for that.
- **Blocking** asks the system for the pattern's own things (`Busy.isIn`), not the list, which may be 40 ticks old.
- **Chemicals** are in such a system only with an add-on. With Applied Mekanistics an ME system keeps them, and since
  2026-12-26 a pad brings and takes them straight, by the rules of an item (`SystemChemicals`; Symo: "Chemicals still go
  through the Interface's own slots why?"). `MeChemicals` names the kind of key (`appmek:chemical`) and asks AE2 to read one
  from its id, so no class of the add-on is touched and nothing breaks when it is missing. Refined Storage's add-on is in none
  of the packs he plays: there they go through the Interface's own tanks as before (`keepsChemicals` is false).

## Seen red

`SystemStoreTests`, each with its own message: things and fluids put into the block and not the system, a Public network not
asked about, each send starting at the same thing, a system carried into itself, the reading taken from the slots alone, 5,000
kinds a send, Blocking and Keep not asking the system, Out without an Allow entry, a pattern with the slots of one part,
fluids the filter does not name, a list made anew for each pad, chemicals hidden behind the system, a stock of hundreds of kinds read
a few hundred at a time. `SystemStoreCompatTests` run only with `-Pcompat`: they are the proof that AE2 and Refined Storage do
what `StandInSystem` stands in for, and no mutation of ours was tried on them.
