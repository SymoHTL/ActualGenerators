package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.menu.DepotMenu.Cell;
import dev.symo.actualgenerators.menu.DepotMenu.Refusal;
import dev.symo.actualgenerators.menu.DepotMenu.Row;
import dev.symo.actualgenerators.menu.DepotMenu.Take;
import dev.symo.actualgenerators.network.DepotListPayload;
import dev.symo.actualgenerators.storage.CrateContents;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.ShownForms;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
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
import java.util.stream.IntStream;

/**
 * Everything in a Depot's Crates as a window lists it, and what a click on the list does: for the Depot's own window
 * and for that of its Crafting Add-on.
 *
 * <p>The list goes to the client a kind at a time, only the kinds whose amount changed. A kind has a number for as
 * long as the window is open and it is there, and a click names it by that number: the list the player sees may be
 * half a second older than the one the server has.
 *
 * <p>In the Depot's own window it can be turned to show each kind that has several forms once, in the one pipes and storage systems
 * see it in ({@link #choices}); there a click chooses another.
 */
public final class DepotList {
    /** A window with the list in it. */
    public interface Window {
        DepotList list();

        /** Why what is on the cursor would not go in. */
        Refusal refused();
    }

    private static final int FORMS = ItemFamily.LONGEST;

    // The client's list, by a kind's number.
    private final Map<Integer, Row> rows = new TreeMap<>();
    private @Nullable List<Cell> cells;
    private @Nullable List<Cell> choices;
    private final Found foundCells = new Found();
    private final Found foundChoices = new Found();
    /** Whether any kind is there in several forms; kept, since a window asks with every frame. */
    private boolean hasForms;

    // What the server told this player.
    private record Told(int id, int forms, long count, long odd, int shownAs) {
    }

    private final Map<ItemFamily, Told> told = new HashMap<>();
    private final Map<Integer, ItemFamily> byId = new HashMap<>();
    private int nextId;

    // ------------------------------------------------------------------ server side

    /** Tells the player of every kind whose amount is not what they were last told, and of those that are gone. */
    void send(ServerPlayer player, int containerId, DepotStock stock) {
        List<Row> changed = new ArrayList<>();
        Set<ItemFamily> there = new HashSet<>();
        for (DepotStock.Holding holding : stock.holdings()) {
            if (holding.count() <= 0) {
                continue;
            }
            ItemFamily family = holding.family();
            there.add(family);
            Told before = told.get(family);
            if (before != null && before.forms != family.forms().size()) {
                // Other recipes, or a Compression Add-on came or went, and it has other forms now: a new kind to the client.
                changed.add(Row.gone(before.id));
                byId.remove(before.id);
                before = null;
            }
            if (before == null || before.count != holding.count() || before.odd != holding.odd() || before.shownAs != holding.shownAs()) {
                int id = before == null ? nextId++ : before.id;
                changed.add(new Row(id, before == null ? family.forms() : List.of(), holding.count(), holding.oddOnes().copyWithCount((int) holding.odd()),
                        holding.shownAs()));
                told.put(family, new Told(id, family.forms().size(), holding.count(), holding.odd(), holding.shownAs()));
                byId.put(id, family);
            }
        }
        told.entrySet().removeIf(entry -> {
            if (there.contains(entry.getKey())) {
                return false;
            }
            changed.add(Row.gone(entry.getValue().id));
            byId.remove(entry.getValue().id);
            return true;
        });
        if (!changed.isEmpty()) {
            hasForms = told.values().stream().anyMatch(kind -> kind.forms > 1);
            PacketDistributor.sendToPlayer(player, new DepotListPayload(containerId, changed));
        }
    }

    /** What keeps the thing on the cursor out of it. One look per Crate of its kind. */
    static Refusal refusal(ItemStack carried, DepotBlockEntity depot) {
        if (carried.isEmpty() || !depot.isFormed() || depot.putByHand(carried, 1, true) > 0) {
            return Refusal.NONE;
        }
        return CrateContents.isInside(carried) ? Refusal.FILLED_CRATE : Refusal.NO_ROOM;
    }

    /** What is on the cursor, or one of it. @return whether any of it went in */
    static boolean put(AbstractContainerMenu window, DepotBlockEntity depot, int most) {
        ItemStack carried = window.getCarried();
        int put = depot.putByHand(carried, Math.min(most, carried.getCount()), false);
        if (put <= 0) {
            return false;
        }
        window.setCarried(carried.copyWithCount(carried.getCount() - put));
        return true;
    }

    /** What lies in a slot of the inventory, as much of it as goes. @return whether any of it did */
    static boolean put(Slot slot, DepotBlockEntity depot) {
        ItemStack stack = slot.getItem();
        int put = stack.isEmpty() ? 0 : depot.putByHand(stack, stack.getCount(), false);
        if (put <= 0) {
            return false;
        }
        slot.setByPlayer(stack.copyWithCount(stack.getCount() - put));
        return true;
    }

    /** The button a click on a cell presses. */
    public static int takeButton(Cell cell, Take how) {
        return DepotMenu.BUTTON_TAKE + (cell.row() * FORMS + cell.form()) * Take.values().length + how.ordinal();
    }

    /** The press of one of those. @return whether anything came out */
    boolean take(AbstractContainerMenu window, DepotStock stock, Player player, int button) {
        int ways = Take.values().length;
        int cell = (button - DepotMenu.BUTTON_TAKE) / ways;
        Take how = Take.values()[(button - DepotMenu.BUTTON_TAKE) % ways];
        int row = cell / FORMS;
        int form = cell % FORMS;
        DepotStock.Holding holding = byId.containsKey(row) ? stock.holding(byId.get(row)) : null;
        if (holding == null || form >= holding.family().forms().size() || how != Take.INTO_INVENTORY && !window.getCarried().isEmpty()) {
            return false;
        }
        ItemStack one = holding.family().forms().get(form);
        int most = stock.extract(holding, form, one.getMaxStackSize(), true);
        int wanted = how == Take.HALF ? (most + 1) / 2 : most;
        if (how == Take.INTO_INVENTORY) {
            PlayerMainInvWrapper inventory = new PlayerMainInvWrapper(player.getInventory());
            wanted -= ItemHandlerHelper.insertItemStacked(inventory, one.copyWithCount(wanted), true).getCount();
            int taken = stock.extract(holding, form, wanted, false);
            ItemStack left = ItemHandlerHelper.insertItemStacked(inventory, one.copyWithCount(taken), false);
            if (!left.isEmpty()) {
                player.drop(left, false);
            }
        } else {
            window.setCarried(one.copyWithCount(stock.extract(holding, form, wanted, false)));
        }
        return true;
    }

    /** The press of a cell that says what pipes see a kind in ({@link #turns}): the next form, or the one before. */
    boolean showAs(DepotBlockEntity depot, int button) {
        int row = (button - DepotMenu.BUTTON_SHOW_AS) / 2;
        int step = (button - DepotMenu.BUTTON_SHOW_AS) % 2 == 0 ? 1 : -1;
        DepotStock.Holding holding = byId.containsKey(row) ? depot.stock().holding(byId.get(row)) : null;
        if (holding == null || holding.family().forms().size() == 1) {
            return false;
        }
        ItemFamily family = holding.family();
        depot.showAs(family, ShownForms.next(holding.shownAs(), step, family.main(), family.forms().size()));
        return true;
    }

    // ------------------------------------------------------------------ client side

    /** Takes in what changed: a kind with nothing left goes, one without its forms keeps those it has. */
    public void update(List<Row> changed) {
        for (Row row : changed) {
            Row before = rows.get(row.id());
            List<ItemStack> forms = row.forms().isEmpty() && before != null ? before.forms() : row.forms();
            if (row.count() <= 0 || forms.isEmpty()) {
                rows.remove(row.id());
            } else {
                rows.put(row.id(), new Row(row.id(), forms, row.count(), row.odd(), row.shownAs()));
            }
        }
        hasForms = rows.values().stream().anyMatch(row -> row.forms().size() > 1);
        cells = null;
        choices = null;
    }

    /** Every item there is at least one of, by name, a metal's forms side by side with the ingot first. */
    public List<Cell> cells() {
        if (cells == null) {
            cells = cellsOf(rows.values());
        }
        return cells;
    }

    /** Whether any kind is there in several forms: only then there is anything to choose. */
    public boolean hasForms() {
        return hasForms;
    }

    /**
     * Each kind that has several forms once, by name: as the form pipes and storage systems see it in, with how many of it they
     * see; the main form, with no number, for one that is shown in all of them.
     */
    public List<Cell> choices() {
        if (choices == null) {
            choices = byName(rows.values()).stream().filter(named -> named.row.forms().size() > 1).map(named -> {
                int form = named.row.shownAs();
                return form == ShownForms.ALL ? new Cell(named.row.id(), form, named.row.forms().get(named.main), 0)
                        : new Cell(named.row.id(), form, named.row.forms().get(form), named.row.count() / ItemFamily.unitOf(form));
            }).toList();
        }
        return choices;
    }

    public List<Cell> choices(String search) {
        return foundChoices.among(choices(), search);
    }

    /** What a click on one of these cells and the wheel turn. {@code shown} are those the window has room for, from the first place on. */
    public static List<Turn> turns(List<Cell> shown) {
        List<Turn> turns = new ArrayList<>();
        for (int place = 0; place < shown.size(); place++) {
            int on = DepotMenu.BUTTON_SHOW_AS + shown.get(place).row() * 2;
            turns.add(Turn.cycle(DepotMenu.cellBox(place), on, on + 1));
        }
        return turns;
    }

    /** What there is to choose for the kind of such a cell, in the order the clicks go. */
    public List<Integer> waysToShow(Cell cell) {
        Row row = rows.get(cell.row());
        int forms = row == null ? 0 : row.forms().size();
        int main = row == null ? 0 : ItemFamily.workedWith(row.forms());
        return IntStream.rangeClosed(0, forms).map(place -> place == forms ? ShownForms.ALL : ItemFamily.formAt(place, main, forms)).boxed().toList();
    }

    public Component wayToShow(Cell cell, int form) {
        Row row = rows.get(cell.row());
        return form == ShownForms.ALL || row == null ? Component.translatable("gui.actualgenerators.depot.show_as.all") : row.forms().get(form).getHoverName();
    }

    /** Whether somebody chose for it: it is shown in another way than its main form alone. */
    public boolean isChosen(Cell cell) {
        Row row = rows.get(cell.row());
        return row != null && cell.form() != ItemFamily.workedWith(row.forms());
    }

    /** What is there of a kind and not enough for one more of the form it is shown in: in its main form, and what is less than that in the smallest. */
    public List<Left> notShown(Cell cell) {
        Row row = rows.get(cell.row());
        if (row == null || cell.form() == ShownForms.ALL) {
            return List.of();
        }
        long rest = row.count() % ItemFamily.unitOf(cell.form());
        int main = ItemFamily.workedWith(row.forms());
        long whole = rest / ItemFamily.unitOf(main);
        long few = rest % ItemFamily.unitOf(main);
        List<Left> left = new ArrayList<>();
        if (whole > 0) {
            left.add(new Left(row.forms().get(main), whole));
        }
        if (few > 0) {
            left.add(new Left(row.forms().getFirst(), few));
        }
        return left;
    }

    /** So many of an item. */
    public record Left(ItemStack of, long count) {
    }

    /** What lies beside a cell's kind in the same Crates and makes no whole one; nothing where there is none. */
    public ItemStack oddBeside(Cell cell) {
        Row row = rows.get(cell.row());
        return row == null ? ItemStack.EMPTY : row.odd();
    }

    /** The cells of these kinds, each kind's forms in the order every other window and every door has them. */
    static List<Cell> cellsOf(Collection<Row> rows) {
        List<Cell> all = new ArrayList<>();
        for (Named named : byName(rows)) {
            int forms = named.row.forms().size();
            for (int slot = 0; slot < forms; slot++) {
                addCell(all, named.row, ItemFamily.formAt(slot, named.main, forms));
            }
        }
        return List.copyOf(all);
    }

    private static List<Named> byName(Collection<Row> rows) {
        List<Named> byName = new ArrayList<>(rows.size());
        for (Row row : rows) {
            int main = ItemFamily.workedWith(row.forms());
            byName.add(new Named(name(row.forms().get(main)), row, main));
        }
        byName.sort(Comparator.comparing(Named::name).thenComparing(named -> named.row.id()));
        return byName;
    }

    /** A row with its name worked out: a sort asks for it some twenty times. */
    private record Named(String name, Row row, int main) {
    }

    private static void addCell(List<Cell> cells, Row row, int form) {
        long unit = ItemFamily.unitOf(form);
        if (row.count() >= unit) {
            cells.add(new Cell(row.id(), form, row.forms().get(form), row.count() / unit));
        }
    }

    private static String name(ItemStack stack) {
        return stack.getHoverName().getString().toLowerCase(Locale.ROOT);
    }

    /** The cells a search leaves. */
    public List<Cell> cells(String search) {
        return foundCells.among(cells(), search);
    }

    /** What a search leaves of some cells, asked several times a frame and looked for once: a Depot may hold thousands of kinds. */
    private static final class Found {
        private List<Cell> in = List.of();
        private String by = "";
        private List<Cell> found = List.of();

        List<Cell> among(List<Cell> all, String search) {
            String wanted = search.strip().toLowerCase(Locale.ROOT);
            if (wanted.isEmpty()) {
                return all;
            }
            if (all != in || !wanted.equals(by)) {
                in = all;
                by = wanted;
                found = found(all, wanted);
            }
            return found;
        }
    }

    /** What has the words in its name, or after an @ in its mod's. */
    private static List<Cell> found(List<Cell> all, String wanted) {
        if (wanted.startsWith("@")) {
            String mod = wanted.substring(1);
            return all.stream().filter(cell -> BuiltInRegistries.ITEM.getKey(cell.stack().getItem()).getNamespace().contains(mod)).toList();
        }
        return all.stream().filter(cell -> name(cell.stack()).contains(wanted)).toList();
    }
}
