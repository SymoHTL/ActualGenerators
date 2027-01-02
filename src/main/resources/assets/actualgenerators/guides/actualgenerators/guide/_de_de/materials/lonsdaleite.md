---
navigation:
  title: Lonsdaleit
  parent: materials/index.md
  icon: actualgenerators:lonsdaleite
  position: 35
item_ids:
  - actualgenerators:compressed_diamond
  - actualgenerators:double_compressed_diamond
  - actualgenerators:triple_compressed_diamond
  - actualgenerators:lonsdaleite
  - actualgenerators:lonsdaleite_nugget
  - actualgenerators:lonsdaleite_block
item_sections:
  compressed-diamonds: [compressed_diamond, double_compressed_diamond, triple_compressed_diamond]
  uses: [lonsdaleite_block, lonsdaleite_nugget]
translated_from: "0ca7875a"
---

# Lonsdaleit

Lonsdaleit ist ein Edelstein für das Endgame. Du brauchst dafür sehr viele Diamanten.

<ItemGrid>
  <ItemIcon id="compressed_diamond" />
  <ItemIcon id="double_compressed_diamond" />
  <ItemIcon id="triple_compressed_diamond" />
  <ItemIcon id="lonsdaleite" />
  <ItemIcon id="lonsdaleite_block" />
</ItemGrid>

Lonsdaleit gibt es wirklich. Er ist eine Form von Diamant, deren Schichten sechseckig gestapelt sind. Entdeckt wurde er
in einem Meteoriten. Er entsteht, wenn ein Meteorit, der Graphit enthält, auf dem Boden einschlägt.

## <a name="compressed-diamonds" />Komprimierte Diamanten

Für jede Stufe brauchst du neun Blöcke der vorigen Stufe. Jeden Block kannst du wieder in neun Blöcke der vorigen Stufe
zerlegen.

| Block | Hergestellt aus | Enthaltene Diamanten |
|---|---|---|
| <ItemLink id="compressed_diamond" /> | 9 Diamantblöcken | 81 |
| <ItemLink id="double_compressed_diamond" /> | 9 Komprimierten Diamanten | 729 |
| <ItemLink id="triple_compressed_diamond" /> | 9 Doppelt komprimierten Diamanten | 6.561 |

Die komprimierten Blöcke aus AllTheCompressed, Compressed Blocks und Compressium funktionieren ebenfalls.

## Lonsdaleit züchten

Die [Kristallzuchtkammer](../multiblocks/growth-chamber.md) züchtet 1 Lonsdaleit aus diesen Zutaten:

- 1 Dreifach komprimierter Diamant
- 16 Nethersterne
- 64 Echoscherben
- 64 Eimer [Corium](fluids.md)

Der [Teilchenbeschleuniger](../multiblocks/particle-collider.md) dupliziert Nethersterne und Echoscherben.

Lonsdaleit kannst du in jeder Größe der Kristallzuchtkammer züchten. Das Corium muss in die Fluidluken passen. Nimm
deshalb eine <ItemLink id="gold_fluid_input_hatch" /> oder eine bessere.

## <a name="uses" />Verwendung

Neun Lonsdaleit ergeben einen <ItemLink id="lonsdaleite_block" />. Der [Teilchenbeschleuniger](../multiblocks/particle-collider.md) benötigt
einen davon, um ein Schwarzes Loch zu erzeugen. Der Block eignet sich auch als Sockel für ein Leuchtfeuer.

Ein Lonsdaleit ergibt neun <ItemLink id="lonsdaleite_nugget" /> für <ItemLink id="compound_pebble" />.

<Row>
<RecipeFor id="compressed_diamond" />
<RecipeFor id="lonsdaleite_block" />
</Row>

## Siehe auch

- [Kristallzuchtkammer](../multiblocks/growth-chamber.md)
- [Teilchenbeschleuniger](../multiblocks/particle-collider.md)
