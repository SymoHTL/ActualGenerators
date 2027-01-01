---
navigation:
  title: For Pack Makers
  icon: actualgenerators:config_card
  position: 90
---

# For pack makers and mod authors

Where every number, recipe and tag of the mod lives, and what another mod's block has to offer
for a pad or a machine to work with it. The other pages say what a thing does for a player; this
one is for whoever builds the pack around it.

Nothing here is needed to play. The mod needs no other mod, and JEI, Jade, GuideME and AE2 are
each used when they are there and never required.

## The config files

- `config/actualgenerators-server.toml`: every balance number. The server's file is the one
  that counts, and it is sent to every client that joins.
- `config/actualgenerators-client.toml`: what one player sees. `overlay` switches the Linking
  Tool's pads, lines, reach and its drawing through walls; `storm` switches the Tesla Array's
  cloud, rain and bolts; `sounds` sets how loud the machines are.

Every key has its default and its range, and a comment above it, or above the first key of its
group, gives the unit. The server file's sections:

- `machines`: what one upgrade buys and how many a slot takes, the ramp, and the two tier lists
  `tierSpeedMultiplier` and `tierBatchMultiplier`.
- `energy_tiers`: `energyPerTick`, the five rungs a machine that makes things draws on (20, 100,
  500, 5,000 and 50,000 FE a tick). A machine's own section names its rung with `energyTier`:
  the Resonance Crusher 1, the Electric Blast Furnace, the Refinery and the Chemical Reactor 3,
  the Growth Chamber and the Drilling Rig 4, the Particle Collider 5.
- One section a generator (`corrosion_cell`, `hydrostatic_generator`, `photovore`,
  `impact_dynamo`, `spawner_siphon`, `enchantment_combustor`, `tesla_array`, `geothermal_tap`,
  `annihilation_furnace`): what the world pays it, its buffer and its rate.
- `multiblocks`: how fast a controller builds, and the four hatch lists (`hatchEnergyCapacity`,
  `hatchItemSlots`, `hatchItemsPerSlot`, `hatchFluidCapacity`). An item hatch has 18 slots at most, and
  no slot of a machine or a hatch holds more than 8,192 items, whatever these say.
- `crude_blast_furnace`, `electric_blast_furnace`, `refinery`, `chemical_reactor`,
  `resonance_crusher`: sizes, heat, FE per operation. The crusher's `tunedBonusPermille` is the
  bonus a tuned crusher gives.
- `growth_chamber`: how far it hears (`quietRadius`), what a shake costs (`shakePercent`) and how
  often (`shakeIntervalTicks`). `drilling_rig`: `ticksPerBlock` on the way down, `oreShares`, one
  number for each ore a chunk has, and `oreMapBonus`, how many times its ore's own share an Ore Map adds (1; 0 switches the maps off, and the rig's window says so). `particle_collider`: `topBeam`, the three rings' speed in TeV (the game shows n TeV as n/(n+1) of the speed of light: 14 are 0.933 c),
  `climbTicks` and `fallFactor`.
- `world_machines`: what the four [World Machines](world-machines.md) share: the longest edge by tier
  (`areaEdgePerTier`), how many times its batch a tier takes at once (`atOncePerTier`), how many blocks one looks at in a tick (`positionsPerTick`), how many blocks or mobs one may
  work in a tick (`maxWorkPerTick`, 128) and all of them together (`maxWorkPerTickOfAll`, 512), and the waits.
  `block_shifter`, `pump`, `harvester` and `arc_pylon`: the ticks of one operation (`baseTicks`), the energy tier
  (1, 1, 1 and 2) and what each has of its own, such as `blocksOfABook`, `endlessPoolSources`,
  `mostLogs`, `damage`, `mobsPerArc` and `experienceMillibuckets`.
- `surge_bank`, `crystal_charger`, `flux_coupler`: storage. `lead_flux_crystal`,
  `nickel_flux_crystal`, `silver_flux_crystal`, `lithium_flux_crystal` and
  `darmstadtium_flux_crystal`: what each crystal holds (`capacity`) and how fast it moves it
  (`transferRate`).
- `flux_vault`, `stratum_tank`, `depot` and `crate`: the [Stores](stores.md). `maxSize` is the longest side of each
  (9, up to 15), `crystalFactor` what a crystal in a rack is worth against one on its own (10),
  `crystalsPerDoubling` how many crystals double a vault (200), `bucketsPerBlock` and `fluids` what a tank
  holds (256 and 8), `blocksPerDoubling` how many blocks of room double a tank (50), `items` what a Crate holds
  on its own (65,536), `cratesPerDoubling` how many Crates double what each Crate in a Depot holds (50).
- `gear`: the [tools and the Arc Suit](tools-and-suit.md). Its lists have one entry a crystal, the smallest
  first: `digsAs` (the tool material it digs like), `miningSpeed`, `drillHit`, `cutterHit`, `casterDamage`,
  `casterJumps`, `casterReach`, `suitArmour`, `suitToughness`, `suitStandsFirm`, `suitBlocks` (the share of any damage a whole
  suit takes off), `servoSpeeds` and `toolSlots`. What things cost is a share of what the crystal holds, in millionths: `blockShare`
  (100), `shotShare` (1,000), `damageShare` (2,500), `moduleShare` (10), `flightShare` (40), `fallShare` (500), `undyingShare` (250,000), and for the
  modules of the tools `pullShare`, `smeltShare`, `saplingShare` and `stunShare`. The rest is one number each, explained in the file: how often drill and cutter hit, how much
  of a vein or a tree one cut takes, how many blocks of falling trees go in a tick (`cutterBlocksPerTick`, 128), the drill's tuning, the arc's jumps, what each module of a tool does (`boosterSpeed`, `wideFieldBlocks`, `liveEdgeTargets`, `focusDamage` and so on), what the Undying Module leaves and how long it rests (`undyingHealth`, 8 half hearts; `undyingRestTicks`, 1,200), how much of an Energy Injector an Uplink leaves to the pads (`uplinkLeaves`, 10 %; it works every `intervalTicks` of `flux_coupler`) and `enchantability`.
- `statistics`: `alwaysCount` (off) counts what every network, injector and store moves all the time and not only while
  somebody looks, and `thingsPerKind` (64) is how many items, fluids and chemicals each one names. See
  [Statistics](injector-and-tool.md).
- `corium`: `damagePerHit`, what Corium takes off whoever stands in it (40, ten times lava's
  4; 0 switches it off).
- `logic_pads`: the reach of a network (`baseRange`, `maxRangeUpgrades`), the FE an Energy
  Injector pays (`energyPerItem`, `energyPerBucket`), and the tier lists `itemsPerSecond`,
  `millibucketsPerTick`, `energyPerTick`, `itemDelayTicks`, `delayTicks` and `shortestDelayTicks`. `areaBlocks` (32,768) and
  `areaPads` (2,048) are how big a box a Config Card may span and how many pads one press on Place or Take Off does.

A list has one entry a tier, lowest first. A key the mod no longer reads stays in the file with
a comment that says so.

## Recipe types

Eight of the mod's machines read datapack recipes, over seven recipe types, and JEI shows each on
its own page. An
ingredient is `{"count": 1, "tag": "c:dusts/iron"}` or `{"count": 1, "item": "minecraft:sugar"}`,
a fluid ingredient `{"amount": 250, "tag": "minecraft:water"}`, an item result
`{"count": 1, "id": "..."}` and a fluid result `{"amount": 125, "id": "..."}`.

- `actualgenerators:crushing`, the [Resonance Crusher](resonance-crusher.md): `ingredient`, an
  optional `count` of it (1), `result`, and optional `ticks` (left out, the crusher's
  `ticksPerOperation`). A material's frequency comes from the recipe's id, so a new recipe has
  one for free.
- `actualgenerators:blast_smelting`, both blast furnaces: `ingredients`, `results`, optional
  `fluid_ingredients` and `fluid_results`, `ticks` (400) and `heat` (1). The
  [Crude Blast Furnace](crude-blast-furnace.md) runs a recipe up to its `heat` in the config and
  none with a fluid; the [Electric Blast Furnace](electric-blast-furnace.md) runs one up to the
  heat of its worst coil (`copperCoilHeat`, `constantanCoilHeat`).
- `actualgenerators:refining`, the Refinery, and `actualgenerators:reacting`, the Chemical
  Reactor ([both here](refinery-and-reactor.md)): `ingredients`, `fluid_ingredients`, `results`,
  `fluid_results`, each optional, and `ticks` (100). Where the hatches hold what two recipes
  take, the one with the most kinds of input runs.
- `actualgenerators:growing`, the [Growth Chamber](growth-chamber.md): the same fields.
- `actualgenerators:drilling`, the [Drilling Rig](drilling-rig.md): the same fields without
  `ingredients`, and `vein`: `{"weight": 10, "dimensions": ["minecraft:overworld"]}`, how often a chunk
  has this ore against the others of its dimension. A chunk draws its ores from the world's seed
  and this list, so a list changed later changes what chunks have. **The ore's map comes by itself**: what a
  recipe here brings up can be crafted into an [Ore Map](drilling-rig.md), and JEI shows the craft.
- `actualgenerators:colliding`, the [Particle Collider](particle-collider.md): the same fields, and
  `beam`, the TeV it needs (0). A ring whose `topBeam` is under it does not run the recipe.

Five more are crafting recipes with a rule of their own: `actualgenerators:hatch_shaped` and
`actualgenerators:hatch_shapeless` make a hatch out of a hatch and keep the fluid and the name
it carries, `actualgenerators:filter_copy` copies a filter, `actualgenerators:rack_crystals` puts Flux
Crystals into a Flux Rack, and `actualgenerators:ore_map` makes the Ore Maps.

The one recipe for all Ore Maps is `data/actualgenerators/recipe/ore_map.json`, and `base` in it is what
the ore is crafted with:

`{"type": "actualgenerators:ore_map", "base": {"item": "minecraft:map"}}`

Two such files with different bases both work. To make maps in another way, in a machine or as loot, take that file
out and give the item its one component, `actualgenerators:ore`, the id of the item the rig brings up:
`{"id": "actualgenerators:ore_map", "components": {"actualgenerators:ore": "minecraft:raw_iron"}}` as a recipe's
result, `actualgenerators:ore_map[actualgenerators:ore="minecraft:raw_iron"]` in a command or a script.

## Tags

- Items: the mod's metals and dusts are under the common tags (`c:ores/lead`,
  `c:raw_materials/lead`, `c:dusts/lead`, `c:ingots/lead`, `c:storage_blocks/lead`, and the same
  for nickel, silver, `tungsten` for wolframite and `aluminum` for bauxite; salt has
  `c:ores/salt`, `c:dusts/salt` and `c:storage_blocks/salt`), with
  `c:ingots/steel`, `c:ingots/constantan` and `c:silicon`. Every recipe of ours asks for the
  tag, so another mod's lead is lead here.
- `actualgenerators:blast_fuel` (items): what a blast furnace burns.
- `actualgenerators:photovore_food` (blocks): what a Photovore eats, with
  `photovore_food/rich` and `photovore_food/precious` for what is worth more.
- `actualgenerators:tesla_core` (blocks): what may stand inside a Tesla Array's coil.
- `actualgenerators:heating_coils` (blocks): what stands in an Electric Blast Furnace's coil
  courses.
- `actualgenerators:annihilation_refused` (blocks): what the Annihilation Furnace turns away
  whatever its hardness; shulker boxes as shipped.
- `actualgenerators:annihilation_heat/strong` and `/weak` (fluids): what heats the Annihilation
  Furnace's floor fully (Corium) and poorly (lava).
- `actualgenerators:block_shifter_refused` (blocks): what a Block Shifter neither takes nor sets,
  `c:relocation_not_supported` in it. A block that holds something is left alone without a tag.
- `actualgenerators:harvested_at_full_age` (blocks): plants a Harvester cuts at the last value of their
  `age` and sets back to the first; nether wart and cocoa as shipped. A mod's crop built on the game's
  crop block needs no tag.
- `actualgenerators:harvested_as_column` (blocks): plants it cuts down to their lowest block; sugar
  cane, cactus and bamboo as shipped.
- `c:experience` (fluids): the Arc Pylon's Liquid Experience is in it, 20 mB a point.
- `c:ethanol`, `c:ethylene`, `c:brine` (fluids): another mod's ethanol runs the plants, and
  ours runs theirs.

## Ores in the world

Where each [ore](ores.md) is found is data under `data/actualgenerators/worldgen/`, laid by one
biome modifier an ore over `#minecraft:is_overworld`. A datapack changes any number there, and
takes an ore out with a file at `data/actualgenerators/neoforge/biome_modifier/lead_ore.json`
(`nickel_ore`, `silver_ore`, `wolframite_ore`, `bauxite_ore`, `rock_salt`) that holds
`{"type": "neoforge:none"}`. An ore only appears in chunks made after the mod was added.

## For another mod's blocks

- Energy is Forge Energy and nothing else. Machines, hatches and pads use NeoForge's block
  capabilities for energy, items and fluids, asked for by face; a
  [Flux Crystal](energy-storage.md) of any kind has the item energy capability.
- A [Logic Pad](logic-pads.md) works on any block that offers one of those capabilities on the
  face the pad is on. It trusts a simulated insert for the one slot it asked. When a block then takes
  less than it said, the rest goes back to the source. Items the source has no room for are dropped at
  the sending pad; fluid and FE are gone, and the log says so once for each kind of block.
- With Mekanism, a pad also reads and fills any block that offers that mod's chemical capability on
  the face, and offers it itself for what pushes.
- A block that starts to offer another store should invalidate its capabilities. A pad also asks
  again after a block update at that block.
- A cable or pipe that takes a tick's worth a tick is served every tick, by a machine's face, a
  hatch and a pad alike.
- With AE2, the pads on a pattern provider's faces take a whole pattern, items and fluids, for
  one machine or refuse it, and with Applied Mekanistics a pattern's chemicals as well. A pad that
  Refined Storage's Autocrafter faces does the same with items and fluids. The hatches or ports of a standing
  multiblock of Modern Industrialization, Immersive Engineering, Oritech, NuclearCraft or Advanced
  Rocketry are one machine. Over single blocks of any mod, none of which could hold every ingredient,
  the pattern is spread, an altar with its pedestals for one ([Logic Pads](logic-pads.md)).
- Whatever the mod breaks or places for a player (a controller's Build and Resize, a hatch
  swapped into a wall, the Photovore's grazing, a World Machine's work) fires the break and place events as that
  player, and the Config Card's flood the right-click event for every pad it reaches, so a
  claims mod is asked as it is for a hand.
- A buffer larger than 2,147,483,647 FE says that as its size through the capability and its
  content as the same share of it, so a meter's bar reads right; Jade shows the whole figures.
- A Stratum Tank or a Depot with more than 2,147,483,647 mB or items of a kind says as much as fits through the
  capability, and leaves as much under that number as there still is room for. What goes in and comes out is exact.
  Jade shows the whole figures of a tank.
