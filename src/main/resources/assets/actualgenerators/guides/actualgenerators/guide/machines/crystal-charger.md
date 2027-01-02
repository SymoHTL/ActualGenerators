---
navigation:
  title: Crystal Charger
  parent: machines/index.md
  icon: actualgenerators:crystal_charger
  position: 50
item_ids:
  - actualgenerators:crystal_charger
---

# Crystal Charger

The Crystal Charger charges [Flux Crystals](../storage/flux-crystals.md). It can also discharge them to get the
energy back. No energy is lost in either direction.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:hopper" x="0" y="2" z="0" p:facing="down" />
  <Block id="actualgenerators:crystal_charger" x="0" y="1" z="0" p:facing="north" />
  <Block id="minecraft:hopper" x="0" y="0" z="0" p:facing="west" />
  <Block id="minecraft:barrel" x="-1" y="0" z="0" p:facing="up" />
  <BoxAnnotation min="0 2 0" max="1 3 1" color="#dddddd">
    Crystals go in from the top.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0" max="1 1 1" color="#dddddd">
    Finished crystals come out at the bottom.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="crystal_charger">
  <Fact label="Charging speed" of="crystal_charger.transferRate" unit="FE/t" />
  <Fact label="Energy buffer" of="crystal_charger.capacity" unit="FE" />
</Facts>
</Row>

## Charging

1. Supply the charger with energy. It accepts energy on every side except the front.
2. Put Flux Crystals into the input slot. Partly charged crystals work too.
3. Take the charged crystals out of the output slot.

## Discharging

1. Click the mode button. Its tooltip changes from **Charging crystals** to **Discharging crystals**.
2. Put in charged crystals. Their energy goes into the buffer of the charger.
3. Take the energy out at the **front** of the charger.

## Good to Know

- Use one type of crystal at a time. The charger stops while finished crystals of another type are in its output slot.
- Energy Upgrades make it charge faster. With <Number of="machines.maxEnergyUpgrades" /> of them it charges up to
  <Number of="crystal_charger.crystalsAtOnce" /> crystals at once. It accepts no other upgrades.

## Troubleshooting

<Status ids="no_crystal, no_power, no_room, buffer_full" />

## Crafting

<RecipeFor id="crystal_charger" />

## See also

- [Flux Crystals](../storage/flux-crystals.md)
- [Flux Coupler](../storage/flux-coupler.md)
