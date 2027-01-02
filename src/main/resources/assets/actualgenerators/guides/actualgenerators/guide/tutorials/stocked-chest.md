---
navigation:
  title: A Stocked Chest
  parent: tutorials/index.md
  icon: minecraft:torch
  position: 40
---

# A Stocked Chest

This setup keeps 64 of each chosen item in a chest, such as torches and food. The items come from your main
storage.

You need:

- a <ItemLink id="logic_pad" /> for the main storage and one for the stocked chest
- an <ItemLink id="energy_injector" /> with power
- a <ItemLink id="linking_tool" />
- a <ItemLink id="filter" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="4" z="0" p:facing="up" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <Block id="minecraft:chest" x="0" z="0" p:facing="north" />
  <Pad x="0" z="-1" side="south" receives="1" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    This pad sends items from the main storage.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 -0.2" max="1 1 0" color="#dddddd">
    This pad has a Filter and **Keep** set to 64.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Place a pad on the main storage and one on the chest. Add both pads and the Energy Injector to one network with the
   Linking Tool.
2. Open the pad on the main storage. In the **Items** tab, turn on **Out** and set its redstone mode to **Always**.
3. Put one of each item you want into the chest. Then sneak and right-click the chest with the Filter. This adds all of
   these items to the Filter.
4. Open the pad on the chest and put the Filter into the filter slot in the **Items** tab.
5. Click the number next to **Keep** on the **In** card and enter 64.
6. Turn on **In**.

## Different Amounts

Open the Filter, click an item in the list and set its own **Keep**. For example, keep 128 torches but only 16 Golden
Apples.

## Troubleshooting

| You see | Solution |
|---|---|
| The chest fills with other items | Check that the Filter is in the pad on the chest. |
| The chest gets more than 64 of an item | Set **Keep** on the **In** card, not on the **Out** card. |
| An item is not refilled | Check that the main storage still contains it. |

## See also

- [Keep](../logic-pads/keep.md)
- [Filters](../logic-pads/filters.md)
