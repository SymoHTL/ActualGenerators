# Actual Generators: NeoForge 1.21.1 mod

Novel energy generators, machines and wireless logistics (Logic Pads). Package root
`dev.symo.actualgenerators`, mod id `actualgenerators`, Mojang mappings with Parchment, JDK 21,
LGPL-3.0-or-later (no per-file header). Rewrite of the archived 1.19.4 Forge mod
(github.com/SymoHTL/ActualGeneratorsOLD): old concepts only, never code copied 1:1. The repository
is public.

Symo designs the mod, plays it and has the last word on every name, look, gesture, recipe and
number. A call you make inside one of his picks is reported as his to change.

## Rules by part of the code

This file loads in every session, so it holds only what every session needs. The rules for one part
are in `.claude/rules/`, and each file loads by itself when you read or edit a file it covers.
**Before you change a part through a script or a shell command, or design something new in it, read
its file yourself**: nothing loads it then.

| File | Covers |
|---|---|
| `.claude/rules/machines.md` | the machine chassis, energy, upgrades, transfer, generators, balance and cost ladders |
| `.claude/rules/multiblocks.md` | multiblock framework, hatches, Build and Resize, every multiblock, connected textures |
| `.claude/rules/world-machines.md` | the machines that work an area of the world: Block Shifter, Pump, Harvester, Arc Pylon |
| `.claude/rules/stores.md` | the Flux Vault, Stratum Tank and Depot, with the Flux Rack, Crate and Flux Glass |
| `.claude/rules/pads.md` | Logic Pads, networks, filters, labels, movers, AE2 patterns, chemicals |
| `.claude/rules/windows.md` | menus, screens, buttons, text in boxes, tooltips, holograms |
| `.claude/rules/recipe-viewer.md` | JEI pages and the multiblock calculator |
| `.claude/rules/items.md` | Wrench, Linking Tool, Config Card, Flux Crystals, Flux Coupler, the tools and the Arc Suit |
| `.claude/rules/saves.md` | saves, frozen ids, config keys, payloads, claims |
| `.claude/rules/content.md` | datagen, recipes, materials, ores, tags |
| `.claude/rules/words.md` | names, both languages, README, CHANGELOG, guide |
| `.claude/rules/gametests.md` | writing gametests and rigs, bench world, showroom |
| `.claude/rules/art.md` | textures and the scripts that write them |
| `.claude/rules/integrations.md` | other mods, versions, the build, the released jar |
| `.claude/rules/continuum-2.md` | the files that go into the FTB Continuum 2 pack |

Gate: `checkTheInstructionFilesStayTrue` in `./gradlew build` (this file and each rule file under its
size limit, no `@` import, every rule file listed here and with `paths:` that match something, every
code name and file they mention still there).

## Commands

- `./gradlew build`: jar into `build/libs`, and every `check...` task.
- `./gradlew runGameTestServer`: headless gametests. `-Pbare`: with our jar alone (CI runs both).
  `-Pcompat`: among the pack's mods, with the compat tests; local only, version flags in
  `knowledge/pack-compat-run.md`. `-Pbench`: the pipe benchmark (`knowledge/pipe-benchmark.md`).
- `./gradlew runData`: datagen into `src/generated/resources`.
- `./gradlew runClient`: the dev client. `-Pcompat` among the pack's mods, `-Pshowroom` the showroom
  world (`knowledge/showroom.md`), `-Pbench` the bench world (`knowledge/bench-world.md`).
- `python tools/sparkreport.py`: the last dev-client session's profile against the one before. "It
  hitches" and "is it better now" are answered from it (`knowledge/spark-playtest-profiles.md`).

## Where a fact goes

- Open work, and what he has not yet seen in the game (the click list): `TODO.md`, in his words, the
  same turn he says it.
- What is built and how, and lessons (traps, postmortems, recipes): one file each in `knowledge/`,
  with a line in `knowledge/INDEX.md`, kept current with the code.
- His asks, verbatim, and his picks per feature: `design/`.
- A rule about code: the matching file in `.claude/rules/`, one to three sentences with its gate. The
  story behind it goes to `knowledge/`, not into the rule. A retired rule is deleted there and gets a
  line in `knowledge/retired-rules.md`.
- Private agent memory: machine- or user-bound facts only.

## How a round goes

- **Design before build.** Anything with a look, a gesture, a name or a balance number gets a short
  design note first: controls, what each click does, three options for a name, its place on the balance
  ladder, the permission story if it acts on the world, and a picture from the real textures showing
  every way a piece is laid. All open calls go to him in ONE message before the long build, then one
  build. Where the mod already has the pattern (the side panel, the chassis, a window), the answer is
  that pattern and not a question. A direction he gives covers every sibling
  (`knowledge/design-before-build.md`).
- **A bug report is a bug class.** Fix it with a test that walks every window, menu, machine or block
  for that class, seen red first, then fix the instance.
- **Every ask in a message gets an answer**, in his order: done, answered, or deferred with a reason.
- **"Works" is a word for after the client.** Say "untested in game" until it has been used in a running
  game, and end a build report with the click list: what to click and what it should look like.
- **He drives the client.** "Start mc" means launch `runClient` and nothing more. Never script keystrokes
  or mouse input into it or anything else on this machine: input goes to whatever window has focus. A
  standing order ("start mc after every turn") ends with the session, and a `run/options.txt` changed for
  a run is restored after the client exits.
- **Check a picture before sending it**: tiling asserted in the script, every orientation, wall scale and
  1x. Don't send a sheet you would not pick from.
- **Anything new per tick or per frame over a structure-sized set** comes with a cost line in the report
  (positions x work) and a cache when it is more than a few hundred.
- **When a button does nothing, read the constants and the dispatch chain first**
  (`knowledge/read-the-constants-first.md`).

## Process laws

- **A rule ships with its gate**: the gametest, `check...` task or CI step that goes red when the rule is
  broken, named beside it. No gate possible: write `HAZARD` and what would be the gate.
- **A test is seen red with its own message.** Leave the defect in and watch it fail, or break the line it
  is named for (a mutation) and restore it. A red for the rig's own mistake does not count. The report
  names the mutation. HAZARD: no gate.
- **Local green is not CI green.** Before a commit that touches `src/`: `./gradlew build
  runGameTestServer`. After the push: `.github/workflows/build.yml` green on that commit before anything is
  called done. A gametest run counts only with its line "All N required tests passed".
- **A postmortem ships as rule, gate and story**, never as a private note.

## Rules that hold everywhere

- **Logic runs on the server** and reaches the client through payloads or container data. Client code
  lives in `client/`; nothing outside it touches a client class (the gametest server crashes on one).
  HAZARD: a client-side field read by game logic is not caught.
- **Performance is a core pillar.** Event-driven, never polled: no area scans per tick, lookups cached and
  dropped on a neighbour change, idle machines and networks asleep. The client draws from a cache rebuilt
  on change and uses a block entity renderer only when nothing else can do it. No fake players or drones
  that do a machine's work. Gated only where a `[perf]` row exists; elsewhere the cost line in the report.
- **Balance numbers live in the server config**, never in code. HAZARD: no gate.
- **What a world keeps by name is frozen since 2026-12-21**: an id, a block state value, a config key or a
  save key is only ever added (`.claude/rules/saves.md`).
- **Never hand-edit `src/generated/resources`**: change the provider and run `runData`. Gate: the CI step
  "Generated resources are datagen's".
- **English and German change in the same commit** (`ModLanguageProvider`, `ModGermanLanguageProvider`).
- **New registry classes** follow `registry/`: a `DeferredRegister` and a static `register(IEventBus)`
  called from the mod constructor. Mod id, version and dependencies are edited in `gradle.properties`.
- **FTB Continuum 2, the pack he plays, gets fixes only**: its jar is built from the branch
  `continuum/fixes`. A fix is made on the main line first and brought over; a new item of ours gets its line
  in `pack/continuum-2/not-in-this-pack.txt` in the same commit (`.claude/rules/continuum-2.md`).

## Product constraints

- Generators are novel, no coal generator or solar clones: environment-reactive, risk and reward,
  world-interactive. The roster is the nine built (README); the Tesla Array is the endgame.
- This is a multiblock-heavy mod. Multiblocks have connected textures, hatches and controller included.
- The mod stands alone: no hard dependencies. AE2 is the recommended companion.
- Tiers gate by material cost, not by locks, except the Tesla Array's one End item
  (`design/progression.md`).
- A material is registered only when a recipe needs it.
