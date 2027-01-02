---
navigation:
  title: Redstone
  parent: logic-pads/index.md
  position: 80
---

# Redstone

A redstone signal can turn a pad on or off. Pads can also send redstone signals over the network.

## Redstone Modes

**In**, **Out** and **Push** each have a button for the redstone mode.

| Mode | Effect |
|---|---|
| **Always** | Ignores redstone. This is the default for **In** and **Push**. |
| **With signal** | Works only with a redstone signal. This is the default for **Out**. |
| **No signal** | Works only without a redstone signal. |

The signal must reach the pad, not the block behind it.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="1" z="1" p:facing="up" />
  <Pad x="1" z="0" side="south" sends="1" />
  <Block id="minecraft:stone_bricks" x="0" z="1" />
  <Block id="minecraft:lever" x="0" z="0" p:face="wall" p:facing="north" p:powered="true" />
  <BoxAnnotation min="0 0 0.4" max="1 1 1" color="#dddddd">
    The lever is next to the pad, so the pad has a signal.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Sending a Redstone Signal

Open the **Redstone** tab on both pads and choose the same channel. Turn on **Out** on the pad that reads the signal
and **In** on the pad that emits it. The receiving pad powers its block like a lever. This costs no FE and works
without an Energy Injector.

**Out** can read three things:

| Button | Signal strength |
|---|---|
| **Signal** | The redstone signal at the pad, such as from a lever |
| **Comparator** | What a comparator would read from the block, such as how full a chest is |
| **Stock** | How many items the block contains. At the number set as **Full**, the strength is 15. |

For **Stock**, put a [Filter](filters.md) into the tab to count only certain items.

If several pads send on the same channel, the strongest signal counts.

## See also

- [A Wireless Lever](../tutorials/redstone-link.md)
- [In, Out and Push](in-out-push.md)
