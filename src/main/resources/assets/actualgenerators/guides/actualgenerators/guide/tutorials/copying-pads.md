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
- a <ItemLink id="logic_pad" /> for each machine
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
4. Look at the last machine at the opposite corner. The size of the area appears above your hotbar.
5. Right-click this machine. A window opens.
6. Check the machine and the side in the window. Then click **Place**.

![The window of the Config Card after selecting two corners](../pictures/pad-area.png)

The area can include several rows and floors, up to <Number of="logic_pads.areaBlocks" unit="blocks" />. One click
places or removes up to <Number of="logic_pads.areaPads" unit="pads" />.

The window shows how many pads, Filters and upgrades you need and how many you have. They come from your inventory first.
The rest comes from the ME or RS system [your card is linked to](../tools/config-card.md), or from the one your network
is connected to.

## Removing the Pads Again

Select the same area and click **Take Off**. This removes all pads on the network of the card. Pads of other networks
stay. You get the pads and their contents back.

## Changing All Pads Later

Give the first pad a [label](../logic-pads/labels.md) before you copy it. Pads with the same label share their settings,
so you only need to change one.

## Troubleshooting

| You see | Solution |
|---|---|
| "20 Logic Pads and 4 Filters missing" | Get these items. |
| "Enough for 5 of 8 pads" | Get the missing items, or click **Place** to place 5 pads now. |
| "3 pads would be out of reach" | Put a [Link Range Upgrade](../logic-pads/networks.md) into your Energy Injector. |
| "You may not build at 2 of them" | These places are in someone else's claim. Ask the owner for permission. |
| "Too big" | Select a smaller area. |
| "The card's network is gone" | Copy a pad that is on a network. |
| "This card holds a machine setup" | Sneak and right-click the pad, not the machine behind it. |

Right-click the air with the card to clear the corners.

## See also

- [Copying and Sharing Setups](../logic-pads/sharing-setups.md)
- [A Wall of Machines](machine-wall.md)
- [Supplying Several Furnaces](supplying-furnaces.md)
