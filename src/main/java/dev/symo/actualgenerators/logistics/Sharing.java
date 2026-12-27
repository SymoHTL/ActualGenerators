package dev.symo.actualgenerators.logistics;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

import java.util.List;
import java.util.Locale;

/**
 * Who may use a network besides its owner and the players they invited: nobody, the owner's team,
 * or everybody. A team is another mod's ({@link Teams}); where no mod has any, the choice between
 * is left out and a network somebody once set to it is shown, and kept, as a private one.
 */
public enum Sharing {
    PRIVATE,
    TEAM,
    PUBLIC;

    public static final StreamCodec<ByteBuf, Sharing> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(Sharing::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Sharing::ordinal);

    private static final List<Sharing> ALL = List.of(values());
    private static final List<Sharing> WITHOUT_TEAMS = List.of(PRIVATE, PUBLIC);

    /** What the button goes through, in its order. */
    public static List<Sharing> choices(boolean teams) {
        return teams ? ALL : WITHOUT_TEAMS;
    }

    /** One press of the button: on with a left click, back with a right. */
    public Sharing step(boolean back, boolean teams) {
        List<Sharing> choices = choices(teams);
        return choices.get(Math.floorMod(choices.indexOf(seen(teams)) + (back ? -1 : 1), choices.size()));
    }

    /** What a player is shown: no team network where there are no teams. */
    public Sharing seen(boolean teams) {
        return this == TEAM && !teams ? PRIVATE : this;
    }

    /** The word for it, on the button and in the overview; with {@code .tip} behind it, what it means. */
    public String key() {
        return "gui.actualgenerators.picker.shared." + name().toLowerCase(Locale.ROOT);
    }
}
