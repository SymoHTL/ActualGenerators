---
navigation:
  title: Flux Crystals
  parent: storage/index.md
  icon: actualgenerators:lead_flux_crystal
  position: 60
item_ids:
  - actualgenerators:lead_flux_crystal
  - actualgenerators:nickel_flux_crystal
  - actualgenerators:silver_flux_crystal
  - actualgenerators:lithium_flux_crystal
  - actualgenerators:darmstadtium_flux_crystal
---

# Flux Crystals

Flux Crystals are batteries that you can carry. There are five types.

| Crystal | Capacity | Transfer |
|---|---|---|
| <ItemLink id="lead_flux_crystal" /> | <Number of="lead_flux_crystal.capacity" unit="FE" /> | <Number of="lead_flux_crystal.transferRate" unit="FE/t" /> |
| <ItemLink id="nickel_flux_crystal" /> | <Number of="nickel_flux_crystal.capacity" unit="FE" /> | <Number of="nickel_flux_crystal.transferRate" unit="FE/t" /> |
| <ItemLink id="silver_flux_crystal" /> | <Number of="silver_flux_crystal.capacity" unit="FE" /> | <Number of="silver_flux_crystal.transferRate" unit="FE/t" /> |
| <ItemLink id="lithium_flux_crystal" /> | <Number of="lithium_flux_crystal.capacity" unit="FE" /> | <Number of="lithium_flux_crystal.transferRate" unit="FE/t" /> |
| <ItemLink id="darmstadtium_flux_crystal" /> | <Number of="darmstadtium_flux_crystal.capacity" unit="FE" /> | <Number of="darmstadtium_flux_crystal.transferRate" unit="FE/t" /> |

## Charging

Charge crystals in a [Crystal Charger](../machines/crystal-charger.md). Chargers from other mods work too.

Crystals of the same type stack if they have the same charge.

## Uses

- They power your [tools and the Arc Suit](../tools/index.md). A better crystal also makes them stronger.
- A [Flux Coupler](flux-coupler.md) uses them to charge items in your inventory.
- A [Flux Vault](flux-vault.md) uses them to store large amounts of energy.

## Crafting

Lead is the first type. Every other crystal requires two crystals of the previous type. You can also grow them in a
[Growth Chamber](../multiblocks/growth-chamber.md). Crafting destroys the energy inside, so use empty crystals.

<Row>
<RecipeFor id="lead_flux_crystal" />
<RecipeFor id="nickel_flux_crystal" />
</Row>
<Row>
<RecipeFor id="silver_flux_crystal" />
<RecipeFor id="lithium_flux_crystal" />
</Row>
<RecipeFor id="darmstadtium_flux_crystal" />

## See also

- [Charging Tools Wirelessly](../tutorials/wireless-charging.md)
- [Crystal Charger](../machines/crystal-charger.md)
