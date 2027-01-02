---
navigation:
  title: Max
  parent: logic-pads/index.md
  position: 50
translated_from: "422515ea"
---

# Max

**Max** legt fest, wie viel von jedem Item ein Block enthalten soll. **In** und **Out** haben je einen eigenen Wert. Im Feld
**Out** heißt er **Behält**.

| Feld | Wirkung |
|---|---|
| **In** | Das Pad füllt den Block nicht weiter, sobald er so viel von einem Item enthält. |
| **Out** | Das Pad lässt so viel von jedem Item im Block und sendet den Rest. |

Mit 0 ist der Wert ausgeschaltet.

## Beispiele

- **Max 1 bei In** gibt einer Maschine genau einen Katalysator und nie einen zweiten.
- **Max 64 bei In** hält in einer Truhe immer 64 von jedem Item vorrätig.
- **Behält 16 bei Out** lässt immer 16 von jedem Item in der Truhe.

Gezählt wird der Inhalt des ganzen Blocks hinter dem Pad, nicht nur ein Slot. Fluide und Chemikalien werden in Eimern
gezählt. Für Energie gibt es diesen Wert nicht.

Sind an einem Pad **In** und **Out** eingeschaltet, stelle **Behält** höher ein als **Max**. Dann sendet das Pad nie zurück,
was es empfangen hat.

## Siehe auch

- [Filter](filters.md) können für ein einzelnes Item ein anderes Max festlegen.
- [Eine Truhe mit Vorrat](../tutorials/stocked-chest.md)
