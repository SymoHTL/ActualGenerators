---
paths:
  - "src/main/java/**/logistics/**"
  - "src/main/java/**/compat/ae2/**"
  - "src/main/java/**/compat/mekanism/**"
  - "src/main/java/**/compat/StructurePorts.java"
  - "src/main/java/**/compat/*/*Compat.java"
  - "src/main/java/**/menu/LogicPadMenu.java"
  - "src/main/java/**/menu/NetworkPickerMenu.java"
  - "src/main/java/**/menu/EnergyInjectorMenu.java"
  - "src/main/java/**/menu/Filter*.java"
  - "src/main/java/**/client/LogicPadScreen.java"
  - "src/main/java/**/client/Link*.java"
  - "src/main/java/**/item/FilterItem.java"
  - "src/main/java/**/item/Link*.java"
  - "src/main/java/**/gametest/*Pad*.java"
  - "src/main/java/**/gametest/Pattern*.java"
  - "src/main/java/**/gametest/Foreign*.java"
  - "src/main/java/**/gametest/Filter*.java"
---

# Logic Pads

The code map is `knowledge/logic-pads.md`. His asks and picks: `design/pad-config.md`,
`design/pad-window.md`, `design/pads-and-ae2-patterns.md`, `design/pads-chemicals.md`. The pad's
window is in `.claude/rules/windows.md`.

Settled, not to be reopened: wireless flat pads on machine faces, linked by tool, no cable or pipe
blocks. In and Out configure independently on the same face; a fresh network carries nothing until
told; a pad is set up before it is on a network; throughput is Amount per send and Delay between
sends; Keep holds N in the target.

## The block

- **A pad is a FACE** (`PadFace`, addressed as `PadRef`), up to six in one block, waterloggable. Water
  never washes one off. Gate: `PadLifecycleTests.waterNeverWashesAPadOff`.
- **A pad that comes off drops itself and everything it held**, one pad per face.
  `LogicPadBlock.updateShape` decides the state only; what follows is `onRemove`'s. Gates in
  `PadLifecycleTests`: `breakingTheBlockAPadIsOnDropsThePadAndAllItHeld`,
  `breakingOneOfTwoBlocksAPadBlockServesDropsThatPadAndKeepsTheOther`,
  `breakingAPadBlockDropsAPadForEveryFace`. Story: `knowledge/pad-breaking-and-drops.md`.
- **A host swapped for another block takes the pad off** when the pad had something to move there and
  the new block offers nothing behind that face (`PadFace.lostItsHost`, looked at `SETTLE_TICKS` later).
  Air and anything replaceable is nothing to stand on. Gates in `PadLifecycleTests`, comes off:
  `aBlockSwappedForOneWithNothingBehindItDropsThePadAndAllItHeld`,
  `swappingOneOfTwoBlocksAPadBlockServesDropsThatPadAndKeepsTheOther`,
  `aPadDoesNotStayOnTheWaterItsBlockLeftBehind`, `aPadThatWasSavedAndLoadedStillComesOffASwappedBlock`;
  stays: `aBlockSwappedForAnotherThatHoldsThingsKeepsItsPad`,
  `aCauldronThatEmptiesAndOneThatFillsKeepTheirPads`, `aHatchSwappedForAnotherHatchKeepsItsPad`,
  `aPadOnABlockWithNothingBehindItStaysWhenThatBlockBecomesAnother`.
- **A pad waits while the block behind it is another mod's stand-in** (block tag `pad_host_stand_ins`,
  Building Gadgets' render block), asked in `PadFace.lostItsHost` and nowhere else. Gate, `-Pcompat` only:
  `BuildersToolTests.aCutAndPasteGadgetMovesARowOfSixBarrelsWithTheirPadsOn`.
- **A pad is a pad however it arrives**: by hand, a builder's stick, a gadget that sets the bare state, or
  its data loaded into a block (`LogicPadBlock.onPlace`, `LogicPadBlockEntity.matchState`). It stands on a
  machine and never on a pad (`canStandOn`); `canSurvive` is strict, since a gadget asks it first. A pad
  nobody placed belongs to the first player who links it. Data loaded into a standing pad puts it on its
  network and takes the old pad off its own; a pad cut out of the world leaves the network on the next
  pass (`loadedPads`). Gates: `PadPlacementTests`; `-Pcompat` only `BuildersToolTests`. Story:
  `knowledge/pads-and-builders-tools.md`.

## Channels and actions

- **Sixteen channels, each carrying any set of kinds, every setting per kind** (`PadChannel`). Kinds:
  items, fluids, energy, redstone, and Mekanism's chemicals only where a mod has them
  (`Chemicals.present`). A chemical has a fluid's rate, price and steps. The pads ask `ChemicalStore` and
  `Chemicals` and never name that mod. `TransferKind` constants and Filter slots are saved by number: a
  new one goes LAST. An AE2 pattern with a chemical is refused whole. Gates: `PadChemicalTests`,
  `PadPriorityTests`; `-Pcompat` only `MekanismChemicalTests`. `knowledge/pads-chemicals.md`.
- **Redstone** is free, read on every pass, and mutes every pad block while any one reads. **A pad hears
  redstone at its OWN block and nowhere else** (`LogicPadBlockEntity.hearRedstone`, `PadFace.readSignal`),
  not at the block it is on. Gate: `LogicPadTests.aPadHearsRedstoneAtItsOwnBlockAndNotAtTheBlockItIsOn`.
- **In, Out and Push each have their own redstone mode** (`PadAction`, asked through `canRun`). A fresh
  link: Out needs a signal, In and Push ignore it, all three ignore it on the redstone kind. That start is
  `PadAction.startsWith` and nowhere else. Gate:
  `LogicPadTests.inOutAndPushEachHaveTheirOwnRedstoneModeAndAFreshPadStartsWithThem`; a placed pad keeps
  its modes through a save: `PadLifecycleTests.aPadComesBackFromItsSaveAsItWas`.
- **Only Out is held to an Amount and a Delay.** A send carries the SENDING pad's Amount; a receiving pad
  takes all its block has room for (Keep still stops items, fluids and chemicals); what is pushed in through a pad's
  door is not counted at all. Gates in `ForeignInventoryTests`: `aReceivingPadTakesAllASendCarriesOfItems`,
  `aReceivingPadTakesAllASendCarriesOfAFluid`, `aReceivingPadTakesAllASendCarriesOfEnergy`,
  `aChargePushedThroughAPadIsAllSomewhereAfterwards`, `aPushIsHeldToNoPadsAmountOfItems`,
  `aPushIsHeldToNoPadsAmountOfAFluid`, `aPushIsHeldToNoPadsAmountOfEnergy`.
- **A tier is a rate, and the wait is the player's down to one tick** (`MachineTier.linkRate`,
  `linkDelayFloor`, `linkAmount`): the config's delay lists are only the wait a pad starts with; a shorter
  wait carries the rate over that wait, never more. A tier's items a tick are whole numbers. Gate:
  `LogicPadTests.aPadCanBeSetToSendEveryTickWhereAUnitATickFitsItsRate`.
- **The spread is the sending pad's own**, per channel and kind (`PadChannel.distribution`): nearest first
  (default), round robin, random, even split. Gate:
  `LogicPadTests.twoSendersOnOneChannelEachSpreadTheirOwnWay`.
- **Priority decides before the spread, under every spread** (`Receivers`, `Turns`, `WholePush.push`):
  turns and shares only among the highest priority; a lower one gets something only behind every receiver
  above it. Gates: `PadPriorityTests`, and in `PatternPushTests`
  `aRoundRobinDoorServesTheMachineOfTheHighestPriority`, `aRandomDoorServesTheMachineOfTheHighestPriority`,
  `aPatternGoesOnePriorityDownOnlyWhileEveryMachineAboveIsBusy`.
- **An even split hands a full receiver's share to the others in the same send** (`Turns`: up to `ROUNDS`
  rounds, each over those that took all they were offered): what a send can carry does not lie in the sender
  while one receiver has room. Gate: `SpreadTests`.
- Filters are an ITEM (`FilterItem`): one list, per entry IN / OUT and Allow / Block, NBT per entry, EXACT
  or TAG, edited in the filter's own window. Filter slots are ghosts; fluids drain by `FluidStack`.

## The network

- **Pads never tick, the network ticks** (`LinkNetworkManager`, one server tick event). The senders' clocks
  are the schedule: no ticker on the pad, no pass interval. **A sender that moved nothing lies quiet for
  itself** (`PadChannel.movedNothing`, `dueAt`): tried again `idleIntervalTicks` later or after a wake
  (`wakeNow`), never holding up another sender. Gates in `LogicPadTests`:
  `aPassThatComesBetweenTwoSendsCostsASenderNoSend`, `aSenderWithNothingToMoveHoldsUpNoOtherOnItsNetwork`,
  `anIdleNetworkPicksUpWhatArrivesLater`; also `BenchStationTests.theShowroomRunsOnItsOwn`.
- **Nothing about a network is computed twice while nothing changes** (`changed`, `touch`, `wake`); a
  neighbour change only wakes. Gate: `LogicPadTests.threeHundredPadsAndFiftyPushersStayCheap`.
- **Moving items, fluids and chemicals costs FE, paid by the Energy Injectors; moving energy is free** and
  runs with flat injectors (`energyTollPermille` is defined and unread). Gates:
  `ForeignInventoryTests.anEnergySendCostsTheInjectorNothing`,
  `ForeignInventoryTests.aNetworkWithAFlatInjectorStillCarriesEnergy`,
  `LogicPadTests.aNetworkWithNothingPayingForItMovesNothing`. The injector pulls energy by default. Its
  window says what THIS injector paid a tick over the last twenty (`paidOverTheLastSecond`). Gate:
  `LogicPadTests.anInjectorSaysWhatItPaidATickOverTheLastSecond`.
- A network is a named, coloured thing its maker owns (private by default, invites, transfer, operators
  count as owner). Nothing forgets a network on its own, no pad joins on its own, breaking is never
  refused. The overview is read-only and rides the opening packet.
- **Reach is the network's, never a pad's**, measured from its centre and worked out in `LinkReach` alone:
  16, doubled per range upgrade in an injector, a full slot the whole dimension, the Unbound Link Card every
  dimension, one card a network, the best injector counts. Gates in `LogicPadTests`:
  `anInjectorsRangeUpgradesDoubleTheReachOfEveryPadOnItsNetwork`,
  `everyRangeUpgradeDoublesTheReachAndOnlyTheCardLeavesTheDimension`, `aNetworkTakesOnlyOneUnboundCard`;
  `PadWindowTests.rangeUpgradesAndTheCardGoInTheNetworksInjectorByHand`,
  `PadLifecycleTests.breakingAnInjectorDropsItsReachAndTheNetworkLosesIt`.

## Labels, cards and settings

- **Same label, same network, same settings.** One `PadSnapshot` serves the label, the Config Card and the
  clipboard. Filters and upgrades come out of the player's inventory, never minted.
- **A label carries settings and filters, never an upgrade** (`PadSnapshot.labelOf`, `applyAsLabel`); a card
  or the clipboard, an explicit paste, does carry it. Gate:
  `PadWindowTests.nothingALabelDoesPutsAnUpgradeInOrTakesOneOut`.
- **A pad that lacks its label's filter is remembered and counted, and takes the filter off no other pad**
  (`LinkNetworkManager.Network.lacking`, `padsLackingAFilter`): worked out, never saved, read live by every
  window of the label. **Every door a label comes on by tells the network**: the window (`relabel`), a join
  or a chunk load (`adoptLabel`), a paste by card, flood or clipboard (`LinkNetworkManager.pasted`), data
  loaded into a standing pad, and a pad cut out of the world (`loadedPads`). Gate: `PadLabelFilterTests`.
  HAZARD, no gate: after a restart such a pad is counted only once its chunk has loaded; one whose chunk is
  not loaded when the label's filter is taken out stays counted until it loads (the guide says so); a pad
  set up by a card while on NO network forgets the filter the card named (a saved "wanted filter" would be
  the fix, his call).
- **Settings off a network the player may not use go on nowhere** (`PadSnapshot.mayBeUsedBy`). Gates:
  `LogicPadTests.settingsOffANetworkThePlayerMayNotUseGoOnNowhere`,
  `LogicPadTests.aCardInTheOffHandSetsUpAPadAsItIsPlaced`. An upgrade used crouched on a pad asks `admits`
  and changes that pad alone. Gate: `PadWindowTests.anUpgradeUsedOnAPadGoesIntoThatPadAndNoOther`.

## Moving things

- **A mover trusts the block at either end for ONE call** (`LinkTransfer`). Nothing a pad carries is ever
  destroyed: what neither end will hold is spilled at the sending pad. The details, all gated in
  `ForeignInventoryTests` (stand-ins in `ForeignInventories`), stories in
  `knowledge/pads-and-foreign-inventories.md`:
  - a simulated insert is believed for the one slot asked, never summed over a block; a simulated push
    promises one slot's answer per block and asks a block reached twice once (`promise`);
  - a deep slot is asked again while the receivers take all it gives; a block's tanks are offered one by one;
  - a receiver that took none of an item is not asked about it again in the same send (`Refusal`):
    `aFullStoreIsAskedOnceASendNotOnceASourceSlot`;
  - a receiver keeps ONE part-filled stack of an item (`topsUp`):
    `aSendTopsUpTheStackTheStoreHasBeforeStartingAnother`,
    `aPushTopsUpTheStackTheStoreHasBeforeStartingAnother`;
  - a pad with Keep counts each block once a send (`Stock`): `aPadThatKeepsAStockCountsItsBlockOnceASend`;
  - a block update behind a pad drops that face's capability caches (`blockBehindChanged`):
    `aBlockThatOffersAnotherStoreAfterABlockUpdateIsAskedAgain`.
- **A pattern pushed into a pad goes whole to ONE machine or is refused** (`WholePush`, `PadFace.pushWhole`,
  AE2's hook in `PadCraftingMachine`): all the pads a provider pushes out of are one door, every part is
  planned into one block behind their receivers (a hatch counts as its controller) before anything moves,
  and AE2's blocking counts per machine. Gates: `PatternPushTests`; `-Pcompat` only
  `CompatTests.anAe2JobOfFourAlloysGoesOnePatternEachToFourInfusersWithTwoPadsEach`.
- **Many single blocks take a pattern together when none of them is a machine for it** (`pushIntoASetup`), for
  every mod and with no mod named: a block that could hold some of every part, empty, busy or too small
  (`takesSomeOfEverything`, `mayTakeSomeOfEverythingOnceEmpty`), is a machine and the pattern waits for it; where a
  channel has none, its blocks are one setup (a core and its pedestals). The first item is seated first, on the highest
  priority, the rest nearest to that block. Never code for one mod's altar (Symo, 2026-12-24: "it has to work for
  everything not just this one thing i tested with"). Gates: `PatternAltarTests`; `-Pcompat` only `DraconicEvolutionTests`,
  `EmpowererTests`.
- **How much a block of a setup gets is its pad's Keep, and when the next craft goes in is AE2's to say** (Symo,
  2026-12-24: "that still depends on the keep setting", "our pads dont decide that"): no rule of ours about one item a
  block, an empty altar or a craft at a time; for a pattern of one single thing a Keep below its amount says "spread it"
  (`keepsLessThan`), over other mods' machines of one block too; blocking counts for the setup as for a machine. Gates:
  `PatternAltarTests.howMuchLiesOnABlockIsItsPadsKeep`, `PatternAltarTests.aPatternOfOneItemIsSpreadWhereThePadsKeepLessThanItBrings`,
  `PatternAltarTests.howMuchRunsIntoABasinIsItsPadsKeep`, `PatternAltarTests.theNextCraftIsHeldBackByThePusherAndNotByThePads`;
  `-Pcompat` only `EmpowererTests` (AE2's Lock Crafting).
- HAZARD, what a block cannot say: two setups on one channel are planned as one (one channel each); a machine whose
  slots call an ingredient invalid while it is at work looks like a block of a setup meanwhile; machines that each take
  only a part of a pattern and share a channel get it spread over them (a channel each is the way out, gate
  `PatternAltarTests.machinesWithAChannelEachAreNeverOneAltar`); a lone block of the highest priority on a channel of
  its own is taken for the core of two or more blocks that have none among them.
- **A pad on a way into a storage system works on the system, not on that block's slots** (`SystemStores`, a
  `SystemStore` a mod: `MeSystems`, `RefinedStorageCompat`, both named because Symo named them, 2026-12-24): in by
  the system's rules, Keep counts all it holds, out only what an Allow entry names and never on a public network
  (`PadFace.sourceItems`), two ways into one system are one store (`identity`). An ME Pattern Provider is no such way.
  Never ask a system for its list more than once in `SystemStores.LISTED_FOR` ticks: AE2 adds it all up each time.
  Chemicals go through the block's own slots. Gates: `SystemStoreTests`; `-Pcompat` only `SystemStoreCompatTests`.
  Story: `knowledge/pads-on-storage-systems.md`.
- **A part too big for one door of a structure is shared over its doors** (`Plan.shareOut`). Gate:
  `PatternAltarTests.aPartIsSharedOutOverTheDoorsOfOneMachine`.
- **The ports of one standing multiblock of a mod we know are one machine, and two fluids need a tank each**
  (`ForeignMachines`, a `StructurePorts` per mod: Modern Industrialization, Immersive Engineering, Oritech,
  NuclearCraft, Advanced Rocketry). Multiblocks are done by a class per mod (Symo, 2026-12-24: "multiblocks we sadly
  have todo for each mod"): each is asked which structure a port is of, never a guess by distance, and a port whose
  structure does not stand is no block of a setup (`isPort`). Gates in `PatternPushTests`: `aPatternOfAnItemAndAFluidGoesIntoOnePlantThroughItsTwoHatches`,
  `thePortsOfAnotherModsStructureAreOneMachineToAPattern`,
  `twoFluidsOfAPatternAreNotBothPlannedIntoTheOneFreeTank`, `aModThatMovedWhatWeAskIsNotAskedAgain`;
  `PatternAltarTests.machinesOfOursAreNeverTheBlocksOfAnAltar`; `-Pcompat` only `ModernIndustrializationTests`,
  `ForeignStructureTests`. HAZARD: the ports of any other mod's multiblock on one channel are one setup, two of them on
  one channel are one; the fix is a class under `compat/`.
- **Two pads on two sides of one block are two ways into ONE store** (`slotsBehind`, `tanksBehind`,
  `ForeignMachines.storeAt`): the plan is kept by the block, not by the handler a side hands out. Gates:
  `PatternPushTests.twoPadsOnOneBlockAreTwoWaysIntoOneStore`; `-Pcompat` only
  `ForeignStructureTests.twoPadsOnOneOritechRefineryAreTwoWaysIntoOneStore`. HAZARD: a block whose sides
  each show only a part of its slots, two of them the same part, is still planned as two.

## What a placed pad shows

- **A placed pad shows what it is SET to, and nothing follows a redstone signal** (`PadLook.of`, worked out
  on the server and nowhere else, sent with the update tag, never saved): its channels share the ring's
  sixteen pieces, lowest first, clockwise from the top; corners bright red where an action needs a signal or
  the pad is paused, dark red where one needs no signal. A change that is not the pad's own tells every pad
  that now looks different (`tellLooks`). Six static models tinted by a block colour: never a block entity
  renderer, never a block state. Gates in `PadLookTests`: `whatAPadDoesIsToldToItsClientsAfterEveryChange`,
  `aPadThatJoinsAndBringsAKindTellsThePadsAlreadyThere`, `aRedstoneSignalChangesNothingAboutHowAPadLooks`,
  `theChannelsAPadIsOnShareItsRing`, `thePadsTexturesAndModelsAreTheOnesItsLookTints`,
  `thePadInAHandLooksLikeAPadOnItsFirstChannel`. `knowledge/pad-look.md`.
- **The Linking Tool's lines stand clear of the plate** (`PadOverlayLayout.line`) and every plate of the
  overlay is drawn before any word (`LinkOverlayRenderer.draw`). Gate:
  `PadLookTests.theLinesTheLinkingToolWritesStandClearOfThePlate`. Through walls needs
  `RenderSystem.disableDepthTest`; pads register themselves client-side, never scan chunks.
- HAZARD: that the client draws a pad the way it was told (`onBlockColors`, the re-mesh in
  `loadAdditional`, the overlay's triangles) is client code; a client gametest would be the gate.

## Before a release, and after a change here

HAZARD: the tests among the pack's real mods run only with `-Pcompat`, by hand; CI does not run them:
`CompatTests`, `FtbChunksClaimTests`, `MekanismChemicalTests`, `ForeignStructureTests`,
`ModernIndustrializationTests`, `DraconicEvolutionTests`, `EmpowererTests`, `SystemStoreCompatTests`, `BuildersToolTests`, `WrenchTests`. A CI job with `-Pcompat` would be the
gate.
