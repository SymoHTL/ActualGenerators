---
navigation:
  title: Black Hole
  parent: multiblocks/index.md
  icon: actualgenerators:exotic_matter
  position: 110
---

# Black Hole

A black hole is the only source of <ItemLink id="exotic_matter" />. It destroys everything around it, so prepare well
before you create one.

1. Create a black hole in the largest [Particle Collider](particle-collider.md).
2. Use a [Containment Cell](containment-cell.md) on the black hole.
3. Shoot Compound Pebbles closely past it to make [Exotic Matter](../materials/exotic-matter.md).

Build the collider far away from your base. The black hole appears in the detector and destroys the blocks around it.

## The Loose Black Hole

A black hole that is not in a cell destroys all blocks in its range. The range grows by one block every
<Number of="black_hole.ticksPerBlock" unit="ticks" />, up to <Number of="black_hole.reach" unit="blocks" />. Destroyed
blocks drop nothing, and the items in a destroyed chest are lost.

The black hole pulls items, mobs and players within <Number of="black_hole.pullRange" unit="blocks" />. Items that touch
it are destroyed, and mobs and players die. In Creative mode, flying players are not pulled.

It does not destroy unbreakable blocks such as bedrock, blocks that its owner is not allowed to break, graves of other
mods, Exotic Matter and Containment Cells. Obsidian is destroyed.

A black hole that swallows too much at once collapses and disappears. This happens in two cases:

- It is surrounded by solid rock. On the surface, the blocks around it are not enough.
- Its size is 100%, and more than <Number of="black_hole.overfedAtMost" unit="items" /> are thrown in.

## Size

A new black hole has a size of <Number of="black_hole.bornSize" unit="%" />. The size can go up to 100%.

| Event | Size |
|---|---|
| The black hole destroys a block or an item | +<Number of="black_hole.sizePerBlockOrItem" unit="%" /> |
| A Compound Pebble falls in | +<Number of="black_hole.pebbleEaten" unit="%" /> |
| A Compound Pebble splits | -<Number of="black_hole.pebbleSplitLeast" unit="%" /> to -<Number of="black_hole.pebbleSplitMost" unit="%" /> |
| Every <Number of="black_hole.ticksPerPercentLost" unit="ticks" /> | -1% |

Below <Number of="black_hole.fadesBelow" unit="%" /> the black hole disappears. A new black hole that receives nothing
lasts for about <Number of="floor((black_hole.bornSize - black_hole.fadesBelow) * black_hole.ticksPerPercentLost / 72000 + 0.5)" unit="hours" />.
The time only counts while its chunk is loaded.

## Real Black Holes

- Light from the falling matter pushes other matter away, so a black hole can only take in a limited amount at a time.
  This is the Eddington limit.
- A black hole slowly loses mass on its own. This is called Hawking radiation.
