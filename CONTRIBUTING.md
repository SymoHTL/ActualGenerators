# Contributing

This page is for people who want to build or change the mod.

## Building

| | |
|---|---|
| Minecraft | 1.21.1, NeoForge (version in `gradle.properties`) |
| Build | ModDevGradle 2.0.144, Gradle 8.14.2 |
| Mappings | Mojang official + Parchment 2024.11.17 |
| Java | 21 |

Gradle itself runs on Java 17+, but compilation and the game need a **JDK 21**
toolchain. If no JDK 21 is installed, Gradle auto-provisions one via the foojay
toolchain resolver configured in `settings.gradle`.

```bash
./gradlew build              # build the mod jar into build/libs
./gradlew runClient          # launch a dev client
./gradlew runServer          # launch a dev server
./gradlew runData            # run data generators into src/generated/resources
./gradlew runGameTestServer  # run registered gametests headlessly
```

The dev client includes [spark](https://spark.lucko.me/) and profiles every play session. The profiles are saved in
`run/config/spark/`. `python tools/sparkreport.py` compares the newest profile with the one before it.

## Layout

```
src/main/java/dev/symo/actualgenerators/
  ActualGenerators.java     @Mod entrypoint
  config/                   server config; balance numbers live here, never in code
  machine/                  the machine framework: chassis, energy, sides, upgrades
  machine/multiblock/       casing, hatches, and the controller a box of casing forms round
  generator/                the generators
  processing/               the crusher, the furnaces and the plants
  storage/                  the Surge Bank, the crystals and the three stores
  world/                    Block Shifter, Pump, Harvester and Arc Pylon
  logistics/                Logic Pads: pads, networks, reach, the movers
  stats/                    the counts behind the Statistics windows
  network/                  the payloads a client sends and receives
  recipe/                   the datapack recipe types
  worldgen/                 the ores' veins, written by runData
  menu/                     containers and the GUI layout the screens read
  client/                   screens and other client-only code
  item/                     upgrades, tools, the Config Card, the filter and the crystal
  compat/                   JEI, Jade and the rest, never a hard dependency
  registry/                 DeferredRegisters
  datagen/                  data providers; run with ./gradlew runData (not in the jar)
  gametest/                 gametests; run with ./gradlew runGameTestServer (not in the jar)
  bench/                    the bench world and the showroom (dev only, not in the jar)
src/main/resources/assets/actualgenerators/     textures and sounds (both scripted), the guide's pages
src/generated/resources/                        everything datagen owns: never hand-edit
src/main/templates/META-INF/neoforge.mods.toml  mod metadata template
tools/sparkreport.py                            reads and diffs the dev client's spark profiles
```

Change the mod id, name, version and dependency ranges in `gradle.properties`, not in the toml file.

[art/README.md](art/README.md) describes the texture style, the palette and the scripts that draw the textures.

## Before You Open a Pull Request

1. Run `./gradlew build` and `./gradlew runGameTestServer`. Both must pass.
2. Add or change a gametest for every change in behavior.
3. Change the English and the German text together.
4. Do not edit `src/generated/resources` by hand. Change the data provider and run `./gradlew runData`.
5. Keep the ids, config keys and save keys in `frozen-ids.txt` and `frozen-save-keys.txt`. Worlds depend on them.

## Adding a Language

Add a data provider next to `ModGermanLanguageProvider`. Two of its lines set the number format, for example "1,000.5"
or "1.000,5". The gametests check that the language has every line of the English text and that each line fits its box.
