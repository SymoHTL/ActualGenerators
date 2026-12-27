package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What a tooltip in the world says about a pad block: every pad with its network, and what they do on their channels,
 * {@link #MOST_LINES} lines of that over the whole block and how many more there are.
 */
public record PadSummary(List<Pad> pads, int more) {
    /** As many lines of channels as are read at a glance; a pad with all sixteen in use filled the screen. */
    public static final int MOST_LINES = 6;

    public record Pad(Direction face, @Nullable String network, int signal, boolean paused, List<Line> lines) {
    }

    /** One kind on one channel. {@code sends} is a pad that pushes too, on the pusher's clock rather than its own. */
    public record Line(int channel, TransferKind kind, boolean receives, boolean sends) {
    }

    public static PadSummary of(LogicPadBlockEntity block) {
        List<Pad> pads = new ArrayList<>();
        int said = 0;
        int more = 0;
        for (Direction direction : Direction.values()) {
            PadFace face = block.face(direction);
            if (face == null) {
                continue;
            }
            List<Line> lines = new ArrayList<>();
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                for (TransferKind kind : TransferKind.listed()) {
                    PadChannel link = face.link(channel, kind);
                    if (!link.participates()) {
                        continue;
                    }
                    if (said < MOST_LINES) {
                        said++;
                        lines.add(new Line(channel, kind, link.insertEnabled(), link.extractEnabled() || link.pushEnabled()));
                    } else {
                        more++;
                    }
                }
            }
            pads.add(new Pad(direction, face.isLinked() ? face.networkName() : null, face.signalOut(), face.paused(), lines));
        }
        return new PadSummary(pads, more);
    }
}
