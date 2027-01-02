---
navigation:
  title: Logik-Pads
  icon: actualgenerators:logic_pad
  position: 60
item_ids:
  - actualgenerators:logic_pad
translated_from: "62008958"
---

# Logik-Pads

Logik-Pads transportieren Items, Fluide, Energie und Redstone-Signale zwischen Blöcken, ohne Rohre und Kabel. Ein Pad
ist eine flache Platte an einer Seite eines Blocks. Mit Mekanism transportieren Pads auch Chemikalien.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="4" z="1" p:facing="up" />
  <Pad x="4" z="0" side="south" sends="1" />
  <Block id="minecraft:barrel" x="0" z="1" p:facing="up" />
  <Pad x="0" z="0" side="south" receives="1" />
  <Block id="actualgenerators:energy_injector" x="2" z="3" />
  <BoxAnnotation min="4 0 0.8" max="5 1 1" color="#dddddd">
    Dieses Pad holt Items aus dem Fass und sendet sie.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0.8" max="1 1 1" color="#dddddd">
    Dieses Pad empfängt die Items und legt sie in das Fass.
  </BoxAnnotation>
  <BoxAnnotation min="2 0 3" max="3 1 4" color="#dddddd">
    Der Energieinjektor liefert die Energie für den Transport.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Einen Transport einrichten

1. Setze ein Pad an den Block, der senden soll, und eines an den Block, der empfangen soll.
2. Nimm ein <ItemLink id="linking_tool" /> in die Hand, klicke mit rechts auf das erste Pad und erstelle ein Netzwerk.
3. Füge das andere Pad und einen <ItemLink id="energy_injector" /> zum selben Netzwerk hinzu. Der Injektor benötigt Energie.
4. Öffne das erste Pad. Wähle einen Kanal, öffne den Reiter **Items** und schalte **Out** ein.
5. Stelle den Redstone-Modus von **Out** auf **Immer**.
6. Öffne das andere Pad. Wähle denselben Kanal und denselben Reiter und schalte **In** ein.

Ein neues Pad tut nichts, bis du **In**, **Out** oder **Push** einschaltest. **Out** wartet außerdem auf ein
Redstone-Signal, bis du es auf **Immer** stellst.

## Themen

- **Grundlagen:** [Pads platzieren](placing.md), [Netzwerke](networks.md), [Kanäle](channels.md),
  [In, Out und Push](in-out-push.md), [Energieinjektor](energy-injector.md)
- **Einstellungen:** [Max](keep.md), [Menge und Takt](amount-and-delay.md), [Priorität und Verteilung](priority.md),
  [Redstone](redstone.md), [Pad-Upgrades](upgrades.md)
- **Filter:** [Filter](filters.md), [Filtereinträge](filter-entries.md)
- **Viele Pads:** [Labels](labels.md), [Einstellungen kopieren und teilen](sharing-setups.md)
- **Probleme finden:** [Statistik](statistics.md)

## Herstellung

<RecipeFor id="logic_pad" />

## Siehe auch

- [Dein erstes Netzwerk](../start/first-network.md)
- [Items zwischen Truhen bewegen](../tutorials/moving-items.md)
