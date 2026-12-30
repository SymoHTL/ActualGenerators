package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.CarriedClock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;

/**
 * The window of a store: what lies in it, drawn as {@link #storeLines()} in {@link #storeChrome()}'s
 * boxes. It has none of a machine's bars and buttons, for a store does no work; before it stands
 * it has the preview row every controller has, and says what the size on the steppers would hold.
 *
 * <p>What it holds is a list, which no container data carries: a store that changed sends it to
 * whoever has the window open, at most every {@link #SEND_EVERY} ticks, and at once after a click.
 */
public abstract class StoreMenu<T extends StoreBlockEntity> extends MultiblockControllerMenu<T> {
    /** The least time between two lists to one open window. */
    private static final int SEND_EVERY = 10;

    private final Player viewer;
    private boolean sent;
    private int sentChange;
    private long sentAt;
    private boolean soon;

    protected StoreMenu(MenuType<?> type, int containerId, Inventory playerInventory, T machine, ContainerData data) {
        super(type, containerId, playerInventory, machine, data);
        viewer = playerInventory.player;
    }

    // ------------------------------------------------------------------ what it does not have

    @Override
    public final boolean hasEnergyBar() {
        return false;
    }

    // ------------------------------------------------------------------ before it stands

    /** What a cube of this size would hold: the second of the three lines before anything stands. */
    protected abstract Component wouldHold(int size);

    /** What a store of the picked size would hold stands on the Rebuild button as well. */
    @Override
    public List<Component> rebuildHints() {
        List<Component> hints = new ArrayList<>(super.rebuildHints());
        if (rebuildWanted()) {
            hints.add(wouldHold(previewSize(Extent.WIDTH)));
        }
        return hints;
    }

    /** Blocks inside a cube this long. */
    protected static int inside(int size) {
        int inner = Math.max(0, size - 2);
        return inner * inner * inner;
    }

    @Override
    public final List<Component> unformedLines() {
        return List.of(super.unformedLines().getFirst(), wouldHold(previewSize(Extent.WIDTH)),
                Component.translatable("gui.actualgenerators.store.hatches"));
    }

    @Override
    public final List<Component> readoutLines() {
        return formed() ? List.of() : unformedLines();
    }

    // ------------------------------------------------------------------ once it does

    /** How often more all of it holds because it stands together: whole up to a million, then with a letter. */
    protected static String factor(double together) {
        return together < 1_000_000 ? Numbers.multiplier(Math.round(together * 100) / 100.0) : Numbers.scaled(Math.round(together));
    }

    /** Every line of a standing store's window. */
    public abstract List<PadWindowText.Line> storeLines();

    /** Every box of a standing store's window that is not one of its lines. */
    public abstract List<MachineLayout.Box> storeChrome();

    @Override
    public final List<MachineLayout.Box> extraChrome() {
        if (!formed()) {
            return super.extraChrome();
        }
        List<MachineLayout.Box> chrome = new ArrayList<>(super.extraChrome());
        chrome.addAll(storeChrome());
        chrome.add(statisticsTab());
        for (PadWindowText.Line line : storeLines()) {
            chrome.add(line.box());
        }
        return chrome;
    }

    /** A store that does not stand has no doors: nothing goes through it. */
    @Override
    public final boolean hasStatistics() {
        return formed();
    }

    /** Under the Build tab. */
    @Override
    public final MachineLayout.Box statisticsTab() {
        return MachineLayout.STATISTICS_TAB_UNDER_TWO;
    }

    // ------------------------------------------------------------------ the list

    /** A number that is another one after every change of the list. */
    protected int changes() {
        return 0;
    }

    /** Sends the list, or what changed in it, to the one who has the window open. */
    protected void send(ServerPlayer player) {
    }

    /** The list goes with the next look, or with the next tick's where one went in this: a click shows what it did. */
    protected final void sendSoon() {
        soon = true;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer player) || !formed()) {
            return;
        }
        long now = CarriedClock.now(player);
        int change = changes();
        if (!sent || change != sentChange && (soon ? now != sentAt : now - sentAt >= SEND_EVERY)) {
            sent = true;
            soon = false;
            sentChange = change;
            sentAt = now;
            send(player);
        }
    }
}
