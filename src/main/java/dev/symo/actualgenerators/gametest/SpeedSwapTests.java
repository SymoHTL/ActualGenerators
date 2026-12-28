package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.CorrosionCellBlockEntity;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlockEntity;
import dev.symo.actualgenerators.generator.PhotovoreBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

/**
 * An operation's progress is a share of the operation, and a speed upgrade fitted or taken out
 * half-way changes how fast the REST goes, never how much is already done
 * ({@link MachineBlockEntity#WHOLE_OPERATION}).
 *
 * <p>Counted in ticks against a length read again each tick, the 2026-12-12 review found a
 * combustor's burn started fitted and finished bare paid about a quarter over its item, and a
 * lot run bare to the fitted length finished at once, at the bare price, when the upgrades went
 * in. Every machine that takes speed upgrades has a test here (the walker below holds that);
 * each runs bare to a fifth of an operation, fits every speed upgrade by a crouch-use, runs on,
 * and takes them out again, and after each change one tick moves the operation on by about one
 * tick's share at the new speed: no jump, no drop.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SpeedSwapTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos MACHINE = new BlockPos(2, 1, 2);
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final String SUFFIX = "KeepsItsShareThroughASpeedSwap";

    private SpeedSwapTests() {
    }

    /**
     * Every machine of ours that takes a speed upgrade has its test in this class, named
     * {@code <its id in camel case>KeepsItsShareThroughASpeedSwap}.
     */
    @GameTest(template = PLATFORM)
    public static void everyMachineThatTakesSpeedHasASpeedSwapTest(GameTestHelper helper) {
        List<String> tests = new ArrayList<>();
        for (Method method : SpeedSwapTests.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(GameTest.class)) {
                tests.add(method.getName());
            }
        }
        int found = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(entry.get() instanceof MachineBlock)) {
                continue;
            }
            helper.setBlock(MACHINE, entry.get());
            BlockEntity entity = helper.getBlockEntity(MACHINE);
            boolean takesSpeed = entity instanceof MachineBlockEntity machine && machine.acceptsUpgrade(UpgradeType.SPEED);
            helper.setBlock(MACHINE, Blocks.AIR);
            if (!takesSpeed) {
                continue;
            }
            found++;
            String name = MachineFrameworkTests.camel(entry.getId().getPath()) + SUFFIX;
            if (!tests.contains(name)) {
                throw new GameTestAssertException(entry.getId() + " takes speed upgrades and has no speed swap test: add "
                        + name + " to SpeedSwapTests");
            }
        }
        helper.assertTrue(found >= 10, "the walk found the machines that take speed: " + found);
        helper.succeed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void enchantmentCombustorKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.enchantmentCombustor(helper, MACHINE);
        swap(helper, "enchantment_combustor", rig, MachineBlockEntity::progressFraction,
                machine -> ((EnchantmentCombustorBlockEntity) machine).ticksForOperation(
                        ((EnchantmentCombustorBlockEntity) machine).baseTicksPerItem()));
    }

    @GameTest(template = PLATFORM, timeoutTicks = 1200)
    public static void corrosionCellKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.corrosionCell(helper, MACHINE);
        swap(helper, "corrosion_cell", rig, MachineBlockEntity::progressFraction,
                machine -> machine.ticksForOperation(((CorrosionCellBlockEntity) machine).baseTicksPerStage()));
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void resonanceCrusherKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.resonanceCrusher(helper, MACHINE);
        swap(helper, "resonance_crusher", rig, MachineBlockEntity::progressFraction,
                machine -> machine.ticksForOperation(((ResonanceCrusherBlockEntity) machine).baseTicksPerOperation()));
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void blockShifterKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        swap(helper, "block_shifter", WorldMachineRigs.blockShifter(helper, MACHINE), MachineBlockEntity::progressFraction,
                machine -> machine.ticksForOperation(((BlockShifterBlockEntity) machine).baseTicks()));
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void harvesterKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        swap(helper, "harvester", WorldMachineRigs.harvester(helper, MACHINE, true), MachineBlockEntity::progressFraction,
                machine -> machine.ticksForOperation(((HarvesterBlockEntity) machine).baseTicks()));
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void pumpKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        swap(helper, "pump", WorldMachineRigs.pump(helper, MACHINE, true), MachineBlockEntity::progressFraction,
                machine -> machine.ticksForOperation(((PumpBlockEntity) machine).baseTicks()));
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void arcPylonKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        swap(helper, "arc_pylon", WorldMachineRigs.arcPylon(helper, MACHINE), machine -> ((ArcPylonBlockEntity) machine).pauseDone(),
                machine -> machine.ticksForOperation(((ArcPylonBlockEntity) machine).baseTicks()));
    }

    /** The graze towards the next meal: its gauge is the window's, not the arrow. */
    @GameTest(template = PLATFORM, timeoutTicks = 1200)
    public static void photovoreKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.photovore(helper, MACHINE);
        swap(helper, "photovore", rig, machine -> ((PhotovoreBlockEntity) machine).grazeDone(),
                machine -> machine.ticksForOperation(((PhotovoreBlockEntity) machine).baseGrazeTicks()));
    }

    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void electricBlastFurnaceKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.electricBlastFurnace(helper, CORNER,
                ElectricBlastFurnaceBlockEntity.MIN_STOP, ModBlocks.COPPER_HEATING_COIL.get());
        swap(helper, "electric_blast_furnace", rig, MachineBlockEntity::progressFraction,
                machine -> ((ElectricBlastFurnaceBlockEntity) machine).duration());
    }

    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void refineryKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER,
                ChemicalRecipe.Kind.REFINING, ChemicalPlantBlockEntity.MIN_STOP);
        swap(helper, "refinery", rig, MachineBlockEntity::progressFraction,
                machine -> ((ChemicalPlantBlockEntity) machine).duration());
    }

    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void chemicalReactorKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER,
                ChemicalRecipe.Kind.REACTING, ChemicalPlantBlockEntity.MIN_STOP);
        swap(helper, "chemical_reactor", rig, MachineBlockEntity::progressFraction,
                machine -> ((ChemicalPlantBlockEntity) machine).duration());
    }

    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void growthChamberKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER,
                ChemicalRecipe.Kind.GROWING, ChemicalPlantBlockEntity.MIN_STOP);
        swap(helper, "growth_chamber", rig, MachineBlockEntity::progressFraction,
                machine -> ((ChemicalPlantBlockEntity) machine).duration());
    }

    /** Drilled down: the way there has its own test, {@code NewMachineTests.aRigDrillsDownFirstABlockASecond}. */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void drillingRigKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER,
                ChemicalRecipe.Kind.DRILLING, ChemicalPlantBlockEntity.MIN_STOP);
        swap(helper, "drilling_rig", rig, MachineBlockEntity::progressFraction,
                machine -> ((ChemicalPlantBlockEntity) machine).duration());
    }

    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void particleColliderKeepsItsShareThroughASpeedSwap(GameTestHelper helper) {
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER,
                ChemicalRecipe.Kind.COLLIDING, ChemicalPlantBlockEntity.MIN_STOP);
        swap(helper, "particle_collider", rig, MachineBlockEntity::progressFraction,
                machine -> ((ChemicalPlantBlockEntity) machine).duration());
    }

    /**
     * A combustor's burn started with every speed upgrade and finished bare is paid each share at
     * the rate it burned at: what it made lies where the share done fitted puts it between a burn
     * done all fitted and one done all bare. Counted in ticks it paid about a third of a bare burn
     * over that (the review of 2026-12-12). Three combustors side by side, started together: one
     * bare, one fitted, one fitted to half-way and bare after.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 1600)
    public static void aBurnFinishedBareAfterAFittedStartIsPaidEachShareAtItsRate(GameTestHelper helper) {
        BlockPos bareAt = new BlockPos(1, 1, 1);
        BlockPos fittedAt = new BlockPos(3, 1, 1);
        BlockPos swappedAt = new BlockPos(2, 1, 3);
        Supplier<EnchantmentCombustorBlockEntity> bare = combustorAt(helper, bareAt);
        Supplier<EnchantmentCombustorBlockEntity> fitted = combustorAt(helper, fittedAt);
        Supplier<EnchantmentCombustorBlockEntity> swapped = combustorAt(helper, swappedAt);
        double[] doneFitted = new double[1];
        helper.startSequence()
                .thenExecute(() -> {
                    loadOneBook(helper, bareAt, bare, false);
                    loadOneBook(helper, fittedAt, fitted, true);
                    loadOneBook(helper, swappedAt, swapped, true);
                })
                .thenWaitUntil(() -> helper.assertTrue(swapped.get().progressFraction() >= 0.5,
                        "the burn reaches half-way fitted"))
                .thenExecute(() -> {
                    doneFitted[0] = swapped.get().progressFraction();
                    swapped.get().upgradeInventory().extractItem(UpgradeType.SPEED.ordinal(), 64, false);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(burned(bare.get()), "the bare burn finishes");
                    helper.assertTrue(burned(fitted.get()), "the fitted burn finishes");
                    helper.assertTrue(burned(swapped.get()), "the swapped burn finishes");
                })
                .thenExecute(() -> {
                    long allBare = bare.get().energyStorage().stored();
                    long allFitted = fitted.get().energyStorage().stored();
                    long made = swapped.get().energyStorage().stored();
                    helper.assertTrue(allFitted < allBare,
                            "a fitted burn makes less of a book than a bare one: " + allFitted + " against " + allBare);
                    double owed = doneFitted[0] * allFitted + (1 - doneFitted[0]) * allBare;
                    double slack = 0.03 * allBare;
                    if (Math.abs(made - owed) > slack) {
                        throw new GameTestAssertException(String.format(Locale.ROOT,
                                "a burn done %.3f fitted and the rest bare made %d FE; each share at its own rate is %.0f"
                                        + " (all fitted %d, all bare %d)", doneFitted[0], made, owed, allFitted, allBare));
                    }
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Runs the machine bare to a fifth of an operation, fits every speed upgrade it takes, runs on
     * a further sixth, and takes them out again; after each change one tick moves the operation on
     * by about one tick's share at the new speed.
     */
    private static void swap(GameTestHelper helper, String name, EnergyBalanceTests.Rig rig,
                             ToDoubleFunction<MachineBlockEntity> done, ToIntFunction<MachineBlockEntity> ticksNow) {
        Runnable keep = () -> {
            rig.upkeep().run();
            MachineBlockEntity machine = rig.machine().get();
            machine.energyStorage().setEnergy(machine.energyStorage().capacity() / 2);
        };
        double[] before = new double[1];
        helper.startSequence()
                .thenExecute(() -> {
                    rig.surround().run();
                    rig.place().run();
                    EnergyBalanceTests.prime(rig.machine().get());
                })
                .thenWaitUntil(() -> {
                    keep.run();
                    helper.assertTrue(done.applyAsDouble(rig.machine().get()) >= 0.2, name + " reaches a fifth bare");
                })
                .thenExecute(() -> {
                    before[0] = done.applyAsDouble(rig.machine().get());
                    fitSpeed(helper, rig.machine().get());
                    keep.run();
                })
                .thenExecuteFor(1, keep)
                .thenExecute(() -> oneTickOn(name, "with the speed upgrades fitted", before[0],
                        done.applyAsDouble(rig.machine().get()), ticksNow.applyAsInt(rig.machine().get())))
                .thenWaitUntil(() -> {
                    keep.run();
                    helper.assertTrue(done.applyAsDouble(rig.machine().get()) >= before[0] + 0.15,
                            name + " runs on fitted");
                })
                .thenExecute(() -> {
                    MachineBlockEntity machine = rig.machine().get();
                    before[0] = done.applyAsDouble(machine);
                    machine.upgradeInventory().extractItem(UpgradeType.SPEED.ordinal(), 64, false);
                    keep.run();
                })
                .thenExecuteFor(1, keep)
                .thenExecute(() -> oneTickOn(name, "with the speed upgrades taken out", before[0],
                        done.applyAsDouble(rig.machine().get()), ticksNow.applyAsInt(rig.machine().get())))
                .thenSucceed();
    }

    /** One tick after a change of speed: the operation moved on, by about a tick at the new speed. */
    private static void oneTickOn(String name, String change, double before, double after, int ticksNow) {
        double tick = 1.0 / Math.max(1, ticksNow);
        if (after <= before || after - before > 2 * tick + 1e-9) {
            throw new GameTestAssertException(String.format(Locale.ROOT,
                    "%s %s went from %.4f to %.4f of its operation in one tick; a tick at its speed now is %.4f",
                    name, change, before, after, tick));
        }
    }

    /** Every speed upgrade the machine takes, put in by a crouch-use, as a player does it. */
    private static void fitSpeed(GameTestHelper helper, MachineBlockEntity machine) {
        int room = machine.maxUpgrades(UpgradeType.SPEED) - machine.upgradeInventory().count(UpgradeType.SPEED);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SPEED_UPGRADE.get(), room));
        BlockPos pos = machine.getBlockPos();
        player.getItemInHand(InteractionHand.MAIN_HAND).useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false)));
        helper.assertValueEqual(machine.upgradeInventory().count(UpgradeType.SPEED), machine.maxUpgrades(UpgradeType.SPEED),
                "speed upgrades in " + machine.getType());
    }

    private static Supplier<EnchantmentCombustorBlockEntity> combustorAt(GameTestHelper helper, BlockPos at) {
        return () -> EnergyBalanceTests.at(helper, at, EnchantmentCombustorBlockEntity.class);
    }

    /** A fresh combustor, its buffer empty, one Sharpness V book in, fitted or bare. */
    private static void loadOneBook(GameTestHelper helper, BlockPos at,
                                    Supplier<EnchantmentCombustorBlockEntity> combustor, boolean fitted) {
        EnergyBalanceTests.enchantmentCombustor(helper, at).place().run();
        EnchantmentCombustorBlockEntity machine = combustor.get();
        machine.energyStorage().setEnergy(0);
        if (fitted) {
            fitSpeed(helper, machine);
        }
        machine.inputHandler().insertItem(0, EnergyBalanceTests.book(helper, Enchantments.SHARPNESS, 5), false);
        machine.wake();
    }

    private static boolean burned(EnchantmentCombustorBlockEntity combustor) {
        return combustor.outputHandler().getStackInSlot(0).is(Items.BOOK);
    }
}
