---
paths:
  - "src/main/java/**/world/**"
  - "src/main/java/**/menu/AreaMachineMenu.java"
  - "src/main/java/**/menu/BlockShifterMenu.java"
  - "src/main/java/**/menu/PumpMenu.java"
  - "src/main/java/**/menu/HarvesterMenu.java"
  - "src/main/java/**/menu/ArcPylonMenu.java"
  - "src/main/java/**/client/Area*.java"
  - "src/main/java/**/client/ArcRenderer.java"
  - "src/main/java/**/gametest/AreaMachineTests.java"
  - "src/main/java/**/gametest/WorldMachineRigs.java"
  - "src/main/java/**/gametest/BlockShifterTests.java"
  - "src/main/java/**/gametest/PumpTests.java"
  - "src/main/java/**/gametest/HarvesterTests.java"
  - "src/main/java/**/gametest/ArcPylonTests.java"
---

# Machines that work in the world

The Block Shifter, the Pump, the Harvester and the Arc Pylon. Code map: `knowledge/world-machines.md`. Symo's picks:
`design/world-storage-tools.md`, sections 5 to 8. The chassis, the energy and the walkers a new machine has to pass
are in `.claude/rules/machines.md`; anything one sets or takes asks the claim (`.claude/rules/saves.md`).

- **The tier sets how large the area may be, the upgrades how fast it is worked.** `maxBatch()` and
  `ticksForOperation` do not read the tier here. An area too wide for the tier is worked as wide as the tier allows
  and kept as it was set. Gates: `AreaMachineTests.aTierMakesTheAreaLargerAndNothingFaster`,
  `AreaMachineTests.anAreaIsThereAgainWhenItsTierComesBack`.
- **A new one that looks for blocks is a `SearchingMachineBlockEntity`**: it looks a slice a tick (`positionsPerTick`),
  skips a section whose palette holds nothing it wants, and sleeps after a pass that found nothing until `AreaWatch`
  says that something in its box changed. Never a pass of its own on a timer shorter than `lookAgainTicks`. Gates:
  the `[perf]` row of `AreaMachineTests.theLargestAreaIsLookedThroughInTwoSeconds`,
  `BlockShifterTests.aBlockSetIntoItsAreaWakesIt`, `HarvesterTests.aCropThatRipensIsCutAtOnce`,
  `AreaMachineTests.aMachineThatGoesLetsGoOfItsArea`.
- **A machine works only where the blocks around the place are there too** (`LiveChunks.isThereAround`): a block that goes
  tells its neighbours, and the server read or made the chunk next door on the spot. `hasChunkAt` and `isLoaded` do not
  answer that; `getChunkNow` does. Gate: `HardeningTests.aMachineAtTheEdgeOfWhatIsLoadedLoadsNothing`.
- **A position is looked at again when its operation ends**, and what is gone by then is left out, not paid out. Gates:
  `BlockShifterTests.aBlockSomebodyElseTookMeanwhileIsNotInItsSlotsToo` and its siblings in `HarvesterTests` and
  `PumpTests`.
- **What a machine takes goes into its own slots or tank or stays where it is**: full, it stands still and says so,
  and nothing is thrown on the ground. The exceptions are a pylon's: the orbs of a full tank, and what the mob that
  filled its slots dropped past them, which it takes up again (`KEY_FELL_FOR`). Gates:
  `BlockShifterTests.withFullSlotsTheBlockStaysAndGoesOnceThereIsRoom`,
  `HarvesterTests.withFullSlotsTheCropStaysRipe`, `PumpTests.withoutRoomInItsTankTheSourceStays`,
  `ArcPylonTests.withFullSlotsItStrikesNobodyAndGoesOnOnceThereIsRoom`.
- **What lies in a machine's area is not the machine's**: it takes no item and no orb that it did not bring about
  itself (Symo, 2026-12-23: "why tf does the harvester collect dropped items?"). Gate:
  `AreaMachineTests.whatLiesInItsAreaIsLeftThere`, over all four.
- **Pump takes nothing from a pool that would run dry**: "Pump" draws from a source the game puts back (2x2, three in a
  row) or from a pool of more than `endlessPoolSources` sources and leaves the world as it was; only "Drain" takes a
  source away, and it asks the claim. Gates: `PumpTests.aPoolThatWouldRunDryIsLeftAlone`,
  `PumpTests.pumpAsksNobody`, `PumpTests.drainTakesNothingItsPlacerMayNotTake`.
- **The Harvester sows out of the harvest, in the same tick** (`HarvesterTests.whatIsRipeIsCutAndSownAgainOutOfTheHarvest`),
  and logs without leaves over them are a house, not a tree (`HarvesterTests.aHouseOfLogsIsNoTree`).   and logs without leaves over them are a house, not a tree (`HarvesterTests.aHouseOfLogsIsNoTree`), followed
  `LOGS_A_TICK` at most a tick and once for all its feet (`HarvesterTests.aHouseOfLogsIsFollowedALittleATickAndNotAgainForAWhile`). What belongs to a
  tree is `TreeFeller`'s to say, for the Arc Cutter too: read from the leaves down, so a house against the trunk stays,
  and every step but straight up and down is one of the four that wood in the leaves takes with it. Gates:
  `GearTests.aCutterBringsDownEveryKindOfTreeWhole`, `GearTests.aHouseAgainstATreeStaysWhenTheTreeGoes`,
  `GearTests.aWallAtATrunkOfFourAndAFloorAroundAFootStay`, `GearTests.aRoofAndAThickWallGoNoFartherThanABranch`,
  `GearTests.aBeamThroughTheLeavesGoesAShortWayWithTheTree`, `GearTests.aPostUnderABranchGoesWithTheTree`.
- **The pylon's button says whom an arc strikes**: hostile, all (no tame, young or named mob), everything (those and
  every player, the placer too), players only. No player with PvP off, in creative, in the three seconds
  after they come into the world (`isPrey`: nothing hurts them then, which is no claim's no), or where a claim says no, to the
  placer's blow (`AttackEntityEvent`) or to the damage of one player by another (`ArcOfNobody`). Gates:
  `ArcPylonTests.itStrikesOnlyWhomItsButtonSays`, `ArcPylonTests.everythingStrikesWhateverLivesAndPlayersOnlyPlayers`,
  `ArcPylonTests.aClaimGuardsAPlayerByTheBlowAndByTheDamage`, `ArcPylonTests.whoHasJustComeIntoTheWorldIsNotStruckYet`; `-Pcompat` only
  `FtbChunksClaimTests.aPylonStrikesNoPlayerInAClaimWithoutPvp`.
- **What a player leaves stays on the ground**, so full slots stop no arc at a player, on "Everything" as well: there it
  spares the mobs until it has room, and its window says "Output is full" while it strikes on (`ArcPylonBlockEntity.halt`;
  Symo, 2026-12-24: "we need like a text in the UI that it complaints about a full inventory"). Gate:
  `ArcPylonTests.whatAPlayerLeavesLiesOnTheGround`.
- **A kill is a player's and not its placer's** (Symo, 2026-12-24: "they should count as player kills but not the players
  kills"): `lastHurtByPlayer` is the stand-in `NOBODY`, never one with the placer's id, whose advancements it would share.
  Gate: `ArcPylonTests.aKillIsAPlayersAndNotItsPlacers`.
- **An arc at a mob has no attacker**: the damage names nobody. With a stand-in as its attacker whatever lived came for the pylon (Symo, 2026-12-23: "why does the arc pylon attrakt
  mobs?"), and piglins held it against the placer, whose id the stand-in has. Gate:
  `ArcPylonTests.nobodyItStrikesGoesForIt`.
- **A machine two blocks tall has one block entity, in its foot.** Every click, tool and break on the other half goes
  through `MachineBlock.mainPosOf` / `clicked`, never `getBlockEntity(clicked position)`. Gates:
  `ArcPylonTests.everyToolReachesThePylonThroughItsBall`, `ArcPylonTests.brokenAtEitherHalfItIsGoneAndGivesOneItem`,
  `ArcPylonTests.onePlacesBothHalvesOrNone`. HAZARD: Jade's half of it (`atItsMainBlock`) runs only in a client.
- **A test of drops keeps the mob a block from the pylon**: what falls flies off with a random push, and at the edge
  of the area it can land outside it.
- **A block laid by a machine has no player** (`LaidByAMachine`): vanilla's Pointed Dripstone asks for one and stopped
  the server. Gate: `BlockShifterTests.everyBlockCanBeLaidByAMachine`, over every block in the game.
- **What a claim refuses is taken away without its contents falling** (`AsPlayer.undo` removes the block entity
  first): the item still has them. Gate: `BlockShifterTests.aFullChestItsPlacerMayNotSetSpillsNothing`.
