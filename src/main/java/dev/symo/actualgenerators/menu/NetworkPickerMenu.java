package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.LinkingToolItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkSound;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.Teams;
import dev.symo.actualgenerators.network.PickerSnapshotPayload;
import dev.symo.actualgenerators.registry.ModMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * The window the linking tool opens: which network should this pad (or injector) be on?
 *
 * <p>It lists every network the player may use, offers a name box for a new one, and for the
 * network the block is on now: a row of sixteen colours, who owns it, who else may use it
 * ({@link Sharing}), who is invited and a box to invite one more. And a way off it. An eye at the
 * end of every row opens that network's overview ({@link NetworkOverviewMenu}), a pencil before it
 * renames one of the viewer's own. With more networks than rows a box over the list searches them
 * by name and owner. Picking is a menu button; creating, renaming and inviting carry a name, so
 * they come over on small payloads of their own. The window closes once
 * a network is chosen; the owner's controls act on the spot and the window stays.
 *
 * <p>What the window shows is a {@link Snapshot} taken when it opened, written into the opening
 * packet. A choice is checked against the live record when it arrives, and an owner's action
 * sends a fresh snapshot down rather than opening the window again: a reopened window puts the
 * cursor back in the middle of the screen.
 *
 * <p>The network the Linking Tool in the viewer's hands last put a block on comes first in the list
 * and is the snapshot's {@code remembered}, when the viewer may still use it and the block is not on
 * it already; the screen frames that row and Enter picks it (Symo's pick 5). Every pick and every
 * new network is remembered by the tool in hand.
 */
public class NetworkPickerMenu extends AbstractContainerMenu {
    /**
     * The ids each list's buttons have to themselves. The networks a player may use and the
     * players a network lets on grow with the world, so a list's rows start at a multiple of this
     * and a row at or past it is no row: no list reaches it, and none runs into the next. The
     * bases were once a few dozen apart, and with 65 networks the eye on row 64 was the delete of
     * row 0 (gate {@code LogicPadTests.everyPickerButtonPressesItsOwnRowHoweverLongTheListsAre}).
     * A button id travels as a var-int, so the wide ids cost nothing.
     */
    public static final int LIST_ROOM = 1 << 16;
    public static final int BUTTON_LEAVE = 0;
    /** {@code BUTTON_COLOUR_BASE + dye} paints the current network a dye's colour. */
    public static final int BUTTON_COLOUR_BASE = 64;
    /** Who else may use the current network: one on, private, the owner's team, everyone. */
    public static final int BUTTON_SHARED = 80;
    /** Makes a network nobody owns the player's. */
    public static final int BUTTON_CLAIM = 81;
    /** {@link #BUTTON_SHARED} the other way round, a right click. */
    public static final int BUTTON_SHARED_BACK = 82;
    /** {@code BUTTON_PICK_BASE + n} joins the n-th network in the list. */
    public static final int BUTTON_PICK_BASE = LIST_ROOM;
    /** {@code BUTTON_MEMBER_BASE + n} takes the n-th invited player off the current network. */
    public static final int BUTTON_MEMBER_BASE = 2 * LIST_ROOM;
    /** {@code BUTTON_TRANSFER_BASE + n} hands the network to the n-th invited player. */
    public static final int BUTTON_TRANSFER_BASE = 3 * LIST_ROOM;
    /** {@code BUTTON_VIEW_BASE + n} opens the n-th network's overview, without joining it. */
    public static final int BUTTON_VIEW_BASE = 4 * LIST_ROOM;
    /** {@code BUTTON_DELETE_BASE + n} forgets the n-th network: its owner's call, and only while nothing is on it. */
    public static final int BUTTON_DELETE_BASE = 5 * LIST_ROOM;

    public static final int WIDTH = MachineLayout.WIDTH;
    public static final int HEIGHT = 234;
    public static final int ROWS = 6;
    public static final int ROW_HEIGHT = 14;
    private static final int ROW_Y = 40;
    public static final int COLOURS = 16;
    public static final int MEMBER_ROWS = 3;
    private static final int MEMBER_Y = 174;
    private static final int MEMBER_HEIGHT = 12;

    public static final MachineLayout.Box TITLE = new MachineLayout.Box("title", 8, 6, 160, 9);
    public static final MachineLayout.Box NAME_FIELD = new MachineLayout.Box("name field", 8, 20, 116, 14);
    public static final MachineLayout.Box CREATE_BUTTON = new MachineLayout.Box("create button", 128, 20, 40, 14);
    /** Under the colours: whose the network is (a Claim button while it is nobody's), and who else may use it. */
    public static final MachineLayout.Box OWNER_LINE = new MachineLayout.Box("owner line", 8, 140, 100, 12);
    public static final MachineLayout.Box SHARED_BUTTON = new MachineLayout.Box("shared button", 112, 140, 56, 12);
    /** The owner's invite box and button; the invited are listed under them. */
    public static final MachineLayout.Box INVITE_FIELD = new MachineLayout.Box("invite field", 8, 156, 116, 14);
    public static final MachineLayout.Box INVITE_BUTTON = new MachineLayout.Box("invite button", 128, 156, 40, 14);
    public static final MachineLayout.Box LEAVE_BUTTON = new MachineLayout.Box("leave button", 8, 214, 60, 14);

    /**
     * The search box, in the place of the first row, there only while there are more networks than
     * rows ({@link #searches}).
     */
    public static final MachineLayout.Box SEARCH_FIELD = new MachineLayout.Box("search field", 8, ROW_Y, 160, ROW_HEIGHT - 1);

    /** A network's row; one with a cross behind it gives up the room for that. */
    public static MachineLayout.Box row(int index, boolean crossed) {
        return new MachineLayout.Box("row " + index, 8, ROW_Y + index * ROW_HEIGHT, crossed ? 122 : 134, ROW_HEIGHT - 1);
    }

    /** The cross after a network's row: forget the network, when it is the player's and has nothing on it. */
    public static MachineLayout.Box rowDelete(int index) {
        return new MachineLayout.Box("row " + index + " delete", 132, ROW_Y + index * ROW_HEIGHT, 12, ROW_HEIGHT - 1);
    }

    /** The pencil behind a row of the player's own: call the network something else. */
    public static MachineLayout.Box rowRename(int index) {
        return new MachineLayout.Box("row " + index + " rename", 144, ROW_Y + index * ROW_HEIGHT, 12, ROW_HEIGHT - 1);
    }

    /** Where the new name is typed: on the row, past the network's colour. */
    public static MachineLayout.Box rowName(int index, boolean crossed) {
        MachineLayout.Box row = row(index, crossed);
        return new MachineLayout.Box("row " + index + " name field", row.x() + 13, row.y(), row.width() - 13, row.height());
    }

    /** The eye at the end of a row: the network's overview. */
    public static MachineLayout.Box rowView(int index) {
        return new MachineLayout.Box("row " + index + " view", 156, ROW_Y + index * ROW_HEIGHT, 12, ROW_HEIGHT - 1);
    }

    /** One of the sixteen colour cells, in dye order. */
    public static MachineLayout.Box colourCell(int dye) {
        return new MachineLayout.Box("colour " + dye, 8 + dye * 10, 128, 10, 10);
    }

    /** One invited player's line, the crown that makes them the owner, and the cross that takes them off. */
    public static MachineLayout.Box memberRow(int index) {
        return new MachineLayout.Box("member " + index, 8, MEMBER_Y + index * MEMBER_HEIGHT, 130, MEMBER_HEIGHT - 1);
    }

    public static MachineLayout.Box memberTransfer(int index) {
        return new MachineLayout.Box("member " + index + " transfer", 140, MEMBER_Y + index * MEMBER_HEIGHT, 12,
                MEMBER_HEIGHT - 1);
    }

    public static MachineLayout.Box memberRemove(int index) {
        return new MachineLayout.Box("member " + index + " remove", 156, MEMBER_Y + index * MEMBER_HEIGHT, 12,
                MEMBER_HEIGHT - 1);
    }

    /** The RGB a dye paints a network. */
    public static int dyeColour(int dye) {
        return DyeColor.byId(dye).getTextureDiffuseColor() & 0xFFFFFF;
    }

    /**
     * Everything the window draws, for the layout test: with the search box over the list or
     * without it, every row with all it can have behind it.
     */
    public static List<MachineLayout.Box> chrome(boolean searching) {
        List<MachineLayout.Box> boxes = new ArrayList<>();
        boxes.add(TITLE);
        boxes.add(NAME_FIELD);
        boxes.add(CREATE_BUTTON);
        if (searching) {
            boxes.add(SEARCH_FIELD);
        }
        for (int index = searching ? 1 : 0; index < ROWS; index++) {
            boxes.add(row(index, true));
            boxes.add(rowDelete(index));
            boxes.add(rowRename(index));
            boxes.add(rowView(index));
        }
        for (int dye = 0; dye < COLOURS; dye++) {
            boxes.add(colourCell(dye));
        }
        boxes.add(OWNER_LINE);
        boxes.add(SHARED_BUTTON);
        boxes.add(INVITE_FIELD);
        boxes.add(INVITE_BUTTON);
        for (int index = 0; index < MEMBER_ROWS; index++) {
            boxes.add(memberRow(index));
            boxes.add(memberTransfer(index));
            boxes.add(memberRemove(index));
        }
        boxes.add(LEAVE_BUTTON);
        return boxes;
    }

    /**
     * Everything the window shows, as of the last time the server looked: the networks the viewer
     * may use, the one the block is on, whether the viewer owns that one, who is invited to it, the
     * one the viewer's Linking Tool remembers, first in {@code choices} when there is one, and
     * whether a network can be a team's here.
     */
    public record Snapshot(List<LinkNetworkManager.Summary> choices,
                           Optional<UUID> current,
                           boolean owns,
                           List<LinkNetworkManager.Member> members,
                           Optional<UUID> remembered,
                           boolean teams) {
        public static final Snapshot EMPTY = new Snapshot(List.of(), Optional.empty(), false, List.of(), Optional.empty(), false);

        public static final StreamCodec<ByteBuf, Snapshot> STREAM_CODEC = StreamCodec.composite(
                LinkNetworkManager.Summary.STREAM_CODEC.apply(ByteBufCodecs.list()), Snapshot::choices,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Snapshot::current,
                ByteBufCodecs.BOOL, Snapshot::owns,
                LinkNetworkManager.Member.STREAM_CODEC.apply(ByteBufCodecs.list()), Snapshot::members,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Snapshot::remembered,
                ByteBufCodecs.BOOL, Snapshot::teams,
                Snapshot::new);

        static Snapshot of(LinkNetworkManager manager, ServerPlayer player, ServerLevel level, BlockPos pos,
                           @Nullable Direction face) {
            UUID current = currentNetwork(level, pos, face);
            List<LinkNetworkManager.Summary> choices = manager.summaries(player);
            UUID last = LinkingToolItem.remembered(player);
            Optional<UUID> remembered = Optional.empty();
            for (int index = 0; last != null && !last.equals(current) && index < choices.size(); index++) {
                if (choices.get(index).id().equals(last)) {
                    choices.addFirst(choices.remove(index));
                    remembered = Optional.of(last);
                    break;
                }
            }
            return new Snapshot(choices, Optional.ofNullable(current),
                    current != null && manager.isOwner(current, player), manager.members(current), remembered,
                    Teams.exist());
        }
    }

    private final BlockPos pos;
    /** The pad's direction, or null when the block is an injector. */
    private final @Nullable Direction face;
    /** Opened from the block's own window, which is reopened once the choice is made. */
    private final boolean returnToBlock;
    private Snapshot snapshot;
    /** Counts the snapshots this window has been given, so the screen can tell a new one. */
    private int version;

    /** Server side. */
    public NetworkPickerMenu(int containerId, Inventory playerInventory, BlockPos pos, @Nullable Direction face,
                             Snapshot snapshot, boolean returnToBlock) {
        super(ModMenus.NETWORK_PICKER.get(), containerId);
        this.pos = pos;
        this.face = face;
        this.snapshot = snapshot;
        this.returnToBlock = returnToBlock;
    }

    /** Client side: the snapshot arrives in the opening packet. */
    public NetworkPickerMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, buffer.readBlockPos(), readFace(buffer),
                Snapshot.STREAM_CODEC.decode(buffer), buffer.readBoolean());
    }

    private static @Nullable Direction readFace(RegistryFriendlyByteBuf buffer) {
        byte value = buffer.readByte();
        return value < 0 ? null : Direction.from3DDataValue(value);
    }

    /**
     * Opens the picker for a pad ({@code face} given) or an injector ({@code face} null).
     *
     * @param returnToBlock whether to reopen the block's own window afterwards, for a picker opened from it
     */
    public static void open(ServerPlayer player, ServerLevel level, BlockPos pos, @Nullable Direction face,
                            boolean returnToBlock) {
        // Every way in asks (the overview's Back too): the block's network as it is now.
        if (!LinkNetworkManager.admits(player, currentNetwork(level, pos, face))) {
            return;
        }
        Snapshot snapshot = Snapshot.of(LinkNetworkManager.get(level.getServer()), player, level, pos, face);
        Component title = face == null
                ? Component.translatable("gui.actualgenerators.picker.title.injector")
                : Component.translatable("gui.actualgenerators.picker.title.pad",
                Component.translatable("gui.actualgenerators.facing." + face.getName()));
        player.openMenu(
                new SimpleMenuProvider((id, inventory, viewer) ->
                        new NetworkPickerMenu(id, inventory, pos, face, snapshot, returnToBlock), title),
                buffer -> {
                    buffer.writeBlockPos(pos);
                    buffer.writeByte(face == null ? -1 : face.get3DDataValue());
                    Snapshot.STREAM_CODEC.encode(buffer, snapshot);
                    buffer.writeBoolean(returnToBlock);
                });
    }

    private static @Nullable UUID currentNetwork(ServerLevel level, BlockPos pos, @Nullable Direction face) {
        if (level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock && face != null) {
            PadFace pad = padBlock.face(face);
            return pad == null ? null : pad.networkId();
        }
        if (level.getBlockEntity(pos) instanceof EnergyInjectorBlockEntity injector) {
            return injector.networkId();
        }
        return null;
    }

    // ------------------------------------------------------------------ readouts

    public List<LinkNetworkManager.Summary> choices() {
        return snapshot.choices();
    }

    public @Nullable UUID current() {
        return snapshot.current().orElse(null);
    }

    /** The network the viewer's Linking Tool remembers, first in {@link #choices()}; null without one. */
    public @Nullable UUID remembered() {
        return snapshot.remembered().orElse(null);
    }

    public boolean isInjector() {
        return face == null;
    }

    /** Whether the viewer owns the current network: the colours, the switch and the invites are theirs. */
    public boolean owns() {
        return snapshot.owns();
    }

    /**
     * Whether the cross on a network's row forgets it: the viewer's own, with nothing on it,
     * which is what {@code LinkNetworkManager.delete} asks. The row has no cross otherwise.
     */
    public static boolean canDelete(LinkNetworkManager.Summary summary) {
        return summary.access().mine() && summary.pads() == 0 && summary.injectors() == 0;
    }

    /** Whether the pencil behind a network's row is there: whoever runs it names it. */
    public static boolean canRename(LinkNetworkManager.Summary summary) {
        return summary.access().mine();
    }

    /** What the button beside the owner goes through: with a team in it only where there are teams. */
    public List<Sharing> sharings() {
        return Sharing.choices(snapshot.teams());
    }

    /** Whether the list has a search box: there are more networks than rows to show them in. */
    public boolean searches() {
        return choices().size() > ROWS;
    }

    /**
     * The networks a search leaves, as their places in {@link #choices()}, in its order: those
     * with what was typed in their name or their owner's, whatever its case. Nothing typed is all
     * of them. The buttons go by those places, so a row found presses its own network.
     */
    public List<Integer> found(String typed) {
        String wanted = typed.strip().toLowerCase(Locale.ROOT);
        List<LinkNetworkManager.Summary> choices = choices();
        List<Integer> found = new ArrayList<>();
        for (int index = 0; index < choices.size(); index++) {
            LinkNetworkManager.Summary summary = choices.get(index);
            if (wanted.isEmpty() || summary.name().toLowerCase(Locale.ROOT).contains(wanted)
                    || summary.access().ownerName().toLowerCase(Locale.ROOT).contains(wanted)) {
                found.add(index);
            }
        }
        return found;
    }

    /**
     * What Enter in the search box joins, as its place in {@link #choices()}: the first network
     * found, or with nothing typed the one the viewer's Linking Tool remembers. -1 for nothing.
     */
    public int enterJoins(String typed) {
        if (typed.isBlank()) {
            return rememberedRow();
        }
        List<Integer> found = found(typed);
        return found.isEmpty() ? -1 : found.getFirst();
    }

    /** Where the network the viewer's Linking Tool remembers is in {@link #choices()}, or -1. */
    public int rememberedRow() {
        List<LinkNetworkManager.Summary> choices = choices();
        for (int index = 0; remembered() != null && index < choices.size(); index++) {
            if (choices.get(index).id().equals(remembered())) {
                return index;
            }
        }
        return -1;
    }

    /** Whether there is a network to leave: the Leave button is there only then. */
    public boolean canLeave() {
        return current() != null;
    }

    /** Who is invited onto the current network, as of the last snapshot. */
    public List<LinkNetworkManager.Member> members() {
        return snapshot.members();
    }

    /** Goes up with every snapshot the window is given; the screen watches it. */
    public int version() {
        return version;
    }

    /** A fresh look from the server, on either side. */
    public void update(Snapshot snapshot) {
        this.snapshot = snapshot;
        version++;
    }

    /** What the name box starts with: the next number along, which is what most people would type. */
    public String suggestedName() {
        return "Network " + Numbers.unmarked(choices().size() + 1);
    }

    // ------------------------------------------------------------------ choices

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player.level() instanceof ServerLevel level)) {
            return false;
        }
        if (!mayChange(player)) {
            return false;
        }
        LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
        UUID current = current();
        if (id == BUTTON_LEAVE) {
            if (!canLeave()) {
                return false;
            }
            leave(manager, level);
            finish(player);
            return true;
        }
        if (id >= BUTTON_COLOUR_BASE && id < BUTTON_COLOUR_BASE + COLOURS) {
            if (current == null || !manager.isOwner(current, player)) {
                return false;
            }
            manager.setColour(current, dyeColour(id - BUTTON_COLOUR_BASE));
            return true;
        }
        if (id == BUTTON_SHARED || id == BUTTON_SHARED_BACK) {
            if (current == null || !manager.share(current, player,
                    manager.sharing(current).step(id == BUTTON_SHARED_BACK, Teams.exist()))) {
                return false;
            }
            resend(player, level);
            return true;
        }
        if (id == BUTTON_CLAIM) {
            if (current == null || !manager.claim(current, player)) {
                return false;
            }
            resend(player, level);
            return true;
        }
        List<LinkNetworkManager.Member> members = members();
        int member = row(id, BUTTON_MEMBER_BASE, members.size());
        if (member >= 0) {
            if (current == null || !manager.removeMember(current, player, members.get(member).id())) {
                return false;
            }
            resend(player, level);
            return true;
        }
        int heir = row(id, BUTTON_TRANSFER_BASE, members.size());
        if (heir >= 0) {
            if (current == null || !manager.transfer(current, player, members.get(heir).id())) {
                return false;
            }
            resend(player, level);
            return true;
        }
        List<LinkNetworkManager.Summary> choices = choices();
        int forgotten = row(id, BUTTON_DELETE_BASE, choices.size());
        if (forgotten >= 0) {
            if (!manager.delete(choices.get(forgotten).id(), player)) {
                return false;
            }
            resend(player, level);
            return true;
        }
        int viewed = row(id, BUTTON_VIEW_BASE, choices.size());
        if (viewed >= 0) {
            UUID chosen = choices.get(viewed).id();
            NetworkOverview overview = manager.canAccess(chosen, player) ? manager.overview(chosen) : null;
            if (overview == null || !(player instanceof ServerPlayer serverPlayer)) {
                return false;
            }
            NetworkOverviewMenu.open(serverPlayer, pos, face, returnToBlock, overview, NetworkOverviewMenu.Tab.LIVE);
            return true;
        }
        int index = row(id, BUTTON_PICK_BASE, choices.size());
        if (index >= 0) {
            UUID chosen = choices.get(index).id();
            // The list is a snapshot; the network is asked again now, in case it closed meanwhile.
            if (!manager.canAccess(chosen, player)) {
                return false;
            }
            join(manager, level, chosen, player);
            LinkingToolItem.remember(player, chosen);
            finish(player);
            return true;
        }
        return false;
    }

    /** The row of a list a button id presses, or -1 when the id is not one of that list's rows. */
    private static int row(int id, int base, int size) {
        int at = id - base;
        return at >= 0 && at < Math.min(size, LIST_ROOM) ? at : -1;
    }

    /** Makes a new network with the given name, owned by the player, and puts the block on it. */
    public void create(Player player, String name) {
        if (!mayChange(player)) {
            return;
        }
        if (player.level() instanceof ServerLevel level) {
            LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
            if (manager.hasTooManyEmpty(player)) {
                player.displayClientMessage(Component.translatable("message.actualgenerators.network.too_many_empty",
                        Numbers.sent(LinkNetworkManager.MOST_EMPTY_NETWORKS)).withStyle(ChatFormatting.RED), true);
                return;
            }
            UUID made = manager.create(name, level.dimension(), player);
            join(manager, level, made, player);
            LinkingToolItem.remember(player, made);
        }
        finish(player);
    }

    /** Calls a network something else, whichever the block is on; its owner's call. */
    public void rename(Player player, UUID network, String name) {
        if (mayChange(player) && player.level() instanceof ServerLevel level
                && LinkNetworkManager.get(level.getServer()).rename(network, player, name)) {
            resend(player, level);
        }
    }

    /** Invites a player by name onto the current network; the owner's call. */
    public void invite(Player player, String name) {
        UUID current = current();
        if (current != null && mayChange(player) && player.level() instanceof ServerLevel level) {
            LinkNetworkManager.get(level.getServer()).invite(current, player, name, () -> {
                // The name may have taken a while to look up.
                if (player.containerMenu == this) {
                    resend(player, level);
                }
            });
        }
    }

    /** The choice is made: back to the block's window if that is where this came from, else closed. */
    private void finish(Player player) {
        if (returnToBlock && player instanceof ServerPlayer serverPlayer) {
            if (face != null && player.level().getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock
                    && padBlock.face(face) != null) {
                serverPlayer.openMenu(new LogicPadMenu.Opener(padBlock, face),
                        buffer -> LogicPadMenu.writeOpener(buffer, padBlock, face));
                return;
            }
            if (face == null && player.level().getBlockEntity(pos) instanceof EnergyInjectorBlockEntity injector) {
                serverPlayer.openMenu(injector);
                return;
            }
        }
        player.closeContainer();
    }

    /**
     * Something about a network or who may use it changed: both ends get a fresh snapshot, this one
     * so the member buttons keep pointing at the right players, the client's so it shows it.
     */
    private void resend(Player player, ServerLevel level) {
        if (player instanceof ServerPlayer serverPlayer) {
            update(Snapshot.of(LinkNetworkManager.get(level.getServer()), serverPlayer, level, pos, face));
            PacketDistributor.sendToPlayer(serverPlayer, new PickerSnapshotPayload(containerId, snapshot));
        }
    }

    private void join(LinkNetworkManager manager, ServerLevel level, UUID id, Player by) {
        if (level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock && face != null) {
            PadFace pad = padBlock.face(face);
            if (pad != null) {
                UUID before = pad.networkId();
                manager.join(pad, id, by);
                LinkSound.answer(level, pos, before, pad.networkId());
            }
        } else if (level.getBlockEntity(pos) instanceof EnergyInjectorBlockEntity injector) {
            UUID before = injector.networkId();
            manager.joinInjector(injector, id, by);
            LinkSound.answer(level, pos, before, injector.networkId());
        }
    }

    private void leave(LinkNetworkManager manager, ServerLevel level) {
        if (level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock && face != null) {
            PadFace pad = padBlock.face(face);
            if (pad != null) {
                UUID before = pad.networkId();
                manager.leave(pad);
                LinkSound.answer(level, pos, before, pad.networkId());
            }
        } else if (level.getBlockEntity(pos) instanceof EnergyInjectorBlockEntity injector) {
            UUID before = injector.networkId();
            manager.leaveInjector(injector);
            LinkSound.answer(level, pos, before, injector.networkId());
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.canInteractWithBlock(pos, 4.0) && mayChange(player);
    }

    /**
     * Whether the player may still take the block off its network or put it on another: asked of
     * the block's network as it is NOW, never of the snapshot the window opened with. A guest
     * the owner took off the network while this window was open had Leave and every row still
     * working, and took the owner's pad with them.
     */
    private boolean mayChange(Player player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return true;
        }
        UUID now = currentNetwork(level, pos, face);
        return now == null || LinkNetworkManager.get(level.getServer()).canAccess(now, player);
    }
}
