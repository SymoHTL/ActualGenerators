---
navigation:
  title: Hydrostatic Generator
  parent: generators/index.md
  icon: actualgenerators:hydrostatic_generator
  position: 20
item_ids:
  - actualgenerators:hydrostatic_generator
---

# Hydrostatic Generator

The Hydrostatic Generator generates energy from a column of water above it. It does not use up the water.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:hydrostatic_generator" x="1" y="0" z="1" p:facing="north" />
  <Block id="minecraft:water" x="1" y="1" z="1" />
  <Block id="minecraft:water" x="1" y="2" z="1" />
  <Block id="minecraft:water" x="1" y="3" z="1" />
  <Block id="minecraft:glass" x="0" y="1" z="1" />
  <Block id="minecraft:glass" x="2" y="1" z="1" />
  <Block id="minecraft:glass" x="1" y="1" z="0" />
  <Block id="minecraft:glass" x="1" y="1" z="2" />
  <Block id="minecraft:glass" x="0" y="2" z="1" />
  <Block id="minecraft:glass" x="2" y="2" z="1" />
  <Block id="minecraft:glass" x="1" y="2" z="0" />
  <Block id="minecraft:glass" x="1" y="2" z="2" />
  <Block id="minecraft:glass" x="0" y="3" z="1" />
  <Block id="minecraft:glass" x="2" y="3" z="1" />
  <Block id="minecraft:glass" x="1" y="3" z="0" />
  <Block id="minecraft:glass" x="1" y="3" z="2" />
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="hydrostatic_generator">
  <Fact label="Output per water block" of="hydrostatic_generator.energyPerColumnBlock" unit="FE/t" />
  <Fact label="Maximum height" of="hydrostatic_generator.maxColumn" unit="blocks" />
  <Fact label="Maximum output" of="hydrostatic_generator.energyPerColumnBlock * hydrostatic_generator.maxColumn" unit="FE/t" />
  <Fact label="Energy buffer" of="hydrostatic_generator.capacity" unit="FE" />
  <Fact label="Transfer" of="hydrostatic_generator.transferRate" unit="FE/t" />
</Facts>
</Row>

## Building the Water Column

1. Place the generator and build a shaft above it, for example out of glass.
2. Fill the shaft with water, starting with the block right above the generator.
3. Make sure that **every** block in the shaft is a water source block.

Flowing water does not count, so one bucket of water at the top is not enough. Waterlogged blocks count as water.

The column ends at the first block that is not water. Each generator needs its own column.

## Output

A higher column generates more energy. The generator has to [warm up](index.md) before it reaches its full output.

It accepts Energy Upgrades only. They increase the energy buffer and the transfer rate, not the output.

## Troubleshooting

<Status ids="no_water, buffer_full" />

## Crafting

<RecipeFor id="hydrostatic_generator" />

## See also

- [Generators Compared](index.md)
- [Powering a Room of Machines](../tutorials/powering-machines.md)
