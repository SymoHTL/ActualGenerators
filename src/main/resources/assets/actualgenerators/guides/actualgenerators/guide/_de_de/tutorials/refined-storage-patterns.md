---
navigation:
  title: "Refined Storage: Autocrafting"
  parent: tutorials/index.md
  icon: minecraft:crafter
  position: 90
translated_from: "3f679236"
---

# Refined Storage: Autocrafting

Diese Anlage verbindet einen Autohersteller mit vielen Maschinen. Alle Zutaten eines Rezepts gehen an dieselbe Maschine.

Du brauchst:

- einen Autohersteller mit Verarbeitungsrezepten
- eine Schnittstelle im selben Netzwerk von Refined Storage
- ein <ItemLink id="logic_pad" /> für den Autohersteller, eines für die Schnittstelle und zwei für jede Maschine
- einen <ItemLink id="energy_injector" /> mit Energie
- ein <ItemLink id="linking_tool" />

<OptionalSection modId="refinedstorage">
<GameScene zoom="4" interactive={true}>
  <Block id="refinedstorage:autocrafter" x="4" z="1" p:direction="up" p:active="true" />
  <Pad x="4" y="1" z="1" side="down" sends="1" />
  <Block id="refinedstorage:interface" x="5" z="1" p:active="true" />
  <Pad x="5" y="1" z="1" side="down" receives="2" />
  <Block id="minecraft:furnace" x="0" z="1" />
  <Block id="minecraft:furnace" x="1" z="1" />
  <Block id="minecraft:furnace" x="2" z="1" />
  <Pad x="0" y="1" z="1" side="down" receives="1" />
  <Pad x="1" y="1" z="1" side="down" receives="1" />
  <Pad x="2" y="1" z="1" side="down" receives="1" />
  <BoxAnnotation min="4 1 1" max="5 1.2 2" color="#dddddd">
    Der Autohersteller zeigt auf dieses Pad. **Push** ist eingeschaltet.
  </BoxAnnotation>
  <BoxAnnotation min="5 1 1" max="6 1.2 2" color="#dddddd">
    Dieses Pad bringt die Ergebnisse zurück ins Lagersystem.
  </BoxAnnotation>
  <BoxAnnotation min="0 1 1" max="3 1.2 2" color="#dddddd">
    Diese Pads legen die Zutaten in die Maschinen.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
</OptionalSection>

## Zutaten schicken

1. Platziere ein Pad an der Seite, auf die der Autohersteller zeigt. Platziere ein weiteres Pad an der Eingangsseite jeder
   Maschine.
2. Füge alle Pads und den Energieinjektor mit dem Linkwerkzeug zu einem Netzwerk hinzu.
3. Öffne das Pad am Autohersteller. Schalte **Push** im Reiter **Items** ein. Lass **Out** ausgeschaltet.
4. Öffne das Pad an jeder Maschine und schalte **In** ein.
5. Stelle den Autohersteller auf **Sperren, bis die verbundene Maschine leer ist**. Jedes neue Rezept geht dann an eine
   leere Maschine.

Enthält ein Rezept ein Fluid, schalte **Push** und **In** auch im Reiter **Fluide** ein.

## Ergebnisse zurückholen

1. Platziere ein Pad an der Ausgangsseite jeder Maschine und eines an der Schnittstelle. Füge sie zum Netzwerk hinzu.
2. Öffne das Pad an der Ausgangsseite und wähle Kanal 2. Schalte **Out** ein und stelle den Redstone-Modus auf **Immer**.
3. Öffne das Pad an der Schnittstelle. Wähle Kanal 2 und schalte **In** ein.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| Die Zutaten bleiben im System | Prüfe, ob das Pad an der Seite ist, auf die der Autohersteller zeigt. |
| Alle Rezepte gehen an dieselbe Maschine | Prüfe den Sperr-Modus des Autoherstellers. |
| Der Herstellungsauftrag wird nie fertig | Die Ergebnisse kommen nicht zurück. Prüfe Kanal 2 und den Energieinjektor. |

## Siehe auch

- [Eine Einstellung für viele Maschinen](copying-pads.md)
- [In ein ME- oder RS-System einlagern](me-interface.md)
