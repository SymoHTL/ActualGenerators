package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.network.DepotListPayload;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.CrateContents;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The Depot's window: everything in its Crates as one list, with a box to search it.
 *
 * <p>A cell is an item with how many of it could be taken out; a metal has one for its ingot, its
 * block and its nugget, which are one amount. A click takes a stack into the hand, a right click
 * half of one, with shift the stack goes into the inventory; whatever is in the hand goes in, one
 * of it with the right button, wherever on the list it is clicked. Shift on an item in the
 * inventory puts it in as well.
 *
 * <p>The list goes to the client a kind at a time, only the kinds whose amount changed. A kind has
 * a number for as long as the window is open and it is there, and a click names it by that number:
 * the list the player sees may be half a second older than the one the server has.
 */
public class DepotMenu extends StoreMenu<DepotBlockEntity> {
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
    /** The first of the cells' numbers: see {@link #takeButton}. */
    public static final int BUTTON_TAKE = 10_000;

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

    private static final int FORMS = 3;

    public static final int COLUMNS = 8;
    public static final int ROWS = 5;
    public static final MachineLayout.Box SEARCH = new MachineLayout.Box("search box", 8, 23, 160, 12);
    public static final MachineLayout.Box SCROLL = new MachineLayout.Box("scroll bar", 156, 37, 12, 90);
    private static final MachineLayout.Box CRATES = new MachineLayout.Box("crates line", MachineLayout.TEXT_X, 129, 158, 9);

    /** One kind as the window knows it: its forms, the smallest first, and how many of that one there are. */
    public record Row(int id, List<ItemStack> forms, long count) {
    }

    /** One item of the list, and how many of it there are. */
    public record Cell(int row, int form, ItemStack stack, long count) {
    }

    // The client's list, by a kind's number.
    private final Map<Integer, Row> rows = new TreeMap<>();
    private @Nullable List<Cell> cells;
    private List<Cell> foundIn = List.of();
    private String foundFor = "";
    private List<Cell> found = List.of();

    // What the server told this player.
    private record Told(int id, int forms, long count) {
    }

    private final Map<ItemFamily, Told> told = new HashMap<>();
    private final Map<Integer, ItemFamily> byId = new HashMap<>();
    private int nextId;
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
    public Refusal refused() {
        return Refusal.values()[Math.clamp(refused.get(), 0, Refusal.values().length - 1)];
    }

    /** Asked once a tick, and only while the player has something on the cursor: one look per Crate of its kind. */
    @Override
    public void broadcastChanges() {
        ItemStack carried = getCarried();
        Refusal why = carried.isEmpty() || !formed() || machine.stock().insert(carried, 1, true) > 0 ? Refusal.NONE
                : CrateContents.isInside(carried) ? Refusal.FILLED_CRATE : Refusal.NO_ROOM;
        refused.set(why.ordinal());
        super.broadcastChanges();
    }

    // ------------------------------------------------------------------ the list, server side

    @Override
    protected int changes() {
        return machine.changes();
    }

    /** Every kind whose amount is not what the player was last told, those that are gone with none. */
    @Override
    protected void send(ServerPlayer player) {
        List<Row> changed = new ArrayList<>();
        Set<ItemFamily> there = new HashSet<>();
        for (DepotStock.Holding holding : machine.stock().holdings()) {
            if (holding.count() <= 0) {
                continue;
            }
            ItemFamily family = holding.family();
            there.add(family);
            Told before = told.get(family);
            if (before != null && before.forms != family.forms().size()) {
                // The recipes were reloaded and it has another block now: a new kind to the client.
                changed.add(new Row(before.id, List.of(), 0));
                byId.remove(before.id);
                before = null;
            }
            if (before == null || before.count != holding.count()) {
                int id = before == null ? nextId++ : before.id;
                changed.add(new Row(id, before == null ? family.forms() : List.of(), holding.count()));
                told.put(family, new Told(id, family.forms().size(), holding.count()));
                byId.put(id, family);
            }
        }
        told.entrySet().removeIf(entry -> {
            if (there.contains(entry.getKey())) {
                return false;
            }
            changed.add(new Row(entry.getValue().id, List.of(), 0));
            byId.remove(entry.getValue().id);
            return true;
        });
        if (!changed.isEmpty()) {
            PacketDistributor.sendToPlayer(player, new DepotListPayload(containerId, changed));
        }
    }

    // ------------------------------------------------------------------ the list, client side

    /** Takes in what changed: a kind with nothing left goes, one without its forms keeps those it has. */
    public void update(List<Row> changed) {
        for (Row row : changed) {
            Row before = rows.get(row.id);
            List<ItemStack> forms = row.forms.isEmpty() && before != null ? before.forms : row.forms;
            if (row.count <= 0 || forms.isEmpty()) {
                rows.remove(row.id);
            } else {
                rows.put(row.id, new Row(row.id, forms, row.count));
            }
        }
        cells = null;
    }

    /** Every item there is at least one of, by name, a metal's forms side by side with the ingot first. */
    public List<Cell> cells() {
        if (cells == null) {
            cells = cellsOf(rows.values());
        }
        return cells;
    }

    /** The cells of these kinds, each kind's forms in the order every other window and every door has them. */
    public static List<Cell> cellsOf(Collection<Row> rows) {
        List<Cell> all = new ArrayList<>();
        List<Named> byName = new ArrayList<>(rows.size());
        for (Row row : rows) {
            int main = ItemFamily.workedWith(row.forms);
            byName.add(new Named(name(row.forms.get(main)), row, main));
        }
        byName.sort(Comparator.comparing(Named::name).thenComparing(named -> named.row.id));
        for (Named named : byName) {
            int forms = named.row.forms.size();
            for (int slot = 0; slot < forms; slot++) {
                addCell(all, named.row, ItemFamily.formAt(slot, named.main, forms));
            }
        }
        return List.copyOf(all);
    }

    /** A row with its name worked out: a sort asks for it some twenty times. */
    private record Named(String name, Row row, int main) {
    }

    private static void addCell(List<Cell> cells, Row row, int form) {
        long unit = 1;
        for (int step = 0; step < form; step++) {
            unit *= ItemFamily.TO_ONE;
        }
        if (row.count >= unit) {
            cells.add(new Cell(row.id, form, row.forms.get(form), row.count / unit));
        }
    }

    private static String name(ItemStack stack) {
        return stack.getHoverName().getString().toLowerCase(Locale.ROOT);
    }

    /** The cells a search leaves, asked several times a frame and looked for once: a Depot may hold thousands of kinds. */
    public List<Cell> cells(String search) {
        List<Cell> all = cells();
        String wanted = search.strip().toLowerCase(Locale.ROOT);
        if (wanted.isEmpty()) {
            return all;
        }
        if (all != foundIn || !wanted.equals(foundFor)) {
            foundIn = all;
            foundFor = wanted;
            found = found(all, wanted);
        }
        return found;
    }

    /** What has the words in its name, or after an @ in its mod's. */
    private static List<Cell> found(List<Cell> all, String wanted) {
        if (wanted.startsWith("@")) {
            String mod = wanted.substring(1);
            return all.stream().filter(cell -> BuiltInRegistries.ITEM.getKey(cell.stack.getItem()).getNamespace().contains(mod)).toList();
        }
        return all.stream().filter(cell -> name(cell.stack).contains(wanted)).toList();
    }

    // ------------------------------------------------------------------ the window

    public static MachineLayout.Box cellBox(int index) {
        return MachineLayout.slotFrame("cell " + index, 9 + index % COLUMNS * 18, 38 + index / COLUMNS * 18);
    }

    @Override
    public List<MachineLayout.Box> storeChrome() {
        List<MachineLayout.Box> chrome = new ArrayList<>(List.of(SEARCH, SCROLL));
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

    /** The button a click on a cell presses. */
    public static int takeButton(Cell cell, Take how) {
        return BUTTON_TAKE + (cell.row * FORMS + cell.form) * Take.values().length + how.ordinal();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_PUT || id == BUTTON_PUT_ONE) {
            return formed() && put(id == BUTTON_PUT ? Integer.MAX_VALUE : 1);
        }
        if (id >= BUTTON_TAKE) {
            int ways = Take.values().length;
            int cell = (id - BUTTON_TAKE) / ways;
            return formed() && take(player, cell / FORMS, cell % FORMS, Take.values()[(id - BUTTON_TAKE) % ways]);
        }
        return super.clickMenuButton(player, id);
    }

    private boolean put(int most) {
        ItemStack carried = getCarried();
        int put = machine.stock().insert(carried, Math.min(most, carried.getCount()), false);
        if (put <= 0) {
            return false;
        }
        setCarried(carried.copyWithCount(carried.getCount() - put));
        sendSoon();
        return true;
    }

    private boolean take(Player player, int row, int form, Take how) {
        DepotStock.Holding holding = byId.containsKey(row) ? machine.stock().holding(byId.get(row)) : null;
        if (holding == null || form >= holding.family().forms().size() || how != Take.INTO_INVENTORY && !getCarried().isEmpty()) {
            return false;
        }
        ItemStack one = holding.family().forms().get(form);
        int stack = machine.stock().extract(holding, form, one.getMaxStackSize(), true);
        int wanted = how == Take.HALF ? (stack + 1) / 2 : stack;
        if (how == Take.INTO_INVENTORY) {
            PlayerMainInvWrapper inventory = new PlayerMainInvWrapper(player.getInventory());
            wanted -= ItemHandlerHelper.insertItemStacked(inventory, one.copyWithCount(wanted), true).getCount();
            int taken = machine.stock().extract(holding, form, wanted, false);
            ItemStack left = ItemHandlerHelper.insertItemStacked(inventory, one.copyWithCount(taken), false);
            if (!left.isEmpty()) {
                player.drop(left, false);
            }
        } else {
            setCarried(one.copyWithCount(machine.stock().extract(holding, form, wanted, false)));
        }
        sendSoon();
        return true;
    }

    /** Shift on an item of the inventory: into the Crates, as much of it as goes. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (formed() && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            int put = machine.stock().insert(stack, stack.getCount(), false);
            if (put > 0) {
                slot.setByPlayer(stack.copyWithCount(stack.getCount() - put));
                sendSoon();
            }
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
