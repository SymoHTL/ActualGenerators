---
paths:
  - "src/main/java/**/item/**"
  - "src/main/java/**/machine/MachineBlock.java"
  - "src/main/java/**/machine/multiblock/MultiblockEvents.java"
  - "src/main/java/**/menu/FluxCouplerMenu.java"
  - "src/main/java/**/menu/GearMenu.java"
  - "src/main/java/**/menu/ItemContents.java"
  - "src/main/java/**/menu/LockedSlot.java"
  - "src/main/java/**/client/DrillOutline.java"
  - "src/main/java/**/gametest/Wrench*.java"
  - "src/main/java/**/gametest/Flux*.java"
  - "src/main/java/**/gametest/CrystalChargerTests.java"
  - "src/main/java/**/gametest/Gear*.java"
  - "src/main/java/**/gametest/ArcSuitTests.java"
---

# Tools and items

- **An item that acts on a block hooks `onItemUseFirst`**: a block whose click opens a window consumes the click
  before `useOn`.
- **Linking Tool**: linking only; no wrench mode, no pickup mode, no mode switch. **Config Card**, cheap and early: copies and
  pastes machine AND pad settings, one component at a time (`MACHINE_CONFIG` or `PAD_CONFIG`); used at nothing it
  gives up its box, and without one it is blanked. A card that holds a pad, in the main hand, sets a corner on any
  block that is no pad (`.claude/rules/pad-networks.md`, "One pad on many machines").
- **What a card or a tool sets on a block asks what the block's own window asks** (`MachineBlockEntity.mayBeSetBy`): a
  linked Energy Injector is its network's. Gate: `PadHardeningTests.aCardSetsNoInjectorOfSomebodyElsesNetwork`.
- **The Wrench is a wrench to every other mod, and theirs is one to us**: it is in `c:tools/wrench` and answers
  `WrenchItem.ABILITIES` by name; any item of that tag, crouched on a hatch, flips the hatch's toggle
  (`MultiblockEvents.onWrenchClick`). Gates: `AutoIoTests.theWrenchSaysItIsAWrench`; `-Pcompat` only
  `WrenchTests`. HAZARD: a new tool of ours that other mods have a tag for goes into that tag; no gate.
- **A wrench, whichever mod made it, turns a machine on a click and takes it down on a crouched one**
  (`WrenchItem.click`, `MachineBlock.turn`, `MachineBlock.takeDown`): a turn is one step clockwise and asks the
  place event; a take-down asks the break event and puts the block and all it spills into the player's inventory,
  the rest on the floor; a machine somebody took down on that very event is not handed over again. A controller
  that stands, is being built or is half taken down is not turned and says which (`whyNoTurn`), nor is a hatch.
  The hatch's toggle is a USE, the switch of its own window: a claim open to use is open to it. Gates:
  `WrenchOnMachinesTests`, `BuildInterruptionTests.aControllerThatIsBuildingIsNotTurnedAndSaysSo`,
  `BuildInterruptionTests.aControllerHalfTakenDownIsNotTurnedAndSaysWhatToDo`; `-Pcompat` only
  `WrenchTests.everyModsWrenchTurnsAMachineOfOursAndTakesItDown`,
  `FtbChunksClaimTests.aStrangersWrenchLeavesAMachineInTheOwnersClaimAlone`.
  `knowledge/wrench-and-other-mods.md`.
- **Flux Crystals are several items of ONE class** (`FluxCrystalItem`), each with the standard FE item capability at
  stack size 1, optional always. What a crystal holds and how fast it moves it are ITS OWN, out of its own config
  section: ask the stack in hand, never "a crystal". Two kinds are never one stack, one batch of the Charger or one
  pile in the Coupler's output. A new crystal gets its line in the test's table. Gate: `FluxCrystalTests`. Picks:
  `design/battery-chemistries.md`, `design/world-storage-tools.md`.
- **The Flux Coupler has no buffer** and draws straight from the working crystal. In a hand it shows the crystal it
  holds (`FluxCouplerItem.shownCrystal`, an override on `SHOWN_CRYSTAL`, one picture a crystal under
  `item/flux_coupler/`). Gate: `FluxCrystalTests.theCouplerShowsEveryCrystalItHolds`. HAZARD: that the property is
  registered on the client is not gated.
- **An item-hosted menu never puts a `SlotItemHandler` over a component-backed handler** (a `SimpleContainer` with
  write-back, `ItemContents`) and re-reads the item before every click and on close (`refreshFromItem`). Gate:
  `FluxCouplerTests.aClickOrACloseAfterAPassDoesNotGiveTheCrystalItsChargeBack`.
- **An item stays where it is while its own window is open**: its slot is a `LockedSlot`, and `clicked` refuses
  `LockedSlot.isSwappedAway`, since a number key over another slot trades it away without asking its own. Gate:
  `GearTests.noItemIsTakenFromUnderItsOwnWindow` (every item of ours that opens a window).
- **The tools and the Arc Suit are as good as the Flux Crystal in them** (`GearPower.liveGrade`; -1 is no tool and leather:
  no crystal, or less in it than `Gear.least`, one block or one shot): a number of theirs is a list in the config
  section `gear` with one entry a crystal. They take FE and never give it, never wear out and take neither Unbreaking
  nor Mending. Gates: `GearTests`, `ArcSuitTests`.
- **What takes FE names its price before it is paid** (`Gear.costs`, `GearModule.costs`, in the tooltip), and a gesture that
  does nothing for want of charge says why. Gates: `GearTests.everyPieceOfGearSaysWhatItCosts`,
  `GearTests.aToolWithoutChargeIsNoToolAndSaysSo`, `GearTests.aCutterStripsAndShears`,
  `GearTests.aCutterPaysForAPumpkinAHiveAndAWolfsArmour` (they ask the tool in the hand and tell no method of the item's).
  HAZARD: a block of another mod's that asks the same way is served for nothing.
- **The game never asks a tool in creative** (`mineBlock`), so what a hit brings along goes through
  `ArcToolItem.hitInCreative` as well. Gates: `GearTests.aDrillTakesTheSameBlocksInCreative`,
  `GearTests.aCutterFellsATreeInCreative`.
- **Every block a tool takes besides the one hit is broken as the player** (`gameMode.destroyBlock`), so a claim is asked
  for each and Silk Touch counts for each; what the drill will take and what its outline shows is one
  question (`DrillReach.alongWith`). Gate: `GearTests.aClaimIsAskedForEveryBlockOfADrillAndEveryLogOfACutter`.
  HAZARD: the outline itself (`DrillOutline`) is client only and not gated.
- **An arc of the Caster jumps only to what the Arc Pylon calls a monster** (`ArcPylonBlockEntity.isMonster`), and every
  target is asked for as a sword's is. Gates: `GearTests.anArcJumpsFromMonsterToMonster`,
  `GearTests.aClaimIsAskedForEveryoneAnArcHits`. `knowledge/tools-and-suit.md`.
- **A tool that breaks more than the block hit asks whether the hit is in reach**: the game's own event comes before
  its reach check. Gate: `GearTests.aHitFromFarAwayTakesNoNeighbours`.
- **A list on an item is cut where it is made**, not only where it grows (`Tuning.MOST_KINDS`), or the item throws out
  whoever is sent it. Gate: `GearTests.aDrillThatKnowsTooManyKindsCanBeSent`.
- **The Flux Coupler charges single items only**: what one of a stack is given, all of it has. Gate:
  `FluxCouplerTests.aStackOfBatteriesIsNoGear`.
