---
paths:
  - "src/main/java/**/datagen/**"
  - "src/main/java/**/registry/**"
  - "src/main/java/**/worldgen/**"
  - "src/main/java/**/gametest/CraftingTests.java"
  - "src/main/java/**/gametest/OreTests.java"
  - "src/main/java/**/gametest/BillTests.java"
---

# Datagen, recipes, materials and ores

- **Datagen everything**: models, blockstates, recipes, tags, loot tables, both language files. Handwritten JSON only
  where datagen cannot reach (textures, custom geometry). After adding content run `runData`. Gate: the CI step
  "Generated resources are datagen's". `knowledge/datagen-drift.md`.
- **A new item or block** gets, in the same commit: a recipe, English and German names, a line in a guide page's
  `item_ids`, new lines in `frozen-ids.txt` (`-Pwriteids`), and a texture written by one script. A block of ours is in
  `minecraft:mineable/pickaxe` by the loop in `ModBlockTagsProvider`: without that tag nothing drops in survival.
- **Everything registered can be made by a survival player**, a walk from the ground up through recipes, machines and
  fluids; nothing is exempt. Gate: `CraftingTests.everythingTheModAddsCanBeMade`. **Every material of ours is used** by a
  recipe it does not come back from. Gate: `CraftingTests.everyMaterialOfOursIsUsed`. **A recipe gives nothing of ours
  back but a worn tool.** Gate: `CraftingTests.aRecipeOfOursGivesNothingOfOursBackButAWornTool`.
- **The recipe shape of a machine**: one `MACHINE_CASING` plus what says what it does (two flavour ingredients for the
  first machines, a furnace's or plant's product for the later ones). The casing is four steel round a Refractory Bricks
  block, four a craft; steel comes out of a blast furnace and nowhere else, the Crude one first. `design/progression.md`,
  `design/re-gating.md`.
- **Tags over items**: recipes take `c:` tags wherever one exists, our materials are in them. Materials are lean: one is
  registered only when a recipe needs it. A material vanilla lacks is no reason to do without
  (`knowledge/vanilla-gaps-are-not-a-reason.md`).
- **An ore is data, and everything about a metal follows from `ModOres.METALS`**: veins are `ModOreGeneration` records
  written by `runData`, one biome modifier an ore, so a pack turns one off with `{"type": "neoforge:none"}`; never a
  feature added in code. An ore drops its raw lump to the pickaxe its tag names. Wolframite and bauxite stop at the raw
  lump until the Electric Blast Furnace. Drilling recipes are left out of the bill. Gate: `OreTests`. `design/ores.md`,
  `knowledge/ores.md`.
- **A recipe of ours that costs or gives nothing is refused when it is read**, with a line in the log: a pack can write
  one, and it would run for ever. Gate: `HardeningTests.aRecipeThatCostsOrGivesNothingIsNotRead`.
