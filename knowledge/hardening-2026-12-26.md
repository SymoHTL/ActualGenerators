# The bug hunt before the first release

2026-12-26. Symo: "find more bugs we need to be very hardened and ready for everything". Readers who had not written the
code went through it one area at a time (pads, what clients send, conservation of items, lifecycle, the world machines,
the client), read only, each find with its steps; every one was checked again in the code before it was fixed, and each
fix has a test for its kind that was seen red. The rules are in `.claude/rules/` beside their gates; this is what the
finds had in common.

## What kept coming back

- **"Is it loaded" has three answers.** `hasChunkAt` and `isLoaded` are true for a chunk that is only being read, and
  `getBlockEntity` then holds the server until it is there. A chunk out of everybody's reach stays in memory for a while:
  no tick, no `onChunkUnloaded`, and when it comes back no `onLoad`; a `BlockCapabilityCache` goes on handing out its
  handlers, and what is moved there may never be saved. `ServerChunkCache.getChunkNow` is null for both, and never waits
  (`machine/LiveChunks`). A block that changes at a chunk's edge tells its neighbour, which reads or makes the chunk next
  door: a machine asks for the chunks around the place too.
- **A block is set in more than one step.** `Level.setBlock` runs the block's `onPlace` at once, so TNT beside a redstone
  block was lit and a sponge had drunk before the claim was asked; and a bed's head is set by `setPlacedBy`, which nobody
  asked about at all. `AsPlayer` now does what `CommonHooks.onPlaceItemIntoWorld` does: `captureBlockSnapshots` on, the
  block and everything it brings set quietly, one event about all of it, and only then `onPlace` and the neighbours. The
  capture list belongs to the level, so a placing inside another one keeps the outer list and puts it back.
- **A window may be built without its block.** The packet that opens a window and the one that says the block is gone
  cross each other; `getBlockEntity` on the client was null, and the client was thrown out of the world. The same with a
  spectator, whose click goes `getMenuProvider` and never through our own writer: what the client needs is written in
  `writeClientSideData`, which vanilla calls for every opening.
- **What a client sends is a stack of anything.** Components nested 500 deep pass the network and break the save, which is
  read 512 deep at most; a text that is parsed recurses once a bracket. Both were bounded by nothing of ours.
- **A click can cost a million times what it costs to send.** Looking through a box of 64 x 64 x 64 is fine once a click;
  a client may send a thousand clicks a tick.
- **The game draws the background itself.** `Screen.render` calls `renderBackground`; four of our base windows had called
  it before that as well, so nearly every window drew its panel twice a frame and darkened the world twice. Found because
  the profile of 2026-12-23 had our windows at 8 % of the render thread.

## Looked for and sound

The items in a pad's hand over a crash, a multiblock's hatches over a resize, the pads' recursion through each other, the
Tesla Array's payout, claims asked past `AsPlayer`: read through, nothing found.

## Without a gate

Client sets are only touched off the server's level (`LogicPadBlockEntity`, `EnergyInjectorBlockEntity`,
`MultiblockControllerBlockEntity`), holograms by dimension (`client/ByDimension`), and what is typed over a resize
(`client/TypedText`): no gametest loads client code. HAZARD.
