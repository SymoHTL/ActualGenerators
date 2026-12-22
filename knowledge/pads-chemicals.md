---
name: pads-chemicals
description: "LIVING: Mekanism's chemicals as a fifth kind of the Logic Pads: the two classes the pads ask (ChemicalStore, Chemicals), the adapter in compat/mekanism, what adding a kind to the pads touches (saves by ordinal and by slot number, five bits a channel on the wire, tabs of four and of five), the stand-ins and the gates"
---

# Chemicals on the pads

Built 2026-12-22 on "maybe chemical support in the pads"; the calls inside it are the agent's, in
`design/pads-chemicals.md` section 3.

## Where it is

- `logistics/ChemicalStore`: one block's tanks behind one face, by chemical id and millibuckets.
- `logistics/Chemicals`: the registry every part of the mod asks (`present()`, `behind`, `at`,
  `name`, `picture`, `isIn` a tag, the chemical `inside` an item, `ofIngredient` of a recipe
  viewer). A mod with chemicals registers one `Source`; with none registered `present()` is false
  and the pad window has the four tabs it always had, in their places.
- `compat/mekanism/MekanismCompat`: the one class that names Mekanism, loaded from the constructor
  behind `ModList.isLoaded("mekanism")`, its jar `compileOnly`. Its `Tanks` is a store over
  `IChemicalHandler`; its `Door` is a pad's face offering that same capability, so a tube and an
  ejecting machine push into a pad as they push into a tank.
- The mover is `LinkTransfer.moveChemical` and `pushChemical`: a fluid's send over a store. **One
  thing is not a fluid's**: a store may give a tick's worth a CALL however much it holds, and then
  one call every ten ticks carries a tenth. (Mekanism's basic tank, 2026-12-22, gave all of its
  4,000 mB in one call; its tier lists 1,000 a tick, so nothing is built on either figure.) A receiver is served over as
  many calls as the sender's Delay has ticks, as an energy send is, and an even split shares what
  the store HOLDS, never what its rate would give over those calls.

## What a new kind on the pads touches

Read this before a sixth one.

- `TransferKind` constants are saved by ordinal and as bits: a new one goes LAST and its place in
  the window is `listed()`'s order. `material()` is what machines walk, `moved()` what a network
  moves, `listed()` what is shown.
- Filters are saved, labelled and copied by SLOT NUMBER: the new slots go after all there are
  (48 to 63 for chemicals), and `PadFace.onLoad` widens a shorter save without moving one. With 64
  slots the bit mask of the filters a pad lacks (`PadSnapshot.lackedBy`, a `long`) is full: a sixth
  kind with a Filter needs another shape there.
- The window's kinds travel as container data, sixteen bits a slot: five bits a channel, three
  channels a slot.
- A button range over the kinds moves everything after it: the tabs' range went behind the spread's.
- A `switch` over the kinds has no `default`, so the compiler names every place.
- A Filter entry's wire form is part of every item that is sent, so an old client in a new server
  reads garbage: `ModNetwork`'s registrar version goes up with every change of a stream codec or of
  a window's data, and NeoForge then refuses the client at the door, naming the mod. "1" to "2" with
  this change. HAZARD: no gate; a list of the wire forms frozen like the save keys would be one.

## Gates

`PadChemicalTests` runs in the plain run, with `-Pbare` and in CI on stand-ins
(`ForeignInventories.StandInChemicals`: three chemicals, one tag, a bottle that holds one;
`Flasks`: tanks with a rate a call): rate and price, a flat injector, a rate a call, a filter
behind another tank, Keep at both ends, an even split of little, a push past the Amount, the pad
coming off, the three widths of an old save, the window's bits and tabs, the Filter slot, an entry's
save and wire form, three ways onto a filter, the network's save. `PadPriorityTests` has the two even splits.
The stand-in source is registered by the tests alone and never in a player's game.

Among Mekanism itself, `-Pcompat` only: `MekanismChemicalTests` (a tank gives from its front and
takes on its back, its rate a call, a tank ejecting and a tube pushing through a pad's door, an
infuser fed its infuse type, the Filter used on a tank). What a player SEES of it (the flask on the
tab, a chemical's picture in the filter window, dragging one out of JEI) is client code no gametest
loads: the click list.

Red by mutation on 2026-12-22, each with its own message (twenty, in four runs): the old
widening of a save, one call a send, no fee, no charge asked for, Keep dropped at either end, the
first tank only, a split over the rate, a split that asks no priority, a promise of anything, a split that knows no chemical
receiver, a push through a door with Push off, a chemical's entry read as an item's, one a client
made up let through, the slot under another kind, four bits a channel, a tank not listed by the
Filter, the overview without the kind, a pad that does not know a tank for something to serve.
Five more among Mekanism (`-Pcompat`): no door for tubes, no tags, a tank that says it took what it
left, nothing read off a block for the Filter, a hundred a call. All six of `MekanismChemicalTests`
but the rate a call went red; that one measures the tank and compares with what it measured.
