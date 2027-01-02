---
navigation:
  title: Ein Lager sortieren
  parent: tutorials/index.md
  icon: actualgenerators:filter
  position: 50
translated_from: "81c798a7"
---

# Ein Lager sortieren

Diese Anlage sortiert alles, was du in eine bestimmte Truhe legst. Jedes Item kommt in die passende Lagertruhe.

Du brauchst:

- ein <ItemLink id="logic_pad" /> für jede Truhe
- einen <ItemLink id="filter" /> für jede sortierte Truhe
- einen <ItemLink id="energy_injector" /> mit Energie
- ein <ItemLink id="linking_tool" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:chest" x="5" p:facing="north" />
  <Pad x="5" z="-1" side="south" sends="1" />
  <Block id="minecraft:barrel" x="2" z="1" p:facing="up" />
  <Pad x="2" z="0" side="south" receives="1" />
  <Block id="minecraft:barrel" x="1" z="1" p:facing="up" />
  <Pad x="1" z="0" side="south" receives="1" />
  <Block id="minecraft:barrel" x="0" z="1" p:facing="up" />
  <Pad x="0" z="0" side="south" receives="1" />
  <BoxAnnotation min="5 0 -0.2" max="6 1 0" color="#dddddd">
    Lege alle Items in diese Truhe.
  </BoxAnnotation>
  <BoxAnnotation min="2 0 0.8" max="3 1 1" color="#dddddd">
    Dieses Pad hat einen Filter mit dem Tag `c:ingots`.
  </BoxAnnotation>
  <BoxAnnotation min="1 0 0.8" max="2 1 1" color="#dddddd">
    Dieses Pad hat einen Filter mit dem Tag `c:ores`.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0.8" max="1 1 1" color="#dddddd">
    Dieses Pad hat keinen Filter und Priorität -1. Es bekommt alles andere.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Platziere ein Pad an jeder Truhe. Füge alle Pads und den Energieinjektor mit dem Linkwerkzeug zu einem Netzwerk hinzu.
2. Öffne das Pad an der Eingangstruhe. Schalte **Out** im Reiter **Items** ein und stelle den Redstone-Modus auf
   **Immer**.
3. Öffne das Pad an jeder Lagertruhe und schalte **In** ein.
4. Nimm einen Filter in die Hand und klicke mit rechts, um ihn zu öffnen. Klicke auf **Tag**. Gib ein Tag ein, zum
   Beispiel `c:ingots`, und drücke Enter.
5. Lege den Filter in den Filterslot des Pads an der passenden Lagertruhe. Wiederhole das für die anderen Truhen.
6. Nimm für alles andere eine Truhe ohne Filter. Stelle bei ihrem Pad die **Priorität** im Feld **In** auf -1.

Wenn eine sortierte Truhe voll ist, kommen ihre Items in die Truhe ohne Filter.

## Nützliche Tags

| Tag | Items |
|---|---|
| `c:ores` | Alle Erze |
| `c:raw_materials` | Roheisen, Rohgold und andere |
| `c:ingots` | Alle Barren |
| `c:gems` | Diamanten, Smaragde und andere |
| `c:foods` | Alle Lebensmittel |
| `minecraft:logs` | Alle Stämme |

Ein Filter kann mehrere Tags und Items enthalten.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| Alles kommt in die Truhe ohne Filter | Prüfe, ob die anderen Pads Filter haben und ob diese Truhe Priorität -1 hat. |
| In einer sortierten Truhe landen andere Items | Prüfe, ob ihr Pad einen Filter hat und ob der Eintrag auf **Frei** steht. |

## Siehe auch

- [Filtereinträge](../logic-pads/filter-entries.md)
- [Priorität und Verteilung](../logic-pads/priority.md)
