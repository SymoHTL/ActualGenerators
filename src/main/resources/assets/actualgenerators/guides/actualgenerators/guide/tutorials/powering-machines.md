---
navigation:
  title: Powering a Room of Machines
  parent: tutorials/index.md
  icon: actualgenerators:surge_bank
  position: 30
---

# Powering a Room of Machines

This setup supplies every machine in a room with energy from one source. Sending energy costs nothing, so you do not
need an Energy Injector.

You need:

- a <ItemLink id="logic_pad" /> for the energy source and one for each machine
- a <ItemLink id="linking_tool" />
- a <ItemLink id="config_card" />

<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:surge_bank" x="4" p:facing="north" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <Block id="actualgenerators:crystal_charger" x="0" z="1" p:facing="north" />
  <Block id="actualgenerators:crystal_charger" x="1" z="1" p:facing="north" />
  <Block id="actualgenerators:crystal_charger" x="2" z="1" p:facing="north" />
  <Pad x="0" y="1" z="1" side="down" receives="1" />
  <Pad x="1" y="1" z="1" side="down" receives="1" />
  <Pad x="2" y="1" z="1" side="down" receives="1" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    This pad takes energy out of the Surge Bank. A Surge Bank outputs energy only at its front.
  </BoxAnnotation>
  <BoxAnnotation min="0 1 1" max="3 1.2 2" color="#dddddd">
    These pads supply the machines.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Setup

1. Place a pad on your generator or energy storage. Choose a side that outputs energy.
2. Place a pad on each machine. On a multiblock, place it on the Energy Input Hatch.
3. Create a [network](../logic-pads/networks.md) with the Linking Tool and use the tool on each pad.
4. Open the pad on the energy source. In the **Energy** tab, turn on **Out** and set its redstone mode to **Always**.
5. Open the pad on one machine. In the **Energy** tab, turn on **In**.
6. Copy the settings of that pad to the other machines with the Config Card.

## More Energy

A pad without an upgrade sends up to <Number of="logic_pads.energyPerTick[0]" unit="FE/t" />. An Iron Tier Upgrade raises
this to <Number of="logic_pads.energyPerTick[1]" unit="FE/t" />. Only the pad on the energy source needs the
[upgrade](../logic-pads/upgrades.md).

If you do not have enough energy for all machines, give the most important ones a higher
[Priority](../logic-pads/priority.md).

## Troubleshooting

| You see | Solution |
|---|---|
| **Out** shows "waits" | Set its redstone mode to **Always**. |
| The machines get no energy | Check that **Out** and **In** are on in the **Energy** tab, not in the **Items** tab. |
| The machines get too little energy | Put a Tier Upgrade into the pad on the source, or build more generators. |

## See also

- [One Setup for Many Machines](copying-pads.md)
- [Generators Compared](../generators/index.md)
