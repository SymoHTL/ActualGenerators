---
navigation:
  title: Arc Caster
  parent: tools/index.md
  icon: actualgenerators:arc_caster
  position: 60
item_ids:
  - actualgenerators:arc_caster
---

# Arc Caster

The Arc Caster is a powered ranged weapon. It shoots an electric arc that jumps from monster to monster. It needs a
[Flux Crystal](index.md).

<ItemImage id="arc_caster" scale="4" />

## Shooting

Right-click to shoot. You can shoot once every <Number of="gear.casterTicks" unit="ticks" />.

The arc hits the first target in its path and then jumps to monsters nearby. A jump can be up to
<Number of="gear.casterJumpBlocks" unit="blocks" /> long. Each jump deals <Number of="gear.casterJumpKeeps / 10" />%
of the previous damage.

**The first hit damages any target that you aim at, including players, villagers and pets.** The arc never jumps to
them or to mobs with a name tag.

## Energy

Each shot uses <Number of="gear.shotShare / 10000" />% of the crystal's capacity, even if it misses. Shots are
free during a storm from a [Tesla Array](../generators/tesla-array.md).

## Flux Crystals

| Crystal | Damage | Extra targets | Range |
|---|---|---|---|
| Lead | <Number of="gear.casterDamage[0]" /> | <Number of="gear.casterJumps[0]" /> | <Number of="gear.casterReach[0]" unit="blocks" /> |
| Nickel | <Number of="gear.casterDamage[1]" /> | <Number of="gear.casterJumps[1]" /> | <Number of="gear.casterReach[1]" unit="blocks" /> |
| Silver | <Number of="gear.casterDamage[2]" /> | <Number of="gear.casterJumps[2]" /> | <Number of="gear.casterReach[2]" unit="blocks" /> |
| Lithium | <Number of="gear.casterDamage[3]" /> | <Number of="gear.casterJumps[3]" /> | <Number of="gear.casterReach[3]" unit="blocks" /> |
| Darmstadtium | <Number of="gear.casterDamage[4]" /> | <Number of="gear.casterJumps[4]" /> | <Number of="gear.casterReach[4]" unit="blocks" /> |

Better crystals also have more [module](tool-modules.md) slots.

## Crafting

<RecipeFor id="arc_caster" />

## See also

- [Tool Modules](tool-modules.md)
- [Flux Crystals](../storage/flux-crystals.md)
