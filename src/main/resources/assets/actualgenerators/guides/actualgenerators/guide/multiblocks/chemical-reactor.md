---
navigation:
  title: Chemical Reactor
  parent: multiblocks/index.md
  icon: actualgenerators:chemical_reactor
  position: 70
item_ids:
  - actualgenerators:chemical_reactor
  - actualgenerators:reactor_glass
  - actualgenerators:thermal_sludge_bucket
  - actualgenerators:ethylene_bucket
---

# Chemical Reactor

The Chemical Reactor makes <ItemLink id="polymer" />, <ItemLink id="circuit_board" />,
[Corium](../materials/components.md) and Drilling Mud for the [Drilling Rig](drilling-rig.md).

<Multiblock id="chemical_reactor">
  <BlockAnnotationTemplate id="actualgenerators:chemical_reactor">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:machine_casing">
    All edges are Machine Casing. Hatches go here.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:reactor_glass">
    The walls between the edges are Reactor Glass.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller, set the size and build the structure as shown in [Building Multiblocks](building.md).
2. Replace some of the Machine Casing on the edges with an Energy Input Hatch and the hatches from the table.

| Product | Input hatches | Output hatch |
|---|---|---|
| Polymer | Fluid | Item |
| Circuit Board | Item | Item |
| Corium | Fluid | Fluid |
| Drilling Mud | Item and Fluid | Fluid |

## Sizes

| Size | Batch size | Energy for a full batch |
|---|---|---|
| 3×3×3 | 1 | <Number of="energy_tiers.energyPerTick[2]" unit="FE/t" /> |
| 5×5×5 | 27 | <Number of="energy_tiers.energyPerTick[2] * 27" unit="FE/t" /> |
| 7×7×7 | 125 | <Number of="energy_tiers.energyPerTick[2] * 125" unit="FE/t" /> |

## Recipes

<Recipes type="reacting" />

Ethylene and Thermal Sludge come from the [Refinery](refinery.md).

## Troubleshooting

<Status ids="not_formed, no_power, no_energy_hatch, no_recipe, ingredient_missing, no_item_output_hatch, no_fluid_output_hatch, no_room" />

## Crafting

<Row>
<RecipeFor id="chemical_reactor" />
<RecipeFor id="reactor_glass" />
</Row>

## See also

- [Hatches](hatches.md)
- [Components](../materials/components.md)
