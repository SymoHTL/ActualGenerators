---
navigation:
  title: More Ingots from Ores
  parent: tutorials/index.md
  icon: minecraft:iron_ore
  position: 130
---

# More Ingots from Ores

A Resonance Crusher turns 3 raw metals into 4 dusts. Most ores that you mined with Silk Touch give 2 dusts. A furnace
smelts each dust into an ingot. This setup needs no pipes and no Logic Pads.

You need:

- a <ItemLink id="resonance_crusher" /> and the blocks for its [smallest size](../multiblocks/resonance-crusher.md)
- an Item Input Hatch, an Item Output Hatch and an Energy Input Hatch
- a furnace with fuel
- a <ItemLink id="corrosion_cell" /> or another generator
- a hopper and a chest

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:chest" x="0" y="0" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="1" y="0" z="0" p:facing="west" />
  <Block id="minecraft:furnace" x="1" y="1" z="0" p:facing="north" p:lit="true" />
  <ImportStructure src="../structures/resonance_crusher_1.snbt" pos="1 2 0" />
  <Block id="actualgenerators:item_output_hatch" x="1" y="2" z="0" p:facing="north" p:formed="true" />
  <Block id="actualgenerators:energy_input_hatch" x="3" y="2" z="0" p:facing="north" p:formed="true" />
  <Block id="actualgenerators:item_input_hatch" x="3" y="4" z="0" p:facing="north" p:formed="true" />
  <Block id="actualgenerators:corrosion_cell" x="4" y="2" z="0" p:facing="north" />
  <BlockAnnotationTemplate id="actualgenerators:item_input_hatch">
    Put the ores into this hatch.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:item_output_hatch">
    Pushes the dust into the furnace below.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="minecraft:chest">
    Collects the ingots.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Place a chest. Place a hopper beside it that points into the chest, and a furnace on top of this hopper.
2. Build the smallest Resonance Crusher so that one end of it is on top of the furnace.
3. Replace the block on top of the furnace with the Item Output Hatch. Right-click the hatch and turn on
   **Auto-output**.
4. Replace the block at the other end with the Energy Input Hatch. Place the generator beside this hatch.
5. Click the **Side configuration** button in the generator. In the **Energy** tab, turn on **Auto-output**.
6. Replace one of the upper blocks with the Item Input Hatch.
7. Put fuel into the furnace and ores into the Item Input Hatch.

The crusher calibrates the first ore of each material, which takes longer. After that, this ore takes
<Number of="resonance_crusher.tunedOreSavingPermille / 10" unit="%" /> less time and energy.

## Faster Smelting

The smallest crusher makes enough dust for about
<Number of="floor(9 * 2 * 200 * 1000 / resonance_crusher.ticksPerOperation / (1000 - resonance_crusher.tunedOreSavingPermille))" /> furnaces. Use Logic Pads to
[supply several furnaces](supplying-furnaces.md).

Tungsten and Aluminum Dust do not smelt in a normal furnace. Use an
[Electric Blast Furnace](../multiblocks/electric-blast-furnace.md) for them.

## Troubleshooting

| You see | Solution |
|---|---|
| "Output is full" | Check that **Auto-output** is on in the Item Output Hatch and that the furnace has fuel. |
| "Not enough energy" | Check **Auto-output** in the generator. |

## See also

- [Resonance Crusher](../multiblocks/resonance-crusher.md)
- [Ores](../materials/ores.md)
