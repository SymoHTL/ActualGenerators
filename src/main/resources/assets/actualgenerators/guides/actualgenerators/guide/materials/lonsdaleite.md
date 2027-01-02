---
navigation:
  title: Lonsdaleite
  parent: materials/index.md
  icon: actualgenerators:lonsdaleite
  position: 35
item_ids:
  - actualgenerators:compressed_diamond
  - actualgenerators:double_compressed_diamond
  - actualgenerators:triple_compressed_diamond
  - actualgenerators:lonsdaleite
  - actualgenerators:lonsdaleite_nugget
  - actualgenerators:lonsdaleite_block
item_sections:
  compressed-diamonds: [compressed_diamond, double_compressed_diamond, triple_compressed_diamond]
  uses: [lonsdaleite_block, lonsdaleite_nugget]
---

# Lonsdaleite

Lonsdaleite is a gem for the end of the game. It is made from a very large number of diamonds.

<ItemGrid>
  <ItemIcon id="compressed_diamond" />
  <ItemIcon id="double_compressed_diamond" />
  <ItemIcon id="triple_compressed_diamond" />
  <ItemIcon id="lonsdaleite" />
  <ItemIcon id="lonsdaleite_block" />
</ItemGrid>

Lonsdaleite is real. It is diamond with its layers stacked in a hexagon, and it was first found in a meteorite. It forms
when a meteorite with graphite in it hits the ground.

## <a name="compressed-diamonds" />Compressed Diamonds

Craft nine blocks together for each step. You can craft each block back into nine of the step before.

| Block | Made from | Diamonds in it |
|---|---|---|
| <ItemLink id="compressed_diamond" /> | 9 Blocks of Diamond | 81 |
| <ItemLink id="double_compressed_diamond" /> | 9 Compressed Diamonds | 729 |
| <ItemLink id="triple_compressed_diamond" /> | 9 Double Compressed Diamonds | 6,561 |

The compressed blocks of AllTheCompressed, Compressed Blocks and Compressium work as well.

## Growing Lonsdaleite

The [Growth Chamber](../multiblocks/growth-chamber.md) grows 1 Lonsdaleite from these ingredients:

- 1 Triple Compressed Diamond
- 16 Nether Stars
- 64 Echo Shards
- 64 buckets of [Corium](fluids.md)

The [Particle Collider](../multiblocks/particle-collider.md) duplicates Nether Stars and Echo Shards.

You can grow Lonsdaleite in a Growth Chamber of any size. The Corium must fit into the fluid hatches, so use a
<ItemLink id="gold_fluid_input_hatch" /> or a better one.

## <a name="uses" />Uses

Nine Lonsdaleite make a <ItemLink id="lonsdaleite_block" />. The [Particle Collider](../multiblocks/particle-collider.md) requires one to
open a black hole. The block also works as the base of a beacon.

One Lonsdaleite makes nine <ItemLink id="lonsdaleite_nugget" />s for <ItemLink id="compound_pebble" />s.

<Row>
<RecipeFor id="compressed_diamond" />
<RecipeFor id="lonsdaleite_block" />
</Row>

## See also

- [Growth Chamber](../multiblocks/growth-chamber.md)
- [Particle Collider](../multiblocks/particle-collider.md)
