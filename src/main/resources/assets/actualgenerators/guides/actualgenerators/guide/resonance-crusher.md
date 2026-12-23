---
navigation:
  title: The Resonance Crusher
  icon: actualgenerators:resonance_crusher
  position: 65
item_ids:
  - actualgenerators:resonance_crusher
  - actualgenerators:iron_dust
  - actualgenerators:copper_dust
  - actualgenerators:gold_dust
---

# The Resonance Crusher

<BlockImage id="actualgenerators:resonance_crusher" scale="4" />

Ore processing by frequency. Every material rings at a frequency of its own, and the crusher has to
find it before it can shake the material apart efficiently.

<RecipeFor id="actualgenerators:resonance_crusher" />

## Calibration

The first time the crusher meets a material it does not know, it **calibrates**: the run takes
several times as long and yields no bonus. After that the material is learned, and every later
run is quick and pays the bonus yield. The window shows whether the material in the slot is
learned or still being calibrated, and so does Jade.

A crusher that is broken or taken down keeps its list, and its tooltip says how many materials it is
tuned to. The list rides on the **Config Card** too: copy a calibrated crusher's configuration and paste
it onto a fresh one, and the new machine already knows every frequency the old one found. Tune
once per material, per base.

## What it crushes

Another mod's iron ore crushes exactly like vanilla's, and a recipe a pack adds has a frequency
of its own ([For pack makers](pack-makers.md) has the recipe type).

<RecipesFor id="actualgenerators:iron_dust" />

Dusts smelt into ingots the ordinary way.

## Yield

The bonus a tuned crusher shakes loose is the same for every material, a number of the server
config and not of the recipe. Swapping the input mid-run resets
progress, so a cheap crush can never finish an expensive one.

## Making it faster

The crusher takes all four [upgrades](upgrades.md) and a [tier](tiers.md). It is a processing
machine, so a tier makes it crush faster and in bigger batches at the same FE per operation.
