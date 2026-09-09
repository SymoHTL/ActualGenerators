# Actual Generators — NeoForge 1.21.1 mod

Novel energy generators + machines + wireless logistics. Rewrite of archived 1.19.4 Forge mod
(https://github.com/SymoHTL/ActualGeneratorsOLD — reference for old concepts only, never copy code 1:1).

## Commands

- `./gradlew build` — jar into `build/libs`
- `./gradlew runClient` / `runServer` — dev game
- `./gradlew runData` — datagen into `src/generated/resources`
- `./gradlew runGameTestServer` — headless gametests
- Requires JDK 21 toolchain (auto-provisioned via foojay).
- Open work lives in `TODO.md`; Symo's "put on TODO" goes there, in his words, the same turn.
- **Every dev-client session is a spark profile** (`client/SparkAutoProfiler`, dev only, spark
  is `localRuntime`): the render and integrated-server threads are sampled from five seconds
  after the player lands in a world until they leave it (the leaving is held until the file is
  written: spark's chat lines go through a command source that needs the player, and the first
  session lost its file to `disconnect` nulling him first), into `run/config/spark/profile-<date>.
  sparkprofile`. `python tools/sparkreport.py` reads the newest against the one before: per
  thread, self and inclusive share per mod and per method, the change in percentage points
  beside each. That table is where "it hitches" and "is it better now" are answered, before
  the pie (Symo, 2026-09-09: "compare all the values from 1 playtest to the next").

## How a round goes

Three days of transcript (2026-09-06 to 09-09, ~40 substantive messages) were read for what cost
Symo a message. In the order it happened, most first:

- **A call made alone gets sent back whole.** Nine messages reversed something decided without
  asking: the tap as a box (he wanted a plate), "Molten Slag" (three messages to reach Corium), a
  crouch-cycle hatch gesture, sixteen 1x1 posts. The design note goes FIRST and carries every
  call -- shape, gesture, name (three options), the balance decade -- as short options in ONE
  message, then one build. Questions come BEFORE the long build, as plain text at the top of a
  short message: one asked through a tool at the end of a two-hour turn was never seen ("ask
  again i couldnt answer"). Where the mod already has the pattern (the side panel, the chassis,
  an existing window), the answer IS that pattern, not a question ("copy the exact fucking
  configuration panel we already build"). A stated direction covers every sibling: "those
  generators already need to be multiblocks" (09-05) and the tap still shipped as one block.
- **A bug report is a bug CLASS.** Text overflow was reported three times (09-04, 09-05, 09-08)
  before it had a guard: "i thought i told you to build tests for that so it never happens
  again". An in-game bug is fixed with a test that walks EVERY window / menu / machine / block
  for its class first (`assertLinesFit`, `everyMenuButtonHasItsOwnId`,
  `noWindowDrawsTwoThingsInTheSamePlace`, `everythingTheModAddsCanBeCrafted`,
  `everyMachineHasABalanceRow`), and the instance second.
- **Balance lands in the right decade the first time**: the ladder under "Every machine has a
  balance row". Four messages went into numbers he had to correct ("wtf even are those numbers",
  "thats bad, it has to be way faster").
- **Every "start mc" comes with the list of everything unverified in game since his last report**
  -- what to click and what it should look like -- unprompted; the memory file `untested-in-game`
  carries it across sessions. He had to ask ("tell me everythign that has changed since I last
  tested") and should not have to.
- **Every ask in a message gets an answer**, in his order, each done / answered / deferred with a
  reason. A five-part message lost its fourth part once: "you also didnt answer me if the tesla
  array is the last generator".
- **A candidate sheet is checked before it is sent**: tiling asserted in the script (the cable's
  seam, `generate_tesla_textures.check`), every orientation a piece is laid in, wall scale AND
  1x. Two rounds went on a sheet I called mediocre myself and one with a seam he had to point
  out; never send a sheet you would not pick from.
- **Anything per frame or per tick over a structure-sized set carries a cost line in the report**
  (positions x work per frame) and a cache when it is more than a few hundred. The max hologram
  shipped at 57k lookups a frame; "i want it performant" was a round.
- **A feature that acts on the world names its permission story in the note** (claims, spawn
  protection, adventure mode): he asked how the autobuild meets FTB Chunks; it should have been
  in the design note.
- **When a button does nothing, read the constants and the dispatch chain before instrumenting
  anything** (two hours and three client rounds on Build; "A button id belongs to ONE window").
- **"Works" is a word for after the client.** Every build report ends with "untested in game" and
  the click list; every in-game report is answered with the list of what he has not yet seen.

## Hard rules

- **Datagen everything**: models, blockstates, recipes, tags, loot tables, lang via DataProviders.
  Handwritten JSON only where datagen can't reach (textures, custom model geometry).
  Never hand-edit `src/generated/resources`. After adding content: run `runData`.
- **Energy = Forge Energy (FE)** via NeoForge `Capabilities.EnergyStorage`. No custom energy type.
- **Balance numbers in server config**, never hardcoded: FE/t outputs, capacities, transfer rates, machine speeds.
- **Energy amounts are `long`, rates stay `int`**: buffers, stored charge and crystal capacity count
  in longs (late game goes past two billion); FE/t and transfer rates stay ints, since a rate that
  large is not a real balance. The FE capability view clamps to `Integer.MAX_VALUE` as every other
  mod does. Menu sync: a long travels as four 16-bit slices (`huge`/`piece`), an int as a pair.
- **Everything registered must be craftable** — `everythingTheModAddsCanBeCrafted` walks every
  registered item and fails the build if no crafting recipe makes it. Machines are built from one
  `MACHINE_FRAME` plus two flavour ingredients, so a tier is rebalanced in one recipe; upgrades are
  one-row recipes. Ingredients use `c:` tags wherever one exists.
- **Tags over items**: materials (nickel, lead, …) registered under `c:` common tags;
  recipes reference tags so other mods' equivalents work. Worldgen must be datapack-disableable.
- **GameTests required** for machine/energy/logistics logic (energy transfer, routing, machine ticks).
- **Every machine has a balance row** (`EnergyBalanceTests`): its FE/t measured in world, bare and
  with every upgrade it accepts plus the top tier if it takes one, logged behind `[balance]` --
  `grep -o "\[balance\].*" gametest.log | sort` is the whole table, which is where a config
  number gets retuned from. The meter is the same everywhere: pin the buffer at half full, count
  what the machine put in or took out each tick (nothing fills, nothing starves, positive is made
  and negative is spent), top the inputs up and empty the outputs every tick, and hold the ramp at
  the top so a generator reads at its rating. It lands within a tick of the real figure (a 5k FE/t
  charger reads 4,875 over 40 ticks). A new machine adds its own row; one paid in lumps -- the
  dynamo's landings, the injector's per-item toll, a block that only holds power -- logs what it is
  worth per lump instead of a per-tick lie, and the Tesla Array, which a test box cannot stand high
  enough to pay, logs its measured zero and the per-tower figure beside it. The assertions are only
  "still makes" or "still spends": asserting on the numbers would break the build on every
  deliberate balance change, which is the opposite of the point.
  **The ladder (Symo's, 2026-09-07/08) is where a new machine lands BEFORE it is built**, stated
  bare and fitted in its design note: early generators tens to hundreds FE/t bare (hydrostatic
  32, corrosion cell 33, photovore 180, a vanilla spawner 400); mid a few thousand fitted
  (combustor 3,750, photovore 4,120, tap 7,500 at 5x5); late tens of thousands to a few hundred
  thousand (tap 67k at 15x15, a maxed Apotheosis spawner 80k, the furnace 250k on obsidian at
  3x7x3); endgame millions (the array 56k to 3.4M, x20 in a storm; the furnace 16M at 7x15x7 on
  obsidian). Consumers: the crusher fully fitted about 1M FE/t at 27 items a tick, the charger
  5M; Mekanism ultimate's ~43k FE an item is the reference for a processing machine. Buffers
  hold seconds of the work; hatches and a full energy slot are uncapped. The first table
  (corrosion cell 97 fitted, array 0) cost four messages of corrections.
- **Test the gesture, not the method.** `ServerPlayerGameMode.useItemOn` asks the BLOCK first and
  the item second: a block whose `useWithoutItem` opens a window returns `CONSUME` and the item's
  `useOn` never runs, so the only click that reaches an item is a crouch — which is also the
  gesture that means "the other way round". Consequences, all learned the hard way:
  - An item that acts on a block hooks **`onItemUseFirst`**, never `useOn`. `useOn` is unreachable
    on any block of ours, because every one of them opens a window.
  - A gametest that calls `ItemStack.useOn(...)` or a block method directly proves NOTHING about a
    player's click. Drive `player.gameMode.useItemOn(...)` — `LinkPortTests.rightClick` does it,
    and `LinkPortTests.testPlayer` makes a connection-less `ServerPlayer` that survives it
    (`makeMockServerPlayerInLevel` runs the whole join, and Jade's greeting payload kills it). It
    also overrides `openMenu` to set `containerMenu` without a packet, so a click that opens a
    window (the tool's picker, the pad's window) can be followed by `clickMenuButton` calls.
  - This shipped a linking tool that could only ever UNLINK, past 124 green tests.
- **Build the rig the way a player builds it.** A gametest that calls `setBlock` and the manager
  proves the arithmetic and nothing else; `aPlayerCanBuildAWorkingLinkWithNothingButTheItems`
  places the pads by clicking barrels with the port item, puts them on a network through the
  tool's picker and sets the channel up with the pad window's own buttons, and it is the one that
  catches "doesn't work". Two facts it cost an evening to learn: the `platform`
  template's floor lands on helper-relative **y=1**, so a placed rig stands a layer above where the
  `setBlock` tests write; and placing a block against anything with a right-click action (a barrel,
  any machine) is a **crouch**, because the block's own window wins otherwise.
  Gametests all run on ONE server at once, so `LinkNetworkManager` is shared: never assert a
  global count or an empty list, search for your own network by id or a name only your test uses.
  The gametest server has its own game directory (`run/gametest`) and its world is deleted before
  every run (`build.gradle`): the structures are never cleared at the end, so a kept world carried
  every earlier run's networks into the next one and "the network is not there before it is made"
  failed on the second run and never the first. Its server config (`run/gametest/config`) is
  wiped with it: NeoForge keeps a config value once written, so a changed default in
  `ServerConfig` was not what the tests saw until the file went (the tap rated 120 a plate
  after its default became 20). **A test that moves a config value moves it for every test
  running beside it**: the array's balance row once set the altitude heights for the length of
  its reading and the seeding test, running at the same time, found its buffer refilled and
  failed one run in three. Read the number, never set it.
- **No diagnosis text.** The per-guard "why it is not moving" readout (`LinkProblem`) was removed
  at Symo's request ("completely remove the debug log shit"). The window states facts instead —
  network name and size, reach (red "out of reach" on the network line), what the channel carries,
  what the pad does on it — and the held tool shows the network in the world. Do not bring the
  problem list back; make the facts visible where the player is looking.
- **A left click does the thing; a right click is only ever the bigger step, the previous mode
  or leaving**: arrows step 1 / 8 (shift or right) / 64 (ctrl), the redstone button walks back,
  the network line leaves. Nothing else changes meaning with the button, and every number is
  typeable (`AmountExpression`: 400k, 1.5M, 2B, 64*3, (2k+500)/2, 2s; Enter sets, Esc leaves).
  The old "left toggles, right goes exclusive / cycles the role" scheme was "kinda confusing" and
  went with the tab redesign. `LinkPortScreen.mouseClicked` maps clicks; a tooltip's last line
  says what a click does.
- **Tooltips are one line of fact and one line of hint.** No sentences explaining the concept; the
  item tooltip and the README are where prose lives.
- **Run the client and do the thing before calling it done.** Tests that assert against your own
  model of the code agree with it by construction. Nothing is "working" until it has been used in
  a running game — say "untested in game" rather than "works" when that has not happened.
  Symo drives the client. Never script keystrokes or mouse input into it (or anything else on
  this machine): synthetic input goes to whatever window has focus, and once it typed chat
  commands into the Claude Code prompt instead of Minecraft. Ask, then wait for the report.
- **Text is drawn in a BOX, and the box is the menu's** (`MachineMenu.textLines()` ->
  `TextLine(box, component)`, `readoutBox(line)`, `MachineLayout.readoutLine/belowSlots`): a
  `drawString` at a hardcoded x is text no test can see, and every window's readout was running
  onto the tank, the progress arrow and, on two machines, the item slots. The lines live in the
  MENU, not the screen, so a dedicated server can measure them. `MachineScreen` draws a line that
  does not fit at three quarters size and then cuts it short with an ellipsis, which is where a
  translation half again as long lands. The boxes stop at whatever stands to the right --
  tank, gauge, energy bar, the arrow in line 2's row, and any SLOT in that row -- and a window
  with slots down its middle writes under them (`belowSlots`, two lines rather than three).
  `assertLinesFit` measures every line of every window in EVERY language file the mod ships
  (`MachineWindowText`, `TextWidth` -- a table of vanilla's advances, since a server has no font;
  CJK counts as nine pixels), with numbers swapped for the widest a machine could ever show: nine
  digits for a line with one number (FE reaches millions), five for a line with two (a pair is
  always counts), three for one followed by a percent sign. A tank plus a gauge leaves about
  fifteen characters, which is why the strings are as short as they are -- shorten the string,
  never widen the box.
- **A button id belongs to ONE window in the chain** (`MultiblockControllerMenu.
  SUBCLASS_BUTTON_START` 600; the guard is `everyMenuButtonHasItsOwnId`, which reflects over every
  `BUTTON_*` in every menu class the mod ships -- `MenuClasses` walks the package the way
  `MachineWindowText` walks the language files): every button arrives at `clickMenuButton` as one
  number and the most derived override runs first, so two constants with the same value means one
  of them NEVER RUNS and says nothing. `TeslaArrayMenu.BUTTON_SEED` and the controller's
  `BUTTON_BUILD` were both 600, so Build on an array seeded a storm the array could not seed and
  looked broken ("i am pressing build and nothing is happening, no feedback no nothing", Symo
  2026-09-08; the furnace's own gametest was green the whole time, because only the array had the
  clash). A concrete window numbers its own buttons from `SUBCLASS_BUTTON_START`; the chassis
  buttons in `MachineMenu` may be reused deliberately (the coupler's on/off IS the mode button)
  and nothing else may be. Two hours went into the packet layer before the constants were read.
- **A tab in the BAY reserves its strip from JEI** (`ActualGeneratorsJeiPlugin.bay`,
  `IGuiContainerHandler.getGuiExtraAreas` for `MachineScreen` and `LinkPortScreen`): JEI knows
  only the rectangle it can read off `AbstractContainerScreen`, and lays its item list from
  `guiLeft + xSize` rightwards -- exactly where `MachineLayout.BAY_WIDTH` puts the Build tab and
  the pad's export and import tabs (at 1080p and auto GUI scale the window is 176 wide at x=152,
  so the bay is 328..352 and JEI's first column lands on it). Anything drawn outside the window's
  own rectangle declares itself.
- **Every press answers.** A button whose only effect is somewhere else in the world is
  indistinguishable from a broken one: `startBuild` says what it started, what is in the way or
  that there is nothing to do, and a second press stops a running build. The gametest presses the
  MENU BUTTON (`theWindowsBuildButtonLaysTheBox`), never `startBuild`, per "test the gesture".
- **A controller builds itself** (`MultiblockControllerBlockEntity.startBuild/buildTick`, the
  Build tab off the window's right edge, `MachineLayout.BUILD_TAB` in a `BAY_WIDTH` bay like the
  port's export tabs; Symo 2026-09-08: "i dont necessarly want to add an autobuild feature but i
  think its mandatory", 8,306 blocks being what the biggest array asks for). It walks the same
  `requirementAt` the finder does, so it can only ever build something that would form; the
  blocks come out of the PLAYER'S INVENTORY and nothing else is spent (Symo's picks: inventory
  only, free, `blocksPlacedPerTick` 16). What is standing in the way is skipped and counted
  (`buildBlocked`), never broken -- so a box on flat ground wants its footprint dug out first,
  which is the price of not eating somebody's base. The list of positions is worked out ONCE per
  press and never saved (fifty thousand positions is not a per-tick walk); the build holds the
  `ServerPlayer` rather than a UUID, because a gametest's player is in no player list. The list is
  sorted by height and worked from its end, so a box goes up **course by course from the ground**
  the way anybody builds one (Symo's ask, 2026-09-08).
  **Every block asks permission, or it is a griefing tool** (`placeFor`: `level.mayInteract`
  for spawn and the border, `player.mayUseItemAt` for adventure mode, then a `BlockSnapshot`,
  the `setBlock`, and `EventHooks.onBlockPlace` -- restoring the snapshot and counting
  `buildRefused` when it comes back cancelled). A plain `setBlock` fires NO event, so a claim
  mod would never hear it: FTB Chunks cancels `BlockEvent.EntityPlaceEvent` at `HIGHEST`
  (`NeoEventListeners.blockPlace` -> `FTBChunks.blockPlace`, which checks
  `entity instanceof ServerPlayer` against that chunk's team), which is why a build carries the
  REAL player and never a fake one -- a fake player is something a claim's owner has to allow
  separately and most never do. A refused chunk is remembered and skipped whole, so a structure
  clipping a neighbour's claim does not try a thousand times.
  `aBuildAsksPermissionForEveryBlock` cancels the event itself and is the rig.
  **A standing structure is resized from the same tab** (`MultiblockControllerBlockEntity.
  startRebuild`, `BUTTON_REBUILD` 501, `rebuildWanted()`/`standingSize(extent)` synced as
  `DATA_REBUILD`; Symo 2026-09-09: "leave the slider in but add a little confirmation dialog
  ... it then only breaks the blocks the multiblock had"): while something stands the bay tab
  reads Resize and opens a POPOVER in the window (`MultiblockPreviewRow.renderOverlay`, boxes
  `REBUILD_PANEL/LINE/HINT/BUTTON`, `CANCEL_BUTTON`, the eye and steppers on their usual spots
  under it, drawn through the new `MachineScreen.renderOverlay` hook so it sits over the slots;
  it owns the window while up, the label popover's way). Rebuild = the standing structure's OWN
  blocks the new shape does not want where they are come down first, top course first, each
  through `takeDownFor` (`mayInteract` + `CommonHooks.fireBlockBreak` with the real player, a
  refused chunk skipped whole) and into the player's inventory, then the normal build from the
  ground. Never a controller, never anything foreign: `partOf(structure, pos, state)` is what
  the OLD structure was built of (shell, hatch, or what a special spot takes -- the array's
  copper), re-checked as each block comes down. **The window asks for the plan before it asks
  the player** (`BUTTON_REBUILD_PLAN` 502 → `planRebuild`, synced as `DATA_PLAN_DOWN/UP/
  BLOCKED`, sent when the popover opens and after every step): the popover reads "25 down, 97
  up", or in red "17 in the way, clear first", and `startRebuild` REFUSES while anything foreign
  stands in the new footprint (a structure taken apart round a block it cannot form round is a
  structure lost; Symo: "it also didnt inform me about the blocks in the way and just started
  building"). The hologram draws over a standing box too (`Picture.done` keeps a picture that
  started formed until the box has come apart and stood again): amber (`DOWN_*`) on the standing
  structure's own blocks that come down (`Shell.own`, the shell and special spots cached per
  structure, re-read every `CHECK_INTERVAL` like the shape -- the array's is eight thousand),
  red only on what is foreign. The buffer keeps what it held through the unform (see "Hatches
  come in grades"). `aRebuildTakesDownOnlyItsOwnBlocksAndLaysTheRest` and
  `theSlidersKeepTheirSizeWhenTheWindowIsReopened` are the rigs.
- **The layers are fixed and `MachineScreen.render` is FINAL**: background and chrome
  (`renderBg`), slots and labels (vanilla), the side panel, the overlay (`renderOverlay`, where a
  popover goes), tooltips. The overlay is drawn at `OVERLAY_Z` 300: vanilla raises slot items to
  150 and their counts to 200, and every shadowed `drawString` puts its text 0.03 ABOVE the fill
  it sits on, so a popover drawn at z 0 had the efficiency percentage showing through it (Symo,
  2026-09-09: "make sure the layer rendering wont do that ever again"). A window never overrides
  `render`; it draws in `renderBg`/`renderMachineExtras`/`renderOverlay`. The port's label
  popover is lifted the same way.
- **The side panel is a box and the bay tab sits UNDER it** (`MachineLayout.SIDE_PANEL` at
  `WIDTH + 4, 8, 62 x 96`, `BUILD_TAB` at y 108): a hatch's window opens with the panel out, and
  the Resize tab sat behind it. The layout test builds every controller window a second time
  `withHatch` so the panel is in the check, and the JEI handler reserves the panel while it is
  open (`MachineScreen.isSidePanelOpen`).
- **The FE capability reads the FRACTION past two billion** (`MachineEnergyStorage.
  getEnergyStored` scales what is held by `Integer.MAX_VALUE / capacity` once the capacity is
  bigger than an int): a plain clamp read "full" from two billion up whatever the buffer held,
  and ten energy hatches "all say they are full" in Jade. Jade itself gets the LONGS
  (`compat/jade/MachineEnergyView`, an `IServerExtensionProvider` + client provider at priority
  0, before Jade's own at 9999, for `MachineBlockEntity` and energy hatches through their
  controller), so its bar shows the real figures; other mods reading the capability see the
  right fraction of an int.
- **UI is not a place to be lazy.** Cycling buttons (`next()` per click) are the cheapest control
  to write and the worst to use:
  - `Chrome.TEXT`/`MUTED` carry no alpha: fine for `drawString`, invisible with `fill`. OR in
    `0xFF000000` before filling (the field arrows shipped invisible).
  - Nothing with a sign cycles — priority has +/- and goes NEGATIVE.
  - Nothing with more than ~4 states cycles — channels are a palette of sixteen tabs along the top
    of the window (colour, kind glyph, this pad's role marker), never a cycling button.
  - Steppers take modifiers: click ±1, shift or right-click ±8, ctrl ±64 (`Screen.hasShiftDown`,
    `hasControlDown` — key mappings do not update while a screen is open).
  - A window draws its OWN background from the job it does. The machine sheet has an energy meter
    baked in; blitting it under a block with no energy shipped an energy meter on a pad.
  - Everything drawn is a `MachineLayout.Box` in the menu's `chrome(page)` — text lines and
    captions included, not just buttons. The priority readout that overlapped the tab button was
    a `drawString` the test could not see.
  - A window must fit 1080p at auto GUI scale, which is scale 4 = 270 logical pixels tall: keep
    HEIGHT ≤ ~240. The pad window is 236: palette, one channel band, three kind tabs, one row of
    switches and a 2×2 of numbers, and that is all that fits.
  - Every slot says what it is: upgrade and filter slots draw a faded hint sprite, never a bare
    square the player has to guess at.
  - A window is designed from the job it does. Copying the machine window because it is there is
    how a port ended up with machine chrome and no way to say "these but not those".
- **Face-mounted blocks (pads, covers) are per-face, not per-block-space.** One block position
  holds up to six of them, one per direction — a machine has six faces and a player will use them.
  They are waterloggable; water must never wash one off.
- **Multiplayer-safe always**: logic server-side, sync via payloads/`ContainerData`; no client-only state in game logic.
- **Performance is a core pillar** (server TPS + client FPS, without cutting features):
  - Event-driven over polling: no per-tick area/world scans; cache lookups, invalidate on neighbor-change events.
  - Idle machines/networks sleep — gate ticking, wake on events.
  - Logistics has NO ticking cable blocks: wireless port graph, transfers event-driven.
  - Client: baked models + animated textures preferred over BlockEntityRenderers; BER only when unavoidable; visual effects config-reducible.
  - No entity-based automation (fake players, drones) in core machines.
  - The client too: nothing walks a structure per frame. A hologram, an overlay or a storm
    draws from a cache rebuilt on change (`MultiblockPreviewRenderer.Picture`), and the report
    for anything new drawn per frame states positions x work per frame. Whether a pass helped
    is read off the session's spark profile (`tools/sparkreport.py`, the mod's share of the
    render thread before and after), never off a feeling.
- Mod metadata (id, version, deps) edited in `gradle.properties` — `neoforge.mods.toml` is a template, don't put values there.
- License LGPL-3.0-or-later; new files carry no per-file header (repo-level LICENSE suffices).

## Architecture

- Package root `dev.symo.actualgenerators`, MODID `actualgenerators` (constant in `ActualGenerators.java`).
- Registration via `DeferredRegister` in `registry/` (ModBlocks, ModItems, ModCreativeTabs);
  new registry classes follow same pattern: static `register(IEventBus)` called from mod constructor.
- Mappings: Mojang official + Parchment.
- v0.1 target = vertical slice: machine framework + 2–3 early generators + Resonance Crusher +
  basic Logic Ports (items/fluids/energy). Framework lands first — everything builds on it.

## Design constraints (product)

- Generators must be *novel* — no coal-gen/solar clones. Flavors: environment-reactive,
  risk/reward, world-interactive (player-driven rejected). Tiers: early / mid / late / endgame
  (Tesla Array = endgame reactor, harvests ground↔ionosphere gradient). Candidate roster in README.
- **Machine framework — every machine gets the same chassis**:
  - Per-side auto input/output (push+pull, per-face config), redstone modes.
  - **Face mode and auto flag are separate questions**: a face says what is *allowed* through it,
    the per-kind auto push/pull flags (`SideConfig.autoPush/autoPull`, two toggles under the face
    cross) say whether the machine goes looking. Auto-output off must leave the face open for a
    pipe to pull from. Both travel in the config-card snapshot. **Both default OFF** — a placed
    machine moves nothing on its own initiative until told to; its faces still let anything else
    move things through them.
  - Whole config copy/paste between machines via tool.
  - **A full slot of ENERGY upgrades takes the throughput cap off entirely** (`MachineTuning.
    transferRate` returns `Integer.MAX_VALUE` at `maxEnergyUpgrades`, now SIXTEEN; capacity per
    upgrade halved to 0.5 so sixteen reach the buffer eight used to). Symo's ask, 2026-09-07:
    the last upgrade is what a player fits when the FACE is the bottleneck, and no number is ever
    the right answer to that. **Multiblock hatches are never throttled at all**
    (`hatchEnergyRate` = `Integer.MAX_VALUE`, `SidedEnergyWrapper.unthrottled` going through
    `generate`/`consume` rather than the rate-checked pair): the box is the grade, and a rate on
    top of it is a limit the player cannot see and cannot upgrade away.
  - 4 upgrade types: Energy (FE I/O + capacity), Speed (base speed up to ceiling),
    Overclock (scales past ceiling), Stack (batch size — more items per operation).
  - **Tiers are the block's own grade, not upgrades** (`MachineTier` NONE/IRON/GOLD/DIAMOND/
    NETHERITE, `TierUpgradeItem`, one per block in `MachineBlockEntity.tierSlot`): speed × and
    batch × at a FLAT FE per operation — the tier multiplies OUTSIDE the superlinear term
    (`currentEnergyPerTick`), so FE/t rises linearly with it like batch, never like speed.
    Mekanism's installer, Symo's ask. Netherite's "3 slots" is batch ×3: one op a tick, never a
    second line. **The ladder tops out exactly at one operation a tick**: netherite is x12
    speed, so with every speed and overclock upgrade (x9) a machine stands at 108 against a
    hundred-tick recipe and saturates -- Mekanism's ultimate factory does one item a tick per
    slot and ours does one operation a tick at a batch of 27 (Symo's ask, 2026-09-07). Ticks
    are whole, so a tier that does not divide a recipe evenly overpays by up to one tick's FE,
    and the flat-price gametest allows that much and no more. The crusher's base went 120 to
    40 FE/t when the ladder went up, so the top of it still costs about a million FE/t --
    Symo's stated ceiling -- for three times the throughput: 38k FE an item against Mekanism
    ultimate's ~43k. Processing machines only (`acceptsTier()`, Crusher true; generators, Surge Bank,
    Charger, Injector refuse). Crouch-use swaps a higher tier in and hands the old one back; lower
    or equal is refused. Ladder recipe: four of the material round the rung below, iron round a
    Machine Frame. Every number is a config list per tier (`ServerConfig.tierValue`).
    **The buffer and the face rate follow the work** (`applyUpgrades`, `workFactor()` = maxBatch ×
    tier speed, on top of the energy-upgrade factor): a machine drawing a hundred times the FE
    holds the same seconds of it and can still be fed. Symo's ask; generators and storage blocks
    batch one at no tier, so it costs them nothing.
  - Overclock ramps while working, **persists across recipes**; decays ONLY when out of work or power.
  - FE/t scales **superlinearly with speed/overclock** (Mekanism/MI-style) but **linearly with batch**.
    ∴ batching = efficient path, overclock = expensive path; overclock still needed because batching
    requires bulk input. Don't "fix" this asymmetry — it's the intended trade-off.
- **Throughput scales by batch, never by more work per tick** (perf-critical):
  - A machine resolves **at most ONE operation per tick**, always. `ticksForOperation` floors at 1.
  - Past 1 op/tick, extra speed is wasted; only Stack upgrades raise throughput. Surface saturation
    in GUIs (`isSpeedSaturated`) so players don't pay quadratic energy for nothing.
  - NEVER loop N operations in a tick, and NEVER add parallel processing lines (Mekanism-factory
    style): both multiply recipe lookups, capability lookups, slot scans and sync payload.
    One batched op is O(1) regardless of batch size.
  - Batch cap bounds worst-case per-tick cost per machine — keep it capped.
  - **Slots hold `slotOperations` operations' worth (config, default 8), never less than a
    stack** (`MachineItemHandler`, limit = `max(64, slotOperations × maxBatch × per-batch-item
    count)`; the crusher sizes from its loaded recipes, result + 1 for the bonus). Two would cover
    the rate; eight is so a fitted machine visibly holds more than a bare one (Symo: "netherite +
    4 stack upgrades should also make input bigger"). An AE2 pattern provider pushes until insert refuses, so the slot
    limit IS the feed rate, and a 64-slot capped a netherite machine at 64 a tick. Symo's call
    over "3 slots": more slots move the ceiling, a bigger slot removes it. Vanilla's `ItemStack`
    codec refuses count > 99 and `save` throws, so the handler writes the count beside the item
    (the old shape still loads); `extractItem` is uncapped so an operation can take its whole
    lot; counts ≥ 1000 draw short (`Chrome.compactCount`). Never add slots for throughput. **And nothing
    oversized may leave through the world or a player's hand**: every spill goes through
    `MachineBlockEntity.spill` (a stack at a time) and every machine slot is a
    `MachineMenu.MachineSlot`, whose `remove` caps a click at one stack -- an item ENTITY is
    saved through the same codec, so a broken crusher holding 564 iron dust made a world that
    could not be written (found in game, `aBrokenMachineSpillsAnOversizedSlotAsSeveralStacks`).
  - Auto-transfer runs in bulk on an interval, and the interval must never become the real
    throughput cap. Energy: a pass carries `rate * ticksSinceLastPass` (clamped to the interval),
    so the configured FE/t is what a player actually gets, offered in ONE CAPABILITY CALL PER TICK
    COVERED: every `receiveEnergy`/`extractEnergy` call is capped at its owner's per-tick rate,
    so one call for ten ticks' worth moved a tenth of it (a 1k FE/t cell fed a 1k FE/t crusher
    at 100 FE/t, "it only transfers every second"; the Surge Bank's 20k face hid it from the
    test). Link energy sends make one call per tick of Delay for the same reason. Items: bring the pass forward when a
    slot can no longer cover one more batch — output room `< maxBatch()`, or input count
    `< maxBatch()`. A machine batching a stack a tick therefore gets a pass a tick (it has to);
    an unupgraded one keeps to the interval. Item and energy neighbour lookups both go through
    `BlockCapabilityCache`, so a per-tick pass stays cheap.
- Logistics = **Logic Ports**: wireless networks (items/fluids/energy — ALL THREE from v0.1 — and
  a redstone level as a fourth kind),
  flat port pads on machine faces linked via tool. Full config per port: insert/extract, filters,
  channels, priorities, round-robin/nearest-first, redstone modes. No cable/pipe blocks — don't
  port old pipe code. Range upgrades apply PER PORT: tiered range, cross-dim at top tier, plus
  special trade-off upgrades (big power, hard constraint — e.g. infinite in-dim range but only
  one such sender per network).
  - **Wireless pads is settled** — no cable blocks, and not for a lack of considering them.
  - Four requirements, each one a gap in a mod every kitchen-sink pack already ships. They are
    the reason Logic Ports exist at all, so none of them is optional:
    - **Insert and extract configure independently on the SAME face** (Pipez cannot).
    - **Nothing is configured for the player.** No default channel kinds and no roles adopted from
      the face: a fresh network carries nothing until a channel is told what it carries, and a
      pad does nothing until IN or EX is on. Zero-config was built and rejected ("why do you have
      default channels setup"); two clicks in the pad window is the price, and it is the whole
      price — filters, priorities, keep, amount and delay stay optional.
    - **A pad is set up before it is on anything.** Every button in the pad window works on an
      unlinked pad; what a channel carries then lives on the pad (`PortFace.localKind`), the first
      network the pad joins takes those kinds for every channel nobody has given a job, and a pad
      that leaves keeps a copy. Only spread waits for a network. The network line reads red
      ("No network") until there is one — "configure first, join later" confused nobody once it
      said so.
    - **Throughput is never a tick interval.** Rate is what the player is promised: every sender
      has an Amount per send and a Delay between sends, rate = amount / delay, and the network
      sleeps until its next sender is due. Round-robin from v0.1 (EnderIO conduits: 5-tick fluids,
      no round-robin).
    - **"Keep N in target" is a stock port mode** — insert until the destination holds N, then
      stop. That is what makes catalyst loops work (a rune used but not consumed); XNet can do it
      only as an emergent trick, and slowly.
  - **A pad is a FACE, not a block** (`PortFace`): one `LinkPortBlockEntity` carries up to six,
    each with its own network, filters, upgrades and switches, so one block in a gap serves the
    machines on both sides. The network addresses `PortRef(GlobalPos, Direction)`, never a bare
    position. Waterlogged; water never washes a pad off.
  - **Wireless costs FE.** The Energy Injector (`EnergyInjectorBlockEntity`) is linked onto a
    network with the same two clicks as a pad and pays for every pass out of its buffer; a network
    with no injector, or with flat ones, moves NOTHING. It is the ONE block that auto-pulls energy
    by default, and that is not a mistake to tidy up: the network that would carry FE to an
    injector is the network the injector has to pay for first, so a buffer that waited to be
    pushed into could never be filled at all. Prices are config
    (`LINK_FE_PER_ITEM`, `LINK_FE_PER_BUCKET`, `LINK_FE_PERMILLE_OF_ENERGY`), and every budget is
    clamped to what the network can afford before anything moves.
  - **Channels are XNet's, not EnderIO's — widened, then split per kind.** A network has sixteen
    channels (dye colours); each channel carries ANY SET of items, fluids, energy and redstone
    (`ChannelSettings.kinds`, a bitmask, network-wide; Symo: "we should be able to have items,
    fluid and energy on the same channel") and a spread mode PER KIND. A pad's part is one
    `PortChannel` per channel per kind (`PortFace.link(channel, kind)`, sixty-four per pad):
    send, receive, priority, keep, amount, delay, redstone mode and filter are all per kind and
    nothing is shared across kinds ("spread and redstone should also be per type"). The window is
    three levels in three bands: the palette picks a channel (a small glyph per carried kind,
    ▲/▼ for this pad's part, two by two), four TABS pick a kind (chest / drop / bolt / torch,
    glyphs only since four names do not fit at 38 px, the band under the palette names the open
    one; filled in the network colour when carried), and the open tab is that one link: a plain
    ON/OFF "carried" button
    (network-wide), IN, EX, PU, spread, R, the filter slot and the four numbers. A cycling kind
    button and a "right click shows this kind's numbers" scheme were both built and sent back.
    Each link keeps its own send clock; a pass runs every carried kind of every channel.
  - **Redstone is the fourth kind** (`TransferKind.REDSTONE`; machine code walks
    `TransferKind.material()` and never sees it, `SideConfig` stays 3×6). Nothing is moved: a
    channel's level is the max of what its EX pads read off their blocks, and every IN pad puts
    that level into the block it is on (`PortFace.signalOut`, saved; `LinkPortBlock.getSignal/
    getDirectSignal`, lever semantics: strong into the block the pad is on, nothing anywhere
    else). It is FREE — `LinkNetworkManager.runSignals` runs before the injector check and a
    network with no injector still carries a signal — and it is read on EVERY pass, never on the
    link's clock: a button's pulse is ten ticks and a Delay would miss it. A neighbour change
    wakes the network the same tick; while any channel carries redstone `nextDueAt` is clamped
    to the idle interval so a chest filled from above (no comparator update reaches a pad there)
    is still re-read. Three sources on the redstone tab where PU sits (`SignalSource`, RS / CP /
    ST, cycles, right goes back): the signal the block gives off (`level.getSignal(target,
    direction)`), its comparator reading (`getAnalogOutputSignal`), or a stock count of what the
    tab's OWN filter slot lets through (both lists) against the tab's one number, "Full", which
    lives in Keep's slot (`fieldApplies`). RS reads `level.getBestNeighborSignal(hostPos())`,
    the power reaching the PORT BLOCK from any side, not the target's signal alone: Symo's first
    try was a lever beside the pad and it read nothing ("couldnt get the non comparator modes to
    work"). A receiver emits like a lever: strong into its own target (`getDirectSignal`, per
    face) and weak all round the port block (`getSignal` → `signalAround`, the max of the faces).
    **Every port block is muted while any one reads** (`LinkPortBlockEntity.readPower/
    whileMuted`, `muted` is STATIC): a receiving pad strongly powers its block and that block
    reports the signal straight back, so a pad lighting a lamp read "powered" and held up its
    other links; a per-block mute then let a sending pad beside the lamp another pad lit (or
    beside that pad's block) read the lit lamp and hold the channel high forever after one button
    press ("the redstone lamp never turns off"). Pads never see pads; a repeater between them does.
    `aButtonPulseNextToTheLitLampDoesNotLatchTheChannel` is the rig. `onNeighborChange` (the comparator hook, horizontal only) wakes the
    network only for a pad whose link senses contents (`sensesContents`). No PU, no spread, no
    Amount or Delay on the tab; `filterSlot` is three a channel now (`FILTERS_PER_CHANNEL`, a
    save with two a channel is spread out in `onLoad`).
  - **Filters are an ITEM** (`FilterItem`, data component `FilterContents`), edited in its own
    window (`FilterMenu`) like every other mod's filter, then dropped into the pad's filter slot —
    one slot per channel and kind for items, fluids and the redstone tab's stock
    (`PortFace.filterSlot`, forty-eight slots at one spot, only the open tab's shown; energy has
    none). Crafting a set filter with a blank one gives two
    set ones; a set filter alone comes out blank (`FilterCopyRecipe`); a blank carries no component
    so blanks stack.
  - **A filter is ONE LIST, and each entry carries its own three switches** (`FilterContents.entries`,
    `Entry.receive/send/blacklist`): IN and EX for which of the pad's two jobs it counts in (a
    fresh entry is on both) and Allow or Block. Matching (`allowsItem/allowsFluid`): a Block
    entry that matches refuses; otherwise, once a kind has any Allow entries for the direction,
    one of them must match; a kind with none passes. The mode PER DIRECTION (`receiveBlacklist`/
    `sendBlacklist`) was the second shape and is gone: an old save's per-direction mode becomes
    the entry's own, and an entry on both directions whose modes disagreed is split in two
    (`FilterContents.load`, `VERSION` 3; the two-grid save before that, 32 slots with the first
    sixteen receiving, loads by position, and the bare list before that too). The window
    (`FilterMenu`/`FilterScreen`) is Symo's fourth shape ("in the top row i should see 1 button,
    when i click that i have 2 options: ItemStack or Tag"): the list page has ONE button, Add,
    which becomes Item-or-fluid and Tag (`ADD_BUTTON`, `ADD_ITEM_BUTTON`, `ADD_TAG_BUTTON`); an
    entry's page opens IN THE SAME WINDOW (`Page.ITEM`/`Page.TAG`, `itemEntryChrome()`/
    `tagEntryChrome()`, one slot `ENTRY_SLOT`, name, Match/Ignore NBT, IN, EX, Allow/Block, the
    data box or the tag rows, Back and Remove). Never a second screen: `FilterEntryScreen` was
    built and thrown out. Rows: `rowIcon/rowLabel/rowMarks/rowRemove`, buttons `entryButton(index,
    which)` with the ABSOLUTE index (the scroll offset is the screen's), `MAX_ENTRIES` 64. The
    entry slot is drawn by the client and is not a menu slot: a click reads `menu.getCarried()`
    (left the item, right the fluid inside it) and sends `SetFilterPayload`; JEI drops through
    `FilterGhostHandler` onto the Add button, a row's picture or the entry slot
    (`FilterScreen.acceptPicture`). An entry is an item OR a fluid; the channel's kind decides
    which entries the pad reads. Never "an entry speaks for both kinds".
  - **NBT is per entry, Pipez's way** (`Entry.matchComponents`, the Match/Ignore button on the
    item page): off by default, the item is the item; on, a stack must carry every component the
    entry was set with and may carry more (`Entry.carries`). The item page shows the components
    as saved AND EDITABLE, in a vanilla `MultiLineEditBox` over `ENTRY_DATA` (`DataComponentPatch.
    CODEC` → `NbtUtils.prettyPrint` SNBT; `FilterScreen.applyData` parses it back with `TagParser`
    + the codec, rebuilds the picture from a plain item or fluid with the patch on, runs
    `ItemStack.validateComponents`, and a non-empty patch switches Match on; the status text under
    the box says Applied or why not), WITHOUT another window ("WITHOUT opening another screen the
    NBT data of the itemstack/fluid gets displayed"; Symo: "the nbt data of the item should be
    editable in the filter selector"). The editor is refreshed from the server's entry only while
    it has no focus (`containerTick`, `dataShown`), and while it has focus every key is its own.
    The movers ask the sender's filter with `receiving=false` and each receiver's with `true`.
    The row's label says "· NBT" when it matches.
  - **An entry has a KIND** (`Entry.kind`: EXACT or TAG in the window; MOD, DAMAGED and ENCHANTED
    still load and match from older saves but are no longer offered, Symo's spec being "ItemStack
    or Tag"): a TAG entry treats the item or fluid as a picture and matches `stack.is(TagKey)`;
    the NBT flag is dropped and refused while it is a group. The key is one
    `Optional<ResourceLocation>` (the tag, or for MOD the namespace with an empty path), so a tag
    check is an interned `TagKey.create` lookup and no parse. The tag page has a box to TYPE a
    tag by name (`ENTRY_TAG_BOX`, an `EditBox`, Enter → `FilterScreen.applyTag`, '#' optional,
    red when it does not parse) and lists every tag the pictured item has under it
    (`FilterScreen.tagsOf`, six rows, wheel to scroll) with the chosen row framed. A typed tag
    needs no item: `Entry.ofTag(id)` pictures it with the first item under the tag, or with
    nothing, and a PICTURELESS TAG ENTRY IS NOT EMPTY (`Entry.isEmpty()` is false for
    `TAG` with a key; `matches(ItemStack)` skips the empty-picture guard for TAG; `Chrome.
    drawEntry` draws a '#'). **A tag entry's picture cycles** through the tag's members, one a
    second (`Chrome.drawTagMember`, `BuiltInRegistries.ITEM/FLUID.getTag` on the client, drawn
    only, never saved or sent; Symo: "cycle through the items that have the tag we are matching
    for? client side only in the UI's"). Setting a picture on the tag page keeps a tag already chosen, else
    takes the picture's first tag (`withFirstTag`). Symo: "there should also be the option to
    just put in a string as the matching tag not only grab them of an item".
  - **Keep works both ways**: a receiving pad stops filling its block at N, a sending pad leaves N
    behind (`surplusCount`). Same number, same button; it is XNet's insert-count/extract-count.
  - **Amount and Delay are the speed knobs; Batch is gone** (`PortChannel.amount/delay`; Symo:
    "batch and Amt doesnt make any sense, we should only keep amount and the new Delay value").
    Amount is what ONE send carries, sending or receiving (a receiver's Amount caps its intake);
    Delay is the ticks between this pad's sends. Both store 0 for "follow the tier": Amount 0 reads
    as the pad's `amountCeiling(kind)` (config base per kind × tier multiplier), Delay 0 as its
    `delayFloor()` (tier list), and nudging back to the limit stores 0 again so a tier fitted later
    is felt at once. Auto values draw MUTED. Energy has no keep, only amount and delay.
    Counts step by the kind's unit (`unitFor`: an item, a bucket, 1000 FE) up to `ceilingFor`.
    A typed value goes through `SetPadNumberPayload` to `LinkPortMenu.setNumber`, which clamps
    exactly as the arrows do (`setKeep/setAmount/setPriority/setDelay`).
  - **The four numbers are quiet text, not boxed steppers** (`fieldCaption/fieldValue/fieldUp/
    fieldDown`, a 2×2 grid under the switches: Keep, Amt / Prio, Delay): a muted caption, the
    value, two small arrows. A click on the value or caption opens it for typing (an `EditBox`
    over both, Enter sets, Esc leaves, red when it does not parse; `keyPressed` swallows every
    key while it is open or the inventory key closes the window); arrows step 1 / 8 (shift or
    right) / 64 (ctrl). Four boxed steppers in a row shouted louder than the things that matter
    ("still way too prominent").
  - Defaults that are settled: spread NEAREST_FIRST per channel per kind (it is what "send it over there"
    means), priority 0, keep 0, amount and delay at the tier's limit.
  - How it is actually built, and what not to undo:
    - **A pad is a door for whatever the block behind it pushes** (`PortPassthrough`, the port
      block's item, fluid and energy capabilities per face, `PortFace.pushItems/pushFluid/
      pushEnergy`): a push goes out at once on every channel where the link's PU switch is on
      (`PortChannel.pushEnabled`, its own switch beside IN and EX: EX is the timed pull, and a
      hopper behind a pad would be pulled from as well as pushing, Symo's point), to
      the receivers a send would reach (`LinkNetworkManager.receiversFor`), and the remainder
      goes back to the pusher in the same call. Free and unmetered (no FE, no Amount, no Delay,
      no keep-behind: the pusher's limits are the limits); filters, priority, spread, redstone
      and the receivers' keep still apply. The pattern-provider case, Symo's ask. It reports
      itself empty with no capacity and takes nothing out, and it must never grow a buffer. A
      push that lands on another port is refused there (`PortFace.pushing`), or two ports facing
      each other would recurse. **A simulated push takes no round-robin turn**
      (`receiversFor(..., simulate)`, `PortChannel.peekRoundRobinCursor`): NeoForge's hopper
      simulates before it moves, and a cursor that advanced for both put every hopper item on
      the same receiver ("round robin doesn't work for PU").
    - **Nothing about the network is computed twice while nothing changes.** A network keeps
      its loaded pads and injectors (`Network.loaded`, `loadedInjectors`), its senders per
      channel and kind (`Network.senders`) and, on every sending link, that link's sorted
      receivers (`PortChannel.receivers`, the links registered in `Network.cachers`); round
      robin reads through a `Rotated` view, never a copy. All of it is dropped
      by `Network.changed()` (join, leave, chunk load via `refresh`, unload via `unloaded` from
      `setRemoved`) or `Network.touch()` (`padChanged`: a switch, number, filter, upgrade or
      the block's redstone power). A NEIGHBOUR change only `wake`s, never touches: a redstone
      clock next to a pad would otherwise re-sort three hundred receivers every tick. A pass is
      then its senders' sends and nothing else, and a send asks receivers for a handler as it
      reaches them, never all of them up front (`LinkTransfer`, no sink list). Sorting keys
      are computed once per pad (`Ranked`), not once per comparison; item inserts start at
      the receiving link's `slotHint`, the slot that took the last item, so a chest with thirty
      full slots is not scanned from the top for every item. `threeHundredPadsAndFiftyPushers
      StayCheap` logs cold and warm numbers and guards them. What is left is per INSERT, about
      1.2 µs, and most of that is vanilla: every `setChanged` on a barrel walks its six
      neighbours for a comparator. A send costs its inserts, so even split over hundreds of
      receivers with a share of one item is the worst case (50 senders × 32 barrels ≈ 2 ms
      warm); the same pass nearest-first, the default, is 0.1 ms, a pushed item 1 µs. The
      simulate-then-move shape stays: two calls fewer per item is not worth losing items on a
      source that refuses a put-back.
    - **Ports never tick; the NETWORK ticks** (`LinkNetworkManager`, one `ServerTickEvent.Post`
      for the whole server). A network with under two loaded ports does nothing. A pass runs the
      senders whose Delay is up (`PortChannel.dueAt/sentAt`; an attempt restarts the clock whether
      anything moved or not) and the network sleeps until the soonest `nextSendAt`; a pass that
      moved nothing backs off to `LINK_IDLE_INTERVAL_TICKS` until an event wakes it. Never add a
      ticker to `LinkPortBlockEntity`, and never bring a pass interval back: the senders' clocks
      ARE the schedule.
    - **A network is a named, coloured thing a player makes.** The Linking Tool (`LinkingToolItem`,
      `onItemUseFirst`) on an UNLINKED pad or injector opens `NetworkPickerMenu`: type a name and
      Create, or pick one from the list. On a linked one it opens the block's own window, whose
      network line (pad: `NETWORK_BUTTON`; injector: `EnergyInjectorMenu.NETWORK_BUTTON`) picks
      (left) or leaves (right). The picker also has a row of sixteen dye cells that paint the
      current network (`LinkNetworkManager.setColour`, default `defaultColour(id)` from the hash);
      pads and injectors carry copies (`networkColour`) that the manager `broadcast`s, and every
      colour drawn — palette line, overlay, picker rows, injector line — comes from those copies,
      never from hashing the id client-side. `LinkNetworkManager.create/join/leave/summaries`; a
      network with nothing left on it is KEPT, setup and all, until its owner deletes it from the
      picker's cross cell (`LinkNetworkManager.delete`, `BUTTON_DELETE_BASE`, refused while
      anything is on it; Symo: "a network gets deleted when there are no ports left this should
      not be happening"). Nothing forgets a network on its own. No pad ever joins a network on its own.
    - **A network is its maker's** (`Network.owner/shared/members`, Flux Networks' model, Symo's
      ask): private by default, so only the owner and the players they invite see it in the
      picker (`summaries(player)`), put a block on it or open the window of a pad or injector on
      it (`canAccess`; `LinkNetworkManager.admits(player, id)` is the gate in `LinkPortBlock`,
      `EnergyInjectorBlock` and `LinkingToolItem` and tells the player on the action bar, the
      menus refuse every click and close through `stillValid`, the picker refuses a pick). An
      unlinked block is anyone's. Breaking is never refused, that is a claim mod's job: Symo's
      call ("breaking should be allowed tho").
      The owner alone paints it, flips Public/Private, invites, removes or hands it over
      (`isOwner`, `setShared`, `invite`, `removeMember`, `transfer`); operators (permission 2)
      count as owner everywhere, Flux's super admin, so a departed owner leaves nothing stuck.
      Pads and injectors remember who placed them (`PortFace.placer`, `setPlacedBy`), and one
      placed by someone the network no longer admits comes off it: loaded ones at once (`evict`
      after remove, transfer, claim, going private), the rest when their chunk loads
      (`refresh`); a pad nobody placed stays. An invite by name finds an online player or one
      the profile cache knows. The picker's list is a snapshot; an owner action sends a fresh one
      down (`PickerSnapshotPayload`, `NetworkPickerMenu.update/version`), NEVER reopens the
      window: a reopen closes the old one first and the client grabs the mouse in between, so
      the cursor jumped to the middle of the screen on every click. A network with no owner
      (from before there were owners, or made by a test) is everyone's, to use and to run, until
      someone clicks Claim (`claim`).
    - **The overview is read-only and rides the opening packet** (`NetworkOverview`, built by
      `LinkNetworkManager.overview(id)`; `NetworkOverviewMenu`/`NetworkOverviewScreen`): the eye
      at the end of every picker row (`NetworkPickerMenu.rowView`, `BUTTON_VIEW_BASE`) opens it
      for anyone the network admits, joining nothing; Back reopens the picker with the same
      pos/face/returnToBlock. Every pad on the record, loaded or not (an unloaded one is a
      position and a face and nothing else), its reach as a dot, its switched-on links as a kind
      letter and arrows in the channel colour; injectors with their FE; channels that carry
      something with spread per kind and sender/receiver counts of the loaded pads. One scrolling
      list of fifteen lines, built once in `init`. Symo: "a network overview would also be
      nice". A pad's label is on its line (`NetworkOverview.Pad.label`, seven fields so a
      hand-written stream codec). **Clicking a pad or injector line flashes the block** red
      through walls for 7.5 s (`LinkOverlayRenderer.highlight(GlobalPos)`, `HIGHLIGHTS`, a
      quarter-second flash, drawn tool in hand or not: the renderer's early return is on "no
      tool AND nothing to flash"). Symo: "if i click on an injector or Port that it gets
      highlighted for like 7.5 seconds flashing red (through walls)". **The row answers the
      click**: a clickable row lights on hover, the click makes the button sound, and while the
      block flashes the row wears a red frame and dot blinking in step (`LinkOverlayRenderer.
      isHighlighted/flashOn`) with "Flashing in the world now" in its tooltip. Symo: "should
      provide some feedback that the player clicked and the block is highlighted".
    - **Labels: same label, same network, same settings** (`PortFace.label`, `LinkNetworkManager.
      relabel/publish/labels`, `Network.labels: Map<String, CompoundTag>` saved under `Labels`).
      Super Factory Manager's idea, Symo's ask. The label box stands where the title was
      (`LinkPortMenu.LABEL_BOX`, the screen drops `renderLabels`' title): an `EditBox` with the
      network's labels listed under it as you type (`labelRow(i)`, prefix match over
      `menu.labels()`; the list rides the opener: `writeOpener(buffer, port, facing)` writes it,
      the client ctor reads it). Picking or typing a label the network KNOWS asks which way
      (`LABEL_CAPTION` names it, `LABEL_PULL_BUTTON` "Take its settings" / `LABEL_PUSH_BUTTON`
      "Push mine to it" → `SetPadLabelPayload.push`); an unknown label takes this pad's settings;
      empty takes the label off. **The list is a POPOVER that owns the window while it is up**
      (`LinkPortScreen.drawLabelList`, `popoverPanel`): its own `Chrome.panel` over the palette,
      the hovered row lit in ACCENT with a SELECTED_EDGE frame, no tooltip from anything under
      it (`render` returns after drawing it), and a click anywhere but a row, an answer or the
      box closes it and reaches NOTHING underneath (`mouseClicked` returns true); Tab takes the
      first suggestion. Symo: "needs a background and good hover stuff which blocks interaction
      with the stuff behind". Every by-hand change on a labelled pad publishes (`LinkPortMenu.afterChange`
      after switches, nudges, `setNumber`, `importText`, and the `FilterSlot`/`UpgradeSlot`
      `setChanged` overrides): the pad's `PadSnapshot` becomes the label's and every other LOADED
      pad wearing it takes it (`applyTo(peer, source, false)`); a joining or chunk-loading pad
      adopts the label's stored snapshot (`adoptLabel` in `join` and `refresh`, skipped when it
      already matches). Filters and upgrades come OUT OF THE PLAYER'S INVENTORY (`takeBlankFilter`,
      `take`), never minted: what could not be given is counted (`PadSnapshot.Applied`, synced as
      `DATA_MISSING_FILTERS/UPGRADES`) and the label box shows a red banner until clicked
      (Symo: "otherwise show a banner in the title bar that X Ports dont have filters ... this
      should also apply to all upgrades").
    - **One snapshot for the label, the card and the clipboard** (`PadSnapshot`, a `CompoundTag`:
      Label, Network, KindMasks, Channels as `PortChannel.save()`, Filters as encoded
      `FilterContents` per slot, Upgrades as saved stacks per slot). `applyTo` resets every link
      (`PortChannel.reset`, quiet), loads, then `sanitize`s (every number clamped as the arrows
      clamp; off the clipboard any number is anyone's), rewrites filters and upgrades, sets the
      label, joins the network when asked and allowed, and `changed()`s once. The config card
      holds it as `ModDataComponents.PAD_CONFIG` (crouch-use on a pad copies, `onItemUseFirst`,
      admits-gated); a plain use with one on the card asks on the client (`PadApplyScreen`, vanilla
      widgets) and `ApplyPadConfigPayload` → `ConfigCardItem.applyPad` does this pad, or a BFS over
      the six neighbours of port blocks that have a pad on the SAME FACE (Symo: "only the same
      face direction is good"), cap 256, refused networks counted; use at nothing (`use`,
      `getPlayerPOVHitResult` MISS) blanks the card (Symo: "clearable when clicked in the air").
      Export/Import are a BAY off the window's right edge, Mekanism's way (`EXPORT_TAB`/
      `IMPORT_TAB`, `BAY_WIDTH` 24, in `chrome()`, the layout test's width is `WIDTH + BAY_WIDTH`):
      Export is `BUTTON_EXPORT` → `ClipboardPayload` → `ClientHooks.setClipboard`; Import reads
      the client clipboard → `ImportPadConfigPayload` → `LinkPortMenu.importText` (SNBT via
      `TagParser`, not JSON: a JSON round trip loses byte arrays and typed lists; text that is
      not a pad is refused whole). Gametests: `aLabelIsOneSetOfSettingsForEveryPadWearingIt`,
      `theCardCopiesAPadAndFloodsTheSameFaceAcrossTouchingPortBlocks`,
      `theClipboardTextIsThePadAndComesBackClamped`. Two test traps: the hotbar's slot 0 IS the
      main hand (an inventory `setItem(0, …)` replaced the card being tested), and the gametest
      box is barriers on every side within reach, so "clicked in the air" needs
      `BLOCK_INTERACTION_RANGE` shortened.
    - **Reach is measured from the network's CENTRE**: the mean of its pads' block centres in its
      home dimension (the one with most pads), recomputed on every join and leave
      (`computeCenter`); every pad carries a copy (`PortFace.networkCenter`) and a pad is in reach
      when `withinReach(pad, centre, range)`. A pad in another dimension needs the top range tier.
      Range upgrades and the unbound card stay per pad.
    - **A held tool shows the network in the world** (`LinkOverlayRenderer`,
      `RenderLevelStageEvent.AFTER_TRANSLUCENT_BLOCKS`, see-through line render type in
      `ModRenderTypes`): a box round every loaded pad AND injector through walls, its network
      name, the centre and a line from it to each pad (injectors get a box and a name, never a
      line: they are not part of the reach), and for every distinct `range()` among the pads
      seen a globe of lines round the centre (six meridians, five parallels, `sphere`) with a
      reach label at the top: the sphere a pad has to stand inside (Symo: "we also need to render
      the maxrange of the Ports"). **The globe is always depth-tested** (`RenderType.lines()`,
      ended before the depth test goes off; its text through `SOLID_TEXT`, a buffer source of its
      own, because the shared one is ended with the test off): three circles through walls "make
      me real dizzy since they are on my screen at all times". What is drawn is four switches in
      the CLIENT config (`ClientConfig.OVERLAY_PADS/LINES/REACH/THROUGH_WALLS`, saved on flip),
      opened by crouch-using the tool (`LinkingToolItem.use` and `onItemUseFirst`, client side
      only via `ClientHooks`, vanilla widgets in `LinkOverlayOptionsScreen`). Pads and injectors register themselves client-side on
      load (`LinkPortBlockEntity.clientPorts`, `EnergyInjectorBlockEntity.clientInjectors`);
      never scan chunks for them. **Through walls needs `RenderSystem.disableDepthTest()` by
      hand** round the batches: NeoForge fires that stage inside the section-layer pass before the
      layer clears its state, so the depth test is still on, and `RenderStateShard.NO_DEPTH_TEST`
      is a shard that does nothing in setup. A see-through render type alone drew nothing behind
      a wall, and it took a client run to see it.
    - A port holds no inventory, tank or buffer — it reads and writes the target through that
      block's own sided capability via `BlockCapabilityCache`, so a machine's face rules still
      apply and a pad never routes around them.
    - **Four spreads** (`Distribution`, per channel per kind, a cycling button of four, which is
      the cap): nearest-first (default), round robin (each send whole to the next in line),
      random (whole to one it rolled) and even split (a share to every receiver, the only one
      that costs an insert per receiver). The roll and the step happen on the REAL push, a
      simulated one only peeks (`takeRandomCursor`/`peekRoundRobinCursor`). Even split keeps
      ordinal 0: it was the first mode and old worlds saved it. Symo's naming: "round robin" is
      what every other mod means by it, "even split" is what ours used to call that.
    - **Even split shares what is on offer, not the budget.** A pass with room for 160 items and
      a chest holding 64 must not hand all 64 to the first receiver; the share comes from
      `min(budget, available)`. Same in all three movers.
    - Every mover simulates, moves, then puts back whatever the destination refused, and fluid
      drains **by `FluidStack`** rather than by amount so a multi-fluid tank cannot hand back the
      wrong one.
    - Filter slots are ghosts: `mayPlace`/`mayPickup` false plus a `clicked()` override that
      copies the carried stack. Never let a vanilla move path touch them.
- Standalone playable, no hard deps. AE2 = recommended companion (crafting intentionally expensive), not required.
- Progression gating: hybrid — tiers gate by material cost only (rushable), EXCEPT endgame
  (Tesla Array) which requires one End-tier milestone ingredient.
- Materials: lean + need-driven — nickel, lead, silver + machine-made alloys; register a material
  only when a concrete recipe needs it. Never add speculative ores.
- Player tools: the **Linking Tool** (linking only — the wrench and pickup modes were removed as
  "useless as fuck", and a mode switch went with them) + separate cheap early-game config card for
  machine AND pad config copy/paste (one component at a time, `MACHINE_CONFIG` or `PAD_CONFIG`;
  use at nothing blanks it). Breaking a machine spills everything it held, always
  (`MachineBlock.onRemove`); a pickaxe that ate a player's upgrades would be a bug.
- Textures = **two-stage pipeline**: Claude writes scripted 16x PNG *mockups* (shared palette,
  single light direction, correct dimensions) so code/datagen never block on art; Symo redraws
  finals by hand in Aseprite (+ Blockbench for 3D/tiling preview). Mockups are placeholders —
  never treat them as shippable. Shared palette file lives in `art/palette.gpl`.
  No AI-diffusion image generation (mushy, off-grid, anti-aliased — wrong for 16x).
  - **Never copy another mod's textures.** Credit is not a licence: art is separately copyrighted
    and most packs' favourite mods reserve it even when the code is MIT/LGPL. Even where a licence
    does allow it, two items that look identical in one pack is a player-facing bug.
  - Shapes small enough to see at once are written as a pixel map (`Canvas.paint`, digits index the
    ramp) rather than derived from rules — a heap of powder has no formula, and procedural grain
    scatter turns into a visible lattice at 16x.
- CI: GitHub Actions (`.github/workflows/build.yml`) runs build + gametests on every push/PR;
  repo is public → Actions free/unlimited.
- Integrations live in `compat/<mod>/`, `compileOnly` + `localRuntime` in `build.gradle`, versions in
  `gradle.properties`. Never a hard dependency: those classes are loaded by the other mod's own
  plugin scan, so an absent mod means an unloaded class. JEI and Jade are in; EMI planned.
  - GuideME is `localRuntime` only, never compiled against: the guide is data
    (`assets/actualgenerators/guideme_guides/guide.json`, pages under
    `guides/actualgenerators/guide/*.md`), and the guide book's recipe is datagen'd by id lookup
    (`ModRecipeProvider.guide`) behind `ModLoadedCondition("guideme")`. Every feature gets a page;
    a number in a window with no page explaining it is a gap (Symo: "make a detailed guide on
    everything").
  - Jade: expose the capability and let Jade's universal providers do the work — the FE bar is free
    because machines expose `Capabilities.EnergyStorage`. Only write a provider for what Jade cannot
    know (progress, the Crusher's calibration state).
  - A readout Jade and a menu both want lives on the block entity, not in the menu
    (`MachineBlockEntity.progressFraction()`); a tooltip must not re-derive what an arrow already knows.
  - Jade shows the same bars the window does: the ramp on EVERY machine (generators included —
    overclock or warm-up, same bar, different label) and the work bar where there is work. Draw them
    with `IElementHelper.progress(...)`, not as text lines, and never re-derive a number client-side
    that the server already computed.
- Machine concepts stay novel too: Resonance Crusher (frequency-tuned ore processing, tune 1×/ore,
  rides config card), Surge Bank (burst multiblock storage, idle leak) vs Crystal Charger
  (FE⇄Flux Crystal items; craftable-ingredient energy), Field Projector (holographic work zones, no machine rows).
  - Flux Crystals = ONE item exposing standard FE ITEM capability (fixed capacity) → any mod's
    battery slot/charger works with them; never a proprietary cell. Capability active only at
    stack size 1 (battery-item convention); full & empty states have identical components so each
    stacks. Recipes consume full crystal, return empty via crafting remainder (milk-bucket style).
    Crystal Charger = charge/discharge + accepts partials to normalize them.
    AE2 works natively: export bus feeds it furnace-style, processing pattern empty→full =
    autocraftable energy. NO AE2 integration code.
    Crystals OPTIONAL always — energy transport = Logic Ports; crystals never required as medium.
    Charger works ONE crystal at a time and outputs each as it finishes, so a stack trickles
    out rather than landing in a lump; ENERGY upgrades only — a lossless transfer has no speed
    to buy, only throughput, and a batch upgrade would only delay the output. Mode button
    (`hasModeButton`) flips charge/discharge; consume-first like every other machine — the crystal
    leaves the input slot before an FE moves, and its charge is written back exactly, so breaking
    the block mid-charge can neither mint energy nor lose it.
  - Flux Coupler item: right click opens its own menu (input / working / output crystal slots +
    energy upgrade slot + on/off button); charges all FE items in player inventory (any mod's, via
    item capability). NO internal buffer — it draws straight out of the crystal in the working
    slot, one crystal at a time, and retires each spent one to the output slot where empties stack.
    The working slot is a readout: no insert, no extract; the coupler feeds it from the input.
    Base FE/t comes from the CRYSTAL (`FluxCrystalItem.transferRate(stack)`), not from the coupler
    — so a higher-tier crystal is faster everywhere and nothing that draws on one needs to learn
    about tiers. Energy upgrades scale that; the upgrade slot holds up to `maxUpgrades(ENERGY)`.
    Throttled tick; nothing is spent unless something is asking. Loose crystals and other *active*
    couplers are never charge targets.
  - **Item-hosted menus must NOT put `SlotItemHandler` over a component-backed handler.** Vanilla
    `moveItemStackTo` edits the stack a slot hands out IN PLACE; a `ComponentItemHandler` hands out
    copies, so shift-clicking silently destroys the items (it ate 47 crystals once). Pattern that
    works: `SimpleContainer` holding live stacks, write straight back to the component on every
    change, reload from the component in `broadcastChanges()` so the item's own ticking is not
    clobbered. `ItemContainerContents` drops trailing empty slots, so ALWAYS guard reads with
    `slot < contents.getSlots()`.
- **Multiblocks are boxes, and the box is the grade** (`machine/multiblock/`, Symo: "structure
  size replaces tiers", "like Modern Industrialization ... like Extreme Reactors, ports for
  energy, I/O, redstone", "i want really good multiblocks"). A hollow cuboid of `machine_casing`
  (`MultiblockCasingBlock`, no BE, never ticks, `PushReaction.BLOCK`) with ONE
  `MultiblockControllerBlock` in the front wall facing out, every edge between `minSize(extent)`
  and `maxSize(extent)` PER EXTENT (`Extent` WIDTH/HEIGHT/DEPTH; the furnace is 3..7 wide and
  deep and 7..15 tall, Symo's "3x3x7 minimum where 7 is the height"), not necessarily a cube.
  `MultiblockControllerBlockEntity` finds it by walking the row and column through itself and
  the depth from a wall corner (`locate`, overridable), then checks the whole bounding box once
  (`find`) against `requirementAt(min, max, pos)`: SHELL (machine casing / hatch / the
  controller), SPECIAL (`specialCasing()`), INTERIOR (`interiorAccepts(pos, state, floor)`, air
  by default) or FREE (not part of the structure). **The shape is the controller's**: `bounds(w,
  h, d)` says where a structure of a size stands on it, and the finder, `markShell`, the
  hologram (`MultiblockPreviewRenderer`, teal for SPECIAL), `previewLabel`, `sizeStep` (the
  tap's plate steps by two) and the guide scenes (`ModGuideStructureProvider`, SNBT into
  `guides/.../structures/`, `<GameScene><ImportStructure/>` in the pages) all draw from those
  hooks. The tap is a PLATE (Symo: "like 5x5 then 3x3 ontop, the controller has to be in the
  top 3x3 on a face, and below the top 3x3, instead of machine casing there is some other
  special casing"): `GEOTHERMAL_CASING` (a second `MultiblockCasingBlock`) 5..15 on a side and
  odd, a 3×3 machine-casing cap centred on top, the controller in the middle of a cap side
  facing out; height fixed at 2. `onStructureValidated` runs on EVERY validation, so a box that
  did not change still gets its floor re-read. Interior volume
  is the batch (`AnnihilationFurnaceBlockEntity.maxBatch`), so `workFactor()` scales the buffer
  and hatch rate for free; controllers refuse every upgrade and the tier. The controller's own
  faces move nothing (`SideConfig` all DISABLED, `MachineMenu.hasSideConfig()` false hides the
  panel): **hatches are the only doors**. `HatchBlock` (one class, `HatchKind`
  ITEM/ENERGY/REDSTONE/FLUID, one BE type `HATCH`) hands out PROXIES
  (`HatchBlockEntity.ItemProxy/EnergyProxy/FluidProxy`, backed by the controller's
  `hatchItems()/hatchEnergy()/hatchFluids()`, the last null by default) that look the controller
  up on every call, so nothing is ever invalidated and a controller in an unloaded chunk answers
  empty instead of swallowing items. **Controller windows share `MultiblockControllerMenu`**
  (no side config, `extraChrome()` = `MachineLayout.MULTIBLOCK_ROW`, `structure()/formed()/
  minSize/maxSize`) and the client-only `MultiblockPreviewRow` (the eye and three steppers,
  boxes `MachineLayout.PREVIEW_BUTTON/stepper(extent)`), held by composition because the tap's
  screen is a `GeneratorScreen`; a window that shows something else in the row once the box
  stands overrides `extraChrome()` for the formed case (the tap swaps the row for the ramp bar,
  which shares its pixels). The preview renderer asks the controller (`interiorAccepts`, public,
  and `floorTakesFluid()`, furnace only) rather than guessing: a fluid where a box wants air
  draws red, and the orange floor slab is drawn only where a floor fluid is wanted. Test rigs
  build through `gametest/MultiblockRigs` (`buildBox`, `controllerPos`), one convention for
  every controller. **A click on an item or energy hatch opens the CONTROLLER's window**
  (Mekanism's way, never a duplicate window; `MachineMenu.stillValid` allows
  `4 + controller.reach()` for a controller so a far hatch does not close it at once); a
  redstone hatch has a window of its own (`RedstoneHatchMenu`/`RedstoneHatchScreen`, six rows,
  one `HatchSignal`: CONTROL feeds the controller's `readPower()`; FORMED / WORKING / ENERGY /
  ITEMS / EFFICIENCY REPORT the controller as 0..15 through `HatchBlock.getSignal`, refreshed
  by `refreshSignals()` after every `serverTick`, `emit` notifying neighbours only on change).
  **A hatch never feeds its own box**: `signalAround` skips `HatchBlock` neighbours, or a
  reporting hatch beside the controller (or beside a CONTROL hatch) would latch it, the redstone
  lamp lesson again. `MultiblockControllerBlock.neighborChanged` reads `readPower()`, not the
  chassis' own. **"Loaded enough to look" is the STRUCTURE's box, not a square of `reach()`**
  (`areaLoaded(level, min, max)`, its four horizontal corners; checked on the box `locate` found
  and, for a standing structure, on its own): the array's reach is thirty-seven, and asking
  whether chunks two over were loaded before looking at a nine-block hexagon under its feet made
  every array gametest flaky. A `locate` that walks far (`TeslaArrayBlockEntity.floorStands`)
  guards its reads with `level.isLoaded` rather than dragging chunks in. **The hologram is worked out when it
  changes, never per frame** (`MultiblockPreviewRenderer.Picture`; Symo, 2026-09-08: "i have 30
  fps when the preview for max size is rendered ... yes you could jusst turn of the preview but i
  want it performant so you will have to make it performant"). The biggest array is eight thousand
  ghost blocks inside a box of fifty-seven thousand positions, and drawing that many block models
  sixty times a second is what cost the frames. Three caches, in the order they matter: the SHAPE
  (which positions the structure cares about and what it wants at each) is walked once per
  controller and size, so the air around a hexagonal deck -- most of that box -- is never looked
  at again; the world under it is re-read every `CHECK_INTERVAL` 10 ticks over those positions
  alone (~8k lookups, under a millisecond); and the ghosts are baked ONCE into a `VertexBuffer`
  (`bake`, the render type's own `format()` so the shader matches, positions relative to the box
  corner, drawn with `type.setupRenderState()` + `RenderSystem.getShader()`) and drawn in ONE
  call, rebuilt only when the set of missing blocks changes. Two things it shipped wrong and Symo
  saw in game: the event's `PoseStack` is a FRESH IDENTITY one, the camera lives in
  `event.getModelViewMatrix()`, and a `VertexBuffer` drawn against the pose rode the camera
  (`drawWithShader` wants what vanilla's `renderSectionLayer` passes: the model-view matrix
  translated by corner minus camera); and a clock started at `Long.MIN_VALUE` wraps when
  subtracted from game time, so "due now" read as "checked a moment ago" and nothing was ever
  read -- a sentinel is set to `now - CHECK_INTERVAL`, never to the edge of the type. A block placed shows up within half a
  second, which is what a chunk rebuild costs anyway. The green hatch frames are the one thing
  still drawn a box at a time: a standing structure's shell is cached per structure (`shellOf`,
  `Shell`) and `DRAW_RANGE` is 16 -- a hatch goes where the player can reach, and four thousand
  line boxes do not. Every buffer is closed when its preview goes (`forget`), or the GPU keeps
  them. **The read keeps a verdict per block state** (`Picture.seen/verdict`, `ownSeen/ownDown`):
  the geometry behind "is this right" and "does this come down" runs only where the block at a
  spot is another state, never eight thousand times a read; the red and amber boxes are baked
  like the ghosts (`bakeMarks`, `drawMarks`, rebuilt when the set changes); the hatch frames come
  from a list worked out when the camera is in another block (`Near`) over `DRAW_RANGE` 8,
  where a hatch is actually placed from (sixteen drew eight hundred boxes a frame on the deck).
  The storm slab is baked the same way (`TeslaStormRenderer.Slab`, re-baked every
  `SLAB_REBAKE` 5 ticks for the drift; per frame one draw call). Every renderer pushes a
  profiler section (`actualgenerators_multiblock_preview`, `_storm`, `_link_overlay`), so
  Shift+F3's pie under gameRenderer > level says what each costs; Symo's "fps hitches" report
  (2026-09-09) is what these are for.
  **A look walks the SHAPE, not the box** (`MultiblockControllerBlockEntity.Shape`, `shapeOf`:
  the non-FREE positions of the located box and their requirement, packed, kept until the box
  is another one; `find` and `markShell` iterate it): a standing array is looked at again for
  every hatch swapped into it, and walking the fifty-seven-thousand-position box for its eight
  thousand blocks was seven times the work on the server thread.
  `aLookAtAStandingArrayWalksItsShapeNotItsBox` logs the look and the walk behind `[perf]`.
  **Never polled**: `revalidate` is a flag checked in `serverTick`; set by
  `onLoad`, `shellChanged` (casing/hatch/controller placed or broken within reach, via the
  static per-level `LOADED` map, cleared on `LevelEvent.Unload`), `besideShellChanged`
  (unformed: a shell block's neighbour turned to air; formed: anything INSIDE the box changed,
  `Structure.isInside`, which is how a poured floor is re-read; a redstone clock on a casing
  matches neither and costs nothing) and `ChunkEvent.Load` for a chunk the box reaches into
  (`MultiblockEvents`). `validate` keeps its state while a chunk in reach is unloaded.
  **`FORMED` is on every shell block** (`MultiblockCasingBlock.FORMED`, the same property on
  hatches and the controller; `markShell` on attach and detach with
  `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE`, so no neighbour storm and the hatch BEs stay): formed
  casings and hatches wear `*_formed` textures (`ModBlockStateProvider.shell`), Symo's "actual
  multiblock texture that gets used when the multiblock is formed". **The preview's switch is
  client-only, its SIZE is the controller's** (`previewSize/setPreviewSize`, saved, synced as
  `MultiblockControllerMenu.DATA_PREVIEW`, stepped by `previewButton` ids from
  `BUTTON_PREVIEW_START`, set to the structure that forms so an unformed one previews what
  stood; Symo: "the preview values dont stick when i turn the preview on off or form / unform
  the multiblock"; `MultiblockPreview`, `MultiblockPreviewRenderer` on `AFTER_TRANSLUCENT_BLOCKS`,
  which takes the LINES buffer after the filled tiles: the shared `BufferSource` ends one render
  type's buffer when another is asked for, and a lines buffer taken first crashed the client with
  "Not building!"):
  the eye button and three W/H/D steppers in the controller's window
  (`AnnihilationFurnaceMenu.PREVIEW_BUTTON/stepper`, listed in `extraChrome()` so the layout
  test sees them) draw the box the controller would accept from where it stands, controller in
  the BOTTOM row of the front wall with the wall centred on it (`corner = at - right x
  width/2`): blue tiles where casing goes, orange slabs where the floor wants a fluid, red where
  something is in the way. Nothing reaches the server; the gametest rigs (`buildBox`,
  `controllerPos`) use the same convention, so a player who builds what the hologram shows
  builds what the tests build. Annihilation Furnace: FE per item = hardness x
  `energyPerHardness`, clamped to `minEnergyPerBlock`/`maxEnergyPerBlock`; only `BlockItem`s,
  hardness < 0 and the `annihilation_refused` block tag (shulker boxes) refused; consume-first,
  the lot's FE paid out evenly over `ticksPerOperation` (`payOut`, the last tick clears the
  remainder), a full buffer stalls rather than loses. **It runs on heat and pays by
  efficiency** (Symo: "the furnace should have an efficiency rating, which is based on the
  heating liquid used inside like our new fluid, and how many items are in the furnace"): the
  floor (y = min + 1) takes a heating fluid, `heatOf(FluidState)` = the
  `annihilation_heat/strong` fluid tag (Corium, `heatStrongPermille` 1000) or
  `annihilation_heat/weak` (lava, 400); `heatPermille` is the SOURCES on the floor averaged over
  `floorArea()` (flowing counts for forming, never for heat); `loadPermille(held)` is 1000 up to
  one batch held and falls in a straight line to `loadFloorPermille` (250) with the slots
  stuffed (`INPUT_SLOTS x inputSlotLimit()`); `efficiencyPermille()` = heat x load / 1000 and
  scales what a lot PAYS (`pending = total x efficiency / 1000`, read in `commit()` before the
  extraction), never its duration -- a one-line switch if Symo wants the other. Zero heat:
  `commit()` refuses and nothing is consumed. **The floor is poured through the controller**
  (`AnnihilationFurnaceBlock.useItemOn`, formed only: a heating fluid in hand goes on to the
  first empty floor block through `FluidUtil.tryEmptyContainerAndStow` on the private `Floor`
  handler, an empty container takes the first source back; whole buckets only, `setBlock` with
  `UPDATE_ALL` so the casing's `besideShellChanged` re-reads the heat). Corium placed on the floor
  stays; it does not cool. Rigs: 3x7x3 is batch 5 over one floor block, 5x7x5 is 45 over nine.
- **The Tesla Array is the third shape: one huge coil on a hexagonal deck** (`generator/
  TeslaShape` + `TeslaArrayBlock*`, Symo 2026-09-08: "1 big tesla coil in the middle, gets wider
  and higher ... it should only have 1 size slider and that is just size/scale ... and then there
  will also be added like 6 around it in a hexagon", the sixteen 1x1 posts of the first shape
  being "weird"). **`TeslaShape` is the whole geometry and everything else asks it**: the mockup
  (`art/mockups/generate_tesla_shapes.py`), the finder, the hologram, the guide scene
  (`ModGuideStructureProvider.array`) and the test rig (`MultiblockRigs.buildArray`) all draw from
  one function, so a player who builds what the hologram shows builds what the tests build.
  One slider, five stops (`sliders()` = WIDTH alone, `sliderMin`/`sliderMax` 1..5 -- a range of
  its own, because `minSize`/`maxSize` stay in BLOCKS for `reach()`), each its own width so a
  formed array reads its size back off its floor (`sizeAcross`). The floor is a flat-top hexagon
  of `POLYMER_DECKING` (SHELL, hence `shellCasing()`; Symo: "the whole bottom layer should be that
  ... electrically insulated ... currently uncraftable", so it is exempt in `CraftingTests` and
  **the array cannot be built in survival until there is a plastic to press it from**). On it
  stand RODS: square-cut towers with their corners cut off (`rodCells`, x^2+z^2 <= (side/2-0.2)^2;
  Symo: "the coils themself need to have like their corners cut to more assemble a circular rod"),
  `TESLA_COIL` round the outside and copper up the middle (`isShell` per cell; Symo: "only the
  outside should be the coil blocks, inside it should be like copper blocks"), ringed with
  `CAPACITANCE_CAGE` at the top. The core takes `ModTags.Blocks.TESLA_CORE`, all eight copper
  blocks weathered and waxed, through the new `specialAccepts(min, max, pos, state)` hook -- an
  array that went green with age and came apart would be a bug. The middle rod stands on a plinth
  two blocks wider and a third as tall, laid first and overwritten, and **its winding counts as
  the rod's** so the per-rod sky check covers it. Size 1 is that rod alone; from size 2 six
  satellites at the hexagon's corners, two thirds the height.
  Rating = coil with sky x `energyPerCoil` (1,000) x weather, so only the WINDING is
  paid for and a wider rod earns its circumference: 56k / 512k / 960k / 2.56M / 3.4M FE/t at the
  five sizes, x20 in a storm. **Height buys nothing** (`altitudeFactor` and its two config values
  are gone, Symo 2026-09-08: "we should remove the height efficiency thingy"): a rating that was
  mostly altitude meant the array was only worth building on a mountain or up a pillar of
  scaffolding, and neither is a design. Weather is rain 2x / storm 20x -- a storm is what the array is for and seeding is
  how it gets one -- and a rod with anything not replaceable over it counts for nothing, all of
  it (`skyClear` walks from the rod's top to the MOTION_BLOCKING heightmap, one lookup per rod,
  seven at the most, re-read on GAME TIME rather than ticks of work: an idle array backs off to
  the idle interval and the sky still moves). No upgrades, no tier; `maxBatch()` = coils, so
  buffer and hatch rate follow the size. Blocks: 120 / 1,024 / 2,004 / 5,720 / 8,306, of which
  5..215 are cages -- **the End-tier bill is therefore on the CONTROLLER** (one nether star and
  one bottle of dragon's breath, once), never per cage, and coils and cages are bulk recipes.
  **Cloud seeding is the endgame lever** (Symo: "it's like cloudseeding ... needs a huge amount of
  water ... big cooldown so the player doesnt damage the climate", plus "activate permanently when
  its ready or with a redstone signal"): a water tank (fluid hatch IN only), `stormSeedWater` 64
  buckets and `stormSeedEnergy` 10M FE out of the buffer -- which must stay under the buffer of the
  smallest array allowed to seed (`stormSeedSize` 2, so 512 coils x `capacityPerCoil` 25k) or
  nothing can ever fire -- then a `stormSeedCooldownTicks` 48k hold-off. `SeedMode` OFF / WHEN_READY /
  WITH_SIGNAL (a rising edge of `isPowered()`) beside the bolt button.
  **The seeded storm is the array's OWN CELL, never the world's weather** (Symo: "99% of players
  dont want to have a storm that often ... make the storm local to the field + like 2 chunks"):
  `stormUntil` on the controller, saved and on the update tag, `stormRadius()` = field +
  `stormRadiusChunks` 2, `stormTicks` 24k against the 48k cooldown so a seeded field is at x20
  half the time. `weatherFactor()` takes the cell OR a natural world storm. Everything seen of it
  is `client/TeslaStormRenderer` (`AFTER_WEATHER`, after vanilla's own cloud layer and rain --
  the slab writes no depth (`COLOR_WRITE`), so drawn any earlier the world's clouds paint straight
  over a cell a hundred blocks below them, which Symo saw; `ModRenderTypes.CLOUD`, one batch):
  a tiled cloud slab with a soft rim and a walled edge, rain streaks round the camera while it
  stands inside, and bolts onto the cages. **Vanilla's `LightningBolt` is not usable for a local
  storm**: its thunder plays at volume 10000 and the entity is tracked ~256 blocks, so the whole
  server would hear and see it -- the bolts are drawn and sounded here instead, rolled from game
  time and the array's position (`boltAge`/`boltSeed`/`hash`), so they cost no state and no
  packet. A bolt is a bright core
  (`BOLT_WIDTH` 0.55) under a halo three times as wide, ten segments wandering `BOLT_WANDER` 3.2
  off the line, and `BOLT_FORKS` 3 branches out and down that fade -- Symo's "make the fake
  lightning bigger"; the first take was a twelve-centimetre scratch. Three `ClientConfig` switches (`STORM_CLOUD/RAIN/BOLTS`).
  **`Level.isThundering()` is the INTERPOLATED thunder level and climbs over ~100 ticks**, so the
  guard, `weatherFactor()` and the tests all read `level.getLevelData().isThundering()`, the
  world's own flag: a seeding pays on the tick the storm lands, not a hundred ticks later.
  Gametests need `@GameTest(skyAccess = true)`, or the gametest box's barrier ceiling roofs every
  tower; the two seeding paths live in ONE test because the weather is global and tests run at once.
  The End-tier gate is per CAGE (a nether star and a bottle of dragon's breath each, Symo's call),
  so the bill scales with the field; a coil is an echo shard for eight.
- **Corium and the Geothermal Fissure Tap** (`ModFluids`, `generator/GeothermalTapBlockEntity`,
  `HeatPockets`; Symo: "a new fluid that is like super hot which the player can get as a
  byproduct from the geothermal generator in small amounts"). Corium is a `BaseFlowingFluid` in
  `minecraft:lava` (burns, glows, lava's rules everywhere) that never makes new sources
  (`canConvertToSource(false)`), with a `LiquidBlock` (`CORIUM`, skipped by the pickaxe tag
  loop, particle-only model) and a plain `BucketItem` (NeoForge gives every exact `BucketItem`
  the fluid item capability itself; the bucket model is `neoforge:item/bucket` through
  `DynamicFluidContainerModelBuilder`). The bucket is exempt in `everythingTheModAddsCanBeMade`:
  the tap makes it, and a recipe would be a recipe for the furnace's fuel. Registration order is
  FLUID before BLOCK, so `new LiquidBlock(ModFluids.CORIUM.get(), props)` inside the block
  supplier is safe; `ModFluids.register` runs first in the mod ctor. **The tap is a multiblock
  controller** (Symo: "the geothermal thingy should be a multiblock", then "like a flat
  multiblock, like 5x5 then 3x3 ontop"; `GeothermalTapBlock extends MultiblockControllerBlock`,
  plate 5..`GEOTHERMAL_MAX_SIZE` on a side, odd, height 2): a passive generator (warm-up ramp,
  no upgrades, no tier) rated `energyPerTick` x `plates()` (plate area) x `depthFactor(y,
  minBuildHeight)` (full within `fullDepth` of the floor, nothing at `reach`, y = the PLATE
  `structure().min().getY()`, so a plate on bedrock earns the rating), nothing at all unformed;
  `maxBatch()` = plates so the buffer, hatch rate and tank follow the plate through
  `workFactor()`. Hatches go in the cap. Paid out of the pockets of EVERY chunk the plate lies
  in (`tappedChunks`, up to four, cached per structure; `drawShared` takes an even share from
  each and then the shortfall from whichever has it, so a dry chunk costs only its share; the
  gauge sums them; Symo: "when the fissure is placed in like 4 chunks (cross intersection) it
  should be able to tap all 4 chunks"): `HeatPockets` is one `SavedData` per level, a
  pocket rolled once per chunk from the seed (`pocketChancePercent`, `pocketMinEnergy..
  pocketMaxEnergy`), drawn by `draw`, regrown lazily from the elapsed ticks at
  `pocketRegenPerTick` -- nothing ticks, a chunk nobody taps costs nothing, and a chunk with no
  pocket makes NOTHING (relocate). The **Thermal Probe** (`ThermalProbeItem`, `use()`, action
  bar) reads a chunk's pocket before anything is built; Symo: "an item where the player can
  read the geothermal heat of a junk before". Every FE made adds to a fee and every
  `energyPerCoriumMillibucket` of it is a millibucket in the tap's `FluidTank` (capacity
  `tankCapacity` PER PLATE BLOCK; the tank overrides `fill` to `setCapacity` first,
  because `FluidTank.fill` reads the FIELD and an overridden `getCapacity()` alone shipped a
  tank that took one millibucket and never another, Symo's "it make 1mb and then never more";
  the window's tank draws from the SYNCED amount, `GeothermalTapMenu.tankFluid`, never the
  client BE's copy, which is refreshed on chunk load and hardly ever after and "reports wrong
  values"); corium is dear, `energyPerCoriumMillibucket` 100k (Symo: "make it like 100 000 FE
  per mb", a big plate makes it too easy);
  a full tank stops collecting; energy hatches hand out `SidedEnergyWrapper(energy, OUTPUT)`,
  fluid hatches the tank OUTPUT-only. **Tanks are framework**: `MachineBlockEntity.fluidTank()`
  (null for the many without one) is gated per face by `fluidsForSide(side)` through
  `SidedFluidHandler` and exposed as `Capabilities.FluidHandler.BLOCK` for every machine type;
  `MachineBlock.useItemOn` lets a bucket fill or empty the tank BEFORE the window opens and
  falls through to the window when nothing moved; a menu says `hasTank()`, `tankCapacity()`
  and `tankFluid()` (the tap builds the stack from the synced amount, never from the client's
  stale BE copy) and `MachineScreen.renderTank` draws it at `MachineLayout.TANK_FILL` beside
  the gauge with the fluid's own sprite (`Chrome.drawFluidColumn`), tooltip and all. **A
  container on the cursor clicked on the tank fills or empties it** (Symo: "the UI need to be
  able to fill any container, also just clicking the UI bar with a bucket or container should
  fill it"): `MachineMenu.BUTTON_TANK` -> `moveFluidThroughCursor`, `FluidUtil.
  tryFillContainerAndStow` then `tryEmptyContainerAndStow` with a `PlayerMainInvWrapper` so a
  stack of buckets fills one into the inventory; the carried stack is replaced by the server's
  answer. A gametest that closes a window with something on the cursor must `setCarried(EMPTY)`
  first: `removed()` hands the cursor back through the connection the mock player lacks.
  `MachineMenu.extraChrome()` is where a window lists the boxes it draws beyond the shared
  chrome; the layout test adds it and `tank()`. Gametests: `GeothermalTapTests` set the chunk's
  pocket outright (`HeatPockets.set`), build boxes through `MultiblockRigs` and use a far-off
  `ChunkPos` for the pocket arithmetic, since every test shares the one server; the bucket test
  loads two and a half buckets into the tank through `saveWithoutMetadata`/`loadWithComponents`
  rather than waiting an hour of warm-up.
- **Design before build.** Anything with a look or a gesture gets, BEFORE any Java: a short
  design note (controls, what each click does, which mod it mirrors — Symo cites Thermal,
  Mekanism, MI, XNet) and a PIL composite from the real textures (a wall, a plate from above, a
  hatch with its markers; `art/mockups/candidates/` holds them), and a go from Symo. Read the
  image. A new configurable thing is configured like the chassis: per side, the side panel's
  cross, mode plus auto flags — never a hidden gesture, never one global switch for a thing
  with sides. "The multiblock" means every block of it, controller included; exclusions are
  asked up front, never listed under "skipped" after. Ambiguities go in one batched message of
  short options, then one build. Round six (2026-09-06) was sent back twice for skipping all of
  this: a crouch-click cycle ("awful wtf are you thinking"), gold frames ("confusing ass hell"),
  a hatch with no sides ("I CANT CONFIGURE IT FOR A SPECIFIC SIDE"), a coil over every top, a
  plus per casing, no controller ("DO I HAVE TO TELL YOU EVERYTING????"). The composite has to
  show every way a piece is laid (all four corners of a ring, both ends of a wall) and be READ,
  not glanced at: the fin corners lined up on one corner of four and Symo saw it, the render did
  not. What worked: a candidate sheet at wall scale (`casing_all.png`, ten looks) and a marker
  sheet got picks in one message, and round six's fourth take was accepted in game. A
  STRUCTURE's design is an isometric voxel render at EVERY size it can be built
  (`art/mockups/generate_tesla_shapes.py`): the first array's plans and elevations read fine and
  the built field of sixteen posts "looks weird" in game; the isometric sheet of four designs got
  a pick in one message. Names of player-facing things are his: three options in the note
  ("Molten Slag" cost three messages to become Corium).
- **A hatch is a machine face and is set up in the machine's own side panel** (`HatchBlock.
  FACING` set on placement like a machine's, `HatchBlockEntity.sides` a `SideConfig`, every face
  BOTH when placed, auto flags OFF; Symo: "copy the exact fucking configuration panel we already
  build for non multiblock structures", "the faces will be the faces of how the player placed
  the fucking block"). A plain click on an item, energy or fluid hatch opens the CONTROLLER's
  window told which hatch it came from (`HatchBlock.useWithoutItem` wraps the controller's
  `MenuProvider`, writes both positions; `MultiblockControllerMenu.withHatch/hatch()/readHatch`,
  eight synced values) and the side panel is the hatch's: `hasSideConfig`, `sidePanelOpenAtStart`
  (open at once), `supportsKind` (the hatch's kind only), `sideMode`, `autoEnabled`, `sideBlocked`
  overridden, the SAME `BUTTON_SIDES_START`/`BUTTON_AUTO_START` buttons routed to
  `cycleSide`/`toggleAuto`. Faces whose neighbour is part of the structure are BLOCKED
  (`blockedMask`, `MachineMenu.sideBlocked`): dark in the panel, unclickable, nothing moves
  through them. **BOTH is drawn split** (`MachineScreen.fillMode`: input blue upper right,
  output orange lower left, no green anywhere; Symo: "no green, both should be split (like a
  triangle toast)"), on every machine's panel too. **Every hatch face wears a marker** for its
  mode (`hatch_marker_input/output/both`, cutout decals from `ConnectedCasingModel` reading the
  hatch's synced faces through `MARKERS` model data; the hatch BE syncs with the update tag and
  redraws its chunk on the client): Thermal Expansion's way, Symo's ask. Two earlier takes are
  dead and stay dead: a crouch-click cycling open/pull/push, and a one-face panel with a global
  IN/OUT. The proxies are PER FACE and gate by that face's mode live (`items(side)` null for a
  DISABLED face, `invalidateCapabilities` on a face change), and the CONTROLLER's transfer pass
  runs every hatch's `autoTransfer` through the chassis hook `MachineBlockEntity.
  autoIoBeyondFaces`: pull through input faces, push through output faces, never through a
  blocked one; one pass, one schedule, no hatch ever ticks. The movers are static in
  `machine/Movers` (items as the chassis always did them, energy one capped call per tick
  covered, fluids whole through `FluidUtil.tryFluidTransfer`); the energy budget is
  `hatchEnergyRate(push)`, the chassis rate. Jade shows the face you look at
  (`HatchStatusProvider`). **A held hatch swaps into a wall on a CROUCH-click** (`HatchBlockItem.onItemUseFirst`
  on a casing or a hatch of another kind, Symo 2026-09-08: a plain click places it against the
  casing like any other block, and taking the clicked block's place is the other way round: the old block comes back to the player; Symo: "when i
  have a hatch in my hand there should be a green outline where i could place it, even if there
  is already another multiblock block there"). Gametests: `AutoIoTests`.
  **Hatches come in grades** (`HatchBlock.tier()`, `ModBlocks.HATCHES` by kind and `MachineTier`,
  the plain hatch under `NONE`, twelve graded blocks registered in a loop, textures cut by
  `art/mockups/generate_hatch_tiers.py` from the plain ones; Symo 2026-09-09: "like mekanism /
  modular machinery ... for item and fluid hatches too"). A grade LENDS, it never holds: the
  controller adds up what its hatches lend on every validation (`sumHatchBonuses` in `attach`,
  since a hatch swapped for a better one is the same structure and the walk finds nothing
  changed) and the buffer, `inputSlotLimit()` and the tanks add it (`ServerConfig.
  hatchEnergyCapacity/hatchItemCapacity/hatchFluidCapacity`, per-tier lists, the plain hatch 0).
  **A buffer is never clamped when its capacity shrinks** (`MachineEnergyStorage.setLimits` and
  `load` keep what is held; only receiving stops, and `room()` is what every intake reads, so
  an overfull buffer has none rather than a negative one): a structure coming apart for a
  rebuild, or losing the hatch that lent it most of its buffer, would otherwise lose billions on
  the spot. Energy upgrades pulled out of a plain machine keep theirs too
  (`shrinkingCapacityKeepsTheEnergyAndTakesNoMore`; it used to spill the excess).
  There are no separate input and output hatches: a face's mode already says which way it
  goes, and one hatch can be both on different faces, which Modular Machinery's pair cannot.
  Gametests: `HatchTierTests`.
- **Formed shell blocks are one connected surface** (`ConnectedCasingModel`, loader
  `actualgenerators:connected_casing`, datagen `ModBlockStateProvider.casing(block, name,
  panel)` for casings AND hatches, a hatch joining with `machine_casing_panel`; Symo: "the
  textures on a formed multiblock should be connected", "the hatches should also be included"):
  a face is nine flat quads, the CENTRE always the block's own `_formed` texture (a hatch keeps
  its door), the rim along an edge with no formed shell block past it its own too, the `_panel`
  plate where one stands (`getModelData` reads the six neighbours' `FORMED` when the chunk is
  built, `JOINED` model property, no block state and no BE). A block with nothing formed round
  it draws exactly its `_formed` texture. Two structures touching merge visually; accepted.
  **A block that stands in more than one kind of wall names the surfaces it `joins`**
  (`ConnectedCasingModel` `joins` + `panel_<name>` textures, four bits of `JOINED` per direction;
  `MultiblockCasingBlock.surface()` is what a formed neighbour presents, `"polymer_decking"` for
  the deck, null for the casing's plate): a hatch let into the array's deck is rimmed with
  decking, one in a casing box with casing plate, and the array's controller wears the deck
  (`controller(..., "polymer_decking", 4)`) rather than casing. Symo, 2026-09-09: "always make
  sure every hatch and the multiblock controller have full connectable textures with their
  machines". The cage is a `column` with a top of its own (a bolted plate; the side's rails on a
  top "makes no sense").
  **The controller joins the wall** (`ModBlockStateProvider.controller`: one connected model
  per facing with `"front": <facing>` and a `front` texture; the model is laid in world
  directions and takes no blockstate rotation, so the loose model keeps `rotationY` and the
  formed ones are four). **The tap's plate is rings of fins** (Symo: "connected radially ...
  like a copper spule", then "just use the current side texture but make that like in a ring
  shape every 2 blocks ... starting from outside to inside"): `GeothermalCasingBlock` carries
  `CoilPiece.COIL` (plain, ring X/Z, four corners named for where they lie from the centre),
  set by the tap's `shellState` override (the controller hook `markShell` calls for every shell
  block) from the block's offset to the plate centre: the outermost ring wears fins, every
  second ring inward too, the centre never. The model's `top` texture is laid on the top AND
  the bottom by `top_map` (`ConnectedCasingModel.TopMap`: which block corner the texture's
  top-left lands on, or `swap`), the UVs rewritten from each vertex's POSITION after
  `FaceBakery` bakes the quad, so no UV-rotation guesswork and the L bends toward the centre
  from below too. Textures `geothermal_casing_plate`, `_ring` (the fin rows edge to edge, which
  also run round the plate's side), `_ring_corner` (fins at `max(u, v)` from the top-left).
  **The casing surface is random detail tiles** (Symo's pick, F of the candidates in
  `art/mockups/candidates/casing_all.png`, chosen at wall scale: "a side is like 100x100"): the
  model's `variants` param names detail tiles (`machine_casing_panel_1..4`: bolts, vent,
  recessed panel, pilot light) the MIDDLE of a casing is drawn from, one per block by a hash of
  its position (`middleFor`, shares 55/17/12/10/6 with the plain panel first, `MIDDLE` model
  data); the rims stay the plain panel where joined and the block's own bevel where not. Hatches
  and controllers have no variants: their middle is their own face. The fin rows of the plate's
  rings are a palindrome (row k = row 15 − k) so a piece laid any way round meets its neighbour:
  the first take's light/dark fin pairs lined up on one corner of four.
- **The preview is ghost blocks** (`MultiblockPreviewRenderer.ghost`: the block's own baked model
  through `Sheets.translucentCullBlockSheet()` behind a `Ghost` vertex consumer that fixes the
  alpha the block renderer hard-codes; Symo: "render the actual block the player needs to
  build"), red THROUGH WALLS on what is in the way (`ModRenderTypes.FILLED_SEE_THROUGH`,
  `addChainedFilledBoxVertices`, ended with the depth test off by hand; Symo: "the wrong blocks
  should render through walls"), orange on a floor that wants a fluid, and with a hatch in
  either hand a green frame on every SHELL spot of every preview and of every formed structure
  the client knows (`MultiblockControllerBlockEntity.clientControllers()`, registered on load
  like the pads; the structure rides the update tag). The gold frames on every shell spot were
  "confusing ass hell" and are gone. Buffers: ghosts and tiles first, the lines buffer after
  them, the see-through fill last (see "Not building!").
- **The side panel shows only the kinds a machine moves** (`MachineMenu.supportsKind/
  sideKinds`, items when `itemsForSide(null)` is not null, fluid when there is a tank, energy
  always; the screen's tabs and `selectedKind()` follow, the menu refuses buttons for the rest;
  Symo: "some blocks have side configs for capabilities they dont even support, like the surge
  bank"), and **the Surge Bank pulls and pushes from the first tick** (`defaultSides` sets both
  auto flags; its one-way faces are what keep two banks from handing energy back and forth).
- **Every block of ours is in `minecraft:mineable/pickaxe`** (`ModBlockTagsProvider` loops
  `ModBlocks.BLOCKS`): every machine has `requiresCorrectToolForDrops`, and without the tag no
  tool is correct and nothing dropped in survival. Found while adding the casing; do not remove.
- **Passive generators take energy upgrades only** (`acceptsUpgrade`): a generator paid by the
  world — depth, weather, light — has no fuel to trade away, so speed/overclock would conjure FE
  rather than burn faster for less. Refuse those upgrades at the slot; don't accept-and-ignore.
  Fuel-burning generators keep the normal sublinear speed scaling.
- **Every machine shows the ramp bar**; passive generators warm up instead of overclocking
  (`usesWarmupRamp`). Output starts at `generatorWarmupFloor` of the rating and climbs to exactly
  the rating — never past it, so running continuously is rewarded without conjuring FE. Keep the
  rating as `ratedEnergyPerTick()` and the live figure as `generatedEnergyPerTick()`; tests assert
  against the rating so the ramp can't hide a balance change. Event-driven generators hold the ramp
  open for a configured window per event (Impact Dynamo's `warmTicksPerImpact`) rather than ticking.
- **The progress arrow is framework, not per-screen**: a window says `hasProgressArrow()` and
  `progress()`, and `MachineScreen` draws and explains it — hovering gives the percentage, and
  "Nothing in progress" when idle. Screens never blit their own arrow.
- **Every window publishes its boxes server-side**, not just machines: `MachineLayout.Box` lists
  live in the menu (`FluxCouplerMenu.chrome()`), so `noWindowDrawsTwoThingsInTheSamePlace` can
  check them on a dedicated server, where client classes cannot load. A new window with chrome of
  its own adds itself to that test; a screen with hardcoded coordinates the test cannot see is
  a screen that will overlap sooner or later.
- **Upgrade slot tooltips are numbers only** — green for what the upgrade buys, red for what it
  costs (power drawn for a consumer, yield per item for a generator). No prose descriptions; the
  item tooltip is where the sentence explaining the type lives.
- **Upgrade slots are one-per-type, indexed by `UpgradeType.ordinal()`**, and each slot caps at
  `tuning().maxUpgrades(type)` so surplus upgrades are refused rather than wasted. Menus show only
  accepted types; empty slots draw a faded hint sprite from the GUI sheet at (176,136)+16*ordinal.
  Never add a generic "any upgrade" slot back. The tier slot is its own thing (`MachineMenu.TierSlot`
  at (8,34), pad `PortFace.SLOT_TIER`), hinted from (240,136).
- Generator implementation notes:
  - Spawner Siphon reads generic `BaseSpawner` stats (delays, counts) — never hardcode vanilla
    values, so Apothic Spawners upgrades raise FE output for free.
  - Photovore eats light-source blocks (event-clean); NO light-engine modification/darkness aura.
  - Hydrostatic Generator counts only *still* water above it (sources incl. waterlogged blocks),
    capped by config; measured on a game-time interval + immediately on neighbour change, never
    per tick. Flowing water must never count or one bucket beats a flooded shaft.
  - Photovore food = `actualgenerators:photovore_food` block tag (whitelist, datapack-editable).
    Never "anything with light emission" — that eats beacons, portals, lava, and fire (which
    regrows off netherrack = free energy). Its area scan is a poll: gate it behind an empty cache
    + buffer-not-full + `scanIntervalTicks`, cache results nearest-first, never scan per tick --
    but a larder that ran out because the machine ATE it is rescanned AT ONCE (`foundLast`): only
    a sweep that found nothing waits out the interval, or a fitted one idles half its life (it
    read `busy 47%` in the balance table). **What a block is worth is its light times what the
    pack says the BLOCK is worth** (`worthOf`, `richnessPermille`): light level alone puts a torch
    and a block of glowstone one point apart and nothing like one recipe apart, so two more tags
    carry the ladder -- `photovore_food/rich` (farmed light: glowstone, sea lantern, shroomlight,
    end rod) and `photovore_food/precious` (hunted light: the froglights), permille multipliers in
    config. Symo's ask, 2026-09-07.
  - Resonance Crusher: recipes are a datapack type (`actualgenerators:crushing`,
    ingredient + count + result + optional ticks). A material's frequency is *derived from the
    recipe id*, never stored, so a pack's new recipe has one for free. The first run on an
    unknown recipe is a calibration — `calibrationMultiplier` times as long, no bonus — and then
    the recipe id joins the machine's `learned()` list, which `MachineConfigSnapshot` copies.
    Bonus yield is a config permille, never a recipe field: recipes say what a material *is*,
    config says what it is *worth*. Batch room must reserve the bonus too (`result + 1` per item)
    or a full slot loses items. Progress is keyed to the recipe id — swapping the input resets it,
    or a cheap crush would finish an expensive one.
  - Crystal Resonator: player-placed end crystals beam at it (heal-target masquerade), no dragon
    involved; overdraw → detonation.
