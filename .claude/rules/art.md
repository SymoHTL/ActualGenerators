---
paths:
  - "art/**"
  - "src/main/resources/assets/actualgenerators/textures/**"
---

# Textures

- **Textures are written by scripts in `art/mockups/`**: 16x, the palette of `art/palette.gpl`, one light direction, a
  shared `Canvas`. They are Claude's; Symo may redraw finals by hand. No image generation models: their output is off the
  grid and anti-aliased.
- **Never copy another mod's textures**, whatever its licence says. HAZARD: not gateable.
- **A piece the game already has is the game's piece in our colours**: a metal's ingot, raw lump and blocks are the
  game's iron ones on the metal's ramp (`METAL_PICK`), never a shape drawn here. Gate: `check()` and `--selftest` of
  `art/mockups/generate_ore_textures.py`.
- **A texture has ONE script that writes it, and the committed file is what that script writes.** Gate, by hand after a
  texture script changed: `art/mockups/check_texture_owners.py` (and its `--selftest`).
- **A script asserts what the eye would miss** in its `check()`, with a `--selftest` that proves each check red: tiling in
  every orientation, seams, shares. They are `generate_tesla_textures.py`, `generate_ore_textures.py`,
  `generate_shell_variants.py` (also against the picks of `ShellPatternTests`), `generate_chemical_plant_textures.py`,
  `generate_new_machine_textures.py`, `generate_gear_textures.py`, `generate_item_mockups.py` (`coupler_check`), `generate_progress_bar.py` and
  `generate_icon_candidates.py`.
- **A sheet for him** is made from the real textures, shows every way a piece is laid, at wall scale and at 1x, and an
  isometric voxel render of a structure at every size it can be built. Read it pixel by pixel before sending it.
- Shapes small enough to see at once are a pixel map (`Canvas.paint`), not derived from rules.
