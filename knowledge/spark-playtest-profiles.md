---
name: spark-playtest-profiles
description: Where the dev client's spark profiles land and how to read one playtest against the last (tools/sparkreport.py); Symo's 2026-09-09 ask
metadata:
  type: reference
---

Symo, 2026-09-09, after not finding the renderer slices on the F3 pie: "maybe we should add spark
to the debug client and automatically start a profiler when entering the world and stopping it
when i leave the world then you can compare all the values from 1 playtest to the next".

- Profiles: `run/config/spark/profile-<yyyy-MM-dd_HH.mm.ss>.sparkprofile` (protobuf, spark's
  `--save-to-file`), one per world session, comment = the world name. Written by spark on its own
  thread when the player leaves the world; a window closed in-world may lose it.
- Reader: `python tools/sparkreport.py` (newest against the one before; two paths for a chosen
  pair; `--thread "Render thread"`, `--top N`, `--mod id`, `--selftest`). Shares of the thread's
  sampled time, deltas in percentage points. Render thread and Server thread only.
- Trap (2026-09-09): spark runs its commands on a worker thread and every chat line goes through
  `ClientCommandHandler.getSource()`, which NPEs once `Minecraft.disconnect` has nulled the
  player; a stop issued at `LoggingOut` lost the whole profile that way. The handler now holds
  the leaving in `Minecraft.managedBlock` (serving spark's `executeSync` hop for the world
  statistics) until `profile-*.sparkprofile` appears, ten seconds at most.
- The code: `client/SparkAutoProfiler` runs `sparkc profiler start --thread Render thread
  --thread Server thread` a hundred ticks after `ClientPlayerNetworkEvent.LoggingIn` (retrying
  until spark's client commands have arrived with the server's command tree) and `sparkc profiler
  stop --save-to-file --comment <world>` on `LoggingOut`, holding the thread until the file is
  written. Dev only (`FMLEnvironment.production`),
  spark `localRuntime` only.

- First real profiles (2026-09-09 16:42 and 16:46, 45 s and 41 s in "New World"): render thread
  83% inside GL calls with vsync OFF (Symo) -- `glBindVertexArray` is where the CPU blocks when
  the driver's queue is full, `glGetUniformLocation` is vanilla's per-`ShaderInstance.apply`
  sampler lookup, a synchronous query -- so that share is the driver, not a wait for the monitor.
  The mod 0.5% self / 7.4% inclusive, most of it `MachineScreen.render` with a window open, the
  three renderers about 1% each; server thread 91% parked. Two short sessions differ by under a
  point everywhere: that is the noise floor. spark writes the file in about 1.3 s, which is what
  the logout hold costs.

**How to apply:** after every playtest with a performance ask, run the report and quote the
deltas (the mod's share of the render thread, its top methods) in the answer; see
[[fewer-rounds]] and `TODO.md` ("In game, not yet seen").
