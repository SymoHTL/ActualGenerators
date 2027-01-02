---
navigation:
  title: Building Multiblocks
  parent: multiblocks/index.md
  icon: actualgenerators:machine_casing
  position: 10
item_ids:
  - actualgenerators:machine_casing
  - actualgenerators:extreme_temperature_casing
item_sections:
  casings: [machine_casing, extreme_temperature_casing]
---

# Building Multiblocks

Every multiblock has a controller. It shows you a preview of the structure and can place the blocks for you.

## Steps

1. Place the controller. It belongs in the middle of the front side, in the bottom layer.
2. Right-click the controller and set the size with the arrows at the bottom of the window.
3. Click the eye to show the preview. It marks every missing block.
4. Hover over the **Build** tab on the right to see which blocks you need.
5. Place the blocks by hand, or click the **Build** tab to place them from your inventory.
6. Replace some of the casings with [hatches](hatches.md).

![The Build tab and its list of missing blocks](../pictures/build-tab.png)

The machine is ready as soon as the last block is placed.

The controller of the [Geothermal Fissure Tap](../generators/geothermal-fissure-tap.md) goes in a different place. See its
page.

## Preview Colors

| Color | Meaning |
|---|---|
| Transparent block | This block is missing. |
| Red | A wrong block is in the way. Remove it. |
| Green | The hatch in your hand can go here. |
| Orange | Put Corium here. |

## The Build Tab

The **Build** tab places the blocks from bottom to top. If you run out of a block, get more and click the tab again.
Clicking it during construction stops it.

- It does not remove blocks that are in the way.
- It does not place hatches.
- It stops if you walk too far away.

## Planning with JEI

Look up the uses of a controller in JEI and open the **Multiblocks** page. It shows the materials and the output for
each size. Under **Goal**, enter how much you want to make to find the smallest size that reaches it.

## <a name="casings" />Casings

Most machines are built from Machine Casing. The <ItemLink id="drilling_rig" /> and the
<ItemLink id="particle_collider" /> require Extreme Temperature Casing.

<Row>
<RecipeFor id="machine_casing" />
<RecipeFor id="extreme_temperature_casing" />
</Row>

## See also

- [Resizing and Breaking](resizing.md)
