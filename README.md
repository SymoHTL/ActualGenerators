# Actual Generators

Novel generators, multiblock machines and wireless Logic Pads for items, fluids and energy — NeoForge 1.21.1.

A ground-up rewrite of the 1.19.4 Forge mod
([ActualGeneratorsOLD](https://github.com/SymoHTL/ActualGeneratorsOLD), archived).
The concepts survive (moving items, the machines, the Tesla Coil), but every system
was redesigned from scratch.

> **Status: 0.1.0.** Nine generators, the Resonance Crusher,
> the Crystal Charger, the Surge Bank and the Flux Coupler run on one machine
> framework. The Crude Blast Furnace makes the steel everything else is built
> from, and the Electric Blast Furnace the metals after it. Lead, nickel, silver,
> wolframite, bauxite and Rock Salt are in the ground, and Logic Pads carry
> items, fluids, energy and a redstone signal between machines without a cable.
> The Refinery and the Chemical Reactor turn sugar, water and geothermal brine
> into Polymer, Corium and Circuit Boards. The Growth Chamber grows crystals, the
> Drilling Rig brings ore up from under the bedrock and the Particle Collider makes
> the metal of the top tier. The Block Shifter, the Pump, the Harvester and the
> Arc Pylon work in the world around them. Everything has a recipe and is covered
> by gametests.

## Design pillars

- **Generators nobody has done before.** No coal generator clones, no solar panel
  number 500. Every generator has a mechanic you haven't seen: it reacts to the
  world, carries risk, or feeds on gameplay itself.
- **A full progression.** Early, mid, late and endgame, capped by the Tesla
  Array reactor. Each stage is gated by what the machine before it makes: steel
  from the Crude Blast Furnace, tungsten and aluminum from the Electric Blast
  Furnace, Polymer and Circuit Boards from the Chemical Reactor, Darmstadtium from
  the Particle Collider. The Tesla Array
  asks for a Nether Star and a bottle of Dragon's Breath besides.
- **Performance is a feature.** Full feature set, minimal cost: event-driven
  logic instead of per-tick world scans, no ticking cable networks, idle
  machines sleep, and visuals stay renderer-cheap. Server TPS and client FPS
  are treated as part of the mod's design.
- **One machine framework.** Every machine shares the same per-side auto I/O,
  redstone control, copy/paste configuration and upgrade system.
- **No cable spaghetti.** Logistics is wireless and pad-based — your base
  doesn't disappear under pipe runs.
- **Standalone playable.** No hard dependencies. Crafting is deliberately
  expensive, so [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2)
  is the recommended companion for autocrafting — but never required.
- **Plays nice with modpacks.** Standard Forge Energy (FE), materials registered
  under `c:` common tags, recipes accept any mod's equivalent ores, and worldgen
  is datapack-disableable.
- **Configurable balance.** Generator outputs, machine speeds and energy
  capacities live in server config, not hardcoded.

## Content

### Generators

Nine, every one of them built:

| Tier | Generator | The twist |
|---|---|---|
| Early | Impact Dynamo | Catches falling blocks and keeps both halves of the impact: FE scaling with how far the block fell, and the block itself, banked instead of destroyed. Build stupidly tall gravel droppers. Back it up and it stops catching — the block lands on the lid where you can see the jam. |
| Early | Hydrostatic Generator | Output scales with the water column standing above it — flood a shaft, let pressure pay. Only water sources count, so one bucket down a hole earns nothing; waterlogged blocks do, so the shaft can be built rather than dug. It burns no fuel, and so takes no speed or overclock upgrades: what you built is what it pays. (Physically impossible. Kept anyway.) |
| Early | Photovore | Grazes on placed light sources: eats the nearest one and pays by how brightly it burned. What counts as food is a tag, so it will never touch a beacon, a portal or a lava lake — but it will absolutely eat your torches, and then come the mobs. |
| Early | Corrosion Cell | A galvanic pile that drives copper up the weathering ladder and harvests the reaction. Copper in, the next oxidation stage out, FE the whole way — nothing is destroyed. Waxed copper is sealed and refused. |
| Mid | Geothermal Fissure Tap | IRL-style geothermal: taps the finite heat pockets under its plate, one per chunk it lies in, rolled once from the seed, full only near the world floor and fading to nothing higher up. The pocket drains as it runs and regrows at a trickle; a chunk with no pocket makes nothing — relocate, and the **Thermal Probe** reads a chunk before you build. A flat multiblock: a plate of Geothermal Casing five to fifteen on a side, a 3×3 cap of Machine Casing on top, the tap in the middle of one side of the cap, and the plate is the bore — the rating grows with the square of the plate, 833 FE/t at 5×5 and 67,500 at 15×15, depth measured at the plate, so lay it on bedrock. Brings up Thermal Brine, a millibucket per hundred thousand FE, through Fluid Output Hatches; the Refinery and the Chemical Reactor make Corium of it, the heat the Annihilation Furnace runs on. |
| Mid | Spawner Siphon | Clamps onto a spawner, holds its countdown out of reach and banks FE for every spawn it denies — 50,000 FE each, so a vanilla spawner is 400 FE/t. The rate is read off the spawner itself, so an Apothic-upgraded one pays more with no integration code involved: fully modified, 80,000 FE/t. Reversible: break the siphon and the spawner goes back to work. |
| Mid | Enchantment Combustor | Burns the enchantments off gear and hands the gear back — a grindstone that pays the grid instead of the player. FE scales with the total levels on the item, so one kitted-out drop beats a pile of single-enchantment books. Enchanted books come back as plain ones. |
| Late | Annihilation Furnace | Mass–energy conversion (E=mc²): feed it bulk junk blocks, get FE by mass. The endgame trash can. A multiblock: a tall hollow box of Extreme Temperature Casing, seven high at the least, with the controller in the front wall, and the box is the grade — every block inside is one more item per operation. It runs on heat: Corium on the floor is full heat, lava a poor second, nothing is nothing. Heat times load is its efficiency, and load is how the slots are managed — stuff them past the batch and every item pays less. A block's hardness is its mass, so a pack's blocks are worth what they are made of with no recipe written; only blocks burn, and shulker boxes are refused by tag. |
| Endgame | Tesla Array | Tesla's Wardenclyffe, working: a hexagonal deck of Polymer Decking carrying one enormous coil — Tesla Coil wound round a copper core, ringed with Capacitance Cages that have to see the sky — with six smaller rods round it from the second size up. One slider sets the whole thing, 1 to 5. It drinks the ground-to-ionosphere charge gradient, so it earns day and night, wherever it stands — but a rod with a roof over its middle earns nothing. Rain pays double, a thunderstorm twenty times over, and the array can make its own: feed it water through Fluid Input Hatches and it seeds a storm over itself — the array and two chunks, never the world's weather — for twenty minutes, and can be seeded again twenty minutes after it ends. The size is the grade; there are no upgrades. The controller is where the End-tier bill lands: one nether star and one bottle of dragon's breath, once. |

### The machine framework

Every machine in the mod ships with the same chassis:

- **Per-side auto input/output** — push and pull, fully configurable per face, with the
  machine's own initiative on a separate switch, off until you ask for it: a face left
  open for a pipe to pull from is not the same thing as a machine shoving its results
  into whatever it was set down next to. Switched on, what is made goes straight into the
  neighbor, and only what does not fit there into the machine's own slots. A face is Disabled
  (nothing passes), None (the machine moves nothing there itself, pipes and other machines
  do what they like), Input, Output, or Input and output.
- **Redstone modes** — ignored, needs a signal, needs no signal.
- **Copy & paste** — the machine's sides and redstone mode, on a crusher
  what it has calibrated and on a world machine its area, copy to a Config Card and paste onto any other machine.
- **Four upgrades** —
  **Energy** (more FE I/O and capacity),
  **Speed** (raises base speed up to a ceiling),
  **Overclock** (scales *past* that ceiling),
  **Stack** (processes more items per operation).
  Machines take the upgrades they can actually use and refuse the rest, rather
  than accepting one and quietly ignoring it. A generator with no fuel to trade
  away (the Hydrostatic Generator, the Impact Dynamo, the Spawner Siphon) takes
  energy upgrades only; the generator structures take none.
  Each type has its own slot, a machine only shows the slots it will accept, and
  a slot stops at the number the machine actually counts — no dropping a stack of
  sixty-four in to have sixty do nothing.
- **Tiers** — iron, gold, diamond, netherite and ultimate, one per block, upgrading the block
  itself: speed and batch go up at the same FE per operation, so FE/t rises
  linearly with the tier the way it does with batching, never the way it does
  with speed upgrades. Processing machines only; a generator has no fuel to
  trade for it, and on a machine that works in the world a tier buys a larger
  area and a larger batch, no speed. A higher tier, used on the block while sneaking, swaps in and hands the
  old one back. Each rung up to netherite is four of its material round the rung
  below, plus a gate item from gold up; ultimate is a netherite tier, a Nether
  Star and a Darmstadtium Ingot.
- **Five energy tiers** — a machine that makes things draws 20, 100, 500,
  5,000 or 50,000 FE a tick for one operation bare, the simplest machines on
  the first tier and the hardest on the fifth, a multiblock for every item of its
  batch; upgrades and tiers scale on top. The Resonance Crusher, the Block Shifter,
  the Pump and the Harvester are tier 1; the Arc Pylon is tier 2; the
  Electric Blast Furnace, the Refinery and the Chemical Reactor are tier 3, the
  Growth Chamber and the Drilling Rig tier 4, the Particle Collider tier 5.
- **Persistent overclock** — the overclock ramps up while the machine works and
  does **not** reset between recipes; it only decays when the machine runs out
  of work or power. Keep the supply chain fed and the machine stays hot.
- **Two ways to go faster, priced differently** — speed and overclock raise FE/t
  *superlinearly* (Mekanism / Modern Industrialization style), while stack
  upgrades raise it only *linearly*. Batching is the efficient path; overclocking
  is the expensive one — and still worth it, because batching needs inputs
  arriving in bulk, and an overclock helps a machine fed a trickle.
- **One operation per tick, always** — a machine can be overclocked until it
  finishes something every single tick, and never goes beyond that. Past that
  point extra speed is wasted and only stack upgrades add throughput. This is
  deliberate: it caps what any one machine can cost the server, whatever the
  player bolts onto it.
- **Slots grow with the batch** — a slot holds a configured number of
  operations' worth (eight by default), rounded up to whole stacks, so the batch
  is the only cap on what a machine can be fed and a fitted machine visibly
  holds more than a bare one. An AE2 pattern
  provider pushes until the slot says no; a slot stuck at sixty-four would have
  capped a netherite machine at sixty-four a tick whatever its batch said.
- **You see what works** — a machine's lights go on with its first tick of work and
  out two seconds after the last, in a multiblock on its hatches and heating coils
  too. A store or an Energy Injector shines while something goes in or out.
- **You hear what works** — every machine has a sound while it works: the crusher
  rings at the frequency of its material, the collider races with its particle, a
  larger Tesla Array is deeper. Of each kind only the two nearest are played, so a
  wall of crushers is not a wall of noise. All of it is on the game's Blocks slider,
  has subtitles, and `machineVolume` in the client config takes the machines down
  or off.

### Multiblocks

Thirteen machines are structures, not blocks, built the way Modern Industrialization and
Extreme Reactors build theirs: both blast furnaces, the Refinery, the Chemical Reactor, the
Growth Chamber, the Drilling Rig, the Particle Collider, the Geothermal Fissure Tap, the Annihilation Furnace, the Tesla Array
and the three stores (Flux Vault, Stratum Tank, Depot), each a controller set into
a shell of its own blocks, facing out, in a shape of the machine's own. The Annihilation Furnace
is a hollow box of **Extreme Temperature Casing**, three to seven wide and deep and seven to fifteen tall; the tap a plate of its own casing, five to fifteen on a side, with a 3×3
cap of Machine Casing on top and the controller in one side of the cap; the Tesla Array a hexagon of
Polymer Decking with one huge coil rod standing on it. Place the last block and it forms on the
next tick, casings and hatches joining up into one surface; break one and each block wears its
own frame again the same tick.

- **It builds itself.** The tab on the controller's window lays the whole structure out of
  your inventory, sixteen blocks a tick from the ground up, skipping anything already right and
  anything in the way. Every press answers, and a second press stops it. A build that loses
  you (too far, dead, logged out, the claim taken away) stops and says why, and the next press
  goes on where it was, a resize taking the rest of its old walls down first. A press switches
  the hologram on, with what is in the way marked red; a spot somebody stands in stays open until
  they step aside and you press again. Once it stands the
  tab reads **Resize**: set the sliders, the window says what would come down and go up (or, in
  red, what foreign blocks are in the way, and refuses until they are cleared), press Rebuild, and
  it takes down only its own blocks, hands them back, and lays the new shape. The buffer keeps
  what it held. Eight thousand blocks is what the biggest Tesla Array asks for; placing those by hand is
  not a design.
- **The size is the grade.** No tier, and no upgrades either, except on the Electric Blast
  Furnace, the Refinery, the Chemical Reactor, the Growth Chamber, the Drilling Rig and the
  Particle Collider, which take the four upgrades once they stand: every block of air inside the
  Annihilation Furnace is one more item per operation, the tap's rating grows with the square of its plate,
  every Tesla Coil of the array under open sky is one more share of its rating, and the buffer and the hatch rate grow with
  it. Want more, build bigger.
- **The shape is the controller's.** The framework walks a hollow box by default; a controller
  that is another shape says where it stands and what goes where, and the finder, the
  hologram, the guide's scenes and the test rigs all draw from that one answer.
- **Hatches are the only doors, and every hatch goes one way.** The controller's own faces
  move nothing, but for the three stores, whose front is a door both ways. Item, energy and fluid hatches each come as an **input hatch** (navy opening,
  arrow in) and an **output hatch** (rust opening, arrow out), plus the **Redstone Hatch**; one
  is crafted into the other on its own, grade and contents kept. They go anywhere the shell goes, as many as
  you like, but only where the controller has something for them: a generator takes no energy
  input hatch, and the hologram frames green only where the hatch in your hand fits. A hatch
  holds what goes through it, slots or a tank of its own (a store's holds nothing and opens
  straight into the store), and never ticks: the controller
  gathers from every input hatch and drops into any output hatch, and a pad or a pipe on a
  hatch works whether the box stands or not.
- **Nothing is scanned.** A casing has no block entity. The controller looks at its box only
  when a casing, hatch or controller is placed or broken within reach, when something inside
  the box changes, or when a chunk its box reaches into loads. Casings cannot be pushed by
  pistons, so a sealed box stays sealed.
- **A preview before a single casing.** The controller's window has an eye and a stepper for
  each size the shape has:
  press the eye and a hologram of the structure stands round the controller, a ghost of every
  block still to place drawn as itself, orange where a floor wants a fluid, red through walls
  where something is in the way. Hold a hatch and every spot it may go is framed green, and a
  hatch used on a casing while sneaking takes its place; one the standing structure has no use
  for, there or at all, is refused and says so. The sizes stick with the controller. The guide shows
  every structure as a scene generated from the same conventions.
- **Hatches come in grades.** Iron, gold, diamond, netherite and ultimate item, energy and
  fluid hatches, four of the metal round the rung below (ultimate is a netherite hatch, a
  Nether Star and a Darmstadtium Ingot): an energy hatch lends the buffer FE (a netherite one
  8.192B, and every energy hatch in the wall adds its share), an item hatch has more slots that
  hold more each (a plain one four of a stack, a netherite one twelve of 1,024), a fluid hatch
  a bigger tank (eight buckets to 4,096). On a store the grade makes no difference. The buffer is the controller's and is never clamped
  away: a rebuild or a lost hatch loses nothing.
- **A hatch is a machine and is set up like one.** Click it and its own window opens: its slots
  or its tank, the structure's buffer on an energy hatch, and the same side panel every
  machine has: the hatch's six faces relative to how you placed it, the ones looking into the
  structure grayed out, and the IN toggle (on an input hatch) or the OUT toggle (on an output
  one) for whether the hatch moves things itself on the structure's transfer pass; no
  redstone mode, the toggle is the switch. An item or a fluid hatch has a slot for a **Filter**
  as well: what may come in, or which product leaves here. The **Wrench**, used on the hatch while sneaking, flips that toggle
  without opening anything. Every face that is not disabled wears a marker. No pipes needed; the tab
  with the controller's picture beside the window opens the controller's window.
- **A formed structure looks like one machine.** Casings, hatches and the controller join into one
  surface, rimmed only where the structure ends; the tap's plate becomes rings of fins round its
  center, every second block from the outside in.
- **Tanks take a click.** A block with a tank draws it in its window; a bucket or any fluid
  container on the cursor, clicked on the tank, fills from it or empties into it, and a bucket
  on the block does the same before the window opens. The tap's brine and the array's water
  live in fluid hatches, so that is where the bucket goes.
- **Every hatch has a window.** An item hatch opens on its slots, an output hatch's take-only,
  a fluid hatch on its tank,
  an energy hatch on the structure's buffer and what the hatch lends it; the tab beside it
  opens the controller's window, and a hatch out of any structure says so. A
  redstone hatch opens its own, six modes: Control (a signal here
  is a signal at the controller), Formed, Working, Energy, Items and Efficiency, reported as
  nought to fifteen like a comparator. A hatch never powers its own box.
- **Heat and efficiency.** The furnace's floor takes a fluid: Corium, a bucket per floor
  block, is full heat, lava forty percent, poured and scooped through the controller with a
  bucket. Heat times load is the efficiency every item is paid at; load is how the slots are
  managed, no load up to a batch held and a straight line down to a quarter with the slots
  stuffed. Efficiency scales what a batch pays, never how long it takes.

### Machines

- **Crude Blast Furnace** — **Built.** The first machine, and the one every other
  machine is built from: a coal-fired 3×3 box of Refractory Bricks, three or four
  tall, that makes steel from iron dust and calcite blend. The Machine Casing is
  crafted from that steel; the plain hatches are bricks, iron
  and a hopper, so the first furnace stands before there is any steel. No FE
  anywhere in it. The controller has no slots: coal, dust and flux
  sit in the item input hatches, the steel lands in the item output hatches, and
  an energy or fluid hatch in its wall is a foreign block. The block inside is
  the batch and the height is the draft — the 4-tall does two at a time a third
  faster. Fuel burns only while something is being made. Recipes are a datapack
  type (`actualgenerators:blast_smelting`) with several ingredients, counts and a
  heat rank, so the Electric Blast Furnace reads the same list. The Hammer
  makes the first dust by hand until there is a crusher.
- **Electric Blast Furnace** — **Built.** The second furnace, on FE: one slider
  with three stops (3×5×3, 5×7×5, 7×9×7), casing at the bottom and the top and
  courses of Refractory Bricks and Heating Coils in turn between them. Its heat
  is its worst coil (copper 2, constantan 3); a recipe runs at or under the
  heat and faster the hotter the furnace, while an item costs the same FE on
  either coil. It makes steel, silicon, constantan, and the aluminum and
  tungsten ingots nothing else of ours smelts. The first box that takes the
  four upgrades, in its window's upgrade panel once it stands.
- **Refinery** and **Chemical Reactor** — **Built.** The fluid plants, on FE, one
  slider of three stops each. The Refinery is a column of Machine Casing with
  courses of Distillation Trays (3×7×3 to 7×11×7) and splits things: sugar and
  water into ethanol, ethanol into ethylene, water alone into salt, the tap's
  Thermal Brine into salt, Lithium Carbonate and Thermal Sludge. The Chemical Reactor is a cube of casing
  edges and Reactor Glass (3×3×3 to 7×7×7) and puts things together: ethylene
  into Polymer, sludge into Corium, Polymer with glass and copper into Circuit
  Boards. Everything passes through the hatches, the box is the batch, and both
  take the four upgrades. Recipes are datapack types
  (`actualgenerators:refining`, `actualgenerators:reacting`).
- **Growth Chamber** — **Built.** An upright vessel of Pressure Casing and Reactor
  Glass (3×4×3 to 7×8×7) that grows crystals round a seed in hot brine: Nether
  Quartz, Amethyst, Silicon, Flux Crystals and the Scintillator Crystals of a
  collider's detector. It wants quiet: a piston, an explosion, a falling block or a
  Drilling Rig at work within 16 blocks sets the growth back by a tenth.
- **Drilling Rig** — **Built.** A derrick of three sizes (5×8×5 to 9×14×9) that
  drills down to the bedrock, a number in its window and never a block of the
  world, and then brings raw ore up for as long as it has FE and Drilling Mud.
  Every chunk has up to four ores of its own (two in the Nether, none in the
  End), which the Thermal Probe reads; rigs in one chunk share it. Up to three
  **Ore Maps**, each crafted from an empty map and a piece of the ore, bring that
  ore up more often. A pack's own drilling recipe gets its map without doing anything.
- **Particle Collider** — **Built.** A ring on the ground, 15 to 31 blocks across,
  whose size is the speed of its particle: 0.667, 0.875 or 0.933 of the speed of light. Lead and nickel make
  Darmstadtium, the metal of the ultimate tier; the larger rings double Echo
  Shards and Nether Stars. The beam climbs over a minute of full power and falls
  five times as fast when the power dips. You see it: a light races round the tube until it is
  one ring, and every collision sends out two rings of light, one level and one upright. Recipes of all three are datapack types
  (`actualgenerators:growing`, `drilling`, `colliding`).
- **Resonance Crusher** (ore processing) — **Built.** Every material has a
  resonant frequency, and a crusher does not know it until it has taken that
  material apart the slow way. The first run on anything unfamiliar is a
  *calibration*: several times as long, and it pays the plain yield only. After
  that the frequency is written down — the material runs at full speed and the
  crusher shakes a bonus loose on top. Calibration is one-time per material, it
  stays with the crusher when it is broken or taken down, and the standard Config Card copies it to the next
  crusher, so the work is never done twice. Ores and raw lumps double into
  dust, vanilla's and our lead, nickel, silver, wolframite and bauxite, through
  the common `c:ores/*` and `c:raw_materials/*` tags, so another mod's ore
  crushes like vanilla's; Rock Salt gives salt, calcite gives calcite dust; cobble and gravel run the
  gravel cycle for anyone who just wants sand. Recipes are a datapack type
  (`actualgenerators:crushing`), so packs add their own.
- **Block Shifter**, **Pump**, **Harvester** and **Arc Pylon** — **Built.** Four machines
  that work in a box of the world: a size and an offset for each axis, drawn in the
  world by an eye in the window. The tier sets the longest edge (5 blocks bare, 33 on
  ultimate) and how much one takes at once (14 times as much on ultimate), the upgrades the speed: a Harvester
  or Block Shifter with everything in takes 126 blocks in every tick. They look through their box a slice a tick and then
  sleep until the game says that something in it changed, and they do everything as the
  player who placed them, so a claim keeps them out as it keeps the player out. A Pump that
  draws from an endless pool leaves it as it is and asks nobody.
  - The **Block Shifter** breaks, places or swaps blocks. The first of a kind is as
    much work as four, after that it knows the kind and keeps it when it is taken down. An
    enchanted book with Silk Touch or Fortune works in it for 14,336 blocks, and a hopper,
    a pipe or a pad can bring the next one; with an Ultimate Tier Upgrade it lasts forever.
  - The **Pump** has two settings: Pump draws from a pool that never runs dry (a 2×2 or
    three in a row of water, or at least 10,000 sources of anything) and leaves it as it is,
    Drain takes the pool away and sets a block of yours in its place if you give it some.
  - The **Harvester** cuts what is ripe and sows it again in the same tick out of the harvest.
    A tree comes down whole and a sapling stands where its lowest log was.
  - The **Arc Pylon**, two blocks tall, throws arcs that jump from mob to mob. Drops go into
    its slots and the experience into its tank as Liquid Experience, which a click drinks.
    Its button says whom it strikes: hostile mobs, all mobs but pets, young animals and those with
    a name tag, everything that lives with every player among it, or players only.
- **Surge Bank** (energy storage) — **Built.** A capacitor bank with monstrous
  I/O and a slight idle leak. Exists to catch lightning. It is a multiblock
  without the ceremony: banks that touch pool what they hold, so a wall of them
  behaves as one buffer with no structure to form, no controller to elect and
  nothing to break when you mine one out of the middle. Shutting a face splits
  the wall there. The leak is the trade — a bank being pushed into or pulled
  out of loses nothing, one sat on a full charge bleeds, whatever redstone says. Buffer for a spiky
  base, not a vault.
- **Stores** (multiblocks): **Built.** Cubes of three, five, seven or nine with a floor and a crown of casing, where
  the hatches go, and walls of **Flux Glass** or casing, mixed as you like. They need no power and lose nothing to time.
  - The **Flux Vault** keeps FE in **Flux Racks**, one kind of rack with four cells for Flux Crystals of any metal. A
    crystal in it holds ten times what it holds in a pocket, and the whole vault doubles with every 200
    crystals: 81.1 MFE for the smallest full of Lead crystals, 816 TFE for the largest full of
    Darmstadtium ones. Take racks out and what the other crystals have no room for is lost.
  - The **Stratum Tank** keeps up to eight fluids in layers you see through its glass, the heaviest at
    the bottom. A block of room is worth 256 buckets, and the whole tank doubles with every 50 of them: 256 buckets for
    the smallest, 10.2 million for the largest. Every hatch reaches every layer.
  - The **Depot** keeps items in **Crates**, 65,536 of one kind to a Crate, and each of them holds twice as much with
    every 50 Crates in it: 2.6 billion items in the largest. An ingot, its block and its
    nuggets are one kind: blocks go in, nuggets come out. Pipes and AE2 count it once, as ingots, and a Filter in an
    output hatch gives blocks or nuggets instead. A Crate on its own is a drawer.
- **Crystal Charger** (energy storage) — **Built.** Charger/discharger
  for **Flux Crystals**: quantized, stackable energy items that expose the
  *standard* FE item capability. There are five, the Lead, the Nickel, the Silver, the
  Lithium and the Darmstadtium Flux Crystal, each crafted out of two of the one before and
  four times its size and rate (2,000,000 FE at 20,000 FE/t for the first, 512,000,000 FE for
  the last). That makes them ecosystem-native, not proprietary: any
  mod's battery slot drains them, any mod's item charger fills them, and any
  item automation moves them. Full and empty crystals stack (chests, AE2
  cells); the Crystal Charger is just the fast path plus the AE2
  hook — an export bus feeds it like coal feeds a generator, and a processing
  pattern (empty → full) lets AE2 autocraft energy on demand. Dense
  and lossless while solid — the opposite pole from the Surge Bank. Strictly
  optional: energy *transport* runs through Logic Pads — crystals are the big
  dumb battery, never a toll gate. It takes one crystal at a time out of whatever
  stack is waiting, or as many as its rate fills in a tick (up to ten, with a full
  slot of energy upgrades), and drops each finished batch straight into the output,
  so a stack feeds through steadily instead of vanishing for minutes and landing
  in a lump. Energy upgrades only, since a lossless transfer has no speed to buy,
  only throughput. A button flips it between filling crystals and emptying them,
  and partly-charged ones are welcome either way, which is how a mixed pile gets
  normalized back into something that stacks.
- **Tools and the Arc Suit** — **Built.** Three tools and a suit of armor with a slot for a Flux Crystal, which
  is their battery and their grade: swap in a better one and the same tool digs, shoots or protects better. The
  **Tuning Drill** digs one block, 3x3 or a whole vein and gets faster at what it digs; the **Arc Cutter** fells a
  whole tree, or one log by a switch, and leaves a house beside it standing that keeps clear of its leaves; the **Arc Caster** throws an arc that jumps from
  monster to monster; the **Arc Suit** takes a share of any damage and thirteen modules (Night Vision, Water Breathing, Saturation and Purification in
  the helmet, Flight, Undying and Reach in the chestplate, Swiftness, Fins and Fire Resistance in the leggings, Feather Falling, Jump Boost
  and Silencer in the boots), and each piece is worn in one of three looks, picked in its window. There are nine modules for the tools (Haste, Magnet,
  Area, Smelting, Replanting, Live Edge, Focus, Stun, Uplink), and a tool has a slot for one more with each step of its
  crystal, the Arc Cutter four at most; Smelting smelts what the drill brings up, not a tree, and an Uplink charges the tool in your hand out of
  your networks' Energy Injectors. Each module says what it fits, and with Shift held a tool shows what it takes. Nothing
  wears out.
- **Flux Coupler** (portable charging) — **Built.** A carried item with a window of
  its own: load it with Flux Crystals and it keeps everything else in your inventory
  charged — tools, armor, any mod's gear that speaks the FE item capability. It holds
  no charge itself; it draws straight out of the crystal it has in hand, a crystal at a
  time, and each spent one lands in its output slot as an empty. The pace is the
  crystal's own transfer rate rather than a number the coupler owns, so a better
  crystal is a faster one wherever you use it. Takes energy upgrades, which are the
  only thing there is to buy in a machine that transfers rather than converts, and an Uplink Module, which charges the crystal in hand out of
  your networks' Energy Injectors while you are near their pads. Switched on and off in the same window, so your crystals don't bleed
  into a jetpack you're not wearing. With Curios installed it has a slot of its own there.

### Logistics

No pipes, no cables. **Logic Pads** are flat pads placed on the face of
anything and put on named networks with the Linking Tool, carrying items,
fluids, energy and a redstone level — and, with Mekanism installed, its chemicals. **Built**.

A pad is a *face*, not a block: one pad block holds up to six of them, so a
single block in the gap between two machines serves both. A network is sixteen
color-coded **channels**, XNet's way widened: each channel carries any set of
items, fluids, energy and redstone for everyone on the network, and each pad says
per channel *and per kind* whether it sends, receives, or stays out. The pad's
window is three levels: pick one of the sixteen channels, pick a kind on its
tabs, and the open tab is that one link: a card each for In, Out and Push, with what
really goes through it a tick in its head, or why nothing does. Nothing is set up for
you: a pad does nothing until you press In or Out on a kind. A channel this pad does something on
is filled with its color, and three marks under the channel and under each kind's tab say what: In, Out, Push. A pad can be set up completely before it is on any
network. Per link,
four quiet numbers: priority (steps both ways, goes negative), keep-N (In
stops filling at its N, Out leaves its own N behind), amount (what one send
carries) and delay (ticks between sends) — a pad sends amount over
delay, per tick, and both follow the pad's tier until you set them. Every number is typeable, sums and
suffixes included (`400k`, `1.5M`, `64*3`, `(2k+500)/2`). The spread is per link
too and the sending pad's own, one for Out and one for Push, so two pads sending on one
channel can each spread their own way. Priority decides before the spread, whichever it is: the
receivers of the highest priority are served first, and a lower one gets only
what they have no room for. In, Out and Push each have a redstone mode of their own
(on a fresh pad Out needs a signal, In and Push ignore it), and
every button that cycles goes on with a left click and back with a right, and the mouse
wheel over it does the same; over a switch, up is on and down is off. The
**Filter** item in the link's slot is per link as well. A Filter is set
up in its own window: one list of up to 270 entries, each saying what it does, beside
it the entry you click, or the ways to add one (an item or the fluid in it, a tag, a
mod or a name), and a Reset tab that clears
the list on a second click. An item entry has a slot (click with an
item for the item, right click for the fluid inside it, or drag from JEI), its
NBT as text to edit and a button that makes it count (Pipez's rule:
the stack carries what the entry carries and may carry more), In, Out and Push for
which of the pad's three jobs it counts in, and Allow or Block. A tag entry takes a
tag typed by name, or one picked off the item's list; a name entry takes a part of
a name, `*_ingot` or `raw*|*ore`. Every entry can have its own Keep, Amount and
slots of the block (`1-9, 12`), and ask for a mod, a name, an enchantment or a
durability on top, so one pad can hold 64 coal and 16 redstone in the same machine.
Allow entries are a whitelist once there are any,
Block entries always win. Sneak and use a filter on a chest, a tank or a machine to
put every item, fluid and chemical in it on the list. Craft a set filter with a blank one to copy it, alone
to clear it.

Redstone crosses the network too, and for free: on the last tab a sending
pad reads a level (the power reaching the pad's own block from any side, the comparator
reading of the block behind it, or a count of what the tab's filter lets
through against a number you set) and every receiving pad on the channel
powers the block it is on, the way a lever would, at the highest level any
sender read. A lever beside one pad reaches a lamp beside another the same
tick; a button's pulse is not missed. The held tool also draws each network's
reach as a globe round its center, hidden by walls; sneak and use the tool to
choose what it draws.

**Mekanism's chemicals** are one more kind, there only while Mekanism is
installed: a tab of their own between Fluids and Energy that works like the
fluids tab in every way, at a fluid's rate and a fluid's price. A pad serves its
tanks and machines through the sides they are set to, a tube or an ejecting
machine pushes into a pad, and a Filter takes a chemical dragged from JEI, by a
right click with something that holds it, or by a tag. An AE2 pattern may have
a chemical in it.

A pad is also a door: whatever the block behind it pushes into it (an AE2
pattern provider, a hopper, any mod's pipe) goes straight out on the channels
the pad has Push on, filtered, prioritized and spread like a send, and whatever
nobody takes comes back in the same call. The pad holds nothing in between,
and what is pushed costs no FE and ignores Amount and Delay: the pusher's limits
are the limits.

A pattern of an AE2 pattern provider or of a Refined Storage Autocrafter goes
whole to one machine. Every pad on the provider's faces is one door, and all of a pattern's ingredients go to a single
block whose pads take every one of them (a hatch counts as its structure's
controller): a Metallurgic Infuser with one pad for the metal and one for the
infusing item gets both. Items and fluids go together, and the hatches of one
standing multiblock of Modern Industrialization, Immersive Engineering, Oritech,
NuclearCraft or Advanced Rocketry count as one machine too, a pad on each input
hatch. While the machines a pattern fits are busy, AE2 or Refined Storage keeps
the ingredients; with AE2's blocking mode on, or with the Autocrafter locked until
the machine is empty, a machine still holding a pattern's ingredients gets no
second one. AE2's Pattern Access Terminal lists such a provider under the machine
its pads lead to, "Furnace (Pad)" for instance.

Crafting laid out over many single blocks, a core with pedestals or injectors
round it, works with any mod: a pad on every block, one channel for the whole of
it, the core's pad on the highest priority, Keep 1 on all of them. No block there
could hold every ingredient, so each gets as much as its Keep lets in. When the
next craft goes in is up to AE2's Lock Crafting or its blocking mode.

A pad on an ME Interface (AE2) or a Refined Storage Interface puts items, fluids
and, with Applied Mekanistics, chemicals straight into the system behind it, by
the system's own priorities, and Keep counts all the system holds. Out takes only
what the Interface has in stock.

A network has a name, a color and a center. Clicking an unlinked pad with the
Linking Tool offers the networks that exist, or a name box for a new one; the
tool remembers the last network it put a pad on, lists it first, framed, and
Enter puts the pad on it. A linked pad opens its own window, whose network line
does the same and can leave.
An eye on every row of that list opens the network's overview: what it moves a
tick, by channel and by thing, with a chart of the last two minutes; every pad
with its block, its reach and its links, to search through and to open from
there; every injector, what it holds and what it pays. It counts only
while somebody has it open.
The Statistics window (a tab on every pad, Energy Injector and store, or the
Linking Tool used in the air) draws what moved over the last minute to the last
ten hours, thing by thing, and lists the pads that stand still, each with the
reason and what to do about it, or what it waits for.
A network is its maker's, private until shared: only the owner and the players
they invite by name see it in the picker, put a block on it or open the window
of one that is on it. The owner can open it to everyone (Public) or, with FTB Teams
installed, to their team (Team). The owner can rename it, and a search box finds a
network by its name or its owner's once there are more than eight. The owner can hand
the network to an invited player, and a player taken off takes their pads with
them. Operators own every network. Breaking is never refused: that is a claim
mod's job. The picker paints the
network any dye color. Reach is measured from the center
of all the network's pads, so a network grows from the middle out rather than
from whichever pad happened to be placed first. Holding the tool draws every pad
and injector in view through walls, in the network's color, with its name, the
network's center and a line from the center to each pad, and a pad's label under
the name. Clicking a pad or injector in the overview flashes the block red
through walls for seven and a half seconds.

Many pads, one setup. A pad takes a **label** in the box at the top of its
window (type one or pick one the network knows, like an address bar): every pad
with the same label on the same network has the same settings, and a change made
by hand on one reaches all of them, filters included, out of your
inventory; a red banner in every window of the label counts the pads that went
without when you had none to give, until each has one, and a blank Filter put
into such a pad becomes the label's. A tier upgrade put into one of them goes into all of them out of your
inventory, and one taken out comes out of all of them and back to you; a pad there was none for keeps the tier
it has and is counted the same way. Taking a label the network knows asks which way round: take its settings,
or push this pad's onto it. The red cross beside a label in the list, clicked twice, deletes it: it comes off every pad,
and they keep what they have. The **Config Card** copies a whole pad while you sneak
and, used on another, asks whether it means this pad or this pad and every
adjacent pad on the same face, neighbor to neighbor and never diagonally; held
in the off hand it sets up every pad placed with the other (a pad copied in
creative brings its own settings); used in the air it
forgets the machines it was used on, and used in the air again it is cleared. Settings copied off a network you may not use go on nowhere. Used on
the first and the last of many machines, a card that holds a pad opens a window
that puts that pad on every one of them, on the sides you light: whole pads with
their filters and upgrades, paid out of your inventory and your ME or Refined
Storage system (not that system on a Public network), up to 2,048 a press, every spot asked of the claim it lies in;
**Take Off** in the same window undoes it. Whatever a label, a card or an import took out of
your inventory, or put back into it, is said after the press over the hotbar. Tabs off the window's right edge **export** the
pad's setup to the clipboard as text and **import** one from it, every number
clamped as the window would clamp it, **pause** the pad (it moves nothing and
keeps its setup) and, clicked twice, **reset** it: blank, its filters and
upgrades back to you. A channel can be **named** at the end of the row of channels, for
the whole network, by anyone who may change it.

Moving things is not free. An **Energy Injector** is linked onto a network the
same way a pad is, and pays FE for every send of items, fluids or chemicals the
network makes; energy, redstone and what a block pushes into a pad are free. A network
whose injectors are flat sends none of those, and still carries power.
An injector's window has what comes in and goes out a tick and draws both over the
last two minutes; point at its network to see what the pads cost it.

Reach is the **network's**, measured from its center (the middle of its pads)
and fitted in its Energy Injector: 16 blocks bare, every **Link Range Upgrade**
doubles it, and a full slot of 21 is the whole dimension. The **Unbound Link
Card** is every dimension at any distance, and a network takes exactly one.
Both go into the injector's window, or in when used on the injector while sneaking;
with several injectors on a network the best one counts. A tier upgrade in the
pad's slot raises what one send carries and lowers how few ticks it waits
between sends; it goes in by hand or used on the pad while sneaking, and into every
other pad with the same label.

Three rules decide how it is built, and all three are about not costing
anything when nothing is happening:

- **Pads never tick. Networks do.** A pad is a block entity that is never
  ticked; the network runs the passes, and a network with no sending pad
  never runs at all. A sender that moved nothing looks again after its own
  delay, then after twice as long each time, up to forty ticks, or as soon as
  an event wakes its network — placing, breaking, configuring or powering a
  pad, or a neighbor changing — and holds up no other sender while it waits.
- **There is no interval, only the senders' clocks.** Every sending pad has an
  amount per send and a delay between sends; a pass runs the senders whose
  delay is up and the network sleeps until the next one is due. The rate a
  player set is the rate a player gets, and the server works exactly as often
  as the pads asked.
- **Nothing is configured for the player.** A fresh network carries nothing
  until a pad of it has In, Out or Push on —
  so two pads never shuffle a chest back and forth for ever, and a pad can be
  set up completely before it is on any network.

A pad has no inventory, no tank and no buffer: it reads and writes the block
in front of it through that block's own sided capability, so a machine's face
rules still apply and a pad never gets to go round them.

#### What the mods already in every pack leave on the table

This is the crowded end of the mod list, and Logic Pads only earn their place
by fixing something. Each gap below is in a mod that a kitchen-sink pack
already ships, and each one is a requirement here rather than an ambition:

- **Pipez** cannot do input and output on a single face. A pad configures
  insert and extract independently on the same face — the machine framework
  already models faces that way, so this costs nothing.
- **LaserIO** is configuration before it is function. Here a linked pad moves
  things after one click, In or Out on a kind; priority, keep-N, the filter and
  the rest sit beside it and can be left alone.
- **EnderIO conduits** move fluid on a five-tick interval and have no
  round-robin. Throughput here is never expressed as an interval: the rate is
  what the player is promised, and the interval is an implementation detail that
  carries the whole budget between passes — the rule the machine framework
  already follows for auto-transfer. Round-robin ships in v0.1.
- **XNet** does things nothing else does — feeding a crafter a catalyst that is
  used but never consumed, for one — but it is slow, and that trick is emergent
  rather than offered. Here it is a stock pad mode: *keep N in target*, insert
  until the destination holds that many and then stop. Catalyst loops work by
  design instead of by cleverness.

Settled: wireless pads, no cable blocks. Cables would be allowed as topology
and decoration as long as no block ever ticks, but nothing in the design needs
them, so they are not being built.

### Tools

One **Linking Tool** does the linking: use it on a pad or an Energy Injector
to put it on a network (or, once it is on one, to open its window), hold it to
see every network in view. Used in the air it opens the network's Statistics, and while sneaking the
choice of what it draws. The wrench and pickup modes it once had were not worth the mode switch.
Machine and pad config copy/paste lives on a separate cheap early-game **config
card**: sneak to copy, use to paste, use in the air to clear it (a card with machines marked forgets those first). The **Wrench**
used on a machine turns it; used while sneaking it takes the machine down into your inventory with
everything it held but the FE in its buffer, which is lost as under a pickaxe. A controller whose
multiblock stands, is being built or is half taken down is not turned. Used while sneaking on a
hatch it flips the IN or OUT toggle. Any other mod's wrench does the same to ours, and ours turns
another mod's machine or takes it down where that mod lets any wrench do it. The **Hammer** makes the first dusts by hand; the **Thermal Probe** reads a chunk's heat pocket and the ores a
Drilling Rig would bring up there.

### Crafting

Everything routes through one **Machine Casing**: four steel round a Refractory
Bricks block make four, and steel comes out of a blast furnace and nowhere else, the
Crude one first, which is the first gate of the progression. A machine is a casing plus the
things that say what it does — gold, copper and salt for the Corrosion Cell,
amethyst or quartz, copper and steel for the Impact Dynamo, a Magnet and sticky
pistons for the Resonance Crusher, an enchanting table and an enchanted book for
the Enchantment Combustor — and the same casing is the wall of the multiblocks.
What the later machines make gates what comes after them: Circuit Boards out of
the Chemical Reactor go into the Photovore, the Surge Bank, the Flux Coupler and
the diamond tier, Polymer into the Geothermal Casing (the tap's plate, and four
in each of those three), Lithium Carbonate into the graded energy hatches. The
network comes with the first steel: the pads, the injector and the tool take
copper, amethyst and an ender pearl. Upgrades are single-row recipes because they are made by the
handful; a tier is four of its material round the rung below it, iron round a
casing, and from gold up one gate item besides (Polymer, a Circuit Board, a
tungsten ingot), and ultimate a Nether Star and a Darmstadtium Ingot. Ingredients come from `c:` common tags wherever a tag exists, so
another mod's copper is the same as vanilla's.
Each tier of machine costs about five times the one below it: a tier's wall
blocks are crafted out of the tier below's and the tier's own product (Machine
Casing into Reactor Glass and Distillation Trays, those plants' Polymer into
Geothermal Casing, that into the Annihilation Furnace's Extreme Temperature
Casing, and that into the Tesla Array's coil, cage and deck). The largest Crude
Blast Furnace is about 230 raw items and the largest Tesla Array about 140,000.
A gametest fails the build if anything the mod registers cannot be made from
the ground up, another if a material of ours goes into no recipe, and another
if a tier of machine costs under two and a half times the one below.

### Materials

A lean, need-driven set, each added only once a recipe actually calls for it:
lead, nickel, silver, wolframite (tungsten), bauxite (aluminum) and Rock Salt
are in the ground; steel, constantan and silicon come out of the furnaces,
Polymer, Lithium Carbonate and Circuit Boards out of the plants, Scintillator
Crystals out of the Growth Chamber and Darmstadtium out of the Particle Collider. All of it is
registered under `c:` common tags. Recipes are tag-based, so any other mod's
nickel works, and ore generation can be disabled per-datapack for packs that
already have them.

## Integrations

None of these is required, and none of them is a compile-time dependency of the
mod's own logic — install what you like.

- **JEI** — a page for every recipe of every machine that looks like the machine's
  window, with fluids in gauges, the energy bar and the arrow at the recipe's own
  time. Under a multiblock's recipe a strip steps through its sizes and says the
  batch and the FE/t of each. Pages say what the Annihilation Furnace, the
  Photovore, the Enchantment Combustor and the Crude Blast Furnace make of what
  they burn. A **Multiblocks** page for each multiblock is a calculator: set the
  size, coils and upgrades, read the blocks and materials it takes and what it
  makes a minute, or press **Goal**, type a rate and get the smallest box that
  reaches it. A click on the arrow in a machine's window opens its pages, and the
  "+" on a crushing page fills the Resonance Crusher. Ingredients drag out of JEI
  straight into a Filter, or onto the filter slot of a pad's window to put them on
  the Filter there.
- **Jade** — progress and the ramp, whether a structure stands, the furnace's
  heat, what a plant makes, the Annihilation Furnace's efficiency and the
  Crusher's calibration; hatches and pads say what their face does. The energy
  bar is Jade's own, fed with the mod's numbers, since a structure's buffer can
  pass two billion FE.
- **GuideME** — an in-game guide with a page for everything: the chassis,
  upgrades and tiers, every generator, the Resonance Crusher, storage, and the whole of
  Logic Pads. Craft it from a book and a copper ingot; the recipe only exists
  when GuideME is installed, and the mod runs without it.
- **EMI** — planned; recipe viewing for all machines.

## Languages

The game's text is in English and German; the guide is in English. Another language is a
data provider beside
`ModGermanLanguageProvider`, with the marks its numbers wear ("1,000.5", "1.000,5") as two
of its lines; the gametests hold it to every line of the English
and to the box of every line a window draws.

## Downloads

Releases are published on **Modrinth**, **CurseForge** and
[GitHub Releases](https://github.com/SymoHTL/ActualGenerators/releases).

## Development

| | |
|---|---|
| Minecraft | 1.21.1 |
| Mod loader | NeoForge 21.1.236 (the jar asks for it or later) |
| Build | ModDevGradle 2.0.144, Gradle 8.14.2 |
| Mappings | Mojang official + Parchment 2024.11.17 |
| Java | 21 |

Gradle itself runs on Java 17+, but compilation and the game need a **JDK 21**
toolchain. If no JDK 21 is installed, Gradle auto-provisions one via the foojay
toolchain resolver configured in `settings.gradle`.

```bash
./gradlew build              # build the mod jar into build/libs
./gradlew runClient          # launch a dev client
./gradlew runServer          # launch a dev server
./gradlew runData            # run data generators into src/generated/resources
./gradlew runGameTestServer  # run registered gametests headlessly
```

The dev client carries [spark](https://spark.lucko.me/) and profiles every play session on its
own, from a few seconds after you enter a world until you leave it (the leaving waits for the
file, a moment at most). The profile lands in `run/config/spark/`; `python tools/sparkreport.py` prints the newest one against
the one before it, so a performance change is read as numbers rather than felt.

### Layout

```
src/main/java/dev/symo/actualgenerators/
  ActualGenerators.java     @Mod entrypoint
  config/                   server config; balance numbers live here, never in code
  machine/                  the machine framework -- chassis, energy, sides, upgrades
  machine/multiblock/       casing, hatches, and the controller a box of casing forms round
  generator/                the generators
  processing/               the crusher, the furnaces and the plants
  storage/                  the Surge Bank, the crystals and the three stores
  world/                    Block Shifter, Pump, Harvester and Arc Pylon
  logistics/                Logic Pads: pads, networks, reach, the movers
  stats/                    the counts behind the Statistics windows
  network/                  the payloads a client sends and receives
  recipe/                   the datapack recipe types
  worldgen/                 the ores' veins, written by runData
  menu/                     containers and the GUI layout the screens read
  client/                   screens and other client-only code
  item/                     upgrades, tools, the Config Card, the filter and the crystal
  compat/                   JEI, Jade and the rest, never a hard dependency
  registry/                 DeferredRegisters
  datagen/                  data providers; run with ./gradlew runData (not in the jar)
  gametest/                 gametests; run with ./gradlew runGameTestServer (not in the jar)
  bench/                    the bench world and the showroom (dev only, not in the jar)
src/main/resources/assets/actualgenerators/     textures and sounds (both scripted), the guide's pages
src/generated/resources/                        everything datagen owns -- never hand-edit
src/main/templates/META-INF/neoforge.mods.toml  mod metadata template
tools/sparkreport.py                            reads and diffs the dev client's spark profiles
```

Mod metadata (id, name, version, dependency ranges) is edited in
`gradle.properties`, not in the toml — the toml is a template that
`gradle.properties` values are expanded into.

Texture conventions, the shared palette and the tools used to draw them live
in [art/README.md](art/README.md).

## License

[LGPL-3.0-or-later](LICENSE) — Copyright © 2026 Symo.

Free to use in modpacks. Forks and derivatives of the code must remain LGPL.
