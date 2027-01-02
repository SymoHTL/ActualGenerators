---
navigation:
  title: Channels
  parent: logic-pads/index.md
  position: 30
---

# Channels

A channel connects the pads that belong together. A pad only sends to pads that use the same channel. Each network
has 16 channels.

In this example, ore and coal go to different sides of the same furnace. Each uses its own channel.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:furnace" x="1" z="1" p:lit="true" />
  <Pad x="1" y="1" z="1" side="down" receives="1" />
  <Pad x="0" z="1" side="east" receives="2" />
  <Block id="minecraft:barrel" x="4" z="1" p:facing="up" />
  <Pad x="4" z="0" side="south" sends="1" />
  <Block id="minecraft:barrel" x="5" z="1" p:facing="up" />
  <Pad x="5" z="0" side="south" sends="2" />
  <BoxAnnotation min="4 0 0.8" max="5 1 1" color="#dddddd">
    Sends ore on channel 1.
  </BoxAnnotation>
  <BoxAnnotation min="5 0 0.8" max="6 1 1" color="#dddddd">
    Sends coal on channel 2.
  </BoxAnnotation>
  <BoxAnnotation min="1 1 1" max="2 1.2 2" color="#dddddd">
    Receives the ore on channel 1 and puts it into the top of the furnace.
  </BoxAnnotation>
  <BoxAnnotation min="0.8 0 1" max="1 1 2" color="#dddddd">
    Receives the coal on channel 2 and puts it into the fuel slot.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

With only one channel, coal would also end up in the slot for the ore.

Also use two channels if one pad takes things out of a machine and another pad fills it. On the same channel, the
machine gets its own products back.

## Choosing a Channel

![The window of a pad](../pictures/pad-window.png)

The row of 16 numbers at the top of a pad's window shows the channels. Click one to open it. To name a channel, click
the box at the end of the row.

The tabs below show what the channel can carry: **Items**, **Fluids**, **Energy** and **Redstone**. With Mekanism,
there is also a **Chemicals** tab.

One channel can carry all of them at the same time. Every tab has its own settings on every channel. When you set up a
pad, check that the right channel and the right tab are open.

## See also

- [In, Out and Push](in-out-push.md)
- [Filters](filters.md)
