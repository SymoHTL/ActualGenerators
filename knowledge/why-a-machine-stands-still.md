# Why a machine stands still

**What happened.** Symo, 2026-12-15, after 58 minutes in the client: "the crude blast furnance
says "No fire" but i have all the inputs it needs (coald irondust and calcite blend --- we need
clear errors saying why nothing is happening)", and on 2026-12-16: ""No fire" fix the status
messages for every block that has one". The furnace's window had one line for every way it can
stand still: no charge, one dust where steel takes two, no fuel, no output hatch in the wall, an
output hatch that is full. Every other machine said nothing at all. Which of those his furnace
was in cannot be told afterwards; by reading, the chain from hatch to fire was sound, so it was
one of the cases the window did not name.

**What is built** (`machine/Halt`, 2026-12-16).

- `Halt` is the list of reasons, `NONE` first. `key()` is `gui.actualgenerators.halt.<name>`.
- A `tickWork` that gives up returns `stop(Halt.X)` instead of `false`
  (`MachineBlockEntity.stop`). `serverTick` clears the reason before every look and when the
  machine worked, sets `REDSTONE` while the redstone mode holds it, and keeps the last reason
  through the idle back-off. `pay` says `NO_POWER` itself.
- The reason is the ONE thing a player acts on first, in this order for a controller
  (`MultiblockControllerBlockEntity.whyNothingMatches`): no input hatch of any kind it takes, no
  item output hatch where it has no other door for a result, nothing in the hatches
  (`NO_INPUT`), some of every ingredient of a recipe it runs but not a whole lot (`TOO_LITTLE`),
  else `NO_RECIPE`. A recipe that matched and could not start leaves its own reason and that one
  wins: `TOO_COLD`, `whyNoRoom` (the missing output hatch or `NO_ROOM`), `NO_FUEL`.
  `whyFull()` and `whyUnpaid()` say `NO_ENERGY_HATCH` when the wall has none, else
  `BUFFER_FULL` / `NO_POWER`.
- The Crude Blast Furnace reads coal alone as `NO_INPUT` (fuel waiting for a charge), not as a
  thing it has no recipe for.
- It travels as `MachineMenu.DATA_HALT` (the ordinal) and is drawn by the framework, red, in
  `MachineLayout.STATUS`, the row of the inventory label of every machine window; Jade gets the
  same line (`MachineStatusProvider`, not for `NONE` or `NOT_FORMED`, which Jade shows its own
  way). A screen never writes a reason of its own.
- The field is `@NotSaved`: the first tick after a load that does no work says it again.

**The gates.** `MachineFrameworkTests.everyMachineThatIsNotWorkingSaysWhy` places every machine
of ours fresh and reads the reason against a table in the test (a new machine with no line is
red), checks that every reason has a text in every shipped language and that the text fits the
status box. `CrudeBlastFurnaceTests.aFurnaceThatDoesNotLightSaysWhatItWaitsFor` walks one box
through eight ways of standing still. Both were seen red with `halt()` answering `NONE`.

**Two traps the tests themselves fell into.**

- The furnace test's last step waited 320 ticks for one steel; the recipe is 400 at the smallest
  height, so the furnace was still burning and said `NONE`. A wait is the recipe's own number
  (`BlastSmeltingRecipe.DEFAULT_TICKS`), never a guess (the same trap as the combustor's 1,000
  ticks in `gametest-traps.md`).
- `aChargePutIntoTheHatchByHandLightsAFurnaceThatStoodIdle` was green on its first run AND with
  `controller.wake()` taken out of `HatchBlockEntity.contentsChanged`, while twelve other tests
  went red: its clicks fell on the tick before the furnace's own idle look, every
  `idleRecheckTicks` (20). A test of a wake first makes the machine look (`wake()`, two ticks
  earlier), so its next look of its own is a whole back-off away. With that, the mutation gives
  "light the furnace within 4 ticks; it says NO_INPUT and its hatch holds 11".

## What saying why costs (2026-12-17)

Symo: "also measure how and if the new error message have some kind of performance impact".
Measured on the Crude Blast Furnace, the machine with the most reasons, standing still for
20,000 ticks in each of eight states (`CrudeBlastFurnaceTests.aFurnaceThatDoesNotLightSaysWhatItWaitsFor`
logs a `[perf]` row a state; the figure is the WHOLE idle tick of the controller, the look
that names the reason included):

| it waits for | ns a tick |
|---|---|
| a recipe for what is in the hatch (`NO_RECIPE`) | 168 |
| enough of an ingredient (`TOO_LITTLE`) | 160 |
| an input (`NO_INPUT`) | 133 |
| fuel (`NO_FUEL`) | 126 |
| room (`NO_ROOM`) | 101 |
| an output hatch | 87 |
| an input hatch | 56 |
| its structure (`NOT_FORMED`) | 12 |

A tick is 50,000,000 ns, so the worst is 0.0003 % of one, and a thousand furnaces standing
still are 0.17 ms a tick. Why it is that little: `stop(Halt)` is one field write; the reason
goes to a client only while that machine's window is open (`MachineMenu.DATA_HALT`) or Jade
looks at it; the one real walk, `whyNothingMatches` over the recipes, runs on the idle look,
once every `idleRecheckTicks` (20), and only when the cheap checks before it passed. In the
showroom's spark profile of the same day the whole mod is 0.3 % of the server thread and no
frame of `Halt`, `stop` or `why...` shows in it.
