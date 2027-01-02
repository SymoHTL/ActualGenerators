package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.hole.BlackHoleEntity;
import dev.symo.actualgenerators.hole.BlackHoles;
import dev.symo.actualgenerators.hole.Catching;
import dev.symo.actualgenerators.hole.CellShape;
import dev.symo.actualgenerators.hole.ContainmentCellBlockEntity;
import dev.symo.actualgenerators.hole.Hole;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.registry.ModItems;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** What the tests of a black hole and of the cell round one are built with. Each has a chunk of its own, far from every other test: a hole would eat them. */
final class HoleRigs {
    /** Set without a word to anybody, as the world is made: the rig is some twenty thousand blocks. */
    static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    static final int REACH = 11;
    private static final BoundingBox NO_RING = new BoundingBox(0, 0, 0, 0, 0, 0);

    /** Ticks after which a cell that was told to close stands. */
    static final int CLOSED = Catching.TICKS + 4;

    private HoleRigs() {
    }

    /** A place for one of them: a chunk that is held with those round it, and the middle of it. */
    record Place(HeldChunks chunk, BlockPos middle) {
        static Place at(GameTestHelper helper, int x, int z) {
            HeldChunks chunk = new HeldChunks(helper, x, z);
            chunk.hold(HeldChunks.TICKED);
            return new Place(chunk, chunk.at(8, 120, 8));
        }

        /** Solid wherever that says so, two blocks further than a hole reaches. */
        void fill(ServerLevel level, Predicate<BlockPos> where) {
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-REACH - 2, -REACH - 2, -REACH - 2), middle.offset(REACH + 2, REACH + 2, REACH + 2))) {
                if (where.test(pos)) {
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), QUIETLY);
                }
            }
        }

        int left(ServerLevel level) {
            int left = 0;
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-REACH - 2, -REACH - 2, -REACH - 2), middle.offset(REACH + 2, REACH + 2, REACH + 2))) {
                left += level.getBlockState(pos).isAir() ? 0 : 1;
            }
            return left;
        }

        AABB around(int blocks) {
            return new AABB(middle).inflate(blocks);
        }

        /** Takes away what is there, holes and things included, and lets the chunk go. */
        void clear(ServerLevel level) {
            level.getEntitiesOfClass(Entity.class, around(REACH + 2), there -> !(there instanceof Player)).forEach(Entity::discard);
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-8, -8, -8), middle.offset(8, 8, 8))) {
                if (!level.getBlockState(pos).isAir()) {
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIETLY);
                }
            }
            chunk.letGo();
        }
    }

    static BlackHoleEntity born(GameTestHelper helper, Place place, UUID owner) {
        return BlackHoles.born(helper.getLevel(), place.middle().getCenter(), NO_RING, owner);
    }

    /** A Containment Cell closes round a hole of that size, and stands {@link #CLOSED} ticks later. */
    static BlackHoleEntity close(GameTestHelper helper, Place place, double size, Direction front) {
        return close(helper, place, size, front, ModItems.CONTAINMENT_CELL.toStack());
    }

    static BlackHoleEntity close(GameTestHelper helper, Place place, double size, Direction front, ItemStack cell) {
        BlackHoleEntity hole = born(helper, place, UUID.randomUUID());
        hole.mass().resize(size);
        hole.caughtBy(UUID.randomUUID(), front, cell);
        return hole;
    }

    static ItemStack named() {
        ItemStack cell = ModItems.CONTAINMENT_CELL.toStack();
        cell.set(DataComponents.CUSTOM_NAME, Component.literal("Cage"));
        return cell;
    }

    /** Every block of a cell that is not there yet, as the item lays them, and no hole in it. */
    static void lay(ServerLevel level, BlockPos middle, Direction front) {
        BlockPos controller = CellShape.controller(middle, front);
        List<BlockPos> places = new ArrayList<>();
        BlockPos min = CellShape.min(middle);
        BlockPos.betweenClosed(min, min.offset(CellShape.SIZE - 1, CellShape.SIZE - 1, CellShape.SIZE - 1)).forEach(pos -> places.add(pos.immutable()));
        places.remove(controller);
        places.add(controller);
        for (BlockPos pos : places) {
            BlockState meant = CellShape.block(middle, front, pos);
            if (!level.getBlockState(pos).is(meant.getBlock())) {
                level.setBlock(pos, meant, QUIETLY);
                if (level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
                    hatch.buildIn(HatchSignal.SIZE);
                }
            }
        }
    }

    /**
     * What puts a cell together again round this block of it, and takes away the hole that got out: one block of a cell damaged or broken, and
     * it lets its hole go or comes down whole. Nothing to do for a block of anything else.
     */
    static Runnable mending(ServerLevel level, BlockPos at) {
        if (!(level.getBlockEntity(at) instanceof ContainmentCellBlockEntity) && !(level.getBlockEntity(at) instanceof HatchBlockEntity hatch && hatch.isBuiltIn())) {
            return () -> {
            };
        }
        for (Hole there : BlackHoles.in(level)) {
            if (there instanceof ContainmentCellBlockEntity cell && cell.middle().distanceTo(at.getCenter()) < CellShape.SIZE) {
                BlockPos middle = BlockPos.containing(cell.middle());
                Direction front = cell.facing();
                return () -> {
                    level.getEntitiesOfClass(BlackHoleEntity.class, new AABB(middle).inflate(CellShape.SIZE)).forEach(Entity::discard);
                    lay(level, middle, front);
                };
            }
        }
        throw new GameTestAssertException("the rig: no cell stands round " + at.toShortString());
    }

    static ContainmentCellBlockEntity cell(ServerLevel level, Place place, Direction front) {
        BlockPos at = CellShape.controller(place.middle(), front);
        if (level.getBlockEntity(at) instanceof ContainmentCellBlockEntity cell) {
            return cell;
        }
        throw new GameTestAssertException("no cell at " + at.toShortString() + " but " + level.getBlockState(at));
    }

    /** Everything in the cell's box is its own, as it came, and the cell stands. Null, or what is wrong. */
    static String whatIsWrongWith(ServerLevel level, Place place, Direction front) {
        for (BlockPos pos : BlockPos.betweenClosed(place.middle().offset(-2, -2, -2), place.middle().offset(2, 2, 2))) {
            BlockState there = level.getBlockState(pos);
            BlockState meant = CellShape.block(place.middle(), front, pos);
            if (!there.is(meant.getBlock())) {
                return there + " at " + pos.subtract(place.middle()).toShortString() + " and not " + meant;
            }
        }
        return cell(level, place, front).isFormed() ? null : "all its blocks are there and it does not stand";
    }

    /** Used on a block of a wall before the block hears of it; while sneaking, as a hatch is let into one. */
    static InteractionResult use(ServerPlayer player, BlockPos pos, ItemStack hatch, boolean sneaking) {
        player.setItemInHand(InteractionHand.MAIN_HAND, hatch);
        player.setShiftKeyDown(sneaking);
        player.moveTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() - 1.5, 0, 0);
        return hatch.getItem().onItemUseFirst(hatch, new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false)));
    }

    static List<ItemEntity> lying(ServerLevel level, Place place, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, place.around(8), there -> there.getItem().is(item));
    }

    static int count(List<ItemEntity> lying) {
        return lying.stream().mapToInt(there -> there.getItem().getCount()).sum();
    }

    /** A claim: every block of this half is refused to everybody, and how often it was asked about is counted. */
    static final class Claim implements AutoCloseable {
        private final Predicate<BlockPos> mine;
        final LongSet asked = new LongOpenHashSet();
        int questions;
        UUID who;
        String name;
        private final Consumer<BlockEvent.BreakEvent> listener = this::onBreak;

        Claim(Predicate<BlockPos> mine) {
            this.mine = mine;
            NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, listener);
        }

        private void onBreak(BlockEvent.BreakEvent event) {
            if (mine.test(event.getPos())) {
                questions++;
                asked.add(event.getPos().asLong());
                who = event.getPlayer().getUUID();
                name = event.getPlayer().getGameProfile().getName();
                event.setCanceled(true);
            }
        }

        @Override
        public void close() {
            NeoForge.EVENT_BUS.unregister(listener);
        }
    }

    static String key(Component words) {
        return words != null && words.getContents() instanceof TranslatableContents said ? said.getKey() : "nothing";
    }

    static ItemEntity floating(ServerLevel level, Vec3 at, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, stack, 0, 0, 0);
        item.setNoGravity(true);
        level.addFreshEntity(item);
        return item;
    }

    static ServerPlayer player(GameTestHelper helper, String name, GameType mode, Vec3 at) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, name);
        player.setGameMode(mode);
        player.moveTo(at.x, at.y - 0.9, at.z);
        helper.getLevel().addNewPlayer(player);
        return player;
    }
}
