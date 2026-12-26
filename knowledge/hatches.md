---
name: hatches
description: "Input and output hatches, faces and the side panel, markers, grades that lend or hold, and each hatch's own window"
metadata:
  type: project
---

# Hatches

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

- **An item and a fluid hatch have a slot for a Filter** (2026-12-23, asked for with the stores: "hatches should be able to
  specify which fluids they output/insert"): an input hatch asks its IN side, an output hatch its OUT side, in
  `HatchBlockEntity.lets`, for the pipe at its face, for its own auto pass and for what the structure hands it. A product
  no output hatch lets through stops the machine with "Filter keeps it in" (the Geothermal Fissure Tap runs on and loses the
  brine, as with a full hatch), and an input hatch keeps no slot free for an ingredient its Filter keeps out. A hatch in
  the shell of a STORE holds nothing itself: its door is the store ([stores](stores.md)).
- **A hatch goes ONE way, and its faces have three states** (`HatchDirection` INPUT/OUTPUT on
  `HatchBlock`, thirty blocks `ModBlocks.HATCHES` by kind, direction and grade, ids
  `[grade_]<kind>_<input|output>_hatch`, the redstone hatch alone undirected; Symo 2026-09-09:
  "we have multiple item hatches but we dont know where input or output is, i guess we have to
  make input and output ones, they should be craftable to the other variant shapelessly ofc"):
  the opening behind the glyph is tinted navy with an arrow in, or rust with an arrow out (look
  C of `art/mockups/candidates/hatch_directions.png`, cut from the plain textures by
  `generate_hatch_directions.py --cut C`). A face is OFF or OPEN the hatch's own way
  (`cycleSide` flips it; for a hopper, a pipe or a pad), and the hatch has ONE auto flag
  (`HatchBlockEntity.auto()`, the chassis `SideConfig` auto bit of its kind and direction,
  saved with the sides): the panel shows the machine's IN toggle on an
  input hatch and the OUT toggle on an output one (`MachineMenu.showsAutoToggle(push)`, the
  other refused), and `autoTransfer` pulls or pushes through every open face while it is on. A
  per-face auto with a three-state face button and no toggles shipped first and was sent back
  the same night ("why did you remove the auto output/input toggle for the hatches in the
  GUI?"): a hatch in a wall has one free face, and the toggle IS the panel he asked for. The
  **Wrench** (`WrenchItem`, `onItemUseFirst`, crouch-click, Symo's ask) flips the same flag
  and answers on the action bar ("Auto input on"); any item in `c:tools/wrench` does the same
  (`MultiblockEvents.onWrenchClick`, [wrench](wrench-and-other-mods.md)). A controller says which it takes, `acceptsHatch(kind, direction)` (default: every
  direction of every kind it hands something out for; the furnace ITEM in / ENERGY out, the tap
  ENERGY and FLUID out, the array ENERGY out / FLUID in, the crude furnace ITEM both), and the
  hologram frames green only where the HELD hatch fits (`MultiblockPreviewRenderer.heldHatch`).
  Recipes: the plain pair is bricks, iron and ONE hopper round the door, the SAME items for
  both (Symo: "they should require the exact same items but in a different position", since
  the two are interchangeable), the hopper above the door for input and below it for output,
  the way a hopper feeds a chest from above and draws from below; every grade converts to the
  other direction shapelessly
  (`hatch/<id>_from_<direction>`), and the crafting ladder (`tier`, four of the metal round
  the rung below) runs for both. A hatch made out of a hatch by either keeps everything the
  one that went in carried, its fluid above all (`recipe/HatchRecipe`, 2026-12-12; gate
  `CraftingTests.aHatchCraftedIntoAnotherKeepsWhatItCarries`). Old worlds lose their hatches (pre-release, Symo's call).
  Gametests: `AutoIoTests`.
  **A hatch is a machine face and is set up in the machine's own side panel** (`HatchBlock.
  FACING` set on placement like a machine's, `HatchBlockEntity.sides` a `SideConfig`, every face
  open the hatch's way when placed, nothing auto; Symo: "copy the exact fucking configuration
  panel we already build for non multiblock structures", "the faces will be the faces of how the
  player placed the fucking block"). A plain click on an item, energy or fluid hatch opens the
  HATCH's OWN window (`HatchMenu`, a `MachineMenu` over the hatch, see "A hatch is a machine
  with its own window"; `sidePanelOpenAtStart` open at once, `supportsKind` the hatch's kind
  only, `showsAutoToggle` its direction's toggle only, `sideBlocked` from `blockedMask`, the
  SAME `BUTTON_SIDES_START` buttons routed to `cycleSide`). Faces whose
  neighbour is part of the structure are BLOCKED
  (`blockedMask`, `MachineMenu.sideBlocked`): dark in the panel, unclickable, and they hand
  out NO capability (`itemsForSide/fluidsForSide/energyForSide` null). **BOTH is drawn split** (`MachineScreen.fillMode`: input blue upper right,
  output orange lower left, no green anywhere; Symo: "no green, both should be split (like a
  triangle toast)"), on every machine's panel too. **Every hatch face wears a marker** for its
  mode (`hatch_marker_input/output/both`, cutout decals from `ConnectedCasingModel` reading the
  hatch's synced faces through `MARKERS` model data; the hatch BE syncs with the update tag and
  redraws its chunk on the client): Thermal Expansion's way, Symo's ask. Two earlier takes are
  dead and stay dead: a crouch-click cycling open/pull/push, and a one-face panel with a global
  IN/OUT. The capabilities are PER FACE and gate by that face's mode live (the chassis' sided
  wrappers over the hatch's own slots, its tank or the controller's buffer; null for a
  DISABLED or blocked face; `invalidateCapabilities` on a face change and on attach/detach),
  and the CONTROLLER's transfer pass
  runs every hatch's `autoTransfer` through the chassis hook `MachineBlockEntity.
  autoIoBeyondFaces`: pull through input faces, push through output faces, never through a
  blocked one, powered or not: **a hatch has no redstone mode** (`MachineMenu.
  hasRedstoneButton()` false on `HatchMenu`, the button undrawn, the click refused and the
  layout test dropping the box; Symo 2026-09-11: "no no redstone mode, they have the same
  autoinput/autooutput config like the machines"); one pass, one schedule, no hatch ever
  ticks. The movers are static in
  `machine/Movers` (items as the chassis always did them, energy one capped call per tick
  covered, fluids whole through `FluidUtil.tryFluidTransfer`); the energy budget is
  `hatchEnergyRate(push)`, the chassis rate. **An item input hatch's own pull takes only what
  its controller uses** (2026-12-12, `machine/multiblock/HatchIntake`, asked through
  `MultiblockControllerBlockEntity.hatchIntake`, built by each controller's `buildIntake` and
  kept until the recipes reload or the heat changes): one recipe a pass, the one whose
  ingredients the store offers most kinds of, topped up to the largest whole multiple of it
  that the store hands over and the hatch has room for; one empty slot kept for every
  ingredient nobody has brought yet (and for the Crude Blast Furnace's coal while the hatch
  holds none, coal going into one slot at most); the Annihilation Furnace's hatches take what
  it burns into every slot. Before, beside one chest of dust and blend the hatch filled every
  slot with whichever came first and the lot never started. Pipes, pads and hands still put
  anything in. Gates `HatchIntakeTests` (a test a controller, the walker
  `everyControllerWithAnItemInputHatchHasAnIntakeTest`); the picks in
  `design/hatch-directions-and-windows.md`. Jade shows the face you look at
  (`HatchStatusProvider`). **A hatch's tank leaves with it** (2026-12-12): mined, swapped or
  taken down by a Resize, its item carries the fluid in `ModDataComponents.FLUIDS`
  (`collectImplicitComponents`; the loot table copies it), the tooltip says what it holds, and
  placing it fills the tank again (`everyBlockOfOursThatHoldsAFluidGivesItBack`). Before, every
  one of the three gave a full hatch back empty. **A swap is a break and a place by the player**:
  `AsPlayer.breaking` first (a refusal leaves the wall as it was; a hatch another mod took down
  while it was asked is not handed over again), then `AsPlayer.swap` (a refusal lets the old hatch
  off as a pickaxe takes it and keeps the held one), so a claim hears both, and the player is told
  which of the three it was (`HatchTierTests.aHatchSwapTheClaimRefuses...`).
  **A held hatch swaps into a wall on a CROUCH-click** (`HatchBlockItem.onItemUseFirst`
  on a casing or a hatch of another kind, Symo 2026-09-08: a plain click places it against the
  casing like any other block, and taking the clicked block's place is the other way round: the old block comes back to the player; Symo: "when i
  have a hatch in my hand there should be a green outline where i could place it, even if there
  is already another multiblock block there"). Gametests: `AutoIoTests`.
  **Hatches come in grades** (`HatchBlock.tier()`, `ModBlocks.HATCHES` by kind and `MachineTier`,
  the plain hatch under `NONE`, twelve graded blocks registered in a loop, textures cut by
  `art/mockups/generate_hatch_tiers.py` from the plain ones; Symo 2026-09-09: "like mekanism /
  modular machinery ... for item and fluid hatches too"). An ENERGY grade LENDS: the
  controller adds up what its energy hatches lend on every validation (`sumHatchBonuses` in
  `attach`, since a hatch swapped for a better one is the same structure and the walk finds
  nothing changed) and the buffer adds it (`ServerConfig.hatchEnergyCapacity`, per tier, the
  plain hatch 0; `hatchEnergyBonus()` is the sum). An ITEM or FLUID grade HOLDS, in the hatch
  itself: `hatchItemSlots` {4,6,9,12,12} slots of `hatchItemsPerSlot` {64,128,256,512,1024},
  `hatchFluidCapacity` {8k,16k,64k,256k,1.024M} mB (the first cut lent slot room and tank
  millibuckets to the controller's own slots and tank; those went with the hatch windows).
  **A buffer is never clamped when its capacity shrinks** (`MachineEnergyStorage.setLimits` and
  `load` keep what is held; only receiving stops, and `room()` is what every intake reads, so
  an overfull buffer has none rather than a negative one): a structure coming apart for a
  rebuild, or losing the hatch that lent it most of its buffer, would otherwise lose billions on
  the spot. Energy upgrades pulled out of a plain machine keep theirs too
  (`shrinkingCapacityKeepsTheEnergyAndTakesNoMore`; it used to spill the excess).
  Input and output are separate blocks of every grade (see "A hatch goes ONE way"); the
  grade is per block, so a swap for the other direction is a swap of grade too.
  Gametests: `HatchTierTests`.
- **A hatch is a machine with its own window** (`HatchBlockEntity extends MachineBlockEntity`,
  `HatchMenu`/`HatchScreen`, `ModMenus.HATCH`; Symo, 2026-09-09 night, in game: "the hatches
  item and fluid NEED to have their own UI because i cant even input coal without automations
  and i dont want to be able to do it over the main UI since the player could add basically 50
  hatches to every multiblock"; his picks: model B, the main window loses its slots and any
  fluid, every hatch its own window, the controller line kept; built 2026-09-11). An item
  hatch holds a `MachineItemHandler` of `hatchItemSlots(tier)` slots at
  `hatchItemsPerSlot(tier)` each, a fluid hatch a `FluidTank` of `hatchFluidCapacity(tier)`,
  an energy hatch nothing: its `energyStorage()` IS the controller's while one stands (the
  window's bar, Jade's bar and `displayedEnergyRate()` read the controller). The controller
  works from views over its hatches, rebuilt on every `attach` (`clearHatches` + `sortHatch`)
  and cleared on `detach`: `inputItems()/outputItems()` (`HatchItemView`, an `IItemHandler`
  over every hatch's slots in order, plus `count`, `capacity`, `roomFor`, `take(Ingredient,
  n)`, `find`) and `inputTanks()/outputTanks()` (`HatchFluidView`, an `IFluidHandler`, plus
  `amountOf`); the view objects are made once so a reference held across a validation stays
  good, and a removed hatch is skipped. Controller windows have NO slots and NO tank (the
  furnace's `held()` is `inputItems().count()`, the tap's corium fills `outputTanks()`, the
  array's water is `inputTanks().amountOf(WATER)` and `seed` drains it). **An output hatch's
  slots only give by hand** (`HatchMenu.OutputSlot`, `mayPlace` false, and `quickMoveStack`
  refuses the player's side; Symo 2026-09-11, on "a hand may put things into an output
  hatch": "the user does it over the GUI? wtf"); an input hatch's take and give. The window: line 0 the controller's name (dark blue,
  underlined, `BUTTON_CONTROLLER` 700 opens the controller's window, "Click: open its window"
  in the tooltip) or "No structure" in red; an item hatch a grid of its slots centred on x 80
  from `SLOT_Y` 36 (`ceil(sqrt(n))` columns, 4x3 for twelve); a fluid hatch the chassis tank
  at `TANK_FILL` with "%s / %s mB" (a bucket on the block goes through `HatchBlock.useItemOn`
  -> `FluidUtil.interactWithFluidHandler` before the window, `BUTTON_TANK` on the window's
  tank as everywhere); an energy hatch the rate line and "Lends %s FE" when it lends. A hatch
  out of any structure keeps its goods and its window says so. Jade: `MachineStatusProvider`
  returns early for a hatch (the `HatchStatusProvider` face line is the hatch's),
  `MachineEnergyView` follows the hatch to its controller. Config: `hatchItemSlots`,
  `hatchItemsPerSlot`, `hatchFluidCapacity`, `hatchEnergyCapacity`, per-tier lists.
  Gametests: `HatchTierTests`, `CrudeBlastFurnaceTests` (coal and dust in the hatch's own
  first slots), `AnnihilationFurnaceTests`, `GeothermalTapTests.
  aBucketOnTheHatchesWindowTankOrOnTheHatchTakesCorium`, the array's seeding test (a
  netherite fluid input hatch in the deck: a plain one holds eight buckets and a seeding costs
  sixty-four), `MachineFrameworkTests` (five hatch windows in the layout test).

A hatch in a wall two boxes share serves one of them at a time, the one that had it first. The other passes it over,
in its buffer as well, and has it once the first is taken down (`MultiblockControllerBlockEntity.worksForAnother`,
`neighboursLookAgain`, 2026-12-26).
