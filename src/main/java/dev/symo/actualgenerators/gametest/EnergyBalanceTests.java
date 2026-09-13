package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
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
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrystalChargerBlockEntity;
import dev.symo.actualgenerators.storage.SurgeBankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;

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
 * <p>The assertions are only that a machine still makes or still spends power. The numbers
 * themselves are for reading: asserting on them would mean editing this file every time a balance
 * value moves, which is the opposite of the point.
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
    private static final BlockPos NEIGHBOUR = new BlockPos(3, 1, 2);
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final String FIELD = "field";
    /** The middle of the field template's floor: an array is laid out round its centre. */
    private static final BlockPos FIELD_CENTRE = new BlockPos(12, 1, 12);

    /** Ticks each reading averages over. Long enough to cover a slot pass, short enough to be free. */
    private static final int WINDOW = 40;

    /** Ticks a machine is left running before its reading starts, so nothing half-finished is counted. */
    private static final int SETTLE = 30;

    /** The crusher's own recipe, taught to it so the reading is a steady run rather than a calibration. */
    private static final String IRON_RECIPE = "actualgenerators:crushing/iron_ore";

    /** What a fully modified Apotheosis spawner reads: mobs a wave, and ticks between waves. */
    private static final int MODIFIED_SPAWN_COUNT = 16;
    private static final int MODIFIED_DELAY = 10;

    /** A pocket no plate can drink dry inside a test. */
    private static final long POCKET = 50_000_000L;

    private EnergyBalanceTests() {
    }

    // ------------------------------------------------------------------ generators

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void corrosionCellRate(GameTestHelper helper) {
        Supplier<CorrosionCellBlockEntity> cell = () -> at(helper, MACHINE, CorrosionCellBlockEntity.class);

        measure(helper, helper.startSequence(),
                "corrosion_cell", WINDOW, cell::get,
                () -> place(helper, MACHINE, ModBlocks.CORROSION_CELL.get()),
                () -> {
                    fill(cell.get().inputHandler(), Items.COPPER_BLOCK);
                    empty(cell.get().outputHandler());
                },
                rate -> "copper blocks, " + perItem(rate,
                        cell.get().maxBatch(), cell.get().ticksForOperation(cell.get().baseTicksPerStage())),
                Expect.MAKES)
                .thenSucceed();
    }

    @GameTest(template = TOWER, timeoutTicks = 600)
    public static void hydrostaticGeneratorRate(GameTestHelper helper) {
        Supplier<HydrostaticGeneratorBlockEntity> generator =
                () -> at(helper, MACHINE, HydrostaticGeneratorBlockEntity.class);

        measure(helper, helper.startSequence()
                        .thenExecute(() -> {
                            for (int y = 1; y <= 16; y++) {
                                helper.setBlock(MACHINE.above(y), Blocks.WATER);
                            }
                        }),
                "hydrostatic_generator", WINDOW, generator::get,
                () -> place(helper, MACHINE, ModBlocks.HYDROSTATIC_GENERATOR.get()),
                () -> {
                },
                rate -> generator.get().columnHeight() + " blocks of still water above",
                Expect.MAKES)
                .thenSucceed();
    }

    /**
     * The Photovore is paid a meal at a time, so its window is several meals long rather than a
     * few ticks: at the bottom of the ladder one meal takes two hundred ticks.
     */
    @GameTest(template = TOWER, timeoutTicks = 1600)
    public static void photovoreRate(GameTestHelper helper) {
        Supplier<PhotovoreBlockEntity> photovore = () -> at(helper, MACHINE, PhotovoreBlockEntity.class);
        List<BlockPos> pantry = pantry();

        measure(helper, helper.startSequence(),
                "photovore", 400, photovore::get,
                () -> {
                    pantry.forEach(pos -> helper.setBlock(pos, Blocks.GLOWSTONE));
                    place(helper, MACHINE, ModBlocks.PHOTOVORE.get());
                },
                () -> pantry.forEach(pos -> {
                    if (helper.getBlockState(pos).isAir()) {
                        helper.setBlock(pos, Blocks.GLOWSTONE);
                    }
                }),
                rate -> "glowstone all round it, " + pantry.size()
                        + " blocks kept stocked, averaged over meals",
                Expect.MAKES)
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void spawnerSiphonRate(GameTestHelper helper) {
        Supplier<SpawnerSiphonBlockEntity> siphon = () -> at(helper, MACHINE, SpawnerSiphonBlockEntity.class);

        measure(helper, helper.startSequence()
                        .thenExecute(() -> helper.setBlock(NEIGHBOUR, Blocks.SPAWNER)),
                "spawner_siphon", WINDOW, siphon::get,
                () -> place(helper, MACHINE, ModBlocks.SPAWNER_SIPHON.get()),
                () -> {
                },
                rate -> "a vanilla spawner beside it, " + siphon.get().spawnCount() + " mobs every "
                        + siphon.get().averageDelay() + " ticks",
                Expect.MAKES)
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

        measure(helper, helper.startSequence()
                        .thenExecute(() -> {
                            helper.setBlock(NEIGHBOUR, Blocks.SPAWNER);
                            modifySpawner(helper, NEIGHBOUR, MODIFIED_SPAWN_COUNT, MODIFIED_DELAY);
                        })
                        .thenIdle(60),
                "spawner_siphon_maxed", WINDOW, siphon::get,
                () -> place(helper, MACHINE, ModBlocks.SPAWNER_SIPHON.get()),
                () -> {
                },
                rate -> "a fully modified spawner, " + siphon.get().spawnCount() + " mobs every "
                        + siphon.get().averageDelay() + " ticks",
                Expect.MAKES)
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void enchantmentCombustorRate(GameTestHelper helper) {
        Supplier<EnchantmentCombustorBlockEntity> combustor =
                () -> at(helper, MACHINE, EnchantmentCombustorBlockEntity.class);

        measure(helper, helper.startSequence(),
                "enchantment_combustor", WINDOW, combustor::get,
                () -> place(helper, MACHINE, ModBlocks.ENCHANTMENT_COMBUSTOR.get()),
                () -> {
                    combustor.get().inputHandler().insertItem(0, book(helper, Enchantments.SHARPNESS, 5), false);
                    empty(combustor.get().outputHandler());
                },
                rate -> "a stream of Sharpness V books, five levels each, "
                        + perItem(rate, 1, combustor.get().ticksForOperation(combustor.get().baseTicksPerItem())),
                Expect.MAKES)
                .thenSucceed();
    }

    // ------------------------------------------------------------------ consumers

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void resonanceCrusherRate(GameTestHelper helper) {
        Supplier<ResonanceCrusherBlockEntity> crusher = () -> at(helper, MACHINE, ResonanceCrusherBlockEntity.class);

        measure(helper, helper.startSequence(),
                "resonance_crusher", WINDOW, crusher::get,
                () -> {
                    place(helper, MACHINE, ModBlocks.RESONANCE_CRUSHER.get());
                    // Taught, not calibrating: a calibration run is four times as long and would
                    // read as a quarter of the crusher's real appetite.
                    crusher.get().applyLearned(List.of(IRON_RECIPE));
                },
                () -> {
                    fill(crusher.get().inputHandler(), Items.IRON_ORE);
                    empty(crusher.get().outputHandler());
                },
                rate -> "iron ore, a known frequency, " + perItem(rate, crusher.get().maxBatch(),
                        crusher.get().ticksForOperation(crusher.get().baseTicksPerOperation())),
                Expect.SPENDS)
                .thenSucceed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void crystalChargerRate(GameTestHelper helper) {
        Supplier<CrystalChargerBlockEntity> charger = () -> at(helper, MACHINE, CrystalChargerBlockEntity.class);

        measure(helper, helper.startSequence(),
                "crystal_charger", WINDOW, charger::get,
                () -> place(helper, MACHINE, ModBlocks.CRYSTAL_CHARGER.get()),
                () -> {
                    fill(charger.get().inputHandler(), ModItems.FLUX_CRYSTAL.get());
                    empty(charger.get().outputHandler());
                },
                rate -> "empty flux crystals, one at a time at " + rate(charger.get().ratePerTick()) + " FE/t",
                Expect.SPENDS)
                .thenSucceed();
    }

    // ------------------------------------------------------------------ multiblocks

    @GameTest(template = ARENA, timeoutTicks = 800)
    public static void annihilationFurnaceRate(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        Supplier<AnnihilationFurnaceBlockEntity> furnace =
                () -> at(helper, controller, AnnihilationFurnaceBlockEntity.class);

        measure(helper, helper.startSequence()
                        .thenExecute(() -> {
                            MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(),
                                    3, 7, 3, pos -> true);
                            helper.setBlock(CORNER.offset(0, 4, 1), ModBlocks.ITEM_INPUT_HATCH.get());
                            helper.setBlock(CORNER.offset(1, 1, 1), ModBlocks.CORIUM.get());
                        })
                        .thenIdle(30),
                "annihilation_furnace", WINDOW, furnace::get,
                () -> {
                },
                () -> {
                    // A batch in the slots and no more: stuffing them is what costs efficiency,
                    // and the reading wants the ceiling, not a warehouse's worth of penalty.
                    AnnihilationFurnaceBlockEntity box = furnace.get();
                    int room = box.maxBatch() - box.held();
                    if (room > 0) {
                        box.inputItems().insertItem(0, new ItemStack(Items.STONE, room), false);
                    }
                },
                rate -> {
                    AnnihilationFurnaceBlockEntity box = furnace.get();
                    int widest = box.maxSize(MultiblockControllerBlockEntity.Extent.WIDTH) - 2;
                    int tallest = box.maxSize(MultiblockControllerBlockEntity.Extent.HEIGHT) - 2;
                    return "3×7×3 on a corium floor, stone, heat " + box.heatPermille() + "‰, load "
                            + box.loadPermille() + "‰, " + ceiling(rate, box.maxBatch(),
                            widest * widest * tallest, "interior blocks");
                },
                Expect.MAKES)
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

        measure(helper, helper.startSequence()
                        .thenExecute(() -> {
                            MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(),
                                    3, 7, 3, pos -> true);
                            helper.setBlock(CORNER.offset(0, 4, 1), ModBlocks.ITEM_INPUT_HATCH.get());
                            helper.setBlock(CORNER.offset(1, 1, 1), ModBlocks.CORIUM.get());
                        })
                        .thenIdle(30),
                "annihilation_obsidian", WINDOW, furnace::get,
                () -> {
                },
                () -> {
                    AnnihilationFurnaceBlockEntity box = furnace.get();
                    int room = box.maxBatch() - box.held();
                    if (room > 0) {
                        box.inputItems().insertItem(0, new ItemStack(Items.OBSIDIAN, room), false);
                    }
                },
                rate -> {
                    AnnihilationFurnaceBlockEntity box = furnace.get();
                    int widest = box.maxSize(MultiblockControllerBlockEntity.Extent.WIDTH) - 2;
                    int tallest = box.maxSize(MultiblockControllerBlockEntity.Extent.HEIGHT) - 2;
                    return "3×7×3 on a corium floor, obsidian at "
                            + AnnihilationFurnaceBlockEntity.energyFor(new ItemStack(Items.OBSIDIAN))
                            + " FE a block, " + ceiling(rate, box.maxBatch(),
                            widest * widest * tallest, "interior blocks");
                },
                Expect.MAKES)
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 800)
    public static void geothermalTapRate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos tap = MultiblockRigs.tapPos(CORNER, 5, 5);
        Supplier<GeothermalTapBlockEntity> generator = () -> at(helper, tap, GeothermalTapBlockEntity.class);

        measure(helper, helper.startSequence()
                        .thenExecute(() -> {
                            HeatPockets.get(level).set(new ChunkPos(helper.absolutePos(tap)),
                                    POCKET, POCKET, level.getGameTime());
                            MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> true);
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
                    return "5×5 plate, " + plate.plates() + " plates, depth "
                            + Math.round(plate.depthFactor() * 100) + "%, "
                            + ceiling(rate, plate.plates(), widest * widest, "plates");
                },
                Expect.MAKES)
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

        measure(helper, helper.startSequence()
                        .thenExecute(() -> MultiblockRigs.buildArray(helper, FIELD_CENTRE, size, pos -> true))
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
                Expect.MAKES)
                .thenExecute(() -> {
                    int perCoil = ServerConfig.valueOr(ServerConfig.TESLA_FE_PER_COIL, 1_000);
                    TeslaArrayBlockEntity field = array.get();
                    helper.assertTrue(field.ratedEnergyPerTick() >= perCoil * field.coilsWithSky(),
                            "a coil is worth " + perCoil + " FE/t and weather only adds, got "
                                    + field.ratedEnergyPerTick());
                })
                .thenSucceed();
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
                    String.format(Locale.ROOT, "holds %,d FE, moves %s FE/t a face, leaks %,d FE/s "
                                    + "(%d‰) after %d idle ticks",
                            bank.energyStorage().capacity(),
                            rate(bank.energyStorage().getMaxExtract()),
                            bank.leakPerSecond(),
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

    /** The injector's price is per item, per bucket and per FE moved, never per tick. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void energyInjectorPrices(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModBlocks.ENERGY_INJECTOR.get());
        EnergyInjectorBlockEntity injector = at(helper, MACHINE, EnergyInjectorBlockEntity.class);

        for (boolean fitted : new boolean[]{false, true}) {
            fit(injector, fitted);
            note("energy_injector", fitted ? "max" : "bare",
                    String.format(Locale.ROOT, "buffer %,d   face %s   %,d FE an item, %,d FE a bucket, "
                                    + "%d‰ of every FE sent",
                            injector.energyStorage().capacity(),
                            rate(injector.energyStorage().getMaxExtract()),
                            ServerConfig.valueOr(ServerConfig.LINK_FE_PER_ITEM, 10),
                            ServerConfig.valueOr(ServerConfig.LINK_FE_PER_BUCKET, 10),
                            ServerConfig.valueOr(ServerConfig.LINK_FE_PERMILLE_OF_ENERGY, 20)));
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
            slots.setStackInSlot(FluxCouplerItem.SLOT_INPUT, ModItems.FLUX_CRYSTAL.toStack());
            if (fitted) {
                slots.setStackInSlot(FluxCouplerItem.SLOT_UPGRADE, new ItemStack(
                        ModItems.ENERGY_UPGRADE.get(), ServerConfig.tuning().maxUpgrades(UpgradeType.ENERGY)));
            }
            note("flux_coupler", fitted ? "max" : "bare",
                    String.format(Locale.ROOT, "%s FE/t out of the crystal in it, every %d ticks; "
                                    + "a crystal holds %,d FE and moves %,d FE/t on its own",
                            rate(FluxCouplerItem.ratePerTick(coupler)),
                            FluxCouplerItem.intervalTicks(),
                            FluxCrystalItem.capacity(),
                            FluxCrystalItem.transferRate()));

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
                                            Expect expect) {
        Meter meter = new Meter();
        return sequence
                .thenExecute(() -> start(machine, reset, false))
                .thenExecuteFor(SETTLE, () -> run(machine.get(), upkeep, meter))
                .thenExecute(() -> restart(machine.get(), meter))
                .thenExecuteFor(window, () -> run(machine.get(), upkeep, meter))
                .thenExecute(() -> {
                    meter.bare = meter.perTick();
                    row(name, "bare", meter.bare, machine.get(), meter.dutyPercent(), note.apply(meter.bare));
                    start(machine, reset, true);
                })
                .thenExecuteFor(SETTLE, () -> run(machine.get(), upkeep, meter))
                .thenExecute(() -> restart(machine.get(), meter))
                .thenExecuteFor(window, () -> run(machine.get(), upkeep, meter))
                .thenExecute(() -> {
                    double fitted = meter.perTick();
                    row(name, "max", fitted, machine.get(), meter.dutyPercent(), note.apply(fitted));
                    check(helper, name, expect, meter.bare, fitted);
                });
    }

    /**
     * Rebuilds the rig, fits it, and brings it up to the state every reading is taken in.
     *
     * <p>The machine is looked up after the rebuild, never before: the rebuild is what places the
     * block, so there is nothing to look up until it has run.
     */
    private static void start(Supplier<? extends MachineBlockEntity> machine, Runnable reset, boolean everything) {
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
    private static void run(MachineBlockEntity machine, Runnable upkeep, Meter meter) {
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
     */
    private static final class Meter {
        private double bare;
        private long net;
        private int ticks;
        private int worked;
        private boolean started;

        void reset() {
            net = 0;
            ticks = 0;
            worked = 0;
            started = false;
        }

        void sample(MachineBlockEntity machine) {
            MachineEnergyStorage buffer = machine.energyStorage();
            long half = buffer.capacity() / 2;
            if (!started) {
                // The first call lands on the same tick the machine was primed on, so there is no
                // tick's work in the buffer yet. Counting it would read every rate a fortieth low.
                started = true;
                buffer.setEnergy(half);
                return;
            }
            net += buffer.stored() - half;
            buffer.setEnergy(half);
            ticks++;
            if (machine.isWorking()) {
                worked++;
            }
        }

        double perTick() {
            return ticks == 0 ? 0 : (double) net / ticks;
        }

        /** Share of the window the machine had work: a rate is either small or interrupted, not both. */
        int dutyPercent() {
            return ticks == 0 ? 0 : 100 * worked / ticks;
        }
    }

    /** Empties the upgrade slots, or fills every one the machine will count and installs the top tier. */
    private static void fit(MachineBlockEntity machine, boolean everything) {
        for (UpgradeType type : UpgradeType.all()) {
            int max = everything ? machine.maxUpgrades(type) : 0;
            machine.upgradeInventory().setStackInSlot(type.ordinal(), max <= 0
                    ? ItemStack.EMPTY
                    : new ItemStack(ModItems.upgradeItem(type).get(), max));
        }
        machine.tierSlot().setStackInSlot(0, everything && machine.acceptsTier()
                ? ModItems.NETHERITE_TIER_UPGRADE.toStack()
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
    private static void prime(MachineBlockEntity machine) {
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
                rate(entity instanceof MultiblockControllerBlockEntity controller
                        ? controller.hatchEnergyRate(true)
                        : entity.energyStorage().getMaxExtract()),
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
        Runnable upkeep = () -> {
            IItemHandler items = at(helper, inlet, HatchBlockEntity.class).items();
            items.insertItem(0, new ItemStack(Items.COAL, 64), false);
            items.insertItem(1, new ItemStack(ModItems.IRON_DUST.get(), 64), false);
            items.insertItem(2, new ItemStack(ModItems.CALCITE_BLEND.get(), 64), false);
            IItemHandler products = at(helper, outlet, HatchBlockEntity.class).items();
            for (int slot = 0; slot < products.getSlots(); slot++) {
                made[0] += products.extractItem(slot, 64, false).getCount();
            }
        };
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
                })
                .thenSucceed();
    }

    /** A face with a full slot of energy upgrades behind it has no rate to print. */
    private static String rate(int perTick) {
        return perTick == Integer.MAX_VALUE ? "uncapped" : String.format(Locale.ROOT, "%,d", perTick);
    }

    private static void note(String machine, String fit, String text) {
        ActualGenerators.LOGGER.info(String.format(Locale.ROOT, "[balance] %-22s %-4s %s", machine, fit, text));
    }

    // ------------------------------------------------------------------ rigs

    /** Fills every slot to its limit, so the machine is never waiting on its inputs. */
    private static void fill(IItemHandler handler, net.minecraft.world.item.Item item) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            int room = handler.getSlotLimit(slot) - handler.getStackInSlot(slot).getCount();
            if (room > 0) {
                handler.insertItem(slot, new ItemStack(item, room), false);
            }
        }
    }

    /** Empties every slot, so the machine is never waiting on its outputs either. */
    private static void empty(IItemHandler handler) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            handler.extractItem(slot, Integer.MAX_VALUE, false);
        }
    }

    /**
     * A photovore's larder: everything within two blocks of it and no lower than the floor it
     * stands on. A fitted one eats nine light sources a meal and a meal every couple of seconds,
     * so a larder of a couple of dozen would leave it standing about waiting for a rescan.
     */
    private static List<BlockPos> pantry() {
        List<BlockPos> around = new ArrayList<>();
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y <= 2; y++) {
                for (int z = -2; z <= 2; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        around.add(MACHINE.offset(x, y, z));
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

    private static ItemStack book(GameTestHelper helper, ResourceKey<Enchantment> enchantment, int level) {
        Holder<Enchantment> holder = helper.getLevel().registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(enchantment);
        ItemStack stack = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        stored.set(holder, level);
        stack.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return stack;
    }

    private static <T> T at(GameTestHelper helper, BlockPos pos, Class<T> type) {
        Object entity = helper.getBlockEntity(pos);
        if (type.isInstance(entity)) {
            return type.cast(entity);
        }
        throw new IllegalStateException("no " + type.getSimpleName() + " at " + pos);
    }
}
