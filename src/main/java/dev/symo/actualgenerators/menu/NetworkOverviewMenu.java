package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.NetworkTraffic;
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
 * on a network's row; Back is the picker again.
 *
 * <p>Nothing in it changes the network. A pad's row opens that pad's own window from here ({@link
 * LogicPadMenu#openFromAfar}), and what is set there is set under that window's rules.
 *
 * <p><b>What it costs.</b> While it is open the network writes down what it moves ({@link
 * NetworkTraffic}); nobody looking, nothing is counted. The window is told once a second. The pads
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

    public static final int BUTTON_BACK = 0;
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

    public static final int WIDTH = MachineLayout.WIDTH;
    public static final int HEIGHT = 234;

    public static final MachineLayout.Box TITLE = new MachineLayout.Box("title", 8, 6, 160, 9);
    /** Whose the network is and who may use it. */
    public static final MachineLayout.Box SUBTITLE = new MachineLayout.Box("subtitle", 8, 17, 160, 9);
    /**
     * Where reach is measured from, on a line of its own: on the owner's line its three numbers
     * never fitted, and the window said "Centre" and stopped.
     */
    public static final MachineLayout.Box CENTRE = new MachineLayout.Box("centre", 8, 28, 160, 9);
    public static final MachineLayout.Box BACK_BUTTON = new MachineLayout.Box("back button", 8, 214, 60, 14);
    /** Beside Back: why the pad just asked for did not open. */
    public static final MachineLayout.Box NOTICE = new MachineLayout.Box("notice", 72, 217, 96, 9);

    // ------------------------------------------------------------------ the Live tab

    /** What moves on the picked channel, right of the kinds. */
    public static final MachineLayout.Box TOTAL = new MachineLayout.Box("total", 90, 60, 78, 9);
    public static final MachineLayout.Box CHART = new MachineLayout.Box("chart", 8, 73, CHART_SECONDS + 2, 38);
    /** The chart's highest second, at its top right. */
    public static final MachineLayout.Box PEAK = new MachineLayout.Box("peak", 133, 74, 35, 9);
    public static final int CHANNEL_ROWS = 4;
    /** Energy has no things to name, so its channels get their room. */
    public static final int ENERGY_CHANNEL_ROWS = 8;
    private static final int CHANNEL_Y = 113;
    private static final int CHANNEL_HEIGHT = 12;
    /** Over the busiest things; and where there is no power, that instead. */
    public static final MachineLayout.Box BUSIEST = new MachineLayout.Box("busiest", 8, 163, 160, 9);
    public static final int CELLS_ACROSS = 8;
    public static final int CELLS = 2 * CELLS_ACROSS;

    // ------------------------------------------------------------------ the lists

    public static final int ROW_HEIGHT = 19;
    public static final MachineLayout.Box SEARCH = new MachineLayout.Box("search", 8, 57, 158, 14);
    public static final int PAD_ROWS = 7;
    private static final int PAD_Y = 74;
    public static final int INJECTOR_ROWS = 8;
    private static final int INJECTOR_Y = 57;

    /** As wide as its word needs in either language. */
    public static MachineLayout.Box tab(Tab tab) {
        return switch (tab) {
            case LIVE -> new MachineLayout.Box("live tab", 8, 40, 44, 13);
            case PADS -> new MachineLayout.Box("pads tab", 54, 40, 44, 13);
            case INJECTORS -> new MachineLayout.Box("injectors tab", 100, 40, 68, 13);
        };
    }

    public static MachineLayout.Box kind(int index) {
        return new MachineLayout.Box("kind " + index, 8 + index * 20, 57, 18, 14);
    }

    public static MachineLayout.Box channel(int index) {
        return new MachineLayout.Box("channel " + index, 8, CHANNEL_Y + index * CHANNEL_HEIGHT, 158, CHANNEL_HEIGHT);
    }

    public static MachineLayout.Box channelBar(int rows) {
        return new MachineLayout.Box("channels' scrollbar", 168, CHANNEL_Y, 4, rows * CHANNEL_HEIGHT);
    }

    public static MachineLayout.Box cell(int index) {
        return new MachineLayout.Box("busiest " + index, 8 + index % CELLS_ACROSS * 18, 174 + index / CELLS_ACROSS * 18, 18, 18);
    }

    /** The rows of the pads' or the injectors' list. */
    public static MachineLayout.Box row(Tab tab, int index) {
        return new MachineLayout.Box("row " + index, 8, (tab == Tab.PADS ? PAD_Y : INJECTOR_Y) + index * ROW_HEIGHT, 158, ROW_HEIGHT);
    }

    /** On a pad's row: opens its window from here. */
    public static MachineLayout.Box openButton(int index) {
        MachineLayout.Box row = row(Tab.PADS, index);
        return new MachineLayout.Box("open button", row.x() + row.width() - 16, row.y() + 2, 15, 15);
    }

    public static MachineLayout.Box listBar(Tab tab) {
        int rows = rows(tab);
        return new MachineLayout.Box("scrollbar", 168, row(tab, 0).y(), 4, rows * ROW_HEIGHT);
    }

    public static int rows(Tab tab) {
        return tab == Tab.PADS ? PAD_ROWS : INJECTOR_ROWS;
    }

    /** Everything the window draws on one tab, for the layout test. */
    public static List<MachineLayout.Box> chrome(Tab tab, boolean energy) {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(TITLE, SUBTITLE, CENTRE, BACK_BUTTON, NOTICE));
        for (Tab each : Tab.values()) {
            boxes.add(tab(each));
        }
        if (tab == Tab.LIVE) {
            for (int index = 0; index < KINDS.size(); index++) {
                boxes.add(kind(index));
            }
            boxes.addAll(List.of(TOTAL, CHART, PEAK));
            int rows = energy ? ENERGY_CHANNEL_ROWS : CHANNEL_ROWS;
            for (int index = 0; index < rows; index++) {
                boxes.add(channel(index));
            }
            boxes.add(channelBar(rows));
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
            boxes.add(row(tab, index));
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
    private final boolean returnToBlock;
    private final Player viewer;
    /** On the server; null on a client. */
    private final @Nullable LinkNetworkManager manager;

    private NetworkOverview overview;
    private Tab tab;
    private TransferKind kind = TransferKind.ITEM;
    private int channel = NetworkTraffic.EVERY_CHANNEL;
    private boolean refused;

    /** The pads by their place in the list; null where one has gone. */
    private final List<NetworkOverview.@Nullable Pad> pads = new ArrayList<>();

    // The server's side: whose places those are, and how far it has looked.
    private final List<PadRef> places = new ArrayList<>();
    private final Set<PadRef> listed = new HashSet<>();
    private int lookedAt;
    private boolean allTold;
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

    /** Server side. */
    public NetworkOverviewMenu(int containerId, Inventory playerInventory, BlockPos pos, @Nullable Direction face,
                               boolean returnToBlock, NetworkOverview overview, Tab tab) {
        this(containerId, playerInventory, new LinkedPlace(pos, face), returnToBlock, overview, tab);
    }

    private NetworkOverviewMenu(int containerId, Inventory playerInventory, LinkedPlace place,
                                boolean returnToBlock, NetworkOverview overview, Tab tab) {
        super(ModMenus.NETWORK_OVERVIEW.get(), containerId);
        this.place = place;
        this.returnToBlock = returnToBlock;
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
        this(containerId, playerInventory, LinkedPlace.STREAM_CODEC.decode(buffer), buffer.readBoolean(),
                NetworkOverview.STREAM_CODEC.decode(buffer), Tab.byOrdinal(buffer.readByte()));
    }

    /** Opens the overview over the picker that asked for it; Back reopens that picker. */
    public static void open(ServerPlayer player, LinkedPlace place, boolean returnToBlock,
                            NetworkOverview overview, Tab tab) {
        player.openMenu(
                new SimpleMenuProvider((id, inventory, viewer) ->
                        new NetworkOverviewMenu(id, inventory, place, returnToBlock, overview, tab),
                        Component.literal(overview.name())),
                buffer -> {
                    LinkedPlace.STREAM_CODEC.encode(buffer, place);
                    buffer.writeBoolean(returnToBlock);
                    NetworkOverview.STREAM_CODEC.encode(buffer, overview);
                    buffer.writeByte(tab.ordinal());
                });
    }

    // ------------------------------------------------------------------ the server's side

    /** Called every tick the window is open: this is what keeps the network counting. */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer player)) {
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
        NetworkTraffic traffic = manager == null ? null : manager.watch(overview.id());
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

    private Live live(NetworkTraffic traffic) {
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
            List<NetworkTraffic.Moved> busiest = traffic.busiest(channel, kind, CELLS);
            named = busiest.stream().map(NetworkTraffic.Moved::what).toList();
            counts = busiest.stream().map(NetworkTraffic.Moved::amount).toList();
        }
        boolean news = !named.equals(toldThings);
        toldThings = named;
        NetworkOverview now = Objects.requireNonNull(manager).overview(overview.id());
        boolean moved = now != null && !now.equals(overview);
        overview = moved ? now : overview;
        return new Live(tab, kind, channel, traffic.seconds(), traffic.kept(), flows, manager.power(overview.id()) > 0,
                news ? Optional.of(named) : Optional.empty(), counts,
                tab == Tab.INJECTORS ? manager.overviewInjectors(overview.id()) : List.of(),
                moved ? Optional.of(overview) : Optional.empty(), refused);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        if (id == BUTTON_BACK) {
            NetworkPickerMenu.open(serverPlayer, level, place.pos(), place.face(), returnToBlock);
            return true;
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

    /**
     * Opens a pad's own window from here. The pad has to be loaded, still on this network and in
     * the player's own dimension, and the claim it stands in has to let them use it as if they
     * stood before it.
     */
    private boolean openPad(ServerPlayer player, PadRef ref) {
        PadFace pad = manager == null || !ref.at().dimension().equals(player.level().dimension()) ? null : manager.loadedPad(ref);
        if (pad == null || !overview.id().equals(pad.networkId())
                || !ConfigCardItem.mayTouch(player, ref.at().pos(), ref.face())) {
            return false;
        }
        LogicPadMenu.openFromAfar(player, pad, new LogicPadMenu.Afar(place, returnToBlock, overview.id()));
        return true;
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
        overview = live.overview().orElse(overview);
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
        if (channel != NetworkTraffic.EVERY_CHANNEL) {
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
        int over = Math.min(seconds(), NetworkTraffic.KEPT);
        long sum = 0;
        for (int ago = 0; ago < over; ago++) {
            sum += second(channel, ago);
        }
        return over == 0 ? 0 : sum / (double) (over * NetworkTraffic.SECOND);
    }

    /** Over how many seconds the busiest things are counted. */
    public int kept() {
        return kept;
    }

    /** The picked kind's busiest things, the most first. */
    public List<FilterContents.Entry> things() {
        return things;
    }

    /** How much of one of them arrives a tick. */
    public double thingPerTick(int index) {
        return kept == 0 || index >= amounts.size() ? 0 : amounts.get(index) / (double) (kept * NetworkTraffic.SECOND);
    }

    /** Goes up whenever something was told, so the screen writes its lines again only then. */
    public int version() {
        return version;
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

    /** The channel the Live tab is about, or {@link NetworkTraffic#EVERY_CHANNEL}. */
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
