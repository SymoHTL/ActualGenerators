# The Electric Blast Furnace

The second furnace of the progression (`progression.md`, gates 2 and 4): the Crude Blast
Furnace's recipes on FE, faster, plus what needs more heat than coal gives: silicon, aluminium,
tungsten. This is the design note; Symo answered section 3 on 2026-12-09 (section 8) and it is built. The
sheet is `art/mockups/candidates/ebf.png` (`art/mockups/generate_ebf_candidates.py`).

## 1. What is already his, and so not asked again

- "There is a basic Blast Furnace first and an Electric Blast Furnace (EBF) later that takes
  upgrades; both multiblocks." (`progression.md`, section 1)
- "Electric Blast Furnace (multiblock, FE, all hatch kinds, upgrades): machine casing and
  refractory with copper heating coils as a special block. Everything the basic furnace does,
  faster, plus what needs an arc: silicon from quartz and coal, tungsten from wolframite,
  aluminium from bauxite with carbon electrodes [...], the alloys the tiers ask for."
  (`progression.md`, section 3, the proposal he answered; aluminium through the EBF is his
  call 8 there)
- "The EBF is shaped like the Tesla Array: one slider with three stops, each stop two blocks
  taller and one wider to each side than the last (to be drawn at all three sizes in its own
  note and confirmed)." (`blast-furnace.md`, section 9)
- "Every new multiblock takes several inputs: two fluids, an item and a fluid, and so on."
  (the same message)
- "Processing multiblocks stay small; the generators are the big ones." (the same message)
- Nickel's use is "the EBF's heating elements (nichrome)" (`progression.md`, the materials
  table); tungsten and aluminium "are registered with it" (`ores.md`).

Taken from the mod as it stands, because the pattern exists and the answer is that pattern:
the controller in the bottom row of the front wall; interior volume is the batch; hatches are
the only doors and hold what passes (an energy INPUT hatch, item and fluid hatches both ways,
the redstone hatch); the controller's window is the Crude Blast Furnace's with the energy bar
and a heat line; the Build / Resize tab lays it out of the player's inventory, every block
through the place event (the permission story: claims, spawn protection and adventure mode
are asked per block, `aBuildAsksPermissionForEveryBlock`); the hologram; the recipe type
`actualgenerators:blast_smelting` and its JEI category, which already carry heat and fluids.

## 2. What it mirrors

In the world: a resistance furnace (elements round a refractory chamber), the submerged-arc
furnace that reduces quartz with carbon to silicon at about 2,000 °C, the Hall-Héroult cell
that wins aluminium from alumina on carbon anodes, and the element furnaces tungsten oxide is
reduced in. In mods: **GregTech's Electric Blast Furnace** is the direct ancestor (3x3x4, two
rings of heating coils, the coil's grade is the temperature a recipe asks for; Modern
Industrialization has the same machine), and the name and the coil idea are theirs. Ours
differs where the mod's own rules say so: one slider and three stops instead of one size, the
interior is the batch, one operation at a time, FE flat per item whatever the speed, no
maintenance, no muffler, nothing lost when the power drops (the lot waits).

## 3. The calls

Each with my pick first. The sheet shows 1 and 2.

**1. How the three blocks are laid** (sheet, lower half; all three at every stop):

| | stop 1 | stop 2 | stop 3 |
|---|---|---|---|
| **A courses**: casing base and cap, between them whole courses, brick and coil in turn | 3x3, 5 tall, batch 3: 17 casing, 16 brick, 8 coil | 5x5, 7 tall, batch 45: 49 / 48 / 32 | 7x7, 9 tall, batch 175: 97 / 96 / 72 |
| **B posts**: casing base and cap, brick posts up the four corners, coil panels between | 3x3, 4 tall, batch 2: 17 casing, 8 brick, 8 coil | 5x5, 6 tall, batch 36: 49 / 16 / 48 | 7x7, 8 tall, batch 150: 97 / 24 / 120 |
| **C cage**: a casing frame along every edge, coil in the four sides, brick hearth and roof | 3x3, 4 tall, batch 2: 23 casing, 2 brick, 8 coil | 5x5, 6 tall, batch 36: 47 / 18 / 48 | 7x7, 8 tall, batch 150: 71 / 50 / 120 |

(The casing count is what is left after the controller; every hatch replaces one.) My pick is
**A**: every course is one block, so it is laid by hand without counting; stop N has N coil
rings, so the size reads off the wall; it asks the least coil (the dear block) and the most
brick (the cheap one). B is GregTech's furnace with brick corners. C has hatch places on its
corner posts and the fewest at the top and bottom.

**2. The heating coil's look** (sheet, upper half; a mockup like every texture until the
finals): **1 rods**, **2 wound on formers**, **3 guarded element**. My pick is **3**: it reads
as a machine part beside the casing and as a grid of heaters in a wall; 1 is the quietest at a
distance and may shimmer (four-pixel stripes); 2 is the closest to a real element and the
closest to the Tesla coil's strands.

**3. What "takes upgrades" means here.** The framework says a controller refuses every upgrade
and the tier, because the box is the grade (`progression.md`, section 3, says the same of the
furnaces); his sentence says the EBF takes upgrades.
- **a (my pick): the coil is the upgrade.** Two grades of coil block; the furnace's heat is its
  worst coil's. Heat decides what it can make and how fast (section 4). No slots in the
  controller, like every box of ours.
- b: a, and the four upgrade items in the controller's window as on a chassis machine. The
  first controller with slots; the balance table doubles.
- c: no coil grades; the size and the hatch grades are all there is, and one coil makes
  everything.

**4. Names.** The machine: **Electric Blast Furnace** (his word for three months, and
GregTech's name for theirs) / Arc Furnace / Coil Furnace. The coil block: **Heating Coil**
("Copper Heating Coil", "Nichrome Heating Coil") / Furnace Coil / Resistance Coil.

**5. The second coil's metal.** His table says nichrome, and real nichrome is nickel and
chromium; the mod has no chromium.
- **a (my pick): nickel alone**, the coil crafted from a copper coil, nickel and silicon. No
  new ore, no alloy item. Its name is then his word, "Nichrome Heating Coil", or the true
  one, "Nickel Heating Coil"; the id follows the name and freezes with the pack world.
- b: real nichrome. A sixth ore (chromite) in the ground before the pack world, chromium, and
  a nichrome ingot alloyed in the furnace itself. An ore has to be in before the pack world
  is made, about nine days from this note.
- c: Constantan (copper and nickel, a real resistance alloy, alloyed in the furnace; other
  mods' constantan fits by `c:ingots/constantan`). No new ore, one alloy item, and the name
  on the coil changes.

**6. Heat and speed**: three heats (crude furnace 1, copper coils 2, nichrome 3); a recipe
runs where the heat is at least its own, faster by the ratio of the heats (section 4). Ok,
or change it.

**7. The FE decade**: 20 FE a tick for each item and each step of heat, so 8,000 to 72,000
FE an item (section 4) and 120 to 10,500 FE a tick for a full furnace (section 5). Ok, or
change it.

**8. A fluid in a recipe on day one.** His rule is that every new multiblock takes several
inputs; every recipe here takes two items and none a fluid, though the fluid hatches fit.
- **a (my pick): none now**; fluids start with the Refinery and the Reactor.
- b: one recipe takes a fluid now, which one his call.

The recipe lines themselves (section 4): ok, or change a line.

## 4. Recipes, heat and FE

A recipe names its ingredients, its `ticks` and its `heat` (the type the crude furnace reads;
nothing new in the JSON). A furnace runs every recipe at or under its own heat.

| Makes | From | Heat | Ticks | FE each |
|---|---|---|---|---|
| Steel Ingot (the crude furnace's recipe, unchanged) | 2 iron dust + 1 Calcite Blend | 1 | 400 | 8,000 |
| Silicon | 1 quartz + 2 Coal Dust | 2 | 400 | 16,000 |
| Aluminium Ingot | 1 raw bauxite or aluminium dust + 1 Coal Dust (the carbon electrode, eaten as in the real cell) | 2 | 800 | 32,000 |
| Tungsten Ingot | 1 raw wolframite or tungsten dust + 1 Coal Dust | 3 | 1,200 | 72,000 |

- **Heat**: the crude furnace fires 1; copper coils 2; nichrome coils 3. So silicon and
  aluminium need the first electric furnace, and tungsten needs nichrome coils, which need
  silicon, which needs the first electric furnace running.
- **Speed**: an operation takes the recipe's ticks times the recipe's heat over the furnace's.
  Steel is 400 ticks in the crude furnace, 200 on copper coils, 133 on nichrome; silicon 400
  and 266; tungsten 1,200.
- **FE**: 20 FE a tick for every item in the lot and every step of the furnace's heat (config
  `energyPerItemTickPerHeat`), drawn while it works. That makes the FE for an item the same
  whatever the coil: 20 x the recipe's heat x its ticks, the last column. A hotter furnace is
  faster, not cheaper, which is the tiers' rule (flat FE per operation). The crude furnace
  pays an eighth of a coal for the same steel and no FE at all.
- **The lot**: the charge is taken out of the input hatches when the operation starts, the
  products land in the output hatches when it ends, room is reserved first (the crude
  furnace's order). Without FE the operation waits where it is and loses nothing.
- Crushing: raw wolframite and raw bauxite crush to two dust like every raw metal, so the
  crusher doubles them. Nothing but this furnace makes the ingots (in this mod standing
  alone; `ores.md` says what a pack's own aluminium does).
- **Fluids**: fluid hatches attach both ways (his "all hatch kinds") and the furnace matches a
  recipe's fluids; whether a recipe takes one on day one is call 8.
- **What the new materials are for**, until the recipes are re-gated (the step after the
  Refinery and the Reactor): silicon goes into the second coil and nowhere else, aluminium
  and tungsten into nothing yet. Three items a player can make and not yet use; their ids
  freeze with the pack world all the same.
- Not in: slag (his call 4 on the crude furnace: "not discussed before, so not built"); a
  Graphite Electrode item (coal dust stands in; an item is one recipe more if he wants the
  real thing); a third coil (nothing needs heat 4).

Ids, which freeze with the pack world: `electric_blast_furnace`, `copper_heating_coil`,
`nichrome_heating_coil`, `silicon`, and `tungsten_` / `aluminum_` + `dust`, `ingot`, `block`
(the id spells it as the `c:` tag does, so other mods' recipes find it; the name shown is
"Aluminium").

Crafting: a **Copper Heating Coil** is eight copper ingots round a Refractory Bricks, two a
craft. A **Nichrome Heating Coil** is a Copper Heating Coil in a ring of four nickel ingots
and four silicon. The controller is a Machine Frame with a Copper Heating Coil and Refractory
Bricks (a frame plus two, like every machine).

## 5. Balance, on the ladder

With layout A (B and C hold 2 / 36 / 150 instead of 3 / 45 / 175, and everything below scales
with that):

| | stop 1 | stop 2 | stop 3 |
|---|---|---|---|
| Copper coils, a full lot | 120 FE/t | 1,800 FE/t | 7,000 FE/t |
| steel a second | 0.3 | 4.5 | 17.5 |
| silicon a second | 0.15 | 2.25 | 8.75 |
| Nichrome coils, a full lot | 180 FE/t | 2,700 FE/t | 10,500 FE/t |
| steel a second | 0.45 | 6.8 | 26.3 |
| tungsten a second | 0.05 | 0.75 | 2.9 |

For comparison, measured rows: the Crude Blast Furnace makes 0.048 and 0.125 steel a second;
the crusher spends 4,000 FE an item bare and 38,880 fully fitted; Mekanism's ultimate tier is
about 43,000 FE an item.

On his ladder: stop 1 is fed by the early generators (a Photovore makes 180 FE/t bare, a
spawner 400); stop 2 sits in the mid band ("a few thousand"); stop 3 is the top of mid (a 5x5
tap fitted makes 7,500). The buffer holds 8,000 FE for every block of interior, ten seconds
of work on copper coils and under seven on nichrome, and energy hatch grades lend more.

What stop 3 asks of its hatches: a full lot of steel is 350 dust and 175 blend, more than one
plain item hatch holds (4 x 64); the furnace then runs the part of a lot it is given. That is
what hatch grades and a second hatch are for, not a fault.

## 6. The window, the guide, the look in the world

- The window is the crude furnace's: no slots, the progress arrow, the lot being made, and
  lines of fact: the heat and the coil that gives it ("Heat 2, copper coils"), the lot's size
  against the batch, FE a tick; the energy bar; the Build / Resize tab with the one slider,
  whose every press answers as it does on every box. No line says what is missing (the
  mod's rule: a window states facts); JEI shows each recipe's heat and the coil it needs,
  which is where a player learns that tungsten wants nichrome.
- A coil does not change its look while the furnace works (a lit coil is a block update for
  every coil at every start and stop, 72 of them at stop 3 in layout A and 120 in B and C);
  the controller's face does, as the crude furnace's does.
- GuideME: a page with the structure at its three stops, the heat table and the recipes; the
  ores page's section on wolframite and bauxite is rewritten.
- Jade: the buffer through the existing provider; the heat as one line.

Cost: a counter and one buffer draw a working tick; one recipe lookup over the input hatches
when a lot starts; the structure is looked at only when a block of it or beside it changes,
266 shell positions at stop 3 (441 with the interior); the hologram is the cached one.

## 7. Tests

`ElectricBlastFurnaceTests`: every layout position at every stop forms and a wrong block in a
coil or brick position does not (a walk over the shape, not the sizes a test happens to
build); the worst coil is the heat; a heat 3 recipe does not start on copper coils and does on
nichrome; the FE for an item is the same on both coils; an operation waits without FE and
finishes when it returns; the window's Build button lays the box from the ground; a resize
takes down only its own blocks. Rows in `EnergyBalanceTests` at stop 1 on copper and stop 3 on
nichrome with the pull and edge readings through an energy input hatch (the first consumer
that is a multiblock). The craftable walk learns that a heat 2 recipe counts once the
controller, casing, bricks, copper coils, an energy hatch and both item hatches are had, and a
heat 3 one once the nichrome coil is. `OreTests` changes its last line: nothing but the EBF
smelts wolframite or bauxite. A station in the bench world at stop 3. The standing walkers
(`assertLinesFit`, `everyMenuButtonHasItsOwnId`, `noWindowDrawsTwoThingsInTheSamePlace`,
`everyMachineHasABalanceRow`) pick the new window and machine up by themselves.

## 8. Symo's calls, answered

2026-12-09, verbatim: "EBF: 1 A, 2 2, 3 b, 4 Electric Blast Furnace, 5 c, 6 ok, 7 ok, 8 a".

| Call | His pick | What was built |
|---|---|---|
| 1 | A | Courses: casing base and cap, brick and coil in turn between them, brick first and last. Stop N is 2N+1 square and 2N+3 tall with N coil rings; lots 3 / 45 / 175. Hatches and the controller stand in the casing courses only. |
| 2 | 2 | The coil wound on formers (`generate_ebf_textures.py`, from `helix` in the candidates script). |
| 3 | b | The coil is the heat, AND the controller takes the four upgrade items: the first controller with slots. Their row is the preview's while nothing stands, so the slots are there (drawn, clickable, filled by a shift-click) only once the box stands. No tier. |
| 4 | Electric Blast Furnace | The machine's name. The coil's name was not picked; the default stands: "Copper Heating Coil", "Constantan Heating Coil". |
| 5 | c | Constantan: one copper ingot and one nickel ingot make two, at heat 2 in this furnace. The second coil is four constantan, four silicon round a copper coil. Other mods' constantan fits by `c:ingots/constantan`. |
| 6 | ok | Heat 1 / 2 / 3 (crude, copper, constantan; the coils' heats are server config); faster by the ratio of the heats. |
| 7 | ok | 20 FE a tick per item per heat step (`energyPerItemTickPerHeat`). |
| 8 | a | No fluid in any recipe. The recipe lines of section 4 unchanged, nichrome read as constantan. |

Defaults taken where he said nothing, each reversible:
- **No fluid hatch** on this furnace (call 8 a: a fluid door to no recipe is a door to nothing,
  as an item output hatch is on the Annihilation Furnace). Section 1 said "all hatch kinds";
  the first recipe with a fluid brings the fluid hatches with it.
- **A build lays copper coils**; a constantan coil is put in by hand, and a resize keeps every
  coil that stands (any grade is right in a coil course).
- **A lot is priced at the heat it started at**: a coil swapped while it runs changes neither
  its FE nor its ticks. And the controller broken before the work is done gives back the
  charge it took, not the products: spilling the products of a lot one tick in would have sold
  1,575 steel for a tick of FE.
- **The window's lines**: the heat, the box, the lot (batch). FE a tick is the energy bar's
  tooltip, as on every machine. The coil's name is not on a line (the heat says it).
- **The front** changes when the box forms, not while it works: section 6 said it would, as
  the crude furnace's does, and the crude furnace's does not either.
- **Wolframite and bauxite** get their dust, ingot and block now (`tungsten_*`, `aluminum_*`),
  the dust by hammer and crusher like every raw metal; nothing of ours smelts either in a
  furnace, only this one.

Measured, 2026-12-09 (`EnergyBalanceTests`, steel): stop 1 on copper bare spends 120 FE/t,
three in 200 ticks, 8,000 FE a steel; fully fitted (four speed, four overclock, four stack,
sixteen energy) 87,480 FE/t, 27 in 23 ticks, 74,520 FE a steel. Stop 3 on constantan bare
spends 10,500 FE/t, 175 in 133 ticks, 7,980 FE a steel; fully fitted 7,654,500 FE/t, 1,575 in
15 ticks: 2,100 steel a second at 72,900 FE each. Speed and overclock cost FE per item, as on
every machine (the chassis' superlinear rule); stack upgrades do not. The energy input hatch's
own pull delivered all of it at both sizes, and the edge reading worked 60 ticks of 60.
