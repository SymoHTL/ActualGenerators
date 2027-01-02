---
navigation:
  title: Particle Collider
  parent: multiblocks/index.md
  icon: actualgenerators:particle_collider
  position: 100
item_ids:
  - actualgenerators:particle_collider
  - actualgenerators:beam_magnet
  - actualgenerators:beam_tube
  - actualgenerators:detector
  - actualgenerators:darmstadtium_ingot
---

# Particle Collider

The Particle Collider makes <ItemLink id="darmstadtium_ingot" /> from lead and nickel. It can also turn lead into gold
and duplicate Echo Shards and Nether Stars.

<Multiblock id="particle_collider">
  <BlockAnnotationTemplate id="actualgenerators:particle_collider">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:extreme_temperature_casing">
    Hatches can replace this block.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:beam_tube">
    The particles fly through this tube.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller, set the size and build the ring as shown in [Building Multiblocks](building.md).
2. Replace some of the Extreme Temperature Casing with hatches. You need energy input, item input and item output.

You can use the space inside the ring for other blocks.

## Sizes

Each recipe requires a certain speed. A larger ring reaches a higher speed.

| Size | Top speed | Collisions at a time | Energy for darmstadtium |
|---|---|---|---|
| 15×3×15 | 0.<Number of="floor(1000 * particle_collider.topBeam[0] / (particle_collider.topBeam[0] + 1) + 0.5)" /> c | 1 | <Number of="energy_tiers.energyPerTick[4] * particle_collider.topBeam[0] / 2" unit="FE/t" /> |
| 23×3×23 | 0.<Number of="floor(1000 * particle_collider.topBeam[1] / (particle_collider.topBeam[1] + 1) + 0.5)" /> c | 4 | <Number of="energy_tiers.energyPerTick[4] * 4 * particle_collider.topBeam[1] / 2" unit="FE/t" /> |
| 31×3×31 | 0.<Number of="floor(1000 * particle_collider.topBeam[2] / (particle_collider.topBeam[2] + 1) + 0.5)" /> c | 9 | <Number of="energy_tiers.energyPerTick[4] * 9 * particle_collider.topBeam[2] / 2" unit="FE/t" /> |

If the ring is faster than the recipe requires, the collision takes less time. The energy per collision stays the same.

## Recipes

<Recipes type="colliding" />

Darmstadtium and gold work in every ring. Echo Shards require at least the middle size. Nether Stars require the
largest size.

## Warm-up

The particles need <Number of="particle_collider.climbTicks" unit="ticks" /> to reach top speed. They slow down quickly
if there is not enough energy. The batch then waits, and no items are lost. Use energy storage such as a
[Flux Vault](../storage/flux-vault.md) to keep the supply steady.

## Troubleshooting

<Status ids="not_formed, no_power, no_energy_hatch, ring_too_small, too_little, no_item_input_hatch, no_item_output_hatch, no_room" />

## Crafting

<Row>
<RecipeFor id="particle_collider" />
<RecipeFor id="beam_magnet" />
</Row>

<Row>
<RecipeFor id="beam_tube" />
<RecipeFor id="detector" />
</Row>
