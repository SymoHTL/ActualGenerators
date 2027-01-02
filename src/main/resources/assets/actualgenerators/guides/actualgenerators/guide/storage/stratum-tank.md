---
navigation:
  title: Stratum Tank
  parent: storage/index.md
  icon: actualgenerators:stratum_tank
  position: 30
item_ids:
  - actualgenerators:stratum_tank
---

# Stratum Tank

The Stratum Tank is a multiblock that stores up to <Number of="stratum_tank.fluids" /> different fluids.

<Multiblock id="stratum_tank">
  <BlockAnnotationTemplate id="actualgenerators:stratum_tank">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:flux_glass">
    The walls can be Flux Glass or Machine Casing.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller, open it and go to the **Build** tab. It lists the blocks that are still missing.
2. Click the eye to preview the structure, or **Build** to place the blocks from your inventory.
3. Add a Fluid Input Hatch and a Fluid Output Hatch. They can replace any Machine Casing in the top or bottom
   layer.

[Building Multiblocks](../multiblocks/building.md) explains these steps in detail.

## Sizes

All fluids share the capacity of the tank.

| Size | Capacity |
|---|---|
| 3×3×3 | <Number of="stratum_tank.bucketsPerBlock" unit="buckets" /> |
| 5×5×5 | <Number of="stratum_tank.bucketsPerBlock * 27 * stores.largestSizeFactor ^ (27 / 343)" unit="buckets" /> |
| 7×7×7 | <Number of="stratum_tank.bucketsPerBlock * 125 * stores.largestSizeFactor ^ (125 / 343)" unit="buckets" /> |
| 9×9×9 | <Number of="stratum_tank.bucketsPerBlock * 343 * stores.largestSizeFactor" unit="buckets" /> |

A band of [Storage Rings](storage-rings.md) multiplies the capacity.

If you make the tank too small for its fluids, you lose nothing. It accepts more fluid when there is room again.

## Filling and Emptying

- Click the tank in the window with a full bucket to empty the bucket into it.
- Click a fluid in the list with an empty bucket to take that fluid.
- You can also right-click the hatches with a bucket.

Put a [Filter](../logic-pads/filters.md) into a Fluid Output Hatch to choose the fluid that it outputs.

A [Void Add-on](void-add-on.md) in the top or bottom layer destroys incoming fluids that no longer fit.

The controller keeps the fluids when you break it. Place it again and rebuild the tank to get them back.

## Troubleshooting

<Status ids="not_formed" />

## Crafting

<Row>
<RecipeFor id="stratum_tank" />
<RecipeFor id="flux_glass" />
</Row>

## See also

- [Storage Rings](storage-rings.md)
- [Storage Add-ons](add-ons.md)
- [Storage](index.md)
- [Pump](../world/pump.md)
