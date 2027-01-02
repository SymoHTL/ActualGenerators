package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.item.PadArea;
import dev.symo.actualgenerators.logistics.CardLink;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedSystems;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRun;
import dev.symo.actualgenerators.logistics.PadSites;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.PadSurvey;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.network.PadAreaPayload;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The window a Config Card opens on the box between its two corners: which kind of block gets the card's pad,
 * on which sides, what that takes, and the two buttons that put the pads on and take them off
 *.
 *
 * <p>The server reads the box once, when the window opens ({@link PadSites}), works out a {@link State} after
 * every press and at the end of a run, and sends it down; the window shows that and nothing it looked up
 * itself. While a run goes on only how far it is travels, every few ticks.
 */
public class PadAreaMenu extends AbstractContainerMenu implements Turns {
    public static final int BUTTON_PLACE = 0;
    public static final int BUTTON_TAKE_OFF = 1;
    public static final int BUTTON_STOP = 2;
    /** Whether a pad that stands there already is set up like the card's too. */
    public static final int BUTTON_ALSO = 3;
    /** {@code BUTTON_SIDE_BASE + side} lights a side of the blocks or puts it out. */
    public static final int BUTTON_SIDE_BASE = 8;
    /** {@code BUTTON_KIND_BASE + row} chooses a kind of block. */
    public static final int BUTTON_KIND_BASE = NetworkPickerMenu.LIST_ROOM;

    /** How often a window hears how far its run is. */
    private static final int TOLD_EVERY = 4;

    public static final int WIDTH = 316;
    public static final int HEIGHT = 240;
    public static final int ROWS = 5;
    private static final int ROW_Y = 39;
    private static final int ROW_HEIGHT = 20;
    /** Pad, Filter and an upgrade a slot: the most kinds of thing one pad takes. */
    public static final int COSTS = 2 + PadFace.UPGRADE_SLOTS;
    public static final int FACTS = 6;

    // At the left the kinds of block, and under them what there is to say and the buttons; at the right the sides, and what the pads take.

    public static final MachineLayout.Box KINDS_GLASS = new MachineLayout.Box("kinds' glass", 5, 36, 197, 107);
    public static final MachineLayout.Box FACTS_GLASS = new MachineLayout.Box("facts' glass", 5, 146, 197, 89);
    public static final MachineLayout.Box SIDES_GLASS = new MachineLayout.Box("sides' glass", 205, 36, 106, 70);
    public static final MachineLayout.Box COSTS_GLASS = new MachineLayout.Box("costs' glass", 205, 109, 106, 126);

    public static final MachineLayout.Box TITLE = new MachineLayout.Box("title", 27, 8, 282, 9);
    /** The network and the label of the pad on the card. */
    public static final MachineLayout.Box NETWORK = new MachineLayout.Box("network", 8, 25, 170, 9);
    public static final MachineLayout.Box LABEL = new MachineLayout.Box("label", 204, 25, 104, 9);
    public static final MachineLayout.Box SCROLLBAR = new MachineLayout.Box("scrollbar", 196, ROW_Y, 4, ROWS * ROW_HEIGHT - 1);
    /** Where the side panel would stand for its cross of faces to land in the middle of the sides' glass. */
    static final MachineLayout.Box CROSS = new MachineLayout.Box("sides", 221, 13, 74, 114);
    public static final MachineLayout.Box PLACE_BUTTON = new MachineLayout.Box("place button", 9, 216, 82, 15);
    /** In Place's own spot: while a run goes on there is only this one. */
    public static final MachineLayout.Box STOP_BUTTON = PLACE_BUTTON;
    public static final MachineLayout.Box TAKE_OFF_BUTTON = new MachineLayout.Box("take off button", 94, 216, 83, 15);
    public static final MachineLayout.Box ALSO_BUTTON = new MachineLayout.Box("set up too button", 180, 215, 17, 17);

    /** A row of the list of kinds. */
    public static MachineLayout.Box row(int index) {
        return new MachineLayout.Box("row " + index, 9, ROW_Y + index * ROW_HEIGHT, 185, ROW_HEIGHT - 1);
    }

    public static MachineLayout.Box rowPicture(int index) {
        return PadWindowText.part(row(index), "picture", 2, 1, 16, 16);
    }

    /** One face of the cross: the blocks' sides as the player saw them when the window opened. */
    public static MachineLayout.Box side(RelativeSide side) {
        return WindowText.face(CROSS, side);
    }

    /** One thing a pad takes: its picture, and beside it how many of it are needed and there. */
    public static MachineLayout.Box cost(int index) {
        return new MachineLayout.Box("cost " + index, 208, 112 + index * 24, 100, CostText.TILE_HEIGHT);
    }

    public static MachineLayout.Box fact(int index) {
        return new MachineLayout.Box("fact " + index, 9, 150 + index * 10, 192, 9);
    }

    /** Everything the window draws, for the test that no two things share a place. */
    public static List<MachineLayout.Box> chrome() {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(MachineLayout.WIDE_HEADER_PICTURE, TITLE, NETWORK, LABEL, SCROLLBAR, PLACE_BUTTON,
                TAKE_OFF_BUTTON, ALSO_BUTTON));
        for (int index = 0; index < ROWS; index++) {
            boxes.add(row(index));
        }
        for (RelativeSide side : RelativeSide.values()) {
            boxes.add(side(side));
        }
        for (int index = 0; index < COSTS; index++) {
            boxes.add(cost(index));
        }
        for (int index = 0; index < FACTS; index++) {
            boxes.add(fact(index));
        }
        return boxes;
    }

    // ------------------------------------------------------------------ what the window knows

    /** A kind of block in the box, and how many of it there are. */
    public record Kind(Block block, int count) {
        static final StreamCodec<RegistryFriendlyByteBuf, Kind> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.registry(Registries.BLOCK), Kind::block,
                ByteBufCodecs.VAR_INT, Kind::count,
                Kind::new);
    }

    /**
     * What stays the same while the window is open.
     *
     * @param network the card's network by its name; empty for a card off a pad on none
     * @param gone    the card's network is not there any more
     * @param trouble why the storage system the card is linked to pays nothing
     * @param front   the side of the blocks the player looked at
     */
    public record Head(String network, int colour, boolean gone, Optional<LinkedSystems.Trouble> trouble, String label, int width, int height, int depth,
                       Direction front, List<Kind> kinds) {
        static final StreamCodec<RegistryFriendlyByteBuf, Head> STREAM_CODEC = StreamCodec.of((buffer, head) -> {
            buffer.writeUtf(head.network);
            buffer.writeInt(head.colour);
            buffer.writeBoolean(head.gone);
            ByteBufCodecs.optional(LinkedSystems.Trouble.STREAM_CODEC).encode(buffer, head.trouble);
            buffer.writeUtf(head.label);
            buffer.writeVarInt(head.width).writeVarInt(head.height).writeVarInt(head.depth);
            buffer.writeEnum(head.front);
            Kind.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buffer, head.kinds);
        }, buffer -> new Head(buffer.readUtf(), buffer.readInt(), buffer.readBoolean(),
                ByteBufCodecs.optional(LinkedSystems.Trouble.STREAM_CODEC).decode(buffer), buffer.readUtf(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readEnum(Direction.class),
                Kind.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buffer)));
    }

    /**
     * What the window shows of the choice.
     *
     * @param kind  the row that is chosen
     * @param sides a bit for each side of the blocks that gets a pad, by {@link Direction#get3DDataValue()}
     * @param also  whether pads that stand there are set up like the card's
     */
    public record State(int kind, int sides, boolean also, PadSurvey.Result found, Optional<PadRun.Tally> run) {
        public static final State EMPTY = new State(0, 0, false, PadSurvey.Result.NOTHING, Optional.empty());

        public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, State::kind,
                ByteBufCodecs.VAR_INT, State::sides,
                ByteBufCodecs.BOOL, State::also,
                PadSurvey.Result.STREAM_CODEC, State::found,
                ByteBufCodecs.optional(PadRun.Tally.STREAM_CODEC), State::run,
                State::new);

        public boolean lit(Direction side) {
            return (sides & 1 << side.get3DDataValue()) != 0;
        }

        public boolean running() {
            return run.filter(tally -> tally.end() == PadRun.End.RUNNING).isPresent();
        }
    }

    private final Head head;
    private State state;
    /** The server's own: what the box holds, and the card the window is open on. Null on a client. */
    private final @Nullable PadSites sites;
    private final @Nullable PadSnapshot card;
    private final @Nullable PadArea area;
    private final @Nullable CardLink link;
    private final @Nullable ServerPlayer viewer;
    private @Nullable PadRun run;
    private int sinceTold;
    /** A choice was made that nobody has looked at the box for yet. */
    private boolean unseen;

    public PadAreaMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, Head.STREAM_CODEC.decode(buffer), State.STREAM_CODEC.decode(buffer), null, null, null, null, null);
    }

    private PadAreaMenu(int containerId, Head head, State state, @Nullable PadSites sites, @Nullable PadSnapshot card,
                        @Nullable PadArea area, @Nullable CardLink link, @Nullable ServerPlayer viewer) {
        super(ModMenus.PAD_AREA.get(), containerId);
        this.head = head;
        this.state = state;
        this.sites = sites;
        this.card = card;
        this.area = area;
        this.link = link;
        this.viewer = viewer;
        this.run = viewer == null ? null : PadRun.of(viewer);
    }

    /** A window with nothing in it, for the tests that walk every window. */
    public static PadAreaMenu empty(int containerId) {
        return new PadAreaMenu(containerId, new Head("", 0, false, Optional.empty(), "", 1, 1, 1, Direction.NORTH, List.of()), State.EMPTY,
                null, null, null, null, null);
    }

    /**
     * Opens it on a box with both its corners.
     *
     * @param link    the storage system the card is linked to
     * @param clicked the block the card was used on: its kind is the one that is chosen, and the side it was
     *                used on the one that is lit
     */
    public static void open(ServerPlayer player, PadArea area, PadSnapshot card, @Nullable CardLink link, BlockPos clicked, Direction side) {
        BoundingBox box = area.box().orElse(null);
        if (box == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
        PadSites sites = new PadSites(level, area, level.getBlockState(clicked).getBlock());
        UUID network = card.network().orElse(null);
        Head head = new Head(network == null ? "" : manager.networkName(network), manager.colour(network),
                network != null && !manager.exists(network), LinkedSystems.troubleOf(player, link), card.label(),
                box.getXSpan(), box.getYSpan(), box.getZSpan(), player.getDirection().getOpposite(),
                sites.kinds().stream().map(kind -> new Kind(kind.block(), kind.count())).toList());
        PadRun run = PadRun.of(player);
        State state = look(player, sites, card, link, 0, 1 << side.get3DDataValue(), false,
                Optional.ofNullable(run).map(PadRun::tally));
        Windows.open(player, new SimpleMenuProvider(
                (id, inventory, viewer) -> new PadAreaMenu(id, head, state, sites, card, area, link, player),
                PadAreaWindowText.titleOf(head.width(), head.height(), head.depth())), buffer -> {
            Head.STREAM_CODEC.encode(buffer, head);
            State.STREAM_CODEC.encode(buffer, state);
        });
    }

    private static State look(ServerPlayer player, PadSites sites, PadSnapshot card, @Nullable CardLink link, int kind, int sides, boolean also,
                              Optional<PadRun.Tally> run) {
        return new State(kind, sides, also, PadSurvey.of(player, sites, card, link, block(sites, kind), sides, also).result(), run);
    }

    private static @Nullable Block block(PadSites sites, int kind) {
        return kind < sites.kinds().size() ? sites.kinds().get(kind).block() : null;
    }

    public Head head() {
        return head;
    }

    public State state() {
        return state;
    }

    /** Applied on the client, when the server says so. */
    public void update(State state) {
        this.state = state;
    }

    // ------------------------------------------------------------------ what may be pressed

    public boolean canPlace() {
        return !state.running() && !head.gone && state.found.payable() > 0;
    }

    public boolean canTakeOff() {
        return !state.running() && state.found.own() > 0;
    }

    /** There only with a pad on one of the lit sides: with none it would change nothing. */
    public boolean showsAlso() {
        return !state.running() && state.found.standing() > 0;
    }

    /** The sides, and whether pads that stand there are set up too; none while a run goes on. */
    @Override
    public List<Turn> turns() {
        List<Turn> turns = new ArrayList<>();
        if (state.running()) {
            return turns;
        }
        if (showsAlso()) {
            turns.add(Turn.eitherWay(ALSO_BUTTON, BUTTON_ALSO, state.also));
        }
        for (RelativeSide side : RelativeSide.all()) {
            Direction facing = side.toDirection(head.front());
            turns.add(Turn.toggle(side(side), BUTTON_SIDE_BASE + facing.get3DDataValue(), state.lit(facing)));
        }
        return turns;
    }

    /** A side the pads go on, blue in a white edge as a picked row is; or one they do not. */
    public static WindowColours.Look sideLook(boolean lit) {
        return WindowColours.Look.picked(lit);
    }

    /** What the button wears: two arrows past each other for "set up too", a barred spot for "left alone". */
    public static Icons.Icon alsoIcon(boolean also) {
        return also ? Icons.SWAP : Icons.LEFT_ALONE;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer != viewer || sites == null || card == null
                || !stillValid(player)) {
            return false;
        }
        if (id == BUTTON_STOP) {
            if (!state.running() || run == null) {
                return false;
            }
            run.stop();
            choose(serverPlayer, state.kind, state.sides, state.also, Optional.of(run.tally()));
            return true;
        }
        if (state.running()) {
            return false;
        }
        if (id == BUTTON_PLACE && canPlace() || id == BUTTON_TAKE_OFF && canTakeOff()) {
            if (!Costly.allows(serverPlayer)) {
                return false;
            }
            PadRun.Job job = id == BUTTON_PLACE ? PadRun.Job.PLACE : PadRun.Job.TAKE_OFF;
            // What the window last said may be minutes old: the run goes through what is there now.
            sites.forget();
            Block kind = block(sites, state.kind);
            PadSurvey survey = PadSurvey.of(serverPlayer, sites, card, link, kind, state.sides, state.also);
            PadRun started = kind == null ? null : PadRun.start(serverPlayer, card, link, job, kind,
                    job == PadRun.Job.PLACE ? survey.place() : survey.takeOff());
            if (started != null) {
                run = started;
            }
            show(serverPlayer, new State(state.kind, state.sides, state.also, survey.result(),
                    Optional.ofNullable(started).map(PadRun::tally)));
            return started != null;
        }
        if (id == BUTTON_ALSO && showsAlso()) {
            choose(serverPlayer, state.kind, state.sides, !state.also, Optional.empty());
            return true;
        }
        if (id >= BUTTON_SIDE_BASE && id < BUTTON_SIDE_BASE + Direction.values().length) {
            choose(serverPlayer, state.kind, state.sides ^ 1 << id - BUTTON_SIDE_BASE, state.also, Optional.empty());
            return true;
        }
        int row = id - BUTTON_KIND_BASE;
        if (row >= 0 && row < sites.kinds().size()) {
            choose(serverPlayer, row, state.sides, state.also, Optional.empty());
            return true;
        }
        return false;
    }

    /** The box is looked through for what was chosen, at once or, for a client that sends without end, on a later tick. */
    private void choose(ServerPlayer player, int kind, int sides, boolean also, Optional<PadRun.Tally> run) {
        unseen = !Costly.allows(player);
        if (unseen) {
            state = new State(kind, sides, also, PadSurvey.Result.NOTHING, run);
        } else {
            look(player, kind, sides, also, run);
        }
    }

    private void look(ServerPlayer player, int kind, int sides, boolean also, Optional<PadRun.Tally> run) {
        if (run.isPresent()) {
            sites.forget();
        }
        show(player, look(player, sites, card, link, kind, sides, also, run));
    }

    private void show(ServerPlayer player, State now) {
        state = now;
        sinceTold = 0;
        PacketDistributor.sendToPlayer(player, new PadAreaPayload(containerId, now));
    }

    /** Asked every tick by the game while the window is open: how far the run is, and once more when it is over. */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer != null && unseen) {
            choose(viewer, state.kind, state.sides, state.also, state.run);
        }
        if (viewer == null || run == null || !state.running()) {
            return;
        }
        PadRun.Tally now = run.tally();
        if (now.end() != PadRun.End.RUNNING) {
            look(viewer, state.kind, state.sides, state.also, Optional.of(now));
        } else if (++sinceTold >= TOLD_EVERY) {
            show(viewer, new State(state.kind, state.sides, state.also, state.found, Optional.of(now)));
        }
    }

    // ------------------------------------------------------------------ the card in the hand

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    /** Open as long as the card with this pad and these corners is in the main hand. */
    @Override
    public boolean stillValid(Player player) {
        if (card == null || area == null) {
            return true;
        }
        ItemStack held = player.getMainHandItem();
        return area.dimension().equals(player.level().dimension())
                && area.equals(held.get(ModDataComponents.PAD_AREA.get()))
                && card.equals(held.get(ModDataComponents.PAD_CONFIG.get()));
    }
}
