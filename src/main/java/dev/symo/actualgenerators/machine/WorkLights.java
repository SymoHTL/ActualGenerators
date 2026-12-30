package dev.symo.actualgenerators.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where a machine at work shines, as the player's game knows it: the block of a machine, every block of a box that stands.
 *
 * <p>The server says once that a machine has begun and once that it has stopped ({@link MachineBlockEntity#shines}); a block at a
 * place in here is drawn with the shining part of its texture. That is read while a piece of the world is built into quads, on
 * threads of the game's own, so what is asked is a map such threads may read. When the lights of a machine go on or off, the
 * sections its blocks lie in are built again and nothing else is: nothing happens a tick, nothing a frame.
 *
 * <p>Names no class of the client, so a gametest can ask it. The server's side of a game never writes here.
 */
public final class WorkLights {
    public static final long[] NONE = {};

    /** Of each machine that shines, where; the main thread's. */
    private static final Map<BlockPos, long[]> SHOWN = new HashMap<>();
    /** How many machines shine at a place: a wall two boxes share goes dark with the second. */
    private static final Map<Long, Integer> LIT = new ConcurrentHashMap<>();

    private WorkLights() {
    }

    /** Whether the block there is one of a machine at work. */
    public static boolean at(BlockPos pos) {
        return !LIT.isEmpty() && LIT.containsKey(pos.asLong());
    }

    /**
     * Says where a machine shines from now on, {@link #NONE} for one that does not, and has what looks otherwise drawn again.
     *
     * @return the sections that are, for the tests' cost line
     */
    public static Set<SectionPos> show(Level level, BlockPos machine, long[] places) {
        long[] before = SHOWN.getOrDefault(machine, NONE);
        if (Arrays.equals(before, places)) {
            return Set.of();
        }
        if (places.length == 0) {
            SHOWN.remove(machine);
        } else {
            SHOWN.put(machine.immutable(), places);
        }
        Set<Long> turned = new HashSet<>();
        for (long place : places) {
            if (LIT.merge(place, 1, Integer::sum) == 1) {
                turned.add(place);
            }
        }
        for (long place : before) {
            if (LIT.computeIfPresent(place, (at, machines) -> machines > 1 ? machines - 1 : null) == null && !turned.remove(place)) {
                turned.add(place);
            }
        }
        Set<SectionPos> sections = new HashSet<>();
        for (long place : turned) {
            BlockPos at = BlockPos.of(place);
            sections.add(SectionPos.of(at));
            // A glowing coil ends where the one beside it is dark, and that one may lie in the next section.
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos beside = at.relative(side);
                if ((at.getX() >> 4 != beside.getX() >> 4 || at.getZ() >> 4 != beside.getZ() >> 4) && LIT.containsKey(beside.asLong())) {
                    sections.add(SectionPos.of(beside));
                }
            }
        }
        for (SectionPos section : sections) {
            // A change in the middle of a section has that one drawn again; one at its edge would have its neighbours too.
            level.sendBlockUpdated(section.center(), Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState(), 0);
        }
        return sections;
    }

    /** The world is left. */
    public static void clear() {
        SHOWN.clear();
        LIT.clear();
    }
}
