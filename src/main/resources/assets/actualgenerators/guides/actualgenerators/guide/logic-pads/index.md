---
navigation:
  title: Logic Pads
  icon: actualgenerators:logic_pad
  position: 60
item_ids:
  - actualgenerators:logic_pad
---

# Logic Pads

Logic Pads move items, fluids, energy and redstone signals between blocks without pipes or cables. A pad is a flat
plate on one face of a block. With Mekanism installed, pads also move chemicals.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:barrel" x="4" z="1" p:facing="up" />
  <Pad x="4" z="0" side="south" sends="1" />
  <Block id="minecraft:barrel" x="0" z="1" p:facing="up" />
  <Pad x="0" z="0" side="south" receives="1" />
  <Block id="actualgenerators:energy_injector" x="2" z="3" />
  <BoxAnnotation min="4 0 0.8" max="5 1 1" color="#dddddd">
    This pad takes items out of the barrel and sends them.
  </BoxAnnotation>
  <BoxAnnotation min="0 0 0.8" max="1 1 1" color="#dddddd">
    This pad receives the items and puts them into the barrel.
  </BoxAnnotation>
  <BoxAnnotation min="2 0 3" max="3 1 4" color="#dddddd">
    The Energy Injector supplies the energy for the transfer.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setting Up a Transfer

1. Place one pad on the block that sends and one on the block that receives.
2. Right-click the first pad with a <ItemLink id="linking_tool" /> and create a network.
3. Add the other pad and a powered <ItemLink id="energy_injector" /> to the same network.
4. Open the first pad. Choose a channel, open the **Items** tab and turn on **Out**.
5. Set the redstone mode of **Out** to **Always**.
6. Open the other pad. Choose the same channel and tab, and turn on **In**.

A new pad does nothing until you turn on **In**, **Out** or **Push**. **Out** also waits for a redstone signal until you set it to **Always**.

## Topics

- **Basics:** [Placing Pads](placing.md), [Networks](networks.md), [Channels](channels.md),
  [In, Out and Push](in-out-push.md), [Energy Injector](energy-injector.md)
- **Settings:** [Keep](keep.md), [Amount and Delay](amount-and-delay.md), [Priority and Spread](priority.md),
  [Redstone](redstone.md), [Pad Upgrades](upgrades.md)
- **Filters:** [Filters](filters.md), [Filter Entries](filter-entries.md)
- **Many pads:** [Labels](labels.md), [Copying and Sharing Setups](sharing-setups.md)
- **Finding problems:** [Statistics](statistics.md)

## Crafting

<RecipeFor id="logic_pad" />

## See also

- [Your First Network](../start/first-network.md)
- [Moving Items Between Chests](../tutorials/moving-items.md)
