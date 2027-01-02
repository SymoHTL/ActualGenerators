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
---

# Particle Collider

The Particle Collider makes <ItemLink id="darmstadtium_ingot" /> from lead and nickel. It can also turn Blocks of Lead into Blocks of Gold
and duplicate Echo Shards and Nether Stars. The largest ring makes <ItemLink id="quark_glue" /> and can open a black hole.

<Multiblock id="particle_collider">
  <BlockAnnotationTemplate id="actualgenerators:particle_collider">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:extreme_temperature_casing">
    Hatches and a Collision Timer can replace this block.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:beam_tube">
    The particles fly through this tube.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:beam_magnet">
    The magnets around the tube keep the particles on their path.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:detector">
    The particles collide here.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller, set the size and build the ring as shown in [Building Multiblocks](building.md).
2. Replace some of the Extreme Temperature Casing with hatches. You need energy input, item input and item output.
3. Open the window and set the [speed](collision-speed.md) of your recipe.

You can use the space inside the ring for other blocks.

## Sizes

| Size | Highest speed | Collisions at a time |
|---|---|---|
| 15×3×15 | <Number of="speed(particle_collider.topBeam[0])" unit="c" /> (<Number of="particle_collider.topBeam[0]" unit="TeV" />) | 1 |
| 23×3×23 | <Number of="speed(particle_collider.topBeam[1])" unit="c" /> (<Number of="particle_collider.topBeam[1]" unit="TeV" />) | 4 |
| 31×3×31 | <Number of="speed(particle_collider.fullSpeed)" unit="c" /> (<Number of="particle_collider.fullSpeed" unit="TeV" />) | 9 |

One c is the speed of light. A recipe takes the same time and the same energy per collision in every ring.

## Recipes

<Recipes type="colliding" />

## Collision

The ring speeds up one particle during the whole batch, and the gauge in the window fills. When the gauge is full, the
second particle enters the ring and they collide. It takes 6,000 ticks to reach <Number of="speed(particle_collider.fullSpeed)" unit="c" />.

The light in the tube shows the speed. Turn on the game's **Hide Lightning Flashes** option to slow it down.

The particle slows down quickly if there is not enough energy. The batch then waits, and no items are lost. When the
energy is back, the particle reaches its old speed within 40 ticks. Use energy storage such as a
[Flux Vault](../storage/flux-vault.md) to keep the supply steady.

## Real Colliders

The Large Hadron Collider speeds up its particles for about 20 minutes before they collide. In tiny amounts, its lead
turns into gold.

Darmstadtium was first made in 1994, when nickel hit lead at a tenth of the speed of light.

The copies of items are energy that turns into matter on a very heavy target.

## Troubleshooting

<Status ids="not_formed, no_power, no_energy_hatch, too_slow, too_fast, ring_too_small, no_black_hole, ingredient_missing, too_little, no_item_input_hatch, no_item_output_hatch, no_room" />

## Crafting

<Row>
<RecipeFor id="particle_collider" />
<RecipeFor id="beam_magnet" />
</Row>

<Row>
<RecipeFor id="beam_tube" />
<RecipeFor id="detector" />
</Row>

## See also

- [Collision Speed](collision-speed.md): the slider, the Collision Timer, Quark Glue and black holes
