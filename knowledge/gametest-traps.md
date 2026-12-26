---
name: gametest-traps
description: "Gametests drive the player's click (useItemOn through a mock player), build the rig the way a player does, and share one server whose world and config are wiped per run; each trap cost an evening"
metadata:
  type: project
---

# Gametests: the gesture, the rig, the shared server

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

- **Test the gesture, not the method.** `ServerPlayerGameMode.useItemOn` asks the BLOCK first and
  the item second: a block whose `useWithoutItem` opens a window returns `CONSUME` and the item's
  `useOn` never runs, so the only click that reaches an item is a crouch — which is also the
  gesture that means "the other way round". Consequences, all learned the hard way:
  - An item that acts on a block hooks **`onItemUseFirst`**, never `useOn`. `useOn` is unreachable
    on any block of ours, because every one of them opens a window.
  - A gametest that calls `ItemStack.useOn(...)` or a block method directly proves NOTHING about a
    player's click. Drive `player.gameMode.useItemOn(...)` — `LogicPadTests.rightClick` does it,
    and `LogicPadTests.testPlayer` makes a connection-less `ServerPlayer` that survives it
    (`makeMockServerPlayerInLevel` runs the whole join, and Jade's greeting payload kills it). It
    also overrides `openMenu` to set `containerMenu` without a packet, so a click that opens a
    window (the tool's picker, the pad's window) can be followed by `clickMenuButton` calls.
    A click whose answer is a packet needs `LogicPadTests.withAConnection` around it, and a
    refused break is one: `CommonHooks.fireBlockBreak` sends the block back to the client when
    a listener cancels it. The claim tests of the hatch swap were green under their mutation
    (the swap asked nothing, so nothing was refused) and red unmutated on that null
    (2026-12-12): the unmutated run is the one that finds a rig like this.
  - This shipped a linking tool that could only ever UNLINK, past 124 green tests.
- **A multiblock stands a tick after its last block is laid**, so a rig asks the controller for its tank, stock or
  buffer no sooner. Three bench stations and the showroom's stores asked in the tick they laid it and were red
  for the rig's own mistake (2026-12-23). What the structure should start with goes into its hatches, racks
  or Crates before it stands. `StoreRigs.Store.at()` says "stands" when it is asked too early.
- **Build the rig the way a player builds it.** A gametest that calls `setBlock` and the manager
  proves the arithmetic and nothing else; `aPlayerCanBuildAWorkingLinkWithNothingButTheItems`
  places the pads by clicking barrels with the pad item, puts them on a network through the
  tool's picker and sets the channel up with the pad window's own buttons, and it is the one that
  catches "doesn't work". Two facts it cost an evening to learn: the `platform`
  template's floor lands on helper-relative **y=1**, so a placed rig stands a layer above where the
  `setBlock` tests write; and placing a block against anything with a right-click action (a barrel,
  any machine) is a **crouch**, because the block's own window wins otherwise.
  Gametests all run on ONE server at once, so `LinkNetworkManager` is shared: never assert a
  global count or an empty list, search for your own network by id or a name only your test uses.
  The gametest server has its own game directory (`run/gametest`) and its world is deleted before
  every run (`build.gradle`): the structures are never cleared at the end, so a kept world carried
  every earlier run's networks into the next one and "the network is not there before it is made"
  failed on the second run and never the first. Its server config (`run/gametest/config`) is
  wiped with it: NeoForge keeps a config value once written, so a changed default in
  `ServerConfig` was not what the tests saw until the file went (the tap rated 120 a plate
  after its default became 20). **A test that moves a config value moves it for every test
  running beside it**: the array's balance row once set the altitude heights for the length of
  its reading and the seeding test, running at the same time, found its buffer refilled and
  failed one run in three. Read the number, never set it.
- **A server that dies before its first test leaves with exit code 0.** Vanilla's `Main` logs
  "Failed to start the minecraft server" and returns, so `./gradlew runGameTestServer` was
  green, here and in CI, for a mod that could not load at all. Found 2026-12-08 by putting a
  hard reference to a Jade class into the mod's constructor on a run without Jade: the crash
  was in the log and Gradle said success. The task now fails unless its own `logs/latest.log`
  says "All N required tests passed" with N above zero (`build.gradle`, `doLast`; the log is
  deleted before the run so an old one cannot answer). Seen red with the same mutation.
- **`-Pbare` is the run without JEI, Jade, GuideME and spark** (`build.gradle`; CI runs it as
  its own step): the gametest server is a dedicated-server distribution, so this is our jar
  alone loading, registering, reading its data and running every test. It is what "never a
  hard dependency" is checked by.
- **A test that was green on its first run has shown nothing yet.** Break the line it is named
  for and watch it fail (`pad-breaking-and-drops.md`: nine mutations, and the one test that
  stayed green had a rig in which the thing it guards could not happen).
- **Water that cannot flow tests nothing.** A bucket emptied into a closed space stands still;
  no neighbour changes and no block is ever asked whether it survives. A water rig needs a
  source with ONE way out, through the block under test, and glass round the rest so no other
  test's platform gets wet. Helper-relative y 1 is the floor layer: close the block below too.
- **A network's name is cut at 24 characters** (`LinkNetworkManager.MAX_NAME_LENGTH`): a
  test that names its network with a UUID and looks it up by name never finds it. Find by id.
- **Other mods' blocks** need a player's placement, a profile cache, a connection and more
  before a test can talk to them: `pack-compat-run.md`.
- **`GameTestHelper.relativePos` is not the inverse of `absolutePos`.** It turns the rotation
  by a further 180 degrees before it transforms, so on an unrotated test
  `relativePos(absolutePos(p))` is `(-p.x, p.y, -p.z)`; `relativeVec` is no better. The
  showroom's base put every pad on a machine's top through it and they all stood in the air
  south-west of the room, out of reach, and nothing moved (2026-12-11, four runs to find). Keep
  the room positions you built from, or take `abs.subtract(helper.absolutePos(BlockPos.ZERO))`.
- **A chunk's heat pocket is shared with the test next door.** A batch's tests stand in a grid a
  few blocks apart, so the chunk under one test's tap can be under its neighbour's tap too, and
  both draw on the one pocket. `aFormedTapDrawsOnItsChunksPocketAndBringsUpBrine` asserted the
  pocket went down by no more than its tap made; it was green through 144 runs and red in the
  -Pbare run of 2026-12-11, whose test sat on the last column of a chunk. Exact sums over a
  pocket go on a chunk no rig reaches (`ChunkPos(100_000, ...)`, the way
  `aPocketIsDrawnDownAndRegrowsAtATrickle` does); a rig's own pocket is only ever asserted to have
  gone down. The same holds for anything else kept per chunk or per position. HAZARD: no gate.
- **Three helper calls that do less than their names say** (2026-12-12, three new tests red with
  none of their code broken, so they had never been green):
  - `GameTestHelper.destroyBlock` is `level.destroyBlock(pos, false, null)`: it drops NOTHING. A
    test of what a block leaves behind when the world breaks it (an explosion, another mod's
    block breaker) calls `helper.getLevel().destroyBlock(helper.absolutePos(pos), true)`.
  - `helper.setBlock` with the block that already stands there keeps its block entity: vanilla
    only removes one when the block changes. A rig that sets a hatch over the hatch it just placed
    and fills it again holds twice what it filled (`everyBlockOfOursThatHoldsAFluidGivesItBack`
    read 2000 mB as a dupe). Set air first.
  - The templates' floor is at relative y 1 (the template's y 0 sits one above the structure
    block), and the world under it is air. A rig whose bottom course replaces the floor has air
    under it, and `LogicPadTests.rightClick` on that air places INTO it, one lower: the
    controller put back under the plant's front wall missed its gap. Click the side of a
    neighbour crouching, the way a player puts a block into a gap in a wall.
  HAZARD: no gate; each showed as a red run with nothing broken, which is why a new test runs
  once before its mutation run.
- **A step of a sequence catches `GameTestAssertException` and nothing else.** The test method's
  own body is wrapped in a catch for any exception, so a rig helper that throws there fails its
  test. Inside `thenExecute` or `thenWaitUntil` the same throw is not caught: it ends the server
  ("Encountered an unexpected exception", "Game test server crashed"), the run has no "required
  tests" line and every test after it is lost. On 2026-12-16 a mutation run under `-Pcompat` died
  that way: with `matchState` switched off, `LogicPadTests.face()` said "no pad on the north
  face" with an `IllegalStateException` from inside a step of
  `aPadsDataPutIntoAStandingPadPutsItOnItsNetwork`, seven minutes in. The 65 throws of the rigs
  and walkers in `gametest/` are `GameTestAssertException`s since; gate
  `checkRigsFailTheirOwnTest` in `./gradlew build` (seen red with one helper put back). What it
  does not see: a `NullPointerException` or a failed cast a step runs into by itself, and
  `helper.assertValueEqual(actual, ...)`, which calls `actual.equals` and throws on a null: for a
  value that can be null (a pad's placer), write `expected.equals(actual)` in an `assertTrue`.
- **The dev server config is the code's, and some of its operations are long.** An Enchantment
  Combustor takes 1,000 ticks a Sharpness V book bare (112 fully fitted), so three burns one
  after another in one test ran past a 1,200-tick timeout and were red at "the fitted burn
  finishes" (2026-12-12, `SpeedSwapTests.aBurnFinishedBareAfterAFittedStartIsPaidEachShareAtItsRate`).
  Rigs that are compared go side by side and start in the same tick; a timeout is sized from the
  config's numbers, read in the rig (`baseTicksPerItem()`), never from a guess. HAZARD: no gate.
- **A test of a wake shares its tick with the machine's own idle look.** An idle machine looks
  again every `idleRecheckTicks` (20), so a rig that changes something at a round tick and
  checks four ticks later can be green with the wake gone
  (`aChargePutIntoTheHatchByHandLightsAFurnaceThatStoodIdle`, 2026-12-16). Make the machine
  look two ticks before the change (`wake()`), then its own next look is a whole back-off away.
  `knowledge/why-a-machine-stands-still.md`. HAZARD: no gate; the mutation run is what found it.
- **A pit needs its own floor.** The `arena` template has no block at relative y 0 where a
  rig digs; a pig set into a one-block pit of Corium sank through the missing floor in six
  ticks and the test read "hit once and not again" (2026-12-17). A rig lays every block its
  mob stands on.
- **Count, then clear.** A loop that counted fire and set each block to air in one pass
  removed the planks under a fire before it reached the fire, which went out on the
  neighbour update: "lava lit nothing". The control was what showed it; a count of nought
  from the thing under test would have passed.
- **The gametest server runs with `doFireTick` off**, so nothing a fluid would light is lit.
  A test of fire turns the rule on for its own synchronous calls and back in `finally`.
- **A bare pad sends its Amount, not the stack.** Sixteen cobblestone go over four a send,
  so "the stack went over" ten ticks later is 4, and a reading that should fall to nought
  after the last send needs a wait until the source is empty first.
- **A mutation's line must not already stand in the file.** A helper that reverts by text
  could not find `return true;` again among five and stopped with every mutation of the
  batch still in; write the mutated line so it is the only one (`// mutation <name>`), and
  never revert with `git checkout` over uncommitted work. HAZARD: no gate.
- **`GameTestHelper.spawnItem(item, BlockPos)` sets the item on the block's CORNER.** In a
  one-block pit of fluid the item entity starts inside the wall, is pushed out with physics
  off and no `entityInside` is ever asked: the Corium test stayed red with the fix in. Use
  `spawnItem(item, x + 0.5F, y + 0.5F, z + 0.5F)` (`CoriumTests.dropInto`).
- **A test red for the right reason can stay red for the rig's.** Four of the 24 new tests of
  2026-12-19 were still red with the fixes in, each for its own rig (two compared with the old
  "would make" figure, one never gave Out its signal, one was the corner above). The first red
  proves the test sees the defect; the first green candidate is read message by message.
- **A test player has a connection, always** (`LogicPadTests.testPlayer`, which wraps every
  player in `withAConnection`, a connection that sends nowhere). A `ServerPlayer` made by hand
  has `connection == null`, and nothing of ours or of the game's minds; a mod that SENDS to
  the player from an event does. Among FTB Continuum 2's whole server set the pack's companion
  mod read an attachment of whoever broke a block, the attachment was sent to that player, and
  the null took the server down with every later result lost (2026-12-20, the break in
  `TeslaArrayTests.breakAndPickUp`). A real player and NeoForge's `FakePlayer` both have one,
  so it was the rig's fault. HAZARD: no gate; a test that makes its own `ServerPlayer` past
  `testPlayer` is not seen.
- **Every test player used to cost four megabytes among the pack's mods, for good.** The server looks a player's
  advancements up in the player's constructor (`PlayerList.getPlayerAdvancements`), keeps them by UUID and
  drops them only when the player leaves, which a test player never does. The pack has some nine thousand advancements, so
  about a thousand players filled five gigabytes and `-Pcompat` hung on an `OutOfMemoryError` with no result
  (2026-12-23; `jcmd <pid> GC.class_histogram` named `AdvancementProgress`). In its constructor every `testPlayer` now
  answers with one shared UUID, so they share one set. Gate: `LogicPadTests.testPlayersShareTheirRecords`. Run it with
  `-XX:+ExitOnOutOfMemoryError`: without it the server hangs instead of ending.
- **Another mod can take the test reporter.** Iron's Artifice ships a gametest report class
  of its own and sets it as the global reporter, so in a run that carries it no failure is a
  line of the log: the "N required tests failed" line is there and the messages are not. They
  are in `run/gametest-compat/build/gametest-report.xml` (`<testcase name=...><failure
  message=...>`). A run with reds and no messages is read there before anything is rerun.
- **A rig that places a block that faces its placer says which way the player looks.** A
  machine or a controller looks back at whoever places it
  (`MachineBlock.getStateForPlacement`), and a test player is made looking south and stays
  so in our runs. Among FTB Continuum 2's whole server set the player looked north by the
  time `TeslaArrayTests.placeBack` placed the controller, the controller looked south, the
  array was looked for on the far side and the test was red for the rig ("the array stands
  again") and not for what it tests. The rig sets `setYRot` before the click and asserts the
  facing, the turned-to value in its message (2026-12-20). What turned the player was not
  found. HAZARD: no gate; a rig that places a facing block and assumes the look is not seen.
- **The base's network in the showroom has no channel left.** 0 to 9 are the base's, 10 to 14 the
  other mods' area, 15 the tap's brine. `ShowroomStores` took 10 to 12 because nothing used them, and
  in the plain run nothing did: in the compat run the raw iron of an AE2 job went into its nugget
  chest (2026-12-23). A new station makes a network of its own, with an
  injector (items cost FE to move: without one nothing arrives and nothing says why in the test), and
  takes only power off the base's.
  Gate: `theShowroomRunsOnItsOwn` in a `-Pcompat` run.
- **A plain item can have a packed form in the mod pack.** A Depot counted 30 dirt as 30 dirt and 3
  compressed dirt, as it should, and the test that listed its cells went red; another counted 16,384
  blocks of compressed cobblestone as one each and missed 131,072 (2026-12-23). A test about a store
  that wants an item with one form gives it a name of its own. Gate: `-Pcompat`.
- **A refusal is proved only beside something that goes, on the same rig.** The test of two fluids
  at a Modern Industrialization reactor with one free tank (2026-12-22) swapped the reactor for a
  fresh one first, and the swap dropped the pad with the block it was on: the pattern was refused
  because nothing received at all, and the test stayed green with the rule it is named for switched
  off. After the refusal the same push without the second fluid has to go. Found by the mutation.
- **A failed check inside a wait is tried again, and its message is lost.** `thenWaitUntil` takes any
  `GameTestAssertException` for "not yet". A look at a window while an operation runs, made inside
  the wait for its result, throws every tick until the operation is through, and the test then
  times out on whatever the wait asks next: "its window was measured while the lot ran" stood for a
  window that was wrong (`NewMachineTests`, 2026-12-22). A check that is only possible for a while
  keeps the exception it got and the step after throws it (`OneLot.tick`, `through`). HAZARD: no gate;
  `ChemicalPlantTests.everyRecipeRunsThroughTheHatchesAndGivesExactlyItsResults` still has the shape.
- **A player who stands in the world for an arc to hit is no `ServerPlayer`, and must not tick.** A real
  one brings chunk tickets and random ticks for every test around it, so `ArcPylonTests.stands` adds a plain
  `Player` to the level. Three things a plain one lacks, each a red of the rig's own (2026-12-24): only
  `ServerPlayer.drop` puts what a dying player drops into the world; the throw it gives the item can
  carry it off the platform; and its tick event reaches mods that cast every ticking player on a
  server to `ServerPlayer` (McJtyLib), which ended the whole `-Pcompat` run. The class overrides `drop`
  and `tick`. Gate: `whatAPlayerLeavesLiesOnTheGround`, also in a `-Pcompat` run.
- **PvP is the whole server's.** Two tests that switch it at the same time switch it for each other, so each
  runs in a `batch` of its own (`pylonModes`, `pylonPlayers`) and puts it back. HAZARD: no gate.
- **A rig that empties another mod's block does it past the block's own rules.** `EmpowererTests` cleared its
  altar with `extractItem`; Actually Additions' Empowerer gives a pipe only what it made, never an
  ingredient, so the crystal stayed and the next part of the test was red for the rig ("the altar is empty: 1
  actuallyadditions:restonia_crystal on the Empowerer", 2026-12-24). It sets the slot empty
  (`IItemHandlerModifiable`) and asserts that it is. The lines had been committed without a `-Pcompat` run,
  the only one that has them. HAZARD: no gate; CI does not run `-Pcompat`.
- **`helper.relativePos` is not the way back from `helper.absolutePos`.** Vanilla turns the place by 180 degrees where a
  structure has no rotation, so a walker that asked for the block at `relativePos(at)` looked at another block and was
  green for it (2026-12-26). Take the level and the absolute place. HAZARD: no gate.
- **The world's border is everybody's.** A test that moves it does so and puts it back inside one step
  (`AsPlayerTests.aBlockOfTwoPartsIsRefusedOverTheWorldsEdge`, in a `finally`), never across a tick. HAZARD: no gate.
