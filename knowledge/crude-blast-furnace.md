---
name: crude-blast-furnace
description: "Everything registered must be craftable and the steel chain that gates the frame, then the Crude Blast Furnace itself: refractory box, no FE, no controller slots, blast_smelting recipes, steel and the Hammer"
metadata:
  type: project
---

# The Crude Blast Furnace and what it gates

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

- **Everything registered must be craftable** — `everythingTheModAddsCanBeMade` walks every
  registered item and fails the build if no crafting, crushing or blast-smelting recipe makes it.
  Machines are built from one `MACHINE_CASING` plus what says what they do (two flavour
  ingredients for the first ones, a furnace's or a plant's product for the later ones,
  `design/re-gating.md`); **the casing is four steel round a Refractory Bricks block, four a
  craft, and steel comes out of a blast furnace and nowhere else, the Crude one first**, which is the
  progression's first gate (Symo, 2026-09-09; `design/progression.md`). Until 2026-12-16 the
  centre of a machine was a Machine Frame, eight steel in a ring; it was removed on his word
  ("i think we should remove the machine frame and replace it with the machine casing"), a
  plain swap, and what that did to the cost ladder is in `design/cost-ladder.md` section 4.
  The casing, the magnet and the graded hatches are CRAFTED from that steel, never smelted: "the hatches, machine frame and machine
  casing and magnet should not get crafted in the fucking blast furnace" (Symo, in game,
  2026-09-09 night, after a first cut put them all in the furnace); upgrades are one-row
  recipes. Ingredients use `c:` tags wherever one exists.
- **The Crude Blast Furnace is the first machine** (`processing/CrudeBlastFurnaceBlockEntity`,
  `recipe/BlastSmeltingRecipe`, `design/blast-furnace.md` section 9 for Symo's calls, 2026-09-09):
  a 3x3 box of `REFRACTORY_BRICKS` (its own `MultiblockCasingBlock`, crafted from bricks round
  calcite dust) three or four tall, `sliders()` = HEIGHT alone, no FE in it at all (capacity 0,
  `energyForSide` null, `MachineMenu.hasEnergyBar()` false and `MachineScreen` paints the baked
  meter over). **The controller has no slots**: coal, dust and flux sit in the item INPUT
  hatches' own slots (`commit` reads `inputItems()` through `MultiblockRecipeInput.of`, `stoke`
  takes fuel with `HatchItemView.find`) and the steel lands in the item OUTPUT hatches
  (`deliver`; `outputItems().roomFor` bounds the batch, and what still does not fit waits in
  `pending`). **A controller broken while it works gives the charge back, never the steel**
  (`charge`, `KEY_CHARGE`, kept from `commit` until `deliver`; `dropContents` spills it, or
  `pending` once the batch is done; the fuel burnt stays burnt): until 2026-12-19 `pending`
  was filled when the batch STARTED, so a break a tick later dropped finished steel for no
  burn time (Symo, 2026-12-18: "breaking a multiblock while its working drops the finished
  output, this could be abused, it should drop the inputs"). Gates
  `aFurnaceBrokenWhileItWorksGivesTheChargeBackAndNoSteel` (seen red: "Expected iron dust on
  the floor after the controller was broken mid-lot ... to be 4, but was 0") and the walker
  `MachineFrameworkTests.everyControllerThatMakesItemsHasATestThatBreaksItWhileItWorks` (seen
  red with the furnace's line taken out of its table: "crude_blast_furnace takes an item
  output hatch and no test breaks it while it works"). **A controller says which hatch kinds it takes** (`acceptsHatch(HatchKind,
  HatchDirection)`, the finder returns null and `isShell` reads false for a refused kind, so
  the hologram marks an energy hatch in a brick wall red). Interior volume is the
  batch; the height is the draft (`ticks x minHeight / height`, a 4-tall runs a third faster).
  Fire is a burn-tick pool drawn `fuelTicksPerItem` (200) x batch at commit and refilled from
  the fuel slot only when short (`#actualgenerators:blast_fuel` = `#minecraft:coals` + coal
  block); consume-first, the lot delivered on the last tick, and **a controller that stays
  through a resize keeps the lot it took** (a same-block `setBlock` keeps the BE), which the
  balance rig learned by clearing the controller between its two boxes. **Recipes are
  `actualgenerators:blast_smelting`** with LISTS of `SizedIngredient` and `SizedFluidIngredient`
  in and `ItemStack`/`FluidStack` lists out plus `ticks` and `heat` (Symo: "the new multiblocks
  will have to support multiple inputs like 2 fluids or 1 item and 1 fluid"); the crude furnace
  fires heat 1, the EBF will fire more off the same list; `MultiblockRecipeInput.coverage`
  counts across slots, never a slot per ingredient. The furnace makes STEEL, 2 iron dust + 1
  calcite blend (1 coal dust + 1 calcite dust -> 8), and nothing else; in the crafting grid the
  magnet is 4 iron dust round redstone, the frame 8 steel in a ring, the casing 4 steel round
  refractory bricks -> 4, each graded hatch 4 of the metal round the rung below (`tier`), and
  the plain hatches are bricks and iron round the kind's item (cheap, lend nothing); the **Hammer**
  (`HammerItem`, 64 uses, `getCraftingRemainingItem` hands it back worn) makes the first dust
  from ingots, raw ore, coal and calcite so the chain bootstraps without a crusher. Balance rows
  in steel a second (`crudeBlastFurnaceRate`: 0.05 at 3x3x3, 0.125 at 3x4x3); JEI
  `BlastSmeltingCategory`; textures from `art/mockups/generate_blast_furnace_textures.py`, except the steel ingot
  (`generate_ore_textures.py`) and the hammer (`generate_steel_and_hammer.py --ship C`)
  (loose bricks plain bond, formed and panel the strapped bond).
