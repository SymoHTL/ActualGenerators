---
navigation:
  title: Für Mod-Entwickler
  parent: pack-makers/index.md
  position: 50
translated_from: "8de4dda4"
---

# Für Mod-Entwickler

Logik-Pads, Maschinen und Luken nutzen die Standard-Capabilities von NeoForge. Wenn dein Block sie anbietet, funktioniert er
mit dieser Mod.

## Capabilities

- Items, Fluide und Forge Energy nutzen die Block-Capabilities. Abgefragt wird die Seite, die das Pad oder die Maschine
  berührt.
- Fluxkristalle, elektrische Werkzeuge und die Lichtbogenrüstung haben die Item-Capability für Energie.
- Wenn Mekanism installiert ist, nutzen Pads auch dessen Capability für Chemikalien und bieten sie selbst an.
- Rufe `invalidateCapabilities` auf, wenn sich der Speicher ändert, den dein Block anbietet. Nach einem Block-Update fragen
  Pads ihn ebenfalls neu ab.

**Ein simuliertes Einfügen muss das genaue Ergebnis liefern.** Ein Pad verlässt sich darauf. Nimmt dein Block danach weniger
an, gibt das Pad den Rest an die Quelle zurück. Nimmt auch die Quelle ihn nicht an, fallen Items beim sendenden Pad auf den
Boden. Fluide und Energie gehen verloren. Im Log steht dann eine Warnung.

## Große Mengen

Die Capabilities können höchstens 2.147.483.647 melden.

- Ein größerer Energiepuffer meldet diese Zahl als Fassungsvermögen und seinen Inhalt im selben Verhältnis. Der Füllstand
  stimmt also.
- Ein [Schichttank](../storage/stratum-tank.md) oder [Depot](../storage/depot.md) meldet weniger, als darin ist. Einfügen und
  Entnehmen funktionieren trotzdem mit genauen Mengen.

Jade zeigt die genauen Mengen an Energie und Fluiden.

## Autocrafting

ME Schablonen-Provider von Applied Energistics 2 und Autohersteller von Refined Storage können Schablonen und Rezepte in ein
Pad schicken.

- Die Zutaten einer Schablone oder eines Rezepts gehen alle in dieselbe Maschine. Hat keine Maschine genug Platz, nimmt das Pad
  sie nicht an.
- Die Luken eines aufgebauten Multiblocks zählen als eine Maschine. Das gilt für Modern Industrialization, Immersive
  Engineering, Oritech, NuclearCraft und Advanced Rocketry. Bei anderen Mods zählt jede Luke als eigene Maschine.
- Wenn kein Block alle Zutaten aufnehmen kann, verteilt das Pad sie auf mehrere Blöcke. Ein Beispiel ist ein
  [Altar mit Podesten](../tutorials/altars.md).
- Schablonen mit Chemikalien benötigen Applied Energistics 2 und Applied Mekanistics.

## Geschützte Gebiete

Jeder Block, den diese Mod für einen Spieler abbaut oder setzt, löst das Break- oder Place-Event von NeoForge mit diesem
Spieler aus. Das gilt auch beim Bauen von Multiblöcken, beim Ändern ihrer Größe und beim Austauschen von Luken. Ebenso gilt es
für den Photovore und die Maschinen für die Welt.

Eine Konfigurationskarte löst für jedes Pad und jede Maschine, die sie ändert, das Rechtsklick-Event aus. Claim-Mods brauchen
keine zusätzliche Unterstützung für diese Mod.

## Siehe auch

- [Tags](tags.md)
- [Rezeptarten](recipe-types.md)
