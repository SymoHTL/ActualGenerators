---
navigation:
  title: Pump
  parent: world/index.md
  icon: actualgenerators:pump
  position: 20
item_ids:
  - actualgenerators:pump
---

# Pump

The Pump collects water, lava and other fluids from its [area](index.md) and stores them in its tank. Place it above the fluid and supply it with energy.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:stone_bricks" x="0" z="0" />
  <Block id="minecraft:stone_bricks" x="1" z="0" />
  <Block id="minecraft:stone_bricks" x="2" z="0" />
  <Block id="minecraft:stone_bricks" x="3" z="0" />
  <Block id="minecraft:stone_bricks" x="0" z="1" />
  <Block id="minecraft:stone_bricks" x="3" z="1" />
  <Block id="minecraft:stone_bricks" x="0" z="2" />
  <Block id="minecraft:stone_bricks" x="3" z="2" />
  <Block id="minecraft:stone_bricks" x="0" z="3" />
  <Block id="minecraft:stone_bricks" x="1" z="3" />
  <Block id="minecraft:stone_bricks" x="2" z="3" />
  <Block id="minecraft:stone_bricks" x="3" z="3" />
  <Block id="minecraft:water" x="1" z="1" />
  <Block id="minecraft:water" x="2" z="1" />
  <Block id="minecraft:water" x="1" z="2" />
  <Block id="minecraft:water" x="2" z="2" />
  <Block id="actualgenerators:pump" x="2" y="1" z="2" p:facing="north" />
  <BoxAnnotation min="1 0 1" max="3 1 3" color="#5599ff">
    A 2×2 pool of water never runs dry.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="pump">
  <Fact label="Default area" text="5×5×5 below it" />
  <Fact label="Time per bucket" of="pump.baseTicks" unit="ticks" />
  <Fact label="Energy use" of="energy_tiers.energyPerTick[0]" unit="FE/t" />
  <Fact label="Tank" of="pump.tank / 1000" unit="buckets" />
  <Fact label="Energy buffer" of="pump.capacity" unit="FE" />
  <Fact label="Transfer" of="pump.transferRate" unit="FE/t" />
</Facts>
</Row>

## Modes

Click the mode button to change the mode.

**Pump** collects fluid without removing the pool. It only works on pools that never run dry:

- water that refills itself, such as a 2×2 pool
- a pool of water or lava with at least <Number of="pump.endlessPoolSources" /> connected source blocks, such as a
  lava ocean in the Nether

**Drain** removes the pool, starting at the top layer. Put full blocks, such as Dirt, into the slot to fill the
holes. If the slot is empty, the holes stay open. Drain also removes the water from waterlogged blocks.

## Tank

The tank holds one fluid at a time. The fluid can leave the Pump on every side. Stack and Tier Upgrades increase
the size of the tank.

## Filter

A [Filter](index.md) controls which fluids the Pump collects. Add the fluid or a bucket of it. **Drain** also removes the
water from waterlogged blocks only if the Filter allows water.

## Troubleshooting

<Status ids="no_power, not_endless, no_source, no_room, cannot_stand, filter_leaves_nothing, claimed" />

## Crafting

<RecipeFor id="pump" />

## See also

- [World Machines](index.md)
- [Stratum Tank](../storage/stratum-tank.md)
