---
paths:
  - "src/main/java/**/compat/**"
  - "src/main/java/**/ActualGenerators.java"
  - "src/main/java/**/gametest/CompatTests.java"
  - "src/main/templates/**"
  - "src/main/resources/META-INF/**"
  - "build.gradle"
  - "gradle.properties"
  - ".github/**"
---

# Other mods, versions, the build and the jar

- **Integrations live in `compat/<mod>/`, `compileOnly`, never a hard dependency.** A class outside `compat/` names no
  class of another mod, and a class of `compat/` only as one of the doors listed in `build.gradle` (`compatDoors`), each
  of which asks `ModList` first. Gates: `./gradlew runGameTestServer -Pbare` (a CI step) and `checkJarShipsOnlyTheMod`.
  HAZARD: that a door asks first; read a new door. `knowledge/integrations.md`.
- Jade gets the capability, and a provider only for what it cannot know; a readout Jade and a menu both want lives on
  the block entity; Jade shows the same bars the window does. GuideME is data, plus one call behind `ModList`
  (`GuideCompat`).
- **Versions**: the build stays on Infinity Legacy II's versions (`neo_version`, `jei_version`, `jade_version`,
  `guideme_version` in `gradle.properties`), the older of his two packs, until he says otherwise, and
  `neo_version_range` starts at `neo_version`. Gates: `checkTheLoaderRangeStartsWhereItWasBuilt`,
  `checkTheDocsNameTheNeoForgeItIsBuiltOn`. HAZARD: that they are the pack's; read the instance before raising one. The
  flags that run the mod at FTB Continuum 2's versions are in `knowledge/pack-compat-run.md`.
- **The jar is the mod, its licence and nothing of the dev tree**: no class of `bench`, `gametest` or `datagen`, no
  datagen cache, no test structures, and everything else the build made is in it. A structure the mod ships needs its own
  folder. Gate: `checkJarShipsOnlyTheMod`. `knowledge/release-jar.md`.
- `neoforge.mods.toml` is a template: its values come from `gradle.properties`.
- **A `check...` task** is registered in `build.gradle`, hung on `check`, and says what it read when green. CI
  (`.github/workflows/build.yml`) runs the build, the gametests with and without the dev mods, `runData` and the frozen
  lists.
