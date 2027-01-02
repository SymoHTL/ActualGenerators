---
navigation:
  title: Collision Speed
  parent: multiblocks/index.md
  icon: actualgenerators:collision_timer
  position: 105
item_ids:
  - actualgenerators:collision_timer
  - actualgenerators:quark_glue
item_sections:
  collision-timer: [collision_timer]
  quark-glue: [quark_glue]
---

# Collision Speed

Each recipe of the [Particle Collider](particle-collider.md) requires an exact speed. Set it with the **They collide
at** slider. At any other speed the recipe does not start, and no items are used. A new collider is set to 0.066 c, the
lowest speed. One c is the speed of light.

A batch that is already running finishes at its old speed.

## Energy

| Speed | Energy use |
|---|---|
| Up to <Number of="speed(particle_collider.topBeam[0])" unit="c" /> (<Number of="particle_collider.topBeam[0]" unit="TeV" />) | <Number of="energy_tiers.energyPerTick[4]" unit="FE/t" /> |
| <Number of="speed(particle_collider.topBeam[1])" unit="c" /> (<Number of="particle_collider.topBeam[1]" unit="TeV" />) | <Number of="energy_tiers.energyPerTick[4] * particle_collider.topBeam[1] / particle_collider.topBeam[0]" unit="FE/t" /> |
| <Number of="speed(particle_collider.topBeam[2])" unit="c" /> (<Number of="particle_collider.topBeam[2]" unit="TeV" />) | <Number of="energy_tiers.energyPerTick[4] * particle_collider.topBeam[2] / particle_collider.topBeam[0]" unit="FE/t" /> |
| <Number of="speed(particle_collider.fullSpeed)" unit="c" /> (<Number of="particle_collider.fullSpeed" unit="TeV" />) | <Number of="particle_collider.fullSpeedEnergy" unit="FE/t" /> |

## <a name="collision-timer" />Collision Timer

The Collision Timer picks the speed that the items in the input hatch need. One ring can then run several recipes one after
another. Sneak and right-click a casing of the ring to add it. One per ring is enough.

It never breaks items up into Quark Glue. Remove it for that.

<RecipeFor id="collision_timer" />

## <a name="quark-glue" />Quark Glue

At the highest speed, the ingredients of all other recipes break up. Each pair makes 64 Quark Glue and uses
<Number of="particle_collider.fullSpeedEnergy * 6000" unit="FE" />. Use cheap items such as lead and nickel, and at least an Iron Item Output Hatch.

Real colliders do this, too. Lead nuclei that collide at the Large Hadron Collider melt into quarks and gluons, and nothing
of the lead is left. Gluons are named after glue.

## Black Hole

A <ItemLink id="darmstadtium_block" /> and a <ItemLink id="lonsdaleite_block" /> make a black hole at the highest speed. It
appears where the particles collide and swallows the ring. Have a Containment Cell ready.

The recipe takes 6,000 ticks and uses <Number of="particle_collider.fullSpeedEnergy * 6000" unit="FE" /> in total.

It does not start if the black hole could reach a place where you are not allowed to break blocks.

Real particles this fast would make a black hole as well. Only their energy counts, so any material would do. Here,
everything else breaks up on the way.
