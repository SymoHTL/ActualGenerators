---
navigation:
  title: Enchantment Combustor
  parent: generators/index.md
  icon: actualgenerators:enchantment_combustor
  position: 60
item_ids:
  - actualgenerators:enchantment_combustor
---

# Enchantment Combustor

The Enchantment Combustor generates energy by removing the enchantments from items. You get the item back without
its enchantments. An Enchanted Book becomes a normal Book.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:hopper" x="0" y="2" z="0" p:facing="down" />
  <Block id="actualgenerators:enchantment_combustor" x="0" y="1" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="0" y="0" z="0" p:facing="west" />
  <Block id="minecraft:barrel" x="-1" y="0" z="0" p:facing="up" />
  <BoxAnnotation min="0 2 0" max="1 3 1" color="#dddddd">
    Enchanted items go in from the top.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0" max="1 1 1" color="#dddddd">
    The items come out at the bottom without their enchantments.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="enchantment_combustor">
  <Fact label="Energy per level" of="enchantment_combustor.energyPerEnchantmentLevel" unit="FE" />
  <Fact label="Time per item" of="enchantment_combustor.ticksPerItem" unit="ticks" />
  <Fact label="Energy buffer" of="enchantment_combustor.capacity" unit="FE" />
  <Fact label="Transfer" of="enchantment_combustor.transferRate" unit="FE/t" />
</Facts>
</Row>

## Energy per Item

Add up the levels of all enchantments on the item. Each level generates
<Number of="enchantment_combustor.energyPerEnchantmentLevel" unit="FE" />. Every item takes the same time, so more
levels mean a higher output.

| Item | Levels | Energy | Output |
|---|---|---|---|
| Book with Mending | 1 | <Number of="enchantment_combustor.energyPerEnchantmentLevel" unit="FE" /> | <Number of="enchantment_combustor.energyPerEnchantmentLevel / enchantment_combustor.ticksPerItem" unit="FE/t" /> |
| Book with Sharpness V | 5 | <Number of="enchantment_combustor.energyPerEnchantmentLevel * 5" unit="FE" /> | <Number of="enchantment_combustor.energyPerEnchantmentLevel * 5 / enchantment_combustor.ticksPerItem" unit="FE/t" /> |
| Pickaxe with Efficiency V, Fortune III and Unbreaking III | 11 | <Number of="enchantment_combustor.energyPerEnchantmentLevel * 11" unit="FE" /> | <Number of="enchantment_combustor.energyPerEnchantmentLevel * 11 / enchantment_combustor.ticksPerItem" unit="FE/t" /> |

Enchanted items from fishing, raids and mob farms are good fuel.

## Upgrades

Speed and Overclock Upgrades increase the output, but each item generates less energy. Energy Upgrades increase the
energy buffer and the transfer rate. The combustor does not accept Stack Upgrades.

## Troubleshooting

<Status ids="no_input, buffer_full, no_room" />

## Crafting

<RecipeFor id="enchantment_combustor" />

## See also

- [Generators Compared](index.md)
- [Speed and Overclock](../upgrades/speed-and-overclock.md)
