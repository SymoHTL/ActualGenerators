---
navigation:
  title: Fluids
  parent: materials/index.md
  icon: actualgenerators:corium_bucket
  position: 32
item_ids:
  - actualgenerators:thermal_brine_bucket
  - actualgenerators:thermal_sludge_bucket
  - actualgenerators:corium_bucket
  - actualgenerators:ethanol_bucket
  - actualgenerators:ethylene_bucket
  - actualgenerators:drilling_mud_bucket
  - actualgenerators:liquid_experience_bucket
item_sections:
  corium: [corium_bucket]
---

# Fluids

These fluids are ingredients for multiblock recipes. Move them with fluid pipes, [Logic Pads](../logic-pads/index.md) or
buckets.

| Fluid | Source | Used for |
|---|---|---|
| <ItemLink id="thermal_brine_bucket" /> | <ItemLink id="geothermal_tap" /> | Growing crystals and gems, <ItemLink id="lithium_carbonate" />, Thermal Sludge |
| <ItemLink id="thermal_sludge_bucket" /> | <ItemLink id="refinery" />, from Thermal Brine | Corium, Gunpowder |
| <ItemLink id="corium_bucket" /> | <ItemLink id="chemical_reactor" />, from Thermal Sludge | <ItemLink id="lonsdaleite" /> |
| <ItemLink id="ethanol_bucket" /> | <ItemLink id="refinery" />, from Sugar or crops and water | Ethylene, Dragon's Breath |
| <ItemLink id="ethylene_bucket" /> | <ItemLink id="refinery" />, from Ethanol | <ItemLink id="polymer" /> |
| <ItemLink id="drilling_mud_bucket" /> | <ItemLink id="chemical_reactor" />, from Clay Balls and water | <ItemLink id="drilling_rig" /> |
| <ItemLink id="liquid_experience_bucket" /> | <ItemLink id="arc_pylon" />, from the mobs it kills | Your experience, Bottles o' Enchanting |

## <a name="corium" />Corium

<ItemImage id="corium_bucket" scale="3" />

The [Chemical Reactor](../multiblocks/chemical-reactor.md) turns 1 bucket of Thermal Sludge into 1 bucket of Corium. Corium
is hotter than lava.

**Do not step into Corium.** It deals <Number of="corium.damagePerHit" unit="damage" /> per hit, while lava deals 4. It also
destroys items that fall into it. Fire Resistance protects you.

Corium is real. It forms when the core of a nuclear reactor melts.

## See also

- [Refinery](../multiblocks/refinery.md)
- [Chemical Reactor](../multiblocks/chemical-reactor.md)
