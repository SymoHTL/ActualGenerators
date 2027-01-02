package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import org.jetbrains.annotations.Nullable;

/**
 * What the server answers to a press in a window. It is said in the window, on a line that is there anyway,
 * for {@link #TICKS}: the action bar lies behind the window. A player with no such window open hears it there.
 * The place in this list goes over as container data.
 */
public enum WindowAnswer {
    NONE("", "", false),
    EXPORTED("link.answer.exported", "gui.actualgenerators.link.export.done", false),
    IMPORTED("link.answer.imported", "gui.actualgenerators.link.import.done", false),
    IMPORT_BAD("link.answer.import_bad", "gui.actualgenerators.link.import.bad", true),
    TOO_BIG("link.answer.too_big", "gui.actualgenerators.link.too_big", true),
    LOCKED("link.answer.locked", "gui.actualgenerators.link.settings_locked", true),
    LABELS_FULL("link.answer.labels_full", "gui.actualgenerators.link.labels_full", true),
    FILTER_BUSY("link.answer.filter_busy", "gui.actualgenerators.link.filter.busy", true),
    TOO_MANY_EMPTY("picker.answer.too_many_empty", "message.actualgenerators.network.too_many_empty", true),
    CLAIMED("halt.claimed", "gui.actualgenerators.halt.claimed", true),
    LABEL_GONE("link.answer.label_gone", "gui.actualgenerators.link.label_gone", true),
    CHARGE_NEEDS_THEM("flux_vault.charge_needs_them", "gui.actualgenerators.flux_vault.charge_needs_them.why", true),
    NOT_YOURS("picker.answer.not_yours", "message.actualgenerators.network.injector_not_yours", true),
    HEIR_FULL("picker.answer.heir_full", "message.actualgenerators.network.heir_full", true),
    NO_SUCH_PLAYER("picker.answer.no_such_player", "message.actualgenerators.network.no_such_player", true),
    PLAYERS_FULL("picker.answer.players_full", "message.actualgenerators.network.players_full", true),
    /** The same as {@link #FILTER_BUSY} in a machine's window, which has a shorter line for it. */
    SLOT_BUSY("filter_slot.busy", "gui.actualgenerators.link.filter.busy", true);

    /** Three seconds. */
    public static final int TICKS = 60;

    private final String line;
    private final String message;
    private final boolean refusal;

    WindowAnswer(String line, String message, boolean refusal) {
        this.line = "gui.actualgenerators." + line;
        this.message = message;
        this.refusal = refusal;
    }

    /** A window that says answers itself. */
    public interface Holder {
        Shown answers();
    }

    /** Tells the player: in the window they have open, or over the hotbar when it is none that can. */
    public static void tell(Player player, WindowAnswer answer) {
        if (player.containerMenu instanceof Holder window) {
            window.answers().show(answer, player.getServer());
            return;
        }
        player.displayClientMessage(answer.refusal ? answer.whole().withStyle(ChatFormatting.RED) : answer.whole(), true);
    }

    /** The answer on a line of the window, in few words; red where it is a refusal. */
    public PadWindowText.Line line(MachineLayout.Box box) {
        return PadWindowText.line(box, refusal ? PadWindowText.Tone.BAD : PadWindowText.Tone.GOOD, words());
    }

    /** The same few words, for a window that draws its lines itself. */
    MutableComponent words() {
        return Component.translatable(line);
    }

    /** The whole of it, for the line's tooltip. */
    public MutableComponent whole() {
        return this == TOO_MANY_EMPTY ? Component.translatable(message, Numbers.sent(LinkNetworkManager.MOST_EMPTY_NETWORKS))
                : Component.translatable(message);
    }

    /** The answer a window shows right now, kept on the server. */
    public static final class Shown {
        private WindowAnswer answer = NONE;
        private int until;

        void show(WindowAnswer answer, @Nullable MinecraftServer server) {
            this.answer = answer;
            this.until = server == null ? 0 : server.getTickCount() + TICKS;
        }

        /** The answer as a data slot of the window: worked out on the server, told to the client. */
        DataSlot slot(Player viewer) {
            return new DataSlot() {
                private int told;

                @Override
                public int get() {
                    return viewer.level().isClientSide ? told : now(viewer.getServer());
                }

                @Override
                public void set(int value) {
                    told = value;
                }
            };
        }

        /** Its place in the list while it stands, else none's. */
        int now(@Nullable MinecraftServer server) {
            return server != null && server.getTickCount() < until ? answer.ordinal() : NONE.ordinal();
        }
    }

    /** The answer whose place in the list came over; none for a place it does not have. */
    static WindowAnswer byOrdinal(int ordinal) {
        WindowAnswer[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : NONE;
    }
}
