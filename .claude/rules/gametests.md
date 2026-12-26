---
paths:
  - "src/main/java/**/gametest/**"
  - "src/main/java/**/bench/**"
  - "src/main/java/**/client/SparkAutoProfiler.java"
---

# Gametests, bench world and showroom

Traps and rigs: `knowledge/gametest-traps.md`. Machine, energy and logistics logic needs gametests.

- **Test the GESTURE, not the method**: `player.gameMode.useItemOn` through `LogicPadTests.rightClick` and
  `LogicPadTests.testPlayer`, menu buttons by pressing them, never `ItemStack.useOn` or a block method. Build the rig the
  way a player builds it.
- **All tests share ONE server**: find your own network by id, never assert a global count (a chunk's heat pocket is
  one), never SET a config value. A rig that has to switch something of the whole server (PvP) runs in a `batch` of its
  own and puts it back. HAZARD: no gate.
- **A rig or walker throws a `GameTestAssertException` and nothing else**: any other exception inside a sequence ends the
  whole server with every later result. Gate: `checkRigsFailTheirOwnTest`.
- **A test green on its first run gets a mutation**, and a red counts only with the message that mutation should give.
- A class of bug gets a walker over the registry (every machine, window, menu, block), red for anything with no line in
  its table. The doc comment on the test says what it walks and why it exists.
- A test that needs the sky carries `@GameTest(skyAccess = true)`.
- Under `-Pcompat`: a rig that breaks a block whose mod ticks it after its chunk is gone crashes the server at random
  (`OUTLIVES_ITS_CHUNK` in `CompatTests`). HAZARD: no gate. `knowledge/pack-compat-run.md`.

## Bench world and showroom (dev only, never in the jar)

- The stations are the gametest rigs (`BenchStations`, `ShowroomStations`), each at its largest size. Gates:
  `BenchStationTests`, with `theShowroomRunsOnItsOwn` and `noShowroomStationIsFedByCode`; `-Pcompat` only
  `CompatTests.theShowroomsModsRunOnTheirOwn`. A new machine gets a station. `knowledge/bench-world.md`,
  `knowledge/showroom.md`.
- Every dev-client session is a spark profile (`SparkAutoProfiler`) in `run/config/spark/`; the bench client is not,
  unless `-Pprofile` stands beside `-Pbench`. Gate: `tools/sparkreport.py --selftest`.
