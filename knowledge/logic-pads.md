---
name: logic-pads
description: "Logic Pads end to end: pads as faces, the injector, channels and kinds, redstone, filters, keep/amount/delay, networks and owners, the overview, labels and snapshots, reach, the overlay, spreads and movers"
metadata:
  type: project
---

# Logic Pads

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

- **The network comes with the first steel** (Symo, 2026-12-15, `design/energy-tiers.md`): the
  Linking Tool, the Energy Injector (on a Machine Casing) and the pads (four at a time) take a
  copper ingot. From 2026-12-11 to 12-15 they took a Circuit Board (call 1 b,
  `design/re-gating.md`), which put the network behind the Chemical Reactor, a tier 3 machine;
  he undid it in the balance review. Since 2026-12-16 each of the three also takes an ender
  pearl (his words of 2026-09-09, `design/progression.md` 1: "as mapped, plus ender pearls";
  the pads two copper under it). The Config Card stays paper and redstone: his "R2 stays" of
  2026-12-11 is later than the pearl.

- Logistics = **Logic Pads**: wireless networks (items/fluids/energy — ALL THREE from v0.1 — and
  a redstone level as a fourth kind),
  flat pads on machine faces linked via tool. Full config per pad: insert/extract, filters,
  channels, priorities, round-robin/nearest-first, redstone modes. No cable/pipe blocks — don't
  port old pipe code. Reach is the NETWORK'S, fitted in its Energy Injector (since 2026-12-12;
  per pad before that, see "Reach" below).
  - **Wireless pads is settled** — no cable blocks, and not for a lack of considering them.
  - Four requirements, each one a gap in a mod every kitchen-sink pack already ships. They are
    the reason Logic Pads exist at all, so none of them is optional:
    - **Insert and extract configure independently on the SAME face** (Pipez cannot).
    - **Nothing is configured for the player.** No default channel kinds and no roles adopted from
      the face: a fresh network carries nothing until a channel is told what it carries, and a
      pad does nothing until In or Out is on. Zero-config was built and rejected ("why do you have
      default channels setup"); two clicks in the pad window is the price, and it is the whole
      price — filters, priorities, keep, amount and delay stay optional.
    - **A pad is set up before it is on anything.** Every button in the pad window works on an
      unlinked pad; what a channel carries then lives on the pad (`PadFace.localKind`), the first
      network the pad joins takes those kinds for every channel nobody has given a job, and a pad
      that leaves keeps a copy. The spread waits for nothing either since 2026-12-16: it is the
      pad's own. The network line reads red
      ("No network") until there is one — "configure first, join later" confused nobody once it
      said so.
    - **Throughput is never a tick interval.** Rate is what the player is promised: every sender
      has an Amount per send and a Delay between sends, rate = amount / delay, and the network
      sleeps until its next sender is due. Round-robin from v0.1 (EnderIO conduits: 5-tick fluids,
      no round-robin).
    - **"Keep N in target" is a stock pad mode** — insert until the destination holds N, then
      stop. That is what makes catalyst loops work (a rune used but not consumed); XNet can do it
      only as an emergent trick, and slowly. A send counts each block with Keep ONCE, for every
      item, and keeps the count as items move (`LinkTransfer.Stock`, keyed by item and
      components); it used to count the whole store again for every slot it offered, 10,100
      looks at a 100-slot store in one send (`aPadThatKeepsAStockCountsItsBlockOnceASend`,
      2026-12-12).
  - **A pad is a FACE, not a block** (`PadFace`): one `LogicPadBlockEntity` carries up to six,
    each with its own network, filters, upgrades and switches, so one block in a gap serves the
    machines on both sides. The network addresses `PadRef(GlobalPos, Direction)`, never a bare
    position. Waterlogged; water never washes a pad off.
  - **Moving things costs FE; moving energy is free** (Symo, 2026-12-15: "it shouldnt cost
    energy to move energy"). The Energy Injector (`EnergyInjectorBlockEntity`) is linked onto a
    network with the same two clicks as a pad and pays for every pass of items and fluids out of
    its buffer; a network with no injector, or with flat ones, moves no items and no fluids, and
    still moves energy (`LinkNetworkManager.runPass` skips only the paid kinds when the network
    cannot pay; a network with no injector has no reach either, `LinkReach.NONE`). It is the ONE
    block that auto-pulls energy by default. Until 2026-12-15 energy paid a permille toll, which is
    why the injector had to pull for itself: the network that would carry FE to it was the network
    it had to pay for first. Prices are config (`LINK_FE_PER_ITEM`, `LINK_FE_PER_BUCKET`;
    `energyTollPermille` stays defined and unread), and every budget is clamped to what the network
    can afford before anything moves. A fluid toll is rounded UP (`Math.ceilDiv`), so a send worth
    less than one FE pays one; it was rounded down and a 50 mB sender moved water free for ever
    (gate `aSendWorthLessThanOneFeOfTollStillPaysOne`). Energy free is gated by
    `ForeignInventoryTests.anEnergySendCostsTheInjectorNothing` and
    `aNetworkWithAFlatInjectorStillCarriesEnergy`; that a flat network still moves no items, by
    `LogicPadTests.aNetworkWithNothingPayingForItMovesNothing`.
  - **Channels are XNet's, not EnderIO's — widened, then split per kind.** A network has sixteen
    channels (dye colours); each channel carries ANY SET of items, fluids, energy and redstone
    (`ChannelSettings.kinds`, a bitmask, network-wide; Symo: "we should be able to have items,
    fluid and energy on the same channel"). A pad's part is one
    `PadChannel` per channel per kind (`PadFace.link(channel, kind)`, sixty-four per pad):
    send, receive, push, priority, keep, amount, delay, the spread, a redstone mode for each of
    In, Out and Push, and the filter are all per kind and
    nothing is shared across kinds ("spread and redstone should also be per type"). The window is
    three levels in three bands: the palette picks a channel (a small glyph per carried kind,
    ▲/▼ for this pad's part, two by two), four TABS pick a kind (chest / drop / bolt / torch,
    glyphs only since four names do not fit at 38 px; each tab wears a box, ticked in the
    network colour while the channel carries that kind, a click flips it network-wide), and the
    open tab is that one link: In, Out and Push, under each the torch button of its redstone
    mode and beside them the spread button, the filter slot and the four
    numbers, the rate under them per tick ("3.2 items/t (64/20t)", no "=" and no per-second
    figure: Symo, "in mc everyone cares about /t"). One click (Symo's pick 3): turning In, Out or
    Push on for a kind the channel does not carry carries it too (`LogicPadMenu.clickMenuButton`,
    the fluid-tab block of `thePadWindowButtonsDoWhatTheySay`); turning it off leaves the carry.
    A cycling kind button and a "right click shows this kind's numbers" scheme were both built
    and sent back. Each link keeps its own send clock; a pass runs every carried kind of every
    channel. The window's text and how it is kept inside its boxes: `knowledge/windows-and-ui.md`.
  - **Pause, reset and channel names** (`design/pad-window.md` picks 2 and the bay). Pause is
    the pad's own (`PadFace.paused`, saved, never part of a label and never on the clipboard):
    a paused pad sends, receives, takes pushes and puts out redstone on no channel
    (`PadChannel.canRun`) and keeps every setting; the bay's pause tab flips it
    (`BUTTON_PAUSE`). Reset is the bay's last tab and needs two clicks within three seconds (the
    screen arms it, the second click sends `BUTTON_RESET`): `PadFace.blank` takes off the label
    and every setting and hands the filters and upgrades back through `PadSnapshot.giveBack`;
    nothing is published, so a blank pad sets up no other. A channel's NAME is the network's
    (`ChannelSettings.name`, at most 16, `LinkNetworkManager.setChannelName`, nothing woken):
    the band over the tabs shows it, a click there types one (`SetChannelNamePayload`), and only
    a player who may change the network names it; a pad on no network shows none. Gametests:
    `PadWindowTests.aPausedPadMovesNothingAndKeepsItsSetup`,
    `aPausedRedstoneReceiverPutsOutNothing`,
    `theResetTabBlanksThePadAndGivesBackItsFiltersAndUpgrades`,
    `aChannelNameIsTheNetworksAndOnlyItsPlayersNameIt`.
  - **Chemicals are the fifth kind** (`TransferKind.CHEMICAL`, since 2026-12-22), there only in a game
    with a mod that has them; `knowledge/pads-chemicals.md`. Where this page says four tabs,
    forty-eight Filter slots or sixty-four links, that is the window and the pad without it.
  - **Redstone is the fourth kind** (`TransferKind.REDSTONE`; machine code walks
    `TransferKind.material()` and never sees it, `SideConfig` stays 3×6). Nothing is moved: a
    channel's level is the max of what its Out pads read off their blocks, and every In pad puts
    that level into the block it is on (`PadFace.signalOut`, saved; `LogicPadBlock.getSignal/
    getDirectSignal`, lever semantics: strong into the block the pad is on, nothing anywhere
    else). It is FREE — `LinkNetworkManager.runSignals` runs before the injector check and a
    network with no injector still carries a signal — and it is read on EVERY pass, never on the
    link's clock: a button's pulse is ten ticks and a Delay would miss it. A neighbour change
    wakes the network the same tick; while any channel carries redstone `nextDueAt` is clamped
    to the idle interval so a chest filled from above (no comparator update reaches a pad there)
    is still re-read. Three sources on the redstone tab where PU sits (`SignalSource`, RS / CP /
    ST, three segments, a click picks one: a pick, not a cycle): the signal the block gives off (`level.getSignal(target,
    direction)`), its comparator reading (`getAnalogOutputSignal`), or a stock count of what the
    tab's OWN filter slot lets through (both lists) against the tab's one number, "Full", which
    lives in Keep's slot (`fieldApplies`). RS reads `level.getBestNeighborSignal(hostPos())`,
    the power reaching the PAD BLOCK from any side, not the target's signal alone: Symo's first
    try was a lever beside the pad and it read nothing ("couldnt get the non comparator modes to
    work"). From 2026-12-16 to 2026-12-19 it also read the power reaching the block the pad is ON, and
    a link's redstone MODE heard both places, through a map of pad blocks by the block they
    stand on kept in the manager and a `NeighborNotifyEvent` listener. That was the agent's
    misreading of his second try ("the redstone supplied to the block the pad takes up doesnt
    work, if i place a redstone block next to the pad it doesnt take that signal"): "the block
    the pad takes up" is the pad's OWN block space. He put it right on 2026-12-18, after a
    click-list step that said a lever on the machine stops its pad: "wtf are you talking
    about??? why would/should the items stop? the redstone signal has to be applied to the
    block the pad is in not the block the pad is facing". Now one read of the pad's own block
    serves every face in it (`LogicPadBlockEntity.hearRedstone`, `PadFace.readSignal`), and
    the map and the listener are gone. Gametest
    `aPadHearsRedstoneAtItsOwnBlockAndNotAtTheBlockItIsOn` (the 60 places a redstone block
    stands beside a pad or the block it is on, six facings: the 30 beside the pad heard, the 30
    beside the block it is on not, then Out, In and Push each stopped and let go by a block
    beside the pad; seen red with the old code, "30 wrong at the 60 places"). What it costs a
    reading of somebody's words: two days and a feature built and taken out. A sentence of his
    that can be read two ways is asked about before the build. A receiver emits like a lever: strong into its own target (`getDirectSignal`, per
    face) and weak all round the pad block (`getSignal` → `signalAround`, the max of the faces).
    **Every pad block is muted while any one reads** (`LogicPadBlockEntity.readPower/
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
    (`PadFace.filterSlot`, forty-eight slots at one spot, only the open tab's shown; energy has
    none). Crafting a set filter with a blank one gives two
    set ones; a set filter alone comes out blank (`FilterCopyRecipe`); a blank carries no component
    so blanks stack. Crouch-used on a chest, a tank or a machine (`FilterItem.useOn`, Symo's pick
    8) it lists every item and fluid in it as an EXACT entry through `FilterContents.withItemsOf`
    and `withFluidsOf` (each once, none an exact entry already lets through, to the cap), reading
    the block's capabilities for NO side first: a furnace's top face shows only its input slot.
    On a pad (2026-12-12, "it should copy the filter from the pad right?") it appends the pad's
    filter through `withEntriesOf`, never over what is set: `FilterItem.filterOn` takes the one
    under the pad's remembered view, else the first set one; `admits`-gated like the card's copy.
    A held stack gives ONE filter off (`split(1)`, `PadSnapshot.giveBack`), the rest untouched.
    Gametests `FilterTests.aFilterUsedOnAChestOrAMachineTakesEveryItemInIt` and
    `aFilterUsedOnATankOrAPadTakesItsFluidsOrThePadsFilter`.
  - **A filter is ONE LIST, and each entry carries its own switches** (`FilterContents.entries`,
    `Entry.receive/send/push/blacklist`): In, Out and Push for which of the pad's three jobs it counts in (a
    fresh entry is on all; Push since 2026-12-25, `pad-filters.md`) and Allow or Block. Matching (`allowsItem/allowsFluid`): a Block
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
    `tagEntryChrome()`, one slot `ENTRY_SLOT`, name, NBT, In, Out, Push, Allow/Block, the
    data box or the tag rows, Back and Remove). Never a second screen: `FilterEntryScreen` was
    built and thrown out. Rows: `rowIcon/rowLabel/rowMarks/rowRemove`, buttons `entryButton(index,
    which)` with the ABSOLUTE index (the scroll offset is the screen's), `MAX_ENTRIES` 270 since 2026-12-24;
    mod and name entries, the conditions and an entry's own numbers: `pad-filters.md`. The
    list page's bay has one tab, **Reset** (`FilterMenu.RESET_TAB`, `BUTTON_RESET`; Symo,
    2026-12-12: "do we have a reset button in the filter UI?"): armed by the first click for
    three seconds and sent by the second, the pad window's gesture (`Chrome.bayTab`,
    `RESET_GLYPH`, `RESET_ARMED_MILLIS` are shared), it takes every entry off and leaves the
    filter as crafted, so it stacks with blanks again; JEI keeps the bay clear. Gate
    `FilterTests.theResetTabTakesEveryEntryOffAndLeavesTheFilterAsCrafted`. The
    entry slot is drawn by the client and is not a menu slot: a click reads `menu.getCarried()`
    (left the item, right the fluid inside it) and sends `SetFilterPayload`; JEI drops through
    `FilterGhostHandler` onto the Add button, a row's picture or the entry slot
    (`FilterScreen.acceptPicture`). JEI drops onto the PAD window's filter slot too
    (`PadFilterGhostHandler`, Symo's C6): only while the open slot holds a Filter, the same
    payload with the index unused, `LogicPadMenu.addToOpenFilter` puts the entry on the end
    once, refused to a player the network is not shared with, and `slot.set` so the label's
    pads follow (gate `PadWindowTests.anEntryDroppedOnThePadsFilterSlotGoesOnTheFilterInIt`);
    on the fluids tab an item holding a fluid lands as the fluid. An entry is an item OR a fluid; the channel's kind decides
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
  - **Amount and Delay are the speed knobs; Batch is gone** (`PadChannel.amount/delay`; Symo:
    "batch and Amt doesnt make any sense, we should only keep amount and the new Delay value").
    Amount is what ONE send of the SENDING pad carries, and only Out is held to it: a receiving
    pad takes all of a send that its block has room for, and a push is counted by nobody (Symo,
    2026-12-19: "only the "Out" caps based on the upgrade, In and Passthrough have no limits".
    RETIRED that day: a receiver's Amount capping its intake, `PadChannel.intakeLeft`, the
    agent's design, which held every receiver behind the showroom's Tesla Array to 20,480 FE a
    send while the array's own pad said 8.4 MFE/t);
    Delay is the ticks between this pad's sends. Both store 0 for "follow the tier": Amount 0 reads
    as the pad's `amountCeiling(kind)`, Delay 0 as its `delayFloor(kind)`, and nudging back to the
    limit stores 0 again so a tier fitted later is felt at once. **A tier is a RATE per kind**
    (Symo's ladder, 2026-12-11, `MachineTier.linkRate`, config lists `itemsPerSecond`,
    `millibucketsPerTick`, `energyPerTick`): items 8 / 40 / 160 / 640 / 2,560 / 10,240 a second
    (whole items a tick from iron up since 2026-12-16: the ultimate upgrade read "409.6" when it
    was 8,192), fluids 256 to 262,144 mB a tick and energy 2,048 to 2,147,483,647 FE a tick,
    none to ultimate. `itemDelayTicks` (10 untiered, 5 from iron up) and `delayTicks` for the
    rest (10 / 8 / 5 / 2 / 1 / 1) are the wait a pad STARTS with, so an item send left alone is
    a lot, never a trickle a tick. A player sets it shorter (Symo, 2026-12-15: "we have to be
    able to make the delay only 1t, some setups require 1 tick stuff"), down to
    `MachineTier.linkDelayFloor`: the first wait in which one unit fits the rate (one tick from
    iron up for every kind; three ticks for items and four for fluids untiered). The ceiling of
    a send follows the wait (`linkAmount(kind, delay)`: the rate over that wait, capped at the
    starting wait's), so a pad at any wait from its shortest to its own moves exactly its
    tier's rate. Gate `aPadCanBeSetToSendEveryTickWhereAUnitATickFitsItsRate`. Auto values draw MUTED. Energy has no keep, only amount and delay.
    Counts step by the kind's unit (`unitFor`: an item, a bucket, 1000 FE) up to `ceilingFor`.
    A typed value goes through `SetPadNumberPayload` to `LogicPadMenu.setNumber`, which clamps
    exactly as the arrows do (`setKeep/setAmount/setPriority/setDelay`).
  - **The four numbers are quiet text, not boxed steppers** (`fieldCaption/fieldValue/fieldUp/
    fieldDown`, a 2×2 grid under the switches: Keep, Amt / Prio, Delay): a muted caption, the
    value, two small arrows. A click on the value or caption opens it for typing (an `EditBox`
    over both, Enter sets, Esc leaves, red when it does not parse; `keyPressed` swallows every
    key while it is open or the inventory key closes the window); arrows step 1 / 8 (shift or
    right) / 64 (ctrl). Four boxed steppers in a row shouted louder than the things that matter
    ("still way too prominent").
  - Defaults that are settled: spread NEAREST_FIRST on every sending pad's link (it is what "send it over there"
    means), In's and Push's redstone mode Ignored and Out's Needs a signal
    (`PadAction.startsWith`; Out's is his word of 2026-12-18, "pad output redstone should
    default to needs a signal", Push's his of 2026-12-23, "passthough sshould be on ignore redstone
    default not no signal"), priority 0, keep 0, amount and delay at the tier's limit.
  - How it is actually built, and what not to undo:
    - **A pad is a door for whatever the block behind it pushes** (`PadPassthrough`, the pad
      block's item, fluid and energy capabilities per face, `PadFace.pushItems/pushFluid/
      pushEnergy`): a push goes out at once on every channel where the link's PU switch is on
      (`PadChannel.pushEnabled`, its own switch beside In and Out: Out is the timed pull, and a
      hopper behind a pad would be pulled from as well as pushing, Symo's point), to
      the receivers a send would reach (`LinkNetworkManager.receiversFor`), and the remainder
      goes back to the pusher in the same call. Free and unmetered (no FE, no Amount, no Delay,
      no keep-behind: the pusher's limits are the limits; so an energy hatch pushing into a pad
      empties a Tesla Array at once while the same pad's Out is held to its tier's FE a tick:
      a diamond pad carries 8,388,608 FE/t and the largest array makes about 61M in a storm.
      Symo saw both on 2026-12-18; a push stays unheld, his word of 2026-12-19: "no push is
      passive so not our problem"); filters, priority, spread, redstone
      and the receivers' keep still apply. The pattern-provider case, Symo's ask. It reports
      itself empty with no capacity and takes nothing out, and it must never grow a buffer. A
      push that lands on another pad is refused there (`PadFace.pushing`), or two pads facing
      each other would recurse. **A simulated push takes no round-robin turn**
      (`receiversFor(..., simulate)`, `PadChannel.peekRoundRobinCursor`): NeoForge's hopper
      simulates before it moves, and a cursor that advanced for both put every hopper item on
      the same receiver ("round robin doesn't work for PU").
    - **A pattern pushed into a pad goes whole to one machine or not at all**
      (`logistics/WholePush`, `PadFace.pushWhole`, AE2's crafting-machine hook in
      `compat/ae2/PadCraftingMachine`; Symo's pick of 2026-12-13, `design/pads-and-ae2-patterns.md`).
      AE2's own path asked each face alone whether it takes every ingredient, so an infuser with
      a pad for the iron and one for the redstone never got a pattern, and one pad reaching both
      split the parts over two machines. Now the pad AE2 asks and every pad on the provider's
      other target faces are ONE door: each part's candidates are the routes (door, pushing
      channel, receiver) whose filters and Keep allow the whole part, keyed by the block behind
      the receiver (a hatch counts as its controller, and a port of a multiblock of a mod we know
      as its standing structure: `ForeignMachines.structureOf`, answered by a
      `compat/StructurePorts` a mod, since 2026-12-22); a plan places every part in one machine,
      packing two parts that go through one face slot by slot (a furnace's top took raw iron
      and coal each alone, not both), two fluids at one block a tank each (`eachHasATank`: a tank
      that holds the fluid, or an empty one a pipe may fill; counting tanks counted the outputs
      too); then it moves. Blocking is
      AE2's switch read per machine (busy while a face the doors reach holds anything a pattern
      of that provider takes). Which machine first: the first pushing door's spread, Round Robin
      and Even Split going on after `PadFace.lastServed` (never saved). A store that promised
      and took less gives the rest back to the provider, then the floor at the door. Gates
      `PatternPushTests` (every run) and, among AE2 and Mekanism, `CompatTests.
      anAe2JobOfFourAlloysGoesOnePatternEachToFourInfusersWithTwoPadsEach`; among AE2 and Modern
      Industrialization, `ModernIndustrializationTests`.
      **Two pads on two sides of one block are two ways into ONE store** (2026-12-23). The plan
      kept what it had promised by the handler, and most blocks hand out another handler a side:
      with one slot free, a pattern of two items was planned one part a side, both into that slot,
      and half of it went in (a barrel, our own item and fluid hatches, two of an Oritech
      refinery's cores, two sides of an Advanced Rocketry hatch; found by an acceptance judge
      reading the code, nobody had reported it). `Plan.slotsBehind` / `tanksBehind` share a plan
      between two handlers of one position that each show as many slots as the block does when it
      is asked for NO side; a furnace, whose top and side show one slot of three, stays two. A port
      with no store of its own names the block that has it (`ForeignMachines.storeAt`; Oritech's
      cores). Gates `PatternPushTests.twoPadsOnOneBlockAreTwoWaysIntoOneStore` and, `-Pcompat`
      only, the two of that name in `ForeignStructureTests`. HAZARD, no gate: a block whose sides
      each show a PART of its slots and two of them the same part is planned as two; the item
      handler's contract has no question that tells it apart from a furnace.
    - **Many single blocks take a pattern together when none of them is a machine for it**
      (`WholePush.pushIntoASetup`, 2026-12-24). It began with Symo's fusion setup (2026-12-23): "i made a
      draconic evolution crafting setup, 1 network, 21 pads, 18 on injectors with prio -1 and keep 1 item in
      and energy in, then in the fusion crafter keep 1 and prio 0 but Ae2 doesnt push into it". Nineteen
      blocks were nineteen machines, none of which takes the recipe whole; a hopper pushes item by item,
      so it worked. The first answer knew that mod's core by name and asked every other altar for a Keep.
      He threw it out: "i wont support code that only works for 1 specific fucking mod [...] it has to work
      for everything not just this one thing i tested with". Now no mod is asked and none is named:
      (1) every machine is tried whole first, as before;
      (2) then each channel is looked at, highest priority first: not one of its blocks
      could hold some of every part (`takesSomeOfEverything`: one of each item, some of each fluid,
      and two of it when the pattern is one single item). Such a block would be a machine that is busy or
      too small, and the pattern waits for it;
      (3) those blocks take it as one setup (`Plan.ofSetup`): the first item to the highest priority, the
      rest to the blocks nearest to that one, into each as much as its room and its pad's Keep let in, all of
      the pattern or nothing. The first item is seated before the others: by fewest ways first, as in a
      machine, an ingredient that Filters keep off most pedestals took the core;
      (4) a block that holds something answers no simulated insert, so it is asked what its slots and tanks
      are for (`mayTakeSomeOfEverythingOnceEmpty`: a place of its own for every part, by `isItemValid`,
      `isFluidValid`, the slot's limit and the pad's Filter). One that could take the pattern once empty is
      waited for, on any channel; one that could not, a block with a mould in it, keeps nobody waiting. A block that calls every slot good for everything is waited for too often, never
      too seldom;
      (5) a core alone on its channel, above all the rest in priority, is one setup with its pedestals on
      another (`isACoreByItself`), unless a channel has a core of its own (`hasACore`: one block above the
      others there): a furnace alone on a channel is not the core of the altar beside it. Blocks with a
      channel each are never one setup: that is how a player tells machines apart which each take a part;
      (6) for a pattern of one single thing, which any one block holds, the pads say it: a Keep below what
      the pattern brings (`keepsLessThan`) is a player's word that no block is to have it all.
      Until his answer to the report the same day, the pads also laid one item a block when there were blocks
      enough, Keep or not, and held the next pattern back until every block was empty. He took both out:
      "that still depends on the keep setting, if there is for example an altar that needs 9 chests and the
      users doesnt specify keep 1 it will get multiple items, thats user error", and "the user will have to
      uses AE2's wait until primary output returned or smth, our pads dont decide that". AE2 19.2.17 asks its
      Lock Crafting before it offers a pattern to a pad and arms it after the pad took one
      (`PatternProviderLogic.pushPattern`, read in the class), so that switch works through pads as it does
      without them; its blocking mode reaches us as `Busy` and counts for the setup as a whole.
      What it cannot tell: machines that each take only a part of a pattern and share a channel are a setup
      to it, and get the parts spread over them. The first build (2026-12-24, never merged) took any Keep on
      every pad for "setup", which split six diamonds and an ingot over two machines with Keep 4, and let
      every block that held anything stop every setup; the acceptance judge found both.
      A part no route of a machine takes whole is shared over its routes (`Plan.shareOut`), which lets a
      multiblock of ours take a part too big for one hatch over two. Cost: nothing on a tick; on a push
      no machine takes, one look at the receivers' slots and a plan a channel. Gates
      `PatternAltarTests` (every run); `-Pcompat` `DraconicEvolutionTests` (core and ten injectors, Keep 1,
      never clicked) and `EmpowererTests` (Actually Additions' Empowerer and its four Display Stands).
    - **Multiblocks are done by a class per mod** (Symo, 2026-12-24: "multiblocks we sadly have todo for
      each mod since they are smth very different per mod"): the five under `compat/` stay. Their ports are
      no blocks of a setup while the structure does not stand (`ForeignMachines.isPort`); without that,
      a pattern of two copper and water went half into the hatches of each of two Modern Industrialization
      furnaces with a wall missing (`ModernIndustrializationTests`, red in the first compat run of the
      rule above). The hatches of any other mod's multiblock, alone on a channel, fall under the rule
      above: two such multiblocks on one channel are one to it.
    - **Nothing about the network is computed twice while nothing changes.** A network keeps
      its loaded pads and injectors (`Network.loaded`, `loadedInjectors`), its senders per
      channel and kind (`Network.senders`) and, on every sending link, that link's sorted
      receivers (`PadChannel.receivers`, the links registered in `Network.cachers`); round
      robin reads through a `Rotated` view, never a copy. All of it is dropped
      by `Network.changed()` (join, leave, chunk load via `refresh`, unload via `unloaded` from
      `setRemoved`) or `Network.touch()` (`padChanged`: a switch, number, filter, upgrade or
      the block's redstone power). A NEIGHBOUR change only `wake`s, never touches: a redstone
      clock next to a pad would otherwise re-sort three hundred receivers every tick. A pass is
      then its senders' sends and nothing else, and a send asks receivers for a handler as it
      reaches them, never all of them up front (`LinkTransfer`, no sink list). Sorting keys
      are computed once per pad (`Ranked`), not once per comparison; an item insert (a send's
      `hand`, a push's `insert` and its `promise`) first tops up the slots already holding a
      part-filled stack of that item (`LinkTransfer.topsUp`: one `getStackInSlot` a slot of the
      receiver, a simulated insert only where such a stack is) and then walks from the receiving
      link's `slotHint`, the slot that took the last item, so a chest with thirty full slots is
      not asked slot by slot from the top for every item. The hint alone scattered: it is the
      slot that took the last item of ANY kind, so two items taking turns into one chest started
      a new stack each send, and the showroom's product chest held Flux Crystals in twos and
      threes over a dozen slots (Symo, 2026-12-11: "wtf is this"; gates `ForeignInventoryTests.
      aSendTopsUpTheStackTheStoreHasBeforeStartingAnother` and `aPushTopsUp...`, both red on the
      hint walk with copper in four slots; the `[perf]` rows did not move). `threeHundredPadsAndFiftyPushers
      StayCheap` logs cold and warm numbers and guards them. What is left is per INSERT, about
      1.2 µs, and most of that is vanilla: every `setChanged` on a barrel walks its six
      neighbours for a comparator. A send costs its inserts, so even split over hundreds of
      receivers with a share of one item is the worst case (50 senders × 32 barrels ≈ 2 ms
      warm); the same pass nearest-first, the default, is 0.1 ms, a pushed item 1 µs. The
      simulate-then-move shape stays: two calls fewer per item is not worth losing items on a
      source that refuses a put-back. A 5,000-slot store with its goods in the last slot costs
      a send about 30 to 50 µs to walk (`aSendOutOfFiveThousandSlotsStaysCheap`), so a source
      slot hint was measured and not built. **One run of these rows says nothing about a
      change**: the nearest-first pass, best of twenty, read 262 to 419 µs across one day's runs
      of unchanged code. On 2026-12-12 eight runs in a row after the reach rework read 420 to
      468 µs and looked like a 35 % regression; the commit before it and the commit after,
      run alternately in two checkouts (two each), read 382 and 279 against 382 and 364, and
      the other three spreads overlapped as much. A change in these rows is claimed only from
      such an A/B (a worktree at the old commit, runs interleaved), never from two sessions'
      numbers side by side.
    - **Pads never tick; the NETWORK ticks** (`LinkNetworkManager`, one `ServerTickEvent.Post`
      for the whole server). A network with under two loaded pads does nothing. A pass runs the
      senders whose Delay is up (`PadChannel.dueAt/sentAt`; an attempt restarts the clock whether
      anything moved or not) and the network sleeps until the soonest `nextTryAt`. A sender whose
      try moved nothing (no receiver, an empty source, every receiver full) lies quiet for
      `LINK_IDLE_INTERVAL_TICKS` (`PadChannel.movedNothing`) or until its network is woken
      (`LinkNetworkManager.wakeNow`: a neighbour change, a pad changed, the reach changed; every
      waking has its own number, so a pad that changes networks never takes one for another);
      the quiet is the sender's own. Until 2026-12-20 it was the NETWORK that backed off after a
      pass that moved nothing, and two things starved a sender with plenty to move: a wake
      between two of its sends (the pass finds nobody due, moves nothing, forty ticks) and
      another sender due alone with nothing to move. The showroom's Tesla Array (Delay 2,
      Amount 16,777,216, fifteen receivers and the mods area's slow senders on its network)
      sent 81 to 117 times in 300 ticks where 150 were due, each send carrying all its
      receivers took, and stood full at 22,400,000. In the default rig the same array had
      filled for another reason, the receivers' Amount cap, gone on 2026-12-19; the array
      still filling under `-Pcompat` after that was the tell. Found by counting sends and what
      each carried in a `[diag]` row, not by reading. Gates:
      `LogicPadTests.aPassThatComesBetweenTwoSendsCostsASenderNoSend` (red: 2 of 10) and
      `aSenderWithNothingToMoveHoldsUpNoOtherOnItsNetwork` (red: 4 of 21). What did not change:
      a sender whose receivers were all full is not tried for up to forty ticks unless
      something wakes the network, and a machine emptying its buffer wakes nobody. Never add a
      ticker to `LogicPadBlockEntity`, and never bring a pass interval back: the senders'
      clocks ARE the schedule.
    - **A network is a named, coloured thing a player makes.** The Linking Tool (`LinkingToolItem`,
      `onItemUseFirst`) on an UNLINKED pad or injector opens `NetworkPickerMenu`: type a name and
      Create, or pick one from the list. The tool remembers the network it last put a block on
      (`ModDataComponents.LAST_NETWORK`, written by every pick and every Create through
      `LinkingToolItem.remember`); `Snapshot.of` moves that one to the top of the list and names
      it `remembered`, unless the block is on it already or the holder may not use it, the screen
      frames its row white and Enter picks it while the name box still holds its suggestion (a
      typed name makes Enter create, as before); gate
      `LogicPadTests.theToolRemembersItsLastNetworkAndOffersItFirst`. On a linked one it opens the block's own window, whose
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
    - **A network is its maker's** (`Network.owner/sharing/members`, Flux Networks' model, Symo's
      ask): private by default, so only the owner and the players they invite see it in the
      picker (`summaries(player)`), put a block on it or open the window of a pad or injector on
      it (`canAccess`; `LinkNetworkManager.admits(player, id)` is the gate in `LogicPadBlock`,
      `EnergyInjectorBlock` and `LinkingToolItem` and tells the player on the action bar, the
      menus refuse every click and close through `stillValid`, the picker refuses a pick). An
      unlinked block is anyone's. Breaking is never refused, that is a claim mod's job: Symo's
      call ("breaking should be allowed tho").
      The owner alone paints it, renames it, says who it is for, invites, removes or hands it over
      (`isOwner`, `rename`, `share`, `invite`, `removeMember`, `transfer`); operators (permission 2)
      count as owner everywhere, Flux's super admin, so a departed owner leaves nothing stuck.
      Pads and injectors remember who placed them (`PadFace.placer`, `setPlacedBy`), and one
      placed by someone the network no longer admits comes off it: loaded ones at once (`evict`
      after remove, transfer, claim, going private), the rest when their chunk loads
      (`refresh`); a pad nobody placed stays, and is the first player's who links it (a gadget
      sets a bare state and never says who; `join(face, id, by)`, `pads-and-builders-tools.md`).
      An invite by name finds an online player or one the profile cache knows. The picker's list
      is a snapshot; an owner action sends a fresh one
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
      something with sender/receiver counts of the loaded pads (no spread since 2026-12-16: it is
      each sending pad's own). One scrolling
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
    - **Labels: same label, same network, same settings** (`PadFace.label`, `LinkNetworkManager.
      relabel/publish/labels`, `Network.labels: Map<String, CompoundTag>` saved under `Labels`).
      Super Factory Manager's idea, Symo's ask. The label box stands where the title was
      (`LogicPadMenu.LABEL_BOX`, the screen drops `renderLabels`' title): an `EditBox` with the
      network's labels listed under it as you type (`labelRow(i)`, prefix match over
      `menu.labels()`; the list rides the opener: `writeOpener(buffer, padBlock, facing)` writes it,
      the client ctor reads it). Picking or typing a label the network KNOWS asks which way
      (`LABEL_CAPTION` names it, `LABEL_PULL_BUTTON` "Take its settings" / `LABEL_PUSH_BUTTON`
      "Push mine to it" → `SetPadLabelPayload.push`); an unknown label takes this pad's settings;
      empty takes the label off. **The list is a POPOVER that owns the window while it is up**
      (`LogicPadScreen.drawLabelList`, `popoverPanel`): its own `Chrome.panel` over the palette,
      the hovered row lit in ACCENT with a SELECTED_EDGE frame, no tooltip from anything under
      it (`render` returns after drawing it), and a click anywhere but a row, an answer or the
      box closes it and reaches NOTHING underneath (`mouseClicked` returns true); Tab takes the
      first suggestion. Symo: "needs a background and good hover stuff which blocks interaction
      with the stuff behind". Every by-hand change of a SETTING or a FILTER on a labelled pad publishes
      (`LogicPadMenu.afterChange` after switches, nudges, `setNumber`, `importText`, and the
      `FilterSlot` `setChanged` override): the pad's label snapshot (`PadSnapshot.labelOf`, no
      upgrades in it) becomes the label's and every other LOADED pad wearing it takes it
      (`applyAsLabel(peer, source)`); a joining or chunk-loading pad adopts the label's stored
      snapshot (`adoptLabel` in `join` and `refresh`, skipped when it already matches). Filters
      come OUT OF THE PLAYER'S INVENTORY (`takeBlankFilter`), never minted: what could not be
      given is counted (`PadSnapshot.Applied`, synced as `DATA_MISSING_FILTERS`) and the label
      box shows a red banner until clicked (Symo: "otherwise show a banner in the title bar that
      X Ports dont have filters").
      **A pad that lacks the label's filter is remembered** (2026-12-21, Symo's pick
      "Remember + count": "The network remembers which pads still lack the filter. The
      existing banner ('3 pads: no filter') counts them until each has one; a blank Filter
      put into such a pad by hand becomes the label's filter"). Three things were wrong, all
      found by reading on 2026-12-20: the count was what the LAST change could not hand out
      and only the window that made it knew; a pad whose chunk loaded later took the label's
      settings with no filter and was counted nowhere; and a pad without the filter that was
      changed by hand published its snapshot with the filter slot empty, which wrote every
      other pad's filter blank. Now `Network.lacking` maps a label to its pads and, per pad,
      a bit for every filter slot the label fills and the pad does not (`PadSnapshot.
      lackedBy`); `publish`, `relabel`, `adoptLabel`, `leave` and `replaced` note or forget;
      `PadSnapshot.labelOf(face, stood, lacked)` keeps the label's filter in the slots the pad
      lacks; `padsLackingAFilter(face)` is what `DATA_MISSING_FILTERS` reads, live (it asks
      `loadedPads` first, the cached list, so a pad cut out of the world with its data is
      dropped and what it lacked with it: the judge's third round, 2026-12-21, a cut pad
      stayed counted and counted twice once pasted elsewhere; `PadLabelFilterTests`'
      `aPadThatLackedTheFilterAndWasCutOutOfTheWorldIsNoLongerCounted` and
      `...CutAndPastedElsewhereIsCountedOnce`, red first in run r133), so every
      window of the label shows the same number, and the number is PADS (it was slots). The
      map is worked out and never saved (no new save key): after a restart a pad is counted
      again when its chunk loads and it adopts the label, and an entry for a pad that is not
      loaded can be stale until it is. A pad that is NOT written down as lacking and has its
      filter taken out by hand still takes the filter off the label, as before: that is the
      gesture for removing a label's filter. Gate `PadLabelFilterTests` (nineteen); the mutation
      that emptied `forgetLacking` gave "Expected a pad that took the label off is not
      counted for it to be 0, but was 1".
      **A paste is a door too** (2026-12-21, the same day, found by the acceptance judge of
      pull request 6 reading `PadSnapshot.apply`). The first build covered the window, a join
      and a chunk load. A Config Card (one pad or a flood) and the clipboard's Import went
      through `PadSnapshot.applyTo`, which wrote the label with `face.setLabel` and told the
      network nothing. So a pad on the network that a paste could give no Filter was not in
      `lacking`: the banner said nought, and the next publish from that pad (the import's own
      `afterChange`, or the first number typed on a carded pad) found no entry, sent its
      snapshot out with the slot empty and wrote every other pad's Filter blank, which is the
      defect the pick was made against. A lacking pad pasted onto another label stayed
      counted for the label it wore, and a label the network had not seen was stored without
      the filter the paste named (or not at all until the next change by hand). Now the paste
      path of `apply` goes through `LinkNetworkManager.pasted(face, pasted, joined)`: forget
      the pad's old entry; a label new to the network is stored as `labelOf(face, pasted,
      pasted.lackedBy(face))`, the paste's filters kept, and the pad noted; a pad the paste
      brought onto the network arrives bare, takes its label there and is set up like the
      label it finds (`adoptLabel`, as before); a pad that was on the network already keeps
      what was pasted and is noted against the label as stored. Six tests: five red on the
      old code in run r119 ("...that pad holds FilterContents[entries=[]]" twice, a count of
      0 for 1 twice, 1 for 0 once); the sixth, written with the fix and green on its first
      run, red by mutation (run r121: the new-label branch of `pasted` storing
      `labelOf(face)` and noting nothing; it and the fifth red, "...with no blank Filter for
      it, is counted to be 1, but was 0"). What a paste still does not do: a Config Card does not send its settings to the
      label's other pads (the import does, through `afterChange`), so a carded pad can differ
      from its label until the next change by hand on any pad of it; in an import onto a pad
      with no blank Filter the label keeps ITS filter for that slot, not the imported one;
      and a pad carded while on no network forgets the filter it could not be given (nothing
      on the pad saves a wanted filter). All three are as they were; his to change.
      The lesson: a rule about "every pad that takes a label" is tested at every door a label
      comes on by, and the doors are found by grepping for the setter (`setLabel`), not by
      listing the ones the feature was built through.
      **And so is data put into a pad that stands** (the judge's second round, the same day,
      again by reading). `LogicPadBlockEntity.loadedWhereItStands` calls `replaced(old, by)`
      for each pad that stood there, and `replaced` returns before `forgetLacking` when the
      pad in its place is on the same network (the pad stays on it, rightly). `refresh` then
      ends in `adoptLabel`, which noted the new pad under the label IT wears and returned at
      once for no label: a pad wearing another label or none, loaded over one that lacked its
      label's filter (a gadget's paste, `/clone`), left that spot counted for the old label
      for good. `adoptLabel` now forgets the spot's entry first and notes what stands there
      now; the count is always re-derived from the stored label against the pad, so the
      forget costs nothing. Five more tests: the two for data loaded over a pad red on the
      code as it stood (run r126, "...the pads the label still counts to be 0, but was 1");
      a card clicked on a pad on no network and a pad placed with a card in the off hand,
      each under a label the network knows and with no blank Filter (the `joined` branch of
      `pasted`, which had no test), and the control (the same label loaded over, still
      counted), green on their first run and red by mutation in run r127: the joined branch
      emptied and `adoptLabel` noting nothing, two lines no one of the three reaches both of.
      **A label carries no upgrade, and nothing a label does moves one** (2026-12-16). Until then
      the snapshot held the pad's tier, as he had asked ("this should also apply to all
      upgrades"), each pad taking its own out of the inventory, and it lost him one in the
      client: a tier put into one of two labelled pads went into both, and taken out of one it
      came out of both with one back in his hands (Symo: "wait wtf do you mean if a pad has the
      same label as another one i just save 1 upgrade?? thats dumb as fuck", then "when i took
      the upgrade out of 1 pad i got only 1 back and in the second one it was also gone, remove
      this feature"). Retired with it: `UpgradeSlot.setChanged` publishing, the upgrade half of
      the banner (`DATA_MISSING_UPGRADES`, its two lang lines), `LinkNetworkManager.
      changedByHand` and the gametest `anUpgradeUsedOnAPadGoesInAndReachesItsLabel`. A tier
      crouch-used onto a pad (`TierUpgradeItem`, Symo's pick 9) asks `admits` first, as the
      window does, goes into that pad alone and hands the old tier back through
      `PadSnapshot.giveBack`. The config card and the clipboard still carry the upgrade: a paste
      is asked for pad by pad. Gametests `nothingALabelDoesPutsAnUpgradeInOrTakesOneOut` (nine
      things a label does, the tiers of three pads and of the player counted after each) and
      `anUpgradeUsedOnAPadGoesIntoThatPadAndNoOther`. An old stored label tag still holding
      upgrades only differs from `labelOf` once, so its pads take the settings again on the
      next publish; nothing reads the upgrades out of it.
    - **One snapshot for the label, the card and the clipboard** (`PadSnapshot`, a `CompoundTag`:
      Label, Network, KindMasks, Channels as `PadChannel.save()`, Filters as encoded
      `FilterContents` per slot, Upgrades as saved stacks per slot). `applyTo` resets every link
      (`PadChannel.reset`, quiet), loads, then `sanitize`s (every number clamped as the arrows
      clamp; off the clipboard any number is anyone's), rewrites filters and upgrades, sets the
      label, joins the network when asked, and `changed()`s once. FIRST it asks
      `mayBeUsedBy(source)`: a snapshot naming an existing network the source may not use writes
      NOTHING and returns `Applied.LOCKED` (Symo, 2026-12-12: "no you cant steal other players
      settings if you dont have access to their network"); the card's paste, the off hand and
      Import all go through it and say `PadSnapshot.LOCKED_MESSAGE`. Gates
      `LogicPadTests.settingsOffANetworkThePlayerMayNotUseGoOnNowhere` and the off-hand test. The config card
      holds it as `ModDataComponents.PAD_CONFIG` (crouch-use on a pad copies, `onItemUseFirst`,
      admits-gated); a plain use with one on the card asks on the client (`PadApplyScreen`, vanilla
      widgets) and `ApplyPadConfigPayload` → `ConfigCardItem.applyPad` does this pad, or a BFS over
      the six neighbours of pad blocks that have a pad on the SAME FACE (Symo: "only the same
      face direction is good"), cap 256, refused networks counted; a card in the OFF hand is
      applied to every pad `LogicPadBlock.setPlacedBy` adds (`ConfigCardItem.applyOnPlacing`,
      pick 6; gate `LogicPadTests.aCardInTheOffHandSetsUpAPadAsItIsPlaced`); use at nothing (`use`,
      `getPlayerPOVHitResult` MISS) blanks the card (Symo: "clearable when clicked in the air").
      Export/Import are a BAY off the window's right edge, Mekanism's way (`EXPORT_TAB`/
      `IMPORT_TAB`, `BAY_WIDTH` 24, in `chrome()`, the layout test's width is `WIDTH + BAY_WIDTH`):
      Export is `BUTTON_EXPORT` → `ClipboardPayload` → `ClientHooks.setClipboard`; Import reads
      the client clipboard → `ImportPadConfigPayload` → `LogicPadMenu.importText` (SNBT via
      `TagParser`, not JSON: a JSON round trip loses byte arrays and typed lists; text that is
      not a pad is refused whole). Gametests: `aLabelIsOneSetOfSettingsForEveryPadWearingIt`,
      `theCardCopiesAPadAndFloodsTheSameFaceAcrossTouchingPadBlocks`,
      `theClipboardTextIsThePadAndComesBackClamped`. Two test traps: the hotbar's slot 0 IS the
      main hand (an inventory `setItem(0, …)` replaced the card being tested), and the gametest
      box is barriers on every side within reach, so "clicked in the air" needs
      `BLOCK_INTERACTION_RANGE` shortened.
    - **Reach is measured from the network's CENTRE**: the mean of its pads' block centres in its
      home dimension (the one with most pads), recomputed on every join and leave
      (`computeCenter`); every pad carries a copy (`PadFace.networkCenter`) and a pad is in reach
      when `LinkReach.reaches` says so. **Reach is the network's, fitted in its Energy Injector**
      (Symo, 2026-12-12: "the energy injector doesnt have to be in range the range is from all the
      pad's center, also we should make it so one can put in waay more upgrades, how many powers
      of 2 for in the same dimension infinite range? the unbound card should now be the across
      dimensions and infinite range one yes in the injector"). `logistics/LinkReach(upgrades,
      unbound)` is the one definition: `baseRange` (16) doubled once per range upgrade, a full slot
      (`maxRangeUpgrades`, 21: 16 << 21 is past the world border) the whole home dimension, the
      Unbound Link Card every dimension and every distance, one card a network
      (`hasOtherCard`). The injector holds the two slots (`EnergyInjectorBlockEntity.linkUpgrades`,
      shown in its window beside the energy upgrade, crouch-use goes in through
      `LinkUpgradeItem`); the network keeps each injector's fitting in its save (`fittings`, keys
      `Range`/`Unbound` in the injector entry), so an unloaded injector still counts, and the best
      of them is its reach (`LinkReach.best`), sent to every pad through `setNetworkInfo`. An
      injector never pulls on the centre and needs no reach itself. A pad's upgrade slots 0 and 1
      are retired: they take nothing and are not shown, and what an older pad still holds there
      drops with it (`aPadGivesBackTheRangeUpgradesItHeldBeforeReachWasTheNetworks`); the tier
      stays slot 2 so a save keeps it. Gates `anInjectorsRangeUpgradesDoubleTheReachOfEveryPadOnItsNetwork`,
      `everyRangeUpgradeDoublesTheReachAndOnlyTheCardLeavesTheDimension`,
      `aNetworkTakesOnlyOneUnboundCard`, `rangeUpgradesAndTheCardGoInTheNetworksInjectorByHand`,
      `breakingAnInjectorDropsItsReachAndTheNetworkLosesIt`, and the reach line of
      `aNetworkComesBackFromItsSaveAsItWas`. A pad works out whether it is in reach ONCE and
      keeps the answer (`PadFace.inReach`, asked by every mover for every pad on every pass)
      until something it is worked out from changes: `setNetworkInfo` (the reach and the centre
      arrive together, on a refit and on every join and leave), `setNetworkId`, `load`, and a
      config reload (`ServerConfig.generation`, since `baseRange` and `maxRangeUpgrades` are
      config). Gate `aPadsReachFollowsTheInjectorAndTheCentreTheMomentEitherMoves` (a far pad on
      the FIELD template out, in with one upgrade, out without it, in when a corner pad leaves,
      out when it joins again; red with the invalidation in `setNetworkInfo` taken out).
    - **A held tool shows the network in the world** (`LinkOverlayRenderer`,
      `RenderLevelStageEvent.AFTER_TRANSLUCENT_BLOCKS`, see-through line render type in
      `ModRenderTypes`): a box round every loaded pad AND injector through walls, its network
      name, the centre and a line from it to each pad (injectors get a box and a name, never a
      line: they are not part of the reach), and for every distinct `range()` among the pads
      seen whose network does not reach its whole dimension a globe of lines round the centre (six meridians, five parallels, `sphere`) with a
      reach label at the top: the sphere a pad has to stand inside (Symo: "we also need to render
      the maxrange of the Ports"). **The globe is always depth-tested** (`RenderType.lines()`,
      ended before the depth test goes off; its text through `SOLID_TEXT`, a buffer source of its
      own, because the shared one is ended with the test off): three circles through walls "make
      me real dizzy since they are on my screen at all times". What is drawn is four switches in
      the CLIENT config (`ClientConfig.OVERLAY_PADS/LINES/REACH/THROUGH_WALLS`, saved on flip),
      opened by crouch-using the tool (`LinkingToolItem.use` and `onItemUseFirst`, client side
      only via `ClientHooks`, vanilla widgets in `LinkOverlayOptionsScreen`). Pads and injectors register themselves client-side on
      load (`LogicPadBlockEntity.clientPads`, `EnergyInjectorBlockEntity.clientInjectors`);
      never scan chunks for them. **Through walls needs `RenderSystem.disableDepthTest()` by
      hand** round the batches: NeoForge fires that stage inside the section-layer pass before the
      layer clears its state, so the depth test is still on, and `RenderStateShard.NO_DEPTH_TEST`
      is a shard that does nothing in setup. A see-through render type alone drew nothing behind
      a wall, and it took a client run to see it.
    - A pad holds no inventory, tank or buffer — it reads and writes the target through that
      block's own sided capability via `BlockCapabilityCache`, so a machine's face rules still
      apply and a pad never routes around them. A block update at that block drops the face's
      caches (`LogicPadBlockEntity.blockBehindChanged`), so a block that changes what it hands
      out with its state and never invalidates (Dank Storage's dock) is asked again
      (`pack-compat-run.md`, "the Dank dock").
    - **In, Out and Push each have their own redstone mode** (`PadAction`,
      `PadChannel.redstoneMode(action)`, save keys `RedstoneIn`, `RedstoneOut`, `RedstonePush`,
      the mode's ordinal). `canRun(action)` is the one question: the receivers and a redstone
      receiver ask In's, the timed senders and a redstone reader Out's, the push door and a whole
      pattern Push's (`PadFace.pushesOn`). A fresh link: In `ALWAYS` ("Ignored"), Out
      `WITH_SIGNAL` ("Needs a signal", since 2026-12-19; `WITHOUT_SIGNAL` before), Push
      `ALWAYS` (since 2026-12-23; `WITHOUT_SIGNAL` before, and a pad placed before keeps it, since
      a save names the mode of every action), all three `ALWAYS` on the
      redstone kind, where a signal is the thing carried; `PadAction.startsWith` is the one place.
      Symo, 2026-12-15: "redstone signal needs to be settable for each action (In, Out, Push) not
      all for 1 (Out and Push are defaulted to redstone off". Until 2026-12-16 a link had ONE
      mode for everything it did, default `ALWAYS`. "Redstone off" read as "Needs no signal" is
      the agent's reading, and wrong for both. What it costs: a fresh sender sends nothing until a signal reaches
      the pad's own block or Out is set to Ignored, and it wears the bright red corners until
      then (`PadLook`). Fifty-five rig lines set Out to Ignored for that reason.
      In the window: a torch button under each role (the torch, and a chip with the mode's
      picture on its colour; unlit while the role is off, the mode kept), a left click one on,
      a right click one back. Gate `inOutAndPushEachHaveTheirOwnRedstoneModeAndAFreshPadStartsWithThem`,
      green on its first run and then red three ways: `startsWith` returning `ALWAYS`, the push
      door asking Out's mode, the receivers asking Out's mode. Its line on a fresh Push was red
      with the old `startsWith` on 2026-12-23.
    - **Four spreads** (`Distribution`, the SENDING pad's own per channel per kind since
      2026-12-16: `PadChannel.distribution`, save key `Spread`, the ordinal; a cycling button of
      four, which is the cap, settable before the pad is on a network). Symo's pick: "Per sending
      pad", "yes spread per Pad"; before, it was the network channel's (`ChannelSettings`), two
      senders on a channel could not differ and the overview listed it. Where it is read, which
      is where a mutation has to go: the timed pass (`LinkNetworkManager`, the senders' loop),
      `LinkNetworkManager.receiversFor` (the ORDER of a push's receivers: round robin and random
      are decided there, and a push made nearest-first in `PadFace.pushItems` alone leaves them
      green), `PadFace.push*` (the share of an even split) and `WholePush`. Gate
      `twoSendersOnOneChannelEachSpreadTheirOwnWay`. The modes: nearest-first (default), round robin (each send whole to the next in line),
      random (whole to one it rolled) and even split (a share to every receiver, the only one
      that costs an insert per receiver). The roll and the step happen on the REAL push, a
      simulated one only peeks (`PadChannel.takeTurn` / `peekTurn` / `takeRandomTurn`). The enum's order is
      the order shown (nearest first, round robin, random, even split): it was reordered on
      2026-12-16 while no world was kept (`frozen_since` empty), and since the save writes the
      ordinal it is never reordered again after the freeze (`.claude/rules/saves.md`, HAZARD "a save key keeps
      its type"). Symo's naming: "round robin" is
      what every other mod means by it, "even split" is what ours used to call that.
    - **Priority decides before the spread, under every spread** (2026-12-21, Symo's pick
      "Priority first"). The comment on `Distribution` always said so and it held for Nearest
      first only: `receiversFor` rotated the WHOLE sorted list for Round robin and Even split
      and Random rolled over all of it, so a receiver at priority 0 got its turn while one at
      5 had room. Found by the readers who checked the guide against the code on 2026-12-20;
      nobody had reported it and no test asked. Now `LinkNetworkManager.sortReceivers` hands
      back a `logistics/Receivers` (the faces and their priorities, the ends of each run of
      equal priority worked out once), `Receivers.turned(turn)` is a view that turns each run
      in itself, and a sender's turn is `PadChannel.takeTurn()` (a counter, the list takes it
      modulo each run's length). Round robin and Random therefore reach a lower priority only
      behind every receiver above it, exactly as Nearest first does. Even split needs more,
      because it stops at a share: see the next entry. A whole pattern (`WholePush.push`) sorts the
      machines by the best priority among their receivers and plans run by run. What it does not do:
      setting a priority does not itself drop a cached
      list (the menu's `afterChange` touches the network, which does). Gates
      `PadPriorityTests` and three cases in `PatternPushTests`; red on 2026-12-20 before the
      change (18 of the 21 new tests, each with its own message), and by mutation after it:
      `Split.reaches` never going a priority down ("Expected the sender has sent all 16 to be
      0, but was 8"), `Receivers.Turned.size()` ending at the first run (the same line under
      Round robin), a `break` after the first run in `WholePush.push` ("the second goes while
      the furnace above is busy"). The old test of the cursor
      (`theRoundRobinCursorWalksTheQueue`) was rewritten to the turn: its expectation changed
      on purpose.
    - **Even split hands a full receiver's share on in the same send** (2026-12-23, his "spawner
      siphon is full of energy while the crystal charger is empty"). A share was what is on offer
      over the number of receivers, given once: with one charger that had room among nine full
      crystals' machines the charger got a tenth of the pad's rate and the siphon stayed full.
      `logistics/Turns` is the order a mover walks its receivers in: under Even split a round
      gives every receiver of a run its share, the next round shares what is left among those that
      took all they were offered, at most `ROUNDS` (4) rounds, and only then the next priority's
      run. A receiver that took less than its share is out for that send, so a full one is asked
      once a send, as before. The other spreads are one walk. All eight loops of `LinkTransfer`
      go through it. Gate `SpreadTests` (every kind, by the timed pass and through the door; one
      hungry among full ones gets it all, equals still share evenly), red on the old code and
      again with `ROUNDS = 1`.
    - **Even split shares what is on offer, not the budget.** A pass with room for 160 items and
      a chest holding 64 must not hand all 64 to the first receiver; the share comes from
      `min(budget, available)`. Same in all three movers.
    - **A mover trusts the block at either end for one call, and no further** (`LinkTransfer`,
      `ForeignInventoryTests`; the story is `pads-and-foreign-inventories.md`). Items go one
      destination slot at a time (`hand`): the slot is asked what it would take, exactly that
      comes out of the source and goes into that same slot; a simulation is never summed over
      the slots of a block. A source slot is asked again while the receivers took all it gave,
      because a deep slot hands out a stack a call. What a receiver promised and then refused
      goes back into the slot it came from, then anywhere in that block, then on the floor at
      the sending pad (`giveBack`, `PadFace.spill`); never nowhere. Fluids go tank by tank
      (`sendFluid`), every drain **by `FluidStack`** rather than by amount so a block with two
      fluids cannot hand back the wrong one; a block that shows no tank is still asked with a
      plain drain. Keep counts in longs (`countOf/amountOf`). A REAL push through the door uses
      the plain slot-walk (`insert`): the stack is the pusher's and what does not fit is handed
      back in the same call. A SIMULATED push is a promise the pusher will act on, so it is one
      slot's answer per block (`promise`), a block reached through two pads is asked once (the
      `asked` set in `pushItems/pushFluid/pushEnergy`) and a pad stops at the first channel
      that promised: two simulated answers about one block count the same room twice.
    - **A pad that comes off drops itself and everything it held** (`PadLifecycleTests`; the
      story is `pad-breaking-and-drops.md`). `LogicPadBlock.updateShape` only decides the state
      (the block without the face whose host became air, or air); the consequences are in
      `onRemove`, server-side: block gone, every face leaves its network and
      `dropContents`; block still there, each lost face goes through `LogicPadBlockEntity.
      removeFace` (leaves the network, drops its filters and upgrades) and one pad is popped.
      The loot table gives a pad per face (`ModBlockLootProvider.aPadForEveryFace`). Never
      take a face out of the block entity in `updateShape`: it runs before anything drops, and
      on the client for a break the server may refuse. The block is a `SimpleWaterloggedBlock`
      and that is what keeps running water from taking the plate with it.
    - **A host swapped for another block takes the pad off when the pad had something to move
      and the new block offers nothing** (Symo: "make it drop"; eight tests in
      `PadLifecycleTests`, the story and the two conditions in `pad-breaking-and-drops.md`).
      `PadFace` keeps the host's `Block` and a sticky `served` flag, both saved;
      `updateShape` schedules a block tick `SETTLE_TICKS` later for a host that is another
      block now, and `LogicPadBlock.tick` removes each face whose `lostItsHost()` is true,
      through `onRemove` like any other loss. Air and anything replaceable is nothing to stand
      on at all (`nothingToStandOn`): off at once, and no pad is placed against it. Never
      decide a swap in `neighborChanged`: its old block is the lever's as often as the host's.
    - **A pad and a network come back from a save as they were** (`aPadComesBackFromItsSaveAsItWas`,
      `aNetworkComesBackFromItsSaveAsItWas`: every per-link setting, the placer, filters and
      upgrades; a network's name, owner, colour, channel kinds, sharing, members and
      labels), and a pad whose chunk went and came back sends again (`onLoad` → `refresh`,
      `setRemoved` → `unloaded`; nothing is sent to a pad that is not loaded).
    - Filter slots are ghosts: `mayPlace`/`mayPickup` false plus a `clicked()` override that
      copies the carried stack. Never let a vanilla move path touch them.
