package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.MultiblockRigs.Fork;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.MachineItemHandler;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Requirement;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.ResonanceCrusherMenu;
import dev.symo.actualgenerators.processing.PlantShape;
import dev.symo.actualgenerators.processing.PlantShape.Part;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.CrushingRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.symo.actualgenerators.processing.LotMachineBlockEntity.MAX_STOP;
import static dev.symo.actualgenerators.processing.LotMachineBlockEntity.MIN_STOP;

/**
 * The Resonance Crusher: a tuning fork of three sizes, and the mechanic it is built around. A material has to be calibrated
 * once, on a single ore, before it is crushed properly and by the lot, and that calibration is worth carrying around.
 *
 * <p>What knowing a material is good for is not the same for all: an ore gives what its recipe says to the last dust, for less time
 * and FE, and of everything else one more comes loose now and then. That is random, so nothing here asserts an exact yield of it,
 * only that a lot pays between its plain yield and one more for each. A calibration pays the plain yield and nothing more, and
 * what the one-block machine of before held is there once.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ResonanceCrusherTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final String IRON_RECIPE = "actualgenerators:crushing/iron_ore";
    private static final String GOLD_RECIPE = "actualgenerators:crushing/gold_ore";
    private static final String COPPER_RECIPE = "actualgenerators:crushing/copper_ore";
    private static final String COAL_RECIPE = "actualgenerators:crushing/coal_ore";
    private static final String SAND_RECIPE = "actualgenerators:crushing/sand";
    /** FE the calibration of an ore is counted in, before upgrades, and what an ore costs once the crusher knows it: a quarter less. */
    private static final int AN_ORE = 2_000;
    private static final int A_KNOWN_ORE = 1_500;
    private static final Fork FORK = new Fork(new BlockPos(1, 1, 4), MIN_STOP);
    private static final Fork BESIDE = new Fork(new BlockPos(6, 1, 4), MIN_STOP);

    private ResonanceCrusherTests() {
    }

    // ------------------------------------------------------------------ the shape

    private record Drawn(int across, int tall, int deep, int operations, int casing, int coils, int gap) {
    }

    /** What the sheet of the fork counts beside the controller, size by size. */
    private static final List<Drawn> SHEET = List.of(new Drawn(3, 4, 1, 9, 6, 2, 3),
            new Drawn(5, 7, 1, 45, 14, 2, 18), new Drawn(7, 11, 3, 175, 137, 12, 81));

    /**
     * What the hologram, Build and the calculator lay at every size is the fork on the sheet, and the gap its crumbs fall in and
     * its hum comes from is the room between its prongs, all of it.
     */
    @GameTest(template = EMPTY)
    public static void everySizeOfTheForkHasTheBlocksOfItsSheet(GameTestHelper helper) {
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            MultiblockPlan plan = new Fork(BlockPos.ZERO, stop).plan();
            Structure box = plan.box();
            Map<Block, Integer> blocks = new HashMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                Block block = plan.blockAt(box, pos);
                if (block != null) {
                    blocks.merge(block, 1, Integer::sum);
                }
            }
            PlantShape shape = PlantShape.fork(stop);
            int gap = 0;
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, shape.across() - 1, shape.tall() - 1, shape.deep() - 1)) {
                gap += shape.partAt(pos.getX(), pos.getY(), pos.getZ()) == Part.INSIDE ? 1 : 0;
            }
            Drawn laid = new Drawn(box.sizeX(), box.sizeY(), box.sizeZ(), shape.operations(), blocks.remove(ModBlocks.MACHINE_CASING.get()),
                    blocks.remove(ModBlocks.MAGNET_COIL.get()), gap);
            helper.assertValueEqual(laid, SHEET.get(stop - 1), "the fork at size " + stop);
            helper.assertValueEqual(blocks, Map.of(plan.block(), 1), "and what else is in it at size " + stop);
        }
        helper.succeed();
    }

    /**
     * Every size facing every way: it stands, reads as its size and crushes what its size says; only its own coil at the foot of a prong,
     * and no heating coil of another grade; and nothing between the prongs.
     */
    @GameTest(template = FIELD, timeoutTicks = 800)
    public static void theForkStandsAtEverySizeFacingEveryWay(GameTestHelper helper) {
        GameTestSequence sequence = helper.startSequence();
        BlockPos controller = new BlockPos(11, 1, 11);
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            for (Rotation turn : Rotation.values()) {
                stands(helper, sequence, controller, stop, turn);
            }
        }
        sequence.thenSucceed();
    }

    private static void stands(GameTestHelper helper, GameTestSequence sequence, BlockPos controller, int stop, Rotation turn) {
        MultiblockPlan plan = new Fork(BlockPos.ZERO, stop).plan();
        Structure box = plan.box();
        PlantShape shape = PlantShape.fork(stop);
        Direction front = turn.rotate(Direction.NORTH);
        String what = "size " + stop + " facing " + front;
        Map<BlockPos, Block> laid = new HashMap<>();
        Map<Part, BlockPos> one = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
            BlockPos at = controller.offset(pos.rotate(turn));
            Block block = plan.blockAt(box, pos);
            Part part = shape.partAt(BlockPos.ZERO, Direction.NORTH, pos);
            if (block != null) {
                laid.put(at, block);
            }
            if (block != plan.block()) {
                one.putIfAbsent(part, at);
            }
        }
        sequence.thenExecute(() -> {
                    laid.forEach((pos, block) -> helper.setBlock(pos, block));
                    helper.setBlock(controller, plan.block().defaultBlockState().setValue(MultiblockControllerBlock.FACING, front));
                })
                .thenExecuteAfter(2, () -> {
                    ResonanceCrusherBlockEntity crusher = at(helper, controller);
                    helper.assertTrue(crusher.isFormed(), what + ": it stands");
                    helper.assertValueEqual(crusher.stop(), stop, what + ": and reads as that size");
                    helper.assertValueEqual(crusher.maxBatch(), SHEET.get(stop - 1).operations(), what + ": ores at a time");
                    BlockPos[] gap = crusher.gap();
                    helper.assertTrue(gap != null, what + ": a fork that stands has a gap");
                    for (BlockPos pos : BlockPos.betweenClosed(crusher.structure().min(), crusher.structure().max())) {
                        boolean inside = pos.getX() >= gap[0].getX() && pos.getX() <= gap[1].getX() && pos.getY() >= gap[0].getY()
                                && pos.getY() <= gap[1].getY() && pos.getZ() >= gap[0].getZ() && pos.getZ() <= gap[1].getZ();
                        helper.assertValueEqual(inside, crusher.requirementAt(crusher.structure().min(), crusher.structure().max(), pos)
                                == Requirement.INTERIOR, what + ": whether " + pos + " is between the prongs");
                    }
                    AABB room = AABB.encapsulatingFullBlocks(gap[0], gap[1]).deflate(0.1);
                    for (int crumb = 0; crumb < 300; crumb++) {
                        Vec3 from = ResonanceCrusherBlockEntity.crumb(gap, helper.getLevel().getRandom());
                        helper.assertTrue(room.contains(from), what + ": a crumb comes loose at " + from + " and not between the prongs, " + room);
                    }
                    helper.setBlock(one.get(Part.COIL), ModBlocks.CONSTANTAN_HEATING_COIL.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(at(helper, controller).isFormed(), what + ": another coil at the foot of a prong and it stands");
                    helper.setBlock(one.get(Part.COIL), ModBlocks.MACHINE_CASING.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(at(helper, controller).isFormed(), what + ": casing at the foot of a prong and it stands");
                    helper.setBlock(one.get(Part.COIL), ModBlocks.MAGNET_COIL.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(at(helper, controller).isFormed(), what + ": its own coil back in its place, it stands");
                    helper.setBlock(one.get(Part.INSIDE), Blocks.GLASS);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(at(helper, controller).isFormed(), what + ": glass between the prongs and it stands");
                    helper.setBlock(one.get(Part.INSIDE), Blocks.AIR);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(at(helper, controller).isFormed(), what + ": the gap free again, it stands");
                    laid.keySet().forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                });
    }

    /**
     * Hatches stand anywhere in the casing of the beam and of the prongs and nowhere in the coils, at every size: asked of every
     * place of it, laid by hand in one of each, and swapped in by a sneaking player, who is told where there is no place for one.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void hatchesStandInTheBeamAndTheProngsAndInNoCoil(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        GameTestSequence sequence = helper.startSequence();
        Block hatch = ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get();
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            Fork fork = new Fork(new BlockPos(2, 1, 2), stop);
            int foot = PlantShape.overTheBeam(stop);
            String what = "size " + stop;
            BlockPos prong = fork.far();
            BlockPos coil = fork.corner().above(foot);
            sequence.thenExecute(() -> fork.buildBare(helper))
                    .thenExecuteAfter(2, () -> {
                        ResonanceCrusherBlockEntity crusher = fork.crusher(helper);
                        helper.assertTrue(crusher.isFormed(), what + ": the rig: it stands");
                        Structure box = crusher.structure();
                        int places = 0;
                        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                            Requirement need = crusher.requirementAt(box.min(), box.max(), pos);
                            boolean coils = pos.getY() - box.min().getY() == foot && need != Requirement.INTERIOR;
                            helper.assertTrue(need != Requirement.SPECIAL || coils, what + ": no hatch has a place in the casing at " + pos);
                            helper.assertTrue(need != Requirement.SHELL || !coils, what + ": a hatch has a place in a coil, at " + pos);
                            places += need == Requirement.SHELL ? 1 : 0;
                        }
                        helper.assertValueEqual(places, SHEET.get(crusher.stop() - 1).casing() + 1, what + ": places of casing and controller");
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(hatch, 4));
                        LogicPadTests.rightClick(helper, player, coil, true);
                        helper.assertBlockPresent(ModBlocks.MAGNET_COIL.get(), coil);
                        helper.assertValueEqual(player.getMainHandItem().getCount(), 4, what + ": hatches in hand after a click on a coil");
                        for (BlockPos at : List.of(fork.itemIn(), fork.power(), prong)) {
                            LogicPadTests.rightClick(helper, player, at, true);
                            helper.assertBlockPresent(hatch, at);
                        }
                    })
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(fork.crusher(helper).isFormed(), what + ": it stands on with hatches in its beam and its prongs");
                        helper.setBlock(coil, hatch);
                    })
                    .thenExecuteAfter(2, () -> {
                        helper.assertFalse(fork.crusher(helper).isFormed(), what + ": a hatch at the foot of a prong and it stands");
                        fork.clear(helper);
                    });
        }
        sequence.thenExecute(() -> {
            List<String> told = LogicPadTests.heard(player);
            helper.assertValueEqual(told.stream().filter("message.actualgenerators.hatch.not_here"::equals).count(), (long) MAX_STOP,
                    "times the player was told a coil takes no hatch, of " + told);
        }).thenSucceed();
    }

    /** The room between the prongs is open to the sky: snow that falls into it, one layer or up to the brim, takes no crusher apart. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void snowBetweenTheProngsStopsNothing(GameTestHelper helper) {
        GameTestSequence sequence = helper.startSequence();
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            Fork fork = new Fork(new BlockPos(2, 1, 2), stop);
            String what = "size " + stop;
            sequence.thenExecute(() -> fork.buildBare(helper))
                    .thenExecuteAfter(2, () -> {
                        ResonanceCrusherBlockEntity crusher = fork.crusher(helper);
                        helper.assertTrue(crusher.isFormed(), what + ": the rig: it stands");
                        BlockPos[] gap = crusher.gap();
                        for (BlockPos pos : BlockPos.betweenClosed(gap[0], gap[1].atY(gap[0].getY()))) {
                            helper.getLevel().setBlockAndUpdate(pos, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + (pos.getX() & 7)));
                        }
                    })
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(fork.crusher(helper).isFormed(), what + ": it snowed between the prongs and it does not stand");
                        fork.clear(helper);
                    });
        }
        sequence.thenSucceed();
    }

    /**
     * A fork was built with Copper Heating Coils before it had a coil of its own. One that stands with them goes on: out of a save, in the
     * middle of a batch, at every size, and with coils of both kinds in it. Nothing asks for the old one any more: a fork that is made larger
     * is laid with its own, and every coil that stood before is there still or in the player's hands.
     */
    @GameTest(template = FIELD, timeoutTicks = 900, batch = "fork_of_heating_coils")
    public static void aForkOfHeatingCoilsGoesOnWorking(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-old-fork");
        player.setGameMode(GameType.SURVIVAL);
        Block old = ModBlocks.COPPER_HEATING_COIL.get();
        Block own = ModBlocks.MAGNET_COIL.get();
        GameTestSequence sequence = helper.startSequence();
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            Fork fork = new Fork(new BlockPos(8, 2, 4), stop);
            String what = "size " + stop;
            List<BlockPos> coils = new ArrayList<>();
            sequence.thenExecute(() -> {
                        fork.build(helper, MachineTier.NONE);
                        for (BlockPos pos : BlockPos.betweenClosed(fork.corner(), fork.far())) {
                            if (helper.getBlockState(pos).is(own)) {
                                coils.add(pos.immutable());
                                helper.setBlock(pos, old);
                            }
                        }
                        helper.assertValueEqual(coils.size(), SHEET.get(fork.stop() - 1).coils(), what + ": the rig: coils that are heating coils now");
                    })
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(fork.crusher(helper).isFormed(), what + ": a fork of heating coils does not stand");
                        fork.crusher(helper).applyLearned(List.of(SAND_RECIPE));
                        fork.power(helper);
                        fork.give(helper, new ItemStack(Items.GRAVEL, 9));
                    })
                    .thenExecuteAfter(10, () -> {
                        helper.assertValueEqual(fork.crusher(helper).lot(), 9, what + ": the rig: gravel in the batch");
                        Saves.reload(helper, fork.controller());
                    })
                    .thenExecuteAfter(3, () -> {
                        helper.assertTrue(fork.crusher(helper).isFormed(), what + ": out of a save a fork of heating coils does not stand");
                        helper.setBlock(coils.getFirst(), own);
                    })
                    .thenExecuteAfter(2, () -> helper.assertTrue(fork.crusher(helper).isFormed(), what + ": with coils of both kinds it does not stand"))
                    .thenWaitUntil(() -> {
                        int sand = count(fork.outlet(helper).items(), Items.SAND);
                        helper.assertTrue(sand >= 9 && sand <= 18, what + ": sand out of nine gravel: " + sand);
                    })
                    .thenExecute(() -> {
                        helper.setBlock(coils.getFirst(), old);
                        if (fork.stop() == MAX_STOP) {
                            fork.clear(helper);
                        }
                    });
            if (stop == MAX_STOP) {
                break;
            }
            int larger = stop + 1;
            sequence.thenExecuteAfter(2, () -> {
                    })
                    .thenWaitUntil(() -> helper.assertTrue(fork.crusher(helper).isFormed(), what + ": with its heating coil back it does not stand"))
                    .thenExecute(() -> {
                        player.getInventory().clearContent();
                        player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                        player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                        player.getInventory().add(new ItemStack(ModItems.MACHINE_CASING.get(), 64));
                        player.getInventory().add(new ItemStack(ModItems.MAGNET_COIL.get(), 64));
                        player.getInventory().add(new ItemStack(ModItems.COPPER_HEATING_COIL.get(), 1));
                        BlockPos at = helper.absolutePos(fork.controller());
                        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() - 1.5);
                        ResonanceCrusherBlockEntity crusher = fork.crusher(helper);
                        crusher.setPreviewSize(Extent.WIDTH, larger);
                        crusher.startRebuild(player);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(fork.crusher(helper).isFormed() && fork.crusher(helper).stop() == larger, what + ": not made larger yet, "
                            + LogicPadTests.heard(player)))
                    .thenExecute(() -> {
                        Map<Block, Integer> laid = new HashMap<>();
                        Structure box = fork.crusher(helper).structure();
                        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                            laid.merge(helper.getLevel().getBlockState(pos).getBlock(), 1, Integer::sum);
                        }
                        int kept = laid.getOrDefault(old, 0);
                        int handed = player.getInventory().countItem(ModItems.COPPER_HEATING_COIL.get());
                        helper.assertValueEqual(kept + handed, coils.size() + 1, what + ": heating coils in the larger fork and in hand, of those that stood and one carried");
                        helper.assertValueEqual(kept + laid.getOrDefault(own, 0), SHEET.get(larger - 1).coils(), what + ": coils of the larger fork, " + laid);
                        helper.assertTrue(handed >= 1, what + ": the heating coil in hand was laid");
                        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                            helper.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                        }
                    });
        }
        sequence.thenSucceed();
    }

    // ------------------------------------------------------------------ the work

    /**
     * A batch as large as a server's config allows is over in no time and still gets its share: each item of four million
     * rolled for one by one held the tick up for some 30 ms.
     */
    @GameTest(template = EMPTY)
    public static void theBonusOfAHugeBatchIsItsShare(GameTestHelper helper) {
        RandomSource random = RandomSource.create(42);
        for (int batch : new int[] {1, 54, 256, 257, 300, 4_097_000, Integer.MAX_VALUE}) {
            for (double chance : new double[] {0, 0.35, 1}) {
                int times = batch < 1_000 ? 4_000 : 40;
                double had = 0;
                long began = System.nanoTime();
                for (int time = 0; time < times; time++) {
                    int bonus = ResonanceCrusherBlockEntity.bonusRolls(random, batch, chance);
                    helper.assertTrue(bonus >= 0 && bonus <= batch, "a bonus of " + bonus + " for a batch of " + batch);
                    had += bonus;
                }
                long micros = (System.nanoTime() - began) / 1_000 / times;
                double share = had / times / batch;
                helper.assertTrue(Math.abs(share - chance) < 0.03, "a batch of " + batch + " at a chance of " + chance + " got " + share);
                helper.assertTrue(micros < 2_000, "a batch of " + batch + " took " + micros + " microseconds");
            }
        }
        helper.succeed();
    }

    /**
     * The whole loop: of twenty ores the first is calibrated alone, in four times the time, for its two of dust; after it the
     * crusher knows the material and takes nine at a time, in a quarter less than the plain time, for two each and not one more.
     * The whole costs the calibration and 1,500 FE an ore, which is what it took out of a buffer that was filled once.
     */
    @GameTest(template = ARENA, timeoutTicks = 1000)
    public static void theFirstOreIsCalibratedAloneAndTheRestGoesByTheLot(GameTestHelper helper) {
        int plain = 100;
        int known = 75;
        int multiplier = ResonanceCrusherBlockEntity.calibrationMultiplier();
        long[] full = new long[1];
        helper.startSequence()
                .thenExecute(() -> FORK.build(helper, MachineTier.NETHERITE))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(FORK.crusher(helper).isFormed(), "the rig: the fork stands with its hatches");
                    FORK.power(helper);
                    full[0] = FORK.crusher(helper).energyStorage().stored();
                    FORK.give(helper, new ItemStack(Items.IRON_ORE, 20));
                })
                .thenExecuteAfter(3, () -> {
                    ResonanceCrusherBlockEntity crusher = FORK.crusher(helper);
                    helper.assertValueEqual(crusher.lot(), 1, "ores in the first lot of a material the crusher does not know");
                    helper.assertValueEqual(crusher.duration(), plain * multiplier, "ticks of that lot");
                    helper.assertFalse(crusher.isTuned(), "the crusher knows the frequency before the first ore is through");
                    helper.assertTrue(crusher.frequency() > 0, "the frequency it works out is told");
                    MachineFrameworkTests.assertWindowFits(helper, FORK.controller(), "resonance_crusher calibrating");
                    helper.assertValueEqual(count(FORK.inlet(helper).items(), Items.IRON_ORE), 19, "ores still in the hatch");
                })
                .thenWaitUntil(() -> helper.assertTrue(FORK.crusher(helper).learned().contains(IRON_RECIPE), "the calibration is not through"))
                .thenExecute(() -> helper.assertValueEqual(dust(helper, FORK), 2, "dust out of the calibrated ore"))
                .thenExecuteAfter(3, () -> {
                    ResonanceCrusherBlockEntity crusher = FORK.crusher(helper);
                    helper.assertValueEqual(crusher.lot(), 9, "ores in a lot of a material it knows");
                    helper.assertValueEqual(crusher.duration(), known, "ticks of that lot");
                    helper.assertTrue(crusher.isTuned(), "and it says that it knows it");
                    MachineFrameworkTests.assertWindowFits(helper, FORK.controller(), "resonance_crusher tuned");
                    String says = WindowSays.wrong(helper.getLevel(), helper.absolutePos(FORK.controller()));
                    helper.assertTrue(says == null, "its window while a lot runs: " + says);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(FORK.crusher(helper).lot() == 0, "a lot runs");
                    helper.assertTrue(count(FORK.inlet(helper).items(), Items.IRON_ORE) == 0, "ore is left");
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(dust(helper, FORK), 40, "dust of one calibrated ore and nineteen more");
                    long spent = full[0] - FORK.crusher(helper).energyStorage().stored();
                    helper.assertValueEqual(spent, (long) AN_ORE * multiplier + A_KNOWN_ORE * 19L, "FE for the calibration and the nineteen after it");
                })
                .thenSucceed();
    }

    /** What a crusher made of a lot, and the FE it took. */
    private record Crushed(int made, long spent) {
    }

    /**
     * Every recipe there is, crushed by the real thing: once to learn it, for the plain yield in four times the time, and then nine at
     * once. Of an ore nine give nine times what the recipe says, for a quarter less FE; of everything else they cost what the recipe
     * says and give up to one more each. The line in the window that says what knowing it is good for tells the two apart.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void knowingAnOreSavesPowerAndKnowingAnythingElseGivesMore(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> FORK.build(helper, MachineTier.NETHERITE))
                .thenExecuteAfter(2, () -> {
                    int multiplier = ResonanceCrusherBlockEntity.calibrationMultiplier();
                    int batch = 9;
                    int extra = 0;
                    int ores = 0;
                    int others = 0;
                    List<String> wrong = new ArrayList<>();
                    for (RecipeHolder<CrushingRecipe> holder : helper.getLevel().getRecipeManager().getAllRecipesFor(ModRecipes.CRUSHING.get())) {
                        CrushingRecipe recipe = holder.value();
                        int says = recipe.result().getCount();
                        long plain = 20L * (recipe.ticks() > 0 ? recipe.ticks() : 100);
                        long known = recipe.ore() ? plain * 3 / 4 : plain;
                        Crushed first = crush(helper, recipe, 1, "gui.actualgenerators.crusher.calibrating.hint");
                        Crushed then = crush(helper, recipe, batch, "gui.actualgenerators.crusher.tuned." + (recipe.ore() ? "ore" : "other"));
                        int more = then.made() - batch * says;
                        if (!first.equals(new Crushed(says, plain * multiplier)) || then.spent() != known * batch
                                || more < 0 || more > (recipe.ore() ? 0 : batch)) {
                            wrong.add(holder.id() + " gives " + says + " for " + plain + " FE; to learn it gave and took " + first + ", nine of it " + then);
                        }
                        extra += recipe.ore() ? 0 : more;
                        ores += recipe.ore() ? 1 : 0;
                        others += recipe.ore() ? 0 : 1;
                    }
                    helper.assertTrue(wrong.isEmpty(), "what " + wrong.size() + " recipes give and take: " + String.join("; ", wrong));
                    helper.assertTrue(ores >= 24 && others >= 15, "the rig: " + ores + " ores and " + others + " other things");
                    helper.assertTrue(extra > 0, "knowing what is no ore shook nothing more loose of " + others + " things, nine of each");
                })
                .thenSucceed();
    }

    /** Crushes so many times what a recipe takes, all within this tick, and looks at what the window says of it as the first tick of it is through. */
    private static Crushed crush(GameTestHelper helper, CrushingRecipe recipe, int times, String says) {
        ResonanceCrusherBlockEntity crusher = FORK.crusher(helper);
        MachineItemHandler in = FORK.inlet(helper).items();
        MachineItemHandler out = FORK.outlet(helper).items();
        in.setStackInSlot(0, recipe.input().getItems()[0].copyWithCount(Math.max(1, recipe.inputCount()) * times));
        ResonanceCrusherMenu window = new ResonanceCrusherMenu(1, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), crusher);
        long spent = 0;
        crusher.wake();
        for (int tick = 0; tick == 0 || crusher.lot() > 0; tick++) {
            helper.assertTrue(tick < 10_000, "the rig: " + recipe.result() + " is never through, the crusher says " + crusher.halt());
            crusher.energyStorage().setEnergy(crusher.energyStorage().capacity());
            long before = crusher.energyStorage().stored();
            crusher.serverTick(helper.getLevel(), crusher.getBlockPos(), crusher.getBlockState());
            spent += before - crusher.energyStorage().stored();
            if (tick == 0) {
                helper.assertValueEqual(crusher.lot(), times, "the rig: in the lot that makes " + recipe.result());
                helper.assertTrue(window.whatTuningDoes() != null && window.whatTuningDoes().getContents() instanceof TranslatableContents line
                        && line.getKey().equals(says), "what the window says of " + recipe.result() + ": " + window.whatTuningDoes() + " and not " + says);
            }
        }
        int made = count(out, recipe.result().getItem());
        for (int slot = 0; slot < out.getSlots(); slot++) {
            out.setStackInSlot(slot, ItemStack.EMPTY);
        }
        helper.assertValueEqual(count(in, recipe.input().getItems()[0].getItem()), 0, "the rig: left in the hatch of " + recipe.result());
        return new Crushed(made, spent);
    }

    /**
     * The ores of a metal are the recipes that take an ore, its raw metal or a block of that and give a dust there is an ingot of. Each
     * metal has all three, and a raw one is worth the same and takes the same power alone and as a block of nine.
     */
    @GameTest(template = EMPTY)
    public static void threeRawOreGiveFourDustAndABlockOfItAsMuch(GameTestHelper helper) {
        List<TagKey<Item>> asOre = List.of(Tags.Items.ORES, Tags.Items.RAW_MATERIALS);
        Map<Item, Map<String, CrushingRecipe>> metals = new HashMap<>();
        List<String> wrong = new ArrayList<>();
        for (RecipeHolder<CrushingRecipe> holder : helper.getLevel().getRecipeManager().getAllRecipesFor(ModRecipes.CRUSHING.get())) {
            CrushingRecipe recipe = holder.value();
            ItemStack takes = recipe.input().getItems()[0];
            boolean block = takes.getTags().anyMatch(tag -> tag.location().getPath().startsWith("storage_blocks/raw_"));
            boolean ofAMetal = recipe.result().getTags().map(tag -> tag.location().getPath()).filter(path -> path.startsWith("dusts/"))
                    .anyMatch(path -> !helper.getLevel().registryAccess().registryOrThrow(Registries.ITEM)
                            .getTag(ModTags.Items.common("ingots/" + path.substring(6))).map(HolderSet.Named::size).orElse(0).equals(0));
            boolean ore = ofAMetal && (block || asOre.stream().anyMatch(takes::is));
            if (ore != recipe.ore()) {
                wrong.add(holder.id() + " is " + (ore ? "an ore" : "no ore") + " and its recipe says otherwise");
            }
            if (ore) {
                metals.computeIfAbsent(recipe.result().getItem(), dust -> new HashMap<>())
                        .put(block ? "block" : takes.is(Tags.Items.ORES) ? "ore" : "raw", recipe);
            }
        }
        metals.forEach((dust, ways) -> {
            if (ways.size() != 3) {
                wrong.add(dust + " comes of " + ways.keySet());
                return;
            }
            CrushingRecipe raw = ways.get("raw");
            CrushingRecipe block = ways.get("block");
            CrushingRecipe ore = ways.get("ore");
            List<Integer> gives = List.of(raw.inputCount(), raw.result().getCount(), block.inputCount(), block.result().getCount(),
                    ore.inputCount(), ore.result().getCount());
            if (!gives.equals(List.of(3, 4, 1, 12, 1, dust == ModItems.COPPER_DUST.get() ? 5 : 2))) {
                wrong.add(dust + " of raw ore, a block of it and an ore: " + gives);
            }
            if (ResonanceCrusherBlockEntity.plainTicks(block) != 3 * ResonanceCrusherBlockEntity.plainTicks(raw)) {
                wrong.add(dust + ": a block of raw ore takes " + ResonanceCrusherBlockEntity.plainTicks(block) + " ticks and three raw "
                        + ResonanceCrusherBlockEntity.plainTicks(raw));
            }
        });
        helper.assertTrue(wrong.isEmpty(), "ores: " + wrong);
        helper.assertTrue(metals.size() >= 8, "the rig: metals with an ore, " + metals.keySet());
        helper.succeed();
    }

    /**
     * A material the crusher does not know goes first, one ore of it, however much there is of the others; and when it knows them
     * all, the one it can take the most of, whatever lies in the first slot.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void whatItDoesNotKnowGoesFirstAndThenWhatThereIsMostOf(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    FORK.build(helper, MachineTier.NETHERITE);
                    BESIDE.build(helper, MachineTier.NETHERITE);
                })
                .thenExecuteAfter(2, () -> {
                    FORK.crusher(helper).applyLearned(List.of(IRON_RECIPE, GOLD_RECIPE));
                    BESIDE.crusher(helper).applyLearned(List.of(IRON_RECIPE, GOLD_RECIPE, COPPER_RECIPE));
                    for (Fork fork : List.of(FORK, BESIDE)) {
                        fork.power(helper);
                        IItemHandler slots = fork.inlet(helper).items();
                        slots.insertItem(0, new ItemStack(Items.GOLD_ORE, 3), false);
                        slots.insertItem(1, new ItemStack(Items.IRON_ORE, 6), false);
                        slots.insertItem(2, new ItemStack(Items.COPPER_ORE, 2), false);
                    }
                })
                .thenExecuteAfter(3, () -> {
                    ResonanceCrusherBlockEntity learning = FORK.crusher(helper);
                    helper.assertTrue(learning.crushing().is(Items.COPPER_ORE), "a crusher that knows iron and gold is at " + learning.crushing());
                    helper.assertValueEqual(learning.lot(), 1, "ores it takes of what it does not know");
                    ResonanceCrusherBlockEntity knowing = BESIDE.crusher(helper);
                    helper.assertTrue(knowing.crushing().is(Items.IRON_ORE), "a crusher that knows all three is at " + knowing.crushing());
                    helper.assertValueEqual(knowing.lot(), 6, "ores it takes of what there is most of");
                })
                .thenSucceed();
    }

    /**
     * Three materials that never run out take turns, and a few ores of a fourth are through before long: with the largest batch
     * always first, and always the same of several as large, one endless material would keep all the others waiting.
     */
    @GameTest(template = ARENA, timeoutTicks = 700)
    public static void noMaterialWaitsForAnotherThatNeverRunsOut(GameTestHelper helper) {
        List<Item> endless = List.of(Items.IRON_ORE, Items.GOLD_ORE, Items.COPPER_ORE);
        Map<Item, Integer> crushed = new HashMap<>();
        helper.startSequence()
                .thenExecute(() -> FORK.build(helper, MachineTier.NETHERITE))
                .thenExecuteAfter(2, () -> {
                    ResonanceCrusherBlockEntity crusher = FORK.crusher(helper);
                    crusher.applyLearned(List.of(IRON_RECIPE, GOLD_RECIPE, COPPER_RECIPE, COAL_RECIPE));
                    crusher.upgradeInventory().setStackInSlot(UpgradeType.SPEED.ordinal(), new ItemStack(ModItems.SPEED_UPGRADE.get(),
                            crusher.upgradeInventory().getSlotLimit(UpgradeType.SPEED.ordinal())));
                    for (Item ore : endless) {
                        FORK.give(helper, new ItemStack(ore, 64));
                    }
                    FORK.give(helper, new ItemStack(Items.COAL_ORE, 2));
                })
                .thenExecuteFor(600, () -> {
                    FORK.power(helper);
                    IItemHandler slots = FORK.inlet(helper).items();
                    for (int slot = 0; slot < slots.getSlots(); slot++) {
                        ItemStack there = slots.getStackInSlot(slot);
                        if (endless.contains(there.getItem())) {
                            crushed.merge(there.getItem(), 64 - there.getCount(), Integer::sum);
                            slots.insertItem(slot, there.copyWithCount(64 - there.getCount()), false);
                        }
                    }
                    IItemHandler out = FORK.outlet(helper).items();
                    for (int slot = 0; slot < out.getSlots(); slot++) {
                        out.extractItem(slot, Integer.MAX_VALUE, false);
                    }
                })
                .thenExecute(() -> {
                    int all = crushed.values().stream().mapToInt(Integer::intValue).sum();
                    helper.assertTrue(all >= 12 * 9, "the rig: ores of the endless three crushed, " + crushed);
                    helper.assertValueEqual(count(FORK.inlet(helper).items(), Items.COAL_ORE), 0, "coal ores still waiting beside three endless ores");
                    int most = endless.stream().mapToInt(ore -> crushed.getOrDefault(ore, 0)).max().orElseThrow();
                    int least = endless.stream().mapToInt(ore -> crushed.getOrDefault(ore, 0)).min().orElseThrow();
                    helper.assertTrue(least > 0 && most - least <= 2 * 9, "three endless ores were crushed unevenly: " + crushed);
                })
                .thenSucceed();
    }

    /**
     * The room in the output hatches is the limit: a tuned crusher may shake one more loose from every ore, and a lot is no larger
     * than what would have room if it did from all of them. With room for ten that is three coal ores of two each; with room for two it
     * waits, takes nothing and says so. Of iron ore, which gives no more than it says, five go into the same room, and one where two fit.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aLotIsNeverLargerThanTheRoomForItAndItsBonus(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    FORK.build(helper, MachineTier.NONE);
                    BESIDE.build(helper, MachineTier.NONE);
                })
                .thenExecuteAfter(2, () -> waitsForRoom(helper, Items.COAL_ORE, Items.COAL))
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(FORK.crusher(helper).lot(), 3, "coal ores in a lot with room for ten");
                    // No second lot after it.
                    FORK.inlet(helper).items().setStackInSlot(0, ItemStack.EMPTY);
                    ResonanceCrusherBlockEntity full = BESIDE.crusher(helper);
                    helper.assertValueEqual(full.lot(), 0, "coal ores in a lot with room for two");
                    helper.assertValueEqual(full.halt(), Halt.NO_ROOM, "what it says it waits for");
                    helper.assertValueEqual(count(BESIDE.inlet(helper).items(), Items.COAL_ORE), 9, "its ore is still in the hatch");
                })
                .thenExecuteFor(110, () -> FORK.power(helper))
                .thenExecute(() -> {
                    int made = count(FORK.outlet(helper).items(), Items.COAL) - 54;
                    helper.assertTrue(made >= 6 && made <= 9, "coal of three ores: " + made);
                })
                .thenExecute(() -> waitsForRoom(helper, Items.IRON_ORE, ModItems.IRON_DUST.get()))
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(FORK.crusher(helper).lot(), 5, "iron ores in a lot with room for ten of dust");
                    helper.assertValueEqual(BESIDE.crusher(helper).lot(), 1, "iron ores in a lot with room for two of dust");
                })
                .thenExecuteFor(90, () -> FORK.power(helper))
                .thenExecute(() -> helper.assertValueEqual(dust(helper, FORK), 64, "dust where there was room for ten"))
                .thenSucceed();
    }

    /** Both forks know an ore, have nine of it, and room for ten and for two of what it gives. */
    private static void waitsForRoom(GameTestHelper helper, Item ore, Item gives) {
        for (Fork fork : List.of(FORK, BESIDE)) {
            fork.crusher(helper).applyLearned(List.of(IRON_RECIPE, COAL_RECIPE));
            fork.power(helper);
            MachineItemHandler in = fork.inlet(helper).items();
            MachineItemHandler out = fork.outlet(helper).items();
            for (int slot = 0; slot < out.getSlots(); slot++) {
                out.setStackInSlot(slot, slot == 0 ? new ItemStack(gives, fork == FORK ? 54 : 62) : new ItemStack(Items.DIRT, 64));
            }
            for (int slot = 0; slot < in.getSlots(); slot++) {
                in.setStackInSlot(slot, slot == 0 ? new ItemStack(ore, 9) : ItemStack.EMPTY);
            }
            fork.crusher(helper).wake();
        }
    }

    /** What is put in while a lot runs waits for the next one: the lot was paid for as it began. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void anOperationCrushesTheBatchItStartedWith(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> FORK.build(helper, MachineTier.NONE))
                .thenExecuteAfter(2, () -> {
                    FORK.crusher(helper).applyLearned(List.of(IRON_RECIPE));
                    FORK.power(helper);
                    FORK.give(helper, new ItemStack(Items.IRON_ORE));
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(FORK.crusher(helper).lot(), 1, "the rig: one ore is under way");
                    FORK.give(helper, new ItemStack(Items.IRON_ORE, 7));
                })
                .thenExecuteAfter(20, () -> helper.assertValueEqual(FORK.crusher(helper).lot(), 1, "ores in the lot after seven more came"))
                .thenWaitUntil(() -> helper.assertTrue(dust(helper, FORK) > 0, "the lot is not through"))
                .thenExecute(() -> {
                    helper.assertValueEqual(dust(helper, FORK), 2, "dust of one ore");
                    helper.assertValueEqual(count(FORK.inlet(helper).items(), Items.IRON_ORE), 7, "ores that wait for the next lot");
                })
                .thenSucceed();
    }

    /**
     * A lot keeps its progress, and the crusher what it is at, through a chunk unload and load: a long calibration under a player
     * who walks away and back never finished.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void anOperationKeepsItsProgressThroughAReload(GameTestHelper helper) {
        double[] before = new double[1];
        int[] frequency = new int[1];
        helper.startSequence()
                .thenExecute(() -> FORK.build(helper, MachineTier.NONE))
                .thenExecuteAfter(2, () -> {
                    FORK.power(helper);
                    FORK.give(helper, new ItemStack(Items.COBBLESTONE, 4));
                })
                .thenExecuteAfter(60, () -> {
                    before[0] = FORK.crusher(helper).progressFraction();
                    frequency[0] = FORK.crusher(helper).frequency();
                    helper.assertTrue(before[0] > 0.1 && frequency[0] > 0, "the rig: the cobble is well under way, " + before[0]);
                    Saves.reload(helper, FORK.controller());
                })
                .thenExecuteAfter(3, () -> {
                    ResonanceCrusherBlockEntity crusher = FORK.crusher(helper);
                    helper.assertTrue(crusher.progressFraction() >= before[0], "a reload keeps the progress: " + before[0] + " before, "
                            + crusher.progressFraction() + " three ticks after");
                    helper.assertValueEqual(crusher.lot(), 1, "ores in the lot after a reload");
                    helper.assertValueEqual(crusher.frequency(), frequency[0], "the frequency it is at after a reload");
                })
                .thenSucceed();
    }

    /**
     * Without power a lot waits and loses nothing; broken in the middle of its work, or of a calibration, a crusher gives back every
     * ore it took and not one dust, which no FE has paid for.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aCrusherBrokenWhileItWorksGivesTheOreBackAndNoDust(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    FORK.build(helper, MachineTier.NONE);
                    BESIDE.build(helper, MachineTier.NONE);
                })
                .thenExecuteAfter(2, () -> {
                    FORK.crusher(helper).applyLearned(List.of(IRON_RECIPE));
                    for (Fork fork : List.of(FORK, BESIDE)) {
                        fork.crusher(helper).energyStorage().setEnergy(0);
                        fork.give(helper, new ItemStack(Items.IRON_ORE, 12));
                    }
                })
                .thenExecuteAfter(5, () -> {
                    ResonanceCrusherBlockEntity crusher = FORK.crusher(helper);
                    helper.assertValueEqual(crusher.lot(), 9, "ores a crusher without power has taken");
                    helper.assertTrue(crusher.progressFraction() == 0 && crusher.halt() == Halt.NO_POWER,
                            "and it waits for power, at " + crusher.progressFraction() + " and saying " + crusher.halt());
                })
                .thenExecuteFor(60, () -> {
                    FORK.power(helper);
                    BESIDE.power(helper);
                })
                .thenExecute(() -> {
                    for (Fork fork : List.of(FORK, BESIDE)) {
                        ResonanceCrusherBlockEntity crusher = fork.crusher(helper);
                        int took = fork == FORK ? 9 : 1;
                        helper.assertTrue(crusher.progressFraction() > 0, "the rig: it works");
                        helper.assertValueEqual(crusher.lot(), took, "the rig: ores in the lot");
                        helper.destroyBlock(fork.controller());
                        helper.assertValueEqual(takeUp(helper, fork.controller(), Items.IRON_ORE), took, "ores a crusher gives back that was broken over "
                                + (fork == FORK ? "a lot" : "a calibration"));
                        helper.assertValueEqual(takeUp(helper, fork.controller(), ModItems.IRON_DUST.get()), 0, "dust it gives for them");
                        helper.assertValueEqual(count(fork.inlet(helper).items(), Items.IRON_ORE), 12 - took, "ores still in the hatch");
                    }
                })
                .thenSucceed();
    }

    /**
     * What falls between the prongs is a picture of what is crushed, and a client is told of it once a material and not once a
     * lot: one that read the block as it was sent sees the ore of the first lot, and nothing more is sent for the second.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aClientIsToldWhatIsCrushedOnceAMaterial(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(FORK.controller());
        helper.startSequence()
                .thenExecute(() -> FORK.build(helper, MachineTier.NONE))
                .thenExecuteAfter(2, () -> {
                    FORK.crusher(helper).applyLearned(List.of(IRON_RECIPE, GOLD_RECIPE));
                    FORK.power(helper);
                    FORK.give(helper, new ItemStack(Items.IRON_ORE, 20));
                })
                .thenExecuteAfter(4, () -> {
                    ResonanceCrusherBlockEntity seen = new ResonanceCrusherBlockEntity(at, level.getBlockState(at));
                    seen.setLevel(level);
                    seen.handleUpdateTag(FORK.crusher(helper).getUpdateTag(level.registryAccess()), level.registryAccess());
                    helper.assertTrue(seen.crushing().is(Items.IRON_ORE), "what a client sees falling: " + seen.crushing());
                })
                .thenWaitUntil(() -> helper.assertTrue(count(FORK.inlet(helper).items(), Items.IRON_ORE) == 2, "the second lot has not begun"))
                .thenExecute(() -> helper.assertFalse(Told.queued(helper, at), "a second lot of the same ore sends the block again"))
                .thenWaitUntil(() -> helper.assertTrue(FORK.crusher(helper).lot() == 0, "the ore is not through"))
                .thenExecute(() -> {
                    FORK.power(helper);
                    FORK.give(helper, new ItemStack(Items.GOLD_ORE, 2));
                })
                .thenWaitUntil(() -> helper.assertTrue(FORK.crusher(helper).lot() == 2, "the gold has not begun"))
                .thenExecute(() -> {
                    ResonanceCrusherBlockEntity seen = new ResonanceCrusherBlockEntity(at, level.getBlockState(at));
                    seen.setLevel(level);
                    seen.handleUpdateTag(FORK.crusher(helper).getUpdateTag(level.registryAccess()), level.registryAccess());
                    helper.assertTrue(seen.crushing().is(Items.GOLD_ORE), "what a client sees falling after the gold came: " + seen.crushing());
                })
                .thenSucceed();
    }

    /** It hums between its prongs, at every size: the middle of the whole, where every structure is heard from, lies in the gap. */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void itHumsBetweenItsProngs(GameTestHelper helper) {
        GameTestSequence sequence = helper.startSequence();
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            Fork fork = new Fork(new BlockPos(2, 1, 2), stop);
            String what = "size " + stop;
            sequence.thenExecute(() -> fork.buildBare(helper))
                    .thenExecuteAfter(2, () -> {
                        ResonanceCrusherBlockEntity crusher = fork.crusher(helper);
                        helper.assertTrue(crusher.isFormed(), what + ": the rig: it stands");
                        BlockPos[] gap = crusher.gap();
                        AABB between = AABB.encapsulatingFullBlocks(gap[0], gap[1]);
                        helper.assertTrue(between.contains(crusher.soundPlace().at()), what + ": it is heard from " + crusher.soundPlace().at()
                                + ", and between its prongs is " + between);
                        fork.clear(helper);
                    });
        }
        sequence.thenSucceed();
    }

    /** A pack's recipe may crush a bucketful: the bucket comes back as out of a crafting grid, with the dust. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "crushes_a_bucketful")
    public static void aBucketThatIsCrushedComesBackEmpty(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeManager real = level.getRecipeManager();
        RecipeManager with = new RecipeManager(level.registryAccess());
        List<RecipeHolder<?>> recipes = new ArrayList<>(real.getRecipes());
        recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "a_packs_bucketful"),
                new CrushingRecipe(Ingredient.of(Items.LAVA_BUCKET), 1, new ItemStack(Items.OBSIDIAN), 5, false)));
        with.replaceRecipes(recipes);
        Reload.swap(level.getServer(), with);
        helper.startSequence()
                .thenExecute(() -> FORK.build(helper, MachineTier.NONE))
                .thenExecuteAfter(2, () -> {
                    FORK.power(helper);
                    FORK.give(helper, new ItemStack(Items.LAVA_BUCKET));
                })
                .thenExecuteAfter(60, () -> {
                    Reload.swap(level.getServer(), real);
                    IItemHandler out = FORK.outlet(helper).items();
                    helper.assertValueEqual(count(out, Items.OBSIDIAN), 1, "the rig: obsidian out of the crushed lava");
                    helper.assertValueEqual(count(out, Items.BUCKET), 1, "empty buckets beside it");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ what it has learned

    /**
     * What a crusher has learned leaves with it on its item, whichever way it comes off, and is
     * there again where it is placed: the calibration is done once. Two that
     * know the same, learned in another order, are one stack.
     */
    @GameTest(template = ARENA)
    public static void aCrusherTakenUpStillKnowsItsMaterials(GameTestHelper helper) {
        BlockPos under = new BlockPos(2, 1, 2);
        BlockPos spot = under.above();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.setBlock(under, Blocks.STONE);
        List<ItemStack> taken = new ArrayList<>();
        for (boolean wrench : new boolean[]{false, true}) {
            String how = wrench ? "a wrench" : "a pickaxe";
            helper.setBlock(spot, ModBlocks.RESONANCE_CRUSHER.get());
            at(helper, spot).applyLearned(wrench ? List.of(GOLD_RECIPE, IRON_RECIPE) : List.of(IRON_RECIPE, GOLD_RECIPE));
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, wrench ? ModItems.WRENCH.toStack() : new ItemStack(Items.NETHERITE_PICKAXE));
            ItemStack crusher = ItemStack.EMPTY;
            if (wrench) {
                LogicPadTests.rightClick(helper, player, spot, true);
                for (ItemStack stack : player.getInventory().items) {
                    crusher = stack.is(ModBlocks.RESONANCE_CRUSHER.get().asItem()) ? stack.copy() : crusher;
                }
            } else {
                player.gameMode.destroyBlock(helper.absolutePos(spot));
                for (ItemEntity entity : helper.getEntities(EntityType.ITEM, spot, 3)) {
                    crusher = entity.getItem().is(ModBlocks.RESONANCE_CRUSHER.get().asItem()) ? entity.getItem().copy() : crusher;
                    entity.discard();
                }
            }
            helper.assertBlockPresent(Blocks.AIR, spot);
            helper.assertTrue(!crusher.isEmpty(), "the rig: " + how + " hands over the crusher");
            taken.add(crusher.copy());

            player.setItemInHand(InteractionHand.MAIN_HAND, crusher);
            LogicPadTests.rightClick(helper, player, under, false);
            helper.assertValueEqual(at(helper, spot).learned().stream().sorted().toList(), List.of(GOLD_RECIPE, IRON_RECIPE),
                    "what a crusher taken up with " + how + " and placed back knows");
            helper.setBlock(spot, Blocks.AIR);
        }
        helper.assertTrue(ItemStack.isSameItemSameComponents(taken.get(0), taken.get(1)),
                "two crushers that know the same are one stack: " + taken.get(0).getComponentsPatch() + " and "
                        + taken.get(1).getComponentsPatch());
        helper.setBlock(spot, ModBlocks.RESONANCE_CRUSHER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
        player.gameMode.destroyBlock(helper.absolutePos(spot));
        for (ItemEntity entity : helper.getEntities(EntityType.ITEM, spot, 3)) {
            helper.assertTrue(ItemStack.isSameItemSameComponents(entity.getItem(), ModBlocks.RESONANCE_CRUSHER.toStack()),
                    "a crusher that learned nothing drops as a fresh one: " + entity.getItem().getComponentsPatch());
            entity.discard();
        }
        helper.succeed();
    }

    /** The point of writing a frequency down: a card carries it to the next crusher on the base. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aConfigCardCarriesTheCalibration(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> BESIDE.build(helper, MachineTier.NONE))
                .thenExecuteAfter(2, () -> {
                    helper.setBlock(FORK.controller(), ModBlocks.RESONANCE_CRUSHER.get());
                    ResonanceCrusherBlockEntity taught = FORK.crusher(helper);
                    taught.applyLearned(List.of(IRON_RECIPE));
                    ResonanceCrusherBlockEntity fresh = BESIDE.crusher(helper);
                    fresh.applyLearned(List.of(GOLD_RECIPE));
                    MachineConfigSnapshot.copyOf(taught).applyTo(fresh);
                    helper.assertValueEqual(fresh.learned(), List.of(GOLD_RECIPE, IRON_RECIPE), "what the second crusher knows after the card");
                    BESIDE.power(helper);
                    BESIDE.give(helper, new ItemStack(Items.IRON_ORE, 9));
                })
                .thenExecuteAfter(3, () -> helper.assertValueEqual(BESIDE.crusher(helper).lot(), 9,
                        "ores in the first lot of a crusher that was taught them"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the guide's set-up

    /**
     * What the guide's page on ores tells a player to build, with the settings it names and no others: one end of the smallest
     * fork on a furnace, a Corrosion Cell at the other, a hopper and a chest under it all. Ore goes into the hatch in a prong,
     * and ingots lie in the chest.
     */
    @GameTest(template = ARENA, timeoutTicks = 1_500)
    public static void theSetupOfTheGuideMakesIngots(GameTestHelper helper) {
        BlockPos chest = new BlockPos(2, 1, 4);
        BlockPos furnace = chest.east().above();
        Fork fork = new Fork(furnace.above(), MIN_STOP);
        BlockPos dustOut = fork.corner();
        BlockPos power = dustOut.east(2);
        BlockPos oreIn = power.above(2);
        BlockPos cell = power.east();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(chest, Blocks.CHEST);
                    helper.setBlock(chest.east(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.WEST));
                    helper.setBlock(furnace, Blocks.FURNACE);
                    fork.buildBare(helper);
                    helper.setBlock(dustOut, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.OUTPUT, MachineTier.NONE).get());
                    helper.setBlock(power, ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.INPUT, MachineTier.NONE).get());
                    helper.setBlock(oreIn, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get());
                    helper.setBlock(cell, ModBlocks.CORROSION_CELL.get());
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(fork.crusher(helper).isFormed(), "the rig: it stands on the furnace");
                    autoOutput(helper, player, dustOut, TransferKind.ITEM);
                    autoOutput(helper, player, cell, TransferKind.ENERGY);
                    put(helper, cell, 0, new ItemStack(Items.COPPER_BLOCK, 16));
                    FurnaceBlockEntity smelts = helper.getBlockEntity(furnace);
                    smelts.setItem(1, new ItemStack(Items.COAL, 4));
                    put(helper, oreIn, 0, new ItemStack(Items.IRON_ORE));
                })
                .thenWaitUntil(() -> {
                    ChestBlockEntity ingots = helper.getBlockEntity(chest);
                    helper.assertValueEqual(ingots.countItem(Items.IRON_INGOT), 2, "ingots of one ore in the guide's chest");
                })
                .thenSucceed();
    }

    /** As a player who opens its window and turns on the button labeled Out. */
    private static void autoOutput(GameTestHelper helper, ServerPlayer player, BlockPos at, TransferKind kind) {
        LogicPadTests.rightClick(helper, player, at, false);
        helper.assertTrue(player.containerMenu.clickMenuButton(player, MachineMenu.BUTTON_AUTO_START + kind.ordinal() * 2 + 1),
                "the button labeled Out of " + helper.getBlockState(at).getBlock() + " takes a press");
        player.closeContainer();
    }

    private static void put(GameTestHelper helper, BlockPos at, int slot, ItemStack stack) {
        IItemHandler slots = MachineFrameworkTests.slotsOf(EnergyBalanceTests.at(helper, at, MachineBlockEntity.class), "autoInputHandler");
        helper.assertTrue(slots != null && slots.insertItem(slot, stack, false).isEmpty(), "the rig: no room for " + stack + " at " + at);
    }

    // ------------------------------------------------------------------ the one-block machine of before

    private static final int OLD_ORE = 300;
    private static final int OLD_DUST = 130;
    private static final long OLD_CHARGE = 2_000_000;

    /** As the one-block machine was saved in the middle of its work, with everything in it. */
    private static ResonanceCrusherBlockEntity anOldOne(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.RESONANCE_CRUSHER.get());
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        return (ResonanceCrusherBlockEntity) Saves.reload(helper, pos, saved -> {
            for (String since : List.of("Charge", "Pending", "LotTicks")) {
                saved.remove(since);
            }
            saved.put("Input", slot(registries, new ItemStack(Items.IRON_ORE, OLD_ORE)));
            saved.put("Output", slot(registries, new ItemStack(ModItems.IRON_DUST.get(), OLD_DUST)));
            ItemStackHandler tier = new ItemStackHandler(1);
            tier.setStackInSlot(0, ModItems.ULTIMATE_TIER_UPGRADE.toStack());
            saved.put("Tier", tier.serializeNBT(registries));
            saved.putInt("Progress", 1_000);
            saved.putInt("Lot", 54);
            saved.putString("WorkingOn", IRON_RECIPE);
            net.minecraft.nbt.ListTag tuned = new net.minecraft.nbt.ListTag();
            tuned.add(net.minecraft.nbt.StringTag.valueOf(IRON_RECIPE));
            saved.put("Tuned", tuned);
            CompoundTag energy = new CompoundTag();
            energy.putLong("Energy", OLD_CHARGE);
            saved.put("Energy", energy);
            ItemStackHandler upgrades = new ItemStackHandler(UpgradeType.values().length);
            upgrades.setStackInSlot(UpgradeType.SPEED.ordinal(), new ItemStack(ModItems.SPEED_UPGRADE.get(), 5));
            saved.put("Upgrades", upgrades.serializeNBT(registries));
        });
    }

    private static CompoundTag slot(HolderLookup.Provider registries, ItemStack stack) {
        MachineItemHandler slot = new MachineItemHandler(1, () -> MachineItemHandler.MOST_PER_SLOT, () -> { });
        slot.setStackInSlot(0, stack);
        return slot.serializeNBT(registries);
    }

    /**
     * A crusher that was a machine of one block still has its ore, its dust and its tier upgrade, which the fork has no place for.
     * Whoever opens its window has them, once: in the inventory, and before their feet what has no room there. A spectator gets
     * nothing. What it knew, its charge and its upgrades it keeps, and the run it was in did not happen: its ore was still there.
     */
    @GameTest(template = ARENA)
    public static void whatTheOneBlockMachineHeldGoesToWhoeverOpensIt(GameTestHelper helper) {
        BlockPos pos = FORK.controller();
        ResonanceCrusherBlockEntity crusher = anOldOne(helper, pos);
        helper.assertFalse(crusher.isFormed(), "a crusher of one block stands for a multiblock");
        helper.assertValueEqual(crusher.lot(), 0, "ores in a lot nobody took out of the slot");
        helper.assertTrue(crusher.progressFraction() == 0, "and how far that is");
        helper.assertValueEqual(crusher.learned(), List.of(IRON_RECIPE), "what it knows");
        helper.assertValueEqual(crusher.energyStorage().stored(), OLD_CHARGE, "its charge");
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(helper.absoluteVec(pos.north(2).getBottomCenter()));
        player.getInventory().clearContent();
        player.setGameMode(GameType.SPECTATOR);
        LogicPadTests.rightClick(helper, player, pos, false);
        player.closeContainer();
        helper.assertTrue(player.getInventory().isEmpty(), "a spectator took " + player.getInventory().items);
        player.setGameMode(GameType.SURVIVAL);
        // Two slots free: the rest falls before the player's feet.
        for (int slot = 2; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().items.set(slot, new ItemStack(Items.DIRT, 64));
        }
        LogicPadTests.heard(player);
        for (int time = 0; time < 2; time++) {
            LogicPadTests.rightClick(helper, player, pos, false);
            helper.assertTrue(player.containerMenu != player.inventoryMenu, "the rig: its window opened");
            player.closeContainer();
        }
        Map<Item, Integer> has = new HashMap<>();
        player.getInventory().items.forEach(stack -> has.merge(stack.getItem(), stack.getCount(), Integer::sum));
        for (ItemEntity entity : Plot.all(helper, ItemEntity.class)) {
            has.merge(entity.getItem().getItem(), entity.getItem().getCount(), Integer::sum);
            entity.discard();
        }
        helper.assertValueEqual(has.getOrDefault(Items.IRON_ORE, 0), OLD_ORE, "ores handed over");
        helper.assertValueEqual(has.getOrDefault(ModItems.IRON_DUST.get(), 0), OLD_DUST, "dust handed over");
        helper.assertValueEqual(has.getOrDefault(ModItems.ULTIMATE_TIER_UPGRADE.get(), 0), 1, "tier upgrades handed over");
        helper.assertValueEqual(LogicPadTests.heard(player).stream().filter("message.actualgenerators.crusher.handed_back"::equals).count(), 1L,
                "times the player was told");
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        Map<Item, Integer> left = lying(helper);
        helper.assertValueEqual(left, Map.of(ModBlocks.RESONANCE_CRUSHER.get().asItem(), 1, ModItems.SPEED_UPGRADE.get(), 5),
                "what is left in it and falls out with the block");
        helper.succeed();
    }

    /** And if nobody opened it, all of that falls out with the block, whoever breaks it. */
    @GameTest(template = ARENA)
    public static void whatTheOneBlockMachineHeldFallsOutWithIt(GameTestHelper helper) {
        BlockPos pos = FORK.controller();
        anOldOne(helper, pos);
        // Once more through a save of this version, as a world that was opened and closed again.
        Saves.reload(helper, pos);
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        helper.assertValueEqual(lying(helper), Map.of(ModBlocks.RESONANCE_CRUSHER.get().asItem(), 1, Items.IRON_ORE, OLD_ORE,
                ModItems.IRON_DUST.get(), OLD_DUST, ModItems.ULTIMATE_TIER_UPGRADE.get(), 1, ModItems.SPEED_UPGRADE.get(), 5),
                "what falls out of a crusher of one block");
        helper.succeed();
    }

    /** A wall laid round an old one makes a fork of it, and its tier upgrade does nothing in there until it is handed back. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void anOldCrusherBecomesAForkWithNoTier(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    FORK.build(helper, MachineTier.NONE);
                    helper.setBlock(FORK.controller(), Blocks.AIR);
                    anOldOne(helper, FORK.controller());
                })
                .thenExecuteAfter(3, () -> {
                    ResonanceCrusherBlockEntity crusher = FORK.crusher(helper);
                    helper.assertTrue(crusher.isFormed(), "the rig: a fork round an old crusher stands, facing "
                            + helper.getBlockState(FORK.controller()).getValue(MultiblockControllerBlock.FACING));
                    helper.assertValueEqual(crusher.maxBatch(), 9, "ores at a time with a tier upgrade left in it");
                    ResonanceCrusherBlockEntity plain = new ResonanceCrusherBlockEntity(crusher.getBlockPos(), crusher.getBlockState());
                    EnergyBalanceTests.fit(plain, false);
                    plain.upgradeInventory().setStackInSlot(UpgradeType.SPEED.ordinal(), new ItemStack(ModItems.SPEED_UPGRADE.get(), 5));
                    helper.assertValueEqual(crusher.ticksForOperation(100), plain.ticksForOperation(100), "ticks of a lot with a tier upgrade left in it");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ helpers

    private static Map<Item, Integer> lying(GameTestHelper helper) {
        Map<Item, Integer> lying = new HashMap<>();
        for (ItemEntity entity : Plot.all(helper, ItemEntity.class)) {
            lying.merge(entity.getItem().getItem(), entity.getItem().getCount(), Integer::sum);
            entity.discard();
        }
        return lying;
    }

    /** How many of an item lie round a place, taken away. */
    private static int takeUp(GameTestHelper helper, BlockPos round, Item item) {
        int found = 0;
        for (ItemEntity entity : helper.getEntities(EntityType.ITEM, round, 2)) {
            if (entity.getItem().is(item)) {
                found += entity.getItem().getCount();
                entity.discard();
            }
        }
        return found;
    }

    private static int count(IItemHandler slots, Item item) {
        int found = 0;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            found += slots.getStackInSlot(slot).is(item) ? slots.getStackInSlot(slot).getCount() : 0;
        }
        return found;
    }

    private static int dust(GameTestHelper helper, Fork fork) {
        return count(fork.outlet(helper).items(), ModItems.IRON_DUST.get());
    }

    private static ResonanceCrusherBlockEntity at(GameTestHelper helper, BlockPos pos) {
        return EnergyBalanceTests.at(helper, pos, ResonanceCrusherBlockEntity.class);
    }
}
