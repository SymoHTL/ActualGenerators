package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.menu.TextWidth;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * How far a network's pads reach: what its Energy Injectors are fitted with.
 *
 * <p>Reach is the network's, never a pad's (Symo, 2026-12-12: "the range is from all the pad's
 * center", "the unbound card should now be the across dimensions and infinite range one yes in
 * the injector"). Every range upgrade doubles it, from {@code baseRange}; a full slot of them is
 * the whole of the network's home dimension, and the Unbound Link Card is every dimension. Of
 * several injectors on one network the best counts ({@link #best}).
 *
 * <p>The one place reach is worked out: the pad's check, its window, the overlay's spheres, the
 * overview and the injector's window all ask this.
 */
public record LinkReach(int upgrades, boolean unbound) {
    public static final LinkReach NONE = new LinkReach(0, false);

    public static final StreamCodec<ByteBuf, LinkReach> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LinkReach::upgrades,
            ByteBufCodecs.BOOL, LinkReach::unbound,
            LinkReach::new);

    public LinkReach {
        upgrades = Math.max(0, upgrades);
    }

    /** Range upgrades an injector takes; a full slot is the whole home dimension. */
    public static int maxUpgrades() {
        return ServerConfig.valueOr(ServerConfig.LINK_MAX_RANGE_UPGRADES, 21);
    }

    /** Blocks from the centre with this many range upgrades: the base, doubled once for each. */
    public static int rangeFor(int upgrades) {
        long base = ServerConfig.valueOr(ServerConfig.LINK_BASE_RANGE, 16);
        // The base is at most thirty million, under 2^25, so 31 doublings stay inside a long.
        return (int) Math.min(Integer.MAX_VALUE, base << Math.clamp(upgrades, 0, 31));
    }

    public int range() {
        return rangeFor(upgrades);
    }

    /** Whether every pad in the home dimension is in reach, however far from the centre. */
    public boolean wholeDimension() {
        return unbound || upgrades >= maxUpgrades();
    }

    /** Whether a pad standing at {@code pad} in {@code dimension} reaches a centre at {@code center} in {@code home}. */
    public boolean reaches(ResourceKey<Level> dimension, Vec3 pad, ResourceKey<Level> home, Vec3 center) {
        if (unbound) {
            return true;
        }
        if (!dimension.equals(home)) {
            return false;
        }
        return wholeDimension() || withinReach(pad, center, range());
    }

    /** The one line of geometry: a pad exactly one range from the centre is in reach, one block further is not. */
    public static boolean withinReach(Vec3 pad, Vec3 center, int range) {
        return pad.distanceToSqr(center) <= (double) range * range;
    }

    /** Two injectors on one network: the most range upgrades, and the card if either has it. */
    public LinkReach best(LinkReach other) {
        return new LinkReach(Math.max(upgrades, other.upgrades), unbound || other.unbound);
    }

    /** "Reach: 256 blocks", "Reach: the whole dimension", "Reach: every dimension". */
    public Component describe() {
        return Component.translatable("gui.actualgenerators.link.range", extent());
    }

    /** How far, without the word for it: "every dimension", "the whole dimension", "4,096 blocks". */
    public Component extent() {
        return unbound ? Component.translatable("gui.actualgenerators.link.reach.every")
                : wholeDimension() ? Component.translatable("gui.actualgenerators.link.reach.dimension")
                : Component.translatable(Counted.key("gui.actualgenerators.link.reach.blocks", range()),
                        TextWidth.number(range()));
    }
}
