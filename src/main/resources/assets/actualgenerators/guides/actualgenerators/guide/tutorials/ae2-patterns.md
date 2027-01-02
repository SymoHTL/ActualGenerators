---
navigation:
  title: "AE2: Autocrafting with Many Machines"
  parent: tutorials/index.md
  icon: minecraft:crafting_table
  position: 80
---

# AE2: Autocrafting with Many Machines

This setup connects one ME Pattern Provider to many machines. All ingredients of a pattern go to the same machine.

You need:

- an ME Pattern Provider with processing patterns
- a <ItemLink id="logic_pad" /> for the provider and two for each machine
- an <ItemLink id="energy_injector" /> with power
- a <ItemLink id="linking_tool" />

<OptionalSection modId="ae2">
<GameScene zoom="4" interactive={true}>
  <Block id="ae2:pattern_provider" x="4" z="0" />
  <Pad x="4" z="-1" side="south" sends="1" receives="2" />
  <Block id="minecraft:furnace" x="0" z="1" />
  <Block id="minecraft:furnace" x="1" z="1" />
  <Block id="minecraft:furnace" x="2" z="1" />
  <Pad x="0" y="1" z="1" side="down" receives="1" />
  <Pad x="1" y="1" z="1" side="down" receives="1" />
  <Pad x="2" y="1" z="1" side="down" receives="1" />
  <BoxAnnotation min="4 0 -0.2" max="5 1 0" color="#dddddd">
    **Push** is on for channel 1 and **In** is on for channel 2.
  </BoxAnnotation>
  <BoxAnnotation min="0 1 1" max="3 1.2 2" color="#dddddd">
    These pads put the ingredients into the machines.
  </BoxAnnotation>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>
</OptionalSection>

## Sending the Ingredients

1. Place a pad on the Pattern Provider and one on the input side of each machine.
2. Add all pads and the Energy Injector to one network with the Linking Tool.
3. Open the pad on the Pattern Provider. In the **Items** tab, turn on **Push**. Leave **Out** off.
4. Open the pad on each machine and turn on **In**.
5. Turn on **Blocking Mode** in the Pattern Provider. Each new pattern then goes to an empty machine.

If a pattern contains a fluid, also turn on **Push** and **In** in the **Fluids** tab.

## Returning the Results

Use a second channel for the results. Otherwise, they could go into other machines.

1. Place a pad on the output side of each machine and add it to the network.
2. Select channel 2 in this pad. Turn on **Out** and set its redstone mode to **Always**.
3. Open the pad on the Pattern Provider. Select channel 2 and turn on **In**.

## Multiblocks

Place a pad on every input hatch that the recipe needs. This works with the multiblocks of Actual Generators, Modern
Industrialization, Immersive Engineering, Oritech, NuclearCraft and Advanced Rocketry. With other mods, each multiblock
needs its own channel.

## Troubleshooting

| You see | Solution |
|---|---|
| The ingredients stay in the system | No machine has room for all ingredients. Check the **Items** and **Fluids** tabs of the pads. |
| All patterns go into the same machine | Turn on **Blocking Mode**. |
| The crafting job never finishes | The results do not return. Check channel 2 and the Energy Injector. |

## See also

- [One Setup for Many Machines](copying-pads.md)
- [Autocrafting on an Altar](altars.md)
