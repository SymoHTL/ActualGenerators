package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A Filter item's window: the entries, a row each, and beside them the one that is open.
 *
 * <p>The list is the filter read at a glance: each row is the entry's picture and name, whether it lets its match
 * through or stops it, an arrow for each thing it counts for, its numbers, and a cross that removes it. A click on a
 * row opens the entry at the right, where its switches and its own Keep and Amount are; with none open the five ways to
 * add one stand there: an item, a tag, a mod, a name or a mob ({@link Way}). Three things take the list's place while they are open, since
 * they need its width: what there is to <b>pick</b> from for a tag, a mod, a name or a mob, an item's <b>data</b> as text,
 * and the further conditions under <b>More</b> ({@link FilterTermsLayout}). Which of them is open is the screen's
 * matter, over this one menu.
 *
 * <p>The slot of an open entry is a picture, never an item: nothing is behind it, so no vanilla move
 * path can put a stack into it or take one out. A click on it copies what is on the cursor into
 * the entry instead, left the item, right the fluid (or the chemical) inside it, and travels as a payload, since a
 * slot that is not a slot has no vanilla packet.
 *
 * <p>A filter in the player's inventory stays there while its window is open, in a slot that is locked so the window
 * cannot be left pointing at whatever landed there next. One in a block (a pad, a hatch or a machine that works on the
 * world) is opened from the block's window and stays in the block: this window writes it back as a hand puts it in, and
 * closes when another one lies there.
 */
public class FilterMenu extends AbstractContainerMenu implements SecondPress.Asks, WindowAnswer.Holder {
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
    /** What the screen writes into an entry itself and is no button of the server's ({@link #turned}). */
    public static final int PRESS_WRITTEN = -11;
    public static final int PRESS_ENCHANTED = PRESS_WRITTEN - 1;
    public static final int PRESS_ENCHANTED_BACK = PRESS_WRITTEN - 2;

    /** How an entry is added. A mob becomes an entry for its egg, or for its id where it has none, so it is no kind of entry. */
    public enum Way {
        ITEM, TAG, MOD, NAME, MOB;

        /** By which an entry of that kind is added and opened. */
        public static Way of(FilterContents.Kind kind) {
            return switch (kind) {
                case TAG -> TAG;
                case MOD -> MOD;
                case NAME -> NAME;
                case EXACT, DAMAGED, ENCHANTED -> ITEM;
            };
        }
    }

    public static final int WIDTH = 296;
    public static final int HEIGHT = 240;

    // ------------------------------------------------------------------ the grounds

    /** Under the entries, and under what is picked from or written while that is open. */
    public static final MachineLayout.Box LIST_GLASS = new MachineLayout.Box("list's glass", 5, 25, 168, 128);
    /** Under the open entry; with none open, under the ways to add one. */
    public static final MachineLayout.Box ENTRY_GLASS = new MachineLayout.Box("entry's glass", 176, 25, 115, 211);
    public static final MachineLayout.Box PLAYER_GLASS = new MachineLayout.Box("player's glass", 5, 155, 168, 81);

    // ------------------------------------------------------------------ the header and the ear

    public static final MachineLayout.Box TITLE = new MachineLayout.Box("title", 27, 8, 152, 9);
    /** While an entry is open: closes it for the ways to add one, which stand there otherwise. */
    public static final MachineLayout.Box ADD_BUTTON = new MachineLayout.Box("add", 180, 5, 107, 14);
    /** The pad window's Reset tab, the same in the same place: in the bay off the right edge. */
    public static final MachineLayout.Box RESET_TAB = new MachineLayout.Box("reset tab", WIDTH, 6, MachineLayout.BAY_WIDTH, 22);

    // ------------------------------------------------------------------ the list

    /** Rows shown at once; the wheel scrolls the rest. */
    public static final int ROWS = 6;
    public static final int ROW_HEIGHT = 20;
    public static final int ROW_Y = 29;
    public static final MachineLayout.Box SCROLLBAR = new MachineLayout.Box("scrollbar", 167, ROW_Y, 4, ROWS * ROW_HEIGHT - 1);
    /** What a list with nothing in it says. */
    public static final MachineLayout.Box EMPTY_LINE = new MachineLayout.Box("empty line", 9, 84, 160, 9);

    // ------------------------------------------------------------------ with no entry open: the five ways to add one

    public static final MachineLayout.Box ADD_TITLE = new MachineLayout.Box("add title", 180, 31, 107, 9);
    public static final MachineLayout.Box ADD_ITEM_BUTTON = new MachineLayout.Box("add item", 180, 45, 107, 22);
    public static final MachineLayout.Box ADD_TAG_BUTTON = new MachineLayout.Box("add tag", 180, 70, 107, 22);
    public static final MachineLayout.Box ADD_MOD_BUTTON = new MachineLayout.Box("add mod", 180, 95, 107, 22);
    public static final MachineLayout.Box ADD_NAME_BUTTON = new MachineLayout.Box("add name", 180, 120, 107, 22);
    public static final MachineLayout.Box ADD_MOB_BUTTON = new MachineLayout.Box("add mob", 180, 145, 107, 22);
    /** What stands where they were once the list is full: there is nothing to press then. */
    public static final MachineLayout.Box FULL_LINE = new MachineLayout.Box("full line", 180, 45, 107, 9);
    /** Under them: what a click on a row does. */
    private static final int HINT_Y = 212;

    private static final int PLAYER_INVENTORY_X = 9;
    private static final int PLAYER_INVENTORY_Y = 158;
    private static final int HOTBAR_Y = 216;

    // ------------------------------------------------------------------ the open entry

    /** The picture slot, at the standard slot size; a click on it writes the cursor into the entry. */
    public static final MachineLayout.Box ENTRY_SLOT = MachineLayout.slotFrame("entry slot", 181, 30);
    public static final MachineLayout.Box ENTRY_TITLE = new MachineLayout.Box("entry title", 201, 29, 86, 9);
    public static final MachineLayout.Box ENTRY_NAME = new MachineLayout.Box("entry name", 201, 39, 86, 9);
    public static final MachineLayout.Box ENTRY_RECEIVE_BUTTON = new MachineLayout.Box("entry receive", 180, 52, 28, 14);
    public static final MachineLayout.Box ENTRY_SEND_BUTTON = new MachineLayout.Box("entry send", 209, 52, 34, 14);
    public static final MachineLayout.Box ENTRY_PUSH_BUTTON = new MachineLayout.Box("entry push", 244, 52, 43, 14);
    public static final MachineLayout.Box ENTRY_MODE_BUTTON = new MachineLayout.Box("entry mode", 180, 68, 53, 14);
    /** A single item or fluid only: whether its data has to match. */
    public static final MachineLayout.Box ENTRY_MATCH_BUTTON = new MachineLayout.Box("entry match", 234, 68, 53, 14);
    /** In the same place for an entry that asks for a name: whether it is looked for in what is written on an item too. */
    public static final MachineLayout.Box ENTRY_WRITTEN_BUTTON = new MachineLayout.Box("entry written", 234, 68, 53, 14);
    /** What a tag, a mod or a name entry stands for. A click opens what there is to pick from. */
    public static final MachineLayout.Box ENTRY_KEY_BUTTON = new MachineLayout.Box("entry key", 180, 86, 107, 14);
    /** In the same place for a single item or fluid: its data, to read and to write. */
    public static final MachineLayout.Box ENTRY_DATA_BUTTON = new MachineLayout.Box("entry data", 180, 86, 107, 14);
    /** To the entry's further conditions. Under it, what is set there. */
    public static final MachineLayout.Box ENTRY_MORE_BUTTON = new MachineLayout.Box("entry more", 180, 142, 107, 14);
    public static final int SAID_ROWS = 5;
    public static final MachineLayout.Box ENTRY_REMOVE_BUTTON = new MachineLayout.Box("entry remove", 180, 219, 107, 14);

    // ------------------------------------------------------------------ over the list: a tag, a mod or a name, the data, the conditions

    /** The box to type a tag, a mod or a name into. */
    public static final MachineLayout.Box PICK_BOX = new MachineLayout.Box("pick box", 8, 29, 163, 14);
    /** Under it, one a row: the tags or the mods to pick from, or what a name fits. The wheel scrolls. */
    public static final int PICK_ROWS = 8;
    private static final int PICK_ROW_Y = 46;
    private static final int PICK_ROW_HEIGHT = 13;
    /** A mob's row is as high as its egg. */
    public static final int MOB_ROWS = 6;
    private static final int MOB_ROW_HEIGHT = 17;
    public static final MachineLayout.Box PICK_BAR = new MachineLayout.Box("pick scrollbar", 167, PICK_ROW_Y, 4, PICK_ROWS * PICK_ROW_HEIGHT - 1);
    /** The entry's components as text to edit, Apply under it, and what came of the last Apply. */
    public static final MachineLayout.Box DATA_BOX = new MachineLayout.Box("data box", 8, 28, 156, 104);
    public static final MachineLayout.Box DATA_BAR = new MachineLayout.Box("data scrollbar", 166, 28, 5, 104);
    public static final MachineLayout.Box DATA_APPLY_BUTTON = new MachineLayout.Box("data apply", 8, 135, 60, 14);
    public static final MachineLayout.Box DATA_STATUS = new MachineLayout.Box("data status", 72, 138, 98, 9);
    public static final MachineLayout.Box TERMS_TITLE = new MachineLayout.Box("conditions title", 10, 31, 158, 9);

    public static int entryButton(int index, int which) {
        return BUTTON_ENTRY_BASE + index * ENTRY_BUTTONS + which;
    }

    // The pieces of a row, as boxes, so the layout test sees each one.

    /** The whole row, a key that opens its entry; the pieces below stand on it. */
    public static MachineLayout.Box row(int row) {
        return new MachineLayout.Box("row " + row, 8, ROW_Y + row * ROW_HEIGHT, 157, ROW_HEIGHT - 1);
    }

    /** Green for an entry that lets through, red for one that stops: a line down the row's left edge. */
    public static MachineLayout.Box rowBar(int row) {
        return new MachineLayout.Box("row " + row + " bar", 9, ROW_Y + row * ROW_HEIGHT + 1, 2, ROW_HEIGHT - 3);
    }

    public static MachineLayout.Box rowIcon(int row) {
        return new MachineLayout.Box("row " + row + " icon", 12, ROW_Y + row * ROW_HEIGHT + 1, 18, 17);
    }

    public static MachineLayout.Box rowLabel(int row) {
        return new MachineLayout.Box("row " + row + " label", 32, ROW_Y + row * ROW_HEIGHT + 2, 116, 8);
    }

    /** Under the name: Allow or Block, an arrow for each of In, Out and Push it counts for, and what else it says. */
    public static MachineLayout.Box rowMarks(int row) {
        return new MachineLayout.Box("row " + row + " marks", 32, ROW_Y + row * ROW_HEIGHT + 10, 116, 8);
    }

    public static MachineLayout.Box rowRemove(int row) {
        return new MachineLayout.Box("row " + row + " remove", 150, ROW_Y + row * ROW_HEIGHT + 3, 13, 13);
    }

    /** One line of what there is to pick from. */
    public static MachineLayout.Box pickRow(int row) {
        return new MachineLayout.Box("pick row " + row, 8, PICK_ROW_Y + row * PICK_ROW_HEIGHT, 157, PICK_ROW_HEIGHT - 1);
    }

    /** One mob to pick from, its egg before its name. */
    public static MachineLayout.Box mobRow(int row) {
        return new MachineLayout.Box("mob row " + row, 8, PICK_ROW_Y + row * MOB_ROW_HEIGHT, 157, MOB_ROW_HEIGHT - 1);
    }

    /** One line of what an entry with nothing in it yet asks for, and of the hint under the ways to add one. */
    public static MachineLayout.Box hint(int line, boolean ofAnEntry) {
        return new MachineLayout.Box("hint " + line, 180, (ofAnEntry ? 54 : HINT_Y) + line * 10, 107, 9);
    }

    /** One line of what is set under More, for an entry that is open. */
    public static MachineLayout.Box said(int line) {
        return new MachineLayout.Box("said " + line, 182, 160 + line * 11, 105, 9);
    }

    // ------------------------------------------------------------------ what is there in which state, for the layout tests

    /** With no entry open: the list, and the five ways to add one. */
    public static List<MachineLayout.Box> chrome() {
        List<MachineLayout.Box> boxes = listChrome();
        boxes.addAll(List.of(ADD_TITLE, ADD_ITEM_BUTTON, ADD_TAG_BUTTON, ADD_MOD_BUTTON, ADD_NAME_BUTTON, ADD_MOB_BUTTON, hint(0, false), hint(1, false)));
        return boxes;
    }

    /** A filter that holds no more. */
    public static List<MachineLayout.Box> fullChrome() {
        List<MachineLayout.Box> boxes = listChrome();
        boxes.addAll(List.of(ADD_TITLE, FULL_LINE, hint(0, false), hint(1, false)));
        return boxes;
    }

    /** With no entry on it: no rows, no scrollbar, no Reset tab, one line saying so. */
    public static List<MachineLayout.Box> emptyChrome() {
        return new ArrayList<>(List.of(MachineLayout.WIDE_HEADER_PICTURE, TITLE, EMPTY_LINE, ADD_TITLE, ADD_ITEM_BUTTON, ADD_TAG_BUTTON,
                ADD_MOD_BUTTON, ADD_NAME_BUTTON, ADD_MOB_BUTTON));
    }

    /** Beside the list, an open entry with everything it has; an empty one is new, with nothing written into it yet. */
    public static List<MachineLayout.Box> entryChrome(FilterContents.Entry entry) {
        List<MachineLayout.Box> boxes = listChrome();
        boxes.addAll(openEntry(entry));
        return boxes;
    }

    /** The open entry with one of the three that stand in the list's place while they are open. */
    public static List<MachineLayout.Box> pickingChrome(FilterContents.Entry entry) {
        List<MachineLayout.Box> boxes = headChrome();
        boxes.addAll(openEntry(entry));
        boxes.addAll(List.of(PICK_BOX, PICK_BAR));
        for (int row = 0; row < PICK_ROWS; row++) {
            boxes.add(pickRow(row));
        }
        return boxes;
    }

    /** A new entry with the mobs to pick from. */
    public static List<MachineLayout.Box> mobChrome() {
        List<MachineLayout.Box> boxes = headChrome();
        boxes.addAll(openEntry(FilterContents.Entry.EMPTY));
        boxes.addAll(List.of(PICK_BOX, PICK_BAR));
        for (int row = 0; row < MOB_ROWS; row++) {
            boxes.add(mobRow(row));
        }
        return boxes;
    }

    public static List<MachineLayout.Box> dataChrome(FilterContents.Entry entry) {
        List<MachineLayout.Box> boxes = headChrome();
        boxes.addAll(openEntry(entry));
        boxes.addAll(List.of(DATA_BOX, DATA_BAR, DATA_APPLY_BUTTON, DATA_STATUS));
        return boxes;
    }

    public static List<MachineLayout.Box> termsChrome(FilterContents.Entry entry) {
        List<MachineLayout.Box> boxes = headChrome();
        boxes.addAll(openEntry(entry));
        boxes.add(TERMS_TITLE);
        for (FilterTermsLayout.Placed placed : FilterTermsLayout.further(entry)) {
            boxes.add(placed.caption());
            boxes.add(placed.control());
        }
        return boxes;
    }

    private static List<MachineLayout.Box> headChrome() {
        return new ArrayList<>(List.of(MachineLayout.WIDE_HEADER_PICTURE, TITLE, RESET_TAB));
    }

    private static List<MachineLayout.Box> listChrome() {
        List<MachineLayout.Box> boxes = headChrome();
        boxes.add(SCROLLBAR);
        for (int row = 0; row < ROWS; row++) {
            boxes.addAll(List.of(rowBar(row), rowIcon(row), rowLabel(row), rowMarks(row), rowRemove(row)));
        }
        return boxes;
    }

    private static List<MachineLayout.Box> openEntry(FilterContents.Entry entry) {
        if (entry.isEmpty()) {
            return List.of(ADD_BUTTON, ENTRY_SLOT, ENTRY_TITLE, hint(0, true), hint(1, true), hint(2, true));
        }
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(ADD_BUTTON, ENTRY_SLOT, ENTRY_TITLE, ENTRY_NAME, ENTRY_RECEIVE_BUTTON,
                ENTRY_SEND_BUTTON, ENTRY_PUSH_BUTTON, ENTRY_MODE_BUTTON, ENTRY_REMOVE_BUTTON));
        if (canMatch(entry)) {
            boxes.add(ENTRY_MATCH_BUTTON);
        }
        if (canLookElsewhere(entry)) {
            boxes.add(ENTRY_WRITTEN_BUTTON);
        }
        if (hasKey(entry)) {
            boxes.add(ENTRY_KEY_BUTTON);
        }
        if (canMatch(entry)) {
            boxes.add(ENTRY_DATA_BUTTON);
        }
        for (FilterTermsLayout.Placed placed : FilterTermsLayout.numbers(entry)) {
            boxes.add(placed.caption());
            boxes.add(placed.control());
        }
        if (hasMore(entry)) {
            boxes.add(ENTRY_MORE_BUTTON);
            for (int line = 0; line < SAID_ROWS; line++) {
                boxes.add(said(line));
            }
        }
        return boxes;
    }

    // ------------------------------------------------------------------ which buttons are there

    /** Whether an entry's data is a question: a single item's or fluid's, never a group's, a chemical's, nothing's or one's the game does not know. */
    public static boolean canMatch(FilterContents.Entry entry) {
        return !entry.isEmpty() && !entry.isChemical() && !entry.isLost() && !entry.isGroup();
    }

    /** Whether it stands for a tag, a mod or a name, which can be picked anew. */
    public static boolean hasKey(FilterContents.Entry entry) {
        return switch (entry.kind()) {
            case TAG, MOD, NAME -> !entry.isEmpty();
            case EXACT, DAMAGED, ENCHANTED -> false;
        };
    }

    /** Whether the name an entry asks for can be looked for in what is written on an item too. */
    public static boolean canLookElsewhere(FilterContents.Entry entry) {
        return !canMatch(entry) && FilterTermsLayout.asksWhereToLook(entry);
    }

    /**
     * What is turned on the page of the entry in that place.
     *
     * @param more whether its further conditions are open
     */
    public List<Turn> turns(int index, boolean more) {
        FilterContents.Entry entry = entry(index);
        List<Turn> turns = new ArrayList<>();
        if (entry.isEmpty()) {
            return turns;
        }
        turns.add(Turn.toggle(ENTRY_RECEIVE_BUTTON, entryButton(index, ENTRY_RECEIVE), entry.on(PadAction.IN)));
        turns.add(Turn.toggle(ENTRY_SEND_BUTTON, entryButton(index, ENTRY_SEND), entry.on(PadAction.OUT)));
        turns.add(Turn.toggle(ENTRY_PUSH_BUTTON, entryButton(index, ENTRY_PUSH), entry.on(PadAction.PUSH)));
        turns.add(Turn.toggle(ENTRY_MODE_BUTTON, entryButton(index, ENTRY_MODE), !entry.blacklist()));
        if (canMatch(entry)) {
            turns.add(Turn.toggle(ENTRY_MATCH_BUTTON, entryButton(index, ENTRY_MATCH), entry.matchComponents()));
        }
        if (canLookElsewhere(entry)) {
            turns.add(Turn.toggle(ENTRY_WRITTEN_BUTTON, PRESS_WRITTEN, entry.terms().written()));
        }
        if (more) {
            for (FilterTermsLayout.Placed placed : FilterTermsLayout.further(entry)) {
                if (!placed.term().isTyped()) {
                    turns.add(Turn.cycle(placed.control(), PRESS_ENCHANTED, PRESS_ENCHANTED_BACK));
                }
            }
        }
        return turns;
    }

    /** The entry after a press the screen writes itself, or null for a button of the server's. */
    public static FilterContents.@Nullable Entry turned(FilterContents.Entry entry, int id) {
        return switch (id) {
            case PRESS_WRITTEN -> entry.withTerms(entry.terms().withWritten(!entry.terms().written()));
            case PRESS_ENCHANTED, PRESS_ENCHANTED_BACK -> FilterTermsLayout.turned(entry, id == PRESS_ENCHANTED_BACK);
            default -> null;
        };
    }

    /** Whether there is anything to set under More. */
    public static boolean hasMore(FilterContents.Entry entry) {
        return !FilterTermsLayout.further(entry).isEmpty();
    }

    /** Whether Reset has anything to clear: the tab is there only then. */
    public boolean canReset() {
        return contents().size() > 0;
    }

    /** On the button that adds an entry that way; a mob's also stands where its egg would be if it had one. */
    public static Icons.Icon picture(Way way) {
        return switch (way) {
            case ITEM -> Icons.ITEM;
            case TAG -> Icons.TAG;
            case MOD -> Icons.MOD;
            case NAME -> Icons.NAME;
            case MOB -> Icons.ALL_MOBS;
        };
    }

    /** The arrow that stands for one of the three things an entry counts for, as on a pad's channels. */
    public static Icons.Icon icon(PadAction action) {
        return switch (action) {
            case IN -> Icons.DOWN;
            case OUT -> Icons.UP;
            case PUSH -> Icons.PUSHED;
        };
    }

    public static int colour(PadAction action) {
        return switch (action) {
            case IN -> WindowColours.WAY_IN;
            case OUT -> WindowColours.WAY_OUT;
            case PUSH -> WindowColours.WAY_PUSH;
        };
    }

    /** One of an entry's three switches: lit in its own colour while it is on. */
    public static WindowColours.Look look(PadAction action, boolean on) {
        return on ? WindowColours.Look.lit(colour(action)) : new WindowColours.Look(WindowColours.EDGE, WindowColours.OFF);
    }

    /** In place of a slot of the player's, in the opening packet too: the Filter lies in a block. */
    private static final int IN_A_BLOCK = PlayerSlots.NONE_LOCKED;

    private final Inventory playerInventory;
    private final int hostSlot;
    /** The block's own slot, for a Filter in a block: the last one of the window, which no click reaches. */
    private final @Nullable HeldSlot blockSlot;
    /** Server side, for a Filter in a block: the block's window it was opened from. */
    private final @Nullable FilterHost host;
    /** Server side, for a Filter in a block: the stack the window shows, and the list that was on it. */
    private ItemStack shown = ItemStack.EMPTY;
    private FilterContents shownList = FilterContents.EMPTY;
    private final WindowAnswer.Shown answers = new WindowAnswer.Shown();
    private final DataSlot answer;
    /** The tick an entry was last turned down in that the client still shows; -1 when there is none. */
    private int refusedIn = -1;

    public FilterMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readVarInt());
    }

    public FilterMenu(int containerId, Inventory playerInventory, int hostSlot) {
        this(containerId, playerInventory, hostSlot, null, new ItemStackHandler(1), 0);
    }

    private FilterMenu(int containerId, Inventory playerInventory, int hostSlot, @Nullable FilterHost host, IItemHandler filters, int filterSlot) {
        super(ModMenus.FILTER.get(), containerId);
        this.playerInventory = playerInventory;
        this.hostSlot = hostSlot;
        this.host = host;
        PlayerSlots.add(this::addSlot, playerInventory, PLAYER_INVENTORY_X, PLAYER_INVENTORY_Y, HOTBAR_Y, hostSlot);
        this.blockSlot = hostSlot == IN_A_BLOCK ? new HeldSlot(filters, filterSlot) : null;
        if (blockSlot != null) {
            addSlot(blockSlot);
            show(blockSlot.getItem());
        }
        this.answer = addDataSlot(answers.slot(playerInventory.player));
    }

    /** The Filter in a block's slot, from that block's window, which has asked whether the player may. */
    static void open(ServerPlayer player, FilterHost host, BlockSlot slot) {
        Windows.open(player, new SimpleMenuProvider((id, inventory, viewer) ->
                        new FilterMenu(id, inventory, IN_A_BLOCK, host, slot.getItemHandler(), slot.getSlotIndex()), slot.getItem().getHoverName()),
                buffer -> buffer.writeVarInt(IN_A_BLOCK));
    }

    /**
     * Whether somebody has the Filter in this slot of a block open. One at a time: a press names its entry by its place
     * on the list, and with two writing that place is another entry's by the time the press arrives.
     */
    static boolean isOpen(MinecraftServer server, IItemHandler filters, int slot) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof FilterMenu window && window.host != null && window.blockSlot instanceof BlockSlot open
                    && open.getItemHandler() == filters && open.getSlotIndex() == slot) {
                return true;
            }
        }
        return false;
    }

    /** The block's slot in this window: there so that the client is told what lies in it, and for no hand to reach. */
    private static final class HeldSlot extends BlockSlot {
        HeldSlot(IItemHandler filters, int index) {
            super(filters, index, 0, 0);
        }

        @Override
        public boolean isActive() {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }

    // ------------------------------------------------------------------ readouts

    /** Whether the Filter lies in a block, whose window this one leads back to. */
    public boolean isInABlock() {
        return blockSlot != null;
    }

    /**
     * The filter this window edits, read back from where it lies each time. For one in a block, on the server, nothing
     * once the block is not the player's to change any more or another Filter lies there: taken out and put back by
     * somebody, or written over by a pad's label.
     */
    public ItemStack filter() {
        ItemStack stack = blockSlot == null ? playerInventory.getItem(hostSlot) : blockSlot.getItem();
        if (!(stack.getItem() instanceof FilterItem)) {
            return ItemStack.EMPTY;
        }
        if (host != null) {
            // A pad's label writes onto the Filter that lies there, so the same stack may hold another list.
            FilterContents list = FilterItem.contents(stack);
            if (!host.stillValid(playerInventory.player) || stack != shown && !ItemStack.matches(stack, shown)
                    || list != shownList && !list.equals(shownList)) {
                return ItemStack.EMPTY;
            }
            show(stack);
        }
        return stack;
    }

    private void show(ItemStack stack) {
        shown = stack;
        shownList = FilterItem.contents(stack);
    }

    /**
     * Writes the filter where it lies. In a block it is a new stack put in as a hand puts one in, since the block and a
     * pad's label hear of a change only then; the old one is gone from the slot with it, so there is never a second Filter.
     */
    private void write(FilterContents after) {
        ItemStack filter = filter();
        if (blockSlot == null) {
            FilterItem.setContents(filter, after);
            return;
        }
        ItemStack written = filter.copy();
        FilterItem.setContents(written, after);
        show(written);
        if (host != null) {
            host.writeFilter(blockSlot.getItemHandler(), blockSlot.getSlotIndex(), written);
        } else {
            blockSlot.set(written);
        }
    }

    /** What the server answered a moment ago, shown for a while where the title is. */
    public WindowAnswer answer() {
        return WindowAnswer.byOrdinal(answer.get());
    }

    @Override
    public WindowAnswer.Shown answers() {
        return answers;
    }

    /** The cross of a row or Remove on its page, for an entry with data to match or conditions of its own; and Reset. */
    @Override
    public boolean asksTwice(int button) {
        return button == BUTTON_RESET ? canReset()
                : button >= BUTTON_ENTRY_BASE && (button - BUTTON_ENTRY_BASE) % ENTRY_BUTTONS == ENTRY_REMOVE
                        && saysMore(entry((button - BUTTON_ENTRY_BASE) / ENTRY_BUTTONS));
    }

    @Override
    public List<Component> askedAgain(int button) {
        String key = "gui.actualgenerators.filter." + (button == BUTTON_RESET ? "reset.armed" : "remove.armed");
        return List.of(Component.translatable(key), Component.translatable(key + ".hint"));
    }

    /** Whether an entry says anything beyond what it stands for: data that has to match, a number of its own or a condition. */
    public static boolean saysMore(FilterContents.Entry entry) {
        return entry.matchComponents() || !entry.isEmpty() && hasConditions(entry);
    }

    /** Whether it has a number of its own or a condition; a name entry's name and where it is looked for are neither. */
    private static boolean hasConditions(FilterContents.Entry entry) {
        return !entry.terms().equals(entry.kind() == FilterContents.Kind.NAME
                ? FilterTerms.NONE.withName(entry.terms().name()).withWritten(entry.terms().written()) : FilterTerms.NONE);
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
            write(FilterContents.EMPTY);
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
        write(switch (which) {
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
        write(after);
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
        if (host != null) {
            host.handOn();
        }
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
    public void removed(Player player) {
        if (host != null) {
            host.publishOwed();
        }
        super.removed(player);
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
