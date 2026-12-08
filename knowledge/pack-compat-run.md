---
name: pack-compat-run
description: "The gametests among the pack's real mods (`runGameTestServer -Pcompat`): what CompatTests covers, how to read the [compat] table, the six things another mod's block needs before a test can talk to it, and what the run does NOT cover"
metadata:
  type: project
---

# The compat run: the pads against the pack's own jars

LIVING: when `CompatTests` or `compat_mods` changes, this file changes in the same commit.
The first half of the story (stand-ins, no other mod loaded) is `pads-and-foreign-inventories.md`.

`./gradlew runGameTestServer -Pcompat` puts the mods named in `compat_mods` (gradle.properties,
Modrinth `slug:version`, at the versions ATM10 8.7 ships) on the run as `localRuntime`, never on
the compile classpath, and sets the system property that registers `gametest/CompatTests`. The
class has no `@GameTestHolder`: a plain run does not carry it, and where it is registered
`everyModOfThePackIsInTheRoom` fails for every expected mod that is missing. Its game directory
is `run/gametest-compat`; `./gradlew runClient -Pcompat` is a dev client with the same mods in
`run/compat-client`. Nothing in `CompatTests` is compiled against another mod: a block is
fetched by registry id, placed by a player's click and spoken to through the capabilities a
pad uses.

In the run today: Sophisticated Storage, Functional Storage, AE2, Refined Storage, Mekanism,
Create, Powah, Ender IO, Pipez (and the libraries they need). 2026-12-08: 301 required tests
green, the 270 of the plain run among those mods plus 31 of `CompatTests`.

## What the 31 tests do

- Whole-stack stores take a send and give it back: Sophisticated chest, barrel and shulker
  box, Create's item vault, AE2's sky stone chest.
- A nearly full pooled store costs no items (`aSophisticatedBarrelWithRoomForTenCostsNoItems`).
- Deep slots give and take a whole send every send: a Functional drawer, a Mekanism bin, a
  Sophisticated limited barrel; a send out of the 4,096 slots of an armory cabinet stays cheap
  (a `[perf]` row, 75 µs that day).
- Fluids there and back: Mekanism, Create, Ender IO and AE2 tanks, a Functional fluid drawer;
  a lava filter finds the lava behind the water in a two-fluid drawer.
- Energy there and back: a Powah cell, an Ender IO capacitor bank; a Mekanism cube gives from
  its front and takes on its back.
- The door: a Powah cell and a Mekanism cube push their charge through a pad on their own.
- A machine: a Mekanism smelter fed and emptied through pads on its faces.
- Networks: an AE2 and a Refined Storage interface take a send into their network; with no
  network behind them nothing is lost.

## The table

`theTableOfWhatEachBlockPutsBehindAFace` logs one `[compat]` row per block, placed facing
south: `grep -a -o "\[compat\].*" <log> | sort`. A row reads `id state | faces: what`, where
`-` is the capability asked for no side and `DUNSWE` the six sides; faces with the same answer
share a group. The rigs were built from these rows, and a row that changes with a mod's version
is the first thing to read when a compat test turns red. What the rows said that shaped a rig:

- Mekanism shows everything to no side and ONE slot to each side (its side config), and the
  no-side energy view can be read and not written: a rig charges a Mekanism block through a
  real side.
- Network blocks show nothing until they are on a network: AE2's energy cell, every Refined
  Storage storage block, importer, exporter and external storage, Pipez pipes, Mekanism's
  entangloporter, Sophisticated Storage's IO block. Both storage controllers show 0 slots
  with nothing linked.
- Depth: an oak drawer 2,048 a slot, a compacting drawer 41,472, an ultimate bin 262,144, an
  XP obelisk's tank `Integer.MAX_VALUE`; an AE2 or RS interface is nine slots and nine tanks.

## What another mod's block needs before a test can talk to it

Each of these was a red or crashed run:

- **A player's placement.** A block put down with `setBlock` is not the block a player gets:
  Mekanism's sides come from the item. `place` clicks with the item, crouching for the two
  whose item does something else on a plain click (`PLACED_CROUCHING`).
- **A profile cache on the server.** The gametest server has none and Mekanism runs into a
  null there; the compat run puts one on by reflection.
- **A connection on the test player.** Refined Storage and Mekanism need one on the player
  who places; the mock player gets a connection that swallows every packet.
- **A tick between two network blocks.** Refined Storage refuses a network block placed beside
  one that was placed in the same tick.
- **Distance for energy.** A Powah cell pushes into every neighbour that takes energy, so an
  energy rig stands apart from the source (`APART`) or its charge is back before it is counted.
- **The floor.** Helper-relative y 1 is the platform's floor layer and below it is air: a rig
  that pours anything closes the block underneath.

`powah:reactor_starter` was in the table once and could not be placed by one click; it was
taken out, the cause not looked into.

## NOT covered

- Mods of the pack that are not in `compat_mods`: Flux Networks, FTB Chunks, Storage Drawers,
  LaserIO, Just Dire Things (not on Modrinth, where the run gets its jars), and Industrial
  Foregoing, Modern Industrialization, Oritech, Apothic Spawners (not added).
- Extraction OUT of an AE2 or Refined Storage network through a configured interface.
- Other mods' pipes and cables on OUR machines' faces.
- Functional Storage is 1.5.7 here, one patch behind the pack's 1.5.8.
- CI does not run it: the run downloads the pack's jars and is local only (CLAUDE.md, HAZARD).
- Anything a client shows: the run is a server.
