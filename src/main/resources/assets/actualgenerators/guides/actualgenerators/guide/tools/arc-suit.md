---
navigation:
  title: Arc Suit
  parent: tools/index.md
  icon: actualgenerators:arc_chestplate
  position: 70
item_ids:
  - actualgenerators:arc_helmet
  - actualgenerators:arc_chestplate
  - actualgenerators:arc_leggings
  - actualgenerators:arc_boots
---

# Arc Suit

The Arc Suit is a powered set of armor. A [Flux Crystal](../storage/flux-crystals.md) in the chestplate powers all
four pieces.

<Row>
<ItemImage id="arc_helmet" scale="3" />
<ItemImage id="arc_chestplate" scale="3" />
<ItemImage id="arc_leggings" scale="3" />
<ItemImage id="arc_boots" scale="3" />
</Row>

## Installing a Crystal

Pick up a Flux Crystal in your inventory and right-click the chestplate with it. Without energy, the suit only
protects you like leather armor.

Press <KeyBind id="key.actualgenerators.gear" /> to open the settings while you wear the suit.

## Protection

Better crystals increase the protection. These values are for all four pieces.

| Crystal | Armor | Armor Toughness | Protection | Knockback Resistance |
|---|---|---|---|---|
| Lead | <Number of="gear.suitArmour[0]" /> | <Number of="gear.suitToughness[0]" /> | <Number of="gear.suitBlocks[0] * 100" />% | <Number of="gear.suitStandsFirm[0] * 100" />% |
| Nickel | <Number of="gear.suitArmour[1]" /> | <Number of="gear.suitToughness[1]" /> | <Number of="gear.suitBlocks[1] * 100" />% | <Number of="gear.suitStandsFirm[1] * 100" />% |
| Silver | <Number of="gear.suitArmour[2]" /> | <Number of="gear.suitToughness[2]" /> | <Number of="gear.suitBlocks[2] * 100" />% | <Number of="gear.suitStandsFirm[2] * 100" />% |
| Lithium | <Number of="gear.suitArmour[3]" /> | <Number of="gear.suitToughness[3]" /> | <Number of="gear.suitBlocks[3] * 100" />% | <Number of="gear.suitStandsFirm[3] * 100" />% |
| Darmstadtium | <Number of="gear.suitArmour[4]" /> | <Number of="gear.suitToughness[4]" /> | <Number of="gear.suitBlocks[4] * 100" />% | <Number of="gear.suitStandsFirm[4] * 100" />% |

Protection reduces all types of damage except damage from the void. Each point of damage that it absorbs uses
<Number of="gear.damageShare / 10000" />% of the crystal's capacity.

Any piece of the suit prevents damage from lightning, even without energy. If lightning strikes you, it fully charges
the crystal in the chestplate. The Arc Caster and the Arc Pylon still damage you.

## Looks

Click the **Look** button in the settings to change how a piece looks. The looks are Bulwark, Vector and
Stormcaller. You can mix them. The suit does not accept armor trims.

## Crafting

<Row>
<RecipeFor id="arc_helmet" />
<RecipeFor id="arc_chestplate" />
</Row>
<Row>
<RecipeFor id="arc_leggings" />
<RecipeFor id="arc_boots" />
</Row>

## See also

- [Suit Modules](suit-modules.md)
- [Flux Coupler](../storage/flux-coupler.md)
