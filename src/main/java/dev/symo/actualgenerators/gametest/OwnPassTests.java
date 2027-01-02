package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.datagen.ModGameTestStructureProvider;
import dev.symo.actualgenerators.generator.HeatPockets;
import dev.symo.actualgenerators.generator.ImpactDynamoBlockEntity;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.machine.InOutMachineBlockEntity;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.SideConfig;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * What a machine eats and makes moves by its OWN pass, at the rate it works: fed by nothing but
 * its own pull out of a store beside it and emptied by nothing but its own push into another,
 * a fitted machine must have worked on nine ticks in ten ({@link PipeBenchmark#HELD}).
 *
 * <p>The energy half of this is the {@code push} / {@code pull} reading of every balance row
 * ({@code EnergyBalanceTests}); until 2026-12-12 nothing read the same for items and fluids, and
 * {@code MachineBlockEntity.hurryTransferIfSlotsAreTight} had no test at all. A machine whose
 * slots hold eight ticks of what it eats would wait two ticks in ten on a pass every tenth tick
 * alone.
 *
 * <p>The stores are the stand-ins of {@link ForeignInventories}, deep enough that they never run
 * dry or fill. A source is ONE deep slot that hands out a stack a call, as a drawer or a
 * stack-upgraded chest does: the shape that asks the most of a pass. The buffer is held at half
 * every tick, so neither power nor room for it is ever what stops a machine here, and nothing
 * wakes a machine but its own pass. A multiblock moves through its hatches, each set to go out
 * by itself ({@link HatchBlockEntity#setAuto}), and its reading counts the LOT as well: a
 * furnace that works every tick on a quarter of its batch is a quarter of a furnace.
 *
 * <p>Every reading here watches as well where the products go ({@link Straight}): past the machine's face at once and
 * never into its own slot or tank while the store there takes them, and into the slot what a store with little room
 * leaves.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class OwnPassTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final String RING = "ring";
    private static final String TOWER = "tower";
    private static final BlockPos MACHINE = new BlockPos(2, 1, 2);
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final String SUFFIX = "RunsOnItsOwnPass";
    /** Long enough to form a structure and fill the slots for the first time. */
    private static final int SETTLE = 40;
    private static final int WINDOW = 200;
    /** Of every item in every slot of a source: more than any reading here takes. */
    private static final long DEEP = 1_000_000_000L;
    private static final int TANK = 2_000_000_000;

    private OwnPassTests() {
    }

    /**
     * Every machine of ours that moves items, or a multiblock with an item or fluid hatch, has
     * its test in this class, named {@code <its id in camel case>RunsOnItsOwnPass}. A hatch is a
     * door, read in its controller's test. The Tesla Array is the one exemption: its only such
     * door is the fluid input that takes a seeding's water, once a cooldown, not a stream.
     */
    @GameTest(template = PLATFORM)
    public static void everyMachineThatMovesThingsHasAnOwnPassTest(GameTestHelper helper) {
        List<String> tests = new ArrayList<>();
        for (Method method : OwnPassTests.class.getDeclaredMethods()) {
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
            String doors = doors(entity);
            helper.setBlock(MACHINE, Blocks.AIR);
            if (doors.isEmpty()) {
                continue;
            }
            if (entity instanceof TeslaArrayBlockEntity) {
                if (!doors.equals("fluid in")) {
                    throw new GameTestAssertException(entry.getId() + " is exempt for its seeding water alone and now has "
                            + doors + ": give it a test in OwnPassTests");
                }
                continue;
            }
            found++;
            String name = MachineFrameworkTests.camel(entry.getId().getPath()) + SUFFIX;
            if (!tests.contains(name)) {
                throw new GameTestAssertException(entry.getId() + " moves " + doors + " and has no own-pass test: add "
                        + name + " to OwnPassTests");
            }
        }
        helper.assertTrue(found >= 14, "the walk found the machines that move items or fluids: " + found);
        helper.succeed();
    }

    /** What a machine moves by its own pass, in words; empty for one that moves no items or fluids. */
    private static String doors(BlockEntity entity) {
        if (entity instanceof HatchBlockEntity || !(entity instanceof MachineBlockEntity machine)) {
            return "";
        }
        if (machine instanceof MultiblockControllerBlockEntity controller) {
            List<String> doors = new ArrayList<>();
            for (HatchKind kind : List.of(HatchKind.ITEM, HatchKind.FLUID)) {
                for (HatchDirection direction : HatchDirection.values()) {
                    if (controller.acceptsHatch(kind, direction)) {
                        doors.add(kind.name().toLowerCase(Locale.ROOT) + " "
                                + (direction == HatchDirection.INPUT ? "in" : "out"));
                    }
                }
            }
            return String.join(", ", doors);
        }
        return machine.itemsForSide(null) != null ? "items" : "";
    }

    // ------------------------------------------------------------------ machines with faces

    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void corrosionCellRunsOnItsOwnPass(GameTestHelper helper) {
        faceMachine(helper, "corrosion_cell", EnergyBalanceTests.corrosionCell(helper, MACHINE),
                new ItemStack(Items.COPPER_BLOCK));
    }

    @GameTest(template = PLATFORM, timeoutTicks = 1200)
    public static void enchantmentCombustorRunsOnItsOwnPass(GameTestHelper helper) {
        faceMachine(helper, "enchantment_combustor", EnergyBalanceTests.enchantmentCombustor(helper, MACHINE),
                EnergyBalanceTests.book(helper, Enchantments.SHARPNESS, 5));
    }

    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void crystalChargerRunsOnItsOwnPass(GameTestHelper helper) {
        faceMachine(helper, "crystal_charger", EnergyBalanceTests.crystalCharger(helper, MACHINE),
                new ItemStack(ModItems.LEAD_FLUX_CRYSTAL.get()));
    }

    /**
     * Fitted, a store under it giving {@code input} and an empty one over it, the bottom face
     * set to take items and the top to give them, both auto flags on: nothing else feeds it.
     */
    private static void faceMachine(GameTestHelper helper, String name, EnergyBalanceTests.Rig rig, ItemStack input) {
        ForeignInventories.DeepSlots[] stores = new ForeignInventories.DeepSlots[2];
        long[] stocked = new long[1];
        Busy busy = new Busy();
        Straight straight = new Straight(helper, name);
        straight.watch("item", () -> stores[1], () -> WorldMachineRigs.count(((InOutMachineBlockEntity) rig.machine().get()).outputHandler()));
        helper.startSequence()
                .thenExecute(rig.surround())
                .thenExecute(() -> {
                    stores[0] = ForeignInventories.install(helper, MACHINE.below(), source(input));
                    stores[1] = ForeignInventories.install(helper, MACHINE.above(), sink());
                    stocked[0] = stores[0].total();
                    EnergyBalanceTests.start(rig.machine(), rig.place(), true);
                    bottomInTopOut(rig.machine().get());
                })
                .thenExecuteFor(SETTLE, () -> hold(rig.machine().get()))
                .thenExecute(() -> EnergyBalanceTests.prime(rig.machine().get()))
                .thenExecuteFor(WINDOW, () -> {
                    hold(rig.machine().get());
                    busy.tick(rig.machine().get());
                    straight.tick();
                })
                .thenExecute(() -> {
                    long drawn = stocked[0] - stores[0].total();
                    long handed = stores[1].total();
                    verdict(helper, name, busy, String.format(Locale.ROOT,
                            "fitted, %,d drawn from the store below and %,d handed to the store above in %d ticks",
                            drawn, handed, SETTLE + 1 + WINDOW), drawn, handed, "items");
                    straight.leaveLittleRoom();
                })
                .thenWaitUntil(() -> {
                    hold(rig.machine().get());
                    straight.waitForTheRest();
                })
                .thenExecute(straight::verdict)
                .thenSucceed();
    }

    /** Items in at the bottom face and out at the top, both auto flags on, every other face shut. */
    static void bottomInTopOut(MachineBlockEntity machine) {
        SideConfig sides = machine.sideConfig();
        sides.setAll(TransferKind.ITEM, IoMode.DISABLED);
        sides.set(TransferKind.ITEM, RelativeSide.BOTTOM, IoMode.INPUT);
        sides.set(TransferKind.ITEM, RelativeSide.TOP, IoMode.OUTPUT);
        sides.setAuto(TransferKind.ITEM, false, true);
        sides.setAuto(TransferKind.ITEM, true, true);
        machine.invalidateCapabilitiesOnSideChange();
    }

    // ------------------------------------------------------------------ machines that work an area

    /** Cobblestone in from the store below into a sheet of stone, and what that drops out to the store above. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void blockShifterRunsOnItsOwnPass(GameTestHelper helper) {
        ForeignInventories.DeepSlots below = source(new ItemStack(Items.DEEPSLATE));
        ForeignInventories.DeepSlots above = sink();
        long stocked = below.total();
        areaMachine(helper, "block_shifter", WorldMachineRigs.swappingShifter(helper, MACHINE, Blocks.DEEPSLATE), List.of(above), () -> {
            ForeignInventories.install(helper, MACHINE.below(), below);
            ForeignInventories.install(helper, MACHINE.above(), above);
        }, OwnPassTests::bottomInTopOut, () -> stocked - below.total(), above::total);
    }

    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void harvesterRunsOnItsOwnPass(GameTestHelper helper) {
        ForeignInventories.DeepSlots above = sink();
        areaMachine(helper, "harvester", WorldMachineRigs.harvester(helper, MACHINE, false), List.of(above),
                () -> ForeignInventories.install(helper, MACHINE.above(), above), OwnPassTests::bottomInTopOut, null, above::total);
    }

    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void pumpRunsOnItsOwnPass(GameTestHelper helper) {
        ForeignInventories.Tanks above = drain();
        areaMachine(helper, "pump", WorldMachineRigs.pump(helper, MACHINE, false), List.of(above),
                () -> ForeignInventories.install(helper, MACHINE.above(), above),
                machine -> machine.sideConfig().setAuto(TransferKind.FLUID, true, true), null, above::total);
    }

    /** What falls goes to the store below, the experience to a tank beside it. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void arcPylonRunsOnItsOwnPass(GameTestHelper helper) {
        ForeignInventories.DeepSlots below = sink();
        ForeignInventories.Tanks beside = drain();
        areaMachine(helper, "arc_pylon", WorldMachineRigs.arcPylonThatKills(helper, MACHINE), List.of(below, beside), () -> {
            ForeignInventories.install(helper, MACHINE.below(), below);
            ForeignInventories.install(helper, MACHINE.north(), beside);
        }, machine -> {
            machine.sideConfig().setAuto(TransferKind.ITEM, true, true);
            machine.sideConfig().setAuto(TransferKind.FLUID, true, true);
        }, () -> below.total(), beside::total);
    }

    /**
     * Fitted, its area put back every tick, its stores where {@code stores} stands them.
     *
     * @param out   the stores its products go to
     * @param drawn what came in, or for a pylon what fell; null for a machine that takes nothing in
     */
    private static void areaMachine(GameTestHelper helper, String name, EnergyBalanceTests.Rig rig, List<Object> out, Runnable stores,
                                    java.util.function.Consumer<MachineBlockEntity> doors,
                                    java.util.function.LongSupplier drawn, java.util.function.LongSupplier handed) {
        Busy busy = new Busy();
        Straight straight = new Straight(helper, name);
        for (Object store : out) {
            straight.watch(store instanceof ForeignInventories.Tanks ? "fluid" : "item", () -> store, () -> {
                AreaMachineBlockEntity machine = (AreaMachineBlockEntity) rig.machine().get();
                return store instanceof ForeignInventories.Tanks ? machine.tank().getFluidAmount() : WorldMachineRigs.count(machine.outputHandler());
            });
        }
        Runnable keep = () -> {
            rig.upkeep().run();
            hold(rig.machine().get());
        };
        helper.startSequence()
                .thenExecute(rig.surround())
                .thenExecute(() -> {
                    stores.run();
                    EnergyBalanceTests.start(rig.machine(), rig.place(), true);
                    doors.accept(rig.machine().get());
                    rig.machine().get().invalidateCapabilitiesOnSideChange();
                })
                .thenExecuteFor(SETTLE, keep)
                .thenExecute(() -> EnergyBalanceTests.prime(rig.machine().get()))
                .thenExecuteFor(WINDOW, () -> {
                    keep.run();
                    busy.tick(rig.machine().get());
                    straight.tick();
                })
                .thenExecute(() -> {
                    long in = drawn == null ? 1 : drawn.getAsLong();
                    verdict(helper, name, busy, String.format(Locale.ROOT,
                            "fitted, %s%,d handed over in %d ticks", drawn == null ? "" : String.format(Locale.ROOT, "%,d and ", in),
                            handed.getAsLong(), SETTLE + 1 + WINDOW), in, handed.getAsLong(), "items");
                    straight.leaveLittleRoom();
                })
                .thenWaitUntil(() -> {
                    keep.run();
                    straight.waitForTheRest();
                })
                .thenExecute(straight::verdict)
                .thenSucceed();
    }

    // ------------------------------------------------------------------ between belts

    /*
     * The same three machines between two stores that take or give a tick's worth a tick however
     * often they are asked (ForeignInventories.Belt): a conveyor, a transporter network. Each belt
     * carries about twice what the drawer-fed reading above moved a tick, so a machine that waits
     * here waits for its own pass, not for the belt. Logged as [cable] rows beside the cable and
     * pipe readings of PerTickStoreTests; a pass every tenth tick alone carries a tenth of a belt.
     * What keeps a face up with a belt is the slot hurry, not PerTickDoors: with the hurry off the
     * charger worked 40 % of its ticks here; the cell and the combustor eat too little
     * for a tenth of a belt to stop them.
     */

    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void corrosionCellRunsBetweenBelts(GameTestHelper helper) {
        betweenBelts(helper, "corrosion_cell", EnergyBalanceTests.corrosionCell(helper, MACHINE),
                new ItemStack(Items.COPPER_BLOCK), 1, 1);
    }

    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void enchantmentCombustorRunsBetweenBelts(GameTestHelper helper) {
        betweenBelts(helper, "enchantment_combustor", EnergyBalanceTests.enchantmentCombustor(helper, MACHINE),
                EnergyBalanceTests.book(helper, Enchantments.SHARPNESS, 5), 1, 1);
    }

    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void crystalChargerRunsBetweenBelts(GameTestHelper helper) {
        betweenBelts(helper, "crystal_charger", EnergyBalanceTests.crystalCharger(helper, MACHINE),
                new ItemStack(ModItems.LEAD_FLUX_CRYSTAL.get()), 4, 4);
    }

    private static void betweenBelts(GameTestHelper helper, String name, EnergyBalanceTests.Rig rig, ItemStack input,
                                     int in, int out) {
        ForeignInventories.Belt below = new ForeignInventories.Belt(helper.getLevel()::getGameTime, in, input);
        ForeignInventories.Belt above = new ForeignInventories.Belt(helper.getLevel()::getGameTime, out, ItemStack.EMPTY);
        Busy busy = new Busy();
        helper.startSequence()
                .thenExecute(rig.surround())
                .thenExecute(() -> {
                    ForeignInventories.install(helper, MACHINE.below(), below);
                    ForeignInventories.install(helper, MACHINE.above(), above);
                    EnergyBalanceTests.start(rig.machine(), rig.place(), true);
                    bottomInTopOut(rig.machine().get());
                })
                .thenExecuteFor(SETTLE, () -> hold(rig.machine().get()))
                .thenExecute(() -> EnergyBalanceTests.prime(rig.machine().get()))
                .thenExecuteFor(WINDOW, () -> {
                    hold(rig.machine().get());
                    busy.tick(rig.machine().get());
                })
                .thenExecute(() -> {
                    String row = String.format(Locale.ROOT,
                            "%s fitted between belts of %,d and %,d items/t: busy %d %%, %,d drawn and %,d handed in %d ticks",
                            name, in, out, busy.percent(), below.given, above.received, SETTLE + 1 + WINDOW);
                    ActualGenerators.LOGGER.info("[cable] {}", row);
                    helper.assertTrue(below.given > 0 && above.received > 0, "nothing moved: " + row);
                    helper.assertTrue(busy.worked >= PipeBenchmark.HELD * busy.ticks, "under "
                            + Math.round(PipeBenchmark.HELD * 100) + " % busy between belts that take a tick's worth "
                            + "a tick, the face pass is the cap (MachineBlockEntity.hurryTransferIfSlotsAreTight): " + row);
                })
                .thenSucceed();
    }

    /**
     * The dynamo is paid by landings, not by a clock, so its reading is what it caught: every
     * block that landed on it left by its own push into the store below, none was refused for a
     * full slot, and none was left lying on the lid.
     */
    @GameTest(template = TOWER, timeoutTicks = 500)
    public static void impactDynamoRunsOnItsOwnPass(GameTestHelper helper) {
        BlockPos dropFrom = MACHINE.above(11);
        // More than a slot holds: without its own push the dynamo refuses the rest and they land.
        int drops = 100;
        ForeignInventories.DeepSlots[] below = new ForeignInventories.DeepSlots[1];
        int[] dropped = new int[1];
        Straight straight = new Straight(helper, "impact_dynamo");
        straight.watch("item", () -> below[0],
                () -> WorldMachineRigs.count(EnergyBalanceTests.at(helper, MACHINE, ImpactDynamoBlockEntity.class).outputHandler()));
        Runnable drop = () -> {
            EnergyBalanceTests.at(helper, MACHINE, ImpactDynamoBlockEntity.class).energyStorage().setEnergy(0);
            if (helper.getLevel().getGameTime() % 2 == 0 && helper.getBlockState(dropFrom).isAir()) {
                helper.setBlock(dropFrom, Blocks.SAND);
                dropped[0]++;
            }
        };
        helper.startSequence()
                .thenExecute(() -> {
                    below[0] = ForeignInventories.install(helper, MACHINE.below(), sink());
                    helper.setBlock(MACHINE, ModBlocks.IMPACT_DYNAMO.get());
                    ImpactDynamoBlockEntity dynamo = EnergyBalanceTests.at(helper, MACHINE, ImpactDynamoBlockEntity.class);
                    dynamo.sideConfig().setAuto(TransferKind.ITEM, true, true);
                    dynamo.invalidateCapabilitiesOnSideChange();
                })
                .thenExecuteFor(drops * 2, () -> {
                    straight.tick();
                    if (dropped[0] < drops) {
                        drop.run();
                    }
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    long handed = below[0].total();
                    ActualGenerators.LOGGER.info(String.format(Locale.ROOT,
                            "[balance] %-22s %-4s %d blocks dropped, %d handed to the store below by its own push",
                            "impact_dynamo", "own", dropped[0], handed));
                    helper.assertTrue(dropped[0] > drops / 2, "the rig: only " + dropped[0] + " blocks were dropped");
                    helper.assertBlockPresent(Blocks.AIR, MACHINE.above());
                    helper.assertValueEqual(handed, (long) dropped[0], "impact_dynamo: every block that landed should "
                            + "have left by its own push into the store below (MachineBlockEntity.autoIoItems)");
                    straight.leaveLittleRoom();
                })
                .thenWaitUntil(() -> {
                    drop.run();
                    straight.waitForTheRest();
                })
                .thenExecute(straight::verdict)
                .thenSucceed();
    }

    // ------------------------------------------------------------------ multiblocks

    /** A cell holds a hole that is not yet as large as it lets it grow: one item a tick out of its hatch, which draws them from the store past it. */
    @GameTest(template = ModGameTestStructureProvider.EMPTY, timeoutTicks = 500, batch = "cell_own_pass")
    public static void containmentCellRunsOnItsOwnPass(GameTestHelper helper) {
        HoleRigs.Place place = HoleRigs.Place.at(helper, -84_000, -84_400);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-cell-own-pass");
        player.setGameMode(GameType.SURVIVAL);
        HoleRigs.close(helper, place, 40, Direction.NORTH);
        BlockPos hatch = place.middle().offset(1, -2, -2);
        ForeignInventories.DeepSlots store = source(new ItemStack(Items.DIRT));
        long[] drawn = new long[1];
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    helper.assertTrue(HoleRigs.letIn(player, hatch,
                            new ItemStack(ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get())).consumesAction(), "the rig: a hatch goes in");
                    // Not relativePos: the game's own turns the place round the test and is no way back.
                    ForeignInventories.install(helper, hatch.north().subtract(helper.absolutePos(BlockPos.ZERO)), store);
                    ((HatchBlockEntity) level.getBlockEntity(hatch)).setAuto(true);
                })
                .thenExecuteAfter(SETTLE, () -> drawn[0] = store.total())
                .thenExecuteAfter(WINDOW, () -> {
                    long eaten = drawn[0] - store.total();
                    ActualGenerators.LOGGER.info("[balance] {} own  {} items in {} ticks out of a store past its hatch", "containment_cell", eaten, WINDOW);
                    helper.assertTrue(eaten >= PipeBenchmark.HELD * WINDOW, "a cell drew " + eaten + " items in " + WINDOW
                            + " ticks by its hatch's own pass and eats one a tick: the pass has become the cap");
                    place.clear(level);
                })
                .thenSucceed();
    }

    /** The largest fork, fitted: iron ore from two stores into the two ends of its beam, the dust out of a hatch in its back. */
    @GameTest(template = FIELD, timeoutTicks = 900)
    public static void resonanceCrusherRunsOnItsOwnPass(GameTestHelper helper) {
        MultiblockRigs.Fork fork = new MultiblockRigs.Fork(CORNER, ResonanceCrusherBlockEntity.MAX_STOP);
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.resonanceCrusher(helper, CORNER, fork.stop());
        BlockPos east = fork.itemOut();
        BlockPos back = fork.controller().south(2).west();
        Supplier<ResonanceCrusherBlockEntity> crusher = () -> fork.crusher(helper);
        multiblock(helper, "resonance_crusher", rig.machine(),
                () -> {
                    rig.place().run();
                    helper.setBlock(east, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                    helper.setBlock(back, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                },
                List.of(new Door(fork.itemIn(), fork.itemIn().west(), source(new ItemStack(Items.IRON_ORE))),
                        new Door(east, east.east(), source(new ItemStack(Items.IRON_ORE))),
                        new Door(back, back.south(), sink())),
                () -> crusher.get().lot(), () -> crusher.get().maxBatch(), WINDOW);
    }

    /**
     * The largest box on constantan, fitted: iron dust from one store into its own input hatch
     * and calcite blend from another into a second, the steel out of the output hatch.
     */
    @GameTest(template = ARENA, timeoutTicks = 900)
    public static void electricBlastFurnaceRunsOnItsOwnPass(GameTestHelper helper) {
        int stop = ElectricBlastFurnaceBlockEntity.MAX_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.electricBlastFurnace(helper, CORNER, stop,
                ModBlocks.CONSTANTAN_HEATING_COIL.get());
        BlockPos dust = MultiblockRigs.furnaceInlet(CORNER, stop);
        BlockPos blend = dust.north(2);
        BlockPos outlet = MultiblockRigs.furnaceOutlet(CORNER, stop);
        Supplier<ElectricBlastFurnaceBlockEntity> furnace = () -> (ElectricBlastFurnaceBlockEntity) rig.machine().get();
        multiblock(helper, "electric_blast_furnace", rig.machine(),
                () -> {
                    rig.place().run();
                    helper.setBlock(blend, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                },
                List.of(new Door(dust, dust.west(), source(new ItemStack(ModItems.IRON_DUST.get()))),
                        new Door(blend, blend.west(), source(new ItemStack(ModItems.CALCITE_BLEND.get()))),
                        new Door(outlet, outlet.east(), sink())),
                () -> furnace.get().lot(), () -> furnace.get().maxBatch(), WINDOW);
    }

    @GameTest(template = FIELD, timeoutTicks = 900)
    public static void refineryRunsOnItsOwnPass(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.REFINING;
        int stop = ChemicalPlantBlockEntity.MAX_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
        Supplier<ChemicalPlantBlockEntity> plant = () -> (ChemicalPlantBlockEntity) rig.machine().get();
        multiblock(helper, "refinery", rig.machine(), rig.place(),
                List.of(new Door(hatches.itemIn(), hatches.itemIn().west(), source(new ItemStack(Items.SUGAR))),
                        new Door(hatches.fluidIn(), hatches.fluidIn().west(), tank(Fluids.WATER)),
                        new Door(hatches.fluidOut(), hatches.fluidOut().east(), drain())),
                () -> plant.get().lot(), () -> plant.get().maxBatch(), WINDOW);
    }

    @GameTest(template = FIELD, timeoutTicks = 900)
    public static void chemicalReactorRunsOnItsOwnPass(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.REACTING;
        int stop = ChemicalPlantBlockEntity.MAX_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
        Supplier<ChemicalPlantBlockEntity> plant = () -> (ChemicalPlantBlockEntity) rig.machine().get();
        multiblock(helper, "chemical_reactor", rig.machine(), rig.place(),
                List.of(new Door(hatches.fluidIn(), hatches.fluidIn().west(), tank(ModFluids.ETHYLENE.source().get())),
                        new Door(hatches.itemOut(), hatches.itemOut().east(), sink())),
                () -> plant.get().lot(), () -> plant.get().maxBatch(), WINDOW);
    }

    /** Quartz from one store and sand from two, as it takes four times as much, the brine from a tank. */
    @GameTest(template = FIELD, timeoutTicks = 900)
    public static void growthChamberRunsOnItsOwnPass(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.GROWING;
        int stop = ChemicalPlantBlockEntity.MAX_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
        BlockPos sand = hatches.itemIn().south();
        BlockPos moreSand = hatches.itemIn().north();
        Supplier<ChemicalPlantBlockEntity> plant = () -> (ChemicalPlantBlockEntity) rig.machine().get();
        multiblock(helper, "growth_chamber", rig.machine(),
                () -> {
                    rig.place().run();
                    for (BlockPos inlet : List.of(sand, moreSand)) {
                        helper.setBlock(inlet, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                    }
                },
                List.of(new Door(hatches.itemIn(), hatches.itemIn().west(), source(new ItemStack(Items.QUARTZ))),
                        new Door(sand, sand.west(), source(new ItemStack(Items.SAND))),
                        new Door(moreSand, moreSand.west(), source(new ItemStack(Items.SAND))),
                        new Door(hatches.fluidIn(), hatches.fluidIn().west(), tank(ModFluids.THERMAL_BRINE.source().get())),
                        new Door(hatches.itemOut(), hatches.itemOut().east(), sink())),
                () -> plant.get().lot(), () -> plant.get().maxBatch(), WINDOW);
    }

    /** Mud from a tank, whatever its chunk has out into a store. */
    @GameTest(template = FIELD, timeoutTicks = 900)
    public static void drillingRigRunsOnItsOwnPass(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.DRILLING;
        int stop = ChemicalPlantBlockEntity.MAX_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
        Supplier<ChemicalPlantBlockEntity> plant = () -> (ChemicalPlantBlockEntity) rig.machine().get();
        multiblock(helper, "drilling_rig", rig.machine(), rig.place(),
                List.of(new Door(hatches.fluidIn(), hatches.fluidIn().west(), tank(ModFluids.DRILLING_MUD.source().get())),
                        new Door(hatches.itemOut(), hatches.itemOut().east(), sink())),
                () -> plant.get().lot(), () -> plant.get().maxBatch(), WINDOW);
    }

    /** The largest ring doubling Nether Stars, each half of the charge from a store of its own. */
    @GameTest(template = RING, timeoutTicks = 900)
    public static void particleColliderRunsOnItsOwnPass(GameTestHelper helper) {
        ChemicalRecipe.Kind kind = ChemicalRecipe.Kind.COLLIDING;
        int stop = ChemicalPlantBlockEntity.MAX_STOP;
        EnergyBalanceTests.Rig rig = EnergyBalanceTests.chemicalPlant(helper, CORNER, kind, stop);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, kind, stop);
        BlockPos metal = hatches.itemIn().above();
        Supplier<ChemicalPlantBlockEntity> plant = () -> (ChemicalPlantBlockEntity) rig.machine().get();
        multiblock(helper, "particle_collider", rig.machine(),
                () -> {
                    rig.place().run();
                    helper.setBlock(metal, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                },
                List.of(new Door(hatches.itemIn(), hatches.itemIn().north(), source(new ItemStack(Items.NETHER_STAR))),
                        new Door(metal, metal.north(), source(new ItemStack(ModItems.DARMSTADTIUM_INGOT.get()))),
                        new Door(hatches.itemOut(), hatches.itemOut().north(), sink())),
                () -> plant.get().lot(), () -> plant.get().maxBatch(), WINDOW);
    }

    /**
     * The tall box, coal, iron dust and blend each from a store of its own into a hatch of its
     * own, the steel out of a fourth. An operation is 300 ticks there, so the window is longer.
     */
    @GameTest(template = ARENA, timeoutTicks = 1800)
    public static void crudeBlastFurnaceRunsOnItsOwnPass(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.controllerPos(CORNER, 3);
        BlockPos coal = CORNER.offset(0, 1, 1);
        BlockPos dust = CORNER.offset(1, 1, 2);
        BlockPos blend = CORNER.offset(1, 3, 1);
        BlockPos outlet = CORNER.offset(2, 1, 1);
        multiblock(helper, "crude_blast_furnace",
                () -> EnergyBalanceTests.at(helper, controller, MachineBlockEntity.class),
                () -> {
                    MultiblockRigs.buildBox(helper, CORNER, ModBlocks.CRUDE_BLAST_FURNACE.get(),
                            ModBlocks.REFRACTORY_BRICKS.get(), 3, 4, 3, pos -> true);
                    for (BlockPos inlet : List.of(coal, dust, blend)) {
                        helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
                    }
                    helper.setBlock(outlet, ModBlocks.ITEM_OUTPUT_HATCH.get());
                },
                List.of(new Door(coal, coal.west(), source(new ItemStack(Items.COAL))),
                        new Door(dust, dust.south(), source(new ItemStack(ModItems.IRON_DUST.get()))),
                        new Door(blend, blend.above(), source(new ItemStack(ModItems.CALCITE_BLEND.get()))),
                        new Door(outlet, outlet.east(), sink())),
                null, null, 400);
    }

    /**
     * Its brine is a by-product, a millibucket a configured hundred thousand FE, and what the
     * hatches cannot hold is lost by design; what the reading asks is that the output hatch hands
     * it on by its own push as it comes.
     */
    @GameTest(template = ARENA, timeoutTicks = 900)
    public static void geothermalTapRunsOnItsOwnPass(GameTestHelper helper) {
        BlockPos tap = MultiblockRigs.tapPos(CORNER, 5, 5);
        BlockPos door = MultiblockRigs.capCentre(CORNER, 5, 5).east();
        multiblock(helper, "geothermal_tap",
                () -> EnergyBalanceTests.at(helper, tap, MachineBlockEntity.class),
                () -> {
                    HeatPockets.get(helper.getLevel()).set(new ChunkPos(helper.absolutePos(tap)),
                            EnergyBalanceTests.POCKET, EnergyBalanceTests.POCKET, helper.getLevel().getGameTime());
                    MultiblockRigs.buildTap(helper, CORNER, 5, 5, pos -> !pos.equals(door));
                    helper.setBlock(door, ModBlocks.FLUID_OUTPUT_HATCH.get());
                },
                List.of(new Door(door, door.east(), drain())),
                null, null, 400);
    }

    // ------------------------------------------------------------------ the stores

    /** Water into the top of a Stratum Tank and out at its foot, both by the hatches' own pass. */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void stratumTankRunsOnItsOwnPass(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 5);
        store(helper, "stratum_tank", rig, HatchKind.FLUID, tank(Fluids.WATER), drain(),
                () -> rig.tank().tank().stored(), 1_000);
    }

    /**
     * Cobblestone into the top of a Depot and out at its foot, both by the hatches' own pass. It
     * carries a name, so that it has one form only: a mod pack packs plain cobblestone, and the
     * sink would count a packed one as one.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void depotRunsOnItsOwnPass(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5);
        ItemStack stone = new ItemStack(Items.COBBLESTONE);
        stone.set(DataComponents.CUSTOM_NAME, Component.literal("Cobblestone"));
        for (int x = 0; x < 3; x++) {
            StoreRigs.crate(helper, rig.inside(x, 0, 0), ItemStack.EMPTY, 0);
        }
        store(helper, "depot", rig, HatchKind.ITEM, source(stone), sink(),
                () -> rig.depot().stock().holdings().stream().mapToLong(holding -> holding.count()).sum(), 64);
    }

    /**
     * A store between a full neighbour and an empty one. It never "works", so what is read is what
     * came through: at least {@code least} a tick, and drawn is handed on or still in the store.
     */
    private static void store(GameTestHelper helper, String name, StoreRigs.Store rig, HatchKind kind,
                              Object from, Object to, java.util.function.LongSupplier held, long least) {
        Door in = new Door(rig.crown(), rig.crown().above(), from);
        Door out = new Door(rig.floor(), rig.floor().east(), to);
        long stocked = in.held();
        helper.startSequence()
                .thenExecute(() -> {
                    ForeignInventories.install(helper, in.past(), from);
                    ForeignInventories.install(helper, out.past(), to);
                    rig.lay(kind);
                })
                .thenExecuteAfter(SETTLE, () -> {
                    held.getAsLong();
                    rig.hatch(in.hatch()).setAuto(true);
                    rig.hatch(out.hatch()).setAuto(true);
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    long drew = stocked - in.held();
                    long got = out.held();
                    ActualGenerators.LOGGER.info(String.format(Locale.ROOT,
                            "[balance] %-22s own  drew %,d past its input hatch, gave %,d past its output hatch and holds %,d after %d ticks",
                            name, drew, got, held.getAsLong(), WINDOW));
                    helper.assertValueEqual(got + held.getAsLong(), drew, name + ": what was given on and what it holds, of what it drew");
                    helper.assertTrue(got >= least * WINDOW, String.format(Locale.ROOT,
                            "%s gave %,d on in %d ticks by its hatches' own pass, under %,d a tick", name, got, WINDOW, least));
                })
                .thenSucceed();
    }

    /** A hatch, the block past its open face and the store that stands there. */
    private record Door(BlockPos hatch, BlockPos past, Object store) {
        long held() {
            return switch (store) {
                case ForeignInventories.DeepSlots slots -> slots.total();
                case ForeignInventories.Tanks tanks -> tanks.total();
                default -> throw new GameTestAssertException("no store " + store);
            };
        }

        boolean gives() {
            return store instanceof ForeignInventories.DeepSlots slots ? slots.givesOnly : ((ForeignInventories.Tanks) store).total() > 0;
        }
    }

    /**
     * The fitted multiblock with every door's store standing past it and every door set to go
     * out by itself; the lot it runs, where it has one, is written beside the reading.
     */
    private static void multiblock(GameTestHelper helper, String name, Supplier<? extends MachineBlockEntity> machine,
                                   Runnable build, List<Door> doors, IntSupplier lot, IntSupplier maxBatch, int window) {
        long[] stocked = new long[doors.size()];
        boolean[] source = new boolean[doors.size()];
        long[] lots = new long[2];
        Busy busy = new Busy();
        Straight straight = new Straight(helper, name);
        for (Door door : doors) {
            if (!door.gives()) {
                straight.watch(door.store() instanceof ForeignInventories.Tanks ? "fluid" : "item", door::store, () -> {
                    HatchBlockEntity hatch = EnergyBalanceTests.at(helper, door.hatch(), HatchBlockEntity.class);
                    return hatch.tank().getFluidAmount() + (long) WorldMachineRigs.count(hatch.items());
                });
            }
        }
        helper.startSequence()
                .thenExecute(() -> {
                    for (int i = 0; i < doors.size(); i++) {
                        Door door = doors.get(i);
                        ForeignInventories.install(helper, door.past(), door.store());
                        stocked[i] = door.held();
                        source[i] = door.gives();
                    }
                    EnergyBalanceTests.start(machine, build, true);
                    for (Door door : doors) {
                        EnergyBalanceTests.at(helper, door.hatch(), HatchBlockEntity.class).setAuto(true);
                    }
                })
                .thenExecuteFor(SETTLE, () -> hold(machine.get()))
                .thenExecute(() -> {
                    helper.assertTrue(((MultiblockControllerBlockEntity) machine.get()).structure() != null,
                            "the rig: " + name + " did not form");
                    EnergyBalanceTests.prime(machine.get());
                })
                .thenExecuteFor(window, () -> {
                    hold(machine.get());
                    busy.tick(machine.get());
                    straight.tick();
                    // Over the ticks a lot runs: the tick that delivers one has worked and holds none,
                    // and counted as a lot of nought it read every full lot as 92 %.
                    int running = lot == null ? 0 : lot.getAsInt();
                    if (running > 0) {
                        lots[0] += running;
                        lots[1]++;
                    }
                })
                .thenExecute(() -> {
                    long drawn = 0;
                    long handed = 0;
                    List<String> moved = new ArrayList<>();
                    for (int i = 0; i < doors.size(); i++) {
                        long change = doors.get(i).held() - stocked[i];
                        moved.add((source[i] ? "drew " + -change : "got " + change) + " past "
                                + EnergyBalanceTests.at(helper, doors.get(i).hatch(), HatchBlockEntity.class)
                                .getBlockState().getBlock().getName().getString());
                        helper.assertTrue(source[i] ? change < 0 : change > 0, String.format(Locale.ROOT,
                                "%s: the store past the hatch at %s %s by the hatch's own pass", name,
                                doors.get(i).hatch(), source[i] ? "gave nothing" : "got nothing"));
                        if (source[i]) {
                            drawn -= change;
                        } else {
                            handed += change;
                        }
                    }
                    double average = lots[1] == 0 ? 0 : lots[0] / (double) lots[1];
                    String lotNote = lot == null ? "" : String.format(Locale.ROOT,
                            ", lots of %.0f on average of %d", average, maxBatch.getAsInt());
                    verdict(helper, name, busy, "fitted, largest, " + String.join(", ", moved) + " in "
                            + (SETTLE + 1 + window) + " ticks" + lotNote, drawn, handed, "");
                    if (lot != null) {
                        helper.assertTrue(average >= PipeBenchmark.HELD * maxBatch.getAsInt(), String.format(Locale.ROOT,
                                "%s fitted ran lots of %.0f on average where it takes %d, fed by nothing but its "
                                        + "hatches' own pull (under %.0f %%): the pass has become the cap "
                                        + "(Movers.pullItems, HatchBlockEntity.autoTransfer)",
                                name, average, maxBatch.getAsInt(), PipeBenchmark.HELD * 100));
                    }
                    straight.leaveLittleRoom();
                })
                .thenWaitUntil(() -> {
                    hold(machine.get());
                    straight.waitForTheRest();
                })
                .thenExecute(straight::verdict)
                .thenSucceed();
    }

    private static void verdict(GameTestHelper helper, String name, Busy busy, String text,
                                long drawn, long handed, String what) {
        int interval = Math.max(1, ServerConfig.autoIoIntervalTicks());
        ActualGenerators.LOGGER.info(String.format(Locale.ROOT,
                "[balance] %-22s %-4s busy %3d%%   %s, a pass every %d ticks", name, "own",
                busy.percent(), text, interval));
        if (!what.isEmpty()) {
            helper.assertTrue(drawn > 0, name + " drew nothing from the store below it by its own pull");
            helper.assertTrue(handed > 0, name + " handed nothing to the store above it by its own push");
        }
        helper.assertTrue(busy.worked >= PipeBenchmark.HELD * busy.ticks, String.format(Locale.ROOT,
                "%s fitted worked on %d of %d ticks fed and emptied by nothing but its own pass (under %.0f %%): "
                        + "the pass has become the cap (MachineBlockEntity.hurryTransferIfSlotsAreTight, "
                        + "HatchBlockEntity.autoTransfer)",
                name, busy.worked, busy.ticks, PipeBenchmark.HELD * 100));
    }

    /** Half full, every tick: neither power nor room for it is what a reading here waits on. */
    static void hold(MachineBlockEntity machine) {
        machine.energyStorage().setEnergy(machine.energyStorage().capacity() / 2);
    }

    /** A drawer: one slot, deeper than any reading takes, a stack a call. */
    private static ForeignInventories.DeepSlots source(ItemStack item) {
        ForeignInventories.DeepSlots store = new ForeignInventories.DeepSlots(1, Long.MAX_VALUE / 4, true);
        store.with(0, item, DEEP);
        store.givesOnly = true;
        return store;
    }

    static ForeignInventories.DeepSlots sink() {
        return new ForeignInventories.DeepSlots(27, Long.MAX_VALUE / 4, false);
    }

    private static ForeignInventories.Tanks tank(Fluid fluid) {
        return new ForeignInventories.Tanks(TANK, new FluidStack(fluid, TANK));
    }

    static ForeignInventories.Tanks drain() {
        return new ForeignInventories.Tanks(TANK, FluidStack.EMPTY, FluidStack.EMPTY, FluidStack.EMPTY);
    }

    /**
     * Where a machine's products go, looked at after every tick and whenever that store is offered something: while the store past a
     * door has room, nothing lies in the slot or the tank behind that door. A pass that empties the slot on the tick it was filled
     * is seen by the second look alone. At the end the store has room for {@link #LAST} more, fewer than most machines make at once: it
     * gets those, and what it leaves of the same product is in the slot.
     */
    private static final class Straight {
        private static final int LAST = 3;

        private record Out(String what, Supplier<Object> store, LongSupplier kept) {
            long room() {
                return store.get() instanceof ForeignInventories.DeepSlots slots ? slots.room : ((ForeignInventories.Tanks) store.get()).room;
            }
        }

        private final GameTestHelper helper;
        private final String name;
        private final List<Out> outs = new ArrayList<>();
        private @Nullable String wrong;

        Straight(GameTestHelper helper, String name) {
            this.helper = helper;
            this.name = name;
        }

        void watch(String what, Supplier<Object> store, LongSupplier kept) {
            outs.add(new Out(what, store, kept));
        }

        void tick() {
            for (Out out : outs) {
                if (out.store().get() instanceof ForeignInventories.DeepSlots slots) {
                    slots.whenOffered = this::look;
                } else {
                    ((ForeignInventories.Tanks) out.store().get()).whenOffered = this::look;
                }
            }
            look();
        }

        private void look() {
            for (Out out : outs) {
                long kept = out.kept().getAsLong();
                if (wrong == null && kept > 0 && out.room() > 0) {
                    wrong = String.format(Locale.ROOT, "%s: %,d of its %s output lie in the machine while the store past it has room for %,d: "
                            + "a product goes out first and into the slot if that did not work (MachineBlockEntity.handOn)", name, kept, out.what(), out.room());
                }
            }
        }

        void leaveLittleRoom() {
            for (Out out : outs) {
                if (out.store().get() instanceof ForeignInventories.DeepSlots slots) {
                    slots.room = LAST;
                } else {
                    ((ForeignInventories.Tanks) out.store().get()).room = LAST;
                }
            }
        }

        void waitForTheRest() {
            tick();
            for (Out out : outs) {
                helper.assertValueEqual(out.room(), 0L, name + ": the last room in the store for its " + out.what() + " output");
                helper.assertTrue(out.kept().getAsLong() > 0, name + ": with the store full its " + out.what() + " output goes into its own slots");
            }
        }

        void verdict() {
            if (wrong != null) {
                throw new GameTestAssertException(wrong);
            }
        }
    }

    /** Ticks read and ticks the machine said it worked on. */
    private static final class Busy {
        int ticks;
        int worked;

        void tick(MachineBlockEntity machine) {
            ticks++;
            if (machine.isWorking()) {
                worked++;
            }
        }

        int percent() {
            return ticks == 0 ? 0 : 100 * worked / ticks;
        }
    }
}
