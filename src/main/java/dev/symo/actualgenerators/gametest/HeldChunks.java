package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.machine.LiveChunks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

import java.util.Comparator;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * A chunk far from every test, for what must hold at the edge of what is loaded: held as a player
 * near it holds it, or left as one that has gone leaves it. Each test takes a chunk of its own.
 *
 * <p>What a test changes here counts from the next tick on. Below {@link #ALONE} nothing in the
 * chunk is ticked by the game: a test ticks its block entity by hand.
 */
final class HeldChunks {
    /** It and the chunks round it are there and ticked. */
    static final int TICKED = 2;
    /** It is there and none beside it: one that was there before stays in memory only. */
    static final int ALONE = 0;
    /** Nobody is near any more: its blocks are still in memory, and the chunk is not there. */
    static final int ONLY_IN_MEMORY = -2;
    /** The last ring of what stays in memory: the chunks beyond it are saved and gone, and read anew when somebody comes back. */
    static final int NONE_BESIDE_IT = 33 - ChunkLevel.MAX_LEVEL;
    private static final int LET_GO = Integer.MIN_VALUE;
    private static final TicketType<ChunkPos> HELD =
            TicketType.create("actualgenerators_gametest", Comparator.comparingLong(ChunkPos::toLong));

    private final ServerLevel level;
    private final BlockPos origin;
    private final ChunkPos chunk;
    private int held = LET_GO;

    HeldChunks(GameTestHelper helper, int x, int z) {
        this.level = helper.getLevel();
        this.origin = helper.absolutePos(BlockPos.ZERO);
        this.chunk = new ChunkPos(x, z);
    }

    /** Holds it another way from now on. */
    void hold(int radius) {
        if (radius == held) {
            return;
        }
        ServerChunkCache chunks = level.getChunkSource();
        if (radius != LET_GO) {
            chunks.addRegionTicket(HELD, chunk, radius, chunk);
            // The test server's ticks do not wait for the clock: on a busy machine 1,200 of them went by while the chunk
            // was still being made on its own threads (2026-12-27), and once while the one beside it was (2026-12-29).
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    chunks.getChunk(chunk.x + x, chunk.z + z, true);
                }
            }
            untilTicked(radius);
        }
        if (held != LET_GO) {
            chunks.removeRegionTicket(HELD, chunk, held, chunk);
        }
        held = radius;
    }

    /**
     * A chunk that is there is not ticked yet: the game reads what lives in it on a thread of its own first, and on a busy machine 300 ticks of a test
     * that runs alone went by before a machine in it did its first one.
     */
    private void untilTicked(int radius) {
        PersistentEntitySectionManager<Entity> living = Objects.requireNonNull(ObfuscationReflectionHelper.getPrivateValue(ServerLevel.class, level, "entityManager"));
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        // What was read is handed over as a task of the server, which does none in the middle of a tick unless it is made to wait.
        level.getServer().managedBlock(() -> {
            living.tick();
            return isTicked(radius) || System.nanoTime() > end;
        });
        if (!isTicked(radius)) {
            throw new GameTestAssertException("the rig: the chunk at " + chunk + " is not ticked after half a minute");
        }
    }

    /** Whether machines work in all of it but the last ring, and mobs move in all of it but the last two. */
    boolean isTicked(int radius) {
        return ChunkPos.rangeClosed(chunk, Math.max(0, radius - 1)).allMatch(at -> {
            LevelChunk there = level.getChunkSource().getChunkNow(at.x, at.z);
            return radius < 1 || there != null && there.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING) && level.areEntitiesLoaded(at.toLong())
                    && (at.getChessboardDistance(chunk) > radius - 2 || level.isPositionEntityTicking(at.getWorldPosition()));
        });
    }

    void letGo() {
        hold(LET_GO);
    }

    boolean isThere() {
        return LiveChunks.isThere(level, chunk.x, chunk.z);
    }

    /** The same of the chunk next to it in the east, where every test here goes over the edge. */
    boolean isNextThere() {
        return LiveChunks.isThere(level, chunk.x + 1, chunk.z);
    }

    /** A place in the world; an {@code x} from 16 on is in the chunk next to it. */
    BlockPos at(int x, int y, int z) {
        return chunk.getWorldPosition().offset(x, y, z);
    }

    /** The same place as a test's helper counts it, for the rigs that build through one. */
    BlockPos of(int x, int y, int z) {
        return at(x, y, z).subtract(origin);
    }
}
