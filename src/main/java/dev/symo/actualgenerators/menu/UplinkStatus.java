package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.CarriedClock;
import dev.symo.actualgenerators.item.gear.GearStats;
import dev.symo.actualgenerators.item.gear.Uplink;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * What the Uplink in an item did last, in the window that is open on it: a tool's and the Flux Coupler's. It stands where a machine's
 * window says how the machine is, and each word of it for a second at least, as the reason a machine stands still for does.
 */
public final class UplinkStatus {
    /** An {@link Uplink.State} by its place. */
    private final DataSlot state = DataSlot.standalone();
    private final Player player;
    /** Until when that stands. */
    private long stands;
    /** What was in the item then. */
    private @Nullable Uplink.Fitted fitted;
    /** A look walks every network the player is part of, and a switch can be pressed many times in a tick: the next tick looks again. */
    private final OnceATick looked = new OnceATick();

    /** @param window the window's {@code addDataSlot} */
    UplinkStatus(Consumer<DataSlot> window, Player player) {
        this.player = player;
        window.accept(state);
    }

    /**
     * What a pass would come to now, where the window opens and where the module, the crystal or the switch changed since:
     * the next pass may be a while off, and till then the window spoke of the crystal that had been taken out.
     */
    void looks(ItemStack item) {
        if (!(player instanceof ServerPlayer server)) {
            return;
        }
        Uplink.Fitted now = Uplink.Fitted.of(item);
        if (!now.equals(fitted) && looked.now(server)) {
            fitted = now;
            state.set(Uplink.look(server, item).ordinal());
        }
    }

    /** A pass came to this. */
    void did(Uplink.State came) {
        long now = CarriedClock.now(player);
        if (came.ordinal() != state.get() && now >= stands) {
            state.set(came.ordinal());
            stands = now + MachineBlockEntity.HALT_HOLD_TICKS;
        }
    }

    Uplink.State last() {
        return Uplink.State.byOrdinal(state.get());
    }

    /** Whether it charges, or why it does not; null without an Uplink at work. */
    public static @Nullable MachineMenu.TextLine line(Uplink.State state) {
        if (state == Uplink.State.NOTHING) {
            return null;
        }
        int colour = switch (state) {
            case LOW, NO_CRYSTAL -> MachineMenu.HALT_COLOUR;
            case OUT_OF_RANGE -> MachineMenu.WAITS_COLOUR;
            default -> MachineMenu.WORKS_COLOUR;
        };
        return new MachineMenu.TextLine(MachineLayout.STATUS, says(state, "").copy().withStyle(style -> style.withColor(colour)), true);
    }

    /** The same under the pointer, and what to do about it. */
    public static List<Component> tip(Uplink.State state) {
        return state == Uplink.State.NOTHING ? List.of() : List.of(says(state, ""), says(state, ".help"));
    }

    private static Component says(Uplink.State state, String more) {
        String key = "gui.actualgenerators.gear.uplink." + state.name().toLowerCase(Locale.ROOT) + more;
        return state == Uplink.State.LOW && !more.isEmpty() ? Component.translatable(key, Numbers.sent(GearStats.uplinkLeaves())) : Component.translatable(key);
    }
}
