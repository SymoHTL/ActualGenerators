---
navigation:
  title: Generators
  icon: actualgenerators:corrosion_cell
  position: 50
item_ids:
  - actualgenerators:corrosion_cell
  - actualgenerators:hydrostatic_generator
  - actualgenerators:photovore
  - actualgenerators:impact_dynamo
  - actualgenerators:spawner_siphon
  - actualgenerators:enchantment_combustor
  - actualgenerators:geothermal_tap
  - actualgenerators:thermal_probe
  - actualgenerators:tesla_array
---

# Generators

No coal generator and no solar panel. Every generator here is paid by something the world does,
and each one tells you what it refuses.

The generators with no fuel to trade away (the Hydrostatic Generator, the Impact Dynamo, the
Spawner Siphon, the Geothermal Fissure Tap and the Tesla Array) **warm up** instead of
overclocking. Output starts at a fraction of the rating and climbs to exactly the rating while the
generator keeps running, never past it. The ramp bar shows the warm-up. The three single blocks
take energy upgrades only, the two structures none.

## Corrosion Cell

<BlockImage id="actualgenerators:corrosion_cell" scale="4" />

Takes copper blocks, cut copper and whatever else weathers, and gives FE while they corrode through
their stages; ingots and waxed copper are refused. A fuel-burning generator:
speed upgrades make it burn faster, at a yield penalty per block.

<RecipeFor id="actualgenerators:corrosion_cell" />

## Hydrostatic Generator

<BlockImage id="actualgenerators:hydrostatic_generator" scale="4" />

Output scales with the column of **still** water standing above it, up to a configured height.
Flowing water never counts, so one bucket poured down a shaft earns nothing; waterlogged blocks
do count, so the shaft can be built rather than dug. The column is measured on an interval and
whenever a neighbor changes, never every tick. Energy upgrades only.

<RecipeFor id="actualgenerators:hydrostatic_generator" />

## Photovore

<BlockImage id="actualgenerators:photovore" scale="4" />

Grazes on light-source blocks in its radius: it eats a torch, a glowstone block, a lantern, and
banks FE for what the block was worth. What it may eat is a list a pack
can change ([For pack makers](pack-makers.md)). It never eats beacons, portals, lava
or fire, and it never touches the light engine.

A block is worth its light level times what the pack says the block is worth, because light level
alone would put a torch and a block of glowstone within a hair of each other. Two tags set
that: `photovore_food/rich` is the light you farm — glowstone, sea lanterns, shroomlight, end rods
— and pays four times over, and `photovore_food/precious` is the light you hunt — the three
froglights — and pays twelve. At the defaults a torch is 8,400 FE, a glowstone block 36,000 and a
froglight 108,000. It takes every upgrade: speed and overclock shorten the meal and cost yield per
block, stack upgrades eat several lights at once.

<RecipeFor id="actualgenerators:photovore" />

## Impact Dynamo

<BlockImage id="actualgenerators:impact_dynamo" scale="4" />

Paid by falling blocks landing on it: sand, gravel, anvils. A mob or a player who falls on it pays
nothing. Each impact holds the ramp open for a window of ticks; keep them coming and it stays warm.
The block itself is not lost: it goes into the three slots of the window, and pipes take it out at the
bottom. With no room for the block or for the FE it catches nothing and the block lands on top. A
broken anvil and suspicious sand or gravel leave nothing.

<RecipeFor id="actualgenerators:impact_dynamo" />

## Spawner Siphon

<BlockImage id="actualgenerators:spawner_siphon" scale="4" />

Clamps onto a spawner, holds its countdown out of reach and banks FE for every spawn it denies.
Every spawn is worth 50,000 FE, and the rate is the spawner's own: its spawn count divided by its
average delay. A vanilla spawner spawns four mobs every 200 to 800 ticks, so it makes 400 FE/t; a
spawner another mod has upgraded pays more with no integration involved, and one modified as far
as Apotheosis will take it — sixteen mobs every ten ticks — makes 80,000 FE/t, which is a
generator worth building a room around. Break the siphon and the spawner goes back to work.

On Peaceful a spawner of monsters makes none, so the siphon on it makes no FE and says so. One on a
spawner of animals goes on, and so does one of mobs that stay on Peaceful: Hoglins, Piglins and
Shulkers.

Energy upgrades only: there is no fuel here to burn faster for less, and the spawner sets the
rate. What they buy is the buffer and the face throughput, which a cranked-up spawner needs.

<RecipeFor id="actualgenerators:spawner_siphon" />

## Enchantment Combustor

<BlockImage id="actualgenerators:enchantment_combustor" scale="4" />

Burns the enchantments off an item and gives the item back; an Enchanted Book comes back as a Book.
Anything you would otherwise grind down is fuel, and the more levels on it, the more FE a tick it
makes: a level is worth 250,000 FE by default, so a
Sharpness V book is a million and a quarter and a fully kitted tool is several million. It burns
slowly — a thousand ticks an item at base speed — so the rate stays modest and the value is in
what you feed it. A fuel-burning generator, so speed upgrades apply, at the usual yield penalty.

<RecipeFor id="actualgenerators:enchantment_combustor" />

## Geothermal Fissure Tap

<BlockImage id="actualgenerators:geothermal_tap" scale="4" />

Real geothermal: the heat is down there, it is finite, and it is not everywhere. A tap makes its
rating only near the world floor, full within eight blocks of it and fading to nothing
forty-eight blocks up, and only while its chunk's **heat pocket** has heat in it. Every chunk
either has a pocket or does not, rolled once from the world seed the first time anything asks,
and what is in it is shared by every tap in the chunk; a plate that lies across several chunks
draws on every pocket under it, an even share from each, so a plate over a chunk corner has four
to drink from. A drained pocket regrows at a trickle; a chunk with no pocket makes nothing at
all, and the window says so: relocate.

It is a flat [multiblock](multiblocks.md): a square plate of **Geothermal Casing** laid on the
ground, five to fifteen blocks on a side and always odd, a 3×3 cap of Machine Casing centered on
top of it, and the tap in the middle of one of the cap's sides, facing out.

<GameScene zoom="4" interactive={true}>
  <ImportStructure src="structures/geothermal_tap.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

The plate is the bore, and the rating grows with the square of it: a 15×15 makes 67,500 FE/t at
full depth, a 9×9 8,748 and the smallest, 5×5, 833. A plate three times as wide makes eighty-one
times the power, so the tap is worth building big; the buffer and the hatch rate grow with the
plate, and so does the draw on the pocket.
Depth is measured at the plate, so dig: a plate laid on bedrock earns the whole rating. Nothing
is made before the plate and the cap stand. No upgrades and no tier; a warm-up ramp, like every
generator paid by the world. Energy leaves through **Energy Output Hatches** and brine through
**Fluid Output Hatches**, set anywhere in the cap.

The window's eye and steppers preview the plate before the first casing; once it stands, the
gauge shows the pocket, the lines the pocket, the plate with its depth, and the output.

As it works it brings up **Thermal Brine**, a millibucket for every hundred thousand FE, into
the tanks of its **Fluid Output Hatches**: a plain hatch holds eight buckets, a netherite one
over a thousand, and more hatches hold more. A bucket used on the hatch takes a bucket's worth
out, and so does a bucket, or any fluid container, clicked on the tank in the hatch's window;
the hatch's faces are the door for a pad or a pipe. Nothing puts anything in, and full tanks
stop collecting. A [Refinery](refinery-and-reactor.md) splits the brine into salt, Lithium
Carbonate and Thermal Sludge, and a Chemical Reactor turns the sludge into **Corium**, four
buckets of brine to one of Corium: the heat the [Annihilation Furnace](multiblocks.md) runs on.

<RecipeFor id="actualgenerators:geothermal_tap" />
<RecipeFor id="actualgenerators:geothermal_casing" />

### Thermal Probe

<ItemImage id="actualgenerators:thermal_probe" scale="2" />

Before a single casing: use the probe anywhere and it reads the chunk you stand in on the action
bar. How much heat is down there and how full the pocket is, or that there is no pocket at all,
and the height the plate has to lie at or below for the full rating. A second line, in the
chat, says which ores a [Drilling Rig](drilling-rig.md) would bring up there, or that it would
bring up none. Walk, use, walk.

<RecipeFor id="actualgenerators:thermal_probe" />

## Annihilation Furnace

<BlockImage id="actualgenerators:annihilation_furnace" scale="4" />

Mass into energy: feed it blocks and it pays by their hardness, at an efficiency set by the
heat on its floor and how its slots are managed. It is a multiblock, a tall box of Extreme
Temperature Casing whose size is its grade, fed and drained through hatches, heated by Corium.
See [Multiblocks](multiblocks.md) for the box, the heat, the hatches and the numbers.

## Tesla Array

<BlockImage id="actualgenerators:tesla_array" scale="4" />

The charge gradient between the ground and the ionosphere is always there — day, night, clear or
not — and a tall enough conductor with an open sky over it can drink from it. That is Tesla's
Wardenclyffe, and it is the endgame generator: one enormous coil on a deck of Polymer Decking,
with six more round it once it is worth ringing. See [Multiblocks](multiblocks.md) for the shape.

Two things set the rating, and both are things you built or chose:

- **Coil.** Every Tesla Coil block in a rod under an open sky is worth 1,000 FE/t.
  Only the winding is paid for, not the copper core, so a wider rod earns its circumference
  rather than its area. Anything solid over the middle of a rod takes that whole rod out of the
  count, and the window says how much coil is roofed.
- **Weather.** Rain doubles the rating; a thunderstorm multiplies it by twenty. A storm is what
  the array is for, and it can make its own — see the seeding below. A natural storm over the
  whole world pays exactly the same.

A size 1 array makes 56,000 FE/t in clear weather, size 2 makes 512,000, and size 5 makes 3.4
million — sixty-eight million in a storm. Height buys nothing: build it where you like, and build
it bigger. There are no upgrades and no tier. The buffer and the hatch rate follow the coil count,
and the array warms up to its rating like every generator paid by the world.

### Cloud seeding

The array can make its own weather. Set **Fluid Input Hatches** into its deck and fill them
with water — a bucket on the hatch, a container on the tank in its window, or a pad or a pipe
on its face; a plain hatch holds eight buckets, so a seeding wants a graded one or several —
and press the bolt in the controller's window: 64 buckets and ten million FE out of the buffer
put a storm over the array for twenty minutes. It can be seeded again forty minutes after the press, so a seeded
array runs at twenty times its rating half the time — which is the whole reason to fill the
hatches. Seeding needs a size 2 array or bigger
(`stormSeedSize` in the server config).

**The storm is local.** It stands over the field and two chunks past its edge, and the world's
weather is never touched: your farm keeps its sun, nobody else's base is rained on, and a server
full of arrays is not a server full of thunder. Inside the cell there is cloud, rain and lightning
onto the cages; a step outside it and there is nothing. All three can be switched off in the
client config if you would rather not look at them.
The button beside the bolt says
whether it also fires by itself whenever it can, or on a redstone signal, or only by hand. A left
click steps on, a right click back.

<RecipeFor id="actualgenerators:tesla_array" />
