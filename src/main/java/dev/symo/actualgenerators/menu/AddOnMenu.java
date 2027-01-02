package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.storage.StoreAddOn;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/**
 * The window of an add-on in a store: the first tab beside it is the store's window, under it a tab for each add-on that
 * store has, this one's lit. It is open as long as the store stands and counts the add-on.
 */
public abstract class AddOnMenu extends AbstractContainerMenu implements HatchWindow, AddOnTabs {
    private static final int DATA_CONTROLLER_LO = 0;
    private static final int DATA_CONTROLLER_HI = 1;
    private static final int DATA_ADD_ONS = 2;
    /** From here on are the values one of them alone has. */
    protected static final int ADD_ON_DATA_SIZE = 3;

    private static final int PLAYER_X = 8;
    /** From the window's lower edge up to the player's slots and to the hotbar. */
    private static final int PLAYER_UP = 82;
    private static final int HOTBAR_UP = 24;

    /** How far past a player's reach the add-on or its store may be. */
    private static final double FARTHER = 4;

    protected final StoreAddOnBlockEntity addOn;
    protected final ContainerData data;

    protected AddOnMenu(MenuType<?> type, int containerId, StoreAddOnBlockEntity addOn, ContainerData data) {
        super(type, containerId);
        this.addOn = addOn;
        this.data = data;
        addDataSlots(data);
    }

    public final StoreAddOnBlockEntity addOn() {
        return addOn;
    }

    /** The player's own slots at the lower left, where every window of this height has them. */
    protected final void addPlayerSlots(Inventory inventory) {
        PlayerSlots.add(this::addSlot, inventory, PLAYER_X, height() - PLAYER_UP, height() - HOTBAR_UP, PlayerSlots.NONE_LOCKED);
    }

    /** What the window is as large as. */
    public abstract int width();

    public abstract int height();

    public final PadWindowText.Line titleLine(Component title) {
        return PadWindowText.line(WindowText.TITLE, PadWindowText.Tone.TEXT, title);
    }

    /** Every line of text in it, as it stands now. */
    public abstract List<PadWindowText.Line> lines();

    /** Every other box it draws, slots aside. */
    protected abstract List<MachineLayout.Box> boxes();

    /** Everything it draws, for the layout test. */
    public final List<MachineLayout.Box> chrome() {
        List<MachineLayout.Box> chrome = new ArrayList<>(List.of(MachineLayout.HEADER_PICTURE, WindowText.TITLE));
        if (formed()) {
            chrome.add(controllerTab());
        }
        addOns().forEach(kind -> chrome.add(addOnTab(kind)));
        chrome.addAll(boxes());
        lines().forEach(line -> chrome.add(line.box()));
        return chrome;
    }

    // ------------------------------------------------------------------ its tabs

    @Override
    public final Block controllerBlock() {
        return BuiltInRegistries.BLOCK.byId(data.get(DATA_CONTROLLER_HI) << 16 | data.get(DATA_CONTROLLER_LO) & 0xFFFF);
    }

    @Override
    public final MachineLayout.Box controllerTab() {
        return new MachineLayout.Box(CONTROLLER_TAB.name(), width(), CONTROLLER_TAB.y(), CONTROLLER_TAB.width(), CONTROLLER_TAB.height());
    }

    @Override
    public final int addOnBits() {
        return data.get(DATA_ADD_ONS);
    }

    @Override
    public final MachineLayout.Box firstAddOnTab() {
        return controllerTab().down(TAB_PITCH);
    }

    @Override
    public final StoreAddOn opened() {
        return addOn.kind();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        StoreBlockEntity store = addOn.store();
        if (id == BUTTON_CONTROLLER) {
            if (store != null && player instanceof ServerPlayer server) {
                // The store may stand across the border of a claim: this is the player's to open, the controller perhaps not.
                if (ConfigCardItem.mayTouch(server, store.getBlockPos(), Direction.UP)) {
                    Windows.backOr(server, Windows.of(addOn), Windows.of(store));
                } else {
                    WindowAnswer.tell(server, WindowAnswer.CLAIMED);
                }
            }
            return true;
        }
        // The tab of the page that is open has nothing to do.
        return id == AddOnTabs.button(addOn.kind()) || AddOnTabs.press(player, store, id, Windows::openBeside);
    }

    /** From wherever it was opened: the add-on itself, or the store it is a part of, which may be fifteen blocks long. */
    @Override
    public final boolean stillValid(Player player) {
        StoreBlockEntity store = addOn.isRemoved() || player.level() != addOn.getLevel() ? null : addOn.store();
        return store != null && (player.canInteractWithBlock(addOn.getBlockPos(), FARTHER) || player.canInteractWithBlock(store.getBlockPos(), FARTHER));
    }

    /** One of the four pieces a long is sent in, the lowest first. */
    protected static int piece(long value, int index) {
        return (short) (value >> 16 * index);
    }

    /** The long whose first piece is there. */
    protected final long whole(int first) {
        long value = 0;
        for (int index = 3; index >= 0; index--) {
            value = value << 16 | data.get(first + index) & 0xFFFF;
        }
        return value;
    }

    /** What the server reads for the window, live. */
    protected static class AddOnData implements ContainerData {
        protected final StoreAddOnBlockEntity addOn;
        private final int size;

        protected AddOnData(StoreAddOnBlockEntity addOn, int size) {
            this.addOn = addOn;
            this.size = size;
        }

        @Override
        public final int get(int index) {
            StoreBlockEntity store = addOn.store();
            int block = BuiltInRegistries.BLOCK.getId(store == null ? Blocks.AIR : store.getBlockState().getBlock());
            return switch (index) {
                case DATA_CONTROLLER_LO -> (short) block;
                case DATA_CONTROLLER_HI -> block >> 16;
                case DATA_ADD_ONS -> AddOnTabs.bitsOf(store);
                default -> store == null ? 0 : own(store, index);
            };
        }

        /** Values of this add-on alone, at indices from {@code ADD_ON_DATA_SIZE} up. */
        protected int own(StoreBlockEntity store, int index) {
            return 0;
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return size;
        }
    }
}
