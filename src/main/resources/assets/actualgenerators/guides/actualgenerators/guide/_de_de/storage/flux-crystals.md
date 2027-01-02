---
navigation:
  title: Fluxkristalle
  parent: storage/index.md
  icon: actualgenerators:lead_flux_crystal
  position: 60
item_ids:
  - actualgenerators:lead_flux_crystal
  - actualgenerators:nickel_flux_crystal
  - actualgenerators:silver_flux_crystal
  - actualgenerators:lithium_flux_crystal
  - actualgenerators:darmstadtium_flux_crystal
translated_from: "d38a1cc1"
---

# Fluxkristalle

Fluxkristalle sind Batterien zum Mitnehmen. Es gibt fünf Arten.

| Kristall | Fassungsvermögen | Übertragung |
|---|---|---|
| <ItemLink id="lead_flux_crystal" /> | <Number of="lead_flux_crystal.capacity" unit="FE" /> | <Number of="lead_flux_crystal.transferRate" unit="FE/t" /> |
| <ItemLink id="nickel_flux_crystal" /> | <Number of="nickel_flux_crystal.capacity" unit="FE" /> | <Number of="nickel_flux_crystal.transferRate" unit="FE/t" /> |
| <ItemLink id="silver_flux_crystal" /> | <Number of="silver_flux_crystal.capacity" unit="FE" /> | <Number of="silver_flux_crystal.transferRate" unit="FE/t" /> |
| <ItemLink id="lithium_flux_crystal" /> | <Number of="lithium_flux_crystal.capacity" unit="FE" /> | <Number of="lithium_flux_crystal.transferRate" unit="FE/t" /> |
| <ItemLink id="darmstadtium_flux_crystal" /> | <Number of="darmstadtium_flux_crystal.capacity" unit="FE" /> | <Number of="darmstadtium_flux_crystal.transferRate" unit="FE/t" /> |

## Laden

Lade Kristalle in einem [Kristalllader](../machines/crystal-charger.md). Ladegeräte aus anderen Mods funktionieren auch.

Kristalle derselben Art lassen sich stapeln, wenn sie gleich stark geladen sind.

## Verwendung

- Sie versorgen deine [Werkzeuge und die Lichtbogenrüstung](../tools/index.md) mit Energie. Ein besserer Kristall macht
  sie auch stärker.
- Ein [Fluxkoppler](flux-coupler.md) lädt mit ihnen die Items in deinem Inventar.
- Ein [Fluxtresor](flux-vault.md) lagert mit ihnen große Mengen Energie.

## Herstellung

Blei ist die erste Art. Für jeden anderen Kristall brauchst du zwei Kristalle der vorherigen Art. Du kannst bessere
Kristalle auch in einer [Kristallzuchtkammer](../multiblocks/growth-chamber.md) züchten. Bei der Herstellung geht die
Energie in den Kristallen verloren. Verwende deshalb leere Kristalle.

<Row>
<RecipeFor id="lead_flux_crystal" />
<RecipeFor id="nickel_flux_crystal" />
</Row>
<Row>
<RecipeFor id="silver_flux_crystal" />
<RecipeFor id="lithium_flux_crystal" />
</Row>
<RecipeFor id="darmstadtium_flux_crystal" />

## Siehe auch

- [Werkzeuge kabellos laden](../tutorials/wireless-charging.md)
- [Kristalllader](../machines/crystal-charger.md)
