---
navigation:
  title: In ein ME- oder RS-System einlagern
  parent: tutorials/index.md
  icon: minecraft:ender_chest
  position: 110
translated_from: "2b799e44"
---

# In ein ME- oder RS-System einlagern

Ein Logik-Pad an einer Schnittstelle lagert Items und Fluide direkt in deinem System von AE2 oder Refined Storage ein.

Du brauchst:

- eine ME-Schnittstelle (AE2) oder eine Schnittstelle (Refined Storage)
- ein <ItemLink id="logic_pad" /> für die Schnittstelle und eines für jede Truhe oder Maschine
- einen <ItemLink id="energy_injector" /> mit Energie
- ein <ItemLink id="linking_tool" />

<OptionalSection modId="ae2">
<GameScene zoom="4" interactive={true}>
  <Block id="ae2:interface" x="0" z="0" />
  <Pad x="0" z="-1" side="south" receives="1" />
  <Block id="minecraft:chest" x="4" z="0" p:facing="north" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <BoxAnnotation min="0 0 -0.2" max="1 1 0" color="#dddddd">
    Dieses Pad lagert alles, was es empfängt, im ME-System ein.
  </BoxAnnotation>
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    Dieses Pad schickt die Items aus der Truhe ins Netzwerk.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
</OptionalSection>

## Aufbau

1. Platziere ein Pad an der Schnittstelle und eines an jeder Truhe oder Maschine, die du leeren willst.
2. Füge alle Pads und den Energieinjektor mit dem Linkwerkzeug zu einem Netzwerk hinzu.
3. Öffne das Pad an der Schnittstelle. Schalte **In** im Reiter **Items** ein.
4. Öffne die anderen Pads. Schalte **Out** ein und stelle den Redstone-Modus auf **Immer**.

Bei Fluiden machst du dasselbe im Reiter **Fluide**.

## Einstellungen an einer Schnittstelle

| Einstellung | Wirkung |
|---|---|
| **In** | Lagert Items im ganzen System ein, nicht nur in den Slots der Schnittstelle. |
| **Max** bei **In** | Stoppt, sobald das ganze System so viele von einem Item enthält. |
| **Out** | Schickt nur die Items, die die Schnittstelle vorrätig hält. Stelle sie im Fenster der Schnittstelle ein. |

**Beispiel:** Ein Pad lagert Bruchstein ein. Stelle dort **Max** auf 10.000. Dein Bruchsteingenerator stoppt dann bei 10.000 und
füllt nicht das ganze System.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| Nichts wird eingelagert | Prüfe, ob das System freien Platz und Energie hat. Bei AE2 braucht die Schnittstelle auch einen freien ME-Kanal. |
| **Out** schickt nichts | Stelle das Item zuerst in der Schnittstelle ein. |

## Siehe auch

- [AE2: Autocrafting mit vielen Maschinen](ae2-patterns.md)
- [Max](../logic-pads/keep.md)
