package dev.symo.actualgenerators.stats;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.LongFunction;

/**
 * Whether something is counted. It is while a window asks for it ({@link #watch}, every tick), and two
 * seconds after the last one did the {@link Ledger} is forgotten; with {@code statistics.alwaysCount} in
 * the server config it is from the first move on. Whoever moves something asks {@link #open}, which is a
 * null check and one look at the config while nobody counts.
 *
 * <p>Never saved. What is counted of a block whose chunk goes away is kept for when it comes back, and all
 * of it is gone with the server.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class Counting<L extends Ledger> {
    /** How long a ledger lives past the last time a window asked. */
    private static final int LEASE = 2 * Ledger.SECOND;

    /** Whatever has a ledger: a block that is gone falls out by itself. */
    private static final Set<Counting<?>> COUNTED = Collections.newSetFromMap(new WeakHashMap<>());
    /** Ledgers of blocks whose chunk went away, while everything is counted always. */
    private static final Map<Away, Ledger> AWAY = new HashMap<>();

    /** Another block laid where one stood is not that one. */
    private record Away(GlobalPos at, BlockEntityType<?> type) {
        static Away of(BlockEntity block) {
            return new Away(GlobalPos.of(Objects.requireNonNull(block.getLevel()).dimension(), block.getBlockPos()), block.getType());
        }
    }

    private final LongFunction<L> make;
    private @Nullable L ledger;
    private long wantedUntil;

    public Counting(LongFunction<L> make) {
        this.make = make;
    }

    /** For a block. */
    public static Counting<Ledger> ofBlock() {
        return new Counting<>(Ledger::new);
    }

    private static boolean always() {
        return ServerConfig.tuning().statisticsAlways();
    }

    /** Whether anything at all is counted: asked before a question that costs more than this one. */
    public static boolean anywhere() {
        return !COUNTED.isEmpty() || always();
    }

    // ------------------------------------------------------------------ who writes

    /** Where a move is written down at this game time, or null while nobody looks. */
    public @Nullable L open(long time) {
        if (ledger == null && !always()) {
            return null;
        }
        return current(time, null);
    }

    /** The same for a block that is its own source; null on a client and for one that stands in no world. */
    public @Nullable L open(BlockEntity block) {
        if (ledger == null && !always()) {
            return null;
        }
        return block.getLevel() instanceof ServerLevel level ? current(level.getGameTime(), block) : null;
    }

    private @Nullable L current(long time, @Nullable BlockEntity block) {
        if (ledger != null && time > wantedUntil && !always()) {
            forget();
            return null;
        }
        L open = ledger == null ? begin(time, block) : ledger;
        open.at(time);
        return open;
    }

    // ------------------------------------------------------------------ who reads

    /** What is counted, from now on for as long as somebody keeps asking. */
    public L watch(long time) {
        return watch(time, null);
    }

    public L watch(ServerLevel level, BlockEntity block) {
        return watch(level.getGameTime(), block);
    }

    private L watch(long time, @Nullable BlockEntity block) {
        L open = current(time, block);
        if (open == null) {
            open = begin(time, block);
        }
        wantedUntil = time + LEASE;
        return open;
    }

    @SuppressWarnings("unchecked")
    private L begin(long time, @Nullable BlockEntity block) {
        L kept = block == null || AWAY.isEmpty() ? null : (L) AWAY.remove(Away.of(block));
        ledger = kept == null ? make.apply(time) : kept;
        COUNTED.add(this);
        return ledger;
    }

    // ------------------------------------------------------------------ letting go

    private void forget() {
        if (ledger != null) {
            ledger.close();
            ledger = null;
        }
    }

    /** The block's chunk goes away and the block entity with it. A client counts nothing, and its thread stays out of what the server's goes through. */
    public void unloaded(BlockEntity block) {
        if (!(block.getLevel() instanceof ServerLevel)) {
            return;
        }
        if (ledger != null && always()) {
            AWAY.put(Away.of(block), ledger);
            ledger = null;
        }
        forget();
        COUNTED.remove(this);
    }

    /** Once a second: what nobody asked for in time is forgotten also where nothing moves any more. */
    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (COUNTED.isEmpty() || event.getServer().getTickCount() % Ledger.SECOND != 0 || always()) {
            return;
        }
        long time = event.getServer().overworld().getGameTime();
        AWAY.clear();
        COUNTED.removeIf(counting -> {
            // A clock set back must not leave a lease that runs for years.
            boolean over = counting.ledger == null || time > counting.wantedUntil || counting.wantedUntil > time + LEASE;
            if (over) {
                counting.forget();
            }
            return over;
        });
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        COUNTED.forEach(Counting::forget);
        COUNTED.clear();
        AWAY.clear();
    }
}
