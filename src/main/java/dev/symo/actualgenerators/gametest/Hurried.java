package dev.symo.actualgenerators.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a mod's time wand or torch does to a block: it calls the block's own ticker again, many times within one tick of
 * the world. The clock stands still meanwhile, so whatever divides by the time that went by has nought to divide by.
 */
final class Hurried {
    private Hurried() {
    }

    /** Ticks the block there so many times more, as long as it stands, and looks after each of them. */
    static void tick(ServerLevel level, BlockPos at, int times, Runnable look) {
        for (int time = 0; time < times; time++) {
            BlockEntity block = level.getBlockEntity(at);
            if (block == null || block.isRemoved()) {
                return;
            }
            tick(level, at, level.getBlockState(at), block);
            look.run();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> void tick(ServerLevel level, BlockPos at, BlockState state, T block) {
        BlockEntityTicker<T> ticker = state.getTicker(level, (BlockEntityType<T>) block.getType());
        if (ticker != null) {
            ticker.tick(level, at, state, block);
        }
    }

    /** Now and then, by a random of its own, so that what a rig is played with stays what it was; nought for not this time. */
    static int timesNow(RandomSource random) {
        return random.nextInt(12) == 0 ? 1 + random.nextInt(random.nextInt(4) == 0 ? 60 : 8) : 0;
    }
}
