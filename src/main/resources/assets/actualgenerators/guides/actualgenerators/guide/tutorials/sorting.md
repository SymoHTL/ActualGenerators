---
navigation:
  title: Sorting a Storage Room
  parent: tutorials/index.md
  icon: actualgenerators:filter
  position: 50
---

# Sorting a Storage Room

This setup sorts everything you put into one chest. Each item goes to the right storage chest.

You need:

- a <ItemLink id="logic_pad" /> for each chest
- a <ItemLink id="filter" /> for each sorted chest
- an <ItemLink id="energy_injector" /> with power
- a <ItemLink id="linking_tool" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:chest" x="5" p:facing="north" />
  <Pad x="5" z="-1" side="south" sends="1" />
  <Block id="minecraft:barrel" x="2" z="1" p:facing="up" />
  <Pad x="2" z="0" side="south" receives="1" />
  <Block id="minecraft:barrel" x="1" z="1" p:facing="up" />
  <Pad x="1" z="0" side="south" receives="1" />
  <Block id="minecraft:barrel" x="0" z="1" p:facing="up" />
  <Pad x="0" z="0" side="south" receives="1" />
  <BoxAnnotation min="5 0 -0.2" max="6 1 0" color="#dddddd">
    Put all items into this chest.
  </BoxAnnotation>
  <BoxAnnotation min="2 0 0.8" max="3 1 1" color="#dddddd">
    This pad has a Filter with the tag `c:ingots`.
  </BoxAnnotation>
  <BoxAnnotation min="1 0 0.8" max="2 1 1" color="#dddddd">
    This pad has a Filter with the tag `c:ores`.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0.8" max="1 1 1" color="#dddddd">
    This pad has no Filter and Priority -1. It gets everything else.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Place a pad on each chest. Add all pads and the Energy Injector to one network with the Linking Tool.
2. Open the pad on the input chest. In the **Items** tab, turn on **Out** and set its redstone mode to **Always**.
3. Open the pad on each storage chest and turn on **In**.
4. Right-click with a Filter in your hand and click **Tag**. Type a tag, such as `c:ingots`, and press Enter.
5. Put the Filter into the filter slot of the pad on the right storage chest. Repeat this for the other chests.
6. For everything else, use a chest without a Filter. Set **Priority** on its **In** card to -1.

If a sorted chest is full, its items go to the chest without a Filter.

## Useful Tags

| Tag | Items |
|---|---|
| `c:ores` | All ores |
| `c:raw_materials` | Raw Iron, Raw Gold and others |
| `c:ingots` | All ingots |
| `c:gems` | Diamonds, Emeralds and others |
| `c:foods` | All food |
| `minecraft:logs` | All logs |

One Filter can contain several tags and items.

## Troubleshooting

| You see | Solution |
|---|---|
| Everything goes into the chest without a Filter | Check that the other pads have Filters and that this chest has Priority -1. |
| Other items end up in a sorted chest | Check that its pad has a Filter and that the entry is set to **Allow**. |

## See also

- [Filter Entries](../logic-pads/filter-entries.md)
- [Priority and Spread](../logic-pads/priority.md)
