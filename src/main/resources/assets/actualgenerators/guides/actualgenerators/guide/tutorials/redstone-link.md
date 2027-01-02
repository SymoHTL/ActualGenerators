---
navigation:
  title: A Wireless Lever
  parent: tutorials/index.md
  icon: minecraft:lever
  position: 70
---

# A Wireless Lever

This setup sends a redstone signal to another place without redstone dust. You do not need an Energy
Injector for it.

You need:

- 2 <ItemLink id="logic_pad" />
- a <ItemLink id="linking_tool" />
- a lever

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:stone_bricks" x="5" z="1" />
  <Block id="minecraft:stone_bricks" x="4" z="1" />
  <Block id="minecraft:lever" x="5" z="0" p:face="wall" p:facing="north" p:powered="true" />
  <Pad x="4" z="0" side="south" sends="1" />
  <Block id="minecraft:redstone_lamp" x="0" z="1" p:lit="true" />
  <Pad x="0" z="0" side="south" receives="1" />
  <BoxAnnotation min="4 0 0.5" max="6 1 1" color="#dddddd">
    The lever is next to this pad. The pad sends its signal.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0.8" max="1 1 1" color="#dddddd">
    This pad powers the lamp.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Place a pad on a wall and a lever directly beside the pad.
2. Place the second pad on the lamp, door or machine you want to control.
3. Create a [network](../logic-pads/networks.md) with the Linking Tool and add both pads to it.
4. Open the first pad. In the **Redstone** tab, turn on **Out**. It is already set to **Signal**.
5. Open the second pad. In the **Redstone** tab, turn on **In**.

The lever now controls the lamp. Buttons, pressure plates and redstone dust work too.

## Turning Off a Group of Machines

1. Place a pad on each machine and turn on **In** in the **Redstone** tab.
2. Open each machine and click the redstone button until it shows **Needs a signal**.

The lever now turns all of these machines on and off.

## Troubleshooting

| You see | Solution |
|---|---|
| Nothing happens | Check that the lever is directly beside the pad and that both pads use the same channel. |
| The lamp is always on | Another pad on the same channel sends a signal. Use a different channel. |

## See also

- [Redstone](../logic-pads/redstone.md)
- [Redstone modes of machines](../machines/redstone.md)
