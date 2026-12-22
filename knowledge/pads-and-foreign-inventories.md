---
name: pads-and-foreign-inventories
description: "2026-12-08: six defects in the pads' movers and a seventh in the door that only another mod's inventory triggers, found by reading before any pack run; the stand-ins that reproduce them and the rule that came out"
metadata:
  type: project
---

# The pads against inventories that are not vanilla's

Symo, 2026-12-08, ten days before a modpack playthrough: "we now have to fully test the item
"portals" ... with other mods and all their QOL features". Until that day the only mods ever in
the dev runtime were JEI, Jade, GuideME and spark, and every pad test stood on vanilla barrels.
All 247 gametests were green.

Reading `LinkTransfer` against what storage and machine mods put behind a face found six
defects before a single other mod was loaded. Each got a test that failed first
(`ForeignInventoryTests`, on the stand-ins in `ForeignInventories`), with the number predicted
from the code:

| What another mod's block does | What the pads did | Red result |
|---|---|---|
| Takes an insert on ANY slot into the whole store (a drawer controller, a Sophisticated chest): asked slot by slot, every slot has room for the same last ten items | Summed the simulations, took thirty out of the source, got twenty refused, put them "back" into a machine's output face that takes nothing, and ignored the answer | 20 of 64 items destroyed |
| Says yes to a simulated insert and no to the real one | Same ignored put-back | the whole send destroyed |
| Holds 100,000 in ONE slot and hands out a stack a call (a drawer, a bin, our own machine slots) | Asked each source slot once per send | 64 a send from a pad rated 512 a tick: 1,280 arrived in twenty ticks |
| Has its goods in several slots | Applied the RECEIVER's Amount per source slot | 256 in one send into a pad that takes 32 (since 2026-12-19 a receiver has no Amount at all, only Out is held: `logic-pads.md`) |
| Has several tanks behind one face | Looked at the first drainable fluid only; a filter that refused it ended the send | lava behind water never sent |
| Holds more than two billion of an item across slots | Summed Keep's count in an int | three billion read as "none to spare" |

The first two are item loss in the commonest setup there is: a machine's output into storage
that is nearly full.

**The seventh was in the door** (a block pushing INTO a pad, `PadFace.pushItems/pushFluid/
pushEnergy`), found the same day after the six were fixed, because the door still asked the old
way. A pusher simulates first and then sends what it was promised: NeoForge's hopper does, and
most pipes never look at what comes back from the real insert. The simulated push added up one
answer per slot of a pooled store, and added up again when two pads, or two channels of one
pad, led to the same block. Seen red: `aPadPromisesAPusherOnlyWhatTheStoreThenTakes` "to be 10,
but was 30" (a store with room for ten promised thirty) and `aBlockBehindTwoPadsIsPromisedOnce`
"to be 1000, but was 2000" (one cell behind two pads). Now a simulated push promises what ONE
slot of a block says it takes (`LinkTransfer.promise`), a block reached twice in one push is
asked once (the `asked` set in all three pushers), and a pad stops at the first channel that
promised (`PadFace`). The real push is the plain slot-walk as before: the stack is the
pusher's, and what does not fit goes back in the same call.

Three door tests were green the first time they ran (`aHopperEmptiesItselfThroughAPad`, a real
hopper, and in the pack run a Powah cell and a Mekanism cube pushing their charge through a
pad), so each was seen red by shutting the door: with `door.setPush(false)` in the rig the
hopper test failed with "to be 5, but was 0" and the two cells with "arrives at the other end".

What changed is in `logic-pads.md` ("A mover trusts the block at either end for one call").
The rule and its gate are in `.claude/rules/pads.md`. Two things were measured and NOT built: a source slot
hint (a 5,000-slot walk is 30 to 50 µs a send) and a back-off for a block that breaks its
promise every send (it empties the source on to the floor at the pad, visibly, and stops).
A fluid that neither end takes back is still gone: there is no floor for a fluid, and only a
block that breaks the promise of its own single simulated fill gets there. FE is the same
(`LinkTransfer.moveEnergy`): what a sink takes short of its own simulated answer is handed back
to the source, and where the source takes nothing back (a generator's face) that much is gone,
one capability call's worth at most. HAZARD: no gate; a place to put it would be the
network's injector, and nothing in the pack run broke that promise.

How to add a case: a new behaviour is a new class in `ForeignInventories` behind the stand-in
block (a lodestone, which has no capability of its own; the providers exist only where
gametests are enabled and answer only for an installed position), and a test that asserts
conservation: what left the source is at the receiver, in the source or on the floor. The
stand-ins today: `Pooled` (answers for its whole store on every slot), `DeepSlots` (a slot far
deeper than a stack), `Tanks` (several tanks behind one face), `Battery` (an energy cell with
its own rate in and out). `ForeignInventories.swapQuietly` puts another handler behind a
stand-in with a block update and no `invalidateCapabilities`, the way Dank Storage's dock does
when a dank goes in: the eighth defect, a pad that read such a block before kept what it read
for good, found by the pack run on 2026-12-12 (`pack-compat-run.md`, "the Dank dock").

The stand-ins are a model of other mods, not the mods. The run against the pack's real jars is
the second half: `pack-compat-run.md`.
