---
paths:
  - "src/main/java/**/*BlockEntity.java"
  - "src/main/java/**/machine/OversizedStacks.java"
  - "src/main/java/**/machine/NotSaved.java"
  - "src/main/java/**/config/**"
  - "src/main/java/**/network/**"
  - "src/main/java/**/registry/**"
  - "src/main/java/**/logistics/PadChannel.java"
  - "src/main/java/**/logistics/PadFace.java"
  - "src/main/java/**/logistics/PadSnapshot.java"
  - "src/main/java/**/logistics/LinkNetworkManager.java"
  - "src/main/java/**/generator/HeatPockets.java"
  - "src/main/java/**/item/ConfigCardItem.java"
  - "src/main/java/**/gametest/Saved*.java"
  - "src/main/java/**/gametest/Saves.java"
  - "src/main/java/**/gametest/Frozen*.java"
  - "src/main/java/**/gametest/FtbChunksClaimTests.java"
  - "frozen-ids.txt"
  - "frozen-save-keys.txt"
---

# Saves, frozen names, payloads and claims

## Saving

- **A field that changes what a block does comes back from a save, or says why not** (`@NotSaved("why")`). What a
  block reads off the world is read again after a load, never only on a neighbour change. Gates:
  `SavedFieldTests.everyFieldOfABlockEntityComesBackFromASaveOrSaysWhyNot`,
  `SavedFieldTests.everyBlockThatHearsRedstoneHearsItAgainAfterALoad`,
  `ResonanceCrusherTests.anOperationKeepsItsProgressThroughAReload`. `knowledge/saved-fields.md`.
- **A stack goes into a save and out through `OversizedStacks`, never `ItemStack.save` / `parse`**: vanilla's codec
  throws past 99, and a load that throws drops the block entity without a crash. Gates: `Saves.survivesASave` on
  every balance row, `MachineFrameworkTests.everyBlockEntityOfOursComesBackFromASave`, `checkStacksAreSavedOneWay`.
  `knowledge/oversized-stacks-in-saves.md`.

## Frozen names (since 2026-12-21, the day his world started)

- **An id, a block state value, a config key or a save key is only ever ADDED.** A config key no longer used stays
  defined, its comment saying so. Ids, state values and config keys with their type are lines of `frozen-ids.txt`:
  gate `FrozenIdTests.everyIdAWorldKeepsIsInTheFrozenListAndStillRegistered` (`-Pwriteids` rewrites the list and
  fails). Save keys (a `KEY_` constant, never a literal), codec field names and `SavedData` names are lines of
  `frozen-save-keys.txt`: gate `checkSaveKeysAreFrozen` (`./gradlew build -Pwriteids`). Gate for the rest: the CI step
  "Frozen lists only grow". `knowledge/frozen-ids.md`.
- HAZARD, what the lists do not see: a save key that changes its TYPE (an int read as a long is 0); an enum saved by
  its ordinal being reordered (a pad's spread, the redstone modes, `TransferKind`): new constants go last; a config
  key whose meaning or unit changes needs a NEW name, since an existing toml keeps its old number
  (`knowledge/stale-server-config.md`).

## Between client and server

- **What a client sends is checked as if it were a click**: a payload finds its window through
  `ModNetwork.openWindow`, never by reading `containerMenu`, and a window acting on a network asks the network as it is
  NOW (`mayChange`). What it carries is made savable on the way in (`asSentByAClient`). Gates:
  `checkPayloadsFindTheirWindowThroughModNetwork`,
  `LogicPadTests.aPickerLeftOpenByAGuestTakenOffTheNetworkChangesNothing`,
  `FilterTests.anEntryAClientSendsIsOneTheSaveCanWrite`.
- **A thing a client names is looked at before anything reads it** (`FromClient`: its size, how deep it nests, and that
  it comes back from a save as it was); past that it stands on the list without its data, and a Filter that would weigh
  more than half a MiB takes no more. A new payload or text that brings a stack, a component or NBT goes through it. Gates in
  `FromClientTests`: `aThingNobodyCouldKeepStandsOnTheListWithoutItsData`, `everyHonestThingComesThroughWhole`,
  `aFilterTakesEntriesUntilItIsTooHeavy`, `aTextOfBracketsIsNoPad`, `aPadsTextComesBackWholeAndBringsNothingElse`.
- **A click whose answer looks through a box of blocks or walks a wall of pads asks `Costly.allows`**: eight of them a
  player a tick, the rest unanswered until the next. Gate: `PadAreaTests.pressesWithoutEndAreLookedAtAFewTimesATick`.
- **What a block tells clients fits what a client reads of one block, 2 MiB** (`ClientTag.fitted` in every `getUpdateTag`; a pad
  tells no Filters at all): it goes with the chunk, so one block over it throws out whoever comes near, again at each
  login. Gates in `ClientTagTests`: `whateverLiesInABlockAClientCanReadItsChunk` (every block of ours that tells
  clients of its items, full), `onlyTheBiggestIsLeftOutOfWhatAClientIsTold`. HAZARD: the limit is a block's; many such
  blocks in one chunk together have 8 MiB for the whole packet, and nothing counts that.
- **A changed wire form raises the protocol version** in `ModNetwork` (now "6"): a stream codec of a component or a
  payload, or a window's container data. HAZARD: no gate; a frozen list of the wire forms would be one.

## Claims

- **Anything that changes the world for a player asks the claim AS that player**, through `AsPlayer` (`mayInteract`,
  then the place or the break event). The Photovore eats as its placer (`KEY_PLACER`), the card's flood asks for
  every pad (`mayTouch`), a hatch swap is a break and then a place, a bucket on a furnace's floor is a place or a
  break, the machines that work in the world act as their placer. A claim open to everyone's USE still refuses all of them. Gates:
  - asked at all: `PhotovoreTests.eatsNothingItsPlacerMayNotBreak`,
    `LogicPadTests.theCardsFloodAsksTheClaimOfEveryPadItReaches`,
    `HatchTierTests.aHatchSwapTheClaimRefusesToBreakLeavesTheWallAsItWas`,
    `HatchTierTests.aHatchSwapTheClaimRefusesToPlaceGivesTheOldHatchBack`,
    `AnnihilationFurnaceTests.aBuildAsksPermissionForEveryBlock`,
    `AnnihilationFurnaceTests.aClaimIsAskedForTheFluidOnAFurnacesFloor`,
    `BlockShifterTests.itBreaksNothingItsPlacerMayNotBreak`, `BlockShifterTests.itPlacesNothingWhereItsPlacerMayNot`,
    `BlockShifterTests.itSwapsNothingItsPlacerMayNotBreak`, `BlockShifterTests.aSwapThatMayBreakAndNotPlaceSpendsNoBlock`,
    `PumpTests.drainTakesNothingItsPlacerMayNotTake`, `HarvesterTests.itCutsNothingItsPlacerMayNotBreak`,
    `ArcPylonTests.itStrikesNobodyItsPlacerMayNotHit`; `-Pcompat` only `FtbChunksClaimTests` (its
    players are exactly `ServerPlayer`: Architectury counts a subclass as a fake player);
  - a refusal told to no neighbour: `WrenchOnMachinesTests.aRefusedTurnIsToldToNoNeighbour`;
  - a block that is set does nothing before it may stand, and everything it brings is asked about in one event (a bed's
    head, `rest` of `AsPlayer.place`): `AsPlayerTests.aRefusedBlockHasDoneNothing`,
    `AsPlayerTests.aBlockOfTwoPartsIsAskedAboutWhole`, `AsPlayerTests.aBlockOfTwoPartsIsRefusedOverTheWorldsEdge`,
    `BlockShifterTests.aBedItsPlacerMayNotSetWholeStaysInItsSlots`; a placing that runs inside another one leaves its
    notes alone: `AsPlayerTests.aPlacingInsideAnotherOneLeavesItsNotesAlone`;
  - a block another mod took on the break event is not paid out twice:
    `HatchTierTests.aHatchSomebodyElseTookDownMeanwhileIsNotHandedOverAgain`,
    `AnnihilationFurnaceTests.aWallSomebodyElseTookDownMeanwhileIsNotHandedOverAgain`,
    `AnnihilationFurnaceTests.lavaSomebodyElseTookMeanwhileIsNotInTheBucketToo`,
    `PhotovoreTests.aLightSomebodyElseTookMeanwhileIsNoMeal`,
    `BlockShifterTests.aBlockSomebodyElseTookMeanwhileIsNotInItsSlotsToo`,
    `HarvesterTests.aCropSomebodyElseTookMeanwhileIsNotInItsSlotsToo`,
    `PumpTests.aSourceSomebodyElseTookMeanwhileIsNotInItsTankToo`;
  - a click that is refused, or finds the block gone, says which of the two (`Break.sayWhyNot`): the same tests of
    the hatch swap, the furnace's floor and `WrenchOnMachinesTests.aMachineSomebodyElseTookDownMeanwhileIsNotHandedOverAgain`.
