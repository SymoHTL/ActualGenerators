---
name: generators-and-machines
description: "Resonance Crusher, Surge Bank, Crystal Charger, Flux Crystals and the Coupler, the item-hosted-menu trap, and the per-generator implementation notes"
metadata:
  type: project
---

# Generators and machines

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

- Machine concepts stay novel too: Resonance Crusher (frequency-tuned ore processing, tune 1×/ore,
  rides config card), Surge Bank (burst multiblock storage, idle leak) vs Crystal Charger
  (FE⇄Flux Crystal items; craftable-ingredient energy). The Field Projector of the early README
  (holographic farm zones) was never built and came out on 2026-12-12 (Symo: "remove it idk what it
  even supposed to be").
  - Flux Crystals = FIVE items of one class (`FluxCrystalItem`; Symo, 2026-12-18: "battery
    chemistries i want", his picks in `design/battery-chemistries.md`; since 2026-12-23 five, his
    picks "5, with Silver" and "4x" in `design/world-storage-tools.md` section 7): the Lead
    (2,000,000 FE at 20,000 FE/t), Nickel (8M), Silver (32M), Lithium (128M) and Darmstadtium Flux
    Crystal (512M at 5,120,000 FE/t), each four times the one before in size and rate and crafted
    out of two of it, each with its own config section (named like the item; `ModItems.fluxCrystals()`
    lists them smallest first). From 2026-12-18 to 2026-12-23 there were three, ten times a step
    from 5,000,000 FE. A config file of those days keeps its three numbers and gets the two new
    sections beside them, so its Nickel crystal (50M) holds more than its Silver one (32M) until
    the old three are set to today's by hand. Until 2026-12-18 there was ONE (`flux_crystal`, 5,000,000 FE), and
    the class answered `capacity()` for all of them: the Charger's need, the Coupler's bar and
    the capability each called it. The static went, so the build would not compile until every
    one of those named a stack (`FluxCrystalItem.capacity(stack)`, `transferRate(stack)`), and
    `setEnergy` clamps to the stack's own top. Gate `FluxCrystalTests`, a walk over the registry.
    What follows from the sizes, not picked by anyone: a bare Charger (100,000 FE/t) takes 20 /
    80 / 320 / 1,280 / 5,120 ticks over one of them, smallest first; a fitted one (50,000,000 FE/t)
    fills ten Lead (its most at once), six Nickel or one Silver crystal a tick, a Lithium one in 3
    ticks and a Darmstadtium one in 11; a Charger's lot is
    one kind (a finished crystal of another kind in the output slot is `Halt.NO_ROOM`), and the
    Coupler's output slot holds empties of one kind (another kind there leaves the spent crystal
    in the working slot and the coupler stopped).
    Each exposes the standard FE ITEM capability (fixed capacity) → any mod's
    battery slot/charger works with them; never a proprietary cell. Capability active only at
    stack size 1 (battery-item convention); full & empty states have identical components so each
    stacks. A crystal in a crafting grid is used up, charged or not: the milk-bucket remainder (a
    charged one handed back empty) went on 2026-12-12, since no recipe spends charge and it made
    the Flux Coupler's crystal free when charged (gate
    `CraftingTests.aRecipeOfOursGivesNothingOfOursBackButAWornTool`).
    Crystal Charger = charge/discharge + accepts partials to normalize them.
    AE2 works natively: export bus feeds it furnace-style, processing pattern empty→full =
    autocraftable energy. NO AE2 integration code.
    Crystals OPTIONAL always — energy transport = Logic Pads; crystals never required as medium.
    Charger works ONE crystal at a time while its rate is under a crystal a tick, and past that
    as many as the rate fills in a tick, up to `crystalsAtOnce` (10; Symo 2026-12-15, "crystal
    charger fitted rate needs to be 10x": a full energy slot went from one crystal a tick to ten,
    gate `CrystalChargerTests.aFittedChargerFillsTenCrystalsATick`). A lot is crystals of one
    stack, so one charge and one component; a step is a whole multiple of the lot's count, so each
    crystal's charge is exact. Its buffer went from 8M to 16M FE bare (144M fitted) with it: ten
    crystals were 50M FE a tick then, and 72M fitted held under two ticks of that, so the balance meter
    (pinned at half) read the row as clipped. Each lot comes out as it finishes, so a stack trickles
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
- Generator implementation notes:
  - Spawner Siphon reads generic `BaseSpawner` stats (delays, counts) — never hardcode vanilla
    values, so Apothic Spawners upgrades raise FE output for free. Siphons on one spawner share
    it: each is paid the spawner's worth divided by the siphons on it (six were each paid in
    full until 2026-12-12).
  - The Photovore eats as its placer (`KEY_PLACER`): a fake player standing in for the placer
    must be allowed to break the light (`mayInteract`, the break event), so a claim keeps its
    torches. The Impact Dynamo salvages nothing vanilla would not drop
    (`FallingBlockEntity.cancelDrop`: suspicious sand and gravel, an anvil that broke) and saves
    its warm window. The Tesla Array is paid weather only where its dimension has weather.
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
    An operation's lot is fixed when it starts (`KEY_LOT`): a slot filled near the end used to
    finish the whole batch for what one ore paid.
    Bonus yield is a config permille, never a recipe field: recipes say what a material *is*,
    config says what it is *worth*. Batch room must reserve the bonus too (`result + 1` per item)
    or a full slot loses items. Progress is keyed to the recipe id — swapping the input resets it,
    or a cheap crush would finish an expensive one.
    The list leaves with the block on its item (`ModDataComponents.CALIBRATIONS`). Until 2026-12-23 it did
    not: README and the class's own comment said a calibration survives being broken, no test asked, and every
    crusher that was moved calibrated again. An acceptance judge read the README against the save code and
    found it. Gate `ResonanceCrusherTests.aCrusherTakenUpStillKnowsItsMaterials`.
