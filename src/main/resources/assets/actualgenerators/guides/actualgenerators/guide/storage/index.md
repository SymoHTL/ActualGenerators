---
navigation:
  title: Storage
  icon: actualgenerators:depot
  position: 80
---

# Storage

The mod has storage for energy, fluids and items.

| Storage | Stores | Use it for |
|---|---|---|
| <ItemLink id="surge_bank" /> | FE | A small, fast energy buffer |
| <ItemLink id="flux_vault" /> | FE | Large amounts of energy |
| <ItemLink id="lead_flux_crystal" /> and better crystals | FE | Energy for your tools and the Arc Suit |
| <ItemLink id="stratum_tank" /> | Fluids | Large amounts of up to <Number of="stratum_tank.fluids" /> fluids |
| <ItemLink id="crate" /> | Items | Large amounts of one item |
| <ItemLink id="depot" /> | Items | Large amounts of many items |

The <ItemLink id="flux_coupler" /> charges the items in your inventory from Flux Crystals.

## Storage Multiblocks

The Flux Vault, the Stratum Tank and the Depot are multiblocks with the same rules:

- They need no power and lose nothing over time.
- Larger sizes store much more per block.
- [Storage Rings](storage-rings.md) in the walls multiply the capacity.
- Hatches can only replace blocks in the top and bottom layers.
- [Storage Add-ons](add-ons.md) give a Stratum Tank or a Depot new functions.
- All hatch tiers are equally fast.
- The front of the controller works as an input and an output. You can connect a pipe, a
  [Logic Pad](../logic-pads/index.md) or an AE2 Storage Bus there.
- A [Filter](../logic-pads/filters.md) in an item or fluid hatch limits what can pass through it.
- A Redstone Hatch outputs a signal that shows how full the multiblock is.

## See also

- [Storage Rings](storage-rings.md)
- [Storage Add-ons](add-ons.md)
- [Building Multiblocks](../multiblocks/building.md)
- [Hatches](../multiblocks/hatches.md)
- [Powering a Room of Machines](../tutorials/powering-machines.md)
