---
navigation:
  title: One Setup for Many Machines
  parent: tutorials/index.md
  icon: actualgenerators:config_card
  position: 60
---

# One Setup for Many Machines

A Config Card copies a Logic Pad and places the same pad on many machines at once.

You need:

- a <ItemLink id="config_card" />
- a <ItemLink id="logic_pad" /> for each machine, in your inventory
- a <ItemLink id="filter" /> and a Tier Upgrade for each pad, if the first pad has them

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:furnace" x="0" y="0" z="0" />
  <Block id="minecraft:furnace" x="1" y="0" z="0" />
  <Block id="minecraft:furnace" x="2" y="0" z="0" />
  <Block id="minecraft:furnace" x="3" y="0" z="0" />
  <Block id="minecraft:furnace" x="0" y="0" z="2" />
  <Block id="minecraft:furnace" x="1" y="0" z="2" />
  <Block id="minecraft:furnace" x="2" y="0" z="2" />
  <Block id="minecraft:furnace" x="3" y="0" z="2" />
  <Pad x="3" y="1" z="0" side="down" receives="1" />
  <DiamondAnnotation pos="3.5 1.5 0.5" color="#00e000">
    The first machine and the pad you copied.
  </DiamondAnnotation>
  <DiamondAnnotation pos="0.5 1.5 2.5" color="#00e000">
    The last machine at the opposite corner.
  </DiamondAnnotation>
  <BoxAnnotation min="0 0 0" max="4 1 3" color="#dddddd">
    Every furnace in this area gets the same pad.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Set up the pad on the first machine. Choose its network, channel and all other settings.
2. Sneak and right-click this pad with the Config Card to copy it.
3. Right-click the first machine with the card. Click the machine, not the pad.
4. Right-click the last machine at the opposite corner. A window opens.
5. Check that the window shows the right machine and the right side. Then click **Place**.

![The window of the Config Card after selecting two corners](../pictures/pad-area.png)

The area can include several rows and floors.

## Copying to a Single Pad

Right-click another pad with the card and choose **This pad**.

## Changing All Pads Later

Give the first pad a [label](../logic-pads/labels.md) before you copy it. Pads with the same label share their settings,
so you only need to change one of them.

## Troubleshooting

| You see | Solution |
|---|---|
| "pads would be out of reach" | Put a [Link Range Upgrade](../logic-pads/networks.md) into your Energy Injector. |
| "Enough for 5 of 8 pads" | You need more Logic Pads in your inventory. |
| "This card holds a machine setup" | Sneak and right-click the pad, not the machine behind it. |

Right-click the air with the card to clear the corners.

## See also

- [Copying and Sharing Setups](../logic-pads/sharing-setups.md)
- [Supplying Several Furnaces](supplying-furnaces.md)
