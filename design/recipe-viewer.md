# The recipe viewer's pages, the multiblock calculator and tier 2 (2026-12-22)

Symo, 2026-12-22: "ok, general improvements we need todo, 1 JEI multiblock tier calculator / 2 JEI
genereally better UI, compare ours with like mekansim and so on / 3 Tier 2 machienes/multiblocks /
4 more stuff". The sheet is `art/mockups/candidates/recipe-viewer.png`
(`art/mockups/generate_recipe_viewer_candidates.py`), drawn at the pages' real pixel sizes in the
game's own font, every figure worked out from the shipped defaults.

## 1. Ours against the others (read off the code and jars of the pack, not looked at in a game)

| | Ours | Mekanism 10.7 | Modern Industrialization 2.5 |
|---|---|---|---|
| The page looks like | a list: a picture, its amount beside it | the machine's own window | a compact strip |
| Fluids | a 16 pixel square | a tall gauge with marks | a slot |
| Power | a line of text | a power bar | FE a tick with an icon, top left |
| Time | in the same line | the bar's percentage on hover | seconds, top right |
| The arrow | always three seconds | a fixed second | the recipe's own time |
| Amounts | always written | on hover | on the slot |
| A click on the arrow in the machine's window | nothing | opens its recipes | opens its recipes |
| A page for what a generator eats | none | yes | yes (fuels) |
| A multiblock's size, bill and rate | none | Just Enough Mekanism Multiblocks, an extra mod the pack ships: size sliders, Costs, Results and a 3D preview | a page with its blocks |

## 2. Built whatever he picks

The arrow in a machine's window opens its recipes. A "+" that lays a recipe's items into the
Resonance Crusher, the one window of ours with ingredient slots of its own. The arrow at the
recipe's own bare time. Pages for what is burnt or paid: the Annihilation Furnace (looked up for
the block asked about, never one page for every block of the pack), the Photovore's larder, the
Enchantment Combustor, the furnaces' fuel, the tap's brine (the general range, never a chunk's
own pocket: that is the Thermal Probe's). A page whose controller a pack took the recipe out of
is not shown.

## 3. His picks (2026-12-22, through the question tool, labels verbatim)

1. **The page**: "A: our window (Recommended)" (the other was the compact row).
2. **The calculator**: "One size + tabs (Recommended)" (the others: a table of all sizes, or both).
3. **Tier 2**: "New machines" (the others: bigger multiblocks, multiblock versions of the
   one-block machines). They get their own note and sheet before any code: an id is frozen from
   the day it ships.
4. **More stuff**, in his words: "idk we need more, maybe chemical support in the pads, generally
   more complete of a mod", and of the four offered "Build shopping list", "Reverse calculator"
   and "AE2 for more mods". Not picked: the Steam Turbine.

## 4. The calls inside his picks (the agent's, his to change)

- The gauge under a page's fluid says its amount; the energy bar says the whole recipe's FE on
  hover.
- The strip and the calculator share one size: set on one page it is set on the others, until
  the recipes are loaded again. Nothing is saved.
- Energy upgrades are not in the calculator: they change no rate.
- A right click, or shift, is the bigger step, as in every window.
- The Annihilation Furnace is reckoned with cobblestone, cobbled deepslate, an iron block and
  obsidian (what a server refuses is left out); the tap at full depth; the Tesla Array in clear
  sky, rain and storm, every rod under open sky.
- The goal's order: the smallest box, then the coolest coils, then the least FE a tick, then
  the fewest upgrades.

## 5. How it is held

Every figure comes from the methods the machines run on (`previewBounds`, `wantedAt`, `batchFor`,
`ticksAtHeat`, `MachineTuning`), so a page cannot say something the machine does not do; the
layout names no class of the viewer (`recipe/RecipePage`, and a sibling for the calculator), so
the walkers of the gametests read every line and box in both languages.
