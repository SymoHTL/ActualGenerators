---
navigation:
  title: Refinery
  parent: multiblocks/index.md
  icon: actualgenerators:refinery
  position: 60
item_ids:
  - actualgenerators:refinery
  - actualgenerators:distillation_tray
  - actualgenerators:thermal_brine_bucket
  - actualgenerators:ethanol_bucket
---

# Refinery

The Refinery makes ethanol and ethylene. It also separates Thermal Brine from the
[Geothermal Fissure Tap](../generators/geothermal-fissure-tap.md) into Salt, <ItemLink id="lithium_carbonate" /> and
Thermal Sludge.

<Multiblock id="refinery">
  <BlockAnnotationTemplate id="actualgenerators:refinery">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:distillation_tray">
    The tray layers alternate with layers of Machine Casing.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:fluid_output_hatch">
    Each hatch holds only one fluid.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller, set the size and build the structure as shown in [Building Multiblocks](building.md).
2. Replace some of the Machine Casing with an Energy Input Hatch and a Fluid Input Hatch.
3. Add a Fluid Output Hatch for each fluid that the recipe makes.
4. Add an Item Input Hatch for Sugar, or an Item Output Hatch for Salt and Lithium Carbonate.

## Sizes

| Size | Tray layers | Batch size | Energy for a full batch |
|---|---|---|---|
| 3×7×3 | 2 | 5 | <Number of="energy_tiers.energyPerTick[2] * 5" unit="FE/t" /> |
| 5×9×5 | 3 | 63 | <Number of="energy_tiers.energyPerTick[2] * 63" unit="FE/t" /> |
| 7×11×7 | 4 | 225 | <Number of="energy_tiers.energyPerTick[2] * 225" unit="FE/t" /> |

## Recipes

<Recipes type="refining" />

When the Sugar runs out, the Refinery turns the Water into Salt. To prevent this, build it without an Item Output Hatch.

## From Sugar to Polymer

1. Make ethanol from Sugar and Water.
2. Move the ethanol into a Fluid Input Hatch to make ethylene.
3. Turn the ethylene into <ItemLink id="polymer" /> in a [Chemical Reactor](chemical-reactor.md).

## Troubleshooting

<Status ids="not_formed, no_power, no_energy_hatch, no_recipe, ingredient_missing, no_fluid_output_hatch, no_item_output_hatch, no_room" />

## Crafting

<Row>
<RecipeFor id="refinery" />
<RecipeFor id="distillation_tray" />
</Row>

## See also

- [Hatches](hatches.md)
- [Components](../materials/components.md)
