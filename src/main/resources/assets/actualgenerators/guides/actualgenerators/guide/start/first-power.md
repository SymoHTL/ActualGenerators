---
navigation:
  title: Your First Power
  parent: start/index.md
  icon: actualgenerators:corrosion_cell
  position: 20
---

# Your First Power

The Corrosion Cell is a good first generator. It generates <Number of="corrosion_cell.energyPerTick" unit="FE/t" /> by
oxidizing copper blocks.

FE is the unit of energy. FE/t means FE per tick, and one second has 20 ticks.

You need:

- a <ItemLink id="corrosion_cell" />
- copper blocks that are not waxed
- a machine to power, such as the <ItemLink id="resonance_crusher" />

<GameScene zoom="4" interactive={true}>
  <Block id="actualgenerators:corrosion_cell" x="1" z="0" p:facing="north" />
  <Block id="actualgenerators:resonance_crusher" x="0" z="0" p:facing="north" />
  <BlockAnnotationTemplate id="actualgenerators:corrosion_cell">
    Generates energy and sends it to the machine beside it.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:resonance_crusher">
    Receives energy on every side.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

## Finding Salt

You need <ItemLink id="salt" /> to craft the Corrosion Cell. To get it, mine <ItemLink id="rock_salt" /> with any pickaxe. It generates in
stone between Y 0 and Y 192 and is most common around Y 96.

## Setup

1. Place the Corrosion Cell directly beside the machine.
2. Insert copper blocks into the Corrosion Cell.
3. Click the **Side configuration** button in its window and choose the **Energy** tab.
4. Turn on **Auto-output**. This is the button labeled **Out**.

![The Side configuration of the Corrosion Cell with Auto-output turned on](../pictures/side-auto-output.png)

Each pass oxidizes a copper block by one stage. You can insert the block again until it is Oxidized Copper. All three
stages together generate <Number of="3 * corrosion_cell.energyPerTick * corrosion_cell.ticksPerStage" unit="FE" />.

## Troubleshooting

| You see | Solution |
|---|---|
| The machine gets no energy | Turn on **Auto-output** for **Energy** in the Corrosion Cell. |
| "Output is full" | Take the oxidized blocks out of the Corrosion Cell. |
| "Energy buffer full" | The machine is full of energy or not connected. Check **Auto-output**. |

<RecipeFor id="corrosion_cell" />

## See also

- [Your First Network](first-network.md)
- [Generators Compared](../generators/index.md)
- [Sides and Auto-output](../machines/sides.md)
