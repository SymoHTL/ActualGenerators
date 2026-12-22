# What a placed pad shows of itself (2026-12-16)

Symo's picks and words are `design/pad-window.md` ("The pad's look in the world"). This page is
how it is built, what it costs and what no test sees.

## The rule, in one place

`logistics/PadLook` is a record of three things: the channels the pad sends on, the channels it
receives on (two sixteen-bit masks) and its corners (`NONE`, `DARK`, `BRIGHT`). `PadLook.of(face)`
works it out on the server from the pad's settings and what its network's channels carry;
`PadLook.sends(link, carried)` and `receives(...)` are the same two lines the pad window's
triangles (`LogicPadMenu.arrows`) and the network overview ask, so the ring, the triangles and
the Linking Tool cannot disagree.

- The ring: sixteen pieces, `wedgeChannel(piece)` = the `piece * N / 16`-th of the N channels the
  pad is on, lowest first. One function; a fixed place a channel would be `return wedge`.
- The corners: `Corners.of(mode)` per switched-on action on a carried kind, the brightest wins,
  and a paused pad is `BRIGHT`. Nothing reads `isPowered()`: his rule ("we dont switch any
  texture based on if a redstone signal is applied or smth since that could lead to lag").

## How it reaches a client

A client cannot work the look out: what a channel carries is the network's, and a client knows
no network. So the server sends it. `PadFace.saveForClients` is the save plus one long
(`KEY_LOOK`, never in a save; the field `told` is `@NotSaved`), written by
`LogicPadBlockEntity.getUpdateTag` and so by every `syncToClients`.

The class of bug is **a look that changed and was told to nobody**. A change to the pad's own
settings already syncs (`PadFace.changed()`). The change that is nobody's own is what a channel
carries: `LinkNetworkManager.setChannelKind`, and `join` when the joining pad brings a channel
its kind, both call `tellLooks(network)`, which syncs every loaded pad whose look is no longer
what its clients were last told (`PadFace.tellItsLook`, compared against `told`, stamped in
`syncToClients`). A pad that looks the same sends nothing.

On the client `LogicPadBlockEntity.loadAdditional` swaps the six looks into one `volatile long[]`
(`shown`) and, where they differ from the ones before, asks for the block's section to be
meshed again (`sendBlockUpdated`): a block entity packet alone meshes nothing. The mesh thread
reads `shown` through the block colour handler (`ModClientEvents.onBlockColors` →
`LogicPadBlockEntity.tint`); it never reads the `faces` map, which a load clears and fills on
another thread.

## The model

Six models, `logic_pad_<facing>` (`ModBlockStateProvider.placedPad`), one per face property of
the multipart: the plate (`logic_pad_off`, untinted, eye dark) and seventeen more elements on
the same box, each only the seen face, each one grey mask (`logic_pad_wedge_0..15`,
`logic_pad_corners`) with its own tint index, `1 + face * 32 + part`
(`PadLook.tintIndex`; a face per model because a tint index is all a block colour is told, and
one block holds up to six pads). Render type `cutout`, as vanilla's grass block lays its tinted
overlay on its side. A part of a pad that does nothing is tinted `PadLook.PLATE`, and the masks
are drawn so that the plate's colour times the mask IS the pixel of `logic_pad_off` under it, so
an idle part cannot be seen. The textures have one script, `art/mockups/generate_item_mockups.py`
(`pad_parts`, `pad_off`).

The item is a placed pad on its first channel since 2026-12-19: `logic_pad.png` is
`logic_pad_off` with its ring in `PadLook.ringColour(0)`, on the placed plate's slab, 0.85 of
a slot. The blue ring it kept until then is no colour a placed pad has ("make it less blue
since it isnt blue ingame"); `knowledge/item-and-button-pictures.md`.

## The Linking Tool's triangles

`LinkOverlayRenderer.arrows`: under the network's name, a column a channel the pad is on, in the
channel's ring colour, a triangle up where it sends and down where it receives, dim on a paused
pad and on a pad on no network. Drawn from `face.look()`, the look the client was told.

Where the lines stand is `logistics/PadOverlayLayout.line` and nowhere else (Symo, 2026-12-17:
"the debug text when holding the linking tool is too close to the pad, hard to make out"; they
stood at the plate's middle, a third of a block out, over the plate's own ring). A wall pad's
lines stand above its plate and half a block out in front of it, a pad on top of a block has
them above it, a pad under a block below it; the name first, then the triangles, then the
label, a quarter of a block a line. The dark plate behind a line is never under 60 % opaque
(`LinkOverlayRenderer.plateColour`), whatever the game's text background is set to. The layout class
names no client class, so a gametest reads it: `PadLookTests.
theLinesTheLinkingToolWritesStandClearOfThePlate`, six facings by one to three lines (seen red:
a wall pad's lines put back at the plate's middle give "stands across the plate", `OUT` at 0.3
gives "stands 0.3 in front of the plate, under half a block").

## What it costs

- Chunk mesh: 6 plate quads and 17 overlay quads a pad face, 17 tint lookups (one field read and
  a few shifts each) when the face's section is meshed. Nothing per frame, no block entity
  renderer.
- A SETTING changed: one block entity sync and one section re-mesh for each pad whose look
  changed. A carry box switched on a big network walks its loaded pads once (`tellLooks`) and
  syncs only those that look different.
- A redstone signal: nothing.
- The tool held: per pad face in the overlay's distance one field read, one background quad and
  three quads a triangle, in the overlay's one batch.

## Gates, and what has none

`PadLookTests`: `whatAPadDoesIsToldToItsClientsAfterEveryChange` (every way a pad comes to do
something else, pressed as a player presses it: after each, the look is the one picked and every
pad of the rig has told its clients), `aRedstoneSignalChangesNothingAboutHowAPadLooks`,
`theChannelsAPadIsOnShareItsRing` (every one of the 65,535 sets of channels),
`thePadsTexturesAndModelsAreTheOnesItsLookTints` (the masks, the plate under them, the six
models' tint indexes), `aPadThatJoinsAndBringsAKindTellsThePadsAlreadyThere`.

That last one exists because a pad is synced for other reasons too, and a rig can ride on them.
With `tellLooks` taken out of `join`, the first test stayed green: the pad that joined there
moved the network's centre, and `recenter` sends every pad its network's centre
(`PadFace.setNetworkInfo`), look and all. A second rig stayed green as well: the joining pad was
another face of the same pad block, and one block entity's sync carries all six faces. The rig
that goes red joins a pad midway between the two already there, on a block of its own. A test
of "told to its clients" has to rule out every other reason the pad was sent.

Mutations seen red, each with its own message (2026-12-16): no `tellLooks` when a carry box is
switched; none in `join`; the look reading `isPowered()`; `hearRedstone` syncing the pad; a
pause leaving the corners plain; the ring dealt `wedge % count` instead of in runs; another
plate colour; the part textures named one along.

No gate (client code no gametest loads; a client gametest would be one): the block colour
handler, the re-mesh in `loadAdditional`, the triangles of the overlay. Not seen in a game
client or under Sodium yet.

## Plates are drawn before words (2026-12-19)

Symo, 2026-12-18: "the text/ I/O-icons has a darker color/frontshadow when the mouse is
left/right of the text". Read off the game's source, not seen in a client: the text render
types sort their quads by distance when a batch is drawn, and `Font` puts a line's background
plate into the same batch as its glyphs. Through walls nothing tests depth, so with two lines
side by side the plate of the one nearer the eye was drawn after, and over, the glyphs of the
one behind it; which one is nearer changes as the crosshair moves left and right.

`LinkOverlayRenderer.draw` now makes two passes over the tags of a frame: every plate
(`plateType(mode)`, the game's own text background type), the batch ended, then every word
and triangle with no background of its own. The buffer source keeps one shared buffer for
these types, so asking for the next type draws the one before: plates are under everything
in both display modes. Client code, no gate (`.claude/rules/pads.md`, HAZARD "A client draws a pad the way
it was told").

A fresh sending pad wears the bright red corners since the same day: Out starts at "Needs a
signal" (`knowledge/logic-pads.md`).
