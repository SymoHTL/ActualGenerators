---
navigation:
  title: Speicherringe
  parent: storage/index.md
  icon: actualgenerators:steel_storage_ring
  position: 45
item_ids:
  - actualgenerators:steel_storage_ring
  - actualgenerators:tungsten_storage_ring
  - actualgenerators:darmstadtium_storage_ring
  - actualgenerators:exotic_matter_storage_ring
item_sections:
  types: [steel_storage_ring, tungsten_storage_ring, darmstadtium_storage_ring, exotic_matter_storage_ring]
translated_from: "7d76d1c4"
---

# Speicherringe

Speicherringe vervielfachen das Fassungsvermögen eines [Fluxtresors](flux-vault.md), eines
[Schichttanks](stratum-tank.md) oder eines [Depots](depot.md). Sie bilden ein Band rings um die Wände.

<Multiblock id="storage_rings">
  <BlockAnnotationTemplate id="actualgenerators:steel_storage_ring">
    Das Band verläuft in der mittleren Ebene durch alle vier Wände.
  </BlockAnnotationTemplate>
</Multiblock>

## <a name="types" />Arten

| Speicherring | Fassungsvermögen |
|---|---|
| <ItemLink id="steel_storage_ring" /> | ×<Number of="stores.ringFactors[0]" /> |
| <ItemLink id="tungsten_storage_ring" /> | ×<Number of="stores.ringFactors[1]" /> |
| <ItemLink id="darmstadtium_storage_ring" /> | ×<Number of="stores.ringFactors[2]" /> |
| <ItemLink id="exotic_matter_storage_ring" /> | Zu viel |

## Das Band bauen

| Größe | Speicherringe |
|---|---|
| 3×3×3 | 8 |
| 5×5×5 | 16 |
| 7×7×7 | 24 |
| 9×9×9 | 32 |

**Bauen** und **Umbauen** verwenden die Speicherringe in deinem Inventar, wenn sie für das ganze Band reichen. Dafür
brauchst du genug Ringe einer einzigen Art.

Du kannst Ringe auch von Hand einsetzen. Nimm einen Speicherring in die Hand, schleiche und klicke mit rechts auf einen
Block in der mittleren Ebene der Wände. Der Ring ersetzt den Block. So kannst du auch einen Ring durch einen besseren
ersetzen.

## Regeln

- Das Band muss geschlossen sein. Ein Band mit einer Lücke hat keine Wirkung, aber du kannst das Lager weiter benutzen.
- Wenn du Arten mischst, zählt der schwächste Ring.

## Speicherringe entfernen

Du verlierst nichts, wenn du einen Ring entfernst. Ist ein Schichttank oder ein Depot danach zu voll, bleibt der Inhalt
trotzdem erhalten. Es kommt nur nichts Neues hinein, bis wieder Platz ist. Ein Fluxtresor versiegelt die Energie, die
nicht mehr hineinpasst. Du kannst sie wieder nutzen, sobald das Band geschlossen ist.

**Baue den Controller eines Fluxtresors mit versiegelter Energie nicht ab.** Du verlierst alle Energie, die nicht in die
Kristalle passt.

## Herstellung

<Row>
<RecipeFor id="steel_storage_ring" />
<RecipeFor id="tungsten_storage_ring" />
</Row>
<Row>
<RecipeFor id="darmstadtium_storage_ring" />
<RecipeFor id="exotic_matter_storage_ring" />
</Row>

Für den letzten Ring brauchst du [Exotische Materie](../materials/exotic-matter.md). Sie stammt aus einem Schwarzen
Loch.

## Siehe auch

- [Lager-Erweiterungen](add-ons.md)
- [Lager](index.md)
- [Größe ändern und abbauen](../multiblocks/resizing.md)
