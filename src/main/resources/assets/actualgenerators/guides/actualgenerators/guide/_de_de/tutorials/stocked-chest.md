---
navigation:
  title: Eine Truhe mit Vorrat
  parent: tutorials/index.md
  icon: minecraft:torch
  position: 40
translated_from: "0cb12900"
---

# Eine Truhe mit Vorrat

Diese Anlage hält in einer Truhe je 64 Stück von ausgewählten Items vorrätig, zum Beispiel Fackeln und Lebensmittel. Die
Items kommen aus deinem Hauptlager.

Du brauchst:

- ein <ItemLink id="logic_pad" /> für das Hauptlager und eines für die Vorratstruhe
- einen <ItemLink id="energy_injector" /> mit Energie
- ein <ItemLink id="linking_tool" />
- einen <ItemLink id="filter" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="4" z="0" p:facing="up" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <Block id="minecraft:chest" x="0" z="0" p:facing="north" />
  <Pad x="0" z="-1" side="south" receives="1" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    Dieses Pad schickt Items aus dem Hauptlager ins Netzwerk.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 -0.2" max="1 1 0" color="#dddddd">
    Dieses Pad hat einen Filter, und **Max** steht auf 64.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Platziere ein Pad am Hauptlager und eines an der Truhe. Füge beide Pads und den Energieinjektor mit dem Linkwerkzeug zu
   einem Netzwerk hinzu.
2. Öffne das Pad am Hauptlager. Schalte **Out** im Reiter **Items** ein und stelle den Redstone-Modus auf **Immer**.
3. Lege von jedem gewünschten Item ein Stück in die Truhe. Schleiche dann und mach mit dem Filter einen Rechtsklick auf die
   Truhe. So fügst du alle diese Items zum Filter hinzu.
4. Öffne das Pad an der Truhe und lege den Filter im Reiter **Items** in den Filterslot.
5. Klicke im Feld **In** auf die Zahl neben **Max** und gib 64 ein.
6. Schalte **In** ein.

## Unterschiedliche Mengen

Öffne den Filter, klicke in der Liste auf ein Item und stelle dort sein eigenes **Max** ein. So kannst du zum Beispiel 128
Fackeln, aber nur 16 Goldene Äpfel vorrätig halten.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| Die Truhe füllt sich mit anderen Items | Prüfe, ob der Filter im Pad an der Truhe liegt. |
| Die Truhe bekommt mehr als 64 von einem Item | Stelle **Max** im Feld **In** ein, nicht **Behält** im Feld **Out**. |
| Ein Item wird nicht nachgefüllt | Prüfe, ob das Hauptlager es noch enthält. |

## Siehe auch

- [Max](../logic-pads/keep.md)
- [Filter](../logic-pads/filters.md)
