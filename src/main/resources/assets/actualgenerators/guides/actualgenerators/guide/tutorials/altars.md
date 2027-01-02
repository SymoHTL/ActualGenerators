---
navigation:
  title: Autocrafting on an Altar
  parent: tutorials/index.md
  icon: minecraft:enchanting_table
  position: 100
---

# Autocrafting on an Altar

Some mods have altars with a middle block and pedestals around it. In this setup, AE2 or Refined Storage places one
ingredient on each of them.

You need:

- a Pattern Provider or an Autocrafter, set up as in the [AE2](ae2-patterns.md) or
  [Refined Storage](refined-storage-patterns.md) tutorial
- a <ItemLink id="logic_pad" /> for the middle block and one for each pedestal
- a <ItemLink id="filter" />
- a <ItemLink id="config_card" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:enchanting_table" x="2" z="2" />
  <Block id="minecraft:quartz_pillar" x="0" z="2" />
  <Block id="minecraft:quartz_pillar" x="4" z="2" />
  <Block id="minecraft:quartz_pillar" x="2" z="0" />
  <Block id="minecraft:quartz_pillar" x="2" z="4" />
  <Pad x="2" z="1" side="south" receives="1" sends="2" />
  <Pad x="0" z="1" side="south" receives="1" />
  <Pad x="4" z="1" side="south" receives="1" />
  <Pad x="2" z="-1" side="south" receives="1" />
  <Pad x="2" z="3" side="south" receives="1" />
  <BlockAnnotationTemplate id="minecraft:enchanting_table">
    The middle block. Its pad has the highest Priority.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="minecraft:quartz_pillar">
    A pedestal. Its pad has **Keep** set to 1.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Place a pad on the middle block and on each pedestal. Add one of the pedestal pads to your network. Turn on its
   **In** on channel 1 and set **Keep** to 1.
2. Copy this pad with the Config Card. Use the card on the pads of the other pedestals and of the middle block.
3. Open the pad on the middle block and set its **Priority** to 1.
4. In the pattern, put the item for the middle block first.

**Do not skip Keep 1.** Without it, one pedestal can receive several items.

If you have several altars, each one needs its own channel.

## Returning the Result

These steps work if the result appears on the middle block.

1. Open the pad on the middle block and select channel 2. Turn on **Out** and set its redstone mode to **Always**.
2. Put a Filter that allows only the finished item into the filter slot. Without it, the pad also takes out the
   ingredients.
3. Open the pad on the Pattern Provider. Select channel 2 and turn on **In**.
4. In the Pattern Provider, set **Lock Crafting** to **Until primary crafting result is returned**. The next pattern
   then waits for the altar.

With Refined Storage, use the pad on the Interface in step 3 and skip step 4.

## Troubleshooting

| You see | Solution |
|---|---|
| The ingredients stay in the system | Check that every pedestal is empty and has a pad. |
| The wrong item is in the middle | Check the Priority of the middle pad and the first item of the pattern. |

## See also

- [Keep](../logic-pads/keep.md)
- [Priority and Spread](../logic-pads/priority.md)
