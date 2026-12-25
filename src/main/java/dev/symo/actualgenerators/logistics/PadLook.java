package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

/**
 * What a placed pad shows of itself in the world: the channels it does something on, in its
 * ring, and what its actions ask of redstone, in its four corners.
 *
 * <p>Symo, 2026-12-15: "they dont change their texture color like we already discussed?",
 * "redstone settings should change the texture same for if the pad is paused". His picks of
 * 2026-12-16 ({@code design/pad-window.md}): the ring is sixteen pieces and the channels in use
 * share it; "paused and needs redstone signal should be the same", "ignored should be no visual
 * change, needs redstone should be rather bright red in all 4 corners and a dark red when it
 * needs low redstone (we dont switch any texture based on if a redstone signal is applied or
 * smth since that could lead to lag)".
 *
 * <p>So a look is made of SETTINGS only, never of a signal. What a channel carries is the
 * network's to know, so the server works the look out ({@link #of}) and tells its clients with
 * every update of the pad ({@link PadFace#saveForClients}); a client only draws what it was
 * told. One look is one {@code long} on the wire.
 *
 * @param sends    the channels the pad sends on (Out or Push, on a kind the channel carries), a bit each
 * @param receives the channels the pad receives on (In, on a kind the channel carries), a bit each
 * @param corners  what the pad's corners wear
 */
public record PadLook(int sends, int receives, Corners corners) {
    /** A pad that does nothing anywhere and waits for nothing. */
    public static final PadLook NONE = new PadLook(0, 0, Corners.NONE);

    /** The pieces the ring is cut into: one a channel when a pad is on all sixteen. */
    public static final int WEDGES = PadFace.CHANNELS;
    /** The part after the ring's pieces: the plate round the four mounting screws. */
    public static final int CORNERS_PART = WEDGES;
    /** Every part of a pad a tint colours. */
    public static final int PARTS = CORNERS_PART + 1;
    /** Tint indexes a face has to itself; more than {@link #PARTS}, so a part can be added. */
    private static final int ROOM_A_FACE = 32;

    /** The pad's plate ({@code CASING[2]} of the texture script): a part tinted this is not seen. */
    public static final int PLATE = 0x424A58;
    /** The corners of a pad that needs a signal, or is paused. */
    public static final int NEEDS_SIGNAL = 0xFF3A28;
    /** The corners of a pad that needs there to be no signal. */
    public static final int NEEDS_NONE = 0x841A16;
    /** A dye this close to the plate (the sum of the three differences) would read as an empty ring. */
    private static final int TOO_CLOSE = 90;
    /** How far such a dye is taken towards white, in hundredths. */
    private static final int LIFT = 30;

    /** What the four corners say about redstone and the pause. */
    public enum Corners {
        /** Every action that is on ignores redstone. */
        NONE,
        /** An action that is on runs only without a signal. */
        DARK,
        /** An action that is on runs only with a signal, or the pad is paused. */
        BRIGHT;

        private static final Corners[] VALUES = values();

        static Corners of(RedstoneMode mode) {
            return switch (mode) {
                case ALWAYS -> NONE;
                case WITHOUT_SIGNAL -> DARK;
                case WITH_SIGNAL -> BRIGHT;
            };
        }

        Corners or(Corners other) {
            return other.ordinal() > ordinal() ? other : this;
        }
    }

    public PadLook {
        sends &= (1 << PadFace.CHANNELS) - 1;
        receives &= (1 << PadFace.CHANNELS) - 1;
    }

    // ------------------------------------------------------------------ what a pad does

    /** Whether a link sends: Out or Push is on, and the channel carries its kind. The one place this is decided. */
    public static boolean sends(PadChannel link, boolean carried) {
        return carried && (link.extractEnabled() || link.pushEnabled());
    }

    /** Whether a link receives: In is on, and the channel carries its kind. The one place this is decided. */
    public static boolean receives(PadChannel link, boolean carried) {
        return carried && link.insertEnabled();
    }

    /** {@link #sends(PadChannel, boolean)} for a link as the overview window was told of it. */
    static boolean sends(NetworkOverview.Link link, boolean carried) {
        return carried && (link.send() || link.push());
    }

    /** {@link #receives(PadChannel, boolean)} for a link as the overview window was told of it. */
    static boolean receives(NetworkOverview.Link link, boolean carried) {
        return carried && link.receive();
    }

    /**
     * The look of a pad as it is set up right now. Reads what the pad's channels carry, which on a
     * linked pad only the server knows; a client asks {@link PadFace#look()}.
     */
    public static PadLook of(PadFace face) {
        int sends = 0;
        int receives = 0;
        Corners corners = face.paused() ? Corners.BRIGHT : Corners.NONE;
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            int kinds = face.currentKinds(channel);
            if (kinds == 0) {
                continue;
            }
            for (TransferKind kind : TransferKind.all()) {
                if ((kinds & ChannelSettings.bit(kind)) == 0) {
                    continue;
                }
                PadChannel link = face.link(channel, kind);
                if (sends(link, true)) {
                    sends |= 1 << channel;
                }
                if (receives(link, true)) {
                    receives |= 1 << channel;
                }
                // Only an action that is switched on says anything: what an idle one would ask is noise.
                if (link.insertEnabled()) {
                    corners = corners.or(Corners.of(link.redstoneMode(PadAction.IN)));
                }
                if (link.extractEnabled()) {
                    corners = corners.or(Corners.of(link.redstoneMode(PadAction.OUT)));
                }
                if (link.pushEnabled()) {
                    corners = corners.or(Corners.of(link.redstoneMode(PadAction.PUSH)));
                }
            }
        }
        return new PadLook(sends, receives, corners);
    }

    /** The channels the pad does anything on, a bit each. */
    public int channels() {
        return sends | receives;
    }

    public boolean sends(int channel) {
        return (sends & (1 << channel)) != 0;
    }

    public boolean receives(int channel) {
        return (receives & (1 << channel)) != 0;
    }

    // ------------------------------------------------------------------ on the wire

    public long packed() {
        return sends | (long) receives << 16 | (long) corners.ordinal() << 32;
    }

    public static PadLook unpacked(long packed) {
        return new PadLook((int) (packed & 0xFFFF), (int) (packed >> 16 & 0xFFFF),
                Corners.VALUES[Math.floorMod((int) (packed >> 32), Corners.VALUES.length)]);
    }

    // ------------------------------------------------------------------ in the model

    /**
     * The tint index of one part of the pad on one face of its block. Never zero: a block's
     * breaking particles are tinted with index 0, and a pad's are the plate as it is.
     */
    public static int tintIndex(Direction face, int part) {
        return 1 + face.get3DDataValue() * ROOM_A_FACE + part;
    }

    /** The face a tint index belongs to, or null for an index no part has. */
    public static @Nullable Direction faceOf(int tintIndex) {
        int index = tintIndex - 1;
        return index < 0 || index >= Direction.values().length * ROOM_A_FACE || index % ROOM_A_FACE >= PARTS
                ? null : Direction.from3DDataValue(index / ROOM_A_FACE);
    }

    /** The part a tint index belongs to; ask {@link #faceOf} first. */
    public static int partOf(int tintIndex) {
        return (tintIndex - 1) % ROOM_A_FACE;
    }

    /** The texture of a part, as the texture script names it. */
    public static String texture(int part) {
        return part == CORNERS_PART ? "logic_pad_corners" : "logic_pad_wedge_" + part;
    }

    /**
     * The channel whose slice of the ring a piece lies in, or -1 on a pad that is on none. The
     * channels in use share the ring, lowest first, clockwise from the top: one has all of it,
     * two a half each, sixteen a piece each. The one place the ring's rule lives.
     */
    public int wedgeChannel(int wedge) {
        int on = channels();
        int count = Integer.bitCount(on);
        if (count == 0) {
            return -1;
        }
        int nth = Math.floorMod(wedge, WEDGES) * count / WEDGES;
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            if ((on & (1 << channel)) != 0 && nth-- == 0) {
                return channel;
            }
        }
        return -1;
    }

    /** What one part is tinted, as 0xRRGGBB: its channel's colour, a red, or the plate's own for a part not shown. */
    public int tint(int part) {
        if (part == CORNERS_PART) {
            return switch (corners) {
                case NONE -> PLATE;
                case DARK -> NEEDS_NONE;
                case BRIGHT -> NEEDS_SIGNAL;
            };
        }
        int channel = wedgeChannel(part);
        return channel < 0 ? PLATE : ringColour(channel);
    }

    /**
     * A channel's colour on the ring: its dye's own, taken towards white where it would be the
     * plate's (gray dye is the plate's steel to within a shade, and a ring in it read as empty).
     */
    public static int ringColour(int channel) {
        int dye = DyeColor.byId(channel).getTextureDiffuseColor() & 0xFFFFFF;
        int apart = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            apart += Math.abs((dye >> shift & 0xFF) - (PLATE >> shift & 0xFF));
        }
        if (apart >= TOO_CLOSE) {
            return dye;
        }
        int lifted = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int value = dye >> shift & 0xFF;
            lifted |= (value + (255 - value) * LIFT / 100) << shift;
        }
        return lifted;
    }
}
