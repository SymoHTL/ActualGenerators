---
navigation:
  title: Bauteile
  parent: materials/index.md
  icon: actualgenerators:circuit_board
  position: 30
item_ids:
  - actualgenerators:silicon
  - actualgenerators:circuit_board
  - actualgenerators:polymer
  - actualgenerators:lithium_carbonate
  - actualgenerators:corium_bucket
translated_from: "1754b0b4"
---

# Bauteile

Diese fünf Materialien werden in Multiblöcken hergestellt. Du brauchst sie für fortgeschrittene Maschinen, Werkzeuge und
Upgrades.

<ItemGrid>
  <ItemIcon id="silicon" />
  <ItemIcon id="polymer" />
  <ItemIcon id="circuit_board" />
  <ItemIcon id="lithium_carbonate" />
  <ItemIcon id="corium_bucket" />
</ItemGrid>

## Silizium

Ein <ItemLink id="electric_blast_furnace" /> stellt aus 1 Netherquarz und 2 <ItemLink id="coal_dust" /> 1 Silizium her.
Die <ItemLink id="growth_chamber" /> ist sparsamer. Sie macht aus 1 Silizium, 3 Netherquarz und 20 mB Thermalsole 6
Silizium.

## Polymer

Polymer entsteht in drei Schritten:

1. Die <ItemLink id="refinery" /> macht aus Zucker und Wasser Ethanol.
2. Die Raffinerie macht aus Ethanol Ethylen.
3. Der <ItemLink id="chemical_reactor" /> macht aus Ethylen Polymer.

Für 1 Polymer brauchst du 4 Zucker und 1 Eimer Wasser.

## Leiterplatte

Der Chemiereaktor stellt aus 1 Polymer, 1 Glasscheibe und 1 Kupferbarren 1 Leiterplatte her.

## Lithiumcarbonat

Die Raffinerie macht aus 4 Eimern Thermalsole 1 Lithiumcarbonat, 4 <ItemLink id="salt" /> und 1 Eimer Thermalschlamm.
Ein <ItemLink id="geothermal_tap" /> fördert die Thermalsole. Sole aus anderen Mods funktioniert bei diesem Rezept
nicht.

## Corium

Der Chemiereaktor macht aus 1 Eimer Thermalschlamm 1 Eimer Corium. Corium ist ein Fluid, das heißer als Lava ist. Die
Kristallzuchtkammer benötigt es für [Lonsdaleit](lonsdaleite.md).

**Steig nicht in Corium.** Es verursacht <Number of="corium.damagePerHit" unit="Schaden" /> pro Treffer, Lava dagegen
nur 4. Es zerstört auch Items, die hineinfallen. Feuerresistenz schützt dich.

## Siehe auch

- [Raffinerie](../multiblocks/refinery.md)
- [Chemiereaktor](../multiblocks/chemical-reactor.md)
