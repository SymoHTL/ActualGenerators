package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.logistics.StandingPads;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.network.StatisticsPayload;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.stats.CountedBlock;
import dev.symo.actualgenerators.stats.Ledger;
import dev.symo.actualgenerators.stats.Range;
import dev.symo.actualgenerators.stats.Series;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * What went by over time, of a pad network or of one block: a page for each kind of thing, a graph of up to
 * four of its lines, and all of them in a list under it, the busiest first. One window for every source;
 * which pages there are is all that tells them apart.
 *
 * <p>Opened with the button of an Energy Injector, a pad or a store, whose window its back key opens again,
 * and with the Linking Tool used on nothing, for the network the tool holds.
 *
 * <p><b>What it costs.</b> While it is open its source counts ({@link dev.symo.actualgenerators.stats.Counting}).
 * It is told once a second, and at once after a click: {@link Series#COLUMNS} numbers for each row in sight and
 * for each line of the graph, a name only when it is new. What is in no row is not sent.
 */
public class StatisticsMenu extends AbstractContainerMenu {
    /** What the window is showing. */
    public enum Page {
        ITEMS(TransferKind.ITEM, 48),
        FLUIDS(TransferKind.FLUID, 51),
        ENERGY(TransferKind.ENERGY, 60),
        CHEMICALS(TransferKind.CHEMICAL, 76),
        /** The pads of a network: which move most, and which stand still and why. */
        PADS(null, 47),
        /** What a store holds, over time. */
        STORED(null, 56);

        private final @Nullable TransferKind kind;
        private final int width;

        Page(@Nullable TransferKind kind, int width) {
            this.kind = kind;
            this.width = width;
        }

        public @Nullable TransferKind kind() {
            return kind;
        }

        static Page of(TransferKind kind) {
            for (Page page : values()) {
                if (page.kind == kind) {
                    return page;
                }
            }
            throw new IllegalArgumentException("nothing of " + kind + " is counted");
        }

        public static Page byOrdinal(int ordinal) {
            return values()[Math.floorMod(ordinal, values().length)];
        }
    }

    public static final int BUTTON_BACK = 0;
    public static final int BUTTON_RANGE_BASE = 1;
    public static final int BUTTON_PAGE_BASE = 10;
    public static final int BUTTON_SCROLL_UP = 20;
    public static final int BUTTON_SCROLL_DOWN = 21;
    /** {@code BUTTON_LINE_BASE + the line's id} puts it on the graph, or takes it off. The totals' ids are the few below nought. */
    public static final int BUTTON_LINE_BASE = 100;

    // The lines that are no thing's: their ids. A thing's is its Book.Line's, from nought up.
    public static final int TOTAL_IN = -1;
    public static final int TOTAL_OUT = -2;
    public static final int OTHERS_IN = -3;
    public static final int OTHERS_OUT = -4;
    public static final int ALL_PADS = -5;
    public static final int STORED = -6;
    /** The head of the list of pads that stand still. It has no line. */
    public static final int STANDING = -7;
    /** The pads that stand still, from here down: they have no line either. */
    public static final int STANDING_PADS = -100;

    /** Lines the graph shows at once. */
    public static final int PICKS = 4;

    // ------------------------------------------------------------------ where everything is

    public static final int WIDTH = 296;
    public static final int HEIGHT = 240;

    public static final MachineLayout.Box TITLE = new MachineLayout.Box("title", 27, 8, 122, 9);

    /** Under the chart and its numbers. */
    public static final MachineLayout.Box CHART_GLASS = new MachineLayout.Box("chart's glass", 5, 45, 286, 99);
    public static final MachineLayout.Box CHART = new MachineLayout.Box("chart", 32, 50, 254, 80);
    /** Lines across the chart over the one for nought. */
    public static final int GRID = 3;
    public static final MachineLayout.Box FROM = new MachineLayout.Box("from", 32, 134, 120, 8);
    public static final MachineLayout.Box NOW = new MachineLayout.Box("now", 226, 134, 60, 8);
    public static final MachineLayout.Box UNIT = new MachineLayout.Box("unit", 4, 135, 26, 8);

    /** Behind the rows. */
    public static final MachineLayout.Box LIST = new MachineLayout.Box("list", 5, 147, 286, 88);
    /** Rows of one half of the list; there are two. */
    public static final int HALF = 4;
    public static final int ROWS = 2 * HALF;
    public static final MachineLayout.Box SCROLL_BAR = new MachineLayout.Box("scrollbar", 288, 150, 2, 82);

    public static MachineLayout.Box range(Range range) {
        return new MachineLayout.Box("range " + range, 152 + 35 * range.ordinal(), 5, 34, 14);
    }

    /** A page's tab, each as wide as its word and its picture need, those that are there side by side. */
    public static MachineLayout.Box tab(List<Page> pages, Page page) {
        int x = 5;
        for (Page before : pages) {
            if (before == page) {
                break;
            }
            x += before.width + 1;
        }
        return new MachineLayout.Box("tab " + page, x, 25, page.width, 17);
    }

    /** Where a tab has its picture, before its word. */
    public static MachineLayout.Box tabPicture(MachineLayout.Box tab) {
        return new MachineLayout.Box("tab's picture", tab.x() + 3, tab.y() + 2, 13, 13);
    }

    /** The number at a line across the chart, the lowest first. */
    public static MachineLayout.Box mark(int line) {
        return new MachineLayout.Box("mark " + line, 4, height(line / (double) GRID) - 4, 26, 8);
    }

    /** How far down a part of the chart's height is. */
    public static int height(double part) {
        return CHART.y() + CHART.height() - 1 - (int) Math.round(part * (CHART.height() - 2));
    }

    /** Where a column of the chart begins; the one after the last is its right edge. */
    public static int columnX(int column) {
        return CHART.x() + column * CHART.width() / Series.COLUMNS;
    }

    /** Over the chart while the mouse is on it: which moment that is. */
    public static MachineLayout.Box moment(int column) {
        int width = 92;
        int middle = (columnX(column) + columnX(column + 1)) / 2;
        return new MachineLayout.Box("moment", Math.clamp(middle - width / 2, CHART.x(), CHART.x() + CHART.width() - width), CHART.y() + 1, width, 11);
    }

    /** A row by its place: the left half from the top, then the right. */
    public static MachineLayout.Box row(int place) {
        return new MachineLayout.Box("row " + place, place < HALF ? 9 : 150, 150 + 21 * (place % HALF), 137, 19);
    }

    /** Everything the window draws, for the layout test. */
    public static List<MachineLayout.Box> chrome(List<Page> pages) {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(MachineLayout.WIDE_HEADER_PICTURE, TITLE, CHART, FROM, NOW, UNIT, SCROLL_BAR));
        for (Range range : Range.values()) {
            boxes.add(range(range));
        }
        for (Page page : pages) {
            boxes.add(tab(pages, page));
        }
        for (int line = 0; line <= GRID; line++) {
            boxes.add(mark(line));
        }
        for (int place = 0; place < ROWS; place++) {
            boxes.add(row(place));
        }
        return boxes;
    }

    // ------------------------------------------------------------------ what it is told

    /**
     * One line of the list, or of the graph alone.
     *
     * @param place its row, or -1 for one that is on the graph and not in sight
     * @param pick its place among the lines of the graph, which is its colour, or -1
     * @param why why a pad stands still, a {@link StandingPads.Why}; -1 for anything else
     * @param columns the picked time, the oldest column first; none for what has no line
     */
    public record Row(int id, int place, int pick, int why, long[] columns) {
        public boolean isPicked() {
            return pick >= 0;
        }

        /** Whether it can be put on the graph. */
        public boolean hasLine() {
            return columns.length == Series.COLUMNS;
        }
    }

    /** What a line is about: told when it is first seen, and again when it is another. A pad has its block's picture, its label and its place. */
    public record Name(int id, FilterContents.Entry picture, String label, Optional<GlobalPos> at) {
    }

    /**
     * @param scrolls how many places the list can be scrolled to past its first
     * @param second whole seconds counted so far: how much of the columns is there
     * @param standing how many pads stand still, or -1 while that is not known yet
     */
    public record Told(Page page, Range range, int scroll, int scrolls, int second, int standing, List<Row> rows, List<Name> names) {
    }

    private final Player viewer;
    /** On the server; null on a client. */
    private final @Nullable StatisticsTeller teller;
    private final boolean back;
    private final int accent;
    /** What the block it is about counts; null for a network. */
    private final @Nullable TransferKind counted;
    private final List<Page> pages;

    // The client's side.
    private Told told;
    private final Map<Integer, Name> names = new HashMap<>();
    private int version;

    private StatisticsMenu(int containerId, Inventory playerInventory, @Nullable StatisticsSource source, @Nullable TransferKind counted, boolean back, int accent) {
        super(ModMenus.STATISTICS.get(), containerId);
        this.viewer = playerInventory.player;
        this.counted = counted;
        this.back = back;
        this.accent = accent;
        this.pages = pages(counted);
        this.teller = source == null ? null : new StatisticsTeller(source, pages);
        this.told = new Told(pages.getFirst(), Range.MINUTE, 0, 0, 0, -1, List.of(), List.of());
    }

    /** Client side. */
    public StatisticsMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, null, kindFrom(buffer.readByte()), buffer.readBoolean(), buffer.readInt());
    }

    private static @Nullable TransferKind kindFrom(int ordinal) {
        return ordinal < 0 ? null : TransferKind.byOrdinal(ordinal);
    }

    /** The pages of a network, or of a block that counts one kind. */
    public static List<Page> pages(@Nullable TransferKind counted) {
        if (counted != null) {
            return List.of(Page.of(counted), Page.STORED);
        }
        List<Page> pages = new ArrayList<>(List.of(Page.ITEMS, Page.FLUIDS, Page.ENERGY, Page.CHEMICALS, Page.PADS));
        if (!Chemicals.present()) {
            pages.remove(Page.CHEMICALS);
        }
        return pages;
    }

    // ------------------------------------------------------------------ opening it

    /**
     * Opens a network's, for one it lets in; anybody else is told so.
     *
     * @param place what they stand by, or null for the Linking Tool
     * @param back what its back key opens, or null for none
     */
    public static void openNetwork(ServerPlayer player, UUID network, @Nullable LinkedPlace place, @Nullable Consumer<ServerPlayer> back) {
        LinkNetworkManager manager = LinkNetworkManager.get(player.serverLevel().getServer());
        if (LinkNetworkManager.admits(player, network)) {
            open(player, new StatisticsSource.OfNetwork(manager, network, place, back), null, Component.literal(manager.networkName(network)));
        }
    }

    /** Opens a block's own, for one that counts; its back key opens the block's window. */
    public static void openBlock(ServerPlayer player, MachineBlockEntity machine) {
        if (machine instanceof CountedBlock counted) {
            open(player, new StatisticsSource.OfBlock(machine, counted), counted.counts(), machine.getDisplayName());
        }
    }

    private static void open(ServerPlayer player, StatisticsSource source, @Nullable TransferKind counted, Component name) {
        boolean back = source.back() != null;
        int accent = source.accent();
        player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new StatisticsMenu(id, inventory, source, counted, back, accent), name),
                buffer -> {
                    buffer.writeByte(counted == null ? -1 : counted.ordinal());
                    buffer.writeBoolean(back);
                    buffer.writeInt(accent);
                });
    }

    // ------------------------------------------------------------------ the server's side

    /** Every tick the window is open: this is what keeps its source counting. */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer instanceof ServerPlayer player) {
            look().ifPresent(news -> PacketDistributor.sendToPlayer(player, new StatisticsPayload(containerId, news)));
        }
    }

    /** Keeps the source counting; and what the window has to be told, once a second and at once after a click. */
    public Optional<Told> look() {
        return teller == null ? Optional.empty() : teller.look();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (teller == null || !(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        if (id == BUTTON_BACK) {
            return teller.goBack(serverPlayer);
        }
        return teller.press(id);
    }

    @Override
    public boolean stillValid(Player player) {
        return teller == null || teller.isOpenTo(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ the client's side

    public void accept(Told news) {
        told = news;
        for (Name name : news.names()) {
            names.put(name.id(), name);
        }
        version++;
    }

    /** Goes up whenever something was told, so the screen works its lines out again only then. */
    public int version() {
        return version;
    }

    public List<Page> pages() {
        return pages;
    }

    public boolean hasBack() {
        return back;
    }

    public Page page() {
        return told.page();
    }

    public Range range() {
        return told.range();
    }

    public int scroll() {
        return told.scroll();
    }

    public int scrolls() {
        return told.scrolls();
    }

    /** The colour of what it is about. */
    public int accent() {
        return accent;
    }

    public int standing() {
        return told.standing();
    }

    /** The kind the open page's numbers are in; null for the pads', which have all kinds in one. */
    public @Nullable TransferKind kind() {
        return page() == Page.STORED ? counted : page().kind();
    }

    /** Whether the open page's numbers are what there is and not what goes by. */
    public boolean isLevel() {
        return page() == Page.STORED;
    }

    /** Whether the open page has two lists, each under its own head: in and out, or the pads that move and those that do not. */
    public boolean isTwoLists() {
        return isTwoLists(page(), counted != null);
    }

    static boolean isTwoLists(Page page, boolean block) {
        return page == Page.PADS || page == Page.ENERGY || block && page != Page.STORED;
    }

    /** What a line is about; null for the totals and until it was told. */
    public @Nullable Name name(Row row) {
        return names.get(row.id());
    }

    /** What is in a row of the list, or null. */
    public @Nullable Row rowAt(int place) {
        for (Row row : told.rows()) {
            if (row.place() == place) {
                return row;
            }
        }
        return null;
    }

    /** The lines of the graph, by their colours. */
    public List<Row> picked() {
        return told.rows().stream().filter(Row::isPicked).sorted(Comparator.comparingInt(Row::pick)).toList();
    }

    /** Whether a whole second is over since somebody began to look. */
    public boolean hasCounted() {
        return told.second() > 0;
    }

    /** Whether a column was counted at all: before that is not the same as nothing. */
    public boolean isCounted(int column) {
        return column < Series.COLUMNS && column >= Series.COLUMNS - Series.counted(range(), told.second());
    }

    /** The seconds one column stands for; the newest of a wide range is not over yet. */
    private int seconds(int column) {
        return column == Series.COLUMNS - 1 ? Series.covered(range(), told.second()) : range().columnSeconds();
    }

    /** How long a column is over, in seconds: nought for the newest. */
    public long secondsAgo(int column) {
        int after = Series.COLUMNS - 1 - column;
        return after == 0 ? 0 : seconds(Series.COLUMNS - 1) + (after - 1L) * range().columnSeconds();
    }

    /** A line at one column: what went by a tick, or what there was at its end. */
    public double value(Row row, int column) {
        if (!row.hasLine() || !isCounted(column)) {
            return 0;
        }
        return isLevel() ? row.columns()[column] : perTick(row.columns()[column], seconds(column));
    }

    /** A line over the whole time shown: what went by a tick, or what there is. */
    public double value(Row row) {
        if (!row.hasLine() || !hasCounted()) {
            return 0;
        }
        if (isLevel()) {
            return row.columns()[Series.COLUMNS - 1];
        }
        double all = 0;
        long over = 0;
        for (int column = 0; column < Series.COLUMNS; column++) {
            if (isCounted(column)) {
                all += row.columns()[column];
                over += seconds(column);
            }
        }
        return perTick(all, over);
    }

    private double perTick(double amount, long seconds) {
        // The pads' numbers come in thousandths: a trickle of a fluid is far under one of anything.
        return seconds == 0 ? 0 : amount / (page() == Page.PADS ? 1000 : 1) / (seconds * Ledger.SECOND);
    }

    /** The highest point of the graph's lines. */
    public double peak() {
        double peak = 0;
        for (Row row : picked()) {
            for (int column = 0; column < Series.COLUMNS; column++) {
                peak = Math.max(peak, value(row, column));
            }
        }
        return peak;
    }

    /** The value of the first line across the chart: the smallest round one the {@link #GRID}th of which is over the peak. */
    public static double step(double peak, boolean level) {
        double step = level ? 1 : 0.01;
        while (step * GRID < peak && step < 1e19) {
            step *= 10;
        }
        // A tenth of it was too little: one of the round ones between may do.
        for (int part : new int[] {1, 2, 3, 4, 5}) {
            double smaller = step / 10 * part;
            if (smaller * GRID >= peak && smaller >= (level ? 1 : 0.01)) {
                return smaller;
            }
        }
        return step;
    }
}
