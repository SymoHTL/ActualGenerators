# A stack over 99 in a save

**The trap.** In 1.21.1 vanilla's stack codec takes a count from 1 to 99 and no more:
`ItemStack.save` throws on a stack of 100, and so does anything built from `ItemStack.CODEC`.
A machine of ours holds more than that in many places: a machine slot (`MachineItemHandler`,
operations' worth of items), an item hatch slot (1,024 at netherite), a furnace's lot and the
charge it took. Three things make it worse than a crash at the save:

- `MachineBlockEntity.getUpdateTag` is built from `saveAdditional`, so the same throw happens
  on the server thread on the tick the block is sent to a player.
- A chunk load goes through `BlockEntity.loadStatic`, which catches what the load throws, logs
  it and returns null. The chunk then stands without the block entity. A machine whose load
  fails loses everything it held, and nothing crashes to say so.
- None of it shows in a gametest that never saves. Every test before 2026-12-09 ran the
  machines in one session and never wrote one out.

**The story (2026-12-09).** The Electric Blast Furnace wrote its lot (`pending`) and its charge
through `stack.save(registries)`. A lot at the largest stop is 175 steel bare and 1,575 with
the upgrades in. It was found by reading the code after the furnace was built, before Symo had
put one down in game. The Crude Blast Furnace had the same lines, safe only because its batch
stays at two. `MachineItemHandler` had solved this months earlier (the count beside the item,
the way AE2 and Sophisticated Storage do), in its own private code that nothing else used.

**What holds it now.**

- `machine/OversizedStacks` is the one writer and reader: the count beside the item, and the
  shape vanilla writes (the item's `id` inline) still loads. The machine slots, the hatches,
  both furnaces, the three single-stack generators and chargers, and the pad snapshot's
  upgrades all go through it.
- `gametest/Saves.survivesASave` checks one block entity the way the game treats it: the save,
  the update tag, `loadStatic`, then a save of the loaded copy compared key by key with the
  first.
- It runs on every balance row, with the machine fitted and mid-work (`EnergyBalanceTests.
  measure`, after the max reading), and on the tall Crude Blast Furnace.
- `MachineFrameworkTests.everyBlockEntityOfOursComesBackFromASave` runs it on every block of
  ours that has a block entity, placed fresh, with every item hatch filled to its slot limit.
- `checkStacksAreSavedOneWay` in `./gradlew build` refuses `ItemStack.parse`,
  `ItemStack.parseOptional` or `.saveOptional(` anywhere under `src/main/java` except
  `OversizedStacks.java`. A save that went around the helper without its read fails the round
  trip instead.

**Seen red.**

- `saves_red.log`, before the fix: one failure, `ebf_largest_constantan fitted, working cannot
  be saved as it stands (Value must be within range [1;99]: 1575)`. Every other row and the
  fresh walk passed.
- Green after the fix: 306 of 306.
- The Gradle check went red when one load in `CorrosionCellBlockEntity` was put back to
  `ItemStack.parseOptional`.
- A mutation of the helper (the whole count saved inside the item, `saves_mut.log`) turned four
  tests red, each for its own reason: the item input hatch full at 128, the Resonance Crusher
  fitted and working at 189, the largest furnace at 1,575, and the crusher's own slot round
  trip at 300.

**What is not covered.** Codecs in recipe JSON (`CrushingRecipe`, `BlastSmeltingRecipe`) and
the filter's ghost item use `ItemStack.CODEC` on purpose: a recipe result or a ghost stays
under 99. A data component of ours that ever holds a real, growing stack would need the same
helper, and nothing checks for that.
