---
navigation:
  title: "Blockversetzer: Fluide"
  parent: world/index.md
  position: 12
translated_from: "be174dd3"
---

# Blockversetzer: Fluide

Klicke im Fenster eines [Blockversetzers](block-shifter.md) auf den Knopf **Fluide**, damit er auch Fluide sammelt. Am Anfang ist
er ausgeschaltet.

Der Blockversetzer sammelt dann in jedem Modus alle Quellblöcke in seiner Zone, zum Beispiel Wasser und Lava. Jeder Quellblock
füllt einen Eimer in den ersten Tank. Das dauert so lange und kostet so viel Energie wie bei einer [Pumpe](pump.md) im Modus
**Leeren**.

- **Setzen** und **Tauschen** setzen an die Stelle jedes Quellblocks einen Block aus den Eingabeslots.
- Blöcke, in denen Wasser steht, werden trocken.
- Fließende Fluide bleiben, wo sie sind.

Um nur ein bestimmtes Fluid zu sammeln, füge es zum [Filter](index.md) im ersten Filterslot hinzu.

Ist **Fluide** ausgeschaltet, ersetzt **Setzen** die Quellblöcke, und das Fluid ist verloren.

## Der Tank

Der Tank fasst immer nur ein Fluid. Ist er voll oder enthält er ein anderes Fluid, bleiben die Quellblöcke, wo sie sind, und die
Maschine macht mit den anderen Blöcken weiter.

Rohre und [Logik-Pads](../logic-pads/index.md) können beide Tanks auf jeder Seite leeren.

## Siehe auch

- [Pumpe](pump.md)
- [Blockversetzer: Werkzeuge](block-shifter-tools.md)
- [Seiten und automatische Ausgabe](../machines/sides.md)
