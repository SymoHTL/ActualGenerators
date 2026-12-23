---
navigation:
  title: Growth Chamber
  icon: actualgenerators:growth_chamber
  position: 60
item_ids:
  - actualgenerators:growth_chamber
  - actualgenerators:pressure_casing
  - actualgenerators:scintillator_crystal
---

# Growth Chamber

A vessel that grows crystals round a seed in hot brine, the way quartz is grown for real. The
seed is one of the crystal it makes: find the first, grow the rest.

<GameScene zoom="3" interactive={true}>
  <ImportStructure src="structures/growth_chamber_2.snbt" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Building it

One slider with three stops. The vessel is Pressure Casing with a strip of Reactor Glass up the
middle of every side, and its corners are cut the more the larger it is. The controller sits one
block above the floor in the middle of the front. Hatches go where the casing is.

| Stop | Size | Batch |
|---|---|---|
| 1 | 3×4×3 | 2 |
| 2 | 5×6×5 | 36 |
| 3 | 7×8×7 | 126 |

The Build tab lays it out of your inventory and the Resize tab takes it to another stop.

<RecipeFor id="actualgenerators:pressure_casing" />
<RecipeFor id="actualgenerators:growth_chamber" />

## What it grows

One operation of each; the batch multiplies it.

| In | Thermal Brine | Out | Time | FE |
|---|---|---|---|---|
| 1 Nether Quartz + 4 Sand | 10 mB | 4 Nether Quartz | 10 s | 1,000,000 |
| 1 Amethyst Shard + 4 Nether Quartz + 1 Iron Dust | 20 mB | 4 Amethyst Shards | 20 s | 2,000,000 |
| 1 Silicon + 3 Nether Quartz | 20 mB | 6 Silicon | 20 s | 2,000,000 |
| 2 Lead Flux Crystals + 4 Nickel Dust | 50 mB | 1 Nickel Flux Crystal | 40 s | 4,000,000 |
| 2 Nickel Flux Crystals + 4 Silver Dust | 50 mB | 1 Silver Flux Crystal | 40 s | 4,000,000 |
| 2 Silver Flux Crystals + 2 Lithium Carbonate | 50 mB | 1 Lithium Flux Crystal | 40 s | 4,000,000 |
| 2 Lithium Flux Crystals + 2 Darmstadtium Ingots | 50 mB | 1 Darmstadtium Flux Crystal | 40 s | 4,000,000 |
| 1 Nether Quartz + 1 Lead Dust + 1 Tungsten Dust | 50 mB | 1 Scintillator Crystal | 40 s | 4,000,000 |

The **Scintillator Crystal** is what the detector of a [Particle Collider](particle-collider.md)
is made of. A crystal grown out of others comes out empty, whatever charge went in.

## It wants quiet

A piston moving, an explosion, a falling block landing or a [Drilling Rig](drilling-rig.md) at work
within 16 blocks sets the growth back by a tenth, at most once in five seconds, whoever caused
it. Nothing that went in is lost, it only takes longer, and the window says "Shaken".

## Doors, power and upgrades

An **Energy Input Hatch** brings 5,000 FE a tick for every operation in the batch. An **Item Input
Hatch** and a **Fluid Input Hatch** take the charge and the brine, which a
[Geothermal Fissure Tap](generators.md) brings up, and an **Item Output Hatch** hands the
crystals out. Once it stands it takes the four [upgrades](upgrades.md). Break the controller in
the middle of a batch and everything it took comes back.
