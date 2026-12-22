# The Wrench and other mods

Symo, 2026-12-22, playing FTB Continuum 2: "also i think our wrench isnt really compatible with any
other mod". He was right, both ways round. The Wrench flipped the toggle of a hatch of ours and
nothing else, and it told nobody that it is a wrench.

## What was wrong

Measured on 2026-12-22 among FTB Continuum 2's mods, before the fix (`WrenchTests`, `-Pcompat`):

- On 32 blocks of thirteen mods our Wrench did what a stick does. Four wrenches of other mods (AE2's,
  Create's, Modern Industrialization's, Ender IO's) agree on 48 clicks there that a stick does not
  do: crouched they take the block down, plain they turn it, or at least open no window. Ours did none
  of the 48.
- None of the 21 items in the pack's `c:tools/wrench` flipped the toggle of a hatch of ours.

## How a mod knows a wrench

- **The tag `c:tools/wrench`.** Nearly every mod reads it and puts its own wrench into it. Ours was
  not in it. That one line is most of the fix (`ModItemTagsProvider`).
- **An item ability, asked by name.** XyCraft asks for `wrench`; Mekanism for `wrench_rotate`,
  `wrench_dismantle`, `wrench_empty` and `wrench_configure...`, or the tag. `ItemAbility.get(name)`
  makes or finds one by its name, so no class of another mod is needed. Ours says `wrench`,
  `wrench_rotate` and `wrench_dismantle` (`WrenchItem.ABILITIES`). Not the emptying and not the
  configuring: those are modes of Mekanism's own tool.
- **Nothing at all.** The blocks tried of Refined Storage, Integrated Dynamics, NuclearCraft, Oritech,
  Just Dire Things, Sophisticated Storage, Immersive Engineering, LaserIO, Draconic Evolution and
  Excessive Utilities did nothing for any of the four. There ours does nothing either.

## Their wrenches on our hatches

`MultiblockEvents.onWrenchClick` hears NeoForge's `UseItemOnBlockEvent` in the phase before the item's
own turn: an item of the tag, crouched and used on a hatch, does what ours does
(`WrenchItem.clickAHatch`, one method for both). It asks the claim (`mayInteract`) and leaves a player
in adventure mode alone. On a machine or a controller of ours no wrench does anything yet; what it
should do there is Symo's call (TODO).

## The test

`WrenchTests.ourWrenchDoesToOtherModsBlocksWhatTheirWrenchesDo` clicks each block with a stick, with the
four wrenches and with ours. Where the four agree on something the stick does not do, ours has to do
it. It needs no list of what each block should do, and a block the four do nothing to is red, so a
line cannot pass on nothing. To add a mod, add one of its blocks. A `[wrench]` row in the log
says what each did.

Two traps:

- Replication's identification chamber reads the tag, but taking it down in a gametest throws in that
  mod's own network (`Element at BlockPos{...} was not found`) and ends the server. It is not in the list.
- XyCraft's extractor and item port change their state on their own after they are placed, so a stick
  "turned" them too. They are not in the list either.
