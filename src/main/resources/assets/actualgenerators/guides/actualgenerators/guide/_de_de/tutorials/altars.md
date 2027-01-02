---
navigation:
  title: Autocrafting an einem Altar
  parent: tutorials/index.md
  icon: minecraft:enchanting_table
  position: 100
translated_from: "39655595"
---

# Autocrafting an einem Altar

Manche Mods haben Altäre mit einem Block in der Mitte und Podesten darum herum. In dieser Anlage legt AE2 oder Refined
Storage auf jeden dieser Blöcke eine Zutat.

Du brauchst:

- einen Schablonen-Provider oder einen Autohersteller, aufgebaut wie in der Anleitung für [AE2](ae2-patterns.md) oder
  [Refined Storage](refined-storage-patterns.md)
- ein <ItemLink id="logic_pad" /> für den mittleren Block und eines für jedes Podest
- einen <ItemLink id="filter" />
- eine <ItemLink id="config_card" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:enchanting_table" x="2" z="2" />
  <Block id="minecraft:quartz_pillar" x="0" z="2" />
  <Block id="minecraft:quartz_pillar" x="4" z="2" />
  <Block id="minecraft:quartz_pillar" x="2" z="0" />
  <Block id="minecraft:quartz_pillar" x="2" z="4" />
  <Pad x="2" z="1" side="south" receives="1" sends="2" />
  <Pad x="0" z="1" side="south" receives="1" />
  <Pad x="4" z="1" side="south" receives="1" />
  <Pad x="2" z="-1" side="south" receives="1" />
  <Pad x="2" z="3" side="south" receives="1" />
  <BlockAnnotationTemplate id="minecraft:enchanting_table">
    Der mittlere Block. Sein Pad hat die höchste Priorität.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="minecraft:quartz_pillar">
    Ein Podest. Bei seinem Pad steht **Max** auf 1.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Aufbau

1. Platziere ein Pad am mittleren Block und an jedem Podest. Füge das Pad an einem der Podeste zu deinem Netzwerk hinzu. Schalte dort **In** auf Kanal 1 ein und stelle **Max** auf 1.
2. Kopiere dieses Pad mit der Konfigurationskarte auf die Pads an den anderen Podesten und am mittleren Block.
3. Öffne das Pad am mittleren Block und stelle seine **Priorität** auf 1.
4. Setze das Item für den mittleren Block in der Schablone oder im Rezept an die erste Stelle.

**Stelle Max unbedingt auf 1.** Sonst kann ein Podest mehrere Items bekommen.

Wenn du mehrere Altäre hast, braucht jeder einen eigenen Kanal.

## Das Ergebnis zurückholen

Diese Schritte funktionieren, wenn das Ergebnis auf dem mittleren Block erscheint.

1. Öffne das Pad am mittleren Block und wähle Kanal 2. Schalte **Out** ein und stelle den Redstone-Modus auf **Immer**.
2. Lege einen Filter in den Filterslot, der nur das fertige Item erlaubt. Ohne ihn nimmt das Pad auch die Zutaten heraus.
3. Öffne das Pad am Schablonen-Provider. Wähle Kanal 2 und schalte **In** ein.
4. Stelle im Schablonen-Provider **Sperre Fertigung** auf **Bis primäres Crafting-Ergebnis zurückgegeben wurde**. Die
   nächste Schablone wartet dann, bis der Altar fertig ist.

Bei Refined Storage benutzt du in Schritt 3 das Pad an der Schnittstelle. Schritt 4 entfällt.

## Problemlösung

| Du siehst | Lösung |
|---|---|
| Die Zutaten bleiben im System | Prüfe, ob jedes Podest leer ist und ein Pad hat. |
| In der Mitte liegt das falsche Item | Prüfe die Priorität des mittleren Pads und das erste Item der Schablone oder des Rezepts. |

## Siehe auch

- [Max](../logic-pads/keep.md)
- [Priorität und Verteilung](../logic-pads/priority.md)
