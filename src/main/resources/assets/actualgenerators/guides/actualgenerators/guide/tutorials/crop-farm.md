---
navigation:
  title: An Automatic Farm
  parent: tutorials/index.md
  icon: minecraft:wheat
  position: 140
---

# An Automatic Farm

A Harvester harvests and replants a field. This setup sends the crops to a chest and supplies the Harvester with energy.

You need:

- a <ItemLink id="harvester" />
- 3 <ItemLink id="logic_pad" />s: for the Harvester, the chest and the generator
- an <ItemLink id="energy_injector" /> with power
- a <ItemLink id="linking_tool" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:water" x="0" z="0" />
  <Block id="minecraft:farmland" x="1" z="0" p:moisture="7" />
  <Block id="minecraft:farmland" x="2" z="0" p:moisture="7" />
  <Block id="minecraft:farmland" x="0" z="1" p:moisture="7" />
  <Block id="minecraft:dirt" x="1" z="1" />
  <Block id="minecraft:farmland" x="2" z="1" p:moisture="7" />
  <Block id="minecraft:farmland" x="0" z="2" p:moisture="7" />
  <Block id="minecraft:farmland" x="1" z="2" p:moisture="7" />
  <Block id="minecraft:farmland" x="2" z="2" p:moisture="7" />
  <Block id="minecraft:wheat" x="1" y="1" z="0" p:age="2" />
  <Block id="minecraft:wheat" x="2" y="1" z="0" p:age="7" />
  <Block id="minecraft:wheat" x="0" y="1" z="1" p:age="2" />
  <Block id="minecraft:wheat" x="2" y="1" z="1" p:age="7" />
  <Block id="minecraft:wheat" x="0" y="1" z="2" p:age="7" />
  <Block id="minecraft:wheat" x="1" y="1" z="2" p:age="7" />
  <Block id="minecraft:wheat" x="2" y="1" z="2" p:age="7" />
  <Block id="actualgenerators:harvester" x="1" y="1" z="1" p:facing="north" />
  <Pad x="1" y="2" z="1" side="down" sends="1" receives="1" />
  <Block id="minecraft:chest" x="5" y="0" z="1" p:facing="north" />
  <Pad x="5" y="0" z="0" side="south" receives="1" />
  <BoxAnnotation min="1 2 1" max="2 2.2 2" color="#dddddd">
    This pad sends the crops and receives energy.
  </BoxAnnotation>
  <BoxAnnotation min="5 0 0.8" max="6 1 1" color="#dddddd">
    This pad puts the crops into the chest.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Place the Harvester in the middle of a 5×5 field, at the same height as the crops. Plant the field once yourself.
2. Open the Harvester and click the **Side configuration** button. In the **Items** tab, click **T** (Top) until it is
   set to **Output**.
3. Place a pad on top of the Harvester, one on the chest and one on your generator. Add all pads and the Energy
   Injector to one network.
4. Open the pad on the Harvester. In the **Items** tab, turn on **Out** and set its redstone mode to **Always**. In the
   **Energy** tab, turn on **In**.
5. Open the pad on the chest. In the **Items** tab, turn on **In**.
6. Open the pad on the generator. In the **Energy** tab, turn on **Out** and set its redstone mode to **Always**.

## Without Logic Pads

Place a chest on top of the Harvester. Set **T** to **Output** as above and turn on **Auto-output** in the **Items** tab.
Place a generator beside the Harvester and turn on its **Auto-output** for energy.

## Larger Fields and Trees

A [Tier Upgrade](../upgrades/tiers.md) allows a larger [area](../world/index.md). Set the new size in the **Area** tab.
The same setup also works for a tree farm.

## Troubleshooting

<Status ids="nothing_ripe, no_room, no_power" />

## See also

- [Harvester](../world/harvester.md)
- [Sorting a Storage Room](sorting.md)
