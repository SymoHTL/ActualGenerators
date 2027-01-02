---
navigation:
  title: Erzvorkommen
  parent: pack-makers/index.md
  position: 40
translated_from: "b5b624de"
---

# Erzvorkommen

Mit einem Datenpaket kannst du jedes [Erz](../materials/ores.md) verschieben, ändern oder entfernen. Änderungen wirken sich nur
auf neue Chunks aus.

Die Dateien heißen `lead_ore`, `nickel_ore`, `silver_ore`, `wolframite_ore`, `bauxite_ore` und `rock_salt`.

| Ziel | Datei in `data/actualgenerators/` |
|---|---|
| Ein Erz entfernen oder seine Biome ändern | `neoforge/biome_modifier/lead_ore.json` |
| Die Höhe oder die Zahl der Adern pro Chunk ändern | `worldgen/placed_feature/lead_ore.json` |
| Die Größe der Adern ändern | `worldgen/configured_feature/lead_ore.json` |

Wolframiterz hat eine zweite Art von Adern. Ändere auch `wolframite_ore_buried`.

## Ein Erz entfernen

Ersetze seinen Biome Modifier durch diese Datei:

```json
{
  "type": "neoforge:none"
}
```

Die [Bohranlage](../multiblocks/drilling-rig.md) fördert das Erz weiterhin. Um das zu verhindern, entferne auch sein
Bohrrezept, zum Beispiel `data/actualgenerators/recipe/drilling/lead.json`.

## Die Biome ändern

So sieht der Biome Modifier von Bleierz standardmäßig aus:

```json
{
  "type": "neoforge:add_features",
  "biomes": "#minecraft:is_overworld",
  "features": "actualgenerators:lead_ore",
  "step": "underground_ores"
}
```

Adern ersetzen nur Blöcke in den Tags `minecraft:stone_ore_replaceables` und `minecraft:deepslate_ore_replaceables`. Soll ein
Erz in einem anderen Gestein vorkommen, ändere `targets` im Configured Feature.

## Die Höhe ändern

Das Placed Feature von Bleierz enthält diese Einträge:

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

`count` ist die Zahl der Adern pro Chunk. Mit `trapezoid` ist das Erz in der Mitte des Höhenbereichs am häufigsten.
