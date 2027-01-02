---
navigation:
  title: Geothermal Fissure Tap
  parent: generators/index.md
  icon: actualgenerators:geothermal_tap
  position: 70
item_ids:
  - actualgenerators:geothermal_tap
  - actualgenerators:thermal_probe
  - actualgenerators:geothermal_casing
item_sections:
  finding-heat: [thermal_probe]
---

# Geothermal Fissure Tap

The Geothermal Fissure Tap generates energy from the heat below a chunk. Build it near the bottom of the world, in a
chunk that has a heat pocket.

<Multiblock id="geothermal_tap">
  <BlockAnnotationTemplate id="actualgenerators:geothermal_tap">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:geothermal_casing">
    The plate. A larger plate generates more energy.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:energy_output_hatch">
    Outputs the FE.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:fluid_output_hatch">
    Outputs Thermal Brine.
  </BlockAnnotationTemplate>
</Multiblock>

## <a name="finding-heat" />Finding Heat

Right-click with a <ItemLink id="thermal_probe" /> to check the chunk you are in. It shows how much heat is left and
how low you have to build. It also lists the ores that a [Drilling Rig](../multiblocks/drilling-rig.md) can find
there.

About <Number of="geothermal_tap.pocketChancePercent" unit="%" /> of all chunks have a heat pocket with
<Number of="geothermal_tap.pocketMinEnergy" /> to <Number of="geothermal_tap.pocketMaxEnergy" unit="FE" />. A used
pocket refills by only <Number of="geothermal_tap.pocketRegenPerTick" unit="FE/t" />. All taps in a chunk share its
pocket. A plate that covers several chunks uses all of their pockets.

## Height

The tap has full output if the plate is at most <Number of="geothermal_tap.fullDepth" unit="blocks" /> above the
bottom of the world. In the Overworld, this is Y <Number of="geothermal_tap.fullDepth - 64" /> or lower. At
Y <Number of="geothermal_tap.reach - 64" /> or higher, it generates nothing.

## Building

1. Place the controller and build the structure with its **Build** tab. See
   [Building Multiblocks](../multiblocks/building.md).
2. Replace a Machine Casing in the top layer with an Energy Output Hatch.
3. Add a Fluid Output Hatch there if you want to collect Thermal Brine.

## Sizes

The plate can be 5×5 to 15×15 blocks. Each side must be an odd number.

| Plate | Output | Time per bucket of Thermal Brine |
|---|---|---|
| 5×5 | <Number of="floor(geothermal_tap.energyPerTickAt15x15 * 25 * 25 / 225 / 225)" unit="FE/t" /> | <Number of="floor(0.5 + 1000 * geothermal_tap.energyPerBrineMillibucket / floor(geothermal_tap.energyPerTickAt15x15 * 25 * 25 / 225 / 225) / (25 / 225) ^ (geothermal_tap.brineAreaPower - 2))" unit="ticks" /> |
| 9×9 | <Number of="floor(geothermal_tap.energyPerTickAt15x15 * 81 * 81 / 225 / 225)" unit="FE/t" /> | <Number of="floor(0.5 + 1000 * geothermal_tap.energyPerBrineMillibucket / floor(geothermal_tap.energyPerTickAt15x15 * 81 * 81 / 225 / 225) / (81 / 225) ^ (geothermal_tap.brineAreaPower - 2))" unit="ticks" /> |
| 15×15 | <Number of="geothermal_tap.energyPerTickAt15x15" unit="FE/t" /> | <Number of="floor(0.5 + 1000 * geothermal_tap.energyPerBrineMillibucket / geothermal_tap.energyPerTickAt15x15)" unit="ticks" /> |

The tap has to [warm up](index.md). It accepts no upgrades.

## Thermal Brine

The tap also produces Thermal Brine while it generates energy. A small tap generates little energy, but it still
produces a useful amount of brine.

A [Refinery](../multiblocks/refinery.md) turns the brine into Salt, Lithium Carbonate and Thermal Sludge. Brine of
other mods does not work for this. If the Fluid Output Hatch is full or missing, the brine is lost.

## Troubleshooting

<Status ids="not_formed, no_pocket, no_heat.depth, pocket_spent, no_energy_hatch.generator, buffer_full" />

## Crafting

<Row>
<RecipeFor id="geothermal_tap" />
<RecipeFor id="geothermal_casing" />
<RecipeFor id="thermal_probe" />
</Row>
