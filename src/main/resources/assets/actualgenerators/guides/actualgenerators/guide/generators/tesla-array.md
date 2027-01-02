---
navigation:
  title: Tesla Array
  parent: generators/index.md
  icon: actualgenerators:tesla_array
  position: 90
item_ids:
  - actualgenerators:tesla_array
  - actualgenerators:tesla_coil
  - actualgenerators:capacitance_cage
  - actualgenerators:polymer_decking
---

# Tesla Array

The Tesla Array is the strongest generator in the mod. It generates energy under the open sky, day and night. Rain
and thunderstorms increase its output.

<Multiblock id="tesla_array">
  <BlockAnnotationTemplate id="actualgenerators:tesla_array">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:tesla_coil">
    Each Tesla Coil generates energy.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:polymer_decking">
    The floor. You can replace any of these blocks with a hatch.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:capacitance_cage">
    The cage of a tower.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller, open its **Build** tab and choose a size from 1 to 5. See
   [Building Multiblocks](../multiblocks/building.md).
2. Replace a Polymer Decking in the floor with an Energy Output Hatch.
3. Keep the sky above the towers clear. A block above the center of a tower turns off the whole tower.

You can build the array at any height. The copper blocks inside the towers can have any oxidation stage.

## Sizes

Each Tesla Coil generates <Number of="tesla_array.energyPerCoil" unit="FE/t" />. Rain multiplies the output by
<Number of="tesla_array.rainPermille / 1000" />, a thunderstorm by <Number of="tesla_array.stormPermille / 1000" />.

| Size | Width | Height | Coils | Clear weather | Thunderstorm |
|---|---|---|---|---|---|
| 1 | 7 | 10 | 56 | <Number of="tesla_array.energyPerCoil * 56" unit="FE/t" /> | <Number of="tesla_array.energyPerCoil * 56 * tesla_array.stormPermille / 1000" unit="FE/t" /> |
| 2 | 19 | 18 | 512 | <Number of="tesla_array.energyPerCoil * 512" unit="FE/t" /> | <Number of="tesla_array.energyPerCoil * 512 * tesla_array.stormPermille / 1000" unit="FE/t" /> |
| 3 | 23 | 26 | 960 | <Number of="tesla_array.energyPerCoil * 960" unit="FE/t" /> | <Number of="tesla_array.energyPerCoil * 960 * tesla_array.stormPermille / 1000" unit="FE/t" /> |
| 4 | 31 | 34 | 2,560 | <Number of="tesla_array.energyPerCoil * 2560" unit="FE/t" /> | <Number of="tesla_array.energyPerCoil * 2560 * tesla_array.stormPermille / 1000" unit="FE/t" /> |
| 5 | 35 | 42 | 3,408 | <Number of="tesla_array.energyPerCoil * 3408" unit="FE/t" /> | <Number of="tesla_array.energyPerCoil * 3408 * tesla_array.stormPermille / 1000" unit="FE/t" /> |

The array has to [warm up](index.md). It accepts no upgrades.

## Starting a Thunderstorm

An array of size <Number of="tesla_array.stormSeedSize" /> or larger can create its own thunderstorm.

1. Put Fluid Input Hatches into the floor and fill them with <Number of="tesla_array.stormSeedWater" unit="mB" /> of
   water. One Gold Fluid Input Hatch holds <Number of="multiblocks.hatchFluidCapacity[2]" unit="mB" />.
2. Wait until the energy buffer contains <Number of="tesla_array.stormSeedEnergy" unit="FE" />.
3. Click the lightning bolt button in the window of the controller.

The storm stays above the array and lasts <Number of="tesla_array.stormTicks / 1200" unit="minutes" />. You can start the next
storm <Number of="tesla_array.stormSeedCooldownTicks / 1200" unit="minutes" /> after the previous one started.

Use the button next to the lightning bolt to start storms automatically or with a redstone signal.

## Troubleshooting

<Status ids="not_formed, no_sky, no_energy_hatch.generator, buffer_full" />

## Crafting

<Row>
<RecipeFor id="tesla_array" />
<RecipeFor id="tesla_coil" />
<RecipeFor id="capacitance_cage" />
<RecipeFor id="polymer_decking" />
</Row>
