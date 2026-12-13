# The showroom's other-mods area (2026-12-13)

Symo, 2026-12-13, verbatim: "can you also put all these test rigs into the one world? thx"

His picks (the question tool, 2026-12-13):
- **"Showroom (Recommended)"**: a new area beside the base in the showroom world, reached with
  `/showroom go mods`.
- **"Other-mods set (Recommended)"**: every 'other mods' step of the click list, ready to use:
  Mekanism cable and cube, Flux, LaserIO, SFM, the AE2 crusher job, his AE2 and infusers, pads on
  other mods' stores, the Create funnel. AE2 is stocked and the patterns are in; HE requests the
  crafts from the terminal.
- **"Showroom network (Recommended)"**: power and items come through the showroom's own pad
  network from our generators and chests, never from a creative source.
- **"Build first (Recommended)"**: the rigs are built and every check is run before the one
  client with the full click list.

## What stands (mine, as calls; overturn any)

`gametest/ShowroomMods`, a station like the base's, two blocks south of the base on the same
flattened ground. `/showroom go mods` puts you south of it, looking north. It stands on a floor of
smooth stone one block above the ground, with a sign at every rig saying what it is and what to do.

- **Power**: the base's `Showroom` network, POWER (channel 0). Each rig's own Surge Bank takes it
  through a diamond pad on its top, as a player feeds a line; the AE2 Energy Acceptor, the
  crushers and the smelter take it straight. What a line's last bank holds goes back onto POWER
  every 20 ticks, so a line never fills up and stops.
- **Networks**: `Showroom` carries the AE2 network and the ore (channels 10 to 14 below). A second
  network, `Showroom Mods`, carries the infusers' redstone, the stores row and the energy row's
  output, so every face holds one pad and an infuser has its two doors on two networks, as in his
  question. Its Energy Injector is paid by a Surge Bank on the base's power, the base's own
  bootstrap pattern, with two range upgrades (64 blocks), what a player fits for an area this size.
- **Channels on `Showroom`**: 10 ore (a chest of raw iron to the SFM's ore barrel, kept at 64, and
  to the Create crusher, kept at 128), 11 AE stock (a chest of raw iron, copper and redstone into
  the ME Interface), 12 the crusher job (provider A's door to the AE crusher), 13 the alloy job
  (provider B's door to the infusers' copper faces), 14 results (the AE crusher and every infuser's
  other faces back to either provider).
- **Channels on `Showroom Mods`**: 0 infusing (provider B's second door, on its top, to the
  infusers' bottom faces), 1 to the stores (a chest of cobblestone, split evenly, to the
  Sophisticated barrel, the dank in its dock and the smelter), 2 from the stores (the Functional
  drawer, the Mekanism bin, the hopper's door and the smelter to the out chest; and as ENERGY the
  Mekanism cube's and the Powah cell's doors to the four infusers and a bank that hands the rest
  back to the base).
- **Energy row**: bank, basic universal cable, basic energy cube, its front a door on channel 2;
  bank, Flux plug, Flux point, a bank behind it (one Flux network, as Flux's window makes it);
  bank, laser node, linked node, a bank behind it (an energy card each way); a fluid output hatch
  holding four buckets of water, a basic mechanical pipe pulling, a fluid input hatch (once only:
  the water does not come back).
- **SFM**: manager, cables, the ore barrel, a crusher, the dust barrel and a Surge Bank as the
  cell, with the compat rig's program minus its fluid half: ore in every second, dust out every
  second, power every tick out of the cell. The program names no side.
- **Create**: a crusher with a full slot of stack and of speed upgrades, fed ore and power through
  one pad on its top; an andesite funnel under it pulling, a hopper below into a chest. A lever
  beside the funnel starts ON, and a powered funnel is paused, so the dust piles up past a stack
  in the crusher. He pulls the lever: the funnel starts, and asks for 64 a call, which the crusher
  hands out (a face hands out a stack a call, 988ef72).
- **AE2**: Energy Acceptor, Energy Cell, Drive with a 4k cell, ME Interface, two Pattern Providers
  apart from every store (cable between), a 1k and a 4k Crafting Storage (two CPUs, so both jobs
  run at once), and an ME Terminal on a glass cable facing the walkway. Provider A holds raw iron
  to two iron dust, provider B copper and redstone to Infused Alloy with blocking on. No
  controller: seven channels, under ad-hoc's eight. Four Metallurgic Infusers, six pads each, his
  setup.
- **Stores row**: a Sophisticated barrel ten short of full, a Dank (1) in a dock, a Functional oak
  drawer of 512 andesite, a Mekanism basic bin of 512 diorite, a chest of granite over a hopper
  pushing into a door pad, an Energized Smelter with pads on five faces and power on the bottom,
  a Powah starter cell between a POWER pad and a door, the bank that hands power back, and the out
  chest.

**Left out**: a Refinery for step 28's pipe (the base has no plant; the pipe runs between two
hatches instead, which is the same door); the AE2 jobs themselves (he presses craft, the gate
presses it as a terminal does).

**Who it acts for**: the `gametest` package is in the jar, but nothing builds this area but the
showroom (`bench`, dev only, only in the level it made) and the compat gametest, so no claim and no
other player is in reach.

**Cost**: about 60 more pads on two networks, every one idle unless a send is due
(`threeHundredPadsAndFiftyPushersStayCheap` is 300). The build runs once at server start; the
showroom then looks each tick whether the area's chunks tick, and five ticks after they do runs
the second half once (what another mod sets up on its first tick: Flux, LaserIO, the providers'
patterns, the infusers' and the smelter's faces, the dank in its dock), then looks at nothing.

**Gate**: `CompatTests.theShowroomsModsRunOnTheirOwn` (`-Pcompat`, 6,000 ticks): the base, the tap
and this area built three slots past the plain showroom's, every check of all three seen once,
then the lever pulled by a player's click and dust seen in the hopper's chest, then both jobs
requested as a terminal requests them, finished, and their results counted in the network;
`noShowroomStationIsFedByCode` covers this station too.
