package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.generator.CorrosionCellBlockEntity;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlockEntity;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.generator.HeatPockets;
import dev.symo.actualgenerators.generator.HydrostaticGeneratorBlockEntity;
import dev.symo.actualgenerators.generator.ImpactDynamoBlockEntity;
import dev.symo.actualgenerators.generator.PhotovoreBlockEntity;
import dev.symo.actualgenerators.generator.SpawnerSiphonBlockEntity;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.generator.TeslaShape;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.CrystalChargerBlockEntity;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.SurgeBankBlockEntity;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

/**
 * What every machine is worth in FE per tick, measured in world and logged as one table.
 *
 * <p>These are balance readings rather than rules. Each machine is run twice — bare, and with
 * every upgrade it accepts plus the top tier if it takes one — and both rows go into the gametest
 * log behind {@code [balance]}. Grep that word out of a run and the whole table is in one place,
 * which is what makes retuning a config number a five-minute job rather than an afternoon of
 * placing blocks.
 *
 * <p>The measurement is the same everywhere: hold the buffer at half full, and count what the
 * machine put into it or took out of it each tick. Nothing ever fills up or starves, so the
 * reading is the machine's own rate rather than its buffer's; positive is made, negative is spent.
 * Inputs are topped up, outputs emptied and the idle back-off cleared every tick for the same
 * reason, and the overclock ramp is held at the top so a generator is read at its rating rather
 * than part way up its warm-up.
 *
 * <p>Every machine is rebuilt between the two readings, and each reading settles before it counts.
 * Both matter: a machine commits its batch up front and keeps it, so a cell that started a
 * twenty-second stage while bare would spend the whole fitted window still being paid for one
 * item. That is exactly the trap the first version of this fell into — it read a fully fitted
 * Corrosion Cell at a ninth of its rate.
 *
 * <p>A held buffer says what a machine makes and nothing about what leaves it, so every per-tick
 * row is read a third time with the buffer left alone: the fitted machine beside a store that
 * never fills (or never runs out), its own door open, and the count is what arrived there by the
 * machine's own push or pull. That row must reach nine tenths of the metered figure, or of the
 * door's rate where the door is the smaller. A Tesla Array under its own storm made twenty times
 * its clear rating and handed on seven hundredths of it, for three months, behind a table that
 * only ever held the buffer. A reading whose buffer sat on its ceiling or its floor is refused
 * as well ({@link Meter#clipped()}): it measured the buffer.
 *
 * <p>The third reading is only as hard as the buffers the config ships with, and with roomy ones
 * it would stay green with the mechanisms behind it gone. So the same machine is read a fourth
 * and a fifth time AT the edge of its buffer ({@link Edge}), and each logs an {@code edge} row:
 * held a tick and a half of work from the edge with its door open it must work nine ticks in
 * ten, and a generator stopped on a full buffer must work on the tick after something drew
 * from it through its door, a consumer stopped on an empty one on the tick after something
 * put power in.
 *
 * <p>The assertions are only that a machine still makes or still spends power, and that what it
 * makes arrives. The numbers themselves are for reading: asserting on them would mean editing
 * this file every time a balance value moves, which is the opposite of the point.
 *
 * <p>Machines paid in lumps rather than per tick — the Impact Dynamo's landings, the Energy
 * Injector's per-item toll — have no honest FE/t, so they log what they are actually worth
 * instead. So do the two blocks that only hold power.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class EnergyBalanceTests {
    private static final String PLATFORM = "platform";
    private static final String TOWER = "tower";
    private static final String ARENA = "arena";

    private static final BlockPos MACHINE = new BlockPos(2, 1, 2);
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final String FIELD = "field";
    /** 34 by 7 by 35: the largest collider is thirty-one across. */
    private static final String RING = "ring";
    /** The middle of the field template's floor: an array is laid out round its centre. */
    private static final BlockPos FIELD_CENTRE = new BlockPos(12, 1, 12);

    /** Ticks each reading averages over. Long enough to cover a slot pass, short enough to be free. */
    private static final int WINDOW = 40;

    /** Ticks a machine is left running before its reading starts, so nothing half-finished is counted. */
    private static final int SETTLE = 30;

    /**
     * Ticks the third reading runs at the least: ten transfer passes at the interval the config
     * ships with, so a pass more or less in the window cannot move the figure.
     */
    private static final int THROUGH = 100;

    /**
     * Ticks the fourth reading holds the buffer a tick and a half of work from its edge: six
     * transfer passes at the interval the config ships with. A machine that waits for the pass
     * works on two of every ten of them.
     */
    private static final int TIGHT = 60;

    /** Ticks of the sixth reading: a few for the machine to stop, then more than a second of standing still. */
    private static final int STILL = 26;
    /** Draws (a generator) or fills (a consumer) the fifth reading makes at the edge, and the ticks between. */
    private static final int DRAINS = 10;
    private static final int DRAIN_EVERY = 5;

    /** The energy output hatch of a furnace row: the middle of the east wall, a face to the open. */
    private static final BlockPos FURNACE_DOOR = CORNER.offset(2, 4, 1);

    /** The crusher's own recipe, taught to it so the reading is a steady run rather than a calibration. */
    private static final String IRON_RECIPE = "actualgenerators:crushing/iron_ore";

    /** What a fully modified Apotheosis spawner reads: mobs a wave, and ticks between waves. */
    private static final int MODIFIED_SPAWN_COUNT = 16;
    private static final int MODIFIED_DELAY = 10;

    /** A pocket no plate can drink dry inside a test. */
    static final long POCKET = 50_000_000L;

    private EnergyBalanceTests() {
    }

    // ------------------------------------------------------------------ generators

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void corrosionCellRate(GameTestHelper helper) {
        Supplier<CorrosionCellBlockEntity> cell = () -> at(helper, MACHINE, CorrosionCellBlockEntity.class);
        Rig rig = corrosionCell(helper, MACHINE);

        measure(helper, helper.startSequence().thenExecute(rig.surround()),
                "corrosion_cell", WINDOW, cell::get, rig.place(), rig.upkeep(),
                rate -> "copper blocks, " + perItem(rate,
                        cell.get().maxBatch(), cell.get().ticksForOperation(cell.get().baseTicksPerStage())),
                Expect.MAKES, below(helper, MACHINE, Expect.MAKES))
                .thenSucceed();
    }

    @GameTest(template = TOWER, timeoutTicks = 600)
    public static void hydrostaticGeneratorRate(GameTestHelper helper) {
        Supplier<HydrostaticGeneratorBlockEntity> generator =
                () -> at(helper, MACHINE, HydrostaticGeneratorBlockEntity.class);
        Rig rig = hydrostatic(helper, MACHINE);

        measure(helper, helper.startSequence().thenExecute(rig.surround()),
                "hydrostatic_generator", WINDOW, generator::get, rig.place(), rig.upkeep(),
                rate -> generator.get().columnHeight() + " blocks of still water above",
                Expect.MAKES, below(helper, MACHINE, Expect.MAKES))
                .thenSucceed();
    }

    /**
     * The Photovore is paid a meal at a time, so its window is several meals long rather than a
     * few ticks: at the bottom of the ladder one meal takes two hundred ticks.
     */
    @GameTest(template = TOWER, timeoutTicks = 1600)
    public static void photovoreRate(GameTestHelper helper) {
        Supplier<PhotovoreBlockEntity> photovore = () -> at(helper, MACHINE, PhotovoreBlockEntity.class);
        List<BlockPos> pantry = pantry(MACHINE);
        Rig rig = photovore(helper, MACHINE);

        measure(helper, helper.startSequence().thenExecute(rig.surround()),
                "photovore", 400, photovore::get, rig.place(), rig.upkeep(),
                rate -> "glowstone all round it, " + pantry.size()
                        + " blocks kept stocked, averaged over meals",
                Expect.MAKES, below(helper, MACHINE, Expect.MAKES))
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void spawnerSiphonRate(GameTestHelper helper) {
        Supplier<SpawnerSiphonBlockEntity> siphon = () -> at(helper, MACHINE, SpawnerSiphonBlockEntity.class);
        Rig rig = spawnerSiphon(helper, MACHINE, false);

        measure(helper, helper.startSequence().thenExecute(rig.surround()),
                "spawner_siphon", WINDOW, siphon::get, rig.place(), rig.upkeep(),
                rate -> "a vanilla spawner beside it, " + siphon.get().spawnCount() + " mobs every "
                        + siphon.get().averageDelay() + " ticks",
                Expect.MAKES, below(helper, MACHINE, Expect.MAKES))
                .thenSucceed();
    }

    /**
     * The same siphon on a spawner as strong as one a spawner mod can make it.
     *
     * <p>The siphon reads the spawn count and the delays off the spawner rather than assuming
     * vanilla's, which is the whole point of it: Apotheosis' modifiers raise one and cut the other
     * and no code here knows they exist. Apotheosis is not a dependency, so the rig writes the
     * numbers a fully modified spawner reads straight into a vanilla one. Change the two constants
     * and the row follows.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void spawnerSiphonOnAModifiedSpawnerRate(GameTestHelper helper) {
        Supplier<SpawnerSiphonBlockEntity> siphon = () -> at(helper, MACHINE, SpawnerSiphonBlockEntity.class);
        Rig rig = spawnerSiphon(helper, MACHINE, true);

        measure(helper, helper.startSequence().thenExecute(rig.surround()).thenIdle(60),
                "spawner_siphon_maxed", WINDOW, siphon::get, rig.place(), rig.upkeep(),
                rate -> "a fully modified spawner, " + siphon.get().spawnCount() + " mobs every "
                        + siphon.get().averageDelay() + " ticks",
                Expect.MAKES, below(helper, MACHINE, Expect.MAKES))
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void enchantmentCombustorRate(GameTestHelper helper) {
        Supplier<EnchantmentCombustorBlockEntity> combustor =
                () -> at(helper, MACHINE, EnchantmentCombustorBlockEntity.class);
        Rig rig = enchantmentCombustor(helper, MACHINE);

        measure(helper, helper.startSequence().thenExecute(rig.surround()),
                "enchantment_combustor", WINDOW, combustor::get, rig.place(), rig.upkeep(),
                rate -> "a stream of Sharpness V books, five levels each, "
                        + perItem(rate, 1, combustor.get().ticksForOperation(combustor.get().baseTicksPerItem())),
                Expect.MAKES, below(helper, MACHINE, Expect.MAKES))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ consumers

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void resonanceCrusherRate(GameTestHelper helper) {
        Supplier<ResonanceCrusherBlockEntity> crusher = () -> at(helper, MACHINE, ResonanceCrusherBlockEntity.class);
        Rig rig = resonanceCrusher(helper, MACHINE);

        measure(helper, helper.startSequence().thenExecute(rig.surround()),
                "resonance_crusher", WINDOW, crusher::get, rig.place(), rig.upkeep(),
                rate -> "iron ore, a known frequency, " + perItem(rate, crusher.get().maxBatch(),
                        crusher.get().ticksForOperation(crusher.get().baseTicksPerOperation())),
                Expect.SPENDS, below(helper, MACHINE, Expect.SPENDS))
                .thenSucceed();
    }

    /**
     * What a machine costs whose state changes from one tick to the next: a fitted crusher fed on
     * every other tick, so it works a tick, says it has no power the next, and is woken again.
     * Beside it the same crusher working every tick and standing still, and what a start or a
     * stop sent to every client near it until 2026-12-17. The figures are a reading, {@code [perf]}
     * rows; what is asserted is that the rig did start and stop on every tick and that none of
     * it asked the chunk to send the block.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aMachineThatStartsAndStopsEveryTickTellsNoClient(GameTestHelper helper) {
        Supplier<ResonanceCrusherBlockEntity> crusher = () -> at(helper, MACHINE, ResonanceCrusherBlockEntity.class);
        Rig rig = resonanceCrusher(helper, MACHINE);
        helper.startSequence()
                .thenExecute(() -> start(crusher, rig.place(), true))
                // What fitting it told its clients is sent and forgotten before the reading.
                .thenIdle(3)
                .thenExecute(() -> {
                    ResonanceCrusherBlockEntity machine = crusher.get();
                    ServerLevel level = helper.getLevel();
                    BlockPos at = machine.getBlockPos();
                    MachineEnergyStorage buffer = machine.energyStorage();
                    int warm = 2_000;
                    int ticks = 20_000;
                    long[] spent = new long[3];
                    int flips = 0;
                    int said = 0;
                    boolean toldWhileItFlapped = false;
                    // 0: power on every tick. 1: power on every other tick. 2: none, and nothing wakes it.
                    for (int way = 0; way < 3; way++) {
                        for (int tick = -warm; tick < ticks; tick++) {
                            boolean fed = way == 0 || way == 1 && (tick & 1) == 0;
                            buffer.setEnergy(fed ? buffer.capacity() : 0);
                            if (way != 2) {
                                rig.upkeep().run();
                                if (fed) {
                                    // What the buffer does itself when the power it was asked to wait for arrives.
                                    machine.wake();
                                }
                            }
                            boolean worked = machine.isWorking();
                            dev.symo.actualgenerators.machine.Halt why = machine.halt();
                            long before = System.nanoTime();
                            machine.serverTick(level, at, machine.getBlockState());
                            long took = System.nanoTime() - before;
                            if (tick >= 0) {
                                spent[way] += took;
                                if (way == 1) {
                                    flips += worked != machine.isWorking() ? 1 : 0;
                                    said += why != machine.halt() ? 1 : 0;
                                }
                            }
                        }
                        if (way == 1) {
                            toldWhileItFlapped = Told.queued(helper, at);
                        }
                    }
                    CompoundTag tag = machine.getUpdateTag(level.registryAccess());
                    java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                    try {
                        net.minecraft.nbt.NbtIo.write(tag, new java.io.DataOutputStream(bytes));
                    } catch (java.io.IOException e) {
                        throw new GameTestAssertException("the crusher's update tag cannot be written: " + e);
                    }
                    long start = System.nanoTime();
                    for (int packet = 0; packet < ticks; packet++) {
                        machine.getUpdatePacket();
                    }
                    long build = (System.nanoTime() - start) / ticks;
                    ActualGenerators.LOGGER.info("[perf] a fitted resonance crusher over {} ticks: {} ns a tick working every"
                                    + " tick, {} ns a tick fed on every other tick ({} starts and stops, the reason it"
                                    + " gives changed {} times), {} ns a tick standing still",
                            ticks, spent[0] / ticks, spent[1] / ticks, flips, said, spent[2] / ticks);
                    ActualGenerators.LOGGER.info("[perf] what a start or a stop once sent to every client near it:"
                                    + " the block and its save, {} bytes, {} ns to build; now nothing",
                            bytes.size(), build);
                    helper.assertTrue(flips >= ticks - 1, "the rig did not start and stop the crusher on every tick: "
                            + flips + " starts and stops in " + ticks + " ticks, it says " + machine.halt());
                    helper.assertFalse(toldWhileItFlapped, "a crusher that started and stopped " + flips
                            + " times asked its chunk to send its block: a machine that starts or stops tells no"
                            + " client (MachineBlockEntity.serverTick)");
                    level.sendBlockUpdated(at, machine.getBlockState(), machine.getBlockState(), Block.UPDATE_ALL);
                    helper.assertTrue(Told.queued(helper, at), "a block update sent at " + at.toShortString()
                            + " is not among what its chunk sends, so the line above read nothing");
                })
                .thenSucceed();
    }

    /**
     * A reason that cut work short stays said for a second after the machine works again, and
     * no longer: a machine that works one tick and is starved the next would have its status line
     * and Jade's blinking with it. One fitted
     * crusher on the server's own ticks: its power is cut for a tick and it says so on every
     * tick it works for the rest of {@code HALT_HOLD_TICKS} and says nothing after; cut short by
     * something else it says that, and by want of power again inside that hold the newer of the
     * two; and stopped for longer than the hold it says nothing on the tick it works again, so
     * what a player puts right shows at once.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aReasonThatCutWorkShortStaysSaidForASecondAndNoLonger(GameTestHelper helper) {
        Supplier<ResonanceCrusherBlockEntity> crusher = () -> at(helper, MACHINE, ResonanceCrusherBlockEntity.class);
        Rig rig = resonanceCrusher(helper, MACHINE);
        int hold = MachineBlockEntity.HALT_HOLD_TICKS;
        // Longer than the hold, and long enough that the stopped crusher has looked for work again once.
        int longStop = Math.max(hold, ServerConfig.idleRecheckTicks()) + 3;
        Held held = new Held(hold, longStop);
        helper.startSequence()
                .thenExecute(() -> start(crusher, rig.place(), true))
                .thenExecuteFor(2 * hold + longStop + 40, () -> held.tick(helper, crusher.get(), rig))
                .thenExecute(() -> helper.assertTrue(held.phase == Held.DONE, "the reading of a reason held for "
                        + hold + " ticks stopped at step " + held.phase + " of " + Held.DONE + ", where "
                        + held.waitsFor))
                .thenSucceed();
    }

    /**
     * The steps of {@link #aReasonThatCutWorkShortStaysSaidForASecondAndNoLonger}: one call a
     * tick, after the crusher's own tick, reading what that tick did and setting up the next.
     */
    private static final class Held {
        static final int WARM = 0;
        static final int CUT = 1;
        static final int SAID = 2;
        static final int STARVED = 3;
        static final int NEWER = 4;
        static final int CUT_AGAIN = 5;
        static final int NEWEST = 6;
        static final int LONG_CUT = 7;
        static final int LONG_STOP = 8;
        static final int AT_ONCE = 9;
        static final int DONE = 10;

        private final int hold;
        private final int longStop;
        int phase = WARM;
        String waitsFor = "the crusher had to work three ticks running";
        private int running;
        /** The game time of the stop under watch. */
        private long at;
        private Halt other = Halt.NONE;

        Held(int hold, int longStop) {
            this.hold = hold;
            this.longStop = longStop;
        }

        void tick(GameTestHelper helper, ResonanceCrusherBlockEntity machine, Rig rig) {
            long now = helper.getLevel().getGameTime();
            boolean power = true;
            boolean ore = true;
            switch (phase) {
                case WARM -> {
                    running = machine.isWorking() ? running + 1 : 0;
                    if (running >= 3) {
                        helper.assertTrue(machine.halt() == Halt.NONE,
                                "a crusher that has worked three ticks running says " + machine.halt());
                        power = false;
                        next(CUT, "the crusher, its buffer emptied, had to stop");
                    }
                }
                case CUT -> {
                    power = false;
                    if (!machine.isWorking()) {
                        at = now;
                        helper.assertTrue(machine.halt() == Halt.NO_POWER,
                                "a crusher stopped on an empty buffer says " + machine.halt());
                        power = true;
                        next(SAID, "the crusher, fed again, had to work through the hold and a tick past it");
                    }
                }
                case SAID -> {
                    works(helper, machine, now);
                    Halt wanted = now < at + hold ? Halt.NO_POWER : Halt.NONE;
                    helper.assertTrue(machine.halt() == wanted, String.format(Locale.ROOT,
                            "the crusher stopped for want of power for one tick and has worked on every tick since; "
                                    + "%d ticks after that stop it says %s and should say %s: a reason that cut work "
                                    + "short stays said for MachineBlockEntity.HALT_HOLD_TICKS = %d ticks after the "
                                    + "stop and no longer, or the status line of a machine that is fed on every "
                                    + "other tick blinks (MachineBlockEntity.halt)",
                            now - at, machine.halt(), wanted, hold));
                    if (now > at + hold) {
                        ore = false;
                        next(STARVED, "the crusher, its ore taken away, had to stop");
                    }
                }
                case STARVED -> {
                    ore = false;
                    if (!machine.isWorking()) {
                        at = now;
                        other = machine.halt();
                        helper.assertTrue(other != Halt.NONE && other != Halt.NO_POWER,
                                "a crusher stopped with nothing in it says " + other);
                        ore = true;
                        next(NEWER, "the crusher, given ore again, had to work");
                    }
                }
                case NEWER -> {
                    works(helper, machine, now);
                    helper.assertTrue(machine.halt() == other, "the crusher ran out of ore for a tick and on the tick"
                            + " it works again it says " + machine.halt() + ", not " + other);
                    power = false;
                    next(CUT_AGAIN, "the crusher, its buffer emptied a second time, had to stop");
                }
                case CUT_AGAIN -> {
                    power = false;
                    if (!machine.isWorking()) {
                        at = now;
                        power = true;
                        next(NEWEST, "the crusher, fed again, had to work");
                    }
                }
                case NEWEST -> {
                    works(helper, machine, now);
                    helper.assertTrue(machine.halt() == Halt.NO_POWER, "the crusher was cut short by " + other
                            + " and two ticks later by want of power, and working again it says " + machine.halt()
                            + ": the reason said is the one of the last stop");
                    power = false;
                    next(LONG_CUT, "the crusher, its buffer emptied a third time, had to stop");
                }
                case LONG_CUT -> {
                    power = false;
                    if (!machine.isWorking()) {
                        at = now;
                        next(LONG_STOP, "the crusher had to stand without power for " + longStop + " ticks");
                    }
                }
                case LONG_STOP -> {
                    power = now >= at + longStop;
                    if (power) {
                        next(AT_ONCE, "the crusher, fed after a long stop, had to work");
                    }
                }
                case AT_ONCE -> {
                    works(helper, machine, now);
                    helper.assertTrue(machine.halt() == Halt.NONE, String.format(Locale.ROOT,
                            "the crusher stood without power for %d ticks, longer than the hold of %d, and on the "
                                    + "tick it works again it says %s: only the stop that cut WORK short is held "
                                    + "(the working-to-stopped edge in MachineBlockEntity.serverTick); a machine "
                                    + "that stood still says nothing the moment it works, so what a player puts "
                                    + "right shows at once",
                            now - at - 1, hold, machine.halt()));
                    next(DONE, "nothing");
                }
                default -> {
                }
            }
            MachineEnergyStorage buffer = machine.energyStorage();
            buffer.setEnergy(power ? buffer.capacity() : 0);
            if (ore) {
                rig.upkeep().run();
            } else {
                empty(machine.inputHandler());
                empty(machine.outputHandler());
            }
            if (power && ore) {
                // What the buffer and the slot do themselves when what the crusher waits for arrives.
                machine.wake();
            }
        }

        private void works(GameTestHelper helper, ResonanceCrusherBlockEntity machine, long now) {
            helper.assertTrue(machine.isWorking(), "step " + phase + ": the crusher, given what it lacked, did not"
                    + " work " + (now - at) + " ticks after it stopped; it says " + machine.halt());
        }

        private void next(int step, String wait) {
            phase = step;
            waitsFor = wait;
        }
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void crystalChargerRate(GameTestHelper helper) {
        Supplier<CrystalChargerBlockEntity> charger = () -> at(helper, MACHINE, CrystalChargerBlockEntity.class);
        Rig rig = crystalCharger(helper, MACHINE);

        measure(helper, helper.startSequence().thenExecute(rig.surround()),
                "crystal_charger", WINDOW, charger::get, rig.place(), rig.upkeep(),
                rate -> "empty flux crystals, " + charger.get().crystalsAtOnce(ModItems.LEAD_FLUX_CRYSTAL.get().capacity())
                        + " at a time at " + rate(charger.get().ratePerTick()) + " FE/t",
                Expect.SPENDS, below(helper, MACHINE, Expect.SPENDS))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ machines that work an area

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void blockShifterRate(GameTestHelper helper) {
        Supplier<BlockShifterBlockEntity> shifter = () -> at(helper, MACHINE, BlockShifterBlockEntity.class);
        spendsOnAnArea(helper, "block_shifter", WorldMachineRigs.blockShifter(helper, MACHINE),
                () -> "stone it knows, " + everyTick(shifter.get(), shifter.get().baseTicks(), 25) + " blocks a tick");
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void harvesterRate(GameTestHelper helper) {
        Supplier<HarvesterBlockEntity> harvester = () -> at(helper, MACHINE, HarvesterBlockEntity.class);
        spendsOnAnArea(helper, "harvester", WorldMachineRigs.harvester(helper, MACHINE, true),
                () -> "ripe wheat, " + everyTick(harvester.get(), harvester.get().baseTicks(), 24) + " plants a tick");
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void pumpRate(GameTestHelper helper) {
        Supplier<PumpBlockEntity> pump = () -> at(helper, MACHINE, PumpBlockEntity.class);
        spendsOnAnArea(helper, "pump", WorldMachineRigs.pump(helper, MACHINE, true),
                () -> "three sources in a row, " + everyTick(pump.get(), pump.get().baseTicks(), Integer.MAX_VALUE) + " buckets a tick");
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void arcPylonRate(GameTestHelper helper) {
        Supplier<ArcPylonBlockEntity> pylon = () -> at(helper, MACHINE, ArcPylonBlockEntity.class);
        spendsOnAnArea(helper, "arc_pylon", WorldMachineRigs.arcPylon(helper, MACHINE),
                () -> "a dozen mobs, " + everyTick(pylon.get(), pylon.get().baseTicks(), WorldMachineRigs.HERD) + " arcs a tick");
    }

    private static void spendsOnAnArea(GameTestHelper helper, String name, Rig rig, Supplier<String> note) {
        measure(helper, helper.startSequence().thenExecute(rig.surround()), name, WINDOW, rig.machine(), rig.place(),
                rig.upkeep(), rate -> note.get(), Expect.SPENDS, below(helper, MACHINE, Expect.SPENDS))
                .thenSucceed();
    }

    /** What a machine at this speed and batch gets through in a tick out of a rig with so many places. The last tier takes more at once than most have. */
    private static String everyTick(MachineBlockEntity machine, int baseTicks, int places) {
        return String.format(Locale.ROOT, "%.2f", (double) Math.min(machine.maxBatch(), places) / machine.ticksForOperation(baseTicks));
    }

    // ------------------------------------------------------------------ multiblocks

    @GameTest(template = ARENA, timeoutTicks = 800)
    public static void annihilationFurnaceRate(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        Supplier<AnnihilationFurnaceBlockEntity> furnace =
                () -> at(helper, controller, AnnihilationFurnaceBlockEntity.class);

        Outlet outlet = pastHatch(helper, FURNACE_DOOR, Direction.EAST);

        measure(helper, helper.startSequence()
                        .thenExecute(() -> {
                            MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(),
                                    3, 7, 3, pos -> true);
                            helper.setBlock(CORNER.offset(0, 4, 1), ModBlocks.ITEM_INPUT_HATCH.get());
                            helper.setBlock(FURNACE_DOOR, ModBlocks.ENERGY_OUTPUT_HATCH.get());
                            helper.setBlock(CORNER.offset(1, 1, 1), ModBlocks.CORIUM.get());
                        })
                        .thenIdle(30),
                "annihilation_furnace", WINDOW, furnace::get,
                () -> {
                },
                () -> stoke(furnace.get(), Items.STONE),
                rate -> {
                    AnnihilationFurnaceBlockEntity box = furnace.get();
                    int widest = box.maxSize(MultiblockControllerBlockEntity.Extent.WIDTH) - 2;
                    int tallest = box.maxSize(MultiblockControllerBlockEntity.Extent.HEIGHT) - 2;
                    return "3×7×3 on a corium floor, stone, heat " + box.heatPermille() + "‰, load "
                            + box.loadPermille() + "‰, " + ceiling(rate, box.maxBatch(),
                            widest * widest * tallest, "interior blocks");
                },
                Expect.MAKES, outlet)
                .thenSucceed();
    }

    /**
     * The same box fed obsidian rather than stone, because obsidian is what a pack with a
     * cobblestone generator and a few crushers will actually feed it: it is the dearest block the
     * furnace will take, and it lands on the per-block ceiling rather than on its hardness.
     */
    @GameTest(template = ARENA, timeoutTicks = 800)
    public static void annihilationFurnaceObsidianRate(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        Supplier<AnnihilationFurnaceBlockEntity> furnace =
                () -> at(helper, controller, AnnihilationFurnaceBlockEntity.class);

        Outlet outlet = pastHatch(helper, FURNACE_DOOR, Direction.EAST);

        measure(helper, helper.startSequence()
                        .thenExecute(() -> {
                            MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(),
                                    3, 7, 3, pos -> true);
                            helper.setBlock(CORNER.offset(0, 4, 1), ModBlocks.ITEM_INPUT_HATCH.get());
                            helper.setBlock(FURNACE_DOOR, ModBlocks.ENERGY_OUTPUT_HATCH.get());
                            helper.setBlock(CORNER.offset(1, 1, 1), ModBlocks.CORIUM.get());
                        })
                        .thenIdle(30),
                "annihilation_obsidian", WINDOW, furnace::get,
                () -> {
                },
                () -> stoke(furnace.get(), Items.OBSIDIAN),
                rate -> {
                    AnnihilationFurnaceBlockEntity box = furnace.get();
                    int widest = box.maxSize(MultiblockControllerBlockEntity.Extent.WIDTH) - 2;
                    int tallest = box.maxSize(MultiblockControllerBlockEntity.Extent.HEIGHT) - 2;
                    return "3×7×3 on a corium floor, obsidian at "
                            + AnnihilationFurnaceBlockEntity.energyFor(new ItemStack(Items.OBSIDIAN))
                            + " FE a block, " + ceiling(rate, box.maxBatch(),
                            widest * widest * tallest, "interior blocks");
                },
                Expect.MAKES, outlet)
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 800)
    public static void geothermalTapRate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos tap = MultiblockRigs.tapPos(CORNER, 5, 5);
        Supplier<GeothermalTapBlockEntity> generator = () -> at(helper, tap, GeothermalTapBlockEntity.class);
        BlockPos door = MultiblockRigs.capCentre(CORNER, 5, 5).east();
        Outlet outlet = pastHatch(helper, door, Direction.EAST);

        measure(helper, helper.startSequence()
                        .thenExecute(() -> {
                            HeatPockets.get(level).set(new ChunkPos(helper.absolutePos(tap)),
                                    POCKET, POCKET, level.getGameTime());
                            MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> !pos.equals(door));
                            helper.setBlock(door, ModBlocks.ENERGY_OUTPUT_HATCH.get());
                        })
                        .thenIdle(30),
                "geothermal_tap", WINDOW, generator::get,
                () -> {
                },
                () -> {
                },
                rate -> {
                    GeothermalTapBlockEntity plate = generator.get();
                    int widest = plate.maxSize(MultiblockControllerBlockEntity.Extent.WIDTH);
                    // The rating grows with the square of the plate, so the largest is not a multiple.
                    return "5×5 plate, " + plate.plates() + " plates, depth "
                            + Math.round(plate.depthFactor() * 100) + "%, "
                            + String.format(Locale.ROOT, "%,.0f FE/t at the largest, %d plates",
                            GeothermalTapBlockEntity.ratingAtFullDepth(widest * widest) * plate.depthFactor(),
                            widest * widest);
                },
                Expect.MAKES, outlet)
                .thenSucceed();
    }

    /**
     * The array's row: what a field of a given size makes with every rod under an open sky.
     *
     * <p>Height is not part of the rating any more, so a box on the floor of the gametest world
     * reads the same as one on a mountain and nothing has to be moved to read it.
     */
    @GameTest(template = FIELD, timeoutTicks = 800, skyAccess = true)
    public static void teslaArrayRate(GameTestHelper helper) {
        int size = 2;
        BlockPos controller = MultiblockRigs.arrayPos(FIELD_CENTRE, size);
        Supplier<TeslaArrayBlockEntity> array = () -> at(helper, controller, TeslaArrayBlockEntity.class);
        BlockPos door = deckEdge(size, Direction.EAST);
        Outlet outlet = pastHatch(helper, door, Direction.EAST);

        measure(helper, helper.startSequence()
                        .thenExecute(() -> {
                            MultiblockRigs.buildArray(helper, FIELD_CENTRE, size, pos -> !pos.equals(door));
                            helper.setBlock(door, ModBlocks.ENERGY_OUTPUT_HATCH.get());
                        })
                        .thenIdle(30)
                        .thenExecute(() -> helper.assertValueEqual(array.get().coilsWithSky(), array.get().coils(),
                                "every rod stands under an open sky")),
                "tesla_array", WINDOW, array::get,
                () -> {
                },
                () -> {
                },
                rate -> {
                    TeslaArrayBlockEntity field = array.get();
                    int most = TeslaShape.layout(TeslaShape.MAX_SIZE).coils();
                    double storm = ServerConfig.valueOr(ServerConfig.TESLA_STORM_PERMILLE, 20_000) / 1000.0;
                    return "size " + size + ", " + field.coils() + " coil blocks under an open sky, "
                            + "weather ×" + field.weatherFactor() + ", "
                            + ceiling(rate, field.coils(), most, "coil blocks at size " + TeslaShape.MAX_SIZE)
                            + String.format(Locale.ROOT, ", ×%.0f in a storm = %,.0f FE/t there",
                            storm, rate / Math.max(1, field.coils()) * most * storm);
                },
                Expect.MAKES, outlet)
                .thenExecute(() -> {
                    int perCoil = ServerConfig.valueOr(ServerConfig.TESLA_FE_PER_COIL, 1_000);
                    TeslaArrayBlockEntity field = array.get();
                    helper.assertTrue(field.ratedEnergyPerTick() >= perCoil * field.coilsWithSky(),
                            "a coil is worth " + perCoil + " FE/t and weather only adds, got "
                                    + field.ratedEnergyPerTick());
                })
                .thenSucceed();
    }

    /**
     * The same field under its own seeded storm, MEASURED: the storm figure in the row above is
     * the clear reading times the config's factor, and a figure worked out that way said twenty
     * times for months while a storm's tick did not fit the buffer twice and the hatch emptied it
     * every tenth tick. This row reads what the array makes in a storm and then what of it
     * arrives in a store past its energy hatch.
     *
     * <p>The buffer is held empty, not half full: that reads right at any buffer a config gives,
     * and at the 25k a coil the array first had, half of it was less than one storm tick.
     */
    @GameTest(template = FIELD, timeoutTicks = 800, skyAccess = true)
    public static void teslaArrayStormRate(GameTestHelper helper) {
        int size = 2;
        BlockPos controller = MultiblockRigs.arrayPos(FIELD_CENTRE, size);
        Supplier<TeslaArrayBlockEntity> array = () -> at(helper, controller, TeslaArrayBlockEntity.class);
        BlockPos door = deckEdge(size, Direction.EAST);
        // A netherite fluid input hatch in the deck's other edge: a seeding's water is more than the plain one holds.
        BlockPos water = deckEdge(size, Direction.WEST);
        Outlet outlet = pastHatch(helper, door, Direction.EAST);

        measure(helper, helper.startSequence()
                        .thenExecute(() -> {
                            MultiblockRigs.buildArray(helper, FIELD_CENTRE, size,
                                    pos -> !pos.equals(door) && !pos.equals(water));
                            helper.setBlock(door, ModBlocks.ENERGY_OUTPUT_HATCH.get());
                            helper.setBlock(water,
                                    ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                        })
                        .thenIdle(30)
                        .thenExecute(() -> {
                            seed(array.get(), helper.getLevel());
                            helper.assertTrue(array.get().hasLocalStorm(), "the seeded storm stands over the field");
                        }),
                "tesla_array_storm", WINDOW, array::get, NOTHING, NOTHING,
                rate -> {
                    TeslaArrayBlockEntity field = array.get();
                    int most = TeslaShape.layout(TeslaShape.MAX_SIZE).coils();
                    return "size " + size + ", " + field.coils() + " coil blocks under its own storm, "
                            + "weather ×" + field.weatherFactor() + ", "
                            + ceiling(rate, field.coils(), most, "coil blocks at size " + TeslaShape.MAX_SIZE);
                },
                Expect.MAKES, outlet, Meter.Pin.EMPTY)
                .thenExecute(() -> {
                    TeslaArrayBlockEntity field = array.get();
                    helper.assertTrue(field.hasLocalStorm(), "the storm stood to the end of the readings");
                    double clear = (double) ServerConfig.valueOr(ServerConfig.TESLA_FE_PER_COIL, 1_000) * field.coilsWithSky();
                    helper.assertTrue(field.ratedEnergyPerTick() > clear,
                            "a storm is worth more than a clear sky, rated " + field.ratedEnergyPerTick());
                })
                .thenSucceed();
    }

    /**
     * What a player pipes in and pays before the button, and the button: the water and the FE of
     * one seeding, then the seeding. The buffer is put back as it was, because a meter reads the
     * buffer and the seeding's FE is not the array's making.
     */
    static void seed(TeslaArrayBlockEntity array, ServerLevel level) {
        long before = array.energyStorage().stored();
        array.inputTanks().fill(new FluidStack(Fluids.WATER, TeslaArrayBlockEntity.seedWater()),
                IFluidHandler.FluidAction.EXECUTE);
        array.energyStorage().setEnergy(Math.max(before, TeslaArrayBlockEntity.seedEnergy()));
        array.seed(level);
        array.energyStorage().setEnergy(before);
    }

    /**
     * The deck's outermost cell east or west of the middle of the field. A hatch there has a face
     * off the deck, which is the only face of a hatch that moves anything.
     */
    private static BlockPos deckEdge(int size, Direction side) {
        TeslaShape.Layout layout = TeslaShape.layout(size);
        int edge = layout.radius();
        while (edge > 0 && !layout.isFloor(edge, 0)) {
            edge--;
        }
        return FIELD_CENTRE.relative(side, edge);
    }

    // ------------------------------------------------------------------ paid in lumps, and the buffers

    /**
     * The dynamo is paid per landing, so FE/t is whatever a player's rig can drop on it and the
     * only honest figures are the ones per impact. Energy upgrades buy it a bigger buffer and a
     * faster face and change no payout, which is what the two rows show.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void impactDynamoPayout(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.IMPACT_DYNAMO.get());
        ImpactDynamoBlockEntity dynamo = at(helper, MACHINE, ImpactDynamoBlockEntity.class);

        for (boolean fitted : new boolean[]{false, true}) {
            fit(dynamo, fitted);
            prime(dynamo);
            note("impact_dynamo", fitted ? "max" : "bare",
                    String.format(Locale.ROOT, "%,d FE a block fallen, %,d FE at the %d-block cap, "
                                    + "warm for %d ticks an impact   buffer %,d   face %s",
                            dynamo.energyPerBlockFallen(),
                            dynamo.energyForFall(dynamo.maxFallDistance()),
                            dynamo.maxFallDistance(),
                            dynamo.warmTicksPerImpact(),
                            dynamo.energyStorage().capacity(),
                            rate(dynamo.energyStorage().getMaxExtract())));
        }

        helper.assertTrue(dynamo.energyForFall(1) > 0, "a landing has to be worth something");
        helper.succeed();
    }

    /** The bank neither makes nor spends: what it is worth is what it holds, how fast, and what it loses. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void surgeBankCapacity(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.SURGE_BANK.get());
        SurgeBankBlockEntity bank = at(helper, MACHINE, SurgeBankBlockEntity.class);
        long bare = 0;

        for (boolean fitted : new boolean[]{false, true}) {
            fit(bank, fitted);
            bank.energyStorage().setEnergy(bank.energyStorage().capacity());
            note("surge_bank", fitted ? "max" : "bare",
                    String.format(Locale.ROOT, "holds %,d FE, moves %s FE/t a face, leaks %,d FE/t "
                                    + "(%d‰ a second) after %d idle ticks",
                            bank.energyStorage().capacity(),
                            rate(bank.energyStorage().getMaxExtract()),
                            bank.leakPerTick(),
                            bank.leakPermillePerSecond(),
                            bank.leakIdleTicks()));
            if (!fitted) {
                bare = bank.energyStorage().capacity();
            }
        }

        helper.assertTrue(bank.energyStorage().capacity() > bare,
                "energy upgrades are the bank's whole ladder and must widen it");
        helper.succeed();
    }

    /** The Flux Vault, full of one crystal's racks: what each size of it holds, the smallest crystal and the best. */
    @GameTest(template = PLATFORM)
    public static void fluxVaultCapacity(GameTestHelper helper) {
        for (int kind : new int[]{0, dev.symo.actualgenerators.registry.ModItems.fluxCrystals().size() - 1}) {
            long before = 0;
            for (int inside = 1; inside <= 7; inside += 2) {
                int[] crystals = new int[dev.symo.actualgenerators.registry.ModItems.fluxCrystals().size()];
                crystals[kind] = 4 * inside * inside * inside;
                long holds = dev.symo.actualgenerators.storage.FluxVaultBlockEntity.capacityOf(crystals);
                note("flux_vault", kind == 0 ? "bare" : "max", String.format(Locale.ROOT, "%d wide, %,d crystals: holds %,d FE",
                        inside + 2, crystals[kind], holds));
                helper.assertTrue(holds > before * inside, "a larger vault is worth more than its room alone: " + holds + " after " + before);
                before = holds;
            }
        }
        helper.succeed();
    }

    /** The Stratum Tank and the Depot take no power: their number is what a block of room is worth, more in a larger one. */
    @GameTest(template = PLATFORM)
    public static void stratumTankCapacity(GameTestHelper helper) {
        long before = 0;
        for (int inside = 1; inside <= 7; inside += 2) {
            long holds = dev.symo.actualgenerators.storage.StratumTankBlockEntity.capacityOf(inside * inside * inside);
            long each = holds / (inside * inside * inside);
            note("stratum_tank", inside == 7 ? "max" : "bare", String.format(Locale.ROOT, "%d wide: holds %,d buckets", inside + 2, holds / 1_000));
            helper.assertTrue(each > before, "a block of a tank " + (inside + 2) + " wide is worth more than of a smaller one: " + each + " mB after " + before);
            before = each;
        }
        helper.succeed();
    }

    /** See {@link #stratumTankCapacity}: a Crate for every block of room. */
    @GameTest(template = PLATFORM)
    public static void depotCapacity(GameTestHelper helper) {
        long crate = CrateBlockEntity.capacityFor(ItemFamily.of(helper.getLevel(), new ItemStack(Items.COBBLESTONE)));
        long before = 0;
        for (int inside = 1; inside <= 7; inside += 2) {
            int crates = inside * inside * inside;
            long holds = DepotStock.itemsIn(crates);
            note("depot", inside == 7 ? "max" : "bare", String.format(Locale.ROOT, "%d wide, %,d Crates: holds %,d items", inside + 2, crates, holds));
            helper.assertTrue(holds / crates > before, "a Crate of a Depot " + (inside + 2) + " wide holds more than of a smaller one: " + holds / crates + " after " + before);
            before = holds / crates;
        }
        helper.assertTrue(crate >= 64, "a Crate holds a stack at the least: " + crate);
        helper.succeed();
    }

    /** The injector's price is per item, per bucket and per FE moved, never per tick. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void energyInjectorPrices(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.ENERGY_INJECTOR.get());
        EnergyInjectorBlockEntity injector = at(helper, MACHINE, EnergyInjectorBlockEntity.class);

        for (boolean fitted : new boolean[]{false, true}) {
            fit(injector, fitted);
            note("energy_injector", fitted ? "max" : "bare",
                    String.format(Locale.ROOT, "buffer %,d   face %s   %,d FE an item, %,d FE a bucket, "
                                    + "energy free",
                            injector.energyStorage().capacity(),
                            rate(injector.energyStorage().getMaxExtract()),
                            ServerConfig.valueOr(ServerConfig.LINK_FE_PER_ITEM, 10),
                            ServerConfig.valueOr(ServerConfig.LINK_FE_PER_BUCKET, 10)));
        }

        helper.assertTrue(injector.energyStorage().capacity() > 0, "an injector without a buffer pays for nothing");
        helper.succeed();
    }

    /**
     * The coupler is an item rather than a block, and it draws at the rate of the crystal in it,
     * so its row is that rate with and without the energy upgrades its own slot takes.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void fluxCouplerRate(GameTestHelper helper) {
        for (boolean fitted : new boolean[]{false, true}) {
            ItemStack coupler = ModItems.FLUX_COUPLER.toStack();
            IItemHandlerModifiable slots = FluxCouplerItem.slots(coupler);
            slots.setStackInSlot(FluxCouplerItem.SLOT_INPUT, ModItems.LEAD_FLUX_CRYSTAL.toStack());
            if (fitted) {
                slots.setStackInSlot(FluxCouplerItem.SLOT_UPGRADE, new ItemStack(
                        ModItems.ENERGY_UPGRADE.get(), ServerConfig.tuning().maxUpgrades(UpgradeType.ENERGY)));
            }
            note("flux_coupler", fitted ? "max" : "bare",
                    String.format(Locale.ROOT, "%s FE/t out of the crystal in it, every %d ticks; "
                                    + "a crystal holds %,d FE and moves %,d FE/t on its own",
                            rate(FluxCouplerItem.ratePerTick(coupler)),
                            FluxCouplerItem.intervalTicks(),
                            ModItems.LEAD_FLUX_CRYSTAL.get().capacity(),
                            ModItems.LEAD_FLUX_CRYSTAL.get().transferRate()));

            helper.assertTrue(FluxCouplerItem.ratePerTick(coupler) > 0,
                    "a coupler with a crystal in it has a rate");
        }

        helper.succeed();
    }

    // ------------------------------------------------------------------ the harness

    /** What a machine is expected to be doing with its buffer, so a dead one still fails. */
    private enum Expect {
        MAKES,
        SPENDS,
        EITHER
    }

    /**
     * Appends the two readings — bare, then fitted with everything — to a sequence and logs a row
     * for each. The sequence is handed back so the caller ends it however it likes.
     *
     * @param reset  puts the machine back the way it started, run before each reading: a machine
     *               keeps the batch it committed, so the fitted reading has to start on a fresh
     *               one. Multiblocks refuse upgrades and pass an empty one.
     * @param upkeep run every tick of a reading: top the inputs up, empty the outputs, whatever
     *               the machine needs so that nothing but its own rate limits it
     * @param note   what the rig was, given the FE/t just read, so a row can quote FE per item
     */
    private static GameTestSequence measure(GameTestHelper helper,
                                            GameTestSequence sequence,
                                            String name,
                                            int window,
                                            Supplier<? extends MachineBlockEntity> machine,
                                            Runnable reset,
                                            Runnable upkeep,
                                            DoubleFunction<String> note,
                                            Expect expect,
                                            Outlet outlet) {
        return measure(helper, sequence, name, window, machine, reset, upkeep, note, expect, outlet, Meter.Pin.HALF);
    }

    /**
     * The two readings of the buffer, and a third that no meter touches: the fitted machine left to
     * move its power ITSELF, a generator pushing into the store of its {@code outlet} and a
     * consumer pulling out of it, and the store's own count of what came or went. The first two
     * say what a machine makes; the third says what a player gets, and it fails when that is
     * under nine tenths of the other. Nothing wakes the machine in the third reading and nothing
     * touches its buffer: the transfer pass and the idle back-off are part of what is read.
     *
     * <p>Then two readings of the buffer's EDGE on the same machine, which no balance number can
     * switch off ({@link Edge}). The fourth holds the buffer a tick and a half of work from its
     * ceiling (from its floor, for a consumer) with the door still open, and the machine must
     * have worked on nine ticks in ten: that is the pass coming forward, at any buffer size a
     * config may give. The fifth closes the door, puts the buffer on its edge (full for a
     * generator, empty for a consumer), and takes two ticks of work out of it (or puts them in)
     * through the capability a pipe sees, ten times: the machine, stopped on its edge and backed
     * off, must have worked on the very next tick, every time.
     *
     * @param outlet where the third reading's power goes, required: a per-tick row without one is
     *               a row whose FE/t nobody ever saw leave the machine
     * @param pin    where the meter holds the buffer in the first two readings
     */
    private static GameTestSequence measure(GameTestHelper helper,
                                            GameTestSequence sequence,
                                            String name,
                                            int window,
                                            Supplier<? extends MachineBlockEntity> machine,
                                            Runnable reset,
                                            Runnable upkeep,
                                            DoubleFunction<String> note,
                                            Expect expect,
                                            Outlet outlet,
                                            Meter.Pin pin) {
        Meter meter = new Meter(pin);
        boolean pull = expect == Expect.SPENDS;
        String way = pull ? "pull" : "push";
        int interval = Math.max(1, ServerConfig.autoIoIntervalTicks());
        // Whole passes: a window that ends between two would read one pass short.
        int through = (Math.max(window, THROUGH) + interval - 1) / interval * interval;
        long[] mark = new long[1];
        int[] worked = new int[1];
        // Whole passes here too, so a machine that waits for the pass is read over whole waits.
        int tight = (TIGHT + interval - 1) / interval * interval;
        Edge edge = new Edge(pull);
        List<String> rates = new ArrayList<>();
        int[] still = new int[1];
        int[] late = new int[2];
        return sequence
                .thenExecute(() -> start(machine, reset, false))
                .thenExecuteFor(SETTLE, () -> run(machine.get(), upkeep, meter))
                .thenExecute(() -> restart(machine.get(), meter))
                .thenExecuteFor(window, () -> run(machine.get(), upkeep, meter))
                .thenExecute(() -> {
                    meter.bare = meter.perTick();
                    row(name, "bare", meter.bare, machine.get(), meter.dutyPercent(), note.apply(meter.bare));
                    helper.assertTrue(machine.get().isLit(), name + " works and its lights are off");
                    if (pull) {
                        tier(name, meter, machine.get());
                    }
                    plan(helper, name, machine.get(), false, meter.bare);
                    unclipped(helper, name, "bare", meter);
                    start(machine, reset, true);
                })
                .thenExecuteFor(SETTLE, () -> run(machine.get(), upkeep, meter))
                .thenExecute(() -> restart(machine.get(), meter))
                .thenExecuteFor(window, () -> run(machine.get(), upkeep, meter))
                .thenExecute(() -> {
                    meter.fitted = meter.perTick();
                    row(name, "max", meter.fitted, machine.get(), meter.dutyPercent(), note.apply(meter.fitted));
                    helper.assertTrue(machine.get().isLit(), name + " fitted works and its lights are off");
                    plan(helper, name, machine.get(), true, meter.fitted);
                    unclipped(helper, name, "max", meter);
                    // The figure its window shows, against what the buffer saw on this tick.
                    long seen = meter.lastTick();
                    int shown = machine.get().displayedEnergyRate();
                    if (Math.abs(shown - seen) > Math.max(1, Math.abs(seen) / 10)) {
                        rates.add(String.format(Locale.ROOT, "working, it shows %,d FE/t and its buffer saw %,d FE "
                                + "on that tick", shown, seen));
                    }
                    check(helper, name, expect, meter.bare, meter.fitted);
                    // Fitted and mid-work is the most a machine ever holds: its lot, its charge, its buffer.
                    Saves.survivesASave(helper, name + " fitted, working", machine.get());
                    // The third reading: a fresh fitted machine, its own transfer switched on.
                    start(machine, reset, true);
                    outlet.open().accept(machine.get());
                })
                .thenExecuteFor(SETTLE, upkeep)
                .thenExecute(() -> mark[0] = outlet.store().stored())
                .thenExecuteFor(through, () -> {
                    upkeep.run();
                    if (machine.get().isWorking()) {
                        worked[0]++;
                    }
                })
                .thenExecute(() -> {
                    MachineBlockEntity fitted = machine.get();
                    double moved = (outlet.store().stored() - mark[0]) / (double) through;
                    // What the machine's own door lets through a tick, where it is narrower than the work.
                    double owed = Math.min(Math.abs(meter.fitted), fitted.ownEnergyRate(!pull));
                    row(name, way, moved, fitted, 100 * worked[0] / through, String.format(Locale.ROOT,
                            "by its own %s, a pass every %d ticks and sooner when the buffer is tight: %.0f %% of the %,.0f FE/t it %s",
                            way, interval, owed <= 0 ? 0 : 100 * Math.abs(moved) / owed, owed,
                            pull ? "spends" : "makes"));
                    helper.assertTrue(pull ? moved < 0 : moved > 0, String.format(Locale.ROOT,
                            "%s fitted moved nothing by its own %s: %,.1f FE/t at the store beside it", name, way, moved));
                    helper.assertTrue(Math.abs(moved) >= PipeBenchmark.HELD * owed, String.format(Locale.ROOT,
                            "%s fitted %s %,.0f FE/t and only %,.0f FE/t of it %s by its own %s (under %.0f %%): "
                                    + "the transfer pass or the buffer has become the cap",
                            name, pull ? "spends" : "makes", owed, Math.abs(moved),
                            pull ? "was drawn" : "arrived", way, PipeBenchmark.HELD * 100));
                    // The fourth reading goes on with this machine, its door open as it stands.
                    edge.step = Math.max(1, (long) Math.ceil(Math.abs(meter.fitted)));
                    edge.read = edge.step <= fitted.ownEnergyRate(!pull);
                })
                // One call more than is counted: the first lands on the tick the third reading ended on.
                .thenExecuteFor(tight + 1, () -> {
                    upkeep.run();
                    edge.squeeze(machine.get());
                })
                .thenExecute(() -> {
                    MachineBlockEntity fitted = machine.get();
                    if (edge.read) {
                        helper.assertTrue(edge.busy >= PipeBenchmark.HELD * tight, String.format(Locale.ROOT,
                                "%s fitted worked on %d of %d ticks with its buffer held %,d FE from its %s and its "
                                        + "own %s switched on (under %.0f %%): the transfer pass no longer comes "
                                        + "forward when the buffer is tight (MachineBlockEntity."
                                        + "hurryTransferIfBufferIsTight)",
                                name, edge.busy, tight, edge.slack(), pull ? "floor" : "ceiling", way,
                                PipeBenchmark.HELD * 100));
                    }
                    if (edge.nudges()) {
                        // The fifth reading: nothing moves by the machine's own hand any more, and
                        // the buffer stands on the edge it stops on.
                        outlet.close().accept(fitted);
                        fitted.energyStorage().setEnergy(pull ? 0 : fitted.energyStorage().capacity());
                    }
                })
                .thenExecuteFor(Edge.DRAIN_TICKS, () -> {
                    // Read first: what the machine's own tick asked its chunk to send, before the rig touches anything.
                    boolean told = edge.nudges() && Told.queued(helper, machine.get().getBlockPos());
                    upkeep.run();
                    if (edge.nudges()) {
                        edge.nudge(machine.get(), outlet.door(), told);
                    }
                })
                .thenExecute(() -> {
                    note(name, "edge", edge.row(tight));
                    if (!edge.nudges()) {
                        return;
                    }
                    helper.assertTrue(edge.stood == DRAINS && edge.gave == DRAINS, String.format(Locale.ROOT,
                            "%s fitted: the fifth reading read nothing. Of %d %s, %d found the machine stopped on %s "
                                    + "buffer and %d %s through its door",
                            name, DRAINS, pull ? "fills" : "draws", edge.stood, pull ? "an empty" : "a full",
                            edge.gave, pull ? "put power in" : "got power"));
                    helper.assertTrue(edge.resumed == DRAINS, pull
                            ? String.format(Locale.ROOT,
                            "%s fitted stood stopped on an empty buffer, %,d FE was put in through its door, and it "
                                    + "worked on the next tick after %d of %d fills: power arriving no longer wakes "
                                    + "a machine that stopped for want of it (MachineBlockEntity.pay), it waits out "
                                    + "idleRecheckTicks = %d",
                            name, edge.want(), edge.resumed, DRAINS, ServerConfig.idleRecheckTicks())
                            : String.format(Locale.ROOT,
                            "%s fitted stood stopped on a full buffer, %,d FE was drawn out of it through its door, "
                                    + "and it worked on the next tick after %d of %d draws: room made in a full "
                                    + "buffer no longer wakes the machine (MachineBlockEntity.onBufferHasRoom), it "
                                    + "waits out idleRecheckTicks = %d",
                            name, edge.want(), edge.resumed, DRAINS, ServerConfig.idleRecheckTicks()));
                    // And through all of that it told no client: first that the count could have seen it.
                    MachineBlockEntity fitted = machine.get();
                    BlockPos at = fitted.getBlockPos();
                    helper.getLevel().sendBlockUpdated(at, fitted.getBlockState(), fitted.getBlockState(), Block.UPDATE_ALL);
                    helper.assertTrue(Told.queued(helper, at), String.format(Locale.ROOT,
                            "%s fitted: a block update sent at %s is not among what its chunk sends, so the count "
                                    + "of updates over the fifth reading read nothing", name, at.toShortString()));
                    helper.assertTrue(edge.told == 0, String.format(Locale.ROOT,
                            "%s fitted stopped and started %d times and its block, with its whole save, was sent to "
                                    + "every client near it on %d of the reading's %d ticks: a machine that starts "
                                    + "or stops tells no client, nothing a client draws follows from it "
                                    + "(MachineBlockEntity.serverTick), and one short of power or on a full buffer "
                                    + "does it every other tick",
                            name, DRAINS, edge.told, Edge.DRAIN_TICKS - 1));
                    helper.assertTrue(edge.said == DRAINS, String.format(Locale.ROOT,
                            "%s fitted stood stopped and worked again %d times, a stop every %d ticks, and on the "
                                    + "tick it worked again it still said what had stopped it after %d of them: a "
                                    + "reason that cut work short stays said for MachineBlockEntity.HALT_HOLD_TICKS "
                                    + "= %d ticks after the stop, or the machine's status line and Jade's blink "
                                    + "with every start and stop (MachineBlockEntity.halt)",
                            name, DRAINS, DRAIN_EVERY, edge.said, MachineBlockEntity.HALT_HOLD_TICKS));
                })
                // The sixth reading: the door shut and the buffer held on the edge the machine
                // stops on, for more than a second. What its window shows is nothing from the
                // first tick it stands still on, for the FE/t number is what moved in that tick
                // and no average over a second, and it says why it stands still in one place.
                .thenExecute(() -> {
                    MachineBlockEntity fitted = machine.get();
                    outlet.close().accept(fitted);
                    fitted.energyStorage().setEnergy(pull ? 0 : fitted.energyStorage().capacity());
                    still[0] = 0;
                })
                .thenExecuteFor(STILL, () -> {
                    MachineBlockEntity fitted = machine.get();
                    still[0] = fitted.isWorking() ? 0 : still[0] + 1;
                    int shown = fitted.displayedEnergyRate();
                    if (!fitted.isWorking() && shown != 0 && late[0]++ == 0) {
                        late[1] = shown;
                    }
                    fitted.energyStorage().setEnergy(pull ? 0 : fitted.energyStorage().capacity());
                })
                .thenExecute(() -> {
                    MachineBlockEntity fitted = machine.get();
                    int shown = fitted.displayedEnergyRate();
                    note(name, "still", String.format(Locale.ROOT, "stood still on %s buffer for the last %d of %d ticks, "
                                    + "saying %s and showing %,d FE/t", pull ? "an empty" : "a full", still[0], STILL,
                            fitted.halt(), shown));
                    helper.assertTrue(still[0] > Meter.SECOND, String.format(Locale.ROOT,
                            "the rig: %s fitted, its door shut and its buffer held %s, stood still on the last %d of %d "
                                    + "ticks only: the sixth reading read nothing",
                            name, pull ? "empty" : "full", still[0], STILL));
                    if (late[0] != 0) {
                        rates.add(String.format(Locale.ROOT, "on %d of the ticks it stood still on %s buffer it showed "
                                        + "a figure, %,d FE/t on the first of them: the figure is what the last tick "
                                        + "moved, and a tick that moved nothing shows nought",
                                late[0], pull ? "an empty" : "a full", late[1]));
                    }
                    if (shown != 0) {
                        rates.add(String.format(Locale.ROOT, "standing still for %d ticks on %s buffer, it shows %,d FE/t",
                                still[0], pull ? "an empty" : "a full", shown));
                    }
                    helper.assertTrue(rates.isEmpty(), name + " fitted: the FE/t its window shows is not what happened"
                            + " in its buffer (MachineBlockEntity.displayedEnergyRate): " + rates);
                    net.minecraft.world.entity.player.Player reader =
                            helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                    if (fitted instanceof net.minecraft.world.MenuProvider provider && provider.createMenu(1,
                            reader.getInventory(), reader) instanceof dev.symo.actualgenerators.menu.MachineMenu<?> opened) {
                        List<String> red = MachineFrameworkTests.saidInRedBesideTheStatusLine(opened);
                        helper.assertTrue(red.isEmpty(), name + " fitted, standing still, says " + opened.halt()
                                + " on its status line and beside it, in red, " + red);
                    }
                });
    }

    /**
     * The fourth and fifth readings' counts: what a machine does at the edge of its buffer.
     *
     * <p>Both are about a machine that stops on the edge (a generator on a full buffer, a
     * consumer on an empty one) and then backs off for {@code idleRecheckTicks}. At the buffer
     * sizes the config ships with no row of the table is near its edge, so the third reading
     * would stay green with either mechanism gone; a pack that shrinks a buffer or stretches the
     * interval is where they earn their keep. These two put every row AT the edge themselves.
     */
    private static final class Edge {
        /** Calls of the fifth reading: two for the machine to stop, then a nudge every {@link #DRAIN_EVERY}. */
        static final int DRAIN_TICKS = 2 + DRAINS * DRAIN_EVERY;

        private final boolean pull;
        /** One tick of the fitted machine's work, off the meter. */
        private long step;
        /** False when the machine's door is narrower than its work: then no pass is brought forward, by design. */
        private boolean read;
        private boolean squeezed;
        private int busy;
        private int calls;
        private int drawn;
        private int stood;
        private int gave;
        private int resumed;
        /** Ticks of the fifth reading, the first aside, on which the machine's own tick sent its block to its clients. */
        private int told;
        /** Resumes of the fifth reading on which the machine, working again, still said what it had stood stopped for. */
        private int said;
        private Halt stoodFor = Halt.NONE;
        private boolean waiting;

        Edge(boolean pull) {
            this.pull = pull;
        }

        /** How far from its edge the fourth reading holds the buffer: a tick of work fits, a second does not. */
        long slack() {
            return step + step / 2;
        }

        /** What one draw or fill of the fifth reading asks for: two ticks, so that a tick's work fits whole. */
        int want() {
            return (int) Math.min(Integer.MAX_VALUE, 2 * step);
        }

        /**
         * The fifth reading is read only where a stopped machine waits longer than the ticks
         * between two nudges, and for a consumer only where a tick of work fits through its door
         * in one call (the same condition as the fourth).
         */
        boolean nudges() {
            return ServerConfig.idleRecheckTicks() > DRAIN_EVERY && (!pull || read);
        }

        /**
         * One tick of the fourth reading: count the tick that just ran, then put the buffer back
         * next to its edge for the next one. Only ever TOWARDS the edge: what the machine's own
         * pass moved away from it is taken back, and nothing the machine made is hidden.
         */
        void squeeze(MachineBlockEntity machine) {
            if (squeezed && machine.isWorking()) {
                busy++;
            }
            squeezed = true;
            MachineEnergyStorage buffer = machine.energyStorage();
            if (pull) {
                long ceiling = Math.min(buffer.capacity(), slack());
                if (buffer.stored() > ceiling) {
                    buffer.setEnergy(ceiling);
                }
            } else {
                long floor = Math.max(0, buffer.capacity() - slack());
                if (buffer.stored() < floor) {
                    buffer.setEnergy(floor);
                }
            }
        }

        /**
         * One tick of the fifth reading. On a nudge's tick: the machine must be standing stopped
         * on its edge (a generator on a full buffer, a consumer on an empty one), and the nudge
         * goes through {@code door}, the capability a pipe at that face is handed: two ticks of
         * work drawn out, or put in. On the tick after: it worked or it did not, and the buffer
         * is put back on its edge so that it stops again before the next nudge.
         */
        void nudge(MachineBlockEntity machine, Supplier<IEnergyStorage> door, boolean wasTold) {
            // The first call shares its tick with the step that shut the door, and that step may tell.
            if (calls > 0 && wasTold) {
                told++;
            }
            MachineEnergyStorage buffer = machine.energyStorage();
            if (waiting) {
                waiting = false;
                if (machine.isWorking()) {
                    resumed++;
                    if (stoodFor != Halt.NONE && machine.halt() == stoodFor) {
                        said++;
                    }
                }
                buffer.setEnergy(pull ? 0 : buffer.capacity());
            } else if (calls >= 2 && (calls - 2) % DRAIN_EVERY == 0 && drawn < DRAINS) {
                drawn++;
                boolean onEdge = pull ? buffer.stored() < step : buffer.isFull();
                if (onEdge && !machine.isWorking()) {
                    stood++;
                }
                stoodFor = machine.halt();
                IEnergyStorage pipe = door.get();
                int moved = pipe == null ? 0 : pull ? pipe.receiveEnergy(want(), false) : pipe.extractEnergy(want(), false);
                if (moved > 0) {
                    gave++;
                }
                waiting = true;
            }
            calls++;
        }

        String row(int tight) {
            String fourth = read
                    ? String.format(Locale.ROOT, "busy %d of %d ticks with the buffer held %,d FE from its %s",
                    busy, tight, slack(), pull ? "floor" : "ceiling")
                    : "tight NOT READ, the door is narrower than the work";
            String fifth;
            String nudge = pull ? "fill" : "draw";
            if (ServerConfig.idleRecheckTicks() <= DRAIN_EVERY) {
                fifth = nudge + " NOT READ, idleRecheckTicks " + ServerConfig.idleRecheckTicks()
                        + " is no longer than the " + DRAIN_EVERY + " ticks between " + nudge + "s";
            } else if (!nudges()) {
                fifth = "fill NOT READ, the door is narrower than the work";
            } else {
                fifth = String.format(Locale.ROOT,
                        "worked on the next tick after %d of %d %ss of %,d FE %s, its block sent to its clients on %d of %d ticks,"
                                + " still saying %s on %d of those %d ticks it worked again",
                        resumed, DRAINS, nudge, want(), pull ? "into the empty buffer" : "out of the full buffer",
                        told, DRAIN_TICKS - 1, stoodFor, said, DRAINS);
            }
            return fourth + "; " + fifth;
        }
    }

    /**
     * Where the third reading's power goes or comes from, and the switch that sets the machine
     * moving it: a store with no limit of its own, standing beside the machine from the first
     * tick of the test so that nothing re-forms and no capability lookup is stale when the switch
     * is thrown.
     *
     * @param close the same switch thrown back for the fifth reading: the face stays open, the
     *              machine stops going out through it
     * @param door  what a pipe standing where the store stands is handed for that face, looked
     *              up when it is asked for; null when the machine hands out nothing there
     */
    private record Outlet(ForeignInventories.Battery store,
                          Consumer<MachineBlockEntity> open,
                          Consumer<MachineBlockEntity> close,
                          Supplier<IEnergyStorage> door) {
    }

    /**
     * A store under a single-block machine, and the machine's own two clicks in its side panel:
     * the bottom face opened the way the reading goes and the auto flag of that way switched on.
     */
    private static Outlet below(GameTestHelper helper, BlockPos machine, Expect expect) {
        boolean push = expect != Expect.SPENDS;
        return new Outlet(store(helper, machine.below()),
                entity -> {
                    SideConfig sides = entity.sideConfig();
                    sides.set(TransferKind.ENERGY, RelativeSide.BOTTOM, push ? IoMode.OUTPUT : IoMode.INPUT);
                    sides.setAuto(TransferKind.ENERGY, push, true);
                },
                entity -> entity.sideConfig().setAuto(TransferKind.ENERGY, push, false),
                () -> helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                        helper.absolutePos(machine), Direction.DOWN));
    }

    /** A store past the open face of a multiblock's energy hatch, and the hatch's one auto flag. */
    private static Outlet pastHatch(GameTestHelper helper, BlockPos hatch, Direction away) {
        return new Outlet(store(helper, hatch.relative(away)),
                entity -> at(helper, hatch, HatchBlockEntity.class).setAuto(true),
                entity -> at(helper, hatch, HatchBlockEntity.class).setAuto(false),
                () -> helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                        helper.absolutePos(hatch), away));
    }

    /** Half full and far larger than any window fills or drains, at any rate a call can carry. */
    private static ForeignInventories.Battery store(GameTestHelper helper, BlockPos at) {
        return ForeignInventories.install(helper, at,
                new ForeignInventories.Battery(Long.MAX_VALUE / 2, Long.MAX_VALUE / 4, Integer.MAX_VALUE));
    }

    /** Fails a reading the buffer cut short: such a figure is the buffer's size and no rate. */
    private static void unclipped(GameTestHelper helper, String name, String fit, Meter meter) {
        String clipped = meter.clipped();
        helper.assertTrue(clipped == null, name + " " + fit + ": " + clipped);
    }

    /**
     * Rebuilds the rig, fits it, and brings it up to the state every reading is taken in.
     *
     * <p>The machine is looked up after the rebuild, never before: the rebuild is what places the
     * block, so there is nothing to look up until it has run.
     */
    static void start(Supplier<? extends MachineBlockEntity> machine, Runnable reset, boolean everything) {
        reset.run();
        MachineBlockEntity fresh = machine.get();
        fit(fresh, everything);
        prime(fresh);
    }

    private static void restart(MachineBlockEntity machine, Meter meter) {
        prime(machine);
        meter.reset();
    }

    /** One tick of a reading: feed it, keep it awake, and take the buffer's word for what it did. */
    static void run(MachineBlockEntity machine, Runnable upkeep, Meter meter) {
        upkeep.run();
        machine.wake();
        meter.sample(machine);
    }

    private static void check(GameTestHelper helper, String name, Expect expect, double bare, double fitted) {
        switch (expect) {
            case MAKES -> {
                helper.assertTrue(bare > 0, name + " should be making power bare, read " + bare + " FE/t");
                helper.assertTrue(fitted > 0, name + " should be making power fitted, read " + fitted + " FE/t");
            }
            case SPENDS -> {
                helper.assertTrue(bare < 0, name + " should be spending power bare, read " + bare + " FE/t");
                helper.assertTrue(fitted < 0, name + " should be spending power fitted, read " + fitted + " FE/t");
            }
            case EITHER -> {
            }
        }
    }

    /**
     * One window's accounting: the buffer is pinned at half full and the difference is the machine's
     * own doing. Half rather than empty or full because the same meter has to read a generator
     * (which stalls on a full buffer) and a consumer (which stalls on an empty one).
     *
     * <p>Half is only honest while a tick's work fits in half the buffer. A tick that ends with
     * the buffer at its ceiling or on its floor was cut short, and the figure of such a window is
     * the buffer's size: the largest Tesla Array read 42,600,000 FE/t in a storm that pays
     * 68,160,000, which is exactly half of its buffer. So the meter counts those ticks and
     * {@link #clipped()} says so, and a generator whose tick needs the whole buffer is pinned
     * {@link Pin#EMPTY}.
     */
    static final class Meter {
        /** Where the buffer is put back to after every tick. */
        enum Pin {
            HALF,
            EMPTY
        }

        private final Pin pin;
        private double bare;
        private double fitted;
        private long net;
        private int ticks;
        private int worked;
        private int cut;
        private boolean started;
        /** What the buffer gained or lost on the last tick sampled. */
        private long last;
        static final int SECOND = 20;

        Meter() {
            this(Pin.HALF);
        }

        Meter(Pin pin) {
            this.pin = pin;
        }

        void reset() {
            net = 0;
            ticks = 0;
            worked = 0;
            cut = 0;
            started = false;
            last = 0;
        }

        void sample(MachineBlockEntity machine) {
            MachineEnergyStorage buffer = machine.energyStorage();
            long level = pin == Pin.EMPTY ? 0 : buffer.capacity() / 2;
            if (!started) {
                // The first call lands on the same tick the machine was primed on, so there is no
                // tick's work in the buffer yet. Counting it would read every rate a fortieth low.
                started = true;
                buffer.setEnergy(level);
                return;
            }
            long stored = buffer.stored();
            if (stored >= buffer.capacity() || (level > 0 && stored <= 0)) {
                cut++;
            }
            net += stored - level;
            last = stored - level;
            buffer.setEnergy(level);
            ticks++;
            if (machine.isWorking()) {
                worked++;
            }
        }

        double perTick() {
            return ticks == 0 ? 0 : (double) net / ticks;
        }

        /** What the buffer gained or lost on the last tick sampled: what a figure "per tick" must say. */
        long lastTick() {
            return last;
        }

        /** FE that left the buffer a tick the machine worked: what its work costs while it has work. */
        double paidATickWorked() {
            return worked == 0 ? 0 : (double) -net / worked;
        }

        /** Why this window is no rate at all, or null when every tick of it fitted the buffer. */
        @Nullable String clipped() {
            return cut == 0 ? null : String.format(Locale.ROOT,
                    "on %d of %d ticks the buffer ended at its ceiling or on its floor, so %,.0f FE/t is what the "
                            + "buffer holds and not what the machine does", cut, ticks, perTick());
        }

        /** Share of the window the machine had work: a rate is either small or interrupted, not both. */
        int dutyPercent() {
            return ticks == 0 ? 0 : 100 * worked / ticks;
        }
    }

    /** Empties the upgrade slots, or fills every one the machine will count and installs the top tier. */
    static void fit(MachineBlockEntity machine, boolean everything) {
        for (UpgradeType type : UpgradeType.all()) {
            int max = everything ? machine.maxUpgrades(type) : 0;
            machine.upgradeInventory().setStackInSlot(type.ordinal(), max <= 0
                    ? ItemStack.EMPTY
                    : new ItemStack(ModItems.upgradeItem(type).get(), max));
        }
        machine.tierSlot().setStackInSlot(0, everything && machine.acceptsTier()
                ? ModItems.ULTIMATE_TIER_UPGRADE.toStack()
                : ItemStack.EMPTY);
    }

    /**
     * Puts a machine at the position with nothing carried over from the last reading.
     *
     * <p>The air first is the whole point: a machine commits its batch up front and keeps it, and
     * setting the same block over itself is not a change at all, so the block entity — and the
     * one-item batch it started while bare — would live straight through the rebuild. That read a
     * fully fitted Corrosion Cell at a ninth of its rate.
     */
    private static void place(GameTestHelper helper, BlockPos pos, net.minecraft.world.level.block.Block block) {
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos, block);
    }

    /** Ramp at the top, buffer at half, awake: the state every reading is taken in. */
    static void prime(MachineBlockEntity machine) {
        machine.overclockState().setWorkedTicks(machine.tuning().overclockRampTicks());
        machine.energyStorage().setEnergy(machine.energyStorage().capacity() / 2);
        machine.wake();
    }

    /**
     * What the same multiblock makes at the largest one the config allows, worked out from what
     * this one made. The box IS the grade for these, so the smallest is only half the answer.
     */
    private static String ceiling(double perTick, int units, int mostUnits, String what) {
        return String.format(Locale.ROOT, "%,.0f FE/t at the largest, %d %s",
                perTick / Math.max(1, units) * mostUnits, mostUnits, what);
    }

    /** Throughput and price per item, which is the figure that compares with another mod's machine. */
    private static String perItem(double perTick, int batch, int ticksPerOperation) {
        double itemsPerTick = batch / (double) Math.max(1, ticksPerOperation);
        return String.format(Locale.ROOT, "%d in %d ticks = %.2f items/t, %,.0f FE an item",
                batch, ticksPerOperation, itemsPerTick, Math.abs(perTick) / itemsPerTick);
    }

    private static void row(String machine, String fit, double perTick, MachineBlockEntity entity,
                            int dutyPercent, String note) {
        ActualGenerators.LOGGER.info(String.format(Locale.ROOT,
                "[balance] %-22s %-4s %+12.1f FE/t   buffer %,15d   face %10s   batch %4d   busy %3d%%   %s",
                machine, fit, perTick,
                entity.energyStorage().capacity(),
                rate(entity.ownEnergyRate(true)),
                entity.maxBatch(),
                dutyPercent,
                note));
    }

    /**
     * Steel a second rather than FE/t, since there is no FE in it: the smallest box and the
     * tallest, fed coal, dust and blend every tick and emptied every tick, over one operation
     * each. The row is what the furnace makes, so that a change to the recipe's ticks or the
     * draft shows up in the table like a balance change on any other machine.
     */
    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void crudeBlastFurnaceRate(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        // An item input hatch in the west wall and an output hatch in the east: the slots are theirs.
        BlockPos inlet = CORNER.offset(0, 1, 1);
        BlockPos outlet = CORNER.offset(2, 1, 1);
        int[] made = new int[1];
        Runnable upkeep = () -> made[0] += charge(helper, inlet, outlet);
        int shortRun = 420;
        int tallRun = 320;
        helper.startSequence()
                .thenExecute(() -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(),
                            ModBlocks.REFRACTORY_BRICKS.get(), 3, 3, 3, pos -> true);
                    helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(outlet, ModBlocks.ITEM_OUTPUT_HATCH.get());
                })
                .thenIdle(5)
                .thenExecuteFor(shortRun, upkeep)
                .thenExecute(() -> {
                    note("crude_blast_furnace", "3x3x3", String.format(Locale.ROOT,
                            "%.3f steel/s (%d in %d ticks, batch 1, 400 ticks an operation, a coal per 8)",
                            made[0] * 20.0 / shortRun, made[0], shortRun));
                    helper.assertTrue(made[0] > 0, "the smallest furnace still makes steel");
                    steelAsPlanned(helper, controller, made[0], shortRun);
                    made[0] = 0;
                    // A fresh furnace, not a resized one: a controller that stays through a rebuild
                    // keeps the lot it took (consume first), and this row is the tall box's own.
                    helper.setBlock(controller, Blocks.AIR);
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(),
                            ModBlocks.REFRACTORY_BRICKS.get(), 3, 4, 3, pos -> true);
                    helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                    helper.setBlock(outlet, ModBlocks.ITEM_OUTPUT_HATCH.get());
                })
                .thenIdle(5)
                .thenExecuteFor(tallRun, upkeep)
                .thenExecute(() -> {
                    note("crude_blast_furnace", "3x4x3", String.format(Locale.ROOT,
                            "%.3f steel/s (%d in %d ticks, batch 2, 300 ticks an operation with the draft)",
                            made[0] * 20.0 / tallRun, made[0], tallRun));
                    helper.assertTrue(made[0] > 0, "the tallest furnace still makes steel");
                    steelAsPlanned(helper, controller, made[0], tallRun);
                    Saves.survivesASave(helper, "crude_blast_furnace 3x4x3, working",
                            at(helper, controller, CrudeBlastFurnaceBlockEntity.class));
                })
                .thenSucceed();
    }

    /** The one consumer with no FE to read: the steel it made in the run is whole lots of its calculator's. */
    private static void steelAsPlanned(GameTestHelper helper, BlockPos controller, int made, int ran) {
        MultiblockPlan.Figures figures = MultiblockPlanTests.standing(helper, at(helper, controller, CrudeBlastFurnaceBlockEntity.class))
                .figures(MultiblockPlanTests.steel(helper));
        helper.assertValueEqual(made, ran / figures.ticks() * figures.lot(), "the steel made in " + ran
                + " ticks, by the calculator's lot of " + figures.lot() + " every " + figures.ticks() + " ticks");
    }

    /**
     * The Electric Blast Furnace at its smallest on copper coils, steel: bare, then with every
     * upgrade it takes. Its energy input hatch in the back wall pulls from a store behind it for
     * the third reading, the first multiblock that is a consumer.
     */
    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void electricBlastFurnaceRate(GameTestHelper helper) {
        electricBlastFurnaceRow(helper, "electric_blast_furnace", ElectricBlastFurnaceBlockEntity.MIN_STOP,
                ModBlocks.COPPER_HEATING_COIL.get());
    }

    /** The same at its largest on constantan coils: the most FE a tick anything of ours spends. */
    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void electricBlastFurnaceLargestRate(GameTestHelper helper) {
        electricBlastFurnaceRow(helper, "ebf_largest_constantan", ElectricBlastFurnaceBlockEntity.MAX_STOP,
                ModBlocks.CONSTANTAN_HEATING_COIL.get());
    }

    private static void electricBlastFurnaceRow(GameTestHelper helper, String name, int stop,
                                                net.minecraft.world.level.block.Block coil) {
        Rig rig = electricBlastFurnace(helper, CORNER, stop, coil);
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, ElectricBlastFurnaceBlockEntity.side(stop));
        Supplier<ElectricBlastFurnaceBlockEntity> furnace = () -> at(helper, controller, ElectricBlastFurnaceBlockEntity.class);
        Outlet outlet = pastHatch(helper, MultiblockRigs.furnacePower(CORNER, stop), Direction.SOUTH);
        measure(helper, helper.startSequence().thenExecute(rig.surround()),
                name, WINDOW, furnace, rig.place(), rig.upkeep(),
                rate -> {
                    ElectricBlastFurnaceBlockEntity box = furnace.get();
                    // Steel, 400 ticks at heat 1: the recipe's own numbers, through the furnace's one sum.
                    int ticks = box.ticksForOperation(box.lotTicksFor(400, 1));
                    return "stop " + box.stop() + ", " + BuiltInRegistries.BLOCK.getKey(coil).getPath() + " at heat "
                            + box.heat() + ", steel, " + perItem(rate, box.maxBatch(), ticks);
                },
                Expect.SPENDS, outlet)
                .thenSucceed();
    }

    /**
     * The Refinery at its smallest, ethanol out of sugar and water: bare, then with every upgrade
     * it takes. Its energy input hatch in the back wall pulls from a store behind it for the
     * third reading.
     */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void refineryRate(GameTestHelper helper) {
        chemicalPlantRow(helper, "refinery", ChemicalRecipe.Kind.REFINING, ChemicalPlantBlockEntity.MIN_STOP);
    }

    /** The same at its largest stop, a lot of 225. */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void refineryLargestRate(GameTestHelper helper) {
        chemicalPlantRow(helper, "refinery_largest", ChemicalRecipe.Kind.REFINING, ChemicalPlantBlockEntity.MAX_STOP);
    }

    /** The Chemical Reactor at its smallest, Polymer out of ethylene, a lot of one. */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void chemicalReactorRate(GameTestHelper helper) {
        chemicalPlantRow(helper, "chemical_reactor", ChemicalRecipe.Kind.REACTING, ChemicalPlantBlockEntity.MIN_STOP);
    }

    /** The same at its largest stop, a lot of 125. */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void chemicalReactorLargestRate(GameTestHelper helper) {
        chemicalPlantRow(helper, "reactor_largest", ChemicalRecipe.Kind.REACTING, ChemicalPlantBlockEntity.MAX_STOP);
    }

    /** The Growth Chamber at its smallest, two operations of quartz grown out of quartz and sand. */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void growthChamberRate(GameTestHelper helper) {
        chemicalPlantRow(helper, "growth_chamber", ChemicalRecipe.Kind.GROWING, ChemicalPlantBlockEntity.MIN_STOP);
    }

    /** The same at its largest stop, 126 at a time. */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void growthChamberLargestRate(GameTestHelper helper) {
        chemicalPlantRow(helper, "chamber_largest", ChemicalRecipe.Kind.GROWING, ChemicalPlantBlockEntity.MAX_STOP);
    }

    /** The Drilling Rig at its smallest, drilled down: whatever its chunk has, one at a time. */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void drillingRigRate(GameTestHelper helper) {
        chemicalPlantRow(helper, "drilling_rig", ChemicalRecipe.Kind.DRILLING, ChemicalPlantBlockEntity.MIN_STOP);
    }

    /** The same at its largest stop, nine at a time. */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void drillingRigLargestRate(GameTestHelper helper) {
        chemicalPlantRow(helper, "rig_largest", ChemicalRecipe.Kind.DRILLING, ChemicalPlantBlockEntity.MAX_STOP);
    }

    /** The Particle Collider at its smallest, its beam at the top: Darmstadtium, one at a time. */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void particleColliderRate(GameTestHelper helper) {
        chemicalPlantRow(helper, "particle_collider", ChemicalRecipe.Kind.COLLIDING, ChemicalPlantBlockEntity.MIN_STOP);
    }

    /** The same at its largest stop, nine Nether Stars doubled at a time: what only that ring is fast enough for. */
    @GameTest(template = RING, timeoutTicks = 1200)
    public static void particleColliderLargestRate(GameTestHelper helper) {
        chemicalPlantRow(helper, "collider_largest", ChemicalRecipe.Kind.COLLIDING, ChemicalPlantBlockEntity.MAX_STOP);
    }

    private static void chemicalPlantRow(GameTestHelper helper, String name, ChemicalRecipe.Kind kind, int stop) {
        Rig rig = chemicalPlant(helper, CORNER, kind, stop);
        BlockPos controller = MultiblockRigs.plantController(CORNER, kind, stop);
        Supplier<ChemicalPlantBlockEntity> plant = () -> at(helper, controller, ChemicalPlantBlockEntity.class);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
        Outlet outlet = pastHatch(helper, hatches.power(), hatches.powerAway());
        ResourceLocation making = plantRecipeId(kind, stop);
        ChemicalRecipe recipe = plantRecipe(helper, kind, stop);
        measure(helper, helper.startSequence().thenExecute(rig.surround()),
                name, WINDOW, plant, rig.place(), rig.upkeep(),
                rate -> {
                    ChemicalPlantBlockEntity box = plant.get();
                    // The recipe's own ticks, through the plant's one sum.
                    int ticks = box.ticksForOperation(recipe.ticks());
                    return "stop " + box.stop() + ", " + making.getPath() + ", " + (recipe.results().isEmpty()
                            ? perBucket(rate, box.maxBatch() * recipe.fluidResults().get(0).getAmount(), ticks)
                            : perItem(rate, box.maxBatch() * recipe.results().get(0).getCount(), ticks));
                },
                Expect.SPENDS, outlet)
                .thenSucceed();
    }

    /**
     * The recipe a plant's rig runs at a stop: the first step of the loop each makes. A Drilling
     * Rig brings up what its chunk has, and every ore costs it the same.
     */
    private static ResourceLocation plantRecipeId(ChemicalRecipe.Kind kind, int stop) {
        return ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, switch (kind) {
            case REFINING -> "refining/ethanol";
            case REACTING -> "reacting/polymer";
            case GROWING -> "growing/quartz";
            case DRILLING -> "drilling/iron";
            case COLLIDING -> stop == ChemicalPlantBlockEntity.MAX_STOP ? "colliding/nether_star" : "colliding/darmstadtium_ingot";
        });
    }

    static ChemicalRecipe plantRecipe(GameTestHelper helper, ChemicalRecipe.Kind kind, int stop) {
        ResourceLocation id = plantRecipeId(kind, stop);
        return helper.getLevel().getRecipeManager().byKey(id)
                .map(holder -> (ChemicalRecipe) holder.value())
                .orElseThrow(() -> new GameTestAssertException("no recipe " + id));
    }

    /** Throughput and price per bucket, for a machine whose product is a fluid. */
    private static String perBucket(double perTick, int millibuckets, int ticksPerOperation) {
        double perTickMb = millibuckets / (double) Math.max(1, ticksPerOperation);
        return String.format(Locale.ROOT, "%,d mB in %d ticks = %.1f mB/t, %,.0f FE a bucket",
                millibuckets, ticksPerOperation, perTickMb, Math.abs(perTick) / perTickMb * 1000);
    }

    /** A face with a full slot of energy upgrades behind it has no rate to print. */
    private static String rate(int perTick) {
        return perTick == Integer.MAX_VALUE ? "uncapped" : String.format(Locale.ROOT, "%,d", perTick);
    }

    /**
     * What a machine that spends FE to work pays: its energy tier's figure, a tick, for one item
     * of its lot, bare. A line a block of
     * ours, by its id: the {@code energyTier} key it reads and how many times the tier's figure
     * one item costs on the rig as it stands, or no key and why what it draws is no price.
     * Every row read with {@link Expect#SPENDS} asks here in its bare reading ({@link #tier});
     * a block that spends and has no line is red.
     */
    private record Tiered(@Nullable ModConfigSpec.IntValue key, ToDoubleFunction<MachineBlockEntity> times, String note) {
        static Tiered on(ModConfigSpec.IntValue key) {
            return new Tiered(key, machine -> 1, "");
        }

        static Tiered none(String why) {
            return new Tiered(null, machine -> 1, why);
        }
    }

    private static final Map<String, Tiered> ENERGY_TIER = Map.ofEntries(
            Map.entry("resonance_crusher", Tiered.on(ServerConfig.CRUSHER_ENERGY_TIER)),
            Map.entry("block_shifter", Tiered.on(ServerConfig.SHIFTER_ENERGY_TIER)),
            Map.entry("harvester", Tiered.on(ServerConfig.HARVESTER_ENERGY_TIER)),
            Map.entry("pump", Tiered.on(ServerConfig.PUMP_ENERGY_TIER)),
            Map.entry("arc_pylon", Tiered.on(ServerConfig.PYLON_ENERGY_TIER)),
            Map.entry("refinery", Tiered.on(ServerConfig.REFINERY_ENERGY_TIER)),
            Map.entry("chemical_reactor", Tiered.on(ServerConfig.REACTOR_ENERGY_TIER)),
            Map.entry("growth_chamber", Tiered.on(ServerConfig.CHAMBER_ENERGY_TIER)),
            // One rig in its chunk: several at work there share what one brings up, and its price.
            Map.entry("drilling_rig", Tiered.on(ServerConfig.RIG_ENERGY_TIER)),
            // Each row collides what its ring is just fast enough for (NewMachineTests has the faster ones).
            Map.entry("particle_collider", Tiered.on(ServerConfig.COLLIDER_ENERGY_TIER)),
            // The tier is the furnace on copper coils; a hotter coil runs a lot shorter and draws
            // more by the ratio of the heats, so an item costs the same on any coil.
            Map.entry("electric_blast_furnace", new Tiered(ServerConfig.EBF_ENERGY_TIER,
                    machine -> ((ElectricBlastFurnaceBlockEntity) machine).heat()
                            / (double) Math.max(1, ServerConfig.EBF_COPPER_COIL_HEAT.get()),
                    " times its coils' heat over copper's")),
            Map.entry("crystal_charger",
                    Tiered.none("what it draws is the charge it puts into the crystals, no price of an operation")));

    /** The energy tier every machine that has one is shipped with, by its block's id. */
    static Map<String, Integer> shippedTiers() {
        Map<String, Integer> tiers = new TreeMap<>();
        ENERGY_TIER.forEach((id, line) -> {
            if (line.key() != null) {
                tiers.put(id, line.key().getDefault());
            }
        });
        return tiers;
    }

    /**
     * The {@code tier} reading of a row that spends: what the bare machine paid a tick it
     * worked, for one item of its lot, is its tier's figure, to the hundredth.
     */
    private static void tier(String name, Meter meter, MachineBlockEntity machine) {
        String id = BuiltInRegistries.BLOCK.getKey(machine.getBlockState().getBlock()).getPath();
        Tiered line = ENERGY_TIER.get(id);
        if (line == null) {
            throw new GameTestAssertException(name + ": " + id + " spends FE to work and has no line in "
                    + "EnergyBalanceTests.ENERGY_TIER: name the energyTier key it reads, or say why what it draws is no price");
        }
        if (line.key() == null) {
            note(name, "tier", "none: " + line.note());
            return;
        }
        int tier = line.key().get();
        double figure = EnergyTier.perTick(tier) * line.times().applyAsDouble(machine);
        int lot = Math.max(1, machine.maxBatch());
        double paid = meter.paidATickWorked() / lot;
        if (Math.abs(paid - figure) > figure / 100) {
            throw new GameTestAssertException(String.format(Locale.ROOT,
                    "%s: bare it pays %,.1f FE a tick for one item (%,.1f for its lot of %d), and its energy tier %d "
                            + "says %,.1f (%,d FE a tick%s)",
                    name, paid, paid * lot, lot, tier, figure, EnergyTier.perTick(tier), line.note()));
        }
        note(name, "tier", String.format(Locale.ROOT, "%d: %,.0f FE a tick for one item bare (%,d FE a tick%s), a lot of %d",
                tier, paid, EnergyTier.perTick(tier), line.note(), lot));
    }

    /**
     * The calculator's page of a multiblock against the machine itself: the plan at the standing
     * box's size, on its coils, bare or fitted as the reading was, has the machine's lot and
     * ticks, and its FE a tick is what the buffer just saw. What the plan reckons with and a rig
     * does not have is put to it: the furnace's efficiency, the tap's depth, the array's weather.
     */
    private static void plan(GameTestHelper helper, String name, MachineBlockEntity machine, boolean fitted, double measured) {
        if (!(machine instanceof MultiblockControllerBlockEntity controller)) {
            return;
        }
        MultiblockPlan plan = MultiblockPlanTests.standing(helper, controller);
        if (fitted) {
            for (UpgradeType type : plan.upgradesTaken()) {
                plan.fit(type, plan.maxUpgrades(type));
            }
        }
        double share = 1;
        MultiblockPlan.Choice choice;
        switch (controller) {
            case AnnihilationFurnaceBlockEntity furnace -> {
                choice = MultiblockPlan.burning(new ItemStack(name.contains("obsidian") ? Items.OBSIDIAN : Items.STONE));
                share = furnace.heatPermille() / 1000.0 * furnace.loadPermille() / 1000.0;
            }
            case GeothermalTapBlockEntity tap -> {
                choice = plan.choices(helper.getLevel().getRecipeManager()).getFirst();
                share = tap.depthFactor();
            }
            case TeslaArrayBlockEntity array -> choice = plan.choices(helper.getLevel().getRecipeManager()).stream()
                    .filter(weather -> weather.factor() == array.weatherFactor()).findFirst()
                    .orElseThrow(() -> new GameTestAssertException(name + ": the calculator has no weather of x" + array.weatherFactor()));
            case ElectricBlastFurnaceBlockEntity furnace -> {
                choice = MultiblockPlanTests.steel(helper);
                helper.assertValueEqual(plan.coil().heat(), furnace.heat(), name + ": the heat of the coils the plan was given");
                helper.assertValueEqual(plan.figures(choice).ticks(), furnace.ticksForOperation(furnace.lotTicksFor(choice.ticks(), choice.heat())),
                        name + ": the ticks the calculator says a lot takes");
            }
            case ChemicalPlantBlockEntity plant -> {
                choice = MultiblockPlan.choice(plantRecipe(helper, plant.recipeKind(), plant.stop()));
                helper.assertValueEqual(plan.figures(choice).ticks(), plant.ticksForOperation(choice.ticks()),
                        name + ": the ticks the calculator says a lot takes");
            }
            default -> throw new GameTestAssertException(name + ": no line in EnergyBalanceTests.plan for what its calculator reckons with");
        }
        MultiblockPlan.Figures figures = plan.figures(choice);
        if (!plan.continuous()) {
            helper.assertValueEqual(figures.lot(), controller.maxBatch(), name + ": the lot the calculator says it works");
        }
        double told = figures.fe() * share;
        note(name, "plan", String.format(Locale.ROOT, "%s, its calculator says %,.0f FE/t and its buffer saw %,.0f",
                fitted ? "fitted" : "bare", told, Math.abs(measured)));
        helper.assertTrue(Math.abs(told - Math.abs(measured)) <= Math.max(1, told / 50), String.format(Locale.ROOT,
                "%s %s: its calculator says %,.1f FE a tick and its buffer saw %,.1f", name, fitted ? "fitted" : "bare",
                told, Math.abs(measured)));
    }

    private static void note(String machine, String fit, String text) {
        ActualGenerators.LOGGER.info(String.format(Locale.ROOT, "[balance] %-22s %-4s %s", machine, fit, text));
    }

    // ------------------------------------------------------------------ rigs

    /**
     * A machine's rig in three parts, so that a balance reading and a station of the bench world
     * ({@link BenchStations}) stand up the same thing: what stands round the machine before it is
     * placed, the placing itself (run again before every reading, so nothing is carried over),
     * and what a tick of running needs so that nothing but the machine's own rate limits it.
     */
    record Rig(Supplier<? extends MachineBlockEntity> machine, Runnable surround, Runnable place, Runnable upkeep) {
    }

    private static final Runnable NOTHING = () -> {
    };

    /**
     * The Electric Blast Furnace at a stop from {@code corner}, every coil course of {@code coil}:
     * a netherite item input hatch in the west wall kept two thirds iron dust and a third calcite
     * blend, a netherite output hatch in the east wall emptied, an energy input hatch in the back.
     * Placing puts the controller and the hatches down fresh.
     */
    static Rig electricBlastFurnace(GameTestHelper helper, BlockPos corner, int stop,
                                    net.minecraft.world.level.block.Block coil) {
        BlockPos controller = MultiblockRigs.controllerPos(corner, ElectricBlastFurnaceBlockEntity.side(stop));
        BlockPos inlet = MultiblockRigs.furnaceInlet(corner, stop);
        BlockPos outlet = MultiblockRigs.furnaceOutlet(corner, stop);
        BlockPos power = MultiblockRigs.furnacePower(corner, stop);
        return new Rig(() -> at(helper, controller, ElectricBlastFurnaceBlockEntity.class), NOTHING,
                () -> {
                    for (BlockPos pos : List.of(controller, inlet, outlet, power)) {
                        helper.setBlock(pos, Blocks.AIR);
                    }
                    MultiblockRigs.buildElectricFurnace(helper, corner, stop, coil, pos -> true);
                    helper.setBlock(inlet, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                    helper.setBlock(outlet, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                    helper.setBlock(power, ModBlocks.ENERGY_INPUT_HATCH.get());
                },
                () -> {
                    IItemHandler charge = at(helper, inlet, HatchBlockEntity.class).items();
                    int dust = charge.getSlots() * 2 / 3;
                    for (int slot = 0; slot < charge.getSlots(); slot++) {
                        net.minecraft.world.item.Item item = slot < dust ? ModItems.IRON_DUST.get() : ModItems.CALCITE_BLEND.get();
                        int room = charge.getSlotLimit(slot) - charge.getStackInSlot(slot).getCount();
                        if (room > 0) {
                            charge.insertItem(slot, new ItemStack(item, room), false);
                        }
                    }
                    empty(at(helper, outlet, HatchBlockEntity.class).items());
                });
    }

    /**
     * A chemical plant at a stop from {@code corner}, running {@link #plantRecipeId}: a netherite
     * hatch for everything that recipe takes and makes where {@link MultiblockRigs.PlantHatches}
     * puts it, the inputs kept full and the outputs emptied, and an energy input hatch. Placing
     * puts the controller and the hatches down fresh, and the plant is under way
     * ({@link #underWay}).
     */
    static Rig chemicalPlant(GameTestHelper helper, BlockPos corner, ChemicalRecipe.Kind kind, int stop) {
        BlockPos controller = MultiblockRigs.plantController(corner, kind, stop);
        List<MultiblockRigs.PlantDoor> doors = new ArrayList<>();
        Supplier<ChemicalRecipe> recipe = com.google.common.base.Suppliers.memoize(() -> plantRecipe(helper, kind, stop));
        return new Rig(() -> at(helper, controller, ChemicalPlantBlockEntity.class), NOTHING,
                () -> {
                    doors.clear();
                    for (MultiblockRigs.PlantDoor door : MultiblockRigs.PlantHatches.of(corner, kind, stop).doors()) {
                        boolean in = door.direction() == HatchDirection.INPUT;
                        boolean used = switch (door.kind()) {
                            case ITEM -> !(in ? recipe.get().ingredients() : recipe.get().results()).isEmpty();
                            case FLUID -> !(in ? recipe.get().fluidIngredients() : recipe.get().fluidResults()).isEmpty();
                            default -> true;
                        };
                        if (used) {
                            doors.add(door);
                            helper.setBlock(door.at(), Blocks.AIR);
                        }
                    }
                    helper.setBlock(controller, Blocks.AIR);
                    MultiblockRigs.buildPlant(helper, corner, kind, stop, pos -> true);
                    for (MultiblockRigs.PlantDoor door : doors) {
                        helper.setBlock(door.at(), ModBlocks.hatch(door.kind(), door.direction(),
                                door.kind() == HatchKind.ENERGY ? MachineTier.NONE : MachineTier.NETHERITE).get());
                    }
                    underWay(helper, at(helper, controller, ChemicalPlantBlockEntity.class));
                },
                () -> {
                    for (MultiblockRigs.PlantDoor door : doors) {
                        if (door.kind() == HatchKind.ENERGY) {
                            continue;
                        }
                        HatchBlockEntity hatch = at(helper, door.at(), HatchBlockEntity.class);
                        boolean in = door.direction() == HatchDirection.INPUT;
                        if (door.kind() == HatchKind.ITEM) {
                            if (in) {
                                stock(hatch.items(), recipe.get().ingredients());
                            } else {
                                empty(hatch.items());
                            }
                        } else if (in) {
                            FluidTank tank = hatch.tank();
                            int room = tank.getCapacity() - tank.getFluidAmount();
                            if (room > 0) {
                                tank.fill(new FluidStack(source(recipe.get().fluidIngredients().getFirst()), room),
                                        IFluidHandler.FluidAction.EXECUTE);
                            }
                        } else {
                            hatch.tank().drain(hatch.tank().getFluidAmount(), IFluidHandler.FluidAction.EXECUTE);
                        }
                    }
                });
    }

    /**
     * A Drilling Rig at the bottom, a collider's beam at the top and a chamber no other test's
     * piston or rig sets back: what is read of them is the work, and the way to it has its own
     * tests ({@code NewMachineTests}).
     */
    static void underWay(GameTestHelper helper, ChemicalPlantBlockEntity plant) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = plant.saveWithoutMetadata(registries);
        long now = helper.getLevel().getGameTime();
        switch (plant.recipeKind()) {
            case GROWING -> tag.putLong("QuietUntil", now + 1_000_000);
            case DRILLING -> tag.putInt("Depth", 1_000_000);
            case COLLIDING -> {
                tag.putInt("Beam", 1_000_000);
                // It coasts down from now on until it is driven: called again where the work begins, a tick or two later.
                tag.putLong("DrivenAt", now);
            }
            default -> {
                return;
            }
        }
        plant.loadWithComponents(tag, registries);
    }

    /** Fills a hatch with everything a recipe takes, each ingredient in as many of the slots as its share. */
    static void stock(IItemHandler slots, List<SizedIngredient> ingredients) {
        int whole = ingredients.stream().mapToInt(SizedIngredient::count).sum();
        int slot = 0;
        int counted = 0;
        for (SizedIngredient ingredient : ingredients) {
            counted += ingredient.count();
            int left = ingredients.size() - 1 - ingredients.indexOf(ingredient);
            // At least one slot each, and one left for everything still to come.
            int upTo = Math.min(slots.getSlots() - left, Math.max(slot + 1, slots.getSlots() * counted / whole));
            for (; slot < upTo; slot++) {
                int room = slots.getSlotLimit(slot) - slots.getStackInSlot(slot).getCount();
                if (room > 0) {
                    slots.insertItem(slot, ingredient.getItems()[0].copyWithCount(room), false);
                }
            }
        }
    }

    /** The source of the first fluid an ingredient takes: a tag of water names flowing water too. */
    static net.minecraft.world.level.material.Fluid source(SizedFluidIngredient ingredient) {
        for (FluidStack option : ingredient.getFluids()) {
            if (option.getFluid().isSource(option.getFluid().defaultFluidState())) {
                return option.getFluid();
            }
        }
        throw new GameTestAssertException("no source fluid in " + List.of(ingredient.getFluids()));
    }

    static Rig corrosionCell(GameTestHelper helper, BlockPos at) {
        Supplier<CorrosionCellBlockEntity> cell = () -> at(helper, at, CorrosionCellBlockEntity.class);
        return new Rig(cell, NOTHING,
                () -> place(helper, at, ModBlocks.CORROSION_CELL.get()),
                () -> {
                    fill(cell.get().inputHandler(), Items.COPPER_BLOCK);
                    empty(cell.get().outputHandler());
                });
    }

    /** Sixteen blocks of still water above it; whoever calls this keeps the column from running off. */
    static Rig hydrostatic(GameTestHelper helper, BlockPos at) {
        return new Rig(() -> at(helper, at, HydrostaticGeneratorBlockEntity.class),
                () -> {
                    for (int y = 1; y <= 16; y++) {
                        helper.setBlock(at.above(y), Blocks.WATER);
                    }
                },
                () -> place(helper, at, ModBlocks.HYDROSTATIC_GENERATOR.get()),
                NOTHING);
    }

    static Rig photovore(GameTestHelper helper, BlockPos at) {
        List<BlockPos> pantry = pantry(at);
        return new Rig(() -> at(helper, at, PhotovoreBlockEntity.class), NOTHING,
                () -> {
                    pantry.forEach(pos -> helper.setBlock(pos, Blocks.GLOWSTONE));
                    place(helper, at, ModBlocks.PHOTOVORE.get());
                },
                () -> pantry.forEach(pos -> {
                    if (helper.getBlockState(pos).isAir()) {
                        helper.setBlock(pos, Blocks.GLOWSTONE);
                    }
                }));
    }

    /** A spawner east of it: the game's own, or one that reads as a fully modified one. */
    static Rig spawnerSiphon(GameTestHelper helper, BlockPos at, boolean modified) {
        return new Rig(() -> at(helper, at, SpawnerSiphonBlockEntity.class),
                () -> {
                    helper.setBlock(at.east(), Blocks.SPAWNER);
                    if (modified) {
                        modifySpawner(helper, at.east(), MODIFIED_SPAWN_COUNT, MODIFIED_DELAY);
                    }
                },
                () -> place(helper, at, ModBlocks.SPAWNER_SIPHON.get()),
                NOTHING);
    }

    static Rig enchantmentCombustor(GameTestHelper helper, BlockPos at) {
        Supplier<EnchantmentCombustorBlockEntity> combustor =
                () -> at(helper, at, EnchantmentCombustorBlockEntity.class);
        return new Rig(combustor, NOTHING,
                () -> place(helper, at, ModBlocks.ENCHANTMENT_COMBUSTOR.get()),
                () -> {
                    combustor.get().inputHandler().insertItem(0, book(helper, Enchantments.SHARPNESS, 5), false);
                    empty(combustor.get().outputHandler());
                });
    }

    static Rig resonanceCrusher(GameTestHelper helper, BlockPos at) {
        Supplier<ResonanceCrusherBlockEntity> crusher = () -> at(helper, at, ResonanceCrusherBlockEntity.class);
        return new Rig(crusher, NOTHING,
                () -> {
                    place(helper, at, ModBlocks.RESONANCE_CRUSHER.get());
                    // Taught, not calibrating: a calibration run is four times as long and would
                    // read as a quarter of the crusher's real appetite.
                    crusher.get().applyLearned(List.of(IRON_RECIPE));
                },
                () -> {
                    fill(crusher.get().inputHandler(), Items.IRON_ORE);
                    empty(crusher.get().outputHandler());
                });
    }

    static Rig crystalCharger(GameTestHelper helper, BlockPos at) {
        Supplier<CrystalChargerBlockEntity> charger = () -> at(helper, at, CrystalChargerBlockEntity.class);
        return new Rig(charger, NOTHING,
                () -> place(helper, at, ModBlocks.CRYSTAL_CHARGER.get()),
                () -> {
                    fill(charger.get().inputHandler(), ModItems.LEAD_FLUX_CRYSTAL.get());
                    empty(charger.get().outputHandler());
                });
    }

    /**
     * A tick of an Annihilation Furnace's upkeep: a batch in the slots and no more. Stuffing them
     * is what costs efficiency, and a reading wants the ceiling, not a warehouse's worth of
     * penalty. Slot after slot, because the largest box's batch is more than one slot holds.
     */
    static void stoke(AnnihilationFurnaceBlockEntity box, net.minecraft.world.item.Item fuel) {
        int room = box.maxBatch() - box.held();
        if (room <= 0) {
            return;
        }
        IItemHandler slots = box.inputItems();
        ItemStack rest = new ItemStack(fuel, room);
        for (int slot = 0; slot < slots.getSlots() && !rest.isEmpty(); slot++) {
            rest = slots.insertItem(slot, rest, false);
        }
    }

    /**
     * A tick of a Crude Blast Furnace's upkeep: coal, iron dust and blend into the inlet hatch's
     * first three slots and everything out of the outlet's. Hands back what it took out.
     */
    static int charge(GameTestHelper helper, BlockPos inlet, BlockPos outlet) {
        IItemHandler items = at(helper, inlet, HatchBlockEntity.class).items();
        items.insertItem(0, new ItemStack(Items.COAL, 64), false);
        items.insertItem(1, new ItemStack(ModItems.IRON_DUST.get(), 64), false);
        items.insertItem(2, new ItemStack(ModItems.CALCITE_BLEND.get(), 64), false);
        IItemHandler products = at(helper, outlet, HatchBlockEntity.class).items();
        int taken = 0;
        for (int slot = 0; slot < products.getSlots(); slot++) {
            taken += products.extractItem(slot, 64, false).getCount();
        }
        return taken;
    }

    /** Fills every slot to its limit, so the machine is never waiting on its inputs. */
    static void fill(IItemHandler handler, net.minecraft.world.item.Item item) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            int room = handler.getSlotLimit(slot) - handler.getStackInSlot(slot).getCount();
            if (room > 0) {
                handler.insertItem(slot, new ItemStack(item, room), false);
            }
        }
    }

    /** Empties every slot, so the machine is never waiting on its outputs either. */
    static void empty(IItemHandler handler) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            handler.extractItem(slot, Integer.MAX_VALUE, false);
        }
    }

    /**
     * A photovore's larder: everything within two blocks of it and no lower than the floor it
     * stands on. A fitted one eats nine light sources a meal and a meal every couple of seconds,
     * so a larder of a couple of dozen would leave it standing about waiting for a rescan.
     */
    private static List<BlockPos> pantry(BlockPos machine) {
        List<BlockPos> around = new ArrayList<>();
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y <= 2; y++) {
                for (int z = -2; z <= 2; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        around.add(machine.offset(x, y, z));
                    }
                }
            }
        }
        return around;
    }

    /**
     * Writes spawn count and delays into a spawner the way an upgrade mod's modifiers would.
     *
     * <p>Through the spawner's own save/load pair, because {@code BaseSpawner} exposes no setters —
     * the same route the siphon itself takes to push the countdown back out.
     */
    private static void modifySpawner(GameTestHelper helper, BlockPos pos, int count, int delay) {
        SpawnerBlockEntity spawner = at(helper, pos, SpawnerBlockEntity.class);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag tag = spawner.saveWithoutMetadata(registries);
        tag.putShort("SpawnCount", (short) count);
        tag.putShort("MinSpawnDelay", (short) delay);
        tag.putShort("MaxSpawnDelay", (short) delay);
        spawner.loadWithComponents(tag, registries);
    }

    static ItemStack book(GameTestHelper helper, ResourceKey<Enchantment> enchantment, int level) {
        Holder<Enchantment> holder = helper.getLevel().registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(enchantment);
        ItemStack stack = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        stored.set(holder, level);
        stack.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return stack;
    }

    static <T> T at(GameTestHelper helper, BlockPos pos, Class<T> type) {
        Object entity = helper.getBlockEntity(pos);
        if (type.isInstance(entity)) {
            return type.cast(entity);
        }
        throw new GameTestAssertException("no " + type.getSimpleName() + " at " + pos);
    }
}
