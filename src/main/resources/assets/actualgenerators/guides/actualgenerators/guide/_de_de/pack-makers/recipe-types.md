---
navigation:
  title: Rezeptarten
  parent: pack-makers/index.md
  position: 20
translated_from: "52137a7a"
---

# Rezeptarten

Die Maschinen laden ihre Rezepte aus Datenpaketen. JEI zeigt neue Rezepte automatisch an.

| Typ | Maschine | Item-Eingabe | Fluid-Eingabe | Item-Ausgabe | Fluid-Ausgabe |
|---|---|---|---|---|---|
| `crushing` | Resonanzbrecher | Genau eine | Nein | Genau eine | Nein |
| `blast_smelting` | Beide Hochöfen | Ja | Nein | Ja | Nein |
| `refining` | Raffinerie | Ja | Ja | Ja | Ja |
| `reacting` | Chemiereaktor | Ja | Ja | Ja | Ja |
| `growing` | Kristallzuchtkammer | Ja | Ja | Ja | Nein |
| `drilling` | Bohranlage | Nein | Erforderlich | Erforderlich | Nein |
| `colliding` | Teilchenbeschleuniger | Ja | Nein | Ja | Nein |

Alle Typen beginnen mit `actualgenerators:`. Eine Maschine führt nie ein Rezept aus, dessen Eingaben oder Ausgaben sie nicht
unterstützt.

## Zerkleinern

```json
{
  "type": "actualgenerators:crushing",
  "ingredient": { "tag": "c:ores/tin" },
  "count": 1,
  "result": { "id": "mymod:tin_dust", "count": 2 },
  "ticks": 100,
  "ore": true
}
```

`count`, `ticks` und `ore` sind optional. Ohne `ticks` verwendet das Rezept `resonance_crusher.ticksPerOperation` aus der
Konfiguration.

Setze `ore` bei Erzen auf `true`. Ein kalibrierter Brecher braucht dann für das Rezept weniger Zeit und Energie und
liefert keine zusätzlichen Ergebnisse.

## Alle anderen Typen

```json
{
  "type": "actualgenerators:refining",
  "ingredients": [
    { "item": "minecraft:sugar", "count": 1 }
  ],
  "fluid_ingredients": [
    { "tag": "minecraft:water", "amount": 250 }
  ],
  "results": [],
  "fluid_results": [
    { "id": "actualgenerators:ethanol", "amount": 125 }
  ],
  "ticks": 100
}
```

Eine Zutat hat ein `item` oder ein `tag`. Eine Fluid-Zutat hat ein `fluid` oder ein `tag`, und ihre Menge wird in mB angegeben. Nur
`blast_smelting` verlangt `ingredients` und `results`. Bei den anderen Typen kannst du leere Listen weglassen. Der Standardwert
von `ticks` ist 400 bei `blast_smelting` und 100 bei allen anderen.

Einige Typen haben ein zusätzliches Feld:

| Feld | Typ | Bedeutung |
|---|---|---|
| `heat` | `blast_smelting` | Benötigte Hitze, standardmäßig 1. Der Einfache Hochofen erreicht <Number of="crude_blast_furnace.heat" unit="">1</Number>, Kupfer-Heizspulen <Number of="electric_blast_furnace.copperCoilHeat" unit="">2</Number> und Konstantan-Heizspulen <Number of="electric_blast_furnace.constantanCoilHeat" unit="">3</Number>. |
| `beam` | `colliding` | Die Energie in TeV, mit der die Teilchen zusammenstoßen. Sie bestimmt ihre Geschwindigkeit: 1 ist 0,066 c, 2 ist 0,103 c, 7 ist 0,132 c und 14 ist 0,198 c. Das Teilchen erreicht sie am Ende von `ticks`. Jeder Wert, den ein Rezept verwendet, wird zu einer Stufe des Reglers. Der Standardwert 0 funktioniert bei jeder Geschwindigkeit. Der kleine Ring erreicht <Number of="particle_collider.topBeam[0]" unit="TeV">2 TeV</Number>, der mittlere <Number of="particle_collider.topBeam[1]" unit="TeV">7 TeV</Number> und der große <Number of="particle_collider.fullSpeed" unit="TeV">12.200.000.000.000.000 TeV</Number>. |
| `outcome` | `colliding` | Standardmäßig `items`. Die beiden anderen Werte stehen unten im Abschnitt Kollisionen. |
| `vein` | `drilling` | Wie häufig das Erz ist und in welchen Dimensionen es vorkommt. Erforderlich. |

Reicht der Inhalt der Luken für mehrere Rezepte, läuft das Rezept mit den meisten verschiedenen Zutaten zuerst. Für die
Hochöfen gilt das nicht.

## Kollisionen

Mit `"outcome": "break_up"` hat ein Rezept keine eigenen Zutaten. Bei seinem `beam` werden die Zutaten jedes langsameren
Rezepts verbraucht. Heraus kommen aber die `results` des Rezepts mit `break_up`. Mit `"outcome": "black_hole"` hat ein Rezept
keine Ergebnisse. Wenn es fertig ist, entsteht im Ring ein Schwarzes Loch.

```json
{
  "type": "actualgenerators:colliding",
  "beam": 12200000000000000,
  "outcome": "break_up",
  "results": [
    { "id": "actualgenerators:quark_glue", "count": 64 }
  ],
  "ticks": 6000
}
```

## Bohren

```json
"vein": {
  "weight": 10,
  "dimensions": ["minecraft:overworld"]
}
```

Mit einem höheren Gewicht liegt das Erz unter mehr Chunks. Ein neues oder entferntes Bohrrezept ändert auch die Erze unter
bestehenden Chunks. Spieler können für jedes neue Erz eine Erzkarte herstellen. Dafür ist kein weiteres Rezept nötig.

## Erzkarten

`data/actualgenerators/recipe/ore_map.json` ist das Rezept für alle Erzkarten. Ändere `base`, um statt einer Leeren Karte ein
anderes Item zu verwenden:

```json
{
  "type": "actualgenerators:ore_map",
  "base": { "item": "minecraft:map" }
}
```

Soll eine Erzkarte Beute oder das Ergebnis eines anderen Rezepts sein, setze ihre Komponente:

```json
{
  "id": "actualgenerators:ore_map",
  "components": {
    "actualgenerators:ore": "minecraft:raw_iron"
  }
}
```

## Luken

`actualgenerators:hatch_shaped` und `hatch_shapeless` nutzen das Format normaler Herstellungsrezepte. Eine so hergestellte Luke
behält das Fluid und den Namen der Luke, die im Rezept verwendet wurde.
