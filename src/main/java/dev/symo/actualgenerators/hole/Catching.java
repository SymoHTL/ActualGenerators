package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A Containment Cell that is closing around a loose hole: three or four blocks a tick for two seconds, each asked about in the name of
 * whoever used it. What is in its way is broken and lands in front of it. Saved with the hole, so it goes on after a stop.
 */
public final class Catching {
    public static final int TICKS = 40;
    private static final String KEY_BY = "By";
    private static final String KEY_FRONT = "Front";
    private static final String KEY_STEP = "Step";
    private static final String KEY_CELL = "Cell";

    /** What a tick of it came to. */
    enum Came {
        GOES_ON, DONE, REFUSED
    }

    private final UUID by;
    private final Direction front;
    /** The one item it came out of: what is given back where it cannot close, and whose name the cell has. */
    private final ItemStack cell;
    private int step;

    Catching(UUID by, Direction front, ItemStack cell) {
        this.by = by;
        this.front = front;
        this.cell = cell.copyWithCount(1);
    }

    UUID by() {
        return by;
    }

    Direction front() {
        return front;
    }

    ItemStack cell() {
        return cell;
    }

    /** What is in the way of a cell round this hole and would stay there, in words, or null where it can close. Nothing is touched. */
    static @Nullable Component whyBlocked(ServerLevel level, ServerPlayer player, BlockPos middle) {
        for (BlockPos pos : CellShape.order(middle, Direction.NORTH)) {
            String place = Numbers.place(pos);
            if (level.isOutsideBuildHeight(pos) || !LiveChunks.isThere(level, pos)) {
                return Component.translatable("message.actualgenerators.containment_cell.outside", place);
            }
            BlockState there = level.getBlockState(pos);
            if (stays(level, pos, there)) {
                return Component.translatable("message.actualgenerators.containment_cell.in_the_way", there.getBlock().getName(), place);
            }
            if (!AsPlayer.couldBreak(level, player, player.gameMode.getGameModeForPlayer(), pos)) {
                return Component.translatable("message.actualgenerators.containment_cell.protected", place);
            }
        }
        return null;
    }

    private static boolean stays(ServerLevel level, BlockPos pos, BlockState there) {
        return !there.isAir() && !(there.getBlock() instanceof CellPart) && HoleFare.isSpared(level, pos, there);
    }

    /** This tick's blocks. */
    Came goOn(ServerLevel level, BlockPos middle) {
        List<BlockPos> order = CellShape.order(middle, front);
        int until = order.size() * (step + 1) / TICKS;
        for (int at = order.size() * step / TICKS; at < until; at++) {
            if (!lay(level, middle, order.get(at))) {
                return Came.REFUSED;
            }
        }
        if (++step < TICKS) {
            return Came.GOES_ON;
        }
        // Somebody may have broken a part that stood already: a hole in such a cell would be out again with the next tick, and the cell gone.
        return order.stream().allMatch(pos -> stands(level, pos, CellShape.block(middle, front, pos))) ? Came.DONE : Came.REFUSED;
    }

    /** What lies where the room inside is meant to be is the hole's as soon as it is closed in. */
    private static boolean stands(ServerLevel level, BlockPos pos, BlockState wanted) {
        return wanted.isAir() || level.getBlockState(pos).is(wanted.getBlock());
    }

    private boolean lay(ServerLevel level, BlockPos middle, BlockPos pos) {
        ServerPlayer player = player(level);
        BlockState wanted = CellShape.block(middle, front, pos);
        BlockState there = level.getBlockState(pos);
        if (there.getBlock() instanceof CellPart && there.equals(wanted)) {
            return true;
        }
        if (stays(level, pos, there)) {
            return false;
        }
        if (!there.isAir() && !(there.getBlock() instanceof CellPart) && !(there.getBlock() instanceof LiquidBlock)) {
            GameType mode = player instanceof net.neoforged.neoforge.common.util.FakePlayer ? GameType.SURVIVAL : player.gameMode.getGameModeForPlayer();
            if (AsPlayer.breaking(level, player, mode, pos, there) == AsPlayer.Break.REFUSED) {
                return false;
            }
            BlockPos min = CellShape.min(middle);
            HoleGrip.outside(new AABB(min).expandTowards(CellShape.SIZE - 1, CellShape.SIZE - 1, CellShape.SIZE - 1), front(middle),
                    () -> level.destroyBlock(pos, true, player));
        }
        if (!level.getBlockState(pos).isAir()) {
            // A liquid, or a part of a cell that did not get closed: without a word, or what it came from runs in again.
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), BlackHoleEntity.QUIETLY);
        }
        return wanted.isAir() || AsPlayer.place(level, player, pos, wanted, () -> {
            if (level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
                hatch.buildIn(HatchSignal.SIZE);
            }
        });
    }

    /** Whoever used the cell, or a stand-in of theirs once they are gone. */
    private ServerPlayer player(ServerLevel level) {
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(by);
        return player != null && player.level() == level ? player : BlackHoles.standIn(level, by);
    }

    /** In front of the controller, where the cell does not pull. */
    private Vec3 front(BlockPos middle) {
        return CellShape.controller(middle, front).relative(front).getBottomCenter().add(0, 0.25, 0);
    }

    /** The cell did not close: what stands of it is gone, and the item is its user's again, or lies there when they are gone or dead. */
    void giveBack(ServerLevel level, BlockPos middle) {
        CellShape.takeDown(level, middle);
        if (level.getServer().getPlayerList().getPlayer(by) instanceof ServerPlayer player && player.isAlive()) {
            player.getInventory().placeItemBackInInventory(cell.copy());
        } else {
            Vec3 at = front(middle);
            level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, cell.copy(), 0, 0, 0));
        }
    }

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID(KEY_BY, by);
        tag.putString(KEY_FRONT, front.getSerializedName());
        tag.putInt(KEY_STEP, step);
        tag.put(KEY_CELL, OversizedStacks.write(cell, registries));
        return tag;
    }

    static @Nullable Catching load(CompoundTag tag, HolderLookup.Provider registries) {
        Direction front = Direction.byName(tag.getString(KEY_FRONT));
        if (!tag.hasUUID(KEY_BY) || front == null || front.getAxis().isVertical()) {
            return null;
        }
        ItemStack cell = OversizedStacks.read(tag.getCompound(KEY_CELL), registries);
        Catching catching = new Catching(tag.getUUID(KEY_BY), front, cell.is(ModItems.CONTAINMENT_CELL.get()) ? cell : ModItems.CONTAINMENT_CELL.toStack());
        catching.step = Math.clamp(tag.getInt(KEY_STEP), 0, TICKS - 1);
        return catching;
    }
}
