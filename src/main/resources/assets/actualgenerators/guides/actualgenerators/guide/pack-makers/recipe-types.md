---
navigation:
  title: Recipe Types
  parent: pack-makers/index.md
  position: 20
---

# Recipe Types

The machines load their recipes from datapacks. JEI shows new recipes automatically.

| Type | Machine | Item input | Fluid input | Item output | Fluid output |
|---|---|---|---|---|---|
| `crushing` | Resonance Crusher | One | No | One | No |
| `blast_smelting` | Both blast furnaces | Yes | No | Yes | No |
| `refining` | Refinery | Yes | Yes | Yes | Yes |
| `reacting` | Chemical Reactor | Yes | Yes | Yes | Yes |
| `growing` | Growth Chamber | Yes | Yes | Yes | No |
| `drilling` | Drilling Rig | No | Required | Required | No |
| `colliding` | Particle Collider | Yes | No | Yes | No |

All types start with `actualgenerators:`. A machine never runs a recipe with an input or output it does not support.

## Crushing

```json
{
  "type": "actualgenerators:crushing",
  "ingredient": { "tag": "c:ores/tin" },
  "count": 1,
  "result": { "id": "mymod:tin_dust", "count": 2 },
  "ticks": 100,
  "ore": true
}
```

`count`, `ticks` and `ore` are optional. Without `ticks`, the recipe uses `resonance_crusher.ticksPerOperation` from the config.

Set `ore` to `true` for ores. A calibrated crusher then takes less time and energy for the recipe and gives no extra results.

## All Other Types

```json
{
  "type": "actualgenerators:refining",
  "ingredients": [
    { "item": "minecraft:sugar", "count": 1 }
  ],
  "fluid_ingredients": [
    { "tag": "minecraft:water", "amount": 250 }
  ],
  "results": [],
  "fluid_results": [
    { "id": "actualgenerators:ethanol", "amount": 125 }
  ],
  "ticks": 100
}
```

An ingredient has an `item` or a `tag`. A fluid ingredient has a `fluid` or a `tag`, and its amount is in mB. Only
`blast_smelting` requires `ingredients` and `results`. In other types, you can leave out empty lists. `ticks` is 400 by
default for `blast_smelting` and 100 for the others.

Some types have an extra field:

| Field | Type | Meaning |
|---|---|---|
| `heat` | `blast_smelting` | Required heat level, 1 by default. The Crude Blast Furnace reaches <Number of="crude_blast_furnace.heat" unit="">1</Number>, copper coils <Number of="electric_blast_furnace.copperCoilHeat" unit="">2</Number> and constantan coils <Number of="electric_blast_furnace.constantanCoilHeat" unit="">3</Number>. |
| `beam` | `colliding` | The energy the particles collide at, in TeV. It sets their speed: 1 is 0.066 c, 2 is 0.103 c, 7 is 0.132 c and 14 is 0.198 c. The particle reaches it at the end of `ticks`. Every value a recipe uses becomes a step of the slider. The default is 0, which works at any speed. The small ring reaches <Number of="particle_collider.topBeam[0]" unit="TeV">2 TeV</Number>, the middle one <Number of="particle_collider.topBeam[1]" unit="TeV">7 TeV</Number> and the large one <Number of="particle_collider.fullSpeed" unit="TeV">12,200,000,000,000,000 TeV</Number>. |
| `outcome` | `colliding` | `items` by default. The other two are explained under Collisions below. |
| `vein` | `drilling` | How common the ore is and in which dimensions. Required. |

If the hatches hold the inputs of several recipes, the recipe with the most different inputs runs first. This does not
apply to the blast furnaces.

## Collisions

With `"outcome": "break_up"`, a recipe has no ingredients of its own. At its `beam`, it uses up the ingredients of any
slower recipe, and the results of the `break_up` recipe come out. With `"outcome": "black_hole"`, a recipe has no results. A black
hole opens in the ring when it is done.

```json
{
  "type": "actualgenerators:colliding",
  "beam": 12200000000000000,
  "outcome": "break_up",
  "results": [
    { "id": "actualgenerators:quark_glue", "count": 64 }
  ],
  "ticks": 6000
}
```

## Drilling

```json
"vein": {
  "weight": 10,
  "dimensions": ["minecraft:overworld"]
}
```

A higher weight puts the ore under more chunks. Adding or removing a drilling recipe changes the ores under existing
chunks, too. Players can craft an Ore Map for each new ore without another recipe.

## Ore Maps

`data/actualgenerators/recipe/ore_map.json` is the recipe for all Ore Maps. Change `base` to use another item instead of
an empty map:

```json
{
  "type": "actualgenerators:ore_map",
  "base": { "item": "minecraft:map" }
}
```

To give a map as loot or as the result of another recipe, set its component:

```json
{
  "id": "actualgenerators:ore_map",
  "components": {
    "actualgenerators:ore": "minecraft:raw_iron"
  }
}
```

## Hatches

`actualgenerators:hatch_shaped` and `hatch_shapeless` use the format of normal crafting recipes. A hatch crafted this way
keeps the fluid and the name of the hatch used in the recipe.
