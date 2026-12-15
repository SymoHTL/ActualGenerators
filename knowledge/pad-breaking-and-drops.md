---
name: pad-breaking-and-drops
description: "2026-12-08: breaking the block a pad sits on destroyed the pad's filter and upgrades, and a pad lost beside a surviving one dropped nothing; found by listing what no test covered. A host swapped for another block drops the pad when the pad had something to move and the new block offers nothing. Also the water test that was green with the pad made washable, and the nine mutations that showed it"
metadata:
  type: project
---

# A pad that comes off: what dropped, what did not, and a test that guarded nothing

Symo, 2026-12-08: "fully test the item "portals" ... and all their QOL features". The audit
was a list of every pad feature in `logic-ports.md` against the name of the gametest that
covers it. Four things a player does on the first evening had NO test: breaking a pad or the
block it is on, saving and loading, a chunk going away and coming back, and water.

## What breaking did

(The rigs fitted a range upgrade until reach became the network's on 2026-12-12; they fit an
iron tier now, and the floor lines read "tier upgrade". A pad that still holds range upgrades
from before gives them back: `aPadGivesBackTheRangeUpgradesItHeldBeforeReachWasTheNetworks`.)

Tests written first and seen red against the code as it was (`PadLifecycleTests`):

| What the player does | What should lie on the floor | What lay there |
|---|---|---|
| Breaks the machine a fitted pad is on | 1 pad, 1 filter, 1 range upgrade | 1 pad, 0 filter, 0 range upgrade |
| Breaks one of two machines a port block serves | 1 pad, 1 filter, 1 range upgrade | 0 pad, 0 filter, 0 range upgrade |
| Breaks a port block that carries two pads | 2 pad, 2 filter, 1 range upgrade | 1 pad, 2 filter, 1 range upgrade |

Three causes. `updateShape` took the face out of the block entity before anything had
dropped, so the drop found an empty block entity. Nothing dropped an item when the block
itself survived with its other pads. And the loot table was `dropSelf`: one pad, however many
faces. In a pack every machine wears pads and moving a machine means breaking it; each move
would have eaten a filter and the range upgrades per pad, silently. CLAUDE.md already said "a
pickaxe that ate a player's upgrades would be a bug" about machines; the pads had no gate.

What changed: `updateShape` only decides the STATE (the block without that face, or air). The
consequences are in `onRemove`, which runs on the server only: block gone, every face leaves
its network and drops what it held; block still there, each lost face is taken out
(`LinkPortBlockEntity.removeFace`, which drops that face's filters and upgrades) and one pad is
popped. The loot table counts a pad per face (`ModBlockLootProvider.aPadForEveryFace`, vanilla's
multiface pattern: one more per face, then one less). The client's block entity is no longer
changed by a break the server may still refuse.

## A host swapped for another block

The first round left this open: a pad came off when its host became AIR, and a host replaced
by another block in one step (a block-swapping tool, a piston, a machine broken under water)
kept its pad standing on whatever was there now. Symo, 2026-12-08: "3 make it drop".

Taken literally, "any swap drops" pops a pad off a cauldron every time it is drained
(`cauldron` and `lava_cauldron` are different blocks), off a machine another mod upgrades in
place, off our own hatch swapped into a wall and off copper as it weathers. So the rule has
two conditions, and both are calls made without asking, his to overturn:

- **A pad comes off a swapped block when it had something to move there and the new block
  offers nothing.** `PortFace` remembers the block it stands on (`hostBlock`) and whether it
  ever saw an item, fluid or energy capability behind its face (`served`; sticky, saved as
  `Host` and `Served`). `lostItsHost()` is true when the block is a different `Block`, the pad
  had served, and the new block offers none of the three kinds on that face. A state change
  of the same block is never a swap; barrel to chest, cauldron to lava cauldron and hatch to
  hatch keep the pad; a pad that never moved anything stays (the copper).
- **Nothing to stand on is air or anything replaceable** (`LinkPortBlock.nothingToStandOn`):
  water left behind by a broken waterlogged host, fire, grass, a snow layer. Such a host takes
  the pad off at once, served or not, and a pad cannot be placed against one.

`updateShape` still only decides the state. For a swap it schedules a block tick
`SETTLE_TICKS` (5) later, so the new block's block entity exists and has ticked before the pad
asks it anything, and `tick` takes off each face whose `lostItsHost()` is true, through the
same `onRemove` path as a break: the pad, its filters and its upgrades drop.
`neighborChanged`'s old-block parameter was not usable for this: a lever thrown on the host
arrives looking like a swap.

Seen red on the code before the change (four tests of `PadLifecycleTests`, the pad still
standing in each): a swap to stone, one of two hosts of a port block swapped, the water a
broken waterlogged host leaves, and a swap after a save and load.

Two mutation runs over the finished code, files restored and compared by hash afterwards:

| Mutation | Red with |
|---|---|
| `lostItsHost` ignores what the new block offers | cauldron, hatch-to-hatch and barrel-to-chest: "the pad stands after ..., but there is Block{minecraft:air}" |
| `nothingToStandOn` is air only | `aPadDoesNotStayOnTheWaterItsBlockLeftBehind`: "on the water there is Block{actualgenerators:logic_port}" |
| `Served` is not read from the save | `aPadThatWasSavedAndLoadedStillComesOffASwappedBlock`, `aPadComesBackFromItsSaveAsItWas` ("saved again it is the same record") |
| `lostItsHost` ignores whether the pad ever served | `aPadOnABlockWithNothingBehindItStaysWhenThatBlockBecomesAnother`: "the pad stands after its copper weathered, but there is Block{minecraft:air}" |

What the rule does not see, and why it was left:

- A host swapped while the pad's chunk is unloaded is noticed at the pad's next shape update,
  not at the load. A look at every pad on every chunk load would be a per-chunk scan.
- A pad saved before this change has no `Host`; it adopts the block it finds at its first look.
- A block that becomes a different block and then offers nothing on that face drops the pad.
  Another mod's multiblock forming around a part can be that. No test covers it: the compat
  run has no rig that forms another mod's multiblock under a pad.

## The test that was green and guarded nothing

Eight of the new tests passed the first time they ran, so each got a mutation of the code it
claims to guard, all at once in one run. Eight turned red:

| Test | Mutation | Red with |
|---|---|---|
| `aPadComesBackFromItsSaveAsItWas` | a link's priority is not saved | "priority to be -5, but was 0" |
| `aNetworkComesBackFromItsSaveAsItWas` | a network's colour is not saved | "its colour to be 1193046, but was 5898124" |
| `aPadWhoseChunkWentAndCameBackSendsAgain` | `setRemoved` does not tell the network | "to be 12, but was 28" |
| `aNetworkMovesOnlyWhatItsInjectorCanPayFor` | the budget ignores `power.affords` | "to be 5, but was 32" |
| `anIdleNetworkPicksUpWhatArrivesLater` | the idle interval times a hundred | "to be 8, but was 0" |
| `onePadTakesOnOneChannelAndGivesOnAnother` | the middle pad's onward role left out of the rig | "to be 16, but was 0" |
| `aFluidKeepHoldsBackAtBothEnds` | a receiver's fluid keep is ignored | "to be 2000, but was 6000" |
| `aRangeUpgradeWidensOnePadsReachAndNobodyElses` (since 2026-12-12 `anInjectorsRangeUpgradesDoubleTheReachOfEveryPadOnItsNetwork`: reach is the network's) | a range upgrade buys nothing | "16 against 16" |

`waterNeverWashesAPadOff` stayed GREEN with the pad made washable. Its rig put a bucket of
water into the pad's block between a floor and glass: enclosed water does not flow, no
neighbour changes, and nothing ever asks the pad whether it survives. The test proved that a
bucket fits and nothing else. Rebuilt: a water source in a glass box above the pad whose only
way out is down through the pad's block, then the bucket. With the block no longer a
`SimpleWaterloggedBlock` (a pad is a 12x12x2 plate, not solid, and running water takes
anything that thin) it fails with "the pad stands after water ran down onto it, but there is
Block{minecraft:water}[level=8]".

What to keep from it: a test that was green on its first run has shown nothing yet. Break the
line it is named for and watch it fail, and when it does not, the rig is the thing to read.
