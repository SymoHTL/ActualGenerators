---
navigation:
  title: Drilling Rig
  icon: actualgenerators:drilling_rig
  position: 61
item_ids:
  - actualgenerators:drilling_rig
  - actualgenerators:derrick_frame
  - actualgenerators:drill_pipe
  - actualgenerators:drilling_mud_bucket
  - actualgenerators:ore_map
---

# Drilling Rig

A derrick that brings raw ore up from under the bedrock, for as long as it is fed FE and
Drilling Mud. It never runs dry, and it never touches a block of the world.

<GameScene zoom="2" interactive={true}>
  <ImportStructure src="structures/drilling_rig_2.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Building it

One slider with three stops. A floor and a crown of Extreme Temperature Casing, stories of Derrick Frame
between them, each narrower than the one below, and a string of Drill Pipe down the middle. The
controller sits in the front of the floor, and the hatches go in the casing.

| Stop | Size | Ores at a time |
|---|---|---|
| 1 | 5×8×5 | 1 |
| 2 | 7×11×7 | 4 |
| 3 | 9×14×9 | 9 |

<RecipeFor id="actualgenerators:derrick_frame" />
<RecipeFor id="actualgenerators:drill_pipe" />
<RecipeFor id="actualgenerators:drilling_rig" />

## Drilling down

A fresh rig drills down first, a block a second from its floor to the bottom of the world, at its
usual FE. The window counts the blocks. Break the controller and place it again and it starts at
the top, so a rig built low is at work sooner.

## What comes up

Every chunk has ores of its own, four in the Overworld, with shares of 50, 25, 15 and 10 in a
hundred. Use a [Thermal Probe](generators.md) in a chunk to read them before you build. What
counts is the chunk under the pipe.

- **Overworld**: iron, copper, coal, bauxite, lead, nickel, redstone, gold, silver, lapis and
  wolframite, the common ones in more chunks than the rare ones.
- **Nether**: quartz and gold.
- **The End** has nothing to drill.

Each operation takes 250 mB of **Drilling Mud**, 20 seconds and 2,000,000 FE, and brings up one raw
ore, or four redstone or lapis. A [Chemical Reactor](refinery-and-reactor.md) makes a bucket of mud out
of a Clay Ball and a bucket of water, and the smallest one keeps the largest rig going until that
has upgrades. A rig full of upgrades takes more in one go than a plain Fluid Input Hatch holds: give
it a better one, or several.

Rigs over the same chunk share what one of them would bring up, and what it costs: two are no
faster than one there. Build the second one a chunk further on.

## Ore Maps

An empty map and a piece of an ore on a crafting grid, in any order, make an **Ore Map** of that ore.
There is one for everything a rig brings up: Raw Iron, Coal, Redstone and so on, the piece and not
the ore block.

A rig that stands has three slots for them in its window. Each map counts its ore's share once more,
so one doubles it against the others, two of the same ore make it three times as much and three four
times. The rarest ore of a chunk, 10 in a hundred, comes up 18 times in a hundred with one map and 31
with three. Three different maps work side by side.

- A map is not used up, and only a hand puts it in or takes it out.
- It finds more of what the chunk has and nothing else. A map of an ore that is not under this chunk
  is ringed red, says so, and does nothing.
- The window shows the chunk's ores with the share each has now. A map changed in the middle of an
  operation counts from the next one on.

## Doors, power and upgrades

An **Energy Input Hatch** brings 5,000 FE a tick for every ore at a time, a **Fluid Input Hatch**
takes the mud and an **Item Output Hatch** hands the ore out. Once it stands it takes the four
[upgrades](upgrades.md). A rig at work shakes any [Growth Chamber](growth-chamber.md) within 16
blocks.
