package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlockEntity;
import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.generator.HeatPockets;
import dev.symo.actualgenerators.generator.PhotovoreBlockEntity;
import dev.symo.actualgenerators.generator.SpawnerSiphonBlockEntity;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.generator.TeslaShape;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.GeothermalTapMenu;
import dev.symo.actualgenerators.menu.TeslaArrayMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModTags;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * What the machines in the world and the generators take is paid for once, and what they give was there: no sapling, no bucket
 * and no FE out of a thing that is still where it was, and nothing of a player's used up for nothing. From the hunt of
 * 2026-12-30.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class NothingForNothingTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final String TOWER = "tower";
    private static final String EMPTY = "empty";
    private static final BlockPos MACHINE = new BlockPos(4, 2, 4);
    /** Set where it is, and no neighbour is told. */
    private static final int UNHEARD = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private NothingForNothingTests() {
    }

    // ------------------------------------------------------------------ the Harvester's saplings

    /**
     * What it saw at a place, what is planted there instead while a signal holds it, and what it sows once the tree is down.
     *
     * @param reloaded the chunk unloads and loads while it is held
     * @param aloud    the grower clears the sapling's place with a word to the neighbours before the log stands there
     */
    private record Swap(String name, Block seen, Block grown, Block log, Block leaves, Block sown, boolean reloaded, boolean aloud) {
    }

    /**
     * The Harvester sows what the tree grew from, for nothing: so what it remembers of a place has to be true. A dear sapling it
     * had looked at was dug up and a cheap one set there while a signal held the machine, and it gave a dear one for every cheap
     * tree. The kinds whose leaves name another sapling, or none, are the reason that it remembers at all, and stay what they are.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void itSowsWhatTheTreeGrewFromAndNoDearerOne(GameTestHelper helper) {
        List<Swap> swaps = List.of(
                new Swap("an oak in a cherry's place", Blocks.CHERRY_SAPLING, Blocks.OAK_SAPLING, Blocks.OAK_LOG, Blocks.OAK_LEAVES,
                        Blocks.OAK_SAPLING, false, false),
                new Swap("a mangrove in a cherry's place", Blocks.CHERRY_SAPLING, Blocks.MANGROVE_PROPAGULE, Blocks.MANGROVE_LOG, Blocks.MANGROVE_LEAVES,
                        Blocks.MANGROVE_PROPAGULE, false, false),
                new Swap("a mangrove in a cherry's place, over a load", Blocks.CHERRY_SAPLING, Blocks.MANGROVE_PROPAGULE, Blocks.MANGROVE_LOG,
                        Blocks.MANGROVE_LEAVES, Blocks.MANGROVE_PROPAGULE, true, false),
                new Swap("a flowering azalea", Blocks.FLOWERING_AZALEA, Blocks.FLOWERING_AZALEA, Blocks.OAK_LOG, Blocks.AZALEA_LEAVES,
                        Blocks.FLOWERING_AZALEA, false, false),
                new Swap("a flowering azalea that a mod grows aloud", Blocks.FLOWERING_AZALEA, Blocks.FLOWERING_AZALEA, Blocks.OAK_LOG,
                        Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA, false, true));
        List<BlockPos> machines = List.of(new BlockPos(4, 2, 4), new BlockPos(12, 2, 4), new BlockPos(19, 2, 4),
                new BlockPos(4, 2, 14), new BlockPos(12, 2, 14));
        ServerLevel level = helper.getLevel();
        GameTestSequence sequence = helper.startSequence();
        sequence.thenExecute(() -> each(swaps, machines, (swap, at) -> {
            helper.setBlock(footOf(at).below(), Blocks.DIRT);
            helper.setBlock(footOf(at), swap.seen());
            WorldMachineRigs.stand(helper, at, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class);
        })).thenIdle(30).thenExecute(() -> each(swaps, machines, (swap, at) -> {
            helper.assertTrue(remembers(helper, at, swap.seen()), "the rig: it has seen the sapling for " + swap.name());
            harvester(helper, at).setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        })).thenIdle(3).thenExecute(() -> each(swaps, machines, (swap, at) -> {
            if (swap.reloaded()) {
                Saves.reload(helper, at);
            }
        })).thenIdle(3).thenExecute(() -> each(swaps, machines, (swap, at) -> {
            if (swap.seen() != swap.grown()) {
                helper.setBlock(footOf(at), Blocks.AIR);
            }
        })).thenIdle(3).thenExecute(() -> each(swaps, machines, (swap, at) -> {
            if (swap.seen() != swap.grown()) {
                helper.setBlock(footOf(at), swap.grown());
            }
        })).thenIdle(3).thenExecute(() -> each(swaps, machines, (swap, at) -> {
            // The game's own growth clears the place without a word.
            level.setBlock(helper.absolutePos(footOf(at)), Blocks.AIR.defaultBlockState(), swap.aloud() ? Block.UPDATE_ALL : Block.UPDATE_INVISIBLE);
            HarvesterTests.smallTree(helper, footOf(at), swap.log(), swap.leaves());
        })).thenIdle(3).thenExecute(() -> each(swaps, machines, (swap, at) -> {
            harvester(helper, at).setRedstoneMode(RedstoneMode.ALWAYS);
            WorldMachineRigs.power(harvester(helper, at));
        })).thenIdle(80).thenExecute(() -> {
            List<String> wrong = new ArrayList<>();
            each(swaps, machines, (swap, at) -> {
                helper.assertTrue(helper.getBlockState(footOf(at).above()).isAir(), "the rig: it cuts the tree of " + swap.name() + ", and says "
                        + harvester(helper, at).halt());
                Block there = helper.getBlockState(footOf(at)).getBlock();
                if (there != swap.sown()) {
                    wrong.add(swap.name() + ": " + there);
                }
            });
            helper.assertTrue(wrong.isEmpty(), "what the Harvester sowed where another tree stood: " + wrong);
        }).thenSucceed();
    }

    /**
     * A sapling dug up is forgotten: a log set in its place against the trunk beside it fell with that tree, and one more of the
     * sapling stood there for it.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aSaplingDugUpIsNotSownUnderTheTreeBesideIt(GameTestHelper helper) {
        BlockPos foot = footOf(MACHINE);
        BlockPos beside = foot.south();
        helper.startSequence()
                .thenExecute(() -> {
                    for (BlockPos at : List.of(foot, beside)) {
                        helper.setBlock(at.below(), Blocks.DIRT);
                    }
                    helper.setBlock(foot, Blocks.OAK_SAPLING);
                    helper.setBlock(beside, Blocks.CHERRY_SAPLING);
                    WorldMachineRigs.stand(helper, MACHINE, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class);
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(remembers(helper, MACHINE, Blocks.CHERRY_SAPLING), "the rig: it has seen the cherry");
                    helper.setBlock(beside, Blocks.AIR);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.setBlock(beside, Blocks.OAK_LOG);
                    HarvesterTests.smallTree(helper, foot, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
                    WorldMachineRigs.power(harvester(helper, MACHINE));
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.OAK_SAPLING, foot);
                    helper.assertTrue(!helper.getBlockState(beside).is(Blocks.OAK_LOG), "the rig: the log beside the trunk fell with it");
                    helper.assertTrue(!helper.getBlockState(beside).is(Blocks.CHERRY_SAPLING), "a cherry sapling stands where one was dug up before");
                })
                .thenSucceed();
    }

    /** A melon's stem lets go of its fruit with a block update: a chest set there by something that tells no neighbour was dug out. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aStemThatPointsAtAChestHoldsNoMelon(GameTestHelper helper) {
        BlockPos stem = MACHINE.offset(-2, 0, 1);
        BlockPos chest = stem.east();
        BlockPos ripe = MACHINE.offset(-2, 0, -1);
        helper.startSequence()
                .thenExecute(() -> {
                    ServerLevel level = helper.getLevel();
                    for (BlockPos at : List.of(stem, ripe)) {
                        helper.setBlock(at.below(), Blocks.FARMLAND);
                    }
                    BlockState bent = Blocks.ATTACHED_MELON_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.EAST);
                    level.setBlock(helper.absolutePos(chest), Blocks.CHEST.defaultBlockState(), UNHEARD);
                    level.setBlock(helper.absolutePos(stem), bent, UNHEARD);
                    helper.setBlock(ripe.east(), Blocks.MELON);
                    level.setBlock(helper.absolutePos(ripe), bent, UNHEARD);
                    EnergyBalanceTests.at(helper, chest, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 5));
                    WorldMachineRigs.stand(helper, MACHINE, ModBlocks.HARVESTER.get(), HarvesterBlockEntity.class);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.AIR, ripe.east());
                    helper.assertTrue(helper.getBlockState(chest).is(Blocks.CHEST), "the Harvester took a chest for a melon: there is "
                            + helper.getBlockState(chest));
                    helper.assertValueEqual(EnergyBalanceTests.at(helper, chest, ChestBlockEntity.class).getItem(0).getCount(), 5, "diamonds in the chest");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the Pump

    /**
     * An endless pool gives without end, and only of its own fluid: a bucket of a dear one, poured where the Pump had begun to
     * count its pool of lava, came up a batch at a time until the pool was counted again. It goes on with the lava beside it.
     */
    @GameTest(template = FIELD, timeoutTicks = 900, batch = "a small pool is endless")
    public static void aDearBucketInAnEndlessPoolStaysOne(GameTestHelper helper) {
        int shipped = ServerConfig.PUMP_ENDLESS_SOURCES.get();
        BlockPos at = new BlockPos(12, 4, 12);
        List<BlockPos> pool = new ArrayList<>();
        BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, -2, 2)).forEach(pos -> pool.add(pos.immutable()));
        BlockPos corner = at.offset(-2, -2, -2);
        int[] lava = new int[1];
        int[] dear = new int[1];
        int[] before = new int[1];
        Runnable emptied = () -> {
            PumpBlockEntity pump = EnergyBalanceTests.at(helper, at, PumpBlockEntity.class);
            WorldMachineRigs.power(pump);
            FluidStack got = pump.tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
            (got.is(Fluids.LAVA) ? lava : dear)[0] += got.getAmount();
        };
        helper.startSequence()
                .thenExecute(() -> {
                    ServerConfig.PUMP_ENDLESS_SOURCES.set(20);
                    ServerConfig.invalidate();
                    WorldMachineRigs.pool(helper, at, pool, Blocks.LAVA);
                    PumpBlockEntity pump = WorldMachineRigs.stand(helper, at, ModBlocks.PUMP.get(), PumpBlockEntity.class);
                    WorldMachineRigs.setMode(pump, "pump");
                    pump.setArea(new WorkArea(5, 1, 5, 0, -2, 0));
                })
                .thenExecuteFor(150, emptied)
                .thenExecute(() -> {
                    before[0] = lava[0];
                    helper.setBlock(corner, ModBlocks.LIQUID_EXPERIENCE.get());
                })
                .thenExecuteFor(200, emptied)
                .thenExecute(() -> {
                    ServerConfig.PUMP_ENDLESS_SOURCES.set(shipped);
                    ServerConfig.invalidate();
                    boolean stillThere = helper.getBlockState(corner).getFluidState().isSource();
                    pool.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    helper.assertTrue(before[0] > 0, "the rig: it pumps lava out of twenty-five sources");
                    helper.assertTrue(stillThere, "the rig: the dear bucket lies where it was poured");
                    helper.assertValueEqual(dear[0], 0, "mB of Liquid Experience out of one bucket of it that still lies in a pool of lava");
                    helper.assertTrue(lava[0] > before[0], "with a dear bucket in its pool it pumps no lava any more");
                })
                .thenSucceed();
    }

    /**
     * A large pool has no end if it is of water or lava, or of what a pack adds to the tag. Of any other fluid it stays as it is,
     * however large, and the window names no size that would do.
     */
    @GameTest(template = FIELD, timeoutTicks = 900, batch = "a small pool is endless too")
    public static void onlyALargePoolOfWaterOrLavaHasNoEnd(GameTestHelper helper) {
        int shipped = ServerConfig.PUMP_ENDLESS_SOURCES.get();
        BlockPos at = new BlockPos(12, 4, 12);
        List<BlockPos> pool = new ArrayList<>();
        BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, -2, 2)).forEach(pos -> pool.add(pos.immutable()));
        int[] dear = new int[1];
        int[] lava = new int[1];
        int[] wanted = new int[2];
        Halt[] says = new Halt[1];
        Function<int[], Runnable> emptiedInto = sum -> () -> {
            PumpBlockEntity pump = EnergyBalanceTests.at(helper, at, PumpBlockEntity.class);
            WorldMachineRigs.power(pump);
            sum[0] += pump.tank().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE).getAmount();
        };
        helper.startSequence()
                .thenExecute(() -> {
                    ServerConfig.PUMP_ENDLESS_SOURCES.set(20);
                    ServerConfig.invalidate();
                    WorldMachineRigs.pool(helper, at, pool, ModBlocks.LIQUID_EXPERIENCE.get());
                    PumpBlockEntity pump = WorldMachineRigs.stand(helper, at, ModBlocks.PUMP.get(), PumpBlockEntity.class);
                    WorldMachineRigs.setMode(pump, "pump");
                    pump.setArea(new WorkArea(5, 1, 5, 0, -2, 0));
                })
                .thenExecuteFor(150, emptiedInto.apply(dear))
                .thenExecute(() -> {
                    PumpBlockEntity pump = EnergyBalanceTests.at(helper, at, PumpBlockEntity.class);
                    says[0] = pump.halt();
                    wanted[0] = pump.sourcesWanted() + pump.haltNumber();
                    pool.forEach(pos -> helper.setBlock(pos, Blocks.LAVA));
                    WorldMachineRigs.setMode(pump, "drain");
                    WorldMachineRigs.setMode(pump, "pump");
                })
                .thenExecuteFor(150, emptiedInto.apply(lava))
                .thenExecute(() -> {
                    ServerConfig.PUMP_ENDLESS_SOURCES.set(shipped);
                    ServerConfig.invalidate();
                    pool.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    helper.assertValueEqual(dear[0], 0, "mB out of a pool of 25 sources of Liquid Experience, with 20 enough for lava");
                    helper.assertValueEqual(says[0], Halt.NOT_ENDLESS, "what it says over that pool");
                    helper.assertValueEqual(wanted[0], 0, "the sources it names for a fluid no pool of which is endless");
                    helper.assertTrue(lava[0] > 0, "out of the same pool full of lava it pumps nothing");
                })
                .thenSucceed();
    }

    /** A bubble column is water that soul sand stirs: drained, its shaft is filled like the holes beside it. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void theShaftOfABubbleColumnIsFilledAsItIsDrained(GameTestHelper helper) {
        List<BlockPos> row = List.of(MACHINE.north().west(), MACHINE.north(), MACHINE.north().east());
        helper.startSequence()
                .thenExecute(() -> {
                    WorldMachineRigs.pool(helper, MACHINE, row, Blocks.WATER);
                    helper.setBlock(row.get(1).below(), Blocks.SOUL_SAND);
                    helper.setBlock(row.get(1), Blocks.BUBBLE_COLUMN);
                    PumpBlockEntity pump = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.PUMP.get(), PumpBlockEntity.class);
                    WorldMachineRigs.setMode(pump, "drain");
                    pump.setArea(WorldMachineRigs.sheet(0));
                    pump.fillHandler().insertItem(0, new ItemStack(Items.COBBLESTONE, 3), false);
                    helper.assertBlockPresent(Blocks.BUBBLE_COLUMN, row.get(1));
                })
                .thenIdle(120)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.COBBLESTONE, row.get(0));
                    helper.assertBlockPresent(Blocks.COBBLESTONE, row.get(2));
                    helper.assertTrue(helper.getBlockState(row.get(1)).is(Blocks.COBBLESTONE), "where a bubble column was drained there is "
                            + helper.getBlockState(row.get(1)) + ", with cobblestone in the slot");
                    helper.assertValueEqual(EnergyBalanceTests.at(helper, MACHINE, PumpBlockEntity.class).tank().getFluidAmount(), 3_000, "mB drained");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the Block Shifter

    /**
     * Swap changes one block for another. The lower half of a door in its area went and took the upper one with it, which nobody
     * had asked for and which left a hole of one block over the new one. Whichever half lies in the area, a door, a tall flower and
     * a bed stay whole.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void swapLeavesWhatIsTwoBlocksWhole(GameTestHelper helper) {
        BlockPos control = MACHINE.offset(0, 0, -2);
        BlockPos doorAbove = MACHINE.offset(2, 0, 0);
        BlockPos doorBelow = MACHINE.offset(-2, -1, 0);
        BlockPos flower = MACHINE.offset(2, 0, 2);
        BlockPos bed = MACHINE.offset(-2, 0, 2);
        BlockState door = Blocks.OAK_DOOR.defaultBlockState();
        BlockState foot = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
        Map<BlockPos, BlockState> whole = new HashMap<>();
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(control, Blocks.STONE);
                    for (BlockPos lower : List.of(doorAbove, doorBelow)) {
                        helper.setBlock(lower.below(), Blocks.STONE);
                        helper.setBlock(lower, door);
                        helper.setBlock(lower.above(), door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                    }
                    helper.setBlock(flower.below(), Blocks.DIRT);
                    DoublePlantBlock.placeAt(helper.getLevel(), Blocks.SUNFLOWER.defaultBlockState(), helper.absolutePos(flower), Block.UPDATE_ALL);
                    helper.getLevel().setBlock(helper.absolutePos(bed), foot, UNHEARD);
                    helper.getLevel().setBlock(helper.absolutePos(bed.east()), foot.setValue(BedBlock.PART, BedPart.HEAD), UNHEARD);
                    for (BlockPos pos : List.of(doorAbove, doorAbove.above(), doorBelow, doorBelow.above(), flower, flower.above(), bed, bed.east())) {
                        whole.put(pos, helper.getBlockState(pos));
                        helper.assertTrue(!helper.getBlockState(pos).isAir(), "the rig: nothing stands at " + pos);
                    }
                    BlockShifterBlockEntity shifter = WorldMachineRigs.stand(helper, MACHINE, ModBlocks.BLOCK_SHIFTER.get(), BlockShifterBlockEntity.class);
                    shifter.applyLearned(List.of("mode=swap", "kind=minecraft:stone", "kind=minecraft:oak_door", "kind=minecraft:sunflower",
                            "kind=minecraft:red_bed", "kind=minecraft:oak_planks"));
                    shifter.setArea(WorldMachineRigs.sheet(0));
                    shifter.inputHandler().insertItem(0, new ItemStack(Items.OAK_PLANKS, 16), false);
                })
                .thenIdle(150)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.OAK_PLANKS, control);
                    List<String> changed = new ArrayList<>();
                    whole.forEach((pos, state) -> {
                        if (!helper.getBlockState(pos).equals(state)) {
                            changed.add(state.getBlock() + " is " + helper.getBlockState(pos).getBlock());
                        }
                    });
                    helper.assertTrue(changed.isEmpty(), "what Swap did to the halves of what is two blocks: " + changed);
                    WorldMachineRigs.assertNothingLies(helper, MACHINE, 6, "a swap beside doors, a sunflower and a bed");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the generators

    /** Seeds, berries, redstone and string are items to a player, though the game lays a block for them, and food is food: none is fuel. */
    @GameTest(template = PLATFORM)
    public static void whatIsEatenOrSownIsNoFuel(GameTestHelper helper) {
        List<Item> burnt = new ArrayList<>();
        int walked = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (item instanceof ItemNameBlockItem || stack.has(DataComponents.FOOD)) {
                walked++;
                if (AnnihilationFurnaceBlockEntity.energyFor(stack) > 0) {
                    burnt.add(item);
                }
            }
        }
        helper.assertTrue(walked > 40, "the rig: food and what is sown were walked, not " + walked);
        helper.assertTrue(burnt.isEmpty(), "the Annihilation Furnace burns what is eaten or sown: " + burnt);
        // And no less than before of what is a block to a player as well.
        for (Item item : List.of(Items.COBBLESTONE, Items.TORCH, Items.OAK_SAPLING, Items.HAY_BLOCK, Items.REDSTONE_BLOCK, Items.LADDER)) {
            helper.assertTrue(AnnihilationFurnaceBlockEntity.energyFor(new ItemStack(item)) > 0, item + " is a block and burns");
        }
        helper.succeed();
    }

    /**
     * Two siphons share a spawner. One that a signal holds takes no share, and let go again it takes it at once: the other one had
     * the whole spawner until its next look, so a short pulse every two seconds paid nearly two spawners for one.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 500)
    public static void aSiphonHeldAndLetGoLeavesOneSpawnersWorth(GameTestHelper helper) {
        BlockPos spawner = new BlockPos(2, 1, 2);
        BlockPos stays = spawner.west();
        BlockPos pulsed = spawner.east();
        BlockPos signal = pulsed.above();
        int all = 400;
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(spawner, Blocks.SPAWNER);
                    for (BlockPos at : List.of(stays, pulsed)) {
                        helper.setBlock(at, ModBlocks.SPAWNER_SIPHON.get());
                    }
                    siphon(helper, pulsed).setRedstoneMode(RedstoneMode.WITHOUT_SIGNAL);
                })
                .thenWaitUntil(() -> assertRates(helper, stays, pulsed, all / 2, all / 2, "with both at work"))
                .thenExecute(() -> helper.setBlock(signal, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> helper.assertValueEqual(siphon(helper, stays).ratedEnergyPerTick(), all,
                        "FE/t of a siphon while a signal holds the other one on its spawner"))
                .thenExecute(() -> helper.setBlock(signal, Blocks.AIR))
                .thenIdle(3)
                .thenExecute(() -> assertRates(helper, stays, pulsed, all / 2, all / 2, "three ticks after a signal let one go"))
                .thenSucceed();
    }

    private static void assertRates(GameTestHelper helper, BlockPos one, BlockPos other, int first, int second, String when) {
        int a = siphon(helper, one).ratedEnergyPerTick();
        int b = siphon(helper, other).ratedEnergyPerTick();
        helper.assertTrue(a == first && b == second, "two siphons on one spawner make " + a + " and " + b + " FE/t " + when
                + ", not " + first + " and " + second);
    }

    /**
     * A spawner worth less than its siphons are many: each made nothing and said that there is no spawner. And one the config pays
     * nothing for was held shut for nothing.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 300, batch = "a spawner worth little")
    public static void aSpawnerWorthLittleIsNoSpawnerForNothing(GameTestHelper helper) {
        int shipped = ServerConfig.SPAWNER_SIPHON_FE_PER_SPAWN.get();
        BlockPos spawner = new BlockPos(2, 2, 2);
        int[] least = {Integer.MAX_VALUE};
        List<Halt> says = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    ServerConfig.SPAWNER_SIPHON_FE_PER_SPAWN.set(300);
                    ServerConfig.invalidate();
                    helper.setBlock(spawner, Blocks.SPAWNER);
                    for (Direction side : Direction.values()) {
                        helper.setBlock(spawner.relative(side), ModBlocks.SPAWNER_SIPHON.get());
                    }
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    for (Direction side : Direction.values()) {
                        least[0] = Math.min(least[0], siphon(helper, spawner.relative(side)).ratedEnergyPerTick());
                        says.add(siphon(helper, spawner.relative(side)).halt());
                        helper.setBlock(spawner.relative(side), Blocks.AIR);
                    }
                    ServerConfig.SPAWNER_SIPHON_FE_PER_SPAWN.set(0);
                    ServerConfig.invalidate();
                    helper.setBlock(spawner, Blocks.AIR);
                    helper.setBlock(spawner, Blocks.SPAWNER);
                    helper.setBlock(spawner.west(), ModBlocks.SPAWNER_SIPHON.get());
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    ServerConfig.SPAWNER_SIPHON_FE_PER_SPAWN.set(shipped);
                    ServerConfig.invalidate();
                    helper.assertTrue(least[0] >= 1 && !says.contains(Halt.NO_SPAWNER), "six siphons on a spawner worth 3 FE/t: one makes "
                            + least[0] + ", and they say " + says);
                    CompoundTag tag = EnergyBalanceTests.at(helper, spawner, SpawnerBlockEntity.class).getSpawner().save(new CompoundTag());
                    int held = siphon(helper, spawner.west()).suppressedDelay();
                    helper.assertTrue(tag.getShort("Delay") < held, "a spawner is held shut for " + tag.getShort("Delay") + " ticks by a siphon that gets nothing for it");
                })
                .thenSucceed();
    }

    /** Where the config pays nothing for it, a player's lights and enchantments are not used up. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "generators worth nothing")
    public static void aGeneratorThatPaysNothingUsesNothingUp(GameTestHelper helper) {
        int light = ServerConfig.PHOTOVORE_FE_PER_LIGHT_LEVEL.get();
        int graze = ServerConfig.PHOTOVORE_GRAZE_TICKS.get();
        int level = ServerConfig.COMBUSTOR_FE_PER_ENCHANTMENT_LEVEL.get();
        int burn = ServerConfig.COMBUSTOR_TICKS_PER_ITEM.get();
        BlockPos photovore = new BlockPos(2, 2, 2);
        BlockPos combustor = new BlockPos(6, 2, 6);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(helper.getLevel().registryAccess().holderOrThrow(Enchantments.SHARPNESS), 5);
        helper.startSequence()
                .thenExecute(() -> {
                    ServerConfig.PHOTOVORE_FE_PER_LIGHT_LEVEL.set(0);
                    ServerConfig.PHOTOVORE_GRAZE_TICKS.set(20);
                    ServerConfig.COMBUSTOR_FE_PER_ENCHANTMENT_LEVEL.set(0);
                    ServerConfig.COMBUSTOR_TICKS_PER_ITEM.set(20);
                    ServerConfig.invalidate();
                    helper.setBlock(photovore, ModBlocks.PHOTOVORE.get());
                    helper.setBlock(photovore.above(), Blocks.GLOWSTONE);
                    helper.setBlock(combustor, ModBlocks.ENCHANTMENT_COMBUSTOR.get());
                    EnergyBalanceTests.at(helper, combustor, EnchantmentCombustorBlockEntity.class).inputHandler().insertItem(0, sword.copy(), false);
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    ServerConfig.PHOTOVORE_FE_PER_LIGHT_LEVEL.set(light);
                    ServerConfig.PHOTOVORE_GRAZE_TICKS.set(graze);
                    ServerConfig.COMBUSTOR_FE_PER_ENCHANTMENT_LEVEL.set(level);
                    ServerConfig.COMBUSTOR_TICKS_PER_ITEM.set(burn);
                    ServerConfig.invalidate();
                    List<String> gone = new ArrayList<>();
                    if (!helper.getBlockState(photovore.above()).is(Blocks.GLOWSTONE)) {
                        gone.add("a glowstone by the Photovore");
                    }
                    if (!ItemStack.matches(EnergyBalanceTests.at(helper, combustor, EnchantmentCombustorBlockEntity.class).inputHandler().getStackInSlot(0), sword)) {
                        gone.add("the enchantments of a sword by the Enchantment Combustor");
                    }
                    helper.assertTrue(gone.isEmpty(), "used up for 0 FE: " + gone);
                })
                .thenSucceed();
    }

    /**
     * A pack that counts lava as a light: what breaks a fluid leaves it where it is, so one source paid for ever. It is no food, and
     * the window does not blame a claim for it.
     */
    @GameTest(template = TOWER, timeoutTicks = 400, batch = "lava is a light")
    public static void aFluidThatGlowsIsNoMeal(GameTestHelper helper) {
        BlockPos at = PhotovoreTests.PHOTOVORE;
        Map<TagKey<Block>, List<Holder<Block>>> tags = new HashMap<>();
        BuiltInRegistries.BLOCK.getTags().forEach(pair -> tags.put(pair.getFirst(), pair.getSecond().stream().toList()));
        Map<TagKey<Block>, List<Holder<Block>>> withLava = new HashMap<>(tags);
        withLava.put(ModTags.Blocks.PHOTOVORE_FOOD, List.of(Blocks.LAVA.builtInRegistryHolder()));
        int graze = ServerConfig.PHOTOVORE_GRAZE_TICKS.get();
        helper.startSequence()
                .thenExecute(() -> {
                    ServerConfig.PHOTOVORE_GRAZE_TICKS.set(20);
                    ServerConfig.invalidate();
                    BuiltInRegistries.BLOCK.bindTags(withLava);
                    WorldMachineRigs.pool(helper, at, List.of(at.above()), Blocks.LAVA);
                    helper.setBlock(at, ModBlocks.PHOTOVORE.get());
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    boolean glows = Blocks.LAVA.defaultBlockState().is(ModTags.Blocks.PHOTOVORE_FOOD);
                    boolean stillThere = helper.getBlockState(at.above()).getFluidState().isSource();
                    BuiltInRegistries.BLOCK.bindTags(tags);
                    ServerConfig.PHOTOVORE_GRAZE_TICKS.set(graze);
                    ServerConfig.invalidate();
                    helper.setBlock(at.above(), Blocks.AIR);
                    PhotovoreBlockEntity photovore = EnergyBalanceTests.at(helper, at, PhotovoreBlockEntity.class);
                    helper.assertTrue(glows && stillThere, "the rig: a source of lava that a pack calls food");
                    helper.assertValueEqual(photovore.energyStorage().stored(), 0L, "FE out of a source of lava that still stands");
                    WorldMachineRigs.assertHalt(helper, photovore, Halt.NO_LIGHT, "beside a source of lava");
                })
                .thenSucceed();
    }

    /**
     * With a wide radius the light lies in the last row of what is loaded: broken, it told its neighbours, and the server read the
     * chunk behind them, or made it, on the spot.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200, batch = "a Photovore that sees far")
    public static void aLightAtTheEdgeOfWhatIsLoadedStays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int radius = ServerConfig.PHOTOVORE_RADIUS.get();
        HeldChunks chunk = new HeldChunks(helper, -71_300, -71_000);
        BlockPos machine = chunk.at(15, 100, 8);
        BlockPos inside = chunk.at(20, 100, 8);
        BlockPos edge = chunk.at(31, 100, 8);
        ChunkPos behind = new ChunkPos(chunk.at(32, 100, 8));
        // It and the ring round it are there, and nothing behind those.
        chunk.hold(1);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "the chunk and the one next to it are there"))
                .thenExecute(() -> {
                    ServerConfig.PHOTOVORE_RADIUS.set(16);
                    ServerConfig.invalidate();
                    boolean emptyBefore = !LiveChunks.isThere(level, behind.x, behind.z);
                    level.setBlock(inside, Blocks.GLOWSTONE.defaultBlockState(), UNHEARD);
                    level.setBlock(edge, Blocks.GLOWSTONE.defaultBlockState(), UNHEARD);
                    level.setBlock(machine, ModBlocks.PHOTOVORE.get().defaultBlockState(), UNHEARD);
                    if (!(level.getBlockEntity(machine) instanceof PhotovoreBlockEntity photovore)) {
                        throw new GameTestAssertException("the rig: no Photovore far away");
                    }
                    for (int tick = 0; tick < 650; tick++) {
                        photovore.energyStorage().setEnergy(0);
                        photovore.serverTick(level, machine, photovore.getBlockState());
                    }
                    ServerConfig.PHOTOVORE_RADIUS.set(radius);
                    ServerConfig.invalidate();
                    boolean ate = level.getBlockState(inside).isAir();
                    boolean stays = level.getBlockState(edge).is(Blocks.GLOWSTONE);
                    boolean loaded = LiveChunks.isThere(level, behind.x, behind.z);
                    level.setBlock(machine, Blocks.AIR.defaultBlockState(), UNHEARD);
                    level.setBlock(edge, Blocks.AIR.defaultBlockState(), UNHEARD);
                    chunk.letGo();
                    helper.assertTrue(emptyBefore, "the rig: the chunk behind the next one is not there");
                    helper.assertTrue(ate, "the rig: it eats the light that lies inside");
                    helper.assertTrue(!loaded, "the Photovore loaded the chunk behind the light it ate");
                    helper.assertTrue(stays, "the light at the edge of what is loaded was eaten");
                })
                .thenSucceed();
    }

    /**
     * What a tap says of the pocket under it: a spent one is a pocket at nought and not "none", one as large as a number can be is
     * full, and a tap that redstone held since its chunk was loaded knows as much. Only where there is none it says so. In a batch
     * of its own, since a pocket is the whole chunk's.
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "what a tap says of its pocket")
    public static void aTapKnowsASpentPocketFromNone(GameTestHelper helper) {
        BlockPos corner = new BlockPos(1, 1, 1);
        BlockPos tap = MultiblockRigs.tapPos(corner, 5, 5);
        List<String> wrong = new ArrayList<>();
        GameTestSequence sequence = helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildTap(helper, corner, 5, 5, pos -> true))
                .thenExecuteAfter(5, () -> helper.assertTrue(tap(helper, tap).isFormed(), "the rig: the tap stands"));
        for (boolean held : new boolean[]{false, true}) {
            String who = held ? "a tap held since the load" : "a tap";
            for (long[] pocket : new long[][]{{0, 50_000_000L}, {Long.MAX_VALUE, Long.MAX_VALUE}, {30_000_000L, 40_000_000L}, {0, 0}}) {
                sequence.thenExecute(() -> {
                    ServerLevel level = helper.getLevel();
                    for (ChunkPos chunk : tap(helper, tap).tappedChunks()) {
                        HeatPockets.get(level).set(chunk, pocket[0] / tap(helper, tap).tappedChunks().size(),
                                pocket[1] / tap(helper, tap).tappedChunks().size(), level.getGameTime());
                    }
                    tap(helper, tap).energyStorage().setEnergy(0);
                    tap(helper, tap).setRedstoneMode(held ? RedstoneMode.WITH_SIGNAL : RedstoneMode.ALWAYS);
                    if (held) {
                        Saves.reload(helper, tap);
                    }
                }).thenIdle(30).thenExecute(() -> {
                    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    GeothermalTapMenu menu = new GeothermalTapMenu(1, player.getInventory(), tap(helper, tap));
                    // A spent one has grown back a trickle of some thousandths of a thousandth by now.
                    int full = pocket[1] == 0 ? 0 : (int) Math.round(1000.0 * pocket[0] / pocket[1]);
                    if (menu.hasPocket() != pocket[1] > 0 || Math.abs(menu.pocketPermille() - full) > 1) {
                        wrong.add(who + " over a pocket of " + pocket[0] + " of " + pocket[1] + " FE says "
                                + (menu.hasPocket() ? menu.pocketPermille() + " thousandths" : "that there is none"));
                    }
                    // And what the walker of every window compares: the machine means the same by it.
                    String differs = WindowSays.wrong(helper.getLevel(), helper.absolutePos(tap));
                    if (differs != null) {
                        wrong.add(who + " over a pocket of " + pocket[0] + " of " + pocket[1] + " FE: " + differs);
                    }
                });
            }
        }
        sequence.thenExecute(() -> {
            for (ChunkPos chunk : tap(helper, tap).tappedChunks()) {
                HeatPockets.get(helper.getLevel()).set(chunk, 50_000_000L, 50_000_000L, helper.getLevel().getGameTime());
            }
            helper.assertTrue(wrong.isEmpty(), "what the window says: " + wrong);
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ the Tesla Array

    /**
     * Water with something on it is another fluid, and a drain of plain water passes over it: the array counted it, seeded, and
     * the water stayed for the next time. And under a storm of the world's own the window says that there is one, with the mode on
     * its button unchanged. In a batch of its own, since the weather is the whole world's.
     */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true, batch = "a storm of the world's own")
    public static void aSeedingIsPaidWithItsOwnWaterAndNoneIsSoldInAStorm(GameTestHelper helper) {
        int size = 2;
        int water = 64_000;
        BlockPos centre = new BlockPos(12, 1, 12);
        BlockPos controller = MultiblockRigs.arrayPos(centre, size);
        BlockPos hatch = centre.east(TeslaShape.layout(size).radius() - 1);
        ServerLevel level = helper.getLevel();
        FluidStack named = new FluidStack(Fluids.WATER.builtInRegistryHolder(), water,
                DataComponentPatch.builder().set(DataComponents.CUSTOM_NAME, Component.literal("holy")).build());
        helper.startSequence()
                .thenExecute(() -> {
                    level.setWeatherParameters(6_000, 0, false, false);
                    MultiblockRigs.buildArray(helper, centre, size, pos -> !pos.equals(hatch));
                    helper.setBlock(hatch, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(5, () -> {
                    TeslaArrayBlockEntity array = EnergyBalanceTests.at(helper, controller, TeslaArrayBlockEntity.class);
                    helper.assertValueEqual(array.inputTanks().fill(named.copy(), IFluidHandler.FluidAction.EXECUTE), water, "the rig: water with a name on it that went in");
                    array.energyStorage().generate(10_000_000L);
                    boolean seeded = array.seed(level);
                    int left = array.inputTanks().getFluidInTank(0).getAmount();
                    helper.assertTrue(!seeded || left == 0, "it seeded, and " + left + " mB of the water it seeded with are still there");
                    helper.assertValueEqual(array.waterHeld(), 0, "plain water in a hatch of water with a name on it");

                    // The same with plain water is a seeding, until the world storms by itself.
                    array.inputTanks().drain(named.copy(), IFluidHandler.FluidAction.EXECUTE);
                    array.inputTanks().fill(new FluidStack(Fluids.WATER, water), IFluidHandler.FluidAction.EXECUTE);
                    array.energyStorage().generate(10_000_000L);
                    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    TeslaArrayMenu menu = new TeslaArrayMenu(1, player.getInventory(), array);
                    List<String> wrong = new ArrayList<>();
                    for (TeslaArrayBlockEntity.SeedMode mode : List.of(TeslaArrayBlockEntity.SeedMode.OFF, TeslaArrayBlockEntity.SeedMode.WITH_SIGNAL)) {
                        array.setSeedMode(mode);
                        for (boolean storm : new boolean[]{false, true}) {
                            level.setWeatherParameters(storm ? 0 : 6_000, storm ? 6_000 : 0, storm, storm);
                            if (menu.hasNaturalStorm() != storm || menu.canSeed() == storm || menu.seedMode() != mode) {
                                wrong.add("on " + mode + (storm ? " in a storm: " : " under a clear sky: ") + "storm " + menu.hasNaturalStorm()
                                        + ", can seed " + menu.canSeed() + ", mode " + menu.seedMode());
                            }
                        }
                    }
                    array.setSeedMode(TeslaArrayBlockEntity.SeedMode.OFF);
                    level.setWeatherParameters(6_000, 0, false, false);
                    helper.assertTrue(wrong.isEmpty(), "what the array's window says of the world's weather: " + wrong);
                })
                .thenSucceed();
    }

    /** The other end of a saved time: a storm or a wait of the smallest number there is ran over and never ended. */
    @GameTest(template = PLATFORM)
    public static void aSavedTimeOfTheFarPastIsOver(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, ModBlocks.TESLA_ARRAY.get());
        Saves.reload(helper, at, saved -> {
            saved.putLong("NextSeed", Long.MIN_VALUE);
            saved.putLong("StormUntil", Long.MIN_VALUE);
        });
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            TeslaArrayBlockEntity array = EnergyBalanceTests.at(helper, at, TeslaArrayBlockEntity.class);
            helper.assertTrue(array.seedCooldownLeft() == 0 && array.stormTicksLeft() == 0 && !array.hasLocalStorm(),
                    "of a storm and a wait of the far past there are left " + array.stormTicksLeft() + " and " + array.seedCooldownLeft()
                            + " ticks, and its own storm is " + array.hasLocalStorm());
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ the Arc Pylon

    /**
     * A config that lets nothing of an arc through a jump, or next to nothing: every mob after the first lost no health by it, was
     * put down as one that cannot be harmed and was spared for five seconds, while the pylon stood idle before them. Two arcs
     * kill a creeper, and here one takes a quarter of a second: four of them are dead long before the five seconds are over.
     */
    @GameTest(template = ARENA, timeoutTicks = 500, batch = "an arc that keeps nothing")
    public static void anArcThatIsSpentSparesNobody(GameTestHelper helper) {
        int shipped = ServerConfig.PYLON_KEPT_PER_JUMP.get();
        int ticks = ServerConfig.PYLON_BASE_TICKS.get();
        List<Mob> mobs = new ArrayList<>();
        List<String> spared = new ArrayList<>();
        GameTestSequence sequence = helper.startSequence();
        for (int kept : new int[]{0, 1}) {
            sequence.thenExecute(() -> {
                ServerConfig.PYLON_KEPT_PER_JUMP.set(kept);
                ServerConfig.PYLON_BASE_TICKS.set(5);
                ServerConfig.invalidate();
                for (int x = 0; x < 4; x++) {
                    mobs.add(WorldMachineRigs.creeper(helper, new BlockPos(2 + x, 2, 2), false));
                }
                WorldMachineRigs.raisePylon(helper, MACHINE);
                WorldMachineRigs.power(EnergyBalanceTests.at(helper, MACHINE, ArcPylonBlockEntity.class));
            }).thenExecuteFor(80, () -> WorldMachineRigs.power(EnergyBalanceTests.at(helper, MACHINE, ArcPylonBlockEntity.class))).thenExecute(() -> {
                long alive = mobs.stream().filter(Mob::isAlive).count();
                if (alive > 0) {
                    spared.add(alive + " of " + mobs.size() + " with " + kept + " thousandths kept");
                }
                mobs.forEach(Mob::discard);
                mobs.clear();
                helper.setBlock(MACHINE, Blocks.AIR);
            });
        }
        sequence.thenExecute(() -> {
            ServerConfig.PYLON_KEPT_PER_JUMP.set(shipped);
            ServerConfig.PYLON_BASE_TICKS.set(ticks);
            ServerConfig.invalidate();
            helper.assertTrue(spared.isEmpty(), "creepers that stand before a pylon with power after four seconds: " + spared);
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ the rigs

    /** One step of a rig for each case, at the machine that stands for it. */
    private interface Step<T> {
        void take(T one, BlockPos at);
    }

    private static <T> void each(List<T> cases, List<BlockPos> machines, Step<T> step) {
        for (int index = 0; index < cases.size(); index++) {
            step.take(cases.get(index), machines.get(index));
        }
    }

    /** Where the tree of a Harvester's test stands: inside its first area, with room for its leaves. */
    private static BlockPos footOf(BlockPos machine) {
        return machine.offset(2, 0, 0);
    }

    private static HarvesterBlockEntity harvester(GameTestHelper helper, BlockPos at) {
        return EnergyBalanceTests.at(helper, at, HarvesterBlockEntity.class);
    }

    /** Whether it has written down a sapling of this kind: as a save says it. */
    private static boolean remembers(GameTestHelper helper, BlockPos at, Block sapling) {
        return harvester(helper, at).saveWithoutMetadata(helper.getLevel().registryAccess()).getCompound("Planted")
                .contains(BuiltInRegistries.BLOCK.getKey(sapling).toString());
    }

    private static SpawnerSiphonBlockEntity siphon(GameTestHelper helper, BlockPos at) {
        return EnergyBalanceTests.at(helper, at, SpawnerSiphonBlockEntity.class);
    }

    private static GeothermalTapBlockEntity tap(GameTestHelper helper, BlockPos at) {
        return EnergyBalanceTests.at(helper, at, GeothermalTapBlockEntity.class);
    }
}
