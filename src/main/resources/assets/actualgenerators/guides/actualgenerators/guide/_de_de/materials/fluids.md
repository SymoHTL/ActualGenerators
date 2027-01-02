---
navigation:
  title: Fluide
  parent: materials/index.md
  icon: actualgenerators:corium_bucket
  position: 32
item_ids:
  - actualgenerators:thermal_brine_bucket
  - actualgenerators:thermal_sludge_bucket
  - actualgenerators:corium_bucket
  - actualgenerators:ethanol_bucket
  - actualgenerators:ethylene_bucket
  - actualgenerators:drilling_mud_bucket
  - actualgenerators:liquid_experience_bucket
item_sections:
  corium: [corium_bucket]
translated_from: "14f2f5fa"
---

# Fluide

Diese Fluide sind Zutaten für Rezepte in Multiblöcken. Du kannst sie mit Rohren, [Logik-Pads](../logic-pads/index.md) oder
Eimern bewegen.

| Fluid | Quelle | Verwendet für |
|---|---|---|
| <ItemLink id="thermal_brine_bucket" /> | <ItemLink id="geothermal_tap" /> | Kristalle und Edelsteine züchten, <ItemLink id="lithium_carbonate" />, Thermalschlamm |
| <ItemLink id="thermal_sludge_bucket" /> | <ItemLink id="refinery" />, aus Thermalsole | Corium, Schwarzpulver |
| <ItemLink id="corium_bucket" /> | <ItemLink id="chemical_reactor" />, aus Thermalschlamm | <ItemLink id="lonsdaleite" /> |
| <ItemLink id="ethanol_bucket" /> | <ItemLink id="refinery" />, aus Zucker oder Feldfrüchten und Wasser | Ethylen, Drachenatem |
| <ItemLink id="ethylene_bucket" /> | <ItemLink id="refinery" />, aus Ethanol | <ItemLink id="polymer" /> |
| <ItemLink id="drilling_mud_bucket" /> | <ItemLink id="chemical_reactor" />, aus Tonklumpen und Wasser | <ItemLink id="drilling_rig" /> |
| <ItemLink id="liquid_experience_bucket" /> | <ItemLink id="arc_pylon" />, aus den Kreaturen, die er tötet | Deine Erfahrung, Erfahrungsfläschchen |

## <a name="corium" />Corium

<ItemImage id="corium_bucket" scale="3" />

Der [Chemiereaktor](../multiblocks/chemical-reactor.md) macht aus 1 Eimer Thermalschlamm 1 Eimer Corium. Corium ist heißer
als Lava.

**Steig nicht in Corium.** Es verursacht <Number of="corium.damagePerHit" unit="Schaden" /> pro Treffer, Lava dagegen
nur 4. Es zerstört auch Items, die hineinfallen. Feuerresistenz schützt dich.

Corium gibt es wirklich. Es entsteht, wenn der Kern eines Atomreaktors schmilzt.

## Siehe auch

- [Raffinerie](../multiblocks/refinery.md)
- [Chemiereaktor](../multiblocks/chemical-reactor.md)
