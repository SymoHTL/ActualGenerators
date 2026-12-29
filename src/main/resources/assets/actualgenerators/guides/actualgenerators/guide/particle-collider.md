---
navigation:
  title: Particle Collider
  icon: actualgenerators:particle_collider
  position: 62
item_ids:
  - actualgenerators:particle_collider
  - actualgenerators:beam_magnet
  - actualgenerators:beam_tube
  - actualgenerators:detector
  - actualgenerators:darmstadtium_ingot
---

# Particle Collider

A ring that shoots two things at each other until they are something else. It is where **Darmstadtium**
comes from, the metal of the ultimate [tier](tiers.md).

<GameScene zoom="1" interactive={true}>
  <ImportStructure src="structures/particle_collider_1.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Building it

One slider with three stops. The beam runs through Beam Tube on a floor of Extreme Temperature
Casing, under arches of Beam Magnet, round to a small box of casing at the front with a strip of
Detector over it. The controller sits under that strip, in the floor, and the hatches go in the box's
casing or in the floor under the tube.

| Stop | Size | Fastest particle | Collisions at a time |
|---|---|---|---|
| 1 | 15×3×15 | 0.667 c | 1 |
| 2 | 23×3×23 | 0.875 c | 4 |
| 3 | 31×3×31 | 0.933 c | 9 |

A speed is written as a share of the speed of light, c.

Nothing has to stand inside the ring, and anything may.

<RecipeFor id="actualgenerators:beam_magnet" />
<RecipeFor id="actualgenerators:beam_tube" />
<RecipeFor id="actualgenerators:detector" />
<RecipeFor id="actualgenerators:particle_collider" />

## What it makes

| In | Out | Insertion at | Time | FE |
|---|---|---|---|---|
| 1 Lead Ingot + 1 Nickel Ingot | 1 Darmstadtium Ingot | 0.667 c | 20 s | 20,000,000 |
| 2 Lead Ingots | 1 Gold Ingot | 0.667 c | 20 s | 20,000,000 |
| 1 Echo Shard + 1 Amethyst Shard | 2 Echo Shards | 0.875 c | 40 s | 40,000,000 |
| 1 Nether Star + 1 Darmstadtium Ingot | 2 Nether Stars | 0.933 c | 60 s | 60,000,000 |

A ring too small for a speed does not run the recipe and says which one it needs. A ring faster
than the recipe asks for finishes it sooner and draws as much more a tick, so a collision costs
the same on any ring.

## The particle

Every batch speeds up a particle, lets it in and ends in a collision. The window's gauge is its speed,
with a mark where this recipe lets it in, and the figure beside it is the same speed. You hear it
too: the hum gets higher and faster with the particle, then the insertion, then the collision, and it
runs down when nothing is left to collide.

And you see it: a light leaves the detector on one side, races round on the beam tubes and goes in on the other side.
From the insertion on it is quicker, and on its way to the collision it becomes one ring of light. A collision is a small flash in the detector and
two rings of light that run out from it, one level and one upright. Close by the ground shakes a little; the
game's own Distortion Effects slider takes that down or off.

How fast a particle can be is up to the magnets, and they take a minute of full power to warm up to the
ring's fastest. The first batch waits for them. After that a particle needs no time of its own: it speeds up
over the first half of its batch. A very fast ring keeps its speed from batch to batch.

In a tick without enough FE the magnets lose what five ticks gave them, and below the speed of the insertion
nothing collides. The batch waits meanwhile and loses nothing. With nothing to collide everything
slows down and costs nothing.

So give it a buffer: a dip in the power costs you the warming up.

## Doors, power and upgrades

An **Energy Input Hatch** brings 50,000 FE a tick for every collision at a time, and an **Item Input** and an
**Item Output Hatch** move the rest. Once it stands it takes the four [upgrades](upgrades.md).
Break the controller in the middle of a batch and what it took drops.
