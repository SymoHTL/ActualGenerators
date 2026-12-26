---
paths:
  - "src/main/java/**/logistics/LinkNetworkManager.java"
  - "src/main/java/**/logistics/LinkReach.java"
  - "src/main/java/**/logistics/PadSnapshot.java"
  - "src/main/java/**/logistics/PadRun.java"
  - "src/main/java/**/logistics/PadSites.java"
  - "src/main/java/**/logistics/PadSupply.java"
  - "src/main/java/**/logistics/PadSurvey.java"
  - "src/main/java/**/item/PadArea.java"
  - "src/main/java/**/menu/PadArea*.java"
  - "src/main/java/**/client/PadArea*.java"
  - "src/main/java/**/gametest/PadAreaTests.java"
  - "src/main/java/**/logistics/Network*.java"
  - "src/main/java/**/logistics/Sharing.java"
  - "src/main/java/**/logistics/Teams.java"
  - "src/main/java/**/compat/ftbteams/**"
  - "src/main/java/**/menu/Network*.java"
  - "src/main/java/**/menu/EnergyInjectorMenu.java"
  - "src/main/java/**/client/Network*.java"
  - "src/main/java/**/item/ConfigCardItem.java"
  - "src/main/java/**/gametest/PadLabelFilterTests.java"
  - "src/main/java/**/gametest/PadNetworkTests.java"
---

# Pad networks, reach, labels and cards

The pads themselves: `.claude/rules/pads.md`. The code map is `knowledge/logic-pads.md`; his asks and picks are in
`design/pad-config.md` and `design/pads-many-machines.md`.

## The network

- **Pads never tick, the network ticks** (`LinkNetworkManager`, one server tick event). The senders' clocks
  are the schedule: no ticker on the pad, no pass interval. **A sender that moved nothing lies quiet for
  itself** (`PadChannel.movedNothing`, `dueAt`): tried again `idleIntervalTicks` later or after a wake
  (`wakeNow`), never holding up another sender. Gates in `LogicPadTests`:
  `aPassThatComesBetweenTwoSendsCostsASenderNoSend`, `aSenderWithNothingToMoveHoldsUpNoOtherOnItsNetwork`,
  `anIdleNetworkPicksUpWhatArrivesLater`; also `BenchStationTests.theShowroomRunsOnItsOwn`.
- **Nothing about a network is computed twice while nothing changes** (`changed`, `touch`, `wake`); a
  neighbour change only wakes. Gate: `LogicPadTests.threeHundredPadsAndFiftyPushersStayCheap`.
- **A chunk that is only still in memory is not there** (`LiveChunks.isThere`, `followChunks`): nothing in it ticks and
  nothing moved there is sure to be saved, though `isLoaded` says yes. Its pads and injectors stop with it and are looked
  at again when it comes back. The block a pad sits on can be in such a chunk while the pad is not: then the pad is away
  too (`PadFace.hostIsThere`). Nor does a network work in the last ring of loaded chunks (`LiveChunks.isInside`): a chest
  filled there loads the chunk beyond. Whether a place is there is asked of `LiveChunks` alone, never of the level. Gates:
  `PadHardeningTests.aChunkThatOnlyStaysInMemoryIsNotWorkedIn`, `PadStateTests.aPadOnABlockThatOnlyStaysInMemoryMovesNothing`,
  `aSendAtTheEdgeOfTheLoadedWorldLoadsNothing`, `checkChunksAreAskedOneWay`.
- **A redstone level is set at once, and told where everything around is there** (`LiveChunks.tellAround`, `tellOfSignal`;
  a hatch the same): vanilla's word to the neighbours loads the chunk beyond the edge. What is owed is saved and said on a
  block tick. Gates: `PadStateTests.aSignalAtTheEdgeOfTheLoadedWorldLoadsNothing`,
  `aHatchesSignalAtTheEdgeOfTheLoadedWorldLoadsNothing`, and the
  build check `checkChunksAreAskedOneWay`.
- **A network keeps only what says it is on it**: a pad or an injector loaded back with another network's id is dropped from
  the old list (`loadedPads`, `loadedInjectors`), and a wake during a pass is a pass on the next tick, never lost. Gates in
  `PadStateTests`: `aPadThatCameBackOnAnotherNetworkIsOnThatOneAlone`, `aLevelGoesOnOverASecondChannelAtOnce`,
  `aChunkThatWasAwayBetweenTwoPassesIsHeardOf`.
- **A window opened at a pad or an injector closes when that is gone** (`LinkedPlace`, for the picker, the overview, the pad's
  and the injector's window), and a press in the picker names the list it was made on (`NetworkPickerMenu.pressOf`): one on a
  list that has moved on does nothing. Gates in `PadStateTests`: `theWindowsOfABlockCloseWhenItIsGone`,
  `aRowPressedOnAnOldListDoesNothing`.
- **What a player can add to the save has an end**: 100 networks with nothing on them a player, 256 labels a network
  (one nothing wears is forgotten first), and one damaged network costs no other. Gates in `PadHardeningTests`:
  `nobodyFillsTheSaveWithEmptyNetworks`, `aNetworkForgetsLabelsNothingWears`, `oneDamagedNetworkCostsNoOther`.
- **A pad is told what changed once, however many pads changed it** (`quietly`, `settle`), and a clock beside a pad that
  minds no redstone sorts nothing. Gates in `PadHardeningTests`: `aPadThatStaysIsToldOnceWhenManyLeave`,
  `aClockBesideAPadThatMindsNoneSortsNothingAgain`, `aPadThatComesBackGivingRedstoneIsLookedAt`.
- **Moving items, fluids and chemicals costs FE, paid by the Energy Injectors; moving energy is free** and
  runs with flat injectors (`energyTollPermille` is defined and unread). Gates:
  `ForeignInventoryTests.anEnergySendCostsTheInjectorNothing`,
  `ForeignInventoryTests.aNetworkWithAFlatInjectorStillCarriesEnergy`,
  `LogicPadTests.aNetworkWithNothingPayingForItMovesNothing`. The injector pulls energy by default. Its
  window says what THIS injector paid a tick over the last twenty (`paidOverTheLastSecond`). Gate:
  `LogicPadTests.anInjectorSaysWhatItPaidATickOverTheLastSecond`.
- A network is a named, coloured thing its maker owns (private by default, invites, transfer, operators
  count as owner). Nothing forgets a network on its own, no pad joins on its own, breaking is never
  refused.
- **What a network moves is counted only while somebody has its overview open** (`NetworkTraffic`,
  `LinkNetworkManager.watch`): every new way to move something writes down what ARRIVED, once, where `traffic()` is not
  null, and never for a simulated push. Gates in `PadOverviewTests`: `aNetworkIsCountedOnlyWhileSomebodyLooks`, one test
  a kind for sends and for pushes, `aWholePatternPushedIsCounted`; `anOpenOverviewCostsLittle` is the [perf] row.
- **The overview's pads go over in parts, and after that only what changed** (`NetworkOverviewMenu.lookAtPads`), never the
  whole list in the opening packet. Gate: `PadOverviewTests.thePadsComeInPartsAndThenOnlyWhatChanged`.
- **Looking at a pad loads no chunk.** Whatever reads the block a pad sits on, its signal or its comparator for a window asks
  first whether that chunk is there (`PadFace.standsOn`, `LogicPadBlockEntity.powerHere`): a pad's own chunk can be the last
  one loaded. Gate: `PadOverviewTests.aPadAtTheEdgeOfTheLoadedWorldLoadsNothing`.
- **A pad's window opened from the overview asks what a click at the pad asks** (the network, the claim, the dimension, a
  loaded chunk) and closes with the network, the pad and the viewer's distance from the block they opened the overview at;
  the client draws it from a stand-in the server tells. Gates in `PadOverviewTests`: `aPadsWindowDoesNotOpenPastAClaim`,
  `aPadsWindowOpensFromItsRowAndLeadsBack`, `aPadsWindowFromAfarShowsWhatTheServerTellsIt`,
  `theOverviewClosesForAGuestTakenOffTheNetwork`.
- **A network is private, its owner's team's or public** (`Sharing`; who is in a team is asked through `Teams`
  alone, FTB Teams behind it, allies not). A Team network admits like an invite and counts as trusted, never as public. Who
  leaves the team is off it, pads and all; **while nobody can say who is in a team, nothing comes off**
  (`Teams.unknown`): the mod gone for a day must not strip a base. Gates in `PadNetworkTests`:
  `aTeamsNetworkIsForItsOwnersTeamAsLongAsTheyAreInIt`, `aTeamsNetworkKeepsItsPadsWhileNobodyCanSayWhoIsInIt`,
  `whoMayUseANetworkComesBackFromTheSave`; `-Pcompat` only
  `FtbChunksClaimTests.aTeamsNetworkIsForItsOwnersFtbParty`.
- **Only the owner renames a network, and its id never changes** (`LinkNetworkManager.rename`). The picker's search is
  worked out in `NetworkPickerMenu` (`found`, `enterJoins`), so that a test can ask it. Gates in `PadNetworkTests`:
  `aNetworksOwnerGivesItAnotherName`, `theSearchInThePickerFindsNamesAndOwners`.
- **Reach is the network's, never a pad's**, measured from its centre and worked out in `LinkReach` alone:
  16, doubled per range upgrade in an injector, a full slot the whole dimension, the Unbound Link Card every
  dimension, one card a network, the best injector counts. Gates in `LogicPadTests`:
  `anInjectorsRangeUpgradesDoubleTheReachOfEveryPadOnItsNetwork`,
  `everyRangeUpgradeDoublesTheReachAndOnlyTheCardLeavesTheDimension`, `aNetworkTakesOnlyOneUnboundCard`;
  `PadWindowTests.rangeUpgradesAndTheCardGoInTheNetworksInjectorByHand`,
  `PadLifecycleTests.breakingAnInjectorDropsItsReachAndTheNetworkLosesIt`.

## One pad on many machines

`knowledge/pads-on-many-machines.md`; his picks in `design/pads-many-machines.md`, 1. All gates in `PadAreaTests`.

- **Two clicks and a button**: a card that holds a pad sets the first corner, then the last one, and the window
  (`PadAreaMenu`) opens by itself; the corners stay on the card (`PadArea`) until it is used outside the box, at nothing,
  or copies something. Gates: `aCardUsedOnTheFirstAndTheLastMachineOpensItsWindow`,
  `theCornersStayOnTheCardUntilItIsUsedElsewhere`, `aBoxOverTheLimitIsRefusedAndSaysSo`, `aFinishedBoxOverTheLimitDoesNotOpenAgain`,
  `aCardOffSomebodyElsesNetworkSetsNoCorner`, `theWindowShutsWithoutTheCardInTheHand`.
- **A pad goes on whole or not at all** (`PadRun`): what it takes is there before it is placed, paid from the inventory and
  then from the first system that is on among those the network's pads stand on (`PadSupply`), never on a Public network, and a
  set Filter is never taken for a blank one. Creative pays nothing and gets nothing back. Gates:
  `everyMachineInTheBoxGetsThePadOnTheCard`, `onlyWholePadsArePlaced`, `creativePaysNothing`,
  `whatTheInventoryLacksComesOutOfTheNetworksSystem`, `aSystemThatIsOffIsPassedOverForTheNext`.
- **Paid is what was taken, never what a system holds or promised** (`PadSupply.paying` takes it all in hand, then the pad is
  set up out of that): a storage that only takes in shows things it gives nobody, and pads came out of it for nothing.
  Gates: `whatASystemOnlyTakesInPaysForNoPad`, `aSystemThatDoesNotGiveAfterAllPaysForNoPad`.
- **What a card or the clipboard carries has a size limit** (`PadSnapshot.fitsOnACard`): a client that is sent a tag over
  2 MiB is thrown out, and everybody who sees the card with it. Gate: `aPadWithTooMuchInItsFiltersIsNotCopied`.
- **Every spot is asked as a hand's placing is** (`AsPlayer`), a pad that stands there as a right-click on it and of its
  network; each kind of refusal is counted apart. A place taken back after a refusal drops nothing
  (`restoringBlockSnapshots`). Gates: `aClaimIsAskedForEverySpotAndNothingIsMinted`,
  `padsThatStandThereAreSetUpOnlyWhereThePlayerMay`, `aPasteSaysWhyItLeftAPadOut`.
- **Take Off is Place undone**: only pads on the card's network, only the face on the lit side, and all they held goes back.
  Gate: `takeOffGivesBackWhatPlaceTook`.
- **What the window says is counted before a press** (`PadSurvey`): free, standing, no room, not loaded, out of reach with
  the new ones on. Gates: `theWindowCountsWhatStandsBesideTheMachines`, `padsThatWouldBeOutOfReachAreCountedOldOnesToo`,
  `everyLineOfTheWindowFitsItsPlace`.
- **Sixteen pads a tick, and a network tells its pads of its middle once a second meanwhile** (`LinkNetworkManager.quietly`):
  whatever sets up pads in bulk goes through it. The [perf] row: `aRunOfTwoThousandPadsStaysCheap`. A run ends with
  its player: `aRunStopsWhenToldToOrWhenThePlayerLeaves`.
- HAZARD: the box in the world (`AreaPreviewRenderer`) and the window's drawing are client code no test loads.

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
- **The labels of one player weigh at most `LinkNetworkManager.MOST_LABELLED` together**, over all their networks:
  labels nobody wears make room, the oldest first. Settings there is no room for change no label and forget none: the
  pad keeps them, leaves its label and the player hears it (`leaveLabel`). Gate:
  `PadHardeningTests.aPlayersLabelsWeighNoMoreThanASaveCarries`.
- **A label going out is read once** and handed to every pad (`PadSnapshot.applyAsLabel` with the parts), and a window
  hands on at most eight changes a tick, the rest together in the next (`Costly`, `publishOwed`): the game calls
  `broadcastChanges` after every click, so "once a tick" there asks for the tick. Gates:
  `PadHardeningTests.aLabelsFilterIsReadOnceForAllItsPads`, `aStormOfClicksGoesOutOnce`.
- **Pads and injectors in a dimension the world no longer has are off their network** when the server starts; they
  join again if it comes back. Gate: `PadHardeningTests.aNetworkForgetsADimensionThatIsGone`.
