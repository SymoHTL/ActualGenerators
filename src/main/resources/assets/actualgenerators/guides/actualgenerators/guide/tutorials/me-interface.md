---
navigation:
  title: Storing into an ME or RS System
  parent: tutorials/index.md
  icon: minecraft:ender_chest
  position: 110
---

# Storing into an ME or RS System

A Logic Pad on an Interface stores items and fluids directly in your AE2 or Refined Storage system.

You need:

- an ME Interface (AE2) or an Interface (Refined Storage)
- a <ItemLink id="logic_pad" /> for the Interface and one for each chest or machine
- an <ItemLink id="energy_injector" /> with power
- a <ItemLink id="linking_tool" />

<OptionalSection modId="ae2">
<GameScene zoom="4" interactive={true}>
  <Block id="ae2:interface" x="0" z="0" />
  <Pad x="0" z="-1" side="south" receives="1" />
  <Block id="minecraft:chest" x="4" z="0" p:facing="north" />
  <Pad x="4" z="-1" side="south" sends="1" />
  <BoxAnnotation min="0 0 -0.2" max="1 1 0" color="#dddddd">
    This pad stores everything it receives in the ME system.
  </BoxAnnotation>
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    This pad sends the items from the chest.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
</OptionalSection>

## Setup

1. Place a pad on the Interface and one on each chest or machine you want to empty.
2. Add all pads and the Energy Injector to one network with the Linking Tool.
3. Open the pad on the Interface. In the **Items** tab, turn on **In**.
4. Open the other pads. Turn on **Out** and set its redstone mode to **Always**.

For fluids, do the same in the **Fluids** tab.

## Settings on an Interface

| Setting | Effect |
|---|---|
| **In** | Stores items in the whole system, not only in the slots of the Interface. |
| **Keep** on **In** | Stops when the whole system holds this many of an item. |
| **Out** | Sends only the items that the Interface keeps in stock. Set them in the window of the Interface. |

**Example:** Set **Keep** to 10,000 on the pad that stores cobblestone. Your cobblestone generator then stops at 10,000 instead of
filling the whole system.

## Troubleshooting

| You see | Solution |
|---|---|
| Nothing is stored | Check that the system has free space and power. In AE2, the Interface also needs a free ME channel. |
| **Out** sends nothing | Set the item in the Interface first. |

## See also

- [AE2: Autocrafting with Many Machines](ae2-patterns.md)
- [Keep](../logic-pads/keep.md)
