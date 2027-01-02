---
navigation:
  title: Arc Cutter
  parent: tools/index.md
  icon: actualgenerators:arc_cutter
  position: 50
item_ids:
  - actualgenerators:arc_cutter
---

# Arc Cutter

The Arc Cutter is a powered axe that cuts down whole trees. It also works as shears. It needs a
[Flux Crystal](index.md).

<ItemImage id="arc_cutter" scale="4" />

## Modes

Choose the mode in the settings (<KeyBind id="key.actualgenerators.gear" />).

- **Whole trees** cuts the whole tree when you cut one log.
- **Single logs** cuts only the log that you mine.

Sneak to cut only one log in any mode.

## Cutting Trees

Each log uses as much energy as one block. Leaves are free. One cut can remove up to
<Number of="gear.cutterMostLogs" /> logs.

Large trees take a moment. Keep the Arc Cutter in your hand until the tree is gone. If you stop too early or run
out of energy, cut another log to continue.

**Keep wooden buildings away from the leaves.** The Arc Cutter may cut logs of the same wood that touch them.

It cuts huge fungi in the Nether one log at a time.

## Flux Crystals

| Crystal | Mining level | Mining speed | Module slots |
|---|---|---|---|
| Lead | Iron | <Number of="gear.miningSpeed[0]" /> | <Number of="min(gear.toolSlots[0], 4)" /> |
| Nickel | Diamond | <Number of="gear.miningSpeed[1]" /> | <Number of="min(gear.toolSlots[1], 4)" /> |
| Silver | Diamond | <Number of="gear.miningSpeed[2]" /> | <Number of="min(gear.toolSlots[2], 4)" /> |
| Lithium | Netherite | <Number of="gear.miningSpeed[3]" /> | <Number of="min(gear.toolSlots[3], 4)" /> |
| Darmstadtium | Netherite | <Number of="gear.miningSpeed[4]" /> | <Number of="min(gear.toolSlots[4], 4)" /> |

## Crafting

<RecipeFor id="arc_cutter" />

## See also

- [Tool Modules](tool-modules.md)
- [Harvester](../world/harvester.md)
