package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.storage.StoreAddOn;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * A window with a tab for each kind of add-on its store has: the store's own, and the windows of its add-ons, which
 * stand beside one another.
 */
public interface AddOnTabs {
    /** Past the tab of a hatch's controller; one id a kind. */
    int BUTTON_ADD_ON = HatchWindow.BUTTON_CONTROLLER + 10;
    int TAB_PITCH = 24;

    /** The kinds the store has, a bit each. */
    int addOnBits();

    /** Where the first of the tabs stands. */
    MachineLayout.Box firstAddOnTab();

    /** The add-on this is the window of, or null in the store's own. */
    default @Nullable StoreAddOn opened() {
        return null;
    }

    /** Those there is a tab for, from the top down. */
    default List<StoreAddOn> addOns() {
        return Arrays.stream(StoreAddOn.values()).filter(kind -> (addOnBits() & 1 << kind.ordinal()) != 0).toList();
    }

    default MachineLayout.Box addOnTab(StoreAddOn kind) {
        MachineLayout.Box first = firstAddOnTab();
        return new MachineLayout.Box(kind.id() + " tab", first.x(), first.y() + Math.max(0, addOns().indexOf(kind)) * TAB_PITCH, first.width(), first.height());
    }

    /** The one whose tab is there, or null. */
    default @Nullable StoreAddOn addOnAt(double x, double y) {
        for (StoreAddOn kind : addOns()) {
            MachineLayout.Box tab = addOnTab(kind);
            if (x >= tab.x() && x < tab.x() + tab.width() && y >= tab.y() && y < tab.y() + tab.height()) {
                return kind;
            }
        }
        return null;
    }

    static int button(StoreAddOn kind) {
        return BUTTON_ADD_ON + kind.ordinal();
    }

    static Icons.Icon icon(StoreAddOn kind) {
        return switch (kind) {
            case COMPRESSION -> Icons.COMPRESSION;
            case VOID -> Icons.VOID;
            case CRAFTING -> Icons.CRAFTING;
        };
    }

    static int bitsOf(@Nullable StoreBlockEntity store) {
        int bits = 0;
        for (StoreAddOn kind : StoreAddOn.values()) {
            if (store != null && store.has(kind)) {
                bits |= 1 << kind.ordinal();
            }
        }
        return bits;
    }

    /**
     * The press of a tab.
     *
     * @param opens what opens the window of one: out of the one that is open, or in its place
     * @return whether the id is a tab's
     */
    static boolean press(Player player, @Nullable StoreBlockEntity store, int id, BiConsumer<ServerPlayer, Consumer<ServerPlayer>> opens) {
        int kind = id - BUTTON_ADD_ON;
        if (kind < 0 || kind >= StoreAddOn.values().length) {
            return false;
        }
        BlockPos at = store == null ? null : store.placeOf(StoreAddOn.values()[kind]);
        if (player instanceof ServerPlayer server && at != null && server.level().getBlockEntity(at) instanceof StoreAddOnBlockEntity addOn) {
            // The store may stand across the border of a claim: the one is the player's to open, the other perhaps not.
            if (ConfigCardItem.mayTouch(server, at, Direction.UP)) {
                opens.accept(server, Windows.of(addOn));
            } else {
                WindowAnswer.tell(server, WindowAnswer.CLAIMED);
            }
        }
        return true;
    }
}
