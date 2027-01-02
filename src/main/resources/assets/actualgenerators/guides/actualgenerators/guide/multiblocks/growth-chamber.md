---
navigation:
  title: Growth Chamber
  parent: multiblocks/index.md
  icon: actualgenerators:growth_chamber
  position: 80
item_ids:
  - actualgenerators:growth_chamber
  - actualgenerators:pressure_casing
  - actualgenerators:scintillator_crystal
item_sections:
  recipes: [scintillator_crystal]
---

# Growth Chamber

The Growth Chamber grows crystals such as Nether Quartz, Amethyst Shards, <ItemLink id="scintillator_crystal" />,
[Flux Crystals](../storage/flux-crystals.md) and [Lonsdaleite](../materials/lonsdaleite.md).

<Multiblock id="growth_chamber">
  <BlockAnnotationTemplate id="actualgenerators:growth_chamber">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:pressure_casing">
    Hatches can replace this block.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:fluid_input_hatch">
    Put Thermal Brine or Corium in here.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller, set the size and build the structure as shown in [Building Multiblocks](building.md).
2. Replace some of the Pressure Casing with hatches. You need energy input, fluid input, item input and item output.

## Sizes

| Size | Batch size | Energy for a full batch |
|---|---|---|
| 3×4×3 | 2 | <Number of="energy_tiers.energyPerTick[3] * 2" unit="FE/t" /> |
| 5×6×5 | 36 | <Number of="energy_tiers.energyPerTick[3] * 36" unit="FE/t" /> |
| 7×8×7 | 126 | <Number of="energy_tiers.energyPerTick[3] * 126" unit="FE/t" /> |

## <a name="recipes" />Recipes

<Recipes type="growing" />

<ItemLink id="lonsdaleite" /> requires Corium. All other recipes require Thermal Brine from the
[Geothermal Fissure Tap](../generators/geothermal-fissure-tap.md). Brine of other mods does not work for Diamonds, Emeralds
and Lapis Lazuli.

<ItemLink id="scintillator_crystal" />s are for the [Particle Collider](particle-collider.md), Ultimate Tier Upgrades and
Ultimate hatches.

Lonsdaleite works in every size. Its Corium does not fit into a basic Fluid Input Hatch. Use a
<ItemLink id="gold_fluid_input_hatch" /> or a better one.

Flux Crystals lose their energy when you use them here. Discharge them in a
[Crystal Charger](../machines/crystal-charger.md) first.

## Vibrations

Vibrations within <Number of="growth_chamber.quietRadius" unit="blocks" /> set the growth back by
<Number of="growth_chamber.shakePercent" />%. You do not lose any items. These things cause vibrations:

- pistons
- explosions
- falling blocks that land
- a working <ItemLink id="drilling_rig" />

## Troubleshooting

<Status ids="not_formed, no_power, no_energy_hatch, no_recipe, ingredient_missing, too_little, no_item_input_hatch, no_item_output_hatch, no_room" />

## Crafting

<Row>
<RecipeFor id="growth_chamber" />
<RecipeFor id="pressure_casing" />
</Row>

## See also

- [Flux Crystals](../storage/flux-crystals.md)
- [Hatches](hatches.md)
