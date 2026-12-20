---
name: pipe-benchmark
description: "The comparison run (`runGameTestServer -Pbench`, gametest/PipeBenchmark): the same job by our pads, Pipez and Logistics Network, what is timed and what is not, how to read a `[bench]` row and its noise, which rows fail instead of lying, the 2026-12-08 numbers and how far they moved between runs, and the three things the benchmark found (a 100 ms pass behind full stores, a baseline that wanders, a harness that asked a rig for a number after the rig was gone)"
metadata:
  type: project
---

# The pipe benchmark: the same job by three movers

Symo, 2026-12-08: "can we get number for pipez and by Almana21 Logistics Network", then
"pipe benchmark we need".

`./gradlew runGameTestServer -Pbench` runs `gametest/PipeBenchmark` and nothing else, among the
mods of `compat_mods`, in `run/gametest-bench`. Nine to ten minutes (9 min 9 s to 9 min 19 s
over four runs). Nothing else may use Gradle or the CPU meanwhile: the rows are wall-clock time.
Rows go to the log as `[bench] ...` (`grep -a -o "\[bench\].*" <log>`) and to
`run/gametest-bench/bench/pipes-<stamp>.txt`; `[bench-step]` lines are progress only. Local
only, never in CI.

## The job

A hall with nothing else in it: 300 barrels in two walls, every sixth a source (50) and the
rest receivers (250; 133 in the first wall, 117 in the second). At the start of every tick the
harness puts every barrel back to what the row's load says, by writing the barrel's item list
directly, so nobody is told:

- `flowing`: sources full, receivers empty.
- `half`: the first wall's receivers full, the second wall's empty. A factory filling up.
- `blocked`: every receiver full. A factory that has backed up.
- `dry`: sources empty.

Each mover is built the way a player builds it (pads and injectors by our rig helpers, a
Pipez pipe and its upgrade by clicks, a Logistics Network node by a crouch-click, all foreign
calls by reflection) and run at three settings:

| setting | pads | Pipez | Logistics Network |
|---|---|---|---|
| `bare`, as placed | 4 a send every 10 ticks, nearest first | 4 a pull every 20 ticks, round robin | 8 a send every 20 ticks, priority |
| `matched`, the same job | 320 every 5 ticks, nearest first (ultimate tier) | 64 every tick, nearest first (Ultimate Upgrade) | 64 every tick, nearest first (upgrade tier 3) |
| `best` | 2,048 every 5 ticks (ultimate tier) | its matched row is its best | 10,000 a send every tick (upgrade tier 4) |

Since 2026-12-11 a pad's tier is a RATE (Symo's ladder, `MachineTier.linkRate`) and an item pad
sends at most every five ticks, so the pads' `matched` row carries the same rate as the others
in one send per wait. The rows quoted below were measured before that, at 32 a send every 10
ticks bare and every tick with netherite; a new run replaces them.

The matched job is 3,200 items a tick. The pads' injectors are topped up by the harness every
tick: what the pads cost in FE is not part of this comparison.

## What is timed

The whole server tick: from the end of the benchmark's own `ServerTickEvent.Pre` handler
(priority HIGHEST) to the start of its next call. Whatever a mover does, wherever in the tick
it does it (a block entity, an entity, a tick event, a queued task), is inside; the refill of
the barrels is in the handler and outside. A gametest server does not sleep between ticks, so
a timed tick starts no sooner than 50 ms after the one before (`pace`), as on a server that is
keeping up.

The hall without a mover is the baseline, in two kinds: `still`, and `notifying`, where every
barrel calls `setChanged()` once inside the window as a machine whose contents changed does.
`flowing`, `half` and `bare` rows are notifying and stand on the notifying baseline; `blocked`
and `dry` on the still one. Each baseline is taken before the mover is built and again after
it is gone.

## Reading a row

    [bench] mover=pads step=matched load=flowing ticks=400 mean_us=561.0 median_us=520.1 ...
      over_50ms=0 alloc_kb=209.9 cpu_all_us=78.1 baseline_us=330.9 above_baseline_us=230.0
      noise_us=2.8 items_per_tick=3200.0 nominal_per_tick=3200.0 us_per_1000_items=71.89
      drawn=1280000 arrived=1280000 rate="64 a send, a send every 1 ticks, ..."

- `mean_us` to `max_us`: the whole tick, mover and hall together. `over_50ms`: ticks the
  server would have skipped.
- `baseline_us`: the middle of the opening and the closing baseline. `above_baseline_us` is
  the mover's own cost and the number to compare. `noise_us` is half of how far the two
  baselines lie apart: a difference smaller than that is not a difference.
- `alloc_kb`: what the server thread allocated a tick. `cpu_all_us`: CPU of the whole process
  a tick; the counter steps in 15.6 ms here, so over 400 ticks it reads in steps of 39 µs. It
  is the column that shows work on OTHER threads (a garbage collector kept busy).
- `items_per_tick` against `nominal_per_tick`, `drawn` against `arrived`: whether the mover
  did the job the row is named for. `rate` is what a source was set to, read while the rig
  stood.

Nothing asserts a number. A row that is not a measurement FAILS the test instead of being
printed as one: a flowing or half row that moved nothing ("so its time is the time of doing
nothing"), a matched flowing row under 90 % of the job, pads whose `drawn` and `arrived`
differ, a matched flowing row that does not stand three times above its noise, a run not over
at its last tick.

## 2026-12-08, run 4 (µs a tick above baseline)

| row | pads | Pipez | Logistics Network |
|---|---|---|---|
| matched flowing, 3,200 items a tick | 230.0 (noise 2.8) | 1,104.5 (3.6) | 3,158.0 (23.5) |
| the same per 1,000 items | 71.9 | 345.2 | 986.9 |
| allocated a tick, KB | 210 | 583 | 2,436 |
| matched half, still 3,200 a tick | 558.4 | 5,012.4 | 10,265.6 |
| matched blocked | 125.5 | 19,838.6 | 3,354.2 |
| blocked: median / max tick | 207 / 5,608 | 18,223 / 99,324 | 220 / 139,087 |
| blocked: ticks over 50 ms of 400 | 0 | 1 | 10 |
| blocked: allocated a tick, KB | 84 | 88,381 | 1,059 |
| matched dry | 10.5 (noise 7.0) | 2,640.6 | 105.4 (noise 44.4) |
| best | 566.9 at 25,600 a tick | as matched | 5,554.3 at 86,400 a tick |
| best per 1,000 items | 22.2 | 345.2 | 64.3 |
| bare | 126.5 at 160 a tick | 127.1 at 10 a tick | 142.8 at 20 a tick |

What it says: at the same job the pads cost a fifth of Pipez and a fourteenth of Logistics
Network. Pipez pays every tick when nothing can move (18 ms a tick blocked, 88 MB allocated a
tick, 2.6 ms a tick with empty sources). Logistics Network backs off when blocked and then
tries everything at once: ten ticks of about 130 ms in twenty seconds. Its ceiling is higher
than ours (86,400 items a tick against 25,600) at three times the cost an item.

**The same row moved between runs.** Matched flowing over three clean runs of that evening:
pads 241.7 / 175.2 / 230.0, Pipez 1,409.2 / 1,669.4 / 1,104.5, Logistics Network 2,931.5 /
3,185.3 / 3,158.0. `noise_us` is the wander inside one run (a few µs); between runs a row
moved by up to a third. So: Pipez 5 to 9 times the pads, Logistics Network 13 to 18 times,
and never a claim about a difference of twenty per cent from one run each.

What it does NOT say: anything about a client, about energy or fluids, about a network across
chunks or dimensions, about inventories other than a 27-slot barrel, about more than one kind
of item. One machine, one JVM, one hall. Whether ATM10 ships Logistics Network was not checked.

## 2026-12-12, run 5, after the reach move and the picker fix (µs a tick above baseline)

| row | pads | Pipez | Logistics Network |
|---|---|---|---|
| matched flowing, 3,200 items a tick | 159.0 (noise 20.4) | 1,323.9 (0.4) | 3,089.5 (12.5) |
| the same per 1,000 items | 49.7 | 413.7 | 965.5 |
| allocated a tick, KB | 209 | 582 | 2,430 |
| matched half, still 3,200 a tick | 281.3 | 5,680.9 | 10,605.1 |
| matched blocked | 122.9 | 19,170.2 | 3,744.8 |
| blocked: median / max tick | 266 / 9,413 | 18,176 / 32,245 | 359 / 166,424 |
| blocked: ticks over 50 ms of 400 | 0 | 0 | 10 |
| matched dry | -41.3 (noise 23.1) | 2,514.2 | 154.5 (noise 1.4) |
| best | 466.2 at 17,280 a tick | as matched | 4,920.3 at 86,400 a tick |
| bare | 69.6 at 20 a tick | 135.5 at 10 a tick | 209.0 at 20 a tick |

Every row inside run 4's spread or below it; drawn equals arrived on every flowing row. The
pads' `best` and `bare` rows carry a different nominal rate from run 4's (17,280 and 20 a tick
against 25,600 and 160): the bench's pad settings changed with aca999a (the Ultimate tier,
2026-12-11, after run 4), so those two rows are not compared across the runs.

## 2026-12-12, run 6, after the Keep-only stock (635c51a)

| row | pads | Pipez | Logistics Network |
|---|---|---|---|
| matched flowing, 3,200 items a tick | 162.9 (noise 10.5) | 1,560.1 (27.7) | 2,785.4 (7.9) |
| the same per 1,000 items | 50.9 | 487.5 | 870.4 |
| allocated a tick, KB | 194 | 565 | 2,422 |
| matched half, still 3,200 a tick | 239.1 | 4,979.6 | 9,169.0 |
| matched blocked | 124.2 (noise 25.3) | 16,429.6 | 2,989.3 |
| blocked: median / max tick | 181 / 6,392 | 16,193 / 60,922 | 277 / 122,518 |
| blocked: ticks over 50 ms of 400 | 0 | 1 | 10 |
| matched dry | -36.4 (noise 25.3) | 2,802.0 | 144.3 (noise 15.6) |
| best | 402.3 at 17,280 a tick | as matched | 4,517.2 at 86,400 a tick |
| bare | 88.3 at 20 a tick | 90.0 at 10 a tick | 174.2 at 20 a tick |

Run 5's settings, so every row compares: the pads inside run 5's spread on every row, the half
row a little lower (281.3 to 239.1); the allocation a tick down from 209 to 194 KB, which is
the Keep-only `LinkTransfer.Stock` (built only for a pad that keeps a stock, and no bench pad
does). Drawn equals arrived on every flowing row. `run/gametest-bench/bench/pipes-2026-12-12_19.45.44.txt`,
555 s, "All 3 required tests passed".

## What the benchmark found

**A 100 ms pass behind full stores (ours).** Run 2's blocked row for the pads: mean 2,543 µs,
max 102 ms, ten ticks of 400 over 50 ms. A pass that moves nothing backs off for
`idleIntervalTicks` (40) (the whole network then; since 2026-12-20 each sender for itself,
`knowledge/logic-pads.md`), so all fifty senders tried again in the same tick every two
seconds, and each send asked every slot of every receiver about every slot of its source: 50
senders × 27 source slots × 250 receivers × 27 slots, nine million questions a pass, all
answered no. Now a receiver that took none of an item is not asked about that item again in
the same send (`LinkTransfer.Refusal`). Afterwards (runs 3 and 4): mean 277 and 336 µs, max
7.9 and 5.6 ms, no tick over 50 ms. Gate `ForeignInventoryTests.
aFullStoreIsAskedOnceASendNotOnceASourceSlot`, a mixed source so the answer has to be kept
per item; seen red with `if (false && ItemStack.isSameItemSameComponents(...))` in
`Refusal.of`: "asked 568 times ... once through its slots for each is 82".

Not taken: remembering a refusal ACROSS sends (for `idleIntervalTicks` or until the block
changes). It would notice a freed receiver up to two seconds late, and the half row, where
that memory would pay, costs the pads 0.43 to 0.56 ms a tick at full throughput.

**A baseline that wanders.** Run 1 timed the first mover on a server whose own tick was not
yet compiled: 415 µs of baseline under it and 206 under the other two, so its rows read too
cheap. Hence `SETTLE`, 6,000 ticks before the first baseline in the JVM. Run 2 then had
baselines of 144 to 228 µs minutes apart with nothing in the hall, and failed two movers on a
rule that allowed the baseline a quarter of itself. The wander is the machine's: it is now
measured from both sides, printed as `noise_us`, and only a row that drowns in it fails.

**A harness that asked after the rig was gone.** Since the rows are written at the end
(against both baselines), run 3 asked each rig for its nominal rate after the rig had been
taken down. Pipez reads it from a pipe that no longer stood: its eight measured rows were
lost to an exception. The other two answered with their LAST setting, so every row carried
the bare nominal. A row's rate and nominal are now captured when its step closes. The lesson
for the next harness: everything a row says is read while the thing it describes stands.

**Seen red.** With Logistics Network's channel never enabled and the pads' injectors emptied
every tick (two one-line mutations), the run failed exactly those two movers by name ("moved
nothing in 400 ticks ...", and for Logistics Network also "46.6 us above a baseline that
moved by 67.8 us") while Pipez passed with whole rows.

## Traps of the foreign rigs

In `pack-compat-run.md` ("Logistics Network: in the room, with nothing behind a face") and in
the rigs themselves (`PipeBenchmark.Pipez`, `.LogisticsNetwork`). Two that cost a run: a
Logistics Network channel carries nothing until it is enabled and a source is a channel on
EXPORT (the rig looks sixty ticks into its first warm-up and turns the sources to IMPORT if
nothing arrived); Pipez's pipe is clicked into place on a floor, so the hall has one.
