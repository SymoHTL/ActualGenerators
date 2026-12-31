package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.logistics.NetworkLedger;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.network.OverviewLivePayload;
import dev.symo.actualgenerators.network.OverviewPadsPayload;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * One network, looked at: what it moves right now, every pad on it (loaded or not, in reach or
 * not, and what each one does) and every injector, a tab for each. Opened from the picker's eye
 * on a network's row; the way back is the picker again.
 *
 * <p>Nothing in it changes the network. A pad's row opens that pad's own window from here ({@link
 * LogicPadMenu#openFromAfar}), and what is set there is set under that window's rules.
 *
 * <p><b>What it costs.</b> While it is open the network writes down what it moves ({@link
 * NetworkLedger}); nobody looking, nothing is counted. The window is told once a second. The pads
 * go over {@link #PADS_A_LOOK} a tick until all are there, then as many are looked at again every
 * {@link #LOOK_EVERY} ticks and only those that changed are sent.
 */
public class NetworkOverviewMenu extends AbstractContainerMenu {
    /** What the window is showing. */
    public enum Tab {
        LIVE, PADS, INJECTORS;

        public static Tab byOrdinal(int ordinal) {
            return values()[Math.floorMod(ordinal, values().length)];
        }
    }

    public static final int BUTTON_TAB_BASE = 1;
    public static final int BUTTON_KIND_BASE = 10;
    /** The whole network, then the sixteen channels. */
    public static final int BUTTON_CHANNEL_BASE = 20;
    /** One for every pad there is, so it starts past every other button. */
    public static final int BUTTON_PAD_BASE = NetworkPickerMenu.LIST_ROOM;

    /** The kinds the Live tab counts: all that move. A button is its kind's place in this list. */
    public static final List<TransferKind> KINDS = List.of(TransferKind.moved());

    public static final int PADS_A_LOOK = 128;
    public static final int LOOK_EVERY = 5;
    /** The seconds the chart holds: two minutes, a column each. */
    public static final int CHART_SECONDS = 120;

    public static final int WIDTH = 296;
    public static final int HEIGHT = 240;

    /** After the way back, with the network's colour before it. */
    public static final MachineLayout.Box TITLE = new MachineLayout.Box("title", 27, 8, 127, 9);
    /** How many pads and injectors it has. */
    public static final MachineLayout.Box COUNTS = new MachineLayout.Box("counts", 157, 8, 132, 9);
    /** Whose the network is and who may use it. */
    public static final MachineLayout.Box SUBTITLE = new MachineLayout.Box("subtitle", 8, 25, 136, 9);
    /** Where reach is measured from; in its place, why the pad just asked for did not open. */
    public static final MachineLayout.Box CENTRE = new MachineLayout.Box("centre", 147, 25, 141, 9);

    // ------------------------------------------------------------------ the Live tab

    /** Under what moves on the picked channel, and its chart. */
    public static final MachineLayout.Box CHART_GLASS = new MachineLayout.Box("chart's glass", 5, 57, 286, 72);
    public static final MachineLayout.Box TOTAL = new MachineLayout.Box("total", 10, 61, 150, 9);
    /** What the chart's highest second stands for. */
    public static final MachineLayout.Box PEAK = new MachineLayout.Box("peak", 166, 61, 120, 9);
    public static final MachineLayout.Box CHART = new MachineLayout.Box("chart", 9, 72, 278, 53);
    /** Lines across the chart over the one for nought. */
    public static final int GRID = 3;
    public static final int CHANNEL_ROWS = 8;
    private static final int CHANNEL_Y = 135;
    private static final int CHANNEL_HEIGHT = 12;
    /** Over the busiest things; and where there is no power, that instead. */
    public static final MachineLayout.Box BUSIEST_GLASS = new MachineLayout.Box("busiest's glass", 128, 132, 163, 103);
    public static final MachineLayout.Box BUSIEST = new MachineLayout.Box("busiest", 132, 136, 156, 9);
    public static final int CELLS_ACROSS = 4;
    public static final int CELLS = 4 * CELLS_ACROSS;

    // ------------------------------------------------------------------ the lists

    /** Under the rows of the open list. */
    public static final MachineLayout.Box LIST_GLASS = new MachineLayout.Box("list's glass", 5, 36, 286, 199);
    public static final int ROW_HEIGHT = 22;
    public static final MachineLayout.Box SEARCH = new MachineLayout.Box("search", 9, 39, 278, 14);
    public static final int PAD_ROWS = 8;
    private static final int PAD_Y = 56;
    public static final int INJECTOR_ROWS = 8;
    private static final int INJECTOR_Y = 40;
    /** How wide a pad's row is before the channels it works on, and after them. */
    private static final int LINKS_X = 166;
    private static final int LINKS_WIDTH = 85;
    private static final int LINK_GAP = 2;

    /** An ear at the window's right edge for each. */
    public static MachineLayout.Box tab(Tab tab) {
        return new MachineLayout.Box(tab.name().toLowerCase(Locale.ROOT) + " tab", WIDTH, 6 + 24 * tab.ordinal(), MachineLayout.BAY_WIDTH, 22);
    }

    /** A kind's tab, as wide as its picture and its word need, those that are there side by side. */
    public static MachineLayout.Box kind(TransferKind kind) {
        int x = 5;
        for (TransferKind before : KINDS) {
            if (before == kind) {
                break;
            }
            x += kindWidth(before) + 1;
        }
        return new MachineLayout.Box("kind " + kind, x, 37, kindWidth(kind), 17);
    }

    private static int kindWidth(TransferKind kind) {
        return switch (kind) {
            case ITEM -> 48;
            case FLUID -> 51;
            case ENERGY, REDSTONE -> 60;
            case CHEMICAL -> 76;
        };
    }

    /** Where a column of the chart begins, the last second at the right; the one before the first is its right edge. */
    public static int columnX(int ago) {
        return CHART.x() + 1 + (CHART_SECONDS - 1 - ago) * (CHART.width() - 2) / CHART_SECONDS;
    }

    /** Behind the channels: they have the whole width where there are no things to name. */
    public static MachineLayout.Box channelsGlass(boolean energy) {
        return new MachineLayout.Box("channels' glass", 5, 132, energy ? 286 : 121, 103);
    }

    public static MachineLayout.Box channel(int index, boolean energy) {
        return new MachineLayout.Box("channel " + index, 8, CHANNEL_Y + index * CHANNEL_HEIGHT, energy ? 275 : 110, CHANNEL_HEIGHT);
    }

    public static MachineLayout.Box channelBar(boolean energy) {
        return new MachineLayout.Box("channels' scrollbar", energy ? 285 : 120, CHANNEL_Y, 4, CHANNEL_ROWS * CHANNEL_HEIGHT);
    }

    /** One of the busiest things: its picture, and beside it how much of it came in. */
    public static MachineLayout.Box cell(int index) {
        return new MachineLayout.Box("busiest " + index, 132 + index % CELLS_ACROSS * 39, 147 + index / CELLS_ACROSS * 21, 38, 20);
    }

    /** The rows of the pads' or the injectors' list. */
    public static MachineLayout.Box row(Tab tab, int index) {
        return new MachineLayout.Box("row " + index, 9, (tab == Tab.PADS ? PAD_Y : INJECTOR_Y) + index * ROW_HEIGHT, 272, ROW_HEIGHT - 1);
    }

    /** Down a row's left edge, in the colour of how the block stands. */
    public static MachineLayout.Box rowBar(Tab tab, int index) {
        return PadWindowText.part(row(tab, index), "bar", 1, 1, 2, ROW_HEIGHT - 3);
    }

    public static MachineLayout.Box rowPicture(Tab tab, int index) {
        return PadWindowText.part(row(tab, index), "picture", 5, 2, 16, 16);
    }

    /** One of a row's two lines. */
    public static MachineLayout.Box rowLine(Tab tab, int index, int line) {
        return PadWindowText.part(row(tab, index), "line " + line, 24, 2 + 9 * line, LINKS_X - 28, 8);
    }

    /** The same for a pad; one that works on no channel has the room of them too. */
    public static MachineLayout.Box padLine(int index, int line, boolean linked) {
        MachineLayout.Box box = rowLine(Tab.PADS, index, line);
        return linked ? box : new MachineLayout.Box(box.name() + " alone", box.x(), box.y(), box.width() + LINKS_WIDTH, box.height());
    }

    /** What stands at the right of an injector's row: how full it is, over what it pays. */
    public static MachineLayout.Box rowEnergy(int index) {
        return PadWindowText.part(row(Tab.INJECTORS, index), "energy", LINKS_X, 3, 100, 7);
    }

    public static MachineLayout.Box rowPays(int index) {
        return PadWindowText.part(row(Tab.INJECTORS, index), "pays", LINKS_X, 12, 102, 8);
    }

    /** Where a pad's row has the channels it works on. */
    public static MachineLayout.Box rowLinks(int index) {
        return PadWindowText.part(row(Tab.PADS, index), "links", LINKS_X, 2, LINKS_WIDTH, 17);
    }

    /**
     * A piece for each link of a pad's row, from the left: the channel's colour, the kind's picture and an arrow for each
     * way it is switched on. As many as there is room for; where not all fit, room is left to say how many more there are.
     */
    public static List<MachineLayout.Box> links(int index, List<NetworkOverview.Link> links) {
        List<MachineLayout.Box> boxes = new ArrayList<>();
        int x = 0;
        for (int each = 0; each < links.size(); each++) {
            int width = 18 + ARROW_PITCH * arrows(links.get(each)).size();
            boolean last = each == links.size() - 1;
            if (x + width > (last ? LINKS_WIDTH : LINKS_WIDTH - MORE_WIDTH)) {
                break;
            }
            boxes.add(PadWindowText.part(rowLinks(index), "link " + each, x, 0, width, 17));
            x += width + LINK_GAP;
        }
        return boxes;
    }

    private static final int MORE_WIDTH = 20;
    public static final int ARROW_PITCH = 8;

    /** After the last piece that fitted: how many more there are. */
    public static MachineLayout.Box moreLinks(int index, List<MachineLayout.Box> shown) {
        MachineLayout.Box row = rowLinks(index);
        int x = shown.isEmpty() ? 0 : shown.getLast().x() + shown.getLast().width() + LINK_GAP - row.x();
        return PadWindowText.part(row, "more", x + 1, 5, MORE_WIDTH - 1, 8);
    }

    /** The ways a link is switched on, in the order every window has them. */
    public static List<PadAction> arrows(NetworkOverview.Link link) {
        List<PadAction> arrows = new ArrayList<>(3);
        if (link.receive()) {
            arrows.add(PadAction.IN);
        }
        if (link.send()) {
            arrows.add(PadAction.OUT);
        }
        if (link.push()) {
            arrows.add(PadAction.PUSH);
        }
        return arrows;
    }

    /** What a link's piece stands on: its channel's dye, taken down. */
    public static int linkGround(int channel) {
        return WindowColours.ground(WindowColours.opaque(OverviewWindowText.channelColour(channel)));
    }

    /** The colours of the three arrows on each channel's ground, lifted where they would drown in it. */
    private static final int[][] ARROW_INKS = new int[PadFace.CHANNELS][PadAction.values().length];

    static {
        for (int channel = 0; channel < ARROW_INKS.length; channel++) {
            for (PadAction action : PadAction.values()) {
                ARROW_INKS[channel][action.ordinal()] = WindowColours.readableOn(linkGround(channel), FilterMenu.colour(action), WindowColours.PICTURES);
            }
        }
    }

    public static int arrowInk(int channel, PadAction action) {
        return ARROW_INKS[Math.floorMod(channel, PadFace.CHANNELS)][action.ordinal()];
    }

    /** On a pad's row: opens its window from here. */
    public static MachineLayout.Box openButton(int index) {
        MachineLayout.Box row = row(Tab.PADS, index);
        return new MachineLayout.Box("open button", row.x() + row.width() - 19, row.y() + 2, 17, 17);
    }

    public static MachineLayout.Box listBar(Tab tab) {
        return new MachineLayout.Box("scrollbar", 284, row(tab, 0).y(), 4, rows(tab) * ROW_HEIGHT - 1);
    }

    public static int rows(Tab tab) {
        return tab == Tab.PADS ? PAD_ROWS : INJECTOR_ROWS;
    }

    /** Everything the window draws on one tab, for the layout test: of a row its pieces, which the row lies under. */
    public static List<MachineLayout.Box> chrome(Tab tab, boolean energy) {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(MachineLayout.WIDE_HEADER_PICTURE, TITLE, COUNTS, SUBTITLE, CENTRE));
        for (Tab each : Tab.values()) {
            boxes.add(tab(each));
        }
        if (tab == Tab.LIVE) {
            for (TransferKind kind : KINDS) {
                boxes.add(kind(kind));
            }
            boxes.addAll(List.of(TOTAL, PEAK, CHART));
            for (int index = 0; index < CHANNEL_ROWS; index++) {
                boxes.add(channel(index, energy));
            }
            boxes.add(channelBar(energy));
            if (!energy) {
                boxes.add(BUSIEST);
                for (int index = 0; index < CELLS; index++) {
                    boxes.add(cell(index));
                }
            }
            return boxes;
        }
        if (tab == Tab.PADS) {
            boxes.add(SEARCH);
        }
        for (int index = 0; index < rows(tab); index++) {
            boxes.addAll(List.of(rowBar(tab, index), rowPicture(tab, index), rowLine(tab, index, 0), rowLine(tab, index, 1)));
            boxes.addAll(tab == Tab.PADS ? List.of(rowLinks(index), openButton(index)) : List.of(rowEnergy(index), rowPays(index)));
        }
        boxes.add(listBar(tab));
        return boxes;
    }

    // ------------------------------------------------------------------ what it is told

    /** What one channel moved of one kind in one second. */
    public record Flow(int channel, TransferKind kind, long amount) {
    }

    /** A pad and its place in the list, which it keeps while the window is open; null once it is off the network. */
    public record Row(int index, Optional<NetworkOverview.Pad> pad) {
    }

    /**
     * Once a second, and at once when another tab, kind or channel is picked.
     *
     * @param second how many seconds have been counted: a new one is a new column of the chart
     * @param kept how many of them the busiest things are counted over
     * @param flows what the last of them moved
     * @param powered whether any injector holds something
     * @param things the busiest things, where they are not the ones the window was last told
     * @param amounts how much of each arrived over the kept seconds
     * @param injectors the injectors, on their tab
     * @param overview what stands over the lists, where it changed
     */
    public record Live(Tab tab, TransferKind kind, int channel, int second, int kept, List<Flow> flows, boolean powered,
                       Optional<List<FilterContents.Entry>> things, List<Long> amounts,
                       List<NetworkOverview.Injector> injectors, Optional<NetworkOverview> overview, boolean refused) {
    }

    /** The pad or the injector it was opened at: what the picker needs to come back. */
    private final LinkedPlace place;
    private final Player viewer;
    /** On the server; null on a client. */
    private final @Nullable LinkNetworkManager manager;

    private NetworkOverview overview;
    private Tab tab;
    private TransferKind kind = TransferKind.ITEM;
    private int channel = NetworkLedger.EVERY_CHANNEL;
    private boolean refused;

    /** The pads by their place in the list; null where one has gone. */
    private final List<NetworkOverview.@Nullable Pad> pads = new ArrayList<>();

    // The server's side: whose places those are, and how far it has looked.
    private final List<PadRef> places = new ArrayList<>();
    private final Set<PadRef> listed = new HashSet<>();
    private int lookedAt;
    private boolean allTold;
    private final OnceATick looks = new OnceATick();
    private int sinceLook;
    private int toldSecond = -1;
    private List<FilterContents.Entry> toldThings = List.of();

    // The client's side: what the payloads said.
    private final long[][] chart = new long[CHART_SECONDS][];
    private int columns;
    private int lastSecond = -1;
    private boolean powered = true;
    private int kept;
    private List<FilterContents.Entry> things = List.of();
    private List<Long> amounts = List.of();
    private List<NetworkOverview.Injector> injectors = List.of();
    private int version;
    private int padsVersion;

    /** Server side. */
    public NetworkOverviewMenu(int containerId, Inventory playerInventory, BlockPos pos, @Nullable Direction face,
                               NetworkOverview overview, Tab tab) {
        this(containerId, playerInventory, new LinkedPlace(pos, face), overview, tab);
    }

    private NetworkOverviewMenu(int containerId, Inventory playerInventory, LinkedPlace place,
                                NetworkOverview overview, Tab tab) {
        super(ModMenus.NETWORK_OVERVIEW.get(), containerId);
        this.place = place;
        this.overview = overview;
        this.tab = tab;
        this.viewer = playerInventory.player;
        this.manager = viewer.level() instanceof ServerLevel level ? LinkNetworkManager.get(level.getServer()) : null;
        // Opens on a kind the network carries, so a network of nothing but energy does not open on an empty chart.
        for (TransferKind each : KINDS) {
            if (overview.channels().stream().anyMatch(one -> one.carries(each))) {
                kind = each;
                break;
            }
        }
    }

    /** Client side: what stands over the lists arrives in the opening packet and the rest after it. */
    public NetworkOverviewMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, LinkedPlace.STREAM_CODEC.decode(buffer),
                NetworkOverview.STREAM_CODEC.decode(buffer), Tab.byOrdinal(buffer.readByte()));
    }

    /** Opens the overview of a network the caller has asked about, for a player who stands by {@code place}. */
    public static void open(ServerPlayer player, LinkedPlace place, NetworkOverview overview, Tab tab) {
        Windows.open(player,
                new SimpleMenuProvider((id, inventory, viewer) -> new NetworkOverviewMenu(id, inventory, place, overview, tab),
                        Component.literal(overview.name())),
                buffer -> {
                    LinkedPlace.STREAM_CODEC.encode(buffer, place);
                    NetworkOverview.STREAM_CODEC.encode(buffer, overview);
                    buffer.writeByte(tab.ordinal());
                });
    }

    // ------------------------------------------------------------------ the server's side

    /** Called every tick the window is open: this is what keeps the network counting. */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer player) || !looks.now(player)) {
            return;
        }
        List<Row> rows = lookAtPads();
        if (!rows.isEmpty()) {
            PacketDistributor.sendToPlayer(player, new OverviewPadsPayload(containerId, rows));
        }
        lookAtTraffic().ifPresent(live -> PacketDistributor.sendToPlayer(player, new OverviewLivePayload(containerId, live)));
    }

    /** Keeps the network counting; and what the window has to be told, once a second and at once after a click. */
    public Optional<Live> lookAtTraffic() {
        NetworkLedger traffic = manager == null ? null : manager.watch(overview.id());
        if (traffic == null || traffic.seconds() == toldSecond) {
            return Optional.empty();
        }
        toldSecond = traffic.seconds();
        return Optional.of(live(traffic));
    }

    /**
     * Looks at the next pads of the list, and says which of them are not as the window was told.
     * A pad new on the network is put at the end when a round over the list begins.
     */
    public List<Row> lookAtPads() {
        if (manager == null || allTold && ++sinceLook < LOOK_EVERY) {
            return List.of();
        }
        sinceLook = 0;
        if (lookedAt == 0) {
            for (PadRef ref : manager.pads(overview.id())) {
                if (listed.add(ref)) {
                    places.add(ref);
                    pads.add(null);
                }
            }
        }
        List<Row> rows = new ArrayList<>();
        int to = Math.min(places.size(), lookedAt + PADS_A_LOOK);
        for (int index = lookedAt; index < to; index++) {
            NetworkOverview.Pad now = manager.overviewPad(overview.id(), places.get(index));
            if (!Objects.equals(now, pads.get(index))) {
                pads.set(index, now);
                rows.add(new Row(index, Optional.ofNullable(now)));
            }
        }
        lookedAt = to < places.size() ? to : 0;
        allTold |= lookedAt == 0;
        return rows;
    }

    /** Whose place in the list is whose: a row's button is its place. Server side. */
    public List<PadRef> places() {
        return Collections.unmodifiableList(places);
    }

    private Live live(NetworkLedger traffic) {
        List<Flow> flows = new ArrayList<>();
        for (int each = 0; each < PadFace.CHANNELS; each++) {
            for (TransferKind moved : KINDS) {
                long amount = traffic.lastSecond(each, moved);
                if (amount > 0) {
                    flows.add(new Flow(each, moved, amount));
                }
            }
        }
        List<FilterContents.Entry> named = List.of();
        List<Long> counts = List.of();
        if (tab == Tab.LIVE) {
            List<NetworkLedger.Moved> busiest = traffic.busiest(channel, kind, CELLS);
            named = busiest.stream().map(NetworkLedger.Moved::what).toList();
            counts = busiest.stream().map(NetworkLedger.Moved::amount).toList();
        }
        boolean news = !named.equals(toldThings);
        toldThings = named;
        NetworkOverview now = Objects.requireNonNull(manager).overview(overview.id());
        boolean moved = now != null && !now.equals(overview);
        overview = moved ? now : overview;
        return new Live(tab, kind, channel, traffic.seconds(), traffic.kept(), flows, manager.pays(overview.id(), kind),
                news ? Optional.of(named) : Optional.empty(), counts,
                tab == Tab.INJECTORS ? manager.overviewInjectors(overview.id()) : List.of(),
                moved ? Optional.of(overview) : Optional.empty(), refused);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        refused = false;
        if (id >= BUTTON_TAB_BASE && id < BUTTON_TAB_BASE + Tab.values().length) {
            tab = Tab.byOrdinal(id - BUTTON_TAB_BASE);
        } else if (id >= BUTTON_KIND_BASE && id < BUTTON_KIND_BASE + KINDS.size()) {
            kind = KINDS.get(id - BUTTON_KIND_BASE);
        } else if (id >= BUTTON_CHANNEL_BASE && id <= BUTTON_CHANNEL_BASE + PadFace.CHANNELS) {
            channel = id - BUTTON_CHANNEL_BASE - 1;
        } else if (id >= BUTTON_PAD_BASE && id - BUTTON_PAD_BASE < places.size()) {
            if (openPad(serverPlayer, places.get(id - BUTTON_PAD_BASE))) {
                return true;
            }
            refused = true;
        } else {
            return false;
        }
        // Told on the next tick and not a second from now.
        toldSecond = -1;
        return true;
    }

    /** Opens a pad's own window from here. */
    private boolean openPad(ServerPlayer player, PadRef ref) {
        return Windows.openFrom(player, this::reopen, viewer -> LogicPadMenu.openFromAfar(viewer, ref, new LogicPadMenu.Afar(place, overview.id())));
    }

    /** The overview again after a pad's window, on the same tab, kind and channel. */
    private void reopen(ServerPlayer player) {
        NetworkOverview now = manager != null && manager.canAccess(overview.id(), player) ? manager.overview(overview.id()) : null;
        if (now == null) {
            return;
        }
        open(player, place, now, tab);
        if (player.containerMenu instanceof NetworkOverviewMenu again) {
            again.kind = kind;
            again.channel = channel;
        }
    }

    // ------------------------------------------------------------------ the client's side

    public void acceptPads(List<Row> rows) {
        for (Row row : rows) {
            while (pads.size() <= row.index()) {
                pads.add(null);
            }
            pads.set(row.index(), row.pad().orElse(null));
        }
        version++;
        padsVersion++;
    }

    public void accept(Live live) {
        tab = live.tab();
        kind = live.kind();
        channel = live.channel();
        powered = live.powered();
        kept = live.kept();
        refused = live.refused();
        things = live.things().orElse(things);
        amounts = live.amounts();
        injectors = live.injectors();
        if (live.overview().isPresent()) {
            overview = live.overview().get();
            // A pad's place is written with its dimension where that is not the network's own.
            padsVersion++;
        }
        if (live.kept() > 0 && live.second() != lastSecond) {
            lastSecond = live.second();
            long[] column = new long[PadFace.CHANNELS * TransferKind.all().length];
            for (Flow flow : live.flows()) {
                column[at(flow.channel(), flow.kind())] = flow.amount();
            }
            chart[columns++ % CHART_SECONDS] = column;
        }
        version++;
    }

    private static int at(int channel, TransferKind kind) {
        return Math.floorMod(channel, PadFace.CHANNELS) * TransferKind.all().length + kind.ordinal();
    }

    /** How many seconds the chart has seen, at the most {@link #CHART_SECONDS}. */
    public int seconds() {
        return Math.min(columns, CHART_SECONDS);
    }

    /** What arrived in one second of the picked kind, {@code ago} seconds before the last one. */
    public long second(int channel, int ago) {
        long[] column = ago < seconds() ? chart[(columns - 1 - ago) % CHART_SECONDS] : null;
        if (column == null) {
            return 0;
        }
        if (channel != NetworkLedger.EVERY_CHANNEL) {
            return column[at(channel, kind)];
        }
        long all = 0;
        for (int each = 0; each < PadFace.CHANNELS; each++) {
            all += column[at(each, kind)];
        }
        return all;
    }

    /** What a channel moves of the picked kind a tick: the middle of the last ten seconds, so a pad on a long Delay does not blink. */
    public double perTick(int channel) {
        int over = Math.min(seconds(), NetworkLedger.KEPT);
        long sum = 0;
        for (int ago = 0; ago < over; ago++) {
            sum += second(channel, ago);
        }
        return over == 0 ? 0 : sum / (double) (over * NetworkLedger.SECOND);
    }

    /** Over how many seconds the busiest things are counted. */
    public int kept() {
        return kept;
    }

    /** The picked kind's busiest things, the most first. */
    public List<FilterContents.Entry> things() {
        return things;
    }

    /** How much of one of them came in over those seconds. */
    public long thingAmount(int index) {
        return index >= amounts.size() ? 0 : amounts.get(index);
    }

    /** How much of one of them arrives a tick. */
    public double thingPerTick(int index) {
        return kept == 0 || index >= amounts.size() ? 0 : amounts.get(index) / (double) (kept * NetworkLedger.SECOND);
    }

    /** Goes up whenever something was told, so the screen writes its lines again only then. */
    public int version() {
        return version;
    }

    /** Moves with everything {@link #found} looks at, and not with the figures that come once a second. */
    public int padsVersion() {
        return padsVersion;
    }

    // ------------------------------------------------------------------ readouts

    public NetworkOverview overview() {
        return overview;
    }

    public Tab tab() {
        return tab;
    }

    /** The kind the Live tab is about. */
    public TransferKind kind() {
        return kind;
    }

    /** The channel the Live tab is about, or {@link NetworkLedger#EVERY_CHANNEL}. */
    public int channel() {
        return channel;
    }

    /** Whether any injector holds something; without that only energy and redstone move. */
    public boolean powered() {
        return powered;
    }

    /** Whether the last pad asked for did not open. */
    public boolean refused() {
        return refused;
    }

    /** Every pad the window knows of, by its place; null where one has gone. */
    public List<NetworkOverview.@Nullable Pad> pads() {
        return pads;
    }

    public List<NetworkOverview.Injector> injectors() {
        return injectors;
    }

    /** Whether a pad's window can be asked for from here: it is loaded, and in the dimension the viewer is in. */
    public boolean canOpen(NetworkOverview.Pad pad) {
        return pad.loaded() && pad.at().dimension().equals(viewer.level().dimension());
    }

    /** The kinds that get a button: chemicals only where something registers any. */
    public static List<TransferKind> shownKinds() {
        return KINDS.stream().filter(one -> one != TransferKind.CHEMICAL || Chemicals.present()).toList();
    }

    /** What the button on a pad's row wears. */
    public static Icons.Icon openIcon() {
        return Icons.OPEN;
    }

    /**
     * The pads a search leaves, as their places in {@link #pads()}: those with what was typed in
     * their label, their block's name, their place ("12 64 -7") or their dimension. The pads
     * somebody gave a label come first, by it, the rest as the network has them.
     */
    public List<Integer> found(String typed) {
        String wanted = typed.strip().toLowerCase(Locale.ROOT);
        List<Integer> found = new ArrayList<>();
        for (int index = 0; index < pads.size(); index++) {
            NetworkOverview.Pad pad = pads.get(index);
            if (pad != null && (wanted.isEmpty() || OverviewWindowText.padName(pad).getString().toLowerCase(Locale.ROOT).contains(wanted)
                    || OverviewWindowText.position(overview, pad.at()).getString().toLowerCase(Locale.ROOT).contains(wanted)
                    || pad.loaded() && pad.host().getName().getString().toLowerCase(Locale.ROOT).contains(wanted))) {
                found.add(index);
            }
        }
        found.sort(Comparator.comparing((Integer index) -> pads.get(index).label().isEmpty())
                .thenComparing(index -> pads.get(index).label(), String.CASE_INSENSITIVE_ORDER));
        return found;
    }

    /** The channels that carry the picked kind, in order. */
    public List<NetworkOverview.Channel> channels() {
        return overview.channels().stream().filter(one -> one.carries(kind)).toList();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    /** For as long as the viewer stands by what it was opened from, that stands itself, and the network may still be used. */
    @Override
    public boolean stillValid(Player player) {
        return place.isBy(player) && (manager == null || manager.canAccess(overview.id(), player));
    }
}
