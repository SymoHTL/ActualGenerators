---
navigation:
  title: Components
  parent: materials/index.md
  icon: actualgenerators:circuit_board
  position: 30
item_ids:
  - actualgenerators:silicon
  - actualgenerators:circuit_board
  - actualgenerators:polymer
  - actualgenerators:lithium_carbonate
  - actualgenerators:corium_bucket
---

# Components

These five materials are made in multiblocks. You need them for advanced machines, tools and upgrades.

<ItemGrid>
  <ItemIcon id="silicon" />
  <ItemIcon id="polymer" />
  <ItemIcon id="circuit_board" />
  <ItemIcon id="lithium_carbonate" />
  <ItemIcon id="corium_bucket" />
</ItemGrid>

## Silicon

The <ItemLink id="electric_blast_furnace" /> makes 1 Silicon from 1 Nether Quartz and 2 <ItemLink id="coal_dust" />.
The <ItemLink id="growth_chamber" /> is more efficient. It turns 1 Silicon, 3 Nether Quartz and 20 mB of Thermal Brine
into 6 Silicon.

## Polymer

Polymer is made in three steps:

1. The <ItemLink id="refinery" /> turns sugar and water into Ethanol.
2. The Refinery turns Ethanol into Ethylene.
3. The <ItemLink id="chemical_reactor" /> turns Ethylene into Polymer.

Each Polymer requires 4 Sugar and 1 bucket of water.

## Circuit Board

The Chemical Reactor makes 1 Circuit Board from 1 Polymer, 1 Glass Pane and 1 Copper Ingot.

## Lithium Carbonate

The Refinery turns 4 buckets of Thermal Brine into 1 Lithium Carbonate, 4 <ItemLink id="salt" /> and 1 bucket of Thermal
Sludge. Thermal Brine comes from a <ItemLink id="geothermal_tap" />. This recipe does not accept the brine of other mods.

## Corium

The Chemical Reactor turns 1 bucket of Thermal Sludge into 1 bucket of Corium. Corium is a fluid that is
hotter than lava. The Growth Chamber needs it for [Lonsdaleite](lonsdaleite.md).

**Do not step into Corium.** It deals <Number of="corium.damagePerHit" unit="damage" /> per hit, while lava deals 4. It also
destroys items that fall into it. Fire Resistance protects you.

## See also

- [Refinery](../multiblocks/refinery.md)
- [Chemical Reactor](../multiblocks/chemical-reactor.md)
