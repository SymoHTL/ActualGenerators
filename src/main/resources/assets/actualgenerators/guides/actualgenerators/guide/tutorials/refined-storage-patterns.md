---
navigation:
  title: "Refined Storage: Autocrafting"
  parent: tutorials/index.md
  icon: minecraft:crafter
  position: 90
---

# Refined Storage: Autocrafting

This setup connects one Autocrafter to many machines. All ingredients of a pattern go to the same machine.

You need:

- an Autocrafter with processing patterns
- an Interface on the same Refined Storage network
- a <ItemLink id="logic_pad" /> for the Autocrafter, one for the Interface and two for each machine
- an <ItemLink id="energy_injector" /> with power
- a <ItemLink id="linking_tool" />

<OptionalSection modId="refinedstorage">
<GameScene zoom="4" interactive={true}>
  <Block id="refinedstorage:autocrafter" x="4" z="1" p:direction="up" p:active="true" />
  <Pad x="4" y="1" z="1" side="down" sends="1" />
  <Block id="refinedstorage:interface" x="5" z="1" p:active="true" />
  <Pad x="5" y="1" z="1" side="down" receives="2" />
  <Block id="minecraft:furnace" x="0" z="1" />
  <Block id="minecraft:furnace" x="1" z="1" />
  <Block id="minecraft:furnace" x="2" z="1" />
  <Pad x="0" y="1" z="1" side="down" receives="1" />
  <Pad x="1" y="1" z="1" side="down" receives="1" />
  <Pad x="2" y="1" z="1" side="down" receives="1" />
  <BoxAnnotation min="4 1 1" max="5 1.2 2" color="#dddddd">
    The Autocrafter faces this pad. **Push** is on.
  </BoxAnnotation>
  <BoxAnnotation min="5 1 1" max="6 1.2 2" color="#dddddd">
    This pad returns the results to the storage system.
  </BoxAnnotation>
  <BoxAnnotation min="0 1 1" max="3 1.2 2" color="#dddddd">
    These pads put the ingredients into the machines.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
</OptionalSection>

## Sending the Ingredients

1. Place a pad on the side that the Autocrafter faces. Place another pad on the input side of each machine.
2. Add all pads and the Energy Injector to one network with the Linking Tool.
3. Open the pad on the Autocrafter. In the **Items** tab, turn on **Push**. Leave **Out** off.
4. Open the pad on each machine and turn on **In**.
5. Set the Autocrafter to **Lock until connected machine is empty**. Each new pattern then goes to an empty machine.

If a pattern contains a fluid, also turn on **Push** and **In** in the **Fluids** tab.

## Returning the Results

1. Place a pad on the output side of each machine and one on the Interface. Add them to the network.
2. Open the pad on the output side and select channel 2. Turn on **Out** and set its redstone mode to **Always**.
3. Open the pad on the Interface. Select channel 2 and turn on **In**.

## Troubleshooting

| You see | Solution |
|---|---|
| The ingredients stay in the system | Check that the pad is on the side that the Autocrafter faces. |
| All patterns go into the same machine | Check the lock mode of the Autocrafter. |
| The crafting job never finishes | The results do not return. Check channel 2 and the Energy Injector. |

## See also

- [One Setup for Many Machines](copying-pads.md)
- [Storing into an ME or RS System](me-interface.md)
