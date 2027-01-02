package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.ShownForms;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The Depot's window: everything in its Crates as one list, with a box to search it.
 *
 * <p>A cell is an item with how many of it could be taken out; a metal has one for its ingot, its
 * block and its nugget, which are one amount. A click takes a stack into the hand, a right click
 * half of one, with shift the stack goes into the inventory; whatever is in the hand goes in, one
 * of it with the right button, wherever on the list it is clicked. Shift on an item in the
 * inventory puts it in as well.
 *
 * <p>Where a kind has several forms, a key beside the search turns the list to what pipes and storage systems see ({@link DepotList#choices}).
 */
public class DepotMenu extends StoreMenu<DepotBlockEntity> implements DepotList.Window {
    public static final int HEIGHT = MachineLayout.HEIGHT + 44;

    private static final int DATA_CRATES = STORE_DATA_SIZE;
    private static final int DATA_EMPTY = STORE_DATA_SIZE + 1;
    /** The Crates that make it as dense as it is. */
    private static final int DATA_STANDING = STORE_DATA_SIZE + 2;
    public static final int DATA_SIZE = STORE_DATA_SIZE + 3;

    /** Everything on the cursor goes in. */
    public static final int BUTTON_PUT = SUBCLASS_BUTTON_START;
    /** One of what is on the cursor goes in. */
    public static final int BUTTON_PUT_ONE = SUBCLASS_BUTTON_START + 1;
    /** The first of the cells' numbers: see {@link DepotList#takeButton}. */
    public static final int BUTTON_TAKE = 10_000;
    /** The first of two numbers for each row: its kind is shown to pipes in the next form, or in the one before. */
    public static final int BUTTON_SHOW_AS = 1 << 30;

    /** Why what is on the cursor does not go in. */
    public enum Refusal {
        NONE, FILLED_CRATE, NO_ROOM;

        public Component line() {
            return Component.translatable(this == FILLED_CRATE ? "message.actualgenerators.crate.no_filled_ones"
                    : "gui.actualgenerators.depot.no_room");
        }
    }

    /** How a cell is taken from. */
    public enum Take { STACK, HALF, INTO_INVENTORY }

    public static final int COLUMNS = 8;
    public static final int ROWS = 5;
    public static final MachineLayout.Box SEARCH = new MachineLayout.Box("search box", 8, 23, 160, 12);
    /** The same box where the key that turns the list stands beside it. */
    public static final MachineLayout.Box SEARCH_BESIDE_KEY = new MachineLayout.Box("search box", 8, 23, 146, 12);
    public static final MachineLayout.Box SHOW_AS = new MachineLayout.Box("show as key", 156, 23, 12, 12);
    public static final MachineLayout.Box SCROLL = new MachineLayout.Box("scroll bar", 156, 37, 12, 90);
    private static final MachineLayout.Box CRATES = new MachineLayout.Box("crates line", MachineLayout.TEXT_X, 129, 158, 9);

    /**
     * One kind as the window knows it: its forms, the smallest first, how many of that one there are, what lies beside it
     * in the same Crates and makes no whole one, and the form pipes see it in, or {@link ShownForms#ALL}.
     */
    public record Row(int id, List<ItemStack> forms, long count, ItemStack odd, int shownAs) {
        public Row(int id, List<ItemStack> forms, long count) {
            this(id, forms, count, ItemStack.EMPTY);
        }

        public Row(int id, List<ItemStack> forms, long count, ItemStack odd) {
            this(id, forms, count, odd, ItemFamily.workedWith(forms));
        }

        /** Nothing of it is left. */
        static Row gone(int id) {
            return new Row(id, List.of(), 0);
        }
    }

    /** One item of the list, and how many of it there are. */
    public record Cell(int row, int form, ItemStack stack, long count) {
    }

    private final DepotList list = new DepotList();
    private final DataSlot refused;

    /** Server side: reads live values straight off the Depot. */
    public DepotMenu(int containerId, Inventory playerInventory, DepotBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync, the list in payloads. */
    public DepotMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, DepotBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private DepotMenu(int containerId, Inventory playerInventory, DepotBlockEntity machine, ContainerData data) {
        super(ModMenus.DEPOT.get(), containerId, playerInventory, machine, data);
        refused = addDataSlot(DataSlot.standalone());
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.DEPOT.get();
    }

    @Override
    public int windowHeight() {
        return HEIGHT;
    }

    public int crates() {
        return data.get(DATA_CRATES);
    }

    public int emptyCrates() {
        return data.get(DATA_EMPTY);
    }

    /** Why a click on the list would leave on the cursor what is there; the list says it before the click. */
    @Override
    public Refusal refused() {
        return Refusal.values()[Math.clamp(refused.get(), 0, Refusal.values().length - 1)];
    }

    @Override
    public DepotList list() {
        return list;
    }

    /** Asked once a tick, and only while the player has something on the cursor: one look per Crate of its kind. */
    @Override
    public void broadcastChanges() {
        refused.set(DepotList.refusal(getCarried(), machine).ordinal());
        super.broadcastChanges();
    }

    @Override
    protected int changes() {
        return machine.changes();
    }

    @Override
    protected void send(ServerPlayer player) {
        list.send(player, containerId, machine.stock());
    }

    /** The cells of these kinds, each kind's forms in the order every other window and every door has them. */
    public static List<Cell> cellsOf(Collection<Row> rows) {
        return DepotList.cellsOf(rows);
    }

    // ------------------------------------------------------------------ the window

    public static MachineLayout.Box cellBox(int index) {
        return MachineLayout.slotFrame("cell " + index, 9 + index % COLUMNS * 18, 38 + index / COLUMNS * 18);
    }

    @Override
    public List<MachineLayout.Box> storeChrome() {
        List<MachineLayout.Box> chrome = new ArrayList<>(list.hasForms() ? List.of(SEARCH_BESIDE_KEY, SHOW_AS, SCROLL) : List.of(SEARCH, SCROLL));
        for (int index = 0; index < COLUMNS * ROWS; index++) {
            chrome.add(cellBox(index));
        }
        return chrome;
    }

    @Override
    public List<Line> storeLines() {
        return List.of(togetherLine(sizeFactor() > 1 ? Tone.TEXT : Tone.MUTED));
    }

    @Override
    protected double sizeFactor() {
        return StoreBlockEntity.together(data.get(DATA_STANDING));
    }

    @Override
    protected List<Component> sizeForms() {
        String used = Numbers.grouped(crates() - emptyCrates());
        String all = Numbers.grouped(crates());
        if (sizeFactor() > 1) {
            return List.of(Component.translatable(Counted.key("gui.actualgenerators.depot.together", crates()), used, all, factor(sizeFactor())),
                    Component.literal(used + "/" + all + ": ×" + factor(sizeFactor())));
        }
        return List.of(crates() == 0 ? Component.translatable("gui.actualgenerators.depot.no_crates")
                : Component.translatable(Counted.key("gui.actualgenerators.depot.crates", crates()), used, all));
    }

    @Override
    protected Component sizeWord() {
        return Component.translatable(Counted.key("gui.actualgenerators.depot.used", crates()), Numbers.grouped(crates() - emptyCrates()),
                Numbers.grouped(crates()));
    }

    @Override
    public MachineLayout.Box togetherBox() {
        return CRATES;
    }

    @Override
    protected Component wouldHold(int size, @Nullable StorageRing ring) {
        return machine.roomFor(inside(size), ring).getFirst().wholly();
    }

    // ------------------------------------------------------------------ clicks

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_PUT || id == BUTTON_PUT_ONE) {
            return formed() && shown(DepotList.put(this, machine, id == BUTTON_PUT ? Integer.MAX_VALUE : 1));
        }
        if (id >= BUTTON_SHOW_AS) {
            return formed() && player instanceof ServerPlayer server && Costly.allows(server) && shown(list.showAs(machine, id));
        }
        if (id >= BUTTON_TAKE) {
            return formed() && shown(list.take(this, machine.stock(), player, id));
        }
        return super.clickMenuButton(player, id);
    }

    private boolean shown(boolean moved) {
        if (moved) {
            sendSoon();
        }
        return moved;
    }

    /** Shift on an item of the inventory: into the Crates, as much of it as goes. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (formed()) {
            shown(DepotList.put(slots.get(index), machine));
        }
        // Never "again": what did not go in now has no other place to go.
        return ItemStack.EMPTY;
    }

    /** Live view of the Depot, read by the server and mirrored to the client each tick. */
    private static class MachineData extends StoreData<DepotBlockEntity> {
        MachineData(DepotBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int store(int index) {
            return switch (index) {
                case DATA_CRATES -> machine.stock().crateCount();
                case DATA_EMPTY -> machine.stock().emptyCrates();
                case DATA_STANDING -> machine.stock().standing();
                default -> 0;
            };
        }
    }
}
