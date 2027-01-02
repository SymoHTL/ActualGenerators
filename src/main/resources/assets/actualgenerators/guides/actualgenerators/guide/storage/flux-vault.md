---
navigation:
  title: Flux Vault
  parent: storage/index.md
  icon: actualgenerators:flux_vault
  position: 20
item_ids:
  - actualgenerators:flux_vault
  - actualgenerators:flux_rack
  - actualgenerators:flux_glass
---

# Flux Vault

The Flux Vault is a multiblock that stores large amounts of FE. Its capacity depends on the
[Flux Crystals](flux-crystals.md) inside.

<Multiblock id="flux_vault">
  <BlockAnnotationTemplate id="actualgenerators:flux_vault">
    The controller. Right-click it to open the window.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:flux_rack">
    Holds 4 Flux Crystals.
  </BlockAnnotationTemplate>
  <BlockAnnotationTemplate id="actualgenerators:flux_glass">
    The walls can be Flux Glass or Pressure Casing.
  </BlockAnnotationTemplate>
</Multiblock>

## Building

1. Place the controller, open it and go to the **Build** tab. It lists the blocks that are still missing.
2. Click the eye to preview the structure, or **Build** to place the blocks from your inventory.
3. Add an Energy Input Hatch and an Energy Output Hatch. They can replace any Pressure Casing in the top or bottom
   layer.
4. Put Flux Crystals into the vault. One button in the window inserts all crystals from your inventory.

## Sizes

A crystal stores <Number of="flux_vault.crystalFactor" /> times as much energy in the vault. The capacity of the
whole vault also doubles with every <Number of="flux_vault.crystalsPerDoubling" /> crystals.

| Size | Flux Racks | With Lead crystals | With Darmstadtium crystals |
|---|---|---|---|
| 3×3×3 | 1 | <Number of="lead_flux_crystal.capacity * flux_vault.crystalFactor * 4 * 2 ^ (4 / flux_vault.crystalsPerDoubling)" unit="FE" /> | <Number of="darmstadtium_flux_crystal.capacity * flux_vault.crystalFactor * 4 * 2 ^ (4 / flux_vault.crystalsPerDoubling)" unit="FE" /> |
| 5×5×5 | 27 | <Number of="lead_flux_crystal.capacity * flux_vault.crystalFactor * 108 * 2 ^ (108 / flux_vault.crystalsPerDoubling)" unit="FE" /> | <Number of="darmstadtium_flux_crystal.capacity * flux_vault.crystalFactor * 108 * 2 ^ (108 / flux_vault.crystalsPerDoubling)" unit="FE" /> |
| 7×7×7 | 125 | <Number of="lead_flux_crystal.capacity * flux_vault.crystalFactor * 500 * 2 ^ (500 / flux_vault.crystalsPerDoubling)" unit="FE" /> | <Number of="darmstadtium_flux_crystal.capacity * flux_vault.crystalFactor * 500 * 2 ^ (500 / flux_vault.crystalsPerDoubling)" unit="FE" /> |
| 9×9×9 | 343 | <Number of="lead_flux_crystal.capacity * flux_vault.crystalFactor * 1372 * 2 ^ (1372 / flux_vault.crystalsPerDoubling)" unit="FE" /> | <Number of="darmstadtium_flux_crystal.capacity * flux_vault.crystalFactor * 1372 * 2 ^ (1372 / flux_vault.crystalsPerDoubling)" unit="FE" /> |

1 GFE is 1,000,000,000 FE, and 1 TFE is 1,000 GFE. You can mix different crystals.

## Removing Crystals

Click a crystal in the window to take it out. Crystals from a formed vault are always empty. If the vault needs a
crystal for its stored energy, use some of the energy first.

**Do not break a Flux Rack or the controller of a charged vault.** You lose all energy that does not fit into the
crystals. Breaking a wall is safe.

## Troubleshooting

<Status ids="not_formed" />

## Crafting

<Row>
<RecipeFor id="flux_vault" />
<RecipeFor id="flux_rack" />
</Row>
<RecipeFor id="flux_glass" />

## See also

- [Storage](index.md)
- [Building Multiblocks](../multiblocks/building.md)
- [Resizing Multiblocks](../multiblocks/resizing.md)
