package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * A Filter item's window: one list of entries, a row each, and one button that adds one.
 *
 * <p>The list page is the filter read at a glance: each row is the entry's picture and name, its
 * marks (IN, OUT, whether it lets its match through or stops it) and a remove button. <b>Add</b>
 * asks what kind of entry, an item, a tag, a mod or a name, and opens that entry's page; so does a
 * click on a row. The pages are the screen's, over this one menu: the item page is a slot to click
 * the item or fluid into, the entry's data (what used to be NBT) written out with a Match/Ignore
 * switch, and the three switches every entry has, IN, OUT and allow-or-block; the tag, the mod and
 * the name page are the same slot, the same three switches, a box to type into and a list under it.
 * <b>More</b> on each of them is the entry's own numbers and further conditions
 * ({@link FilterTermsLayout}).
 *
 * <p>The slot on the pages is a picture, never an item: nothing is behind it, so no vanilla move
 * path can put a stack into it or take one out. A click on it copies what is on the cursor into
 * the entry instead, left the item, right the fluid (or the chemical) inside it, and travels as a payload, since a
 * slot that is not a slot has no vanilla packet.
 *
 * <p>The filter itself stays in the player's inventory while its window is open, in a slot that
 * is locked so the window cannot be left pointing at whatever landed there next.
 */
public class FilterMenu extends AbstractContainerMenu {
    /** Takes every entry off at once; the list page's bay tab, armed by its first click. */
    public static final int BUTTON_RESET = 1;
    /** Per entry, six buttons. The id carries the entry's index. */
    public static final int BUTTON_ENTRY_BASE = 8;
    public static final int ENTRY_BUTTONS = 6;
    public static final int ENTRY_RECEIVE = 0;
    public static final int ENTRY_SEND = 1;
    /** Whitelist or blacklist, the entry's own. */
    public static final int ENTRY_MODE = 2;
    /** Whether the entry's data has to match. Exact entries only. */
    public static final int ENTRY_MATCH = 3;
    public static final int ENTRY_REMOVE = 4;
    public static final int ENTRY_PUSH = 5;

    public static final int WIDTH = MachineLayout.WIDTH;
    public static final int HEIGHT = 234;
    /** Rows shown at once; the wheel scrolls the rest. */
    public static final int ROWS = 5;
    public static final int ROW_HEIGHT = 20;
    public static final int ROW_Y = 36;

    // ------------------------------------------------------------------ the list page

    public static final MachineLayout.Box TITLE = new MachineLayout.Box("title", 8, 6, 160, 9);
    /** The one button at the top. Clicked, it becomes the four below it. */
    public static final MachineLayout.Box ADD_BUTTON = new MachineLayout.Box("add", 8, 18, 160, 14);
    public static final MachineLayout.Box ADD_ITEM_BUTTON = new MachineLayout.Box("add item", 8, 18, 38, 14);
    public static final MachineLayout.Box ADD_TAG_BUTTON = new MachineLayout.Box("add tag", 48, 18, 38, 14);
    public static final MachineLayout.Box ADD_MOD_BUTTON = new MachineLayout.Box("add mod", 88, 18, 38, 14);
    public static final MachineLayout.Box ADD_NAME_BUTTON = new MachineLayout.Box("add name", 128, 18, 40, 14);
    /** What stands where Add was once the list is full: there is nothing to press then. */
    public static final MachineLayout.Box FULL_LINE = new MachineLayout.Box("full line", 8, 21, 160, 9);
    public static final MachineLayout.Box SCROLLBAR = new MachineLayout.Box("scrollbar", 168, ROW_Y, 4, ROWS * ROW_HEIGHT);
    /** The pad window's Reset tab, the same in the same place: in the bay off the right edge, the list page only. */
    public static final MachineLayout.Box RESET_TAB = new MachineLayout.Box("reset tab", WIDTH, 6, MachineLayout.BAY_WIDTH, 22);
    /** The word over the player's slots, on the list page. */
    public static final MachineLayout.Box INVENTORY_LABEL = new MachineLayout.Box("inventory label", 8, HEIGHT - 94, 160, 9);
    /**
     * What a list with nothing in it says, across its first row. A box of its own: a row's
     * label box ends at the button that removes it, and an empty list has none.
     */
    public static final MachineLayout.Box EMPTY_LINE = new MachineLayout.Box("empty line", 28, ROW_Y + 5, 140, 9);

    private static final int SLOT = 18;
    private static final int PLAYER_INVENTORY_X = 8;
    private static final int PLAYER_INVENTORY_Y = HEIGHT - 82;
    private static final int HOTBAR_Y = HEIGHT - 24;

    // ------------------------------------------------------------------ the entry pages

    public static final MachineLayout.Box ENTRY_TITLE = new MachineLayout.Box("entry title", 8, 6, 160, 9);
    /** The picture slot, at the standard slot size; a click on it writes the cursor into the entry. */
    public static final MachineLayout.Box ENTRY_SLOT = MachineLayout.slotFrame("entry slot", 9, 19);
    public static final MachineLayout.Box ENTRY_NAME = new MachineLayout.Box("entry name", 30, 18, 138, 9);
    /** Item page only: whether the data written below has to match. */
    public static final MachineLayout.Box ENTRY_MATCH_BUTTON = new MachineLayout.Box("entry match", 30, 29, 38, 12);
    /** In the same place on the pages with a name to look for: whether it is looked for in what is written on an item too. */
    public static final MachineLayout.Box ENTRY_WRITTEN_BUTTON = new MachineLayout.Box("entry written", 30, 29, 38, 12);
    public static final MachineLayout.Box ENTRY_RECEIVE_BUTTON = new MachineLayout.Box("entry receive", 69, 29, 16, 12);
    public static final MachineLayout.Box ENTRY_SEND_BUTTON = new MachineLayout.Box("entry send", 86, 29, 20, 12);
    public static final MachineLayout.Box ENTRY_PUSH_BUTTON = new MachineLayout.Box("entry push", 107, 29, 28, 12);
    public static final MachineLayout.Box ENTRY_MODE_BUTTON = new MachineLayout.Box("entry mode", 136, 29, 32, 12);
    /** The item page's data box: the entry's components as text to edit, Apply under it, and what came of the last Apply. */
    public static final MachineLayout.Box ENTRY_DATA = new MachineLayout.Box("entry data", 8, 44, 160, 66);
    public static final MachineLayout.Box ENTRY_APPLY_BUTTON = new MachineLayout.Box("entry apply", 8, 112, 60, 12);
    public static final MachineLayout.Box ENTRY_DATA_STATUS = new MachineLayout.Box("entry data status", 72, 114, 96, 9);
    /** The box to type into of the tag, the mod and the name page. */
    public static final MachineLayout.Box ENTRY_TEXT_BOX = new MachineLayout.Box("entry text box", 8, 44, 160, 12);
    /** Under it, one a row: the tags or the mods to pick from, or what a name fits. Six show; the wheel scrolls. */
    public static final int ENTRY_ROWS = 6;
    private static final int ENTRY_ROW_Y = 58;
    private static final int ENTRY_ROW_HEIGHT = 10;
    public static final MachineLayout.Box ENTRY_BACK_BUTTON = new MachineLayout.Box("entry back", 8, 126, 60, 14);
    /** To the entry's numbers and further conditions; on a page with an entry only. */
    public static final MachineLayout.Box ENTRY_MORE_BUTTON = new MachineLayout.Box("entry more", 70, 126, 36, 14);
    public static final MachineLayout.Box ENTRY_REMOVE_BUTTON = new MachineLayout.Box("entry remove", 108, 126, 60, 14);

    public static int entryButton(int index, int which) {
        return BUTTON_ENTRY_BASE + index * ENTRY_BUTTONS + which;
    }

    // The pieces of a row, as boxes, so the layout test sees each one.

    public static MachineLayout.Box rowIcon(int row) {
        return new MachineLayout.Box("row " + row + " icon", 8, ROW_Y + row * ROW_HEIGHT + 1, 18, 18);
    }

    public static MachineLayout.Box rowLabel(int row) {
        return new MachineLayout.Box("row " + row + " label", 28, ROW_Y + row * ROW_HEIGHT + 1, 122, 9);
    }

    /** Under the name: Allow or Block, and In, Out and Push, lit where the entry counts. */
    public static MachineLayout.Box rowMarks(int row) {
        return new MachineLayout.Box("row " + row + " marks", 28, ROW_Y + row * ROW_HEIGHT + 10, 122, 9);
    }

    public static MachineLayout.Box rowRemove(int row) {
        return new MachineLayout.Box("row " + row + " remove", 152, ROW_Y + row * ROW_HEIGHT + 3, 14, 14);
    }

    /** One line of the list under the box to type into. */
    public static MachineLayout.Box entryRow(int row) {
        return new MachineLayout.Box("entry row " + row, 8, ENTRY_ROW_Y + row * ENTRY_ROW_HEIGHT, 160, ENTRY_ROW_HEIGHT);
    }

    /** The list page with Add closed. */
    public static List<MachineLayout.Box> chrome() {
        return listChrome(List.of(ADD_BUTTON));
    }

    /** The list page with Add open: the four choices in its place. */
    public static List<MachineLayout.Box> addingChrome() {
        return listChrome(List.of(ADD_ITEM_BUTTON, ADD_TAG_BUTTON, ADD_MOD_BUTTON, ADD_NAME_BUTTON));
    }

    /** The list page of a filter that holds no more. */
    public static List<MachineLayout.Box> fullChrome() {
        return listChrome(List.of(FULL_LINE));
    }

    /** The list page with no entry: no rows, no scrollbar, no Reset tab, one line saying so. */
    public static List<MachineLayout.Box> emptyChrome() {
        return new ArrayList<>(List.of(TITLE, ADD_BUTTON, EMPTY_LINE, INVENTORY_LABEL));
    }

    private static List<MachineLayout.Box> listChrome(List<MachineLayout.Box> top) {
        List<MachineLayout.Box> boxes = new ArrayList<>();
        boxes.add(TITLE);
        boxes.addAll(top);
        boxes.add(SCROLLBAR);
        boxes.add(RESET_TAB);
        boxes.add(INVENTORY_LABEL);
        for (int row = 0; row < ROWS; row++) {
            boxes.add(rowIcon(row));
            boxes.add(rowLabel(row));
            boxes.add(rowMarks(row));
            boxes.add(rowRemove(row));
        }
        return boxes;
    }

    public static List<MachineLayout.Box> itemEntryChrome() {
        return new ArrayList<>(List.of(ENTRY_TITLE, ENTRY_SLOT, ENTRY_NAME, ENTRY_MATCH_BUTTON, ENTRY_RECEIVE_BUTTON,
                ENTRY_SEND_BUTTON, ENTRY_PUSH_BUTTON, ENTRY_MODE_BUTTON, ENTRY_DATA, ENTRY_APPLY_BUTTON, ENTRY_DATA_STATUS, ENTRY_BACK_BUTTON,
                ENTRY_MORE_BUTTON, ENTRY_REMOVE_BUTTON));
    }

    /** The tag, the mod and the name page: the name page has the switch, and all three the box and the list. */
    public static List<MachineLayout.Box> listEntryChrome() {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(ENTRY_TITLE, ENTRY_SLOT, ENTRY_NAME, ENTRY_WRITTEN_BUTTON,
                ENTRY_RECEIVE_BUTTON, ENTRY_SEND_BUTTON, ENTRY_PUSH_BUTTON, ENTRY_MODE_BUTTON, ENTRY_TEXT_BOX));
        for (int row = 0; row < ENTRY_ROWS; row++) {
            boxes.add(entryRow(row));
        }
        boxes.add(ENTRY_BACK_BUTTON);
        boxes.add(ENTRY_MORE_BUTTON);
        boxes.add(ENTRY_REMOVE_BUTTON);
        return boxes;
    }

    private final Inventory playerInventory;
    private final int hostSlot;
    /** The tick an entry was last turned down in that the client still shows; -1 when there is none. */
    private int refusedIn = -1;

    public FilterMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readVarInt());
    }

    public FilterMenu(int containerId, Inventory playerInventory, int hostSlot) {
        super(ModMenus.FILTER.get(), containerId);
        this.playerInventory = playerInventory;
        this.hostSlot = hostSlot;
        addPlayerInventory(playerInventory);
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                int index = column + row * 9 + 9;
                addSlot(playerSlot(inventory, index, PLAYER_INVENTORY_X + column * SLOT, PLAYER_INVENTORY_Y + row * SLOT));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(playerSlot(inventory, column, PLAYER_INVENTORY_X + column * SLOT, HOTBAR_Y));
        }
    }

    private Slot playerSlot(Inventory inventory, int index, int x, int y) {
        return index == hostSlot ? new LockedSlot(inventory, index, x, y) : new Slot(inventory, index, x, y);
    }

    // ------------------------------------------------------------------ readouts

    /** The filter this window edits, read back from the inventory each time. */
    public ItemStack filter() {
        ItemStack stack = playerInventory.getItem(hostSlot);
        return stack.getItem() instanceof FilterItem ? stack : ItemStack.EMPTY;
    }

    public FilterContents contents() {
        return FilterItem.contents(filter());
    }

    public FilterContents.Entry entry(int index) {
        return contents().entry(index);
    }

    // ------------------------------------------------------------------ input

    /** Whether another entry has room. */
    public boolean isFull() {
        return contents().size() >= FilterContents.MAX_ENTRIES;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        ItemStack filter = filter();
        if (filter.isEmpty()) {
            return false;
        }
        FilterContents contents = contents();
        if (id == BUTTON_RESET) {
            if (contents.size() == 0) {
                return false;
            }
            FilterItem.setContents(filter, FilterContents.EMPTY);
            return true;
        }
        if (id < BUTTON_ENTRY_BASE) {
            return false;
        }
        int index = (id - BUTTON_ENTRY_BASE) / ENTRY_BUTTONS;
        int which = (id - BUTTON_ENTRY_BASE) % ENTRY_BUTTONS;
        FilterContents.Entry entry = contents.entry(index);
        if (entry.isEmpty()) {
            return false;
        }
        FilterItem.setContents(filter, switch (which) {
            case ENTRY_RECEIVE -> contents.set(index, entry.switched(PadAction.IN));
            case ENTRY_SEND -> contents.set(index, entry.switched(PadAction.OUT));
            case ENTRY_PUSH -> contents.set(index, entry.switched(PadAction.PUSH));
            case ENTRY_MODE -> contents.set(index, entry.withBlacklist(!entry.blacklist()));
            case ENTRY_MATCH -> contents.set(index, entry.withMatchComponents(!entry.matchComponents()));
            default -> contents.remove(index);
        });
        return true;
    }

    /** What a click on the picture slot writes: the item on the cursor, or on a right click the fluid or the chemical inside it. */
    public static FilterContents.Entry entryFor(ItemStack carried, boolean rightClick) {
        if (carried.isEmpty()) {
            return FilterContents.Entry.EMPTY;
        }
        if (rightClick) {
            FluidStack fluid = FilterContents.fluidIn(carried);
            if (!fluid.isEmpty()) {
                return FilterContents.Entry.ofFluid(fluid);
            }
            ResourceLocation chemical = Chemicals.inside(carried);
            if (chemical != null) {
                return FilterContents.Entry.ofChemical(chemical);
            }
        }
        return FilterContents.Entry.ofItem(carried);
    }

    /** Writes one entry onto the filter: in place for an index on the list, at the end for any other. */
    public boolean setEntry(int index, FilterContents.Entry sent) {
        ItemStack filter = filter();
        FilterContents.Entry entry = sent.asSentByAClient(playerInventory.player.registryAccess());
        if (filter.isEmpty() || (entry.isEmpty() && !sent.isEmpty())) {
            return false;
        }
        FilterContents after = contents().set(index, entry);
        if (!entry.isEmpty() && !after.fits(playerInventory.player.registryAccess())) {
            return false;
        }
        FilterItem.setContents(filter, after);
        return true;
    }

    /** An entry was turned down that the client has written on its own Filter: it is told what stands there. */
    public void refused() {
        refusedIn = playerInventory.player.getServer() == null ? -1 : playerInventory.player.getServer().getTickCount();
    }

    /** Once a tick at most, however many were turned down: the whole window is sent again. */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (refusedIn >= 0 && playerInventory.player.getServer() != null && playerInventory.player.getServer().getTickCount() != refusedIn) {
            refusedIn = -1;
            sendAllDataToRemote();
        }
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (!LockedSlot.isSwappedAway(clickType, button, hostSlot)) {
            super.clicked(slotId, button, clickType, player);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // Nothing here takes items, so a shift-click has nowhere to send them.
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return !filter().isEmpty();
    }
}
