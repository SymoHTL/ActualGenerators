---
navigation:
  title: Fluxtresor
  parent: storage/index.md
  icon: actualgenerators:flux_vault
  position: 20
item_ids:
  - actualgenerators:flux_vault
  - actualgenerators:flux_rack
  - actualgenerators:flux_glass
translated_from: "39dcb808"
---

# Fluxtresor

Der Fluxtresor ist ein Multiblock, der große Mengen FE lagert. Sein Fassungsvermögen hängt von den
[Fluxkristallen](flux-crystals.md) in ihm ab.

<Multiblock id="flux_vault">
  <BlockAnnotationTemplate id="actualgenerators:flux_vault">
    Der Controller. Klicke mit rechts darauf, um das Fenster zu öffnen.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:flux_rack">
    Fasst 4 Fluxkristalle.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:flux_glass">
    Die Wände können aus Fluxglas oder Druckgehäuse bestehen.
  </BlockAnnotationTemplate>
</Multiblock>

## Bauen

1. Setze den Controller, öffne ihn und wechsle zum Reiter **Bauen**. Dort stehen die Blöcke, die noch fehlen.
2. Klicke auf das Auge, um eine Vorschau der Struktur zu sehen. Mit **Bauen** setzt du die Blöcke aus deinem
   Inventar.
3. Setze eine Energie-Eingabeluke und eine Energie-Ausgabeluke ein. Sie können jedes Druckgehäuse in der obersten oder
   untersten Ebene ersetzen.
4. Lege Fluxkristalle in den Tresor. Ein Knopf im Fenster legt alle Kristalle aus deinem Inventar hinein.

## Größen

Im Tresor speichert ein Kristall <Number of="flux_vault.crystalFactor" />-mal so viel Energie wie in deinem
Inventar. Je mehr Kristalle im Tresor sind, desto mehr speichert jeder von ihnen. Ein Band aus [Speicherringen](storage-rings.md)
vervielfacht das Fassungsvermögen noch einmal.

| Größe | Fluxregale | Mit Blei-Fluxkristallen | Mit Darmstadtium-Fluxkristallen |
|---|---|---|---|
| 3×3×3 | 1 | <Number of="lead_flux_crystal.capacity * flux_vault.crystalFactor * 4 * stores.largestSizeFactor ^ (4 / 1372)" unit="FE" /> | <Number of="darmstadtium_flux_crystal.capacity * flux_vault.crystalFactor * 4 * stores.largestSizeFactor ^ (4 / 1372)" unit="FE" /> |
| 5×5×5 | 27 | <Number of="lead_flux_crystal.capacity * flux_vault.crystalFactor * 108 * stores.largestSizeFactor ^ (108 / 1372)" unit="FE" /> | <Number of="darmstadtium_flux_crystal.capacity * flux_vault.crystalFactor * 108 * stores.largestSizeFactor ^ (108 / 1372)" unit="FE" /> |
| 7×7×7 | 125 | <Number of="lead_flux_crystal.capacity * flux_vault.crystalFactor * 500 * stores.largestSizeFactor ^ (500 / 1372)" unit="FE" /> | <Number of="darmstadtium_flux_crystal.capacity * flux_vault.crystalFactor * 500 * stores.largestSizeFactor ^ (500 / 1372)" unit="FE" /> |
| 9×9×9 | 343 | <Number of="lead_flux_crystal.capacity * flux_vault.crystalFactor * 1372 * stores.largestSizeFactor" unit="FE" /> | <Number of="darmstadtium_flux_crystal.capacity * flux_vault.crystalFactor * 1372 * stores.largestSizeFactor" unit="FE" /> |

1 GFE sind 1.000.000.000 FE, und 1 TFE sind 1.000 GFE. Du kannst verschiedene Kristalle mischen.

## Kristalle herausnehmen

Klicke im Fenster auf einen Kristall, um ihn herauszunehmen. Kristalle aus einem aufgebauten Tresor sind immer leer.
Wenn der Tresor einen Kristall für die gespeicherte Energie benötigt, verbrauche zuerst etwas Energie.

**Baue bei einem geladenen Tresor weder ein Fluxregal noch den Controller ab.** Du verlierst alle Energie, die nicht in
die Kristalle passt. Wände kannst du ohne Verlust abbauen.

Wenn du einen [Speicherring](storage-rings.md) entfernst, wird die Energie versiegelt, die nicht mehr hineinpasst. Du
kannst sie wieder nutzen, sobald das Band geschlossen ist.

## Problemlösung

<Status ids="not_formed" />

## Herstellung

<Row>
<RecipeFor id="flux_vault" />
<RecipeFor id="flux_rack" />
</Row>
<RecipeFor id="flux_glass" />

## Siehe auch

- [Speicherringe](storage-rings.md)
- [Lager](index.md)
- [Multiblöcke bauen](../multiblocks/building.md)
- [Größe ändern und abbauen](../multiblocks/resizing.md)
