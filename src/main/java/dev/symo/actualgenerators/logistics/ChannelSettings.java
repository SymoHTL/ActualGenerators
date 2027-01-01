package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/**
 * What a channel is, network-wide: its name, and how many pads have a card of each kind on for it.
 *
 * <p>Nobody sets what a channel carries: a kind is on it exactly while one of the network's pads has In, Out
 * or Push on for it there, and there is no switch of its own for that. How a send is spread across the pads
 * taking it is not the channel's either: it is each sending pad's own
 * ({@link PadChannel#distribution(PadAction)}).
 */
public final class ChannelSettings {
    private static final String KEY_KINDS = "Kinds";
    /** The shape written when a channel carried one kind: its ordinal, or -1 for none. */
    private static final String KEY_LEGACY_KIND = "Kind";
    private static final String KEY_NAME = "Name";

    /** A channel's name is typed once for the whole network; the window cuts what does not fit. */
    public static final int MAX_NAME_LENGTH = 16;

    /** Every kind at once. */
    public static final int ALL_KINDS = (1 << TransferKind.all().length) - 1;

    /**
     * What a pad and its settings write where a save of before 2026-12-28 says which kinds were switched on for each
     * channel. Nobody switches one any more, so for a version that asks every kind is on; and no such save could hold it.
     */
    private static final byte NO_SWITCH = -1;

    /** A channel nobody has set anything on, for whoever only looks: a network has sixteen and uses one or two. */
    static final ChannelSettings BLANK = new ChannelSettings();

    /** How many pads have a card of a kind on, by ordinal. */
    private final int[] pads = new int[TransferKind.all().length];
    /** The kinds with a pad, one bit per kind: {@link #pads} as it is asked for in every pass. */
    private int kinds;
    /**
     * From a save whose pads were not on record with their cards: the kinds a player had switched on for the channel.
     * They stand beside what is known until each of those pads was loaded once.
     */
    private int before;
    /** What the network calls this channel; empty shows the dye's name. */
    private String name = "";
    /** The pads sending on it by kind, out of the loaded ones, each list kept until a pad changes; made as the first is asked for. */
    private @Nullable Senders @Nullable [] senders;
    /** The pads that take from it by kind, out of the loaded ones and kept as long as the senders: each sender sorts them for itself. */
    private @Nullable List<PadFace> @Nullable [] takers;

    public static int bit(TransferKind kind) {
        return 1 << kind.ordinal();
    }

    static byte[] noSwitches() {
        byte[] none = new byte[PadFace.CHANNELS];
        Arrays.fill(none, NO_SWITCH);
        return none;
    }

    /**
     * The kinds that were switched on by channel, a bit a kind, where the tag is of a version that had such switches;
     * null for one of this version, and for one that says nothing of them.
     */
    static byte @Nullable [] switches(CompoundTag tag, String key) {
        byte[] kinds = tag.getByteArray(key);
        return kinds.length == 0 || kinds[0] == NO_SWITCH ? null : Arrays.copyOf(kinds, PadFace.CHANNELS);
    }

    /** The kinds this channel carries, one bit per kind by ordinal; zero is nothing. */
    public int kinds() {
        return kinds | before;
    }

    public boolean carries(TransferKind kind) {
        return (kinds() & bit(kind)) != 0;
    }

    public boolean carriesAnything() {
        return kinds() != 0;
    }

    /** One pad's cards of this channel, a bit per kind, come ({@code by} 1) or go ({@code by} -1). */
    void count(int cards, int by) {
        for (int kind = 0; kind < pads.length; kind++) {
            if ((cards & 1 << kind) != 0) {
                pads[kind] += by;
                kinds = pads[kind] > 0 ? kinds | 1 << kind : kinds & ~(1 << kind);
            }
        }
    }

    @Nullable Senders senders(TransferKind kind) {
        return senders == null ? null : senders[kind.ordinal()];
    }

    void setSenders(TransferKind kind, Senders pads) {
        if (senders == null) {
            senders = new Senders[TransferKind.all().length];
        }
        senders[kind.ordinal()] = pads;
    }

    @Nullable List<PadFace> takers(TransferKind kind) {
        return takers == null ? null : takers[kind.ordinal()];
    }

    @SuppressWarnings("unchecked")
    void setTakers(TransferKind kind, List<PadFace> pads) {
        if (takers == null) {
            takers = new List[TransferKind.all().length];
        }
        takers[kind.ordinal()] = pads;
    }

    /** What a pad is set to has changed: who sends and who takes is asked of the pads anew. */
    void forgetPads() {
        senders = null;
        takers = null;
    }

    void forgetPads(TransferKind kind) {
        if (senders != null) {
            senders[kind.ordinal()] = null;
        }
        if (takers != null) {
            takers[kind.ordinal()] = null;
        }
    }

    /** What an older save let the channel carry, for the pads it does not know the cards of. */
    int before() {
        return before;
    }

    void forgetBefore() {
        before = 0;
    }

    public String name() {
        return name;
    }

    public void setName(@Nullable String name) {
        this.name = cleanName(name);
    }

    /** No formatting codes, no edge spaces, at most {@link #MAX_NAME_LENGTH} characters. */
    public static String cleanName(@Nullable String name) {
        return WrittenName.of(name, MAX_NAME_LENGTH);
    }

    /** @param known whether every pad's cards are on record; as long as they are not, what the older save said is kept as it was */
    public CompoundTag save(boolean known) {
        CompoundTag tag = new CompoundTag();
        if (!name.isEmpty()) {
            tag.putString(KEY_NAME, name);
        }
        tag.putByte(KEY_KINDS, (byte) (known ? kinds : before));
        return tag;
    }

    /** Null where it says nothing: a save writes all sixteen. */
    @Nullable ChannelSettings orNull() {
        return kinds() == 0 && name.isEmpty() ? null : this;
    }

    public static ChannelSettings load(CompoundTag tag) {
        ChannelSettings settings = new ChannelSettings();
        settings.setName(tag.getString(KEY_NAME));
        if (tag.contains(KEY_KINDS, Tag.TAG_BYTE)) {
            settings.before = tag.getByte(KEY_KINDS) & ALL_KINDS;
        } else if (tag.contains(KEY_LEGACY_KIND, Tag.TAG_BYTE) && tag.getByte(KEY_LEGACY_KIND) >= 0) {
            settings.before = bit(TransferKind.byOrdinal(tag.getByte(KEY_LEGACY_KIND)));
        }
        return settings;
    }
}
