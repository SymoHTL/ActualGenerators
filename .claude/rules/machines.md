---
paths:
  - "src/main/java/**/machine/*.java"
  - "src/main/java/**/generator/**"
  - "src/main/java/**/processing/**"
  - "src/main/java/**/storage/**"
  - "src/main/java/**/logistics/EnergyInjector*.java"
  - "src/main/java/**/config/ServerConfig.java"
  - "src/main/java/**/client/MachineSounds.java"
  - "src/main/java/**/registry/ModSounds.java"
  - "src/main/java/**/datagen/ModSoundProvider.java"
  - "src/main/java/**/gametest/SoundTests.java"
  - "art/sounds/**"
  - "src/main/java/**/gametest/EnergyBalanceTests.java"
  - "src/main/java/**/gametest/MachineFrameworkTests.java"
  - "src/main/java/**/gametest/BillTests.java"
  - "src/main/java/**/gametest/*StoreTests.java"
  - "src/main/java/**/gametest/OwnPassTests.java"
  - "src/main/java/**/gametest/SpeedSwapTests.java"
---

# Machines, energy and balance

Code maps: `knowledge/machine-framework.md`, `knowledge/energy-and-balance.md`,
`knowledge/generators-and-machines.md`. Multiblocks have their own file,
`.claude/rules/multiblocks.md`.

## A new machine

It gets, in the same commit: a place on the energy and cost ladders in its design note, a balance row, a
line in `ENERGY_TIER` if it spends, a line in `COST_TIER`, a line in the table of
`everyMachineThatIsNotWorkingSaysWhy`, German and English text, a guide page, a work
sound (`workSound`) or the hum. The walkers below are red
until it has them.

- **Every machine has a balance row.** Gate: `MachineFrameworkTests.everyMachineHasABalanceRow` over the
  `[balance]` rows `EnergyBalanceTests` logs; the assertions are only "still makes" / "still spends".
- **A machine that makes things draws on one of five energy tiers** (20 / 100 / 500 / 5k / 50k FE a tick
  of one operation, bare; a multiblock per item of its batch), read through `EnergyTier` from its own
  `energyTier` key, never a FE figure of its own. Gate: the `tier` reading of every `EnergyBalanceTests`
  row read with `Expect.SPENDS`. HAZARD: a row written by hand and not through `measure` is not asked.
  `design/energy-tiers.md`.
- **A machine costs its cost tier, about five times the tier below**: a tier's wall blocks are crafted out
  of the tier below's plus the tier's own product. Gates: `BillTests.everyCostTierCostsSeveralTimesTheOneBelow`
  (at least 2.5 times the dearest below), `BillTests.everyMachinesBillComesDownToWhatTheGroundGives`.
  `design/cost-ladder.md`.

## The chassis

- **Every machine gets the same chassis**: per-side modes with auto flags, redstone modes, whole-config copy
  and paste by card. A face's MODE says what may pass; `SideConfig.autoPush` / `autoPull` say whether the
  machine goes looking, both off by default (the Surge Bank has both on, `defaultSides`; the Energy Injector
  pulls). A redstone mode is Ignored, Needs a signal or Needs no signal. Gate:
  `MachineFrameworkTests.redstoneModesGateRunning`.
- **The side panel shows only the kinds a machine moves** (`MachineMenu.supportsKind`, `sideKinds`).
- **Four upgrade types** (Energy, Speed, Overclock, Stack), one slot per type indexed by
  `UpgradeType.ordinal`, each capped at `maxUpgrades(type)`; no generic slot. A full slot of Energy upgrades
  takes the throughput cap off (`MachineTuning.transferRate`); hatches are never throttled. Tiers
  (`MachineTier`, one-block processing machines only) multiply speed and batch at a flat FE per operation; on a machine
  that works in the world a tier buys area instead (`.claude/rules/world-machines.md`).
- **FE/t is superlinear in speed and overclock and linear in batch**: batching is the efficient path,
  overclock the expensive one. That is intended. Overclock persists across recipes and decays only out of
  work or power.
- **Passive generators take Energy upgrades only** (`acceptsUpgrade`): the world pays them, so speed would
  conjure FE. The others are refused at the slot; the Geothermal Fissure Tap and the Tesla Array
  take no upgrade at all. They warm up instead of overclocking (`usesWarmupRamp`):
  from `generatorWarmupFloor` of the rating to exactly the rating, never past it. Tests assert against
  `ratedEnergyPerTick`, the live figure is `generatedEnergyPerTick`. Event-driven generators hold the ramp
  open for a configured window per event (`warmTicksPerImpact`).
- Breaking a machine spills everything it held, through `MachineBlockEntity.spill` and nothing else.
- **What a machine LEARNED leaves on its item, as a fluid does**: a Resonance Crusher's calibrations are the
  component `CALIBRATIONS`, sorted so that two crushers that know the same stack. The README said so for two
  weeks while the block forgot them. Gates: `ResonanceCrusherTests.aCrusherTakenUpStillKnowsItsMaterials`,
  `BlockShifterTests.aShifterTakenUpStillKnowsItsBlocks`.
- **A block set or taken for a player goes through `AsPlayer`** (`place`, `swap`, `breaking`), the only class that
  fires the place or the break event. A block is set quietly, the claim is asked, and only one that may stand is told
  to its neighbours and clients: a refused one fired observers in the claim that had refused it. After the break event
  the block is looked at again: one another mod took down meanwhile (`Break.GONE`) is not handed out a second time.
  Gates: `checkTheClaimIsAskedOneWay`, and the tests under "Claims" in `.claude/rules/saves.md`. HAZARD: a new place
  that changes the world for a player and asks nobody is not seen; no gate.

## Work

- **At most one operation a tick, always** (`ticksForOperation` floors at 1): throughput scales by batch,
  never by looping operations or adding lines or slots. Slots hold `slotOperations` operations' worth, rounded
  up to whole stacks (`MachineItemHandler`; gate: `everySlotOfAMachineHoldsWholeStacks`); saturation is surfaced
  (`isSpeedSaturated`).
- **An operation's size is fixed when it starts.** Gate:
  `ResonanceCrusherTests.anOperationCrushesTheBatchItStartedWith`.
- **Progress is a SHARE of the whole, never a count of ticks** (`WHOLE_OPERATION`; a tick adds
  `tickOf(base)` at the speed it runs now and pays that tick's rate). Gates: `SpeedSwapTests`, with
  `everyMachineThatTakesSpeedHasASpeedSwapTest` and
  `aBurnFinishedBareAfterAFittedStartIsPaidEachShareAtItsRate`.
- **What another mod's handler says it takes and what it takes are two numbers**: a mover counts what is gone, and the
  rest stays or goes back (`Movers`). Gate: `HardeningTests.aHandlerThatTakesLessThanItSaidLosesNothing`. **A batch whose
  recipe a data pack took away pays nothing and comes out as it is**:
  `CorrosionCellTests.aBatchThatOxidisesNoMoreComesOutAndPaysNothing`. **A limit lowered in the config deletes nothing**:
  `HardeningTests.aLowerUpgradeLimitDeletesNoUpgrade`.
- **A machine waiting for room waits asleep.** Gate:
  `CrudeBlastFurnaceTests.aFinishedLotWaitsForRoomAsleep`.
- **A machine that is not working says why**: one `Halt`, the one a player acts on first, set through
  `MachineBlockEntity.stop(why)` at every `return false` of a `tickWork`. The framework draws it in
  `MachineLayout.STATUS` and Jade shows it; a screen never makes one up, and no readout line repeats it in
  red. Gates: `MachineFrameworkTests.everyMachineThatIsNotWorkingSaysWhy`,
  `MachineFrameworkTests.aWindowSaysWhyItsMachineStandsStillInOnePlace`.
  `knowledge/why-a-machine-stands-still.md`.
- **A reason that cut work short stays said for a second** (`HALT_HOLD_TICKS`, compared on a read of
  `halt()`: never a ticker, never saved). Gates:
  `EnergyBalanceTests.aReasonThatCutWorkShortStaysSaidForASecondAndNoLonger` and the `edge` reading.
- **A machine that starts or stops tells no client**: `serverTick` sets `working` and marks the chunk
  (`setChanged`), never `syncToClients`. Gates:
  `EnergyBalanceTests.aMachineThatStartsAndStopsEveryTickTellsNoClient` and the `edge` reading
  (`Told.queued`).

## Sounds

- **A working machine is heard, and that is the one thing it sends**: one sound every `BEAT_TICKS` while it works
  (`MachineBlockEntity.workSound`, `beat`), nothing when it starts or stops. Something that happens in the work is a
  `strike`, at most one a second. A machine that only holds what passes has no work sound; a multiblock has one of its
  own, never the hum of a one-block machine nor another multiblock's (the Refinery and the Chemical Reactor share one). Pads are silent; linking answers through `LinkSound`.
- The client makes loops out of the beats (`MachineSounds`) and plays the two nearest of each sound (`HeardMachines`).
  A sound is registered in `ModSounds`, has a clip of the same name, one channel, and a subtitle in both languages.
- **A clip is made by `art/sounds/generate_sounds.py`**, never recorded or taken from another mod. Something heard once is a
  second at most. Gate for the clips, by hand: its `--check` and `--selftest`.
- Gate: `SoundTests`. HAZARD: the loops, the fading and the volume key (`machineVolume`) are client code no gametest
  loads. `knowledge/sounds.md`.

## Energy

- Forge Energy through `Capabilities.EnergyStorage`. **Amounts are `long`, rates are `int`.** The FE view
  clamps to `Integer.MAX_VALUE` and reads the fraction past two billion (`getEnergyStored`); Jade gets the
  longs (`MachineEnergyView`); a long travels the menu as four 16-bit slices.
- **The FE/t a window shows is what happened on that tick**: every FE for work goes through
  `MachineBlockEntity.make` / `spend` / `pay`, counted in an `EnergyMeter`; `displayedEnergyRate` is what the
  meter counted on the last tick, worked out when asked. Only the Surge Bank and the hatches override it
  (what passed). The Energy Injector's figure alone is a mean of twenty ticks. Gates: the `shown` reading of
  every `EnergyBalanceTests` row, `SurgeBankTests.theFigureABankShowsIsWhatPassedOnThatTick`.
- **A machine stopped on a full buffer wakes when room is made in it, whoever made it** (`onBufferHasRoom`
  on the edge from full; `stopsOnAFullBuffer` opts out), and **a consumer stopped for power wakes when the
  buffer holds its next step's price** (`pay` asks `wakeOnceItHolds`). Never a poll, never a wake on every
  insert or extract. Gates: the draw and fill halves of the `edge` reading,
  `MachineFrameworkTests.aBufferSaysOnceWhenItHoldsWhatTheMachineWaitsFor`.

## Moving things in and out

- **The transfer interval must never become the real cap**: energy as one call per tick covered, a source
  slot asked again while the other side takes all it gave (`Movers`), a pass brought forward when a slot or
  the buffer cannot carry on (`hurryTransferIfBufferIsTight`), neighbours through `BlockCapabilityCache`.
  Gates: the `push` / `pull` and `edge` readings of `EnergyBalanceTests`, `OwnPassTests`.
- **A door whose other side takes a tick's worth a TICK is served every tick** (`PerTickDoors`, never
  saved): cable networks refuse a second call in a tick. Gates: `PerTickStoreTests`; `-Pcompat` only
  `CompatTests.aSurgeBankPushesIntoAMekanismCableAndItReachesACube`.
- **A tank's face that pushes or pulls does so in the machine's own pass** (`autoIoFluids`), every tick where the other
  side takes a tick's worth. Gates: `PerTickStoreTests.everyTankThatPushesFillsAPipeAtThePipesRate`,
  `PerTickStoreTests.everyTankThatPullsDrainsAPipeAtThePipesRate`.
- **A face hands out a stack a call at most** (`SidedItemHandler`, `CrateBlockEntity.Drawer`). Gate:
  `MachineFrameworkTests.noFaceOfOursHandsOutMoreThanAStackACall`.
- Tanks are framework (`fluidTank`, `SidedFluidHandler`): a bucket on the block, or a container clicked on
  the window's tank (`BUTTON_TANK`), fills or empties it. A window's tank draws the synced amount.
- **A block's fluid leaves on its item** (`ModDataComponents.FLUIDS`, `fluidsLeavingWithTheBlock`) and
  placing the item fills the block again. Gate:
  `MachineFrameworkTests.everyBlockOfOursThatHoldsAFluidGivesItBack`.

## Machines with a job

The seven questions a machine with a job is read against, and what each had wrong: `knowledge/state-machines.md`.

- **Two fields that mean something only together are saved each on its own**, and the reader sorts out a half. Gate:
  `SavedFieldTests`.
- **A saved job names the place it was begun at.** Gate:
  `BlockShifterTests.aMachineCarriedElsewhereLeavesItsOldPlaceAlone`.
- **What a machine was refused goes through `LeftAlone` or `RefusedPlaces`**, never into a list of its own: each is over a
  minute after it was said. Gate: `HardeningTests.aChunkThatRefusedIsAskedAgainWhileAnotherGoesOnRefusing`.
- **What works off an event asks `mayRun()`**, as the tick does. Gate:
  `ImpactDynamoTests.aDynamoHeldByRedstoneCatchesNothing`.

## Each machine

- **A world-paid generator is paid once per source**: siphons on one spawner share it (gate
  `SpawnerSiphonTests.sixSiphonsOnOneSpawnerShareOneSpawnersWorth`), weather pays only where the dimension
  has weather (gate `TeslaArrayTests.theWorldsWeatherPaysOnlyWhereTheSkyHasWeather`).
- Spawner Siphon reads generic `BaseSpawner` stats, never hardcoded vanilla values.
- Photovore eats light sources from the tag family `photovore_food`, never "anything that gives light"; its
  scan waits for an empty cache, a buffer not full and the interval, and runs at once after it ate a larder.
  It eats as its placer (`.claude/rules/saves.md`, claims).
- Hydrostatic Generator counts only STILL water above it, on an interval and on neighbour change.
- Impact Dynamo salvages nothing vanilla would not drop (`FallingBlockEntity.cancelDrop`, gate
  `ImpactDynamoTests.aBlockVanillaWouldNeverDropLeavesNothingInTheDynamo`) and saves its warm window (gate
  `ImpactDynamoTests.theWarmWindowComesBackFromASave`).
- Resonance Crusher: the frequency is derived from the recipe id, the first run calibrates, progress is keyed
  to the recipe id, the bonus yield is config.
- Crystal Charger: one crystal at a time while its rate is under a crystal a tick, then as many as the rate
  fills, up to `crystalsAtOnce`; a batch is one charge and one kind of crystal; Energy upgrades only. Gate:
  `CrystalChargerTests.aFittedChargerFillsTenCrystalsATick`.
- Surge Bank pulls and pushes from the first tick; its one-way faces keep two banks from trading energy. Banks that touch
  leak like one: levelling is no use, and use of one is use of the row. Gates:
  `SurgeBankTests.banksSideBySideLeakLikeOneAlone`, `aRowOfBanksInUseLosesNothing`.
- **A tank of a machine or hatch is a `MachineTank`**: one that holds more than its size (an upgrade out, a config
  turned down) takes nothing and loses nothing. Gate: `HardeningTests.aTankThatGotSmallerLosesNothing`.
- **What a config says of a grade goes through `MachineTier.within`**: none at all would stand still for good, a
  negative one would pay. Gate: `HardeningTests.noGradeStandsStillOrPays`.
- **A Surge Bank's face that is shut is shut from both sides.** Gates:
  `SurgeBankTests.aBankWithItsFacesShutKeepsItsChargeToItself`, `aBankWithItsFacesShutIsNotFilledFromBeside`.
- **Sums of FE a config or save names are asked for room before they are added** (`HeatPockets.regrow`). Gate:
  `HardeningTests.theLargestPocketGrowsFull`.
