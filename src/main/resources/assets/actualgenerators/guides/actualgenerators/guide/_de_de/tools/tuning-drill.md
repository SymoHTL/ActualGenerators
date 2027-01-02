---
navigation:
  title: Stimmbohrer
  parent: tools/index.md
  icon: actualgenerators:tuning_drill
  position: 40
item_ids:
  - actualgenerators:tuning_drill
translated_from: "d568a5a2"
---

# Stimmbohrer

Der Stimmbohrer ist eine elektrische Spitzhacke, die auch als Schaufel funktioniert. Er kann mehrere Blöcke auf einmal abbauen. Er
benötigt einen [Fluxkristall](index.md).

<ItemImage id="tuning_drill" scale="4" />

## Modi

Wähle den Modus in den Einstellungen (<KeyBind id="key.actualgenerators.gear" />).

- **1x1**: Du baust einen Block ab.
- **3x3**: Du baust auch die 8 Blöcke darum herum ab. Truhen, Maschinen und Blöcke, die viel härter sind als der abgebaute,
  bleiben stehen.
- **Ader**: Du baust bis zu <Number of="gear.veinBlocks" /> zusammenhängende Erzblöcke ab.

Ein Umriss zeigt, welche Blöcke der Bohrer abbaut. Schleiche, um in jedem Modus nur einen Block abzubauen.

## Abstimmung

Je mehr Blöcke einer Art du abbaust, desto schneller baut der Bohrer diese Art ab. Nach <Number of="gear.tuningBlocks" /> Blöcken
derselben Art baut er sie um <Number of="gear.tuningGain / 10" />% schneller ab. Er merkt sich bis zu <Number of="gear.tuningKinds" /> Blockarten.

## Fluxkristalle

| Kristall | Abbaustufe | Abbaugeschwindigkeit | Modul-Slots |
|---|---|---|---|
| Blei | Eisen | <Number of="gear.miningSpeed[0]" /> | <Number of="gear.toolSlots[0]" /> |
| Nickel | Diamant | <Number of="gear.miningSpeed[1]" /> | <Number of="gear.toolSlots[1]" /> |
| Silber | Diamant | <Number of="gear.miningSpeed[2]" /> | <Number of="gear.toolSlots[2]" /> |
| Lithium | Netherit | <Number of="gear.miningSpeed[3]" /> | <Number of="gear.toolSlots[3]" /> |
| Darmstadtium | Netherit | <Number of="gear.miningSpeed[4]" /> | <Number of="gear.toolSlots[4]" /> |

Eine Netheritspitzhacke hat eine Abbaugeschwindigkeit von 9, mit Effizienz V sind es 35. Effizienz wirkt auch beim Stimmbohrer.

## Herstellung

<RecipeFor id="tuning_drill" />

## Siehe auch

- [Werkzeugmodule](tool-modules.md)
- [Fluxkristalle](../storage/flux-crystals.md)
