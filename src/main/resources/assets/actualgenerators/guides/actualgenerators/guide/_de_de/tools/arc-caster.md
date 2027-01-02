---
navigation:
  title: Lichtbogenwerfer
  parent: tools/index.md
  icon: actualgenerators:arc_caster
  position: 60
item_ids:
  - actualgenerators:arc_caster
translated_from: "5b731e26"
---

# Lichtbogenwerfer

Der Lichtbogenwerfer ist eine elektrische Fernkampfwaffe. Er verschießt einen Lichtbogen, der von Monster zu Monster
springt. Er benötigt einen [Fluxkristall](index.md).

<ItemImage id="arc_caster" scale="4" />

## Schießen

Klicke mit rechts, um zu schießen. Zwischen zwei Schüssen vergehen <Number of="gear.casterTicks" unit="Ticks" />.

Der Lichtbogen trifft das erste Ziel in seiner Bahn und springt dann auf Monster in der Nähe über. Ein Sprung ist
höchstens <Number of="gear.casterJumpBlocks" unit="Blöcke" /> weit. Jeder Sprung verursacht noch <Number of="gear.casterJumpKeeps / 10" />%
des vorherigen Schadens.

**Der erste Treffer verletzt alles, worauf du zielst, auch Spieler, Dorfbewohner und Haustiere.** Auf sie und auf
Kreaturen mit Namensschild springt der Lichtbogen nie über.

## Energie

Jeder Schuss verbraucht <Number of="gear.shotShare / 10000" />% der Energie eines vollen Kristalls, auch wenn er danebengeht.
Während eines Sturms der [Tesla-Anlage](../generators/tesla-array.md) verbrauchen Schüsse keine Energie.

## Fluxkristalle

| Kristall | Schaden | Weitere Ziele | Reichweite |
|---|---|---|---|
| Blei | <Number of="gear.casterDamage[0]" /> | <Number of="gear.casterJumps[0]" /> | <Number of="gear.casterReach[0]" unit="Blöcke" /> |
| Nickel | <Number of="gear.casterDamage[1]" /> | <Number of="gear.casterJumps[1]" /> | <Number of="gear.casterReach[1]" unit="Blöcke" /> |
| Silber | <Number of="gear.casterDamage[2]" /> | <Number of="gear.casterJumps[2]" /> | <Number of="gear.casterReach[2]" unit="Blöcke" /> |
| Lithium | <Number of="gear.casterDamage[3]" /> | <Number of="gear.casterJumps[3]" /> | <Number of="gear.casterReach[3]" unit="Blöcke" /> |
| Darmstadtium | <Number of="gear.casterDamage[4]" /> | <Number of="gear.casterJumps[4]" /> | <Number of="gear.casterReach[4]" unit="Blöcke" /> |

Bessere Kristalle bieten auch mehr Slots für [Module](tool-modules.md).

## Herstellung

<RecipeFor id="arc_caster" />

## Siehe auch

- [Werkzeugmodule](tool-modules.md)
- [Fluxkristalle](../storage/flux-crystals.md)
