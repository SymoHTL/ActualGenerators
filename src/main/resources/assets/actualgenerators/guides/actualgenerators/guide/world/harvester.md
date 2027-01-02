---
navigation:
  title: Harvester
  parent: world/index.md
  icon: actualgenerators:harvester
  position: 30
item_ids:
  - actualgenerators:harvester
---

# Harvester

The Harvester harvests ripe crops and trees in its [area](index.md) and replants them.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:farmland" x="0" z="0" p:moisture="7" />
  <Block id="minecraft:farmland" x="1" z="0" p:moisture="7" />
  <Block id="minecraft:farmland" x="2" z="0" p:moisture="7" />
  <Block id="minecraft:farmland" x="0" z="1" p:moisture="7" />
  <Block id="minecraft:dirt" x="1" z="1" />
  <Block id="minecraft:farmland" x="2" z="1" p:moisture="7" />
  <Block id="minecraft:farmland" x="0" z="2" p:moisture="7" />
  <Block id="minecraft:farmland" x="1" z="2" p:moisture="7" />
  <Block id="minecraft:farmland" x="2" z="2" p:moisture="7" />
  <Block id="minecraft:wheat" x="0" y="1" z="0" p:age="1" />
  <Block id="minecraft:wheat" x="1" y="1" z="0" p:age="1" />
  <Block id="minecraft:wheat" x="2" y="1" z="0" p:age="7" />
  <Block id="minecraft:wheat" x="0" y="1" z="1" p:age="1" />
  <Block id="minecraft:wheat" x="2" y="1" z="1" p:age="7" />
  <Block id="minecraft:wheat" x="0" y="1" z="2" p:age="7" />
  <Block id="minecraft:wheat" x="1" y="1" z="2" p:age="7" />
  <Block id="minecraft:wheat" x="2" y="1" z="2" p:age="7" />
  <Block id="actualgenerators:harvester" x="1" y="1" z="1" p:facing="north" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="harvester">
  <Fact label="Default area" text="5×3×5 around it" />
  <Fact label="Time per plant" of="harvester.baseTicks" unit="ticks" />
  <Fact label="Energy use" of="energy_tiers.energyPerTick[0]" unit="FE/t" />
  <Fact label="Energy buffer" of="harvester.capacity" unit="FE" />
  <Fact label="Transfer" of="harvester.transferRate" unit="FE/t" />
</Facts>
</Row>

Place it at the same height as the crops. By default, the harvest comes out at the bottom.

## Supported Plants

| Plant | What the Harvester does |
|---|---|
| Crops, Nether Wart, Cocoa Beans | Harvests and replants them |
| Sweet Berries, Glow Berries | Picks the berries |
| Melons, Pumpkins | Harvests the fruit and keeps the stem |
| Sugar Cane, Cactus, Bamboo | Keeps the lowest block |
| Trees | Cuts the whole tree and replants the saplings |

For melons and pumpkins, both the stem and the fruit must be in the area.

It does not pick up items that lie on the ground.

## Trees

A tree is cut if its lowest log is in the area. The Harvester removes the leaves too. A tree uses as much energy as one
crop.

**Keep wooden buildings away from the leaves.** The Harvester may also cut logs of the same wood that touch the leaves.

It does not cut huge fungi in the Nether.

## Filters

Put a [Filter](index.md) into the first Filter slot to choose which plants the Harvester harvests. Add the plant, its
seed or one of its drops. For a tree, add its log or sapling. Plants that the Filter does not allow stay where they are.

Put a Filter into the second slot to choose which drops it keeps, such as wheat without the seeds. **Drops that this
Filter does not allow are destroyed.** The Harvester still replants the crops.

## Troubleshooting

<Status ids="nothing_ripe, no_power, no_room, filter_leaves_nothing, claimed" />

## Crafting

<RecipeFor id="harvester" />

## See also

- [An Automatic Farm](../tutorials/crop-farm.md)
- [World Machines](index.md)
