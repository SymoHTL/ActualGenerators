---
navigation:
  title: Doubling Your Ores
  parent: tutorials/index.md
  icon: minecraft:iron_ore
  position: 130
---

# Doubling Your Ores

A Resonance Crusher turns most ores into two dusts. A furnace smelts each dust into an ingot, so you get twice as many
ingots. This setup needs no pipes and no Logic Pads.

You need:

- a <ItemLink id="resonance_crusher" />
- a furnace with fuel
- a <ItemLink id="corrosion_cell" /> or another generator
- 2 hoppers and a chest

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:chest" x="0" y="0" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="1" y="0" z="0" p:facing="west" />
  <Block id="minecraft:furnace" x="1" y="1" z="0" p:facing="north" p:lit="true" />
  <Block id="actualgenerators:resonance_crusher" x="1" y="2" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="1" y="3" z="0" p:facing="down" />
  <Block id="actualgenerators:corrosion_cell" x="2" y="2" z="0" p:facing="north" />
  <BoxAnnotation min="1 3 0" max="2 4 1" color="#dddddd">
    Put the ores into this hopper.
  </BoxAnnotation>
  <BlockAnnotationTemplate id="actualgenerators:resonance_crusher">
    Pushes the dust into the furnace below.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="minecraft:chest">
    Collects the ingots.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Place a chest. Place a hopper beside it that points into the chest, and a furnace on top of this hopper.
2. Place the Resonance Crusher on top of the furnace and the second hopper on top of the crusher.
3. Open the crusher and click the **Side configuration** button. In the **Items** tab, turn on **Auto-output**.
4. Place the generator beside the crusher. In the **Energy** tab of its side configuration, turn on **Auto-output**.
5. Put fuel into the furnace and ores into the top hopper.

The first ore of each material takes longer, and the crusher shows "Material: Calibrating". After that, each ore has a
<Number of="resonance_crusher.tunedBonusPermille / 10" />% chance to give an extra dust.

## Faster Smelting

One crusher makes enough dust for about <Number of="floor(2 * 200 / resonance_crusher.ticksPerOperation)" /> furnaces.
Use Logic Pads to [supply several furnaces](supplying-furnaces.md).

Tungsten and Aluminum Dust do not smelt in a normal furnace. Use an
[Electric Blast Furnace](../multiblocks/electric-blast-furnace.md) for them.

## Troubleshooting

| You see | Solution |
|---|---|
| "Output is full" | Check that **Auto-output** is on and that the furnace has fuel. |
| "Not enough energy" | Check **Auto-output** in the generator. |

## See also

- [Resonance Crusher](../machines/resonance-crusher.md)
- [Ores](../materials/ores.md)
