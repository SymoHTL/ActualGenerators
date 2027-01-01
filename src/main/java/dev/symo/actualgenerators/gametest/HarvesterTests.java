package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.TreeFeller;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BeetrootBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/** The Harvester: what is ripe to it, what stands there afterwards, and whom it asks. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class HarvesterTests {
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos FLOOR = new BlockPos(4, 1, 4);
    private static final BlockPos MACHINE = FLOOR.above();
    private static final BlockState RIPE = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
    private static final String WITHOUT_A_WORD = "crops that ripen without a word";
    private static final String A_LITTLE_A_TICK = "an area looked through a little a tick";
    private static final String A_LONG_PASS = "an area that takes long to look through";
    /** Ticks from one look nobody asks for to the next, in both of these. */
    private static final int LOOK_AGAIN = 100;
    /** The rest of 20 ticks, an idle machine's look up every 21, the cut, and the tick the test sees it in. */
    private static final int SOON = 20 + 21 + 10 + 1;
    /** One plant, and the look before it. */
    private static final int ONE = 30;

    private HarvesterTests() {
    }

    private static HarvesterBlockEntity harvester(GameTestHelper helper, BlockPos at) {
        return EnergyBalanceTests.at(helper, at, HarvesterBlockEntity.class);
    }

    private static HarvesterBlockEntity stand(GameTestHelper helper, BlockPos at) {
        return WorldMachineRigs.stand(helper, at, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class);
    }

    private static int held(GameTestHelper helper, Item item) {
        return WorldMachineRigs.count(harvester(helper, MACHINE).outputHandler(), item);
    }

    private static void plant(GameTestHelper helper, BlockPos at, Block soil, BlockState plant) {
        helper.setBlock(at.below(), soil);
        helper.setBlock(at, plant);
    }

    // ------------------------------------------------------------------ what is sown

    /**
     * The harvester replants at once what it harvested. The seed is one of those it cut: three
     * beans of a ripe cocoa are two in the slots. What is not ripe stays as it is.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whatIsRipeIsCutAndSownAgainOutOfTheHarvest(GameTestHelper helper) {
        BlockPos wheat = MACHINE.offset(-2, 0, -2);
        BlockPos carrots = MACHINE.offset(-1, 0, -2);
        BlockPos potatoes = MACHINE.offset(0, 0, -2);
        BlockPos beetroots = MACHINE.offset(1, 0, -2);
        BlockPos wart = MACHINE.offset(2, 0, -2);
        BlockPos cocoa = MACHINE.offset(-1, 0, 2);
        BlockPos green = MACHINE.offset(2, 0, 2);
        BlockState notYet = RIPE.setValue(CropBlock.AGE, CropBlock.MAX_AGE - 1);
        helper.startSequence()
                .thenExecute(() -> {
                    plant(helper, wheat, Blocks.FARMLAND, RIPE);
                    plant(helper, carrots, Blocks.FARMLAND, Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE));
                    plant(helper, potatoes, Blocks.FARMLAND, Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE));
                    plant(helper, beetroots, Blocks.FARMLAND, Blocks.BEETROOTS.defaultBlockState().setValue(BeetrootBlock.AGE, BeetrootBlock.MAX_AGE));
                    plant(helper, wart, Blocks.SOUL_SAND, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, NetherWartBlock.MAX_AGE));
                    helper.setBlock(cocoa.west(), Blocks.JUNGLE_LOG);
                    helper.setBlock(cocoa, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.WEST)
                            .setValue(CocoaBlock.AGE, CocoaBlock.MAX_AGE));
                    plant(helper, green, Blocks.FARMLAND, notYet);
                    stand(helper, MACHINE);
                })
                .thenIdle(90)
                .thenExecute(() -> {
                    young(helper, wheat, Blocks.WHEAT.defaultBlockState());
                    young(helper, carrots, Blocks.CARROTS.defaultBlockState());
                    young(helper, potatoes, Blocks.POTATOES.defaultBlockState());
                    young(helper, beetroots, Blocks.BEETROOTS.defaultBlockState());
                    young(helper, wart, Blocks.NETHER_WART.defaultBlockState());
                    young(helper, cocoa, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.WEST));
                    young(helper, green, notYet);
                    helper.assertValueEqual(held(helper, Items.WHEAT), 1, "the wheat it got");
                    helper.assertValueEqual(held(helper, Items.BEETROOT), 1, "the beetroots it got");
                    helper.assertValueEqual(held(helper, Items.COCOA_BEANS), 2, "the cocoa beans it got, one of three sown");
                    helper.assertTrue(held(helper, Items.NETHER_WART) >= 1 && held(helper, Items.NETHER_WART) <= 3,
                            "of two to four warts it keeps " + held(helper, Items.NETHER_WART));
                    WorldMachineRigs.assertHalt(helper, harvester(helper, MACHINE), Halt.NOTHING_RIPE, "with one field not ripe yet");
                    WorldMachineRigs.assertNothingLies(helper, MACHINE, 6, "a harvest");
                })
                .thenSucceed();
    }

    private static void young(GameTestHelper helper, BlockPos at, BlockState expected) {
        helper.assertTrue(helper.getBlockState(at).equals(expected), "there stands " + helper.getBlockState(at) + ", not " + expected);
    }

    // ------------------------------------------------------------------ what is picked

    /** A bush and a vine are picked as a hand picks them, and a fruit goes off its stem: the plant stays. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void berriesAndFruitArePickedAndThePlantStays(GameTestHelper helper) {
        BlockPos bush = MACHINE.offset(-2, 0, -2);
        BlockPos vine = MACHINE.offset(2, 1, 2);
        BlockPos stem = MACHINE.offset(-2, 0, 1);
        BlockPos fruit = stem.east();
        helper.startSequence()
                .thenExecute(() -> {
                    plant(helper, bush, Blocks.GRASS_BLOCK, Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                            .setValue(SweetBerryBushBlock.AGE, SweetBerryBushBlock.MAX_AGE));
                    helper.setBlock(vine.above(), Blocks.STONE);
                    helper.setBlock(vine, Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, true));
                    helper.setBlock(fruit, Blocks.PUMPKIN);
                    plant(helper, stem, Blocks.FARMLAND, Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState()
                            .setValue(AttachedStemBlock.FACING, Direction.EAST));
                    stand(helper, MACHINE);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    young(helper, bush, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 1));
                    helper.assertBlockState(vine, state -> state.is(Blocks.CAVE_VINES) && !state.getValue(BlockStateProperties.BERRIES),
                            () -> "a vine without berries, not " + helper.getBlockState(vine));
                    helper.assertBlockPresent(Blocks.AIR, fruit);
                    helper.assertBlockPresent(Blocks.PUMPKIN_STEM, stem);
                    int berries = held(helper, Items.SWEET_BERRIES);
                    helper.assertTrue(berries == 2 || berries == 3, "a ripe bush gave " + berries + " berries");
                    helper.assertValueEqual(held(helper, Items.GLOW_BERRIES), 1, "the glow berries it got");
                    helper.assertValueEqual(held(helper, Items.PUMPKIN), 1, "the pumpkins it got");
                })
                .thenSucceed();
    }

    /**
     * A bush of another mod that is built on the game's gave Sweet Berries, whatever grows on it: what a bush gives
     * is what it drops. The bush itself stays where it is, so it is not in the harvest where its drops name it. In a
     * batch of its own, since the game's bush and vine drop something else meanwhile.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "berries of another mod")
    public static void aBushGivesWhatGrowsOnIt(GameTestHelper helper) {
        BlockPos bush = MACHINE.offset(-2, 0, -2);
        BlockPos vine = MACHINE.offset(2, 1, 2);
        ResourceKey<LootTable> bushDrops = Blocks.SWEET_BERRY_BUSH.getLootTable();
        ResourceKey<LootTable> vineDrops = Blocks.CAVE_VINES.getLootTable();
        helper.startSequence()
                .thenExecute(() -> {
                    lootOf(Blocks.SWEET_BERRY_BUSH, Blocks.MELON.getLootTable());
                    lootOf(Blocks.CAVE_VINES, Blocks.CLAY.getLootTable());
                    plant(helper, bush, Blocks.GRASS_BLOCK, Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                            .setValue(SweetBerryBushBlock.AGE, SweetBerryBushBlock.MAX_AGE));
                    helper.setBlock(vine.above(), Blocks.STONE);
                    helper.setBlock(vine, Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, true));
                    stand(helper, MACHINE);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    lootOf(Blocks.SWEET_BERRY_BUSH, bushDrops);
                    lootOf(Blocks.CAVE_VINES, vineDrops);
                    young(helper, bush, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 1));
                    int melon = held(helper, Items.MELON_SLICE);
                    helper.assertTrue(melon >= 3 && melon <= 7, "a bush that drops three to seven slices of melon gave " + melon);
                    helper.assertValueEqual(held(helper, Items.CLAY_BALL), 4, "the clay balls a vine gave that drops four");
                    helper.assertValueEqual(held(helper, Items.SWEET_BERRIES) + held(helper, Items.GLOW_BERRIES), 0, "the berries of the game's own plants");
                    List<ItemStack> withItsBush = new ArrayList<>(List.of(new ItemStack(Items.AZALEA), new ItemStack(Items.APPLE, 2)));
                    HarvesterBlockEntity.leaveTheBush(withItsBush, Items.AZALEA);
                    helper.assertValueEqual(withItsBush.stream().map(ItemStack::getItem).toList(), List.of(Items.APPLE),
                            "what is picked off a bush that drops itself and its fruit");
                    List<ItemStack> withAStick = new ArrayList<>(List.of(new ItemStack(Items.SWEET_BERRIES, 3), new ItemStack(Items.STICK)));
                    HarvesterBlockEntity.leaveTheBush(withAStick, Blocks.SWEET_BERRY_BUSH.asItem());
                    helper.assertValueEqual(withAStick.stream().map(ItemStack::getItem).toList(), List.of(Items.SWEET_BERRIES, Items.STICK),
                            "what is picked off a bush planted with its berry, with a stick a pack adds");
                })
                .thenSucceed();
    }

    /** A pumpkin in the last row of what is loaded stays: taken, it tells the block beside it, and the server read that chunk. */
    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void aFruitAtTheEdgeOfWhatIsLoadedStays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeldChunks chunk = new HeldChunks(helper, -74_000, -71_100);
        BlockPos machine = chunk.at(13, 100, 8);
        int unheard = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        chunk.hold(HeldChunks.ALONE);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is there"))
                .thenExecute(() -> {
                    helper.assertTrue(!chunk.isNextThere(), "the rig: the chunk next to it is not");
                    for (BlockPos stem : List.of(chunk.at(12, 100, 6), chunk.at(14, 100, 10))) {
                        level.setBlock(stem.below(), Blocks.FARMLAND.defaultBlockState(), unheard);
                        level.setBlock(stem.east(), Blocks.PUMPKIN.defaultBlockState(), unheard);
                        level.setBlock(stem, Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState()
                                .setValue(AttachedStemBlock.FACING, Direction.EAST), unheard);
                    }
                    level.setBlock(machine, ModBlocks.HARVESTER.get().defaultBlockState(), unheard);
                    if (!(level.getBlockEntity(machine) instanceof HarvesterBlockEntity harvester)) {
                        throw new GameTestAssertException("the rig: no harvester far away");
                    }
                    harvester.setArea(new WorkArea(5, 1, 5, 0, 0, 0));
                    helper.assertTrue(harvester.box().isInside(chunk.at(15, 100, 10)), "the rig: its area reaches the pumpkin at the edge");
                })
                // One tick of the world for each of its own: it rests by the world's clock, and nothing ticks it out there.
                .thenExecuteFor(300, () -> {
                    if (level.getBlockEntity(machine) instanceof HarvesterBlockEntity harvester) {
                        WorldMachineRigs.power(harvester);
                        harvester.serverTick(level, machine, harvester.getBlockState());
                    }
                })
                .thenExecute(() -> {
                    boolean loaded = chunk.isNextThere();
                    boolean inside = level.getBlockState(chunk.at(13, 100, 6)).isAir();
                    boolean atTheEdge = level.getBlockState(chunk.at(15, 100, 10)).is(Blocks.PUMPKIN);
                    level.setBlock(machine, Blocks.AIR.defaultBlockState(), unheard);
                    chunk.letGo();
                    helper.assertTrue(inside, "the rig: it takes the pumpkin inside the chunk");
                    helper.assertTrue(!loaded, "a pumpkin at the edge loaded the chunk next to it");
                    helper.assertTrue(atTheEdge, "the pumpkin at the edge stays");
                })
                .thenSucceed();
    }

    /** What grows as a column keeps its lowest block, and goes whole although it is taller than the area. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aColumnIsCutDownToItsLowestBlock(GameTestHelper helper) {
        BlockPos cane = MACHINE.offset(-2, 0, -1);
        // Sand falls through the floor's place, so it lies on the floor.
        BlockPos cactus = MACHINE.offset(2, 1, -1);
        BlockPos bamboo = MACHINE.offset(0, 0, 2);
        BlockPos sprout = MACHINE.offset(2, 1, 2);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(cane.below().north(), Blocks.STONE_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
                    column(helper, cane, Blocks.DIRT, Blocks.SUGAR_CANE, 3);
                    column(helper, cactus, Blocks.SAND, Blocks.CACTUS, 3);
                    column(helper, bamboo, Blocks.DIRT, Blocks.BAMBOO, 5);
                    column(helper, sprout, Blocks.SAND, Blocks.CACTUS, 1);
                    stand(helper, MACHINE);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    for (BlockPos foot : List.of(cane, cactus, bamboo, sprout)) {
                        helper.assertTrue(!helper.getBlockState(foot).isAir() && helper.getBlockState(foot.above()).isAir(),
                                "at " + foot + " stand " + helper.getBlockState(foot) + " and " + helper.getBlockState(foot.above()));
                    }
                    helper.assertValueEqual(held(helper, Items.SUGAR_CANE), 2, "the sugar cane it got");
                    helper.assertValueEqual(held(helper, Items.CACTUS), 2, "the cacti it got");
                    helper.assertValueEqual(held(helper, Items.BAMBOO), 4, "the bamboo it got");
                    WorldMachineRigs.assertNothingLies(helper, MACHINE, 7, "three columns cut");
                })
                .thenWaitUntil(() -> WorldMachineRigs.assertHalt(helper, harvester(helper, MACHINE), Halt.NOTHING_RIPE, "with one block left of each"))
                .thenSucceed();
    }

    private static void column(GameTestHelper helper, BlockPos foot, Block soil, Block plant, int tall) {
        helper.setBlock(foot.below(), soil);
        for (int up = 0; up < tall; up++) {
            helper.setBlock(foot.above(up), plant);
        }
    }

    // ------------------------------------------------------------------ trees

    /** A tree is replanted by its last log: one sapling where the trunk stood. */
    @GameTest(template = FIELD, timeoutTicks = 300)
    public static void anOakComesDownWholeAndASaplingStandsInItsPlace(GameTestHelper helper) {
        tree(helper, TreeGrower.OAK, Blocks.OAK_SAPLING, Items.OAK_LOG, List.of(new BlockPos(10, 2, 9)));
    }

    /** Four where its trunk is two by two, or it would never grow again. */
    @GameTest(template = FIELD, timeoutTicks = 300)
    public static void aDarkOakLeavesFourSaplings(GameTestHelper helper) {
        BlockPos foot = new BlockPos(10, 2, 9);
        tree(helper, TreeGrower.DARK_OAK, Blocks.DARK_OAK_SAPLING, Items.DARK_OAK_LOG,
                List.of(foot, foot.east(), foot.south(), foot.south().east()));
    }

    private static void tree(GameTestHelper helper, TreeGrower grower, Block sapling, Item log, List<BlockPos> feet) {
        BlockPos at = new BlockPos(12, 2, 11);
        int[] logs = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    ServerLevel level = helper.getLevel();
                    feet.forEach(foot -> plant(helper, foot, Blocks.DIRT, sapling.defaultBlockState()));
                    BlockPos first = helper.absolutePos(feet.getFirst());
                    helper.assertTrue(grower.growTree(level, level.getChunkSource().getGenerator(), first, sapling.defaultBlockState(),
                            RandomSource.create(3)), "the rig: the tree grows");
                    logs[0] = standing(helper, true);
                    helper.assertTrue(logs[0] >= 4 && standing(helper, false) >= 20,
                            "the rig: a tree of " + logs[0] + " logs and " + standing(helper, false) + " leaves");
                    stand(helper, at);
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertTrue(standing(helper, true) + standing(helper, false) == 0,
                            "of the tree stand " + standing(helper, true) + " logs and " + standing(helper, false) + " leaves");
                    feet.forEach(foot -> helper.assertBlockPresent(sapling, foot));
                    helper.assertValueEqual(WorldMachineRigs.count(harvester(helper, at).outputHandler(), log), logs[0], "the logs it got");
                    WorldMachineRigs.assertNothingLies(helper, at, 14, "a tree of " + logs[0] + " logs felled");
                    WorldMachineRigs.assertHalt(helper, harvester(helper, at), Halt.NOTHING_RIPE, "beside a sapling");
                })
                .thenSucceed();
    }

    /** How many logs, or leaves, stand in the field. */
    private static int standing(GameTestHelper helper, boolean logs) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 2, 0), new BlockPos(23, 20, 23))) {
            count += helper.getBlockState(pos).is(logs ? BlockTags.LOGS : BlockTags.LEAVES) ? 1 : 0;
        }
        return count;
    }

    /** Logs on earth without leaves of their own are somebody's house, and leaves a player set do not make them a tree. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aHouseOfLogsIsNoTree(GameTestHelper helper) {
        List<BlockPos> posts = List.of(MACHINE.offset(-2, 0, -2), MACHINE.offset(2, 0, 2));
        helper.startSequence()
                .thenExecute(() -> {
                    posts.forEach(post -> column(helper, post, Blocks.DIRT, Blocks.OAK_LOG, 3));
                    BlockState hedge = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true).setValue(LeavesBlock.DISTANCE, 1);
                    for (int up = 0; up < 3; up++) {
                        for (Direction side : Direction.Plane.HORIZONTAL) {
                            helper.setBlock(posts.getFirst().above(up).relative(side), hedge);
                        }
                    }
                    stand(helper, MACHINE);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    posts.forEach(post -> {
                        for (int up = 0; up < 3; up++) {
                            helper.assertBlockPresent(Blocks.OAK_LOG, post.above(up));
                        }
                    });
                    helper.assertValueEqual(WorldMachineRigs.count(harvester(helper, MACHINE).outputHandler()), 0, "what it took");
                    WorldMachineRigs.assertHalt(helper, harvester(helper, MACHINE), Halt.NOTHING_RIPE, "beside a house");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ when it looks

    /** Bone meal and the crop's own growth both ripen it, and it is cut within a second, not at the next round. */
    @GameTest(template = ARENA, timeoutTicks = 300, skyAccess = true)
    public static void aCropThatRipensIsCutAtOnce(GameTestHelper helper) {
        BlockPos crop = MACHINE.offset(2, 0, 0);
        var steps = helper.startSequence().thenExecute(() -> {
            plant(helper, crop, Blocks.FARMLAND, Blocks.WHEAT.defaultBlockState());
            helper.setBlock(crop.north().above(), Blocks.GLOWSTONE);
            stand(helper, MACHINE);
        }).thenIdle(ONE);
        for (boolean fed : new boolean[]{true, false}) {
            steps.thenExecute(() -> {
                WorldMachineRigs.assertHalt(helper, harvester(helper, MACHINE), Halt.NOTHING_RIPE, "beside young wheat");
                ServerPlayer player = LogicPadTests.testPlayer(helper);
                for (int turn = 0; turn < 4_000 && !helper.getBlockState(crop).equals(RIPE); turn++) {
                    if (fed) {
                        BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), helper.getLevel(), helper.absolutePos(crop), player);
                    } else {
                        helper.getBlockState(crop).randomTick(helper.getLevel(), helper.absolutePos(crop), helper.getLevel().random);
                    }
                }
                helper.assertTrue(helper.getBlockState(crop).equals(RIPE), "the rig: the wheat ripened, " + (fed ? "fed" : "by itself")
                        + ": " + helper.getBlockState(crop));
            }).thenIdle(20).thenExecute(() -> {
                young(helper, crop, Blocks.WHEAT.defaultBlockState());
                helper.assertValueEqual(held(helper, Items.WHEAT), fed ? 1 : 2, "the wheat it got");
            }).thenIdle(20);
        }
        steps.thenSucceed();
    }

    /** A mod that grows a crop on as it hears that it grew, and tells nobody: Farming for Blockheads' healthy soil does. */
    @GameTest(template = ARENA, timeoutTicks = 300, skyAccess = true)
    public static void aCropThatIsGrownOnWhileItIsToldOfIsCutAtOnce(GameTestHelper helper) {
        BlockPos crop = MACHINE.offset(2, 0, 0);
        BlockPos at = helper.absolutePos(crop);
        Consumer<CropGrowEvent.Post> growsOn = event -> {
            if (event.getLevel() == helper.getLevel() && event.getPos().equals(at)) {
                helper.getLevel().setBlock(at, RIPE, Block.UPDATE_CLIENTS);
            }
        };
        helper.startSequence()
                .thenExecute(() -> {
                    plant(helper, crop, Blocks.FARMLAND, Blocks.WHEAT.defaultBlockState());
                    helper.setBlock(crop.north().above(), Blocks.GLOWSTONE);
                    stand(helper, MACHINE);
                })
                .thenIdle(ONE)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.addListener(CropGrowEvent.Post.class, growsOn);
                    try {
                        for (int turn = 0; turn < 4_000 && helper.getBlockState(crop).equals(Blocks.WHEAT.defaultBlockState()); turn++) {
                            helper.getBlockState(crop).randomTick(helper.getLevel(), at, helper.getLevel().random);
                        }
                    } finally {
                        NeoForge.EVENT_BUS.unregister(growsOn);
                    }
                    helper.assertTrue(helper.getBlockState(crop).equals(RIPE), "the rig: it ripened as it was told of: " + helper.getBlockState(crop));
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    young(helper, crop, Blocks.WHEAT.defaultBlockState());
                    helper.assertValueEqual(held(helper, Items.WHEAT), 1, "the wheat it got");
                })
                .thenSucceed();
    }

    /**
     * Crops that ripen without a word to anybody, as under a Fertile Lily Pad of Reliquary: the first of them waits for the
     * round nobody asks for, what follows is cut within a second or two, and a field that is quiet again is left alone again.
     * One that the game tells of is no reason to look more often.
     */
    @GameTest(template = ARENA, timeoutTicks = 1600, batch = WITHOUT_A_WORD)
    public static void aFieldThatRipensWithoutAWordIsLookedAtMoreOften(GameTestHelper helper) {
        BlockPos crop = MACHINE.offset(2, 0, 0);
        long[] since = new long[1];
        var steps = helper.startSequence()
                .thenExecute(() -> {
                    lookAgainEvery(LOOK_AGAIN);
                    plant(helper, crop, Blocks.FARMLAND, RIPE);
                    stand(helper, MACHINE);
                })
                .thenIdle(ONE)
                .thenExecute(() -> {
                    young(helper, crop, Blocks.WHEAT.defaultBlockState());
                    helper.setBlock(crop, RIPE);
                })
                .thenIdle(ONE)
                .thenExecute(() -> {
                    young(helper, crop, Blocks.WHEAT.defaultBlockState());
                    helper.assertValueEqual(harvester(helper, MACHINE).betweenPasses(), LOOK_AGAIN,
                            "ticks between two rounds while it is told of all");
                    ripenWithoutAWord(helper, crop);
                })
                .thenWaitUntil(() -> cutAndBackSoon(helper, crop));
        for (int more = 0; more < 4; more++) {
            steps.thenExecute(() -> {
                ripenWithoutAWord(helper, crop);
                since[0] = helper.getTick();
            }).thenWaitUntil(() -> cutAndBackSoon(helper, crop)).thenExecute(() -> {
                long took = helper.getTick() - since[0];
                helper.assertTrue(took <= SOON, "the next one stood ripe for " + took + " ticks");
            });
        }
        steps.thenIdle(40 + 80 + LOOK_AGAIN + 3 * 21)
                .thenExecute(() -> helper.assertValueEqual(harvester(helper, MACHINE).betweenPasses(), LOOK_AGAIN,
                        "ticks between two rounds once the field is quiet again"))
                .thenSucceed();
    }

    /** What ripens without a word where a claim keeps the machine from it is no reason to look more often: it would look for ever. */
    @GameTest(template = ARENA, timeoutTicks = 600, batch = WITHOUT_A_WORD)
    public static void aCropItMayNotCutIsNoReasonToLookMoreOften(GameTestHelper helper) {
        BlockPos crop = MACHINE.offset(2, 0, 0);
        int[] asked = new int[1];
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    lookAgainEvery(LOOK_AGAIN);
                    plant(helper, crop, Blocks.FARMLAND, Blocks.WHEAT.defaultBlockState());
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "harvester-unheard-claim");
                    WorldMachineRigs.placedBy(helper, placer, ModBlocks.HARVESTER.get(), FLOOR, HarvesterBlockEntity.class);
                    over.add(WorldMachineRigs.onBreak(helper, placer, crop, event -> {
                        asked[0]++;
                        event.setCanceled(true);
                    }));
                })
                .thenIdle(ONE)
                .thenExecute(() -> ripenWithoutAWord(helper, crop))
                .thenWaitUntil(() -> helper.assertTrue(asked[0] > 0, "nobody asked the claim"))
                .thenIdle(2)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    young(helper, crop, RIPE);
                    helper.assertValueEqual(harvester(helper, MACHINE).betweenPasses(), LOOK_AGAIN,
                            "ticks between two rounds beside a crop that is claimed");
                })
                .thenSucceed();
    }

    /**
     * A field that takes longer to cut than the time between two looks: what ripens without a word behind the look is found right
     * after it, and does not wait that time once more.
     */
    @GameTest(template = ARENA, timeoutTicks = 900, batch = WITHOUT_A_WORD)
    public static void whatRipensBehindALongRoundIsCutRightAfterIt(GameTestHelper helper) {
        List<BlockPos> field = BlockPos.betweenClosedStream(MACHINE.offset(-2, 0, -2), MACHINE.offset(2, 0, 2))
                .map(BlockPos::immutable).filter(pos -> !pos.equals(MACHINE)).toList();
        long[] since = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    lookAgainEvery(LOOK_AGAIN);
                    field.forEach(pos -> plant(helper, pos, Blocks.FARMLAND, RIPE));
                    stand(helper, MACHINE);
                    since[0] = helper.getTick();
                })
                .thenWaitUntil(() -> ripe(helper, field, field.size() - 1))
                .thenExecute(() -> ripenWithoutAWord(helper, field.stream().filter(pos -> !helper.getBlockState(pos).equals(RIPE)).findFirst().orElseThrow()))
                .thenWaitUntil(() -> ripe(helper, field, 1))
                .thenExecute(() -> {
                    long took = helper.getTick() - since[0];
                    helper.assertTrue(took > LOOK_AGAIN + SOON, "the rig: the whole field was cut in " + took + " ticks");
                    since[0] = helper.getTick();
                })
                .thenWaitUntil(() -> ripe(helper, field, 0))
                .thenExecute(() -> {
                    long took = helper.getTick() - since[0];
                    helper.assertTrue(took <= SOON, "what ripened behind the round stood for " + took + " ticks after it");
                })
                .thenSucceed();
    }

    /**
     * An area that takes long to look through is rested from three times as long, however much ripens in it without a word. And a
     * longer time between two looks counts as soon as it is set.
     */
    @GameTest(template = ARENA, timeoutTicks = 900, batch = A_LITTLE_A_TICK)
    public static void aLongRoundIsRestedFromThreeTimesAsLong(GameTestHelper helper) {
        BlockPos crop = MACHINE.offset(2, 0, 0);
        int most = 3 * LOOK_AGAIN;
        helper.startSequence()
                .thenExecute(() -> {
                    ServerConfig.AREA_POSITIONS_PER_TICK.set(16);
                    lookAgainEvery(LOOK_AGAIN);
                    plant(helper, crop, Blocks.FARMLAND, Blocks.WHEAT.defaultBlockState());
                    HarvesterBlockEntity harvester = stand(helper, MACHINE);
                    harvester.tierSlot().setStackInSlot(0, AreaMachineTests.upgradeTo(MachineTier.ULTIMATE));
                    harvester.setArea(new WorkArea(5, 20, 5, 0, 9, 0));
                })
                .thenWaitUntil(() -> WorldMachineRigs.assertHalt(helper, harvester(helper, MACHINE), Halt.NOTHING_RIPE, "over a young crop"))
                .thenExecute(() -> {
                    lookAgainEvery(most);
                    helper.assertValueEqual(harvester(helper, MACHINE).betweenPasses(), most, "ticks between two rounds once the config says so");
                    ripenWithoutAWord(helper, crop);
                })
                .thenWaitUntil(() -> {
                    young(helper, crop, Blocks.WHEAT.defaultBlockState());
                    helper.assertTrue(harvester(helper, MACHINE).betweenPasses() < most, "it cut what nobody told of and looks no sooner");
                })
                .thenExecute(() -> {
                    int pass = harvester(helper, MACHINE).ticksOfAPass();
                    helper.assertTrue(pass >= 10, "the rig: it looked through all of it in " + pass + " ticks");
                    helper.assertValueEqual(harvester(helper, MACHINE).betweenPasses(), 3 * pass, "ticks to the next round after one of " + pass);
                })
                .thenSucceed();
    }

    /**
     * The harvester keeps up with its field and never shows idle for a moment in between. Every crop
     * of a field is ripe again a tick after it was cut, without a word; there are more kinds than
     * free slots, and somebody takes all it gives. So with every upgrade in it cuts the whole field
     * in every tick and draws FE in every tick, and its bar is never empty.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aFieldThatIsRipeInEveryTickIsCutInEveryTick(GameTestHelper helper) {
        List<BlockState> kinds = List.of(RIPE, Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE),
                Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE),
                Blocks.BEETROOTS.defaultBlockState().setValue(BeetrootBlock.AGE, BeetrootBlock.MAX_AGE));
        List<BlockPos> field = WorldMachineRigs.around(MACHINE);
        ItemStackHandler taker = new ItemStackHandler(27) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return !stack.is(Items.DIRT);
            }
        };
        Runnable ripen = () -> IntStream.range(0, field.size()).forEach(index -> helper.getLevel().setBlock(
                helper.absolutePos(field.get(index)), kinds.get(index % kinds.size()), Block.UPDATE_CLIENTS));
        int[] ticks = new int[1];
        List<String> wrong = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    field.forEach(pos -> helper.setBlock(pos.below(), Blocks.FARMLAND));
                    ripen.run();
                    ForeignInventories.install(helper, FLOOR, taker);
                    HarvesterBlockEntity harvester = stand(helper, MACHINE);
                    EnergyBalanceTests.fit(harvester, true);
                    EnergyBalanceTests.prime(harvester);
                    harvester.setArea(WorldMachineRigs.sheet(0));
                    harvester.sideConfig().setAuto(TransferKind.ITEM, true, true);
                    IntStream.range(2, harvester.outputHandler().getSlots()).forEach(slot ->
                            harvester.outputHandler().insertItem(slot, new ItemStack(Items.DIRT), false));
                })
                .thenWaitUntil(() -> helper.assertTrue(field.stream().noneMatch(pos -> kinds.contains(helper.getBlockState(pos))),
                        "the field is cut a first time"))
                .thenExecuteFor(60, () -> {
                    HarvesterBlockEntity harvester = harvester(helper, MACHINE);
                    long left = field.stream().filter(pos -> kinds.contains(helper.getBlockState(pos))).count();
                    if (left > 0 || harvester.displayedEnergyRate() >= 0 || harvester.progressFraction() < 1 || harvester.halt() != Halt.NONE) {
                        wrong.add("tick " + ticks[0] + ": " + left + " left, " + harvester.displayedEnergyRate() + " FE, its bar at "
                                + harvester.progressFraction() + ", " + harvester.halt());
                    }
                    ticks[0]++;
                    ripen.run();
                    WorldMachineRigs.power(harvester);
                    IntStream.range(0, taker.getSlots()).forEach(slot -> taker.setStackInSlot(slot, ItemStack.EMPTY));
                })
                .thenExecute(() -> {
                    helper.assertTrue(wrong.isEmpty(), "of " + ticks[0] + " ticks " + wrong.size() + " were not whole: "
                            + wrong.subList(0, Math.min(4, wrong.size())));
                    WorldMachineRigs.assertNothingLies(helper, MACHINE, 6, "a harvest somebody takes");
                })
                .thenSucceed();
    }

    /**
     * Two layers that hold nothing stand over the crops of its area, and each takes it a tick to read. Every crop is ripe again a tick
     * after it was cut, so in between it looks, and its window says "Working", neither that nothing is ripe nor "Idle".
     */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = A_LITTLE_A_TICK)
    public static void aFieldUnderEmptyLayersIsNeverCalledDone(GameTestHelper helper) {
        List<BlockPos> field = WorldMachineRigs.around(MACHINE);
        Runnable ripen = () -> field.forEach(crop -> ripenWithoutAWord(helper, crop));
        List<String> said = new ArrayList<>();
        int[] looked = new int[1];
        MachineMenu<?>[] window = new MachineMenu<?>[1];
        helper.startSequence()
                .thenExecute(() -> {
                    ServerConfig.AREA_POSITIONS_PER_TICK.set(16);
                    ServerConfig.invalidate();
                    window[0] = quickIn(helper, field, new WorkArea(5, 3, 5, 0, 1, 0));
                    ripen.run();
                })
                .thenWaitUntil(() -> helper.assertTrue(field.stream().noneMatch(pos -> helper.getBlockState(pos).equals(RIPE)),
                        "the field is cut a first time"))
                .thenExecuteFor(60, () -> {
                    HarvesterBlockEntity harvester = harvester(helper, MACHINE);
                    looked[0] += window[0].energyRate() == 0 ? 1 : 0;
                    if (harvester.halt() != Halt.NONE) {
                        said.add(harvester.halt().name());
                    }
                    String bar = ((TranslatableContents) window[0].rateLine().getContents()).getKey();
                    if (bar.equals("gui.actualgenerators.rate.idle")) {
                        said.add(bar);
                    }
                    if (!harvester.isWorking() && window[0].progress() > 0) {
                        said.add("a bar of " + window[0].progress() + " without work");
                    }
                    WorldMachineRigs.power(harvester);
                    EnergyBalanceTests.empty(harvester.outputHandler());
                    ripen.run();
                })
                .thenExecute(() -> {
                    helper.assertTrue(looked[0] > 10, "the rig: it looked in " + looked[0] + " ticks of 60");
                    helper.assertValueEqual(said.stream().distinct().toList(), List.of(), "what it says over a field that is ripe in every tick");
                })
                .thenSucceed();
    }

    /** A field that is ripe again five ticks after it was cut, without a word, is cut again a few ticks later and not every twenty. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aFieldThatIsRipeAFewTicksLaterIsNotSleptPast(GameTestHelper helper) {
        List<BlockPos> field = WorldMachineRigs.around(MACHINE);
        int ripensIn = 5;
        int ticks = 200;
        int[] young = new int[1];
        int[] cut = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    quickIn(helper, field, WorldMachineRigs.sheet(0));
                    field.forEach(crop -> ripenWithoutAWord(helper, crop));
                })
                .thenWaitUntil(() -> helper.assertTrue(field.stream().noneMatch(pos -> helper.getBlockState(pos).equals(RIPE)),
                        "the field is cut a first time"))
                .thenExecuteFor(ticks, () -> {
                    WorldMachineRigs.power(harvester(helper, MACHINE));
                    EnergyBalanceTests.empty(harvester(helper, MACHINE).outputHandler());
                    if (field.stream().noneMatch(pos -> helper.getBlockState(pos).equals(RIPE)) && ++young[0] == ripensIn) {
                        young[0] = 0;
                        cut[0]++;
                        field.forEach(crop -> ripenWithoutAWord(helper, crop));
                    }
                })
                .thenExecute(() -> helper.assertTrue(cut[0] >= ticks / 10, "a field ripe again after " + ripensIn + " ticks was cut " + cut[0]
                        + " times in " + ticks + " ticks"))
                .thenSucceed();
    }

    /** A Harvester over young wheat with every upgrade in and warm, and its window. */
    private static MachineMenu<?> quickIn(GameTestHelper helper, List<BlockPos> field, WorkArea area) {
        field.forEach(crop -> plant(helper, crop, Blocks.FARMLAND, Blocks.WHEAT.defaultBlockState()));
        HarvesterBlockEntity harvester = stand(helper, MACHINE);
        EnergyBalanceTests.fit(harvester, true);
        EnergyBalanceTests.prime(harvester);
        harvester.setArea(area);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        return (MachineMenu<?>) harvester.createMenu(1, player.getInventory(), player);
    }

    /**
     * One crop in the top layer of an area that takes some forty ticks to look through, ripe without a word: while the rest of that pass
     * goes on it is at work, and no longer. What it says then is that nothing is ripe. In its very first pass it is the same.
     */
    @GameTest(template = FIELD, timeoutTicks = 900, batch = A_LONG_PASS)
    public static void whatItLastDidIsOverWithThePassThatFoundIt(GameTestHelper helper) {
        BlockPos machine = new BlockPos(11, 2, 11);
        BlockPos crop = machine.offset(-7, 10, -7);
        int[] ticks = new int[1];
        int[] pass = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    ServerConfig.AREA_POSITIONS_PER_TICK.set(16);
                    lookAgainEvery(LOOK_AGAIN);
                    plant(helper, crop, Blocks.FARMLAND, RIPE);
                    HarvesterBlockEntity harvester = stand(helper, machine);
                    EnergyBalanceTests.fit(harvester, true);
                    harvester.setArea(new WorkArea(17, 11, 17, 0, 5, 0));
                })
                .thenWaitUntil(() -> young(helper, crop, Blocks.WHEAT.defaultBlockState()))
                .thenExecuteFor(30, () -> WorldMachineRigs.assertHalt(helper, harvester(helper, machine), Halt.NONE, "in its first round, behind the crop it cut"))
                .thenWaitUntil(() -> WorldMachineRigs.assertHalt(helper, harvester(helper, machine), Halt.NOTHING_RIPE, "over a young crop"))
                .thenExecute(() -> {
                    pass[0] = harvester(helper, machine).ticksOfAPass();
                    helper.assertTrue(pass[0] >= 40, "the rig: it looked through all of it in " + pass[0] + " ticks");
                    ripenWithoutAWord(helper, crop);
                })
                .thenWaitUntil(() -> young(helper, crop, Blocks.WHEAT.defaultBlockState()))
                .thenWaitUntil(() -> {
                    ticks[0]++;
                    helper.assertTrue(harvester(helper, machine).halt() != Halt.NONE, "it goes on after the pass that found the crop");
                })
                .thenExecute(() -> {
                    WorldMachineRigs.assertHalt(helper, harvester(helper, machine), Halt.NOTHING_RIPE, "with the one crop cut");
                    helper.assertTrue(ticks[0] > pass[0] - 8 && ticks[0] < pass[0] + 5, "ticks it was at work for one crop, in a pass of " + pass[0] + ": " + ticks[0]);
                })
                .thenSucceed();
    }

    /**
     * The whole top layer of that area is ripe again a tick after it was cut. A pass finds it in its first ticks and reads on for some
     * forty, and right behind it the next one begins: neither the end of a pass nor the beginning of one says that nothing is ripe.
     */
    @GameTest(template = FIELD, timeoutTicks = 900, batch = A_LONG_PASS)
    public static void aFieldOnTopOfALongPassIsNeverCalledDone(GameTestHelper helper) {
        BlockPos machine = new BlockPos(11, 2, 11);
        List<BlockPos> field = BlockPos.betweenClosedStream(machine.offset(-8, 10, -8), machine.offset(8, 10, 8)).map(BlockPos::immutable).toList();
        List<String> said = new ArrayList<>();
        int[] pass = new int[1];
        int[] passes = new int[1];
        MachineMenu<?>[] window = new MachineMenu<?>[1];
        helper.startSequence()
                .thenExecute(() -> {
                    ServerConfig.AREA_POSITIONS_PER_TICK.set(16);
                    lookAgainEvery(LOOK_AGAIN);
                    field.forEach(crop -> plant(helper, crop, Blocks.FARMLAND, RIPE));
                    HarvesterBlockEntity harvester = stand(helper, machine);
                    EnergyBalanceTests.fit(harvester, true);
                    harvester.setArea(new WorkArea(17, 11, 17, 0, 5, 0));
                    EnergyBalanceTests.prime(harvester);
                    ServerPlayer player = LogicPadTests.testPlayer(helper);
                    window[0] = (MachineMenu<?>) harvester.createMenu(1, player.getInventory(), player);
                })
                .thenWaitUntil(() -> {
                    HarvesterBlockEntity harvester = harvester(helper, machine);
                    WorldMachineRigs.power(harvester);
                    EnergyBalanceTests.empty(harvester.outputHandler());
                    helper.assertTrue(field.stream().noneMatch(pos -> helper.getBlockState(pos).equals(RIPE)), "the field is cut a first time");
                })
                .thenExecuteFor(200, () -> {
                    HarvesterBlockEntity harvester = harvester(helper, machine);
                    passes[0] += harvester.ticksOfAPass() < pass[0] ? 1 : 0;
                    pass[0] = harvester.ticksOfAPass();
                    String bar = ((TranslatableContents) window[0].rateLine().getContents()).getKey();
                    if (harvester.halt() != Halt.NONE || bar.equals("gui.actualgenerators.rate.idle")) {
                        said.add(harvester.halt() + ", " + bar + " in tick " + pass[0] + " of a pass");
                    }
                    WorldMachineRigs.power(harvester);
                    EnergyBalanceTests.empty(harvester.outputHandler());
                    field.forEach(crop -> ripenWithoutAWord(helper, crop));
                })
                .thenExecute(() -> {
                    helper.assertTrue(passes[0] >= 3 && passes[0] <= 6, "the rig: passes that began in 200 ticks: " + passes[0]);
                    helper.assertValueEqual(said.stream().distinct().limit(6).toList(), List.of(), "what it says over a field that is ripe in every tick");
                })
                .thenSucceed();
    }

    /**
     * A tree of more blocks than a tick may fell is paid for once: the ticks after that one are work, its last one and the one behind
     * that too, and its window says so.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aTreeThatTakesLongerThanItIsPaidForIsNotIdle(GameTestHelper helper) {
        List<String> said = new ArrayList<>();
        int[] gone = new int[1];
        MachineMenu<?>[] window = new MachineMenu<?>[1];
        helper.startSequence()
                .thenExecute(() -> {
                    darkOak(helper, new BlockPos(10, 2, 9));
                    int blocks = standing(helper, true) + standing(helper, false);
                    helper.assertTrue(blocks > ServerConfig.valueOr(ServerConfig.HARVESTER_TREE_BLOCKS_PER_TICK, 64), "the rig: the tree comes down in one tick: " + blocks);
                    HarvesterBlockEntity harvester = stand(helper, BESIDE_THE_TREE);
                    ServerPlayer player = LogicPadTests.testPlayer(helper);
                    window[0] = (MachineMenu<?>) harvester.createMenu(1, player.getInventory(), player);
                })
                .thenExecuteFor(150, () -> {
                    gone[0] += standing(helper, true) + standing(helper, false) == 0 ? 1 : 0;
                    if (gone[0] <= 10 && (!said.isEmpty() || window[0].energyRate() != 0)) {
                        said.add(((TranslatableContents) window[0].rateLine().getContents()).getKey());
                        helper.assertTrue(window[0].isWorking(), "its lamp is dark " + gone[0] + " ticks after the tree was gone, with " + window[0].halt());
                    }
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(standing(helper, true) + standing(helper, false), 0, "blocks of the tree that stand");
                    helper.assertValueEqual(said.stream().distinct().toList(), List.of("gui.actualgenerators.rate.consuming",
                            "gui.actualgenerators.working"), "what the energy bar says while the tree comes down");
                })
                .thenSucceed();
    }

    private static void cutAndBackSoon(GameTestHelper helper, BlockPos crop) {
        young(helper, crop, Blocks.WHEAT.defaultBlockState());
        helper.assertValueEqual(harvester(helper, MACHINE).betweenPasses(), 20, "ticks to the next round after one nobody told of");
    }

    private static void lookAgainEvery(int ticks) {
        ServerConfig.AREA_LOOK_AGAIN_TICKS.set(ticks);
        ServerConfig.invalidate();
    }

    private static void ripenWithoutAWord(GameTestHelper helper, BlockPos crop) {
        helper.getLevel().setBlock(helper.absolutePos(crop), RIPE, Block.UPDATE_CLIENTS);
    }

    private static void ripe(GameTestHelper helper, List<BlockPos> field, int expected) {
        helper.assertValueEqual((int) field.stream().filter(pos -> helper.getBlockState(pos).equals(RIPE)).count(), expected, "crops that stand ripe");
    }

    @AfterBatch(batch = WITHOUT_A_WORD)
    public static void everyFieldIsLookedAtAsBefore(ServerLevel level) {
        lookAgainEvery(ServerConfig.AREA_LOOK_AGAIN_TICKS.getDefault());
    }

    @AfterBatch(batch = A_LONG_PASS)
    public static void everyAreaIsLookedThroughAndAgainAsBefore(ServerLevel level) {
        everyAreaIsLookedThroughAsBefore(level);
    }

    @AfterBatch(batch = A_LITTLE_A_TICK)
    public static void everyAreaIsLookedThroughAsBefore(ServerLevel level) {
        ServerConfig.AREA_POSITIONS_PER_TICK.set(ServerConfig.AREA_POSITIONS_PER_TICK.getDefault());
        lookAgainEvery(ServerConfig.AREA_LOOK_AGAIN_TICKS.getDefault());
    }

    /** Full slots: the crop stands ripe, nothing of it is lost, and it is cut once there is room. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void withFullSlotsTheCropStaysRipe(GameTestHelper helper) {
        BlockPos crop = MACHINE.offset(2, 0, 0);
        helper.startSequence()
                .thenExecute(() -> {
                    plant(helper, crop, Blocks.FARMLAND, RIPE);
                    WorldMachineRigs.fullButForDirt(stand(helper, MACHINE).outputHandler());
                })
                .thenIdle(ONE)
                .thenExecute(() -> {
                    young(helper, crop, RIPE);
                    WorldMachineRigs.assertHalt(helper, harvester(helper, MACHINE), Halt.NO_ROOM, "with full slots");
                    EnergyBalanceTests.empty(harvester(helper, MACHINE).outputHandler());
                })
                .thenIdle(ONE)
                .thenExecute(() -> {
                    young(helper, crop, Blocks.WHEAT.defaultBlockState());
                    helper.assertValueEqual(held(helper, Items.WHEAT), 1, "the wheat it got");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ whom it asks

    /** A crop and a tree its placer may not break stand as they are; each claim is asked once and not every tick. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void itCutsNothingItsPlacerMayNotBreak(GameTestHelper helper) {
        BlockPos crop = MACHINE.offset(2, 0, 0);
        BlockPos trunk = MACHINE.offset(-2, 0, 0);
        int[] asked = new int[1];
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    plant(helper, crop, Blocks.FARMLAND, RIPE);
                    column(helper, trunk, Blocks.DIRT, Blocks.OAK_LOG, 3);
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        helper.setBlock(trunk.above(2).relative(side), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
                    }
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "harvester-claim");
                    WorldMachineRigs.placedBy(helper, placer, ModBlocks.HARVESTER.get(), FLOOR, HarvesterBlockEntity.class);
                    for (BlockPos pos : List.of(crop, trunk.above(2))) {
                        over.add(WorldMachineRigs.onBreak(helper, placer, pos, event -> {
                            asked[0]++;
                            event.setCanceled(true);
                        }));
                    }
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    young(helper, crop, RIPE);
                    for (int up = 0; up < 3; up++) {
                        helper.assertBlockPresent(Blocks.OAK_LOG, trunk.above(up));
                    }
                    helper.assertValueEqual(asked[0], 2, "how often the two claims were asked");
                    helper.assertValueEqual(WorldMachineRigs.count(harvester(helper, MACHINE).outputHandler()), 0, "what it took");
                    WorldMachineRigs.assertHalt(helper, harvester(helper, MACHINE), Halt.CLAIMED, "beside a crop and a tree that are claimed");
                })
                .thenSucceed();
    }

    /** A crop another mod took while the claim was asked is not in the slots as well, and not sown again. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aCropSomebodyElseTookMeanwhileIsNotInItsSlotsToo(GameTestHelper helper) {
        BlockPos crop = MACHINE.offset(2, 0, 0);
        int[] taken = new int[1];
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    plant(helper, crop, Blocks.FARMLAND, RIPE);
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "harvester-gone");
                    WorldMachineRigs.placedBy(helper, placer, ModBlocks.HARVESTER.get(), FLOOR, HarvesterBlockEntity.class);
                    over.add(WorldMachineRigs.onBreak(helper, placer, crop, event -> {
                        taken[0]++;
                        helper.setBlock(crop, Blocks.AIR);
                    }));
                })
                .thenIdle(ONE)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    helper.assertValueEqual(taken[0], 1, "the rig: how often the crop was taken");
                    helper.assertBlockPresent(Blocks.AIR, crop);
                    helper.assertValueEqual(WorldMachineRigs.count(harvester(helper, MACHINE).outputHandler()), 0, "what it has of it");
                })
                .thenSucceed();
    }

    /**
     * A house of logs is nothing but logs on earth, and each of them was followed through all of the
     * walls, all in one tick, and again on every pass. Now it is a few hundred logs a tick, and once
     * for a good while.
     */
    @GameTest(template = FIELD, timeoutTicks = 1000)
    public static void aHouseOfLogsIsFollowedALittleATickAndNotAgainForAWhile(GameTestHelper helper) {
        BlockPos machine = new BlockPos(8, 1, 8);
        int oneTree = ServerConfig.valueOr(ServerConfig.HARVESTER_MOST_LOGS, 1024);
        int[] most = new int[1];
        int[] all = new int[1];
        int[] late = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    // More of them than one tree may have.
                    for (BlockPos pos : BlockPos.betweenClosed(0, 4, 0, 16, 8, 16)) {
                        helper.setBlock(pos, pos.getY() == 4 ? Blocks.DIRT : Blocks.OAK_LOG);
                    }
                    stand(helper, machine).setArea(new WorkArea(9, 1, 9, 0, 4, 0));
                })
                .thenExecuteFor(100, () -> {
                    int now = harvester(helper, machine).logsFollowed(helper.getLevel());
                    most[0] = Math.max(most[0], now);
                    all[0] += now;
                })
                .thenExecuteFor(650, () -> late[0] += harvester(helper, machine).logsFollowed(helper.getLevel()))
                .thenExecute(() -> {
                    helper.assertTrue(all[0] > 4 * oneTree, "the rig: the harvester follows the logs, " + all[0] + " of them");
                    helper.assertTrue(most[0] <= HarvesterBlockEntity.LOGS_A_TICK + oneTree, most[0] + " logs followed in one tick");
                    helper.assertValueEqual(late[0], 0, "logs followed again within the next 650 ticks");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ a tree half felled (2026-12-26)

    /** Its logs and leaves go first and the trunk's foot last: what a load cut short left the foot standing, for good, and no sapling. */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aTreeBegunIsFinishedAfterALoad(GameTestHelper helper) {
        halfFelled(helper, () -> Saves.reload(helper, BESIDE_THE_TREE));
    }

    /** The same when somebody sets its area meanwhile. */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aTreeBegunIsFinishedWhenItsAreaIsSet(GameTestHelper helper) {
        halfFelled(helper, () -> harvester(helper, BESIDE_THE_TREE).setArea(new WorkArea(5, 3, 5, 0, 0, 0)));
    }

    /** The same when the area no longer has a log of it, and a load comes before the next operation begins. */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aTreeBegunIsFinishedOutsideItsAreaAfterALoad(GameTestHelper helper) {
        halfFelled(helper, () -> {
            harvester(helper, BESIDE_THE_TREE).setArea(new WorkArea(1, 1, 1, 2, 0, 2));
            Saves.reload(helper, BESIDE_THE_TREE);
        });
    }

    private static final BlockPos BESIDE_THE_TREE = new BlockPos(12, 2, 11);
    private static final String TAKEN_DOWN = "a harvester taken down as it hands over";
    private static final ResourceKey<LootTable> OF_LEAVES = Blocks.DARK_OAK_LEAVES.getLootTable();

    private static void halfFelled(GameTestHelper helper, Runnable meanwhile) {
        BlockPos foot = new BlockPos(10, 2, 9);
        List<BlockPos> feet = List.of(foot, foot.east(), foot.south(), foot.south().east());
        helper.startSequence()
                .thenExecute(() -> {
                    darkOak(helper, foot);
                    stand(helper, BESIDE_THE_TREE);
                })
                .thenWaitUntil(() -> helper.assertTrue(standing(helper, true) == 4 && standing(helper, false) > 0,
                        "the rig: " + standing(helper, true) + " logs and " + standing(helper, false) + " leaves stand, and it is never in the middle of it"))
                .thenExecute(() -> {
                    meanwhile.run();
                    WorldMachineRigs.power(harvester(helper, BESIDE_THE_TREE));
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertTrue(standing(helper, true) + standing(helper, false) == 0,
                            "of the tree stand " + standing(helper, true) + " logs and " + standing(helper, false) + " leaves");
                    feet.forEach(at -> helper.assertBlockPresent(Blocks.DARK_OAK_SAPLING, at));
                })
                .thenSucceed();
    }

    /** One grown out of four saplings, this the first of them. */
    private static void darkOak(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        for (BlockPos at : List.of(foot, foot.east(), foot.south(), foot.south().east())) {
            plant(helper, at, Blocks.DIRT, Blocks.DARK_OAK_SAPLING.defaultBlockState());
        }
        helper.assertTrue(TreeGrower.DARK_OAK.growTree(level, level.getChunkSource().getGenerator(), helper.absolutePos(foot),
                Blocks.DARK_OAK_SAPLING.defaultBlockState(), RandomSource.create(3)), "the rig: the tree grows");
    }

    /** Three logs high, with five leaves at its top. */
    static void smallTree(GameTestHelper helper, BlockPos foot, Block log, Block leaves) {
        plant(helper, foot, Blocks.DIRT, log.defaultBlockState());
        helper.setBlock(foot.above(), log);
        BlockPos top = foot.above(2);
        helper.setBlock(top, log);
        BlockState leaf = leaves.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1).setValue(LeavesBlock.PERSISTENT, false);
        for (Direction side : Direction.values()) {
            if (side != Direction.DOWN) {
                helper.setBlock(top.relative(side), leaf);
            }
        }
    }

    /** What the tree before it grew from is not what this one grows from: a mangrove's leaves do not say. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aTreeThatDoesNotSayWhatItGrowsFromGetsNoOthersSapling(GameTestHelper helper) {
        BlockPos foot = MACHINE.offset(2, 0, 0);
        helper.startSequence()
                .thenExecute(() -> {
                    HarvesterBlockEntity harvester = stand(helper, MACHINE);
                    CompoundTag saved = harvester.saveWithFullMetadata(helper.getLevel().registryAccess());
                    saved.putString("Sapling", "minecraft:oak_sapling");
                    harvester.loadWithComponents(saved, helper.getLevel().registryAccess());
                    smallTree(helper, foot, Blocks.MANGROVE_LOG, Blocks.MANGROVE_LEAVES);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, Items.MANGROVE_LOG), 3, "the rig: the logs it got");
                    helper.assertBlockPresent(Blocks.AIR, foot);
                })
                .thenSucceed();
    }

    /** A trunk another mod took while the claim was asked is not the harvester's, and neither is the place it stood in. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aTrunkSomebodyElseTookMeanwhileLeavesNoSapling(GameTestHelper helper) {
        BlockPos foot = MACHINE.offset(2, 0, 0);
        int[] taken = new int[1];
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    smallTree(helper, foot, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "harvester-trunk");
                    WorldMachineRigs.placedBy(helper, placer, ModBlocks.HARVESTER.get(), FLOOR, HarvesterBlockEntity.class);
                    over.add(WorldMachineRigs.onBreak(helper, placer, foot, event -> {
                        taken[0]++;
                        helper.setBlock(foot, Blocks.AIR);
                    }));
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    helper.assertValueEqual(taken[0], 1, "the rig: how often the trunk was taken");
                    helper.assertValueEqual(held(helper, Items.OAK_LOG), 2, "the rig: the logs it got");
                    helper.assertBlockPresent(Blocks.AIR, foot);
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ what a tree grew from (2026-12-26)

    /**
     * A flowering azalea grows into the same tree as an azalea, and a mangrove's leaves do not say what
     * it grew from at all: the machine remembers what stood there, over a load as well.
     */
    @GameTest(template = FIELD, timeoutTicks = 1600)
    public static void itSowsTheKindThatStoodThere(GameTestHelper helper) {
        BlockPos foot = new BlockPos(10, 2, 9);
        Map<Block, TreeGrower> kinds = new LinkedHashMap<>();
        kinds.put(Blocks.FLOWERING_AZALEA, TreeGrower.AZALEA);
        kinds.put(Blocks.AZALEA, TreeGrower.AZALEA);
        kinds.put(Blocks.MANGROVE_PROPAGULE, TreeGrower.MANGROVE);
        var sequence = helper.startSequence().thenExecute(() -> stand(helper, BESIDE_THE_TREE));
        kinds.forEach((sapling, grower) -> {
            for (int number = 1; number <= 3; number++) {
                int seed = number;
                sequence.thenExecute(() -> {
                    clear(helper);
                    helper.setBlock(foot.below(), Blocks.DIRT);
                    helper.setBlock(foot, sapling);
                    WorldMachineRigs.power(harvester(helper, BESIDE_THE_TREE));
                }).thenIdle(20).thenExecute(() -> {
                    Saves.reload(helper, BESIDE_THE_TREE);
                    EnergyBalanceTests.empty(harvester(helper, BESIDE_THE_TREE).outputHandler());
                    harvester(helper, BESIDE_THE_TREE).setArea(new WorkArea(5, 5, 5, 0, 2, 0));
                    ServerLevel level = helper.getLevel();
                    // A mangrove on roots taller than the area is out of its reach, and another is grown in its place.
                    helper.assertTrue(IntStream.range(0, 60).anyMatch(again -> {
                        clear(helper);
                        helper.setBlock(foot, sapling);
                        return grower.growTree(level, level.getChunkSource().getGenerator(), helper.absolutePos(foot), sapling.defaultBlockState(),
                                RandomSource.create(seed + 100L * again))
                                && BlockPos.betweenClosedStream(foot.offset(-1, 0, -1), foot.offset(1, 3, 1))
                                .anyMatch(pos -> helper.getBlockState(pos).is(BlockTags.LOGS));
                    }), "the rig: " + sapling + " grows within reach from seed " + seed);
                    helper.assertTrue(standing(helper, true) >= 4, "the rig: a tree of " + standing(helper, true) + " logs");
                    // Not every tree drops what it grows from, and a mangrove's leaves never do.
                    for (Block one : kinds.keySet()) {
                        ItemHandlerHelper.insertItemStacked(harvester(helper, BESIDE_THE_TREE).outputHandler(), new ItemStack(one), false);
                    }
                }).thenIdle(60).thenExecute(() -> {
                    helper.assertValueEqual(standing(helper, true), 0, sapling + ", seed " + seed + ": logs that stand, and it says "
                            + harvester(helper, BESIDE_THE_TREE).halt() + " over " + harvester(helper, BESIDE_THE_TREE).box());
                    helper.assertValueEqual(helper.getBlockState(foot).getBlock(), sapling, sapling + ", seed " + seed + ": what is sown");
                });
            }
        });
        sequence.thenSucceed();
    }

    /** Everything a tree is and leaves behind, but for the machine. */
    private static void clear(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 2, 0), new BlockPos(23, 20, 23))) {
            if (!pos.equals(BESIDE_THE_TREE) && !helper.getBlockState(pos).isAir()) {
                helper.setBlock(pos, Blocks.AIR);
            }
        }
    }

    /** A foot of five logs grew from one sapling; there is a sapling for each log only where the trunk is two by two. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aFootThatSpreadsGetsOneSapling(GameTestHelper helper) {
        BlockPos foot = MACHINE.offset(2, 0, -2);
        helper.startSequence()
                .thenExecute(() -> {
                    smallTree(helper, foot, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        plant(helper, foot.relative(side), Blocks.DIRT, Blocks.OAK_LOG.defaultBlockState());
                    }
                    stand(helper, MACHINE).setArea(new WorkArea(9, 3, 9, 0, 0, 0));
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, Items.OAK_LOG), 7, "the logs it got");
                    helper.assertBlockPresent(Blocks.OAK_SAPLING, foot);
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        helper.assertBlockPresent(Blocks.AIR, foot.relative(side));
                    }
                })
                .thenSucceed();
    }

    /** A tick's share of blocks that ends between the four feet of a trunk left the other feet standing, and three saplings short. */
    @GameTest(template = FIELD, timeoutTicks = 300)
    public static void aTreeIsFinishedWhenATickEndsAmongItsFeet(GameTestHelper helper) {
        BlockPos foot = new BlockPos(10, 2, 9);
        List<BlockPos> feet = List.of(foot, foot.east(), foot.south(), foot.south().east());
        helper.startSequence()
                .thenExecute(() -> {
                    int blocks = 0;
                    for (BlockPos at : feet) {
                        plant(helper, at, Blocks.DIRT, Blocks.DARK_OAK_LOG.defaultBlockState());
                    }
                    int aTick = ServerConfig.valueOr(ServerConfig.HARVESTER_TREE_BLOCKS_PER_TICK, 64);
                    BlockState leaf = Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                    // Two of the feet are left for the next tick.
                    for (int up = 1; up < 18 && blocks < aTick - 2; up++) {
                        for (BlockPos at : feet) {
                            if (blocks < aTick - 2) {
                                helper.setBlock(at.above(up), Blocks.DARK_OAK_LOG);
                                blocks++;
                            }
                        }
                        for (BlockPos at : List.of(foot.north(), foot.west(), foot.east(2), foot.south(2))) {
                            if (up > 1 && blocks < aTick - 2) {
                                helper.setBlock(at.above(up), leaf);
                                blocks++;
                            }
                        }
                    }
                    helper.assertValueEqual(blocks, aTick - 2, "the rig: the blocks over its feet");
                    stand(helper, BESIDE_THE_TREE);
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertValueEqual(standing(helper, true) + standing(helper, false), 0, "blocks of the tree that stand");
                    feet.forEach(at -> helper.assertBlockPresent(Blocks.DARK_OAK_SAPLING, at));
                })
                .thenSucceed();
    }

    /** A propagule in the leaves has not been planted, and nothing is sown where it hung. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aPropaguleThatHangsIsNotRemembered(GameTestHelper helper) {
        BlockPos planted = MACHINE.offset(2, 0, -2);
        BlockPos hangs = MACHINE.offset(2, 0, 0);
        helper.startSequence()
                .thenExecute(() -> {
                    plant(helper, planted, Blocks.DIRT, Blocks.MANGROVE_PROPAGULE.defaultBlockState());
                    helper.setBlock(hangs.above(), Blocks.MANGROVE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                    helper.setBlock(hangs, Blocks.MANGROVE_PROPAGULE.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
                    stand(helper, MACHINE).setArea(new WorkArea(5, 3, 5, 0, 0, 0));
                })
                .thenIdle(40)
                .thenExecute(() -> helper.assertValueEqual(remembered(helper), List.of(helper.absolutePos(planted)), "the saplings it remembers"))
                .thenSucceed();
    }

    /**
     * A tomato on a stick of another mod drops nothing as a block and gives its fruit to a hand alone: such a
     * plant was set back to a young one for nothing. In a batch of its own, since beetroots drop nothing meanwhile.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "a crop without drops")
    public static void aRipePlantThatGivesNothingIsLeftAlone(GameTestHelper helper) {
        BlockPos bare = MACHINE.offset(2, 0, -2);
        BlockPos wheat = MACHINE.offset(2, 0, 2);
        BlockState ripe = Blocks.BEETROOTS.defaultBlockState().setValue(BeetrootBlock.AGE, BeetrootBlock.MAX_AGE);
        ResourceKey<LootTable> theirs = Blocks.BEETROOTS.getLootTable();
        helper.startSequence()
                .thenExecute(() -> {
                    lootOf(Blocks.BEETROOTS, BuiltInLootTables.EMPTY);
                    plant(helper, bare, Blocks.FARMLAND, ripe);
                    plant(helper, wheat, Blocks.FARMLAND, RIPE);
                    stand(helper, MACHINE).setArea(new WorkArea(5, 1, 5, 0, 0, 0));
                })
                .thenIdle(80)
                .thenExecute(() -> lootOf(Blocks.BEETROOTS, theirs))
                .thenExecute(() -> {
                    helper.assertValueEqual(helper.getBlockState(bare), ripe, "a ripe plant that gives nothing");
                    helper.assertValueEqual(held(helper, Items.WHEAT), 1, "the wheat it got beside it");
                    harvester(helper, MACHINE).setArea(new WorkArea(5, 1, 5, 0, 0, 0));
                })
                .thenIdle(80)
                .thenExecute(() -> helper.assertValueEqual(held(helper, Items.BEETROOT), 1, "the beetroot it got once it gives some"))
                .thenSucceed();
    }

    private static void lootOf(Block block, ResourceKey<LootTable> loot) {
        ObfuscationReflectionHelper.setPrivateValue(BlockBehaviour.class, block, loot, "drops");
    }

    /** The Harvester saw three of the four saplings, and a dark oak of three never grows again. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aSquareItSawThreeOfIsSownWhole(GameTestHelper helper) {
        BlockPos foot = MACHINE.offset(1, 0, -1);
        List<BlockPos> feet = List.of(foot, foot.east(), foot.north(), foot.north().east());
        helper.startSequence()
                .thenExecute(() -> {
                    feet.subList(0, 3).forEach(at -> plant(helper, at, Blocks.DIRT, Blocks.DARK_OAK_SAPLING.defaultBlockState()));
                    stand(helper, MACHINE).setArea(new WorkArea(5, 5, 5, 0, 2, 0));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(remembered(helper).size(), 3, "the rig: the saplings it saw");
                    BlockState leaf = Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                    for (BlockPos at : feet) {
                        plant(helper, at, Blocks.DIRT, Blocks.DARK_OAK_LOG.defaultBlockState());
                        helper.setBlock(at.above(), Blocks.DARK_OAK_LOG);
                        helper.setBlock(at.above(2), leaf);
                    }
                })
                .thenIdle(60)
                .thenExecute(() -> feet.forEach(at -> helper.assertBlockPresent(Blocks.DARK_OAK_SAPLING, at)))
                .thenSucceed();
    }

    /** Two floors of trees in one area: a tree on the upper one was taken for the one that grew from the sapling under its floor. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aTreeOnTheFloorAboveIsSownWhereItStood(GameTestHelper helper) {
        BlockPos below = MACHINE.offset(2, 0, -2);
        BlockPos foot = below.above(3);
        helper.startSequence()
                .thenExecute(() -> {
                    plant(helper, below, Blocks.DIRT, Blocks.BIRCH_SAPLING.defaultBlockState());
                    stand(helper, MACHINE).setArea(new WorkArea(5, 5, 5, 0, 2, 0));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(remembered(helper), List.of(helper.absolutePos(below)), "the rig: the saplings it saw");
                    smallTree(helper, foot, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, Items.OAK_LOG), 3, "the logs it got");
                    helper.assertBlockPresent(Blocks.OAK_SAPLING, foot);
                    helper.assertBlockPresent(Blocks.BIRCH_SAPLING, below);
                })
                .thenSucceed();
    }

    /** With no room for the root in the sapling's place it forgot the place, and nothing was sown there. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aRootThatFindsNoRoomIsTakenLater(GameTestHelper helper) {
        BlockPos planted = MACHINE.offset(2, 0, -2);
        helper.startSequence()
                .thenExecute(() -> {
                    plant(helper, planted, Blocks.DIRT, Blocks.MANGROVE_PROPAGULE.defaultBlockState());
                    stand(helper, MACHINE).setArea(new WorkArea(5, 5, 5, 0, 2, 0));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(remembered(helper), List.of(helper.absolutePos(planted)), "the rig: the saplings it saw");
                    var slots = harvester(helper, MACHINE).outputHandler();
                    slots.insertItem(0, new ItemStack(Items.MANGROVE_LOG, 32), false);
                    slots.insertItem(1, new ItemStack(Items.STICK, 32), false);
                    for (int slot = 2; slot < slots.getSlots(); slot++) {
                        slots.insertItem(slot, new ItemStack(Items.COBBLESTONE, 64), false);
                    }
                    helper.setBlock(planted, Blocks.MANGROVE_ROOTS);
                    helper.setBlock(planted.above(), Blocks.MANGROVE_ROOTS);
                    helper.setBlock(planted.above(2), Blocks.MANGROVE_LOG);
                    helper.setBlock(planted.above(3), Blocks.MANGROVE_LOG);
                    BlockState leaf = Blocks.MANGROVE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                    for (Direction side : Direction.values()) {
                        if (side != Direction.DOWN) {
                            helper.setBlock(planted.above(3).relative(side), leaf);
                        }
                    }
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, Items.MANGROVE_ROOTS), 0, "the rig: the roots that found room");
                    WorldMachineRigs.assertHalt(helper, harvester(helper, MACHINE), Halt.NO_ROOM, "with a root it has no room for");
                    harvester(helper, MACHINE).outputHandler().extractItem(2, 64, false);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, Items.MANGROVE_ROOTS), 2, "the roots it stood on, one of them in the sapling's place");
                    helper.assertValueEqual(held(helper, Items.MANGROVE_LOG), 34, "the logs it has");
                    helper.assertBlockPresent(Blocks.MANGROVE_PROPAGULE, planted);
                })
                .thenSucceed();
    }

    private static List<BlockPos> remembered(GameTestHelper helper) {
        CompoundTag saved = harvester(helper, MACHINE).saveWithoutMetadata(helper.getLevel().registryAccess()).getCompound("Planted");
        return saved.getAllKeys().stream().flatMapToLong(kind -> Arrays.stream(saved.getLongArray(kind))).mapToObj(BlockPos::of).toList();
    }

    /**
     * A mangrove the machine never saw as a sapling comes down with its roots, and the propagule the machine
     * holds is sown on the ground under it and not in the air where its lowest log was. Water a root stood in stays.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aTreeOnRootsIsSownOnTheGroundUnderIt(GameTestHelper helper) {
        BlockPos ground = MACHINE.offset(2, 0, -2);
        BlockPos wet = ground.west();
        helper.startSequence()
                .thenExecute(() -> {
                    smallTree(helper, ground.above(2), Blocks.MANGROVE_LOG, Blocks.MANGROVE_LEAVES);
                    plant(helper, ground, Blocks.DIRT, Blocks.MANGROVE_ROOTS.defaultBlockState());
                    helper.setBlock(ground.above(), Blocks.MANGROVE_ROOTS);
                    helper.setBlock(wet, Blocks.MANGROVE_ROOTS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
                    HarvesterBlockEntity harvester = stand(helper, MACHINE);
                    harvester.setArea(new WorkArea(5, 5, 5, 0, 2, 0));
                    harvester.outputHandler().insertItem(0, new ItemStack(Items.MANGROVE_PROPAGULE), false);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, Items.MANGROVE_LOG) + "/" + held(helper, Items.MANGROVE_ROOTS) + "/" + held(helper, Items.MANGROVE_PROPAGULE), "3/3/0",
                            "the logs, the roots and the propagules it holds");
                    helper.assertBlockPresent(Blocks.MANGROVE_PROPAGULE, ground);
                    helper.assertBlockPresent(Blocks.WATER, wet);
                })
                .thenSucceed();
    }

    /** At the edge of what is loaded: a root with nothing loaded beside it cannot be taken, and a tree that counts it is never done. */
    @GameTest(template = "platform", batch = "roots_at_the_edge")
    public static void rootsStopWhereTheLoadedWorldDoes(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -71_500, -71_100);
        chunk.hold(HeldChunks.ALONE);
        helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the rig: a chunk that is there, and none to the east of it");
        BlockPos foot = chunk.of(10, 120, 8);
        for (int up = 0; up < 5; up++) {
            helper.setBlock(foot.above(up), Blocks.MANGROVE_LOG);
        }
        helper.setBlock(foot.above(5), Blocks.MANGROVE_LEAVES);
        for (int east = 0; east <= 5; east++) {
            helper.getLevel().setBlock(chunk.at(10 + east, 119, 8), Blocks.MANGROVE_ROOTS.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        TreeFeller.Tree tree = TreeFeller.treeAt(helper.getLevel(), chunk.at(10, 120, 8), 1024);
        helper.assertTrue(tree != null, "the rig: a tree on roots");
        List<BlockPos> roots = TreeFeller.rootsOf(helper.getLevel(), tree, 1024);
        chunk.letGo();
        helper.assertValueEqual(roots.stream().map(root -> root.getX() & 15).sorted().toList(), List.of(10, 11, 12, 13, 14), "the columns whose roots fall with the tree, of 10 to 15");
        helper.succeed();
    }

    /** A tree with one branch that reaches the edge of what is loaded is not cut, wherever the branch is in it: half of it may be behind. */
    @GameTest(template = "platform", batch = "branch_at_the_edge")
    public static void aTreeWithABranchAtTheEdgeOfTheLoadedWorldIsNotWhole(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -71_500, -71_400);
        chunk.hold(HeldChunks.ALONE);
        helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the rig: a chunk that is there, and none to the east of it");
        BlockPos foot = chunk.of(13, 120, 8);
        smallTree(helper, foot.above(4), Blocks.OAK_LOG, Blocks.OAK_LEAVES);
        plant(helper, foot, Blocks.DIRT, Blocks.OAK_LOG.defaultBlockState());
        for (int up = 1; up <= 4; up++) {
            helper.setBlock(foot.above(up), Blocks.OAK_LOG);
        }
        TreeFeller.Tree whole = TreeFeller.treeAt(helper.getLevel(), chunk.at(13, 120, 8), 1024);
        for (int east = 14; east <= 15; east++) {
            helper.getLevel().setBlock(chunk.at(east, 122, 8), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        TreeFeller.Tree reaching = TreeFeller.treeAt(helper.getLevel(), chunk.at(13, 120, 8), 1024);
        chunk.letGo();
        helper.assertTrue(whole.isGrown() && whole.logs().size() == 7, "the rig: a grown tree of 7 logs without the branch, and it is " + whole);
        helper.assertValueEqual(reaching.logs().size(), 9, "the rig: the logs with the branch");
        helper.assertTrue(!reaching.isGrown(), "a tree with a branch at the edge of what is loaded is a whole one");
        helper.succeed();
    }

    /** Where the roots of two trees touch, the one in this tree's sapling place can be the other tree's. It goes, or nothing is ever planted there. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aNeighboursRootInTheSaplingsPlaceMakesRoom(GameTestHelper helper) {
        BlockPos planted = MACHINE.offset(2, 0, -2);
        BlockPos neighbour = planted.east(2).above();
        helper.startSequence()
                .thenExecute(() -> {
                    plant(helper, planted, Blocks.DIRT, Blocks.MANGROVE_PROPAGULE.defaultBlockState());
                    stand(helper, MACHINE).setArea(new WorkArea(5, 5, 5, 0, 2, 0));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(remembered(helper), List.of(helper.absolutePos(planted)), "the rig: the saplings it saw");
                    var slots = harvester(helper, MACHINE).outputHandler();
                    slots.insertItem(0, new ItemStack(Items.MANGROVE_LOG, 32), false);
                    slots.insertItem(1, new ItemStack(Items.STICK, 32), false);
                    slots.insertItem(2, new ItemStack(Items.MANGROVE_ROOTS, 63), false);
                    for (int slot = 3; slot < slots.getSlots(); slot++) {
                        slots.insertItem(slot, new ItemStack(Items.COBBLESTONE, 64), false);
                    }
                    BlockPos.betweenClosed(planted, planted.east(2)).forEach(at -> helper.setBlock(at, Blocks.MANGROVE_ROOTS));
                    helper.setBlock(neighbour, Blocks.OAK_LOG);
                    helper.setBlock(planted.above(), Blocks.MANGROVE_ROOTS);
                    helper.setBlock(planted.above(2), Blocks.MANGROVE_ROOTS);
                    helper.setBlock(planted.above(3), Blocks.MANGROVE_LOG);
                    helper.setBlock(planted.above(4), Blocks.MANGROVE_LOG);
                    BlockState leaf = Blocks.MANGROVE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                    for (Direction side : Direction.values()) {
                        if (side != Direction.DOWN) {
                            helper.setBlock(planted.above(4).relative(side), leaf);
                        }
                    }
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, Items.MANGROVE_ROOTS), 64, "roots it has: its tree's own, and no room for the neighbour's");
                    WorldMachineRigs.assertHalt(helper, harvester(helper, MACHINE), Halt.NO_ROOM, "with a neighbour's root in the sapling's place and no room for it");
                    harvester(helper, MACHINE).outputHandler().extractItem(3, 64, false);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, Items.MANGROVE_ROOTS), 65, "roots it has: the one in the sapling's place as well");
                    helper.assertBlockPresent(Blocks.MANGROVE_PROPAGULE, planted);
                    helper.assertBlockPresent(Blocks.MANGROVE_ROOTS, planted.east());
                    helper.assertBlockPresent(Blocks.OAK_LOG, neighbour);
                })
                .thenSucceed();
    }

    /**
     * A chest of another mod takes the Harvester down as it hands over: what came after went into the slots of a machine that
     * was gone. In a batch of its own, since every leaf of a dark oak drops a sapling meanwhile: the logs go first.
     */
    @GameTest(template = FIELD, timeoutTicks = 200, batch = TAKEN_DOWN)
    public static void whatAMachineHandsOverAsItGoesIsNotLost(GameTestHelper helper) {
        BlockPos foot = new BlockPos(10, 2, 9);
        HarvesterBlockEntity[] gone = new HarvesterBlockEntity[1];
        helper.startSequence()
                .thenExecute(() -> {
                    ServerLevel level = helper.getLevel();
                    List.of(foot, foot.east(), foot.south(), foot.south().east())
                            .forEach(at -> plant(helper, at, Blocks.DIRT, Blocks.DARK_OAK_SAPLING.defaultBlockState()));
                    helper.assertTrue(TreeGrower.DARK_OAK.growTree(level, level.getChunkSource().getGenerator(), helper.absolutePos(foot),
                            Blocks.DARK_OAK_SAPLING.defaultBlockState(), RandomSource.create(3)), "the rig: the tree grows");
                    lootOf(Blocks.DARK_OAK_LEAVES, Blocks.DARK_OAK_SAPLING.getLootTable());
                    stand(helper, BESIDE_THE_TREE);
                    gone[0] = harvester(helper, BESIDE_THE_TREE);
                    for (Direction side : Direction.values()) {
                        gone[0].sideConfig().set(TransferKind.ITEM, RelativeSide.values()[side.ordinal()], IoMode.OUTPUT);
                        ForeignInventories.install(helper, BESIDE_THE_TREE.relative(side), new ItemStackHandler(1) {
                            @Override
                            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                                if (!simulate && !gone[0].isRemoved()) {
                                    helper.setBlock(BESIDE_THE_TREE, Blocks.AIR);
                                }
                                return stack;
                            }
                        });
                    }
                    gone[0].sideConfig().setAuto(TransferKind.ITEM, true, true);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(gone[0].isRemoved(), "the rig: the chest beside it takes it down");
                    IItemHandler slots = MachineFrameworkTests.slotsOf(gone[0], "autoOutputHandler");
                    for (int slot = 0; slot < slots.getSlots(); slot++) {
                        helper.assertTrue(slots.getStackInSlot(slot).isEmpty(), "a Harvester that is gone holds " + slots.getStackInSlot(slot));
                    }
                    helper.assertTrue(GearRigs.lying(helper, Items.DARK_OAK_SAPLING) > 0 && GearRigs.lying(helper, Items.DARK_OAK_LOG) > 0,
                            "the rig: saplings and logs lie there");
                    GearRigs.sweep(helper);
                })
                .thenSucceed();
    }

    /** However that test ends: a dark oak with a sapling in every leaf would be every later test's. */
    @AfterBatch(batch = TAKEN_DOWN)
    public static void aTreeDropsItsOwnAgain(ServerLevel level) {
        lootOf(Blocks.DARK_OAK_LEAVES, OF_LEAVES);
    }
}
