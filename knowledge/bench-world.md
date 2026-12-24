---
name: bench-world
description: "The bench world (`runClient -Pbench`, package bench + gametest/BenchStations): a flat world made for the run, twenty stops built by the gametest rigs, a tour that flies the player past each and writes one `[bench]` row a phase with server µs a tick and frame times; what is timed, how to read a row, INVALID and NOT_RUN, the commands, what is gated on a server (every station, seen red) and what is not (the client's half), its permission story, and what building it found (a Tesla Array that could not stand at its largest size, a storm that delivered 7 % of its figure, a station that passed with its rig never set up)"
metadata:
  type: project
---

# The bench world: everything heavy the mod has, in one flat world, timed the same way every run

Symo, 2026-12-08: "can you actually programatically build me a test world? so we can debug/test
performance in a stable manner?", then "3 all idk?" (every station, an automatic tour) and "i
also want the test world".

`./gradlew runClient -Pbench` starts a dev client among the mods of `compat_mods`, in its own
game directory `run/bench-client` (its own options file: `run/options.txt` is never touched).
From the title screen the client makes a level named `ag_bench` and enters it: flat, seed
20261208, no structures, creative, the sun held at noon, no weather cycle, no mob, trader or
patrol spawning. For that launch it sets vsync off, no frame limit and a render and simulation
distance of 12 chunks, so a row does not depend on what the options file said. A hundred ticks
after the player lands the tour starts by itself; it takes eight to nine minutes. Nothing is
typed or clicked for the player: the level is made through the game's own world-creation call
and the player is moved by the server (`ServerPlayer.teleportTo`).

The level is new on every launch. The one of the last launch is deleted first, and only if it
carries the marker file this code wrote into it (`actualgenerators-bench.marker`); a level of
that name without the marker is left alone and the run does not start (a toast and a
`[bench] NOT_RUN` line say so).

By default spark's sampler is OFF in this client (`-Dactualgenerators.noprofile=true`,
`SparkAutoProfiler.OFF`): it stops both timed threads for every sample. `./gradlew runClient
-Pbench -Pprofile` turns it back on, for a profile of the tour instead of clean rows; the
run's first line says which it was ("spark profiler off" or "ON (it is in every row)").

## The stops

`BenchStations.all()`, in the order of the tour. A stop is 512 blocks from the next, further
than a player sees or simulates, so each is alone. Every stop is built by the builders the
gametests use (`PipeBenchmark.Hall` and its rigs, `MultiblockRigs`, `EnergyBalanceTests.Rig`)
through a test helper that belongs to no test (`BenchStations.detached`), so a stop cannot
drift from what the tests check.

| stop | phases | what stands there |
|---|---|---|
| `empty` | flat | nothing: what the game costs here before the mod does anything, after a 600-tick warm-up |
| `pads_items` | nearest_first, round_robin, random, even_split, overlay | the pipe benchmark's hall, 50 sources into 250 receivers at 3,200 items a tick, once per spread; `overlay` is the same with a Linking Tool in the hand, so the network is drawn |
| `pads_fluid_energy` | flowing | 16 pairs moving fluid and 16 moving energy through pads, an Energy Injector paying |
| `annihilation_furnace` | burning | the largest box the config allows (7x15x7 by default), burning |
| `crude_blast_furnace` | smelting | the tallest one, smelting steel |
| `electric_blast_furnace` | smelting | stop 3 on constantan coils, every upgrade in, steel: 1,575 a lot every 15 ticks, the buffer held at half |
| `refinery`, `chemical_reactor`, `growth_chamber`, `drilling_rig`, `particle_collider` | refining, reacting, growing, drilling, colliding | the five plants at their largest stop, every upgrade in |
| `geothermal_tap` | tapping | the largest plate (15x15 by default) over pockets the station keeps full |
| `tesla_array` | clear, storm | size 5 under a clear sky, then under its own seeded storm |
| `flux_vault`, `stratum_tank`, `depot` | flowing | the largest store, half full: 343 racks of the best crystal, eight fluids, or 343 Crates; eight netherite input hatches in the crown and eight output hatches in the floor, each beside a block the station refills or empties |
| `machine_hall` | running | every single-block machine and generator, every upgrade slot full, top tier, each kept fed |
| `hologram` | largest | a controller whose build hologram is switched on at its largest size |
| `pipez` | matched | the same hall and job, moved by Pipez (needs mod `pipez`) |
| `logistics_network` | matched | the same, moved by Logistics Network (needs mod `logisticsnetworks`) |

Twenty stops, twenty-five phases, one row each. A stop whose mod is not loaded, whose chunks are not ticking
after 600 ticks or whose rig throws gets a `NOT_RUN` row for each of its phases and the tour
goes on.

## What is timed

- `server_us`: one server tick, from the end of `BenchWorld`'s handler of `ServerTickEvent.Pre`
  (priority HIGHEST) to its handler of `ServerTickEvent.Post` (LOWEST) of the same tick. The
  station's upkeep (refilling what was drawn, emptying what arrived) runs in the first handler,
  before the clock. What the server does BETWEEN two ticks is outside; the pipe benchmark times
  from tick to tick and has it inside, so the two are not the same number for the same hall.
- `frame_ms`: from the start of one frame to the start of the next, everything in it (the
  client's tick when one falls into it, the draw, the swap). `worst1pct` is the mean of the
  slowest hundredth. `render_ms` is the draw alone (`RenderFrameEvent.Pre` to `Post`), no swap.
- A window is 400 ticks, opened after the stop has settled (100 ticks by default). While it is
  open nothing is saved (`level.noSave`), so an autosave cannot fall into a row.
- The viewpoint is fixed per stop: north of it, above it, looking at its middle, the distance
  from the stop's size. The player is held there until the window opens and only WATCHED while
  it is open.

## Reading a run

    [bench] world run: mod <ver> among <n> mods, spark profiler off, 20 stops, 25 measurements of 400 ticks, <n> recipes of ours loaded
    [bench] stop=<name> phase=<phase> ticks=400 server_us mean=… median=… p99=… max=… frames=… fps=… frame_ms mean=… worst1pct=… max=… render_ms mean=… window=<w>x<h> did="…" verdict=ok
    [bench] stop=<name> phase=<phase> ... verdict=INVALID "<why; why>"
    [bench] stop=<name> phase=<phase> NOT_RUN <reason>
    [bench] run over: rows=16 ok=… invalid=… not_run=… file=…

In the log (`grep -a -o "\[bench\].*" run/bench-client/logs/latest.log`) and in
`run/bench-client/bench/world-<stamp>.txt`. `did` is the station's own account of the window
(items a tick, FE a tick, the size that stood). The first number to read is `ok` in the last
line: only a row with `verdict=ok` is a measurement.

A row is INVALID, and says why, when the station did not do its job in that window (its own
`fault()`: nothing moved, under 90 % of the job or of the rating, not formed, not the largest,
no storm, a pocket that is not the station's), when the player moved or turned, when no frame
was drawn, a screen was open, the game was paused, the window was not in front, or the
hologram a stop asked for was not on. A run that ends early (the world was left, `/bench stop`)
writes NOT_RUN for every measurement it still owed. A world without the mod's recipes ends at
once: its machines would have nothing to work on.

Compare a row only with the same row of another run on the same machine at the same window
size (`window=`), and never over a difference the pipe benchmark's run-to-run spread would
swallow (`pipe-benchmark.md`: up to a third between runs of one evening).

## After the tour

The stops stand and the player is free. `/bench go <stop>` flies to one and keeps it running
while a player is within 128 blocks; `/bench run <stop>` rebuilds and measures it again (a
measured visit always gets a rig nobody has run yet); `/bench tour` does all of it again;
`/bench stop` ends a run. Permission level 2, and only in a level this code made: anywhere
else the commands refuse ("this is not the world the bench run made, and it builds nowhere
else").

## Permission story and cost

It builds without asking anybody, which is why it is fenced three times: nothing in the
package does anything without the system property that only `runClient -Pbench` sets
(`actualgenerators.benchworld`), nothing in a production environment (`FMLEnvironment.
production`), and the package `bench` is not in the released jar. It deletes only a level
directory named `ag_bench` that carries its marker, and builds only in that level. Off, it
costs a dev run one boolean check in each of its event handlers and a released jar nothing.

## What is gated, and what is not

- **Every station does its job** — `BenchStationTests` (eight tests, batch `benchStations`)
  and, among the pack's mods, `CompatTests.pipezDoesTheMatchedJobAtItsStation` and
  `logisticsNetworkDoesTheMatchedJobAtItsStation`: `BenchStations.prove` builds the station far
  from every test (z 100,000), runs each phase and fails with the station's own `fault()`.
- **The bench world does not ship** — Gradle task `checkJarShipsOnlyTheMod` (until 2026-12-18
  `checkJarHasNoBenchWorld`, the bench package alone; [release-jar.md](release-jar.md)), part
  of `check` and so of `./gradlew build`: fails when an entry of the jar lies under
  `dev/symo/actualgenerators/bench/`, when a class in the jar names a class of that package,
  or when it found no class to look at.
- **NOT gated, untested until a client has run it:** the client's half. Making the level from
  the title screen, the flight, the frame clock, the hologram on screen, the overlay of the
  held Linking Tool and the file. A gametest server loads no client class.

Seen red (2026-12-08, one mutation a station, each failed by name with these words):

| station | mutation | it said |
|---|---|---|
| `pads_items` | the injectors emptied instead of filled | "it moved nothing" |
| `pads_fluid_energy` | the fluid channel never told to carry fluid | "no fluid reached a receiver" |
| `annihilation_furnace` | no item input hatch | "it made no power" |
| `crude_blast_furnace` | no item input hatch | "its upkeep threw ... Missing block entity at ..." |
| `geothermal_tap` | its pockets never set | "the pocket under chunk 80, 6250 holds 4,237,366,820 FE: the world's own, not the 50,000,000 this station keeps there" |
| `tesla_array` | the storm never seeded | "tesla_array in phase storm: no storm stands over it" |
| `machine_hall` | the first machine never fed | "these did nothing: corrosion_cell" |
| `hologram` | the slider left where it is placed | "the preview's width is 1, the largest is 5" |
| `pipez` | left at the setting it is placed with | "it moved 10 items a tick, under 90 % of the 3,200 its setting says" |
| `logistics_network` | its channels off | "it moved nothing" |

The check, then named `checkJarHasNoBenchWorld`, was seen red twice: with the jar's `exclude` commented out ("...
bench/BenchBridge.class is in the jar") and with `SparkAutoProfiler` reading `BenchWorld.ON`
("... SparkAutoProfiler.class names a class of the bench package").

## What building it found

**The largest Tesla Array could not stand.** The station built size 5 and it did not form:
"at 1546, -59, 100006 ... stands minecraft:air where the shape wants special". Three coil
columns of the diagonal satellites lay beside the deck, and at sizes 4 and 5 one diagonal
satellite was a block off its mirror image. The story and the gate are in
`tesla-array-implementation.md` ("Every rod stands on the deck"). No test had ever built
above size 2.

**A station that passed with its rig never set up.** The first check of the tap was "it made
power". With its heat pockets never set it stayed green: the world rolls a pocket of its own
for every chunk, and one of those carried a 120-tick test. The row was also under the rating
(38,250 FE a tick of 67,500) because a station did not start warm as a balance row does. Now
a generator station primes its ramp when a window opens (`EnergyBalanceTests.prime`), the tap
asks every chunk under its plate whose pocket that is, and the tap and the array fail under
90 % of `ratedEnergyPerTick()` (`underItsRating`). The lesson: a station's check asks for the
thing the rig SET UP, not for the result a world could have produced without it.

**A row that named a setting it did not have.** The pad hall's row said "nearest first" in
every spread phase: the text was the benchmark rig's constant. `Pads.rate()` now reads the
spread off the network.

**A storm that paid a fourteenth of its figure.** The array's storm phase was the one red
row of the first full run: "it made 42,600,000 FE a tick, under 90 % of its rating of
68,160,000". That number was the meter, not the machine: 42.6M is half the largest array's
buffer, and the meter holds the buffer at half. So the meter learned to refuse a reading
that sat on the buffer's edge (`Meter.clipped()`: "on 119 of 119 ticks the buffer ended at
its ceiling or on its floor") and the array's station holds its buffer empty. But a buffer
smaller than two ticks of work asked the next question, what arrives OUTSIDE the machine, and
no balance row had ever asked it. Measured at size 2: 737,195 of 10,240,000 FE/t, 7 %. The
story, the fix and the gate (a third reading on every per-tick balance row) are in
`energy-and-balance.md` and `tesla-array-implementation.md`. After the fix the station reads
68,160,000 FE a tick at size 5. The lesson: a figure worked out and never measured stood in
the balance ladder for three months, and the first rig that ran the machine at its largest
found it.

## Runs

The first client run, 2026-12-09 (24 mods, spark off, window 854x480, the dev machine;
`world-2026-12-09_17.38.58.txt`). Server tick in microseconds, mean / p99 /
max; every row drew about 495 frames a second, worst hundredth 3 to 5 ms.

| stop, phase | did | mean | p99 | max |
|---|---|---|---|---|
| empty, flat | nothing built | 1,002 | 1,570 | 3,840 |
| pads_items, nearest_first | 3,200 items a tick | 1,084 | 1,607 | 2,332 |
| pads_items, round_robin | 3,200 items a tick | 1,016 | 1,544 | 1,806 |
| pads_items, random | 3,200 items a tick | 981 | 1,416 | 1,578 |
| pads_items, even_split | INVALID: the window was not in front | 4,159 | 5,103 | 6,091 |
| pads_items, overlay | the network drawn | 930 | 1,517 | 1,910 |
| pads_fluid_energy, flowing | 256,000 mB and 5,120,000 FE a tick | 968 | 1,367 | 2,167 |
| annihilation_furnace, burning | 609,375 FE a tick, 7x15x7 | 815 | 1,236 | 1,440 |
| crude_blast_furnace, smelting | busy 100 % | 794 | 1,130 | 2,583 |
| geothermal_tap, tapping | 67,500 FE a tick, 225 plates | 825 | 1,051 | 30,524 |
| tesla_array, clear | 3,408,000 FE a tick, size 5 | 776 | 1,082 | 1,385 |
| tesla_array, storm | 68,160,000 FE a tick | 766 | 1,068 | 3,330 |
| machine_hall, running | every machine busy | 819 | 1,273 | 1,483 |
| hologram, largest | the largest preview | 741 | 1,033 | 1,147 |
| pipez, matched | 3,200 items a tick | 2,495 | 2,989 | 3,607 |
| logistics_network, matched | 3,200 items a tick | 4,184 | 5,008 | 5,519 |

The empty world is NOT the floor of this run: it was the first stop, and the rows after it
fall 1,084, 1,016, 981, 930 while the pads do the same job, so the JIT and the chunk cache
were still warming (a reading, not yet a proof). The floor is the quiet stops at about 750 to
820 (the hologram, the arrays, the furnaces). Read against that: the same job costs the pads
about 0.2 to 0.3 ms a tick, Pipez about 1.7 and Logistics Network about 3.4, the order and
roughly the gaps of `pipe-benchmark.md`. A first reading of this table said "the pads about
0.1 ms over the empty world"; that compared against a cold stop, and it was told to Symo
corrected the same day. The Tesla Array's 0.77 ms in its storm is the whole server tick at
that stop, under the spread of the quiet stops, not what the array costs; a spark profile of
the tour (`-Pbench -Pprofile`) is what separates the array's share.

The empty stop now settles 600 ticks before it measures (`BenchStations.Empty.settleTicks`)
so the first row is warm. Three things a second run has to settle: whether that is enough
(the pads' four rows should then read flat), the even split's 4.2 ms (an invalid row, but
the server does not care where the player looks; the gametest's pass shows the even split at
about 2 ms against 0.2 for the others), and the tap's one tick of 30.5 ms with a p99 of
1.05. The run after the Electric Blast Furnace also has its station (stop 3, constantan,
fitted), between the crude furnace and the tap.

## Traps

- A detached helper (`BenchStations.detached`) is a real structure block in LOAD mode plus a
  `GameTestInfo` whose `structureBlockPos` is set by reflection. Everything that waits on a
  test's own clock (`runAtTickTime`, `onEachTick`, sequences) does nothing on it: a station
  is driven by `upkeep()` from outside, once a tick.
- A station is built one block into the ground (`groundOrigin`): its position 1 is the
  world's top layer, as in the suite's templates. A rig that asks for a floor block of its
  own (Pipez's pipe is clicked onto one) gets it from the hall.
- `prove` forces the chunks of the far place and takes the station down on a failure or a
  timeout too (a listener on the test); a station left standing would tick beside the next
  test.
- Everything a row says is read while the station stands (`row` before `advance`), the
  lesson of the pipe benchmark's run 3.
- The first run crashed on Save and Quit, after the save and after the file was written:
  Jade checks every plugin setting for a translation the first time a title screen opens, in
  a dev run only (`CommonProxy.isDevEnv()`), and Pipez 1.2.31 has none for
  `config.jade.plugin_pipez.pipe`. The bench client meets its first title screen on leaving;
  `runClient -Pcompat` meets it at launch. Since 2026-12-09 those two runs get a resource
  pack from `src/devrun/resources` (`bench/DevPackFixes`, the path set in build.gradle) that
  supplies the missing name, so Jade's check keeps running for every other mod, ours
  included. A pack mod's next missing name goes into its `en_us.json`. No gate: a client
  run is the only thing that meets it.
