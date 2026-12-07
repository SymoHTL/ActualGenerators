---
name: read-the-constants-first
description: 2026-09-08 Build-button hunt - two hours in the packet layer and a wrong JEI theory before reading the button ids; Symo's "lock in". When a button does nothing, grep the ids and read the dispatch chain first, and never name a cause to him without evidence.
metadata:
  type: feedback
---

On 2026-09-08 the Build tab on the Tesla Array did nothing ("i am pressing build and nothing is
happening, no feedback no nothing"). I spent about two hours and three client rounds on the
layers between the click and the handler: first the button packet's encoding, then JEI covering
the bay (Symo: "i dont think jei is the problem", and once the bay was declared to JEI, "jei isnt
interfering"), with a trace in `MachineMenu.stillValid`. The cause was two constants with one
value: `TeslaArrayMenu.BUTTON_SEED` and `MultiblockControllerMenu.BUTTON_BUILD` were both 600,
so the array's override swallowed the click and seeded nothing. The furnace's own gametest was
green the whole time, because only the array had the clash. His words while it dragged: "button
isnt doing anything bro, lock in".

**Why:** a click that reaches the server and does nothing has a short list of causes, and "which
method handles this id" is the first and the cheapest to check. Each theory about a layer in
between cost a client round of his time, and each wrong cause named to him ("JEI is over the
bay") cost trust, since he could see it was not.

**How to apply:**
- A button does nothing: grep every `BUTTON_*` along the menu's superclass chain and read
  `clickMenuButton` top to bottom BEFORE instrumenting anything. `everyMenuButtonHasItsOwnId`
  guards the ids now; a new window numbers its own from `SUBCLASS_BUTTON_START`.
- Say "checking X", never "it is X", until there is evidence he would accept.
- A green test on a sibling window proves nothing about the window he is clicking; test that one.
- "lock in" means stop widening the search and read the code on the path.

Related: `design/tesla-array.md`, [[design-before-build]].
