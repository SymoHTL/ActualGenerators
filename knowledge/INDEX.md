# INDEX — knowledge

One line per entry: a link into this directory and a short hook. Loaded first, entries read on
demand; add your line with your entry. A rule that came out of a story lives in CLAUDE.md with
its gate; the story stays here. Symo's asks and picks per feature are design notes in `design/`,
listed at the bottom. Private agent memory holds none of this (CLAUDE.md, "Process laws").

- [Design before build](design-before-build.md) — the 2026-09-06 round-six blow-up: a design note and a PIL composite of the look or gesture, read pixel by pixel, and a go from Symo before any Java; configure like the chassis; "the multiblock" includes the controller
- [Fewer rounds](fewer-rounds.md) — the 2026-09-09 reflection over three days: what cost Symo a message (calls made alone, bug instances not classes, balance decades, no changelog on "start mc", dropped asks, unchecked sheets, per-frame walks) and the habit for each; the source of "How a round goes"
- [Read the constants first](read-the-constants-first.md) — 2026-09-08 Build-button hunt: two hours in the packet layer and a wrong JEI theory before two clashing button ids were read; grep the ids and the dispatch chain first, never name a cause without evidence
- [Window text rules](window-text-rules.md) — 2026-09-08: readouts overflowed every multiblock window past a layout test that could not see them; text is a menu-owned box, measured in every shipped language at worst-case numbers, and shrinks before it overlaps
- [Vanilla gaps are not a reason](vanilla-gaps-are-not-a-reason.md) — 2026-09-09: a material vanilla lacks is added when the real machine needs it (tungsten, aluminium, nickel, lead, silver, ores); Symo trims the list, not the agent
- [The pads against foreign inventories](pads-and-foreign-inventories.md) — 2026-12-08: six mover defects only another mod's inventory triggers (items destroyed into a nearly full pooled store, 64 a send out of a deep slot, a receiver's Amount per slot, lava behind water never sent) and a seventh in the door (a pusher promised three times what the store takes), the stand-ins that reproduce them, how to add a case
- [The compat run](pack-compat-run.md) — LIVING: `runGameTestServer -Pcompat` among the pack's real jars: what CompatTests covers, how to read the `[compat]` table, what another mod's block needs before a test can talk to it (a player's placement, a profile cache, a connection), an AE2 pattern provider pushing into a pad, the Ender IO capacitor bank that takes the server down on a chunk unload (and why the rig breaks it first), and what the run does NOT cover
- [A pad that comes off](pad-breaking-and-drops.md) — 2026-12-08: breaking a pad's host destroyed its filter and upgrades and a pad lost beside a surviving one dropped nothing; state in `updateShape`, consequences in `onRemove`; a host swapped for another block drops the pad when it had something to move and the new block offers nothing (the two conditions, what it does not see); the water test that was green with the pad made washable, and the nine mutations
- [Spark playtest profiles](spark-playtest-profiles.md) — where the dev client's profiles land, how `tools/sparkreport.py` diffs one playtest against the last, the disconnect trap, and the first two profiles' noise floor

Subsystem maps (moved verbatim out of CLAUDE.md on 2026-09-13; LIVING, kept current with the code):

- [Energy, balance rows and the ladder](energy-and-balance.md) — FE in longs and ints, the FE-capability fraction past two billion, the balance-row meter of EnergyBalanceTests and Symo's ladder of where a new machine lands before it is built
- [Gametests: the gesture, the rig, the shared server](gametest-traps.md) — Gametests drive the player's click (useItemOn through a mock player), build the rig the way a player does, and share one server whose world and config are wiped per run; each trap cost an evening
- [Windows and UI](windows-and-ui.md) — Machine windows: no diagnosis text, the click rules, text in menu-owned boxes measured by assertLinesFit, one button id per window, the JEI bay, the fixed render layers, the side panel, and the UI-is-not-lazy list
- [The machine framework](machine-framework.md) — The chassis every machine shares: sides and auto flags, upgrades and tiers, one operation a tick, slot sizing and spills, bulk auto-transfer, and what shipped wrong on the way
- [Logic Ports](logic-ports.md) — Logic Ports end to end: pads as faces, the injector, channels and kinds, redstone, filters, keep/amount/delay, networks and owners, the overview, labels and snapshots, reach, the overlay, spreads and movers
- [Integrations](integrations.md) — compat/<mod> integrations: soft dependencies only, GuideME as data, JEI, Jade providers and bars
- [Generators and machines](generators-and-machines.md) — Resonance Crusher, Surge Bank, Crystal Charger, Field Projector, Flux Crystals and the Coupler, the item-hosted-menu trap, and the per-generator implementation notes
- [The multiblock framework](multiblocks.md) — Boxes and shape hooks, hatch views, controller windows, the hologram and its caches, revalidation, FORMED, building and rebuilding with permission, the Annihilation Furnace's heat and floor, ghost-block previews
- [The Tesla Array as built](tesla-array-implementation.md) — TeslaShape, sizes and rating, the End bill, cloud seeding, the local storm cell and its renderer; Symo's picks are design/tesla-array.md
- [The Crude Blast Furnace and what it gates](crude-blast-furnace.md) — Everything registered must be craftable and the steel chain that gates the frame, then the Crude Blast Furnace itself: refractory box, no FE, no controller slots, blast_smelting recipes, steel and the Hammer
- [Corium and the Geothermal Fissure Tap](corium-and-geothermal-tap.md) — Corium the fluid, the tap as a plate controller over per-chunk heat pockets, corium collection into fluid output hatches, and tanks as framework
- [Hatches](hatches.md) — Input and output hatches, faces and the side panel, markers, grades that lend or hold, and each hatch's own window
- [Ores](ores.md) — ModOres and worldgen as data, the two-layer ore model, OreTests and the eight mutations, the craftable gate as a reachability walk, the heightmap trap of placing a vein in a gametest, the `src/generated` cache-timestamp trap, and the 2026-12-08 texture round (a piece the game has is the game's piece in our colours)
- [Connected textures](connected-textures.md) — ConnectedCasingModel: the nine-quad face, joins across wall kinds, the controller in the wall, the tap's fin rings, random casing detail tiles

Design notes (`design/`):

- [progression.md](../design/progression.md) — the machines to build and the gates between them; Symo's 2026-09-09 decisions and his answers to the calls
- [materials-research.md](../design/materials-research.md) — what each machine would need in reality, specced down to items and `c:` tags
- [blast-furnace.md](../design/blast-furnace.md) — the Crude Blast Furnace design note; section 9 is Symo's go
- [tesla-array.md](../design/tesla-array.md) — the tower field, the 2026-09-08 rebuild into one coil on a hexagonal deck, the local storm, the four asks after "works now"
- [multiblock-rounds.md](../design/multiblock-rounds.md) — rounds two to six of 2026-09-06 verbatim, the calls made without asking, his verdict on round six
- [hatch-grades-and-resize.md](../design/hatch-grades-and-resize.md) — graded hatches and resizing a standing structure (2026-09-09), the evening report and what it changed
- [hatch-directions-and-windows.md](../design/hatch-directions-and-windows.md) — input/output hatches and the wrench, then model B: hatches hold their own slots and tanks and open their own windows, no redstone mode (built 2026-09-11)
- [ores.md](../design/ores.md) — the ores and Rock Salt: what Symo was shown and said ("2 go however we should have block form of the Ores, rock salt"), where each is found, drops, tags, the look and his five texture messages, the twelve calls made for him
- [release-0.1.md](../design/release-0.1.md) — the 2026-12-08 lock-in: Symo's order for the first release, his five answers, the 26.1.2 finding and his call to finish on 1.21.1 first
- [pad-config.md](../design/pad-config.md) — Logic Port labels, config card flood and clipboard export/import (2026-09-05), his answers to the open questions
