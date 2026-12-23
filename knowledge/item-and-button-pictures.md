# Item pictures and button pictures (2026-12-19 and 20)

What the four item pictures and the square buttons are now, where each is decided, and what the
rounds cost. His words and picks are in `design/item-icons.md`.

## The four items

All four have ONE writer, `art/mockups/generate_item_mockups.py`. The sheet he picks from is
`art/mockups/generate_icon_candidates.py` (`art/mockups/candidates/icons.png`): before, now,
each at 10x and in a slot at 3x, 2x and 1x, beside the items they lie next to.

- **The pad in a hand** is a placed pad on its first channel: `block/logic_pad.png` is
  `logic_pad_off` with its ring in `PadLook.ringColour(0)`, white. The model
  (`models/block/logic_pad_item.json`, datagen) is the placed plate's slab at a block's angle,
  0.85 of a slot in `display.gui` (a block's is 0.625; the number is the agent's). It was the
  mod's blue, which no placed pad is. Gate `PadLookTests.thePadInAHandLooksLikeAPadOnItsFirstChannel`.
- **The Flux Coupler** has two looks and an override between them. Empty: a U clip with an arc
  of flux between its jaws (`COUPLER_EMPTY`). Holding a crystal: a lower clip with a shard in
  it, in that crystal's gem colours (`COUPLER_CLIP` + `COUPLER_SHARD`), one picture a crystal
  under `textures/item/flux_coupler/holding_<crystal>.png`. `FluxCouplerItem.shownCrystal`
  says which crystal: the one it draws on, else one that waits, else a spent one (the agent's
  reading). `shownValue` is the crystal's place in the registry walk plus one, the item
  property is `SHOWN_CRYSTAL`, registered in `client/ModClientEvents`
  (`ItemProperties.register`, client only), and the item model lists one override a crystal.
- **The Link Range Upgrade** is the Unbound Link Card's body, same outline and proportions, in
  the casing's colours with a signal emblem in flux (`link_range_card`, `RANGE_EMBLEM`).
- **The Ultimate Tier Upgrade** has a ramp of its own, `ULTIMATE` (palette "Ultimate 1..5"):
  the palette's Void read as lavender on it.

## Traps

- **The game picks the LAST override that matches**, and an override matches when the
  property is at least its value: the overrides are written lowest first.
- **A model beside the items' is taken for an item.** `checkTheGuideNamesEveryItem` reads
  every file of `models/item/` as an item that needs a guide page: the three holding models at
  the top level were red there. They live in `models/item/flux_coupler/`.
- **The texture is there before `runData`**: datagen's `ExistingFileHelper` refuses a model
  that names a texture not on disk. Texture script first, then `runData`.
- **A candidate is frozen where the pick was made.** "B" and "A" are his picks off the first
  sheet; `generate_icon_candidates.py` keeps both pixel maps as drawn that day (`B_*`,
  `A_EMPTY`) and its `--selftest` holds the item script's pictures to them. Without that, a
  later tidy-up of the item script moves his pick.

## What the coupler cost: three rounds

1. He picked B and asked for "the crystal texture inside of it". Built: B's clip with the
   crystal ITEM's picture pasted under it, a squat gem that was not B's tall shard. "the flux
   coupler is not the one i picked from before tho".
2. Built: B's shard in each crystal's colours, and for the empty coupler B's clip with nothing
   in it. "yeah but the empty one isnt the one i picked earlier i picked this one", with a
   picture of candidate A.
3. Built: empty is A, holding is B. "coupler A empty ok, and holding also ok".

What it teaches: a pick off a sheet is a picture, pixel for pixel, and each STATE of a thing is
its own pick. A state he was never shown (the empty coupler of round 2) is asked, not derived.

## The buttons

"also we have many UI buttons (side config, flux coupler UI) which have 0 icons at all and are
just plain squares, we need icons". Every square button was a `fill` in its state's colour.

- `menu/Icons` holds the glyphs as pixel maps (`Icon(name, rows...)`): `SIDES`,
  `redstone(RedstoneMode)`, `CHARGING` / `DISCHARGING`, `POWER`, `EYE`, `BOLT`,
  `seed(SeedMode)`. The glyphs are the agent's, his to change.
- The MENU names the picture: `MachineMenu.icon(Box)` (the side button, the mode button
  through `modeIcon()`, a controller's eye, the Tesla Array's two), `FluxCouplerMenu.icon`.
- The screen draws it through `Chrome.iconButton`, in `Chrome.inkFor` the button's colour
  (dark ink on a light button, light on a dark one).
- Gate `MachineFrameworkTests.everySquareButtonWearsAPictureOfWhatItIsSetTo`: every square
  button box of every window, found by a walk; a picture the menu names, inside the button,
  more than a dot, no two of a window alike, another for every setting of a button that
  cycles. A square button box the walk did not see is red, so a new one is red until it wears
  a picture. Seen red before the pictures existed; mutation `iconsame` (two settings of one
  button given one glyph) red with its own message.
- Not gated: that the screen draws THAT picture (client code; a HAZARD in `.claude/rules/windows.md`).
