---
name: pad-breaking-and-drops
description: "2026-12-08: breaking the block a pad sits on destroyed the pad's filter and upgrades, and a pad lost beside a surviving one dropped nothing; found by listing what no test covered. Also the water test that was green with the pad made washable, and the nine mutations that showed it"
metadata:
  type: project
---

# A pad that comes off: what dropped, what did not, and a test that guarded nothing

Symo, 2026-12-08: "fully test the item "portals" ... and all their QOL features". The audit
was a list of every pad feature in `logic-ports.md` against the name of the gametest that
covers it. Four things a player does on the first evening had NO test: breaking a pad or the
block it is on, saving and loading, a chunk going away and coming back, and water.

## What breaking did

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

Left as it is, on purpose or unasked: a pad comes off when its host becomes AIR; a host
replaced by another block in one step leaves the pad standing on the new block.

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
| `aRangeUpgradeWidensOnePadsReachAndNobodyElses` | a range upgrade buys nothing | "16 against 16" |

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
