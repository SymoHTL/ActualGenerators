package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.logistics.CardLink;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedSystems;
import dev.symo.actualgenerators.logistics.MachineRun;
import dev.symo.actualgenerators.logistics.MachineSurvey;
import dev.symo.actualgenerators.logistics.SystemStore;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.network.MachineCardPayload;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * The window a Config Card with a machine on it opens on a machine: what it takes along, whether for this one or for all that
 * touch it, what their upgrades cost and what comes back.
 *
 * <p>The server walks from machine to machine once, as the window opens ({@link MachineSurvey#around}), works out a
 * {@link State} after every press, and sends it down; the window shows that and nothing it looked up itself. What is switched
 * off stays so on the card. The press on Set Up closes the window, and the run tells how it went ({@link MachineRun}).
 */
public class MachineCardMenu extends AbstractContainerMenu implements Turns {
    public static final int BUTTON_SET_UP = 0;
    public static final int BUTTON_THIS_ONE = 1;
    public static final int BUTTON_TOUCHING = 2;
    /** {@code BUTTON_PART_BASE + part} puts a part of what the card takes along out, or lights it. */
    public static final int BUTTON_PART_BASE = 8;

    public static final int WIDTH = 236;
    public static final int HEIGHT = 238;
    /** Four upgrades, a tier and a Filter; an Energy Injector has fewer. */
    public static final int COSTS = 6;
    public static final int FACTS = 5;
    /** So many kinds of thing that come back have a picture; the tooltip names them all. */
    public static final int BACKS = 3;

    // From the top: what comes along, for how many, what that takes, and what there is to say of it.

    public static final MachineLayout.Box TITLE = new MachineLayout.Box("title", 27, 8, 202, 9);
    public static final MachineLayout.Box TAKES = new MachineLayout.Box("takes along", 8, 24, 42, 9);
    /** The machine the card was copied from, where that is another kind. */
    public static final MachineLayout.Box FROM = new MachineLayout.Box("copied from", 52, 24, 176, 9);
    public static final MachineLayout.Box THIS_BUTTON = new MachineLayout.Box("this one button", 8, 56, 88, 15);
    public static final MachineLayout.Box TOUCHING_BUTTON = new MachineLayout.Box("touching button", 99, 56, 129, 15);
    public static final MachineLayout.Box COSTS_GLASS = new MachineLayout.Box("costs' glass", 5, 75, 226, 70);
    public static final MachineLayout.Box NO_COSTS = new MachineLayout.Box("no costs", 10, 106, 216, 9);
    public static final MachineLayout.Box FACTS_GLASS = new MachineLayout.Box("facts' glass", 5, 148, 226, 68);
    public static final MachineLayout.Box BACK = new MachineLayout.Box("comes back", 9, 202, 68, 9);
    public static final MachineLayout.Box SET_UP_BUTTON = new MachineLayout.Box("set up button", 8, 219, 137, 15);
    /** The client's alone: it closes the window. */
    public static final MachineLayout.Box CANCEL_BUTTON = new MachineLayout.Box("cancel button", 148, 219, 80, 15);

    /** The switches of what comes along, in the order of the card's parts; only the ones both machines have. */
    public static MachineLayout.Box part(int index) {
        return new MachineLayout.Box("part " + index, 8 + index * 20, 35, 17, 17);
    }

    /** One thing the press takes: its picture, and beside it how many are needed and there. */
    public static MachineLayout.Box cost(int index) {
        return new MachineLayout.Box("cost " + index, 7 + index % 2 * 112, 77 + index / 2 * CostText.TILE_HEIGHT, 110, CostText.TILE_HEIGHT);
    }

    public static MachineLayout.Box fact(int index) {
        return new MachineLayout.Box("fact " + index, 9, 150 + index * 10, 218, 9);
    }

    /** One thing that comes back: its picture, and how many of it. */
    public static MachineLayout.Box back(int index) {
        return new MachineLayout.Box("back " + index, 80 + index * 49, 199, 49, 16);
    }

    /** Everything the window draws, for the test that no two things share a place. */
    public static List<MachineLayout.Box> chrome() {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(MachineLayout.WIDE_HEADER_PICTURE, TITLE, TAKES, FROM, THIS_BUTTON, TOUCHING_BUTTON,
                BACK, SET_UP_BUTTON, CANCEL_BUTTON));
        for (CardPart each : CardPart.values()) {
            boxes.add(part(each.ordinal()));
        }
        for (int index = 0; index < COSTS; index++) {
            boxes.add(cost(index));
        }
        for (int index = 0; index < FACTS; index++) {
            boxes.add(fact(index));
        }
        for (int index = 0; index < BACKS; index++) {
            boxes.add(back(index));
        }
        return boxes;
    }

    // ------------------------------------------------------------------ what the window knows

    /** What there is to say of the network on the card. */
    public enum CardNetwork {
        /** None on it, or one this player may put an injector on. */
        FINE,
        GONE,
        NOT_YOURS
    }

    /**
     * What stays the same while the window is open.
     *
     * @param target   the kind of machine it is open on
     * @param from     the kind that was copied, where that is another one
     * @param parts    what both have
     * @param trouble  why the storage system the card is linked to pays nothing
     * @param left     goods of the copied machine that are not on the card, by key
     * @param machines the touching ones that are the player's to set, the clicked one first and the nearest next
     * @param others   the touching ones that are not
     * @param foreign  how many of the others are on a network that is not theirs
     * @param more     whether more touch than one press sets up
     */
    public record Head(Block target, Optional<Block> from, List<CardPart> parts, CardNetwork network, Optional<LinkedSystems.Trouble> trouble, List<String> left,
                       List<BlockPos> machines, List<BlockPos> others, int foreign, boolean more) {
        static final Head EMPTY = new Head(Blocks.AIR, Optional.empty(), List.of(), CardNetwork.FINE, Optional.empty(), List.of(), List.of(),
                List.of(), 0, false);

        static final StreamCodec<RegistryFriendlyByteBuf, Head> STREAM_CODEC = StreamCodec.of((buffer, head) -> {
            ByteBufCodecs.registry(Registries.BLOCK).encode(buffer, head.target);
            ByteBufCodecs.optional(ByteBufCodecs.registry(Registries.BLOCK)).encode(buffer, head.from);
            CardPart.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buffer, head.parts);
            buffer.writeEnum(head.network);
            ByteBufCodecs.optional(LinkedSystems.Trouble.STREAM_CODEC).encode(buffer, head.trouble);
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).encode(buffer, head.left);
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buffer, head.machines);
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buffer, head.others);
            buffer.writeVarInt(head.foreign);
            buffer.writeBoolean(head.more);
        }, buffer -> new Head(ByteBufCodecs.registry(Registries.BLOCK).decode(buffer),
                ByteBufCodecs.optional(ByteBufCodecs.registry(Registries.BLOCK)).decode(buffer),
                CardPart.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buffer), buffer.readEnum(CardNetwork.class),
                ByteBufCodecs.optional(LinkedSystems.Trouble.STREAM_CODEC).decode(buffer),
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buffer),
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buffer), BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buffer),
                buffer.readVarInt(), buffer.readBoolean()));

        public int refused() {
            return others.size() - foreign;
        }

        /** Whether there is a choice between this one and all of them. */
        public boolean touches() {
            return machines.size() > 1;
        }
    }

    /**
     * What the window shows of the choice.
     *
     * @param lit a bit for each part that comes along, by its ordinal
     * @param all whether all that touch are set up, or only the clicked one
     */
    public record State(int lit, boolean all, MachineSurvey.Result found) {
        static final State EMPTY = new State(0, false, MachineSurvey.Result.NOTHING);

        public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, State::lit,
                ByteBufCodecs.BOOL, State::all,
                MachineSurvey.Result.STREAM_CODEC, State::found,
                State::new);

        public boolean lit(CardPart part) {
            return (lit & 1 << part.ordinal()) != 0;
        }
    }

    /** What the server works it out from. */
    private record Source(ServerPlayer viewer, Direction face, Supplier<@Nullable SystemStore> system) {
    }

    private final Head head;
    private State state;
    /** The server's own; null on a client. */
    private final @Nullable Source source;
    private @Nullable MachineConfigSnapshot card;
    /** A choice was made that nobody has worked out yet. */
    private boolean unseen;

    public MachineCardMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, Head.STREAM_CODEC.decode(buffer), State.STREAM_CODEC.decode(buffer), null, null);
    }

    private MachineCardMenu(int containerId, Head head, State state, @Nullable Source source, @Nullable MachineConfigSnapshot card) {
        super(ModMenus.MACHINE_CARD.get(), containerId);
        this.head = head;
        this.state = state;
        this.source = source;
        this.card = card;
    }

    /** A window with nothing in it, for the tests that walk every window. */
    public static MachineCardMenu empty(int containerId) {
        return new MachineCardMenu(containerId, Head.EMPTY, State.EMPTY, null, null);
    }

    /**
     * Opens it on the machine the card was used on, which has let the player in; false where the machine is not theirs to set up.
     *
     * @param link the storage system the card is linked to
     */
    public static boolean open(ServerPlayer player, MachineConfigSnapshot card, @Nullable CardLink link, MachineBlockEntity machine, Direction face) {
        MachineSurvey.Touching touching = MachineSurvey.around(player, card, machine.getBlockPos(), face);
        if (touching.machines().isEmpty() || !touching.machines().getFirst().equals(machine.getBlockPos())) {
            // A claim lets a click through that it holds back where a card asks for one.
            return false;
        }
        Head head = new Head(touching.kind(), card.isOf(machine) ? Optional.empty() : Optional.ofNullable(card.block()),
                List.copyOf(card.partsFor(machine)), networkOf(card, player), LinkedSystems.troubleOf(player, link), card.left(),
                touching.machines(), touching.others(),
                touching.foreign(), touching.more());
        Source source = new Source(player, face, MachineRun.systemFor(player, card, link));
        State state = look(source, head, card, false);
        Windows.open(player, new SimpleMenuProvider((id, inventory, viewer) -> new MachineCardMenu(id, head, state, source, card),
                touching.kind().getName()), buffer -> {
            Head.STREAM_CODEC.encode(buffer, head);
            State.STREAM_CODEC.encode(buffer, state);
        });
        return true;
    }

    private static CardNetwork networkOf(MachineConfigSnapshot card, ServerPlayer player) {
        LinkNetworkManager manager = LinkNetworkManager.get(player.server);
        return card.with(CardPart.NETWORK, true).network().map(id -> !manager.exists(id) ? CardNetwork.GONE
                : manager.canAccess(id, player) ? CardNetwork.FINE : CardNetwork.NOT_YOURS).orElse(CardNetwork.FINE);
    }

    private static State look(Source source, Head head, MachineConfigSnapshot card, boolean all) {
        return new State(lit(head, card), all, MachineSurvey.of(source.viewer, card, all ? head.machines : head.machines.subList(0, 1), source.system));
    }

    private static int lit(Head head, MachineConfigSnapshot card) {
        return head.parts.stream().filter(card::carries).mapToInt(part -> 1 << part.ordinal()).sum();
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

    public boolean canSetUp() {
        return state.lit != 0 && !head.machines.isEmpty();
    }

    /** What comes along. */
    @Override
    public List<Turn> turns() {
        List<Turn> turns = new ArrayList<>();
        for (int index = 0; index < head.parts.size(); index++) {
            CardPart part = head.parts.get(index);
            turns.add(Turn.eitherWay(part(index), BUTTON_PART_BASE + part.ordinal(), state.lit(part)));
        }
        return turns;
    }

    public static WindowColours.Look partLook(boolean lit) {
        return WindowColours.Look.switched(lit);
    }

    public static Icons.Icon icon(CardPart part) {
        return switch (part) {
            case SIDES -> Icons.SIDES;
            case REDSTONE -> Icons.redstone(dev.symo.actualgenerators.machine.RedstoneMode.WITH_SIGNAL);
            case WORK -> Icons.AREA;
            case LEARNED -> Icons.GUIDE;
            case NETWORK -> Icons.DISH;
            case FILTER -> Icons.FILTER;
            case UPGRADES -> Icons.UPGRADE;
        };
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (source == null || card == null || player != source.viewer || !stillValid(player)) {
            return false;
        }
        if (id == BUTTON_SET_UP) {
            List<BlockPos> machines = state.all ? head.machines : head.machines.subList(0, 1);
            if (!canSetUp() || !Costly.allows(source.viewer)
                    || !MachineRun.start(source.viewer, card, source.system, head.target, source.face, machines)) {
                return false;
            }
            source.viewer.closeContainer();
            return true;
        }
        if (id == BUTTON_THIS_ONE || id == BUTTON_TOUCHING && head.touches()) {
            choose(id == BUTTON_TOUCHING);
            return true;
        }
        for (CardPart part : head.parts) {
            if (id == BUTTON_PART_BASE + part.ordinal()) {
                card = card.with(part, !state.lit(part));
                player.getMainHandItem().set(ModDataComponents.MACHINE_CONFIG.get(), card);
                choose(state.all);
                return true;
            }
        }
        return false;
    }

    /** Worked out at once or, for a client that sends without end, on a later tick. */
    private void choose(boolean all) {
        if (source == null || card == null) {
            return;
        }
        unseen = !Costly.allows(source.viewer);
        state = unseen ? new State(lit(head, card), all, state.found) : look(source, head, card, all);
        if (!unseen) {
            PacketDistributor.sendToPlayer(source.viewer, new MachineCardPayload(containerId, state));
        }
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (unseen) {
            choose(state.all);
        }
    }

    // ------------------------------------------------------------------ the card in the hand

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    /** Open as long as the card with this on it is in the main hand, and the player by the machine. */
    @Override
    public boolean stillValid(Player player) {
        return source == null || card == null || card.equals(player.getMainHandItem().get(ModDataComponents.MACHINE_CONFIG.get()))
                && player.canInteractWithBlock(head.machines.getFirst(), 4.0)
                && player.level().getBlockState(head.machines.getFirst()).is(head.target);
    }
}
