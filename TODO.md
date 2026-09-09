# TODO

Open work, roughly in the order it should happen. Anything with a look, a gesture or a balance
number gets a design note and a go before it is built (CLAUDE.md, "Design before build").

## Progression (Symo, 2026-09-09)

- **An actual progression system.** Today the Tesla Array can be a player's first generator on
  farmed vanilla alone: every tier is gated by material cost only, and every material in every
  recipe is vanilla. Machine-made intermediates have to gate the tiers.
- **Real-world research first**: what minerals and materials each machine would need in reality
  (windings, casings, insulation, refractories, electrodes, semiconductors), then spec that down to
  Minecraft items and `c:` tags. The research note drives the whole chain below; no material is
  registered until a recipe in that chain needs it.
- **A blast furnace machine** that makes steel, and whatever alloys the research names.
- **Corium through a refiner**: the Geothermal Fissure Tap's byproduct becomes a raw output that a
  refiner turns into Corium, rather than Corium landing straight in the tap's tank.
- **The Tesla Array needs a byproduct of another machine** that is not built yet, so the endgame
  sits behind the chain rather than behind a farm.
- **Polymer**, the new item Polymer Decking is pressed from (Symo's go, 2026-09-09; candidate icons
  in `art/mockups/candidates/polymer.png`). Which machine makes it is decided by the chain above; a
  vanilla smelt is at most a stopgap so the array can be playtested in survival.

## In game, not yet seen

- Slider reset on window close: unreproduced, the exact clicks are wanted.
- Hatch grades in a wall (the tier ring on the door), the storm slab, the amber take-down marks in
  the resize hologram.

## Content

- Generators not built: Portal Flux Generator, Storm Capacitor, Crystal Resonator. The README lists
  them as ideas, not commitments; whether the array is the last generator is Symo's call.
- Textures: every texture is still a mockup. Finals are hand-drawn in Aseprite (`art/README.md`).

## After 0.1

- EMI beside JEI and Jade.
- CurseForge and Modrinth, a showcase clip of the generators.
