---
navigation:
  title: Photovore
  parent: generators/index.md
  icon: actualgenerators:photovore
  position: 30
item_ids:
  - actualgenerators:photovore
---

# Photovore

The Photovore generates energy by consuming light sources around it, such as torches, glowstone and
froglights. Place them within <Number of="photovore.radius" unit="blocks" /> of it. It consumes the nearest one first, and the block is gone.

**Keep it away from the lights of your base.** It consumes them too. It ignores beacons, portals, lava and fire.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:photovore" x="1" z="1" />
  <Block id="minecraft:glowstone" x="0" z="2" />
  <Block id="minecraft:sea_lantern" x="2" z="0" />
  <Block id="minecraft:ochre_froglight" x="2" z="2" />
  <BlockAnnotationTemplate id="minecraft:glowstone">
    Generates <Number of="photovore.energyPerLightLevel * 15 * photovore.richPermille / 1000" unit="FE" />
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="minecraft:ochre_froglight">
    Generates <Number of="photovore.energyPerLightLevel * 15 * photovore.preciousPermille / 1000" unit="FE" />
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="photovore">
  <Fact label="Range" of="photovore.radius" unit="blocks" />
  <Fact label="Time per block" of="photovore.grazeTicks" unit="ticks" />
  <Fact label="Energy buffer" of="photovore.capacity" unit="FE" />
  <Fact label="Transfer" of="photovore.transferRate" unit="FE/t" />
</Facts>
</Row>

## Energy per Light Source

Brighter and rarer blocks generate more energy. The output per tick applies without upgrades.

| Light source | Energy | Output |
|---|---|---|
| Torch | <Number of="photovore.energyPerLightLevel * 14" unit="FE" /> | <Number of="photovore.energyPerLightLevel * 14 / photovore.grazeTicks" unit="FE/t" /> |
| Glowstone, Sea Lantern, Shroomlight, End Rod | <Number of="photovore.energyPerLightLevel * 15 * photovore.richPermille / 1000" unit="FE" /> | <Number of="photovore.energyPerLightLevel * 15 * photovore.richPermille / 1000 / photovore.grazeTicks" unit="FE/t" /> |
| Froglights | <Number of="photovore.energyPerLightLevel * 15 * photovore.preciousPermille / 1000" unit="FE" /> | <Number of="photovore.energyPerLightLevel * 15 * photovore.preciousPermille / 1000 / photovore.grazeTicks" unit="FE/t" /> |

Speed and Overclock Upgrades make it consume blocks faster, but each block generates less energy. Stack
Upgrades let it consume several blocks at once.

## Filter

Put a <ItemLink id="filter" /> into the **Filter** slot to choose which light sources the Photovore consumes. For
example, add Torch and set it to **Block** to keep the torches in your base.

## Troubleshooting

<Status ids="no_light, filter_leaves_nothing, buffer_full, claimed" />

## Crafting

<RecipeFor id="photovore" />

## See also

- [Generators Compared](index.md)
- [Filters](../logic-pads/filters.md)
- [Upgrades and Tiers](../upgrades/index.md)
