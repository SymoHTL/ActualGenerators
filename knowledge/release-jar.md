# What the released jar holds

**Rule** (`.claude/rules/integrations.md`, "The jar is the mod, its licence and nothing of the dev tree"): gate
`checkJarShipsOnlyTheMod` in `./gradlew build`.

## What happened (2026-12-18)

Symo asked, on the day the release was due: "check for any release polish we should do". The
jar had been built and tested for ten days and nobody had listed it. `unzip -l` showed:

- `dev/symo/actualgenerators/gametest/`: 145 classes, 2.2 MB of the 6.0 MB the jar unpacks to
  (37 %). Three of them are `@EventBusSubscriber`s, so every game start loaded them
  (`ForeignInventories.register` returned at once where gametests are off);
- `dev/symo/actualgenerators/datagen/`: 18 classes;
- `.cache/`: twelve files of datagen's own cache, there because `src/generated/resources` is a
  resource directory;
- `data/actualgenerators/structure/{arena,empty,field,platform,tower}.nbt`, the gametests'
  templates, and `data/actualgenerators_bench/structure/hall.nbt`, the bench hall. The old gate
  (`checkJarHasNoBenchWorld`) looked at classes only, so the hall shipped;
- no licence, in an LGPL jar.

The jar went from 2,737,203 to 1,721,103 bytes, 401 classes.

## How it is built

`build.gradle`, beside the `jar` task: `devPackages` (bench, gametest, datagen) and `devFiles`
(`.cache/`, `data/actualgenerators/structure/`, `data/actualgenerators_bench/`) are excluded,
`LICENSE` goes to `META-INF/LICENSE`. The gametests, `runData`, the bench world and the showroom
run from the classes and resources directories, never from the jar, so they lose nothing.

`checkJarShipsOnlyTheMod` reads the built jar: an entry under one of those prefixes, a class
that names one of the packages (by path, as bytecode does, or with dots, as reflection would),
no `META-INF/LICENSE`, or no class found at all is red.

Seen red, each with its own line: the check before the excludes (179 entries, "...
datagen/ModBlockLootProvider.class is in the jar"); the `from('LICENSE')` line gone
("META-INF/LICENSE is not in the jar"); the dev files left in (".cache/103d... is in the jar");
a constant `"dev.symo.actualgenerators.gametest.Told"` in `ActualGenerators`
("ActualGenerators.class names a class of dev.symo.actualgenerators.gametest."). The two reds
of the bench package are in [bench-world.md](bench-world.md).

## And all of the mod (2026-12-18)

The excludes are prefixes, and nothing loads the jar before the pack does. The same check now
walks what the build made (`sourceSets.main.output`: the classes and the processed resources)
and asks the jar for every file outside the excluded sets; a file built and not in the jar is
red. Seen red with one more exclude on the `jar` task
(`exclude 'dev/symo/actualgenerators/machine/NotSaved.class'`): "dev/symo/actualgenerators/
machine/NotSaved.class is built and is not in the jar". It says nothing of a class the jar
needs that the build never made, and it still loads nothing.

## And it needs no other mod (2026-12-18)

`-Pbare` runs a SERVER without JEI, Jade, GuideME and spark, and a server loads no screen: a
class of `client/` that named a JEI class would pass it and fail in a player's game without
JEI. The check reads every class of the jar outside `compat/`: one that names `mezz/jei/`,
`snownee/jade/`, `appeng/`, `me/lucko/spark/` or `guideme/` (by path or with dots) is red, and
so is one that names a class of `compat/` unless it is a door of `compatDoors` in
`build.gradle` (`ActualGenerators` to `Ae2Compat`, `LogicPadScreen` to `GuideCompat`). On
2026-12-18 the jar was clean: 404 classes, the two doors and nothing else. Seen red with two
constants in `ActualGenerators` (`"mezz.jei.api.IModPlugin"` and
`"dev.symo.actualgenerators.compat.jei.Pages"`), one line each. That a door asks `ModList`
before it calls is read, not checked.

## Traps

- **A structure the mod itself ships** (a worldgen piece) would be excluded with the
  templates: give it its own folder or narrow the exclude. The guide's scenes are
  `assets/.../guide/structures/*.snbt` and are not touched.
- **Nothing here loads the jar.** The gametests run from the classes directory; the first time
  the jar itself is loaded by a production NeoForge is the pack. The check's "names a class"
  half is what stands in for that.
