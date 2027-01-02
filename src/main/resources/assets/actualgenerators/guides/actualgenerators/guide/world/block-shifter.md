---
navigation:
  title: Block Shifter
  parent: world/index.md
  icon: actualgenerators:block_shifter
  position: 10
item_ids:
  - actualgenerators:block_shifter
---

# Block Shifter

The Block Shifter breaks, places or replaces blocks in its [area](index.md). It can also use
[tools and enchanted books](block-shifter-tools.md) and [collect fluids](block-shifter-fluids.md).

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:block_shifter" x="0" y="0" z="1" p:facing="north" />
  <BoxAnnotation min="0 0 0" max="1 1 1" color="#dddddd">
    The default area is the block in front.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="block_shifter">
  <Fact label="Default area" text="1×1×1 in front" />
  <Fact label="Time per block" of="block_shifter.baseTicks" unit="ticks" />
  <Fact label="Energy use" of="energy_tiers.energyPerTick[0]" unit="FE/t" />
  <Fact label="Energy buffer" of="block_shifter.capacity" unit="FE" />
  <Fact label="Transfer" of="block_shifter.transferRate" unit="FE/t" />
  <Fact label="Each tank" of="block_shifter.tank / 1000" unit="buckets" />
</Facts>
</Row>

## Modes

Click the mode button to change the mode.

- **Break** removes blocks, starting at the top.
- **Place** puts blocks from the input slots into empty spots, starting at the bottom.
- **Swap** replaces blocks with the blocks from the input slots.

Without a tool, the Block Shifter has the mining level of a netherite pickaxe. It does not break chests, machines,
spawners and similar blocks.

By default, blocks to place go in at the top, and broken blocks come out at the bottom.

## Working Speed

The first block of each type takes <Number of="block_shifter.learnMultiplier" /> times as long. After that, all
blocks of this type take the normal time, even after you pick up the machine and place it again.

## Filters

Put a [Filter](index.md) into the first Filter slot to choose which blocks it breaks (**In**) and places (**Out**). In
Swap mode, turn off **Out** for the old block and **In** for the new one.

Put a Filter into the second slot to choose which drops it keeps. **Drops that this Filter does not allow are
destroyed.** Experience is always kept.

## Troubleshooting

<Status ids="no_power, no_input, nothing_to_break, no_free_spot, no_room, filter_leaves_nothing, tool_worn, claimed" />

## Crafting

<RecipeFor id="block_shifter" />

## See also

- [Block Shifter: Tools](block-shifter-tools.md)
- [Block Shifter: Fluids](block-shifter-fluids.md)
- [World Machines](index.md)
- [Sides](../machines/sides.md)
