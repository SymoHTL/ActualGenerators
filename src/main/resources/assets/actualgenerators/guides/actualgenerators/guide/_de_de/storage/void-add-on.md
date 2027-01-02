---
navigation:
  title: Vernichter-Erweiterung
  parent: storage/add-ons.md
  icon: actualgenerators:void_add_on
  position: 20
item_ids:
  - actualgenerators:void_add_on
translated_from: "25225b7f"
---

# Vernichter-Erweiterung

Die Vernichter-Erweiterung vernichtet ankommende Items oder Fluide, die nicht in ein [Depot](depot.md) oder einen
[Schichttank](stratum-tank.md) passen. So laufen Rohre und Maschinen weiter, wenn das Lager voll ist.

<BlockImage id="void_add_on" scale="4" />

## Modi

| Modus | Funktion |
|---|---|
| **Wenn voll** | Vernichtet ankommende Items oder Fluide, wenn für ihre Sorte kein Platz mehr ist |
| **Über** einer Zahl | Behält so viel von jeder Sorte und vernichtet, was darüber hinaus ankommt |

Lege einen [Filter](../logic-pads/filters.md) in den Slot, um festzulegen, was die Erweiterung vernichten darf. Ohne Filter
darf sie jede Sorte vernichten.

## Was sie nie vernichtet

- Items und Fluide, die schon gelagert sind
- Eine Sorte, die noch nicht gelagert ist. Ein volles Lager nimmt sie gar nicht erst an.
- Items und Fluide, die du von Hand einlagerst

Der Reiter **Statistik** des Lagers zeigt, wie viel vernichtet wurde.

## Herstellung

<RecipeFor id="void_add_on" />

## Siehe auch

- [Lager-Erweiterungen](add-ons.md)
- [Filter](../logic-pads/filters.md)
