---
navigation:
  title: Energy Injector
  parent: logic-pads/index.md
  icon: actualgenerators:energy_injector
  position: 130
item_ids:
  - actualgenerators:energy_injector
---

# Energy Injector

The Energy Injector supplies the FE that a network needs to move items, fluids and chemicals.

<Row>
<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:energy_injector" x="0" />
  <Block id="actualgenerators:surge_bank" x="1" />
  <BlockAnnotationTemplate id="actualgenerators:energy_injector">
    Draws energy from the Surge Bank automatically.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
<Facts id="energy_injector">
  <Fact label="Energy buffer" of="logic_pads.injectorCapacity" unit="FE" />
</Facts>
</Row>

## Setup

1. Place the Energy Injector next to a generator or energy storage. It draws energy from there automatically.
2. Right-click it with a <ItemLink id="linking_tool" /> and choose your network.

You can also supply it through a Logic Pad on the same network.

## Energy Costs

| What is moved | Cost |
|---|---|
| Items | <Number of="logic_pads.energyPerItem" unit="FE" /> per item |
| Fluids and chemicals | <Number of="logic_pads.energyPerBucket" unit="FE" /> per bucket |
| Energy and redstone signals | Free |
| Anything sent with **Push** | Free |

Without power, **Out** stops for items, fluids and chemicals.

## Extending the Reach

The Energy Injector has slots for <ItemLink id="link_range_upgrade" /> and <ItemLink id="unbound_link_card" />.
[Networks](networks.md) lists the reach of each.

## Network Overview

The overview shows everything on a network. Open a pad, click the network's name and then the eye next to the network.

| Tab | Content |
|---|---|
| **Live** | How much each channel moves right now |
| **Pads** | All pads, and what is wrong if one does not work |
| **Injectors** | All Energy Injectors and the FE they contain |

Click a line in **Pads** or **Injectors** to make that block flash in the world.

## Crafting

<RecipeFor id="energy_injector" />

## See also

- [Statistics](statistics.md)
- [Charging Tools Wirelessly](../tutorials/wireless-charging.md)
