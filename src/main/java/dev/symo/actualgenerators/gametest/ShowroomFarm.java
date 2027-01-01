package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The Factory's Farm: a Harvester over sugar cane, which the Workshop turns into polymer, one among
 * oaks, whose wood becomes the chests in its Crates, and an Arc Pylon in the dark room of a zombie
 * spawner. The cane stands ripe and the oaks grown, as a player finds them who comes home.
 */
public final class ShowroomFarm extends ShowroomFactory.Hall {
    /** How far a field reaches from its Harvester: the edge a gold and an iron tier upgrade allow. */
    private static final int CANE_REACH = 6;
    private static final int WOOD_REACH = 4;
    private static final BlockPos CANE = new BlockPos(7, 2, 13);
    private static final int CANE_TALL = 3;
    private static final BlockPos WOOD = new BlockPos(21, 2, 11);
    private static final BlockPos SPAWNER = new BlockPos(32, 2, 13);
    private static final int ROOM = 5;
    private static final BlockPos GEAR_CHEST = new BlockPos(30, 2, 5);
    /** Earlier harvests: the field gives a board's worth of cane in some 850 ticks, and the shop wants 128 of those to be full. */
    private static final BlockPos GROWN = new BlockPos(11, 2, 5);
    private static final int GROWN_STACKS = 10;
    /** And one stack of oak logs beside it: four oaks need some quarter of an hour to grow again, a full shop wants 40 logs. */
    private static final int GROWN_LOGS = 64;

    ShowroomFarm(ShowroomFactory factory) {
        super(factory, "farm", new Vec3i(0, 0, ShowroomFactory.DEEP), new Vec3i(38, 14, ShowroomFactory.DEEP));
    }

    /** What the zombies wore: each worn piece is a kind of its own, so it goes into a chest and not into the Depot. */
    static FilterContents.Entry gear() {
        return FilterContents.Entry.ofTag(ItemTags.DURABILITY_ENCHANTABLE.location());
    }

    @Override
    void furnish(GameTestHelper helper) {
        cane(helper);
        wood(helper);
        mobs(helper);
        sign(5, 4, "Sugar cane:", "the root stays,", "the rest goes", "> Warehouse");
        sign(20, 4, "Oaks: felled", "whole, sown", "again by the", "Harvester");
        sign(9, 4, "Grown before:", "sugar cane and", "oak logs", "> Warehouse");
        sign(33, 4, "Arc Pylon:", "drops and", "experience", "> Warehouse");
        sign(36, 4, "Zombies come", "only while you", "stand near the", "dark room");
        sign(28, 4, "What the mobs", "wore: a chest,", "not the Depot", "");
    }

    /** Five ditches, a row of cane on either side of each; the Harvester stands over the middle one. */
    private void cane(GameTestHelper helper) {
        for (BlockPos at : around(CANE, -1, CANE_REACH)) {
            helper.setBlock(at.below(), Blocks.STONE);
            if (!isDitch(at)) {
                helper.setBlock(at, Blocks.DIRT);
            }
        }
        for (BlockPos at : around(CANE, -1, CANE_REACH)) {
            if (isDitch(at)) {
                helper.setBlock(at, Blocks.WATER);
            }
        }
        for (BlockPos foot : canes()) {
            for (int up = 0; up < CANE_TALL; up++) {
                helper.setBlock(foot.above(up), Blocks.SUGAR_CANE);
            }
        }
        harvester(helper, "Sugar cane", CANE, CANE_REACH, ModItems.GOLD_TIER_UPGRADE.get());

        IItemHandler grown = ShowroomStations.chest(helper, GROWN);
        ShowroomStations.stock(grown, 0, GROWN_STACKS, () -> new ItemStack(Items.SUGAR_CANE, 64));
        ShowroomStations.stock(grown, GROWN_STACKS, GROWN_STACKS + 1, () -> new ItemStack(Items.OAK_LOG, GROWN_LOGS));
        ShowroomStations.send(pad("Grown before", GROWN, Direction.SOUTH), ShowroomFactory.STORE, TransferKind.ITEM);
    }

    private static Iterable<BlockPos> around(BlockPos middle, int up, int reach) {
        return BlockPos.betweenClosed(middle.offset(-reach, up, -reach), middle.offset(reach, up, reach));
    }

    private static boolean isDitch(BlockPos at) {
        return Math.floorMod(at.getX() - CANE.getX(), 3) == 0;
    }

    private static List<BlockPos> canes() {
        List<BlockPos> canes = new ArrayList<>();
        around(CANE, 0, CANE_REACH).forEach(at -> {
            if (!isDitch(at)) {
                canes.add(at.immutable());
            }
        });
        return canes;
    }

    private void wood(GameTestHelper helper) {
        for (BlockPos at : around(WOOD, -1, WOOD_REACH)) {
            helper.setBlock(at, Blocks.GRASS_BLOCK);
        }
        ServerLevel level = helper.getLevel();
        for (BlockPos foot : oaks()) {
            helper.setBlock(foot.below(), Blocks.DIRT);
            helper.setBlock(foot, Blocks.OAK_SAPLING);
            if (IntStream.range(0, 20).noneMatch(seed -> TreeGrower.OAK.growTree(level, level.getChunkSource().getGenerator(),
                    helper.absolutePos(foot), Blocks.OAK_SAPLING.defaultBlockState(), RandomSource.create(foot.asLong() + seed)))) {
                throw new GameTestAssertException("the rig: no oak grows at " + foot);
            }
        }
        harvester(helper, "Oaks", WOOD, WOOD_REACH, ModItems.IRON_TIER_UPGRADE.get());
    }

    private static List<BlockPos> oaks() {
        return List.of(WOOD.offset(-3, 0, -3), WOOD.offset(3, 0, -3), WOOD.offset(-3, 0, 3), WOOD.offset(3, 0, 3));
    }

    private void harvester(GameTestHelper helper, String label, BlockPos at, int reach, Item tier) {
        helper.setBlock(at, ModBlocks.HARVESTER.get());
        HarvesterBlockEntity harvester = EnergyBalanceTests.at(helper, at, HarvesterBlockEntity.class);
        harvester.tierSlot().setStackInSlot(0, new ItemStack(tier));
        harvester.setArea(new WorkArea(2 * reach + 1, 3, 2 * reach + 1, 0, 1, 0));
        ShowroomStations.openTop(helper, at, IoMode.OUTPUT);
        ShowroomStations.send(powered(label, at, Direction.UP), ShowroomFactory.STORE, TransferKind.ITEM);
    }

    private void mobs(GameTestHelper helper) {
        PadFace pylon = powered("Mob farm", ShowroomWorld.darkRoom(helper, SPAWNER), Direction.SOUTH);
        ShowroomStations.send(pylon, ShowroomFactory.STORE, TransferKind.ITEM);
        ShowroomStations.send(pylon, ShowroomFactory.STORE, TransferKind.FLUID);
        ShowroomStations.chest(helper, GEAR_CHEST);
        PadFace worn = pad("Worn gear", GEAR_CHEST, Direction.SOUTH);
        ShowroomStations.take(worn, ShowroomFactory.STORE, TransferKind.ITEM, 0);
        filter(worn, ShowroomFactory.STORE, TransferKind.ITEM, StoreRigs.filter(gear()));
    }

    @Override
    boolean meantDark(BlockPos at) {
        return Math.abs(at.getX() - SPAWNER.getX()) <= ROOM && Math.abs(at.getZ() - SPAWNER.getZ()) <= ROOM;
    }

    @Override
    void look(GameTestHelper helper, long now) {
        watch.see("all the sugar cane cut down to its root", canes().stream().allMatch(foot -> helper.getBlockState(foot).is(Blocks.SUGAR_CANE)
                && !helper.getBlockState(foot.above()).is(Blocks.SUGAR_CANE)), now);
        watch.see("a sapling where each oak stood", oaks().stream().allMatch(foot -> helper.getBlockState(foot).is(Blocks.OAK_SAPLING)), now,
                "the Harvester says " + EnergyBalanceTests.at(helper, WOOD, HarvesterBlockEntity.class).halt());
        ShowroomWarehouse store = factory.warehouse();
        long cane = store.stored(Items.SUGAR_CANE);
        watch.see("more sugar cane in the Depot than lay in the Farm's chest", cane > GROWN_STACKS * 64, now, "it holds " + cane);
        long logs = store.stored(Items.OAK_LOG);
        watch.see("more oak logs in the Depot than lay in the Farm's chest", logs > GROWN_LOGS, now, "it holds " + logs);
        anotherZombieWhereNoneLeftAnything(helper, store);
        watch.see("rotten flesh of the Farm in the Depot", store.stored(Items.ROTTEN_FLESH) > 0, now, "the Arc Pylon says "
                + EnergyBalanceTests.at(helper, ShowroomWorld.pylonOf(SPAWNER), ArcPylonBlockEntity.class).halt());
    }

    /**
     * One zombie in three drops no flesh, so once in 27 runs none of the room's first three does, and the spawner brings more
     * only while a player stands near. The proof has no player: it sends one more in once the room is empty.
     */
    private static void anotherZombieWhereNoneLeftAnything(GameTestHelper helper, ShowroomWarehouse store) {
        AABB room = new AABB(helper.absolutePos(SPAWNER)).inflate(ROOM);
        if (store.stored(Items.ROTTEN_FLESH) == 0 && helper.getLevel().getEntitiesOfClass(Zombie.class, room).isEmpty()) {
            helper.spawn(EntityType.ZOMBIE, SPAWNER.north(2));
        }
    }
}
