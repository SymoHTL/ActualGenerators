package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.item.PadArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The blocks in a box that a pad has something to do on, by kind, and for a kind and a side the spots where
 * a pad goes, stands or has no room.
 *
 * <p>The box is read once, when this is made, and a side once, when it is first asked about: nothing here is
 * read again a tick. A run looks at each spot once more before it does anything there ({@link PadRun}).
 * Chunks that are not loaded are not loaded for it; their blocks are counted.
 */
public final class PadSites {
    /** How many blocks of a kind are asked for something to move before the kind counts as one without. */
    private static final int ASKED = 8;

    /** A kind of block in the box, and how many of it there are. */
    public record Kind(Block block, int count) {
    }

    /** One place for a pad: a block, and the side of it the pad is on. */
    public record Site(BlockPos host, Direction side) {
        /** Where the pad block stands. */
        public BlockPos pos() {
            return host.relative(side);
        }

        /** Which of that pad block's pads it is: the one that looks back at the block. */
        public Direction face() {
            return side.getOpposite();
        }

        /** The pad on it, if one stands there and its chunk is loaded. */
        @Nullable PadFace pad(ServerLevel level) {
            BlockPos at = pos();
            return level.hasChunkAt(at) && level.getBlockEntity(at) instanceof LogicPadBlockEntity block ? block.face(face()) : null;
        }

        /** What is there now. */
        Spot look(ServerLevel level) {
            BlockPos at = pos();
            if (level.isOutsideBuildHeight(at)) {
                return Spot.BLOCKED;
            }
            if (!level.hasChunkAt(at) || !level.hasChunkAt(host)) {
                return Spot.UNLOADED;
            }
            BlockState there = level.getBlockState(at);
            if (there.getBlock() instanceof LogicPadBlock) {
                return LogicPadBlock.hasFace(there, face()) ? Spot.PAD : Spot.FREE;
            }
            return there.canBeReplaced() ? Spot.FREE : Spot.BLOCKED;
        }
    }

    enum Spot {
        FREE, PAD, BLOCKED, UNLOADED
    }

    /** What one side of every block of a kind has room for. */
    public record Side(List<Site> free, List<Site> pads, int blocked, int unloaded) {
    }

    private static final class Tally {
        private final List<BlockPos> at = new ArrayList<>();
        private boolean serves;
        private boolean dropped;
    }

    private final ServerLevel level;
    private final Map<Block, Tally> blocks = new LinkedHashMap<>();
    private final Map<Block, Map<Direction, Side>> sides = new HashMap<>();
    private final List<Kind> kinds = new ArrayList<>();
    private int unloaded;

    /**
     * @param clicked the kind the player clicked last: it is there whether or not it offers anything, and first
     */
    public PadSites(ServerLevel level, PadArea area, Block clicked) {
        this.level = level;
        BlockPos from = area.first();
        BlockPos to = area.second().orElse(from);
        // From the first corner towards the second, floor by floor: a run that ends early has done the near ones.
        int stepX = to.getX() < from.getX() ? -1 : 1;
        int stepY = to.getY() < from.getY() ? -1 : 1;
        int stepZ = to.getZ() < from.getZ() ? -1 : 1;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = from.getY(); y != to.getY() + stepY; y += stepY) {
            for (int z = from.getZ(); z != to.getZ() + stepZ; z += stepZ) {
                for (int x = from.getX(); x != to.getX() + stepX; x += stepX) {
                    at.set(x, y, z);
                    if (level.hasChunkAt(at)) {
                        read(at, clicked);
                    } else {
                        unloaded++;
                    }
                }
            }
        }
        blocks.values().removeIf(tally -> tally.at.isEmpty() || tally.dropped);
        blocks.entrySet().removeIf(entry -> !entry.getValue().serves && entry.getKey() != clicked);
        blocks.forEach((block, tally) -> kinds.add(new Kind(block, tally.at.size())));
        kinds.sort(Comparator.<Kind>comparingInt(kind -> kind.block() == clicked ? 0 : 1)
                .thenComparing(Comparator.comparingInt(Kind::count).reversed()));
    }

    private void read(BlockPos at, Block clicked) {
        BlockState state = level.getBlockState(at);
        if (state.isAir()) {
            return;
        }
        Block block = state.getBlock();
        Tally tally = blocks.computeIfAbsent(block, key -> new Tally());
        if (tally.dropped || !LogicPadBlock.canStandOn(state)) {
            return;
        }
        if (!tally.serves && tally.at.size() < ASKED) {
            tally.serves = offersAnything(level, at.immutable());
        }
        tally.at.add(at.immutable());
        if (!tally.serves && tally.at.size() >= ASKED && block != clicked) {
            tally.dropped = true;
            tally.at.clear();
        }
    }

    /** Whether the block has anything on any of its sides that a pad moves. */
    private static boolean offersAnything(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side) != null
                    || level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side) != null
                    || level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side) != null
                    || Chemicals.present() && Chemicals.at(level, pos, side) != null) {
                return true;
            }
        }
        return false;
    }

    /** The clicked kind first, then the most frequent. */
    public List<Kind> kinds() {
        return kinds;
    }

    /** How many blocks of the box are in chunks that are not loaded. */
    public int unloaded() {
        return unloaded;
    }

    public Side side(Block block, Direction side) {
        return sides.computeIfAbsent(block, key -> new HashMap<>()).computeIfAbsent(side, key -> look(block, side));
    }

    private Side look(Block block, Direction side) {
        List<Site> free = new ArrayList<>();
        List<Site> pads = new ArrayList<>();
        int blocked = 0;
        int away = 0;
        Tally tally = blocks.get(block);
        for (BlockPos host : tally == null ? List.<BlockPos>of() : tally.at) {
            Site site = new Site(host, side);
            switch (site.look(level)) {
                case FREE -> free.add(site);
                case PAD -> pads.add(site);
                case BLOCKED -> blocked++;
                case UNLOADED -> away++;
            }
        }
        return new Side(free, pads, blocked, away);
    }

    /** What the sides had room for is asked again: a run changed it. */
    public void forget() {
        sides.clear();
    }
}
