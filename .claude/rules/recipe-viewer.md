---
paths:
  - "src/main/java/**/recipe/**"
  - "src/main/java/**/compat/jei/**"
  - "src/main/java/**/machine/multiblock/MultiblockPlan.java"
  - "src/main/java/**/client/BoxPicture.java"
  - "src/main/java/**/client/PageDrawing.java"
  - "src/main/java/**/client/RateScreen.java"
  - "src/main/java/**/gametest/RecipePageTests.java"
  - "src/main/java/**/gametest/MultiblockPlanTests.java"
---

# Recipe pages and the calculator

Code map: `knowledge/recipe-viewer.md`. His picks: `design/recipe-viewer.md`.

- **A recipe page is laid out by `RecipePage`**, which names no class of the recipe viewer; the JEI categories
  only draw what it lays (`PageCategory`). It looks like the machine's window: gauges, an energy bar, the arrow
  at the recipe's own time, a strip that steps through the sizes. Every amount is beside its slot, nothing over
  anything. Gate: `RecipePageTests.everyRecipePageSaysEveryAmountAndDrawsNothingOverAnything`.
- **Every recipe page stands on one grid**: arrow, need and energy bar at one place on every page, slots in columns of
  at most three right beside the arrow, gauges outside them with the amount centred underneath. Only a pack's recipe
  too wide for the page moves the arrow. Gate: `RecipePageTests.everyRecipePageStandsOnOneGrid`.
- **A figure of a multiblock is asked of the machine, never worked out a second time** (`MultiblockPlan`: a
  controller that stands in no world). A new controller gets its branch in `figures` and `choices`, and its row
  in `EnergyBalanceTests` hands the plan in. What a box is made of goes through the world's own crafting recipes
  (`RawBill`). Gates: `MultiblockPlanTests` (its walker finds every controller), the `plan` reading of
  `EnergyBalanceTests`, `RecipePageTests.everyCalculatorPageFitsInEveryState`.
- **What a machine makes a minute is the ONE thing it makes** (`Choice.share`, `ChunkOres.bestShare`: a rig
  brings up several ores in turn). Gate: `MultiblockPlanTests.aRigIsReckonedAtWhatItsBestChunkBringsUp`.
- **A recipe is shown only on a machine that can be had and runs it** (`RecipePage.hasAPage`). Gate:
  `RecipePageTests.aFurnaceRecipeIsShownOnlyOnAFurnaceThatRunsIt`.
- **A list the page cuts says how many it leaves out.** Gate:
  `RecipePageTests.aBillLongerThanThePageSaysHowManyItLeavesOut`.
- **A shorter way to write a number is still that number** (810 mB once read "1B"). Gate: the number reading of
  `RecipePageTests.everyCalculatorPageFitsInEveryState`.
- HAZARD: the categories, `PageDrawing`, `BoxPicture`, clicks on a window's arrow, the crusher's "+", `RateScreen`
  and the machines drawn beside a page (a controller a pack took out is left off them) are client code; a client gametest would be the gate.
