---
navigation:
  title: For Mod Authors
  parent: pack-makers/index.md
  position: 50
---

# For Mod Authors

Logic Pads, machines and hatches use the standard NeoForge capabilities. If your block offers them, it works with this
mod.

## Capabilities

- Items, fluids and Forge Energy use the block capabilities. They are queried for the side that the pad or machine
  touches.
- Flux Crystals, powered tools and the Arc Suit have the item capability for energy.
- With Mekanism installed, pads also use and offer its chemical capability.
- Call `invalidateCapabilities` when the storage that your block offers changes. Pads also query it again after a
  block update.

**A simulated insert must be accurate.** A pad relies on its result. If your block then accepts less, the pad returns the
rest to the source. If the source does not accept it either, items drop at the sending pad, and fluids and energy are
lost. The log then shows a warning.

## Large Amounts

The capabilities cannot report more than 2,147,483,647.

- A larger energy buffer reports this number as its capacity, and its content in the same proportion. The fill level is
  correct.
- A [Stratum Tank](../storage/stratum-tank.md) or [Depot](../storage/depot.md) reports less than it holds. Inserting and
  extracting still work with exact amounts.

Applied Energistics 2 and Refined Storage read the exact amounts at the front of a Stratum Tank or a Depot and at its
output hatches. Jade shows the exact energy, fluid and item amounts.

## Autocrafting

Pattern Providers of Applied Energistics 2 and Autocrafters of Refined Storage can push patterns into a pad.

- A whole pattern goes into one machine. If no machine has enough room, the pad does not accept the pattern.
- The hatches of a formed multiblock count as one machine. This works with Modern Industrialization, Immersive
  Engineering, Oritech, NuclearCraft and Advanced Rocketry. For other mods, each hatch counts as a separate machine.
- If no block can hold all ingredients, the pad spreads them over several blocks. An example is an
  [altar with pedestals](../tutorials/altars.md).
- Patterns with chemicals require Applied Energistics 2 and Applied Mekanistics.

## Claims

Every block that this mod breaks or places for a player fires the NeoForge break or place event with that player. This
includes building and resizing multiblocks, replacing hatches, the Photovore and the World Machines.

A Config Card fires the right-click event for each pad and each machine it changes. Claim mods do not need extra support for this mod.

## See also

- [Tags](tags.md)
- [Recipe Types](recipe-types.md)
