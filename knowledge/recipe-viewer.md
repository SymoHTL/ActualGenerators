---
name: recipe-viewer
description: "The JEI pages as built on 2026-12-22: pages that look like the machine's window, the multiblock calculator and its goal, what each figure is read off, the viewer's slot pool, and what no gametest sees"
---

# The recipe viewer's pages and the calculator

Symo, 2026-12-22: "1 JEI multiblock tier calculator / 2 JEI genereally better UI, compare ours
with like mekansim and so on". The comparison, the sheet and the picks ("A: our window", "One size
+ tabs", "Reverse calculator") are `design/recipe-viewer.md`.

## Who does what

| Class | What it is |
|---|---|
| `recipe/RecipePage` | the layout of a recipe's page: gauges for fluids, an energy bar, the arrow, the size strip under a multiblock's |
| `recipe/Worth` | the pages of the machines that eat things: Annihilation Furnace, Photovore, Enchantment Combustor, the Crude Blast Furnace's fuel, the tap's brine |
| `machine/multiblock/MultiblockPlan` | a multiblock on paper: a size, coils, upgrades; its blocks and its figures |
| `recipe/RawBill` | what a box's blocks are crafted out of, down to ingots and bricks |
| `recipe/Calculator`, `recipe/CalculatorPage` | what a player has set, and the layout of it |
| `client/PageDrawing`, `client/BoxPicture`, `client/RateScreen` | the drawing, the box in 3D, the Goal's window |
| `compat/jei/` | puts ingredients into the cells and passes clicks on; no figure and no coordinate of its own |

Everything above `client/` names no class of the viewer, so gametests lay out every page on a
server.

## The plan asks the machine

`MultiblockPlan` holds a controller that stands in no world and asks it: `previewBounds`,
`wantedAt`, `shellState`, `batchFor`, `ticksAtHeat`, `MachineTuning`. No figure is written a
second time. Two gates hold it to the world: `MultiblockPlanTests.
everyBoxIsBuiltOfExactlyWhatItsPageLists` gives a player exactly the listed blocks and presses
Build, and the `plan` reading of `EnergyBalanceTests` compares the page's FE/t with what the
running machine's buffer saw, bare and fitted.

"Made of" goes through the crafting recipes the WORLD has, so a pack's rewritten recipe shows
the pack's ingredient. Whole crafts, and what a craft leaves over goes into the next one. A
controller whose recipe a pack took out has no calculator, and a page only it runs is not
registered.

The goal (`MultiblockPlan.smallestFor`): the smallest box that reaches the rate with everything
in it, then the coolest coils, then the least FE a tick, then the fewest upgrades. Past the
largest box the page says how many of them it takes.

Left out on purpose: energy upgrades (they widen a buffer and change no rate) and a chunk's own
heat pocket (that is the Thermal Probe's to tell; the page says "while the heat below it lasts").

A Drilling Rig's ore is reckoned at the most a chunk can have of it (`ChunkOres.bestShare`, the
choice's `share`), and the page says "Up to 50% of the ore" in the Overworld and "Up to 67%" for quartz and gold in the Nether. Until 2026-12-23 the page gave a rig
the whole of what it brings up as the one ore picked, 1.5 to 10 times too much, and every test
was green: the calculator was compared with the running machine for FE only. Found by an
acceptance judge reading the code; gate `MultiblockPlanTests.aRigIsReckonedAtWhatItsBestChunkBringsUp`
(red: "12 of 12 ores are reckoned wrong").

## The grid

`RecipePage` has one set of places: the arrow in the page's middle column, slots counted outward from it in
columns of three, gauges beyond the slots. A side is laid outward from the arrow (`side`) and then put in its
place (`shift`), so how much stands on one side cannot move the other. The first layout centred the whole row
on the page, and every recipe with another number of things put the arrow somewhere else: five places over 104
pages, seen by no test because each page alone was right. `everyRecipePageStandsOnOneGrid` compares the pages
with each other.

## Traps met

- **A page that cuts a list says so.** The Blocks tab has 28 slots; a pack whose recipes make a
  wall out of more kinds of things lost the rest without a word. The heading says "Made of (+3)"
  now — gate `RecipePageTests.aBillLongerThanThePageSaysHowManyItLeavesOut`.
- **A pack that takes a furnace out leaves its recipes behind.** With the Electric Blast Furnace's
  recipe gone, tungsten stood on the Crude Blast Furnace's page. `RecipePage.hasAPage` asks the
  furnaces that can be had — gate `RecipePageTests.aFurnaceRecipeIsShownOnlyOnAFurnaceThatRunsIt`.
- **A rounded unit is another number.** 810 mB a minute was written "1B" once "810 mB" did not
  fit its 29 pixels: the short form rounded to whole buckets. The text walkers were green, since
  the line fitted; it was seen in a picture of the page. `RecipePageTests` now reads every form a
  rate can take back as a number and asks that it is the rate to a tenth (red before the fix,
  2026-12-22: "product 1 may read "0B" and is 10 mB").
- **A JEI page is fixed once it is laid out**, and the calculator's is not. Its slots are a pool
  of `CalculatorPage.MOST_SLOTS`, made once with nothing in them and dealt out again after each
  press (`CalculatorCategory.Dealt`): `clearDisplayOverrides()` BEFORE `createDisplayOverrides()`,
  which keeps an acceptor that is there; a slot out of use is moved off the page.
- **JEI asks before it presses** (`IJeiUserInput.isSimulate`): an input handler that acts on the
  question acts twice.
- German is wider: "Solange Wärme / im Boden ist" stands for a sentence that did not fit, and the
  rate boxes grew from 26 to 29 pixels.

## Cost

A page is laid out after a press and kept. `BoxPicture` walks the box once a press (the largest
Tesla Array is the worst, about fifty thousand positions) and bakes it into one `VertexBuffer`; a
frame is one draw call. The buffers go on logout and when the models are baked again. Nothing
runs while no page is open, and nothing is sent.

## Not seen by any test

The viewer's side: `compat/jei`, the drawing, the box picture, a click on a window's arrow, the
"+" on a crushing page and the Goal's window are client code no gametest loads. The clicks are in
`TODO.md`, "In game, not yet seen".
