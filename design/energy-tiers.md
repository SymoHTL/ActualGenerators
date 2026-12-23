# Energy tiers, free energy on the pads, the tap and the charger (2026-12-15)

Symo's balance review of the `[balance]` table of 2026-12-13. Recipes and config are not save
data, so all of this can still change after the pack world's first day; the new config keys are
frozen names (`frozen-ids.txt`).

## 1. What he said (2026-12-15, verbatim)

"energy_injector, it shouldnt cost energy to move energy
basically all machines that are directly for producing stuff should use around the same amount of
energy like mekanism does it, however we will have like 5 tiers of energy usage where the simpler
machines sit in tier 1 and the hardest in tier 5
crystal charger fitted rate needs to be 10x
wait the ebf_largest_constantan does 105 items per tick, damn, i sadly dont think we have a recepie
that expensive yet, but i like it
geothermal_tap needs adjustment i think it is currently way to strong for early game, it needs to
scale better
otherwise looks good, maybe a second table what each of them cost in raw materials + time for max
upgraded crafted (all base materials + how long for a max size/upgraded machine)"

## 2. The calls and his answers (2026-12-15, through the question tool)

1. **Tier FE/t**: "20/200/2k/20k/200k". FE a tick for ONE operation, bare; a multiblock pays it
   for every item of its lot; speed, overclock and the tier upgrade scale on top as before.
   Lowered the same day to 20/100/500/5k/50k, his "Smaller ladder" with the plants kept at tier
   3 (`design/cost-ladder.md`), the buffers by the same factor.
2. **Which machine sits where**: "Crusher 1, everything else 3, but now i think we have to tweak
   the pad recepie since it basically needs a tier 3 power consuming machine". The Resonance
   Crusher is tier 1; the Electric Blast Furnace, the Refinery and the Chemical Reactor tier 3.
   Tiers 2, 4 and 5 have no machine yet.
3. **The pads**: "Whole network, no board". The pads, the Energy Injector and the Linking Tool
   take a copper ingot where they took a Circuit Board; the board stays in the diamond tier
   upgrade and the Flux Coupler. This undoes call 1 b of `design/re-gating.md` for the network.
4. **The tap**: "Grows with area squared". The rating is the 15x15 plate's 67,500 FE/t times
   (plates / 225) squared, times the depth as before: 833 at 5x5, 3,201 at 7x7, 8,748 at 9x9,
   19,521 at 11x11, 38,083 at 13x13, 67,500 at 15x15.
5. **The charger**: "10 crystals at once". Bare it fills one crystal at a time as now; once its
   rate passes a crystal a tick it takes as many crystals at once as the rate covers, up to ten
   (`crystalsAtOnce`). A crystal still holds 5,000,000 FE; fitted, ten a tick is 50,000,000 FE/t.
   (Since 2026-12-18 that crystal is the Lead Flux Crystal, and since 2026-12-23 it is the first of
   five and holds 2,000,000 FE: `design/battery-chemistries.md` section 8.)
   The buffer doubles with it (8M to 16M bare, 144M fitted) so a fitted tick fits in it twice.
6. **The second table**: "Both columns". Every machine at its largest, every upgrade slot full,
   the best tier and the cheapest hatches it needs, in the materials a player mines; and the time
   the machines of the mod take to make it, once on the smallest bare machines and once on maxed
   ones.
7. **Moving energy**: free. Items and fluids still pay the injector (10 FE an item, 10 FE a
   bucket); energy pays nothing. A network still needs an injector: the reach is fitted in it.
8. **The largest fitted plants draw more than any generator makes** (the table of 2026-12-15):
   the Electric Blast Furnace at stop 3 on constantan 382.7M FE/t, the Refinery 328M, the Reactor
   182M, against 68.16M from the largest Tesla Array in a storm; fitted costs about 9.3x bare an
   item. Asked: (a) leave it, a full fit is a choice and a smaller box or fewer upgrades runs;
   (b) cap what fitted costs an item at a multiple of bare; (c) cap the lot at what a stormed
   array feeds. His answer: "a".

## 3. How it is built

- `machine/EnergyTier`: the five FE/t figures are one server-config list
  (`energy_tiers.energyPerTick`), and each machine that makes things names its tier
  (`energyTier` in its section). The old per-machine figures (`energyPerTick` of the crusher,
  `energyPerItemTickPerHeat` of the furnace, `energyPerOperationTick` of the plants) stay defined
  and unread, their comments saying so (`.claude/rules/saves.md`, "Frozen names").
- The Electric Blast Furnace draws its tier on copper coils and more on hotter ones by the ratio
  of the heats (`tier x heat / copper heat` an item), and finishes sooner by the same ratio, so an
  item still costs the same on any coil.
- The buffers keep their seconds of work: the furnace, the Refinery and the Reactor hold the same
  number of ticks of their own bare work as before.
- The tap reads `energyPerTickAt15x15`; the old `energyPerTick` (per plate) stays defined and
  unread. Brine stays one millibucket per `energyPerBrineMillibucket` FE, so a small tap makes
  brine as slowly as it makes FE: a Lithium Carbonate (4,000 mB) is about 5 minutes of the largest
  tap, 38 of a 9x9 and 6.7 hours of a 5x5.
- The energy toll (`energyTollPermille`) stays defined and unread. A network whose injectors
  are flat still runs its energy channels (`LinkNetworkManager.runPass`) and skips the rest.
- The charger takes `min(crystalsAtOnce, rate / need)` crystals of the input stack at once, at
  least one, and never more than the output slot has room for; they share one charge, and every
  step is a whole multiple of their count, so each crystal's charge stays exact.
- The pads, the injector and the tool: `Tags.Items.INGOTS_COPPER` where the board was.

## 4. The bill (call 6)

`gametest/BillTests` writes it: one `[bill]` row a machine (`grep -o "\[bill\].*" gametest.log`)
and one `[bill-steps]` row with every recipe run and its time on both columns.

- **The parts**: the machine, a full slot of every upgrade it takes, the Ultimate tier when it
  takes a tier; a multiblock adds every block Build lays for the largest box (the coils the
  hottest grade), one plain hatch of each kind and way it takes in place of a casing, and the
  Annihilation Furnace a bucket of Corium on every floor block.
- **Down to what a player gathers**: each part through the recipe of ours or vanilla that needs
  the fewest gathered things in all (a millibucket counts a thousandth), so an ore crushed for
  two dusts beats its lump smelted. An `_ore` in the bill is the block, mined with Silk Touch and
  crushed. A block undone into its nine is never a route; leather and magma blocks are gathered
  as they are, and so are water and lava; a vanilla thing made only out of itself (honey, the
  smithing templates) counts as four. A worn tool, fuel and FE are not counted.
- **The two times**: every machine step one after the other, one machine of each kind. Bare:
  the smallest bare machine that runs it (a blast recipe of heat 1 in the Crude Blast Furnace,
  a hotter one in the smallest Electric Blast Furnace on the first coil hot enough); maxed: the
  largest, fitted. Crafting by hand is free; a vanilla furnace's smelts are counted, not timed.
  The crusher's bonus and its first-run calibration are left out.

## 5. The FE/t a window shows (2026-12-18 and 19)

2026-12-18, in his review: "why does it show - 300,000,000 FE/T for a lithium crystal? smth in
that calculation doessnt make sense" and "i generally think the input/putput FE/T number is
like wrong becausse it isnt instantly 0 when the buffer is full and it moves/uses/generated
nothing".

Built first (2026-12-19, the agent's call): the mean of what the machine made or spent over the
last twenty ticks. His answer the same day: "FE/t number should be per tick like every other
mod does it i think not per second aggregated only sent when the client needs it ofc".

What stands: the figure is what the machine made or spent on the last tick it ticked, worked
out when a window or Jade asks, sent to nobody else. What follows, his to change:

- a machine fed less than it draws shows its rate and 0 in turn;
- a generator paid in lumps (Impact Dynamo, Photovore) shows the lump on its tick and 0 between;
- the Surge Bank shows what passed its faces on the tick, its own leak kept out (the agent's
  call);
- the Energy Injector keeps the mean of twenty ticks, his ask of 2026-12-17 ("the energy
  injector should show the energy usage over the last 20 ticks per tick").
