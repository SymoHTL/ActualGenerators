---
navigation:
  title: Storage Rings
  parent: storage/index.md
  icon: actualgenerators:steel_storage_ring
  position: 45
item_ids:
  - actualgenerators:steel_storage_ring
  - actualgenerators:tungsten_storage_ring
  - actualgenerators:darmstadtium_storage_ring
  - actualgenerators:exotic_matter_storage_ring
item_sections:
  types: [steel_storage_ring, tungsten_storage_ring, darmstadtium_storage_ring, exotic_matter_storage_ring]
---

# Storage Rings

Storage Rings multiply the capacity of a [Flux Vault](flux-vault.md), a [Stratum Tank](stratum-tank.md) or a
[Depot](depot.md). They form a band around the walls.

<Multiblock id="storage_rings">
  <BlockAnnotationTemplate id="actualgenerators:steel_storage_ring">
    The band goes around all four walls in the middle layer.
  </BlockAnnotationTemplate>
</Multiblock>

## <a name="types" />Types

| Storage Ring | Capacity |
|---|---|
| <ItemLink id="steel_storage_ring" /> | ×<Number of="stores.ringFactors[0]" /> |
| <ItemLink id="tungsten_storage_ring" /> | ×<Number of="stores.ringFactors[1]" /> |
| <ItemLink id="darmstadtium_storage_ring" /> | ×<Number of="stores.ringFactors[2]" /> |
| <ItemLink id="exotic_matter_storage_ring" /> | Too much |

## Building the Band

| Size | Storage Rings |
|---|---|
| 3×3×3 | 8 |
| 5×5×5 | 16 |
| 7×7×7 | 24 |
| 9×9×9 | 32 |

**Build** and **Rebuild** use the Storage Rings in your inventory if you have enough for the whole band. You need
enough rings of one type.

To add rings by hand, sneak and right-click a block in the middle layer of the walls with a Storage Ring. The ring
replaces the block. You can also replace a ring with a better one this way.

## Rules

- The band must be closed. A band with a gap has no effect, but you can still use the storage.
- If you mix types, the weakest ring counts.

## Removing Storage Rings

You lose nothing when you remove a ring. A tank or a Depot that is too full keeps its contents and accepts nothing
new until there is room again. A Flux Vault seals the energy that no longer fits. You can use it again when the band
is closed.

**Do not break the controller of a Flux Vault with sealed energy.** You lose all energy that does not fit into the
crystals.

## Crafting

<Row>
<RecipeFor id="steel_storage_ring" />
<RecipeFor id="tungsten_storage_ring" />
</Row>
<Row>
<RecipeFor id="darmstadtium_storage_ring" />
<RecipeFor id="exotic_matter_storage_ring" />
</Row>

The last ring needs [Exotic Matter](../materials/exotic-matter.md), which comes from a black hole.

## See also

- [Storage Add-ons](add-ons.md)
- [Storage](index.md)
- [Resizing Multiblocks](../multiblocks/resizing.md)
