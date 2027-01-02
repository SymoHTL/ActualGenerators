---
navigation:
  title: In, Out and Push
  parent: logic-pads/index.md
  position: 40
---

# In, Out and Push

**In**, **Out** and **Push** set what a pad does on a channel. Click the top of a card in the pad's window to turn it
on or off.

| Card | Effect |
|---|---|
| **In** | The pad receives from the channel and fills its block. |
| **Out** | The pad takes things out of its block and sends them. |
| **Push** | The pad sends what its block pushes into it. |

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="1" z="0" p:facing="up" />
  <Pad x="0" z="0" side="east" sends="1" />
  <Block id="minecraft:hopper" x="1" z="2" p:facing="west" />
  <Pad x="0" z="2" side="east" sends="1" />
  <Block id="minecraft:barrel" x="4" z="1" p:facing="up" />
  <Pad x="4" z="0" side="south" receives="1" />
  <BoxAnnotation min="0.8 0 0" max="1 1 1" color="#dddddd">
    **Out**: A barrel never moves its items by itself, so the pad takes them out.
  </BoxAnnotation>
  <BoxAnnotation min="0.8 0 2" max="1 1 3" color="#dddddd">
    **Push**: The hopper pushes its items into the pad.
  </BoxAnnotation>
  <BoxAnnotation min="4 0 0.8" max="5 1 1" color="#dddddd">
    **In**: This pad receives the items from both.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## When to Use Push

Use **Push** for blocks that output by themselves, such as hoppers, AE2 Pattern Providers and machines with
auto-output. Leave **Out** off on these pads.

Push costs no FE and has no Amount or Delay. If no receiver has room, the things stay in the block.

## Troubleshooting

The top of each card shows how much it moves per tick. If something stops it, you see one of these words.

| You see | Solution |
|---|---|
| **waits** | The redstone mode stops this card. Set it to **Always**. |
| **paused** | Click the Pause tab at the right edge of the window. |
| **too far** | The pad is out of reach. Extend the [reach](networks.md) of the network. |
| **no network** | Add the pad to a network with the <ItemLink id="linking_tool" />. |

## See also

- [Redstone](redstone.md)
- [AE2: Autocrafting with Many Machines](../tutorials/ae2-patterns.md)
