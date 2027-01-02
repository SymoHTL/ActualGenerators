---
navigation:
  title: Redstone Modes
  parent: machines/index.md
  icon: minecraft:lever
  position: 20
---

# Redstone Modes

You can turn a machine on and off with a redstone signal. Open the machine and click the button with the lever to
change the mode. Left-click switches to the next mode, right-click goes back.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:stone" x="0" y="0" z="0" />
  <Block id="minecraft:stone" x="1" y="0" z="0" />
  <Block id="minecraft:lever" x="0" y="1" z="0" p:face="floor" p:facing="north" p:powered="true" />
  <Block id="actualgenerators:resonance_crusher" x="1" y="1" z="0" p:facing="north" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

| Mode | The machine works |
|---|---|
| Ignored | always |
| Needs a signal | only while it receives a redstone signal |
| Needs no signal | only while it receives **no** redstone signal |

## When a Machine Is Off

The machine uses no energy and no items, and it produces nothing. The window shows the reason:

<Status ids="redstone.with_signal, redstone.without_signal" />

Auto-input, Auto-output, hoppers and pipes still move items, fluids and energy.

## Multiblocks

Give the signal to the controller. You can also add a Redstone Hatch and set it to **Control**. See
[Hatches](../multiblocks/hatches.md).

## Blocks without a Redstone Mode

Storage blocks, such as the Surge Bank and the Depot, and the Energy Injector have no redstone mode. Logic Pads have
[their own redstone modes](../logic-pads/redstone.md).
