---
navigation:
  title: Generatoren
  icon: actualgenerators:corrosion_cell
  position: 30
translated_from: "104359bf"
---

# Generatoren

Jeder Generator nutzt eine andere Energiequelle. Die meisten bestehen aus einem einzelnen Block. Die letzten beiden in
der Tabelle sind [Multiblöcke](../multiblocks/index.md).

Fang mit der [Korrosionszelle](corrosion-cell.md) an. Sie ist günstig und benötigt nur Kupferblöcke.

## Generatoren im Vergleich

Der Ertrag gilt für Generatoren ohne Upgrades.

| Generator | Energiequelle | Ertrag | Upgrades |
|---|---|---|---|
| [Korrosionszelle](corrosion-cell.md) | Kupferblöcke, die oxidieren | <Number of="corrosion_cell.energyPerTick" unit="FE/t" /> | Alle |
| [Hydrostatischer Generator](hydrostatic-generator.md) | Eine Wassersäule | Bis zu <Number of="hydrostatic_generator.energyPerColumnBlock * hydrostatic_generator.maxColumn" unit="FE/t" /> | Energie |
| [Photovore](photovore.md) | Lichtquellen | <Number of="photovore.energyPerLightLevel * 14 / photovore.grazeTicks" /> bis <Number of="photovore.energyPerLightLevel * 15 * photovore.preciousPermille / 1000 / photovore.grazeTicks" unit="FE/t" /> | Alle |
| [Aufpralldynamo](impact-dynamo.md) | Fallende Blöcke | Bis zu <Number of="impact_dynamo.energyPerBlockFallen * impact_dynamo.maxFallDistance" unit="FE" /> pro Block | Energie |
| [Spawner-Siphon](spawner-siphon.md) | Ein Spawner | <Number of="spawner_siphon.energyPerSpawn * 4 / 500" unit="FE/t" /> | Energie |
| [Verzauberungsbrenner](enchantment-combustor.md) | Verzauberte Items | <Number of="enchantment_combustor.energyPerEnchantmentLevel / enchantment_combustor.ticksPerItem" unit="FE/t" /> pro Verzauberungsstufe | Alle außer Stapel |
| [Geothermischer Spaltzapfer](geothermal-fissure-tap.md) | Hitze unter dem Chunk | <Number of="floor(geothermal_tap.energyPerTickAt15x15 * 25 * 25 / 225 / 225)" /> bis <Number of="geothermal_tap.energyPerTickAt15x15" unit="FE/t" /> | Keine |
| [Tesla-Anlage](tesla-array.md) | Freier Himmel und Wetter | <Number of="tesla_array.energyPerCoil * 56" /> bis <Number of="tesla_array.energyPerCoil * 3408" unit="FE/t" />, bei Regen und Gewitter mehr | Keine |

## Die Energie nutzen

Generatoren, die nur aus einem Block bestehen, geben Energie an allen Seiten aus. Schalte in der
[Seitenkonfiguration](../machines/sides.md) **Auto-Ausgang** ein, um eine Maschine direkt neben dem Generator zu
versorgen. Für weiter entfernte Maschinen verwendest du Kabel oder [Logik-Pads](../tutorials/powering-machines.md).

Multiblöcke geben Energie über eine Energie-Ausgabeluke aus.

## Aufwärmen

Der Hydrostatische Generator, der Aufpralldynamo, der Spawner-Siphon, der Geothermische Spaltzapfer und die Tesla-Anlage
müssen sich erst aufwärmen.

Sie beginnen mit <Number of="machines.generatorWarmupFloor * 100" unit="%" /> ihres vollen Ertrags. Nach
<Number of="machines.overclockRampTicks" unit="Ticks" /> Betrieb erreichen sie 100%. Wenn ein Generator stillsteht,
kühlt er wieder ab.
