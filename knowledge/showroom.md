---
name: showroom
description: "The showroom (`runClient -Pshowroom`, bench/Showroom + ShowroomClient + gametest/ShowroomStations): a normal world remade from the same seed on every launch, with a real base in it where every machine runs on ONE pad network fed from chests, and the Geothermal Tap on a heat pocket at the bottom of the world; the light hold, the commands, the permission story, the cost, and what is gated (both stations, by a gametest that sees every machine work) and what is not (the ground, the room, the deletion)"
metadata:
  type: project
---

# The showroom: a base where every machine runs, in a normal world

Symo, 2026-12-11: "can you make me a world where every machine is already setup? (needs to be
a normal world so i can find the ores too)". The first version laid the bench stations, whose
machines are kept going by code (coal, dust and water put in, a meter taking the power away).
His answer: "light is broken and i dont know why you would make it that the machines dont work
like they would in a normal world, also the multiblocks dont all have their required
inputs/outputs", "most machines dont actually do anything since they are \"simulated\"", and
his pick for the second: a real base ("2 B but it should reset when i sstart the showroom").

## Every launch: the same world, made again

`./gradlew runClient -Pshowroom` is `runClient -Pcompat` (the pack's mods, `run/compat-client`,
its own options file) with the system property `actualgenerators.showroom`. From the title
screen the client (`ShowroomClient`) deletes the level `ag_showroom` the last launch made and
makes it again from that level's seed (the first time a random one): the normal world preset,
structures on, creative, cheats on, normal difficulty, the game's own rules. The ground and the
ores are where they were; the base and everything the player did are gone. Nothing is typed or
clicked for the player and no option is changed; the level is made through the game's own
`WorldOpenFlows.createFreshLevel`.

## What stands where

Built by `bench/Showroom` while the server starts, before its first tick, so before the player
joins:

- The ground south of the spawn is flattened: its middle height (never under sea level, never
  more than 40 above it) becomes the floor, everything above it in the area and a border of six
  is cleared, soil goes under it where there was none, grass on it, and in a ring of three round
  it every fluid is turned to stone so no river runs in.
- The base (`ShowroomStations.Base`), ten blocks south of the spawn and centred on it, every
  controller looking north at the player:
  - the front row: the Crude Blast Furnace, the Electric Blast Furnace (first stop, constantan
    coils), the Annihilation Furnace (three wide, as short as its config allows, its Corium
    poured) and the Tesla Array (smallest size, a netherite water hatch filled once; seeding
    stays off until the player turns it on). Every one wears a hatch of every kind its
    controller takes, a redstone hatch on WORKING with a lamp behind it included;
  - behind them the supply row: double chests of coal and calcite blend, raw bauxite, two of
    cobblestone, and the one product chest;
  - the machine row: two Resonance Crushers (raw iron, coal), the Corrosion Cell (copper
    blocks), the Enchantment Combustor (enchanted books), the Crystal Charger (Flux Crystals),
    the Spawner Siphon on a spawner, the Photovore in a larder of glowstone (it runs out: a
    larder is eaten), the Impact Dynamo (it makes power only when something lands on it), and
    the bootstrap: a Hydrostatic Generator under sixteen blocks of still water paying the
    Energy Injector, and a Surge Bank on the network's power pushing into it. Each machine has
    its supply chest north of it.
- One pad network, "Showroom": power on channel 0, one item route a channel after that (raw
  iron to the crusher, its dust with the coal and calcite to the Crude furnace, coal dust with
  the bauxite to the Electric one, cobblestone to the Annihilation Furnace, every product to the
  product chest). The energy pads carry a diamond tier and the injector the Unbound Link Card
  (the tap is at the bottom of the world); the machines are bare.
- The Geothermal Tap (`ShowroomStations.Tap`, an 11x11 plate, 36,300 FE a tick, the widest
  that stays in the one pocket chunk: two in from the chunk's corner it runs from four to
  fourteen) at the bottom of the world in the nearest chunk with a heat pocket (within eight
  chunks of the base), in a deepslate room with a walkway and glowstone in the ceiling, its
  power sent to the same network, a ladder in a stone brick shaft up to the flattened ground.
- The five plants (`gametest/ShowroomPlants`, 2026-12-22), south of the base and east of the mods
  area, each at its first stop with a hatch of every kind it takes: the Refinery boiling water down
  to salt, the Chemical Reactor making Drilling Mud out of clay and water, the Drilling Rig on that
  mud (from the ground it drills for about two minutes before the first ore), the Growth Chamber
  growing quartz in the brine the tap sends up (channel 15 of the base's network) and the Particle
  Collider making Darmstadtium. The collider runs on a second Crystal Charger that empties a chest of
  filled Darmstadtium Flux Crystals: off the base's network it stood at 0 TeV for 7,000 ticks (the base makes
  about 100,000 FE a tick, and its own charger takes that much). The others' power off the base's network, everything else on a network of their
  own, "Showroom Plants". The chamber stands forty blocks from the rig, which would shake it. The
  Refinery's water comes from a Pump over a 2x2 pool, through channel 7 of that network
  (2026-12-23); the Chemical Reactor's is poured into a netherite hatch once, as the Tesla Array's is.
- The machines that work in the world (`gametest/ShowroomWorld`, 2026-12-23), two blocks west of the
  base and on its network: a Block Shifter in front of a cobblestone generator behind glass, whose
  stone goes to the Annihilation Furnace; a Harvester in the middle of a 5x5 field of ripe crops, water
  under it; an Arc Pylon with an Iron Tier Upgrade in a dark room with tinted glass and a zombie
  spawner. What the last two bring in goes into the base's product chest. The fourth, the Pump, is
  the Refinery's above.
- The stores (`gametest/ShowroomStores`, 2026-12-23), two blocks east of the base, the vault's power off its network and the
  items on one of their own, "Showroom Stores", whose injector the vault feeds: each five wide, a redstone hatch in the floor telling a lamp how full it is. The Flux Vault, every metal's crystal in its
  racks, takes FE off the base's power until it holds 50 million and runs a Crystal Charger; the charged Lead
  Flux Crystals go into the Depot. The Stratum Tank holds water, lava and Thermal
  Brine; a hatch with a Filter for water fills a cauldron. The Depot is fed from a chest, and a hatch
  with a Filter for Iron Nuggets gives the iron blocks out as nuggets into another. Why the vault's pad has a Keep: at
  priority -1 it got nothing in 4,000 ticks, because the plants take all the base makes. The tank takes no
  brine off the tap: that makes well under a millibucket a tick, and the Growth Chamber stood dry beside a
  tank that wanted four buckets of it.
- The other mods' rigs (`gametest/ShowroomMods`, Symo's "can you also put all these test rigs
  into the one world?", 2026-12-13, his picks and my calls in `design/showroom-mods.md`), two
  blocks south of the base on a floor of smooth stone one block up, a sign at every rig:
  Mekanism's cable, Flux, LaserIO and Mekanism's pipe in the north row; Super Factory Manager
  and Create's funnel (a lever that starts ON) running crushers; an AE2 network with two pattern
  providers, one crushing raw iron and one making Infused Alloy in four Metallurgic Infusers,
  two doors each; and pads on other mods' stores in the south row. Its power and stock come off
  the base's network (channels 10 to 14 there) and a second network, "Showroom Mods". Built at
  server start with the rest; its second half (Flux and LaserIO links, the patterns, the faces
  of the infusers and the smelter, the dank in its dock) runs five ticks after its chunks tick,
  which is once the player is in the world (`Showroom.tick`). Not built without every mod it
  stands on (`ShowroomMods.NEEDS`), and then chat says which is missing.

The first player is put on the spawn looking at the base and told where the tap is and what
could not be built. In the gate's run every machine had worked within 1,300 ticks (about a
minute): the steel came at tick 761, the aluminium at 1,001.

## Light

Every chunk the build changed is held loaded (`Showroom.LIGHTING`, a ticket that is never
saved) until the light engine has gone through what the build queued in it, and its first send
waits for that light (`ChunkMap.waitForLightBeforeSending`, what `/place` does). The first
version built after the player landed and let go of the chunks it changed at once; a chunk let
go before its light is worked out is saved with the old light and comes back with it, and the
ground and the tap's room had dark patches, its glowstone dark.

## Commands (permission 2, only in a level the showroom made)

- `/showroom go base`: flying, north of the base, looking at it.
- `/showroom go tap`: onto the tap's plate, looking at its cap.
- `/showroom go plants`: flying, south of the five plants, looking north at them.
- `/showroom go world`: flying, north of the world machines, looking south at them.
- `/showroom go stores`: flying, north of the stores, looking south at them.
- `/showroom go mods`: flying, south of the other mods' rigs, looking north at them.

The places are written to the level's `actualgenerators-showroom.marker` at the build.

## Permission story

Dev only, as the bench world: nothing without the property the Gradle run sets, nothing in
production (`FMLEnvironment.production`), and the `bench` package is not in the released jar
(`checkJarShipsOnlyTheMod`). It builds and deletes without asking anybody, so it deletes only a
level named `ag_showroom` that carries its marker and builds only in the level its client made
in that same launch; a level of that name without the marker is left alone, nothing is opened,
and the title screen says so. In any other world the command refuses.

## Cost

Nothing ticks of its own: the machines and the network cost what they cost in any base. Until
the mods area's second half has run, a look a tick at whether its six or so chunks tick, then
nothing. Once a
launch the flattening (every column of about 55 x 45 cleared down to the floor) and the room,
seconds on the loading screen, logged as `[showroom] built: ...`; the light hold is let go when
the light caught up (`[showroom] the light of N chunks worked out ...`).

## Gates

- `BenchStationTests.theShowroomRunsOnItsOwn` builds the base and the tap, far from every test,
  and passes once every machine of them has been seen working with nothing of ours helping:
  every multiblock formed with every hatch kind and its lamp lit, every pad in reach of the
  network, steel, aluminium, exposed copper and a book in the product chest, the charger
  working, the bank holding power, every generator drawn from (the dynamo excepted), the tap's
  Corium made and its power drawn, new cobblestone where the Block Shifter took some, the
  Harvester's field sown again and its wheat in the product chest, a zombie's experience in the Arc
  Pylon's tank. Seen red with the injector left off the network (nothing
  moved: lamps, products and draws not seen).
- `BenchStationTests.noShowroomStationIsFedByCode`: no station of the three declares `tick`,
  `begin` or `opened`, the bench's upkeep. Seen red with `void tick() {}` added to the base.
- `CompatTests.theShowroomsModsRunOnTheirOwn` (`-Pcompat` only, so not in CI): the base, the tap
  and the mods area, three slots past the plain gate's, every check of all three seen once; then
  the lever pulled by a player's click and dust seen in the chest under the funnel, then four
  iron dust and four Infused Alloy asked for as a terminal asks, both jobs finished and their
  results counted in the AE2 network. Seen red (2026-12-13) with the pads taking a pattern the
  way AE2 hands it to one face at a time (`acceptsPlans` false in `PadCraftingMachine` and
  `WholePush`, slot reservation off, the round robin's last served and busy ignored): "both
  crafting jobs finish: 4 iron dust and 0 Infused Alloy in the network", the dust's one-part
  pattern still went through.

## Five pads on an infuser, and a finish that threw (2026-12-17)

Symo, after sixteen minutes in the showroom: "why do the metallyric infussers have 5 pads on
them in the showroom?" The rig put a pad on all six faces of every infuser because it did not
know which face gives the alloy, and set every pad that took nothing to send results. A pad
goes only where something passes now: copper in, redstone in, alloy out, power through one of
those (three pads with Mekanism's default sides), and the smelter three (cobblestone, stone,
power). The out face is found, not assumed (`ShowroomMods.faceThatOnlyGives`: the face that
shows slots and takes none of what the machine is fed). The AE2 gametest rig
`CompatTests.anAe2JobOfFourAlloys...` keeps a pad on every face on purpose; it is a test of
the door, not a thing a player looks at.

The same session's log said `[showroom] NOT_RUN the mods area could not be finished`: `finish`
filled the barrel slot by slot, five ticks after the build, and by then the cobblestone pad
had sent into the barrel, so "the barrel's slot 7 refused" threw and the drawer fill, the bin
fill and both wakes after it never ran. The gate was green because its proof called `finish`
before any pad had sent. The barrel is filled by total now, and the proof waits until a pad
has sent (`assertThePadsSentFirst`) before it finishes, the order the client runs.

- `ShowroomMods.fault`, the watch "no machine wears a pad with nothing to do": every pad of
  the mods area has a door behind its face for everything it is set to move, and no machine
  wears more pads than it shows slots.
- A rig's second half is proved in the order the client runs it. A proof that calls a step
  earlier than the client does proves a world the client never has.

HAZARD: the client's half has no gate: the deletion and remaking, the flattening, the pocket
search, the room, the shaft and the light hold run only in a client. Its log lines are the check
(`[showroom] NOT_RUN ...` for anything not built). A gametest that runs the build on a level of
the gametest server's would need the ground taken out of the client flow, and the gametest world
is flat.

## The Tesla Array that filled (2026-12-18 to 20)

His report off this world: "the pad extracting from the tesla coil isnt working like is 8.4
MFE/t but is filling up, but when i turn on push its empty instantly". The first answer was
written from the code and named a cap he could not have meant; his reply: "its the fucking
showroom tesla thingy". The rig here is that world, so the answer was one run away. Two causes,
found one after the other:

1. **The receivers' Amount cap** (plain rig, r62): every receiver behind the array took its
   own Amount a send, 20,480 FE for an untiered pad, and the array stood full while its pad
   said 8.4 MFE/t. Gone 2026-12-19 ("only the "Out" caps"); the array then peaked at
   1,138,200 of 22,400,000.
2. **The network-wide back-off** (`-Pcompat` only, where the mods area's slow senders share
   the network): 81 to 117 sends in 300 ticks where 150 were due, the array full again.
   Since 2026-12-20 a sender that moved nothing waits for itself; the array peaks at 272,217.
   `knowledge/logic-pads.md`.

`theShowroomRunsOnItsOwn` reads the array's highest fill while the Surge Bank has room for a
second of what the array makes ("the Tesla Array held at most ... of its 22,400,000") and
fails the moment that is over half the buffer ("the Tesla Array stood at ... the array's pad
does not carry what the array makes"), so either cause coming back is red there, the second
under `-Pcompat` (`CompatTests.theShowroomsModsRunOnTheirOwn`). It was a reading only until
2026-12-20, which is how the array could stand full in a green run.

What it teaches: when he names a place the repo can run, run it before answering; and a fix
seen in the plain rig is not a fix among the pack's mods until `-Pcompat` shows it.
