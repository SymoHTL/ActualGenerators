package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/**
 * What a channel is, network-wide: its name and the kinds of thing it carries.
 *
 * <p>XNet's shape, widened: a channel carries any set of items, fluids and energy, and every pad
 * on the network sees the same set for the same colour, so "lime is lava and power" means the
 * same thing at both ends. A channel with no kind yet carries nothing, and says so. How a send
 * is spread across the pads taking it is not the channel's: it is each sending pad's own
 * ({@link PadChannel#distribution()}).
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

    /** One bit per kind, by ordinal. */
    private int kinds;
    /** What the network calls this channel; empty shows the dye's name. */
    private String name = "";

    public ChannelSettings() {
    }

    public ChannelSettings(@Nullable TransferKind kind) {
        this();
        if (kind != null) {
            setCarries(kind, true);
        }
    }

    public static int bit(TransferKind kind) {
        return 1 << kind.ordinal();
    }

    /** The kinds this channel carries, one bit per kind by ordinal; zero is nothing. */
    public int kinds() {
        return kinds;
    }

    public boolean carries(TransferKind kind) {
        return (kinds & bit(kind)) != 0;
    }

    public boolean carriesAnything() {
        return kinds != 0;
    }

    public void setKinds(int kinds) {
        this.kinds = kinds & ALL_KINDS;
    }

    public void setCarries(TransferKind kind, boolean on) {
        kinds = on ? kinds | bit(kind) : kinds & ~bit(kind);
    }

    public String name() {
        return name;
    }

    public void setName(@Nullable String name) {
        this.name = cleanName(name);
    }

    /** No formatting codes, no edge spaces, at most {@link #MAX_NAME_LENGTH} characters. */
    public static String cleanName(@Nullable String name) {
        String clean = name == null ? null : ChatFormatting.stripFormatting(name);
        clean = clean == null ? "" : clean.strip();
        return clean.length() > MAX_NAME_LENGTH ? clean.substring(0, MAX_NAME_LENGTH).strip() : clean;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (!name.isEmpty()) {
            tag.putString(KEY_NAME, name);
        }
        tag.putByte(KEY_KINDS, (byte) kinds);
        return tag;
    }

    public static ChannelSettings load(CompoundTag tag) {
        ChannelSettings settings = new ChannelSettings();
        settings.setName(tag.getString(KEY_NAME));
        if (tag.contains(KEY_KINDS, Tag.TAG_BYTE)) {
            settings.setKinds(tag.getByte(KEY_KINDS));
        } else if (tag.contains(KEY_LEGACY_KIND, Tag.TAG_BYTE) && tag.getByte(KEY_LEGACY_KIND) >= 0) {
            settings.setCarries(TransferKind.byOrdinal(tag.getByte(KEY_LEGACY_KIND)), true);
        }
        return settings;
    }
}
