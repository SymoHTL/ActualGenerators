package dev.symo.actualgenerators.bench;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * How many frames a second the client draws at each place of the showroom. Every {@code /showroom go} is a
 * measurement for a player who then stands still, and {@code /showroom frames} goes to every place in
 * turn: a while for the chunks to be drawn, then five seconds of frames, from the same spot and with the
 * same view each launch, so two launches compare. A row in the log, a line in the chat.
 *
 * <p>The frames come over {@link BenchBridge}, as the bench world's do. spark samples the session
 * beside it and costs the client a little of each figure, the same at every place.
 */
public final class ShowroomFrames {
    /** Ticks for the chunks round a place to come and be built. */
    public static final int SETTLE = 160;
    /** Ticks whose frames are counted. */
    public static final int MEASURE = 100;
    private static final double MOVED = 0.2;
    private static final float TURNED = 1.0F;
    private static final Logger LOGGER = LogUtils.getLogger();

    /** A place by the name the command knows it under, and how a player stands there. */
    public record Stop(String name, double x, double y, double z, float yaw, float pitch) {
        /** Whether somebody still stands and looks as the command put them; the height may settle to the floor. */
        private boolean holds(ServerPlayer player) {
            return Math.abs(player.getX() - x) < MOVED && Math.abs(player.getZ() - z) < MOVED && Math.abs(player.getY() - y) < 1 + MOVED
                    && Math.abs(Mth.wrapDegrees(player.getYRot() - yaw)) < TURNED && Math.abs(player.getXRot() - pitch) < TURNED;
        }
    }

    /** Puts a player at a stop. */
    public interface Going {
        void to(ServerPlayer player, String place);
    }

    private static @Nullable UUID player;
    private static @Nullable Stop stop;
    private static final Deque<Stop> AHEAD = new ArrayDeque<>();
    private static boolean everywhere;
    private static @Nullable Going going;
    /** What is done once every place is through. */
    private static @Nullable Runnable through;
    private static int ticks;

    private ShowroomFrames() {
    }

    /** Somebody has just been put at a place: its frames are counted if they stay as they stand. */
    public static void at(ServerPlayer who, Stop place) {
        forget();
        player = who.getUUID();
        stop = place;
    }

    /** Every place in turn. */
    public static void everywhere(ServerPlayer who, Collection<Stop> places, Going how, Runnable then) {
        forget();
        through = then;
        player = who.getUUID();
        AHEAD.addAll(places);
        everywhere = true;
        going = how;
        next(who);
    }

    /** Forgets what it was at; frames being counted are dropped. */
    public static void forget() {
        if (stop != null && ticks > SETTLE) {
            BenchBridge.close();
        }
        AHEAD.clear();
        player = null;
        stop = null;
        going = null;
        through = null;
        everywhere = false;
        ticks = 0;
    }

    private static void next(ServerPlayer who) {
        ticks = 0;
        stop = AHEAD.poll();
        if (stop == null) {
            Runnable then = through;
            forget();
            if (then != null) {
                who.sendSystemMessage(Component.literal("showroom: that was every place. The rows are in the log, [showroom] frames."));
                then.run();
            }
            return;
        }
        if (going != null) {
            going.to(who, stop.name);
        }
    }

    /** A server tick. Nothing is looked at while nothing is measured. */
    static void tick(MinecraftServer server) {
        if (player != null) {
            tick(server.getPlayerList().getPlayer(player), server.getPlayerList().getViewDistance());
        }
    }

    /** One tick of a measurement; hands back the row of a place that is through, or null. */
    public static @Nullable String tick(@Nullable ServerPlayer who, int distance) {
        if (stop == null) {
            return null;
        }
        if (who == null) {
            forget();
            return null;
        }
        ticks++;
        // Where they were put arrives a tick later; from then on they stand still or it does not count.
        boolean left = ticks > 2 && !stop.holds(who);
        if (left && !everywhere) {
            forget();
            return null;
        }
        if (ticks == SETTLE + 1) {
            BenchBridge.open();
        }
        if (!left && ticks <= SETTLE + MEASURE) {
            return null;
        }
        String row = row(stop.name, ticks > SETTLE ? BenchBridge.close() : null, left, distance, who);
        next(who);
        return row;
    }

    private static String row(String place, BenchBridge.@Nullable Frames frames, boolean left, int distance, ServerPlayer who) {
        List<String> why = new ArrayList<>();
        if (left) {
            why.add("you moved or turned");
        } else if (frames == null || frames.count() == 0) {
            why.add("no frame was drawn");
        } else {
            if (frames.screenOpen()) {
                why.add("a window was open");
            }
            if (frames.paused()) {
                why.add("the game was paused");
            }
            if (frames.unfocused()) {
                why.add("the game was not in front");
            }
        }
        String row;
        if (why.isEmpty()) {
            row = String.format(Locale.ROOT, "[showroom] frames at=%s fps=%.0f frame_ms mean=%.2f worst1pct=%.2f max=%.2f render_ms mean=%.2f"
                            + " window=%dx%d chunks=%d sodium=%b", place, frames.perSecond(), frames.meanMs(), frames.worstPercentMs(),
                    frames.maxMs(), frames.renderMeanMs(), frames.width(), frames.height(), distance, BenchBridge.sodiumDraws);
            who.sendSystemMessage(Component.literal(String.format(Locale.ROOT, "showroom: %s %.0f fps (%.1f ms a frame, the worst hundredth %.1f ms)",
                    place, frames.perSecond(), frames.meanMs(), frames.worstPercentMs())));
        } else {
            row = "[showroom] frames at=" + place + " NOT_RUN " + String.join(", ", why);
            who.sendSystemMessage(Component.literal("showroom: " + place + " not measured: " + String.join(", ", why)));
        }
        LOGGER.info(row);
        return row;
    }
}
