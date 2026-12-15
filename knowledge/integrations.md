---
name: integrations
description: "compat/<mod> integrations: soft dependencies only, GuideME as data, JEI, Jade providers and bars"
metadata:
  type: project
---

# Integrations

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in CLAUDE.md beside their gates; this is the map and the story.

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
  machines (the whole-pattern push, `knowledge/logic-ports.md`) from the mod's constructor
  behind `ModList.get().isLoaded("ae2")`, so no class that names AE2 loads without it; AE2's jar
  is `compileOnly` (the pack's version, read out of `compat_mods`), never shipped.
  Checked by `./gradlew runGameTestServer -Pbare`: the run with JEI, Jade, GuideME and spark
  left off, every gametest on a server that has our jar alone (a CI step since 2026-12-08;
  seen red with a `new ActualGeneratorsJadePlugin()` in the mod's constructor).
  - GuideME is `localRuntime` only, never compiled against: the guide is data
    (`assets/actualgenerators/guideme_guides/guide.json`, pages under
    `guides/actualgenerators/guide/*.md`), and the guide book's recipe is datagen'd by id lookup
    (`ModRecipeProvider.guide`) behind `ModLoadedCondition("guideme")`. Every feature gets a page;
    a number in a window with no page explaining it is a gap (Symo: "make a detailed guide on
    everything").
  - Jade: expose the capability and let Jade's universal providers do the work — the FE bar is free
    because machines expose `Capabilities.EnergyStorage`. Only write a provider for what Jade cannot
    know (progress, the Crusher's calibration state).
  - A readout Jade and a menu both want lives on the block entity, not in the menu
    (`MachineBlockEntity.progressFraction()`); a tooltip must not re-derive what an arrow already knows.
  - Jade shows the same bars the window does: the ramp on EVERY machine (generators included —
    overclock or warm-up, same bar, different label) and the work bar where there is work. Draw them
    with `IElementHelper.progress(...)`, not as text lines, and never re-derive a number client-side
    that the server already computed.
