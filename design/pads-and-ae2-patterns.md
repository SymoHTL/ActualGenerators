# A pattern goes whole to one machine (2026-12-13)

Symo, 2026-12-13, verbatim: "1 other thing we have to test since that will be a frequent use for
the pads, what happens when lets say i have 20 metallyric infusers from mekansim configured with
2 pads each (1 infusing, 1 I/O) and i have 1 pattern provider with the I/O and infusing pad, will
each pattern be delivered to 1 metallyric infuser or will the infusing stuff and the normal
material be in different machines and nothing happens?"

What it did before, read off AE2 19.2.17 and the pads: the provider asks each face on its own
whether it takes EVERY ingredient (`adapterAcceptsAll`), and no face of an infuser takes both
the metal and redstone (copper for infused alloy), so with his two pads the pattern never went anywhere and the job waited for
good. With one provider pad reaching both pads of every infuser, each ingredient went its own
way by the channel's spread, the metal into one infuser and redstone into another.

His pick (the question tool, 2026-12-13): **"Whole pattern, 1 machine"**, as offered: the pad
takes AE2's pattern whole through AE2's own crafting-machine hook (optional, like Jade); every
part goes to ONE block whose pads take every part; all the pads on the provider act as one door,
so his two-pad setup works as built; AE2's blocking switch counts per machine (on: only an idle
infuser gets a pattern, so 20 patterns go to 20 infusers); a pattern no block can take whole is
refused and AE2 waits. The rig first, seen failing, then the change, before the release.

**Calls made (mine, stated in the report; overturn if he says so):**
- A machine is the block behind a receiving pad; a hatch of ours counts as its controller, so a
  structure whose recipe needs two fluid hatches takes the pattern through both. Another mod's
  multiblock with its ports on separate blocks is separate machines (nothing tells a pad that
  they belong together). OVERTAKEN for Modern Industrialization on 2026-12-22, his pick, the
  last section here.
- The doors are the pad AE2 asked and every other pad on the provider's faces that AE2 pushes
  out of (`getTargets`, all six for a block provider, the one for a provider part). Each door's
  pushing channels and their receivers are the routes; a part may take any route its door's
  filter, the receiver's filter and the receiver's Keep allow, and goes through that route
  whole.
- Two parts through one face are packed slot by slot (the furnace's raw iron and coal into the
  top face both fit "alone" and not together); a fluid part takes a tank of its own.
- Whole or nothing: no machine takes it whole, the pad answers no and the provider keeps the
  ingredients in the network. This replaces AE2's partial send for pad faces: the old path
  sent what fitted and held the rest until room came.
- Blocking is AE2's own reading: a machine is busy while any face of it the doors reach holds
  anything a pattern of that provider takes (`dropSecondary`, components ignored).
- Which machine first: the channel's spread on the first door that pushes. Nearest First fills
  the nearest machine that takes the whole; Round Robin and Even Split start after the machine
  served last (kept on the pad, never saved, like the round-robin cursor); Random starts
  anywhere.
- A store that promised room and then took less hands the rest back to the provider (whose
  return slots send it into the network), and what the provider will not take lands on the
  floor at the door. A fluid the provider will not take back is lost and logged: no store of
  any shipped mod has been seen doing it.
- Free like every push into a pad: no FE, no Amount, no Delay. The pattern's parts are never
  split over two machines and a part is never split over two routes. (Since 2026-12-23 a part is
  shared over the doors of ONE machine; last section.)
- In the provider's terminal the pad shows as a Logic Port with its network's name (the item's
  name when the network has none), so every provider pushing into one network is one group.
- A pusher that is not a pattern provider AE2 knows (some other mod calling the hook): that
  pad alone is the door, and nothing counts as busy.
- A pattern refused is not planned again on the same tick for the same provider (one memo, the
  last refusal): a provider asks every face in turn, and the faces that are pads would each
  plan the same refusal.
- AE2 is loaded only when it is there: the hook is registered from the mod's constructor
  behind `ModList.isLoaded("ae2")`, and AE2's API is compiled against, never shipped.

The gates: `CompatTests.anAe2JobOfFourAlloysGoesOnePatternEachToFourInfusersWithTwoPadsEach`
(his twenty infusers as four, `-Pcompat`), and `PatternPushTests` in every run (the core
without AE2: furnaces with a pad on the top and one on the side, two networks).

Seen red before the change (2026-12-13, `-Pcompat`, the only failure of the run): "the crafting
job finishes: 0 alloy in the network, iron/redstone/alloy in the infusers 0/0/0 0/0/0 0/0/0
0/0/0, the provider on a network true, patterns 1, busy false". The job never started a push.

Mutations, each red with its own message and then restored (2026-12-13):

- The slot check in `WholePush` off (two parts may be planned into one slot):
  `twoPartsThatWouldShareOneSlotAreNotBothPlannedIntoIt`, "with every fuel slot full, no
  furnace takes the pattern whole".
- The busy check off (AE2's blocking switch ignored): `blockingSendsEachPatternWholeToAMachine
  OfItsOwnThroughTwoNetworks`, "Expected raw iron in the furnace ... to be 1, but was 3".
- The round-robin start off (the spread starts at the first machine again):
  `aRoundRobinDoorGoesOnFromTheMachineAfterTheLastOneServed`, the same "to be 1, but was 3".
- `acceptsPlans()` false (AE2's own path back): the infuser job, "0 alloy in the network,
  copper/redstone/alloy in the infusers 0/0/0" four times, and
  `anAe2PatternProviderWaitsUntilTheWholePatternFitsAndThenSendsIt`.
- Machines keyed by the pad rather than the block behind it (`machineOf` returning the pad's
  own position): all four furnace tests, "a pattern goes whole through one door: 0 + 0".

## Items and fluids in one pattern (2026-12-22)

Symo, a day into FTB Continuum 2, verbatim: "1 thing i just notices we have passthourgh and good
support for ae2 but what about recepies that hav eitems and fluids? (modern industrialization?)"

What was there: the hook hands over items and fluids alike and the plan places both, so a block
that takes both through its pads got such a pattern whole. No test had ever pushed a fluid. And
two things were wrong:

- A Modern Industrialization multiblock takes items and fluids through hatches of their own, and
  each hatch was a machine to the pads. No hatch takes both, so the pattern was refused everywhere
  and the job waited for good.
- Two fluids were counted against the number of tanks a block has, its output tanks and the ones
  holding something else included. With one input tank free each fluid fits alone, both were
  planned, and the second came back once the first was in: half a pattern in the machine.

His pick (the question tool): **"Yes, always one machine (Recommended)"**, as offered: "Each input
hatch gets a pad, and a pattern goes whole into one multiblock, items and fluids together. With
AE2's blocking on, a multiblock gets one pattern at a time, even if it has two item hatches."

He asked how the pads know: "how do the pads/ae2 know that they are taking to 1 multiblock with
multiple hatches and not multiple machienes?" AE2 does not and need not: it hands the pattern to
the pad. The pads ask Modern Industrialization. Its controller keeps the list of the hatches it
matched when the shape stood up (`ShapeMatcher.getMatchedHatches`), its matcher listens to the
chunks the shape spans (`ChunkEventListeners.listeners`), and a hatch's structure is the matcher in
the hatch's own chunk whose list holds it. Never a guess by distance or by touching: twenty
furnaces wall to wall are twenty machines. A hatch on no list (the shape does not stand) is a
machine of its own, as before.

**Calls made (mine, his to change):**
- Modern Industrialization only, that morning. Every mod keeps this its own way, so another mod's
  multiblock with ports on separate blocks is a machine a port until it gets a class of its own
  (`logistics/ForeignMachines`, two questions). Four more got theirs the same evening (below).
- None of what is asked is an API of that mod. A version that moved it is said in the log once and
  its hatches are machines of their own again; nothing crashes.
- Two or more fluids at one block need a tank each: one that holds the fluid, or an empty one that
  calls it valid and that a pipe may fill (an output tank is empty, valid for all and takes
  nothing; Modern Industrialization is asked which are inputs). Where that cannot be shown the
  pattern waits in AE2.
- A pattern that fits nowhere still says nothing: no diagnosis text in the pad window is his rule.
  The guide says that every input hatch needs a pad.

Gates: `PatternPushTests.aPatternOfAnItemAndAFluidGoesIntoOnePlantThroughItsTwoHatches` (our own
Refineries), `thePortsOfAnotherModsStructureAreOneMachineToAPattern` and
`twoFluidsOfAPatternAreNotBothPlannedIntoTheOneFreeTank` in every run; among AE2 and Modern
Industrialization (`-Pcompat`) `ModernIndustrializationTests`: two Electric Blast Furnaces wall to
wall, and a Chemical Reactor with two fluids.

Seen red on 2026-12-22, each with its own message, then all green (653 of 653 among the pack's
mods, `-Pcompat` at FTB Continuum 2's versions):

- The structure not asked for (`MiCompat.structureOf` answering null): "the first pattern goes
  whole into a furnace: ... 0 copper + 0 mB, 0 copper + 0 mB", with both furnaces standing. The
  same on the stand-in ports: "pattern 1 goes whole into a structure of its own".
- The input tanks not asked for: "two fluids wait while one input tank is free: 2/1000/0", copper
  and water in the reactor and the ethanol back in the provider. On the stand-in "(1 output
  tanks)", and with the old count of tanks "(0 output tanks)".
- Our own hatches not counted as their controller: "pattern 1 goes whole into a plant not yet
  busy: 0 sugar + 0 mB 0 sugar + 0 mB".

What it costs: one look per receiving pad on a push at a list of the multiblocks whose shape
touches that chunk; nothing on a tick, nothing while nobody pushes. Untested in a game.

The jar check (`checkJarShipsOnlyTheMod`, whose doors are a list a class now) was red for the door
to `MiCompat` taken off the list and for a class outside `compat/` naming that mod's class.

## AE2 for more mods (2026-12-22, evening)

Asked what "more stuff" is, he picked "AE2 for more mods", offered as: "Patterns with items and
fluids also go whole into the multiblocks of other mods in the pack, not just Modern
Industrialization."

Which of FTB Continuum 2's mods have a multiblock with ports on blocks of their own was read off
its jars:

| Mod | Who knows the structure | What was run |
|---|---|---|
| Immersive Engineering | every block of a formed one, by its place in it | two Mixers, sand and water |
| Oritech | a used Machine Core knows its controller | two Refineries, catalyst beads and oil |
| Advanced Rocketry | the controller lists its hatches; a hatch knows nothing | two Chemical Reactors, bones and water |
| NuclearCraft | a port knows its controller | the link alone, set by hand; no reactor was built |
| TFMG | nobody: a blast furnace's hatch and its output do not know each other | not built |

Each of the first three with two structures side by side, a pad on a port that takes the item and
one on another block that takes the fluid: the first pattern goes whole into one, the second into
the other, a third waits while both hold one. Red with each lookup answering nothing
(`ForeignStructureTests`, `-Pcompat` only). Untested in a game.

## An altar and its pedestals (2026-12-23)

Symo, from the showroom: "i found a bug with the AE2 passthrough, i made a draconic evolution crafting
setup, 1 network, 21 pads, 18 on injectors with prio -1 and keep 1 item in and energy in, then in the
fusion crafter keep 1 and prio 0 but Ae2 doesnt push into it, when i place a hopper next tot the
provider and copy the settings of trhe passthourgh pad to the one the hopper points at everythign
works".

The cause, read off his world: the core and eighteen injectors were nineteen machines to "whole
pattern, 1 machine", and none of them takes a recipe whole. A hopper pushes one item at a time.

The first answer (2026-12-23) knew that mod's core by name and wanted a Keep on every pad of any other
altar. Symo, 2026-12-24: "3 ok but how did you actually fix it? i wont support code that only works for 1
specific fucking mod, we cant test them all, the passthroug hhas to somehow figure it out if it should
send a whole pattern to a whole machine or if the setup is some random in world autocrafting stuff where
there are many individual machines, it has to work for everything not just this one thing i tested with".
And on the classes for five mods' multiblocks: "Keep it as an extra", then "multiblocks we sadly have todo for
each mod since they are smth very different per mod".

As built since then, no mod named:

- A machine that could hold every ingredient gets the pattern whole, or the pattern waits for it. A pattern of
  one single item or fluid is the exception, see the last of my calls below.
- Where not one block on a channel could, they are one setup and take it together.

His answers to the report, 2026-12-24: "Altars well no that still depends on the keep setting, if there is for
example an altar that needs 9 chests and the users doesnt specify keep 1 it will get multiple items, thats
user error", and to "one craft at a time" and "each altar needs its own channel": "no, the user will have to
uses AE2's wait until primary output returned or smth, our pads dont decide that", and to "Keep 1 is only
needed for several of one item": "no". So:

- How much a block gets is its pad's Keep, and without one as much as fits. The pads lay no "one item a block"
  of their own.
- The pads hold no craft back. AE2's Lock Crafting and its blocking mode do, both through the pads.
- No rule of ours about channels: what is on one channel is one pool, as for everything else a pad sends, so
  two altars behind one provider are told apart by a channel each.

My calls in it, his to change:

- The first item of the pattern goes to the pad of the highest priority, the rest to the blocks nearest to
  that one.
- A core alone on its channel, above everything else in priority, is one with the blocks on the other channels
  of the same door.
- A pattern of one single thing, which any block could hold: with a Keep below its amount it is spread, without
  one it goes to one block. That counts for other mods' machines of one block too, since no block says whether it is a pedestal: eight of
  an item for two machines with Keep 4 lie four and four, and a recipe that needs all eight is stuck. The guide
  says so.
- Machines that each take only a part of a pattern and share a channel look like a setup and get the parts spread
  over them. Nothing in a block tells the two apart; a channel for each machine does.
- A block that holds something and could take the whole pattern once empty is waited for, on whatever channel. Any
  other, one with a mould in it, keeps nobody waiting.
- The hatches of a multiblock whose mod has a class here are no blocks of a setup while it does not stand; a hatch
  that holds the whole pattern alone still takes it. The hatches of any other mod's multiblock fall under the rule above.

How each was seen red is in `knowledge/logic-pads.md` and in the commit. Among the pack's mods
`DraconicEvolutionTests` lays a Draconium Chest's eleven items over a core and ten injectors and lets the mod craft
it, and `EmpowererTests` does it with Actually Additions' Empowerer, a mod nothing here names. Untested in a game.
