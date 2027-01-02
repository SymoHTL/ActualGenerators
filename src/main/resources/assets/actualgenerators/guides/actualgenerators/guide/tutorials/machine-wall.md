---
navigation:
  title: A Wall of Machines
  parent: tutorials/index.md
  icon: actualgenerators:corrosion_cell
  position: 65
---

# A Wall of Machines

A Config Card copies the settings and upgrades of one machine to a whole wall of machines.

You need:

- a <ItemLink id="config_card" />
- one machine with the settings and upgrades you want
- the same upgrades for each of the other machines

<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:corrosion_cell" x="0" y="0" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="1" y="0" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="2" y="0" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="0" y="1" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="1" y="1" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="2" y="1" z="0" p:facing="north" />
  <Block id="actualgenerators:corrosion_cell" x="5" y="0" z="0" p:facing="north" />
  <DiamondAnnotation pos="5.5 1.5 0.5" color="#00e000">
    The machine you copied.
  </DiamondAnnotation>
  <BoxAnnotation min="0 0 0" max="3 2 1" color="#dddddd">
    These machines touch each other. One click sets up all of them.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Set up the first machine. Choose its sides and redstone mode and insert its upgrades.
2. Sneak and right-click this machine with the Config Card to copy it.
3. Place the other machines next to each other.
4. Right-click one of them with the card. A window opens.
5. Click **All connected**, then **Set Up**.

![The window of the Config Card on a wall of six machines](../pictures/machine-card.png)

The machines must be of the same type and touch each other side to side. Diagonal machines do not count. One click
sets up at most <Number of="logic_pads.cardMachines" unit="machines" />.

## The Window

- **Copies:** Click a symbol if you do not want to copy this part. The card remembers your choice.
- **Upgrades:** The window shows how many you need and how many you have. They come from your inventory first, then from
  a [linked storage system](../tools/config-card.md).
- **You get back:** Upgrades that were in the machines before.

If you do not have enough upgrades, all machines still get the settings. The machine you clicked gets its upgrades
first, then the machines closest to it.

A world machine without its Filter does not get the area and the mode, so that it does not start without the Filter.

## Troubleshooting

| You see in red | Solution |
|---|---|
| "Not enough items for 3 machines" | Get the upgrades in the line below it, or continue without them. |
| "You may not build at 2 of them" | These machines are in someone else's claim. Ask the owner for permission. |
| "2 on others' networks" | These Energy Injectors belong to a network you cannot use. |
| "You may not use the card's network" | The owner of the network must [give you access](../logic-pads/networks.md). |
| "ME system: out of range" | Move closer to a Wireless Access Point. |

## See also

- [Config Card](../tools/config-card.md)
- [One Setup for Many Machines](copying-pads.md)
