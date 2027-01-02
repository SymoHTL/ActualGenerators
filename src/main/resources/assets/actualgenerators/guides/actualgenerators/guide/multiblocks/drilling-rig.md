---
navigation:
  title: Drilling Rig
  parent: multiblocks/index.md
  icon: actualgenerators:drilling_rig
  position: 90
item_ids:
  - actualgenerators:drilling_rig
  - actualgenerators:derrick_frame
  - actualgenerators:drill_pipe
  - actualgenerators:ore_map
item_sections:
  ore-maps: [ore_map]
---

# Drilling Rig

The Drilling Rig produces raw ores. It consumes energy and Drilling Mud, which a
[Chemical Reactor](chemical-reactor.md) makes. It does not remove any blocks from the world, and the ores never run out.

<Multiblock id="drilling_rig">
  <BlockAnnotationTemplate id="actualgenerators:drilling_rig">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:extreme_temperature_casing">
    Hatches can replace this block.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:fluid_input_hatch">
    Put Drilling Mud in here.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:derrick_frame">
    The frame of the tower.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:drill_pipe">
    The Drill Pipe goes down the middle. It decides which chunk the rig works in.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Use a <ItemLink id="thermal_probe" /> to see which ores a chunk has.
2. Build the structure as shown in [Building Multiblocks](building.md). The Drill Pipe must be in that chunk.
3. Add an Energy Input Hatch, a Fluid Input Hatch and an Item Output Hatch.

The rig first drills down to the bottom of the world. This takes
<Number of="drilling_rig.ticksPerBlock" unit="ticks" /> per block, so build it low. If you break the controller, the
rig has to start again.

## Sizes

| Size | Ores at a time | Energy |
|---|---|---|
| 5×8×5 | 1 | <Number of="energy_tiers.energyPerTick[drilling_rig.energyTier - 1]" unit="FE/t" /> |
| 7×11×7 | 4 | <Number of="energy_tiers.energyPerTick[drilling_rig.energyTier - 1] * 4" unit="FE/t" /> |
| 9×14×9 | 9 | <Number of="energy_tiers.energyPerTick[drilling_rig.energyTier - 1] * 9" unit="FE/t" /> |

Stack Upgrades increase the number of ores at a time. With <Number of="machines.maxStackUpgrades" /> of them, the rig
produces <Number of="1 + machines.batchPerStackUpgrade * machines.maxStackUpgrades" /> times as many ores. Each ore
still takes the same amount of energy.

## Ores

<Recipes type="drilling" />

Every chunk in the Overworld has four of these ores. Every chunk in the Nether has quartz and gold. The End has no
ores.

Several rigs in one chunk share the output of a single rig. Build the next one in another chunk.

## <a name="ore-maps" />Ore Maps

An Ore Map makes one ore more common. It works only if the chunk has that ore.

Craft an Empty Map together with the item you want, for example Raw Iron or Coal. Then put the Ore Map into one of
the three map slots of the rig. It is not used up.

![The Drilling Rig window with its map slots](../pictures/drilling-rig-maps.png)

## Troubleshooting

<Status ids="not_formed, no_mud, no_power, no_energy_hatch, no_fluid_input_hatch, no_item_output_hatch, no_ore, no_room" />

## Crafting

<Row>
<RecipeFor id="drilling_rig" />
<RecipeFor id="derrick_frame" />
<RecipeFor id="drill_pipe" />
</Row>

## See also

- [Hatches](hatches.md)
- [Ores](../materials/ores.md)
