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

## A machine whose reason changes every tick (2026-12-17)

Symo, on the table above: "yeah but what if they switch from 1 tick to the next between status
messages?" Two machines do that for as long as they stand: a consumer fed less than it draws
(it works a tick, says `NO_POWER` the next, and `wakeOnceItHolds` wakes it when the price is
in) and a generator on a full buffer whose consumer draws less than it makes.

The reason itself was never the cost: a changed reason is the same field write as an unchanged
one, and a client hears of it only as one `DATA_HALT` value while that window is open. What
cost was beside it. Every start and every stop called `syncToClients()`, a block update plus
the block entity's WHOLE save to every client tracking the chunk, and nothing a client draws
reads `working` (its readers are a controller's comparator and the crusher's rate for the
menu, both on the server). Measured on a fitted Resonance Crusher
(`EnergyBalanceTests.aMachineThatStartsAndStopsEveryTickTellsNoClient`, 20,000 ticks a state):

| the crusher | ns a tick |
|---|---|
| works every tick | 3,476 |
| fed on every other tick: 20,000 starts and stops, 20,000 changes of reason | 1,752 |
| stands still | 100 |

So a machine that flaps costs about half of one that works, because it works half the ticks;
the change of reason adds nothing that shows. What a start or a stop used to add: 768 bytes of
save, 8,993 ns to build, and a packet to every client near, up to twenty times a second a
machine. A hundred underfed crushers were 1.5 MB a second to each client near them and 18 ms
of every second building saves nobody read. Since 2026-12-17 a start or a stop sets the field
and marks the chunk for saving (`setChanged`, which is also what a comparator hears), and
tells no client.

The gate is on the class: the fifth (`edge`) reading of every row of `EnergyBalanceTests`
drives each machine through ten stops and starts and reads off its chunk
(`gametest/Told.queued`, the holder's set of changed blocks, read after the machine's own tick)
whether the tick asked for its block to be sent; the row ends "its block sent to its clients on
N of 51 ticks" and N above nought is red. Seen red with the old code on all 19 rows, 21 of 51
ticks each. The probe proves itself at the end of every reading: a `sendBlockUpdated` by hand
must show up in the same set, or the count read nothing.

## The reason is held for a second (2026-12-18)

What was left of the question: the red line in the window and in Jade blinked with the machine,
up to ten times a second, since a machine that works says nothing. Asked, with three options
(hold it a second, leave it blinking, a separate word for "runs short of power"), Symo picked
"(a) Hold one second".

`MachineBlockEntity.halt()` is now what the machine SAYS, and the raw field is private, so the
window's `DATA_HALT` and Jade's line cannot read anything else. `serverTick` stamps the reason
and `game time + HALT_HOLD_TICKS` (20) on the working-to-stopped edge only; `halt()` returns the
standing reason while there is one, else the stamped one while the game time is under the
stamp. Both fields are `@NotSaved`. Cost: one write on a stop that follows work, one comparison
on a read (a window open on the machine, a Jade look), nothing a tick. On the crusher fed on
every other tick the reason it gives changed 20,000 times in 20,000 starts and stops before and
0 times with the hold, so an open window's data slot no longer flips either.

Calls made while building it, his to change:

- EVERY reason is held, not only `NO_POWER` and `BUFFER_FULL`: a machine short of ore on every
  other tick blinks the same way.
- Only a stop that cut WORK short is stamped. A stopped machine looks again every
  `idleRecheckTicks` (20) and fails again; stamping there would keep a reason on the line for
  up to a second after a player put it right. A machine that stood still says nothing on the
  tick it works.
- The later stop's reason wins inside a hold.
- Twenty ticks is a constant, not a config key.

Gates: the `edge` reading of every per-tick row counts, over its ten stops and starts, the ticks
on which the machine worked again and still said what had stopped it (the row ends "still
saying NO_POWER on 10 of those 10 ticks it worked again"; fewer than ten is red), and
`aReasonThatCutWorkShortStaysSaidForASecondAndNoLonger` walks one crusher on the server's own
ticks: said through the hold and `NONE` from tick 20, the later of two reasons, `NONE` after a
long stop. Seen red before the hold existed: all 19 rows ("still said what had stopped it
after 0 of them") and the crusher test ("1 ticks after that stop it says NONE and should say
NO_POWER"). Two mutations afterwards, a run each since both hit the crusher test: the hold
never running out ("20 ticks after that stop it says NO_POWER and should say NONE"), and a
stamp on every failed look instead of the edge ("the crusher stood without power for 23 ticks,
longer than the hold of 20, and on the tick it works again it says NO_POWER"); the second also
turned `CrudeBlastFurnaceTests.aFurnaceThatDoesNotLightSaysWhatItWaitsFor` red ("while it burns
it says NO_FUEL, not NONE"), so a furnace lit after a long wait is a second guard of the edge.

One trap on the way: the crusher test's first green-candidate run was red for its own rig. The
step that takes the ore away did not hand it back on the tick the crusher stopped, so the next
step's "works again" failed with the rig's message, not the hold's. A red counts only with the
message its defect should give (`gametest-traps.md`).

A manual loop of `serverTick` calls does not advance the game time, so inside the `[perf]`
test's loop a hold never runs out; the "changed 0 times" there is also what a real underfed
machine does, since every stop stamps again within the second.

## One place (2026-12-19)

Symo, 2026-12-18, of the Crude Blast Furnace: "with only coal it says in the UI both No fire
and Nothing to work on at the bottom". The status line had been added beside readout lines
that already said a reason in red, and seven windows said theirs twice (the walker's red:
"7 windows say why their machine stands still twice"). Now the status line is the one place:
the furnace's fire line is drawn only while it burns, an unformed controller's readout is its
sizes and the shell hint, the Annihilation Furnace's heat line is always "Heat N%" and its
load line red only while the furnace works under full load, the tap's pocket line always
"Pocket N%". Which lines went and which stayed plain is the agent's choice, his to change.
Untouched: a hatch's "no structure", the Tesla Array's and the Surge Bank's lines. Gate
`MachineFrameworkTests.aWindowSaysWhyItsMachineStandsStillInOnePlace`.
