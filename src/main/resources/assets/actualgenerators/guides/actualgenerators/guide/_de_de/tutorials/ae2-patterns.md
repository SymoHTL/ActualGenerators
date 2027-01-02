---
navigation:
  title: "AE2: Autocrafting mit vielen Maschinen"
  parent: tutorials/index.md
  icon: minecraft:crafting_table
  position: 80
translated_from: "fb6d863f"
---

# AE2: Autocrafting mit vielen Maschinen

Diese Anlage verbindet einen ME Schablonen-Provider mit vielen Maschinen. Alle Zutaten einer Schablone gehen an dieselbe
Maschine.

Du brauchst:

- einen ME Schablonen-Provider mit Verarbeitungsschablonen
- ein <ItemLink id="logic_pad" /> für den Provider und zwei für jede Maschine
- einen <ItemLink id="energy_injector" /> mit Energie
- ein <ItemLink id="linking_tool" />

<OptionalSection modId="ae2">
<GameScene zoom="4" interactive={true}>
  <Block id="ae2:pattern_provider" x="4" z="0" />
  <Pad x="4" z="-1" side="south" sends="1" receives="2" />
  <Block id="minecraft:furnace" x="0" z="1" />
  <Block id="minecraft:furnace" x="1" z="1" />
  <Block id="minecraft:furnace" x="2" z="1" />
  <Pad x="0" y="1" z="1" side="down" receives="1" />
  <Pad x="1" y="1" z="1" side="down" receives="1" />
  <Pad x="2" y="1" z="1" side="down" receives="1" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    **Push** ist auf Kanal 1 eingeschaltet, **In** auf Kanal 2.
  </BoxAnnotation>
  <BoxAnnotation min="0 1 1" max="3 1.2 2" color="#dddddd">
    Diese Pads legen die Zutaten in die Maschinen.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
</OptionalSection>

## Zutaten schicken

1. Platziere ein Pad am Schablonen-Provider und eines an der Eingangsseite jeder Maschine.
2. Füge alle Pads und den Energieinjektor mit dem Linkwerkzeug zu einem Netzwerk hinzu.
3. Öffne das Pad am Schablonen-Provider. Schalte **Push** im Reiter **Items** ein. Lass **Out** ausgeschaltet.
4. Öffne das Pad an jeder Maschine und schalte **In** ein.
5. Schalte im Schablonen-Provider den **Blockierungsmodus** ein. Jede neue Schablone geht dann an eine leere Maschine.

Enthält eine Schablone ein Fluid, schalte **Push** und **In** auch im Reiter **Fluide** ein.

## Ergebnisse zurückholen

Benutze für die Ergebnisse einen zweiten Kanal. Sonst können sie in andere Maschinen gelangen.

1. Platziere ein Pad an der Ausgangsseite jeder Maschine und füge es zum Netzwerk hinzu.
2. Wähle in diesem Pad Kanal 2. Schalte **Out** ein und stelle den Redstone-Modus auf **Immer**.
3. Öffne das Pad am Schablonen-Provider. Wähle Kanal 2 und schalte **In** ein.

## Multiblöcke

Platziere ein Pad an jeder Eingabeluke, die das Rezept benötigt. Das funktioniert mit den Multiblöcken von Actual
Generators, Modern Industrialization, Immersive Engineering, Oritech, NuclearCraft und Advanced Rocketry. Bei anderen
Mods braucht jeder Multiblock einen eigenen Kanal.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| Die Zutaten bleiben im System | Keine Maschine hat Platz für alle Zutaten. Prüfe die Reiter **Items** und **Fluide** der Pads. |
| Alle Schablonen gehen an dieselbe Maschine | Schalte den **Blockierungsmodus** ein. |
| Der Herstellungsauftrag wird nie fertig | Die Ergebnisse kommen nicht zurück. Prüfe Kanal 2 und den Energieinjektor. |

## Siehe auch

- [Eine Einstellung für viele Maschinen](copying-pads.md)
- [Autocrafting an einem Altar](altars.md)
