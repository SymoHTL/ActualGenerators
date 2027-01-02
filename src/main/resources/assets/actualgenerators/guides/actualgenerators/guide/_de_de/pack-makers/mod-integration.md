---
navigation:
  title: Für Mod-Entwickler
  parent: pack-makers/index.md
  position: 50
translated_from: "f50ccbd0"
---

# Für Mod-Entwickler

Logik-Pads, Maschinen und Luken nutzen die Standard-Capabilities von NeoForge. Wenn dein Block sie anbietet, funktioniert er
mit dieser Mod.

## Capabilities

- Items, Fluide und Forge Energy nutzen die Block-Capabilities. Abgefragt wird die Seite, die das Pad oder die Maschine
  berührt.
- Fluxkristalle, elektrische Werkzeuge und die Lichtbogenrüstung haben die Item-Capability für Energie.
- Mit Mekanism nutzen Pads auch dessen Capability für Chemikalien und bieten sie selbst an.
- Rufe `invalidateCapabilities` auf, wenn sich der Speicher ändert, den dein Block anbietet. Nach einem Block-Update fragen
  Pads ihn ebenfalls neu ab.

**Ein simuliertes Einfügen muss das genaue Ergebnis liefern.** Pads verlassen sich darauf. Nimmt dein Block danach weniger
an, gibt das Pad den Rest an die Quelle zurück. Geht auch das nicht, fallen Items beim sendenden Pad auf den
Boden. Fluide und Energie gehen verloren. Im Log steht dann eine Warnung.

## Große Mengen

Die Capabilities können höchstens 2.147.483.647 melden.

- Ein größerer Energiepuffer meldet diese Zahl als Fassungsvermögen und seinen Inhalt im selben Verhältnis. Der Füllstand
  stimmt.
- Ein [Schichttank](../storage/stratum-tank.md) oder [Depot](../storage/depot.md) meldet weniger, als darin ist. Einfügen und
  Entnehmen funktionieren trotzdem mit genauen Mengen.

Applied Energistics 2 und Refined Storage lesen die genauen Mengen an der Vorderseite und an den Ausgabeluken beider
Lager. Jade zeigt genaue Mengen an Energie, Fluiden und Items.

## Autocrafting

ME Schablonen-Provider von Applied Energistics 2 und Autohersteller von Refined Storage können Schablonen und Rezepte in ein
Pad schicken.

- Die Zutaten einer Schablone oder eines Rezepts gehen alle in dieselbe Maschine. Hat keine Maschine genug Platz, nimmt das Pad
  sie nicht an.
- Die Luken eines aufgebauten Multiblocks von Modern Industrialization, Immersive Engineering, Oritech,
  NuclearCraft oder Advanced Rocketry zählen als eine Maschine. Bei anderen Mods zählt jede Luke als eigene Maschine.
- Wenn kein Block alle Zutaten aufnehmen kann, verteilt das Pad sie auf mehrere Blöcke, zum Beispiel bei einem
  [Altar mit Podesten](../tutorials/altars.md).
- Schablonen mit Chemikalien benötigen Applied Energistics 2 und Applied Mekanistics.

## Geschützte Gebiete

Jeder Block, den diese Mod für einen Spieler abbaut oder setzt, löst das Break- oder Place-Event von NeoForge mit diesem
Spieler aus. Das gilt auch für das Bauen und Umbauen von Multiblöcken, das Austauschen von Luken, den Photovore und die
Maschinen für die Welt.

Eine Konfigurationskarte löst für jedes Pad und jede Maschine, die sie ändert, das Rechtsklick-Event aus. Claim-Mods brauchen
keine zusätzliche Unterstützung.

## Siehe auch

- [Tags](tags.md)
- [Rezeptarten](recipe-types.md)
