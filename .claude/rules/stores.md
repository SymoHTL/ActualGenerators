---
paths:
  - "src/main/java/**/storage/Store*.java"
  - "src/main/java/**/storage/Flux*.java"
  - "src/main/java/**/storage/Stratum*.java"
  - "src/main/java/**/storage/LayeredTank.java"
  - "src/main/java/**/storage/TankLayers.java"
  - "src/main/java/**/storage/Depot*.java"
  - "src/main/java/**/storage/Crate*.java"
  - "src/main/java/**/storage/ItemFamily.java"
  - "src/main/java/**/storage/KeepsContents.java"
  - "src/main/java/**/recipe/RackCrystalsRecipe.java"
  - "src/main/java/**/menu/StoreMenu.java"
  - "src/main/java/**/menu/FluxVaultMenu.java"
  - "src/main/java/**/menu/StratumTankMenu.java"
  - "src/main/java/**/menu/DepotMenu.java"
  - "src/main/java/**/client/StoreScreen.java"
  - "src/main/java/**/client/FluxVaultScreen.java"
  - "src/main/java/**/client/StratumTank*.java"
  - "src/main/java/**/client/DepotScreen.java"
  - "src/main/java/**/gametest/Store*.java"
  - "src/main/java/**/gametest/PerTickStoreTests.java"
  - "src/main/java/**/gametest/ShowroomStores.java"
---

# Stores

The Flux Vault, the Stratum Tank and the Depot, with the Flux Rack, the Crate and the Flux Glass. Code map:
`knowledge/stores.md`. Symo's picks: `design/world-storage-tools.md`, sections 5 to 10. What every multiblock and
every hatch has to do is in `.claude/rules/multiblocks.md`.

- **Hatches go in the floor and the crown only, and both are casing; the walls are Flux Glass or that casing.** Gates:
  `StoreTests.aStandingStoreTakesHatchesInItsFloorAndTopOnly`,
  `StoreTests.buildLaysTheGlassCarriedThenCasingAndTheCrates`.
- **Every door reaches everything, whatever its height.** The doors are the hatches and the front of the controller,
  both ways: the one controller with a face that moves anything. Gate: `StoreTests.anyDoorOfATankGivesAnyOfItsFluids`.
- **A store's hatch holds nothing itself.** What goes in is in the store, what lay in the hatch when the store formed is
  handed over (`HatchBlockEntity.handOver`), and an auto hatch works every tick, not once a transfer pass. Gates: the
  four cases of `PerTickStoreTests`, `HatchIntakeTests.depotPullsOnlyWhatItUses`.
- **A store is never made to lose anything.** Smaller than what is in it, it keeps all of it and takes nothing; what a
  vault or a tank holds leaves on the controller, what a Depot holds stays in its Crates. Gates:
  `StoreTests.aVaultWithFewerRacksKeepsWhatItHoldsAndTakesNothing`,
  `StoreTests.aVaultsChargeLeavesOnItsControllerAndComesBack`, `StoreTests.aTanksFluidsLeaveOnItsController`,
  `StoreTests.aDepotTakenDownLeavesItsItemsInTheCrates`, `StoreTests.aDepotMadeSmallerLosesNoCrate`.
- **A block that keeps things on its item is a `KeepsContents`**: with something in it, it comes out in creative too, by
  hand, by a Resize and by a hatch swapped in. Gate: `StoreTests.aFullStoreBrokenInCreativeIsNotLost`.
- **No loot table that copies something onto the item asks the dice whether the item survives an explosion**
  (`ModBlockLootProvider.itselfCarrying`): what is in the block would be gone with it. It holds for every block of ours.
  Gate: `StoreTests.whatABlockKeepsOnItsItemOutlivesAnExplosion`.
- **What a click or a Resize hands back goes through `Inventory.placeItemBackInInventory`, or `Inventory.add`
  after asking for room**: in creative `add` alone deletes what has none. Gate: `StoreTests.aCrystalSwappedOutWithAFullBagIsNotLost`,
  `StoreTests.aDepotMadeSmallerLosesNoCrate`.
- **A metal's forms are shown ingot, block, nugget** (`ItemFamily.formAt`), in a Crate, in the Depot and at every hatch.
  Gates: `StoreTests.aCrateOnItsOwnIsADrawer`, `StoreTests.aDepotCountsAMetalAsOneAmount`.
- **There is ONE Flux Rack, with four cells** (Symo, 2026-12-23: "no its 1 rack type no?"): a better vault is other
  crystals in the same rack, never a rack for each crystal. Gates: `StoreTests.eachCellOfARackIsClickedOnItsOwn`,
  `StoreTests.aRackIsFilledOnTheCraftingGrid`.
- **The Depot's table is written once and kept along** (`DepotStock`): every change to a Crate inside goes through it, and
  nothing walks the Crates on a transfer. Gate: `StoreTests.aFullDepotStaysCheap`.
- **`ItemFamily.of` is asked on the server only**: a client has no table, so what a window or a tooltip needs is sent
  (`CrateContents.shown`, `each`). It takes a `ServerLevel` for that reason.
- **How high a fluid stands is asked of `TankLayers` alone**, by the window's gauge and by the drawing in the world.
  Gate: `StoreTests.aTanksLayersFillItsHeight`. HAZARD: the drawing itself runs only in a client.
- **A new line in a store's window is read out in `StoreTests.everyLineOfAStandingStoresWindowFits`** in both languages,
  at the largest numbers a config allows.
- **A test's store stands a tick after it is laid** (`knowledge/gametest-traps.md`): what it starts with goes into its
  hatches, racks or Crates first, and `StoreRigs.Store.at()` is asked later.
- **A Crate takes no full Crate, however it is wrapped** (`CrateContents.isInside`), and its item names what it holds
  once: a Crate in a Crate doubled the data every time. Gates: `StoreTests.aFullCrateGoesIntoNoCrate`,
  `aCratesItemNamesWhatItHoldsOnce`.
- **In creative too the Wrench hands over a store with what is in it** (`KeepsContents.inCreative`, the same as
  breaking it). Gate: `StoreTests.aFullStoreBrokenInCreativeIsNotLost`.
- **Fluid of one kind is added up with a limit** (`LayeredTank.set`). Gate: `StoreTests.aTankNeverHoldsLessThanNothing`.
