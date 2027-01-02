---
navigation:
  title: Resonance Crusher
  parent: machines/index.md
  icon: actualgenerators:resonance_crusher
  position: 40
item_ids:
  - actualgenerators:resonance_crusher
  - actualgenerators:iron_dust
  - actualgenerators:copper_dust
  - actualgenerators:gold_dust
---

# Resonance Crusher

The Resonance Crusher turns one ore into two dusts. Smelt them to get twice as many ingots.

Aluminum Dust and Tungsten Dust need an [Electric Blast Furnace](../multiblocks/electric-blast-furnace.md). All other
dusts smelt in a normal furnace.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:hopper" x="0" y="2" z="0" p:facing="down" />
  <Block id="actualgenerators:resonance_crusher" x="0" y="1" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="0" y="0" z="0" p:facing="west" />
  <Block id="minecraft:barrel" x="-1" y="0" z="0" p:facing="up" />
  <BoxAnnotation min="0 2 0" max="1 3 1" color="#dddddd">
    Ores go in from the top.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0" max="1 1 1" color="#dddddd">
    Dusts come out at the bottom.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="resonance_crusher">
  <Fact label="Time per item" of="resonance_crusher.ticksPerOperation" unit="ticks" />
  <Fact label="Energy use" of="energy_tiers.energyPerTick[0]" unit="FE/t" />
  <Fact label="Energy buffer" of="resonance_crusher.capacity" unit="FE" />
  <Fact label="Transfer" of="resonance_crusher.transferRate" unit="FE/t" />
</Facts>
</Row>

## Calibration

The crusher has to calibrate the first time it processes a new material. This run takes
<Number of="resonance_crusher.calibrationMultiplier" /> times as long.

After that, each item of this material has a <Number of="resonance_crusher.tunedBonusPermille / 10" unit="%" /> chance to give
one extra result.

The crusher keeps its calibrations when you pick it up. You can copy them to another crusher with a
[Config Card](../tools/config-card.md).

## Recipes

| Input | Output |
|---|---|
| Iron, Gold, Lead, Nickel or Silver Ore | 2 dusts of that metal |
| Bauxite Ore | 2 Aluminum Dust |
| Wolframite Ore | 2 Tungsten Dust |
| Copper Ore | 3 Copper Dust |
| Any raw metal | 2 dusts of that metal |
| Coal, Diamond, Emerald or Nether Quartz Ore | 2 Coal, Diamonds, Emeralds or Nether Quartz |
| Redstone Ore | 8 Redstone Dust |
| Lapis Lazuli Ore | 12 Lapis Lazuli |
| Rock Salt | 2 Salt |
| Calcite | 1 Calcite Dust |
| Coal or Charcoal | 1 Coal Dust |
| Cobblestone | 1 Gravel |
| Gravel | 1 Sand |

## Upgrades

The crusher accepts all four upgrades and a [Tier Upgrade](../upgrades/tiers.md). A tier makes it faster without
using more energy per item.

## Troubleshooting

<Status ids="no_input, no_power, no_room, no_recipe" />

## Crafting

<RecipeFor id="resonance_crusher" />

## See also

- [Doubling Your Ores](../tutorials/ore-processing.md)
- [Metals and Dusts](../materials/metals.md)
