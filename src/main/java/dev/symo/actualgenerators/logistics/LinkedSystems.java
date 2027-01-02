package dev.symo.actualgenerators.logistics;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * The storage systems a Config Card can be linked to, as that mod's own wireless terminals are: a class under {@code compat/}
 * says once at start how its mod links something and whom it lets in from where, and nothing here names a mod.
 */
public final class LinkedSystems {
    private static final Map<String, Kind> KINDS = new ConcurrentHashMap<>();
    private static final Logger LOGGER = LogUtils.getLogger();

    private LinkedSystems() {
    }

    /** Whether the system behind a link pays at the moment, or why not. */
    public enum Reach {
        FINE,
        /** Nothing of it stands there any more, or its chunk is not loaded. */
        GONE,
        /** It has no power. */
        OFF,
        /** The player stands too far from everything that reaches out of it. */
        TOO_FAR,
        /** It does not let this player take anything out. */
        NOT_YOURS
    }

    /** @param store the system, for {@link Reach#FINE} */
    public record Answer(Reach reach, @Nullable SystemStore store) {
        public static Answer no(Reach why) {
            return new Answer(why, null);
        }
    }

    /** What there is to say of a card's link that pays nothing: of which mod's system, and why. */
    public record Trouble(String system, Reach why) {
        public static final StreamCodec<FriendlyByteBuf, Trouble> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Trouble::system,
                NeoForgeStreamCodecs.enumCodec(Reach.class), Trouble::why,
                Trouble::new);
    }

    /** One mod's systems. */
    public interface Kind {
        String id();

        /** Whether a card that is used on this block is linked there; asked on a client too. Never for a mod with a slot of its own for that. */
        boolean linksAt(Level level, BlockPos pos);

        /** The system behind the block a card was linked at, for this player where they stand. That block's chunk is loaded. */
        Answer reach(ServerPlayer player, ServerLevel level, BlockPos at);
    }

    /** Asks this mod too, from now on. */
    public static void ask(Kind kind) {
        KINDS.put(kind.id(), kind);
    }

    /** The link a card gets on this block; null for a block no card is linked at. */
    public static @Nullable CardLink at(Level level, BlockPos pos) {
        for (Kind kind : KINDS.values()) {
            try {
                if (kind.linksAt(level, pos)) {
                    return new CardLink(kind.id(), GlobalPos.of(level.dimension(), pos.immutable()));
                }
            } catch (LinkageError moved) {
                leaveOut(kind, moved);
            }
        }
        return null;
    }

    public static Answer reach(ServerPlayer player, CardLink link) {
        Kind kind = KINDS.get(link.system());
        ServerLevel level = player.server.getLevel(link.at().dimension());
        if (kind == null || level == null || !LiveChunks.isThere(level, link.at().pos())) {
            return Answer.no(Reach.GONE);
        }
        try {
            Answer answer = kind.reach(player, level, link.at().pos());
            if (answer.store() != null) {
                SystemStores.prove(answer.store());
            }
            return answer;
        } catch (LinkageError moved) {
            leaveOut(kind, moved);
            return Answer.no(Reach.GONE);
        }
    }

    /** What the window of a linked card has to say of the link; nothing while the system pays, or for a card without one. */
    public static Optional<Trouble> troubleOf(ServerPlayer player, @Nullable CardLink link) {
        return Optional.ofNullable(link).map(one -> new Trouble(one.system(), reach(player, one).reach())).filter(trouble -> trouble.why() != Reach.FINE);
    }

    private static void leaveOut(Kind kind, LinkageError moved) {
        KINDS.remove(kind.id(), kind);
        LOGGER.warn("A Config Card can not be linked to the systems of {}, which lacks something asked of it", kind.id(), moved);
    }

    public static @Nullable CardLink linkOf(ItemStack card) {
        return card.get(ModDataComponents.CARD_LINK.get());
    }

    /**
     * What pays after the player: the system the card is linked to, while it lets them, and else the other one. Asked anew in
     * every tick, as their own terminals ask: the player may walk off while a run goes on.
     */
    public static Supplier<@Nullable SystemStore> payingFor(ServerPlayer player, @Nullable CardLink link, Supplier<@Nullable SystemStore> otherwise) {
        return link == null ? otherwise : new Linked(player, link, otherwise);
    }

    private static final class Linked implements Supplier<@Nullable SystemStore> {
        private final ServerPlayer player;
        private final CardLink link;
        private final Supplier<@Nullable SystemStore> otherwise;
        private int askedAt = -1;
        private @Nullable SystemStore found;

        private Linked(ServerPlayer player, CardLink link, Supplier<@Nullable SystemStore> otherwise) {
            this.player = player;
            this.link = link;
            this.otherwise = otherwise;
        }

        @Override
        public @Nullable SystemStore get() {
            int now = player.server.getTickCount();
            if (now != askedAt) {
                askedAt = now;
                found = reach(player, link).store();
            }
            return found != null ? found : otherwise.get();
        }
    }
}
