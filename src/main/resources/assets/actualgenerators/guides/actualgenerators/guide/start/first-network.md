---
navigation:
  title: Your First Network
  parent: start/index.md
  icon: actualgenerators:logic_pad
  position: 30
---

# Your First Network

Logic Pads move items, fluids and energy between blocks without pipes. This page connects two chests.

You need:

- 2 <ItemLink id="logic_pad" />
- an <ItemLink id="energy_injector" />, which supplies the energy for the transfer
- a <ItemLink id="linking_tool" />, which adds pads to a network
- a generator with energy

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:chest" x="4" p:facing="north" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <Block id="minecraft:chest" x="0" p:facing="north" />
  <Pad x="0" z="-1" side="south" receives="1" />
  <Block id="actualgenerators:energy_injector" x="2" z="2" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="3" z="2" p:facing="north" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    **Out** is on. This pad takes items out of the chest.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 -0.2" max="1 1 0" color="#dddddd">
    **In** is on. This pad puts the items into the chest.
  </BoxAnnotation>
  <BlockAnnotationTemplate id="actualgenerators:energy_injector">
    Takes energy from the generator beside it.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Sneak and right-click each chest with a Logic Pad to place a pad on it.
2. Place the Energy Injector directly beside your generator.
3. Right-click the first pad with the Linking Tool. Type a name and click **Create**.
4. Right-click the second pad with the tool and press Enter. Do the same with the Energy Injector.
5. Right-click the pad on the first chest. In the **Items** tab, turn on **Out** and set its redstone mode to
   **Always**.
6. Right-click the pad on the second chest and turn on **In**.

![A pad's window with the Items tab and the Out card](../pictures/pad-out.png)

The items now move from the first chest to the second.

Pads work up to <Number of="logic_pads.baseRange" unit="blocks" /> from the center of their network.
[Upgrades](../logic-pads/networks.md) extend this reach.

## Troubleshooting

| You see | Solution |
|---|---|
| **Out** shows "waits" | Set the redstone mode of **Out** to **Always**. |
| "no network" | Right-click the pad with the Linking Tool. |
| "too far" | Move the pads closer together. |
| The pads look correct, but nothing moves | Check that the Energy Injector has energy. |

## See also

- [Supplying Several Furnaces](../tutorials/supplying-furnaces.md)
- [Logic Pads](../logic-pads/index.md)
