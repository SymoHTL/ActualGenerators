---
navigation:
  title: Impact Dynamo
  parent: generators/index.md
  icon: actualgenerators:impact_dynamo
  position: 40
item_ids:
  - actualgenerators:impact_dynamo
---

# Impact Dynamo

The Impact Dynamo generates energy when falling blocks land on it, such as sand, gravel or anvils. Players and mobs
that fall on it generate nothing.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:sand" x="0" y="5" z="0" />
  <Block id="minecraft:sand" x="0" y="3" z="0" />
  <Block id="actualgenerators:impact_dynamo" x="0" y="1" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="0" y="0" z="0" p:facing="west" />
  <Block id="minecraft:barrel" x="-1" y="0" z="0" p:facing="up" />
  <BoxAnnotation min="0 0 0" max="1 1 1" color="#dddddd">
    A hopper takes the fallen blocks out of the dynamo.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="impact_dynamo">
  <Fact label="Per block of height" of="impact_dynamo.energyPerBlockFallen" unit="FE" />
  <Fact label="Maximum height" of="impact_dynamo.maxFallDistance" unit="blocks" />
  <Fact label="Energy buffer" of="impact_dynamo.capacity" unit="FE" />
  <Fact label="Transfer" of="impact_dynamo.transferRate" unit="FE/t" />
</Facts>
</Row>

## Energy per Falling Block

A block generates more energy the farther it falls. These numbers apply once the dynamo is warm.

| Height | Energy |
|---|---|
| 10 blocks | <Number of="impact_dynamo.energyPerBlockFallen * min(10, impact_dynamo.maxFallDistance)" unit="FE" /> |
| 30 blocks | <Number of="impact_dynamo.energyPerBlockFallen * min(30, impact_dynamo.maxFallDistance)" unit="FE" /> |
| <Number of="impact_dynamo.maxFallDistance" unit="blocks" /> or more | <Number of="impact_dynamo.energyPerBlockFallen * impact_dynamo.maxFallDistance" unit="FE" /> |

## Keeping It Running

The fallen block goes into the output slots of the dynamo, so you can use it again. Take it out at the bottom with a
hopper, a pipe or a [Logic Pad](../logic-pads/index.md). A [Block Shifter](../world/block-shifter.md) in Place mode
can drop it again.

The dynamo has to [warm up](index.md). Drop at least one block every
<Number of="impact_dynamo.warmTicksPerImpact" unit="ticks" /> to keep it warm.

Anvils can break when they land. Use sand or gravel for an automatic setup.

The dynamo accepts Energy Upgrades only.

## Filter

Put a <ItemLink id="filter" /> into the **Filter** slot to choose which falling blocks the dynamo catches. Other blocks
land on top of it and generate nothing.

## Troubleshooting

<Status ids="no_impact, no_room, filter_leaves_nothing, buffer_full" />

## Crafting

<RecipeFor id="impact_dynamo" />

## See also

- [Generators Compared](index.md)
- [Block Shifter](../world/block-shifter.md)
