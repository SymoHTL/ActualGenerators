# Actual Generators — NeoForge 1.21.1 mod

Novel energy generators + machines + wireless logistics. Rewrite of archived 1.19.4 Forge mod
(https://github.com/SymoHTL/ActualGeneratorsOLD — reference for old concepts only, never copy code 1:1).

## Commands

- `./gradlew build` — jar into `build/libs`
- `./gradlew runClient` / `runServer` — dev game
- `./gradlew runData` — datagen into `src/generated/resources`
- `./gradlew runGameTestServer` — headless gametests. `-Pbare` runs them without JEI, Jade,
  GuideME and spark (CI runs both). `-Pcompat` runs them among the pack's mods and adds
  `CompatTests` (local only; `knowledge/pack-compat-run.md`); `runClient -Pcompat` is a dev
  client with those mods in. `-Pbench` runs `gametest/PipeBenchmark` and nothing else: the
  same job by our pads, Pipez and Logistics Network, one `[bench]` row a step (local only,
  nine to ten minutes, nothing else on Gradle meanwhile; `knowledge/pipe-benchmark.md`).
- `./gradlew runClient -Pbench` — the bench world: a dev client among the pack's mods that
  makes a flat level by code, stands every heavy thing the mod has in it (the stations are the
  gametest rigs, `gametest/BenchStations`) and flies the player past each, one `[bench]` row a
  stop into `run/bench-client/bench/world-<stamp>.txt`. Eight to nine minutes, hands off, the
  window in front. Its own game directory; dev only, the `bench` package is not in the jar.
  `knowledge/bench-world.md`.
- `./gradlew runClient -Pshowroom` — the showroom: the `-Pcompat` client making a normal world
  of its own, deleted and made again from the same seed on every launch, with a base south of
  the spawn where every machine runs on one pad network fed from chests and the Geothermal Tap
  on a heat pocket at the bottom of the world, and south of the base the other mods' rigs of
  the click list on the base's power and stock (`/showroom go mods`) and the five plants beside
  them (`/showroom go plants`); nothing of ours feeds it. Dev only, `bench` package. `knowledge/showroom.md`.
- Requires JDK 21 toolchain (auto-provisioned via foojay).
- **Built on the pack's versions**: `neo_version`, `jei_version`, `jade_version` and
  `guideme_version` in `gradle.properties` are Infinity Legacy II's (read off the instance), and
  `neo_version_range` starts at `neo_version` — gate `checkTheLoaderRangeStartsWhereItWasBuilt`
  in `./gradlew build`; the README and the CHANGELOG say the same — gate
  `checkTheDocsNameTheNeoForgeItIsBuiltOn`. That the versions are the pack's is HAZARD (no gate; read the instance
  before raising one). `knowledge/integrations.md`. Since 2026-12-20 the pack Symo plays is FTB
  Continuum 2 1.2.0 (NeoForge 21.1.268, JEI 19.76.1.484, Jade 15.11.0, GuideME 21.1.22): the
  build stays on Infinity Legacy II's, the older of the two, until he says otherwise, the
  compat run's mods are Continuum 2's, and the mod is run at Continuum 2's versions with
  `-Pneo_version=21.1.268 -Pjei_version=19.76.1.484 "-Pjade_version=15.11.0+neoforge"
  -Pguideme_version=21.1.22` on a gametest run (`knowledge/pack-compat-run.md`, "FTB
  Continuum 2"). What goes into that pack beside the jar is `pack/continuum-2/`: four KubeJS
  server scripts, one config file for the pack's unifier, one data pack and their run guide. `actualgenerators.js` puts obsidian into the
  Annihilation Furnace's refusal tag and takes the Unbound Link Card's recipe out (his picks,
  `design/continuum-2-balance.md` section 7); `actualgenerators_eras.js` gives every item of
  ours one of the pack's three eras and writes three recipes again (the pad's, the Spawner
  Siphon's, the Tesla Array's; his picks "1 a, 2 a, 3a", section 9). Every item of ours is in
  exactly one of the era script's lists, and a recipe it takes out is one datagen writes:
  gate `checkThePackScriptGivesEveryItemOneEra` in `./gradlew build` (red by mutation on
  2026-12-21, each with its own message: a list line deleted, a line commented out, an id the
  mod does not register, an id in two lists, a misspelt recipe id). **That pack gets fixes only
  since 2026-12-22** (Symo: "nono this doesnt go into continuum no new stuff there only
  fixes"): its jar is built from the branch `continuum/fixes`, a fix is made on the main line
  first and brought over, and a new item of ours gets its line in
  `pack/continuum-2/not-in-this-pack.txt` in the same commit instead of an era, a unifier line or
  a gate. RETIRED that day: "a new item gets its line in one of the three lists". Gate: the
  three pack checks read that list (red for an item in neither an era list nor that file, for
  one in both, for a line that names no item of the mod). That the branch holds fixes only is
  HAZARD: a judgment step at every commit there. **The pack unifies materials with FTB
  Materials**: a recipe that takes a material by tag is rewritten to take the pack's one item,
  and what a recipe makes is swapped only for an item on its list, so an item of ours in such
  a tag that is not on the list is made by our machines and taken by nothing, our own recipes
  included (Symo, first session, 2026-12-21: "why are the dusts not changed to the ones of
  the modpack when availible??"). `config/ftbmaterials/unifier/actualgenerators.json` puts 42
  items and eight ore blocks of ours on the list, and `actualgenerators_unify.js` hides them
  and gives each a recipe into the pack's item — gate
  `checkThePacksUnifierHasEveryMaterialOfOurs` in `./gradlew build` (every item of ours in a
  tag of `pack/continuum-2/unified-tags.json` has its line with the pack's item, every key is
  an id of ours, the script's table is the file's; red by mutation on 2026-12-21: a line
  deleted, another item than the pack's, an id the mod does not register, the script's table
  a line short). **In the pack nothing of ours is a way round the pack's ladder**: an era
  tag gates carrying and storing, only what a recipe TAKES gates making, and the mod as
  shipped made steel from two iron dust in a box of bricks and every machine out of that
  steel, before the pack's first Bronze Macerator (Symo, first session, 2026-12-21: "our
  steel is way easier, the resonance crusher is also broken (in terms of gating/easy access
  earlier)"; `design/continuum-2-balance.md` section 8 had compared the steel ITEM'S era and
  called it "nothing to do"). `actualgenerators_gates.js` takes forty-nine recipes of ours out
  (steel, the Crude Blast Furnace, tungsten, silicon, every furnace recipe for a dust or an
  ore, and since 2026-12-22 the Resonance Crusher's two for diamond and emerald ore, the
  Hammer's sixteen and the Hammer's own; Symo that day: "remove diamond and emerald and set the bonus to 0, also remove hammer recepies")
  and writes seven again: the four casings each with a part of Modern
  Industrialization's ladder (Basic Machine Hull, Cupronickel Coil, Advanced and Turbo
  Machine Hull) and three with the pack's Silicon Ingot; the data pack
  `datapacks/actualgenerators_no_ores/` switches our six ores off (his picks, section 11
  there) — gate `checkThePackGatesFitTheMod` in `./gradlew build` (every recipe taken out
  is one datagen writes; every recipe written again is a shaped one of ours with the same
  count, a pattern that fits its key, every ingredient of ours kept and one the mod's does
  not take; what is hidden has its recipe out; the data pack has a `neoforge:none` file for
  every biome modifier datagen writes and no other; nothing made only out of a gated item is
  in the era script's Prehistoric list; what a recipe taken out made is still made by a
  recipe left in, is an item of the unifier file or is hidden, red by mutation on 2026-12-22,
  two: the Hammer off the hidden list, `crushing/calcite` taken out as well. The rest was
  green on its first run, so red by mutation on
  2026-12-21, ten, each with its own message: a removed id misspelt, a count changed, an
  ingredient of ours dropped, an id the mod does not register, an ore's file deleted, the
  crusher back in the Prehistoric list, a pattern letter without a key, an item hidden with
  its recipe left in, a file of another type, a rewrite that adds nothing). A new machine
  whose recipe takes no casing of ours is NOT seen by it: HAZARD, a judgment step, a new
  recipe is read against the pack's route before its era line is written. A new ore gets
  its file in the data pack in the same commit (the gate is red without it). **The
  crusher's bonus for a tuned material is 0 in that pack by one line of the SERVER'S
  config** (`tunedBonusPermille` under `[resonance_crusher]` in
  `config/actualgenerators-server.toml`; the run guide's step 6b), which no script and no
  file of `pack/continuum-2/` sets: HAZARD (no gate; a line he edits, and a comparison of
  a machine of ours with the pack's reads the config keys that multiply a recipe, not the
  recipe alone). The pack's
  silicon is Modern Industrialization's Silicon Ingot and not FTB Materials' gem (the
  pack's `silicon.js`): the unifier file, the unify script and `unified-tags.json` say the
  ingot. HAZARD: a NEW material tag is not seen (the tag list is read off the pack's
  own file by hand), and the whole-server-set run unifies nothing unless the pack's
  `config/ftbmaterials/` is copied into `run/gametest-compat/config/` first
  (`knowledge/pack-compat-run.md`). HAZARD: that the scripts WORK in the pack has
  no gate; CI runs neither them nor `-Pcompat`, and they are proved only by a
  whole-server-set run with them in (three tests red by design, all the first script's;
  the unifier file and its script have NOT been run, and neither have
  `actualgenerators_gates.js`, the data pack and the silicon line, 2026-12-21).
- Open work lives in `TODO.md`; Symo's "put on TODO" goes there, in his words, the same turn.
- Where a fact goes: open work and the in-game click list in `TODO.md`; the subsystem maps
  (what is built and how) and durable lessons (traps, postmortem stories, recipes) one file each
  in `knowledge/` with a line in `knowledge/INDEX.md`, kept current with the code; Symo's
  verbatim asks and picks per feature in `design/`; this file carries RULES, each beside the
  gametest or CI step that goes red when it is broken ("Process laws" below). Private agent
  memory (`~/.claude/projects/D--Tolle-Projekte-ActualGenerators/memory`) holds machine- or
  user-bound facts only; a lesson parked there is promoted here before the session ends.
- **Every dev-client session is a spark profile** (`client/SparkAutoProfiler`, dev only, spark
  is `localRuntime`): the render and integrated-server threads are sampled from five seconds
  after the player lands in a world until they leave it (the leaving is held until the file is
  written: spark's chat lines go through a command source that needs the player, and the first
  session lost its file to `disconnect` nulling him first), into `run/config/spark/profile-<date>.
  sparkprofile`. `python tools/sparkreport.py` reads the newest against the one before: per
  thread, self and inclusive share per mod and per method, the change in percentage points
  beside each. That table is where "it hitches" and "is it better now" are answered, before
  the pie (Symo, 2026-09-09: "compare all the values from 1 playtest to the next"). The one
  exception is the bench client: its rows are frame and tick times and the sampler stops both
  threads for every sample, so it is off there (`-Dactualgenerators.noprofile=true`) unless
  `-Pprofile` stands beside `-Pbench`.

## How a round goes

Three days of transcript (2026-09-06 to 09-09, ~40 substantive messages) were read for what cost
Symo a message. In the order it happened, most first:

- **A call made alone gets sent back whole.** Nine messages reversed something decided without
  asking: the tap as a box (he wanted a plate), "Molten Slag" (three messages to reach Corium), a
  crouch-cycle hatch gesture, sixteen 1x1 posts. The design note goes FIRST and carries every
  call -- shape, gesture, name (three options), the balance decade -- as short options in ONE
  message, then one build. Questions come BEFORE the long build, as plain text at the top of a
  short message: one asked through a tool at the end of a two-hour turn was never seen ("ask
  again i couldnt answer"). Where the mod already has the pattern (the side panel, the chassis,
  an existing window), the answer IS that pattern, not a question ("copy the exact fucking
  configuration panel we already build"). A stated direction covers every sibling: "those
  generators already need to be multiblocks" (09-05) and the tap still shipped as one block.
- **A bug report is a bug CLASS.** Text overflow was reported three times (09-04, 09-05, 09-08)
  before it had a guard: "i thought i told you to build tests for that so it never happens
  again". An in-game bug is fixed with a test that walks EVERY window / menu / machine / block
  for its class first (`assertLinesFit`, `everyMenuButtonHasItsOwnId`,
  `noWindowDrawsTwoThingsInTheSamePlace`, `everythingTheModAddsCanBeMade`,
  `everyMachineHasABalanceRow`), and the instance second.
- **Balance lands in the right decade the first time**: the ladder in
  `knowledge/energy-and-balance.md`. Four messages went into numbers he had to correct ("wtf even are those numbers",
  "thats bad, it has to be way faster").
- **Every "start mc" comes with the list of everything unverified in game since his last report**
  -- what to click and what it should look like -- unprompted; the "In game, not yet seen" section of
  `TODO.md` carries it across sessions. He had to ask ("tell me everythign that has changed since I last
  tested") and should not have to.
- **Every ask in a message gets an answer**, in his order, each done / answered / deferred with a
  reason. A five-part message lost its fourth part once: "you also didnt answer me if the tesla
  array is the last generator".
- **A candidate sheet is checked before it is sent**: tiling asserted in the script (the cable's
  seam, `generate_tesla_textures.check`), every orientation a piece is laid in, wall scale AND
  1x. Two rounds went on a sheet I called mediocre myself and one with a seam he had to point
  out; never send a sheet you would not pick from.
- **Anything per frame or per tick over a structure-sized set carries a cost line in the report**
  (positions x work per frame) and a cache when it is more than a few hundred. The max hologram
  shipped at 57k lookups a frame; "i want it performant" was a round.
- **A feature that acts on the world names its permission story in the note** (claims, spawn
  protection, adventure mode): he asked how the autobuild meets FTB Chunks; it should have been
  in the design note.
- **When a button does nothing, read the constants and the dispatch chain before instrumenting
  anything** (two hours and three client rounds on Build; "A button id belongs to ONE window").
- **"Works" is a word for after the client.** Every build report ends with "untested in game" and
  the click list; every in-game report is answered with the list of what he has not yet seen.

## Process laws

The laws this repo runs on, sized for one mod and one dev:

- **A rule ships with its gate, or it is a labelled hazard.** A rule about code goes into this
  file together with the gametest or CI step that fails when it is broken, named beside it. No
  gate buildable: write `HAZARD:` in front of it and say what would gate it. A trap written
  down is not a trap prevented: text overflow was reported three times before `assertLinesFit`
  existed, and the Build button was dead for two hours behind a rule nothing checked.
- **A bug is fixed with the test for its CLASS, seen red first.** Reintroduce the defect (or
  leave it in) and watch the new gametest fail before the fix lands; a guard that was never red
  proves nothing. The build report says where it was seen red.
- **Local green is not CI green.** Before a commit, `./gradlew build runGameTestServer` green
  here; after the push, `.github/workflows/build.yml` (build + gametests on a Linux runner from
  a clean checkout) green on that sha before anything is called done. A gametest run counts
  only with its "All N required tests passed" line: a server that dies before its first test
  exits 0, so the task checks its own log and fails without that line (`build.gradle`, the
  `doLast` of `runGameTestServer`; `knowledge/gametest-traps.md`).
- **A test that was green on its first run gets a mutation.** Break the line it is named for,
  watch it fail, restore; the report names the mutation. The water test stayed green with the
  pad made washable (`knowledge/pad-breaking-and-drops.md`). A red counts only when its message is
  the one that mutation should give: three of the twenty new tests of 2026-12-12 were red for
  their own rig (`knowledge/gametest-traps.md`, the three helper calls). HAZARD: no gate, a
  judgment step.
- **A postmortem ships as rule + gate + story, never as a private note.** The rule lands here,
  the gate in `gametest/`, the story in `knowledge/` (what happened, in Symo's words, and what
  it cost); a note in agent memory fixes nothing for the next session.
- **Wrap-up audit**: every private memory file is either `metadata.type: user` or carries a
  `metadata.local_reason:`; a flagged lesson is promoted to `knowledge/` or `design/` and the
  local file deleted. HAZARD: no gate (the audit tool lived on the PC, not in this repo).

**Standing gates** (all run by `runGameTestServer`, and by CI on every push):
`CraftingTests.everythingTheModAddsCanBeMade` (every registered item is REACHED by a walk from
what a survival player can get: the ores the overworld lays, their drops, every recipe whose
ingredients are had, a fluid once a recipe that makes it can run, its bucket with it; nothing
exempt), `CraftingTests.everyMaterialOfOursIsUsed` (every plain item of ours goes into a recipe
whose result does not turn back into it, so a block of nine is no use),
`CraftingTests.aRecipeOfOursGivesNothingOfOursBackButAWornTool` (every crafting recipe of ours
laid as a player lays it, its energy items charged: nothing of ours stays in the grid but a
tool one use older) and `aHatchCraftedIntoAnotherKeepsWhatItCarries` (every recipe that makes a
hatch out of a hatch: what comes out carries the fluid and the name), `OreTests` (every
ore in every overworld biome and no other, a vein lays its own ore in stone and deepslate, the
right pickaxe gets the lump and a lesser one nothing, lump, ore and dust smelt, nine make a
block and back, nothing of ours smelts wolframite or bauxite),
`MachineFrameworkTests.assertLinesFit` (every
window's text in every shipped language at worst-case numbers), `everyMenuButtonHasItsOwnId`,
`noWindowDrawsTwoThingsInTheSamePlace` and `everyMachineHasABalanceRow` (all in
`MachineFrameworkTests`, the last over the `[balance]` rows `EnergyBalanceTests` logs),
the `tier` reading of every `EnergyBalanceTests` row that spends (bare, what the machine paid a
tick it worked for one item of its lot is its energy tier's figure; a block that spends and
has no line in `ENERGY_TIER` is red),
`BillTests.everyMachinesBillComesDownToWhatTheGroundGives` (every machine at its largest and
fitted, walked through the recipes of ours and vanilla down to what is gathered: a thing of ours
left over that the overworld does not lay is red; its `[bill]` rows are the cost table),
`BillTests.everyCostTierCostsSeveralTimesTheOneBelow` (every machine of ours, and the Flux
Coupler, on its cost tier: at least 2.5 times the dearest of the tier below on its own ladder,
multiblocks largest and fitted, one blocks alone; a machine with no tier is red),
`PadWindowTests.everyLineOfThePadWindowFits` (every line the pad window can draw, in every
shipped language, over swept numbers, the widest names a player can type and every tab of the
real window, each inside its box),
`AnnihilationFurnaceTests.aBuildAsksPermissionForEveryBlock` and `assertLaidFromTheGround`,
`BuildInterruptionTests` (a build, a resize coming down and a resize going up, each losing its
player seven ways: it stops, says why, makes and loses no block, and the next press of the tab
finishes it),
`LogicPadTests.threeHundredPadsAndFiftyPushersStayCheap`,
`LogicPadTests.everyPickerButtonPressesItsOwnRowHoweverLongTheListsAre` (the picker's rows
past every other range, with 300 networks and 50 members),
`FrozenIdTests.everyIdAWorldKeepsIsInTheFrozenListAndStillRegistered` (every id, block
state value and config key with its type against `frozen-ids.txt`), `ForeignInventoryTests` (the pads
against what other mods put behind a face: nothing a pad carries is ever destroyed, a send is
the pad's Amount out of one deep slot too, a receiving pad takes all a send carries of items, a
fluid and energy, a push through a pad's door is held to no pad's Amount, a charge pushed through a pad is all somewhere afterwards, a filter finds its
fluid behind another tank, a pusher is promised only what the block then takes, a store that
takes none of an item is asked about it once a send, a store keeps one part-filled stack per
item whether it is sent to or pushed into, a fluid send worth less than one FE of toll pays
one, an energy send costs the injector nothing and a flat injector still carries energy,
a block that offers another store after a block update is asked again),
`PadChemicalTests` (a chemical on the pads, on stand-in tanks: a fluid's rate and price, tanks held
to a rate a call, its Filter, Keep, spread, push and window tab; an older pad's save keeps every
Filter in its slot),
`PatternPushTests` (a pattern pushed into a pad goes whole to one machine or nowhere, over two
networks, blocking per machine, two parts packed slot by slot, the spread's turn kept),
`PadLifecycleTests` (a pad that comes off drops itself and all it held, one pad per face; a
pad and a network come back from a save as they were; a pad whose chunk went and came back
sends again; running water never takes a pad; a host swapped for a block with nothing behind
it drops the pad, one that still holds things keeps it),
`PadPlacementTests` (a pad that arrives as a bare state, set first and claimed after, as data
loaded into a standing block or copied into a second one, and one cut out of the world: a pad
on the right block, the right network and its centre; a pad stands on no pad),
`PadLookTests` (what a placed pad shows: after every way a pad comes to do something else its
look is the one picked and every pad has told its clients, a pad that joins and brings a
kind tells the pads already there, a redstone signal changes no look and sends nothing, every set of channels shares the ring's sixteen pieces, and the part
textures and the six models are the ones the look tints, and the pad in a hand is a placed pad
on its first channel),
`TeslaArrayTests.aLookAtAStandingArrayWalksItsShapeNotItsBox` and
`everyRodStandsOnTheDeckAndTheShapeIsItsOwnMirrorImage` (every size of the array, not only
the ones a test builds), the `push` / `pull` reading of every per-tick row of
`EnergyBalanceTests` with `teslaArrayStormRate` (what a machine makes ARRIVES by its own
transfer pass: under 90 % of the metered figure is red, and so is a reading whose buffer sat
on its ceiling or floor) and the `edge` reading of the same rows (with the buffer held one
and a half ticks of work from its edge the machine works nine ticks in ten; a generator
stopped on a full buffer works on the tick after something drew from it, ten draws of
ten; through those ten stops and starts its own tick asks for its block to be sent to no
client; and on each of the ten ticks it works again it still says what had stopped it) with
`EnergyBalanceTests.aMachineThatStartsAndStopsEveryTickTellsNoClient` and
`aReasonThatCutWorkShortStaysSaidForASecondAndNoLonger`,
`BenchStationTests` (every station of the bench world stands up
and does its job, each at its largest size; `theShowroomRunsOnItsOwn`, the showroom's base, tap
and five plants seen working with nothing of ours feeding them, its Tesla Array never over half full
while the Surge Bank has room for a second of what it makes, and `noShowroomStationIsFedByCode`;
under `-Pcompat` `CompatTests.theShowroomsModsRunOnTheirOwn`, the mods area too, its lever
pulled, both AE2 jobs run, the pads seen sending before anything is finished and no machine
wearing a pad with nothing to do),
`ElectricBlastFurnaceTests.
formsAtEveryStopWithItsCoursesAndTheWorstCoilIsItsHeat` (every position of every stop's box:
the hologram's block, its course's block taken, the other three refused) and
`onlyTheElectricControllersTakeUpgrades` (every registered controller),
`NewMachineTests` (the Growth Chamber, the Drilling Rig and the Particle Collider: every shape
against the counts of the sheet Symo picked from, each standing at every stop and facing, every
recipe giving exactly its results, what shakes a chamber and what does not, a rig's way down, its
chunk's ores by their shares and two rigs over one chunk, the beam's climb and fall, a faster ring
at the same FE, each of the three broken mid-batch, a chamber's or a rig's fluid on its item back
in its input hatches, a rig held or loaded mid-batch, a ring made too small for its batch),
`Saves.survivesASave` on every balance row with the machine fitted and working and
`MachineFrameworkTests.everyBlockEntityOfOursComesBackFromASave` (every block entity of ours
fresh, every item hatch full: saved, sent to a player, loaded the way a chunk loads it, and
saved again the same), `SavedFieldTests` (every field of every block entity of ours, and of
what it holds, set to another value and loaded the way a chunk loads it: it comes back or is
marked `@NotSaved` with why; every block that hears redstone hears it again after a load),
`MachineFrameworkTests.noFaceOfOursHandsOutMoreThanAStackACall` (every
block of ours, its output slots past a stack, asked for everything through every face and none:
never more than the item's stack a call), `MachineFrameworkTests.everyRowOfTheUpgradePanelFits`
(the upgrade panel of every window that has one: every upgrade type at every count and every
tier, each line as written in every shipped language in its box, every row inside the panel,
the panel on the narrowest screen, the tab clear of the side panel and the bay) and
`aShiftClickFitsAnUpgradeInItsOwnSlotWhetherThePanelIsOutOrNot` (every such window, the panel
out and shut: an upgrade of every type and a tier shift-clicked go into their own slot up to
its limit and nowhere else), `MachineFrameworkTests.everyWindowTellsItsBlockWhatAShiftClickMoved`
(every window a block of ours opens, a pad's included, every slot shift-clicked out full and in
onto one: the block is told, a slot that refuses the item gets none, no item made or lost),
`MachineFrameworkTests.everySlotTakesByHandWhatItHoldsAndGivesAStackAtATime` (every slot of every
window a block of ours opens, the block fitted to hold more than a stack: every kind of click puts
in what the block takes and carries out a stack at most, no item made or lost),
`LogicPadTests.aPadHearsRedstoneAtItsOwnBlockAndNotAtTheBlockItIsOn` (a redstone block
at each of the sixty places beside a pad or the block it is on, every facing: heard beside the
pad and not beside the block it is on, and Out, In and Push each held by it), `PadWindowTests.nothingALabelDoesPutsAnUpgradeInOrTakesOneOut`,
`MachineFrameworkTests.everyMachineThatIsNotWorkingSaysWhy` (every machine of ours placed fresh:
it names the one thing it waits for, the reason has a text in every shipped language and the
text fits the status box; a machine with no line in the test's table is red),
`CrudeBlastFurnaceTests.aFurnaceThatDoesNotLightSaysWhatItWaitsFor` (eight ways a furnace stands
still on one box, each named, and nothing said while it burns) and `aChargePutIntoTheHatchByHandLightsAFurnaceThatStoodIdle`,
`MachineFrameworkTests.everyLineThatCountsHasAFormForOne` (every English line with a word after
a placeholder has a `.one` twin or says why it needs none),
`MachineFrameworkTests.everyNameOfOursStartsItsWordsWithACapital` (every block and item of ours
has an English name, and every word of it but "of", "and" and "the" starts with a capital or
a digit),
`MachineFrameworkTests.everyShippedLanguageSaysEveryLineOfTheEnglish` (every language file
beside the English: the same keys, each line with the English line's placeholders, blank
and indented as it is; German is shipped),
`PadWindowTests.theTrianglesAtTheTopShowWhatThePadDoesAfterEveryPress`,
`PadWindowTests.theGuideTabOpensAPageTheGuideHas` (the page the pad window's Guide tab names
is a file of the guide, and the tab's place is kept on every page of the window),
`LogicPadTests.aPadCanBeSetToSendEveryTickWhereAUnitATickFitsItsRate` (every tier and kind),
`LogicPadTests.inOutAndPushEachHaveTheirOwnRedstoneModeAndAFreshPadStartsWithThem`,
`LogicPadTests.twoSendersOnOneChannelEachSpreadTheirOwnWay`,
`PadPriorityTests` (under every spread the receivers of the highest priority are served
first, on the clock and through a pad's door, items, a fluid and energy; with the three
priority cases of `PatternPushTests`), `PadLabelFilterTests` (a pad that lacks its label's
filter is counted in every window of the label until it has one and takes the filter off no
other pad, whichever door the label came on by: the window, a join, a chunk load, a Config
Card pasted, flooded or in the off hand as a pad is placed, settings imported, data loaded
over a pad that stands; and a pad cut out of the world with its data is counted no more, and
once where it is pasted),
`LogicPadTests.aPassThatComesBetweenTwoSendsCostsASenderNoSend` and
`aSenderWithNothingToMoveHoldsUpNoOtherOnItsNetwork` (a sender keeps its Delay whatever else
its network does: nine sends in ten of what the Delay allows),
`MachineFrameworkTests.everyCyclingButtonGoesOnWithALeftClickAndBackWithARight` (every cycling
button of every window a block of ours opens, a pad's included: as many left clicks as it has
choices visit each once and end where they began, and every right click is one back),
`MachineFrameworkTests.aStepperIsThereOnlyWhileAPressMovesItsNumber` (every size stepper of
every controller window at both ends of its slider and in between, and every stepper of the
pad window at its floor and its ceiling: there exactly while a press moves the number),
`LogicPadTests.aPickersCrossAndLeaveAreThereOnlyWhileAPressDoesSomething`,
`PadWindowTests.aNetworksNameAndItsCountsNeverMeetInThePicker` (every row of the network
picker in every shipped language, the widest names a player can type against the largest
counts, and the empty list: each line in its box, a gap between name and count),
`PadWindowTests.everyLineOfTheFilterWindowFits` and `everyLineOfTheOverviewFits` (every line
of the filter window and of the network overview in every shipped language: ours whole in
its box in every state, a name somebody typed cut to its box, every line's box in a box of
the window), `MachineFrameworkTests.theSizeRowTheResizePopoverAndTheInjectorsButtonFitTheirWords`
(every controller's stepper letters and numbers at both ends of its slider, every line of
the resize popover for every plan at that controller's own sizes, the injector's network
button at the widest names),
`MachineFrameworkTests.everyWordAWindowPlacesIsALineInItsBox` (every machine window's title
and "Inventory", every ramp bar's percentage, every cell and letter of every side panel, the
Redstone Hatch's mode names and levels, the furnace's efficiency, the array's weather figure,
the coupler's rate up to the largest int and the words of the config card's and the
overlay's dialogs: each whole in its box, each box in a box of its window, no two cells in
one place, a dialog no larger than the smallest screen),
`LogicPadTests.anInjectorSaysWhatItPaidATickOverTheLastSecond`,
`PadLookTests.theLinesTheLinkingToolWritesStandClearOfThePlate` (every facing, one to three
lines), `MachineFrameworkTests.aWindowSaysWhyItsMachineStandsStillInOnePlace` (every machine window,
its machine standing still: no readout line in red beside the status line),
`MachineFrameworkTests.everyControllerThatMakesItemsHasATestThatBreaksItWhileItWorks` (every
controller that takes an item output hatch, found by a walk over the registry: red until a test
breaks it mid-batch) with `CrudeBlastFurnaceTests.
aFurnaceBrokenWhileItWorksGivesTheChargeBackAndNoSteel`, the `shown` reading of every
`EnergyBalanceTests` row (the FE/t a window shows against what the buffer saw on that tick,
working, and nought on every tick it stands still on a full or an empty buffer) with
`SurgeBankTests.theFigureABankShowsIsWhatPassedOnThatTick`,
`MachineFrameworkTests.everySquareButtonWearsAPictureOfWhatItIsSetTo` (every square button of
every window: a picture the menu names, inside the button, more than a dot, no two of a window
alike, another for every setting of a button that cycles; a square button box the walk did not
see is red), `CoriumTests` (Corium hits what stands in it ten times as hard as lava and again
while it stands there, burns a dropped item as lava does, spares the fireproof and a netherite
ingot, lights nothing and leaves water alone, lava beside it as the control), `FluxCrystalTests` (every Flux Crystal, found by
a walk over the registry: a battery of its own size and rate in the FE item capability, filled
to its own top and emptied by the Crystal Charger to the FE, drawn on at its own rate by the
Flux Coupler, and another kind of crystal in an output slot waited for with nothing lost;
`theCouplerShowsEveryCrystalItHolds`, every crystal in each of the coupler's three slots against
the override the game would pick off the coupler's item model, and that picture: the empty
coupler's bar, a crystal in that crystal's own colours, no two alike and none the empty one),
`RecipePageTests.everyRecipePageSaysEveryAmountAndDrawsNothingOverAnything` (every recipe of
every page of ours in the recipe viewer, at every size its strip steps through, and every page
of what a machine eats) and `everyCalculatorPageFitsInEveryState` (every multiblock's
calculator at every stop of every stepper: lines, boxes, slots, no dead button, every short
form of a rate still that rate), `MultiblockPlanTests` (the calculator against the world: Build
with exactly what a page lists, a goal's box the smallest that reaches it, the bill worked by
hand, `theShoppingListIsWhatBuildTakes`: the Build tab's list, bare ground, a wall short and a
resize) with the `plan` reading of every multiblock's `EnergyBalanceTests` row (the FE/t a page
says against what the running machine's buffer saw, bare and fitted),
`SpeedSwapTests` (every machine that takes speed upgrades, found by a walk over the registry,
moves on by no more than a tick at its new speed when they go in or come out, and a burn
fitted then bare is paid each share at its own rate), `OwnPassTests` (every machine that moves
items or fluids, found by a walk over the registry, fed out of a drawer that hands out a stack a
call and emptied by nothing but its own pass, works nine ticks in ten and a multiblock runs nine
tenths of its batch; the face machines again between two belts that take a tick's worth a
tick), `PerTickStoreTests` (every face of every machine that pushes or pulls power, found by a
walk over the registry, and an energy, item and fluid hatch each way, against a cable, belt or
pipe that takes or gives a tick's worth a tick however often it is asked: nine tenths of its
rate arrives), `HatchIntakeTests` (every controller that takes an item input hatch,
found by a walk over the registry, its hatch beside one store holding what a recipe takes and
what none does: the hatch's own pull takes one recipe's ingredients in that recipe's ratio and
nothing else, keeps a slot for an ingredient not there yet, and the controller works),
`ShellPatternTests` (the casing's old picks and the coils' glow pinned at fixed positions,
every detail tile worn about as often as its share, no coil glowing alone along any course, a
tray's details on its lowest course only), `ChemicalPlantTests` (every position of every stop
of both plants takes its block and refuses the wrong one, every recipe through the hatches
gives exactly its results with the window measured while it runs, a broken controller gives
the lot back, items to the floor and fluids to their hatches),
`MachineFrameworkTests.everyBlockOfOursThatHoldsAFluidGivesItBack` (every block of ours with a
tank, filled, broken by a pickaxe, placed back and swapped by a crouch-click: the fluid travels
on the item), the claim tests (`PhotovoreTests.eatsNothingItsPlacerMayNotBreak`,
`LogicPadTests.theCardsFloodAsksTheClaimOfEveryPadItReaches`, `HatchTierTests.
aHatchSwapTheClaimRefusesToBreakLeavesTheWallAsItWas` and `...RefusesToPlaceGivesTheOldHatchBack`;
under FTB Chunks itself `FtbChunksClaimTests`, `-Pcompat` only), `WrenchOnMachinesTests` (a wrench
on every machine of the registry: a click turns it and opens no window, a crouched one hands over
the machine and all it held; a standing controller, a claim, adventure mode);
the
run itself, twice in CI:
with the dev mods, and `-Pbare` with our jar alone (the gate of "never a hard dependency");
in `./gradlew build`, `checkJarShipsOnlyTheMod` (no class of the `bench`, `gametest` or `datagen`
package in the jar and none named by a class that is, none of datagen's cache, the gametests'
structure templates or the bench hall, the licence there, every other class and resource
the build made in it, and no class outside `compat/` naming another mod's class or a class of
`compat/` past its doors), `checkStacksAreSavedOneWay` (no stack read from a save
anywhere but `machine/OversizedStacks`), `checkPadWindowTextIsFitted` (in every file of `client/` but `Chrome`: no `drawString`,
`drawCenteredString`, `drawWordWrap` or `drawScrollingString`, no `Chrome.text`, `centred` or
`button`, no `Button.builder(Component`, and no container screen left with the game's own
labels: a window's text goes through `Chrome.drawLine`), `checkTheGuideNamesEveryItem` (every item model
named in some guide page's `item_ids`, every structure a page imports written by `runData`),
`checkTheGuidePagesParse` (every tag of every guide page read the way the GuideME of
`guideme_version` reads it: a tag it does not know, an attribute the tag does not take, a boolean
written as a string) and
`checkSaveKeysAreFrozen` (every save key against `frozen-save-keys.txt`),
`checkTheLoaderRangeStartsWhereItWasBuilt` (the jar claims no NeoForge older than the one it is
built and tested on), `checkTheDocsNameTheNeoForgeItIsBuiltOn` (the README and the newest
CHANGELOG section name that NeoForge and no other), `checkNumbersAreWrittenOneWay` (every `String.format` / `formatted` names `Locale.ROOT`, no
`%,d` outside `Numbers`), `checkNoFirstLineOfASplit` (no `.split(...).get(0)`: the
first line goes through `Chrome.firstLine`), `checkRigsFailTheirOwnTest` (no class of
`gametest/` makes an exception a gametest sequence does not catch), `checkCyclesGoBothWays` (an enum with `next()`
has `previous()`, a `cycle...` method outside `client/` takes `boolean back`, no statement of a
menu steps one way only), `checkCountsAreWrittenOneWay` (a line with a
`.one` twin is asked for only through `Counted.key`, and no `.one` key is named by hand),
`checkProseUsesNoRetiredWord` (no line of the README, the CHANGELOG, a guide page or the
English lang file uses a word the mod has retired),
`checkThePackScriptGivesEveryItemOneEra` (the era script for FTB Continuum 2: every item of
ours in exactly one of its three lists, no id the mod does not register, every recipe it takes
out one datagen writes), `checkThePacksUnifierHasEveryMaterialOfOurs` (every item of ours in a
tag FTB Continuum 2 unifies has its line in the unifier file for that pack),
`checkThePackGatesFitTheMod` (the gates script and the ores-off data pack for that pack
against the recipes and biome modifiers datagen writes, and the era script's Prehistoric
list against what the gates gate) and
`checkPayloadsFindTheirWindowThroughModNetwork`
(no payload a client sends reads `containerMenu` itself); in CI after the build, "Generated resources are
datagen's" (`runData` on the clean checkout, then nothing under `src/generated` but its
`.cache` may differ from the commit) and "Frozen lists only grow" (from `frozen_since` on, no
line of either frozen list deleted against the commit a push starts from); outside the game,
`art/mockups/generate_tesla_textures.py` `check()` (tiling), `art/mockups/
generate_ore_textures.py` `check()` and `--selftest` (seven cases, each RED),
`art/mockups/generate_shell_variants.py` `check()` (the generated models' shares and glow,
every tile it wrote, its picks against `ShellPatternTests`' positions) and `--selftest`
(fourteen cases, each RED), `art/mockups/generate_chemical_plant_textures.py` `check()` and
`--selftest` (eight cases, each RED), `art/mockups/generate_new_machine_textures.py` `check()` and
`--selftest` (fifteen cases, each RED), `art/mockups/check_texture_owners.py` (no file written by
two texture scripts or other than committed) and `--selftest` (seven cases, five mutations RED)
`art/mockups/generate_icon_candidates.py --selftest` (thirteen cases: a flat icon, the pad in a
slot, the coupler's two pictures against his picks as first drawn; the bad ones each refused)
and `tools/sparkreport.py --selftest`. A new class of bug adds its walker to this list.

**HAZARD** (rules below with no gate today, and the cheapest one each):

- *Balance numbers live in server config, never hardcoded*: none; a scan of `generator/`,
  `processing/` and `machine/` for numeric literals fed into FE arithmetic would be the shape.
- *A machine that makes things draws on an energy tier*: half a gate since 2026-12-18. The
  `tier` reading asks every row of `EnergyBalanceTests` read with `Expect.SPENDS`; a machine
  whose row is written by hand and not through `measure` is not asked. A walk over the
  registry that knows which machines pay for their work would be the rest.
- *Multiplayer-safe, no client-only state in game logic*: half a gate, since the gametest
  server loads no client classes and logic that touches one crashes it; a client-side FIELD read
  on the server is not caught.
- *Event-driven over polling, nothing per frame or per tick over a structure-sized set*: gated
  only where a `[perf]` row exists (the pads, the array's look); every other path is the cost
  line in the report.
- *Tooltips are one line of fact and one line of hint, upgrade tooltips numbers only*: none; a
  walk over every item's tooltip lines would be the shape.
- *Never copy another mod's textures*: not gateable; the mockup pipeline is the mitigation.
- *The pads work against the pack's real mods*: `CompatTests`, `FtbChunksClaimTests` (the
  claims under FTB Chunks itself), `MekanismChemicalTests` (Mekanism's tanks, tube and infuser at
  the pads), `ForeignStructureTests` (a pattern of an item and a fluid into the mixers, refineries
  and reactors of Immersive Engineering, Oritech and Advanced Rocketry, and NuclearCraft's ports),
  `ModernIndustrializationTests` (AE2 patterns of items and
  fluids into its multiblocks and its Chemical Reactor) and `BuildersToolTests` (a wall of pads laid by the pack's
  Construction Stick and Building Gadget, and walls moved by its Cut and Paste Gadget) and
  `WrenchTests` (the Wrench on other mods' blocks, their wrenches on our hatches and machines) run only with `-Pcompat`, by hand, before a release and after
  a change to `logistics/`; CI does not run them. A CI job with `-Pcompat` would be the gate (it
  downloads the pack's jars from Modrinth and CurseForge on every run).
- *A save key keeps its type*: none; `frozen-save-keys.txt` holds names, and a key read as an
  int after it was written as a long loads as 0. An enum saved by its ordinal (a pad's spread and
  its three redstone modes, a machine's redstone mode) reads as another value once the enum is
  reordered. A data component whose codec is a bare type
  (no field names) is frozen by its id alone. A save of every block entity read back with the
  old jar would be the gate.
- *A changed wire form raises the protocol version* (`ModNetwork`, `registrar("3")`): a stream
  codec of an item component or a payload, or a window's container data, read by a client with
  the older jar is garbage in the middle of play; with the version raised NeoForge refuses that
  client at the door and names the mod. None; a list of the wire forms frozen like the save keys
  would be the gate (`knowledge/pads-chemicals.md`).
- *A button range over a fixed set stays narrower than the gap to the next id*: none; the
  walker `everyMenuButtonHasItsOwnId` sees the bases only. A range constant that names its
  width, read by that walker, would be the gate (`knowledge/windows-and-ui.md`).
- *A server-config key whose meaning or unit changes after 0.1.0 gets a new name*: half a gate.
  An existing toml keeps every value it can read, so the old number is read with the new meaning
  (`maxRangeUpgrades` 4, 2026-12-12, `knowledge/stale-server-config.md`). Since 2026-12-12 every
  key's NAME and TYPE is a line of `frozen-ids.txt` (`FrozenIdTests`), so a key renamed, retyped
  or dropped is red and, after the freeze, a deleted line; a new meaning under the same name and
  type is not seen. A line carrying the key's unit, read off a unit field beside every define,
  would be the rest.
- *A compat rig breaks a block whose mod ticks it after its chunk is gone* (Ender IO's
  capacitor bank; `CompatTests.OUTLIVES_ITS_CHUNK`, `nothingOutlivesItsBatch`): none; the
  crash it avoids is a race in the other mod and showed in one run of four
  (`knowledge/pack-compat-run.md`).
- *The client keeps what it worked out while the thing it describes stands*: none. The
  hologram's shell cache keeps the entries of the previews still shown
  (`MultiblockPreviewRenderer`, `SHELLS.keySet().retainAll`), and the casing models bake each
  (face, cell, sprite) quad once (`ConnectedCasingModel.Cell`). Both were found by reading
  (`knowledge/review-2026-12-12.md`), and whether a change helped is read off a spark profile; a
  client gametest would be the gate.
- *A model's `getModelData` reads no block more than two from its own*: Sodium builds chunks
  from a slice that holds no more, so a farther read is air in the pack and the real block in
  a dev client (`knowledge/integrations.md`). None; the model is client-only. A read of
  `ShellPattern`'s level helpers through a recording `BlockGetter` in a gametest would gate
  the shared half.
- *A press that starts a build, and the resize popover coming up, switch the hologram on*
  (`MultiblockPreviewRow`): none. What is in the way is marked red only on a hologram that is
  shown, and the message says "marked red" (Symo, 2026-12-15: "why do i not see the blocks i
  need to excavate for the autobuild when i press the button?"). The screen is client code no
  gametest loads; a client gametest would be the gate. The same goes for the popover being
  REMEMBERED: which controllers have it up is kept for the session beside the hologram's
  switch (`MultiblockPreview.isResizing`), so a window shut and opened again shows the popover
  and its Cancel, and asks for the plan again (Symo, 2026-12-18: "the outline only disappears
  after repoening the menu and pressing cancel, the resize menu should remember that it was
  open").
- *A client draws a pad the way it was told*: half a gate. What the server works out and
  that it tells it is `PadLookTests`; the block colour handler (`ModClientEvents.onBlockColors`),
  the re-mesh when a told look changed (`LogicPadBlockEntity.loadAdditional`) and the Linking
  Tool's triangles (`LinkOverlayRenderer.arrows`) are client code no gametest loads. Where the
  tool's lines stand is `PadLookTests.theLinesTheLinkingToolWritesStandClearOfThePlate`; that
  the renderer draws them there, and the plate behind them, is client code too. Every plate
  of the overlay is drawn in a pass of its own before any word or triangle
  (`LinkOverlayRenderer.draw`): the game sorts a text batch by distance when it is drawn, and
  through walls, where nothing tests depth, a plate nearer the eye than another line's words
  went over them (Symo, 2026-12-18: "the text/ I/O-icons has a darker color/frontshadow when
  the mouse is left/right of the text"; the cause is read off the game's source, not seen). A
  client gametest would be the gate (`knowledge/pad-look.md`).
- *The upgrade tab opens the panel, and the panel draws the menu's rows*: half a gate. Where
  everything stands, what every row says and what a shift-click does are
  `everyRowOfTheUpgradePanelFits` and `aShiftClickFitsAnUpgradeInItsOwnSlotWhetherThePanelIsOutOrNot`;
  the click on the tab, the drawing, the state kept for the session (`MachineScreen.
  upgradesRemembered`), `hasClickedOutside` over the panel (a click on its background with a
  stack on the cursor must not throw the stack) and the full text of a cut line under the
  cursor are client code no gametest loads. A client gametest would be the gate
  (`design/upgrade-panel.md`).
- *A right click on a cycling button sends the back id*: half a gate. What the menu does with
  the two ids is `everyCyclingButtonGoesOnWithALeftClickAndBackWithARight`; that the SCREEN
  sends the back id on a right click is client code no gametest loads. A client gametest would
  be the gate.
- *A screen draws a control only where the menu says a press does something*: half a gate.
  What the menu says is `aStepperIsThereOnlyWhileAPressMovesItsNumber` and
  `aPickersCrossAndLeaveAreThereOnlyWhileAPressDoesSomething`; that the SCREEN asks before it
  draws is client code no gametest loads, and three predicates live in screens and have no
  gate at all (`FilterScreen.canReset` and `canMatch`, `TeslaArrayScreen`'s seed button). A
  client gametest would be the gate.
- *A screen draws the picture the menu names on a square button*: half a gate. Which picture
  a button wears is `everySquareButtonWearsAPictureOfWhatItIsSetTo`; that the SCREEN draws
  that one (`Chrome.iconButton`) is client code no gametest loads. A client gametest would
  be the gate.
- *The client hands the coupler's item model the crystal it shows*: half a gate. The value a
  coupler hands over and the picture the model picks for it are
  `FluxCrystalTests.theCouplerShowsEveryCrystalItHolds`; that the property is registered
  (`ModClientEvents`, `ItemProperties.register`) is client code no gametest loads. A client
  gametest would be the gate.
- *A screen draws the menu's line in the menu's box*: half a gate. That every word is a
  line that fits its box is the text walkers, and that no file of `client/` draws a string any
  other way is `checkPadWindowTextIsFitted`; that the screen draws THAT line at THAT box (and
  a side panel cell where `WindowText` says it is) is client code no gametest loads. A
  tooltip is not a line in a box at all, and the Linking Tool's lines in the world
  (`LinkOverlayRenderer`, `drawInBatch`) are placed by `PadOverlayLayout`. A client gametest
  would be the gate. (The list of screens that still placed their own text, which stood here
  until 2026-12-18, is gone: they are gated, the rule under "Text is drawn in a BOX".)
- *The recipe viewer shows the page as it was laid out*: half a gate. What stands on a page,
  where, and what a press does to it are `RecipePageTests`; the categories (`compat/jei/`), the
  drawing (`PageDrawing`), the box in 3D (`BoxPicture`), a click on a window's arrow, the "+"
  on a crushing page and the Goal's window (`RateScreen`) are client code no gametest loads. A
  client gametest would be the gate (`knowledge/recipe-viewer.md`).
- *The pad window's Guide tab opens the guide and the window is still there after*: half a
  gate. That its page is a page and its place is kept is `theGuideTabOpensAPageTheGuideHas`;
  that the tab is drawn only where GuideME is loaded, that the click opens the page and that
  shutting the guide comes back to the pad window (GuideME's `returnToOnClose`, read off
  21.1.17) are client code no gametest loads. A client gametest would be the gate.
- *The Crude Blast Furnace stokes before it takes the lot*, so a fuel that is also an
  ingredient is not counted twice: no test, since no shipped recipe takes a fuel. A gametest with
  a recipe that does would be the gate.

## Hard rules

Each rule stands beside the gate that goes red when it is broken, or is listed under HAZARD
above. The story behind a rule and the map of the code it guards are in `knowledge/`.

- **Datagen everything**: models, blockstates, recipes, tags, loot tables, lang via DataProviders.
  Handwritten JSON only where datagen can't reach (textures, custom model geometry).
  Never hand-edit `src/generated/resources`. After adding content: run `runData` — gate: the
  CI step "Generated resources are datagen's" (it left the HAZARD list on 2026-12-09, when
  432aef3's Jade coil line turned out to be a raw key; `knowledge/datagen-drift.md`).
- **Energy = Forge Energy (FE)** via NeoForge `Capabilities.EnergyStorage`. No custom energy type.
- **Balance numbers in server config**, never hardcoded: FE/t outputs, capacities, transfer rates, machine speeds.
- **Energy amounts are `long`, rates stay `int`**: buffers, stored charge and crystal capacity
  count in longs, FE/t and transfer rates stay ints. The FE capability view clamps to
  `Integer.MAX_VALUE` and reads the FRACTION past two billion (`MachineEnergyStorage.
  getEnergyStored`); Jade gets the longs (`compat/jade/MachineEnergyView`); a long travels the
  menu as four 16-bit slices. `knowledge/energy-and-balance.md`.
- **A stack goes into a save and back out through `machine/OversizedStacks`, never
  `ItemStack.save`/`parse`**: vanilla's codec throws on a count over 99, the update packet is
  built from the same save, and a load that throws drops the block entity without a crash
  (the Electric Blast Furnace's 1,575-steel lot, 2026-12-09) — gates `Saves.survivesASave` on
  every balance row, `everyBlockEntityOfOursComesBackFromASave`, `checkStacksAreSavedOneWay`.
  `knowledge/oversized-stacks-in-saves.md`.
- **A field that changes what a block does comes back from a save, or says why not**: every
  non-static field of every block entity of ours, and of what it holds, is written by the save
  and read by the load, or carries `@NotSaved("why")` (`machine/NotSaved`: a clock or cache the
  first tick sets again, a figure the load works out). What a block reads off the world is read
  again after a load, never only on a neighbour change (`MachineBlockEntity.powerUnread`, the
  pad's block tick from `onLoad`). A save compare sees only what a save writes: the crusher
  started its crush again on every load, every machine and pad was deaf to a lever held on
  through a load, the Tesla Array took that lever for a new edge and seeded, a siphon took a
  whole spawner (2026-12-13) — gates `SavedFieldTests.
  everyFieldOfABlockEntityComesBackFromASaveOrSaysWhyNot` (red for an unmarked field that comes
  back on no block, and for a mark on one that comes back), `SavedFieldTests.
  everyBlockThatHearsRedstoneHearsItAgainAfterALoad`, `ResonanceCrusherTests.
  anOperationKeepsItsProgressThroughAReload`. `knowledge/saved-fields.md`.
- **A block's fluid leaves on its item** (`ModDataComponents.FLUIDS`, written by
  `HatchBlockEntity.collectImplicitComponents` and `MachineBlock.getDrops` from
  `MachineBlockEntity.fluidsLeavingWithTheBlock`; placing the item fills the block again, and a
  hatch crafted into another keeps it, `recipe/HatchRecipe`): a fluid has no floor to land on. A
  pickaxe, a crouch-click swap and a Resize all gave a full hatch back empty, a plant controller
  broken mid-lot voided what its input hatches had no room for, and every hatch recipe made a
  fresh hatch — gates `MachineFrameworkTests.everyBlockOfOursThatHoldsAFluidGivesItBack`,
  `ChemicalPlantTests.aLotsFluidWithNowhereToGoLeavesOnTheControllerBrokenByHand` / `...ByTheWorld`
  and `CraftingTests.aHatchCraftedIntoAnotherKeepsWhatItCarries`.
  `knowledge/review-2026-12-12.md`.
- **What a client sends is checked as if it were a click**: every payload a client sends finds
  its window through `ModNetwork.openWindow` (the id, `stillValid`, no spectator), never by reading
  `containerMenu` itself, and a window acting on a network asks the network as it is NOW
  (`NetworkPickerMenu.mayChange`) — gates `checkPayloadsFindTheirWindowThroughModNetwork`,
  `LogicPadTests.aPickerLeftOpenByAGuestTakenOffTheNetworkChangesNothing`. What a payload carries
  is made into something the save can write on the way in (`FilterContents.Entry.asSentByAClient`)
  — gate `FilterTests.anEntryAClientSendsIsOneTheSaveCanWrite`.
- **Anything that changes the world for a player asks the claim AS that player**: the break event
  through `CommonHooks.fireBlockBreak`, the place event through `EventHooks.onBlockPlace`, and
  `mayInteract`. The Photovore eats as its placer (`KEY_PLACER`, a fake player standing in for the placer), the config
  card's flood asks for every pad it reaches (`ConfigCardItem.mayTouch`), and a hatch swap is a
  break and then a place — gates `PhotovoreTests.eatsNothingItsPlacerMayNotBreak`,
  `LogicPadTests.theCardsFloodAsksTheClaimOfEveryPadItReaches`, `HatchTierTests.
  aHatchSwapTheClaimRefusesToBreakLeavesTheWallAsItWas`, `...RefusesToPlaceGivesTheOldHatchBack`,
  and among FTB Chunks itself (`-Pcompat` only) `FtbChunksClaimTests`: a stranger's card, Photovore
  and Build change nothing in a claim, the owner's do. The test players there are exactly
  `ServerPlayer` (Architectury counts any subclass as a fake player); `knowledge/pack-compat-run.md`.
- **A number a player reads is written in `Locale.ROOT`**, and grouped digits go through
  `Numbers.grouped` (a German client wrote 1,000 FE as "1.000") — gate
  `checkNumbersAreWrittenOneWay`. That one way is the English one in German text too, and
  his pick of 2026-12-21 is the other ("German way: 1.000": a dot between thousands and a
  decimal comma in German text). HAZARD: picked and not built, open in `TODO.md`; the rule is
  rewritten with its gate when `Numbers` writes by the reader's language. **The first line of a split goes through `Chrome.firstLine`**
  (an empty text splits into no lines; an empty item name crashed the filter window on every
  open) — gate `checkNoFirstLineOfASplit`. **A line that counts has a form for one**: the
  key with `.one` after it, the same placeholders, picked by `Counted.key(key, count)` and
  nowhere else (the Tesla Array read "3048 coil"; Symo, 2026-12-16: "i cant have garbled
  english") — gates `MachineFrameworkTests.everyLineThatCountsHasAFormForOne` (red for a line
  with a word after a placeholder and no twin, unless the test's list says what the placeholder
  is) and `checkCountsAreWrittenOneWay`.
- **Every shipped language says every line of the English, and takes what it takes**: the mod
  ships English and German (Symo's pick of 2026-12-20, "English + German";
  `datagen/ModGermanLanguageProvider`, written by `runData` as `de_de.json`). A language file
  has exactly the English's keys, each line with the English line's placeholders, blank where
  it is blank and indented as it is, and every line a window places fits its box in it too
  (the text walkers read every file of the lang folder). A text is changed in both providers
  in the same commit. The German words are the agent's, Symo's to change — gates
  `MachineFrameworkTests.everyShippedLanguageSaysEveryLineOfTheEnglish` (red by mutation on
  2026-12-21, a line deleted and a `%s` dropped: "2 lines of a shipped language are not the
  English's: de_de gui.actualgenerators.meal takes [] and the English takes [%s]; de_de has
  no line for item.actualgenerators.wrench") and the text walkers, ten of which were red on
  the first run with German in. That the German MEANS what the English says is HAZARD: a
  judgment step; the retired-word check, the `.one` walker and the capitals walker read
  English only. `knowledge/second-language.md`.
- **One word for one thing, and a name starts every word with a capital**: what the window
  calls a thing is what the guide, the README and the tooltips call it (the filter's marks are
  IN, OUT, Allow and Block; a lot is a Batch; a thing is used "crouched", never "crouch-used").
  Thirty-six hatches read "Diamond Energy input Hatch" out of a helper that lower-cased the
  direction (Symo, 2026-12-15: "you will have to check for the whole mod, that the naming and
  references are consistent") — gate for the names
  `MachineFrameworkTests.everyNameOfOursStartsItsWordsWithACapital`; for the words, gate
  `checkProseUsesNoRetiredWord` in `./gradlew build` (the README, the CHANGELOG, every guide
  page and the English lang file against the list of retired words in `build.gradle`: "lot"
  as a noun, "crouch-use", Logic Port, Machine Frame, Molten Slag, Field Projector; red on
  2026-12-18 for thirteen lines of the README and the guide, a day after the review of the
  wording was marked done). A word retired from now on gets its line in that list the same
  day. A stale FACT under words still in use is not seen by it (the README said a label
  carries its upgrades two days after he had that removed): HAZARD, a judgment step, the
  README and the guide are read against a change that retires a behaviour.
  `knowledge/prose-drift.md`.
- **A machine that is not working says why** (`machine/Halt`, set through
  `MachineBlockEntity.stop(why)` at every `return false` of a `tickWork`; a controller asks
  `whyNothingMatches`, `whyNoRoom`, `whyFull`, `whyUnpaid`): one reason, the one a player acts
  on first, synced as `MachineMenu.DATA_HALT` and drawn by the framework in
  `MachineLayout.STATUS` of every machine window and by Jade; never a text a screen makes up.
  The Crude Blast Furnace said "No fire" for no charge, no fuel, no output hatch and a full one
  alike (Symo, 2026-12-15: "we need clear errors saying why nothing is happening") — gates
  `MachineFrameworkTests.everyMachineThatIsNotWorkingSaysWhy` (a new machine gets its line in
  that test's table, a new reason its text) and
  `CrudeBlastFurnaceTests.aFurnaceThatDoesNotLightSaysWhatItWaitsFor`. A hatch tells its
  controller when a hand changed it — gate
  `aChargePutIntoTheHatchByHandLightsAFurnaceThatStoodIdle`. **And a window says it in ONE
  place**: while the status line gives a reason, no readout line of that window says it again
  in red (a line that is a plain figure stays: "Heat 0%", "Pocket 0%"). The Crude Blast Furnace
  with coal and no charge said "No fire" beside "Nothing to work on", and seven windows gave
  their reason twice (Symo, 2026-12-18: "with only coal it says in the UI both No fire and
  Nothing to work on at the bottom") — gate
  `MachineFrameworkTests.aWindowSaysWhyItsMachineStandsStillInOnePlace`.
  `knowledge/why-a-machine-stands-still.md`.
- **A machine that starts or stops tells no client**: `MachineBlockEntity.serverTick` sets
  `working` and marks the chunk for saving (`setChanged`, which a comparator hears), never
  `syncToClients`. Nothing a client draws reads `working`, and a consumer fed less than it
  draws or a generator on a full buffer starts and stops every other tick: each start and stop
  sent the block and its whole save, 768 bytes for a fitted crusher, to every client near it
  (Symo, 2026-12-17: "what if they switch from 1 tick to the next between status messages?")
  — gates: the "sent to its clients" figure of the `edge` reading of every per-tick
  `EnergyBalanceTests` row (ten stops and starts; the machine's own tick asking its chunk to
  send its block on any of the reading's 51 ticks is red, read by `gametest/Told.queued`,
  which proves itself against a `sendBlockUpdated` by hand) and
  `EnergyBalanceTests.aMachineThatStartsAndStopsEveryTickTellsNoClient`.
  `knowledge/why-a-machine-stands-still.md`.
- **A reason that cut work short stays said for a second**: `MachineBlockEntity.halt()` is
  what the machine SAYS, and the window (`MachineMenu.DATA_HALT`) and Jade read nothing else.
  A stop that follows a working tick (the working-to-stopped edge in `serverTick`) keeps its
  reason, and for `HALT_HOLD_TICKS` (20) after it a machine that works again still says it; a
  later stop's reason takes its place, and a machine that stood still says nothing the moment
  it works, so what a player puts right shows at once. A game time compared on a read: never a
  ticker, never saved, nothing sent. A machine fed less than it draws works one tick and is
  starved the next, and its red line and Jade's blinked up to ten times a second (Symo's pick,
  2026-12-18: "(a) Hold one second") — gates: the last figure of the `edge` reading of every
  per-tick `EnergyBalanceTests` row (still saying what stopped it on fewer than all ten of the
  ticks it worked again is red) and
  `EnergyBalanceTests.aReasonThatCutWorkShortStaysSaidForASecondAndNoLonger` (said through
  the hold and not a tick past it, the later of two reasons, nothing after a long stop).
  `knowledge/why-a-machine-stands-still.md`.
- **The FE/t a window shows is what happened on that tick, never what would**: every FE a
  machine makes or spends for its work goes through `MachineBlockEntity.make` / `spend` (`pay`
  spends), which count it in a `machine/EnergyMeter` (never saved, never a ticker), and
  `displayedEnergyRate()` is what the meter counted on the last tick the machine ticked
  (`EnergyMeter.at`, `MachineBlockEntity.shownTick`), worked out when a window or Jade asks and
  sent to nobody else; no machine overrides it but the Surge Bank and the hatches, which show
  what passed. A generator on a full buffer showed its rating, a consumer on an empty one its
  price, and a fully fitted Crystal Charger the charge its crystal still lacked (Symo,
  2026-12-18: "why does it show - 300,000,000 FE/T for a lithium crystal?"; "it isnt instantly
  0 when the buffer is full and it moves/uses/generated nothing"). RETIRED 2026-12-19: the
  mean over the last twenty ticks, the agent's call (Symo: "FE/t number should be per tick like
  every other mod does it i think not per second aggregated only sent when the client needs it
  ofc"). What follows from a tick's figure: a machine fed less than it draws shows its rate and
  nought in turn, and a maker paid in lumps shows the lump on its tick. The Surge Bank shows
  what passed its faces on the tick; its own leak is kept out of the figure (the agent's call,
  his to change). The Energy Injector's figure stays the mean of twenty ticks, his ask of
  2026-12-17 — gates: the `shown` reading of every `EnergyBalanceTests` row (within a tenth of
  what the buffer saw on that tick while it works; a figure on any tick it stands still on a
  full or an empty buffer is red) and `SurgeBankTests.theFigureABankShowsIsWhatPassedOnThatTick`.
  `knowledge/energy-and-balance.md`.
- **A controller broken while it works gives back what it took, never what it would have
  made**: the Crude Blast Furnace keeps the batch's charge (`KEY_CHARGE`, through
  `OversizedStacks`) until the batch is delivered and spills that; the fuel burnt stays burnt.
  It spilled the finished steel the moment a batch started (Symo, 2026-12-18: "breaking a
  multiblock while its working drops the finished output, this could be abused, it should drop
  the inputs") — gates `CrudeBlastFurnaceTests.
  aFurnaceBrokenWhileItWorksGivesTheChargeBackAndNoSteel` and the walker `MachineFrameworkTests.
  everyControllerThatMakesItemsHasATestThatBreaksItWhileItWorks` (a controller that takes an
  item output hatch and has no line in its table is red; the Electric Blast Furnace's and the
  plants' lines are their `aLotWaitsWithoutPowerAndABreakGivesTheChargeBack`).
- **A recipe page of ours is laid out by `recipe/RecipePage`**, which names no class of the
  recipe viewer: every slot with its amount beside it in a box it fits, nothing over anything,
  the page the size the viewer is told; the JEI categories only draw what it lays (`compat/jei/
  PageCategory`). It looks like the machine's window (Symo's pick of 2026-12-22, "A: our
  window"): gauges, an energy bar, the arrow at the recipe's own time, a strip that steps
  through a multiblock's sizes. The plants' two results stood on one another and no page said
  an amount — gate `RecipePageTests.everyRecipePageSaysEveryAmountAndDrawsNothingOverAnything`.
- **A figure of a multiblock on a recipe page or in the calculator is asked of the machine**
  (`machine/multiblock/MultiblockPlan`: a controller that stands in no world), never worked out
  a second time: its blocks through `wantedAt`, its batch, ticks and FE through the methods
  the machine runs on. A new controller gets its branch in `MultiblockPlan.figures` and
  `choices`, and its row in `EnergyBalanceTests` hands the plan in. What a box is made of goes
  through the world's own crafting recipes (`recipe/RawBill`), and a controller a pack took the
  recipe out of has no page — gates `MultiblockPlanTests` (its walker finds every controller
  of the registry), the `plan` reading of `EnergyBalanceTests` and
  `RecipePageTests.everyCalculatorPageFitsInEveryState`; the viewer's half is a HAZARD above.
  **What a machine makes a minute is the one thing it makes, not all of it**: a Drilling Rig brings up
  four ores in turn and the page gave it all of them as the one picked, 1.5 to 10 times too much
  (`Choice.share`, `ChunkOres.bestShare`) — gate `MultiblockPlanTests.
  aRigIsReckonedAtWhatItsBestChunkBringsUp`. A recipe is shown only on a furnace that can be had
  and runs it (`RecipePage.hasAPage`) — gate `RecipePageTests.
  aFurnaceRecipeIsShownOnlyOnAFurnaceThatRunsIt`. A list the page cuts says how many it leaves out
  — gate `RecipePageTests.aBillLongerThanThePageSaysHowManyItLeavesOut`.
  **A shorter way to write a number is still that number**: 810 mB was written "1B" where
  "810 mB" did not fit, and the text walkers were green — gate: the "a number" reading of
  `everyCalculatorPageFitsInEveryState` (every form a rate can take, read back, is the rate
  to a tenth). `knowledge/recipe-viewer.md`.
- **An operation's size is fixed when it starts**: a machine that sizes its batch again each
  tick finishes at the last tick's size for what the smaller ones paid (the crusher's `KEY_LOT`)
  — gate `ResonanceCrusherTests.anOperationCrushesTheBatchItStartedWith`. **A lot is sized by
  what the hatches can hand over for every ingredient AT ONCE** (`MultiblockRecipeInput.
  handsOver`; overlapping tags counted the same items twice) — gate `CrudeBlastFurnaceTests.
  aLotIsSizedByWhatTheHatchesCanHandOverNotByEachIngredientAlone`. **A machine runs only recipes
  it has a door for every result of** (`BlastSmeltingRecipe.itemsOnly` in the furnaces' `runs`)
  — gate `aFurnaceRunsNoRecipeWithAFluidItHasNoHatchFor`. **A machine waiting for room waits
  asleep** — gate `aFinishedLotWaitsForRoomAsleep`. **An operation's progress is a SHARE of the
  whole, never a count of ticks** (`MachineBlockEntity.WHOLE_OPERATION`; a tick adds `tickOf(base)`
  at the speed it runs now and pays that tick's rate; a lot marked done is `WHOLE_OPERATION`, never
  1): a count of ticks against a length worked out again from the new speed turned a book half
  burnt fitted into a 5 % burn when the speed came out, and it made 1,402,972 FE where its shares
  at their own rates make 986,722 — gates `SpeedSwapTests` (a swap in and out on every machine
  that takes speed, the walker `everyMachineThatTakesSpeedHasASpeedSwapTest` red for one that
  has no such test, and `aBurnFinishedBareAfterAFittedStartIsPaidEachShareAtItsRate`).
- **A walk over a structure on a press comes out of the controller's budget**
  (`MultiblockControllerBlockEntity.WALKS_AT_ONCE` 8, one back every `TICKS_PER_WALK` 5); a press
  past it waits and is answered, never dropped — gate `AnnihilationFurnaceTests.
  aPressThatWalksTheBoxIsAnsweredAtTheControllersPace`. A multiblock's largest size is never under
  its smallest whatever the config says (`maxSize` is final, `max(minSize, longestSize)`).
- **An item input hatch's own pull takes only what a recipe of its controller uses**
  (`machine/multiblock/HatchIntake`, which each controller builds in `buildIntake`): one
  recipe a pass, topped up to the largest whole multiple of it that the store hands over and
  the hatch holds, one empty slot kept for every ingredient nobody has brought yet. A pull
  that took anything filled every slot with the item a store listed first, and beside one
  chest of dust and blend the lot never started (Symo's pick, 2026-12-12). Pipes, pads and
  hands still put in anything — gate `HatchIntakeTests` and its walker
  `everyControllerWithAnItemInputHatchHasAnIntakeTest` (a controller taking item input hatches
  that keeps `HatchIntake.ANYTHING`, or has no test there, is red).
- **A window's slot over a block's items is a `menu/BlockSlot`, never a bare
  `SlotItemHandler`**: vanilla's shift-click shrinks and grows a slot's stack in place and calls
  `Slot.setChanged`, which a `SlotItemHandler` hands to nobody, so a partial shift-click out of
  a machine came back after a reload while the player kept it; and its merge asks `mayPlace`
  only of empty slots. `BlockSlot.setChanged` hands the stack back to the handler, and a slot
  offers no room for what it refuses — gate `everyWindowTellsItsBlockWhatAShiftClickMoved`.
  **And a hand puts in what the BLOCK takes and carries out a stack at most**: a
  `SlotItemHandler` offers the handler one stack and calls the answer the slot's size, so a hand
  put sixty-four into a slot of 1,024 and no more (Symo, 2026-12-15: "i cant put more than a
  stack into machines"; 542 of 1,787 clicks wrong in 55 windows). `BlockSlot.getMaxStackSize`
  asks the handler with what the handler says a slot holds, `remove` gives a stack, and a menu
  with block slots calls `BlockSlot.clickedPastAStack` first in `clicked` (the number key and the
  swap move a slot's whole stack whatever its size) — gate
  `everySlotTakesByHandWhatItHoldsAndGivesAStackAtATime`.
  `knowledge/shift-click-into-block-slots.md`.
- **What a world keeps by name stays registered**: every id of ours in every registry, every
  value of every block state property and every key of our two config files with its type is a
  line of `frozen-ids.txt` (a key no longer used stays defined, its comment saying so: a toml keeps
  a key the code dropped, and a key defined again under that name reads the old value), and from the day the pack
  world is made a line is never deleted — gate `FrozenIdTests.
  everyIdAWorldKeepsIsInTheFrozenListAndStillRegistered` (red for a line no longer registered
  and for an id with no line; `-Pwriteids` rewrites the list and fails). **And so does every save
  key**: a tag is written and read through a `KEY_` constant, never a literal, and every `KEY_`
  value, codec field name and `SavedData` name of ours is a line of `frozen-save-keys.txt` —
  gate `checkSaveKeysAreFrozen` in `./gradlew build` (red for a line gone, a key unlisted, a
  literal key or a key constant named otherwise; `build -Pwriteids` rewrites it and fails). From
  `frozen_since` in `gradle.properties` on, the CI step "Frozen lists only grow" refuses a commit
  that deletes a line of either list. **The lists are frozen since 2026-12-21** (Symo's pick
  of 2026-12-20, "Freeze from 2026-12-21", the day the jar goes into his FTB Continuum 2
  world): an id, a block state value, a config key or a save key is only ever ADDED, and his
  "nothing is frozen yet" of 2026-12-15 is over. `knowledge/frozen-ids.md`.
- **Everything registered must be craftable** — gate `CraftingTests.everythingTheModAddsCanBeMade`
  (a walk, not "has a recipe": an item counts once a survival player can reach it from the
  ground up, a crushing recipe only once the crusher is had, a blast-smelting one once the
  furnace, its bricks and both item hatches are, a refining or reacting one once that plant, its
  blocks and its hatches are; it follows fluids: water and lava are had, a fluid of ours once a
  recipe that makes it can run, brine once the tap is, a fluid's bucket with it; no exemptions,
  `knowledge/ores.md`, `knowledge/refinery-and-reactor.md`). **Every material of ours is used**:
  a plain item no recipe takes into something it does not come back from is red — gate
  `CraftingTests.everyMaterialOfOursIsUsed` (red on 2026-12-11 for the Circuit Board, Lithium
  Carbonate, salt, tungsten, aluminium, lead and silver; the calls that use them are
  `design/re-gating.md`). Machines are one
  `MACHINE_CASING` plus what says what they do: two flavour ingredients for the first machines,
  a furnace's or a plant's product for the later ones (the third rung's one-block machines four
  Geothermal Casings); the casing is four steel round a Refractory Bricks block, four a craft,
  steel comes out of the Crude Blast Furnace and nowhere else, and the casing, magnet and graded
  hatches are CRAFTED from that steel, never smelted (`design/progression.md`). RETIRED
  2026-12-16 on Symo's word: the Machine Frame, and with it "the frame is eight steel in a
  ring". Ingredients use
  `c:` tags wherever one exists. `knowledge/crude-blast-furnace.md`.
- **An ore is data, and everything about a metal follows from `ModOres.METALS`** — gates
  `OreTests` (above). Veins are `ModOreGeneration` records written by `runData`, one biome
  modifier an ore over `#minecraft:is_overworld`, so a pack turns one off with
  `{"type": "neoforge:none"}`; never a feature added in code. An ore drops its raw lump to
  the pickaxe its tag names; nine of a TAG make our block and our block gives nine of ours;
  wolframite (`c:.../tungsten`) and bauxite (`c:.../aluminum`) stop at the raw lump until the
  Electric Blast Furnace. Block ids are frozen since 2026-12-21. `design/ores.md`,
  `knowledge/ores.md`.
- **Tags over items**: materials (nickel, lead, …) registered under `c:` common tags;
  recipes reference tags so other mods' equivalents work. Worldgen must be datapack-disableable.
- **GameTests required** for machine/energy/logistics logic (energy transfer, routing, machine
  ticks). They test the GESTURE, not the method (`player.gameMode.useItemOn` through
  `LogicPadTests.rightClick`/`testPlayer`, never `ItemStack.useOn` or a block method: a block
  whose `useWithoutItem` opens a window returns `CONSUME`, so an item that acts on a block hooks
  `onItemUseFirst`), build the rig the way a player builds it, and share ONE server (find your
  own network by id, never assert a global count (a chunk's heat pocket is one: the next test's
  tap can stand over it), never SET a config value). **A rig or a walker of `gametest/` throws
  a `GameTestAssertException` and nothing else**: a sequence step catches only that, and any
  other exception inside one ends the whole server with every later result lost (a rig helper's
  `IllegalStateException` took a `-Pcompat` run down, 2026-12-16) — gate
  `checkRigsFailTheirOwnTest` in `./gradlew build`. Traps and rigs:
  `knowledge/gametest-traps.md`.
- **Every machine has a balance row** — gate `MachineFrameworkTests.everyMachineHasABalanceRow`
  over the `[balance]` rows `EnergyBalanceTests` logs (`grep -o "\[balance\].*" gametest.log |
  sort` is the whole table); the assertions are only "still makes" / "still spends", never the
  numbers. A new machine is placed on Symo's ladder BEFORE it is built, bare and fitted, in its
  design note; the ladder and the meter are in `knowledge/energy-and-balance.md`. **A machine
  that makes things draws on one of the five energy tiers** (20 / 100 / 500 / 5k / 50k FE a
  tick of one operation, bare, a multiblock per item of its lot; Symo, 2026-12-15, his
  "Smaller ladder" of `design/cost-ladder.md`), read
  through `machine/EnergyTier` from its own `energyTier` key, never a FE figure of its own
  — gate: the `tier` reading of every row of `EnergyBalanceTests` read with `Expect.SPENDS`
  (bare, what the machine paid a tick it worked, for one item of its lot, against
  `EnergyTier.perTick` of the key its line in `EnergyBalanceTests.ENERGY_TIER` names, within
  one per cent; the Electric Blast Furnace times its coils' heat over copper's; a block that
  spends and has no line is red; the Crystal Charger's line says why what it draws is no
  price). A new machine that spends gets its line there; what the reading does not see is a
  HAZARD above (`design/energy-tiers.md`, `knowledge/energy-and-balance.md`). **And every
  machine COSTS its cost tier**, five times the tier
  below (Symo, 2026-12-15, "idk maybe 5x?"): a tier's wall blocks are crafted out of the tier
  below's plus the tier's own product, and a one-block machine costs the tier whose gate opens
  it — gate `BillTests.everyCostTierCostsSeveralTimesTheOneBelow`; a new machine gets its line
  in `COST_TIER` (`design/cost-ladder.md`).
- **No diagnosis text in the pad window.** It states facts (network name and size, reach, what
  the channel carries, what the pad does on it); the `LinkProblem` list was removed at Symo's
  request and stays out. A MACHINE says why it stands still (the rule above, his ask of
  2026-12-15); the two are not the same thing. **The triangles at the top of the pad window say
  what the pad does**: one only where the role is on AND the channel carries the kind, dimmed
  while the pad is paused, decided in `LogicPadMenu.arrows` and nowhere in the screen — gate
  `PadWindowTests.theTrianglesAtTheTopShowWhatThePadDoesAfterEveryPress`.
- **A left click does the thing; a right click is only ever the bigger step, the previous mode
  or leaving**: steppers 1 / 8 (shift or right) / 64 (ctrl), every number typeable
  (`AmountExpression`; Enter sets, Esc leaves), a tooltip's last line says what a click does.
- **A cycling button goes one on with a left click and one back with a right**, in every
  window: the menu has a next id and a back id for it and steps from what the block is set to
  NOW (a client never sends the value), every enum that cycles has `next()` and `previous()`,
  and its tooltip is `Chrome.cycleTooltip` (the title with the value in use, every choice
  listed with the one in use marked, the shared hint `gui.actualgenerators.cycle.hint` where
  there are more than two). A button of two states does the same on either click (a hatch's
  face). Every one of them went forward only (Symo, 2026-12-15: "every button thats a cycle
  button needs to have different cycle directions for left/right click") — gates
  `MachineFrameworkTests.everyCyclingButtonGoesOnWithALeftClickAndBackWithARight` and
  `checkCyclesGoBothWays` in `./gradlew build`; the screen's half is a HAZARD above.
- **A control is drawn only where a press does something**, and the MENU says whether it does
  (`MultiblockControllerMenu.canStep` and `showsPreviewRow`, `LogicPadMenu.canNudge`,
  `NetworkPickerMenu.canDelete` and `canLeave`); a screen never works it out. Where a control
  that is gone carried a fact, the fact stays as a flat mark or word with its tooltip, never
  as a greyed button. A window of a standing multiblock has no size row at all: the Electric
  Blast Furnace's ramp bar stood under it (Symo, 2026-12-17: "Electric blast furnance
  overclock overlaps with the size button, also we should only show buttons when they can be
  pressed") — gates `MachineFrameworkTests.aStepperIsThereOnlyWhileAPressMovesItsNumber`,
  `LogicPadTests.aPickersCrossAndLeaveAreThereOnlyWhileAPressDoesSomething` and, for the row,
  `MachineFrameworkTests.assertWindowFits` on a controller as it stands formed (the build
  tests of the Electric Blast Furnace, the plants and the tap); the screen's half is a HAZARD
  above.
- **A square button wears a picture of what it is set to**, and the MENU names the picture
  (`menu/Icons`, `MachineMenu.icon(Box)`, `FluxCouplerMenu.icon`): the screen draws that one
  and no other (`Chrome.iconButton`), in the ink that reads on the button's colour, and a
  button that cycles wears another picture for every setting. A machine's side button and
  mode button, a controller's eye, the Tesla Array's two and the Flux Coupler's switch were
  bare squares in their colour (Symo, 2026-12-19: "also we have many UI buttons (side config,
  flux coupler UI) which have 0 icons at all and are just plain squares, we need icons"). The
  glyphs are the agent's, his to change — gate
  `MachineFrameworkTests.everySquareButtonWearsAPictureOfWhatItIsSetTo` (a square button box
  of a menu class that the walk did not see is red, so a new button is red until it wears
  one); the screen's half is a HAZARD above. `knowledge/item-and-button-pictures.md`.
- **Tooltips are one line of fact and one line of hint.** No sentences explaining the concept; the
  item tooltip and the README are where prose lives. The one exception is a cycling button's
  list of its choices (`Chrome.cycleTooltip`, the rule above).
- **Run the client and do the thing before calling it done.** Tests that assert against your own
  model of the code agree with it by construction. Nothing is "working" until it has been used in
  a running game — say "untested in game" rather than "works" when that has not happened.
  Symo drives the client. Never script keystrokes or mouse input into it (or anything else on
  this machine): synthetic input goes to whatever window has focus, and once it typed chat
  commands into the Claude Code prompt instead of Minecraft. Ask, then wait for the report.
  "Start mc" means launch `runClient` and nothing more. A standing order ("start mc after every
  full turn") holds for the session it was given in and is never carried into the next one, and
  a `run/options.txt` changed for a run is restored after the client exits.
- **Text is drawn in a BOX, and the box is the menu's** (`MachineMenu.textLines()`,
  `readoutBox`, `belowSlots`) — gate `MachineFrameworkTests.assertLinesFit`: every line of every
  window in EVERY shipped language at worst-case numbers. A `drawString` at a hardcoded x is text
  no test can see. The screen shrinks a line to three quarters, then cuts it with an ellipsis;
  shorten the string, never widen the box. The pad window's lines are `menu/PadWindowText`
  `Line`s, each with its box and its shorter forms, drawn only through `Chrome.drawLine` — gates
  `PadWindowTests.everyLineOfThePadWindowFits` and `checkPadWindowTextIsFitted`. The network
  picker's rows are `menu/PickerWindowText` lines the same way: a name and its counts are two
  lines with `GAP` between them, the counts give way to their short form and then the name is
  cut, never one over the other (Symo, 2026-12-17: "in the network screen the names overlap
  with the amount of pads") — gates `PadWindowTests.
  aNetworksNameAndItsCountsNeverMeetInThePicker` and `checkPadWindowTextIsFitted`.
  The filter window (`menu/FilterWindowText`), the network overview
  (`menu/OverviewWindowText`), the size row and its resize popover
  (`MultiblockControllerMenu.stepperLines`, `popoverLines`) and the injector's network button
  (`EnergyInjectorMenu.networkLine`) are lines the same way, and a line that can be too long
  for its box has a shorter form before the drawer cuts it: the overview never showed its
  centre's coordinates, the filter's tag hint was 313 pixels on a row of 160, a channel
  carrying three kinds lost its counts and an injector's row its "FE" (found 2026-12-17 by
  moving them, nobody had reported one) — gates `PadWindowTests.
  everyLineOfTheFilterWindowFits`, `everyLineOfTheOverviewFits`, `MachineFrameworkTests.
  theSizeRowTheResizePopoverAndTheInjectorsButtonFitTheirWords` and
  `checkPadWindowTextIsFitted`. What a window says outside its readouts is a line too: its
  title and "Inventory" (`menu/WindowText`, drawn by `MachineScreen.renderLabels`, never the
  game's own labels), the ramp bar's percentage, the side panel's cells and their letters,
  the Redstone Hatch's rows, the furnace's efficiency, the array's weather figure, the
  coupler's rate, and the words of the config card's question and the overlay's options
  (`menu/DialogText`). Moving them found the card's second button at 257 pixels on room for
  216 (the game scrolled it) and the coupler's rate squeezed from 100,000 FE/t up
  (2026-12-18; nobody had reported either) — gates `MachineFrameworkTests.
  everyWordAWindowPlacesIsALineInItsBox` and `checkPadWindowTextIsFitted`, which reads every
  file of `client/` but `Chrome`. A dialog that stands alone on the screen may grow to its
  words while it stays under the smallest screen (`DialogText.APPLY_WIDTH` 264 of 320: the
  guide and the README quote that button); a window's box never grows.
  `knowledge/windows-and-ui.md`.
- **A button id belongs to ONE window in the chain** — gate `everyMenuButtonHasItsOwnId`
  (reflects every `BUTTON_*` of every menu class). A concrete window numbers its own from
  `SUBCLASS_BUTTON_START` (600); only the chassis buttons in `MachineMenu` may be reused, and
  deliberately. **A range over a list the world grows** (networks, members) starts at a multiple
  of `NetworkPickerMenu.LIST_ROOM` and its dispatch reads only rows under it: the picker's bases
  were a few dozen apart and the eye on row 64 deleted row 0 — gate
  `LogicPadTests.everyPickerButtonPressesItsOwnRowHoweverLongTheListsAre`.
- **A tab in the BAY reserves its strip from JEI** (`ActualGeneratorsJeiPlugin.bay`,
  `getGuiExtraAreas`): anything drawn outside the window's own rectangle declares itself.
- **Every press answers**: `startBuild` says what it started, what is in the way or that there
  is nothing to do; the gametest presses the MENU BUTTON (`theWindowsBuildButtonLaysTheBox`),
  never the method.
- **A controller builds and resizes itself from the Build/Resize tab**
  (`MultiblockControllerBlockEntity.startBuild/buildTick/startRebuild`): blocks out of the
  PLAYER'S inventory, whole courses from the ground (`assertLaidFromTheGround`), every block
  asking permission through the REAL player and the place event (`placeFor`, `mayInteract`,
  `mayUseItemAt`, `EventHooks.onBlockPlace`; `aBuildAsksPermissionForEveryBlock`), what is in the
  way skipped and counted, never broken. A rebuild takes down only the standing structure's OWN
  blocks, top course first, into the inventory, after the popover showed the plan, and refuses
  while anything foreign stands in the new footprint
  (`aRebuildTakesDownOnlyItsOwnBlocksAndLaysTheRest`,
  `theSlidersKeepTheirSizeWhenTheWindowIsReopened`). `knowledge/multiblocks.md`.
- **The Build tab says what the size still takes** (`MultiblockControllerBlockEntity.needs`,
  which reads the positions Build reads; `MultiblockControllerMenu.needLines`: carried of
  needed, green or red, what a resize hands back counted as carried; Symo's pick of
  2026-12-22, "Build shopping list"). The walk is the client's, at most once a second and only
  while the list is shown — gate `MultiblockPlanTests.theShoppingListIsWhatBuildTakes` (every
  controller of the registry: a player with exactly what the list asks for builds the box, then
  the next size, with nothing left over). Build takes what the list counts, a block with a name of
  its own included — gate `MultiblockPlanTests.buildLaysTheBlocksAPlayerHasNamed`. That the tooltip
  shows it is client code (the HAZARD on a screen drawing the menu's lines).
- **What stands goes on standing while it is whole, and grows with what is laid beside it**
  (`MultiblockControllerBlockEntity.watches`, `validate`, `standsBetween`): a formed controller
  looked again only for a change inside its own box, so a tap resized or widened by hand stayed
  the old size until its chunk was loaded again, and one half-laid row put it out then — gates
  `MultiblockPlanTests.theShoppingListIsWhatBuildTakes` (every controller resized to its next
  size) and `GeothermalTapTests.aStandingTapGrowsWithAPlateWidenedByHand`.
  `knowledge/multiblocks.md`.
- **A build or a resize that loses its player stops, says why, and the next press finishes
  it**: `buildTick` stops for a player who is not alive (`build.stopped`), in another dimension
  or past `reach() + BUILD_REACH` (`build.tooFar`), and says nothing to one who has
  disconnected. From the first old wall a resize takes down, the controller keeps the old box
  (`halfDown`, saved) until a structure stands again, and the next press of the tab, by
  anyone, takes the rest of it down before it lays. A dead player went on building for a
  second and a resize handed the old walls to an inventory just dropped; a resize that stopped
  part-way for ANY reason left its old walls counted "in the way" for good; no stop said why
  (Symo, 2026-12-15: "what happens when a player leaves while it is building? or gets kicked
  from a team while building all of that needs to be thourogly tested too") — gates
  `BuildInterruptionTests` (the player logs out, dies, is in another dimension, walks off, the
  controller is saved and loaded, the claim starts refusing, the tab is pressed again; each in
  a build, a resize coming down and a resize going up: nothing moves after the loss, no casing
  is made or lost, the reason is the last thing told, the next press finishes the box) and,
  among FTB Chunks and FTB Teams (`-Pcompat` only), `FtbChunksClaimTests.
  aBuilderKickedFromTheTeamLaysNothingMoreAndTheOwnerFinishesIt`.
- **The layers are fixed and `MachineScreen.render` is FINAL**: `renderBg`, vanilla slots and
  labels, the side panel, `renderOverlay` at `OVERLAY_Z` 300 (where a popover goes), tooltips. A
  window never overrides `render`.
- **The side panel is a box and the bay tab sits UNDER it** (`MachineLayout.SIDE_PANEL`,
  `BUILD_TAB` at y 108): the layout test builds five hatch windows so the panel is in the check,
  and the JEI handler reserves the panel while it is open (`MachineScreen.isSidePanelOpen`).
  In a window with the upgrade tab the side panel stands under THAT tab
  (`MachineMenu.sidePanel()`, `SIDE_PANEL_UNDER_TAB`), and everything reads the panel's place
  from the menu; the upgrade panel is reserved from JEI the same way while it is out.
- **UI is not a place to be lazy** (the list, with what each shipped wrong, in
  `knowledge/windows-and-ui.md`):
  - `Chrome.TEXT`/`MUTED` carry no alpha: OR in `0xFF000000` before a `fill`.
  - Nothing with a sign cycles; nothing with more than ~4 states cycles (channels are a palette
    of tabs).
  - Steppers take modifiers: click ±1, shift or right-click ±8, ctrl ±64.
  - A window draws its OWN background from the job it does and is designed from that job, never
    copied from the machine window because it is there.
  - Everything drawn is a `MachineLayout.Box` in the menu's `chrome(page)`, text lines and
    captions included.
  - A window fits 1080p at auto GUI scale: HEIGHT ≤ ~240.
  - Every slot says what it is: a faded hint sprite, never a bare square.
- **Face-mounted blocks (pads, covers) are per-face, not per-block-space.** One block position
  holds up to six of them, one per direction — a machine has six faces and a player will use them.
  They are waterloggable; water must never wash one off — gate
  `PadLifecycleTests.waterNeverWashesAPadOff` (water that RUNS at the pad, then a bucket into
  its block). **A pad that comes off drops itself and everything it held**, a pad per face —
  gates `breakingTheBlockAPadIsOnDropsThePadAndAllItHeld`,
  `breakingOneOfTwoBlocksAPadBlockServesDropsThatPadAndKeepsTheOther`,
  `breakingAPadBlockDropsAPadForEveryFace`. `LogicPadBlock.updateShape` decides the state
  only; what follows from it is `onRemove`'s (`knowledge/pad-breaking-and-drops.md`).
  **A host swapped for another block takes the pad off when the pad had something to move
  there and the new block offers nothing behind that face** (`PadFace.lostItsHost`, looked
  at `SETTLE_TICKS` after the swap); air and anything replaceable is nothing to stand on —
  gates `aBlockSwappedForOneWithNothingBehindItDropsThePadAndAllItHeld`,
  `swappingOneOfTwoBlocksAPadBlockServesDropsThatPadAndKeepsTheOther`,
  `aPadDoesNotStayOnTheWaterItsBlockLeftBehind`,
  `aPadThatWasSavedAndLoadedStillComesOffASwappedBlock`, and for what must NOT come off
  `aBlockSwappedForAnotherThatHoldsThingsKeepsItsPad`,
  `aCauldronThatEmptiesAndOneThatFillsKeepTheirPads`, `aHatchSwappedForAnotherHatchKeepsItsPad`,
  `aPadOnABlockWithNothingBehindItStaysWhenThatBlockBecomesAnother` (all `PadLifecycleTests`).
- **A pad is a pad however it arrives**: by a hand, a builder's stick, a gadget that sets the
  bare state, or its data loaded into a block. A plate set into the world holds a pad for
  every plate it shows (`LogicPadBlock.onPlace`, `LogicPadBlockEntity.matchState`). A pad
  stands on a machine and never on a pad (`canStandOn`): aimed at a plate's edge it goes
  beside it, on the block behind its OWN spot (`facingAt`), and a click on a plate never adds
  one on that block's far side. `canSurvive` is strict (a plate, and something to stand on
  behind each): a gadget asks it before it takes a pad out of the inventory. A pad nobody
  placed is the first player's who links it (`LinkNetworkManager.join(face, id, by)`). Data
  loaded into a standing pad puts it on its network and takes the pad that stood there off its
  own (`loadedWhereItStands`, `replaced`); a pad cut out of the world leaves the network's
  centre on the next pass (`loadedPads`). The rigs set a pad down with `setBlock` and
  `addFace`, the step a tool leaves out, so 462 green tests said nothing about it (Symo,
  2026-12-16: "does placing the pads work with like a building gadget/builders stick? like on
  a big wall of machines or smth?") — gate `PadPlacementTests` and, among Construction Sticks
  and Building Gadgets 2 themselves (`-Pcompat` only), `BuildersToolTests`.
  **A pad waits while the block behind it is another mod's stand-in**
  (`actualgenerators:pad_host_stand_ins`, datagen, one optional entry: Building Gadgets'
  render block, which stands for a second where a cut block stood; asked in
  `PadFace.lostItsHost` and nowhere else): it is told again when the stand-in becomes air or
  a block. A row of six machines cut out by the Cut and Paste Gadget lost every pad a tick
  before the gadget reached the first (2026-12-18) — gate, `-Pcompat` only,
  `BuildersToolTests.aCutAndPasteGadgetMovesARowOfSixBarrelsWithTheirPadsOn`; nothing in the
  plain run reaches the line (the tag is empty without the gadget), so it stands under the
  HAZARD "The pads work against the pack's real mods".
  `knowledge/pads-and-builders-tools.md`.
- **Multiplayer-safe always**: logic server-side, sync via payloads/`ContainerData`; no client-only state in game logic.
- **Performance is a core pillar** (server TPS + client FPS, without cutting features):
  - Event-driven over polling: no per-tick area/world scans; cache lookups, invalidate on neighbor-change events.
  - Idle machines/networks sleep — gate ticking, wake on events.
  - Logistics has NO ticking cable blocks: wireless pad graph, transfers event-driven.
  - Client: baked models + animated textures preferred over BlockEntityRenderers; BER only when unavoidable; visual effects config-reducible.
  - No entity-based automation (fake players, drones) in core machines.
  - The client too: nothing walks a structure per frame. A hologram, an overlay or a storm
    draws from a cache rebuilt on change (`MultiblockPreviewRenderer.Picture`), and the report
    for anything new drawn per frame states positions x work per frame. Whether a pass helped
    is read off the session's spark profile (`tools/sparkreport.py`, the mod's share of the
    render thread before and after), never off a feeling.
- **The jar is the mod, its licence and nothing of the dev tree**: the `bench`, `gametest` and
  `datagen` packages, datagen's `.cache/`, the gametests' structure templates
  (`data/actualgenerators/structure/`) and the bench hall stay out, nothing in the jar names a
  class of those packages (by path or with dots), and `META-INF/LICENSE` is in. **And it is all
  of the mod**: every class and resource the build made outside those sets is an entry of the
  jar (nothing loads the jar before the pack does, so an exclude one class too wide would show
  there first). The 0.1.0 jar
  carried 145 test classes (37 % of it), 18 data providers, twelve cache files, six test
  structures and no licence until the day of the release (2026-12-18) — gate
  `checkJarShipsOnlyTheMod` in `./gradlew build`. A structure the mod itself ships needs its own
  folder or a narrower exclude. `knowledge/release-jar.md`.
- Mod metadata (id, version, deps) edited in `gradle.properties` — `neoforge.mods.toml` is a template, don't put values there.
- License LGPL-3.0-or-later; new files carry no per-file header (repo-level LICENSE suffices).

## Architecture

- Package root `dev.symo.actualgenerators`, MODID `actualgenerators` (constant in `ActualGenerators.java`).
- Registration via `DeferredRegister` in `registry/` (ModBlocks, ModItems, ModCreativeTabs);
  new registry classes follow same pattern: static `register(IEventBus)` called from mod constructor.
- Mappings: Mojang official + Parchment.
- v0.1 target = vertical slice: machine framework + 2–3 early generators + Resonance Crusher +
  basic Logic Pads (items/fluids/energy). Framework lands first — everything builds on it.

- Subsystem maps, one file each in `knowledge/` (what is built, how, and what shipped wrong on
  the way; kept current with the code; index `knowledge/INDEX.md`): `machine-framework`,
  `logic-pads`, `multiblocks`, `hatches`, `connected-textures`, `tesla-array-implementation`,
  `crude-blast-furnace`, `electric-blast-furnace`, `corium-and-geothermal-tap`,
  `generators-and-machines`, `ores`,
  `windows-and-ui`, `energy-and-balance`, `gametest-traps`, `integrations`.

## Design constraints (product)

- Generators must be *novel* — no coal-gen/solar clones. Flavors: environment-reactive,
  risk/reward, world-interactive (player-driven rejected). Tiers: early / mid / late / endgame
  (Tesla Array = endgame reactor, harvests ground↔ionosphere gradient). The roster is the nine
  built (Symo, 2026-12-08), in README.
- **Machine framework — every machine gets the same chassis** (`knowledge/machine-framework.md`):
  per-side auto input/output and redstone modes, whole-config copy/paste by tool. A redstone
  mode is Ignored, Needs a signal or Needs no signal, for a machine and for a pad's action
  alike (`machine/RedstoneMode`). RETIRED 2026-12-17: the fourth, "Off" (Symo: "what is
  redstone mode off? i dont think any mod has that"; his pick "Three, no Off"); a save that
  holds it reads as Ignored — gate `MachineFrameworkTests.redstoneModesGateRunning`. A face's MODE
  says what may pass; the per-kind auto flags (`SideConfig.autoPush/autoPull`) say whether the
  machine goes looking; both default OFF. Four upgrade types (Energy, Speed, Overclock, Stack);
  a full slot of ENERGY upgrades takes the throughput cap off entirely (`MachineTuning.
  transferRate`), and multiblock hatches are never throttled at all. Tiers are the block's own
  grade (`MachineTier`, `TierUpgradeItem`, processing machines only): speed × and batch × at a
  FLAT FE per operation, topping out at exactly one operation a tick. Overclock persists across
  recipes and decays only out of work or power. FE/t is superlinear in speed/overclock and
  linear in batch: batching is the efficient path, overclock the expensive one; don't "fix" it.
  The buffer and the face rate follow the work (`workFactor()`).
- **Throughput scales by batch, never by more work per tick**: at most ONE operation a tick,
  always (`ticksForOperation` floors at 1); never loop N operations or add parallel lines; the
  batch cap bounds per-tick cost; surface saturation (`isSpeedSaturated`). Slots hold
  `slotOperations` operations' worth and never less than a stack (`MachineItemHandler`; never
  add slots for throughput), and nothing oversized leaves through the world or a hand
  (`MachineBlockEntity.spill`, `MachineMenu.MachineSlot`) or another mod's call: a face hands
  out a stack a call at most, as the item handler's contract says (`SidedItemHandler`; it
  handed out 1,024 a call from a netherite hatch) — gate `MachineFrameworkTests.
  noFaceOfOursHandsOutMoreThanAStackACall` (every block of ours, every face and none). Auto-transfer runs in bulk on an
  interval that must never become the real cap: energy as ONE capability call per tick covered,
  a source slot asked again while the other side takes all it gave (`Movers`; most handlers hand
  out a stack a call, and a drawer fed the largest Electric Blast Furnace lots of 44 of 1,575),
  an item pass brought forward when a slot can no longer cover one more batch, the whole pass
  brought forward when the buffer cannot take (or give) another tick like the last
  (`hurryTransferIfBufferIsTight`); neighbour lookups through `BlockCapabilityCache` — gate
  for energy: the `push` / `pull` reading of every per-tick `EnergyBalanceTests` row (a Tesla
  Array in a storm delivered 7 % of what it made, `knowledge/energy-and-balance.md`), and for
  the hurry itself the tight half of the `edge` reading (no buffer the config ships with is
  tight any more, so the push reading alone stays green with the hurry gone); for items and
  fluids `OwnPassTests` (every machine that moves them, found by a walk over the registry, fed
  out of a drawer and emptied into a store by nothing but its own pass: it works nine ticks in
  ten, and a multiblock runs nine tenths of its batch; `knowledge/machine-framework.md`).
  **A door whose other side takes or gives a tick's worth a TICK is served every tick**
  (`machine/PerTickDoors`): a cable network refuses the second call of a tick, so a pass every
  tenth tick carried a tenth of it (a Surge Bank into a Mekanism basic cable, 330 of 3,200 FE/t;
  every face and hatch of ours at 10 %). A door whose other side took some and then stopped
  while ours could go on gets one call (a hatch's items or fluid: one pass of that door) on
  every tick until a tick moves nothing; never saved — gate `PerTickStoreTests` (every row
  under nine tenths of the cable, belt or pipe is red) and, among Mekanism itself (`-Pcompat`),
  `CompatTests.aSurgeBankPushesIntoAMekanismCableAndItReachesACube`. A face machine's items
  keep up with a belt through the slot hurry — gate the between-belts readings of
  `OwnPassTests`.
- **A machine that stopped on a full buffer wakes when room is made in it**, whoever made
  it (its own pass, a hatch, a pad, another mod's cable): `MachineEnergyStorage.lower` on
  the edge from full to not full, `MachineBlockEntity.onBufferHasRoom`. Never a poll, never
  a wake on every extract; a machine whose work a full buffer does not stop opts out
  (`stopsOnAFullBuffer()`, the Surge Bank) — gate: the draw half of the `edge` reading of
  every generator row in `EnergyBalanceTests` (without the wake a generator worked after
  one draw in ten and waited out `idleRecheckTicks` after the rest). **And a consumer that
  stopped for want of power wakes when the power for its next step arrives**: a step with a
  price is paid through `MachineBlockEntity.pay`, which asks the buffer
  (`wakeOnceItHolds`) to wake it once it holds that price; never a wake on every insert —
  gate: the fill half of the same reading on every consumer row (red before it existed: one
  fill in ten) and `MachineFrameworkTests.aBufferSaysOnceWhenItHoldsWhatTheMachineWaitsFor`.
- Logistics = **Logic Pads** (`knowledge/logic-pads.md`): wireless networks of flat pads on
  machine faces, linked by tool, carrying items, fluids, energy and a redstone level; no cable or
  pipe blocks, settled. Four requirements, none optional: insert and extract configure
  independently on the SAME face; nothing is configured for the player (a fresh network carries
  nothing until told); a pad is set up before it is on anything; throughput is never a tick
  interval (Amount per send, Delay between sends); "keep N in target" is a stock mode. How it is
  built, and what not to undo:
  - A pad is a FACE (`PadFace`, up to six per block, addressed as `PadRef(GlobalPos,
    Direction)`); waterlogged, never washed off.
  - Moving items and fluids costs FE, paid by the network's Energy Injectors; moving energy is
    free and runs on a network whose injectors are flat (Symo, 2026-12-15: "it shouldnt cost
    energy to move energy"). RETIRED that day for energy: "an Energy Injector pays every pass",
    and with it the permille toll (`energyTollPermille`, defined and unread) — gates
    `ForeignInventoryTests.anEnergySendCostsTheInjectorNothing`,
    `aNetworkWithAFlatInjectorStillCarriesEnergy`, and for items
    `LogicPadTests.aNetworkWithNothingPayingForItMovesNothing`. The injector auto-pulls
    energy by default, as only the Surge Bank also does. Its window says what THIS injector paid a tick over the
    last twenty (`EnergyInjectorBlockEntity.paidOverTheLastSecond`, a `machine/EnergyMeter` counted where
    the network spends, `PowerBank.spend`; never saved, never a ticker; Symo, 2026-12-17: "the energy
    injector should show the energy usage over the last 20 ticks per tick") — gate
    `LogicPadTests.anInjectorSaysWhatItPaidATickOverTheLastSecond`.
  - **A tier is a rate, and the wait is the player's down to one tick** (`MachineTier.linkRate`,
    `linkDelayTicks`, `linkDelayFloor`, `linkAmount(kind, delay)`): the config's delay lists are
    the wait a pad STARTS with; a player sets it down to the first wait in which one unit (an
    item, 1,000 mB, 1,000 FE) fits the rate, one tick from iron up, and a send at a shorter wait
    carries the rate over that wait, never more. A tier's items a tick are whole
    (`itemsPerSecond` 8 / 40 / 160 / 640 / 2,560 / 10,240; the ultimate upgrade read "409.6").
    Symo, 2026-12-15: "we have to be able to make the delay only 1t, some setups require 1 tick
    stuff" — gate `LogicPadTests.aPadCanBeSetToSendEveryTickWhereAUnitATickFitsItsRate`.
  - Sixteen channels, each carrying any set of kinds, every setting per kind (`PadChannel`);
    **Mekanism's chemicals are one of the kinds, only in a game with a mod that has them**
    (`logistics/Chemicals.present()`; Symo, 2026-12-22: "maybe chemical support in the pads"):
    a tab, a Filter slot, the fluid's rate, price and steps, nothing of its own. The pads ask
    `ChemicalStore` and `Chemicals` and never name that mod (`compat/mekanism/MekanismCompat`
    registers itself). `TransferKind` constants and Filter slots are saved by number: a new one
    goes LAST. An AE2 pattern with a chemical is refused whole — gates `PadChemicalTests`, the two
    chemical cases of `PadPriorityTests`, and among Mekanism itself (`-Pcompat` only)
    `MekanismChemicalTests`; what the client draws of it is the HAZARD "A screen draws the
    picture the menu names". `knowledge/pads-chemicals.md`;
    redstone is the fourth kind, free, read on every pass, every pad block muted while any one
    reads (pads never see pads, a repeater between them does). **A pad hears redstone at its
    OWN block and nowhere else** (`LogicPadBlockEntity.hearRedstone`, one read for every face
    in that block; the redstone tab's RS source reads the same place, `PadFace.readSignal`): a
    lever or a redstone block beside the pad is heard, one beside the machine the pad is on is
    not. RETIRED 2026-12-19: "a pad hears redstone into its own block AND into the block it is
    on", the manager's `padHosts` and its `NeighborNotifyEvent` listener with it, and the gate
    `aRedstoneBlockAtAnySideOfThePadOrItsBlockIsHeardByEveryAction`. That rule was the agent's
    misreading of his words of 2026-12-16 ("the redstone supplied to the block the pad takes up
    doesnt work, if i place a redstone block next to the pad it doesnt take that signal"); he
    put it right on 2026-12-18: "the redstone signal has to be applied to the block the pad is
    in not the block the pad is facing" — gate
    `LogicPadTests.aPadHearsRedstoneAtItsOwnBlockAndNotAtTheBlockItIsOn`.
  - **In, Out and Push each have their own redstone mode** (`logistics/PadAction`,
    `PadChannel.redstoneMode(action)`, asked through `canRun(action)`: the receivers ask In's,
    the timed senders Out's, the push door and a whole pattern Push's). A fresh link starts
    with In ignoring the signal, Out needing one and Push stopped by one, all three ignoring it
    on the redstone kind, and that start is `PadAction.startsWith` and nowhere else: a fresh
    sender sends nothing until a signal reaches its block or Out is set to Ignored. RETIRED
    2026-12-19: Out starting at "Needs no signal" (Symo, 2026-12-18: "pad output redstone
    should default to needs a signal"); Push was not named and keeps its start, his to change. Symo,
    2026-12-15: "redstone signal needs to be settable for each action (In, Out, Push) not all
    for 1 (Out and Push are defaulted to redstone off"; "redstone off" read as "Needs no
    signal" is the agent's reading, his to change. RETIRED 2026-12-16: the one redstone mode
    a link had for all it did (save key `Redstone`) — gate `LogicPadTests.
    inOutAndPushEachHaveTheirOwnRedstoneModeAndAFreshPadStartsWithThem`.
  - **The spread is the sending pad's own**, per channel and kind (`PadChannel.distribution`,
    set before the pad is on a network): two senders on one channel each go their own way,
    whether the pad sends on its clock, passes on what was pushed in or pushes a whole
    pattern. RETIRED 2026-12-16 on Symo's pick "Per sending pad" ("yes spread per Pad"): the
    spread as a setting of the network's channel (`ChannelSettings`), and with it the
    overview's spread per kind — gate
    `LogicPadTests.twoSendersOnOneChannelEachSpreadTheirOwnWay`.
  - **Priority decides before the spread, under every spread** (`logistics/Receivers`: a
    send's receivers sorted by priority, a turn turning only inside a run of equal priority;
    `LinkTransfer.Split`; `WholePush.push`): Round robin and Random take their turns among
    the receivers of the highest priority, Even split shares among them, a whole pattern goes
    to a machine of the highest priority, and a lower priority gets something only behind
    every receiver above it (Symo's pick of 2026-12-20, "Priority first": "A lower priority
    gets something only once every receiver above it is full (an overflow chest works under
    any spread)"). Until then it held for Nearest first alone: the other three turned the
    whole queue, and a pad at priority 0 got its turn while one at 5 had room (found reading
    the guide against the code; nobody had reported it). An even split goes one priority down
    in the same send only with what NO pad above took all it was offered of; while one of
    them still takes its whole share the rest waits for the next send, as it does among
    equals — gates `PadPriorityTests` (twelve: each turning spread on the clock and through a
    pad's door, items, a fluid and energy, and the overflow under Round robin and Even split)
    and `PatternPushTests.aRoundRobinDoorServesTheMachineOfTheHighestPriority`,
    `aRandomDoorServesTheMachineOfTheHighestPriority`,
    `aPatternGoesOnePriorityDownOnlyWhileEveryMachineAboveIsBusy`.
  - Filters are an ITEM (`FilterItem`): one list, per-entry IN / OUT and Allow / Block, NBT per
    entry, EXACT or TAG, edited in the filter's own window, never a second screen.
  - Pads never tick, the NETWORK ticks (`LinkNetworkManager`, one `ServerTickEvent.Post`): the
    senders' clocks ARE the schedule; never a ticker on `LogicPadBlockEntity`, never a pass
    interval. **A sender that moved nothing lies quiet for itself** (`PadChannel.movedNothing`,
    `dueAt(time, wake)`, `nextTryAt`): it is tried again `idleIntervalTicks` (40) later or on
    the pass after its network is woken (`LinkNetworkManager.wakeNow`), and the network comes
    back when the NEXT of its senders is tried. RETIRED 2026-12-20: "a pass that moved nothing
    backs off", the whole network asleep for forty ticks. A sender with plenty to move slept
    behind one with nothing, and behind every pass a wake brought between two of its sends: the
    showroom's Tesla Array, among the pack's mods, sent 81 to 117 times in 300 ticks where its
    Delay of 2 allows 150, and filled (Symo, 2026-12-18: "the pad extracting from the tesla coil
    isnt working like is 8.4 MFE/t but is filling up, but when i turn on push its empty
    instantly"; 2026-12-19: "its the fucking showroom tesla thingy") — gates
    `LogicPadTests.aPassThatComesBetweenTwoSendsCostsASenderNoSend` (red: 2 sends where 10
    were due) and `aSenderWithNothingToMoveHoldsUpNoOtherOnItsNetwork` (red: 4 where 21 were
    due), with `anIdleNetworkPicksUpWhatArrivesLater` for the look that stays, and in his own
    place the showroom's check on its array (`BenchStationTests.theShowroomRunsOnItsOwn`; the
    back-off's red shows only under `-Pcompat`, `knowledge/showroom.md`).
  - Nothing about a network is computed twice while nothing changes (`changed()`, `touch()`,
    `wake`); a neighbour change only wakes; `threeHundredPadsAndFiftyPushersStayCheap` guards it.
  - A network is a named, coloured thing its maker owns (private by default, invites, transfer,
    operators count as owner); nothing forgets a network on its own, no pad joins on its own,
    breaking is never refused. The overview is read-only and rides the opening packet.
  - Same label, same network, same settings; ONE `PadSnapshot` for the label, the config card and
    the clipboard; filters and upgrades come out of the player's inventory, never minted.
    **A label carries settings and filters, never an upgrade** (`PadSnapshot.labelOf`,
    `applyAsLabel`; the card and the clipboard, an explicit paste, still carry it): a labelled
    pad's tier went into every pad wearing the label and came out of all of them when one was
    taken out (Symo, 2026-12-16: "i got only 1 back and in the second one it was also gone,
    remove this feature") — gate `PadWindowTests.nothingALabelDoesPutsAnUpgradeInOrTakesOneOut`
    (nine things a label does, the tiers in three pads and in the player's hands counted after
    each). RETIRED that day, his earlier ask with it ("this should also apply to all
    upgrades"): the upgrade half of the label's banner, `LinkNetworkManager.changedByHand` and
    its gate `anUpgradeUsedOnAPadGoesInAndReachesItsLabel`.
    **A pad that lacks its label's filter is remembered and counted, and takes the filter
    off no other pad** (`LinkNetworkManager.Network.lacking`: per label, the pads that took
    the label's settings without a filter the label has, because the player had no Filter or
    the pad's chunk loaded with nobody there; worked out, never saved; read live by every
    window of the label, `padsLackingAFilter`, as `LogicPadMenu.DATA_MISSING_FILTERS`): the
    banner counts PADS until each has one, a blank Filter put into such a pad by hand becomes
    the label's filter, and a change by hand at such a pad goes to the label with the
    label's filter kept (`PadSnapshot.labelOf(face, stood, lacked)`). Until then the count
    was what the LAST change could not hand out, known to the one window that made it, a pad
    that loaded later was counted nowhere, and a pad without the filter changed by hand wrote
    every other pad's filter blank (Symo's pick of 2026-12-20, "Remember + count").
    **Every door a label comes on by tells the network**: the window (`relabel`), a pad that
    joins or loads (`adoptLabel`), and a paste, by a Config Card on one pad or flooded and off
    the clipboard (`PadSnapshot.apply` on its paste path, `LinkNetworkManager.pasted`). A paste
    wrote the label on the pad and told nobody, so a pad a card or an import could give no
    Filter was counted nowhere, its next change by hand wrote every other pad's Filter blank,
    and a lacking pad pasted onto another label stayed counted for the one it wore (found by
    the acceptance judge of 2026-12-21 reading the code; nobody had reported it). A label its
    network has not seen is set up like the paste, the filters it names kept. **And data put
    into a pad that stands** (a gadget's paste, `/clone`) **is a door**: `adoptLabel` forgets
    what the pad at that spot lacked before it notes what the one there now lacks, since
    `replaced` leaves a pad on its network when the data's pad is on the same one; such a pad
    wearing another label or none stayed counted for the label the old one wore (the judge's
    second round, the same day). **And a pad cut out of the world takes what it lacked with
    it**: a gadget's cut removes the block entity before the block, so the pad never says it
    left; `loadedPads` drops it from its network on the next look and forgets what it lacked
    there, and `padsLackingAFilter` looks first. Such a pad stayed counted, and pasted at
    another block the label counted two for the one pad (the judge's third round, the same
    day) — gate
    `PadLabelFilterTests` (nineteen; five of the six for the paste doors were red on the code
    as it stood, two of them with a pad holding `FilterContents[entries=[]]`, the sixth by
    mutation, the new-label branch of `pasted` noting nothing; the two for data loaded over a
    pad red on the code as it stood, "...the pads the label still counts to be 0, but was 1";
    the two for a card bringing a pad onto a network under a label it knows, by a click and in
    the off hand, by mutation, the joined branch of `pasted` emptied; the control, the same
    label loaded over and still counted, by mutation, `adoptLabel` noting nothing; the two for
    a pad cut out red on the code as it stood, "...the pads the label still counts to be 0,
    but was 1" and "...the pads the label counts to be 1, but was 2"). HAZARD: after a
    server restart a pad that lacks the filter is counted only once its chunk has loaded; no
    gate, the list is not saved. HAZARD: a pad whose chunk is not loaded when its label's
    filter is taken out stays counted until that chunk loads (`publish` notes again only the
    pads that are loaded); no gate, a gametest cannot unload a chunk, and the guide's page on
    labels says so. HAZARD: a pad set up by a card while it is on NO network,
    with no blank Filter for it, forgets the filter the card named, so a label it later
    brings onto a network is set up without it; no gate, a saved "wanted filter" on the pad
    would be the fix and is Symo's call.
    Settings off a network the player may not use go on NOWHERE, network or not
    (`PadSnapshot.mayBeUsedBy`, asked first in `applyTo`) — gates
    `LogicPadTests.settingsOffANetworkThePlayerMayNotUseGoOnNowhere`,
    `aCardInTheOffHandSetsUpAPadAsItIsPlaced`. A pad
    changed by hand outside its window (an upgrade crouch-used on it) asks `admits` first and
    changes that pad alone — gate `PadWindowTests.anUpgradeUsedOnAPadGoesIntoThatPadAndNoOther`.
  - Reach is measured from the network's centre and is the NETWORK'S, never a pad's: it is
    fitted in its Energy Injectors and worked out in `logistics/LinkReach` alone (16 doubled
    per range upgrade, a full slot the whole dimension, the Unbound Link Card every dimension,
    one a network, the best injector counts, kept in the network's save) — gates
    `LogicPadTests.anInjectorsRangeUpgradesDoubleTheReachOfEveryPadOnItsNetwork`,
    `everyRangeUpgradeDoublesTheReachAndOnlyTheCardLeavesTheDimension`,
    `aNetworkTakesOnlyOneUnboundCard`,
    `PadWindowTests.rangeUpgradesAndTheCardGoInTheNetworksInjectorByHand`,
    `PadLifecycleTests.breakingAnInjectorDropsItsReachAndTheNetworkLosesIt`. A held tool draws
    the network in the world
    (`LinkOverlayRenderer`; through walls needs `RenderSystem.disableDepthTest()` by hand); pads
    register themselves client-side, never scan chunks.
  - **A placed pad shows what it does, and only what it is SET to** (`logistics/PadLook`,
    Symo's picks in `design/pad-window.md`): the channels it does something on share the ring's
    sixteen pieces, lowest first, clockwise from the top; its corners are bright red where a
    switched-on action needs a signal or the pad is paused, dark red where one needs no signal,
    plain where redstone is ignored; the Linking Tool draws a triangle a channel, up for sending
    and down for receiving, no squares. Nothing about it follows a redstone SIGNAL ("we dont
    switch any texture based on if a redstone signal is applied or smth since that could lead
    to lag"). The look is worked out on the server in `PadLook.of` and nowhere else, sent with
    the pad's update tag and never saved, and a change that is not the pad's own (what its
    network's channel carries) tells every loaded pad that now looks different
    (`LinkNetworkManager.tellLooks`); `sends` and `receives` there are also the pad window's
    triangles and the overview's. Never a block entity renderer and never a block state: six
    static models whose parts a block colour tints. RETIRED 2026-12-16: pick 3c's cap of four
    slices and its white pupil — gate `PadLookTests` (`whatAPadDoesIsToldToItsClientsAfterEveryChange`,
    `aPadThatJoinsAndBringsAKindTellsThePadsAlreadyThere`,
    `aRedstoneSignalChangesNothingAboutHowAPadLooks`, `theChannelsAPadIsOnShareItsRing`,
    `thePadsTexturesAndModelsAreTheOnesItsLookTints`); the client's half is a HAZARD above.
    The lines the Linking Tool writes at a pad stand clear of its plate: above a wall pad and
    half a block out from the wall, above a pad on top of a block, below one under it
    (`logistics/PadOverlayLayout.line`; Symo, 2026-12-17: "the debug text when holding the
    linking tool is too close to the pad, hard to make out") — gate
    `PadLookTests.theLinesTheLinkingToolWritesStandClearOfThePlate`.
    **The pad in a hand is a placed pad on its first channel**: `block/logic_pad.png` is
    `logic_pad_off` with its ring in `PadLook.ringColour(0)`, white, written by
    `generate_item_mockups.py`, on the placed plate's own slab at a block's angle and 0.85 of a
    slot (`display.gui`, a block's is 0.625; the agent's number). It was the mod's blue, which
    no placed pad is, and two rounds of other shapes were sent back (Symo, 2026-12-19: "the pad
    icons are all trash, take the current one make it a bit bigger but make it less blue since
    it isnt blue ingame") — gate `PadLookTests.thePadInAHandLooksLikeAPadOnItsFirstChannel`.
    `knowledge/pad-look.md`.
  - **Only Out is held to an Amount and a Delay**: a send carries the SENDING pad's Amount
    (`LinkTransfer.run` budgets with the sender's `link.amount()`), a receiving pad takes all of
    it that its block has room for (Keep still stops a receiver of items or of a fluid), and what
    is pushed in through a pad's door is not counted at all. RETIRED 2026-12-19: "a receiver's
    Amount is counted over the send" (`PadChannel.intakeLeft`, `intakeSend`, `took`), the agent's
    design. It held every receiver behind the showroom's Tesla Array to 20,480 FE a send while
    the array's own pad said 8.4 MFE/t, so the array filled (Symo, 2026-12-18: "the pad
    extracting from the tesla coil isnt working like is 8.4 MFE/t but is filling up, but when i
    turn on push its empty instantly"; 2026-12-19: "wdym its capped by the receiving pad's
    amount? only the "Out" caps based on the upgrade, In and Passthrough have no limits"; on
    holding a push to the tier's rate: "no push is passive so not our problem") — gates
    `ForeignInventoryTests.aReceivingPadTakesAllASendCarriesOfItems`, `...OfAFluid`,
    `...OfEnergy`, `aChargePushedThroughAPadIsAllSomewhereAfterwards` and, for a push,
    `aPushIsHeldToNoPadsAmountOfItems`, `...OfAFluid`, `...OfEnergy` (one push of eight times
    the receiving pad's Amount is promised and taken whole; the push sentence had no case of
    its own until the acceptance judge of 2026-12-20 asked for one). An even split still
    leaves a full receiver's share for the next send, and a pad that only receives still shows
    its Amount and Delay, which do nothing until Out is on: both the agent's, his to change.
  - A pad holds no inventory; four spreads, each sending pad's own (nearest-first default,
    round robin, random, even split that shares what is on offer); fluids drain by `FluidStack`; filter slots are ghosts.
  - **A mover trusts the block at either end for ONE call** (`LinkTransfer.hand/sendFluid`,
    gate `ForeignInventoryTests` on the stand-ins of `ForeignInventories`): a simulated insert
    is believed for the one slot it was asked of and never summed over a block; a deep slot is
    asked again while the receivers take all it gives; a block's tanks are offered one by one;
    what neither end will
    hold is spilled at the sending pad, never destroyed; a SIMULATED push through a pad's door
    promises one slot's answer per block and asks a block reached twice once
    (`LinkTransfer.promise`); a receiver that took none of an item is not asked about that
    item again in the same send, whichever source slot offers it next (`LinkTransfer.Refusal`,
    gate `aFullStoreIsAskedOnceASendNotOnceASourceSlot`; fifty senders behind 250 full barrels
    were a 100 ms tick every two seconds, `knowledge/pipe-benchmark.md`); a receiver keeps ONE
    part-filled stack of an item: a send, a push and its promise top up the slots already
    holding one before walking from the slot hint (`LinkTransfer.topsUp`, gates
    `aSendTopsUpTheStackTheStoreHasBeforeStartingAnother` and
    `aPushTopsUpTheStackTheStoreHasBeforeStartingAnother`); a pad with Keep counts each block
    ONCE a send and keeps the count as it moves (`LinkTransfer.Stock`; 10,100 looks at a
    100-slot store in one send before) — gate `aPadThatKeepsAStockCountsItsBlockOnceASend`; a
    block update at the block behind a pad drops that face's capability caches
    (`LogicPadBlockEntity.blockBehindChanged`): Dank Storage's dock hands out the docked dank's
    store by a state change and never invalidates, and a pad there before the dank kept the empty
    store for good — gate `aBlockThatOffersAnotherStoreAfterABlockUpdateIsAskedAgain`.
    `knowledge/pads-and-foreign-inventories.md`, `knowledge/pack-compat-run.md`.
  - **A pattern pushed into a pad goes whole to ONE machine or is refused** (`logistics/
    WholePush`, `PadFace.pushWhole`, reached through AE2's crafting-machine hook,
    `compat/ae2/PadCraftingMachine`): the pads on every face the provider pushes out of are one
    door, every part is planned into one block behind their receivers (a hatch counts as its
    controller) before anything moves, and AE2's blocking switch counts per machine. AE2's own
    path asked each face alone for every ingredient, so an infuser fed by one pad for iron and one
    for redstone never got a pattern (Symo's pick of 2026-12-13, `design/pads-and-ae2-patterns.md`)
    — gates `PatternPushTests` and, among AE2 and Mekanism (`-Pcompat`), `CompatTests.
    anAe2JobOfFourAlloysGoesOnePatternEachToFourInfusersWithTwoPadsEach`. **The ports of one
    standing multiblock of a mod we know are one machine too, and two fluids of a
    pattern need a tank each**: Modern Industrialization, Immersive Engineering, Oritech,
    NuclearCraft and Advanced Rocketry are each asked which structure a port is of, and the first
    which tanks a pipe may fill (`logistics/ForeignMachines`, a `compat/StructurePorts` a mod),
    never a guess by distance or by touching. Modern Industrialization came first: its item hatch and its fluid hatch were two machines, so a
    pattern of items and fluids went nowhere and the job waited for good; and two fluids that
    each fit the one free tank were both planned into it (Symo, 2026-12-22: "what about recepies
    that hav eitems and fluids? (modern industrialization?)"; his pick "Yes, always one
    machine") — gates `PatternPushTests.aPatternOfAnItemAndAFluidGoesIntoOnePlantThroughItsTwoHatches`,
    `thePortsOfAnotherModsStructureAreOneMachineToAPattern`,
    `twoFluidsOfAPatternAreNotBothPlannedIntoTheOneFreeTank`, `aModThatMovedWhatWeAskIsNotAskedAgain`
    and, among the mods themselves (`-Pcompat` only), `ModernIndustrializationTests` and
    `ForeignStructureTests` (his "AE2 for more mods" of 2026-12-22). **Two pads on two sides of one
    block are two ways into ONE store** (`WholePush.Plan.slotsBehind` / `tanksBehind`,
    `ForeignMachines.storeAt`): what is planned is kept by the block and not by the handler a side
    hands out, or the one free slot is promised twice and half a pattern goes in (found by the
    acceptance judge of 2026-12-22; nobody had reported it) — gates
    `PatternPushTests.twoPadsOnOneBlockAreTwoWaysIntoOneStore` and, `-Pcompat` only,
    `ForeignStructureTests.twoPadsOnOneOritechRefineryAreTwoWaysIntoOneStore` and
    `...OnOneRocketryHatch...`. HAZARD: a block whose sides each show only a PART of its slots, two
    of them the same part, is still planned as two; no gate, nothing a handler answers tells it
    from a furnace. HAZARD: a multiblock of any
    other mod with ports on separate blocks is a machine a port, and nothing says which mods
    those are (TFMG's blast furnace is one: its hatch does not know its furnace);
    no gate, a class under `compat/` for each is the fix.
- Standalone playable, no hard deps. AE2 = recommended companion (crafting intentionally expensive), not required.
- Progression gating: hybrid — tiers gate by material cost only (rushable), EXCEPT endgame
  (Tesla Array) which requires one End-tier milestone ingredient. The machine-gated progression
  being built on top of that is `design/progression.md`.
- Materials: lean + need-driven — nickel, lead, silver + machine-made alloys; register a material
  only when a concrete recipe needs it. Never add speculative ores. In the ground since
  2026-12-08 on Symo's go: lead, nickel, silver, wolframite, bauxite and Rock Salt
  (`design/ores.md`).
- Player tools: the **Linking Tool** (linking only — the wrench and pickup modes were removed as
  "useless as fuck", and a mode switch went with them) + separate cheap early-game config card for
  machine AND pad config copy/paste (one component at a time, `MACHINE_CONFIG` or `PAD_CONFIG`;
  use at nothing blanks it). **The Wrench is a wrench to every other mod, and theirs is one to
  us**: it is in `c:tools/wrench` and says `wrench`, `wrench_rotate` and `wrench_dismantle`
  (`WrenchItem.ABILITIES`, by name, no class of another mod), and an item of that tag, crouched
  and used on a hatch, flips its toggle (`MultiblockEvents.onWrenchClick`). It was in no tag and
  did what a stick does on 32 blocks of thirteen mods (Symo, 2026-12-22: "also i think our wrench
  isnt really compatible with any other mod") — gates `AutoIoTests.theWrenchSaysItIsAWrench`
  and, among the mods (`-Pcompat` only), `WrenchTests` (where four other mods' wrenches agree on
  something a stick does not do ours does it too; every wrench of the tag on a hatch of ours). A
  new tool of ours that another mod has a tag for goes into it: HAZARD, no gate.
  **A wrench on a machine of ours, whichever mod made it, turns the machine on a click and takes
  it down on a crouched one** (`WrenchItem.click`, `MachineBlock.turn` / `takeDown`; Symo's pick of
  2026-12-22, "Turn + pick up"): a turn is one step clockwise and asks the place event, a take-down
  asks the break event and puts the block and everything it spills into the player's inventory,
  the rest on the floor; a controller that stands, is being built or is half taken down is not
  turned (`mayTurn`); a hatch is not turned. What a machine drops goes through
  `MachineBlockEntity.spill` and nothing else, or a take-down leaves it on the floor. Gates
  `WrenchOnMachinesTests` (every machine of the registry; red by mutation, ten) and, among the
  mods (`-Pcompat` only), `WrenchTests.everyModsWrenchTurnsAMachineOfOursAndTakesItDown` and
  `FtbChunksClaimTests.aStrangersWrenchLeavesAMachineInTheOwnersClaimAlone`.
  `knowledge/wrench-and-other-mods.md`. Breaking a machine spills everything it held, always
  (`MachineBlock.onRemove`); a pickaxe that ate a player's upgrades would be a bug.
- Textures = **two-stage pipeline**: Claude writes scripted 16x PNG *mockups* (shared palette,
  single light direction, correct dimensions) so code/datagen never block on art; Symo redraws
  finals by hand in Aseprite (+ Blockbench for 3D/tiling preview). Mockups are placeholders —
  never treat them as shippable. Shared palette file lives in `art/palette.gpl`.
  No AI-diffusion image generation (mushy, off-grid, anti-aliased — wrong for 16x).
  - **Never copy another mod's textures.** Credit is not a licence: art is separately copyrighted
    and most packs' favourite mods reserve it even when the code is MIT/LGPL. Even where a licence
    does allow it, two items that look identical in one pack is a player-facing bug.
  - **A piece the game already has is the game's piece in our colours**: a metal's ingot, raw
    lump, block and raw block are the game's iron ones with every shade put on the metal's
    ramp (`generate_ore_textures.py`, `METAL_PICK`), never a shape drawn here — gate: that
    script's `check()` (every colour on its ramp; an `*_ingot.png` it does not write is
    refused) and `--selftest`. Symo, after three hand-drawn ingots: "basically every mod just
    picks iron and changes its color, why dont we do that?" The rule above is about other
    MODS. **A texture has ONE script that writes it, and the committed file is what that script
    writes**: two writers and the last one run wins over his pick (the steel ingot and the
    hammer; on 2026-12-13 still the Tesla coil, the capacitance cage and the Polymer Decking)
    — gate `art/mockups/check_texture_owners.py`, by hand after a texture script changed (every
    `generate_*.py` run in a throwaway copy of the tree; a text file is compared without its
    carriage returns, a Windows checkout has them and the scripts do not; `--selftest`, seven
    cases, five mutations RED). `knowledge/ores.md`.
  - Shapes small enough to see at once are written as a pixel map (`Canvas.paint`, digits index the
    ramp) rather than derived from rules — a heap of powder has no formula, and procedural grain
    scatter turns into a visible lattice at 16x.
- CI: GitHub Actions (`.github/workflows/build.yml`) runs build + gametests on every push/PR;
  repo is public → Actions free/unlimited.
- Integrations live in `compat/<mod>/`, `compileOnly` + `localRuntime`, never a hard dependency
  (`knowledge/integrations.md`) — gate: `./gradlew runGameTestServer -Pbare`, every gametest on
  a server without them, a CI step; and for what a server never loads (screens, renderers),
  `checkJarShipsOnlyTheMod` in `./gradlew build`: a class outside `compat/` names no class of
  JEI, Jade, GuideME, AE2, Mekanism, spark or a mod whose multiblocks we know, and names a class of `compat/` only as one of the doors
  listed in `build.gradle` (`compatDoors`: the constructor to `Ae2Compat`, `MekanismCompat` and the five `StructurePorts`, the pad screen to
  `GuideCompat`), each of which asks `ModList` first. That a door asks first is HAZARD (no
  gate; a new door is read). Seven mods are loaded by our own code from the constructor, each behind its `ModList.isLoaded`,
  their jars `compileOnly`: AE2 (`compat/ae2/Ae2Compat`), Mekanism (`compat/mekanism/MekanismCompat`)
  and the five of `compat/StructurePorts` (`mi`, `immersiveengineering`, `oritech`, `nuclearcraft`,
  `advancedrocketry`). GuideME is data, and ONE call behind `ModList.isLoaded("guideme")` that only a screen makes
  (`compat/guideme/GuideCompat`, the pad window's Guide tab; its API `compileOnly`; the page it
  opens is a page, gate `PadWindowTests.theGuideTabOpensAPageTheGuideHas`), every item is named on a page (gate
  `checkTheGuideNamesEveryItem`) and every page's tags are read as GuideME reads them (gate
  `checkTheGuidePagesParse`; a client showed `interactive="true"` as an error on five pages,
  2026-12-15); Jade gets
  the capability and a provider only for what it cannot know; a readout Jade and a menu both want
  lives on the block entity; Jade shows the same bars the window does.
- Machine concepts stay novel too (`knowledge/generators-and-machines.md`): Resonance Crusher
  (frequency derived from the recipe id, the first run calibrates, bonus yield is config), Surge
  Bank, Crystal Charger (one crystal at a time while its rate is under a crystal a tick, as
  many as the rate fills in a tick past that up to `crystalsAtOnce`, a lot one charge and one
  kind of crystal; ENERGY upgrades only; gate
  `CrystalChargerTests.aFittedChargerFillsTenCrystalsATick`). **Flux Crystals are three items of
  ONE class** (`FluxCrystalItem`: the Lead, the Nickel and the Lithium Flux Crystal, each made
  out of two of the one before and ten times its size and rate; Symo's picks of 2026-12-18,
  `design/battery-chemistries.md`), each with the standard FE item capability at stack size 1,
  optional always and never a required medium. What a crystal holds and how fast it moves it
  are ITS OWN, out of its own config section: the class has no figure, so nothing asks for the
  size of "a crystal" without the stack in hand, and two kinds are never one stack, one lot of
  the Charger or one pile in the Coupler's output slot — gate `FluxCrystalTests` (every crystal
  the registry holds, a new one red until it has its line in the test's table: its own size
  and rate in the capability, filled to its own top and emptied by the Charger, drawn on at
  its own rate by the Coupler, another kind in the way waited for and nothing lost). RETIRED
  2026-12-18 on his word ("battery chemistries i want"): "Flux Crystals are ONE item", and
  with it the id `flux_crystal` and the config section of that name. The Flux Coupler has NO
  internal buffer and draws straight from the working crystal. **The coupler in a hand shows
  the crystal it holds** (`FluxCouplerItem.shownCrystal`: the one it draws on before one that
  waits, that before a spent one, the agent's reading; an override of the item model on
  `SHOWN_CRYSTAL`, one picture a crystal under `item/flux_coupler/`, a folder of its own
  because the guide's checks take a model beside the items' for an item). Holding a crystal
  it is candidate B of the first sheet of 2026-12-19 in that crystal's colours, empty it is
  candidate A of that sheet, each pixel for pixel (Symo, 2026-12-19: "flux coupler should be B
  but then have the crystal texture inside of it when a crystal is inside of it"; of the
  crystal's own squat picture under the clip: "the flux coupler is not the one i picked from
  before tho"; of B's clip with nothing in it: "yeah but the empty one isnt the one i picked
  earlier i picked this one") — gates `FluxCrystalTests.theCouplerShowsEveryCrystalItHolds`,
  `generate_item_mockups.py` `coupler_check()` and `generate_icon_candidates.py --selftest`
  (the two pictures against his picks as drawn on that sheet); the client's half is a HAZARD
  above. `knowledge/item-and-button-pictures.md`. Item-hosted menus never put `SlotItemHandler` over a component-backed handler
  (`SimpleContainer` plus write-back; guard reads with `slot < contents.getSlots()`), and re-read
  the item before every click and on close (`refreshFromItem`): a pass that drained the crystal
  got its charge back from the window's stale copy — gate `FluxCouplerTests.
  aClickOrACloseAfterAPassDoesNotGiveTheCrystalItsChargeBack`.
- **Multiblocks are boxes, and the box is the grade** (`machine/multiblock/`,
  `knowledge/multiblocks.md`): a hollow shell with ONE controller in the front wall, every edge
  between `minSize` and `maxSize` PER EXTENT. The shape is the controller's (`bounds`, `locate`,
  `requirementAt`, `specialCasing`, `sizeStep`, `previewLabel`), and the finder, `markShell`, the
  hologram, the guide scenes and the test rigs (`gametest/MultiblockRigs`) all draw from those
  hooks. Interior volume is the batch (`workFactor()` scales buffer and hatch rate); controllers
  refuse upgrades and the tier, EXCEPT the Electric Blast Furnace, the Refinery, the Chemical
  Reactor, the Growth Chamber, the Drilling Rig and the Particle Collider, which take the four
  upgrade items and no tier (Symo's calls 3 b and, for the plants, 9; "multiblock non-energy
  generators should also have the upgrades"; gate `ElectricBlastFurnaceTests.onlyTheElectricControllersTakeUpgrades`);
  their own faces move nothing. Hatches are the only doors and
  HOLD what passes; the controller works from views (`HatchItemView`, `HatchFluidView`,
  `EnergyProxy`). Never polled: `revalidate` is a flag set by `shellChanged`,
  `besideShellChanged` and a chunk load; "loaded enough to look" is the structure's box, not a
  square of `reach()`; a look walks the SHAPE, not the box
  (`aLookAtAStandingArrayWalksItsShapeNotItsBox`); `FORMED` is on every shell block. The
  hologram is worked out when it changes, never per frame (`MultiblockPreviewRenderer.Picture`:
  shape cache, world re-read every `CHECK_INTERVAL`, ghosts baked ONCE into a `VertexBuffer`; the
  event's `PoseStack` is identity and the camera is `event.getModelViewMatrix()`; a clock
  sentinel is `now - CHECK_INTERVAL`, never `Long.MIN_VALUE`); ghosts are the block's own model,
  red through walls on what is in the way, green frames only where the HELD hatch fits, no gold
  frames. The preview switch is client-only, its SIZE is the controller's. The Annihilation
  Furnace's shell is the Extreme Temperature Casing (`shellCasing()`); it runs on heat and pays
  by efficiency (heat × load scales what a lot PAYS, never its
  duration); the floor is poured through the controller; Corium on the floor never cools.
- **The Tesla Array is the third shape** (`generator/TeslaShape`,
  `knowledge/tesla-array-implementation.md`; Symo's picks in `design/tesla-array.md`): one huge
  coil on a hexagonal deck of Polymer Decking (four Polymer, four aluminium and an Extreme
  Temperature Casing make four), one
  slider with five stops, coil outside and copper core inside
  (`ModTags.Blocks.TESLA_CORE`), satellites from size 2. `TeslaShape` is the whole geometry and
  everything else asks it. Rating = coil with sky × `energyPerCoil` × weather (rain 2×, storm
  20×); height buys nothing; the End-tier bill is on the CONTROLLER, once. Cloud seeding takes
  water from fluid INPUT hatches and FE from the buffer, then a cooldown (`SeedMode`) that rides
  on the controller's item (`ModDataComponents.NEXT_SEED`; a rebuild after every storm kept the
  array in one — gate `TeslaArrayTests.aControllerBrokenAndPlacedBackSeedsNoSooner`); the storm
  is the array's OWN CELL, never the world's weather, drawn client-side in `TeslaStormRenderer`
  at `AFTER_WEATHER` with its own bolts (vanilla `LightningBolt` leaks thunder and flash).
  `Level.isThundering()` is interpolated: read `level.getLevelData().isThundering()`. Gametests
  need `@GameTest(skyAccess = true)`.
- **The Crude Blast Furnace is the first machine** (`processing/CrudeBlastFurnaceBlockEntity`,
  `knowledge/crude-blast-furnace.md`, `design/blast-furnace.md`): a 3x3 box of Refractory Bricks
  three or four tall, no FE in it at all, the controller has NO slots (inputs and outputs in the
  item hatches; `acceptsHatch(kind, direction)` refuses the rest), interior volume the batch and
  height the draft, fire a burn-tick pool from any coal, consume-first. Recipes are
  `actualgenerators:blast_smelting` with LISTS of sized ingredients and fluids in and out plus
  `ticks` and `heat`; the furnace makes STEEL (2 iron dust + 1 calcite blend) and nothing else;
  the Hammer makes the first dust by hand.
- **The Electric Blast Furnace is the second** (`processing/ElectricBlastFurnaceBlockEntity`,
  `knowledge/electric-blast-furnace.md`, Symo's picks in `design/electric-blast-furnace.md`
  section 8): one slider of three stops, stop N 2N+1 square and 2N+3 tall, casing in the bottom
  and top course and brick and coil courses between, brick first; its heat is the WORST coil
  (`HeatingCoilBlock`, copper 2, constantan 3, config); a recipe runs at or under the heat,
  `ticks x recipe heat / heat` long, at `energyPerItemTickPerHeat x heat x lot` FE a tick, so an
  item costs the same on any coil. A lot keeps the heat it started at, and a controller broken
  before the work is done spills the CHARGE, never the products (gate
  `aLotWaitsWithoutPowerAndABreakGivesTheChargeBack`). Its upgrade slots, and the upgrade tab with
  them, are there only while the box stands (`MachineMenu.upgradeSlotsShown`, `hasUpgradeTab`):
  an inactive slot is not drawn, not clicked, not filled by a shift-click; the layout check
  reads active slots.
  No fluid hatch until a recipe takes a fluid.
- **The Refinery and the Chemical Reactor are the plants** (`processing/ChemicalPlantBlockEntity`
  and its two shapes; `knowledge/refinery-and-reactor.md`, Symo's picks in
  `design/refinery-and-reactor.md`): the Electric Blast Furnace's lot without the heat, items and
  fluids in and out through the hatches, `energyPerOperationTick x lot` FE a tick. When the
  hatches hold what two recipes take, the one with the most kinds of input runs (`commit`
  re-sorts `getRecipesFor`, which sorts by the result's name). A controller broken mid-lot gives
  the lot back: items to the floor in `dropContents`, fluids into their hatches in
  `onRemovedFromWorld` BEFORE `super`, whose `detach` lets go of the hatches — gates
  `ChemicalPlantTests.everyRecipeRunsThroughTheHatchesAndGivesExactlyItsResults` and
  `aLotWaitsWithoutPowerAndABreakGivesTheChargeBack`.
- **The Growth Chamber, the Drilling Rig and the Particle Collider are plants whose shape is
  data** (`processing/PlantShape`, `ShapedPlantBlockEntity`; `knowledge/chamber-rig-collider.md`,
  Symo's picks in `design/new-machines.md` section 4): a position of the shape is a part or free,
  and everything else about them is the Refinery's. What each has of its own: the chamber hears the
  game's events (`GameEventListener`, never a scan) and a shake costs it a tenth of its growth; the
  rig keeps a depth and touches no block of the world, and what it brings up is its chunk's own,
  worked out from the seed and the `drilling` recipes (`ChunkOres`); the collider's beam is a
  count of ticks as of a game time, so an idle ring needs no tick to coast down. None of them
  loses an item to its mechanic, only time — gate `NewMachineTests`. **What a controller carries
  on its item goes to a door the machine HAS**: to the output hatches where it takes a fluid output
  hatch, else back into the input hatches (`carried`, saved); as a finished lot for a door they
  never take, a chamber and a rig said "no room" for good — gates `NewMachineTests.
  aChambersFluidOnItsItemGoesBackIntoItsInputs`, `aRigsMudOnItsItemGoesBackIntoItsInputs`. **A
  batch the machine can no longer make draws nothing** (a ring rebuilt smaller paid 50,000 FE a
  tick for a beam it could not reach) — gate `aRingMadeTooSmallForItsBatchWaitsAndDrawsNothing`.
  The formed blocks are
  connected textures like every other wall ("also connected texture as always") — gate
  `generate_new_machine_textures.py` `check()`, by hand. Drilling recipes are left out of the
  bill (`BillTests`): ore out of a rig is no way to the first rig.
- **Corium and the Geothermal Fissure Tap** (`ModFluids`, `generator/GeothermalTapBlockEntity`,
  `HeatPockets`; `knowledge/corium-and-geothermal-tap.md`): Corium is a lava-like fluid that
  never makes new sources. It burns what LIVES and stands in it for ten times lava's hit
  (`generator/CoriumBlock.entityInside`, `corium.damagePerHit` 40, lava's damage source and
  cadence, alight; the fireproof is spared, and so is an item no fire takes, netherite), burns
  a dropped item as lava does, lights no block and does nothing to water (Symo, 2026-12-17: "can we make corium do like 10x the damage lava does? (still fire
  damange no fire spreading and no lava x water behaviour jsut damange)"; until then it did no
  damage at all, the game's lava damage asks for lava's own fluid type). RETIRED 2026-12-19:
  "a dropped item is spared", the agent's reading of "jsut damange"; a Corium floor under a mob
  farm kept every drop (Symo, 2026-12-18: "is extremely OP now for mob farming, i sadly think
  it has to burn items") — gate `CoriumTests`.
  The tap is a plate controller (odd, 5 to the config max on a side, a
  3x3 cap, height 2) rated by plate area and depth, paid out of the heat pockets of EVERY chunk
  the plate lies in (one `SavedData` per level, nothing ticks, a pocketless chunk makes NOTHING;
  the Thermal Probe reads a chunk's pocket first); every `energyPerBrineMillibucket` of FE is a
  millibucket of Thermal Brine in the fluid OUTPUT hatches, and the Chemical Reactor makes Corium
  out of the Refinery's sludge, four buckets of brine to one. Tanks are framework (`MachineBlockEntity.fluidTank()`,
  `SidedFluidHandler`, `Capabilities.FluidHandler.BLOCK`): a bucket on the block, or a container
  on the cursor clicked on the window's tank, fills or empties it (`MachineMenu.BUTTON_TANK`); a
  window's tank draws from the SYNCED amount, never the client BE's copy; a hatch's tank
  overrides `fill` to `setCapacity` first.
- **Design before build.** Anything with a look or a gesture gets, BEFORE any Java, a short
  design note (controls, what each click does, which mod it mirrors) and a PIL composite from the
  real textures showing EVERY way a piece is laid, read pixel by pixel, and a go from Symo. A new
  configurable thing is configured like the chassis (per side, mode plus auto flags), never a
  hidden gesture or one global switch. "The multiblock" means every block of it, controller
  included; exclusions are asked up front. A structure's design is an isometric voxel render at
  every size it can be built. Names of player-facing things are his: three options in the note.
  The round it came from: `knowledge/design-before-build.md`.
- **A hatch goes ONE way** (`HatchDirection`; `knowledge/hatches.md`, Symo's picks in
  `design/hatch-directions-and-windows.md` and `design/hatch-grades-and-resize.md`): input and
  output blocks of every kind and grade, converting shapelessly, the SAME items in the recipe
  pair (the hopper above the door for input, below it for output). A hatch is a machine face set
  up in the machine's own side panel (`FACING` on placement; faces open its own way or OFF;
  faces into the structure BLOCKED and handing out NO capability; BOTH drawn split, no green;
  every face wearing a marker), with ONE auto flag shown as the IN or OUT toggle and flipped by
  the Wrench's crouch-click; no redstone mode. A controller says which it takes (`acceptsHatch`),
  the hologram frames green only where the HELD hatch fits, a held hatch swaps into a wall on a
  crouch-click. Grades: an ENERGY grade LENDS the buffer, an ITEM or FLUID grade HOLDS (slots ×
  per-slot, tank mB, per-tier config lists); a buffer is never clamped when its capacity shrinks.
  Every item, energy or fluid hatch is a machine with its own window (`HatchMenu`): its slots or
  tank, the structure's buffer on an energy hatch, the controller's name on line 0 opening the
  controller's window; controller windows have NO slots and NO tank; an output hatch's slots only
  give by hand. Gametests: `AutoIoTests`, `HatchTierTests`.
- **Formed shell blocks are one connected surface** (`ConnectedCasingModel`;
  `knowledge/connected-textures.md`): nine flat quads a face, the centre always the block's own
  `_formed` texture, the rim a `_panel` plate where a formed neighbour stands (`JOINED` model
  data from the six neighbours' `FORMED`; no block state, no BE). A block in more than one kind
  of wall names the surfaces it `joins`; the controller joins the wall; the tap's plate is rings
  of fins (`CoilPiece`, palindromic rows so any laying meets its neighbour). A wall's middles
  are detail tiles by position hash, each block kind with its own `shares` (one a tile, above
  nought, a hundred in all; datagen and the model loader refuse anything else through
  `ShellPattern.wrongShares`), and heating coils glow in runs along a course, never one alone;
  both are decided in `ShellPattern` and nowhere else — gate `ShellPatternTests`. A face with
  nothing to join is one quad. The tiles have ONE script, `art/mockups/
  generate_shell_variants.py`, whose `check()` holds the generated models and the written PNGs
  to what it draws.
- **The side panel shows only the kinds a machine moves** (`MachineMenu.supportsKind/
  sideKinds`, items when `itemsForSide(null)` is not null, fluid when there is a tank, energy
  always; the screen's tabs and `selectedKind()` follow, the menu refuses buttons for the rest;
  Symo: "some blocks have side configs for capabilities they dont even support, like the surge
  bank"), and **the Surge Bank pulls and pushes from the first tick** (`defaultSides` sets both
  auto flags; its one-way faces are what keep two banks from handing energy back and forth).
- **Every block of ours is in `minecraft:mineable/pickaxe`** (`ModBlockTagsProvider` loops
  `ModBlocks.BLOCKS`): every machine has `requiresCorrectToolForDrops`, and without the tag no
  tool is correct and nothing dropped in survival. Found while adding the casing; do not remove.
- **Passive generators take energy upgrades only** (`acceptsUpgrade`): a generator paid by the
  world — depth, weather, light — has no fuel to trade away, so speed/overclock would conjure FE
  rather than burn faster for less. Refuse those upgrades at the slot; don't accept-and-ignore.
  Fuel-burning generators keep the normal sublinear speed scaling.
- **Every machine shows the ramp bar**; passive generators warm up instead of overclocking
  (`usesWarmupRamp`). Output starts at `generatorWarmupFloor` of the rating and climbs to exactly
  the rating — never past it, so running continuously is rewarded without conjuring FE. Keep the
  rating as `ratedEnergyPerTick()` and the live figure as `generatedEnergyPerTick()`; tests assert
  against the rating so the ramp can't hide a balance change. Event-driven generators hold the ramp
  open for a configured window per event (Impact Dynamo's `warmTicksPerImpact`) rather than ticking.
- **The progress arrow is framework, not per-screen**: a window says `hasProgressArrow()` and
  `progress()`, and `MachineScreen` draws and explains it — hovering gives the percentage, and
  "Nothing in progress" when idle. Screens never blit their own arrow.
- **Every window publishes its boxes server-side**, not just machines: `MachineLayout.Box` lists
  live in the menu (`FluxCouplerMenu.chrome()`), so `noWindowDrawsTwoThingsInTheSamePlace` can
  check them on a dedicated server, where client classes cannot load. A new window with chrome of
  its own adds itself to that test; a screen with hardcoded coordinates the test cannot see is
  a screen that will overlap sooner or later.
- **Upgrade slot tooltips are numbers only** — green for what the upgrade buys, red for what it
  costs (power drawn for a consumer, yield per item for a generator). No prose descriptions; the
  item tooltip is where the sentence explaining the type lives.
- **Upgrade slots are one-per-type, indexed by `UpgradeType.ordinal()`**, and each slot caps at
  `tuning().maxUpgrades(type)` so surplus upgrades are refused rather than wasted. Menus show only
  accepted types; empty slots draw a faded hint sprite from the GUI sheet at (176,136)+16*ordinal.
  Never add a generic "any upgrade" slot back. The tier slot is its own thing (`MachineMenu.TierSlot`,
  the first row of the upgrade panel, pad `PadFace.SLOT_TIER`), hinted from (240,136).
- **A machine's upgrade and tier slots are in the upgrade panel, never in the window body**
  (`MachineLayout.upgradePanel`, `MachineMenu.upgradeRows`; Symo, 2026-12-16: "upgrades will have
  to move into a mekanism inspired menu tho", and on the sheet, 2026-12-17: "i like 3A / 6A but
  i want the upgrade button to be where the export/import button is in the pad UI"): a tab at
  the top of the right bay (`UPGRADE_TAB`, the pad window's Export spot) shows and hides a
  panel off the window's LEFT edge, a row a slot, each row saying what is fitted, what it buys
  and what it costs in lines the MENU builds (`upgradeLines`, `tierLines`). The panel is no
  wider than `MachineLayout.ROOM_BESIDE` leaves on a 1440p screen at auto GUI scale. What a
  slot TAKES never asks whether the panel is out (the server's copy is always out), and a
  shift-clicked upgrade or tier goes into its own slot and nowhere else: the crusher's input
  takes anything and took it. `design/upgrade-panel.md` — gates
  `MachineFrameworkTests.everyRowOfTheUpgradePanelFits` (every type at every count and every
  tier, each line as written in every shipped language inside its box, rows inside the panel,
  the tab clear of the side panel and the bay),
  `aShiftClickFitsAnUpgradeInItsOwnSlotWhetherThePanelIsOutOrNot` and the panel's part of
  `noWindowDrawsTwoThingsInTheSamePlace`; the screen's half is a HAZARD above.
- Generator implementation notes (`knowledge/generators-and-machines.md`): Spawner Siphon reads
  generic `BaseSpawner` stats, never hardcoded vanilla values; Photovore eats light-source blocks
  from the `actualgenerators:photovore_food` tag family (rich / precious multipliers), never
  "anything with light emission", its scan gated behind an empty cache, a buffer not full and the
  interval, rescanned AT ONCE after it ate a larder, NO light-engine modification; Hydrostatic
  counts only STILL water above it, measured on an interval and on neighbour change; Resonance
  Crusher recipes are `actualgenerators:crushing`, the frequency derived from the recipe id, the
  first run a calibration, progress keyed to the recipe id; Crystal Resonator: player-placed end
  crystals beam at it, overdraw detonates. A world-paid generator is paid once per source: siphons
  on one spawner share it (gate `sixSiphonsOnOneSpawnerShareOneSpawnersWorth`), weather pays only
  where the dimension has weather (gate `theWorldsWeatherPaysOnlyWhereTheSkyHasWeather`), and
  the Impact Dynamo salvages nothing vanilla would not drop (`FallingBlockEntity.cancelDrop`,
  public through `META-INF/accesstransformer.cfg`; gate
  `aBlockVanillaWouldNeverDropLeavesNothingInTheDynamo`) and keeps its warm window in its save
  (gate `theWarmWindowComesBackFromASave`).
