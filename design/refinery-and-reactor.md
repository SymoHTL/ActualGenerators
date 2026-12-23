# The Refinery and the Chemical Reactor

The two machines of gate 2 and 3 (`progression.md`, sections 2 and 6): the sugar-to-Polymer
chain, the thermal brine split, Corium made instead of tapped, and the circuit board. This is
the design note; Symo answered section 3 on 2026-12-09 (section 8). The sheet is `art/mockups/candidates/refinery_reactor.png`
(`art/mockups/generate_refinery_reactor_candidates.py`).

## 1. What is already his, and so not asked again

- "Refinery and Reactor are **multiblocks** too ("we are a multiblock heavy mod")."
  (`progression.md`, section 6, call 10)
- The Fermenter folds into the Refinery: "cane to sugar stays vanilla, sugar to ethanol and
  ethanol to ethylene are both Refinery recipes, ethylene to Polymer is the Reactor's. Four
  steps, two machines." (the same, call 3)
- "**Refinery** (multiblock, fluids): sugar to ethanol, ethanol to ethylene, thermal brine to
  Thermal Sludge + lithium salt + salt, water to salt. **Chemical Reactor** (multiblock):
  ethylene to Polymer, Thermal Sludge + FE to Corium, circuit boards from Polymer, glass and
  copper." (the same, section 3 revised)
- "The residue is **Thermal Sludge**; Corium keeps its name and is made from Thermal Sludge
  and FE in the Reactor." "Lithium is brine-only, no ore." (calls 6 and 7)
- Thermal brine comes from "the tap, in place of Corium" (section 4), and "Corium through a
  refiner: the Geothermal Fissure Tap's byproduct becomes a raw output that a refiner turns
  into Corium, rather than Corium landing straight in the tap's tank" (`TODO.md`, his ask of
  2026-09-09). Call 5 asks once more, because it changes a machine that is built.
- Polymer: "icon C of `art/mockups/candidates/polymer.png`, a ring of eight Polymer round an
  empty centre makes four decking" (`TODO.md`, 2026-09-09).
- "Every new multiblock takes several inputs: two fluids, an item and a fluid, and so on."
  (`blast-furnace.md`, section 9)

Taken from the mod as it stands, because the pattern exists and the answer is that pattern:
one slider with three stops (the Electric Blast Furnace's); the controller in the middle of the
bottom course of the front wall; casing courses hold the hatches; interior volume is the lot;
hatches are the only doors (energy in, items and fluids both ways, redstone) and hold what
passes; the controller has no slots and no tank; consume first, room reserved first, a lot
without FE waits and loses nothing, a controller broken mid-lot gives the charge back; the
Build / Resize tab lays it out of the player's inventory through the place event (the
permission story: claims, spawn protection and adventure mode are asked per block,
`aBuildAsksPermissionForEveryBlock`); the hologram; the pads carry the fluids from one machine
to the next (no new pipe). Recipes are the `blast_smelting` record (lists of sized items and
fluids in and out, ticks) under two new types, `actualgenerators:refining` and
`actualgenerators:reacting`, each with its own JEI page.

## 2. What they mirror

In the world: a distillation column (trays up a tower, each tray a stage of boiling and
condensing), the dehydration of ethanol to ethylene, the evaporation ponds and columns that
take lithium out of geothermal brine (the Salton Sea plants do exactly this), and a stirred,
windowed batch reactor. In mods: the tall distillation towers of Modern Industrialization,
GregTech and Immersive Petroleum, and Mekanism's chemical machines. Ours differs where the
mod's rules say so: one slider, the interior is the lot, one operation at a time, FE flat per
item, nothing lost when the power drops.

## 3. The calls

Each with my pick first. The sheet shows 1 to 3.

**1. The Refinery's shape.** Every layout has the same courses: casing at the bottom and the
top, and between them casing and **tray** courses in turn, casing first and last, so hatches
fit in every casing course up the column, the way a real column has draw-offs at every height.

| | stop 1 | stop 2 | stop 3 |
|---|---|---|---|
| **A column** (2N+1 square, 2N+5 tall) | 3x3x7, lot 5: 41 casing, 16 tray | 5x5x9, lot 63: 113 / 48 | 7x7x11, lot 225: 217 / 96 |
| **B the furnace's box** (2N+1 square, 2N+3 tall) | 3x3x5, lot 3: 33 / 8 | 5x5x7, lot 45: 97 / 32 | 7x7x9, lot 175: 193 / 72 |
| **C a 3x3 column** (stops are height only) | 3x3x5, lot 3: 33 / 8 | 3x3x7, lot 5: 41 / 16 | 3x3x9, lot 7: 49 / 24 |

My pick is **A**: it reads as a tower beside the furnace's box, two blocks taller at every
stop; B is the furnace again in other blocks; C stays tiny and the lot barely grows.

**2. The Reactor's shape.**

| | stop 1 | stop 2 | stop 3 |
|---|---|---|---|
| **A vessel** (a cube, 2N+1 every way): casing on every edge, **reactor glass** in the faces | 3x3x3, lot 1: 19 casing, 6 glass | 5x5x5, lot 27: 43 / 54 | 7x7x7, lot 125: 67 / 150 |
| **B the furnace's box**, glass courses where its coils are | 3x3x5, lot 3: 33 / 8 | 5x5x7, lot 45: 97 / 32 | 7x7x9, lot 175: 193 / 72 |
| **C squat tank** (2N+1 square, 3 tall): casing top and bottom, one glass course | 3x3x3, lot 1: 17 / 8 | 5x5x3, lot 9: 49 / 16 | 7x7x3, lot 25: 97 / 24 |

My pick is **A**: a frame of casing with windows on every face, unlike either furnace, and
hatches go on its edges. Its stop 1 does one operation at a time, which is where the chain
starts anyway.

**3. The two new blocks' looks** (sheet, upper half; mockups until the finals). The **tray**:
1 bubble caps, 2 sight-glass band, 3 ribbed band. The **reactor glass**: 1 framed pane, 2
riveted porthole, 3 wired glass. My picks: tray **2** (the liquid level shows in every band)
and glass **1** (reads as glass at a distance and joins into one window across a face).

**4. Names** (my pick first each time): the machine **Refinery** / Distillation Column /
Fractionator; the machine **Chemical Reactor** / Reaction Vessel / Polymerizer; the tray
**Distillation Tray** / Column Tray / Bubble Cap Tray; the glass **Reactor Glass** / Vessel
Window / Sight Glass; the lithium item **Lithium Carbonate** (what the Salton Sea plants sell)
/ Lithium Salt / Lithium Dust. Ethanol, Ethylene, Thermal Brine, Thermal Sludge, Polymer and
Circuit Board are your words already.

**5. The tap fills Thermal Brine in place of Corium.** a (my pick, and your words): the tap's
FE and rating stay as they are, every millibucket it filled with Corium is one of brine, and
Corium comes out of the Reactor (four buckets of brine make one of Corium). Hatches in worlds
that hold Corium keep it. b: the tap fills both, brine and a little Corium. c: the tap keeps
Corium and nothing makes brine (then lithium needs another source).

**6. Thermal Sludge is a fluid** (my pick: it goes from the Refinery's fluid hatch to the
Reactor's) / an item.

**7. Buckets for the four new fluids.** a (my pick): none; the fluids live in hatches and move
by pads or any mod's pipes, and nothing new can spill into the world. b: a bucket each, which
empties only into a hatch or tank. c: buckets and fluid blocks like Corium's.

**8. FE and the recipe lines.** 10 FE a tick per operation in the Refinery's lot and 20 in the
Reactor's (server config each), so a Polymer costs about 8,000 FE from sugar, the same decade
as a steel; the lines in section 4. Ok, or change a number or a line.

**9. Upgrades as the Electric Blast Furnace**: the four upgrade items in the window's bottom
row once the box stands (my pick: the pattern your call 3 b made) / none, the box is the grade.

**10. The re-gating** (which existing recipes then ask for Polymer, circuit boards, silicon,
lithium, tungsten and aluminium, `progression.md` sections 2 and 5) comes as its own short note
right after this build (my pick) / is folded into this build without a note.

## 4. Recipes and FE

One operation of each, before the lot multiplies it. FE each = FE a tick x ticks.

| Machine | In | Out | Ticks | FE each |
|---|---|---|---|---|
| Refinery | 1 Sugar + 250 mB Water | 125 mB Ethanol | 100 | 1,000 |
| Refinery | 250 mB Ethanol | 125 mB Ethylene + 125 mB Water | 100 | 1,000 |
| Refinery | 4,000 mB Thermal Brine | 1,000 mB Thermal Sludge + 4 Salt + 1 Lithium Carbonate | 400 | 4,000 |
| Refinery | 1,000 mB Water | 1 Salt | 100 | 1,000 |
| Reactor | 250 mB Ethylene | 1 Polymer | 100 | 2,000 |
| Reactor | 1,000 mB Thermal Sludge | 1,000 mB Corium | 400 | 8,000 |
| Reactor | 1 Polymer + 1 Glass Pane + 1 Copper Ingot | 1 Circuit Board | 200 | 4,000 |

- A Polymer is 4 sugar, 1 bucket of water (a quarter of it comes back from the dehydration)
  and 8,000 FE across both machines; eight Polymer round an empty centre make four Polymer
  Decking, so a decking is two Polymer and 16,000 FE.
- A bucket of Corium is 4 buckets of brine, 4 salt and a lithium carbonate on the side, and
  12,000 FE.
- Ingredients by tag wherever one exists (`c:glass_panes`, `c:ingots/copper`, water by
  `minecraft:water` fluid tag). Our fluids are tagged `c:ethanol`, `c:ethylene` and `c:brine`
  where the pack's other mods use those names; which do is checked against the pack before
  release.
- What the new things are for, until the re-gating (call 10): Polymer makes Polymer Decking
  (the Tesla Array's deck, today exempt from the craftable gate); Corium is the Annihilation
  Furnace's floor; salt is the Corrosion Cell's; circuit boards and lithium carbonate are
  made and not yet used.
- Ids, which freeze with the pack world: `refinery`, `chemical_reactor`, `distillation_tray`,
  `reactor_glass`, `ethanol`, `ethylene`, `thermal_brine`, `thermal_sludge`, `polymer`,
  `lithium_carbonate`, `circuit_board` (they follow the names of call 4).

## 5. Balance, on the ladder

With A and A:

| | stop 1 | stop 2 | stop 3 |
|---|---|---|---|
| Refinery, a full lot, bare | 50 FE/t | 630 FE/t | 2,250 FE/t |
| ethanol a second (from sugar) | 125 mB | 1,575 mB | 5,625 mB |
| Reactor, a full lot, bare | 20 FE/t | 540 FE/t | 2,500 FE/t |
| Polymer a second | 0.2 | 5.4 | 25 |

Stop 1 of both runs on one early generator (a Photovore makes 180 FE/t bare); stop 3 sits in
the mid band ("a few thousand"). Fitted, as on every chassis, speed and overclock cost FE per
item and stack upgrades do not. The buffer holds 8,000 FE a block of interior as the
furnace's does. A Refinery at stop 3 wants 225 sugar and 56 buckets of water a lot: a plain
fluid hatch (8 buckets) runs part of a lot, which is what hatch grades and a second hatch are
for.

## 6. The windows, the guide, the look in the world

- The window is the Electric Blast Furnace's without the heat line: the box, the lot, and
  "Making Ethylene" while a lot runs (a fact, not a diagnosis); the energy bar, the arrow, the
  upgrade row once it stands. The tanks are the hatches' own windows, as every controller's.
- Nothing changes its look while it works; the controller's front turns to its formed look
  when the box stands.
- GuideME: a page each with the structure at its three stops and its recipe table; the tap's
  page and the Annihilation Furnace's say where Corium comes from now.
- Jade: the box and the lot through the existing provider; what it is making as one line.
- The four fluids: still and flowing textures by script, a colour each (ethanol pale straw,
  ethylene near-clear blue, brine rust-brown, sludge black-brown), only ever drawn in a hatch's
  tank.

Cost: as the furnace's, a counter and a buffer draw a working tick, one recipe lookup over the
input hatches when a lot starts, the structure looked at only when a block of it or beside it
changes (314 shell positions for a 7x7x11 column).

## 7. Tests

The furnace's set, for each: every position of every stop walked (the hologram's block, its
course's block taken, the other refused), a wrong block in each kind of course, every recipe
line run through the hatches by a rig built as a player builds it, a lot that waits without
power and gives its charge back when broken, the window's Build at a stop in exact counts and
a resize, a balance row at stop 1 bare and stop 3 fitted with the pull and edge readings, a
bench station each. The craftable walk learns fluids (a fluid is had when water is or a recipe
that makes it can run), so Polymer, Polymer Decking and Corium are reached from the ground up
and the decking's exemption goes. `GeothermalTapTests` and the tap's balance row read brine.

## 8. Symo's calls, answered

2026-12-09, verbatim: "1 A, 2 A, 3 not see through, 4 the bold ones, 5 a, 6 fluid, 7 c, 8 OK,
9 same, 10 yes, commit / 1 other big thing the new machines look bland no? for all the others
we have like rando mdesigns and stuff"

1. The Refinery is the column (A): 2N+1 square, 2N+5 tall, casing and tray courses in turn.
2. The Reactor is the cube (A): casing on every edge, Reactor Glass in the faces.
3. Reactor Glass is not see-through. RETIRED 2026-12-23: "reactor glass should also be see
   through"; panes in a steel frame, with glints where the bubbles were (the agent's call). The tray and glass candidates (tray 2, glass 1) stand
   until the variant sheet his second line asks for (below) is answered.
4. Refinery, Chemical Reactor, Distillation Tray, Reactor Glass, Lithium Carbonate.
5. a: the tap fills Thermal Brine where it filled Corium; Corium comes out of the Reactor, four
   buckets of brine to one; hatches that hold Corium keep it.
6. Thermal Sludge is a fluid.
7. c: buckets and fluid blocks for Ethanol, Ethylene, Thermal Brine and Thermal Sludge, like
   Corium's.
8. 10 FE a tick per operation in the Refinery, 20 in the Reactor, the lines of section 4.
9. The four upgrade items in the window's bottom row once the box stands, as the Electric
   Blast Furnace.
10. The re-gating comes as its own short note right after this build.

His second line: the new blocks look bland beside the casing, whose middles are random detail
tiles by position. Answer: four detail tiles each for the Refractory Bricks, both Heating
Coils, the tray and the glass, picked by the casing's own position hash (`ConnectedCasingModel`
`variants`, 45 % of blocks wear one), on the sheet `art/mockups/candidates/shell_variants.png`
(`art/mockups/generate_shell_variant_candidates.py`, `check()` and `--selftest`, seven cases
red). Bricks: sight hole, cracked, scorched, band tensioner. Coils: hot turns, clamp, lead,
thermocouple. Tray: gauge, handwheel, draw-off nozzle, thermometer. Glass: rising bubbles,
graduations, two bubbles, sensor port. Waiting on his picks; the machines are built meanwhile.

2026-12-09, his picks on that sheet, verbatim: "1 everything is fine except the sight hole / 2
everything fine but the hot turns need to groups together / 3 everything but only on the bottom
most layer otherwise the plain one only / 4 everything fine, sensor port low probability / 5
add then show me as you did now / 6 yes solid"

1. Bricks: cracked, scorched and band tensioner; the sight hole is out (60 / 15 / 15 / 10).
2. Coils: clamp, lead and thermocouple (70 / 12 / 10 / 8). The hot turns are no longer a tile
   of one block: a coil glows in runs along its course, a course cut into cells of 2, 3 or 4
   blocks by its height, 30 % of cells glowing, the glow fading off where its run ends and
   running on round a corner.
3. Tray: the four details on the lowest tray course only (40 / 15 / 15 / 15 / 15); every other
   course plain.
4. Glass: the four details, the sensor port rare (55 / 18 / 13 / 12 / 2).
5. Detail tiles for the Tesla coil (standoff, arc burn, corona, clamp band; 75 / 8 / 7 / 4 / 6,
   lower than the rest because the tower is forty courses of one block) and the tap's plate
   (vent slots, inspection hatch, brine pipe, salt crust; 55 / 17 / 12 / 10 / 6), on a second
   sheet with the Electric Blast Furnace walked round so the runs show. Waiting on his go.
6. The glass is solid.

2026-12-09, his answers to the second sheet, verbatim: "1 all good but still way to many in the
preview you show me / 2 good, maybe also a bit less overall / 3 wdym i dont see it / 4 go".
After the glow was made stronger (the wire three shades up, the pale strand orange and the gap
between the windings red), verbatim: "now they are too bright go back to the ones sfrom before
otherwise good".

7. Tesla coil: the four details kept, fewer of them (90 / 3 / 3 / 1 / 3).
8. The tap's plate: the four details kept, fewer of them (70 / 10 / 8 / 7 / 5).
9. The coils' glow: the first one, the wire alone two shades up the heat ramp, one where it
   fades. Everything else on the sheet stands.
10. Go: the variants go into the game (the model, its shares per block, the coils' runs, the
    textures from the sheet's script, renamed `art/mockups/generate_shell_variants.py` once it
    wrote them).

2026-12-11, asked whether a Refinery should turn its leftover water into salt once its sugar
runs out (the plant starts whichever recipe its hatches can pay for, the most kinds of input
first), verbatim: "huh no keep as is, not my problem the player doesnt have enough sugar".

11. Water to salt stays in the Refinery as it is; no recipe selector, no second machine.
