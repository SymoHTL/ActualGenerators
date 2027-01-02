---
navigation:
  title: Werkzeuge kabellos laden
  parent: tutorials/index.md
  icon: actualgenerators:uplink_module
  position: 160
translated_from: "3f72a4d7"
---

# Werkzeuge kabellos laden

Mit einem Uplink-Modul lädt ein Werkzeug in deiner Hand, solange du in der Nähe deines Energieinjektors bist.

Du brauchst:

- ein <ItemLink id="uplink_module" />
- einen <ItemLink id="tuning_drill" />, einen <ItemLink id="arc_cutter" /> oder einen <ItemLink id="arc_caster" /> mit
  einem Fluxkristall
- einen <ItemLink id="energy_injector" /> mit Energie
- ein <ItemLink id="linking_tool" />

## Aufbau

1. Platziere den Energieinjektor neben einem Generator oder Energiespeicher.
2. Mach mit dem Linkwerkzeug einen Rechtsklick auf den Energieinjektor und erstelle ein Netzwerk. Logik-Pads brauchst du
   nicht.
3. Öffne dein Inventar, nimm das Uplink-Modul auf und mach damit einen Rechtsklick auf das Werkzeug.
4. Halte das Werkzeug in der Hand. Es lädt, solange du in Reichweite des Netzwerks bist.

Ohne Upgrades beträgt die Reichweite <Number of="logic_pads.baseRange" unit="Blöcke" />.
[Reichweiten-Upgrades](../logic-pads/networks.md) im Energieinjektor vergrößern sie.

Halte das Werkzeug in der Hand und drücke <KeyBind id="key.actualgenerators.gear" />, um zu sehen, ob es lädt.

## Alles laden, was du bei dir trägst

Ein <ItemLink id="flux_coupler" /> mit einem Uplink-Modul lädt alle Items in deinem Inventar, die Energie speichern.

1. Mach mit dem Fluxkoppler in der Hand einen Rechtsklick, um ihn zu öffnen.
2. Lege einen Fluxkristall in den linken Slot. Ein leerer Kristall funktioniert auch.
3. Lege das Uplink-Modul in den Slot mit dem Bild des Moduls.

Der Fluxkoppler funktioniert an jeder Stelle in deinem Inventar.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| „Außer Reichweite“ | Geh näher an dein Netzwerk oder vergrößere seine Reichweite. Das Netzwerk muss dir gehören, oder du musst Mitglied sein. |
| „Injektor fast leer“ | Versorge den Energieinjektor mit mehr Energie. Er behält <Number of="gear.uplinkLeaves" />% für seine Pads. |
| „Kein Kristall“ | Lege einen Fluxkristall in den Fluxkoppler. |

## Siehe auch

- [Fluxkoppler](../storage/flux-coupler.md)
- [Werkzeugmodule](../tools/tool-modules.md)
