package dev.symo.actualgenerators.item.gear;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.Collection;

/** The outline of many blocks as one body: no line where two of them meet in one plane. */
public final class JoinedOutline {
    /** Six numbers a line: from x, y, z to x, y, z. */
    public static final int NUMBERS = 6;

    private JoinedOutline() {
    }

    /** The lines round these whole blocks, as seen from one place. */
    public static FloatArrayList of(Collection<BlockPos> blocks, BlockPos from) {
        LongSet all = new LongOpenHashSet(blocks.size());
        blocks.forEach(block -> all.add(block.asLong()));
        FloatArrayList lines = new FloatArrayList();
        for (Direction.Axis along : Direction.Axis.VALUES) {
            Direction.Axis one = along == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X;
            Direction.Axis other = along == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z;
            LongSet looked = new LongOpenHashSet();
            for (BlockPos block : blocks) {
                for (int corner = 0; corner < 4; corner++) {
                    // The line of this block that runs from here along the axis, and the four blocks round it.
                    BlockPos line = block.relative(one, corner & 1).relative(other, corner >> 1);
                    if (looked.add(line.asLong()) && isDrawn(all, line, one, other)) {
                        BlockPos seen = line.subtract(from);
                        BlockPos end = seen.relative(along, 1);
                        lines.addElements(lines.size(), new float[] {seen.getX(), seen.getY(), seen.getZ(), end.getX(), end.getY(), end.getZ()});
                    }
                }
            }
        }
        return lines;
    }

    /** Between two blocks beside each other the faces go on in one plane, and among four there is none. */
    private static boolean isDrawn(LongSet all, BlockPos line, Direction.Axis one, Direction.Axis other) {
        boolean here = all.contains(line.asLong());
        boolean across = all.contains(line.relative(one, -1).relative(other, -1).asLong());
        boolean aside = all.contains(line.relative(one, -1).asLong());
        boolean below = all.contains(line.relative(other, -1).asLong());
        return (here ^ across ^ aside ^ below) || here == across && here != aside;
    }
}
