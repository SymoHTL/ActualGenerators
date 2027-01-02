---
navigation:
  title: Tags
  parent: pack-makers/index.md
  position: 30
---

# Tags

## Shared Material Tags

Recipes accept every item in these tags. Only the recipes that turn a storage block back into items require the block of
this mod.

| Material | Item tags |
|---|---|
| Lead, nickel, silver, tungsten, aluminum | `c:ores/lead`, `c:raw_materials/lead`, `c:dusts/lead`, `c:ingots/lead`, `c:storage_blocks/lead`, `c:storage_blocks/raw_lead`, and the same for the others |
| Salt | `c:ores/salt`, `c:dusts/salt`, `c:storage_blocks/salt` |
| Steel, constantan, darmstadtium | `c:ingots/steel`, `c:ingots/constantan`, `c:ingots/darmstadtium` |
| Darmstadtium, Lonsdaleite | `c:nuggets/darmstadtium`, `c:storage_blocks/darmstadtium`, `c:gems/lonsdaleite`, `c:nuggets/lonsdaleite`, `c:storage_blocks/lonsdaleite` |
| Iron, copper, gold, coal, calcite | `c:dusts/iron`, and the same for the others |
| Silicon | `c:silicon` |

Wolframite uses the `tungsten` tags, and bauxite uses the `aluminum` tags.

The fluid tags are `c:ethanol`, `c:ethylene`, `c:brine` and `c:experience`. Liquid Experience is worth
<Number of="arc_pylon.experienceMillibuckets" unit="mB">20 mB</Number> per experience point.

The recipes for Thermal Sludge, Diamonds, Emeralds and Lapis Lazuli do not use `c:brine`. They use
`actualgenerators:thermal_brine`.

## Tags That Change Machines

These tags start with `actualgenerators:`.

| Block tag | Effect |
|---|---|
| `photovore_food` | Light sources that the Photovore consumes |
| `photovore_food/rich`, `photovore_food/precious` | Light sources that generate more energy. They must also be in `photovore_food`. |
| `heating_coils` | Blocks that count as coils in the Electric Blast Furnace. Blocks you add have the heat level of Copper Heating Coils. |
| `tesla_core` | Blocks allowed inside the coils of the Tesla Array. By default, all copper blocks. |
| `block_shifter_refused` | Blocks that the Block Shifter does not break or place. It includes `c:relocation_not_supported`. |
| `harvested_at_full_age` | Plants that the Harvester cuts at their highest `age` and replants. By default, nether wart and cocoa. Crops that extend the vanilla crop block do not need this tag. |
| `harvested_as_column` | Plants that the Harvester cuts down to the lowest block. By default, sugar cane, cactus and bamboo. |
| `black_hole_immune` | Blocks that a black hole does not destroy. It includes `minecraft:wither_immune`. Unbreakable blocks and blocks with at least the blast resistance of bedrock do not need this tag. |
| `pad_host_stand_ins` | Temporary blocks that another mod places while it moves a block. Logic Pads stay attached to them. |

| Other tag | Effect |
|---|---|
| `compressed_diamond`, `double_compressed_diamond`, `triple_compressed_diamond` (items) | Blocks that count as the Compressed Diamonds of this mod in every recipe. By default, those of AllTheCompressed, Compressed Blocks and Compressium. Add a block only if it is packed from nine of the step before. |
| `blast_fuel` (items) | Fuel for the Crude Blast Furnace. The item also needs a burn time. |
| `endless_in_large_pools` (fluids) | Fluids a Pump can take from a large pool without removing it. By default, water and lava. |
| `thermal_brine` (fluids) | Brines for Thermal Sludge, and for Diamonds, Emeralds and Lapis Lazuli in the Growth Chamber. By default, only the Thermal Brine of this mod. |
| `purified` (effects) | Effects that the Purification Module removes |
| `black_hole_immune` (entities) | Entities that a black hole does not pull or destroy |

## See also

- [Metals of Other Mods](../materials/other-mods.md)
- [Recipe Types](recipe-types.md)
