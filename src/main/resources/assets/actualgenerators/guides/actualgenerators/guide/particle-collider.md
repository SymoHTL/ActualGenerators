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

| Stop | Size | Beam | Collisions at a time |
|---|---|---|---|
| 1 | 15×3×15 | 2 TeV | 1 |
| 2 | 23×3×23 | 7 TeV | 4 |
| 3 | 31×3×31 | 14 TeV | 9 |

Nothing has to stand inside the ring, and anything may.

<RecipeFor id="actualgenerators:beam_magnet" />
<RecipeFor id="actualgenerators:beam_tube" />
<RecipeFor id="actualgenerators:detector" />
<RecipeFor id="actualgenerators:particle_collider" />

## What it makes

| In | Out | Beam | Time | FE |
|---|---|---|---|---|
| 1 Lead Ingot + 1 Nickel Ingot | 1 Darmstadtium Ingot | 2 TeV | 20 s | 20,000,000 |
| 2 Lead Ingots | 1 Gold Ingot | 2 TeV | 20 s | 20,000,000 |
| 1 Echo Shard + 1 Amethyst Shard | 2 Echo Shards | 7 TeV | 40 s | 40,000,000 |
| 1 Nether Star + 1 Darmstadtium Ingot | 2 Nether Stars | 14 TeV | 60 s | 60,000,000 |

A ring too small for a beam does not run the recipe and says which one it needs. A ring faster
than the recipe asks for finishes it sooner and draws as much more a tick, so a collision costs
the same on any ring.

## The beam

The beam takes a minute of full power to climb to the ring's top. Below the speed a recipe
asks for nothing collides, and the window says how fast it is. In a tick without enough FE it slows
down five times as fast as it climbs. The batch waits meanwhile and loses nothing. With nothing
to collide the beam coasts down and costs nothing.

So give it a buffer: a dip in the power costs you the climb.

## Doors, power and upgrades

An **Energy Input Hatch** brings 50,000 FE a tick for every collision at a time, and an **Item Input** and an
**Item Output Hatch** move the rest. Once it stands it takes the four [upgrades](upgrades.md).
Break the controller in the middle of a batch and what it took drops.
