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
item_sections:
  silicon: [silicon]
  polymer: [polymer]
  circuit-board: [circuit_board]
  lithium-carbonate: [lithium_carbonate]
translated_from: "03a6872c"
---

# Bauteile

Diese vier Materialien werden in Multiblöcken hergestellt. Du brauchst sie für fortgeschrittene Maschinen, Werkzeuge und
Upgrades.

<ItemGrid>
  <ItemIcon id="silicon" />
  <ItemIcon id="polymer" />
  <ItemIcon id="circuit_board" />
  <ItemIcon id="lithium_carbonate" />
</ItemGrid>

## <a name="silicon" />Silizium

Ein <ItemLink id="electric_blast_furnace" /> stellt aus 1 Netherquarz und 2 <ItemLink id="coal_dust" /> 1 Silizium her.
Die <ItemLink id="growth_chamber" /> ist sparsamer. Sie macht aus 1 Silizium, 3 Netherquarz und 20 mB Thermalsole 6
Silizium.

## <a name="polymer" />Polymer

Polymer entsteht in drei Schritten:

1. Die <ItemLink id="refinery" /> macht aus Zucker und Wasser Ethanol.
2. Die Raffinerie macht aus Ethanol Ethylen.
3. Der <ItemLink id="chemical_reactor" /> macht aus Ethylen Polymer.

Für 1 Polymer brauchst du 4 Zucker und 1 Eimer Wasser.

## <a name="circuit-board" />Leiterplatte

Der Chemiereaktor stellt aus 1 Polymer, 1 Glasscheibe und 1 Kupferbarren 1 Leiterplatte her.

## <a name="lithium-carbonate" />Lithiumcarbonat

Die Raffinerie macht aus 4 Eimern Thermalsole 1 Lithiumcarbonat, 4 <ItemLink id="salt" /> und 1 Eimer Thermalschlamm.
Ein <ItemLink id="geothermal_tap" /> fördert die Thermalsole. Sole aus anderen Mods funktioniert bei diesem Rezept
nicht.

## Siehe auch

- [Fluide](fluids.md)
- [Raffinerie](../multiblocks/refinery.md)
- [Chemiereaktor](../multiblocks/chemical-reactor.md)
