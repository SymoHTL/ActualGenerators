---
navigation:
  title: Lichtbogenschneider
  parent: tools/index.md
  icon: actualgenerators:arc_cutter
  position: 50
item_ids:
  - actualgenerators:arc_cutter
translated_from: "cefa711a"
---

# Lichtbogenschneider

Der Lichtbogenschneider ist eine elektrische Axt, die ganze Bäume fällt. Er funktioniert auch als Schere. Er benötigt
einen [Fluxkristall](index.md).

<ItemImage id="arc_cutter" scale="4" />

## Modi

Wähle den Modus in den Einstellungen (<KeyBind id="key.actualgenerators.gear" />).

- **Ganze Bäume**: Du baust einen Stamm ab, und der ganze Baum fällt.
- **Einzelne Stämme**: Du baust nur diesen einen Stamm ab.

Schleiche, um in jedem Modus nur einen Stamm abzubauen.

## Bäume fällen

Ein Stamm kostet so viel Energie wie ein einzelner Block. Laub kostet nichts. Auf einmal fällst du höchstens
<Number of="gear.cutterMostLogs" /> Stämme.

Bei großen Bäumen dauert das einen Moment. Behalte den Lichtbogenschneider in der Hand, bis der Baum weg ist. Wenn du zu
früh aufhörst oder die Energie ausgeht, baue einen weiteren Stamm ab, um weiterzumachen.

**Vorsicht bei Holzhäusern direkt am Laub.** Der Lichtbogenschneider fällt womöglich auch Stämme derselben Holzart, die
das Laub berühren.

Riesenpilze im Nether baut er nur Block für Block ab.

## Fluxkristalle

| Kristall | Abbaustufe | Abbaugeschwindigkeit | Modul-Slots |
|---|---|---|---|
| Blei | Eisen | <Number of="gear.miningSpeed[0]" /> | <Number of="min(gear.toolSlots[0], 4)" /> |
| Nickel | Diamant | <Number of="gear.miningSpeed[1]" /> | <Number of="min(gear.toolSlots[1], 4)" /> |
| Silber | Diamant | <Number of="gear.miningSpeed[2]" /> | <Number of="min(gear.toolSlots[2], 4)" /> |
| Lithium | Netherit | <Number of="gear.miningSpeed[3]" /> | <Number of="min(gear.toolSlots[3], 4)" /> |
| Darmstadtium | Netherit | <Number of="gear.miningSpeed[4]" /> | <Number of="min(gear.toolSlots[4], 4)" /> |

## Herstellung

<RecipeFor id="arc_cutter" />

## Siehe auch

- [Werkzeugmodule](tool-modules.md)
- [Erntemaschine](../world/harvester.md)
