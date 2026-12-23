---
name: machine-framework
description: "The chassis every machine shares: sides and auto flags, upgrades and tiers, one operation a tick, slot sizing and spills, bulk auto-transfer (a source slot asked again while the other side takes all it gave), the own-pass reading of what a machine hands on (OwnPassTests), and what shipped wrong on the way"
metadata:
  type: project
---

# The machine framework

Moved verbatim out of CLAUDE.md on 2026-09-13. LIVING: when the code it describes changes, this file changes in the same commit. The rules distilled from it stand in `.claude/rules/` beside their gates; this is the map and the story.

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
    NETHERITE/ULTIMATE, `TierUpgradeItem`, one per block in `MachineBlockEntity.tierSlot`): speed × and
    batch × at a FLAT FE per operation — the tier multiplies OUTSIDE the superlinear term
    (`currentEnergyPerTick`), so FE/t rises linearly with it like batch, never like speed.
    Mekanism's installer, Symo's ask. Netherite's "3 slots" is batch ×3: one op a tick, never a
    second line. **The ladder tops out exactly at one operation a tick**: netherite is x12
    speed, so with every speed and overclock upgrade (x9) a machine stands at 108 against a
    hundred-tick recipe and saturates -- Mekanism's ultimate factory does one item a tick per
    slot and ours does one operation a tick at a batch of 27 (Symo's ask, 2026-09-07). Ultimate
    (Symo, 2026-12-11: "yes new upgrade, ultimate", for machines, pads and hatches alike) is the
    netherite rung and a Nether Star: netherite's x12 speed and batch x6. It shipped first at
    x16 / x4, and the balance row showed the extra speed bought nothing past one operation a
    tick while its FE was still paid (51,840 FE an item against netherite's ~38k); Symo: "if
    speed isnt the right lever we have to increase the batch". Ticks
    are whole, so a tier that does not divide a recipe evenly overpays by up to one tick's FE,
    and the flat-price gametest allows that much and no more. The crusher's base went 120 to
    40 FE/t when the ladder went up, so the top of it still costs about a million FE/t --
    Symo's stated ceiling -- for three times the throughput: 38k FE an item against Mekanism
    ultimate's ~43k. Processing machines only (`acceptsTier()`, Crusher true; generators, Surge Bank,
    Charger, Injector refuse). Crouch-use swaps a higher tier in and hands the old one back; lower
    or equal is refused. Ladder recipe: four of the material round the rung below, iron round a
    Machine Casing. Every number is a config list per tier (`ServerConfig.tierValue`).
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
  - **Progress is a share of the whole operation, never a count of ticks**
    (`MachineBlockEntity.WHOLE_OPERATION` = 100,000,000 parts; each tick adds
    `tickOf(baseTicks)`, a tick's share at the speed the machine runs THEN, and pays that tick's
    rate; `shareDone` is what the arrow shows). Speed upgrades can go in or out halfway; a count
    of ticks against a length worked out again from the new speed jumped the progress and paid
    the old rate for the new share (`knowledge/review-2026-12-12.md`). A lot that only has its
    delivery left is `progress = WHOLE_OPERATION`. Gate: `SpeedSwapTests`, whose walker is red
    for a machine that takes speed and has no swap test.
  - Past 1 op/tick, extra speed is wasted; only Stack upgrades raise throughput. Surface saturation
    in GUIs (`isSpeedSaturated`) so players don't pay quadratic energy for nothing.
  - NEVER loop N operations in a tick, and NEVER add parallel processing lines (Mekanism-factory
    style): both multiply recipe lookups, capability lookups, slot scans and sync payload.
    One batched op is O(1) regardless of batch size.
  - Batch cap bounds worst-case per-tick cost per machine — keep it capped.
  - **Slots hold `slotOperations` operations' worth (config, default 8), rounded up to whole
    stacks** (`MachineItemHandler`, limit = `slotOperations × maxBatch × per-batch-item count` up to
    the next multiple of 64; "why does the block place/breaker thingy stack items to 72?", then
    "Whole stacks", Symo, 2026-12-23); the crusher sizes from its loaded recipes, result + 1 for the bonus). Two would cover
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
    The same holds for another mod's call: the item handler's contract says `extractItem` returns
    no more than the item's stack, and until 2026-12-13 a face (`SidedItemHandler`) handed out
    the whole slot, 1,024 cobblestone a call from a netherite hatch, to any mod that asked for
    everything and then dropped or slotted it. A face now hands out a stack a call; the machine's
    own work and its own pass (`Movers` over `autoOutputHandler`) read the slots behind it uncapped, and every mover of ours (`Movers`,
    `LinkTransfer`, `HatchIntake`) already asked a slot again while the other side took all, so
    nothing of ours moves less (gate `noFaceOfOursHandsOutMoreThanAStackACall`, found by reading
    NeoForge's `IItemHandler` javadoc while checking a Create funnel on a fitted crusher).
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
  - **A door whose other side takes a tick's worth a tick is served every tick**
    (`machine/PerTickDoors`, 2026-12-12). A cable network (Mekanism's universal cable) takes its
    rate per TICK, not per call: the pass's first call filled it and the next nine were refused,
    so every face and every energy hatch gave a cable exactly a tenth of its rate. A Surge Bank
    into a basic universal cable delivered 330 of its 3,200 FE/t; the class test
    (`PerTickStoreTests`, every machine face both ways and both energy hatches, against the
    stand-in `ForeignInventories.Cable`) read 10 % on all 22 doors. The hurry did not catch it:
    it fires only on a tick a machine worked with its buffer near an edge, and the Surge Bank
    never works. A door whose other side took some and then refused while ours could go on gets
    ONE call of one tick's budget on every tick, in the pass and between passes, until a tick
    moves nothing; a receiver that takes every call never enters, a full one stays one tick.
    Not saved: the next pass finds it again. A multiblock keeps the list of its hatches in that
    state (`everyTickHatches`) so a tick between passes walks only those. Cost: one capability
    call a tick per such door, what the cable beside it spends on its own tick.
    The same was true of a hatch's items and fluid (2026-12-13): against a belt or a pipe that
    takes or gives a tick's worth a tick (`ForeignInventories.Belt`, `.Pipe`) an item output
    hatch, an item input hatch and both fluid hatches each read 10 %; now 100 %. For them the
    door's tick is one pass of that door (`HatchBlockEntity.itemsThrough`, `fluidThrough`): the
    other side stopped when it took some and ours still holds some, or gave some and ours
    still has room. The cost there is a pass of one door a tick, which for a netherite item
    hatch is every slot asked once. A machine's own item faces needed nothing: between two
    belts the slot hurry keeps the crusher and the charger busy every tick, and with the hurry
    turned off they worked 41 and 40 % (`OwnPassTests`, `...RunsBetweenBelts`).
    The Surge Bank's Mekanism reading first came out at 2,912 of 3,200 FE/t: the bank is placed
    empty, its first pass ran out of power before the cable stopped taking, so the door was found
    one pass later and those nine ticks fell in the window. A door that misses one tick and is
    kept for a second did not change it; the rig now reads the line 40 ticks later, at 3,200.
  - **A source slot is asked again while the other side took all it gave** (`machine/Movers`,
    2026-12-12, the same rule the pads have had since 2026-12-08). Most handlers hand out a
    stack a call (`ItemStackHandler`, a drawer, a stack-upgraded chest), so one ask a slot a
    pass took 64 items a pass out of a drawer. A face machine hid it: its slot hurry asks for a
    pass every tick, and 64 a tick feeds even the fitted crusher's 54. A hatch has no slot
    hurry, and out of a drawer the largest Electric Blast Furnace ran lots of 44 where it takes
    1,575, the largest Refinery 69 of 2,025. `ASKS_PER_SLOT` (256) bounds a pass for an item
    that stacks to one; one side of every call is ours and finite, so the loop ends without it
    too. Cost: one more simulated extract a slot a pass for a chest; for a drawer, one ask per
    stack the other side had room for.
  - **What a machine hands on by its own pass is read like its energy** (`gametest/OwnPassTests`,
    the item and fluid half of the `push` / `pull` reading in `energy-and-balance.md`): every
    machine that moves items or fluids, fitted, fed out of ONE deep slot that hands out a stack
    a call and emptied into a store that never fills, nothing but its own faces or its hatches'
    own pass moving anything, the buffer held at half. Red under nine worked ticks in ten, for a
    multiblock under nine tenths of `maxBatch()` as its average lot, and for a store that gave
    or got nothing. `everyMachineThatMovesThingsHasAnOwnPassTest` walks the registry: a machine
    with an item face, or a controller that takes an item or fluid hatch, needs
    `<id>RunsOnItsOwnPass`; the Tesla Array is the one exemption (its only such door is the
    seeding water, once a cooldown), and the walker is red when it gains another. The rows are
    `[balance] <id> own` in the table. The reading's own trap: the tick a lot is delivered has
    worked and holds no lot, and averaged in it read every full lot as 92 % (19 lots of exactly
    1,125 Polymer read "1,035 of 1,125"); the lot is averaged over the ticks one runs.
    Seen red on 2026-12-12 with the old one-ask mover: "electric_blast_furnace fitted ran lots of
    44 on average where it takes 1575, fed by nothing but its hatches' own pull (under 90 %)",
    and the Refinery's 69 of 2,025. Mutations the same day, each red with its own message:
    `requestAutoIo()` out of `hurryTransferIfSlotsAreTight` ("resonance_crusher fitted worked
    on 160 of 200 ticks"); the hatch's item and fluid pull off (all five controllers, "the
    store past the hatch ... gave nothing by the hatch's own pass"); the push off at the faces
    and in the hatches (ten readings, "handed nothing" / "got nothing", the dynamo 0 of 100);
    a reading renamed (the walker: "impact_dynamo moves items and has no own-pass test"). With
    the push dead at every face and hatch, nothing else among the 393 tests went red.
