package dev.symo.actualgenerators.hole;

import com.mojang.authlib.GameProfile;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.AsPlayer;
import dev.symo.actualgenerators.network.HoleEventPayload;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The black holes that are there, how one begins, and whether one may.
 *
 * <p>Every one that is loaded says so itself, loose or in a cell, on both sides of the game: whoever asks for the nearest walks a list
 * that is nearly always empty, and never the world.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class BlackHoles {
    private static final Map<Level, List<Hole>> THERE = new ConcurrentHashMap<>();
    /** How far apart the places are that are asked about before one begins, in blocks. */
    private static final int ASKED_EVERY = 5;
    private static final String STAND_IN = "[Black Hole]";
    private static final double TOLD_WITHIN = 64;

    private BlackHoles() {
    }

    /** All that are loaded in a level. */
    public static Collection<Hole> in(Level level) {
        return THERE.getOrDefault(level, List.of());
    }

    /** Whether one is not further from the other than this: that far is still within it, for a hole that is there as for one that is being made. */
    public static boolean isWithin(Vec3 one, Vec3 other, double blocks) {
        return one.distanceToSqr(other) <= blocks * blocks;
    }

    /** The nearest one that is not further than this, or null. */
    public static @Nullable Hole nearest(Level level, Vec3 from, double within) {
        Hole nearest = null;
        double best = Double.MAX_VALUE;
        for (Hole hole : in(level)) {
            double far = hole.middle().distanceToSqr(from);
            if (far < best && isWithin(hole.middle(), from, within)) {
                best = far;
                nearest = hole;
            }
        }
        return nearest;
    }

    /** The loose one this player looks at, or would if it were as large as what it is about to eat: five blocks each way. */
    public static @Nullable BlackHoleEntity lookedAt(Player player, double within) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(within));
        BlackHoleEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (Hole hole : in(player.level())) {
            if (!(hole instanceof BlackHoleEntity loose) || loose.isRemoved()) {
                continue;
            }
            AABB box = AABB.ofSize(loose.middle(), CellShape.SIZE, CellShape.SIZE, CellShape.SIZE);
            double far = loose.middle().distanceToSqr(eye);
            if (far < best && (box.contains(eye) || box.clip(eye, end).isPresent())) {
                best = far;
                nearest = loose;
            }
        }
        return nearest;
    }

    /** Everybody near sees the end of one, and whoever is as near as {@value #TOLD_WITHIN} blocks reads why. */
    static void ended(ServerLevel level, Vec3 middle, HoleEventPayload.Kind how) {
        HoleEventPayload.tell(level, middle, how, 0);
        Component words = Component.translatable("message.actualgenerators.black_hole." + (how == HoleEventPayload.Kind.FADED ? "faded" : "fell_in"));
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(middle) < TOLD_WITHIN * TOLD_WITHIN) {
                player.displayClientMessage(words, true);
            }
        }
    }

    public static void isThere(Level level, Hole hole) {
        List<Hole> there = THERE.computeIfAbsent(level, any -> new CopyOnWriteArrayList<>());
        if (!there.contains(hole)) {
            there.add(hole);
        }
    }

    public static void isGone(@Nullable Level level, Hole hole) {
        List<Hole> there = level == null ? null : THERE.get(level);
        if (there != null) {
            there.remove(hole);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) {
            THERE.remove(level);
        }
    }

    /**
     * A black hole begins: what stands in the box of five blocks round it is gone at once.
     *
     * @param middle where; it sits in the middle of that block
     * @param ring   what it was made in: as far as that reaches it is heard as loud as in the middle
     * @param owner  in whose name it eats, or null for nobody's
     */
    public static BlackHoleEntity born(ServerLevel level, Vec3 middle, BoundingBox ring, @Nullable UUID owner) {
        BlackHoleEntity hole = new BlackHoleEntity(level, BlockPos.containing(middle), HoleMass.born(), owner);
        level.addFreshEntity(hole);
        hole.burst(HoleEventPayload.Kind.BORN, Math.max(ring.getXSpan(), ring.getZSpan()) / 2.0);
        return hole;
    }

    /**
     * Why no black hole may begin there, or null where one may: another one is too near, or it would reach a place where its owner may
     * take nothing down. Asked every {@value #ASKED_EVERY} blocks of the ball it can eat and once in every chunk of it, which finds any
     * claim of chunks and any protected box of that size, and costs some fifty questions and not 5,575.
     */
    public static @Nullable Component mayOpen(ServerLevel level, Vec3 middle, @Nullable UUID owner) {
        int apart = ServerConfig.valueOr(ServerConfig.HOLE_APART, 32);
        Hole other = nearest(level, middle, apart);
        if (other != null) {
            return Component.translatable("message.actualgenerators.black_hole.another", Numbers.place(BlockPos.containing(other.middle())));
        }
        FakePlayer standIn = standIn(level, owner);
        for (BlockPos pos : asked(level, BlockPos.containing(middle), ServerConfig.valueOr(ServerConfig.HOLE_REACH, 11))) {
            if (!AsPlayer.couldBreak(level, standIn, GameType.SURVIVAL, pos)) {
                return Component.translatable("message.actualgenerators.black_hole.protected", Numbers.place(pos));
            }
        }
        return null;
    }

    /** The places that stand for the whole ball: a grid of it with its six ends, and one in every chunk the grid left out. */
    static Collection<BlockPos> asked(Level level, BlockPos middle, int reach) {
        Set<BlockPos> places = new LinkedHashSet<>();
        int steps = reach / ASKED_EVERY + 1;
        for (int x = -steps; x <= steps; x++) {
            for (int y = -steps; y <= steps; y++) {
                for (int z = -steps; z <= steps; z++) {
                    BlockPos pos = middle.offset(Math.clamp(x * ASKED_EVERY, -reach, reach), Math.clamp(y * ASKED_EVERY, -reach, reach),
                            Math.clamp(z * ASKED_EVERY, -reach, reach));
                    if (Shell.of(middle, pos) <= reach && !level.isOutsideBuildHeight(pos)) {
                        places.add(pos);
                    }
                }
            }
        }
        LongSet chunks = new LongOpenHashSet();
        places.forEach(pos -> chunks.add(ChunkPos.asLong(pos)));
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                BlockPos pos = middle.offset(x, 0, z);
                if (Shell.of(middle, pos) <= reach && chunks.add(ChunkPos.asLong(pos))) {
                    places.add(pos);
                }
            }
        }
        return places;
    }

    /** Who takes the blocks down for the claim mods and the logs: the owner's id, under a name of its own. */
    static FakePlayer standIn(ServerLevel level, @Nullable UUID owner) {
        return owner == null ? FakePlayerFactory.getMinecraft(level) : FakePlayerFactory.get(level, new GameProfile(owner, STAND_IN));
    }
}
