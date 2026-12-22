---
name: ores
description: "LIVING map of the ores (lead, nickel, silver, wolframite, bauxite, rock salt): ModOres, worldgen as data, the two-layer ore model, OreTests and the reachability form of the craftable gate; the traps of testing a vein in a gametest and of fingerprinting src/generated; the texture round of 2026-12-08 (four messages until the ingots were the game's iron ingot recoloured)"
metadata:
  type: project
---

# Ores: what is built, how it is tested, and the texture round

Symo's asks and every call made for him are in `design/ores.md`. This file is the map of the
code and what went wrong on the way.

## The map

- `registry/ModOres`: a `Metal` record per ore (LEAD, NICKEL, SILVER, WOLFRAMITE, BAUXITE) with
  its ore, deepslate ore, raw lump, raw block, and the dust, ingot and block of its PRODUCT:
  the metal itself for the three that `smelts`, tungsten and aluminum for wolframite and
  bauxite (`product` is the tag's name, `productDisplay` the shown one; since 2026-12-09, with
  the Electric Blast Furnace). Its `c:` tags are methods of the record. `ROCK_SALT`, `SALT`, `SALT_BLOCK` beside them.
  `ModOres.init()` is the first line of the mod constructor. A new metal is one line there,
  a `Deposit` and its textures; loot, tags, models, recipes and the tests follow from
  `ModOres.METALS`.
- `worldgen/ModOreGeneration`: `Vein` and `Deposit` records; `runData` writes a configured
  and a placed feature per vein and ONE biome modifier per ore
  (`data/actualgenerators/neoforge/biome_modifier/<ore>.json`, `#minecraft:is_overworld`,
  step `underground_ores`). Nothing in the class runs in a game. A pack turns an ore off with
  `{"type": "neoforge:none"}` at the modifier's path.
- The ore model is `actualgenerators:block/ore`: two full cubes at the same coordinates,
  `cutout_mipped`, `#base` the game's stone or deepslate by reference and `#overlay` our
  grains. Twelve quads a block, nothing ticks.
- Recipes (`ModRecipeProvider.ores`): `cook` (smelting and blasting from dust, raw and ore),
  `crushTag` (two dust of an ore or a lump), `hammer` (one dust of a lump or an ingot),
  `packed` (nine of the TAG make our block, our block gives nine of ours). Wolframite and
  bauxite get crushing, the hammer and `packed` like the rest and no `cook`: their ingots come
  out of the Electric Blast Furnace only (`blast_smelting/<aluminum|tungsten>_ingot_from_<raw|dust>`,
  heat 2 and 3, a coal dust each; `knowledge/electric-blast-furnace.md`).

## The gates

`OreTests` (six, in every gametest run) and `CraftingTests.everythingTheModAddsCanBeMade`.
All were green on their first run, so each was seen red on a mutation, eight in one run
(2026-12-08, seven tests red, restored):

| Broken on purpose | Went red |
|---|---|
| lead's biome modifier left out | `everyOreIsLaidInEveryOverworldBiomeAndInNoOther`; the walk (lead ore, raw lead, dust, ingot, block unreachable) |
| nickel ores drop themselves | `anOreGivesItsLumpToTheRightPickaxeAndNothingToALesserOne`; the walk (raw nickel) |
| the silver block gives ten | `nineMakeABlockAndTheBlockGivesNineBack` |
| bauxite's deepslate target left out | `aVeinLaysItsOwnOreInStoneAndInDeepslateAndNothingElse`; the biome test |
| nickel's smelt-from-raw removed | `lumpOreAndDustSmeltIntoTheIngotInEitherFurnace` |
| wolframite out of `needs_iron_tool` | `anOreGivesItsLump...` ("under a lesser pickaxe dropped") |
| rock salt drops itself | `anOreGivesItsLump...` |
| a smelting recipe for raw bauxite | `nothingOfOursSmeltsWhatTheElectricBlastFurnaceIsFor` |

**The craftable gate is a walk now.** "Has a recipe" passed an item whose only recipe needs
something nobody can get. `CraftingTests.Reach` starts from every item that is not ours plus
the Corium bucket, stands the ores the overworld's biomes lay
(`OreTests.laidInTheOverworld`), and goes round until nothing new comes: a standing block
gives its loot (a netherite pickaxe, and a Silk Touch one), a block whose item is had
stands, a recipe whose every ingredient is had gives its results. A crushing recipe counts
only once the Resonance Crusher is had, a blast-smelting one once the furnace, its bricks
and both item hatches are. What it does not do:

- it does not follow fluids: a blast-smelting recipe that takes a fluid is reported as
  blocked ("takes a fluid, which this walk does not follow yet") until the walk learns them;
- under `-Pcompat` every other mod's item is in its base, so there it proves less; the plain
  and the bare run are its gate;
- an empty tag's ingredient shows a barrier stack, which is why the barrier is not in the base.

## Traps

- **A vein placed in a gametest lays nothing until the heightmap is primed.** `OreFeature`
  asks `OCEAN_FLOOR_WG`; a loaded chunk worked that map out once and `setBlock` does not
  update it. The test fills its box and calls `Heightmap.primeHeightmaps(chunk,
  EnumSet.of(OCEAN_FLOOR_WG))`. A size-17 vein reaches five blocks sideways and four up and
  down from its origin, so the box is 15x13x15 and the origin its middle; a smaller box drops
  the blocks that would touch air and the count wobbles.
- **The tests place configured features and read biome settings; no chunk is generated.**
  That the ores are in a new world is on the click list, not in a test. Looked at once by hand
  on 2026-12-12: a dedicated dev server (`./gradlew runServer`) made a new world, and the 49
  spawn chunks it saved, read back out of their region files, held all eleven ore blocks (lead
  and bauxite in all 49, Rock Salt in 47, silver in stone in 18, wolframite in stone in 6 and
  in deepslate in all 49). The Nether and the End made no chunks without a player.
  `Biome.getGenerationSettings()` is the settings AFTER biome modifiers, which is what makes
  the biome test see ours.
- **`anOreGivesItsLump...` uses the connection-less test player.** NeoForge touches
  `player.connection` only when a break is CANCELLED; another mod cancelling a break in the
  test area would be a NullPointerException there, not an assertion.
- **A whole-tree hash of `src/generated` changes on every `runData`**: each `.cache/<hash>`
  file starts with a timestamp line. Compare without the cache:
  `find src/generated -type f -not -path "*/.cache/*" | sort | xargs sha1sum | sha1sum`.
- **Another mod's recipe may answer first.** Under `-Pcompat` a smelting or packing lookup can
  return a pack mod's recipe for the same tag, so the tests assert the result's TAG
  (`c:ingots/lead`), never our item, except where the recipe is ours by id.

## The textures, and what the round cost

Four messages on 2026-12-08 ("the ingots dont look like ingots", "bro the ingots have
to be actual minecraft style ingots???", "nono touch it", "basically every mod just picks
iron and changes its color, why dont we do that?") before the ingots were what he wanted,
and a fifth, "ALL", for the raw lumps and blocks. I had read "scripted mockups from our
palette" as "every pixel drawn by us" and drew an ingot three ways. The rule that reading
came from is about other MODS' art. What holds now (`.claude/rules/art.md` has it as a rule):

- **A piece the game already has is the game's piece in our colours.** Ingot, raw lump,
  storage block, raw block: `generate_ore_textures.py` reads the game's iron ones out of
  `build/moddev/artifacts/*client-extra*.jar` and puts each shade where it falls on the
  metal's ramp (`recolour`, `on_ramp`). So it needs `./gradlew build` to have run once and
  says `NOT WRITTEN` without the jar. `METAL_PICK = "drawn"` is what was drawn by hand.
- **A file has one script that writes it.** Until 2026-12-08 the blast furnace script and the
  steel-and-hammer script both wrote `steel_ingot.png` and `hammer.png`; running the first
  would have put the first drawings back over his picks. The ore script now refuses an
  `*_ingot.png` it does not write. It was not the last: on 2026-12-13, baking his picks of the
  frame, wrench, linking tool and filter into their scripts, `generate_item_mockups.py`'s
  `main()` also wrote its first Tesla coil and capacitance cage over `generate_tesla_textures.py`'s
  picks, and an older `generate_decking_texture.py` its own Polymer Decking. Found because the
  run left six files changed besides the four; both writers removed. The class has a gate now,
  `art/mockups/check_texture_owners.py`: every `generate_*.py` run in a throwaway copy of the
  tree, a file two scripts write or one written other than committed is red, a script that
  dies is NOT RUN.
- **A sheet with the game's pixels on it goes under `build/ore-preview/`**, never
  `art/mockups/candidates/` (tracked by git).
- `python art/mockups/generate_ore_textures.py` writes after `check()`; `--preview` and
  `--candidates` add the sheets; `--selftest` breaks seven things and has to print RED seven
  times (a grain on the edge, two grains on one pixel, an overlay hiding the rock, a block
  cut at its edge, a colour outside the palette, a recoloured shade beside its ramp, an
  ingot drawn somewhere else).
