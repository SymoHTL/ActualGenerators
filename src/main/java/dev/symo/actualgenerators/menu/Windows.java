package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.network.WindowLeadsBackPayload;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;

/**
 * Opens our windows, and knows the way back from one that was opened out of another, so that only the innermost one
 * closes, the same way in all of them. Escape and the key in the header's first place both go one window back; only
 * the first of a row closes.
 */
public final class Windows {
    /** What opens the window before again, and the way on from there. */
    private record Way(Consumer<ServerPlayer> again, @Nullable Way above) {
    }

    /** The server's: a window that was opened out of another one. */
    private static final Map<AbstractContainerMenu, Way> WAYS = new WeakHashMap<>();
    /** The client's: the windows the server said lead back. A map of its own, since both sides may live in one game. */
    private static final Set<AbstractContainerMenu> LEAD_BACK = Collections.newSetFromMap(new WeakHashMap<>());

    private Windows() {
    }

    public static void open(ServerPlayer player, MenuProvider provider) {
        open(player, provider, buffer -> {
        });
    }

    /** @param extra what the client's window is made from, after what the provider itself writes */
    public static void open(ServerPlayer player, MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extra) {
        if (player.openMenu(new InPlace(provider), extra).isEmpty()) {
            // The one before is shut on the server by now, and its client was not told.
            player.closeContainer();
        }
    }

    /**
     * Opens a window out of the one the player has open.
     *
     * @param again opens this one again, as it was; where it cannot, the way back ends and everything closes
     * @param opens opens the new one, or does not
     * @return whether it did
     */
    public static boolean openFrom(ServerPlayer player, Consumer<ServerPlayer> again, Consumer<ServerPlayer> opens) {
        return opened(player, opens, new Way(again, WAYS.get(player.containerMenu)));
    }

    /** Opens a window in the place of the one the player has open, with the way back that one has: two add-ons of one store. */
    static void openBeside(ServerPlayer player, Consumer<ServerPlayer> opens) {
        opened(player, opens, WAYS.get(player.containerMenu));
    }

    /** One window back; one that was opened out of none opens another, which leads back to it. */
    static void backOr(ServerPlayer player, Consumer<ServerPlayer> again, Consumer<ServerPlayer> opens) {
        if (WAYS.containsKey(player.containerMenu)) {
            back(player);
        } else {
            openFrom(player, again, opens);
        }
    }

    /** One window back; closes one that was opened out of none. */
    public static void back(ServerPlayer player) {
        Way way = WAYS.get(player.containerMenu);
        if (way == null || !opened(player, way.again, way.above)) {
            player.closeContainer();
        }
    }

    private static boolean opened(ServerPlayer player, Consumer<ServerPlayer> opens, @Nullable Way back) {
        // Many a window is a whole list made anew, and a press or the way back asks for one with a packet of a few bytes.
        if (!Costly.allows(player)) {
            return false;
        }
        AbstractContainerMenu before = player.containerMenu;
        opens.accept(player);
        AbstractContainerMenu now = player.containerMenu;
        if (now == before || now == player.inventoryMenu) {
            return false;
        }
        if (back != null) {
            WAYS.put(now, back);
            PacketDistributor.sendToPlayer(player, new WindowLeadsBackPayload(now.containerId));
        }
        return true;
    }

    /** Opens a block's window again, while the block still stands and the player may set it. */
    static Consumer<ServerPlayer> of(MachineBlockEntity machine) {
        return player -> {
            if (machine instanceof MenuProvider provider && !machine.isRemoved() && machine.mayBeSetBy(player)) {
                open(player, provider);
            }
        };
    }

    /** The same for an add-on, as long as a store counts it. Whoever may touch the block may set it. */
    static Consumer<ServerPlayer> of(StoreAddOnBlockEntity addOn) {
        return player -> {
            if (!addOn.isRemoved() && addOn.store() != null) {
                open(player, addOn);
            }
        };
    }

    /** Opens the window of the pad or the injector there, for a player its network lets in. */
    public static void openAt(ServerPlayer player, LinkedPlace place) {
        PadFace pad = place.pad(player.level());
        EnergyInjectorBlockEntity injector = place.injector(player.level());
        if (pad == null && injector == null || !place.admits(player)) {
            return;
        }
        if (pad != null) {
            open(player, new LogicPadMenu.Opener(pad.host(), pad.direction()), buffer -> LogicPadMenu.writeOpener(buffer, pad.host(), pad.direction()));
        } else {
            open(player, injector);
        }
    }

    // ------------------------------------------------------------------ the client's side

    /** Whether Escape and the back key go to another window. */
    public static boolean leadsBack(AbstractContainerMenu menu) {
        return LEAD_BACK.contains(menu);
    }

    public static void markLeadingBack(AbstractContainerMenu menu) {
        LEAD_BACK.add(menu);
    }

    /**
     * Takes the place of the window before without the client closing that one first: closed, the mouse would jump to the
     * middle of the screen.
     */
    private record InPlace(MenuProvider provider) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return provider.getDisplayName();
        }

        @Override
        public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
            return provider.createMenu(containerId, inventory, player);
        }

        @Override
        public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
            provider.writeClientSideData(menu, buffer);
        }

        @Override
        public boolean shouldTriggerClientSideContainerClosingOnOpen() {
            return false;
        }
    }
}
