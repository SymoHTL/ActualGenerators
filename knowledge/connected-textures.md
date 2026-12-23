---
name: connected-textures
description: "ConnectedCasingModel: the nine-quad face, joins across wall kinds, the controller in the wall, the tap's fin rings, detail tiles by share per block, the coils' glowing runs, one quad on a seamless face"
metadata:
  type: project
---

# Connected textures

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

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
  its position (`ShellPattern.middleFor`, shares 55/17/12/10/6 with the plain panel first, `MIDDLE` model
  data); the rims stay the plain panel where joined and the block's own bevel where not. Hatches
  and controllers have no variants: their middle is their own face. The fin rows of the plate's
  rings are a palindrome (row k = row 15 − k) so a piece laid any way round meets its neighbour:
  the first take's light/dark fin pairs lined up on one corner of four.
- **Every wall kind has its own shares, and the coils glow in runs** (2026-12-09, Symo's picks
  on `art/mockups/candidates/shell_variants.png`, verbatim in `design/refinery-and-reactor.md`
  section 8). A connected model names `variants` and `shares`: one share a tile, the plain
  tile first, each above nought, a hundred in all. `ShellPattern.shares` refuses anything else
  when the model loads, and `ModBlockStateProvider.connected` when datagen writes it, through
  the same `wrongShares`. The shares are datagen's constants: casing and deck 55/17/12/10/6,
  bricks 60/15/15/10, both heating coils 70/12/10/8, the Tesla coil 90/3/3/1/3 (a tower of
  forty courses of one block; at 75 % plain it was "still way to many"), the tap's plate
  70/10/8/7/5. `ShellPattern` lives in `machine/multiblock`, not the client, so
  `ShellPatternTests` can pin it on the gametest server; its `roll` is the old `middleFor`
  hash unchanged, so no casing wall changed its look.
  **A coil glows in runs, never alone** (his "the hot turns need to groups together"):
  `ShellPattern.glows` cuts a course (its y) into cells of 2, 3 or 4 blocks along x and z,
  the length and where the cuts fall hashed from the course, and a cell glows on its roll,
  30 in a hundred. The model's `GLOW` property says whether the block glows (bit 0) and, per
  horizontal side, whether the run reaches past it (the neighbour is no formed shell block,
  or is the same coil and glows). A fifth quad over the face wears one of four tiles
  (`_glow_alone`, `_glow_right_end`, `_glow_left_end`, `_glow`), so the glow fades where a
  run ends and runs on round a corner. The glow is the wire alone, two shades up the heat
  ramp and one where it fades; a brighter take (the pale strand orange, the gaps red) was
  "too bright". Cost: `getModelData` reads up to four more neighbours a coil when its chunk
  is built (the hash is arithmetic); nothing per frame.
  **A face with nothing to join is ONE quad** (`seamless`: no `joins`, no front, the frame
  the same sprite as the panel; true of the coils, the Tesla coil and the plate). Nine quads
  there would only multiply a forty-course tower's quads by nine; its combos are then one.
  **One script writes the tiles and checks the models**: `art/mockups/generate_shell_variants.py`
  writes the 25 textures. Its `check()` reads the generated model JSON (shares and glow per
  block) and every written PNG against the tile it draws now, and holds its `pick()` and
  `hot()` to the positions `ShellPatternTests` pins (`JAVA_PICKS`, `JAVA_GLOWS`); `--selftest`
  breaks it fourteen ways, each RED. Order: the script, `runData` (datagen's
  `ExistingFileHelper` refuses a texture that is not on disk), the script again.
