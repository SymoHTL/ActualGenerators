---
navigation:
  title: Spawner Siphon
  parent: generators/index.md
  icon: actualgenerators:spawner_siphon
  position: 50
item_ids:
  - actualgenerators:spawner_siphon
---

# Spawner Siphon

The Spawner Siphon generates energy from a monster spawner. While it is attached, the spawner does not create any
mobs.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:spawner" x="1" y="0" z="0" />
  <Block id="actualgenerators:spawner_siphon" x="0" y="0" z="0" p:facing="north" />
  <BlockAnnotationTemplate id="actualgenerators:spawner_siphon">
    The siphon must touch the spawner. Any side works.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="spawner_siphon">
  <Fact label="Energy per mob" of="spawner_siphon.energyPerSpawn" unit="FE" />
  <Fact label="Normal spawner" of="spawner_siphon.energyPerSpawn * 4 / 500" unit="FE/t" />
  <Fact label="Energy buffer" of="spawner_siphon.capacity" unit="FE" />
  <Fact label="Transfer" of="spawner_siphon.transferRate" unit="FE/t" />
</Facts>
</Row>

## How to Use It

Find a spawner in a dungeon, a mineshaft or a fortress and place the siphon right beside it. It needs no fuel.

The siphon generates <Number of="spawner_siphon.energyPerSpawn" unit="FE" /> for each mob that the spawner would
have created. Some mods let you upgrade spawners. The siphon then generates more energy.

One siphon per spawner is enough. Several siphons on the same spawner share its energy.

If you break the siphon, the spawner works again.

## Good to Know

- The siphon has to [warm up](index.md) before it reaches its full output.
- On Peaceful difficulty, spawners of most monsters generate nothing.
- It accepts Energy Upgrades only. They increase the energy buffer and the transfer rate.

## Troubleshooting

<Status ids="no_spawner, buffer_full, peaceful" />

## Crafting

<RecipeFor id="spawner_siphon" />

## See also

- [A Mob Farm](../tutorials/mob-farm.md)
- [Generators Compared](index.md)
