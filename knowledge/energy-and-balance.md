---
name: energy-and-balance
description: "FE in longs and ints, the FE-capability fraction past two billion, the balance-row meter of EnergyBalanceTests (held buffer, the clip check, the third reading of what arrives by the machine's own push or pull, the edge readings: a tight buffer, a draw from a full one and a fill of an empty one), the transfer pass that comes forward when the buffer is tight, the wake when room is made in a full buffer and when power reaches a consumer that stopped for it, and Symo's ladder of where a new machine lands before it is built, and the bill (BillTests): every machine at its largest and fitted down to what the ground gives"
metadata:
  type: project
---

# Energy, balance rows and the ladder

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

- **Energy amounts are `long`, rates stay `int`**: buffers, stored charge and crystal capacity count
  in longs (late game goes past two billion); FE/t and transfer rates stay ints, since a rate that
  large is not a real balance. The FE capability view clamps to `Integer.MAX_VALUE` as every other
  mod does. Menu sync: a long travels as four 16-bit slices (`huge`/`piece`), an int as a pair.
- **Every machine has a balance row** (`EnergyBalanceTests`): its FE/t measured in world, bare and
  with every upgrade it accepts plus the top tier if it takes one, logged behind `[balance]` --
  `grep -o "\[balance\].*" gametest.log | sort` is the whole table, which is where a config
  number gets retuned from. The meter is the same everywhere: pin the buffer at half full, count
  what the machine put in or took out each tick (nothing fills, nothing starves, positive is made
  and negative is spent), top the inputs up and empty the outputs every tick, and hold the ramp at
  the top so a generator reads at its rating. It lands within a tick of the real figure (a 5k FE/t
  charger reads 4,875 over 40 ticks). A new machine adds its own row; one paid in lumps -- the
  dynamo's landings, the injector's per-item toll (energy moves free since 2026-12-15), a block that only holds power -- logs what it is
  worth per lump instead of a per-tick lie. The Tesla Array has two rows, a size 2 under a clear
  sky and the same array under its own seeded storm (`teslaArrayStormRate`). The assertions are
  "still makes" or "still spends", never the numbers: asserting on the numbers would break the
  build on every deliberate balance change, which is the opposite of the point.
  **A held buffer says what a machine makes and nothing about what leaves it**, so every
  per-tick row is read a THIRD time (`push` or `pull` in the table) with the buffer left alone:
  the fitted machine beside a store that never fills or never runs dry
  (`ForeignInventories.Battery`, under a single block, past the energy hatch of a multiblock),
  its own door opened the way a player opens it, and the count is what arrived in that store.
  Gate: the row fails under 90 % of the metered figure, or of the door's own rate
  (`MachineBlockEntity.ownEnergyRate`) where the door is the smaller. `measure` takes the outlet
  as a parameter, so a new per-tick row cannot be written without one. Seen red on 2026-12-08:
  "tesla_array_storm fitted makes 10,240,000 FE/t and only 737,195 FE/t of it arrived by its
  own push (under 90 %): the transfer pass or the buffer has become the cap". Every other row
  read 100 % (the photovore 106 %: it is paid in meals). The storm figure had stood in the
  ladder below for three months as arithmetic. The same reading for ITEMS and FLUIDS is
  `OwnPassTests` (the `own` rows), written up in `machine-framework.md`.
  **The meter refuses a reading that sat on the buffer's edge** (`Meter.clipped()`, also the
  first thing a bench station's `underItsRating` asks): a tick that ended with the buffer at
  its ceiling, or on its floor for a machine that spends, measured the buffer. The half-full
  pin is `Meter.Pin.HALF`; a machine that makes more than half its buffer in one tick is held
  EMPTY instead (`Pin.EMPTY`, the array in a storm: held empty reads right at any buffer a
  config gives, and at the 25k a coil the array first had, a storm tick was four fifths of
  the buffer). On the half pin the largest array "made" 42.6M FE/t of a rating of 68.16M,
  which was half the buffer it then had a tick and nothing else.
  **The transfer pass comes forward when the buffer is tight**
  (`MachineBlockEntity.hurryTransferIfBufferIsTight`, beside `hurryTransferIfSlotsAreTight`):
  after a tick of work that moved the buffer, a machine whose room (or, for a consumer, whose
  charge) is less than that tick's step asks for its pass now instead of on the tenth tick. It
  asks only when it moves energy itself (an auto flag on a face, a formed multiblock with
  hatches) and only when the step fits through its own door: a bare machine whose face rate is
  under what it makes is capped by the face at any interval and keeps the interval. Cost: one
  comparison a worked tick for a machine with room; a pass a tick for a tight one (a cached
  capability and one transfer call an open face, one block-entity lookup a hatch, items and
  fluids riding along); nothing for an idle or blocked one. The cause it answers: a generator's
  `tickWork` stops on a full buffer and the machine backs off `idleRecheckTicks` (20).
  Gate: the FOURTH reading of every per-tick row (`edge` in the table,
  `EnergyBalanceTests.Edge.squeeze`). For `TIGHT` 60 ticks the test puts the buffer back to
  one and a half ticks of work from its ceiling (from its floor for a machine that spends)
  after every tick, the machine's own push or pull switched on, and counts the ticks it
  worked; under nine in ten is red. It exists because no buffer the config ships with is
  tight any more (the array's grew on 2026-12-09), so the third reading cannot see the hurry
  go: with `requestAutoIo()` taken out of `hurryTransferIfBufferIsTight`, every `push` and
  `pull` row still read 100 %. Seen red on 2026-12-09 by that mutation, all thirteen rows:
  "tesla_array_storm fitted worked on 13 of 60 ticks with its buffer held 15,360,000 FE
  from its ceiling and its own push switched on (under 90 %): the transfer pass no longer
  comes forward when the buffer is tight", the crusher 7 of 60 and the charger 13 of 60 (the
  pull side), the photovore 49 of 60 (paid in meals, the row nearest the line). A row whose
  door is narrower than its work logs `tight NOT READ` and is not asserted. NOT seen red:
  the door exclusion itself.
  **Room made in a full buffer wakes the machine that stopped on it**
  (`MachineEnergyStorage.lower` calls `onRoomMade`, which is
  `MachineBlockEntity.onBufferHasRoom` and `wake()`): every lowering of the buffer
  (`extractEnergy`, `consume`, which is how a hatch's proxy drains its controller, and
  `setEnergy`) asks whether the buffer was full before and is not now, and on that edge the
  machine works on its next tick instead of waiting out `idleRecheckTicks`. The edge is asked
  at the change, never kept in a field (a field goes stale across a load or `setLimits`). So
  a puller that comes less often than every tick (a pad with a Delay, another mod's cable
  that moves in bursts) no longer costs up to twenty ticks of output a visit. A machine whose
  work a full buffer does not stop says so (`stopsOnAFullBuffer()` false): the Surge Bank,
  whose work is the idle interval's own (share-out, rate sample, leak) and would run every
  tick if every draw woke it. Cost: one comparison a lowering; a wake only on the edge from
  full to not full, which a machine that keeps working does not cross. Gate: the FIFTH
  reading (`Edge.drain`, the second half of the `edge` row, generators only): the machine's
  own push closed and the buffer filled, then ten times, five ticks apart, the test sees it
  stand stopped and full, draws two ticks of work out through the door a cable would use
  (the face below, the outer face of the energy hatch) and asks whether it worked on the
  very next tick; one miss is red, and so is a reading that never found it stopped or drew
  nothing. Seen red on 2026-12-09 BEFORE the wake existed, all eleven generator rows:
  "corrosion_cell fitted stood stopped on a full buffer, 1,782 FE was drawn out of it
  through its door, and it worked on the next tick after 1 of 10 draws: room made in a full
  buffer no longer wakes the machine (MachineBlockEntity.onBufferHasRoom), it waits out
  idleRecheckTicks = 20". With `idleRecheckTicks` at 5 or under the row logs `draw NOT
  READ` (the recheck would wake it anyway). HAZARD: the Surge Bank's opt-out has no gate;
  a bank row that counts `tickWork` calls while something draws from it full would be one.
  **Power arriving in a buffer wakes the consumer that stopped for want of it** (the mirror,
  2026-12-09: `MachineBlockEntity.pay`, `MachineEnergyStorage.wakeOnceItHolds`): a consumer
  that cannot pay its next step says what that step costs, and the first raise of the buffer
  that reaches it (`receiveEnergy` at a face, `generate` behind a hatch or the machine's own
  pull, `setEnergy`) wakes it once and forgets the amount. The crusher and the furnace pay
  through `pay`; the Crystal Charger, which takes whatever is there, asks for its first FE
  itself. The amount IS a field, unlike the full edge: the buffer cannot know a step's
  price. It is never saved (after a load the machine looks for itself) and a step dearer
  than the capacity is never told (the recheck looks, as before). Cost: one comparison a
  raise; one wake a stop. Before it, a consumer whose buffer held under twenty ticks of
  work lost supply between about 0.7 and 1 times its demand (arithmetic): the charger fitted
  (14.4 ticks) and the largest Electric Blast Furnace fitted (113,400,000 FE for 7,654,500
  FE a tick, 14.8 ticks) about 2 % at the worst. Gate: the fifth reading of every CONSUMER
  row too (`Edge.nudge`: the door closed, the buffer emptied, two ticks of work put in
  through the door ten times, five ticks apart; one miss is red) and
  `MachineFrameworkTests.aBufferSaysOnceWhenItHoldsWhatTheMachineWaitsFor` (the three ways
  up, once, at the amount). Seen red on 2026-12-09 BEFORE the wake existed, all four
  consumer rows: "resonance_crusher fitted stood stopped on an empty buffer, 2,099,520 FE
  was put in through its door, and it worked on the next tick after 1 of 10 fills".
  NOT built: a generator stopped on a full buffer because its neighbour took nothing learns
  that the neighbour takes again only at its next interval pass, up to ten ticks late each
  time the neighbour stops and starts (a stopped machine does not hurry; a neighbour that
  pulls for itself wakes it at once).
  **The ladder (Symo's, 2026-09-07/08) is where a new machine lands BEFORE it is built**, stated
  bare and fitted in its design note: early generators tens to hundreds FE/t bare (hydrostatic
  32, corrosion cell 33, photovore 180, a vanilla spawner 400, tap 833 at 5x5); mid a few
  thousand fitted (combustor 3,750, photovore 4,120, tap 8,748 at 9x9); late tens of thousands
  to a few hundred thousand (tap 67.5k at 15x15, a maxed Apotheosis spawner 80k, the furnace 250k on obsidian at
  3x7x3); endgame millions (the array 56k to 3.4M, x20 in a storm, measured at size 2 as 512k
  and 10.24M, and at size 5 by the bench world's station as 3.4M and 68M; the furnace 16M at
  7x15x7 on obsidian). Consumers: the charger 50M fitted (ten crystals a tick, 2026-12-15; 5M
  before). Buffers hold seconds of the work; hatches and a full energy slot are uncapped.
  **The machines that MAKE things draw on five energy tiers** (Symo, 2026-12-15, "like
  mekanism does it", `design/energy-tiers.md`): `energy_tiers.energyPerTick` 20 / 100 / 500 /
  5,000 / 50,000 FE a tick of one operation, bare (his "Smaller ladder" the same day, from
  20 / 200 / 2k / 20k / 200k, `design/cost-ladder.md`); a multiblock pays it for every item of its
  lot (the EBF on copper coils, times heat over copper's on hotter ones); upgrades and tiers
  scale on top as before. Each machine names its tier in its own `energyTier` key (crusher 1;
  EBF, Refinery, Reactor 3), read through `machine/EnergyTier`; the old per-machine FE keys stay
  defined and unread. The buffers follow it so each keeps its seconds of work (EBF 100k an
  interior block, Refinery 400k, Reactor 200k); the smallest bare EBF draws 1,500 FE/t, the
  Refinery 2,500, the Reactor 500, and the largest fitted EBF on constantan 95.7M.
  **That a machine pays its tier is read, not trusted** (2026-12-18; a HAZARD for three days,
  and the row the acceptance judge failed): every row of `EnergyBalanceTests` read with
  `Expect.SPENDS` asks `tier(name, meter, machine)` in its bare reading: FE that left the
  buffer a tick the machine worked, over `maxBatch()`, against `EnergyTier.perTick` of the key
  its block's line in `ENERGY_TIER` names, within one per cent (the EBF's line multiplies by
  `heat()` over copper's; the Crystal Charger's says why it has none: what it draws is the
  charge it puts into the crystals). Each row logs a `[balance] <name> tier` line. Seen red
  two ways in one run, each with its own message and no other failure: the crusher's
  `baseEnergyPerTick` returning 25 ("resonance_crusher: bare it pays 25.0 FE a tick for one
  item (25.0 for its lot of 1), and its energy tier 1 says 20.0 (20 FE a tick)"), and the
  refinery's line taken out of the table ("refinery spends FE to work and has no line in
  EnergyBalanceTests.ENERGY_TIER", on both refinery rows). Not seen by it: a machine whose
  row is a `note()` by hand and never goes through `measure`. The tap's rating grows with the SQUARE
  of its plate (`energyPerTickAt15x15` 67,500 times (plates / 225) squared: 833 at 5x5, 3,201
  at 7x7, 8,748 at 9x9), so it is no longer a 7,500 FE/t generator on the first day; brine is
  still a millibucket per `energyPerBrineMillibucket` FE, so one Lithium Carbonate takes about
  5 minutes on a 15x15 and 6.7 hours on a 5x5. The first table
  (corrosion cell 97 fitted, array 0) cost four messages of corrections.
- **The bill is the second table** (`gametest/BillTests`, Symo's call 6 of
  `design/energy-tiers.md`): what every machine costs at its largest and fully fitted, down to
  what the ground gives, and the machine time to make it on the smallest bare machines and on
  maxed ones; `grep -o "\[bill\].*" gametest.log`. It reads the same figures the machines
  run on (`MultiblockControllerBlockEntity.previewBounds` and `wantedAt`, the furnaces'
  `batchFor`, `ticksAtHeat`, `ticksAtHeight`, the plants' `lotTicksFor`, the crusher's
  `knownTicks`), so a config or recipe change moves the bill with it. Its assertion is the
  walk's: a thing of ours left as "gathered" that the overworld does not lay (a recipe gone, a
  recipe type the walk no longer reads) is red, naming the machine and the part; seen red with
  the Chemical Reactor's recipes dropped from the walk ("needs actualgenerators:polymer, which
  nothing makes out of what the ground gives", and corium and the Circuit Board). Two traps of
  its first run: water comes out of the Refinery's ethylene recipe, so water, ethanol and every polymer thing
  sat in one circle and were all taken as gathered (water and lava are gathered now, and a
  circle of vanilla things is let go before one of ours); and a raw iron block undone into nine
  was cheaper than nine raw iron (a block undone into its nine is never a route).
- **The cost ladder** (`BillTests.everyCostTierCostsSeveralTimesTheOneBelow`, Symo 2026-12-15,
  `design/cost-ladder.md`): every machine has a cost tier in `BillTests.COST_TIER`, and each
  tier costs about five times the one below, in raw items with fluids left out. A multiblock is
  priced at its largest and fitted, a one-block machine and the Flux Coupler alone. There are
  two ladders (multiblocks, single blocks), and each compares a tier against the nearest lower
  tier present: at least 2.5 times its dearest, the dearest at most 10 times. The figures on
  2026-12-15: crude 228, plants 1,039 to 1,556, tap 6,497, Annihilation 26,047, Tesla 140,239.
  `[ladder]` rows carry them, `[bill-unit]` rows what one of each item of ours costs. The price
  climbs by the chain: a tier's wall block is crafted out of the tier below's and the tier's
  product, so a recipe change at the bottom moves every tier above it. Seen red with the EBF
  moved to tier 1, the array to tier 4, the charger's entry removed, a name that is nothing of
  ours, and the Flux Coupler at 61 items before its recipe was raised.
- **The FE capability reads the FRACTION past two billion** (`MachineEnergyStorage.
  getEnergyStored` scales what is held by `Integer.MAX_VALUE / capacity` once the capacity is
  bigger than an int): a plain clamp read "full" from two billion up whatever the buffer held,
  and ten energy hatches "all say they are full" in Jade. Jade itself gets the LONGS
  (`compat/jade/MachineEnergyView`, an `IServerExtensionProvider` + client provider at priority
  0, before Jade's own at 9999, for `MachineBlockEntity` and energy hatches through their
  controller), so its bar shows the real figures; other mods reading the capability see the
  right fraction of an int.

## The Crystal Charger works evenly (2026-12-23)

Symo: "the crystal charger swaps between -90k to idle every other tick with a max crystal inside". It
was fed by a pad every second tick, spent all of it on one tick and starved on the next, so the
window's figure (one tick's, his rule below) told the truth about a machine that worked in jumps.
Averaging the figure is retired by his word; the machine was changed instead. `machine/EvenPace`
lays down a pace every `PERIOD` (40) ticks: a fortieth of what came in over the last forty, plus a
share of what lies in the buffer past a reserve of as much again. Over three quarters full it runs at
its full rate, so a rich supply loses nothing. About two seconds of a thin supply stay in the buffer. Discharging is the
same the other way round: the room that was made is what it paces itself by. Gates
`CrystalChargerTests.fedInJumpsItWorksEvenly`, `.emptiedInJumpsItWorksEvenly`, red on the old code.

## The FE/t a window shows is measured (2026-12-19)

Symo, 2026-12-18: "why does it show - 300,000,000 FE/T for a lithium crystal? smth in that
calculation doessnt make sense", and "i generally think the input/putput FE/T number is like
wrong becausse it isnt instantly 0 when the buffer is full and it moves/uses/generated nothing".

Until then `displayedEnergyRate()` was each machine's own guess at what it WOULD do: a
generator on a full buffer showed its rating, a consumer on an empty one its price, and the
Crystal Charger showed `min(ratePerTick, needed - moved)`, which with a full slot of energy
upgrades (no rate cap) is the charge the crystal still lacks. Eleven overrides, each a
different guess.

Now every FE a machine makes or spends for its work goes through `MachineBlockEntity.make` /
`spend` (`pay` spends) and is counted in a `machine/EnergyMeter`: twenty slots, one a tick,
found by the game time, never saved, no ticker. Only the Surge Bank and the hatches keep
their own (they show what passes). Not counted: the Tesla Array's seeding, face transfers,
what a network takes out of an injector (the injector has its own meter for that,
`paidOverTheLastSecond`, and that one stays a mean of twenty ticks, his ask of 2026-12-17).

**The figure is one tick's, not a second's mean** (2026-12-19). For a day
`displayedEnergyRate()` was the meter's mean over its twenty ticks, the agent's call; he sent
it back: "FE/t number should be per tick like every other mod does it i think not per second
aggregated only sent when the client needs it ofc". Now it is `EnergyMeter.at(now, tick)`
for the last tick the machine ticked (`MachineBlockEntity.shownTick`: this tick when the
machine has already ticked on it, the one before when a window asks first), worked out when a
window or Jade asks and sent to nobody else. What follows, said to him: a machine fed less
than it draws works one tick and starves the next, so it shows its rate and nought in turn;
the Photovore and the Impact Dynamo, paid in lumps, show the lump on its tick and nought
between; the Surge Bank shows what passed its faces on the tick, its own leak kept out of the
figure (the agent's call, his to change).

Gate: the `shown` reading of every `EnergyBalanceTests` row (working, within a tenth of what
the buffer saw on that tick; a figure on any tick it stands still on a full or an empty
buffer is red) and `SurgeBankTests.theFigureABankShowsIsWhatPassedOnThatTick`. Seen red on
every row before the first fix, e.g. "crystal_charger fitted: ... it shows 0 FE/t and its
buffer saw -50,000,000 FE/t", "tesla_array_storm fitted: ... standing still for 26 ticks on a
full buffer, it shows 9,702,400 FE/t"; the per-tick form by the mutation `shownorder`.
