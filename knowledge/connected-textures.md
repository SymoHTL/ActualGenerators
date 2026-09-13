---
name: connected-textures
description: "ConnectedCasingModel: the nine-quad face, joins across wall kinds, the controller in the wall, the tap's fin rings, random casing detail tiles"
metadata:
  type: project
---

# Connected textures

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in CLAUDE.md beside their gates; this is the map and the story.

- **Formed shell blocks are one connected surface** (`ConnectedCasingModel`, loader
  `actualgenerators:connected_casing`, datagen `ModBlockStateProvider.casing(block, name,
  panel)` for casings AND hatches, a hatch joining with `machine_casing_panel`; Symo: "the
  textures on a formed multiblock should be connected", "the hatches should also be included"):
  a face is nine flat quads, the CENTRE always the block's own `_formed` texture (a hatch keeps
  its door), the rim along an edge with no formed shell block past it its own too, the `_panel`
  plate where one stands (`getModelData` reads the six neighbours' `FORMED` when the chunk is
  built, `JOINED` model property, no block state and no BE). A block with nothing formed round
  it draws exactly its `_formed` texture. Two structures touching merge visually; accepted.
  **A block that stands in more than one kind of wall names the surfaces it `joins`**
  (`ConnectedCasingModel` `joins` + `panel_<name>` textures, four bits of `JOINED` per direction;
  `MultiblockCasingBlock.surface()` is what a formed neighbour presents, `"polymer_decking"` for
  the deck, null for the casing's plate): a hatch let into the array's deck is rimmed with
  decking, one in a casing box with casing plate, and the array's controller wears the deck
  (`controller(..., "polymer_decking", 4)`) rather than casing. Symo, 2026-09-09: "always make
  sure every hatch and the multiblock controller have full connectable textures with their
  machines". The cage is a `column` with a top of its own (a bolted plate; the side's rails on a
  top "makes no sense").
  **The controller joins the wall** (`ModBlockStateProvider.controller`: one connected model
  per facing with `"front": <facing>` and a `front` texture; the model is laid in world
  directions and takes no blockstate rotation, so the loose model keeps `rotationY` and the
  formed ones are four). **The tap's plate is rings of fins** (Symo: "connected radially ...
  like a copper spule", then "just use the current side texture but make that like in a ring
  shape every 2 blocks ... starting from outside to inside"): `GeothermalCasingBlock` carries
  `CoilPiece.COIL` (plain, ring X/Z, four corners named for where they lie from the centre),
  set by the tap's `shellState` override (the controller hook `markShell` calls for every shell
  block) from the block's offset to the plate centre: the outermost ring wears fins, every
  second ring inward too, the centre never. The model's `top` texture is laid on the top AND
  the bottom by `top_map` (`ConnectedCasingModel.TopMap`: which block corner the texture's
  top-left lands on, or `swap`), the UVs rewritten from each vertex's POSITION after
  `FaceBakery` bakes the quad, so no UV-rotation guesswork and the L bends toward the centre
  from below too. Textures `geothermal_casing_plate`, `_ring` (the fin rows edge to edge, which
  also run round the plate's side), `_ring_corner` (fins at `max(u, v)` from the top-left).
  **The casing surface is random detail tiles** (Symo's pick, F of the candidates in
  `art/mockups/candidates/casing_all.png`, chosen at wall scale: "a side is like 100x100"): the
  model's `variants` param names detail tiles (`machine_casing_panel_1..4`: bolts, vent,
  recessed panel, pilot light) the MIDDLE of a casing is drawn from, one per block by a hash of
  its position (`middleFor`, shares 55/17/12/10/6 with the plain panel first, `MIDDLE` model
  data); the rims stay the plain panel where joined and the block's own bevel where not. Hatches
  and controllers have no variants: their middle is their own face. The fin rows of the plate's
  rings are a palindrome (row k = row 15 − k) so a piece laid any way round meets its neighbour:
  the first take's light/dark fin pairs lined up on one corner of four.
