---
navigation:
  title: Ore Generation
  parent: pack-makers/index.md
  position: 40
---

# Ore Generation

A datapack can move, change or remove each [ore](../materials/ores.md). Changes only affect new chunks.

The names of the files are `lead_ore`, `nickel_ore`, `silver_ore`, `wolframite_ore`, `bauxite_ore` and `rock_salt`.

| Goal | File in `data/actualgenerators/` |
|---|---|
| Remove an ore, or change its biomes | `neoforge/biome_modifier/lead_ore.json` |
| Change its height or the number of veins per chunk | `worldgen/placed_feature/lead_ore.json` |
| Change the size of its veins | `worldgen/configured_feature/lead_ore.json` |

Wolframite Ore has a second type of vein. Change `wolframite_ore_buried` as well.

## Removing an Ore

Replace its biome modifier with this file:

```json
{
  "type": "neoforge:none"
}
```

The [Drilling Rig](../multiblocks/drilling-rig.md) still brings up the ore. To prevent this, remove its drilling recipe
as well, for example `data/actualgenerators/recipe/drilling/lead.json`.

## Changing the Biomes

This is the default biome modifier of Lead Ore:

```json
{
  "type": "neoforge:add_features",
  "biomes": "#minecraft:is_overworld",
  "features": "actualgenerators:lead_ore",
  "step": "underground_ores"
}
```

Veins only replace blocks in the tags `minecraft:stone_ore_replaceables` and `minecraft:deepslate_ore_replaceables`. To
generate an ore in another type of stone, change `targets` in the configured feature.

## Changing the Height

The placed feature of Lead Ore contains these entries:

```json
{
  "type": "minecraft:count",
  "count": 10
},
{
  "type": "minecraft:height_range",
  "height": {
    "type": "minecraft:trapezoid",
    "min_inclusive": { "absolute": -24 },
    "max_inclusive": { "absolute": 56 }
  }
}
```

`count` is the number of veins per chunk. With `trapezoid`, the ore is most common in the middle of the height range.
