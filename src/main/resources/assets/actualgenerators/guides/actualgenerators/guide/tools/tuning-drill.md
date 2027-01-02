---
navigation:
  title: Tuning Drill
  parent: tools/index.md
  icon: actualgenerators:tuning_drill
  position: 40
item_ids:
  - actualgenerators:tuning_drill
---

# Tuning Drill

The Tuning Drill is a powered pickaxe and shovel. It can mine several blocks at once. It needs a
[Flux Crystal](index.md).

<ItemImage id="tuning_drill" scale="4" />

## Modes

Choose the mode in the settings (<KeyBind id="key.actualgenerators.gear" />).

- **1x1** mines one block.
- **3x3** also mines the 8 blocks around it. It skips chests, machines and blocks that are much harder
  than the block you mine.
- **Vein** mines up to <Number of="gear.veinBlocks" /> connected ore blocks.

An outline shows the blocks that the drill will mine. Sneak to mine only one block in any mode.

## Tuning

The more you mine one type of block, the faster the drill mines it. After <Number of="gear.tuningBlocks" /> blocks of
one type, it mines this type <Number of="gear.tuningGain / 10" />% faster. It remembers up to
<Number of="gear.tuningKinds" /> types of blocks.

## Flux Crystals

| Crystal | Mining level | Mining speed | Module slots |
|---|---|---|---|
| Lead | Iron | <Number of="gear.miningSpeed[0]" /> | <Number of="gear.toolSlots[0]" /> |
| Nickel | Diamond | <Number of="gear.miningSpeed[1]" /> | <Number of="gear.toolSlots[1]" /> |
| Silver | Diamond | <Number of="gear.miningSpeed[2]" /> | <Number of="gear.toolSlots[2]" /> |
| Lithium | Netherite | <Number of="gear.miningSpeed[3]" /> | <Number of="gear.toolSlots[3]" /> |
| Darmstadtium | Netherite | <Number of="gear.miningSpeed[4]" /> | <Number of="gear.toolSlots[4]" /> |

A Netherite Pickaxe has a mining speed of 9, or 35 with Efficiency V. The Tuning Drill also accepts Efficiency.

## Crafting

<RecipeFor id="tuning_drill" />

## See also

- [Tool Modules](tool-modules.md)
- [Flux Crystals](../storage/flux-crystals.md)
