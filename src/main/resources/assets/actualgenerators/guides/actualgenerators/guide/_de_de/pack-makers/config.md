---
navigation:
  title: Konfigurationsdateien
  parent: pack-makers/index.md
  position: 10
translated_from: "c9999357"
---

# Konfigurationsdateien

| Datei | Inhalt |
|---|---|
| `config/actualgenerators-server.toml` | Alle Balance-Werte |
| `config/actualgenerators-client.toml` | Anzeige- und Toneinstellungen der einzelnen Spieler |

- Auf einem Mehrspieler-Server gilt nur die Serverdatei des Servers. Die Spieler erhalten deren Werte beim Beitreten.
- Für abweichende Werte in einer einzelnen Welt kopierst du die Serverdatei in den Ordner `serverconfig` dieser Welt.
- Die Kommentare in den Dateien erklären jeden Schlüssel und nennen seine Einheit.
- Die meisten Listen haben einen Eintrag pro Stufe. Der erste gilt für Maschinen ohne Stufen-Upgrade. In `gear` haben die
  meisten Listen einen Eintrag pro Fluxkristall.
- Ein Update der Mod ändert keine Werte in einer vorhandenen Datei. Lösche einen Schlüssel, um seinen neuen Standardwert
  zu erhalten.
- Das Handbuch liest seine Zahlen aus der Serverdatei und zeigt deshalb deine Werte.

## Abschnitte der Serverdatei

| Abschnitt | Inhalt |
|---|---|
| `machines` | Upgrades, Stufen, Aufwärmen, Slotgröße |
| `energy_tiers` | Energieverbrauch der fünf Energiestufen |
| Ein Abschnitt pro Generator | Ertrag, Energiepuffer, Übertragung |
| Ein Abschnitt pro Verarbeitungsmaschine | Energiepuffer, Energiestufe, Hitze, Höhe |
| `multiblocks` | Baugeschwindigkeit, Fassungsvermögen der Luken |
| `world_machines` | Zone, Chargengröße und Grenzwerte aller vier Maschinen für die Welt |
| `block_shifter`, `pump`, `harvester`, `arc_pylon` | Einstellungen der jeweiligen Maschine für die Welt |
| `flux_vault`, `stratum_tank`, `depot`, `crate`, `surge_bank` | Fassungsvermögen und Größe |
| `stores` | Größenfaktor und Speicherringe für Fluxtresor, Schichttank und Depot |
| Ein Abschnitt pro Fluxkristall | Fassungsvermögen, Übertragung |
| `crystal_charger`, `flux_coupler` | Ladegeschwindigkeit |
| `gear` | Werkzeuge, Lichtbogenrüstung und ihre Module |
| `logic_pads` | Reichweite, Geschwindigkeit pro Stufe, Energieverbrauch |
| `statistics` | Was für Netzwerke und Lager gezählt wird |
| `corium` | Schaden |
| `black_hole` | Schwarze Löcher, Eindämmungszelle und Schleuder |

## Energiestufen

`energy_tiers.energyPerTick` enthält den Energieverbrauch eines Arbeitsgangs für jede Stufe. Der Schlüssel `energyTier` einer
Maschine legt ihre Stufe fest.

| Stufe | Energieverbrauch | Maschinen in der Standardkonfiguration |
|---|---|---|
| 1 | <Number of="energy_tiers.energyPerTick[0]" unit="FE/t">20 FE/t</Number> | Resonanzbrecher, Blockversetzer, Pumpe, Erntemaschine |
| 2 | <Number of="energy_tiers.energyPerTick[1]" unit="FE/t">100 FE/t</Number> | Lichtbogenmast |
| 3 | <Number of="energy_tiers.energyPerTick[2]" unit="FE/t">500 FE/t</Number> | Elektrischer Hochofen, Raffinerie, Chemiereaktor, Bohranlage |
| 4 | <Number of="energy_tiers.energyPerTick[3]" unit="FE/t">5.000 FE/t</Number> | Kristallzuchtkammer |
| 5 | <Number of="energy_tiers.energyPerTick[4]" unit="FE/t">50.000 FE/t</Number> | Teilchenbeschleuniger |

## Häufige Änderungen

| Ziel | Schlüssel |
|---|---|
| Serverlast durch Maschinen für die Welt verringern | `world_machines.maxWorkPerTick` und `maxWorkPerTickOfAll` senken |
| Items und Fluide ohne Energieverbrauch übertragen | `logic_pads.energyPerItem` und `energyPerBucket` auf 0 setzen |
| Grundreichweite der Netzwerke ändern | `logic_pads.baseRange` |
| Begrenzen, was ein Klick mit der Konfigurationskarte ändert | `logic_pads.areaBlocks`, `areaPads` und `cardMachines` senken |
| Größere Lager erlauben | `maxSize` in `flux_vault`, `stratum_tank` und `depot`, höchstens 15 |
| Ändern, wie viel mehr große Lager und Speicherringe fassen | `stores.largestSizeFactor` und `stores.ringFactors` |
| Energieverlust der Stoßspeicher abschalten | `surge_bank.leakPermillePerSecond` auf 0 setzen |
| Kristallzuchtkammer unempfindlich gegen Erschütterungen machen | `growth_chamber.quietRadius` auf 0 setzen |
| Wirkung der Erzkarten abschalten | `drilling_rig.oreMapBonus` auf 0 setzen |
| Jedem Geothermischen Spaltzapfer gleich viel Thermalsole pro FE geben | `geothermal_tap.brineAreaPower` auf 2 setzen |
| Corium harmlos machen | `corium.damagePerHit` auf 0 setzen |
| Statistiken dauerhaft aufzeichnen | `statistics.alwaysCount` auf true setzen |

## Clientdatei

| Abschnitt | Inhalt |
|---|---|
| `overlay` | Was das Linkwerkzeug in der Welt einzeichnet |
| `storm` | Wolke, Regen und Blitze der Tesla-Anlage |
| `black_hole` | Darstellung von Schwarzen Löchern |
| `sounds` | Lautstärke der Maschinen |
