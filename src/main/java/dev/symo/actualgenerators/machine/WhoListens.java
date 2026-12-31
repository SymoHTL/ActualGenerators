package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.extensions.IBlockExtension;

/**
 * Whether a block beside a machine wants to hear that the machine's block entity has changed. A pad does while it reads what that
 * machine holds.
 *
 * <p>The game tells all six at every change, and the comparator behind each solid one. The FE in a machine changes with every tick
 * it works and with every send an Energy Injector pays for, no comparator reads it, and beside nearly every machine stands nobody
 * who would listen; the six lookups were a tenth of what a send costs. How far the work is and how far an overclock has run up
 * change as often. So for these three it is looked up who is there, and that is kept until a block beside the machine changes, or
 * for {@link #LOOK_EVERY} ticks, as a block can also be put down without a word. What goes in and out of slots and tanks is told as
 * the game does it. Gate: {@code WhoListensTests}.
 */
final class WhoListens {
    static final int LOOK_EVERY = 100;

    /** By the class of a block: whether it does anything when it is told. */
    private static final ClassValue<Boolean> LISTENS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> block) {
            try {
                return block.getMethod("onNeighborChange", BlockState.class, LevelReader.class, BlockPos.class, BlockPos.class)
                        .getDeclaringClass() != IBlockExtension.class;
            } catch (NoSuchMethodException | LinkageError unknown) {
                return true;
            }
        }
    };

    private WhoListens() {
    }

    static boolean isAnybody(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (!LiveChunks.isThere(level, beside)) {
                continue;
            }
            BlockState state = level.getBlockState(beside);
            Block block = state.getBlock();
            if (block instanceof LogicPadBlock ? isReadByAPad(level, beside, pos) : LISTENS.get(block.getClass())) {
                return true;
            }
            BlockPos behind = beside.relative(side);
            if (state.isRedstoneConductor(level, beside) && LiveChunks.isThere(level, behind)
                    && level.getBlockState(behind).getWeakChanges(level, behind)) {
                return true;
            }
        }
        return false;
    }

    /** A pad listens for as long as one of its channels reads what this block holds, and most never do. */
    private static boolean isReadByAPad(Level level, BlockPos pad, BlockPos read) {
        return level.getBlockEntity(pad) instanceof LogicPadBlockEntity faces && faces.isReading(read);
    }
}
