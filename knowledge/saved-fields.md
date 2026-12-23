# A field the save never writes

**The trap.** `Saves.survivesASave` and `everyBlockEntityOfOursComesBackFromASave` save a block
entity, load the copy the way a chunk loads it and compare what the two saves WRITE. A field the
save never writes is the same in both (it is in neither), so both checks stay green while the
field goes back to its fresh value on every load. Nothing crashes and nothing is logged; the block
just behaves differently after a relog, a restart or a chunk that unloaded and loaded again.

**The story.** The review of 2026-12-12 found the Impact Dynamo's warm window by reading the
code: the window ended on every reload (`knowledge/review-2026-12-12.md`; gate
`theWarmWindowComesBackFromASave`). That fixed the one instance. The class was a HAZARD in
`CLAUDE.md` until 2026-12-13, when the walker below was built. Its first run walked 122 fields
over 55 blocks (19 block entity classes); 73 came back and 49 did not. Most of the 49 were
clocks and caches that the first tick after a load sets again; those are marked. Four were real
bugs:

- **Resonance Crusher**: the progress was saved and the recipe it belonged to (`workingOn`) was
  not. Progress is keyed to the recipe id, so the first tick after a load started the crush
  again: 37,500,000 of the operation's share before the reload, 1,250,000 two ticks after
  (`ResonanceCrusherTests.anOperationKeepsItsProgressThroughAReload`, red before the fix). Now
  saved under `WorkingOn`.
- **Every machine and every pad**: whether the block had a redstone signal (`powered`) was not
  saved and was read only on a neighbour change. After a load, a machine set to "with signal"
  beside a lever that stayed on stood still until something next to it changed, and one set
  to "without signal" ran. A pad's channel reads the same flag (`PadChannel.canRun`). Saving
  the flag would be wrong too (the lever may have moved while the chunk was away), so the world
  is read again: a machine on its first tick after a load (`MachineBlockEntity.powerUnread`,
  `readPower`), a pad block in a block tick its `onLoad` schedules (`LogicPadBlock.tick`).
- **Tesla Array**: seeding "with signal" fires on the rising edge of the signal, and the last
  tick's signal (`lastSignal`) was not saved. A lever held on through a reload read as a new
  edge, and the array seeded a storm, paid its water and FE and started its cooldown. Now saved
  under `LastSignal`.
- **Spawner Siphon**: siphons on one spawner share it by counting the neighbours whose
  remembered side (`spawnerSide`) points at it, and the side was not saved. After a load the
  first siphon to read found none of the others yet and took the whole spawner for an interval.
  Now saved under `SpawnerSide`.

**What holds it now.**

- `SavedFieldTests.everyFieldOfABlockEntityComesBackFromASaveOrSaysWhyNot` walks every block of
  ours with a block entity (a pad block with a pad on a barrel), every non-static field of ours
  and, three deep, the fields of what it holds. Each field it can set is set to another value
  its type can take, never the value a fresh load would give anyway, then saved, loaded and
  read back. A field that comes back on no block and has no `@NotSaved("why")`
  (`machine/NotSaved`) is red. A field marked `@NotSaved` that does come back is red too
  ("take the mark off"). A field that comes back on one block and is corrected by another's
  load (a hatch normalises its faces) is logged, not red.
- `SavedFieldTests.everyBlockThatHearsRedstoneHearsItAgainAfterALoad` puts a redstone block on
  every block with a block entity, reloads it, and is red for every one that does not hear it
  three ticks later. Hatches are skipped: they have no redstone mode and no tick of their own,
  and a redstone hatch hears for its controller.
- The mutations seen red on 2026-12-13, each with its own message: the crusher's `WorkingOn`
  write taken out (the progress test, and the walker naming `workingOn`), the siphon's
  `SpawnerSide` write taken out (the walker naming `spawnerSide`), the machine's power re-read
  taken out (18 of 18 blocks deaf), the pad's scheduled tick taken out (`logic_pad` in that
  list), and `@NotSaved` put on the saved `lastSignal` ("take the mark off").

**What it does not see.** The `[fields]` row of every run lists what was not walked, by type:
final fields (caches the class builds once), types it cannot make a second value of (a
`BlockCapabilityCache`, a recipe manager, a structure, a `GlobalPos`), and state that lives
outside the block entity (a network's `SavedData`, the heat pockets). A key read back as
another type than it was written still loads as 0 and is not seen either (the HAZARD "A save
key keeps its type" in `.claude/rules/saves.md`). A new field of one of those types needs its own reload
test.
