---
navigation:
  title: Werkzeuge und Lichtbogenrüstung
  icon: actualgenerators:tuning_drill
  position: 90
translated_from: "f5c4f35d"
---

# Werkzeuge und Lichtbogenrüstung

Diese Werkzeuge helfen dir beim Bauen, Abbauen und Kämpfen. Einige davon benötigen Energie.

| Item | Was es macht |
|---|---|
| <ItemLink id="wrench" /> | Dreht Maschinen und hebt sie auf |
| <ItemLink id="hammer" /> | Stellt in der Werkbank Staub her |
| <ItemLink id="config_card" /> | Kopiert die Einstellungen von Maschinen und Logik-Pads |
| <ItemLink id="tuning_drill" /> | Elektrische Spitzhacke und Schaufel |
| <ItemLink id="arc_cutter" /> | Elektrische Axt und Schere |
| <ItemLink id="arc_caster" /> | Elektrische Fernkampfwaffe |
| [Lichtbogenrüstung](arc-suit.md) | Elektrische Rüstung |
| <ItemLink id="slingshot" /> | Schießt Verbundkiesel auf ein Schwarzes Loch |

## Einen Fluxkristall einsetzen

Die elektrischen Werkzeuge und die Lichtbogenrüstung benötigen einen [Fluxkristall](../storage/flux-crystals.md). Der
Kristall ist ihre Batterie. Ein besserer Kristall macht sie außerdem stärker.

Nimm im Inventar einen Kristall mit der Maus auf und klicke mit rechts auf das Werkzeug. Bei der Lichtbogenrüstung klickst
du auf den Harnisch.

## Einstellungen

Drücke <KeyBind id="key.actualgenerators.gear" />, um das Werkzeug in deiner Hand oder die Lichtbogenrüstung
einzustellen. Mit einem Werkzeug in der Hand kannst du auch schleichen und mit rechts in die Luft klicken. In den
Einstellungen wechselst du den Kristall, die [Module](tool-modules.md) und die Modi.

## Energieverbrauch

Bessere Kristalle halten nicht länger. Sie machen die Werkzeuge stattdessen schneller und stärker.

| Aktion | Benutzungen pro vollem Kristall |
|---|---|
| Einen Block abbauen oder eine Kreatur schlagen | <Number of="1000000 / gear.blockShare" /> |
| Mit dem Lichtbogenwerfer schießen | <Number of="1000000 / gear.shotShare" /> |

Du kannst ein Werkzeug mit einem [Fluxkoppler](../storage/flux-coupler.md), einem <ItemLink id="uplink_module" /> oder dem
Ladegerät einer anderen Mod laden. In den Kristalllader passt nur der Kristall selbst.

## Haltbarkeit und Verzauberungen

Die elektrischen Werkzeuge und die Lichtbogenrüstung gehen nie kaputt. Du kannst sie normal verzaubern, nur nicht mit
Haltbarkeit und Reparatur. Den Lichtbogenwerfer kannst du nicht verzaubern.

## Siehe auch

- [Werkzeuge kabellos laden](../tutorials/wireless-charging.md)
- [Werkzeugmodule](tool-modules.md)
- [Rüstungsmodule](suit-modules.md)
