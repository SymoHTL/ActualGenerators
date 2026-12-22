# Chemicals on the Logic Pads

## 1. The ask

2026-12-22, to "more stuff" on the list of general improvements: "idk we need more, maybe
chemical support in the pads, generally more complete of a mod".

A chemical is Mekanism's fourth thing to move beside items, fluids and energy (hydrogen,
sulfuric acid, infuse types, slurries, pigments), counted in millibuckets, behind a capability of
its own. In a pack with Mekanism a pad on a Chemical Infuser carries its power and nothing it
makes.

## 2. What it is in the window

The pad already has a pattern for a kind (a tab, a carry box, In / Out / Push with a redstone mode
each, a spread, a Filter slot, Keep / Amount / Priority / Delay), so a chemical gets that pattern
and nothing of its own:

- A fifth tab, "Chemicals", between Fluids and Energy. It is there only in a game with Mekanism;
  without it the window has the four tabs it has today, in the places they have today.
- The filter window takes a chemical: dragged out of the recipe viewer, written by a right click
  with a tank or a bucket-like item holding one, or read off a machine's tanks by using the
  Filter on it crouched.

## 3. The calls (the agent's, Symo's to change)

| Call | Taken | Other way |
|---|---|---|
| Rate a tier | the fluid's figure, mB a tick | a list of its own in the config |
| Price | the fluid's: FE a bucket from the injectors | free, like energy |
| Amount, Keep, steps | in millibuckets, a step is a bucket | |
| Fresh pad | carries no chemicals until told, as with every kind | |
| Colour of the tab's picture | a flask in violet | |
| Radioactive chemicals | moved like any other: a tank that takes them, takes them | refuse them |
| AE2 patterns with a chemical in them | refused whole, as today | a part of its own in the whole push |

## 4. How it is built

- `TransferKind.CHEMICAL` is the LAST constant: saves keep kinds by ordinal and as bits.
  Machines go on walking `material()` and never see it; what a network moves is `moved()`, and
  what a window lists, in its order, is `listed()`.
- The pads' own code names no class of Mekanism: `logistics/ChemicalStore` is a block's tanks by
  chemical id and millibuckets, `logistics/Chemicals` asks whoever registered for a store behind a
  face, for a name, a colour and a tag. `compat/mekanism/MekanismCompat` registers, from the
  constructor, behind `ModList.isLoaded("mekanism")`.
- The mover trusts a store for one call, as for a fluid: a simulated insert, a real extract, a
  real insert, the rest put back.
- The Filter slots for chemicals stand AFTER the forty-eight there are: a pad's save and a copied
  setup keep Filters by slot number, so nothing old may move.
- A Filter entry gets one more optional field. A filter with a chemical in it, read in a game
  without Mekanism, keeps the entry and lets it match nothing.

Gates: a stand-in store behind a block of the gametests for the plain run and for CI, and among
Mekanism itself (`-Pcompat`) its own tanks and its tube.
