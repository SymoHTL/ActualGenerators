---
navigation:
  title: Lichtbogenrüstung
  parent: tools/index.md
  icon: actualgenerators:arc_chestplate
  position: 70
item_ids:
  - actualgenerators:arc_helmet
  - actualgenerators:arc_chestplate
  - actualgenerators:arc_leggings
  - actualgenerators:arc_boots
translated_from: "ca7287ec"
---

# Lichtbogenrüstung

Die Lichtbogenrüstung ist eine elektrische Rüstung. Ein [Fluxkristall](../storage/flux-crystals.md) im Harnisch versorgt
alle vier Teile mit Energie.

<Row>
<ItemImage id="arc_helmet" scale="3" />
<ItemImage id="arc_chestplate" scale="3" />
<ItemImage id="arc_leggings" scale="3" />
<ItemImage id="arc_boots" scale="3" />
</Row>

## Kristall einsetzen

Nimm im Inventar einen Fluxkristall mit der Maus auf und klicke mit rechts auf den Harnisch. Ohne Energie schützt dich
die Rüstung nur so gut wie eine Lederrüstung.

Drücke <KeyBind id="key.actualgenerators.gear" />, während du die Rüstung trägst, um die Einstellungen zu öffnen.

## Schutz

Bessere Kristalle erhöhen den Schutz. Die Werte gelten für alle vier Teile zusammen.

| Kristall | Rüstung | Rüstungshärte | Schutz | Standfestigkeit |
|---|---|---|---|---|
| Blei | <Number of="gear.suitArmour[0]" /> | <Number of="gear.suitToughness[0]" /> | <Number of="gear.suitBlocks[0] * 100" />% | <Number of="gear.suitStandsFirm[0] * 100" />% |
| Nickel | <Number of="gear.suitArmour[1]" /> | <Number of="gear.suitToughness[1]" /> | <Number of="gear.suitBlocks[1] * 100" />% | <Number of="gear.suitStandsFirm[1] * 100" />% |
| Silber | <Number of="gear.suitArmour[2]" /> | <Number of="gear.suitToughness[2]" /> | <Number of="gear.suitBlocks[2] * 100" />% | <Number of="gear.suitStandsFirm[2] * 100" />% |
| Lithium | <Number of="gear.suitArmour[3]" /> | <Number of="gear.suitToughness[3]" /> | <Number of="gear.suitBlocks[3] * 100" />% | <Number of="gear.suitStandsFirm[3] * 100" />% |
| Darmstadtium | <Number of="gear.suitArmour[4]" /> | <Number of="gear.suitToughness[4]" /> | <Number of="gear.suitBlocks[4] * 100" />% | <Number of="gear.suitStandsFirm[4] * 100" />% |

Der Schutz verringert jede Art von Schaden, außer Schaden durch die Leere. Pro absorbiertem Schadenspunkt verbraucht die
Rüstung <Number of="gear.damageShare / 10000" />% der Energie eines vollen Kristalls.

Schon ein einziges Teil der Rüstung verhindert Blitzschaden, auch ohne Energie. Wenn dich ein Blitz trifft, lädt er den
Kristall im Harnisch voll auf. Der Lichtbogenwerfer und der Lichtbogenmast verletzen dich trotzdem.

## Aussehen

Klicke in den Einstellungen auf **Stil**, um das Aussehen eines Teils zu ändern. Zur Wahl stehen Bollwerk, Vektor und
Sturmrufer. Du kannst sie mischen. Rüstungsbesätze kannst du nicht anbringen.

## Herstellung

<Row>
<RecipeFor id="arc_helmet" />
<RecipeFor id="arc_chestplate" />
</Row>
<Row>
<RecipeFor id="arc_leggings" />
<RecipeFor id="arc_boots" />
</Row>

## Siehe auch

- [Rüstungsmodule](suit-modules.md)
- [Fluxkoppler](../storage/flux-coupler.md)
