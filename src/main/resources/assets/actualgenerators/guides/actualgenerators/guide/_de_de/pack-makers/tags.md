---
navigation:
  title: Tags
  parent: pack-makers/index.md
  position: 30
translated_from: "baf4403e"
---

# Tags

## Gemeinsame Material-Tags

Die Rezepte nehmen jedes Item in diesen Tags an. Nur die Rezepte, die einen Block wieder in einzelne Items zerlegen, verlangen
den Block dieser Mod.

| Material | Item-Tags |
|---|---|
| Blei, Nickel, Silber, Wolfram, Aluminium | `c:ores/lead`, `c:raw_materials/lead`, `c:dusts/lead`, `c:ingots/lead`, `c:storage_blocks/lead`, `c:storage_blocks/raw_lead` und ebenso für die anderen |
| Salz | `c:ores/salt`, `c:dusts/salt`, `c:storage_blocks/salt` |
| Stahl, Konstantan, Darmstadtium | `c:ingots/steel`, `c:ingots/constantan`, `c:ingots/darmstadtium` |
| Darmstadtium, Lonsdaleit | `c:nuggets/darmstadtium`, `c:storage_blocks/darmstadtium`, `c:gems/lonsdaleite`, `c:nuggets/lonsdaleite`, `c:storage_blocks/lonsdaleite` |
| Eisen, Kupfer, Gold, Kohle, Kalzit | `c:dusts/iron` und ebenso für die anderen |
| Silizium | `c:silicon` |

Wolframit nutzt die Tags mit `tungsten`, Bauxit die Tags mit `aluminum`.

Die Fluid-Tags sind `c:ethanol`, `c:ethylene`, `c:brine` und `c:experience`. Ein Erfahrungspunkt entspricht
<Number of="arc_pylon.experienceMillibuckets" unit="mB">20 mB</Number> Flüssiger Erfahrung.

Die Rezepte für Thermalschlamm, Diamanten, Smaragde und Lapislazuli verwenden nicht `c:brine`. Sie verwenden
`actualgenerators:thermal_brine`.

## Tags, die Maschinen beeinflussen

Diese Tags beginnen mit `actualgenerators:`.

| Block-Tag | Wirkung |
|---|---|
| `photovore_food` | Lichtquellen, die der Photovore verbraucht |
| `photovore_food/rich`, `photovore_food/precious` | Lichtquellen, die mehr Energie liefern. Sie müssen auch in `photovore_food` stehen. |
| `heating_coils` | Blöcke, die im Elektrischen Hochofen als Spulen zählen. Blöcke, die du hinzufügst, haben die Hitze von Kupfer-Heizspulen. |
| `tesla_core` | Blöcke, die innerhalb der Spulen der Tesla-Anlage erlaubt sind. Standardmäßig alle Kupferblöcke. |
| `block_shifter_refused` | Blöcke, die der Blockversetzer weder abbaut noch setzt. Enthält `c:relocation_not_supported`. |
| `harvested_at_full_age` | Pflanzen, die die Erntemaschine beim höchsten `age` erntet und neu pflanzt. Standardmäßig Netherwarzen und Kakao. Pflanzen, deren Klasse von Minecrafts `CropBlock` erbt, brauchen dieses Tag nicht. |
| `harvested_as_column` | Pflanzen, die die Erntemaschine bis auf den untersten Block abschneidet. Standardmäßig Zuckerrohr, Kaktus und Bambus. |
| `black_hole_immune` | Blöcke, die ein Schwarzes Loch nicht zerstört. Enthält `minecraft:wither_immune`. Unzerstörbare Blöcke brauchen dieses Tag nicht. Dasselbe gilt für Blöcke, die mindestens so explosionsfest sind wie Grundgestein. |
| `pad_host_stand_ins` | Vorübergehende Blöcke, die eine andere Mod setzt, während sie einen Block bewegt. Logik-Pads bleiben an ihnen befestigt. |

| Anderes Tag | Wirkung |
|---|---|
| `compressed_diamond`, `double_compressed_diamond`, `triple_compressed_diamond` (Items) | Blöcke, die in jedem Rezept als Komprimierte Diamanten dieser Mod zählen. Standardmäßig die von AllTheCompressed, Compressed Blocks und Compressium. Füge einen Block nur hinzu, wenn er aus neun Stück der vorherigen Stufe besteht. |
| `blast_fuel` (Items) | Brennstoff für den Einfachen Hochofen. Das Item braucht außerdem eine Brenndauer. |
| `endless_in_large_pools` (Fluide) | Fluide, die eine Pumpe aus einem großen Becken entnimmt, ohne dass es leerer wird. Standardmäßig Wasser und Lava. |
| `thermal_brine` (Fluide) | Solen für Thermalschlamm und für Diamanten, Smaragde und Lapislazuli in der Kristallzuchtkammer. Standardmäßig nur die Thermalsole dieser Mod. |
| `purified` (Effekte) | Effekte, die das Reinigungsmodul entfernt |
| `black_hole_immune` (Entities) | Entities, die ein Schwarzes Loch weder anzieht noch zerstört |

## Siehe auch

- [Metalle anderer Mods](../materials/other-mods.md)
- [Rezeptarten](recipe-types.md)
