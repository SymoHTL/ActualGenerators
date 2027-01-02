---
navigation:
  title: World Machines
  icon: actualgenerators:block_shifter
  position: 70
---

# World Machines

World machines work in an area of the world around them.

| Machine | What it does |
|---|---|
| <ItemLink id="block_shifter" /> | Breaks, places or replaces blocks and collects fluids |
| <ItemLink id="pump" /> | Collects water, lava and other fluids |
| <ItemLink id="harvester" /> | Harvests crops and trees and replants them |
| <ItemLink id="arc_pylon" /> | Kills mobs and collects their drops and experience |

## Setting the Area

Open the **Area** tab on the right side of the window.

![The Area tab of a Block Shifter](../pictures/area-tab.png)

- **Size** sets the length of the area in each direction.
- **Offset** moves the area.
- The eye shows the outline of the area in the world.

Click an arrow to change a value by 1 block. Right-click or Shift-click it to change the value by 4 blocks.

## Tier Upgrades

A Tier Upgrade increases the maximum size, the maximum offset and the batch size. The batch size is the number of blocks, plants or arcs the machine handles at once.

| Tier | Maximum size | Batch size |
|---|---|---|
| None | <Number of="world_machines.areaEdgePerTier[0]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[0]" /> |
| Iron | <Number of="world_machines.areaEdgePerTier[1]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[1]" /> |
| Gold | <Number of="world_machines.areaEdgePerTier[2]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[2]" /> |
| Diamond | <Number of="world_machines.areaEdgePerTier[3]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[3]" /> |
| Netherite | <Number of="world_machines.areaEdgePerTier[4]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[4]" /> |
| Ultimate | <Number of="world_machines.areaEdgePerTier[5]" unit="blocks" /> | ×<Number of="world_machines.atOncePerTier[5]" /> |

Tier Upgrades do not change the time per batch. Speed and Overclock Upgrades shorten it. A larger batch uses more
energy per tick.

## Filter

Put a <ItemLink id="filter" /> into the **Filter** slot to choose what a world machine works on. Without a Filter, it
works on everything. Right-click the Filter in the slot to change it.

| Machine | What to add to the Filter |
|---|---|
| Block Shifter | Blocks to break (**In**) and to place (**Out**), and fluids to collect |
| Pump | The fluid, or a bucket of it |
| Harvester | The plant, its seed or its drops. For a tree, its log or sapling |
| Arc Pylon | The mob, from the list behind the **Mob** button |

The second Filter slot of the Block Shifter, Harvester and Arc Pylon controls which drops they keep. **They destroy all
other drops.**

Sneak and right-click a block or a mob with a Filter in your hand to add it to the list. The
[Photovore](../generators/photovore.md) and the [Impact Dynamo](../generators/impact-dynamo.md) have a Filter slot too.

## Output

World machines store what they collect in their own slots or tank. Turn on **Auto-output** to move it into chests,
tanks or pipes next to the machine.

## Claims

A world machine has the same permissions as the player who placed it. In another player's claim, it stops and
shows "Area is claimed".

## Troubleshooting

<Status ids="looking, nothing_to_break, no_power" />

## See also

- [Filters](../logic-pads/filters.md)
- [Tiers](../upgrades/tiers.md)
- [An Automatic Farm](../tutorials/crop-farm.md)
- [A Mob Farm](../tutorials/mob-farm.md)
