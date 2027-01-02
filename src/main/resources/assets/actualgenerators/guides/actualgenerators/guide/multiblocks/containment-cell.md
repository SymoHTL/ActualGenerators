---
navigation:
  title: Containment Cell
  parent: multiblocks/index.md
  icon: actualgenerators:containment_cell
  position: 120
item_ids:
  - actualgenerators:containment_cell
---

# Containment Cell

The Containment Cell holds a [black hole](black-hole.md) in a force field. It is a single item that builds the whole
structure for you.

<GameScene zoom="4" interactive={true}>
  <ImportStructure src="../structures/containment_cell.snbt" />
  <BlockAnnotationTemplate id="actualgenerators:containment_cell">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:redstone_hatch">
    Outputs the size of the black hole.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:energy_input_hatch">
    Hatches can replace the edge of the base.
  </BlockAnnotationTemplate>
  <IsometricCamera yaw="225" pitch="30" />
</GameScene>

<Facts>
  <Fact label="Size" text="5×5×5" />
  <Fact label="Energy use" of="black_hole.cellEnergyPerTick" unit="FE/t" />
  <Fact label="Energy buffer" of="black_hole.cellEnergyPerTick * black_hole.cellTicksHeld" unit="FE" />
</Facts>

## Placing the Cell

Right-click a loose black hole with the Containment Cell. The cell builds itself around the black hole in 40 ticks. Blocks
in its way are broken and drop in front of it.

The black hole must not be larger than <Number of="black_hole.cellHoldsAtMost" unit="%" />. If a block cannot be removed,
a message shows which one.

## Energy

The cell comes with a full energy buffer, which lasts for <Number of="black_hole.cellTicksHeld" unit="ticks" />. Connect
energy during this time: sneak and right-click the edge of the base with an Energy Input Hatch. The energy in the cell
cannot be extracted.

The cell uses energy whenever its chunk is loaded.

## Feeding the Black Hole

Items, arrows and pebbles pass through the force field. Players and mobs do not. Drop items into the cell, or add an Item
Input Hatch to the base. The hatch stops when the black hole reaches <Number of="black_hole.cellFedUpTo" unit="%" />.

## How the Black Hole Breaks Out

The cell is destroyed and the black hole is loose again in these cases:

- The energy buffer is empty.
- A block of the cell is broken.
- The black hole is larger than <Number of="black_hole.cellBreaksAbove" unit="%" /> for
  <Number of="black_hole.cellBreakTicks" unit="ticks" />.

You can use another cell on it.

## Redstone Signal

The cell has a [Redstone Hatch](hatches.md) on each side of its base. Each one outputs the size of the black hole. There is
no signal without a black hole.

| Size | Signal |
|---|---|
| 30% | 5 |
| 50% | 8 |
| 80% | 12 |
| 90% | 13 |
| 100% | 15 |

## Removing the Cell

When the black hole is gone, sneak and right-click the cell with a Wrench. You get the Containment Cell back.

## Troubleshooting

<Status ids="no_power, no_energy_hatch, too_large, no_hole" />

## Crafting

<RecipeFor id="containment_cell" />
