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
## The second round

Four more readers on what the first round had left: storage and gear, multiblocks and generators, data from packs
and other mods, and the changes of the day itself. Twenty finds and three leads of the first round, all fixed.

- **The day's own work was the worst part of it.** The claim question of the first round spilled a copy of a chest's
  contents when it was refused (`restore` runs over a standing block entity, whose removal drops what is in it), and the
  bound on labels counted them and did not weigh them. A fix is new code: it is hunted through like the rest.
- **A machine is no player.** Every placing context of vanilla hands blocks a player who may be null;
  `PointedDripstoneBlock` does not look. One test lays every block of the game, and found it.
- **What stands twice on an item grows by powers.** A Crate's item named what it holds twice, so four in one another
  weighed sixteen times the thing. Bounds on nesting have to look through the wrapping (boxes, bundles).
- **Vanilla's event before vanilla's check.** `handleBlockBreakAction` fires `LeftClickBlock` before it looks at the
  reach: every listener that acts on it does that check itself.
- **`FluidTank.fill` lowers a tank that is too full** to its capacity and says it took a negative amount.
- **An open window holds objects, not places.** Data loaded into a block entity makes its parts anew; a menu whose
  slots are the old parts' hands them out a second time.
- **A config, a datapack and a save are read by people too**: zero, below zero, not a number and two billion each have a
  test where a number of theirs is multiplied, laid out in a list or added up.

## The third look

One reader over the second round's own diff, and the first run of the newest tests among the pack's mods. Five finds.

- **`broadcastChanges` is no once-a-tick place.** The game calls it after every click a window takes, so what was put off
  "to the end of the tick" went out at once. It asks for the tick now.
- **A bound that forgets first and refuses afterwards loses both**: the old settings of a label, the labels that were
  thrown out for it, and what was refused. The room is worked out before anything changes.
- **A refusal the client does not hear of is a lie on its screen**: the Filter's window shows an entry as it is sent.
- **Two owners of one thing are both told, or neither**: a hatch in a shared wall lent its buffer to both boxes and
  served one.
- **A cache sized by guess**: 8,192 kinds "more than most packs have", and FTB Evolution 2 has 13,000 items. Past the end
  it throws everything away, so a Filter over a large system was read anew every time.

Two older leads went with it: a chunk that came back in the very tick another pad of its network was laid was written
down as there and heard nothing of what the network was told meanwhile (`LinkNetworkManager.followChunks`), and a pack's
recipe that makes two hatches of one handed out what was in it twice (`HatchRecipe.carriesOnce`).
