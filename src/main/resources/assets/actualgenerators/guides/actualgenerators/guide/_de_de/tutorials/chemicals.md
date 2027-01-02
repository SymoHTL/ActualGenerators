---
navigation:
  title: Mekanism-Chemikalien transportieren
  parent: tutorials/index.md
  icon: minecraft:glass_bottle
  position: 120
translated_from: "c91c52ff"
---

# Mekanism-Chemikalien transportieren

Wenn Mekanism installiert ist, transportieren Logik-Pads auch Chemikalien, zum Beispiel Wasserstoff oder Schwefelsäure.
Diese Anlage leitet Wasserstoff aus einem Elektrolyseur in einen Chemikalienbehälter.

Du brauchst:

- ein <ItemLink id="logic_pad" /> für den Elektrolyseur und eines für den Behälter
- einen <ItemLink id="energy_injector" /> mit Energie
- ein <ItemLink id="linking_tool" />

<OptionalSection modId="mekanism">
<GameScene zoom="4" interactive={true}>
  <Block id="mekanism:electrolytic_separator" x="3" z="0" p:facing="west" />
  <Pad x="3" z="-1" side="south" sends="1" />
  <Block id="mekanism:basic_chemical_tank" x="0" z="0" p:facing="north" />
  <Pad x="0" y="1" z="0" side="down" receives="1" />
  <BoxAnnotation min="3 0 -0.2" max="4 1 0" color="#dddddd">
    Diese Seite des Elektrolyseurs gibt Wasserstoff aus.
  </BoxAnnotation>
  <BoxAnnotation min="0 1 0" max="1 1.2 1" color="#dddddd">
    Dieses Pad füllt den Behälter.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
</OptionalSection>

## Aufbau

1. Platziere ein Pad an einer Seite des Elektrolyseurs, die Wasserstoff ausgibt. Die Seiten stellst du in der
   Seitenkonfiguration des Elektrolyseurs ein.
2. Platziere ein Pad oben auf dem Behälter.
3. Füge beide Pads und den Energieinjektor mit dem Linkwerkzeug zu einem Netzwerk hinzu.
4. Öffne das Pad am Elektrolyseur. Schalte **Out** im Reiter **Chemikalien** ein und stelle den Redstone-Modus auf
   **Immer**.
5. Öffne das Pad am Behälter. Schalte **In** im Reiter **Chemikalien** ein.

[Filter](../logic-pads/filters.md), [Max](../logic-pads/keep.md) und
[Priorität](../logic-pads/priority.md) funktionieren genauso wie bei Fluiden.

## Chemikalien in AE2 lagern

Platziere ein Pad an einer ME-Schnittstelle, um Chemikalien in deinem ME-System zu lagern. Dafür brauchst du die Mod
Applied Mekanistics. Das System benötigt außerdem Speicherzellen für Chemikalien.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| Es gibt keinen Reiter **Chemikalien** | Den Reiter gibt es nur, wenn Mekanism installiert ist. |
| Nichts bewegt sich | Prüfe, ob die Seite mit dem Pad diese Chemikalie ausgibt. |
| Die Chemikalie kommt nicht in den Behälter | Ein Behälter fasst nur eine Chemikalie. Leere ihn oder nimm einen anderen. |

## Siehe auch

- [In ein ME- oder RS-System einlagern](me-interface.md)
- [Filtereinträge](../logic-pads/filter-entries.md)
