---
navigation:
  title: Moving Items Between Chests
  parent: tutorials/index.md
  icon: minecraft:chest
  position: 10
---

# Moving Items Between Chests

This setup moves items from one chest to another without pipes.

You need:

- a <ItemLink id="logic_pad" /> for each chest
- an <ItemLink id="energy_injector" /> with power
- a <ItemLink id="linking_tool" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:chest" x="4" p:facing="north" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <Block id="minecraft:chest" x="0" p:facing="north" />
  <Pad x="0" z="-1" side="south" receives="1" />
  <Block id="actualgenerators:energy_injector" x="2" z="2" p:facing="north" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    This pad takes items out of the first chest.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 -0.2" max="1 1 0" color="#dddddd">
    This pad puts the items into the second chest.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Sneak and right-click to place a pad on each chest.
2. Create a network with the Linking Tool. Then use the tool on the other pad and on the Energy Injector.
3. Open the pad on the first chest. In the **Items** tab, turn on **Out** and set its redstone mode to **Always**.
4. Open the pad on the second chest and turn on **In**.

## Moving Only Certain Items

Put a <ItemLink id="filter" /> into the pad on the first chest. The pad then moves only the items you
[allow](../logic-pads/filters.md).

## Several Target Chests

Place more pads with **In** turned on. The nearest chest is filled first. To divide the items between all chests, click
**To** on the **Out** card until it shows **Turns**.

## Two Separate Routes

Use a second [channel](../logic-pads/channels.md) to connect two other chests on the same network. Select the channel
in the row of colors before you turn on **Out** and **In**. Items never leave their channel.

## Troubleshooting

| You see | Solution |
|---|---|
| **Out** shows "waits" | Set its redstone mode to **Always**. |
| Nothing moves | Check that both pads use the same channel and that the Energy Injector has energy. |
| The items move too slowly | Put a [Tier Upgrade](../logic-pads/upgrades.md) into the pad on the first chest. |

## See also

- [A Stocked Chest](stocked-chest.md)
- [Sorting a Storage Room](sorting.md)
