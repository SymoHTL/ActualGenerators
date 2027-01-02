package dev.symo.actualgenerators.hole;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/**
 * The blocks around a middle, one shell after the other: shell 1 is what is at most one block from it, shell 2 what is further and at most two.
 *
 * <p>A shell is listed when its turn comes, and only the shell: some 1,500 places for the eleventh, all of it numbers and no look at the world.
 * The order in it says nothing to the eye, so the edge of what is eaten is ragged, and it is the same every time, so a place in the
 * list is all a save has to keep.
 */
public final class Shell {
    private Shell() {
    }

    /** In which shell a place is; 0 is the middle itself. */
    public static int of(BlockPos middle, BlockPos pos) {
        return (int) Math.ceil(Math.sqrt(middle.distSqr(pos)) - 1.0e-9);
    }

    public static LongList list(BlockPos middle, int shell) {
        LongArrayList places = new LongArrayList();
        int outside = shell * shell;
        int inside = (shell - 1) * (shell - 1);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = -shell; x <= shell; x++) {
            for (int z = -shell; z <= shell; z++) {
                int flat = x * x + z * z;
                if (flat > outside) {
                    continue;
                }
                int top = Mth.floor(Math.sqrt(outside - flat));
                for (int y = flat > inside ? 0 : Mth.floor(Math.sqrt(inside - flat)) + 1; y <= top; y++) {
                    places.add(at.setWithOffset(middle, x, y, z).asLong());
                    if (y > 0) {
                        places.add(at.setWithOffset(middle, x, -y, z).asLong());
                    }
                }
            }
        }
        places.sort((one, other) -> {
            int first = Integer.compare(mixed(one), mixed(other));
            return first != 0 ? first : Long.compare(one, other);
        });
        return places;
    }

    private static int mixed(long place) {
        return Mth.murmurHash3Mixer((int) (place ^ place >>> 32));
    }
}
