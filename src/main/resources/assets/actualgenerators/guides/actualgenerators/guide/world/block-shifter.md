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

The Block Shifter breaks, places or replaces blocks in its [area](index.md).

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

## Silk Touch and Fortune

Put an enchanted book with Silk Touch or Fortune into the book slot. The enchantment applies to every block the
machine breaks. Each book lasts for <Number of="block_shifter.blocksOfABook" unit="blocks" />. With an
<ItemLink id="ultimate_tier_upgrade" />, it lasts forever.

## Tools

Put a tool into the tool slot to break blocks with it. All of its enchantments and special effects apply.

- The tool wears as in your hand. The machine stops before it breaks.
- Blocks that need another tool are broken without it.
- A tool that runs on FE, such as the [Tuning Drill](../tools/tuning-drill.md), charges from the machine.

If the tool and the book have the same enchantment, the higher level applies.

## Filter

A [Filter](index.md) controls which blocks it breaks (**In**) and places (**Out**). In Swap mode, turn off **Out**
for the old block and **In** for the new one.

## Troubleshooting

<Status ids="no_power, no_input, nothing_to_break, no_free_spot, no_room, filter_leaves_nothing, tool_worn, claimed" />

## Crafting

<RecipeFor id="block_shifter" />

## See also

- [World Machines](index.md)
- [Sides](../machines/sides.md)
