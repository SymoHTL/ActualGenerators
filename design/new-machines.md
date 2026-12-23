# New machines, tier 2 (2026-12-22)

Symo, 2026-12-22: "3 Tier 2 machienes/multiblocks", asked what he means: "New machines"; and "idk we
need more, maybe chemical support in the pads, generally more complete of a mod". This note holds
the candidates, his picks (section 3), the sheet and his picks on it (section 4). The three are built
since 2026-12-22 (`knowledge/chamber-rig-collider.md`); where they differ from the sheet is section 6.

## 1. The holes they fill

Energy tiers 2 (100 FE/t an operation), 4 (5,000) and 5 (50,000) have no machine
(`design/energy-tiers.md`). An ore gives two dust and there is no further step. Nothing but a
player's bank takes what a Tesla Array makes. No machine of ours brings anything out of the
ground but heat.

## 2. The candidates

| Candidate | Energy tier | Shape | What it does | What only it has |
|---|---|---|---|---|
| **Centrifuge** | 2 | one block | The step after the crusher: a third dust an ore and, now and then, the metal that lies beside it (nickel by iron, silver by lead, gold by copper) | Two drums: loaded alike it runs full, loaded unlike it shakes and gives less |
| **Air Separator** | 2 to 4 | a tower | Liquid nitrogen and oxygen out of the air. Nitrogen cools a multiblock, whose overclock then costs less; oxygen speeds the furnaces | The higher it stands the less it draws |
| **Autoclave** | 4 | a small box | Grows crystals out of Thermal Brine and a seed: quartz, amethyst, silicon and Flux Crystals in bulk | Grows on its own while nothing shakes the ground near it (pistons, explosions, falling blocks) |
| **Deep Drill** | 4 | a derrick over a shaft | Ore from under the bedrock, for as long as it is fed FE and drilling fluid | Every chunk has a mix of its own, which the Thermal Probe reads |
| **Collider** | 5 | a ring on the ground | The end of the line: two materials shot at each other make what nothing else does, the parts of the top tier | The beam gains speed every lap and loses it when the power dips; a bigger ring is a faster beam |
| **Condenser** | 5 | a box | The Annihilation Furnace backwards: FE into a block it has been shown | It costs several times what the furnace pays for the block, so the two never make a loop |

In a pack each of them is another way to things its own ladder guards, so each is read against
FTB Continuum 2's route before its line goes into the pack's scripts.

## 3. His picks (2026-12-22, through the question tool)

- Mid game: "Autoclave", "Deep Drill". Not picked: the Centrifuge, the Air Separator.
- End game: "Collider". Not picked: the Condenser.
- What comes after these machines: "World machines" (block breaker and placer, item collector,
  pump, mob machine and the like), "Storage" (a large tank, item storage, a multiblock battery)
  and "Tools and armour" (a powered drill, saw and armour on the Flux Crystals). Not picked:
  more pad features past Mekanism's chemicals.

Section 4 is the sheet he was promised: each machine's look, three names, its recipes and its FE.
Every line of it was a proposal until he picked; what is built is section 6.

## 4. The sheet (2026-12-22)

Pictures: `art/mockups/candidates/new_autoclave.png`, `new_deep_drill.png`, `new_collider.png`,
drawn and checked by `art/mockups/generate_new_machine_candidates.py` (`--selftest`, ten cases, each
RED on 2026-12-22). Three looks of each machine's own block, three shapes at three stops, every
count off the drawn blocks.

What all three share: one slider of three stops, hatches as the only doors, Build and Resize, the
hologram, the four upgrades and no tier (as the Electric Blast Furnace and the plants), the page
and the calculator in the recipe viewer, a line that says why it stands still. A controller broken
mid-lot gives the lot back. Build and Resize ask the claim for every block, as today; none of the
three moves a block of the world when it runs. "Fitted" is with every upgrade slot full, 729 times
the FE a tick for 78 times the goods, as the furnace is today.

### Autoclave

Names: Autoclave / Crystal Autoclave / Growth Chamber. Energy tier 4 (5,000 FE a tick an
operation), cost tier 3 (4,000 to 10,000 raw items at the largest, the Geothermal Tap's 6,491).

| Shape | Crystals' lots at once, small / middle / large | FE/t bare | FE/t fitted |
|---|---|---|---|
| A upright vessel | 2 / 36 / 126 | 10k / 180k / 630k | 7M / 131M / 459M |
| B lying drum | 3 / 45 / 175 | 15k / 225k / 875k | 11M / 164M / 638M |
| C rack of tubes | 3 / 12 / 27 | 15k / 60k / 135k | 11M / 44M / 98M |

The largest tap makes 67,500 FE/t, so C is the one a mid-game base can run.

Grows crystals round a seed in hot brine under pressure, as quartz is grown for real. The seed is
one of the crystal it makes, so the first of each is found and the rest are grown.

| Makes | From | Time | FE |
|---|---|---|---|
| 4 Nether Quartz | 1 Nether Quartz, 4 sand, 10 mB Thermal Brine | 10 s | 1M |
| 4 Amethyst Shards | 1 Amethyst Shard, 4 Nether Quartz, 1 iron dust, 20 mB brine | 20 s | 2M |
| 6 Silicon | 1 Silicon, 3 Nether Quartz, 20 mB brine | 20 s | 2M |
| 1 Nickel Flux Crystal | 2 Lead Flux Crystals, 4 nickel dust, 50 mB brine | 40 s | 4M |
| 1 Lithium Flux Crystal | 2 Nickel Flux Crystals, 2 Lithium Carbonate, 50 mB brine | 40 s | 4M |
| 1 Scintillator Crystal | 1 Nether Quartz, 1 lead dust, 1 tungsten dust, 50 mB brine | 40 s | 4M |

Since 2026-12-23 there are five Flux Crystals and a chamber grows each out of two of the one below:
Silver out of Nickel and 4 silver dust, Lithium out of Silver and 2 Lithium Carbonate, Darmstadtium
out of Lithium and 2 Darmstadtium Ingots, 50 mB, 40 s and 4M FE each.

The Scintillator Crystal is new and only the Collider's detector took it until the Darmstadtium
Flux Crystal did (lead tungstate, the
crystal the real detectors are made of). Brine is dear, 100,000 FE of tap work a millibucket, the
largest tap about 810 mB a minute, so a recipe takes little of it. A Flux Crystal still takes two of
the kind below, his pick of 2026-12-18; what the Autoclave saves is the Polymer and the Circuit
Board, and the hand at the crafting grid.

Blocks: Pressure Casing (new) = 2 Geothermal Casings, 4 steel, 3 silver; the windows are Reactor
Glass; the controller = Machine Casing, 2 Pressure Casings, 2 Circuit Boards.

**What only it has**: it wants quiet. A piston, an explosion, a falling block landing or a running
Deep Drill within 16 blocks sets the growth back by a tenth, at most once in five seconds,
whoever caused it; no item is ever lost. Heard through the game's own vibration events, never a
scan.

### Deep Drill

Names: Deep Drill / Bedrock Drill / Drilling Rig. Energy tier 4, cost tier 4 (about 17,000 raw
items at the largest, the Annihilation Furnace's 26,041). 5k / 20k / 45k FE/t bare, 4M / 15M / 33M
fitted.

Raw ore from under the bedrock, 1, 4 or 9 at once, 5 s and 500,000 FE each, 50 mB of Drilling Mud
each. The mud is a new fluid: 1 clay ball and 1,000 mB water to 1,000 mB in the Chemical Reactor.
It never runs dry.

- It drills down first, a second a block from where it stands to the bedrock, for the same FE. No
  block of the world is touched: the depth is a number in its window.
- What lies below is the chunk's own: four ores of a list in shares such as 50 / 25 / 15 / 10, out
  of the world's seed, read by the Thermal Probe like a heat pocket. Overworld list: iron, copper,
  gold, lead, nickel, silver, wolframite, bauxite, coal, redstone, lapis. Nether: quartz, gold. No
  diamonds, no emeralds, no ancient debris. The list is a data file a pack can change.
- Drills in one chunk share one drill's ore, as siphons on one spawner do.

Blocks: Derrick Frame (new) = Extreme Temperature Casing, 4 steel, 4 tungsten; Drill Pipe (new) =
6 steel, 2 tungsten blocks; floor and crown are Extreme Temperature Casing; the controller = Machine
Casing, 2 Extreme Temperature Casings, a tungsten block, a Drill Pipe.

### Collider

Names: Collider / Ring Collider / Particle Collider. Energy tier 5 (50,000 FE a tick a collision),
cost tier 5 (70,000 to 100,000 raw items at the largest, the Tesla Array's 140,235). 50k / 200k /
450k FE/t bare, 36M / 146M / 328M fitted; the largest array in a storm makes 68M.

The ring's size is how fast the beam gets: 2, 7 or 14 TeV. A recipe asks for a beam; a faster one
than it asks for finishes it sooner, as a hotter coil does in the furnace. 1, 4 or 9 collisions at
once.

| Makes | From | Beam | Time | FE |
|---|---|---|---|---|
| 1 of the new metal | 1 lead, 1 nickel | 2 TeV | 20 s | 20M |
| 1 Gold Ingot | 2 lead | 2 TeV | 20 s | 20M |
| 2 Echo Shards | 1 Echo Shard, 1 Amethyst Shard | 7 TeV | 40 s | 40M |
| 2 Nether Stars | 1 Nether Star, 1 of the new metal | 14 TeV | 60 s | 60M |

The metal's names: Darmstadtium (the real element, first made in 1994 out of lead and nickel) /
Collidium / Exotic Alloy. Lead into gold is what the real one does by accident. The first Echo
Shard and the first Nether Star are still found and fought for.

What the metal is for: the Ultimate Tier Upgrade and the six ultimate hatches take it beside the
Nether Star, so the top tier comes through the Collider. That changes seven recipes that are out.

**What only it has**: the beam climbs over a minute of full power. A tick it is not paid in full
it slows down five times as fast, and under a recipe's speed nothing collides until it is back.
It loses speed, never items. With nothing to collide it coasts down and costs nothing.

Blocks: Beam Magnet (new) = 2 Extreme Temperature Casings, 4 Magnets, 2 constantan coils, since
2026-12-23 round a Beam Tube (shape C has
fewer of them and takes 4 casings, 4 constantan coils and a Magnet); Detector (new) = Extreme
Temperature Casing, 4 Scintillator Crystals, 4 Reactor Glass; the tube is Reactor Glass; the
controller = Machine Casing, 2 Detectors, 2 Beam Magnets, a Nether Star.

### Taken unless he says otherwise

- The lines a window says: "Shaken: growth set back", "No Drilling Mud", "Drilling down: 37 of 124",
  "Nothing to drill here", "Beam too slow: 3 of 7 TeV", "Needs a 7 TeV ring".
- One name each for the parts: Pressure Casing, Derrick Frame, Drill Pipe, Beam Magnet, Detector,
  Drilling Mud, Scintillator Crystal.
- Coal, redstone, lapis and quartz come up as the item itself, they have no raw form.
- Depth and beam speed are saved with the controller; a drill broken and placed again goes down anew.
- A derrick over several chunks reads the chunk under its pipe.

### His picks on the sheet (2026-12-22, through the question tool)

| Machine | Name | Shape | Look |
|---|---|---|---|
| the crystal machine | "Growth Chamber" | "A: upright vessel" | "1: bolted flanges (Recommended)" |
| the drill | "Drilling Rig" | "A: tapered derrick (Recommended)" | "3: orange" |
| the ring | "Particle Collider" | "A: arches over a tube" | "2: blue cryostat (Recommended)" |

- The metal: "Darmstadtium (Recommended)".
- The Ultimate Tier Upgrade and the six ultimate hatches take it beside the Nether Star: "Yes, both
  (Recommended)" ("The top tier then goes through the Collider. Ultimate items you already have keep
  working.").
- Doubling Echo Shards and Nether Stars: "Yes, both (Recommended)" ("Gives the two larger rings
  something to do. No limit once you have the first.").

The names replace Autoclave, Deep Drill and Collider everywhere from here on; the sheet above keeps
the working names it was drawn under. The vessel's largest lot is 126, so it draws 630,000 FE/t
bare, which was in the option he picked.

## 5. Not in FTB Continuum 2

Symo, 2026-12-22, while they were being built: "nono this doesnt go into continuum no new stuff there
only fixes, also connected texture as always". The jar for that pack is built from `continuum/fixes`,
which has none of this, and `pack/continuum-2/not-in-this-pack.txt` keeps their items out of the pack
checks. What was read off the installed pack before he said so, for another pack like it:

- The Deep Drill: the pack has Modern Industrialization's Electric Quarry, ore for power without a
  world, out of an MV hull and its second assembler. Ours comes after the pack's Advanced Machine
  Hull through our casings, so it is no earlier; its list there holds only ores the pack itself has, since he
  switched ours off ("All six off", 2026-12-21).
- The Autoclave's silicon makes the pack's silicon gem, not the Silicon Ingot the pack uses: that
  recipe goes out there, as the furnace's did.
- Echo Shards go into one endgame recipe of the pack (four of them) and Nether Stars into Draconic
  Evolution's; both only double what a player has, behind our dearest machine.

## 6. As built, where it differs from the sheet

The agent's calls inside his picks, his to change. The costs are the bill's, at the largest stop with
every upgrade (`BillTests`, the `[ladder]` rows of 2026-12-22).

| Machine | Costs, raw items | The rung it stands on |
|---|---|---|
| Growth Chamber | 4,847 | 3, beside the Geothermal Tap's 6,491 |
| Drilling Rig | 16,718 | 4, beside the Annihilation Furnace's 26,041 |
| Particle Collider | 66,583 | 5, beside the Tesla Array's 140,235 |

- 2026-12-23, his words from the showroom: "every multiblock heart/brain block needs to be on the
  bottommost middle (crystal grower is y +1)" and "the supercollider should have a way smaller
  "housing"". The controllers of all three sit in the floor now, and the collider's box is 3×3×3
  where it was 5×5×5: casing with a strip of five Detectors over it. Two calls of the agent's, his to
  change: which of three small boxes it is (the "belt"), and a Beam Tube in the middle of the Beam
  Magnet's recipe, because the ring without its big box had become too cheap for its rung (61,830; the
  rung asks 65,103).
- The Drill Pipe is 4 steel, 2 tungsten blocks and 2 Extreme Temperature Casings. With the sheet's 6
  steel and 2 blocks the whole rig cost less than two and a half chambers.
- A craft makes 2 Pressure Casings, 1 Derrick Frame, 1 Beam Magnet, 2 Beam Tubes.
- The Beam Tube is a block of its own and not Reactor Glass: it draws the beam and turns with the
  ring.
- Redstone and lapis come up four at a time, as an ore gives more than one.
- The window's lines are shorter, so they fit in both languages: "Needs 7 TeV", "Drilling: 37 of 124",
  "Shared by 2 rigs", "Beam: 3 of 7 TeV".
- The Thermal Probe says the chunk's ores in the chat, four names do not fit the action bar.
- What a chamber grows out of charged Flux Crystals comes out empty.
