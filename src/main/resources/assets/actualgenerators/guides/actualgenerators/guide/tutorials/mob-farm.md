---
navigation:
  title: A Mob Farm
  parent: tutorials/index.md
  icon: minecraft:spawner
  position: 150
---

# A Mob Farm

An Arc Pylon kills the mobs of a monster spawner and collects their drops and experience.

You need:

- a monster spawner
- an <ItemLink id="arc_pylon" /> and an <ItemLink id="iron_tier_upgrade" />
- 3 <ItemLink id="logic_pad" />s: for the Arc Pylon, the chest and the generator
- an <ItemLink id="energy_injector" /> with power
- a <ItemLink id="linking_tool" />

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:spawner" x="1" y="0" z="1" />
  <Block id="actualgenerators:arc_pylon" x="1" y="1" z="1" p:facing="north" p:half="lower" />
  <Block id="actualgenerators:arc_pylon" x="1" y="2" z="1" p:facing="north" p:half="upper" />
  <Pad x="1" y="1" z="0" side="south" sends="1" receives="1" />
  <Block id="minecraft:chest" x="4" y="0" z="1" p:facing="north" />
  <Pad x="4" y="0" z="0" side="south" receives="1" />
  <BoxAnnotation min="1 1 0.8" max="2 2 1" color="#dddddd">
    This pad sends the drops and receives energy.
  </BoxAnnotation>
  <BoxAnnotation min="4 0 0.8" max="5 1 1" color="#dddddd">
    This pad puts the drops into the chest.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Dig out a room of 9×9 blocks around the spawner. Make it at least 3 blocks high and do not light it.
2. Place the Arc Pylon on top of the spawner and insert the Iron Tier Upgrade.
3. Open the **Area** tab and set the **Size** of **X** and **Z** to 9.
4. Place a pad on the Arc Pylon, one on the chest and one on your generator. Add all pads and the Energy Injector to one
   network.
5. Open the pad on the Arc Pylon. In the **Items** tab, turn on **Out** and set its redstone mode to **Always**. In the
   **Energy** tab, turn on **In**.
6. Open the pad on the chest. In the **Items** tab, turn on **In**.
7. Open the pad on the generator. In the **Energy** tab, turn on **Out** and set its redstone mode to **Always**.

The spawner works only while you are within 16 blocks.

To get the experience, open the Arc Pylon and click its tank with an empty hand.

## Energy from a Spawner

This Arc Pylon uses up to <Number of="2 * energy_tiers.energyPerTick[1]" unit="FE/t" />. A
<ItemLink id="spawner_siphon" /> on a **different** spawner generates
<Number of="spawner_siphon.energyPerSpawn * 4 / 500" unit="FE/t" />. A siphon on the same spawner would stop the mobs.

## Troubleshooting

| You see | Solution |
|---|---|
| No mobs spawn | Remove all torches and other light around the spawner. |
| "Output is full" | Empty the chest. The Arc Pylon stops when its slots are full. |
| "Not enough energy" | Check the **Energy** tab of both pads. |

## See also

- [Arc Pylon](../world/arc-pylon.md)
- [Sorting a Storage Room](sorting.md)
