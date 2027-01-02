package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.CorrosionCellBlockEntity;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.item.gear.ArcCutterItem;
import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.SuitLook;
import dev.symo.actualgenerators.item.gear.Tuning;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.MachineTuning;
import dev.symo.actualgenerators.machine.OverclockState;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.SidedEnergyWrapper;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeInventory;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.menu.AreaMachineMenu;
import dev.symo.actualgenerators.menu.BlockShifterMenu;
import dev.symo.actualgenerators.menu.CorrosionCellMenu;
import dev.symo.actualgenerators.menu.DialogText;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.FluxCouplerMenu;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.menu.HatchMenu;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.menu.MachineCardMenu;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.menu.NetworkOverviewMenu;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.PadCards;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.RedstoneHatchMenu;
import dev.symo.actualgenerators.menu.StatisticsMenu;
import dev.symo.actualgenerators.menu.TeslaArrayMenu;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.WindowText;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.storage.StoreAddOnBlock;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Covers the machine framework's promises: the speed ceiling, overclocks scaling past it,
 * superlinear energy cost, and — the mechanic the whole design hangs on — an overclock that
 * survives recipe boundaries and only decays when a machine is idle or unpowered.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class MachineFrameworkTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final BlockPos MACHINE = new BlockPos(2, 1, 2);
    private static final double EPSILON = 1.0e-6;

    private MachineFrameworkTests() {
    }

    // ------------------------------------------------------------------ upgrades and scaling

    @GameTest(template = EMPTY)
    public static void speedUpgradesStopAtTheCeiling(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;

        assertNear(helper, 1.0, tuning.speedMultiplier(0), "an unupgraded machine runs at base speed");
        assertNear(helper, 3.0, tuning.speedMultiplier(4), "four speed upgrades reach the ceiling");
        assertNear(helper, 3.0, tuning.speedMultiplier(64), "extra speed upgrades do nothing past the ceiling");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void overclockScalesPastTheSpeedCeiling(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;
        double ceiling = tuning.speedMultiplier(tuning.maxSpeedUpgrades());

        double cold = tuning.totalSpeedMultiplier(4, 4, 0.0);
        double hot = tuning.totalSpeedMultiplier(4, 4, 1.0);

        assertNear(helper, ceiling, cold, "a cold machine is capped at the speed ceiling");
        helper.assertTrue(hot > ceiling, "a ramped-up overclock must beat the speed ceiling");
        assertNear(helper, 9.0, hot, "four speed plus four overclock upgrades reach 9x");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void energyCostRisesSuperlinearly(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;
        int base = 100;

        int atBase = tuning.energyPerTick(base, 1.0);
        int atDouble = tuning.energyPerTick(base, 2.0);
        int atMax = tuning.energyPerTick(base, 9.0);

        helper.assertValueEqual(atBase, base, "base speed costs the base rate");
        helper.assertValueEqual(atDouble, base * 4, "double speed costs four times the power");
        helper.assertValueEqual(atMax, base * 81, "9x speed costs 81x the power");
        helper.assertTrue(atDouble > atBase * 2, "energy cost must be superlinear, not proportional");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void speedShortensOperations(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;

        helper.assertValueEqual(tuning.ticksForOperation(200, 1.0), 200, "base speed takes the base time");
        helper.assertValueEqual(tuning.ticksForOperation(200, 2.0), 100, "double speed halves the time");
        helper.assertTrue(tuning.ticksForOperation(1, 9.0) >= 1, "an operation never takes less than a tick");

        helper.succeed();
    }

    // ------------------------------------------------------------------ batching

    @GameTest(template = EMPTY)
    public static void stackUpgradesRaiseBatchSize(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;

        helper.assertValueEqual(tuning.maxBatch(0), 1, "an unupgraded machine processes one item at a time");
        helper.assertValueEqual(tuning.maxBatch(4), 9, "four stack upgrades process nine at a time");
        helper.assertValueEqual(tuning.maxBatch(64), 9, "batch size is capped, so one machine cannot hog a tick");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void batchCostsEnergyLinearly(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;
        int base = 100;

        helper.assertValueEqual(tuning.energyPerTick(base, 1.0, 1), base, "a batch of one costs the base rate");
        helper.assertValueEqual(tuning.energyPerTick(base, 1.0, 2), base * 2, "twice the batch costs twice the power");
        helper.assertValueEqual(tuning.energyPerTick(base, 1.0, 9), base * 9, "nine items cost nine times the power");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void batchingIsCheaperThanSpeedForTheSameThroughput(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;
        int base = 100;

        // Four times the throughput, bought two different ways.
        int viaBatch = tuning.energyPerTick(base, 1.0, 4);
        int viaSpeed = tuning.energyPerTick(base, 4.0, 1);

        helper.assertValueEqual(viaBatch, base * 4, "batching four items costs four times the power");
        helper.assertValueEqual(viaSpeed, base * 16, "running four times as fast costs sixteen times the power");
        helper.assertTrue(viaBatch < viaSpeed,
                "batching must be the efficient path and overclocking the expensive one");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void machinesNeverResolveMoreThanOneOperationPerTick(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;

        // However absurd the multiplier, the tick is the floor. This is what bounds the cost of
        // a machine to the server; throughput past this point comes from batching instead.
        helper.assertValueEqual(tuning.ticksForOperation(200, 1_000_000.0), 1,
                "an operation can never take less than one tick");
        helper.assertValueEqual(tuning.ticksForOperation(1, 9.0), 1,
                "a one-tick recipe stays at one tick");

        helper.assertTrue(!tuning.isSpeedSaturated(200, 9.0),
                "9x speed on a 200 tick recipe still has headroom");
        helper.assertTrue(tuning.isSpeedSaturated(200, 200.0),
                "once speed matches the recipe length the machine is saturated");
        helper.assertTrue(tuning.isSpeedSaturated(200, 400.0),
                "speed beyond saturation is wasted, and should be surfaced to the player");

        helper.succeed();
    }

    // ------------------------------------------------------------------ the overclock ramp

    @GameTest(template = EMPTY)
    public static void overclockReachesFullAfterTheConfiguredWork(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;
        OverclockState overclock = new OverclockState();

        for (int tick = 0; tick < tuning.overclockRampTicks(); tick++) {
            overclock.tick(true, tuning);
        }

        helper.assertTrue(overclock.isRampedUp(tuning), "the ramp should be full after exactly the configured ticks");
        assertNear(helper, 1.0, overclock.progress(tuning), "a full ramp reads as 1.0");
        helper.assertTrue(!overclock.tick(true, tuning) && !new OverclockState().tick(false, tuning),
                "a ramp that is full and works on, or empty and stands still, has nothing new to save");

        overclock.tick(true, tuning);
        assertNear(helper, 1.0, overclock.progress(tuning), "the ramp must not climb past full");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void overclockSurvivesRecipeBoundaries(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;
        OverclockState overclock = new OverclockState();

        // Work through several "recipes" back to back. Nothing here signals a recipe boundary,
        // because a boundary must not mean anything to the ramp.
        for (int recipe = 0; recipe < 5; recipe++) {
            double before = overclock.progress(tuning);
            for (int tick = 0; tick < 100; tick++) {
                overclock.tick(true, tuning);
            }
            helper.assertTrue(overclock.progress(tuning) > before,
                    "the ramp must keep climbing across recipe boundaries, never reset");
        }

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void overclockDecaysOnlyWhenThereIsNoWork(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;
        OverclockState overclock = new OverclockState();

        for (int tick = 0; tick < tuning.overclockRampTicks(); tick++) {
            overclock.tick(true, tuning);
        }
        double full = overclock.progress(tuning);

        // Still working: the ramp holds.
        for (int tick = 0; tick < 200; tick++) {
            overclock.tick(true, tuning);
        }
        assertNear(helper, full, overclock.progress(tuning), "a busy machine never cools down");

        // Out of work: it falls.
        for (int tick = 0; tick < 100; tick++) {
            overclock.tick(false, tuning);
        }
        helper.assertTrue(overclock.progress(tuning) < full, "an idle machine must cool down");

        // And all the way to cold within the configured decay window.
        for (int tick = 0; tick < tuning.overclockDecayTicks(); tick++) {
            overclock.tick(false, tuning);
        }
        helper.assertTrue(overclock.isCold(), "the ramp should reach cold within the decay window");

        helper.succeed();
    }

    // ------------------------------------------------------------------ side configuration

    @GameTest(template = EMPTY)
    public static void sideConfigFollowsTheMachineFacing(GameTestHelper helper) {
        SideConfig config = SideConfig.of(IoMode.DISABLED, IoMode.DISABLED, IoMode.DISABLED);
        config.set(TransferKind.ENERGY, RelativeSide.BACK, IoMode.OUTPUT);

        // "Output from the back" must mean the back whichever way the machine points.
        helper.assertValueEqual(config.get(TransferKind.ENERGY, Direction.NORTH, Direction.SOUTH), IoMode.OUTPUT,
                "a machine facing north outputs to the south");
        helper.assertValueEqual(config.get(TransferKind.ENERGY, Direction.EAST, Direction.WEST), IoMode.OUTPUT,
                "a machine facing east outputs to the west");
        helper.assertValueEqual(config.get(TransferKind.ENERGY, Direction.NORTH, Direction.NORTH), IoMode.DISABLED,
                "the front stays disabled");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void sideConfigRoundTripsThroughASnapshot(GameTestHelper helper) {
        SideConfig original = SideConfig.of(IoMode.INPUT, IoMode.DISABLED, IoMode.BOTH);
        original.set(TransferKind.ITEM, RelativeSide.TOP, IoMode.OUTPUT);
        original.set(TransferKind.FLUID, RelativeSide.LEFT, IoMode.INPUT);

        SideConfig pasted = SideConfig.empty();
        pasted.loadOrdinals(original.toOrdinals());

        helper.assertTrue(original.equals(pasted), "a copied configuration must paste back identically");

        // A snapshot of the wrong size is ignored rather than half-applied.
        SideConfig untouched = SideConfig.of(IoMode.INPUT, IoMode.INPUT, IoMode.INPUT);
        SideConfig expected = untouched.copy();
        untouched.loadOrdinals(java.util.List.of(1, 2, 3));
        helper.assertTrue(untouched.equals(expected), "a malformed snapshot must not be partially applied");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void sideConfigSurvivesSaveAndLoad(GameTestHelper helper) {
        SideConfig original = SideConfig.of(IoMode.BOTH, IoMode.OUTPUT, IoMode.INPUT);
        original.set(TransferKind.ENERGY, RelativeSide.BOTTOM, IoMode.DISABLED);

        SideConfig loaded = SideConfig.empty();
        loaded.load(original.save());

        helper.assertTrue(original.equals(loaded), "side configuration must survive a save/load round trip");
        helper.succeed();
    }

    // ------------------------------------------------------------------ redstone

    @GameTest(template = EMPTY)
    public static void redstoneModesGateRunning(GameTestHelper helper) {
        helper.assertTrue(RedstoneMode.ALWAYS.canRun(true) && RedstoneMode.ALWAYS.canRun(false),
                "ALWAYS ignores redstone");
        helper.assertTrue(RedstoneMode.WITH_SIGNAL.canRun(true) && !RedstoneMode.WITH_SIGNAL.canRun(false),
                "WITH_SIGNAL needs power");
        helper.assertTrue(!RedstoneMode.WITHOUT_SIGNAL.canRun(true) && RedstoneMode.WITHOUT_SIGNAL.canRun(false),
                "WITHOUT_SIGNAL needs no power");
        // Three and no fourth: "Off" went on 2026-12-17, and a save that still holds it reads as Ignored.
        helper.assertTrue(RedstoneMode.values().length == 3,
                "a redstone mode is Ignored, Needs a signal or Needs no signal, and there are " + RedstoneMode.values().length);
        helper.assertTrue(RedstoneMode.byOrdinal(3) == RedstoneMode.ALWAYS,
                "a saved fourth mode reads as Ignored, and it read as " + RedstoneMode.byOrdinal(3));
        for (RedstoneMode mode : RedstoneMode.values()) {
            helper.assertTrue(mode.canRun(true) || mode.canRun(false), mode + " never runs: a mode that is only off is no mode");
        }

        helper.succeed();
    }

    // ------------------------------------------------------------------ energy buffer

    @GameTest(template = EMPTY)
    public static void energyBufferRespectsItsTransferRate(GameTestHelper helper) {
        MachineEnergyStorage storage = new MachineEnergyStorage(10_000, 100, 100, () -> {
        });

        helper.assertValueEqual(storage.receiveEnergy(1_000, false), 100, "a single insert is capped by the rate");
        helper.assertValueEqual(storage.getEnergyStored(), 100, "only the accepted energy is stored");

        helper.assertValueEqual(storage.extractEnergy(1_000, true), 100, "a simulated extract is capped too");
        helper.assertValueEqual(storage.getEnergyStored(), 100, "simulating must not move energy");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void internalTransfersIgnoreTheTransferRate(GameTestHelper helper) {
        MachineEnergyStorage storage = new MachineEnergyStorage(10_000, 100, 100, () -> {
        });

        // A generator's own output is not throttled by what its faces can push.
        helper.assertValueEqual(storage.generate(5_000), 5_000L, "internal generation ignores the transfer rate");
        helper.assertValueEqual(storage.consume(4_000), 4_000L, "internal consumption ignores the transfer rate");
        helper.assertValueEqual(storage.getEnergyStored(), 1_000, "the buffer tracks both");

        helper.assertValueEqual(storage.consume(9_999), 1_000L, "consuming cannot go below empty");

        helper.succeed();
    }

    /**
     * A buffer whose capacity shrinks -- upgrades pulled, a hatch gone, a box come apart --
     * keeps what it held: nothing more goes in until it is spent down, and the capability view
     * reports it full, but not an FE is thrown away (the rule since the hatch grades, 2026-09-09;
     * it used to spill the excess).
     */
    @GameTest(template = EMPTY)
    public static void shrinkingCapacityKeepsTheEnergyAndTakesNoMore(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;
        long baseCapacity = 10_000;

        long upgraded = tuning.capacity(baseCapacity, tuning.maxUpgrades(UpgradeType.ENERGY));
        helper.assertValueEqual(upgraded,
                baseCapacity + Math.round(baseCapacity * tuning.capacityPerEnergyUpgrade()
                        * tuning.maxUpgrades(UpgradeType.ENERGY)),
                "a full slot of energy upgrades gives what the tuning says it gives");
        helper.assertTrue(upgraded > baseCapacity, "and it is more than the bare buffer");

        MachineEnergyStorage storage = new MachineEnergyStorage(upgraded, 1_000, 1_000, () -> {
        });
        storage.generate(upgraded);
        helper.assertValueEqual(storage.stored(), upgraded, "the upgraded buffer fills");

        // Pulling the upgrades back out keeps the charge; it just cannot take any more.
        storage.setLimits(baseCapacity, 1_000, 1_000);
        helper.assertValueEqual(storage.capacity(), baseCapacity, "capacity actually shrank");
        helper.assertValueEqual(storage.stored(), upgraded, "and the buffer keeps what it held");
        helper.assertTrue(storage.isFull(), "which reads as full");
        helper.assertValueEqual(storage.room(), 0L, "with no room");
        helper.assertValueEqual(storage.generate(1), 0L, "so nothing more is made into it");
        helper.assertValueEqual(storage.receiveEnergy(1, false), 0, "or pushed into it");
        helper.assertValueEqual((long) storage.getEnergyStored(), baseCapacity, "and the capability sees a full buffer");
        helper.assertValueEqual(storage.consume(upgraded), upgraded, "while every FE of it can still be spent");

        helper.succeed();
    }

    /**
     * The FE capability is ints and a controller's buffer is not: ten netherite hatches lend
     * eighty billion. The capability's pair has to keep the FRACTION, or every bar another mod
     * draws (Jade's) reads full from two billion up. Below an int the figures are exact.
     */
    @GameTest(template = EMPTY)
    public static void aBufferBiggerThanAnIntReportsItsFractionThroughTheCapability(GameTestHelper helper) {
        MachineEnergyStorage huge = new MachineEnergyStorage(8_000_000_000L, 1, 1, () -> {
        });
        huge.generate(2_000_000_000L);
        helper.assertValueEqual(huge.getMaxEnergyStored(), Integer.MAX_VALUE, "the capacity is as big as an int gets");
        int quarter = huge.getEnergyStored();
        helper.assertTrue(Math.abs(quarter - Integer.MAX_VALUE / 4) <= 1,
                "a quarter full reads a quarter of that, not full: " + quarter);
        huge.generate(6_000_000_000L);
        helper.assertValueEqual(huge.getEnergyStored(), Integer.MAX_VALUE, "and full reads full");

        MachineEnergyStorage small = new MachineEnergyStorage(10_000, 1, 1, () -> {
        });
        small.generate(2_500);
        helper.assertValueEqual(small.getEnergyStored(), 2_500, "a buffer an int can hold reports exactly");
        helper.assertValueEqual(small.getMaxEnergyStored(), 10_000, "capacity too");
        helper.succeed();
    }

    /**
     * A machine that could not pay its next step asks its buffer to say when it can
     * ({@code MachineBlockEntity.pay}); every way the buffer goes up says so, once, and only at
     * the amount asked for. The balance table's fifth reading gates the wake through a face and
     * a hatch; this is the buffer's own three ways up, the one the table cannot reach included.
     */
    @GameTest(template = EMPTY)
    public static void aBufferSaysOnceWhenItHoldsWhatTheMachineWaitsFor(GameTestHelper helper) {
        int[] told = new int[1];
        MachineEnergyStorage storage = new MachineEnergyStorage(10_000, 1_000, 1_000, () -> {
        }, () -> {
        }, () -> told[0]++);

        storage.receiveEnergy(500, false);
        helper.assertValueEqual(told[0], 0, "nobody waits, so nobody is told");

        storage.wakeOnceItHolds(1_200);
        storage.receiveEnergy(600, true);
        helper.assertValueEqual(told[0], 0, "a simulated insert gives nothing");
        storage.receiveEnergy(600, false);
        helper.assertValueEqual(told[0], 0, "1,100 is short of the 1,200 it waits for");
        storage.receiveEnergy(100, false);
        helper.assertValueEqual(told[0], 1, "an insert that reaches it tells");
        storage.receiveEnergy(100, false);
        helper.assertValueEqual(told[0], 1, "once");

        storage.setEnergy(0);
        storage.wakeOnceItHolds(300);
        storage.generate(300);
        helper.assertValueEqual(told[0], 2, "the machine's own pull, or a hatch, tells as well");

        storage.setEnergy(0);
        storage.wakeOnceItHolds(300);
        storage.setEnergy(299);
        helper.assertValueEqual(told[0], 2, "a level set short of it does not tell");
        storage.setEnergy(5_000);
        helper.assertValueEqual(told[0], 3, "and one set past it does");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void facesOnlyAllowWhatTheyAreConfiguredFor(GameTestHelper helper) {
        MachineEnergyStorage storage = new MachineEnergyStorage(10_000, 100, 100, () -> {
        });
        storage.generate(5_000);

        SidedEnergyWrapper outputFace = new SidedEnergyWrapper(storage, IoMode.OUTPUT);
        helper.assertValueEqual(outputFace.receiveEnergy(100, false), 0, "an output face refuses incoming energy");
        helper.assertValueEqual(outputFace.extractEnergy(100, false), 100, "an output face gives energy out");
        helper.assertTrue(!outputFace.canReceive(), "an output face reports that it cannot receive");

        SidedEnergyWrapper inputFace = new SidedEnergyWrapper(storage, IoMode.INPUT);
        helper.assertValueEqual(inputFace.extractEnergy(100, false), 0, "an input face refuses to give energy out");
        helper.assertValueEqual(inputFace.receiveEnergy(100, false), 100, "an input face accepts energy");

        SidedEnergyWrapper both = new SidedEnergyWrapper(storage, IoMode.BOTH);
        helper.assertTrue(both.canReceive() && both.canExtract(), "a face set to both does both");

        helper.succeed();
    }

    // ------------------------------------------------------------------ upgrade slots

    @GameTest(template = EMPTY)
    public static void upgradeSlotsStopAtWhatTheMachineCounts(GameTestHelper helper) {
        int ceiling = MachineTuning.DEFAULT.maxUpgrades(UpgradeType.SPEED);
        UpgradeInventory upgrades = new UpgradeInventory(type -> true, type -> ceiling, () -> {
        });

        int speedSlot = UpgradeType.SPEED.ordinal();
        ItemStack wholeStack = new ItemStack(ModItems.SPEED_UPGRADE.get(), 64);
        ItemStack refused = upgrades.insertItem(speedSlot, wholeStack, false);

        helper.assertValueEqual(upgrades.getStackInSlot(speedSlot).getCount(), ceiling,
                "the slot should take only the upgrades the machine will count");
        helper.assertValueEqual(refused.getCount(), 64 - ceiling, "the rest belongs back in the player's hand");
        helper.assertValueEqual(upgrades.count(UpgradeType.SPEED), ceiling, "and that is what the machine sees");

        helper.assertTrue(upgrades.insertItem(speedSlot, new ItemStack(ModItems.SPEED_UPGRADE.get()), false)
                        .getCount() == 1,
                "a full slot takes no more");

        helper.succeed();
    }

    /**
     * The cap has to hold on the path a player actually uses. Clicking a stack into a slot never
     * calls {@code insertItem} — the slot sizes the click itself and writes the stack in — so
     * testing the handler alone would miss a slot that still swallowed all sixty-four.
     */
    @GameTest(template = EMPTY)
    public static void clickingAStackInIsCappedToo(GameTestHelper helper) {
        int ceiling = MachineTuning.DEFAULT.maxUpgrades(UpgradeType.SPEED);
        UpgradeInventory upgrades = new UpgradeInventory(type -> true, type -> ceiling, () -> {
        });
        SlotItemHandler slot = new SlotItemHandler(upgrades, UpgradeType.SPEED.ordinal(), 0, 0);

        ItemStack carried = new ItemStack(ModItems.SPEED_UPGRADE.get(), 64);
        ItemStack leftInHand = slot.safeInsert(carried, carried.getCount());

        helper.assertValueEqual(slot.getItem().getCount(), ceiling,
                "clicking a full stack in should leave only what the machine counts");
        helper.assertValueEqual(leftInHand.getCount(), 64 - ceiling, "the rest stays on the cursor");
        helper.assertValueEqual(slot.getMaxStackSize(carried), ceiling,
                "and the slot should report the ceiling, since that is what sizes the click");

        helper.succeed();
    }

    // ------------------------------------------------------------------ the screen's numbers

    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void bigEnergyNumbersSurviveTheSyncToTheScreen(GameTestHelper helper) {
        // Container data is sent as a signed 16-bit value, so anything past 32,767 has to travel
        // as a pair. A corrosion cell's buffer is 400,000, which is exactly the trap.
        helper.setBlock(MACHINE, ModBlocks.CORROSION_CELL.get());
        if (!(helper.getBlockEntity(MACHINE) instanceof CorrosionCellBlockEntity cell)) {
            throw new GameTestAssertException("no corrosion cell at " + MACHINE);
        }
        long capacity = cell.energyStorage().capacity();
        helper.assertTrue(capacity > Short.MAX_VALUE,
                "this test only proves anything with a buffer past the 16-bit line, got " + capacity);
        cell.energyStorage().setEnergy(capacity);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        CorrosionCellMenu menu = new CorrosionCellMenu(1, player.getInventory(), cell);

        helper.assertValueEqual(menu.energyCapacity(), capacity,
                "the screen must see the real buffer size, not a wrapped short");
        helper.assertValueEqual(menu.energyStored(), capacity,
                "and the real charge in it");

        // And past the 32-bit line as well, which is the reason a buffer counts in longs at all.
        long vast = 9_000_000_000L;
        cell.energyStorage().setLimits(vast, 1_000, 1_000);
        cell.energyStorage().setEnergy(vast - 1);

        helper.assertValueEqual(menu.energyCapacity(), vast, "a buffer past an int survives the sync");
        helper.assertValueEqual(menu.energyStored(), vast - 1, "and so does the charge in it");

        helper.succeed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void theScreenReportsWhatTheMachineIsEarning(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.CORROSION_CELL.get());
        if (!(helper.getBlockEntity(MACHINE) instanceof CorrosionCellBlockEntity cell)) {
            throw new GameTestAssertException("no corrosion cell at " + MACHINE);
        }

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        CorrosionCellMenu idle = new CorrosionCellMenu(1, player.getInventory(), cell);
        helper.assertValueEqual(idle.energyRate(), 0, "an empty cell is earning nothing");

        cell.inputHandler().insertItem(0, new ItemStack(Items.COPPER_BLOCK, 4), false);
        CorrosionCellMenu loaded = new CorrosionCellMenu(2, player.getInventory(), cell);
        // The figure is measured (machine/EnergyMeter): it is there once the cell has worked.
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(loaded.energyRate() > 0,
                        "a loaded cell should report a live FE/t"))
                .thenExecute(() -> helper.assertValueEqual(loaded.energyRate(), cell.displayedEnergyRate(),
                        "and it should be the machine's own number"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ installing without the screen

    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void crouchingWithAnUpgradeInstallsItWithoutOpeningAnything(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.CORROSION_CELL.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);

        int ceiling = MachineTuning.DEFAULT.maxUpgrades(UpgradeType.SPEED);
        ItemStack held = new ItemStack(ModItems.SPEED_UPGRADE.get(), 64);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);

        useOnMachine(helper, player, InteractionHand.MAIN_HAND);

        if (!(helper.getBlockEntity(MACHINE) instanceof CorrosionCellBlockEntity cell)) {
            throw new GameTestAssertException("no corrosion cell at " + MACHINE);
        }
        helper.assertValueEqual(cell.speedUpgrades(), ceiling,
                "it should take as many as it counts, straight from the hand");
        helper.assertValueEqual(player.getItemInHand(InteractionHand.MAIN_HAND).getCount(), 64 - ceiling,
                "and leave the rest in the hand rather than eating the stack");

        // A second try has nowhere to put them, and must not quietly swallow any.
        useOnMachine(helper, player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(player.getItemInHand(InteractionHand.MAIN_HAND).getCount(), 64 - ceiling,
                "a full machine must refuse rather than consume");

        helper.succeed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void crouchingWithARefusedUpgradeChangesNothing(GameTestHelper helper) {
        // The hydrostatic generator burns no fuel, so it takes energy upgrades only.
        helper.setBlock(MACHINE, ModBlocks.HYDROSTATIC_GENERATOR.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SPEED_UPGRADE.get(), 8));

        useOnMachine(helper, player, InteractionHand.MAIN_HAND);

        helper.assertValueEqual(player.getItemInHand(InteractionHand.MAIN_HAND).getCount(), 8,
                "a refused upgrade stays in the hand");
        if (!(helper.getBlockEntity(MACHINE) instanceof MachineBlockEntity machine)) {
            throw new GameTestAssertException("no machine at " + MACHINE);
        }
        helper.assertValueEqual(machine.speedUpgrades(), 0, "and never reaches the machine");

        helper.succeed();
    }

    /**
     * A tier upgrades the machine itself: an operation takes more at once, in the same time and at the same
     * FE for each thing it takes. That flat price is what separates a tier from an overclock.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void aTierHasAMachineTakeMoreAtOnceAtTheSamePrice(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.BLOCK_SHIFTER.get());
        if (!(helper.getBlockEntity(MACHINE) instanceof BlockShifterBlockEntity shifter)) {
            throw new GameTestAssertException("no Block Shifter at " + MACHINE);
        }
        int baseTicks = 100;
        int ticksBefore = shifter.ticksForOperation(baseTicks);
        int batchBefore = shifter.maxBatch();
        int priceBefore = shifter.currentEnergyPerTick(1);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.IRON_TIER_UPGRADE.toStack());
        useOnMachine(helper, player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(shifter.tier(), MachineTier.IRON, "a sneaking click installs the tier");
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "and spends the item");

        // A higher tier swaps in and hands the lower one back; a lower one is refused.
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.NETHERITE_TIER_UPGRADE.toStack());
        useOnMachine(helper, player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(shifter.tier(), MachineTier.NETHERITE, "netherite over iron goes in");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.IRON_TIER_UPGRADE.get()), 1,
                "and the iron tier comes back to the player");
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.GOLD_TIER_UPGRADE.toStack());
        useOnMachine(helper, player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(shifter.tier(), MachineTier.NETHERITE, "gold under netherite changes nothing");
        helper.assertValueEqual(player.getItemInHand(InteractionHand.MAIN_HAND).getCount(), 1, "and stays in the hand");

        int more = AreaMachineBlockEntity.atOnce(MachineTier.NETHERITE);
        helper.assertTrue(more > 1, "the rig: a netherite tier takes more at once, not " + more);
        helper.assertValueEqual(shifter.maxBatch(), batchBefore * more, "an operation takes the tier's multiple of blocks");
        helper.assertValueEqual(shifter.ticksForOperation(baseTicks), ticksBefore, "in the same time");
        helper.assertValueEqual(shifter.currentEnergyPerTick(1), priceBefore, "and at the same FE a tick for each of them");
        helper.succeed();
    }

    /** A generator has no fuel to trade for a tier's speed, so a tier on one would be free FE. */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void generatorsRefuseTiers(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.CORROSION_CELL.get());
        if (!(helper.getBlockEntity(MACHINE) instanceof MachineBlockEntity cell)) {
            throw new GameTestAssertException("no machine at " + MACHINE);
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.NETHERITE_TIER_UPGRADE.toStack());
        useOnMachine(helper, player, InteractionHand.MAIN_HAND);

        helper.assertTrue(!cell.acceptsTier(), "a generator takes no tier");
        helper.assertValueEqual(cell.tier(), MachineTier.NONE, "so the click installs nothing");
        helper.assertValueEqual(player.getItemInHand(InteractionHand.MAIN_HAND).getCount(), 1, "and the item stays in the hand");
        helper.assertTrue(!cell.tierSlot().isItemValid(0, ModItems.IRON_TIER_UPGRADE.toStack()), "nor does the slot take one");
        helper.succeed();
    }

    /** Crouch-uses whatever the player is holding on the test machine. */
    private static void useOnMachine(GameTestHelper helper, Player player, InteractionHand hand) {
        BlockPos worldPos = helper.absolutePos(MACHINE);
        BlockHitResult hit = new BlockHitResult(
                worldPos.getCenter(), Direction.UP, worldPos, false);
        player.getItemInHand(hand).useOn(new UseOnContext(player, hand, hit));
    }

    /**
     * The window of what stands at {@code pos}, checked whole: its text in every language and
     * nothing drawn over anything else. The layout test builds controllers unformed, so a
     * formed window (the Electric Blast Furnace's upgrade row) is checked where a test has one.
     */
    static void assertWindowFits(GameTestHelper helper, BlockPos pos, String what) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        if (helper.getBlockEntity(pos) instanceof MenuProvider provider
                && provider.createMenu(1, player.getInventory(), player) instanceof MachineMenu<?> menu) {
            assertWindow(helper, what, menu);
        } else {
            helper.fail(what + ": no machine window at " + pos);
        }
    }

    /**
     * Lines where a word follows a placeholder and the line reads the same for one as for many,
     * each with what stands in the placeholder. Every other such line counts something and has a
     * twin under {@code .one}: {@link #everyLineThatCountsHasAFormForOne}.
     */
    private static final Map<String, String> READS_THE_SAME_FOR_ONE = Map.ofEntries(
            Map.entry("block.actualgenerators.logic_pad.face", "a face's name"),
            Map.entry("death.attack.actualgenerators.black_hole", "a player's name"),
            Map.entry("death.attack.actualgenerators.black_hole.player", "a player's name"),
            Map.entry("gui.actualgenerators.picker.title.pad", "a face's name"),
            Map.entry("jade.actualgenerators.link.pad", "a face's name"),
            Map.entry("jade.actualgenerators.link.pad.foreign", "a face's name"),
            Map.entry("jade.actualgenerators.link.more", "how many more lines"),
            Map.entry("jade.actualgenerators.link.pad.unlinked", "a face's name"),
            Map.entry("gui.actualgenerators.ebf.preview.label", "a stop and two sizes"),
            Map.entry("gui.actualgenerators.multiblock.preview.label", "two sizes"),
            Map.entry("gui.actualgenerators.tesla.preview.label", "a size and two lengths"),
            Map.entry("gui.actualgenerators.tap.preview.label", "a size and its plates, twenty-five at the least"),
            Map.entry("jade.actualgenerators.structure.plain", "a size"),
            Map.entry("gui.actualgenerators.area.away.range", "two distances, the farther two blocks at the least"),
            Map.entry("gui.actualgenerators.area.side.back", "a distance, which has a form for one itself"),
            Map.entry("gui.actualgenerators.area.side.top", "a distance, which has a form for one itself"),
            Map.entry("gui.actualgenerators.area.side.bottom", "a distance, which has a form for one itself"),
            Map.entry("gui.actualgenerators.time.min", "a time, two at the least"),
            Map.entry("gui.actualgenerators.statistics.ago", "a time"),
            Map.entry("gui.actualgenerators.gear.modules_draw", "a time"),
            Map.entry("gui.actualgenerators.inventory.more", "a count with no noun after it"),
            Map.entry("message.actualgenerators.hatch.not_here", "a machine's name"),
            Map.entry("gui.actualgenerators.stratum_tank.would_hold", "buckets, one block's 256 at the least"),
            Map.entry("gui.actualgenerators.multiblock.band.missing", "a count with a sign between it and a block's name"),
            Map.entry("gui.actualgenerators.multiblock.band.loses", "a count with a sign between it and a block's name"),
            Map.entry("gui.actualgenerators.store.band.gap.why", "two counts, the noun after the second, eight at the least"),
            Map.entry("gui.actualgenerators.store.band.mixed", "two counts, the noun after the second, eight at the least"),
            Map.entry("jei.actualgenerators.calculator.items", "what a Depot holds, one Crate's 65,536 at the least"),
            Map.entry("message.actualgenerators.ring.no_store", "a machine's name"),
            Map.entry("gui.actualgenerators.plant.shared", "the rigs over one chunk, two at the least"),
            Map.entry("gui.actualgenerators.multiblock.build.refused", "a count with no noun after it"),
            Map.entry("gui.actualgenerators.multiblock.rebuild.plan", "two counts with no noun after them"),
            Map.entry("message.actualgenerators.build.rebuild", "two counts with no noun after them"),
            Map.entry("gui.actualgenerators.overview.channel.counts.tip", "two counts with no noun after them"),
            Map.entry("item.actualgenerators.config_card.pad.missing", "a count with no noun after it"),
            Map.entry("gui.actualgenerators.crafting_add_on.missing", "a count with no noun after it"),
            Map.entry("item.actualgenerators.config_card.corner.too_big", "two counts, the second the server's limit"),
            Map.entry("gui.actualgenerators.pad_area.short", "two counts, the noun after the second"),
            Map.entry("gui.actualgenerators.pad_area.later", "a count with no noun after it"),
            Map.entry("gui.actualgenerators.pad_area.blocked", "a count with no noun after it"),
            Map.entry("gui.actualgenerators.pad_area.passed", "a count with no noun after it"),
            Map.entry("gui.actualgenerators.card.cost.with_stored", "two counts with no noun after them"),
            Map.entry("gui.actualgenerators.card.missing", "things, each with its own count and form for one"),
            Map.entry("gui.actualgenerators.card.missing.both", "two things, each with its own count and form for one"),
            Map.entry("gui.actualgenerators.machine_card.from.tip", "two machines' names"),
            Map.entry("gui.actualgenerators.machine_card.touching", "a count with no noun after it, two at the least"),
            Map.entry("gui.actualgenerators.time_left.minutes", "\"min\" is the same for one, and it is never one"),
            Map.entry("gui.actualgenerators.picker.member.transfer", "a player's name"),
            Map.entry("gui.actualgenerators.link.says.in.2", "a kind of thing, always many"),
            Map.entry("gui.actualgenerators.link.says.in.long.2", "a kind of thing, always many"),
            Map.entry("gui.actualgenerators.link.says.out.1", "a kind of thing, always many"),
            Map.entry("gui.actualgenerators.tesla.seed.cooldown", "a time"),
            Map.entry("gui.actualgenerators.tesla.seed.storm", "a time"),
            Map.entry("gui.actualgenerators.tesla.seed.small", "a size"),
            Map.entry("item.actualgenerators.tier_upgrade.tooltip.area", "an area's longest edge, five at the least"),
            Map.entry("gui.actualgenerators.tier.area", "an area's longest edge, five at the least"),
            Map.entry("item.actualgenerators.tier_upgrade.lower", "a tier's name"),
            Map.entry("message.actualgenerators.wrench.off", "a kind's name"));

    /** A placeholder with a word after it: "%s pads", "%s coil", "%s blocks in the way". A rate ("%s items/t", "%s per shot") is a unit. */
    private static final java.util.regex.Pattern COUNTS_SOMETHING =
            java.util.regex.Pattern.compile("%(\\d\\$)?s (?!per\\b)[a-z]{3,}(?![a-z/])");

    /**
     * A line that counts something reads right at one and at many (the Tesla Array once said
     * "3048 coil"). Every English line with a word after a placeholder either has a
     * twin under {@code .one}, which {@code Counted.key} picks for exactly one, or is listed in
     * {@link #READS_THE_SAME_FOR_ONE} with what its placeholder is; a twin takes as many
     * placeholders as its line and is not the same text; a list entry that no longer is such a
     * line is stale; and a language that translates a line translates its twin.
     *
     * <p>Seen red: "17 lines put a number before a word and have no form for one".
     */
    @GameTest(template = EMPTY)
    public static void everyLineThatCountsHasAFormForOne(GameTestHelper helper) {
        Map<String, String> english = MachineWindowText.languages().get("en_us");
        helper.assertTrue(english != null && !english.isEmpty(), "no English language file to read");
        List<String> unsaid = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        for (Map.Entry<String, String> line : new java.util.TreeMap<>(english).entrySet()) {
            String key = line.getKey();
            if (key.endsWith(".one")) {
                String many = english.get(key.substring(0, key.length() - ".one".length()));
                if (many == null) {
                    wrong.add(key + " is a form for one of a line that is not there");
                } else if (many.equals(line.getValue())) {
                    wrong.add(key + " says the same as its line for many, \"" + many + "\"");
                } else if (placeholders(many) != placeholders(line.getValue())) {
                    wrong.add(key + " takes " + placeholders(line.getValue()) + " numbers and its line for many takes "
                            + placeholders(many));
                }
                continue;
            }
            boolean counts = COUNTS_SOMETHING.matcher(line.getValue()).find();
            boolean listed = READS_THE_SAME_FOR_ONE.containsKey(key);
            boolean twin = english.containsKey(key + ".one");
            if (counts && !listed && !twin) {
                unsaid.add(key + " \"" + line.getValue() + "\"");
            }
            if (listed && (!counts || twin)) {
                wrong.add(key + " is listed as reading the same for one and " + (twin ? "has a form for one" : "has no word after a number"));
            }
        }
        for (String listed : READS_THE_SAME_FOR_ONE.keySet()) {
            if (!english.containsKey(listed)) {
                wrong.add(listed + " is listed as reading the same for one and is no line any more");
            }
        }
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            for (String key : english.keySet()) {
                if (key.endsWith(".one") && language.getValue().containsKey(key.substring(0, key.length() - ".one".length()))
                        && !language.getValue().containsKey(key)) {
                    wrong.add(language.getKey() + " translates the line of " + key + " and not its form for one");
                }
            }
        }
        if (!unsaid.isEmpty() || !wrong.isEmpty()) {
            helper.fail(unsaid.size() + " lines put a number before a word and have no form for one: " + String.join("; ", unsaid)
                    + (wrong.isEmpty() ? "" : " | " + wrong.size() + " wrong: " + String.join("; ", wrong)));
        }
        helper.succeed();
    }

    /** What a line takes: every {@code %s} and every {@code %%} of it, sorted (a translation may turn a sentence round). */
    private static List<String> takes(String text) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("%%|%(\\d\\$)?[a-zA-Z]").matcher(text);
        List<String> found = new ArrayList<>();
        while (matcher.find()) {
            found.add(matcher.group());
        }
        java.util.Collections.sort(found);
        return found;
    }

    /**
     * Every language the mod ships says every line of the English and no other, and each line
     * takes what its English takes: a key the translation lacks is drawn as the raw key, one it
     * has too many of is a line nobody reads, and a line with a {@code %s} more or less than the
     * English throws in the game's formatter and is drawn as the bare pattern. Its indent is the
     * English line's too (Jade's rows under a pad are indented by two spaces). German came with
     * 0.1.0; the walkers that fit a line to its
     * box read every language file, and this is what makes a language file whole.
     */
    @GameTest(template = EMPTY)
    public static void everyShippedLanguageSaysEveryLineOfTheEnglish(GameTestHelper helper) {
        Map<String, String> english = MachineWindowText.languages().get("en_us");
        helper.assertTrue(english != null && !english.isEmpty(), "no English language file to read");
        helper.assertTrue(MachineWindowText.languages().containsKey("de_de"), "the mod ships no German language file");
        List<String> wrong = new ArrayList<>();
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            if (language.getKey().equals("en_us")) {
                continue;
            }
            Map<String, String> lines = language.getValue();
            for (Map.Entry<String, String> line : new java.util.TreeMap<>(english).entrySet()) {
                String said = lines.get(line.getKey());
                if (said == null) {
                    wrong.add(language.getKey() + " has no line for " + line.getKey());
                } else if (said.isBlank() != line.getValue().isBlank()) {
                    wrong.add(language.getKey() + " says nothing for " + line.getKey());
                } else if (!takes(said).equals(takes(line.getValue()))) {
                    wrong.add(language.getKey() + " " + line.getKey() + " takes " + takes(said) + " and the English takes "
                            + takes(line.getValue()));
                } else if (said.length() - said.stripLeading().length()
                        != line.getValue().length() - line.getValue().stripLeading().length()) {
                    wrong.add(language.getKey() + " " + line.getKey() + " is not indented as the English is");
                }
            }
            for (String key : new java.util.TreeSet<>(lines.keySet())) {
                if (!english.containsKey(key)) {
                    wrong.add(language.getKey() + " has a line the English has not, " + key);
                }
            }
        }
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " lines of a shipped language are not the English's: "
                    + String.join("; ", wrong.subList(0, Math.min(12, wrong.size()))));
        }
        helper.succeed();
    }

    /** The small words a name keeps in lower case, as the game's own "Block of Iron" does. */
    private static final java.util.Set<String> SMALL_WORDS = java.util.Set.of("of", "and", "the");

    /**
     * Every block and item of ours has a name, and every word of it starts with a capital or a
     * digit but the small ones, so that names and references agree across the whole mod: every one
     * of the 36 hatches was "Item input Hatch" while the guide wrote "Item Input Hatch" (the
     * provider made its names out of enum names and one lower-case id).
     *
     * <p>Seen red on 2026-12-17, before the provider was fixed: "36 names of ours have a word
     * in lower case".
     */
    @GameTest(template = EMPTY)
    public static void everyNameOfOursStartsItsWordsWithACapital(GameTestHelper helper) {
        Map<String, String> english = MachineWindowText.languages().get("en_us");
        helper.assertTrue(english != null && !english.isEmpty(), "no English language file to read");
        java.util.Set<String> ids = new java.util.TreeSet<>();
        BuiltInRegistries.BLOCK.entrySet().forEach(entry -> {
            if (entry.getKey().location().getNamespace().equals(ActualGenerators.MODID)) {
                ids.add(entry.getValue().getDescriptionId());
            }
        });
        BuiltInRegistries.ITEM.entrySet().forEach(entry -> {
            if (entry.getKey().location().getNamespace().equals(ActualGenerators.MODID)) {
                ids.add(entry.getValue().getDescriptionId());
            }
        });
        helper.assertTrue(ids.size() > 100, "only " + ids.size() + " blocks and items of ours found");
        List<String> wrong = new ArrayList<>();
        for (String id : ids) {
            String name = english.get(id);
            if (name == null || name.isBlank()) {
                wrong.add(id + " has no name");
                continue;
            }
            for (String word : name.split(" ")) {
                boolean capital = !word.isEmpty() && (Character.isUpperCase(word.charAt(0)) || Character.isDigit(word.charAt(0)));
                if (!capital && !SMALL_WORDS.contains(word)) {
                    wrong.add("\"" + name + "\"");
                    break;
                }
            }
        }
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " names of ours have a word in lower case: " + String.join(", ", wrong));
        }
        helper.succeed();
    }

    private static int placeholders(String text) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("%(\\d\\$)?s").matcher(text);
        int found = 0;
        while (matcher.find()) {
            found++;
        }
        return found;
    }

    /**
     * Every line of every window, measured against the box it has to fit.
     *
     * <p>Numbers are swapped for the widest one a machine could ever show, because a readout
     * overflows on the day the number gets long rather than on the day it is written; and every
     * language file the mod ships is checked, not only English, since a translation is where the
     * width usually goes wrong. A line that does not fit is drawn smaller by the client and then
     * cut short, so this failing is not a broken window — it is our own string being too long to
     * read at full size.
     */
    static void assertLinesFit(GameTestHelper helper, String what, MachineMenu<?> menu) {
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            for (MachineMenu.TextLine line : menu.textLines()) {
                String text = TextWidth.worstCase(line.text(), language.getValue());
                int width = TextWidth.width(text);
                if (width > line.box().width()) {
                    helper.fail(what + " " + language.getKey() + ": \"" + text + "\" is " + width
                            + " pixels wide and its " + line.box().name() + " is " + line.box().width());
                }
            }
        }
    }

    /**
     * The guardrail for window layout: nothing a machine window draws may sit on top of anything
     * else it draws, or hang off the edge.
     *
     * <p>This exists because it has happened twice — a readout written across a gauge, and a
     * column of slots laid over one — and both times a person had to notice. A screen cannot be
     * built on a server, so the fixed coordinates live in {@link MachineLayout}, the screens read
     * them from there, and this walks every machine's real slots against them.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void noWindowDrawsTwoThingsInTheSamePlace(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        for (DeferredBlock<? extends MachineBlock> block : List.of(
                ModBlocks.CORROSION_CELL,
                ModBlocks.HYDROSTATIC_GENERATOR,
                ModBlocks.GEOTHERMAL_TAP,
                ModBlocks.PHOTOVORE,
                ModBlocks.IMPACT_DYNAMO,
                ModBlocks.SPAWNER_SIPHON,
                ModBlocks.ENCHANTMENT_COMBUSTOR,
                ModBlocks.CRUDE_BLAST_FURNACE,
                ModBlocks.ELECTRIC_BLAST_FURNACE,
                ModBlocks.REFINERY,
                ModBlocks.CHEMICAL_REACTOR,
                ModBlocks.GROWTH_CHAMBER,
                ModBlocks.DRILLING_RIG,
                ModBlocks.PARTICLE_COLLIDER,
                ModBlocks.CONTAINMENT_CELL,
                ModBlocks.TESLA_ARRAY,
                ModBlocks.RESONANCE_CRUSHER,
                ModBlocks.SURGE_BANK, ModBlocks.CRYSTAL_CHARGER, ModBlocks.ENERGY_INJECTOR,
                ModBlocks.BLOCK_SHIFTER, ModBlocks.HARVESTER, ModBlocks.PUMP, ModBlocks.ARC_PYLON)) {
            helper.setBlock(MACHINE, block.get());
            if (!(helper.getBlockEntity(MACHINE) instanceof MenuProvider provider)) {
                throw new GameTestAssertException("no menu provider at " + MACHINE + " for " + block.getId());
            }
            if (!(provider.createMenu(1, player.getInventory(), player) instanceof MachineMenu<?> menu)) {
                throw new GameTestAssertException(block.getId() + " does not open a machine menu");
            }
            assertWindow(helper, block.getId().getPath(), menu);
        }

        // The hatches' own windows: the slots of every item grade (a netherite one has the most),
        // the fluid one's tank, the energy one's bar, each with the side panel out at once.
        for (var hatch : List.of(ModBlocks.ITEM_INPUT_HATCH,
                ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE),
                ModBlocks.hatch(HatchKind.ITEM, HatchDirection.OUTPUT, MachineTier.GOLD),
                ModBlocks.FLUID_INPUT_HATCH,
                ModBlocks.ENERGY_OUTPUT_HATCH)) {
            helper.setBlock(MACHINE, hatch.get());
            if (!(helper.getBlockEntity(MACHINE) instanceof HatchBlockEntity entity)) {
                throw new GameTestAssertException("no hatch at " + MACHINE + " for " + hatch.getId());
            }
            if (!(entity.createMenu(1, player.getInventory(), player) instanceof MachineMenu<?> menu)) {
                throw new GameTestAssertException(hatch.getId() + " does not open a machine menu");
            }
            assertWindow(helper, hatch.getId().getPath(), menu);
        }

        // The coupler is an item, not a machine, but it borrows the same window and the rule is
        // about windows: two things in one place is a bug wherever it is drawn.
        player.getInventory().setItem(0, ModItems.FLUX_COUPLER.toStack());
        FluxCouplerMenu coupler = new FluxCouplerMenu(1, player.getInventory(), 0);
        assertNothingOverlaps(helper, "flux_coupler", FluxCouplerMenu.chrome(), coupler.slots.stream().filter(slot -> slot.isActive()).toList());
        for (var gear : ModItems.gear()) {
            player.getInventory().setItem(0, gear.toStack());
            helper.assertTrue(GearMenu.height(gear.get()) <= 240, gear.getId() + "'s window is higher than the smallest screen: " + GearMenu.height(gear.get()));
            assertNothingOverlaps(helper, gear.getId().getPath(), GearMenu.chrome((Gear) gear.get()),
                    new GearMenu(1, player.getInventory(), 0).slots.stream().filter(slot -> slot.isActive()).toList(),
                    MachineLayout.WIDTH + MachineLayout.BAY_WIDTH, GearMenu.height(gear.get()), ((Gear) gear.get()).host().isTool() ? GearMenu.panel((Gear) gear.get()) : null);
        }

        // And so does the logic pad, which is a block but not a machine. Its window has the most
        // buttons of any of them, so it is the one most likely to grow into something.
        BlockPos pad = MACHINE.above();
        helper.setBlock(pad, ModBlocks.LOGIC_PAD.get().defaultBlockState()
                .setValue(LogicPadBlock.FACE_PROPERTIES.get(Direction.DOWN), true));
        if (!(helper.getBlockEntity(pad) instanceof LogicPadBlockEntity padBlock)) {
            throw new GameTestAssertException("no logic pad at " + pad);
        }
        padBlock.addFace(Direction.DOWN);
        LogicPadMenu padMenu = new LogicPadMenu(1, player.getInventory(), padBlock, Direction.DOWN);
        // Sixteen filter slots share one spot and only the chosen channel's is active, so the
        // check sees the window as it is drawn; and every tab, with every set of its cards on, since a
        // card that is off says a sentence where its settings are. All of it is pressed as a player does.
        for (TransferKind kind : TransferKind.all()) {
            padMenu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal());
            for (int press = 0; press < 8; press++) {
                // One switch a round, so that all eight states are seen: In, Out, In, Push, In, Out, In.
                if (press > 0) {
                    padMenu.clickMenuButton(player, LogicPadMenu.rolePress(PadAction.byOrdinal(Integer.numberOfTrailingZeros(press))));
                }
                assertNothingOverlaps(helper, "logic_pad " + kind + " after " + press + " switches", padMenu.chrome(),
                        padMenu.slots.stream().filter(Slot::isActive).toList(),
                        LogicPadMenu.WIDTH + LogicPadMenu.BAY_WIDTH, LogicPadMenu.HEIGHT);
            }
        }

        // The filter item's window and the tool's picker are windows too.
        player.getInventory().setItem(0, ModItems.FILTER.toStack());
        FilterMenu filter = new FilterMenu(1, player.getInventory(), 0);
        List<FilterContents.Entry> entries = new ArrayList<>(FilterTests.oneOfEveryKind());
        entries.add(FilterContents.Entry.EMPTY);
        for (List<MachineLayout.Box> list : List.of(FilterMenu.chrome(), FilterMenu.emptyChrome(), FilterMenu.fullChrome(), FilterMenu.mobChrome())) {
            assertNothingOverlaps(helper, "filter", list, filter.slots, FilterMenu.WIDTH + MachineLayout.BAY_WIDTH, FilterMenu.HEIGHT);
        }
        for (FilterContents.Entry entry : entries) {
            for (List<MachineLayout.Box> open : List.of(FilterMenu.entryChrome(entry), FilterMenu.pickingChrome(entry), FilterMenu.dataChrome(entry),
                    FilterMenu.termsChrome(entry))) {
                assertNothingOverlaps(helper, "filter with an entry open, " + entry.kind().getSerializedName(), open, filter.slots,
                        FilterMenu.WIDTH + MachineLayout.BAY_WIDTH, FilterMenu.HEIGHT);
            }
        }
        NetworkPickerMenu picker = new NetworkPickerMenu(1, player.getInventory(), pad, Direction.DOWN,
                NetworkPickerMenu.Snapshot.EMPTY);
        for (boolean searching : new boolean[]{false, true}) {
            for (boolean owns : new boolean[]{false, true}) {
                for (boolean inviting : new boolean[]{false, true}) {
                    assertNothingOverlaps(helper, "network_picker" + (searching ? " with its search box" : "") + (owns ? " for an owner" : " for a guest")
                                    + (inviting ? " with a name to invite" : ""),
                            NetworkPickerMenu.chrome(searching, owns, inviting), picker.slots, NetworkPickerMenu.WIDTH, NetworkPickerMenu.HEIGHT);
                }
            }
        }
        assertNothingOverlaps(helper, "network_picker on no network", NetworkPickerMenu.unlinkedChrome(), picker.slots,
                NetworkPickerMenu.WIDTH, NetworkPickerMenu.HEIGHT);
        NetworkOverviewMenu overview = new NetworkOverviewMenu(1, player.getInventory(), pad, Direction.DOWN,
                NetworkOverview.EMPTY, NetworkOverviewMenu.Tab.LIVE);
        for (NetworkOverviewMenu.Tab tab : NetworkOverviewMenu.Tab.values()) {
            for (boolean energy : new boolean[]{false, true}) {
                assertNothingOverlaps(helper, "network_overview on " + tab + (energy ? " for energy" : ""),
                        NetworkOverviewMenu.chrome(tab, energy), overview.slots,
                        NetworkOverviewMenu.WIDTH + MachineLayout.BAY_WIDTH, NetworkOverviewMenu.HEIGHT);
            }
        }
        assertNothingOverlaps(helper, "pad_area", PadAreaMenu.chrome(), List.of(), PadAreaMenu.WIDTH, PadAreaMenu.HEIGHT);
        assertNothingOverlaps(helper, "machine_card", MachineCardMenu.chrome(), List.of(), MachineCardMenu.WIDTH, MachineCardMenu.HEIGHT);
        for (TransferKind counted : new TransferKind[]{null, TransferKind.ITEM, TransferKind.FLUID, TransferKind.ENERGY}) {
            assertNothingOverlaps(helper, "statistics of " + (counted == null ? "a network" : "a block that counts " + counted),
                    StatisticsMenu.chrome(StatisticsMenu.pages(counted)), List.of(), StatisticsMenu.WIDTH, StatisticsMenu.HEIGHT);
        }
        for (int rows = 1; rows <= HatchSignal.values().length; rows++) {
            assertNothingOverlaps(helper, "redstone_hatch with " + rows + " rows", RedstoneHatchMenu.chrome(rows), List.of(),
                    RedstoneHatchMenu.WIDTH + MachineLayout.BAY_WIDTH, RedstoneHatchMenu.height(rows));
        }

        helper.succeed();
    }

    /**
     * Everything a machine window draws, checked against itself: the shared chrome, what the
     * menu adds, its slots and its text, and beside it the side panel when it has one and the
     * bay when it is a controller's.
     */
    static void assertWindow(GameTestHelper helper, String name, MachineMenu<?> menu) {
        List<MachineLayout.Box> chrome = new ArrayList<>(menu.sharedChrome());
        helper.assertTrue(chrome.containsAll(List.of(WindowText.TITLE, WindowText.inventoryBox(menu.windowHeight()))),
                name + ": the title and the inventory's label are not among what is looked at: " + chrome);
        if (menu.hasRamp()) {
            chrome.add(menu.rampFill().grow(1));
        }
        if (menu.hasGauge()) {
            chrome.add(MachineLayout.gauge());
        }
        // The numbers of a structure's size are parts of their row, which is looked at as a whole.
        menu.turns().stream().map(Turn::box)
                .filter(box -> !(menu instanceof MultiblockControllerMenu && box.y() == MachineLayout.MULTIBLOCK_ROW.y()))
                .forEach(chrome::add);
        if (menu.hasProgressArrow()) {
            chrome.add(menu.progressBox());
        }
        menu.tanks().forEach(tank -> chrome.add(tank.fill().grow(1)));
        chrome.addAll(menu.extraChrome());
        for (MachineMenu.TextLine line : menu.textLines()) {
            if (!line.text().getString().isEmpty()) {
                chrome.add(line.box());
            }
        }
        int width = MachineLayout.WIDTH;
        if (menu instanceof MultiblockControllerMenu) {
            // A controller's Build tab hangs off the right edge, so its window is that much wider.
            width = Math.max(width, MachineLayout.WIDTH + MachineLayout.BAY_WIDTH);
        }
        if (menu.hasSideConfig()) {
            chrome.add(menu.sidePanel());
            width = Math.max(width, menu.sidePanel().x() + menu.sidePanel().width());
        }
        MachineLayout.Box beside = null;
        if (menu.hasUpgradeTab()) {
            // The tab is the first thing in the bay, and the server's copy of a window has the
            // panel out: its title, every row's slot and every row's lines are in the check.
            chrome.add(MachineLayout.UPGRADE_TAB);
            width = Math.max(width, MachineLayout.WIDTH + MachineLayout.BAY_WIDTH);
            beside = menu.upgradePanel();
            chrome.add(MachineLayout.upgradeTitle());
            for (MachineMenu.UpgradeRow row : menu.upgradeRows()) {
                for (MachineMenu.TextLine line : row.lines()) {
                    chrome.add(line.box());
                }
            }
        }
        // A text line drawn in a box the menu also lists is one thing, not two: the same box twice is
        // dropped, a different one in the same place is not.
        // A slot the window does not show is neither drawn nor clicked: the Electric Blast
        // Furnace's upgrade rows are no part of its window while nothing stands.
        assertNothingOverlaps(helper, name, chrome.stream().distinct().toList(),
                menu.slots.stream().filter(Slot::isActive).toList(),
                width, menu.windowHeight(), beside);
        assertLinesFit(helper, name, menu);
    }

    private static void assertNothingOverlaps(GameTestHelper helper, String machine,
                                              List<MachineLayout.Box> chrome, List<Slot> slots) {
        assertNothingOverlaps(helper, machine, chrome, slots, MachineLayout.WIDTH, MachineLayout.HEIGHT);
    }

    private static void assertNothingOverlaps(GameTestHelper helper, String machine,
                                              List<MachineLayout.Box> chrome, List<Slot> slots,
                                              int windowWidth, int windowHeight) {
        assertNothingOverlaps(helper, machine, chrome, slots, windowWidth, windowHeight, null);
    }

    /**
     * {@code beside} is the one panel a window may draw off its LEFT edge (the upgrade panel):
     * whatever stands left of the window lies wholly inside it, and it is no farther out than
     * the narrowest screen has room for.
     */
    private static void assertNothingOverlaps(GameTestHelper helper, String machine,
                                              List<MachineLayout.Box> chrome, List<Slot> slots,
                                              int windowWidth, int windowHeight, MachineLayout.Box beside) {
        List<MachineLayout.Box> boxes = new ArrayList<>(chrome);
        for (int index = 0; index < slots.size(); index++) {
            Slot slot = slots.get(index);
            if (slot.container instanceof net.minecraft.world.entity.player.Inventory inventory && slot.getContainerSlot() >= inventory.items.size() && !slot.isActive()) {
                // What is worn and what is in the other hand: there for the client to be told of it, and never drawn.
                continue;
            }
            boxes.add(MachineLayout.slotFrame("slot " + index, slot.x, slot.y));
        }

        if (beside != null) {
            helper.assertTrue(beside.fitsOnScreen(windowHeight),
                    machine + ": the " + beside.name() + " hangs off the screen at " + beside.x() + "," + beside.y()
                            + ", " + beside.width() + " by " + beside.height());
        }
        for (MachineLayout.Box box : boxes) {
            if (beside != null && box.x() < 0) {
                helper.assertTrue(beside.holds(box),
                        machine + ": " + box.name() + " is not inside the " + beside.name() + " at " + box.x() + "," + box.y());
                continue;
            }
            helper.assertTrue(box.fitsInWindow(windowWidth, windowHeight),
                    machine + ": " + box.name() + " hangs off the window at " + box.x() + "," + box.y());
        }
        for (int a = 0; a < boxes.size(); a++) {
            for (int b = a + 1; b < boxes.size(); b++) {
                helper.assertTrue(!boxes.get(a).overlaps(boxes.get(b)),
                        machine + ": " + boxes.get(a).name() + " overlaps " + boxes.get(b).name());
            }
        }
    }

    /**
     * The upgrade panel of every window that has one, swept: every upgrade type the machine
     * takes at every count from none to its most, and every tier, each line AS WRITTEN in
     * every shipped language inside its box; every row's slot and lines inside the panel and
     * clear of one another; the panel on the narrowest screen; the tab clear of the side panel
     * and of whatever else the window keeps in its bay.
     *
     * <p>The rows are not among {@code textLines()}: that check writes every number as wide as
     * a number gets, and these are counts and factors with a ceiling the config sets. So the
     * ceiling is walked instead (a full slot of sixteen energy upgrades, twelve times a tier's
     * speed), which is the day a row overflows.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void everyRowOfTheUpgradePanelFits(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        List<String> wrong = new ArrayList<>();
        List<String> walked = new ArrayList<>();
        int lines = 0;
        Map<String, Map<String, String>> languages = MachineWindowText.languages();

        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(MACHINE, state);
            if (!(helper.getBlockEntity(MACHINE) instanceof MachineBlockEntity machine)
                    || !(machine instanceof MenuProvider provider)
                    || !(provider.createMenu(1, player.getInventory(), player) instanceof MachineMenu<?> menu)) {
                continue;
            }
            List<Slot> panelSlots = menu.slots.stream()
                    .filter(slot -> slot instanceof MachineMenu.UpgradeSlot || slot instanceof MachineMenu.TierSlot)
                    .toList();
            String name = entry.getId().getPath();
            boolean takes = machine.acceptsTier();
            for (UpgradeType type : UpgradeType.all()) {
                takes |= machine.acceptsUpgrade(type);
            }
            if (takes != !panelSlots.isEmpty()) {
                wrong.add(name + " takes " + (takes ? "an upgrade or a tier" : "neither upgrade nor tier") + " and its window has "
                        + panelSlots.size() + " slots for them");
            }
            if (panelSlots.isEmpty()) {
                continue;
            }
            walked.add(name);

            MachineLayout.Box panel = menu.upgradePanel();
            if (!panel.fitsOnScreen(MachineLayout.HEIGHT)) {
                wrong.add(name + ": the panel hangs off the screen at " + panel.x() + "," + panel.y() + ", "
                        + panel.width() + " by " + panel.height());
            }
            if (panel.x() + panel.width() > 0) {
                wrong.add(name + ": the panel reaches into the window, its right edge at " + (panel.x() + panel.width()));
            }

            // What the tab must stay clear of: the side panel under it and the rest of the bay.
            List<MachineLayout.Box> bay = new ArrayList<>(menu.extraChrome());
            if (menu.hasSideConfig()) {
                bay.add(menu.sidePanel());
            }
            for (MachineLayout.Box other : bay) {
                if (MachineLayout.UPGRADE_TAB.overlaps(other)) {
                    wrong.add(name + ": the upgrade tab overlaps " + other.name());
                }
            }

            // The panel's own furniture: the title, then a slot and its lines a row.
            List<MachineLayout.Box> inside = new ArrayList<>();
            MachineLayout.Box title = MachineLayout.upgradeTitle();
            inside.add(title);
            for (Map.Entry<String, Map<String, String>> language : languages.entrySet()) {
                lines += measure(name, language, title,
                        net.minecraft.network.chat.Component.translatable("gui.actualgenerators.upgrades.title"), wrong);
            }
            List<MachineMenu.UpgradeRow> rows = menu.upgradeRows();
            if (rows.size() != panelSlots.size()) {
                wrong.add(name + ": " + rows.size() + " rows for " + panelSlots.size() + " slots");
            }
            Set<Integer> rowsTaken = new HashSet<>();
            for (int index = 0; index < rows.size(); index++) {
                Slot slot = rows.get(index).slot();
                int row = slot instanceof MachineMenu.UpgradeSlot upgrade ? upgrade.row() : 0;
                if (!rowsTaken.add(row)) {
                    wrong.add(name + ": two slots in row " + (row + 1));
                }
                if (row != index) {
                    wrong.add(name + ": row " + (index + 1) + " of the list is drawn in row " + (row + 1));
                }
                inside.add(MachineLayout.slotFrame("row " + (row + 1) + " slot", slot.x, slot.y));
                for (int line = 0; line < MachineLayout.UPGRADE_ROW_LINES; line++) {
                    inside.add(MachineLayout.upgradeLine(row, line));
                }

                // Every reading the row can have, in every language.
                List<List<net.minecraft.network.chat.Component>> readings = new ArrayList<>();
                List<String> readingNames = new ArrayList<>();
                if (slot instanceof MachineMenu.UpgradeSlot upgrade) {
                    UpgradeType type = upgrade.upgradeType();
                    int max = menu.maxUpgrades(type);
                    if (max <= 0) {
                        wrong.add(name + ": a slot for " + type + " upgrades and room for none");
                    }
                    for (int installed = 0; installed <= max; installed++) {
                        readings.add(menu.upgradeLines(type, installed, max));
                        readingNames.add(installed + " of " + max + " " + type);
                    }
                } else {
                    for (MachineTier tier : MachineTier.values()) {
                        readings.add(menu.tierLines(tier));
                        readingNames.add("tier " + tier);
                    }
                }
                for (int reading = 0; reading < readings.size(); reading++) {
                    List<net.minecraft.network.chat.Component> said = readings.get(reading);
                    String which = name + " " + readingNames.get(reading);
                    if (said.isEmpty() || said.size() > MachineLayout.UPGRADE_ROW_LINES) {
                        wrong.add(which + ": " + said.size() + " lines in a row of " + MachineLayout.UPGRADE_ROW_LINES);
                    }
                    for (int line = 0; line < said.size() && line < MachineLayout.UPGRADE_ROW_LINES; line++) {
                        for (Map.Entry<String, Map<String, String>> language : languages.entrySet()) {
                            lines += measure(which, language, MachineLayout.upgradeLine(row, line), said.get(line), wrong);
                        }
                    }
                }
            }
            for (int a = 0; a < inside.size(); a++) {
                if (!panel.holds(inside.get(a))) {
                    wrong.add(name + ": " + inside.get(a).name() + " is not inside the panel");
                }
                for (int b = a + 1; b < inside.size(); b++) {
                    if (inside.get(a).overlaps(inside.get(b))) {
                        wrong.add(name + ": " + inside.get(a).name() + " overlaps " + inside.get(b).name());
                    }
                }
            }
        }
        helper.setBlock(MACHINE, Blocks.AIR);

        ActualGenerators.LOGGER.info("[panel] {} lines measured in the upgrade panels of {} windows: {}", lines,
                walked.size(), String.join(", ", walked));
        if (walked.size() < 12) {
            helper.fail("the walk found the upgrade panel in " + walked.size() + " windows: " + walked);
        }
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " wrong in the upgrade panels: " + String.join("; ", wrong.subList(0, Math.min(8, wrong.size()))));
        }
        helper.succeed();
    }

    /** One line of the upgrade panel as it is written against its box; 1 for the count of lines measured. */
    private static int measure(String what, Map.Entry<String, Map<String, String>> language, MachineLayout.Box box,
                               net.minecraft.network.chat.Component line, List<String> wrong) {
        String text = TextWidth.asWritten(line, language.getValue());
        int width = TextWidth.width(text);
        if (text.isEmpty() || text.contains("gui.actualgenerators.")) {
            wrong.add(what + " " + language.getKey() + ": a line with no text of its own, \"" + text + "\"");
        } else if (width > box.width()) {
            wrong.add(what + " " + language.getKey() + ": \"" + text + "\" is " + width + " pixels wide and its "
                    + box.name() + " is " + box.width());
        }
        return 1;
    }

    /**
     * The panel is the client's to open and shut and the server never hears of it, so nothing
     * a slot TAKES may depend on it. Every machine with an upgrade or a tier slot, the panel
     * out and shut: shut, those slots are no part of the window (not drawn, not clicked); either
     * way a shift-click puts an upgrade of every type the machine takes, and a tier, into ITS
     * slot up to the slot's limit, leaves the rest with the player and puts none anywhere else.
     * The crusher's input takes anything, and a shift-clicked upgrade went in there.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aShiftClickFitsAnUpgradeInItsOwnSlotWhetherThePanelIsOutOrNot(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        List<String> walked = new ArrayList<>();
        int clicks = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            for (boolean open : new boolean[]{true, false}) {
                Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                helper.setBlock(MACHINE, Blocks.AIR);
                helper.setBlock(MACHINE, state);
                if (!(helper.getBlockEntity(MACHINE) instanceof MachineBlockEntity machine)
                        || !(machine instanceof MenuProvider provider)
                        || !(provider.createMenu(1, player.getInventory(), player) instanceof MachineMenu<?> menu)
                        || !menu.hasUpgradeTab()) {
                    // A controller takes upgrades only standing: ElectricBlastFurnaceTests clicks those.
                    break;
                }
                String name = entry.getId().getPath() + (open ? ", panel out" : ", panel shut");
                menu.setUpgradesOpen(open);
                List<Slot> panelSlots = menu.slots.stream()
                        .filter(slot -> slot instanceof MachineMenu.UpgradeSlot || slot instanceof MachineMenu.TierSlot)
                        .toList();
                long shown = panelSlots.stream().filter(Slot::isActive).count();
                if (shown != (open ? panelSlots.size() : 0)) {
                    wrong.add(name + ": " + shown + " of its " + panelSlots.size() + " upgrade and tier slots are part of the window");
                }
                if (open) {
                    walked.add(entry.getId().getPath());
                }

                for (Slot panelSlot : panelSlots) {
                    net.minecraft.world.item.Item item;
                    int room;
                    if (panelSlot instanceof MachineMenu.UpgradeSlot upgrade) {
                        item = ModItems.upgradeItem(upgrade.upgradeType()).get();
                        room = menu.maxUpgrades(upgrade.upgradeType());
                    } else {
                        item = ModItems.IRON_TIER_UPGRADE.get();
                        room = 1;
                    }
                    int offered = room + 3;
                    player.getInventory().clearContent();
                    player.getInventory().setItem(9, new ItemStack(item, offered));
                    int from = -1;
                    for (int index = 0; index < menu.slots.size(); index++) {
                        if (menu.slots.get(index).container == player.getInventory() && menu.slots.get(index).getItem().is(item)) {
                            from = index;
                        }
                    }
                    if (from < 0) {
                        wrong.add(name + ": the window has no slot for the player's own " + item);
                        continue;
                    }
                    // The way the game shift-clicks: again while the slot still holds the item and something moved.
                    for (int press = 0; press < 8; press++) {
                        clicks++;
                        if (menu.quickMoveStack(player, from).isEmpty() || !menu.slots.get(from).getItem().is(item)) {
                            break;
                        }
                    }
                    int fitted = panelSlot.getItem().is(item) ? panelSlot.getItem().getCount() : 0;
                    int kept = player.getInventory().countItem(item);
                    if (fitted != room || kept != offered - room) {
                        wrong.add(name + ": " + offered + " " + item + " shift-clicked, " + fitted + " of " + room
                                + " in their slot and " + kept + " left with the player");
                    }
                    for (int index = 0; index < menu.slots.size(); index++) {
                        Slot other = menu.slots.get(index);
                        if (other != panelSlot && other.container != player.getInventory() && other.getItem().is(item)) {
                            wrong.add(name + ": a shift-clicked " + item + " went into slot " + index + ", not its own");
                        }
                    }
                    panelSlot.set(ItemStack.EMPTY);
                }
            }
        }
        helper.setBlock(MACHINE, Blocks.AIR);

        ActualGenerators.LOGGER.info("[panel] {} shift-clicks of upgrades and tiers in {} windows: {}", clicks, walked.size(),
                String.join(", ", walked));
        if (walked.size() < 9) {
            helper.fail("the walk shift-clicked upgrades in " + walked.size() + " windows: " + walked);
        }
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " wrong: " + String.join("; ", wrong.subList(0, Math.min(8, wrong.size()))));
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void aBankedRampStaysPinnedAtTheTopInsteadOfWrappingRound(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;
        OverclockState ramp = new OverclockState();
        ramp.setWorkedTicks(Integer.MAX_VALUE);

        ramp.tick(true, tuning);
        helper.assertValueEqual((int) Math.round(ramp.progress(tuning) * 1000), 1000,
                "another tick of work on a full ramp must leave it full, not overflow it to cold");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void aWarmupRampReachesTheRatingAndStopsThere(GameTestHelper helper) {
        MachineTuning tuning = MachineTuning.DEFAULT;

        helper.assertTrue(tuning.warmupMultiplier(0.0) > 0.0 && tuning.warmupMultiplier(0.0) < 1.0,
                "a cold warm-up generator earns something, but less than its rating");
        helper.assertTrue(tuning.warmupMultiplier(0.5) > tuning.warmupMultiplier(0.0),
                "and more the further up the ramp it is");
        helper.assertValueEqual((int) Math.round(tuning.warmupMultiplier(1.0) * 1000), 1000,
                "a fully warmed one earns exactly its rating");
        helper.assertTrue(tuning.warmupMultiplier(4.0) <= 1.0,
                "and nothing past the top of the ramp adds anything, or the world would print FE");

        helper.succeed();
    }

    /**
     * Whatever is fitted, a machine's slot holds its operations' worth and stops at a whole number
     * of stacks. The slots of the block placer and breaker once stopped at 72.
     */
    @GameTest(template = EMPTY)
    public static void everySlotOfAMachineHoldsWholeStacks(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int machines = 0;
        int pastAStack = 0;
        BlockPos at = new BlockPos(1, 1, 1);
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(entry.get() instanceof MachineBlock)) {
                continue;
            }
            helper.setBlock(at, entry.get());
            if (!(helper.getBlockEntity(at) instanceof MachineBlockEntity machine) || !machine.acceptsUpgrade(UpgradeType.STACK)) {
                continue;
            }
            machines++;
            for (int fitted = 0; fitted <= machine.upgradeInventory().getSlotLimit(UpgradeType.STACK.ordinal()); fitted++) {
                machine.upgradeInventory().setStackInSlot(UpgradeType.STACK.ordinal(), new ItemStack(ModItems.STACK_UPGRADE.get(), fitted));
                int worth = MachineBlockEntity.slotOperations() * machine.maxBatch();
                for (int holds : new int[]{machine.inputSlotLimit(), machine.outputSlotLimit()}) {
                    pastAStack += holds > 64 ? 1 : 0;
                    if (holds % 64 != 0 || holds < worth) {
                        wrong.add(entry.getId().getPath() + " with " + fitted + " stack upgrades holds " + holds
                                + " a slot, for " + worth + " items' worth of work");
                    }
                }
            }
        }
        helper.setBlock(at, Blocks.AIR);
        if (!wrong.isEmpty()) {
            throw new GameTestAssertException("a slot does not stop at whole stacks: " + wrong);
        }
        helper.assertTrue(machines > 0 && pastAStack > 0, "no machine was found whose slots grow with its batch");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void everyUpgradeHasItsOwnSlot(GameTestHelper helper) {
        UpgradeInventory upgrades = new UpgradeInventory(type -> type != UpgradeType.STACK, type -> 4, () -> {
        });

        helper.assertValueEqual(upgrades.getSlots(), UpgradeType.all().length,
                "one slot per upgrade type, whatever the machine accepts");

        for (UpgradeType type : UpgradeType.all()) {
            ItemStack stack = ModItems.upgradeItem(type).toStack();
            helper.assertValueEqual(UpgradeInventory.typeOf(type.ordinal()), type, "slots are indexed by type");

            boolean accepted = type != UpgradeType.STACK;
            helper.assertTrue(upgrades.isItemValid(type.ordinal(), stack) == accepted,
                    type + " should " + (accepted ? "fit" : "be refused by") + " its own slot");

            for (UpgradeType other : UpgradeType.all()) {
                if (other != type) {
                    helper.assertTrue(!upgrades.isItemValid(other.ordinal(), stack),
                            type + " must not fit the " + other + " slot");
                }
            }
        }

        helper.succeed();
    }

    /**
     * The transfer rate is FE per <em>tick</em>, and a machine has to deliver it whether the
     * transfer pass runs every tick or every tenth. Batching the passes and moving one tick's worth
     * each time silently divides every machine's rated throughput by the interval, which strands a
     * generator behind a buffer it cannot empty.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aFullBufferEmptiesAtTheRatedRateNotTheTransferInterval(GameTestHelper helper) {
        BlockPos receiver = MACHINE.east();
        int ticks = 60;

        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(MACHINE, ModBlocks.CORROSION_CELL.get());
                    helper.setBlock(receiver, ModBlocks.SURGE_BANK.get());
                    // Pushing is opt-in, so this is the setup a player would have made.
                    machine(helper, MACHINE).sideConfig().setAuto(TransferKind.ENERGY, true, true);
                    machine(helper, MACHINE).energyStorage()
                            .setEnergy(machine(helper, MACHINE).energyStorage().getMaxEnergyStored());
                })
                .thenIdle(ticks)
                .thenExecute(() -> {
                    MachineEnergyStorage source = machine(helper, MACHINE).energyStorage();
                    int rate = source.getMaxExtract();
                    int moved = machine(helper, receiver).energyStorage().getEnergyStored();

                    helper.assertTrue(source.getMaxEnergyStored() > rate * ticks,
                            "the buffer has to outlast the test, or it runs dry and proves nothing");

                    // Slack for the passes that fall outside the window, not for the interval.
                    int expected = rate * (ticks - 20);
                    helper.assertTrue(moved >= expected,
                            "a " + rate + " FE/t face should have moved about " + rate * ticks
                                    + " FE in " + ticks + " ticks, but moved " + moved);
                })
                .thenSucceed();
    }

    /**
     * The receiver's rate is per tick too, and the capability enforces it per call. A pass that
     * offered ten ticks' worth in one call moved a tenth of it into any machine whose rate was
     * below the lump: a 1,000 FE/t cell fed a 1,000 FE/t machine at 100 FE/t, which looked
     * in the world like one transfer a second. The bank above hid it with a 20,000 FE/t face.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300)
    public static void aMachineRatedBelowThePassIsStillFedAtItsOwnRate(GameTestHelper helper) {
        BlockPos receiver = MACHINE.east();
        int ticks = 60;

        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(MACHINE, ModBlocks.CORROSION_CELL.get());
                    helper.setBlock(receiver, ModBlocks.HARVESTER.get());
                    machine(helper, MACHINE).sideConfig().setAuto(TransferKind.ENERGY, true, true);
                    machine(helper, MACHINE).energyStorage()
                            .setEnergy(machine(helper, MACHINE).energyStorage().capacity());
                })
                .thenIdle(ticks)
                .thenExecute(() -> {
                    MachineEnergyStorage source = machine(helper, MACHINE).energyStorage();
                    MachineEnergyStorage sink = machine(helper, receiver).energyStorage();
                    int rate = Math.min(source.getMaxExtract(), sink.getMaxReceive());
                    long moved = sink.stored();

                    helper.assertTrue(source.capacity() > (long) rate * ticks && sink.capacity() > (long) rate * ticks,
                            "both buffers have to outlast the test, or it proves nothing");
                    helper.assertTrue(sink.getMaxReceive() * ServerConfig.autoIoIntervalTicks() > sink.getMaxReceive(),
                            "the receiver's per-call cap has to sit below a pass's worth, or the test proves nothing");

                    long expected = (long) rate * (ticks - 20);
                    helper.assertTrue(moved >= expected,
                            "a " + rate + " FE/t receiver should have taken about " + (long) rate * ticks
                                    + " FE in " + ticks + " ticks, but took " + moved);
                })
                .thenSucceed();
    }

    /**
     * A tiered, batching machine draws many times a bare one's FE, so its buffer and faces grow by
     * the same factor: it holds the same seconds of work, and can still be fed. Without that a
     * machine with a netherite tier ran its hundred-thousand FE dry in a few seconds.
     */
    @GameTest(template = PLATFORM)
    public static void theBufferAndTheFacesFollowTheBatchAndTheTier(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.BLOCK_SHIFTER.get());
        MachineBlockEntity machine = machine(helper, MACHINE);
        long bareCapacity = machine.energyStorage().capacity();
        int bareRate = machine.energyStorage().getMaxReceive();
        helper.assertValueEqual(bareCapacity, machine.baseCapacity(), "a bare machine holds its base buffer");

        machine.tierSlot().insertItem(0, ModItems.NETHERITE_TIER_UPGRADE.toStack(), false);
        machine.upgradeInventory().insertItem(UpgradeType.STACK.ordinal(), new ItemStack(ModItems.STACK_UPGRADE.get(), 64), false);
        double work = machine.workFactor();
        helper.assertTrue(work > 1.0, "a netherite tier and a stack row make it draw more, got x" + work);
        helper.assertValueEqual(machine.energyStorage().capacity(), Math.round(bareCapacity * work),
                "and the buffer grows by the same factor");
        helper.assertValueEqual(machine.energyStorage().getMaxReceive(), (int) Math.round(bareRate * work),
                "as do the faces, or nothing could feed it");

        machine.tierSlot().extractItem(0, 1, false);
        machine.upgradeInventory().extractItem(UpgradeType.STACK.ordinal(), 64, false);
        helper.assertValueEqual(machine.energyStorage().capacity(), bareCapacity, "and it all comes off again");
        helper.succeed();
    }

    /**
     * Auto-output and an output face are two different questions, and the panel now asks both. The
     * face says what is allowed through it; the flag says whether the machine goes looking for
     * somewhere to put things. Turning the flag off has to stop the pushing while leaving the face
     * open for anything that comes to pull.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void autoTransferCanBeTurnedOffWithoutClosingTheFace(GameTestHelper helper) {
        BlockPos receiver = MACHINE.east();

        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(MACHINE, ModBlocks.CORROSION_CELL.get());
                    helper.setBlock(receiver, ModBlocks.SURGE_BANK.get());

                    MachineBlockEntity source = machine(helper, MACHINE);
                    source.energyStorage().setEnergy(source.energyStorage().capacity());
                    source.sideConfig().setAuto(TransferKind.ENERGY, true, false);
                    // The bank pulls of its own accord, which would move the energy anyway and
                    // prove nothing about the cell -- so it is told to sit still too.
                    machine(helper, receiver).sideConfig().setAuto(TransferKind.ENERGY, false, false);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(machine(helper, receiver).energyStorage().stored(), 0L,
                            "with auto-output off, the machine must not push into its neighbour");

                    IEnergyStorage face = machine(helper, MACHINE).energyForSide(Direction.EAST);
                    helper.assertTrue(face != null, "but the face itself stays open");
                    helper.assertValueEqual(face.extractEnergy(100, false), 100,
                            "and anything that comes to pull still gets what it asked for");

                    machine(helper, MACHINE).sideConfig().setAuto(TransferKind.ENERGY, true, true);
                    machine(helper, MACHINE).requestAutoIo();
                })
                .thenIdle(20)
                .thenExecute(() -> helper.assertTrue(machine(helper, receiver).energyStorage().stored() > 0,
                        "and switching it back on starts the pushing again"))
                .thenSucceed();
    }

    /**
     * The item side of the same problem. A machine batching a stack an operation moves a stack a
     * tick at full speed, which a transfer pass every tenth tick cannot carry — so the pass has to
     * come forward whenever the slots can no longer cover another batch, in either direction.
     */
    @GameTest(template = EMPTY)
    public static void slotsThatCannotCoverAnotherBatchBringTheTransferPassForward(GameTestHelper helper) {
        int batch = 64;
        ItemStackHandler slots = new ItemStackHandler(1);

        slots.setStackInSlot(0, new ItemStack(Items.COPPER_BLOCK, batch));
        helper.assertTrue(MachineBlockEntity.outputIsBackedUp(slots, batch),
                "an output holding a stack has no room for another batch");
        helper.assertTrue(!MachineBlockEntity.inputIsShort(slots, batch),
                "while an input holding a stack can cover one");

        slots.setStackInSlot(0, ItemStack.EMPTY);
        helper.assertTrue(MachineBlockEntity.inputIsShort(slots, batch),
                "an empty input cannot cover a batch — the case the old half-full rule missed");
        helper.assertTrue(!MachineBlockEntity.outputIsBackedUp(slots, batch),
                "while an empty output has all the room there is");

        // A machine batching one item at a time keeps to the interval until a slot actually runs
        // out or actually fills, which is the behaviour that keeps idle machines cheap.
        slots.setStackInSlot(0, new ItemStack(Items.COPPER_BLOCK, 1));
        helper.assertTrue(!MachineBlockEntity.inputIsShort(slots, 1), "one item covers a batch of one");
        helper.assertTrue(!MachineBlockEntity.outputIsBackedUp(slots, 1), "and leaves room for one");

        helper.succeed();
    }

    /** A pickaxe that ate a player's upgrades would be a bug: a broken machine spills what it held. */
    @GameTest(template = PLATFORM)
    public static void breakingAMachineStillDropsWhatWasInside(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.RESONANCE_CRUSHER.get());
        machine(helper, MACHINE).upgradeInventory()
                .insertItem(UpgradeType.ENERGY.ordinal(), ModItems.ENERGY_UPGRADE.toStack(), false);
        helper.destroyBlock(MACHINE);
        helper.assertItemEntityPresent(ModItems.ENERGY_UPGRADE.get(), MACHINE, 2.0);
        helper.succeed();
    }

    /** One with a netherite tier and every Stack Upgrade: that is when a slot grows past a stack in the first place. */
    private static BlockShifterBlockEntity fittedShifter(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.BLOCK_SHIFTER.get());
        BlockShifterBlockEntity shifter = (BlockShifterBlockEntity) machine(helper, MACHINE);
        shifter.tierSlot().insertItem(0, ModItems.NETHERITE_TIER_UPGRADE.toStack(), false);
        shifter.upgradeInventory().insertItem(UpgradeType.STACK.ordinal(), new ItemStack(ModItems.STACK_UPGRADE.get(), 64), false);
        return shifter;
    }

    /**
     * A slot holds a configured number of operations' worth, rounded up to whole stacks, so the
     * batch is the only cap on what a machine can be fed: a pattern provider pushes until the slot
     * says no, and a fitted machine visibly holds more than a bare one. Vanilla's stack codec stops
     * at ninety-nine, so the count is saved beside the item, and the old shape still loads.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void slotsGrowWithTheBatchAndACountPastAStackSurvivesASave(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.BLOCK_SHIFTER.get());
        helper.assertValueEqual(((BlockShifterBlockEntity) machine(helper, MACHINE)).inputHandler().getSlotLimit(0), 64,
                "a slot of a machine with no upgrades is a plain stack");
        BlockShifterBlockEntity shifter = fittedShifter(helper);
        int batch = shifter.maxBatch();
        helper.assertTrue(batch > 1, "a stack row and a netherite tier make a real batch, got " + batch);
        int wanted = Math.ceilDiv(MachineBlockEntity.slotOperations() * batch, 64) * 64;
        helper.assertTrue(wanted > 64, "the rig: that many operations are more than a stack, " + wanted);
        helper.assertValueEqual(shifter.inputHandler().getSlotLimit(0), wanted,
                "the input slot holds the configured operations' worth, in whole stacks");
        helper.assertTrue(shifter.outputHandler().getSlotLimit(0) >= MachineBlockEntity.slotOperations() * batch,
                "and the output slot as many operations");

        // The handler on its own, whatever the balance makes of a slot.
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        MachineItemHandler big = new MachineItemHandler(1, () -> 300, () -> { });
        ItemStack refused = big.insertItem(0, new ItemStack(Items.IRON_ORE, 305), false);
        helper.assertValueEqual(refused.getCount(), 5, "a slot takes exactly its limit, past a vanilla stack");
        helper.assertValueEqual(big.extractItem(0, 200, false).getCount(), 200,
                "and hands a whole operation out at once, past the vanilla cap on extraction");
        big.insertItem(0, new ItemStack(Items.IRON_ORE, 200), false);
        MachineItemHandler loaded = new MachineItemHandler(1, () -> 300, () -> { });
        loaded.deserializeNBT(registries, big.serializeNBT(registries));
        helper.assertValueEqual(loaded.getStackInSlot(0).getCount(), 300,
                "a count past ninety-nine survives a save, which vanilla's stack codec would refuse");

        ItemStackHandler old = new ItemStackHandler(1);
        old.setStackInSlot(0, new ItemStack(Items.IRON_ORE, 7));
        MachineItemHandler reader = new MachineItemHandler(1, () -> 64, () -> { });
        reader.deserializeNBT(registries, old.serializeNBT(registries));
        helper.assertValueEqual(reader.getStackInSlot(0).getCount(), 7, "and the shape a plain handler wrote still loads");
        helper.succeed();
    }

    /**
     * A slot holding more than a stack spills as several item entities, never as one pile.
     *
     * <p>Vanilla's {@code ItemStack} codec refuses a count over 99 and an item entity is saved
     * through it, so a machine broken with 564 cobblestone in its input dropped one entity the
     * world could not write and every save from then on threw. Found in game.
     */
    @GameTest(template = PLATFORM)
    public static void aBrokenMachineSpillsAnOversizedSlotAsSeveralStacks(GameTestHelper helper) {
        BlockShifterBlockEntity shifter = fittedShifter(helper);
        shifter.inputHandler().insertItem(0, new ItemStack(Items.COBBLESTONE, 512), false);
        int held = shifter.inputHandler().getStackInSlot(0).getCount();
        helper.assertTrue(held > 64, "a fitted machine holds more than a stack, got " + held);
        helper.destroyBlock(MACHINE);

        int total = 0;
        for (ItemEntity dropped : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(helper.absolutePos(MACHINE)).inflate(4.0))) {
            ItemStack stack = dropped.getItem();
            if (!stack.is(Items.COBBLESTONE)) {
                continue;
            }
            helper.assertTrue(stack.getCount() <= stack.getMaxStackSize(),
                    "nothing may drop as more than a stack, got " + stack.getCount());
            total += stack.getCount();
        }
        helper.assertValueEqual(total, held, "and every item is still there");
        helper.succeed();
    }

    // ------------------------------------------------------------------ helpers

    private static MachineBlockEntity machine(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            return machine;
        }
        throw new GameTestAssertException("no machine at " + pos);
    }

    private static void assertNear(GameTestHelper helper, double expected, double actual, String message) {
        helper.assertTrue(Math.abs(expected - actual) < EPSILON,
                message + " (expected " + expected + ", got " + actual + ")");
    }

    /**
     * Every rate a player reads is per tick, as is usual in Minecraft; the Surge Bank's leak was the
     * last figure shown per second. Walks every string of every shipped language for a rate over a
     * second.
     */
    @GameTest(template = EMPTY)
    public static void noRateIsShownPerSecond(GameTestHelper helper) {
        java.util.regex.Pattern perSecond = java.util.regex.Pattern.compile(
                "(?i)(FE|RF|mB|items?|ops?|operations?)\\s*/\\s*(s|sec|second)\\b|\\bper second\\b");
        List<String> found = new ArrayList<>();
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            for (Map.Entry<String, String> entry : language.getValue().entrySet()) {
                if (perSecond.matcher(entry.getValue()).find()) {
                    found.add(language.getKey() + " " + entry.getKey() + " = \"" + entry.getValue() + "\"");
                }
            }
        }
        if (!found.isEmpty()) {
            helper.fail("rates shown per second, not per tick: " + String.join("; ", found));
        }
        helper.succeed();
    }

    /**
     * No two buttons in one window share an id.
     *
     * <p>A window's buttons all arrive at {@code clickMenuButton} as one number, and the most
     * derived handler runs first: two constants with the same value means one of them never runs,
     * silently. The Tesla Array's Seed and the controller's Build were both 600, so Build on an
     * array seeded a storm it could not seed, said nothing, and looked broken. A concrete window
     * numbers its own buttons from {@link MultiblockControllerMenu#SUBCLASS_BUTTON_START}; the
     * chassis buttons in {@link MachineMenu} may be reused on purpose (the coupler's on/off IS the
     * machine's mode button), and nothing else may be.
     */
    @GameTest(template = EMPTY)
    public static void everyMenuButtonHasItsOwnId(GameTestHelper helper) {
        for (Class<?> menu : MenuClasses.all()) {
            Map<Integer, String> seen = new HashMap<>();
            for (Class<?> in = menu; AbstractContainerMenu.class.isAssignableFrom(in); in = in.getSuperclass()) {
                for (java.lang.reflect.Field field : in.getDeclaredFields()) {
                    if (!java.lang.reflect.Modifier.isStatic(field.getModifiers())
                            || field.getType() != int.class || !field.getName().startsWith("BUTTON_")) {
                        continue;
                    }
                    field.setAccessible(true);
                    int id;
                    try {
                        id = field.getInt(null);
                    } catch (IllegalAccessException unreachable) {
                        throw new GameTestAssertException("cannot read " + field);
                    }
                    String owner = in.getSimpleName() + "." + field.getName();
                    String other = seen.putIfAbsent(id, owner);
                    if (other != null && in != MachineMenu.class && !other.startsWith("MachineMenu.")) {
                        throw new GameTestAssertException(
                                "button " + id + " is both " + other + " and " + owner + ": one of them never runs");
                    }
                }
            }
        }
        helper.succeed();
    }

    /**
     * FE/t is measured in the world for EVERY machine, so balancing is a grep.
     * A rule with no guard was worth three bug reports (the text overflow), so this one fails the
     * build the moment a machine block exists without a row named for it in
     * {@link EnergyBalanceTests}: the method's name starts with the block's id in camel case
     * ({@code resonance_crusher} has {@code resonanceCrusherRate}).
     */
    @GameTest(template = EMPTY)
    public static void everyMachineHasABalanceRow(GameTestHelper helper) {
        java.util.List<String> rows = new java.util.ArrayList<>();
        for (java.lang.reflect.Method method : EnergyBalanceTests.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(GameTest.class)) {
                rows.add(method.getName());
            }
        }
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(entry.get() instanceof MachineBlock)) {
                continue;
            }
            String prefix = camel(entry.getId().getPath());
            if (rows.stream().noneMatch(name -> name.startsWith(prefix))) {
                throw new GameTestAssertException(entry.getId() + " has no balance row: add "
                        + prefix + "Rate to EnergyBalanceTests");
            }
        }
        helper.succeed();
    }

    /**
     * Every block of ours that has a block entity, freshly placed, saves, syncs and loads back
     * as it was ({@link Saves}). The worst case of each machine (fitted, mid-work, the most it
     * holds) is the same check on every balance row, in {@code EnergyBalanceTests}; this one
     * reaches what has no row (hatches, pads, injectors, banks) and a load that needs a level.
     */
    @GameTest(template = EMPTY)
    public static void everyBlockEntityOfOursComesBackFromASave(GameTestHelper helper) {
        BlockPos spot = new BlockPos(1, 1, 1);
        int checked = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(spot, state);
            BlockEntity entity = helper.getBlockEntity(spot);
            helper.assertTrue(entity != null, entry.getId() + " has a block entity once placed");
            // An item hatch with every slot at its limit: 1,024 a slot at netherite, past vanilla's 99.
            MachineItemHandler slots = entity instanceof HatchBlockEntity hatch ? hatch.items() : null;
            for (int slot = 0; slots != null && slot < slots.getSlots(); slot++) {
                slots.setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, slots.getSlotLimit(slot)));
            }
            Saves.survivesASave(helper, entry.getId() + (slots != null && slots.getSlots() > 0 ? " full" : ""), entity);
            for (int slot = 0; slots != null && slot < slots.getSlots(); slot++) {
                slots.setStackInSlot(slot, ItemStack.EMPTY);
            }
            helper.setBlock(spot, Blocks.AIR);
            checked++;
        }
        helper.assertTrue(checked > 20, "the walk found the blocks with block entities: " + checked);
        helper.succeed();
    }

    /**
     * Every machine that is not working says why, and says the right thing: a Crude Blast Furnace
     * once said "No fire" with coal, dust and blend in its hatch.
     * Every block of ours whose block entity is a machine, placed fresh with nothing in it and
     * nothing around it, ticked: it is not working, and {@link MachineBlockEntity#halt} names the
     * one thing a fresh machine of its kind waits for. A machine with no line in the table below is
     * red (a new machine gets its line), and so is a reason with no text in a shipped language.
     * Hatches, the injector and the bank are stores: they have no work to stop and say nothing.
     *
     * <p>Seen red on 2026-12-16 with {@code halt()} answering NONE for every machine and no line in
     * the language: "15 machines do not say why they are not working".
     */
    @GameTest(template = EMPTY)
    public static void everyMachineThatIsNotWorkingSaysWhy(GameTestHelper helper) {
        Map<Block, Halt> fresh = new HashMap<>();
        fresh.put(ModBlocks.CORROSION_CELL.get(), Halt.NO_INPUT);
        fresh.put(ModBlocks.ENCHANTMENT_COMBUSTOR.get(), Halt.NO_INPUT);
        fresh.put(ModBlocks.CRYSTAL_CHARGER.get(), Halt.NO_CRYSTAL);
        fresh.put(ModBlocks.HYDROSTATIC_GENERATOR.get(), Halt.NO_WATER);
        fresh.put(ModBlocks.IMPACT_DYNAMO.get(), Halt.NO_IMPACT);
        fresh.put(ModBlocks.PHOTOVORE.get(), Halt.NO_LIGHT);
        fresh.put(ModBlocks.SPAWNER_SIPHON.get(), Halt.NO_SPAWNER);
        fresh.put(ModBlocks.BLOCK_SHIFTER.get(), Halt.NOTHING_TO_BREAK);
        fresh.put(ModBlocks.HARVESTER.get(), Halt.NOTHING_RIPE);
        fresh.put(ModBlocks.PUMP.get(), Halt.NO_SOURCE);
        fresh.put(ModBlocks.ARC_PYLON.get(), Halt.NO_TARGET);
        for (Block controller : List.of(ModBlocks.CRUDE_BLAST_FURNACE.get(), ModBlocks.ELECTRIC_BLAST_FURNACE.get(),
                ModBlocks.RESONANCE_CRUSHER.get(), ModBlocks.REFINERY.get(), ModBlocks.CHEMICAL_REACTOR.get(),
                ModBlocks.GEOTHERMAL_TAP.get(), ModBlocks.TESLA_ARRAY.get(), ModBlocks.GROWTH_CHAMBER.get(),
                ModBlocks.DRILLING_RIG.get(), ModBlocks.PARTICLE_COLLIDER.get(), ModBlocks.STRATUM_TANK.get(),
                ModBlocks.FLUX_VAULT.get(), ModBlocks.DEPOT.get())) {
            fresh.put(controller, Halt.NOT_FORMED);
        }
        fresh.put(ModBlocks.CONTAINMENT_CELL.get(), Halt.NO_HOLE);
        // Stores: nothing they do stops, so there is nothing to say.
        fresh.put(ModBlocks.SURGE_BANK.get(), Halt.NONE);
        fresh.put(ModBlocks.ENERGY_INJECTOR.get(), Halt.NONE);

        BlockPos spot = new BlockPos(1, 1, 1);
        BlockPos at = helper.absolutePos(spot);
        List<String> wrong = new ArrayList<>();
        int asked = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(spot, state);
            if (helper.getBlockEntity(spot) instanceof MachineBlockEntity machine && !(machine instanceof HatchBlockEntity)) {
                for (int tick = 0; tick < 3; tick++) {
                    machine.serverTick(helper.getLevel(), at, machine.getBlockState());
                }
                Halt expected = fresh.get(entry.get());
                String name = entry.getId().getPath();
                if (expected == null) {
                    wrong.add(name + " has no line in this test: what does a fresh one wait for?");
                } else if (machine.isWorking()) {
                    wrong.add(name + " works with nothing in it and nothing around it");
                } else if (machine.halt() != expected) {
                    wrong.add(name + " says " + machine.halt() + ", a fresh one waits for " + expected);
                }
                asked++;
            }
            helper.setBlock(spot, Blocks.AIR);
        }
        List<String> unwritten = new ArrayList<>();
        MachineWindowText.languages().forEach((language, lines) -> {
            for (Halt halt : Halt.values()) {
                String line = lines.getOrDefault(halt.key(), "");
                if (halt != Halt.NONE && line.isBlank()) {
                    unwritten.add(language + " " + halt.key());
                } else if (halt != Halt.NONE && TextWidth.width(line) > MachineLayout.STATUS.width()) {
                    // A window shows one reason at a time, so assertLinesFit never sees the others.
                    unwritten.add(language + " " + halt.key() + " is " + TextWidth.width(line)
                            + " px, the status line holds " + MachineLayout.STATUS.width());
                }
                // The same with the largest number a server may set for what it counts.
                String counted = TextWidth.worstCase(halt.line(1_000_000), lines);
                if (halt != Halt.NONE && TextWidth.width(counted) > MachineLayout.STATUS.width()) {
                    unwritten.add(language + " " + halt.key() + " with a number is " + TextWidth.width(counted) + " px: " + counted);
                }
            }
        });
        helper.assertTrue(asked >= fresh.size(), "the walk found the machines: " + asked + " of " + fresh.size());
        helper.assertTrue(wrong.isEmpty() && unwritten.isEmpty(), wrong.size()
                + " machines do not say why they are not working: " + wrong + " | " + unwritten.size()
                + " reasons have no line: " + unwritten);
        helper.succeed();
    }

    /**
     * What a window says in a warning colour beside its status line while its machine says why it
     * stands still: nothing. The status line is the one place a reason is said
     * ({@link MachineMenu#textLines}); a readout line that names a second one, or the same one
     * again, in red is how a Crude Blast Furnace came to read "No fire" above "Nothing to work
     * on". A machine that says nothing may still warn (a bank that leaks, roofed coils).
     */
    static List<String> saidInRedBesideTheStatusLine(MachineMenu<?> menu) {
        List<String> red = new ArrayList<>();
        if (menu.halt() == Halt.NONE) {
            return red;
        }
        for (MachineMenu.TextLine line : menu.textLines()) {
            net.minecraft.network.chat.TextColor colour = line.text().getStyle().getColor();
            if (line.box().equals(MachineLayout.status(menu.windowHeight())) || colour == null) {
                continue;
            }
            int rgb = colour.getValue();
            if ((rgb >> 16 & 0xFF) >= 0x90 && (rgb >> 8 & 0xFF) < 0x60 && (rgb & 0xFF) < 0x60) {
                red.add(line.text().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                        ? words.getKey() : line.text().getString());
            }
        }
        return red;
    }

    /**
     * A window says why its machine stands still in ONE place. A Crude Blast Furnace with only coal
     * in its hatch said both "No fire" and, at the bottom, "Nothing to work on".
     * Every machine of ours placed fresh, as
     * {@link #everyMachineThatIsNotWorkingSaysWhy} places it, its window opened: beside the
     * status line no line is in a warning color. The furnace's eight ways to stand still ask the
     * same ({@code CrudeBlastFurnaceTests.aFurnaceThatDoesNotLightSaysWhatItWaitsFor}), and so
     * does every per-tick row of {@code EnergyBalanceTests} stopped on the edge of its buffer.
     *
     * <p>Seen red on 2026-12-19 with "Not formed" in dark red above the status line "Not formed":
     * "7 windows say why their machine stands still twice".
     */
    @GameTest(template = EMPTY)
    public static void aWindowSaysWhyItsMachineStandsStillInOnePlace(GameTestHelper helper) {
        BlockPos spot = new BlockPos(1, 1, 1);
        BlockPos at = helper.absolutePos(spot);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        List<String> wrong = new ArrayList<>();
        int asked = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(spot, state);
            if (helper.getBlockEntity(spot) instanceof MachineBlockEntity machine
                    && machine instanceof MenuProvider provider) {
                for (int tick = 0; tick < 3; tick++) {
                    machine.serverTick(helper.getLevel(), at, machine.getBlockState());
                }
                if (provider.createMenu(1, player.getInventory(), player) instanceof MachineMenu<?> menu
                        && menu.halt() != Halt.NONE) {
                    List<String> red = saidInRedBesideTheStatusLine(menu);
                    if (!red.isEmpty()) {
                        wrong.add(entry.getId().getPath() + " says " + menu.halt() + " and, in red, " + red);
                    }
                    asked++;
                }
            }
            helper.setBlock(spot, Blocks.AIR);
        }
        helper.assertTrue(asked >= 18, "the walk found the machines that stand still fresh: " + asked);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " windows say why their machine stands still twice: " + wrong);
        helper.succeed();
    }

    /**
     * Every controller that takes an item output hatch has a test that breaks it in the middle of
     * its work and finds what it took on the floor and nothing it was making: a multiblock that
     * dropped the finished output when broken could be abused.
     * The Electric Blast Furnace and the plants kept their charge
     * from the day they were built and the Crude Blast Furnace did not: nothing tested it. A new
     * controller that makes items is red here until its block entity has a line.
     *
     * <p>Seen red on 2026-12-19 with the Crude Blast Furnace's line taken out: "crude_blast_furnace
     * takes an item output hatch and no test breaks it while it works".
     */
    @GameTest(template = EMPTY)
    public static void everyControllerThatMakesItemsHasATestThatBreaksItWhileItWorks(GameTestHelper helper) {
        Map<Class<?>, String> tests = Map.of(
                dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity.class,
                "CrudeBlastFurnaceTests.aFurnaceBrokenWhileItWorksGivesTheChargeBackAndNoSteel",
                dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity.class,
                "ElectricBlastFurnaceTests.aLotWaitsWithoutPowerAndABreakGivesTheChargeBack",
                ResonanceCrusherBlockEntity.class,
                "ResonanceCrusherTests.aCrusherBrokenWhileItWorksGivesTheOreBackAndNoDust",
                // The Refinery and the Chemical Reactor are one block entity with two shapes.
                dev.symo.actualgenerators.processing.RefineryBlockEntity.class,
                "ChemicalPlantTests.aLotWaitsWithoutPowerAndABreakGivesTheChargeBack",
                dev.symo.actualgenerators.processing.ChemicalReactorBlockEntity.class,
                "ChemicalPlantTests.aLotWaitsWithoutPowerAndABreakGivesTheChargeBack",
                dev.symo.actualgenerators.processing.GrowthChamberBlockEntity.class,
                "NewMachineTests.aChamberBrokenWhileItGrowsGivesBackWhatItTook",
                dev.symo.actualgenerators.processing.DrillingRigBlockEntity.class,
                "NewMachineTests.aRigBrokenWhileItDrillsGivesItsMudBackAndNoOre",
                dev.symo.actualgenerators.processing.ParticleColliderBlockEntity.class,
                "NewMachineTests.aColliderBrokenWhileItRunsGivesBackWhatItTook",
                dev.symo.actualgenerators.storage.DepotBlockEntity.class,
                "StoreTests.aDepotTakenDownLeavesItsItemsInTheCrates");
        BlockPos spot = new BlockPos(1, 1, 1);
        List<String> wrong = new ArrayList<>();
        int found = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(spot, state);
            if (helper.getBlockEntity(spot)
                    instanceof dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity controller
                    && controller.acceptsHatch(dev.symo.actualgenerators.machine.multiblock.HatchKind.ITEM,
                    dev.symo.actualgenerators.machine.multiblock.HatchDirection.OUTPUT)) {
                found++;
                String test = null;
                for (Map.Entry<Class<?>, String> line : tests.entrySet()) {
                    if (line.getKey().isInstance(controller)) {
                        test = line.getValue();
                    }
                }
                if (test == null) {
                    wrong.add(entry.getId().getPath() + " takes an item output hatch and no test breaks it while it works");
                }
            }
            helper.setBlock(spot, Blocks.AIR);
        }
        for (String test : tests.values()) {
            String[] name = test.split("\\.");
            try {
                java.lang.reflect.Method method = Class.forName("dev.symo.actualgenerators.gametest." + name[0])
                        .getDeclaredMethod(name[1], GameTestHelper.class);
                if (!method.isAnnotationPresent(GameTest.class)) {
                    wrong.add(test + " is no gametest");
                }
            } catch (ReflectiveOperationException gone) {
                wrong.add(test + " is not there");
            }
        }
        helper.assertTrue(found >= 7, "the walk found the controllers that take an item output hatch: " + found);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong);
        helper.succeed();
    }

    /**
     * No face of ours hands out more than a stack a call. Our slots hold past 64 (a fitted
     * crusher's output, 1,024 a slot in a netherite hatch), and the item handler's contract says
     * that what {@code extractItem} returns is never more than the item's stack: a mod that trusts
     * it drops or slots what it got, and an item entity of 100 or more is a chunk that cannot be
     * saved ({@link #aBrokenMachineSpillsAnOversizedSlotAsSeveralStacks}). Every block of ours with
     * a block entity, its output slots filled past a stack with an item of 64 and one of 16,
     * asked for everything through every face and through none, as another mod asks. A block that is
     * no machine and still has a door (a Crate: 65,536 of one kind, handed out whole until
     * 2026-12-23) is filled through that door first.
     */
    @GameTest(template = EMPTY)
    public static void noFaceOfOursHandsOutMoreThanAStackACall(GameTestHelper helper) {
        BlockPos spot = new BlockPos(1, 1, 1);
        BlockPos at = helper.absolutePos(spot);
        int asked = 0;
        int others = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(spot, state);
            if (helper.getBlockEntity(spot) instanceof MachineBlockEntity machine
                    && outputsOf(machine) instanceof IItemHandlerModifiable outputs) {
                for (Direction side : FACES_AND_NONE) {
                    for (int slot = 0; slot < outputs.getSlots(); slot++) {
                        outputs.setStackInSlot(slot, slot % 2 == 0
                                ? new ItemStack(Items.COBBLESTONE, 200) : new ItemStack(Items.ENDER_PEARL, 40));
                    }
                    IItemHandler view = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, at, side);
                    for (int slot = 0; view != null && slot < view.getSlots(); slot++) {
                        for (boolean simulate : new boolean[] {true, false}) {
                            ItemStack got = view.extractItem(slot, Integer.MAX_VALUE, simulate);
                            if (got.getCount() > got.getMaxStackSize()) {
                                throw new GameTestAssertException(entry.getId() + " handed out " + got.getCount()
                                        + " " + BuiltInRegistries.ITEM.getKey(got.getItem()) + " in one "
                                        + (simulate ? "simulated " : "") + "call through face " + side
                                        + ", slot " + slot + ": a stack is " + got.getMaxStackSize());
                            }
                            asked += got.isEmpty() ? 0 : 1;
                        }
                    }
                }
                for (int slot = 0; slot < outputs.getSlots(); slot++) {
                    outputs.setStackInSlot(slot, ItemStack.EMPTY);
                }
            } else if (!(helper.getBlockEntity(spot) instanceof MachineBlockEntity)) {
                for (Item kind : List.of(Items.COBBLESTONE, Items.ENDER_PEARL)) {
                    helper.setBlock(spot, Blocks.AIR);
                    helper.setBlock(spot, state);
                    for (Direction side : FACES_AND_NONE) {
                        IItemHandler view = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, at, side);
                        for (int stacks = 0; view != null && stacks < 10; stacks++) {
                            ItemHandlerHelper.insertItem(view, new ItemStack(kind, kind.getDefaultMaxStackSize()), false);
                        }
                        for (int slot = 0; view != null && slot < view.getSlots(); slot++) {
                            ItemStack got = view.extractItem(slot, Integer.MAX_VALUE, false);
                            helper.assertTrue(got.getCount() <= got.getMaxStackSize(), entry.getId() + " handed out " + got.getCount()
                                    + " " + BuiltInRegistries.ITEM.getKey(got.getItem()) + " in one call through face " + side);
                            others += got.isEmpty() ? 0 : 1;
                        }
                    }
                }
            }
            helper.setBlock(spot, Blocks.AIR);
        }
        helper.assertTrue(others >= 14, "the walk took something out of the blocks with a door that are no machine: " + others);
        helper.assertTrue(asked > 20, "the walk took something out of the blocks that hand things out: " + asked);
        helper.succeed();
    }

    /** Every face, then no face: how another mod may ask. */
    private static final Direction[] FACES_AND_NONE = {
            null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    /** The slots a machine hands out of, which only the machine names ({@code autoOutputHandler}). */
    private static @org.jetbrains.annotations.Nullable IItemHandler outputsOf(MachineBlockEntity machine) {
        return slotsOf(machine, "autoOutputHandler");
    }

    /** What a machine hands out of ({@code autoOutputHandler}) or takes into ({@code autoInputHandler}). */
    static @org.jetbrains.annotations.Nullable IItemHandler slotsOf(MachineBlockEntity machine, String name) {
        try {
            java.lang.reflect.Method method = MachineBlockEntity.class.getDeclaredMethod(name);
            method.setAccessible(true);
            return (IItemHandler) method.invoke(machine);
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException("the walk cannot read a machine's slots: " + e);
        }
    }

    /**
     * Every block of ours that holds a fluid gives it back when it comes off. Broken by a player
     * with a pickaxe, its item carries the fluid ({@code ModDataComponents.FLUIDS}) and placing
     * that item fills it again; swapped out of a wall by a crouch-click with another hatch, the
     * item handed back carries it the same. A fluid has no floor to go to: the first version gave
     * a fluid hatch back empty all three ways.
     */
    @GameTest(template = EMPTY)
    public static void everyBlockOfOursThatHoldsAFluidGivesItBack(GameTestHelper helper) {
        BlockPos spot = new BlockPos(1, 2, 1);
        BlockPos at = helper.absolutePos(spot);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.setBlock(spot.below(), Blocks.STONE);
        List<String> wrong = new ArrayList<>();
        List<String> checked = new ArrayList<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            net.minecraft.world.level.block.Block block = entry.get();
            if (!block.defaultBlockState().hasBlockEntity() || block.asItem() == Items.AIR) {
                continue;
            }
            helper.setBlock(spot, block.defaultBlockState());
            int filled = fillWithWater(helper, spot);
            if (filled == 0) {
                helper.setBlock(spot, Blocks.AIR);
                continue;
            }
            checked.add(entry.getId().getPath());

            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            player.gameMode.destroyBlock(at);
            ItemStack dropped = ItemStack.EMPTY;
            for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2))) {
                if (entity.getItem().is(block.asItem())) {
                    dropped = entity.getItem().copy();
                }
                entity.discard();
            }
            String carried = describeFluids(dropped);
            if (!carried.equals(filled + " mB of minecraft:water")) {
                wrong.add(entry.getId() + " broken with a pickaxe dropped an item carrying " + carried + ", not " + filled + " mB of water");
            }
            if (!dropped.isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, dropped);
                LogicPadTests.rightClick(helper, player, spot.below(), false);
                String held = describeTank(helper, spot);
                if (!held.equals(filled + " mB of minecraft:water")) {
                    wrong.add(entry.getId() + " placed back from that item holds " + held + ", not " + filled + " mB of water");
                }
            }

            if (block instanceof dev.symo.actualgenerators.machine.multiblock.HatchBlock) {
                // Through air first: the same block set over the one placed back above keeps its
                // block entity and the water it already holds.
                helper.setBlock(spot, Blocks.AIR);
                helper.setBlock(spot, block.defaultBlockState());
                int refilled = fillWithWater(helper, spot);
                net.minecraft.world.level.block.Block other = ModBlocks.allHatches().stream().map(hatch -> (net.minecraft.world.level.block.Block) hatch.get())
                        .filter(hatch -> hatch != block).findFirst().orElseThrow();
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(other));
                LogicPadTests.rightClick(helper, player, spot, true);
                player.setShiftKeyDown(false);
                if (!helper.getBlockState(spot).is(other)) {
                    wrong.add(entry.getId() + " was not swapped for " + BuiltInRegistries.BLOCK.getKey(other) + " by a crouch-click");
                } else {
                    ItemStack back = ItemStack.EMPTY;
                    for (ItemStack stack : player.getInventory().items) {
                        if (stack.is(block.asItem())) {
                            back = stack;
                        }
                    }
                    String swapped = describeFluids(back);
                    if (!swapped.equals(refilled + " mB of minecraft:water")) {
                        wrong.add(entry.getId() + " swapped out of a wall came back carrying " + swapped + ", not " + refilled + " mB of water");
                    }
                    player.getInventory().clearContent();
                    player.setItemInHand(InteractionHand.MAIN_HAND, back.copy());
                    LogicPadTests.rightClick(helper, player, spot, true);
                    player.setShiftKeyDown(false);
                    String again = describeTank(helper, spot);
                    if (!helper.getBlockState(spot).is(block) || !again.equals(refilled + " mB of minecraft:water")) {
                        wrong.add(entry.getId() + " swapped back into the wall holds " + again + ", not the " + refilled + " mB of water on the item");
                    }
                }
            }
            helper.setBlock(spot, Blocks.AIR);
        }
        helper.assertTrue(checked.size() >= 2, "the walk found the blocks that hold a fluid: " + checked);
        helper.assertTrue(wrong.isEmpty(), String.join("\n", wrong));
        helper.succeed();
    }

    /** Water into the block's own tank, as much as one fill takes up to a bucket; 0 for a block with none. */
    private static int fillWithWater(GameTestHelper helper, BlockPos spot) {
        net.neoforged.neoforge.fluids.capability.IFluidHandler tank =
                helper.getBlockEntity(spot) instanceof MachineBlockEntity machine ? machine.fluidsForSide(null) : null;
        return tank == null ? 0 : tank.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1_000),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
    }

    private static String describeTank(GameTestHelper helper, BlockPos spot) {
        net.neoforged.neoforge.fluids.capability.IFluidHandler tank =
                helper.getBlockEntity(spot) instanceof MachineBlockEntity machine ? machine.fluidsForSide(null) : null;
        if (tank == null) {
            return "no tank";
        }
        net.neoforged.neoforge.fluids.FluidStack fluid = tank.getFluidInTank(0);
        return fluid.isEmpty() ? "nothing" : fluid.getAmount() + " mB of " + BuiltInRegistries.FLUID.getKey(fluid.getFluid());
    }

    private static String describeFluids(ItemStack stack) {
        if (stack.isEmpty()) {
            return "no item at all";
        }
        List<net.neoforged.neoforge.fluids.SimpleFluidContent> fluids =
                stack.getOrDefault(dev.symo.actualgenerators.registry.ModDataComponents.FLUIDS.get(), List.of());
        return fluids.isEmpty() ? "nothing" : String.join(", ", fluids.stream()
                .map(fluid -> fluid.getAmount() + " mB of " + BuiltInRegistries.FLUID.getKey(fluid.getFluid())).toList());
    }

    /**
     * A server config that counts no upgrades of a kind leaves that kind's slot in the window, taking the item and having
     * room for none. A shift-click on such an upgrade moves nothing and has to say so: vanilla clicks again for as long as
     * it is told that something moved, so the server never came out of it (found by the random clicks with the config at
     * its lowest, 2026-12-27).
     */
    @GameTest(template = EMPTY)
    public static void aShiftClickThatMovesNothingSaysSo(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.setBlock(WINDOW_SPOT, ModBlocks.CORROSION_CELL.get());
        CorrosionCellBlockEntity cell = new CorrosionCellBlockEntity(helper.absolutePos(WINDOW_SPOT),
                helper.getBlockState(WINDOW_SPOT)) {
            @Override
            public int maxUpgrades(UpgradeType type) {
                return 0;
            }
        };
        helper.getLevel().setBlockEntity(cell);
        for (var upgrade : List.of(ModItems.ENERGY_UPGRADE, ModItems.SPEED_UPGRADE, ModItems.OVERCLOCK_UPGRADE, ModItems.STACK_UPGRADE)) {
            player.getInventory().clearContent();
            player.getInventory().setItem(0, upgrade.toStack(3));
            AbstractContainerMenu window = new CorrosionCellMenu(1, player.getInventory(), cell);
            int inTheBag = window.slots.stream().filter(slot -> slot.container == player.getInventory() && slot.hasItem()).findFirst().orElseThrow().index;
            helper.assertTrue(window.quickMoveStack(player, inTheBag).isEmpty(),
                    "a shift-click that moved none of 3 " + upgrade.getId().getPath() + " says it moved some, and is made again for good");
            window.clicked(inTheBag, 0, ClickType.QUICK_MOVE, player);
            helper.assertValueEqual(player.getInventory().getItem(0).getCount(), 3, "upgrades still in the bag");
        }
        helper.succeed();
    }

    /**
     * Every window of ours, every slot of its block, shift-clicked both ways the way a player
     * does it ({@code clicked} with {@code QUICK_MOVE}, which repeats the move as vanilla does).
     * <ul>
     * <li>A click that changed what the block holds has told the block: its chunk is marked to
     * be saved before the click returns. Vanilla's move shrinks the slot's own stack in place and
     * calls {@code Slot.setChanged}, which a {@code SlotItemHandler} passes to nobody; a chunk
     * nobody marks is not saved, and on the next load the block has the items back while the
     * player keeps them.</li>
     * <li>Nothing goes into a slot that refuses it. Vanilla's move merges into any slot that
     * already holds the same item and asks {@code mayPlace} only of empty ones, so an output
     * slot holding dust took dust from the inventory.</li>
     * <li>No click makes or loses an item: the window's slots and the cursor hold as many of
     * it after as before.</li>
     * </ul>
     */
    @GameTest(template = EMPTY)
    public static void everyWindowTellsItsBlockWhatAShiftClickMoved(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        net.minecraft.world.level.chunk.LevelChunk chunk = helper.getLevel().getChunkAt(helper.absolutePos(WINDOW_SPOT));
        List<String> wrong = new ArrayList<>();
        List<String> windows = new ArrayList<>();
        int clicks = everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> walkWindow(helper, player, entity, chunk, registries, name, wrong));

        ActualGenerators.LOGGER.info("[shift-click] {} clicks in {} windows: {}", clicks, windows.size(), String.join(", ", windows));
        for (String line : wrong) {
            ActualGenerators.LOGGER.info("[shift-click] {}", line);
        }
        helper.assertTrue(windows.size() > 10, "the walk opened the windows: " + windows.size());
        // A gametest's message goes into a book, which takes 1,024 characters: the list is in the log.
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + clicks + " shift-clicks in " + windows.size()
                + " windows went wrong, every one in the log as [shift-click]; the first: "
                + (wrong.isEmpty() ? "" : wrong.get(0)));
        helper.succeed();
    }

    /**
     * A window whose block is gone closes, though another of the same block stands there again in
     * the same tick (a block a machine or a builder's tool moved, or swapped for one of its kind):
     * its slots are the old block's, and what goes into them goes nowhere. It closes as well on a player who is
     * in another dimension at the same place, where only a changed game keeps it open.
     */
    @GameTest(template = EMPTY)
    public static void everyWindowClosesWithItsBlockThoughAnotherTakesItsPlace(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(WINDOW_SPOT.above(2))));
        List<String> wrong = new ArrayList<>();
        List<String> windows = new ArrayList<>();
        everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> {
            net.minecraft.world.inventory.AbstractContainerMenu menu = player.containerMenu;
            if (!menu.stillValid(player)) {
                wrong.add(name + " closes though its block stands");
            }
            player.setServerLevel(helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER));
            if (menu.stillValid(player)) {
                wrong.add(name + " stays open in another dimension");
            }
            player.setServerLevel(helper.getLevel());
            // By the level: the helper's relativePos turns the place half round.
            BlockPos at = entity.getBlockPos();
            BlockState state = entity.getBlockState();
            helper.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            helper.getLevel().setBlock(at, state, Block.UPDATE_ALL);
            if (!entity.isRemoved()) {
                throw new GameTestAssertException("the rig: " + name + " still stands");
            }
            if (menu.stillValid(player)) {
                wrong.add(name + " stays open on a block that is gone");
            }
            return 0;
        });
        helper.assertTrue(windows.size() > 20, "the walk opened the windows: " + windows.size());
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + windows.size() + " windows went wrong: "
                + String.join(", ", wrong.subList(0, Math.min(8, wrong.size()))));
        helper.succeed();
    }

    /**
     * Every window is built by the client from what the packet that opens it carries, and by the time it arrives the
     * block may be gone there, or never have been. A spectator's click opens the same window by the game's own way,
     * which asks the block for its window and passes the block's own click by. Seen red with a client that threw
     * without the block, and with the place written by the click alone.
     */
    @GameTest(template = EMPTY)
    public static void everyWindowIsBuiltByAClientThatHasNoSuchBlock(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(WINDOW_SPOT.above(2))));
        List<String> wrong = new ArrayList<>();
        List<String> windows = new ArrayList<>();
        int[] watched = new int[1];
        everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> {
            BlockPos at = entity.getBlockPos();
            BlockState state = entity.getBlockState();
            net.minecraft.world.inventory.AbstractContainerMenu clicked = player.containerMenu;
            var click = new net.minecraft.network.RegistryFriendlyByteBuf(LogicPadTests.openedWith(player).copy(), helper.getLevel().registryAccess());
            MenuProvider provider = state.getMenuProvider(helper.getLevel(), at);
            net.minecraft.network.RegistryFriendlyByteBuf look = null;
            net.minecraft.world.inventory.AbstractContainerMenu looked = null;
            if (provider != null) {
                player.openMenu(provider);
                looked = player.containerMenu;
                look = new net.minecraft.network.RegistryFriendlyByteBuf(LogicPadTests.openedWith(player).copy(), helper.getLevel().registryAccess());
                watched[0]++;
            }
            helper.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            buildAtTheClient(player, clicked, click, name + " by a click", wrong);
            if (look != null) {
                buildAtTheClient(player, looked, look, name + " by a spectator", wrong);
            }
            return 0;
        });
        helper.assertTrue(windows.size() > 20 && watched[0] > 20, "the walk opened the windows: " + windows.size() + ", " + watched[0]);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " windows a client cannot build: "
                + String.join(", ", wrong.subList(0, Math.min(6, wrong.size()))));
        helper.succeed();
    }

    /** What the client makes of the opening packet: a window with as many slots as the server's. */
    private static void buildAtTheClient(ServerPlayer player, net.minecraft.world.inventory.AbstractContainerMenu opened,
                                         net.minecraft.network.RegistryFriendlyByteBuf packet, String name, List<String> wrong) {
        try {
            var built = opened.getType().create(opened.containerId, player.getInventory(), packet);
            if (built.slots.size() != opened.slots.size() || packet.isReadable()) {
                wrong.add(name + " (" + built.slots.size() + " slots of " + opened.slots.size() + ", " + packet.readableBytes() + " bytes left)");
            }
        } catch (RuntimeException e) {
            wrong.add(name + " (" + e + ")");
        }
    }

    /**
     * Every button that cycles goes one on with a left click and one back with a right: in every
     * window a block of ours opens, and a pad's, the redstone
     * button, every face of the side panel, the Tesla Array's seed mode, and in the pad window
     * In's, Out's and Push's redstone mode and the spread on every tab. As many left clicks as
     * there are choices visit every choice once and end where they began; the same number of
     * right clicks visit them in the other order. A press the window refuses is refused both ways
     * and changes nothing. Which id a click of the mouse sends is the screen's and is not seen
     * here.
     */
    @GameTest(template = EMPTY)
    public static void everyCyclingButtonGoesOnWithALeftClickAndBackWithARight(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        List<String> wrong = new ArrayList<>();
        List<String> windows = new ArrayList<>();
        Map<String, Integer> cycles = new java.util.TreeMap<>();
        int presses = everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> cycleWalk(player, name, cycles, wrong));

        ActualGenerators.LOGGER.info("[cycle] {} presses in {} windows, buttons walked: {}", presses, windows.size(), cycles);
        for (String line : wrong) {
            ActualGenerators.LOGGER.info("[cycle] {}", line);
        }
        helper.assertTrue(cycles.getOrDefault("machine redstone", 0) > 5,
                "the walk found the machines' redstone buttons: " + cycles);
        helper.assertTrue(cycles.getOrDefault("machine face", 0) > 30,
                "the walk found the side panels' faces: " + cycles);
        helper.assertTrue(cycles.getOrDefault("hatch face", 0) > 5, "the walk found the hatches' faces: " + cycles);
        helper.assertValueEqual(cycles.getOrDefault("seed mode", 0), 1, "seed mode buttons the walk found");
        helper.assertValueEqual(cycles.getOrDefault("area mode", 0), 3,
                "mode buttons the walk found on the machines that work an area (the Harvester has one mode and no button)");
        int moved = TransferKind.moved().length;
        helper.assertValueEqual(cycles.getOrDefault("pad redstone", 0), 3 * moved + 2,
                "redstone buttons the walk found in the pad window (three on every tab but the redstone one, which has In and Out)");
        helper.assertValueEqual(cycles.getOrDefault("pad spread", 0), 2 * moved,
                "spread buttons the walk found in the pad window (Out's and Push's on every tab but the redstone one)");
        // A gametest's message goes into a book, which takes 1,024 characters: the list is in the log.
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " cycling buttons went wrong, every one in the log as [cycle]; the first: "
                + (wrong.isEmpty() ? "" : wrong.get(0)));
        helper.succeed();
    }

    /** Every cycling button of the open window through {@link #walkCycle}; it answers how many presses it made. */
    private static int cycleWalk(ServerPlayer player, String name, Map<String, Integer> cycles, List<String> wrong) {
        int presses = 0;
        if (player.containerMenu instanceof MachineMenu<?> menu) {
            presses += walkCycle(name + ", redstone", "machine redstone", RedstoneMode.values().length,
                    () -> menu.machine().redstoneMode(),
                    back -> menu.clickMenuButton(player,
                            back ? MachineMenu.BUTTON_CYCLE_REDSTONE_BACK : MachineMenu.BUTTON_CYCLE_REDSTONE),
                    cycles, wrong);
            String faces = menu instanceof HatchMenu ? "hatch face" : "machine face";
            for (TransferKind kind : TransferKind.material()) {
                for (RelativeSide side : RelativeSide.values()) {
                    presses += walkCycle(name + ", " + kind + " on the " + side + " face", faces, menu.sideChoices().size(),
                            () -> menu.machine().sideConfig().get(kind, side),
                            back -> menu.clickMenuButton(player, MachineMenu.sideButton(kind, side, back)),
                            cycles, wrong);
                }
            }
        }
        if (player.containerMenu instanceof AreaMachineMenu<?> menu && menu.hasModeButton()) {
            presses += walkCycle(name + ", mode", "area mode", menu.modeChoices(), () -> menu.mode(),
                    back -> menu.clickMenuButton(player, menu.modePress(back)), cycles, wrong);
        }
        if (player.containerMenu instanceof TeslaArrayMenu menu) {
            presses += walkCycle(name + ", seed mode", "seed mode", TeslaArrayBlockEntity.SeedMode.values().length,
                    () -> menu.machine().seedMode(),
                    back -> menu.clickMenuButton(player,
                            back ? TeslaArrayMenu.BUTTON_SEED_MODE_BACK : TeslaArrayMenu.BUTTON_SEED_MODE),
                    cycles, wrong);
        }
        if (player.containerMenu instanceof LogicPadMenu menu) {
            for (TransferKind kind : TransferKind.all()) {
                menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal());
                for (PadAction action : PadAction.values()) {
                    presses += walkCycle(name + ", " + action + " on the " + kind + " tab", "pad redstone",
                            RedstoneMode.values().length,
                            () -> menu.face().link(menu.activeChannel(), kind).redstoneMode(action),
                            back -> menu.clickMenuButton(player, LogicPadMenu.redstonePress(action, back)),
                            cycles, wrong);
                }
                for (PadAction action : List.of(PadAction.OUT, PadAction.PUSH)) {
                    presses += walkCycle(name + ", " + action + "'s spread on the " + kind + " tab", "pad spread", Distribution.values().length,
                            () -> menu.face().link(menu.activeChannel(), kind).distribution(action),
                            back -> menu.clickMenuButton(player, LogicPadMenu.spreadPress(action, back)),
                            cycles, wrong);
                }
            }
        }
        return presses;
    }

    /**
     * One cycling button with {@code choices} choices: {@code press} with false is a left click,
     * with true a right click, and answers whether the window took it. A button counts under
     * {@code group} once a left click was taken.
     */
    private static <V> int walkCycle(String what, String group, int choices, java.util.function.Supplier<V> read,
                                     java.util.function.Predicate<Boolean> press, Map<String, Integer> cycles,
                                     List<String> wrong) {
        V start = read.get();
        if (!press.test(false)) {
            boolean right = press.test(true);
            V after = read.get();
            if (right || !after.equals(start)) {
                wrong.add(what + ": a left click is refused, a right click is " + (right ? "taken" : "refused too")
                        + ", and " + after + " stands where " + start + " stood");
            }
            return 2;
        }
        cycles.merge(group, 1, Integer::sum);
        // on[n] is what stands after n left clicks.
        List<V> on = new ArrayList<>();
        on.add(start);
        on.add(read.get());
        for (int click = 2; click <= choices; click++) {
            press.test(false);
            on.add(read.get());
        }
        int presses = choices;
        if (new HashSet<>(on.subList(1, choices + 1)).size() != choices || !on.get(choices).equals(start)) {
            wrong.add(what + ": " + choices + " left clicks went " + on + ", not once through " + choices
                    + " choices and back to " + start);
        } else {
            for (int click = 1; click <= choices; click++) {
                boolean taken = press.test(true);
                presses++;
                V now = read.get();
                V expected = on.get(choices - click);
                if (!taken || !now.equals(expected)) {
                    wrong.add(what + ": right click " + click + " " + (taken ? "gave " + now : "was refused at " + now)
                            + ", and one back from " + on.get(choices - click + 1) + " is " + expected
                            + " (left clicks go " + on + ")");
                    break;
                }
            }
        }
        // Back where it stood for the next button, whatever went wrong.
        for (int guard = 0; guard < choices && !read.get().equals(start); guard++) {
            press.test(false);
            presses++;
        }
        return presses;
    }

    /**
     * A stepper is there only while a press moves its number. The screen draws an arrow, a minus or
     * a plus only where the menu says a step that way changes something
     * ({@code MultiblockControllerMenu.canStep}, {@code LogicPadMenu.canNudge}),
     * so what the menu says is held here against what
     * the press does: every size stepper of every controller's window and every number of the pad
     * window on every tab, at its lowest, at its highest and a step from each. A stepper the menu
     * calls dead whose press moves the number is red, and so is a live one whose press does
     * nothing. That the screen asks the menu is client code no gametest loads.
     */
    @GameTest(template = EMPTY)
    public static void aStepperIsThereOnlyWhileAPressMovesItsNumber(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        List<String> wrong = new ArrayList<>();
        List<String> windows = new ArrayList<>();
        Map<String, Integer> seen = new java.util.TreeMap<>();
        int presses = everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> stepperWalk(player, name, seen, wrong));

        ActualGenerators.LOGGER.info("[stepper] {} presses in {} windows: {}", presses, windows.size(), seen);
        for (String line : wrong) {
            ActualGenerators.LOGGER.info("[stepper] {}", line);
        }
        helper.assertTrue(seen.getOrDefault("size live", 0) >= 16 && seen.getOrDefault("size dead", 0) >= 16,
                "the walk found the controllers' size steppers, live and at an end: " + seen);
        helper.assertTrue(seen.getOrDefault("pad live", 0) >= 20 && seen.getOrDefault("pad dead", 0) >= 20,
                "the walk found the pad window's numbers, live and at an end: " + seen);
        int areas = 4 * WorkArea.NUMBERS * 2;
        helper.assertTrue(seen.getOrDefault("area live", 0) == 3 * areas && seen.getOrDefault("area dead", 0) == areas,
                "the walk found the six numbers of four areas, dead once at each end and live from there on: " + seen);
        helper.assertValueEqual(seen.getOrDefault("pad not on this tab", 0), 2 * (2 + 4),
                "steppers of a number its tab has none of (In's Keep and Out's on energy, all but Out's on redstone, each way)");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " steppers are drawn dead or hidden alive, every one in the log as"
                + " [stepper]; the first: " + (wrong.isEmpty() ? "" : wrong.get(0)));
        helper.succeed();
    }

    /** What a resize would do, as the popover is told it: spots in the way, whether the size differs, blocks down and up. */
    private static final int[][] RESIZE_PLANS = {{0, 0, 0, 0}, {0, 1, 0, 0}, {0, 1, 1, 0}, {0, 1, 0, 1}, {0, 1, 99_999, 99_999},
            {1, 1, 0, 0}, {99_999, 1, 12, 12}};

    /**
     * The words the windows' own controls carry, which the screens used to place themselves: a
     * controller's size steppers (the letter and the number, at both ends of every slider, each
     * inside its stepper and clear of the arrows), the resize popover (the question with the
     * controller's own names for its smallest and largest size, every plan it can be told and
     * both buttons, each inside the panel) and the popover a
     * machine's area is set in, at the largest area a config allows. Every line is
     * the menu's, measured in every shipped language.
     */
    @GameTest(template = EMPTY)
    public static void theSizeRowAndThePopoversFitTheirWords(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        Map<String, String> failures = new java.util.LinkedHashMap<>();
        List<String> windows = new ArrayList<>();
        Map<String, Integer> seen = new java.util.TreeMap<>();
        int[] measured = {0};
        everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> {
            if (player.containerMenu instanceof MultiblockControllerMenu<?> menu) {
                seen.merge("controllers", 1, Integer::sum);
                for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                    List<Component> sizes = new ArrayList<>();
                    for (int end : new int[] {31, -31}) {
                        for (Extent extent : menu.sliders()) {
                            for (int press = 0; press < 8; press++) {
                                menu.clickMenuButton(player, MultiblockControllerMenu.previewButton(extent, end));
                            }
                        }
                        sizes.add(menu.targetLabel());
                        for (Extent extent : menu.sliders()) {
                            MachineLayout.Box stepper = menu.stepperBox(extent);
                            PadWindowTests.LineCheck check = new PadWindowTests.LineCheck(language.getKey(), language.getValue(),
                                    List.of(stepper), failures, measured);
                            for (PadWindowText.Line line : menu.stepperLines(extent)) {
                                check.fitsAsWritten(name + ", " + line.box().name() + " at " + menu.previewSize(extent), line);
                                if (!MachineLayout.stepWords(stepper).holds(line.box())) {
                                    failures.putIfAbsent(name + " arrows", name + ": " + line.box() + " reaches into the arrows of "
                                            + stepper);
                                }
                            }
                            if (!PadWindowTests.inside(stepper, MachineLayout.MULTIBLOCK_ROW)) {
                                failures.putIfAbsent(name + " row", name + ": " + stepper + " leaves the size row");
                            }
                            seen.merge("steppers", 1, Integer::sum);
                        }
                    }
                    PadWindowTests.LineCheck popover = new PadWindowTests.LineCheck(language.getKey(), language.getValue(),
                            List.of(menu.rebuildPanel()), failures, measured);
                    for (Component standing : sizes) {
                        for (Component target : sizes) {
                            for (int[] plan : RESIZE_PLANS) {
                                for (PadWindowText.Line line : MultiblockControllerMenu.popoverLines(standing, target, plan[0],
                                        plan[1] != 0, plan[2], plan[3])) {
                                    popover.fitsAsWritten(name + ", " + line.box().name(), line);
                                    seen.merge("popover lines", 1, Integer::sum);
                                }
                            }
                        }
                    }
                }
            }
            if (player.containerMenu instanceof AreaMachineMenu<?> window) {
                seen.merge("area popovers", 1, Integer::sum);
                for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                    areaPopover(name, window.areaPanel(), language, failures, measured);
                }
            }
            return 0;
        });
        ActualGenerators.LOGGER.info("[control text] {} lines measured in {} windows: {}", measured[0], windows.size(), seen);
        if (!failures.isEmpty()) {
            helper.fail(PadWindowTests.LineCheck.report("the words on the windows' controls", failures));
        }
        helper.assertTrue(seen.getOrDefault("controllers", 0) >= 5 && seen.getOrDefault("steppers", 0) >= 16,
                "the walk found the controllers and their steppers: " + seen);
        helper.assertValueEqual(seen.getOrDefault("area popovers", 0), 4, "windows with an area to set walked");
        helper.succeed();
    }

    /**
     * The words a window places that are neither a readout nor a line of the pad windows, which
     * the screens used to put at an x of their own: every machine window's name and "Inventory",
     * the percentage on the ramp bar, the side panel's tabs, faces and toggles with their letters (every cell inside the panel, no two
     * meeting, every letter inside its own cell), the redstone hatch's name, mode names and
     * the level it gives off (a name and a level never meeting on a row), the Tesla Array's
     * weather figure over the config's whole range, the Flux Coupler's rate up to no cap at
     * all, and the three windows made of the game's buttons (the config card's question, the
     * Linking Tool's overlay switches, the calculator's goal): every word whole on its button, the dialog on the
     * smallest screen the game has. Every line is the menu's, measured in every shipped
     * language; that a screen draws nothing else is {@code checkPadWindowTextIsFitted}.
     */
    @GameTest(template = EMPTY)
    public static void everyWordAWindowPlacesIsALineInItsBox(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        Map<String, String> failures = new java.util.LinkedHashMap<>();
        List<String> windows = new ArrayList<>();
        Map<String, Integer> seen = new java.util.TreeMap<>();
        int[] measured = {0};
        // The game's own word; its other languages are the game's, and the drawer cuts a longer one.
        Component inventory = Component.literal("Inventory");
        everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> {
            Component title = entity instanceof MenuProvider provider ? provider.getDisplayName()
                    : entity.getBlockState().getBlock().getName();
            for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                if (player.containerMenu instanceof MachineMenu<?> menu) {
                    machineWords(name, menu, title, inventory, language, failures, measured, seen);
                }
                if (player.containerMenu instanceof RedstoneHatchMenu) {
                    seen.merge("redstone hatches", 1, Integer::sum);
                    words(language, failures, measured, RedstoneHatchMenu.TITLE)
                            .fitsSqueezed(name + " title", RedstoneHatchMenu.titleLine(title));
                    for (HatchSignal mode : HatchSignal.values()) {
                        MachineLayout.Box place = RedstoneHatchMenu.row(mode.ordinal());
                        PadWindowTests.LineCheck row = words(language, failures, measured, place);
                        PadWindowText.Line modeName = RedstoneHatchMenu.modeName(place, mode);
                        row.fitsAsWritten(name + ", the name of " + mode, modeName);
                        for (int level = 0; level <= 15; level++) {
                            PadWindowText.Line gives = RedstoneHatchMenu.levelLine(place, level);
                            row.fitsAsWritten(name + ", the level of " + mode, gives);
                            if (modeName.box().overlaps(gives.box())) {
                                failures.putIfAbsent(name + " row " + mode, name + ": " + modeName.box() + " and " + gives.box()
                                        + " meet on the row of " + mode);
                            }
                        }
                    }
                }
            }
            return 0;
        });

        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            PadWindowTests.LineCheck weather = words(language, failures, measured, TeslaArrayMenu.WEATHER_LABEL);
            for (int permille : new int[] {0, 500, 1000, 1500, 2000, 12_500, 20_000, 999_900, 1_000_000}) {
                weather.fitsAsWritten("the array's weather at " + permille, TeslaArrayMenu.weatherLine(permille));
            }
            PadWindowTests.LineCheck coupler = new PadWindowTests.LineCheck(language.getKey(), language.getValue(),
                    FluxCouplerMenu.textBoxes(), failures, measured);
            coupler.fitsAsWritten("the coupler's title", WindowText.title(ModItems.FLUX_COUPLER.toStack().getHoverName()));
            coupler.fitsAsWritten("the coupler's inventory", WindowText.inventory(inventory));
            for (int rate : new int[] {0, 1, 999, 1000, 9_999, 10_000, 12_345, 99_999, 100_000, 123_456, 999_949, 999_950,
                    1_000_000, 1_234_567, 12_345_678, 99_999_999, 123_456_789, 999_949_999, 999_950_000, Integer.MAX_VALUE}) {
                coupler.fitsAsWritten("the coupler's rate at " + rate, FluxCouplerMenu.rateLine(rate));
            }
            for (var gear : ModItems.gear()) {
                gearLines(gear.toStack(), language, failures, measured);
            }

            everyDialog((name, dialog, keys, more) -> {
                PadWindowTests.LineCheck lines = new PadWindowTests.LineCheck(language.getKey(), language.getValue(),
                        dialog.chrome(keys, more), failures, measured);
                lines.fitsAsWritten(name + "'s title", dialog.titleLine());
                for (DialogText.Key key : keys) {
                    key.words().forEach(line -> lines.fitsAsWritten(name + "'s key " + key.box().name(), line));
                }
            });
        }
        everyDialog((name, dialog, keys, more) -> {
            apart(name, dialog.chrome(keys, more), failures);
            for (MachineLayout.Box box : dialog.chrome(keys, more)) {
                if (!box.fitsInWindow(dialog.width() - 5, dialog.height() - 5)) {
                    failures.putIfAbsent(name + " " + box.name(), name + ": " + box + " lies over the edge of a window of "
                            + dialog.width() + " by " + dialog.height());
                }
            }
            // The smallest screen the game gives a window is 320 by 240.
            if (dialog.width() > 320 || dialog.height() > 240) {
                failures.putIfAbsent(name, name + " is larger than the smallest screen: " + dialog.width() + " by " + dialog.height());
            }
        });
        // What the overlap test walks holds the boxes measured here.
        if (!FluxCouplerMenu.chrome().containsAll(FluxCouplerMenu.textBoxes())) {
            failures.putIfAbsent("coupler chrome", "the coupler's chrome lacks a box it writes in: " + FluxCouplerMenu.textBoxes());
        }
        for (var gear : ModItems.gear()) {
            Gear kind = (Gear) gear.get();
            if (!GearMenu.chrome(kind).containsAll(GearMenu.textBoxes(kind))) {
                failures.putIfAbsent("gear chrome", gear.getId() + ": the chrome lacks a box it writes in: " + GearMenu.textBoxes(kind));
            }
        }

        ActualGenerators.LOGGER.info("[window words] {} lines measured in {} windows: {}", measured[0], windows.size(), seen);
        if (!failures.isEmpty()) {
            helper.fail(PadWindowTests.LineCheck.report("the words the windows place", failures));
        }
        helper.assertTrue(seen.getOrDefault("machine windows", 0) >= 50 && seen.getOrDefault("side panels", 0) >= 40
                        && seen.getOrDefault("ramp bars", 0) >= 8,
                "the walk found the machine windows, their side panels and their ramp bars: " + seen);
        helper.assertTrue(seen.getOrDefault("redstone hatches", 0) >= 1, "the walk found a redstone hatch's window: " + seen);
        helper.succeed();
    }

    private static PadWindowTests.LineCheck words(Map.Entry<String, Map<String, String>> language, Map<String, String> failures,
                                                  int[] measured, MachineLayout.Box box) {
        return new PadWindowTests.LineCheck(language.getKey(), language.getValue(), List.of(box), failures, measured);
    }

    private interface DialogWalk {
        void on(String name, DialogText.Dialog dialog, List<DialogText.Key> keys, MachineLayout.Box... more);
    }

    /** The small windows with nothing behind them on the server, the switches all off and all on. */
    private static void everyDialog(DialogWalk walk) {
        walk.on("the card's question", DialogText.APPLY, DialogText.applyKeys());
        for (boolean on : new boolean[] {false, true}) {
            walk.on("the overlay's switches, " + (on ? "on" : "off"), DialogText.OVERLAY, DialogText.overlayKeys(index -> on));
        }
        for (String unit : DialogText.RATE_UNITS) {
            walk.on("the calculator's goal in " + unit, DialogText.rate(unit), DialogText.rateKeys(), DialogText.RATE_FIELD);
        }
    }

    /** No two of the boxes share a pixel. */
    private static void apart(String what, List<MachineLayout.Box> boxes, Map<String, String> failures) {
        for (int first = 0; first < boxes.size(); first++) {
            for (int second = first + 1; second < boxes.size(); second++) {
                if (boxes.get(first).overlaps(boxes.get(second))) {
                    failures.putIfAbsent(what + " overlap", what + ": " + boxes.get(first) + " and " + boxes.get(second)
                            + " share a place");
                }
            }
        }
    }

    /**
     * The popover an area is set in: every word and every number inside it, no two controls in one
     * place, and no number under the arrows that move it.
     */
    private static void areaPopover(String name, MachineLayout.Box panel, Map.Entry<String, Map<String, String>> language,
                                    Map<String, String> failures, int[] measured) {
        List<MachineLayout.Box> cells = new ArrayList<>(List.of(AreaMachineMenu.AREA_EYE_BUTTON));
        for (int index = 0; index < WorkArea.NUMBERS; index++) {
            cells.add(AreaMachineMenu.stepperBox(index));
        }
        List<MachineLayout.Box> steppers = List.copyOf(cells.subList(1, cells.size()));
        PadWindowTests.LineCheck check = words(language, failures, measured, panel);
        for (PadWindowText.Line line : AreaMachineMenu.areaLines(new WorkArea(64, 64, 64, -64, -64, -64), 64)) {
            check.fitsAsWritten(name + ", " + line.box().name(), line);
            if (steppers.stream().noneMatch(stepper -> PadWindowTests.inside(line.box(), stepper))) {
                cells.add(line.box());
            }
            for (int index = 0; index < WorkArea.NUMBERS; index++) {
                for (boolean up : new boolean[] {true, false}) {
                    MachineLayout.Box stepper = AreaMachineMenu.stepperBox(index);
                    MachineLayout.Box words = MachineLayout.stepWords(stepper);
                    if (line.box().overlaps(MachineLayout.stepHalf(stepper, up)) && !words.holds(line.box())) {
                        failures.putIfAbsent(name + " arrows", name + ": " + line.box() + " lies under an arrow of " + stepper);
                    }
                }
            }
        }
        for (MachineLayout.Box cell : cells) {
            if (!PadWindowTests.inside(cell, panel)) {
                failures.putIfAbsent(name + " popover", name + ": " + cell + " leaves " + panel);
            }
        }
        apart(name + "'s area", cells, failures);
    }

    /** A machine window's own words: its name, "Inventory", the ramp bar's figure, the side panel's letters. */
    private static void machineWords(String name, MachineMenu<?> menu, Component title, Component inventory,
                                     Map.Entry<String, Map<String, String>> language, Map<String, String> failures,
                                     int[] measured, Map<String, Integer> seen) {
        seen.merge("machine windows", 1, Integer::sum);
        words(language, failures, measured, WindowText.TITLE).fitsSqueezed(name + " title", WindowText.title(title));
        words(language, failures, measured, WindowText.INVENTORY)
                .fitsAsWritten(name + " inventory", WindowText.inventory(inventory));
        if (menu.hasRamp()) {
            seen.merge("ramp bars", 1, Integer::sum);
            PadWindowTests.LineCheck bar = words(language, failures, measured, menu.rampFill());
            bar.fitsAsWritten(name + " ramp", menu.rampLine());
            for (int percent : new int[] {0, 50, 100}) {
                bar.fitsAsWritten(name + " ramp at " + percent, WindowText.barPercent(menu.rampFill(), percent));
            }
        }
        if (!menu.hasSideConfig()) {
            return;
        }
        seen.merge("side panels", 1, Integer::sum);
        MachineLayout.Box panel = menu.sidePanel();
        List<MachineLayout.Box> cells = new ArrayList<>();
        List<TransferKind> kinds = menu.sideKinds();
        for (int index = 0; index < kinds.size(); index++) {
            MachineLayout.Box tab = WindowText.kindTab(panel, index);
            cells.add(tab);
        }
        for (RelativeSide side : RelativeSide.values()) {
            MachineLayout.Box face = WindowText.face(panel, side);
            cells.add(face);
            if (!face.grow(-2).holds(WindowText.facePicture(panel, side))) {
                failures.putIfAbsent(name + " picture " + side, name + ": the block's picture hides the colour of the face " + side);
            }
            for (boolean blocked : new boolean[] {true, false}) {
                words(language, failures, measured, face).fitsAsWritten(name + ", the face " + side,
                        WindowText.faceLetter(panel, side, blocked));
            }
        }
        for (boolean push : new boolean[] {false, true}) {
            MachineLayout.Box auto = WindowText.auto(panel, push);
            cells.add(auto);
            for (boolean on : new boolean[] {true, false}) {
                words(language, failures, measured, auto).fitsAsWritten(name + ", " + auto.name(),
                        WindowText.autoWord(panel, push, on));
            }
        }
        for (MachineLayout.Box cell : cells) {
            if (!PadWindowTests.inside(cell, panel)) {
                failures.putIfAbsent(name + " panel", name + ": " + cell + " leaves " + panel);
            }
        }
        apart(name + "'s side panel", cells, failures);
    }

    /** Every stepper of the open window, both ways, at both ends and a step from each; it answers its presses. */
    private static int stepperWalk(ServerPlayer player, String name, Map<String, Integer> seen, List<String> wrong) {
        int presses = 0;
        if (player.containerMenu instanceof MultiblockControllerMenu<?> menu) {
            for (Extent extent : menu.sliders()) {
                int step = menu.sizeStep(extent);
                java.util.function.IntSupplier read = () -> menu.previewSize(extent);
                java.util.function.IntConsumer far = by -> {
                    for (int press = 0; press < 8; press++) {
                        menu.clickMenuButton(player, MultiblockControllerMenu.previewButton(extent, by));
                    }
                };
                for (int end : new int[] {-31, 31}) {
                    far.accept(end);
                    for (int round = 0; round < 2; round++) {
                        for (boolean up : new boolean[] {end > 0, end < 0}) {
                            presses += stepper(name + ", " + extent + " " + (up ? "up" : "down") + " from " + read.getAsInt(),
                                    "size", menu.canStep(extent, up), read,
                                    () -> menu.clickMenuButton(player, MultiblockControllerMenu.previewButton(extent, up ? step : -step)),
                                    seen, wrong);
                        }
                    }
                }
                far.accept(-31);
            }
        }
        if (player.containerMenu instanceof AreaMachineMenu<?> menu) {
            for (int number = 0; number < WorkArea.NUMBERS; number++) {
                int index = number;
                java.util.function.IntSupplier read = () -> menu.areaNumber(index);
                for (boolean end : new boolean[] {false, true}) {
                    while (menu.clickMenuButton(player, AreaMachineMenu.areaButton(index, end, true))) {
                        presses++;
                    }
                    for (int round = 0; round < 2; round++) {
                        for (boolean up : new boolean[] {end, !end}) {
                            presses += stepper(name + ", area number " + index + " " + (up ? "up" : "down") + " from "
                                            + read.getAsInt(), "area", menu.canStep(index, up), read,
                                    () -> menu.clickMenuButton(player, AreaMachineMenu.areaButton(index, up, false)), seen, wrong);
                        }
                    }
                }
            }
        }
        if (player.containerMenu instanceof LogicPadMenu menu) {
            for (TransferKind kind : TransferKind.all()) {
                menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + kind.ordinal());
                for (int number = 0; number < LogicPadMenu.FIELD_COUNT; number++) {
                    int field = number;
                    java.util.function.IntSupplier read = () -> menu.fieldValueOf(field);
                    if (!LogicPadMenu.fieldApplies(field, kind)) {
                        for (boolean up : new boolean[] {false, true}) {
                            seen.merge("pad not on this tab", 1, Integer::sum);
                            if (menu.canNudge(field, up)) {
                                wrong.add(name + ", " + kind + " tab, number " + field + ": the tab has no such number and its "
                                        + (up ? "plus" : "minus") + " is said to do something");
                            }
                        }
                        continue;
                    }
                    for (long end : new long[] {Long.MIN_VALUE / 2, Long.MAX_VALUE / 2}) {
                        menu.setNumber(field, end);
                        for (int round = 0; round < 2; round++) {
                            for (boolean up : new boolean[] {end > 0, end < 0}) {
                                presses += stepper(name + ", " + kind + " tab, number " + field + " " + (up ? "up" : "down")
                                                + " from " + read.getAsInt(), "pad", menu.canNudge(field, up), read,
                                        () -> menu.clickMenuButton(player, LogicPadMenu.nudgeButton(field, 0, up)), seen, wrong);
                            }
                        }
                    }
                }
            }
        }
        return presses;
    }

    /** One stepper one way: what the menu says of it against what its press does to the number. */
    private static int stepper(String what, String group, boolean said, java.util.function.IntSupplier read, Runnable press,
                               Map<String, Integer> seen, List<String> wrong) {
        int before = read.getAsInt();
        press.run();
        int after = read.getAsInt();
        seen.merge(group + (said ? " live" : " dead"), 1, Integer::sum);
        if (said != (before != after)) {
            wrong.add(what + ": " + (said ? "drawn, and its press left " + before + " standing"
                    : "not drawn, and its press made " + after));
        }
        return 1;
    }

    /** A button's edge and one pixel of its colour stay clear all round its picture. */
    private static final int PICTURE_MARGIN = 2;
    /** A picture has at least this much ink: fewer pixels are a dot. */
    private static final int PICTURE_INK = 5;
    /** Up to this size a picture is a sign, a plus or an arrowhead, and a pixel beside the middle is seen. */
    private static final int SMALL_PICTURE = 9;

    /**
     * Every square button of every window wears a picture of what it is set to: a bare square in
     * its color says nothing about what a press does, and the side panel and the Flux Coupler's
     * window once had nothing else. Every machine window's redstone, side and mode button, a
     * controller's eye, the Tesla Array's two and the Flux Coupler's switch: the menu names a
     * picture for it, the picture stands inside the button with two pixels to spare and is more
     * than a dot, no two buttons of one window wear the same, and a button that cycles wears
     * another for every setting. And every square box a menu class names a button is one the walk
     * saw, so a new one is red until it wears a picture. That the screen draws the picture the
     * menu names is client code and not seen here.
     */
    @GameTest(template = EMPTY)
    public static void everySquareButtonWearsAPictureOfWhatItIsSetTo(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        List<String> wrong = new ArrayList<>();
        List<String> windows = new ArrayList<>();
        Map<String, Integer> seen = new java.util.TreeMap<>();
        int presses = everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> pictureWalk(player, name, seen, wrong) + standingPictureWalk(helper, player, entity, name, seen, wrong));

        // The coupler's window belongs to an item and its switch stands where a machine's redstone button does.
        if (pictureFits("flux_coupler", FluxCouplerMenu.TOGGLE_BUTTON, FluxCouplerMenu.icon(FluxCouplerMenu.TOGGLE_BUTTON),
                wrong)) {
            seen.merge("the coupler's switch", 1, Integer::sum);
        }
        // On a pad's row in the overview, a box made for its row and no field.
        if (pictureFits("network_overview", NetworkOverviewMenu.openButton(0), NetworkOverviewMenu.openIcon(), wrong)) {
            seen.merge("the overview's open button", 1, Integer::sum);
        }
        // The signs beside a pad's numbers.
        for (TransferKind kind : TransferKind.values()) {
            for (int field = 0; field < LogicPadMenu.FIELD_COUNT; field++) {
                PadCards.Stepper number = PadCards.of(kind).number(field);
                if (number != null && pictureFits("logic_pad, " + kind, number.minus(), Icons.MINUS, wrong)
                        && pictureFits("logic_pad, " + kind, number.plus(), Icons.PLUS, wrong)) {
                    seen.merge("a pad's steppers", 1, Integer::sum);
                }
            }
        }
        // The switch in the window of a Config Card's box: one picture for on, one for off.
        for (boolean also : new boolean[]{false, true}) {
            if (pictureFits("pad_area", PadAreaMenu.ALSO_BUTTON, PadAreaMenu.alsoIcon(also), wrong)) {
                seen.merge(PadAreaMenu.ALSO_BUTTON.name(), 1, Integer::sum);
            }
        }
        if (PadAreaMenu.alsoIcon(false) == PadAreaMenu.alsoIcon(true)) {
            wrong.add("pad_area wears one picture for on and off");
        }
        // What a Config Card takes along to the next machine, each part its own picture.
        for (CardPart part : CardPart.values()) {
            if (pictureFits("machine_card", MachineCardMenu.part(part.ordinal()), MachineCardMenu.icon(part), wrong)) {
                seen.merge("the parts on a card", 1, Integer::sum);
            }
        }
        if (java.util.Arrays.stream(CardPart.values()).map(MachineCardMenu::icon).distinct().count() != CardPart.values().length) {
            wrong.add("machine_card wears one picture for two parts");
        }
        // The buttons of a tool's window, and the pictures of one window are no two alike.
        for (var gear : ModItems.gear()) {
            String name = gear.getId().getPath();
            Map<MachineLayout.Box, Icons.Icon> worn = new java.util.LinkedHashMap<>();
            if (gear.get() instanceof TuningDrillItem) {
                for (TuningDrillItem.Mode mode : TuningDrillItem.Mode.values()) {
                    worn.put(GearMenu.modeButton(mode), GearMenu.icon(mode));
                }
            }
            if (gear.get() instanceof ArcCutterItem) {
                for (ArcCutterItem.Cut cut : ArcCutterItem.Cut.values()) {
                    worn.put(GearMenu.cutButton(cut), GearMenu.icon(cut));
                }
            }
            Gear kind = (Gear) gear.get();
            for (int place = 0; place < kind.modules().size(); place++) {
                worn.put(GearMenu.moduleButton(kind, place), GearMenu.icon(kind.modules().get(place)));
            }
            if (kind.modules().contains(GearModule.SERVO)) {
                worn.put(GearMenu.stepButton(), GearMenu.stepIcon());
                worn.put(GearMenu.viewButton(), GearMenu.viewIcon());
            }
            worn.forEach((box, icon) -> {
                if (pictureFits(name, box, icon, wrong)) {
                    seen.merge("the gear's buttons", 1, Integer::sum);
                }
            });
            if (worn.values().stream().distinct().count() != worn.size()) {
                wrong.add(name + ": two of its buttons wear the same picture: " + worn);
            }
        }

        Set<Class<?>> holders = new java.util.LinkedHashSet<>();
        holders.add(MachineLayout.class);
        for (Class<?> menu : MenuClasses.all()) {
            for (Class<?> in = menu; AbstractContainerMenu.class.isAssignableFrom(in); in = in.getSuperclass()) {
                holders.add(in);
            }
        }
        for (Class<?> holder : holders) {
            for (java.lang.reflect.Field field : holder.getDeclaredFields()) {
                if (!java.lang.reflect.Modifier.isStatic(field.getModifiers()) || field.getType() != MachineLayout.Box.class) {
                    continue;
                }
                MachineLayout.Box box;
                try {
                    field.setAccessible(true);
                    box = (MachineLayout.Box) field.get(null);
                } catch (ReflectiveOperationException | RuntimeException failed) {
                    throw new GameTestAssertException("cannot read " + holder.getSimpleName() + "." + field.getName()
                            + ": " + failed);
                }
                if (box != null && isSquareButton(box) && !seen.containsKey(box.name()) && !seen.containsKey(STANDING + box.name())) {
                    wrong.add(holder.getSimpleName() + "." + field.getName() + " is a square button (" + box.name()
                            + ") the walk saw in no window, so nothing says it wears a picture");
                }
            }
        }

        ActualGenerators.LOGGER.info("[picture] {} presses in {} windows, buttons seen: {}", presses, windows.size(), seen);
        for (String line : wrong) {
            ActualGenerators.LOGGER.info("[picture] {}", line);
        }
        helper.assertTrue(seen.getOrDefault("redstone button", 0) > 5, "the walk found the machines' redstone buttons: " + seen);
        helper.assertTrue(seen.getOrDefault("side config button", 0) > 5, "the walk found the side buttons: " + seen);
        helper.assertValueEqual(seen.getOrDefault("mode button", 0), 4,
                "mode buttons the walk found (the Crystal Charger's, the Block Shifter's, the Pump's and the Arc Pylon's)");
        helper.assertTrue(seen.getOrDefault("preview button", 0) >= 5, "the walk found the controllers' eyes: " + seen);
        helper.assertTrue(seen.getOrDefault(STANDING + "preview button", 0) >= 5, "the walk found the eyes of standing structures: " + seen);
        helper.assertTrue(seen.getOrDefault("a pad's steppers", 0) > 5, "the walk found the pad's steppers: " + seen);
        helper.assertValueEqual(seen.getOrDefault("seed button", 0), 1, "seed buttons the walk found");
        helper.assertValueEqual(seen.getOrDefault("seed mode button", 0), 1, "seed mode buttons the walk found");
        helper.assertValueEqual(seen.getOrDefault("the coupler's switch", 0), 1, "coupler switches the walk found");
        helper.assertValueEqual(seen.getOrDefault("the gear's buttons", 0), TuningDrillItem.Mode.values().length + ArcCutterItem.Cut.values().length
                        + ModItems.gear().stream().mapToInt(gear -> ((Gear) gear.get()).modules().size()).sum() + 2,
                "buttons in the windows of the tools and the suit, the Servo's two others with them");
        // A gametest's message goes into a book, which takes 1,024 characters: the list is in the log.
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " buttons are wrong, every one in the log as [picture]; the first: "
                + (wrong.isEmpty() ? "" : wrong.get(0)));
        helper.succeed();
    }

    /** Every line the window of a tool or a piece of the suit writes: with every crystal and without, at every setting. */
    private static void gearLines(ItemStack stack, Map.Entry<String, Map<String, String>> language, Map<String, String> failures, int[] measured) {
        Gear gear = (Gear) stack.getItem();
        PadWindowTests.LineCheck words = new PadWindowTests.LineCheck(language.getKey(), language.getValue(), GearMenu.textBoxes(gear), failures, measured);
        words.fitsSqueezed("the title of " + stack, WindowText.title(stack.getHoverName()));
        fillModules(stack, gear, 0);
        for (SuitLook look : SuitLook.values()) {
            if (gear instanceof ArcSuitItem) {
                look.on(stack);
                saidFits(words, stack, -1, stack.getItem() + " as " + look.id());
            }
        }
        List<Block> kinds = List.of(Blocks.STONE, Blocks.DEEPSLATE_REDSTONE_ORE, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.CHISELED_RED_SANDSTONE);
        for (int grade = -1; grade < (gear.takesCrystal() ? ModItems.fluxCrystals().size() : 0); grade++) {
            if (grade >= 0) {
                GearPower.slots(stack).setStackInSlot(GearPower.SLOT_CRYSTAL, ModItems.fluxCrystals().get(grade).toStack());
            }
            if (gear instanceof ArcCutterItem) {
                for (ArcCutterItem.Cut cut : ArcCutterItem.Cut.values()) {
                    ArcCutterItem.setCut(stack, cut);
                    saidFits(words, stack, -1, stack.getItem() + " at grade " + grade + ", set to " + cut.id());
                }
            }
            for (TuningDrillItem.Mode mode : TuningDrillItem.Mode.values()) {
                if (gear instanceof TuningDrillItem) {
                    TuningDrillItem.setMode(stack, mode);
                }
                for (boolean tuned : new boolean[] {false, true}) {
                    if (tuned) {
                        stack.set(ModDataComponents.TUNING.get(), new Tuning(kinds.stream()
                                .map(kind -> new Tuning.Kind(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(kind), 1_000)).toList()));
                    } else {
                        stack.remove(ModDataComponents.TUNING.get());
                    }
                    // A piece without a crystal of its own is fed by the one in the chestplate: by each of them, and by none.
                    for (int feeding = -1; feeding < (gear.takesCrystal() ? 0 : ModItems.fluxCrystals().size()); feeding++) {
                        saidFits(words, stack, feeding, stack.getItem() + " at grade " + grade + ", fed by " + feeding + ", set to " + mode.id());
                    }
                }
            }
            if (grade >= 0) {
                // Full it says other things than with an empty crystal.
                GearPower.slots(stack).setStackInSlot(GearPower.SLOT_CRYSTAL, GearRigs.full(grade));
                saidFits(words, stack, -1, stack.getItem() + " with a full crystal of grade " + grade);
            }
            if (gear.host().isTool()) {
                // Each of its modules in each of its slots: at work, switched off, and beside Silk Touch; a slot the crystal does not open too.
                for (int first = 0; first < gear.modules().size(); first++) {
                    fillModules(stack, gear, first);
                    saidFits(words, stack, -1, stack.getItem() + " at grade " + grade + " with " + gear.modules().get(first) + " first");
                    gear.modules().forEach(module -> GearModules.flip(stack, module));
                    saidFits(words, stack, -1, stack.getItem() + " at grade " + grade + ", all of its modules off");
                    gear.modules().forEach(module -> GearModules.flip(stack, module));
                    stack.enchant(net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer().registryAccess()
                            .holderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
                    saidFits(words, stack, -1, stack.getItem() + " at grade " + grade + " with Silk Touch");
                    stack.remove(net.minecraft.core.component.DataComponents.ENCHANTMENTS);
                }
                for (int slot = 1; slot < GearPower.SLOT_COUNT; slot++) {
                    GearPower.slots(stack).setStackInSlot(slot, ItemStack.EMPTY);
                }
                saidFits(words, stack, -1, stack.getItem() + " at grade " + grade + " with no module");
            }
        }
    }

    /** Puts its modules into its slots whatever the crystal opens: the suit's each into its own, a tool's one after the other. */
    private static void fillModules(ItemStack stack, Gear gear, int first) {
        for (int slot = 0; slot < GearModules.slots(gear); slot++) {
            GearModule module = gear.modules().get((first + slot) % gear.modules().size());
            GearPower.slots(stack).setStackInSlot(1 + slot, ModItems.gearModule(module).toStack());
        }
    }

    private static void saidFits(PadWindowTests.LineCheck words, ItemStack stack, int feeding, String where) {
        // An hour is more than anybody lets the Undying Module rest.
        for (int undyingRests : new int[] {0, 60, 3_600}) {
            for (GearMenu.Said said : GearMenu.said(stack, feeding, undyingRests)) {
                words.fitsAsWritten(where + ": " + said.line().box().name(), said.line());
            }
        }
    }

    /**
     * The side panel names the block at every face, whichever way the machine looks, so that a
     * player sees what each side is set against. Every window with a side panel, the machine turned
     * all four ways between a different block on each side: each face answers with the block that
     * stands there, and with nothing where air or water does. That the screen draws the answer is
     * client code and not seen here.
     */
    @GameTest(template = EMPTY)
    public static void everySidePanelKnowsTheBlockAtEachFace(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        Map<Direction, Block> round = Map.of(Direction.NORTH, Blocks.GOLD_BLOCK, Direction.SOUTH, Blocks.BARREL,
                Direction.EAST, Blocks.FURNACE, Direction.WEST, Blocks.GLASS, Direction.UP, Blocks.CHEST);
        List<String> wrong = new ArrayList<>();
        List<String> panels = new ArrayList<>();
        everyWindow(helper, player, new ArrayList<>(), entity -> round.forEach((towards, block) ->
                helper.setBlock(WINDOW_SPOT.relative(towards), block)), (entity, name) -> {
            if (!(player.containerMenu instanceof MachineMenu<?> menu) || !menu.hasSideConfig()) {
                return 0;
            }
            panels.add(name);
            for (Direction looks : Direction.Plane.HORIZONTAL) {
                if (entity.getBlockState().hasProperty(MachineBlock.FACING)) {
                    helper.setBlock(WINDOW_SPOT, entity.getBlockState().setValue(MachineBlock.FACING, looks));
                }
                round.forEach((towards, block) -> helper.setBlock(WINDOW_SPOT.relative(towards), block));
                Direction front = ((MachineBlockEntity) entity).facing();
                for (RelativeSide side : RelativeSide.values()) {
                    Direction towards = side.toDirection(front);
                    ItemStack said = menu.neighbour(side);
                    net.minecraft.world.item.Item there = helper.getBlockState(WINDOW_SPOT.relative(towards)).getBlock().asItem();
                    if (!said.is(there) && !(said.isEmpty() && there == Items.AIR)) {
                        wrong.add(name + " looking " + front + ": its " + side + " face says " + said + " where " + there + " stands");
                    }
                }
                helper.setBlock(WINDOW_SPOT.above(), Blocks.AIR);
                helper.setBlock(WINDOW_SPOT.north(), Blocks.WATER);
                for (Direction bare : List.of(Direction.UP, Direction.NORTH)) {
                    ItemStack said = menu.neighbour(RelativeSide.fromDirection(front, bare));
                    if (!said.isEmpty()) {
                        wrong.add(name + " looking " + front + ": it says " + said + " where no block stands");
                    }
                }
            }
            return 0;
        });
        round.keySet().forEach(towards -> helper.setBlock(WINDOW_SPOT.relative(towards), Blocks.AIR));
        for (String line : wrong) {
            ActualGenerators.LOGGER.info("[neighbour] {}", line);
        }
        helper.assertTrue(panels.size() > 20, "the walk found the windows with a side panel: " + panels);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " faces name the wrong block, every one in the log as [neighbour]; the first: "
                + (wrong.isEmpty() ? "" : wrong.get(0)));
        helper.succeed();
    }

    private static boolean isSquareButton(MachineLayout.Box box) {
        return box.name().endsWith(" button") && box.width() == box.height();
    }

    private static final String STANDING = "standing: ";

    /**
     * The same window once its structure stands: the eye is in the popover of its Resize tab then,
     * over whatever the machine shows, and was a bare square there. The menu gave its picture only
     * while it listed the row, and the popover is in no list.
     */
    private static int standingPictureWalk(GameTestHelper helper, ServerPlayer player, BlockEntity entity, String name, Map<String, Integer> seen,
                                           List<String> wrong) {
        if (!(entity instanceof MultiblockControllerBlockEntity machine) || !(player.containerMenu instanceof MultiblockControllerMenu<?> menu)) {
            return 0;
        }
        var registries = helper.getLevel().registryAccess();
        var before = machine.saveCustomOnly(registries);
        var standing = before.copy();
        BlockPos at = machine.getBlockPos();
        standing.put("Structure", new MultiblockControllerBlockEntity.Structure(at.offset(-2, 0, -2), at.offset(2, 4, 2), List.of(), List.of()).save());
        machine.loadCustomOnly(standing, registries);
        if (!menu.formed()) {
            throw new GameTestAssertException("the rig: " + name + " does not stand");
        }
        Set<MachineLayout.Box> buttons = new java.util.LinkedHashSet<>(List.of(MachineLayout.PREVIEW_BUTTON));
        menu.extraChrome().stream().filter(MachineFrameworkTests::isSquareButton).forEach(buttons::add);
        for (MachineLayout.Box box : buttons) {
            seen.merge(STANDING + box.name(), 1, Integer::sum);
            pictureFits(name + ", standing", box, menu.icon(box), wrong);
        }
        machine.loadCustomOnly(before, registries);
        return 0;
    }

    /** Every square button of the open machine window, and its cycling ones through every setting. */
    private static int pictureWalk(ServerPlayer player, String name, Map<String, Integer> seen, List<String> wrong) {
        if (!(player.containerMenu instanceof MachineMenu<?> menu)) {
            return 0;
        }
        // The buttons the window has, by what the menu says of itself.
        Set<MachineLayout.Box> buttons = new java.util.LinkedHashSet<>();
        if (menu.hasRedstoneButton()) {
            buttons.add(menu.redstoneButton());
        }
        if (menu.hasSideConfig()) {
            buttons.add(menu.configButton());
        }
        if (menu.hasModeButton()) {
            buttons.add(menu.modeButton());
        }
        menu.turns().stream().map(Turn::box).filter(MachineFrameworkTests::isSquareButton).forEach(buttons::add);
        if (menu instanceof MultiblockControllerMenu<?> controller && controller.showsPreviewRow()) {
            buttons.add(MachineLayout.PREVIEW_BUTTON);
        }
        for (MachineLayout.Box box : menu.extraChrome()) {
            if (isSquareButton(box)) {
                buttons.add(box);
            }
        }
        if (menu instanceof AreaMachineMenu<?>) {
            // Stands in the popover its tab opens.
            buttons.add(AreaMachineMenu.AREA_EYE_BUTTON);
        }
        if (menu instanceof TeslaArrayMenu) {
            // Listed only on a standing array, which this walk does not build; their pictures are asked all the same.
            buttons.add(TeslaArrayMenu.SEED_BUTTON);
            buttons.add(TeslaArrayMenu.SEED_MODE_BUTTON);
        }
        Map<String, String> worn = new HashMap<>();
        for (MachineLayout.Box box : buttons) {
            seen.merge(box.name(), 1, Integer::sum);
            Icons.Icon icon = menu.icon(box);
            if (pictureFits(name, box, icon, wrong)) {
                String other = worn.put(icon.drawn(), box.name());
                if (other != null) {
                    wrong.add(name + ": its " + box.name() + " and its " + other + " wear the same picture, " + icon.name());
                }
            }
        }
        int presses = 0;
        if (menu.hasRedstoneButton()) {
            presses += pictureCycle(name, menu.redstoneButton(), RedstoneMode.values().length, menu,
                    () -> menu.clickMenuButton(player, MachineMenu.BUTTON_CYCLE_REDSTONE), wrong);
        }
        if (menu.hasModeButton()) {
            presses += pictureCycle(name, menu.modeButton(), menu.modeChoices(), menu,
                    () -> menu.clickMenuButton(player, menu.modePress(false)), wrong);
        }
        if (menu instanceof BlockShifterMenu shifter) {
            presses += pictureCycle(name, shifter.fluidsButton(), 2, menu, () -> menu.clickMenuButton(player, BlockShifterMenu.BUTTON_FLUIDS), wrong);
        }
        if (menu instanceof TeslaArrayMenu) {
            presses += pictureCycle(name, TeslaArrayMenu.SEED_MODE_BUTTON, TeslaArrayBlockEntity.SeedMode.values().length, menu,
                    () -> menu.clickMenuButton(player, TeslaArrayMenu.BUTTON_SEED_MODE), wrong);
        }
        return presses;
    }

    /** Whether a button has a picture, and whether it is one: inside the button, more than a dot, its rows one width. */
    private static boolean pictureFits(String name, MachineLayout.Box box, Icons.Icon icon, List<String> wrong) {
        if (icon == null) {
            wrong.add(name + ": its " + box.name() + " wears no picture");
            return false;
        }
        for (String row : icon.rows()) {
            if (row.length() != icon.width()) {
                wrong.add(name + ": the picture on its " + box.name() + " (" + icon.name() + ") has rows of "
                        + row.length() + " and of " + icon.width() + " pixels, so it does not stand in the middle");
                break;
            }
        }
        if (!box.grow(-PICTURE_MARGIN).holds(icon.in(box))) {
            wrong.add(name + ": the picture on its " + box.name() + " (" + icon.name() + ") is " + icon.width() + " by "
                    + icon.height() + ", more than a button of " + box.width() + " by " + box.height() + " holds with "
                    + PICTURE_MARGIN + " pixels to spare");
        }
        if (icon.ink() < PICTURE_INK) {
            wrong.add(name + ": the picture on its " + box.name() + " (" + icon.name() + ") is " + icon.ink()
                    + " pixels of ink, a dot");
        }
        String off = offCentre(box, icon);
        if (off != null) {
            wrong.add(name + ": " + off);
        }
        return true;
    }

    /**
     * Whether the ink of a picture stands in the middle of its key, by its pixels and not by its
     * frame: what is free on the left is what is free on the right, over what is under. A small
     * sign has the odd pixel its key leaves and no more; a large picture may lean by a pixel and a
     * half, as an arrowhead does that would look wrong in the very middle. Null where it does.
     */
    static @org.jetbrains.annotations.Nullable String offCentre(MachineLayout.Box key, Icons.Icon icon) {
        MachineLayout.Box at = icon.in(key);
        int left = Integer.MAX_VALUE;
        int top = Integer.MAX_VALUE;
        int right = Integer.MAX_VALUE;
        int bottom = Integer.MAX_VALUE;
        for (int row = 0; row < icon.height(); row++) {
            for (int column = 0; column < icon.rows()[row].length(); column++) {
                if (icon.rows()[row].charAt(column) != '.') {
                    left = Math.min(left, at.x() + column - key.x());
                    top = Math.min(top, at.y() + row - key.y());
                    right = Math.min(right, key.x() + key.width() - at.x() - column - 1);
                    bottom = Math.min(bottom, key.y() + key.height() - at.y() - row - 1);
                }
            }
        }
        int lean = Math.max(icon.width(), icon.height()) <= SMALL_PICTURE ? 1 : 3;
        return Math.abs(left - right) <= lean && Math.abs(top - bottom) <= lean ? null
                : "the picture on its " + key.name() + " (" + icon.name() + ") stands off the middle: " + left + " free on the left and "
                        + right + " on the right, " + top + " over it and " + bottom + " under";
    }

    /** A cycling button pressed once for every setting it has: it wears a picture for each and no two are the same. */
    private static int pictureCycle(String name, MachineLayout.Box box, int settings, MachineMenu<?> menu, Runnable press,
                                    List<String> wrong) {
        Set<String> pictures = new java.util.LinkedHashSet<>();
        for (int at = 0; at < settings; at++) {
            Icons.Icon icon = menu.icon(box);
            if (icon == null) {
                // Said once already by the walk over the buttons.
                return at;
            }
            pictures.add(icon.name());
            press.run();
        }
        Set<String> drawn = new HashSet<>();
        for (int at = 0; at < settings; at++) {
            drawn.add(menu.icon(box).drawn());
            press.run();
        }
        if (drawn.size() != settings) {
            wrong.add(name + ": its " + box.name() + " has " + settings + " settings and wears " + drawn.size()
                    + " pictures for them: " + pictures);
        }
        return settings * 2;
    }

    static final BlockPos WINDOW_SPOT = new BlockPos(1, 1, 1);

    /** What a walk does in one open window; it answers how many clicks it made. */
    interface WindowWalk {
        int in(BlockEntity entity, String name);
    }

    /**
     * Every window a block of ours opens, and a pad's, each opened the way a player opens it and
     * handed to {@code walk}; {@code before} gets the block entity before its window opens.
     */
    static int everyWindow(GameTestHelper helper, ServerPlayer player, List<String> windows,
                                   java.util.function.Consumer<BlockEntity> before, WindowWalk walk) {
        BlockPos spot = WINDOW_SPOT;
        int clicks = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(spot, state);
            BlockEntity entity = helper.getBlockEntity(spot);
            BlockPos store = entry.get() instanceof StoreAddOnBlock ? spot.east() : null;
            if (store != null) {
                // An add-on has a window in a store that stands, and in no other place.
                StoreRigs.ofItselfAndThatAddOn(helper, store, spot);
            }
            if (entity != null) {
                before.accept(entity);
            }
            // A block that opens nothing would be walked with the window of the one before it.
            player.closeContainer();
            // With an empty hand: what the walk before this one left in it (a bucket, an upgrade) goes first at some blocks.
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            LogicPadTests.rightClick(helper, player, spot, false);
            String name = entry.getId().getPath();
            if (player.containerMenu == player.inventoryMenu && state.getMenuProvider(helper.getLevel(), helper.absolutePos(spot)) != null) {
                throw new GameTestAssertException("the rig: a click on " + name + " does not open its window");
            }
            if (player.containerMenu != player.inventoryMenu && entity != null) {
                windows.add(name);
                clicks += walk.in(entity, name);
            }
            helper.setBlock(spot, Blocks.AIR);
            if (store != null) {
                helper.setBlock(store, Blocks.AIR);
            }
        }

        // A pad's window: a pad on a barrel, opened from above, the way a player opens it.
        BlockPos padAt = spot.above();
        helper.setBlock(padAt, Blocks.AIR);
        helper.setBlock(spot, Blocks.BARREL);
        LogicPadTests.placePad(helper, player, spot, Direction.UP);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        LogicPadTests.rightClick(helper, player, padAt, false);
        helper.assertTrue(player.containerMenu instanceof LogicPadMenu,
                "a click on the pad opened its window, not " + player.containerMenu.getClass().getSimpleName());
        windows.add("logic_pad pad");
        clicks += walk.in(helper.getBlockEntity(padAt), "logic_pad pad");
        helper.setBlock(padAt, Blocks.AIR);
        helper.setBlock(spot, Blocks.AIR);
        return clicks;
    }

    /**
     * What nobody sees stays where it is when a player double-clicks for more of the same: the Filters of a pad's other
     * channels, which lie under the one on show, and the upgrades fitted in a machine, whose panel the server
     * does not know to be open. The game asks every slot of a window, a hidden one too: three Filters gathered so were three
     * channels that let everything through (found by reading, 2026-12-30). With Shift the client sends every slot by itself, and
     * the server refuses what it knows to be hidden, the Filters; the upgrades behind a shut panel are kept by the client
     * alone ({@code WindowScreen.slotClicked}), and no test sees that.
     */
    @GameTest(template = EMPTY)
    public static void aDoubleClickLeavesWhatNobodySees(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(WINDOW_SPOT.above(2))));
        List<ItemStack> things = new ArrayList<>(List.of(ModItems.FILTER.toStack(), ModItems.IRON_TIER_UPGRADE.toStack()));
        for (UpgradeType type : UpgradeType.values()) {
            things.add(ModItems.upgradeItem(type).toStack());
        }
        List<String> wrong = new ArrayList<>();
        List<String> windows = new ArrayList<>();
        int kept = everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> gatherWalk(player, name, things, wrong));
        clearFloor(helper);

        helper.assertTrue(wrong.isEmpty(), wrong.size() + " slots gave to a double click what nobody saw: "
                + String.join("; ", wrong.subList(0, Math.min(6, wrong.size()))));
        helper.assertTrue(kept >= 90, "the walk found " + kept + " slots to double-click for in " + windows.size() + " windows");
        helper.succeed();
    }

    /** Fills each such slot with what fits it and double-clicks an empty slot of the player with the same in hand; how many slots it asked. */
    private static int gatherWalk(ServerPlayer player, String name, List<ItemStack> things, List<String> wrong) {
        var menu = player.containerMenu;
        int asked = 0;
        for (ItemStack thing : things) {
            player.getInventory().clearContent();
            List<Slot> filled = menu.slots.stream().filter(slot -> slot.container != player.getInventory()
                    && (!slot.isActive() || slot instanceof MachineMenu.UpgradeSlot || slot instanceof MachineMenu.TierSlot)
                    && slot.mayPlace(thing)).toList();
            filled.forEach(slot -> slot.set(thing.copy()));
            Slot empty = menu.slots.stream().filter(slot -> slot.container == player.getInventory()).findFirst().orElse(null);
            for (Slot slot : filled) {
                if (empty == null || !slot.hasItem()) {
                    wrong.add(name + ": no " + thing + " left in slot " + slot.index);
                    continue;
                }
                asked++;
                menu.setCarried(thing.copy());
                menu.clicked(empty.index, 0, ClickType.PICKUP_ALL, player);
                if (!slot.hasItem()) {
                    wrong.add(name + ": a double click took " + thing + " out of slot " + slot.index);
                    slot.set(thing.copy());
                }
                menu.setCarried(ItemStack.EMPTY);
                if (!slot.isActive()) {
                    menu.clicked(slot.index, 0, ClickType.QUICK_MOVE, player);
                    if (!slot.hasItem()) {
                        wrong.add(name + ": Shift and a double click took " + thing + " out of slot " + slot.index);
                        slot.set(thing.copy());
                    }
                }
            }
            filled.forEach(slot -> slot.set(ItemStack.EMPTY));
        }
        player.getInventory().clearContent();
        return asked;
    }

    /**
     * Every window of ours, every slot of its block that holds more than a vanilla stack (a
     * fitted machine's, a graded hatch's), clicked the ways a player's hand clicks.
     * <ul>
     * <li>It takes by hand what it holds: three stacks left-clicked in one after the other, and
     * three shift-clicked in, are in the block up to the slot's own limit. NeoForge's slot offers
     * one stack whatever its handler holds, so a slot of 1,024 took 64 from a hand and no
     * more.</li>
     * <li>Nothing leaves it in a piece larger than a stack: after a left or a right click, a
     * click with another item in the hand, a number key, the off-hand key, Q and ctrl-Q, a
     * shift-click and a double click, no stack the player holds, carries or dropped is over its
     * item's stack size. A stack over 99 cannot be saved at all (the stack codec throws), in a
     * player or on the floor.</li>
     * <li>No click makes or loses an item.</li>
     * </ul>
     */
    @GameTest(template = EMPTY)
    public static void everySlotTakesByHandWhatItHoldsAndGivesAStackAtATime(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(WINDOW_SPOT.above(2))));
        List<String> wrong = new ArrayList<>();
        List<String> windows = new ArrayList<>();
        List<String> deep = new ArrayList<>();
        int clicks = everyWindow(helper, player, windows, entity -> {
            if (entity instanceof MachineBlockEntity machine) {
                EnergyBalanceTests.fit(machine, true);
            }
        }, (entity, name) -> {
            int made = handWalk(helper, player, name, deep, wrong);
            if (entity instanceof MachineBlockEntity machine) {
                EnergyBalanceTests.fit(machine, false);
            }
            return made;
        });
        clearFloor(helper);

        ActualGenerators.LOGGER.info("[hand] {} clicks on {} slots past a stack in {} windows: {}", clicks, deep.size(),
                windows.size(), String.join(", ", deep));
        for (String line : wrong) {
            ActualGenerators.LOGGER.info("[hand] {}", line);
        }
        helper.assertTrue(deep.stream().anyMatch(slot -> slot.startsWith("corrosion_cell "))
                        && deep.stream().anyMatch(slot -> slot.startsWith("netherite_item_input_hatch "))
                        && deep.stream().anyMatch(slot -> slot.startsWith("netherite_item_output_hatch ")),
                "the walk found a fitted machine's slot and a graded hatch's, each way, past a stack: " + deep);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + clicks + " clicks on " + deep.size()
                + " slots past a stack went wrong, every one in the log as [hand]; the first: "
                + (wrong.isEmpty() ? "" : wrong.get(0)));
        helper.succeed();
    }

    /** One way a hand clicks a slot: what it carries and what hotbar slot 1 holds, 0 nothing, 1 another item, 2 the same. */
    private record HandClick(String what, ClickType type, int button, int carried, int hotbar) {
    }

    private static final List<HandClick> HAND_CLICKS = List.of(
            new HandClick("a left click", ClickType.PICKUP, 0, 0, 0),
            new HandClick("a right click", ClickType.PICKUP, 1, 0, 0),
            new HandClick("a left click with another item in the hand", ClickType.PICKUP, 0, 1, 0),
            new HandClick("a right click with another item in the hand", ClickType.PICKUP, 1, 1, 0),
            new HandClick("a left click with one of the same in the hand", ClickType.PICKUP, 0, 2, 0),
            new HandClick("key 1 with that hotbar slot empty", ClickType.SWAP, 0, 0, 0),
            new HandClick("key 1 with another item in that hotbar slot", ClickType.SWAP, 0, 0, 1),
            new HandClick("key 1 with the same item in that hotbar slot", ClickType.SWAP, 0, 0, 2),
            new HandClick("the off-hand key", ClickType.SWAP, 40, 0, 0),
            new HandClick("Q", ClickType.THROW, 0, 0, 0),
            new HandClick("ctrl and Q", ClickType.THROW, 1, 0, 0),
            new HandClick("a shift-click", ClickType.QUICK_MOVE, 0, 0, 0),
            new HandClick("a double click with one in the hand", ClickType.PICKUP_ALL, 0, 2, 0));

    /** Every slot of the open window that holds more than a stack: filled by hand, then emptied every way a hand can. */
    private static int handWalk(GameTestHelper helper, ServerPlayer player, String name, List<String> deep, List<String> wrong) {
        AbstractContainerMenu window = player.containerMenu;
        // What the block was fitted with (its upgrades and tier) stays where it is: a slot's size follows it.
        Set<Slot> fitted = new HashSet<>();
        // And is not what the walk fills a slot with: a double click would gather it and the count would be off.
        Set<net.minecraft.world.item.Item> fittedWith = new HashSet<>();
        for (Slot slot : window.slots) {
            if (slot.container != player.getInventory() && slot.hasItem()) {
                fitted.add(slot);
                fittedWith.add(slot.getItem().getItem());
            }
        }
        int clicks = 0;
        for (int index = 0; index < window.slots.size(); index++) {
            Slot slot = window.getSlot(index);
            if (slot.container == player.getInventory() || !slot.isActive() || fitted.contains(slot)) {
                continue;
            }
            ItemStack kind = somethingFor(slot, fittedWith);
            int stack = kind.getMaxStackSize();
            // What the slot holds of this item: a plain handler's slot says 99 and takes the item's stack.
            int limit = slot.mayPlace(kind) ? Math.min(slot.getMaxStackSize(), slot.getMaxStackSize(kind)) : slot.getMaxStackSize();
            if (limit <= stack) {
                continue;
            }
            deep.add(name + " " + index);
            String where = name + " slot " + index + " (" + kind.getHoverName().getString() + ", holds " + limit + ")";
            int three = 3 * stack;
            int most = Math.min(limit, three);

            if (slot.mayPlace(kind.copyWithCount(1))) {
                // In, a stack on the cursor and a left click, three times.
                clearHands(helper, player, window, fitted);
                int back = 0;
                for (int click = 0; click < 3; click++) {
                    window.setCarried(kind.copyWithCount(stack));
                    window.clicked(index, 0, ClickType.PICKUP, player);
                    clicks++;
                    back += window.getCarried().getCount();
                    window.setCarried(ItemStack.EMPTY);
                }
                int in = slot.getItem().getCount();
                if (in != most || in + back != three) {
                    wrong.add(where + ": three stacks left-clicked in, " + in + " in the slot and " + back
                            + " left in the hand; the slot takes " + most);
                }

                // In, three stacks in the inventory and a shift-click on each.
                clearHands(helper, player, window, fitted);
                int from = firstPlayerSlot(window, player);
                for (int click = 0; click < 3; click++) {
                    window.getSlot(from + click).set(kind.copyWithCount(stack));
                }
                for (int click = 0; click < 3; click++) {
                    window.clicked(from + click, 0, ClickType.QUICK_MOVE, player);
                    clicks++;
                }
                int inBlock = heldByTheBlock(window, player, fitted, kind);
                int kept = heldByThePlayer(helper, player, window, kind);
                if (inBlock < most || inBlock + kept != three) {
                    wrong.add(where + ": three stacks shift-clicked in, " + inBlock + " in the block and " + kept
                            + " kept; the slot alone takes " + most);
                }
            }

            // Out, every way a hand has.
            ItemStack other = somethingElseFor(slot, kind, fittedWith);
            for (HandClick click : HAND_CLICKS) {
                clearHands(helper, player, window, fitted);
                slot.set(kind.copyWithCount(most));
                window.setCarried(click.carried() == 0 ? ItemStack.EMPTY : (click.carried() == 1 ? other : kind).copyWithCount(1));
                if (click.hotbar() != 0) {
                    player.getInventory().setItem(0, (click.hotbar() == 1 ? other : kind).copyWithCount(1));
                }
                int kinds = most + (click.carried() == 2 ? 1 : 0) + (click.hotbar() == 2 ? 1 : 0);
                int others = (click.carried() == 1 ? 1 : 0) + (click.hotbar() == 1 ? 1 : 0);
                int clicked = click.type() == ClickType.PICKUP_ALL ? firstPlayerSlot(window, player) : index;
                window.clicked(clicked, click.button(), click.type(), player);
                clicks++;
                String what = where + ", " + click.what() + " on " + most;
                String piece = largestPiece(helper, player, window);
                if (piece != null) {
                    wrong.add(what + ": " + piece);
                }
                int kindsNow = heldByTheBlock(window, player, fitted, kind) + heldByThePlayer(helper, player, window, kind);
                int othersNow = heldByTheBlock(window, player, fitted, other) + heldByThePlayer(helper, player, window, other);
                if (kindsNow != kinds || othersNow != others) {
                    wrong.add(what + ": " + kinds + " before the click and " + kindsNow + " after, and of the other item "
                            + others + " before and " + othersNow + " after");
                }
            }
            clearHands(helper, player, window, fitted);
        }
        clearHands(helper, player, window, fitted);
        player.closeContainer();
        return clicks;
    }

    /**
     * A drag that ends over one slot is a click to the game, and one it makes past the window's own answer to clicks: with another
     * item on the cursor it swapped the two, a thousand in one piece. Every deep slot of every window, dragged over while it
     * is empty and filled by a pipe before the button comes up. Mutation: {@code BlockSlot.mayPlace} asks the handler alone.
     */
    @GameTest(template = EMPTY)
    public static void aDragOverOneSlotTakesNoMoreThanAStack(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(WINDOW_SPOT.above(2))));
        List<String> wrong = new ArrayList<>();
        List<String> deep = new ArrayList<>();
        everyWindow(helper, player, new ArrayList<>(), entity -> {
            if (entity instanceof MachineBlockEntity machine) {
                EnergyBalanceTests.fit(machine, true);
            }
        }, (entity, name) -> {
            int dragged = dragWalk(helper, player, name, deep, wrong);
            if (entity instanceof MachineBlockEntity machine) {
                EnergyBalanceTests.fit(machine, false);
            }
            return dragged;
        });
        clearFloor(helper);
        helper.assertTrue(deep.stream().anyMatch(slot -> slot.startsWith("iron_item_input_hatch "))
                && deep.stream().anyMatch(slot -> slot.startsWith("netherite_item_input_hatch ")), "the rig: slots past a stack that were dragged over: " + deep);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " drags over one slot of " + deep.size() + " went wrong: " + wrong.subList(0, Math.min(3, wrong.size())));
        helper.succeed();
    }

    private static int dragWalk(GameTestHelper helper, ServerPlayer player, String name, List<String> deep, List<String> wrong) {
        AbstractContainerMenu window = player.containerMenu;
        Set<Slot> fitted = new HashSet<>();
        Set<net.minecraft.world.item.Item> fittedWith = new HashSet<>();
        for (Slot slot : window.slots) {
            if (slot.container != player.getInventory() && slot.hasItem()) {
                fitted.add(slot);
                fittedWith.add(slot.getItem().getItem());
            }
        }
        int drags = 0;
        for (int index = 0; index < window.slots.size(); index++) {
            Slot slot = window.getSlot(index);
            if (slot.container == player.getInventory() || !slot.isActive() || fitted.contains(slot)) {
                continue;
            }
            ItemStack kind = somethingFor(slot, fittedWith);
            ItemStack other = somethingElseFor(slot, kind, fittedWith);
            int most = Math.min(slot.getMaxStackSize(kind), 3 * kind.getMaxStackSize());
            if (most <= kind.getMaxStackSize() || !slot.mayPlace(kind) || !slot.mayPlace(other)) {
                continue;
            }
            deep.add(name + " " + index);
            for (int button : new int[]{0, 1}) {
                clearHands(helper, player, window, fitted);
                window.setCarried(other.copyWithCount(2));
                window.clicked(AbstractContainerMenu.SLOT_CLICKED_OUTSIDE, AbstractContainerMenu.getQuickcraftMask(0, button), ClickType.QUICK_CRAFT, player);
                window.clicked(index, AbstractContainerMenu.getQuickcraftMask(1, button), ClickType.QUICK_CRAFT, player);
                slot.set(kind.copyWithCount(most));
                window.clicked(AbstractContainerMenu.SLOT_CLICKED_OUTSIDE, AbstractContainerMenu.getQuickcraftMask(2, button), ClickType.QUICK_CRAFT, player);
                drags++;
                String what = name + " slot " + index + ", " + most + " " + kind.getHoverName().getString() + ", " + (button == 0 ? "left" : "right") + ": ";
                String piece = largestPiece(helper, player, window);
                if (piece != null) {
                    wrong.add(what + piece);
                }
                int kinds = heldByTheBlock(window, player, fitted, kind) + heldByThePlayer(helper, player, window, kind);
                int others = heldByTheBlock(window, player, fitted, other) + heldByThePlayer(helper, player, window, other);
                if (kinds != most || others != 2) {
                    wrong.add(what + kinds + " of them after it, and " + others + " of the two of the other item");
                }
            }
        }
        clearHands(helper, player, window, fitted);
        player.closeContainer();
        return drags;
    }

    /** A second stackable item the slot takes, or cobblestone where it takes no other. */
    private static ItemStack somethingElseFor(Slot slot, ItemStack kind, Set<net.minecraft.world.item.Item> not) {
        for (var entry : ModItems.ITEMS.getEntries()) {
            ItemStack one = new ItemStack(entry.get());
            if (one.getMaxStackSize() > 1 && !ItemStack.isSameItem(one, kind) && !not.contains(one.getItem()) && slot.mayPlace(one)) {
                return one;
            }
        }
        return new ItemStack(kind.is(Items.COBBLESTONE) ? Items.COBBLED_DEEPSLATE : Items.COBBLESTONE);
    }

    private static void clearFloor(GameTestHelper helper) {
        Plot.all(helper, ItemEntity.class).forEach(net.minecraft.world.entity.Entity::discard);
    }

    /** Nothing in the block's slots but what it was fitted with, nothing in the player's inventory, on the cursor or on the floor. */
    private static void clearHands(GameTestHelper helper, ServerPlayer player, AbstractContainerMenu window, Set<Slot> fitted) {
        for (Slot slot : window.slots) {
            if (slot.container != player.getInventory() && !fitted.contains(slot)) {
                slot.set(ItemStack.EMPTY);
            }
        }
        emptyInventory(player);
        window.setCarried(ItemStack.EMPTY);
        clearFloor(helper);
    }

    private static int heldByTheBlock(AbstractContainerMenu window, ServerPlayer player, Set<Slot> fitted, ItemStack kind) {
        int count = 0;
        for (Slot slot : window.slots) {
            if (slot.container != player.getInventory() && !fitted.contains(slot)
                    && ItemStack.isSameItemSameComponents(slot.getItem(), kind)) {
                count += slot.getItem().getCount();
            }
        }
        return count;
    }

    /** In the inventory, armour and off hand included, on the cursor and dropped. */
    private static int heldByThePlayer(GameTestHelper helper, ServerPlayer player, AbstractContainerMenu window, ItemStack kind) {
        int count = ItemStack.isSameItemSameComponents(window.getCarried(), kind) ? window.getCarried().getCount() : 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack held = player.getInventory().getItem(slot);
            if (ItemStack.isSameItemSameComponents(held, kind)) {
                count += held.getCount();
            }
        }
        for (ItemEntity dropped : Plot.all(helper, ItemEntity.class)) {
            if (ItemStack.isSameItemSameComponents(dropped.getItem(), kind)) {
                count += dropped.getItem().getCount();
            }
        }
        return count;
    }

    /** The first stack past its item's stack size that the player holds, carries or dropped, or null. */
    private static String largestPiece(GameTestHelper helper, ServerPlayer player, AbstractContainerMenu window) {
        ItemStack carried = window.getCarried();
        if (carried.getCount() > carried.getMaxStackSize()) {
            return carried.getCount() + " in one piece on the cursor";
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack held = player.getInventory().getItem(slot);
            if (held.getCount() > held.getMaxStackSize()) {
                return held.getCount() + " in one piece in inventory slot " + slot;
            }
        }
        for (ItemEntity dropped : Plot.all(helper, ItemEntity.class)) {
            if (dropped.getItem().getCount() > dropped.getItem().getMaxStackSize()) {
                return dropped.getItem().getCount() + " in one piece on the floor";
            }
        }
        return null;
    }

    /** Every slot of the block in the open window, shifted out full and in onto one; how many clicks that took. */
    private static int walkWindow(GameTestHelper helper, ServerPlayer player, BlockEntity entity,
                                  net.minecraft.world.level.chunk.LevelChunk chunk, HolderLookup.Provider registries,
                                  String name, List<String> wrong) {
        AbstractContainerMenu window = player.containerMenu;
        int clicks = 0;
        for (int index = 0; index < window.slots.size(); index++) {
            Slot slot = window.getSlot(index);
            if (slot.container == player.getInventory()) {
                continue;
            }
            ItemStack kind = somethingFor(slot);
            int most = Math.min(slot.getMaxStackSize(), 2 * kind.getMaxStackSize());

            // Out: the block's slot full, the player's inventory with room for one more.
            if (most >= 2) {
                emptyInventory(player);
                fillInventory(player, kind);
                slot.set(kind.copyWithCount(most));
                clicks++;
                shiftClick(window, player, index, entity, chunk, registries, kind,
                        name + " slot " + index + " out (" + kind.getHoverName().getString() + ")", wrong);
                slot.set(ItemStack.EMPTY);
            }

            // In: one in the block's slot, a few of the same in the inventory.
            emptyInventory(player);
            slot.set(kind.copyWithCount(1));
            int from = firstPlayerSlot(window, player);
            window.getSlot(from).set(kind.copyWithCount(Math.min(4, kind.getMaxStackSize())));
            boolean refuses = !slot.mayPlace(kind.copyWithCount(1));
            clicks++;
            shiftClick(window, player, from, entity, chunk, registries, kind,
                    name + " slot " + index + " in (" + kind.getHoverName().getString() + ")", wrong);
            if (refuses && slot.getItem().getCount() > 1) {
                wrong.add(name + " slot " + index + " refuses " + kind.getHoverName().getString()
                        + " and a shift-click from the inventory put " + (slot.getItem().getCount() - 1) + " in it");
            }
            for (Slot other : window.slots) {
                if (other.container != player.getInventory()) {
                    other.set(ItemStack.EMPTY);
                }
            }
        }
        emptyInventory(player);
        window.setCarried(ItemStack.EMPTY);
        player.closeContainer();
        return clicks;
    }

    /** A stackable item the slot takes, or cobblestone where it takes none (then its refusal is what is checked). */
    static ItemStack somethingFor(Slot slot) {
        return somethingFor(slot, Set.of());
    }

    /** The same, and none of {@code not}. */
    private static ItemStack somethingFor(Slot slot, Set<net.minecraft.world.item.Item> not) {
        // An upgrade or a tier is for its own slot: a shift-click takes it there and nowhere
        // else, so it says nothing about a slot that takes anything (the crusher's input).
        boolean itsOwn = slot instanceof MachineMenu.UpgradeSlot || slot instanceof MachineMenu.TierSlot;
        for (var entry : ModItems.ITEMS.getEntries()) {
            ItemStack one = new ItemStack(entry.get());
            if (!itsOwn && (one.getItem() instanceof dev.symo.actualgenerators.item.UpgradeItem
                    || one.getItem() instanceof dev.symo.actualgenerators.item.TierUpgradeItem)) {
                continue;
            }
            if (one.getMaxStackSize() > 1 && !not.contains(one.getItem()) && slot.mayPlace(one)) {
                return one;
            }
        }
        for (net.minecraft.world.item.Item item : List.of(Items.RAW_IRON, Items.IRON_INGOT, Items.COAL, Items.QUARTZ,
                Items.GLOWSTONE, Items.END_CRYSTAL)) {
            ItemStack one = new ItemStack(item);
            if (slot.mayPlace(one)) {
                return one;
            }
        }
        return new ItemStack(Items.COBBLESTONE);
    }

    /** One shift-click on {@code index}, then the three checks of {@link #everyWindowTellsItsBlockWhatAShiftClickMoved}. */
    private static void shiftClick(AbstractContainerMenu window, ServerPlayer player, int index,
                                   BlockEntity entity, net.minecraft.world.level.chunk.LevelChunk chunk,
                                   HolderLookup.Provider registries, ItemStack kind, String what, List<String> wrong) {
        CompoundTag before = entity.saveWithoutMetadata(registries);
        int had = countIn(window, kind);
        chunk.setUnsaved(false);
        window.clicked(index, 0, ClickType.QUICK_MOVE, player);
        boolean told = chunk.isUnsaved();
        CompoundTag after = entity.saveWithoutMetadata(registries);
        if (!after.equals(before) && !told) {
            wrong.add(what + ": the block's contents changed and it was not told; the chunk would not save them");
        }
        int has = countIn(window, kind);
        if (has != had) {
            wrong.add(what + ": " + had + " before the click, " + has + " after");
        }
        chunk.setUnsaved(true);
    }

    private static int countIn(AbstractContainerMenu window, ItemStack kind) {
        int count = ItemStack.isSameItemSameComponents(window.getCarried(), kind) ? window.getCarried().getCount() : 0;
        for (Slot slot : window.slots) {
            if (ItemStack.isSameItemSameComponents(slot.getItem(), kind)) {
                count += slot.getItem().getCount();
            }
        }
        return count;
    }

    private static int firstPlayerSlot(AbstractContainerMenu window, ServerPlayer player) {
        for (int index = 0; index < window.slots.size(); index++) {
            if (window.getSlot(index).container == player.getInventory()
                    && window.getSlot(index).getContainerSlot() < player.getInventory().items.size()) {
                return index;
            }
        }
        throw new GameTestAssertException("the window has no slot of the player's inventory");
    }

    private static void emptyInventory(ServerPlayer player) {
        player.getInventory().clearContent();
    }

    /** Every slot of the inventory full of something else, but one holding one short of a stack of {@code kind}. */
    private static void fillInventory(ServerPlayer player, ItemStack kind) {
        var items = player.getInventory().items;
        for (int slot = 0; slot < items.size(); slot++) {
            items.set(slot, new ItemStack(Items.STRUCTURE_VOID, 64));
        }
        items.set(0, kind.copyWithCount(kind.getMaxStackSize() - 1));
    }

    static String camel(String path) {
        StringBuilder out = new StringBuilder();
        boolean up = false;
        for (char c : path.toCharArray()) {
            if (c == '_') {
                up = true;
                continue;
            }
            out.append(up ? Character.toUpperCase(c) : c);
            up = false;
        }
        return out.toString();
    }
}
