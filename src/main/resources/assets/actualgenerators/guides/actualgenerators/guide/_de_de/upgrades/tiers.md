---
navigation:
  title: Stufen
  parent: upgrades/index.md
  icon: actualgenerators:netherite_tier_upgrade
  position: 20
item_ids:
  - actualgenerators:iron_tier_upgrade
  - actualgenerators:gold_tier_upgrade
  - actualgenerators:diamond_tier_upgrade
  - actualgenerators:netherite_tier_upgrade
  - actualgenerators:ultimate_tier_upgrade
translated_from: "39f86471"
---

# Stufen

Mit einem Stufen-Upgrade schafft ein Block mehr, ohne mehr Energie pro Item zu verbrauchen. Es passt in die vier
[Maschinen für die Welt](../world/index.md) und in [Logik-Pads](../logic-pads/index.md).

<ItemGrid>
  <ItemIcon id="iron_tier_upgrade" />
  <ItemIcon id="gold_tier_upgrade" />
  <ItemIcon id="diamond_tier_upgrade" />
  <ItemIcon id="netherite_tier_upgrade" />
  <ItemIcon id="ultimate_tier_upgrade" />
</ItemGrid>

## Eine Stufe einbauen

Nimm das Stufen-Upgrade in die Hand, schleiche und klicke mit rechts auf den Block. Du kannst es auch im Fenster in den Slot
für die Stufe legen. Ein Block kann nur eine Stufe haben. Baust du eine höhere Stufe ein, bekommst du die alte zurück.

## Maschinen für die Welt

Mit einer Stufe kann eine Maschine für die Welt eine größere Zone haben, und ihre Chargengröße steigt. Schneller wird sie
dadurch nicht.

Alle Werte stehen auf der Seite [Maschinen für die Welt](../world/index.md).

## Logik-Pads

Mit einer höheren Stufe bewegt ein Pad mehr. Ohne Stufe bewegt ein Pad
<Number of="logic_pads.itemsPerSecond[0] / 20" unit="Items/t" />. Mit einem Ultimativen Stufen-Upgrade bewegt es
<Number of="logic_pads.itemsPerSecond[5] / 20" unit="Items/t" />. Alle Stufen stehen auf der Seite
[Pad-Upgrades](../logic-pads/upgrades.md).

## Herstellung

Um die nächste Stufe herzustellen, brauchst du die vorherige.

<Row>
<RecipeFor id="iron_tier_upgrade" />
<RecipeFor id="gold_tier_upgrade" />
</Row>
<Row>
<RecipeFor id="diamond_tier_upgrade" />
<RecipeFor id="netherite_tier_upgrade" />
</Row>
<RecipeFor id="ultimate_tier_upgrade" />
