---
navigation:
  title: Moving Mekanism Chemicals
  parent: tutorials/index.md
  icon: minecraft:glass_bottle
  position: 120
---

# Moving Mekanism Chemicals

With Mekanism installed, Logic Pads can also move chemicals, such as Hydrogen or Sulfuric Acid. This setup moves
Hydrogen from an Electrolytic Separator to a chemical tank.

You need:

- a <ItemLink id="logic_pad" /> for the separator and one for the tank
- an <ItemLink id="energy_injector" /> with power
- a <ItemLink id="linking_tool" />

<OptionalSection modId="mekanism">
<GameScene zoom="4" interactive={true}>
  <Block id="mekanism:electrolytic_separator" x="3" z="0" p:facing="west" />
  <Pad x="3" z="-1" side="south" sends="1" />
  <Block id="mekanism:basic_chemical_tank" x="0" z="0" p:facing="north" />
  <Pad x="0" y="1" z="0" side="down" receives="1" />
  <BoxAnnotation min="3 0 -0.2" max="4 1 0" color="#dddddd">
    This side of the separator outputs Hydrogen.
  </BoxAnnotation>
  <BoxAnnotation min="0 1 0" max="1 1.2 1" color="#dddddd">
    This pad fills the tank.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
</OptionalSection>

## Setup

1. Place a pad on a side of the separator that outputs Hydrogen. You can set the sides in the separator's own side
   configuration.
2. Place a pad on top of the tank.
3. Add both pads and the Energy Injector to one network with the Linking Tool.
4. Open the pad on the separator. In the **Chemicals** tab, turn on **Out** and set its redstone mode to **Always**.
5. Open the pad on the tank. In the **Chemicals** tab, turn on **In**.

[Filters](../logic-pads/filters.md), [Keep](../logic-pads/keep.md) and
[Priority](../logic-pads/priority.md) work the same way as for fluids.

## Storing Chemicals in AE2

Place a pad on an ME Interface to store chemicals in your ME system. This requires the mod Applied Mekanistics. The
system also needs storage cells for chemicals.

## Troubleshooting

| You see | Solution |
|---|---|
| There is no **Chemicals** tab | The tab exists only when Mekanism is installed. |
| Nothing moves | Check that the side with the pad is set to output this chemical. |
| The chemical does not go into the tank | A tank holds only one chemical. Empty it or use another tank. |

## See also

- [Storing into an ME or RS System](me-interface.md)
- [Filter Entries](../logic-pads/filter-entries.md)
