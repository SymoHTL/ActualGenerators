---
navigation:
  title: Schwarzes Loch
  parent: multiblocks/index.md
  icon: actualgenerators:exotic_matter
  position: 110
translated_from: "07ee54c9"
---

# Schwarzes Loch

Ein Schwarzes Loch ist die einzige Quelle für <ItemLink id="exotic_matter" />. Es zerstört alles um sich herum. Bereite
dich gut vor, bevor du eines erzeugst.

1. Erzeuge ein Schwarzes Loch im größten [Teilchenbeschleuniger](particle-collider.md).
2. Fange das Schwarze Loch mit einer [Eindämmungszelle](containment-cell.md) ein.
3. Schieße Verbundkiesel knapp am Schwarzen Loch vorbei, um [Exotische Materie](../materials/exotic-matter.md) herzustellen.

Baue den Beschleuniger weit weg von deiner Basis. Das Schwarze Loch erscheint im Detektor und zerstört die Blöcke um
sich herum.

## Das freie Schwarze Loch

Ein Schwarzes Loch, das nicht in einer Zelle steckt, zerstört alle Blöcke in seiner Reichweite. Die Reichweite wächst
alle <Number of="black_hole.ticksPerBlock" unit="Ticks" /> um einen Block und erreicht höchstens
<Number of="black_hole.reach" unit="Blöcke" />. Zerstörte Blöcke lassen nichts fallen. Auch Items in
zerstörten Truhen sind verloren.

Das Schwarze Loch zieht Items, Kreaturen und Spieler im Umkreis von <Number of="black_hole.pullRange" unit="Blöcken" />
an. Items, die es berühren, werden zerstört. Kreaturen und Spieler sterben. Fliegende Spieler im Kreativmodus werden
nicht angezogen.

Es verschont unzerstörbare Blöcke wie Grundgestein und Blöcke, die sein Besitzer nicht abbauen darf. Gräber anderer
Mods, Exotische Materie und Eindämmungszellen verschont es ebenfalls. Obsidian wird zerstört.

Ein Schwarzes Loch, das zu viel auf einmal verschlingt, fällt in sich zusammen und verschwindet:

- Es ist von massivem Gestein umgeben. An der Oberfläche reichen die Blöcke dafür nicht aus.
- Es hat eine Größe von 100%, und mehr als <Number of="black_hole.overfedAtMost" unit="Items" /> werden hineingeworfen.

## Größe

Ein neues Schwarzes Loch hat eine Größe von <Number of="black_hole.bornSize" unit="%" />. Es kann bis auf 100% wachsen.

| Ereignis | Größe |
|---|---|
| Das Schwarze Loch zerstört einen Block oder ein Item | +<Number of="black_hole.sizePerBlockOrItem" unit="%" /> |
| Ein Verbundkiesel fällt hinein | +<Number of="black_hole.pebbleEaten" unit="%" /> |
| Ein Verbundkiesel zerbricht | -<Number of="black_hole.pebbleSplitLeast" unit="%" /> bis -<Number of="black_hole.pebbleSplitMost" unit="%" /> |
| Alle <Number of="black_hole.ticksPerPercentLost" unit="Ticks" /> | -1% |

Unter <Number of="black_hole.fadesBelow" unit="%" /> verschwindet das Schwarze Loch. Ein neues Schwarzes Loch, das
nicht gefüttert wird, hält etwa
<Number of="floor((black_hole.bornSize - black_hole.fadesBelow) * black_hole.ticksPerPercentLost / 72000 + 0.5)" unit="Stunden" />.
Die Zeit läuft nur, solange sein Chunk geladen ist.

## Echte Schwarze Löcher

- Das Licht der einfallenden Materie drückt andere Materie weg. Deshalb kann ein Schwarzes Loch nur eine begrenzte Menge
  auf einmal aufnehmen. Das ist die Eddington-Grenze.
- Ein Schwarzes Loch verliert von selbst langsam an Masse. Das nennt man Hawking-Strahlung.
