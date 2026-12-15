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
  they belong together).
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
  split over two machines and a part is never split over two routes.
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
