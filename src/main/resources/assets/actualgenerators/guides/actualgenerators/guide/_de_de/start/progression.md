---
navigation:
  title: Was du als Nächstes baust
  parent: start/index.md
  icon: actualgenerators:tesla_array
  position: 40
translated_from: "729898b2"
---

# Was du als Nächstes baust

Jede Etappe liefert dir die Materialien für die nächste.

| Etappe | Was du baust | Was du bekommst |
|---|---|---|
| 1 | [Einfacher Hochofen](../multiblocks/crude-blast-furnace.md) | Stahl und Maschinengehäuse |
| 2 | [Resonanzbrecher](../multiblocks/resonance-crusher.md), deine ersten [Generatoren](../generators/index.md), [Logik-Pads](../logic-pads/index.md) | Mehr Barren aus Erzen, Energie, kabelloser Transport |
| 3 | [Elektrischer Hochofen](../multiblocks/electric-blast-furnace.md) | Silizium, Konstantan, Aluminium, Wolfram |
| 4 | [Raffinerie](../multiblocks/refinery.md), [Chemiereaktor](../multiblocks/chemical-reactor.md) | Polymer aus Zucker, Leiterplatten |
| 5 | [Geothermischer Spaltzapfer](../generators/geothermal-fissure-tap.md), [Kristallzuchtkammer](../multiblocks/growth-chamber.md) | Thermalsole, Lithiumcarbonat, Kristalle |
| 6 | [Bohranlage](../multiblocks/drilling-rig.md) | Erze aus dem Grundgestein |
| 7 | [Teilchenbeschleuniger](../multiblocks/particle-collider.md) | Darmstadtium für Ultimative Stufen-Upgrades, Quarkkleber |
| 8 | [Tesla-Anlage](../generators/tesla-array.md) | Der Generator für das Endgame |

Für die Tesla-Anlage brauchst du keinen Teilchenbeschleuniger.

## Vorbereitung auf Etappe 3

Der kleinste Elektrische Hochofen verbraucht bis zu <Number of="3 * energy_tiers.energyPerTick[2]" unit="FE/t" />. Eine
Korrosionszelle erzeugt nur <Number of="corrosion_cell.energyPerTick" unit="FE/t" />. Baue deshalb zuerst einen stärkeren
Generator:

- Ein [Spawner-Siphon](../generators/spawner-siphon.md) erzeugt
  <Number of="spawner_siphon.energyPerSpawn * 4 / 500" unit="FE/t" /> aus einem normalen Spawner.
- Ein [Verzauberungsbrenner](../generators/enchantment-combustor.md) erzeugt
  <Number of="enchantment_combustor.energyPerEnchantmentLevel" unit="FE" /> pro Verzauberungsstufe eines Items.

## Siehe auch

- [Anleitungen](../tutorials/index.md)
- [Generatoren im Vergleich](../generators/index.md)
