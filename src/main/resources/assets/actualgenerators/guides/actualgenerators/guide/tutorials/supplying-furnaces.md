---
navigation:
  title: Supplying Several Furnaces
  parent: tutorials/index.md
  icon: minecraft:furnace
  position: 20
---

# Supplying Several Furnaces

This setup sends ore from one barrel to several furnaces.

You need:

- a <ItemLink id="logic_pad" /> for the barrel and one for each furnace
- an <ItemLink id="energy_injector" /> with power
- a <ItemLink id="linking_tool" />
- a <ItemLink id="config_card" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="4" p:facing="up" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <Block id="minecraft:furnace" x="0" z="1" p:lit="true" />
  <Block id="minecraft:furnace" x="1" z="1" p:lit="true" />
  <Block id="minecraft:furnace" x="2" z="1" p:lit="true" />
  <Pad x="0" y="1" z="1" side="down" receives="1" />
  <Pad x="1" y="1" z="1" side="down" receives="1" />
  <Pad x="2" y="1" z="1" side="down" receives="1" />
  <Block id="actualgenerators:energy_injector" x="3" z="3" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    This pad takes items from the barrel and sends them to the network.
  </BoxAnnotation>
  <BoxAnnotation min="0 1 1" max="3 1.2 2" color="#dddddd">
    These pads put items into the furnaces from above, which is the input side of a furnace.
  </BoxAnnotation>
  <BoxAnnotation min="3 0 3" max="4 1 4" color="#dddddd">
    The Energy Injector supplies the energy for the transfer.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Sneak and right-click to place a pad on the barrel and one on **top** of each furnace. Put fuel into the furnaces.
2. Create a [network](../logic-pads/networks.md) with the Linking Tool. Then use the tool on each pad and on the Energy Injector.
3. Open the pad on the barrel. In the **Items** tab, turn on **Out** and set its redstone mode to **Always**.
4. Open the pad on a furnace and turn on **In** in the same tab.
5. Copy the settings of that pad to the other furnaces with a <ItemLink id="config_card" />.

![The Out card of the pad on the barrel](../pictures/pad-out.png)

## Troubleshooting

| You see | Solution |
|---|---|
| **Out** shows "waits" | The pad is waiting for a redstone signal. Set its redstone mode to **Always**. |
| "No network" | Use the Linking Tool on the pad to add it to your network. |
| Nothing arrives in the furnaces | Check that the pads are on top of the furnaces and use the same channel. |

## See also

- [Channels](../logic-pads/channels.md)
- [Filters](../logic-pads/filters.md)
- [One Setup for Many Machines](copying-pads.md)
