---
name: integrations
description: "compat/<mod> integrations: soft dependencies only, GuideME as data, JEI, Jade providers and bars"
metadata:
  type: project
---

# Integrations

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

- **The versions we build on are the pack's** (2026-12-12): NeoForge 21.1.236, JEI 19.27.0.346,
  Jade 15.10.5 and GuideME 21.1.17, read off Infinity Legacy II's instance. The jar had been built
  on NeoForge 21.1.249, JEI 19.51, Jade 15.11.0 and GuideME 21.1.22 and claimed `[21.1.0,)`, so a
  method added after the pack's versions would have been a `NoSuchMethodError` in his world and
  nowhere else. Compiled and run on the pack's versions the same day (401 plain, 467 among the
  pack's mods, all green), then made the build's own: every run, CI and the jar use them, and
  `neo_version_range` starts at `neo_version` — gate `checkTheLoaderRangeStartsWhereItWasBuilt`
  in `./gradlew build` (red for `[21.1.0,)` against 21.1.236). The README's table and the
  CHANGELOG still said 21.1.249 the next day; `checkTheDocsNameTheNeoForgeItIsBuiltOn` holds them
  to `neo_version` since (red on those two texts: the README named 21.1.249, the CHANGELOG named
  no 21.1.x at all, "NeoForge 21.1 (built against 21.1.249"). That the versions in
  `gradle.properties` are the pack's is not gated: read them off the instance's `mods` folder and
  `minecraftinstance.json` before raising one.
- **Sodium and Iris are in the pack** (Sodium 0.8.12, Sodium Extra, Iris 1.8.14-beta.1,
  ImmediatelyFast, ModernFix; read off the instance 2026-12-12). No client of ours has run among
  them. Read in Sodium's jar the same day, not run: its chunk builder asks every block's model
  `getModelData(level, pos, state, data)` with a `LevelSlice` and passes the answer to
  `getRenderTypes` and `getQuads`, so the casing's joins, markers, detail tiles and glow reach
  it (`client/ConnectedCasingModel`). The slice holds blocks up to `NEIGHBOR_BLOCK_RADIUS` 2
  past its section; `getModelData` reads the six neighbours, the block two below
  (`ShellPattern.middleFor`, the tray's lowest course) and the hatch at the block itself, all
  inside it. A model that reads farther gets air under Sodium and the real block without it:
  HAZARD (no gate; the model is client-only, and the gametest server cannot load it). Sodium
  dispatches `AFTER_SOLID/CUTOUT/TRANSLUCENT_BLOCKS` itself per chunk layer
  (`NeoForgeLevelRenderHooks.runChunkLayerEvents`), and `AFTER_WEATHER` is NeoForge's own, so the
  hologram, the link overlay (both `AFTER_TRANSLUCENT_BLOCKS`) and the storm (`AFTER_WEATHER`)
  still get their stage. What Iris does with them under a shader pack cannot be read off a jar:
  the click list has it.
- Integrations live in `compat/<mod>/`, `compileOnly` + `localRuntime` in `build.gradle`, versions in
  `gradle.properties`. Never a hard dependency: those classes are loaded by the other mod's own
  plugin scan, so an absent mod means an unloaded class. JEI and Jade are in; EMI planned.
  AE2 is the one we load ourselves: `compat/ae2/Ae2Compat` registers the pads as AE2 crafting
  machines (the whole-pattern push, `knowledge/logic-pads.md`) from the mod's constructor
  behind `ModList.get().isLoaded("ae2")`, so no class that names AE2 loads without it; AE2's jar
  is `compileOnly` (the pack's version, read out of `compat_mods`), never shipped.
  `compat/mi/MiCompat` is loaded the same way behind `modern_industrialization` (since
  2026-12-22): it tells a pattern push which hatches are one multiblock and which tanks are
  inputs. What it asks is not an API of that mod (`ChunkEventListeners.listeners`,
  `ShapeMatcher.getMatchedHatches`, `ConfigurableFluidStack.canPipesInsert`, read off 2.5.14), so
  every call is guarded (`compat/StructurePorts`): a `LinkageError` is logged once and its hatches are
  machines of their own again — gate `PatternPushTests.aModThatMovedWhatWeAskIsNotAskedAgain`.
  Four more mods since the same day, each a `StructurePorts` of its own, read off the pack's jars:
  Immersive Engineering 12.4.2 (its API: a block's place in its multiblock, so the structure is
  the master block), Oritech 1.2.14 (a used `MachineCoreEntity` gives its controller), NuclearCraft
  1.3.15 (`MultiblockPortBE.controller()` while the structure is formed) and Advanced Rocketry
  1.1.4, whose hatch knows nothing: the controller that lists it (`MultiblockMachine.menuPorts`)
  is looked for in the nine chunks round it once, and kept while it still lists it.
  `compat/mekanism/MekanismCompat` the same way behind `mekanism` (since 2026-12-22): the pads'
  chemicals (`knowledge/pads-chemicals.md`). It uses that mod's API package and one class outside
  it, `mekanism.common.capabilities.Capabilities`, which is where its block capability is kept.
  Checked by `./gradlew runGameTestServer -Pbare`: the run with JEI, Jade, GuideME and spark
  left off, every gametest on a server that has our jar alone (a CI step since 2026-12-08;
  seen red with a `new ActualGeneratorsJadePlugin()` in the mod's constructor).
  - GuideME is data, and since 2026-12-17 one call (`compat/guideme/GuideCompat.open`,
    `GuidesCommon.openGuide(player, actualgenerators:guide, PageAnchor.page(...))`, `compileOnly`)
    that the pad window's Guide tab makes behind `ModList.isLoaded("guideme")`; on a client it
    opens the guide over the screen it was called from and goes back to that screen when the
    guide is shut (`GuideNavigation.navigateTo`, read off the 21.1.17 jar with javap). The
    guide is data
    (`assets/actualgenerators/guideme_guides/guide.json`, pages under
    `guides/actualgenerators/guide/*.md`), and the guide book's recipe is datagen'd by id lookup
    (`ModRecipeProvider.guide`) behind `ModLoadedCondition("guideme")`. Every feature gets a page;
    a number in a window with no page explaining it is a gap (Symo: "make a detailed guide on
    everything").
  - **A guide page is parsed only by the client's GuideME, at the moment the page is opened.**
    Nothing in the build or on the gametest server reads a page's tags, so a tag GuideME cannot
    read ships and shows as a red error box in the book: on 2026-12-15 Symo opened the
    multiblock pages and got `interactive should be {true} or {false} mdxJsxFlowElement (20:1)
    <GameScene zoom="4" interactive="true">` on five pages, eleven scenes ("fix this also why
    didnt you catch it in the first place": the one check there was, `checkTheGuideNamesEveryItem`,
    read item ids, and nobody had opened those pages in a client). GuideME 21.1.17 reads a
    boolean attribute (`fullWidth`, `interactive`, `close`, `alphabetical`, `icons`,
    `alwaysOnTop`) only as the expression `{true}` or `{false}`, never as a string. Gate
    `checkTheGuidePagesParse` in `./gradlew build`: every tag of every page against tables read
    off that jar's tag compilers (the tag is known, a boolean is an expression, a number is a
    number, a named item or block is ours, a link goes to a page, every scene is closed, no tag
    is left half written), and the task fails when `guideme_version` is no longer the version
    the tables were read from. Seen red by seven mutations on 2026-12-16, each with its own
    message: a boolean as a string, `<GameScne>`, `machine_casingx` in a `RecipeFor`, a link to
    `upgradesz.md`, a `</GameScene>` removed, `zoom="four"`, a quote left open in a
    `BlockImage`. What it does not see: whether a scene's structure file loads and how a page
    looks; that is still a click through the book.
  - Jade: expose the capability and let Jade's universal providers do the work — the FE bar is free
    because machines expose `Capabilities.EnergyStorage`. Only write a provider for what Jade cannot
    know (progress, the Crusher's calibration state).
  - A readout Jade and a menu both want lives on the block entity, not in the menu
    (`MachineBlockEntity.progressFraction()`); a tooltip must not re-derive what an arrow already knows.
  - Jade shows the same bars the window does: the ramp on EVERY machine (generators included —
    overclock or warm-up, same bar, different label) and the work bar where there is work. Draw them
    with `IElementHelper.progress(...)`, not as text lines, and never re-derive a number client-side
    that the server already computed.

## FTB Teams (2026-12-24)

A pad network can be its owner's FTB team's. `logistics/Teams.java` is the one door and names no mod; the book behind it
is `compat/ftbteams/FtbTeamsCompat.java`, opened from `ActualGenerators` only where `ftbteams` is loaded. What it asks and
why:

- **Two players are together when FTB Teams says so** (`arePlayersInSameTeam` of its published api); allies are not
  asked, since an ally is who may walk through a claim and not who shares a base.
- **It is asked at every check and never kept**, so whoever left is out at the next click. Taking their pads off is the
  part that needs an event: `TeamEvent.PLAYER_CHANGED` and `DELETED` set a flag, and the manager walks its Team networks
  once at the next server tick (`LinkNetworkManager.teamsChanged`). That way the answer does not hang on where in its own
  change that mod posts the event.
- **"Nobody knows" is not "nobody"**: without the mod, or before its manager is there, `Teams.unknown()` holds and no
  pad comes off a Team network. It shows and works as a private one and is a team's again when the mod is back.

## The recipe pages (2026-12-16)

JEI's pages for the crusher, the furnaces and the plants were laid out by hand in each category:
the Refinery's two results stood on one another and no slot said an amount (Symo, 2026-12-15:
"the output slot thingies are cooked for multiple outputs, in basically every machine with
multiple outputs in jei, also it doesnt say how much input and output is needed for a recepie").
The layout is `recipe/RecipePage` now, which names no class of JEI, so the gate runs on the bare
server: `RecipePageTests.everyRecipePageSaysEveryAmountAndDrawsNothingOverAnything`
(red before: "142 wrong on 41 recipe pages"). The crusher's page says FE/t and seconds where the
frequency stood: a player has no control over it ("we should also hide the frequency from JEI").
Since 2026-12-22 the pages look like the machines' windows and there is a calculator for the
multiblocks: `knowledge/recipe-viewer.md`.
