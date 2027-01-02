---
navigation:
  title: Corrosion Cell
  parent: generators/index.md
  icon: actualgenerators:corrosion_cell
  position: 10
item_ids:
  - actualgenerators:corrosion_cell
---

# Corrosion Cell

The Corrosion Cell generates energy by oxidizing copper blocks. Each pass oxidizes a block by one stage, and you
get the block back.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:hopper" x="0" y="2" z="0" p:facing="down" />
  <Block id="actualgenerators:corrosion_cell" x="0" y="1" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="0" y="0" z="0" p:facing="west" />
  <Block id="minecraft:barrel" x="-1" y="0" z="0" p:facing="up" />
  <BoxAnnotation min="0 2 0" max="1 3 1" color="#dddddd">
    Copper blocks go in from the top.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0" max="1 1 1" color="#dddddd">
    Oxidized blocks come out at the bottom.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="corrosion_cell">
  <Fact label="Output" of="corrosion_cell.energyPerTick" unit="FE/t" />
  <Fact label="Time per full block" of="corrosion_cell.ticksPerStage" unit="ticks" />
  <Fact label="Energy per full block" of="corrosion_cell.energyPerTick * corrosion_cell.ticksPerStage" unit="FE" />
  <Fact label="Energy buffer" of="corrosion_cell.capacity" unit="FE" />
  <Fact label="Transfer" of="corrosion_cell.transferRate" unit="FE/t" />
</Facts>
</Row>

## Copper Blocks

You can use every copper block that can oxidize, such as Blocks of Copper, Cut Copper and Copper Grates. Copper Ingots,
waxed blocks and fully oxidized blocks do not work.

A new block can go through the cell three times:

1. Block of Copper to Exposed Copper
2. Exposed Copper to Weathered Copper
3. Weathered Copper to Oxidized Copper

All three stages of a Block of Copper together generate
<Number of="3 * corrosion_cell.energyPerTick * corrosion_cell.ticksPerStage" unit="FE" />.

Blocks that contain less copper take less time and generate less energy. For example, 4 Cut Copper generate as much as
1 Block of Copper. Slabs, stairs, grates, bulbs, doors and trapdoors also generate less.

## Upgrades

Stack Upgrades let the cell process several blocks at once. The output increases, and each block generates the same
amount of energy.

Speed and Overclock Upgrades also increase the output, but each block generates less energy.

## Troubleshooting

<Status ids="no_input, buffer_full, no_room" />

## Crafting

<RecipeFor id="corrosion_cell" />

## See also

- [Your First Power](../start/first-power.md)
- [Generators Compared](index.md)
- [Speed and Overclock](../upgrades/speed-and-overclock.md)
