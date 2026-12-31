package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.LinkingToolItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.Teams;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.network.PickerSnapshotPayload;
import dev.symo.actualgenerators.registry.ModMenus;
import io.netty.buffer.ByteBuf;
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
import net.minecraft.world.inventory.DataSlot;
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
 * it already; the screen frames that row and Enter picks it. Every pick and every new network is
 * remembered by the tool in hand.
 */
public class NetworkPickerMenu extends AbstractContainerMenu implements SecondPress.Asks, Turns, WindowAnswer.Holder {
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
    /** All the row buttons of one snapshot; the next one's are as many further on ({@link #pressOf}). */
    private static final int ROW_BUTTONS = 6 * LIST_ROOM;
    /** Snapshots told apart, before the ids start again: as many as an int has room for. */
    private static final int SNAPSHOTS = 4096;

    public static final int WIDTH = 296;
    public static final int HEIGHT = 240;

    // At the left the networks, and under them the way to a new one; at the right the one the block is on.

    public static final MachineLayout.Box LIST_GLASS = new MachineLayout.Box("list's glass", 5, 25, 168, 184);
    public static final MachineLayout.Box NEW_GLASS = new MachineLayout.Box("new network's glass", 5, 212, 168, 23);
    public static final MachineLayout.Box CURRENT_GLASS = new MachineLayout.Box("current network's glass", 176, 25, 115, 210);

    public static final int ROWS = 8;
    public static final int ROW_HEIGHT = 22;
    private static final int ROW_Y = 29;
    /** The keys behind a network's row, and how far each stands from the next. */
    private static final int ROW_KEY = 15;
    private static final int ROW_KEY_PITCH = 16;
    public static final int COLOURS = 16;
    private static final int COLOUR_CELL = 13;
    /** The invited in sight: an owner has the colours and the invite box over them, a guest has their place. */
    public static final int OWNER_MEMBER_ROWS = 5;
    public static final int GUEST_MEMBER_ROWS = 9;
    private static final int MEMBER_HEIGHT = 14;

    public static final MachineLayout.Box TITLE = new MachineLayout.Box("title", 27, 8, 262, 9);
    public static final MachineLayout.Box LIST_BAR = new MachineLayout.Box("list's scrollbar", 167, ROW_Y, 4, ROWS * ROW_HEIGHT - 1);
    public static final MachineLayout.Box NAME_FIELD = new MachineLayout.Box("name field", 9, 216, 100, 15);
    public static final MachineLayout.Box CREATE_BUTTON = new MachineLayout.Box("create button", 112, 216, 57, 15);
    /** The network the block is on, by its colour and its name. */
    public static final MachineLayout.Box CURRENT = new MachineLayout.Box("current network", 180, 30, 107, 9);
    /** Whose it is; a Claim button while it is nobody's. */
    public static final MachineLayout.Box OWNER_LINE = new MachineLayout.Box("owner line", 180, 42, 107, 14);
    /** Who else may use it: the owner's button, under the colours, and a guest's line. */
    public static final MachineLayout.Box SHARED_BUTTON = new MachineLayout.Box("shared button", 180, 89, 107, 14);
    public static final MachineLayout.Box SHARED_LINE = new MachineLayout.Box("shared line", 180, 57, 107, 9);
    /** The owner's invite box; its button, there once a name is in the box, has the place of the line over the invited. */
    public static final MachineLayout.Box INVITE_FIELD = new MachineLayout.Box("invite field", 180, 107, 107, 14);
    public static final MachineLayout.Box INVITE_BUTTON = new MachineLayout.Box("invite button", 180, 124, 107, 14);
    public static final MachineLayout.Box LEAVE_BUTTON = new MachineLayout.Box("leave button", 180, 217, 107, 14);

    /**
     * The search box, in the place of the first row, there only while there are more networks than
     * rows ({@link #searches}).
     */
    public static final MachineLayout.Box SEARCH_FIELD = new MachineLayout.Box("search field", 9, ROW_Y + 2, 156, 15);

    /** A network's row, a key that joins it; the pieces below stand on it. */
    public static MachineLayout.Box row(int index) {
        return new MachineLayout.Box("row " + index, 9, ROW_Y + index * ROW_HEIGHT, 156, ROW_HEIGHT - 1);
    }

    /** Down a row's left edge, in the network's colour. */
    public static MachineLayout.Box rowColour(int index) {
        return PadWindowText.part(row(index), "colour", 1, 1, 5, ROW_HEIGHT - 3);
    }

    /** One of a row's two lines, up to the first of the keys that network has. */
    public static MachineLayout.Box rowLine(int index, LinkNetworkManager.Summary summary, int line) {
        int keys = 1 + (canRename(summary) ? 1 : 0) + (canDelete(summary) ? 1 : 0);
        return PadWindowText.part(row(index), "line " + line, 10, 2 + 9 * line, 156 - 10 - 3 - keys * ROW_KEY_PITCH, 8);
    }

    private static MachineLayout.Box rowKey(int index, String name, int fromTheRight) {
        MachineLayout.Box row = row(index);
        return new MachineLayout.Box("row " + index + " " + name, row.x() + row.width() - 2 - ROW_KEY - fromTheRight * ROW_KEY_PITCH, row.y() + 3,
                ROW_KEY, ROW_KEY);
    }

    /** The eye at the end of a row: the network's overview. */
    public static MachineLayout.Box rowView(int index) {
        return rowKey(index, "view", 0);
    }

    /** The pencil before it on a row of the player's own: call the network something else. */
    public static MachineLayout.Box rowRename(int index) {
        return rowKey(index, "rename", 1);
    }

    /** The cross before that: forget the network, when it is the player's and has nothing on it. */
    public static MachineLayout.Box rowDelete(int index) {
        return rowKey(index, "delete", 2);
    }

    /** Where the new name is typed: on the row, past the network's colour. */
    public static MachineLayout.Box rowName(int index, LinkNetworkManager.Summary summary) {
        return PadWindowText.part(row(index), "name field", 8, 3, rowLine(index, summary, 0).width() + 2, 15);
    }

    /** One of the sixteen colour cells, in dye order, eight in a line. */
    public static MachineLayout.Box colourCell(int dye) {
        return new MachineLayout.Box("colour " + dye, 181 + dye % 8 * COLOUR_CELL, 59 + dye / 8 * COLOUR_CELL, COLOUR_CELL, COLOUR_CELL);
    }

    /** The line over the invited, higher up where no controls of the owner's are over it. */
    public static MachineLayout.Box membersLine(boolean owns) {
        return new MachineLayout.Box("line over the invited", 180, owns ? 127 : 74, 107, 9);
    }

    public static int memberRows(boolean owns) {
        return owns ? OWNER_MEMBER_ROWS : GUEST_MEMBER_ROWS;
    }

    /** One invited player's line, the crown that makes them the owner, and the cross that takes them off. */
    public static MachineLayout.Box memberRow(int index, boolean owns) {
        return new MachineLayout.Box("member " + index, 180, membersLine(owns).y() + 14 + index * MEMBER_HEIGHT, owns ? 69 : 101, MEMBER_HEIGHT - 1);
    }

    public static MachineLayout.Box memberTransfer(int index) {
        return new MachineLayout.Box("member " + index + " transfer", 250, memberRow(index, true).y(), ROW_KEY, MEMBER_HEIGHT - 1);
    }

    public static MachineLayout.Box memberRemove(int index) {
        return new MachineLayout.Box("member " + index + " remove", 266, memberRow(index, true).y(), ROW_KEY, MEMBER_HEIGHT - 1);
    }

    public static MachineLayout.Box memberBar(boolean owns) {
        return new MachineLayout.Box("invited's scrollbar", 283, memberRow(0, owns).y(), 4, memberRows(owns) * MEMBER_HEIGHT - 1);
    }

    /** The RGB a dye paints a network. */
    public static int dyeColour(int dye) {
        return WindowColours.rgb(DyeColor.byId(dye).getTextureDiffuseColor());
    }

    /**
     * Everything the window draws, for the layout test: with the search box over the list or without it, for the owner of
     * the network the block is on or for a guest of it, and with a name in the invite box or none. Of a row its pieces,
     * which the row lies under, with every key it can have.
     */
    public static List<MachineLayout.Box> chrome(boolean searching, boolean owns, boolean inviting) {
        LinkNetworkManager.Summary full = new LinkNetworkManager.Summary(new UUID(0, 0), "", 0, 0, 0,
                new LinkNetworkManager.Access("", Sharing.PRIVATE, true));
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(MachineLayout.WIDE_HEADER_PICTURE, TITLE, NAME_FIELD, CREATE_BUTTON, LIST_BAR,
                CURRENT, OWNER_LINE, LEAVE_BUTTON));
        if (searching) {
            boxes.add(SEARCH_FIELD);
        }
        for (int index = searching ? 1 : 0; index < ROWS; index++) {
            boxes.addAll(List.of(rowColour(index), rowLine(index, full, 0), rowLine(index, full, 1), rowDelete(index), rowRename(index), rowView(index)));
        }
        if (owns) {
            for (int dye = 0; dye < COLOURS; dye++) {
                boxes.add(colourCell(dye));
            }
            boxes.addAll(List.of(SHARED_BUTTON, INVITE_FIELD));
        } else {
            boxes.add(SHARED_LINE);
        }
        boxes.add(owns && inviting ? INVITE_BUTTON : membersLine(owns));
        for (int index = 0; index < memberRows(owns); index++) {
            boxes.add(memberRow(index, owns));
            if (owns) {
                boxes.addAll(List.of(memberTransfer(index), memberRemove(index)));
            }
        }
        boxes.add(memberBar(owns));
        return boxes;
    }

    /** With the block on no network: the list, and in the other's place what to do. */
    public static List<MachineLayout.Box> unlinkedChrome() {
        return List.of(MachineLayout.WIDE_HEADER_PICTURE, TITLE, NAME_FIELD, CREATE_BUTTON, LIST_BAR, unlinkedLine(0), unlinkedLine(1), unlinkedLine(2));
    }

    public static MachineLayout.Box unlinkedLine(int line) {
        return new MachineLayout.Box("unlinked line " + line, 180, 30 + line * 11 + (line == 0 ? 0 : 3), 107, 9);
    }

    /**
     * Everything the window shows, as of the last time the server looked: the networks the viewer
     * may use, the one the block is on, whether the viewer owns that one, who is invited to it, the
     * one the viewer's Linking Tool remembers, first in {@code choices} when there is one, and
     * what there is to know about {@link Opening opening and closing} it.
     */
    public record Snapshot(List<LinkNetworkManager.Summary> choices,
                           Optional<UUID> current,
                           boolean owns,
                           List<LinkNetworkManager.Member> members,
                           Optional<UUID> remembered,
                           Opening opening) {
        public static final Snapshot EMPTY = new Snapshot(List.of(), Optional.empty(), false, List.of(), Optional.empty(), Opening.HARMLESS);

        public static final StreamCodec<ByteBuf, Snapshot> STREAM_CODEC = StreamCodec.composite(
                LinkNetworkManager.Summary.STREAM_CODEC.apply(ByteBufCodecs.list()), Snapshot::choices,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Snapshot::current,
                ByteBufCodecs.BOOL, Snapshot::owns,
                LinkNetworkManager.Member.STREAM_CODEC.apply(ByteBufCodecs.list()), Snapshot::members,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Snapshot::remembered,
                Opening.STREAM_CODEC, Snapshot::opening,
                Snapshot::new);

        static Snapshot of(LinkNetworkManager manager, ServerPlayer player, ServerLevel level, LinkedPlace place) {
            UUID current = place.network(level);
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
                    Opening.of(manager, player, current));
        }
    }

    /**
     * Whether a network can be a team's here, and which of the presses about who may use the viewer's takes pads or injectors of
     * others off it: the button's next step, the one before it, and making a network one's own that is nobody's.
     */
    public record Opening(boolean teams, boolean next, boolean previous, boolean claim) {
        /** No teams, and nothing of anybody's on it. */
        public static final Opening HARMLESS = new Opening(false, false, false, false);

        static final StreamCodec<ByteBuf, Opening> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Opening::teams,
                ByteBufCodecs.BOOL, Opening::next,
                ByteBufCodecs.BOOL, Opening::previous,
                ByteBufCodecs.BOOL, Opening::claim,
                Opening::new);

        static Opening of(LinkNetworkManager manager, Player player, @Nullable UUID current) {
            boolean teams = Teams.exist();
            boolean owns = current != null && manager.isOwner(current, player);
            Sharing now = manager.sharing(current);
            return new Opening(teams, owns && manager.sharingTakesOff(current, now.step(false, teams)),
                    owns && manager.sharingTakesOff(current, now.step(true, teams)), manager.claimTakesOff(current, player));
        }

        boolean takesOff(int button) {
            return button == BUTTON_SHARED && next || button == BUTTON_SHARED_BACK && previous || button == BUTTON_CLAIM && claim;
        }
    }

    /** The pad or the injector it was opened at. */
    private final LinkedPlace place;
    private Snapshot snapshot;
    private final WindowAnswer.Shown answers = new WindowAnswer.Shown();
    private final DataSlot answer;
    /** 1 while the injector this is about is not the viewer's to move. */
    private final DataSlot fixed;
    /** Counts the snapshots this window has been given, so the screen can tell a new one. */
    private int version;

    /** Server side. */
    public NetworkPickerMenu(int containerId, Inventory playerInventory, BlockPos pos, @Nullable Direction face,
                             Snapshot snapshot) {
        this(containerId, playerInventory, new LinkedPlace(pos, face), snapshot);
    }

    private NetworkPickerMenu(int containerId, Inventory playerInventory, LinkedPlace place, Snapshot snapshot) {
        super(ModMenus.NETWORK_PICKER.get(), containerId);
        this.place = place;
        this.snapshot = snapshot;
        this.answer = addDataSlot(answers.slot(playerInventory.player));
        this.fixed = addDataSlot(fixed(playerInventory.player));
    }

    /** Client side: the snapshot arrives in the opening packet. */
    public NetworkPickerMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, LinkedPlace.STREAM_CODEC.decode(buffer),
                Snapshot.STREAM_CODEC.decode(buffer));
    }

    /** Opens the picker for a pad or an injector. */
    public static void open(ServerPlayer player, ServerLevel level, LinkedPlace place) {
        // Every way in asks (the way back from the overview too): the block's network as it is now.
        if (!place.admits(player)) {
            return;
        }
        Snapshot snapshot = Snapshot.of(LinkNetworkManager.get(level.getServer()), player, level, place);
        Component title = place.face() == null
                ? Component.translatable("gui.actualgenerators.picker.title.injector")
                : Component.translatable("gui.actualgenerators.picker.title.pad",
                Component.translatable("gui.actualgenerators.facing." + place.face().getName()));
        Windows.open(player,
                new SimpleMenuProvider((id, inventory, viewer) ->
                        new NetworkPickerMenu(id, inventory, place, snapshot), title),
                buffer -> {
                    LinkedPlace.STREAM_CODEC.encode(buffer, place);
                    Snapshot.STREAM_CODEC.encode(buffer, snapshot);
                });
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
        return place.face() == null;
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
        return Sharing.choices(snapshot.opening().teams());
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

    /** Whether there is a network to leave and the viewer may take it off: the Leave button is there only then. */
    public boolean canLeave() {
        return current() != null && fixed.get() == 0;
    }

    private DataSlot fixed(Player viewer) {
        return new DataSlot() {
            private int told;

            @Override
            public int get() {
                EnergyInjectorBlockEntity injector = viewer.level() instanceof ServerLevel level ? place.injector(level) : null;
                return injector == null ? told : LinkNetworkManager.get(viewer.getServer()).mayMove(injector, viewer) ? 0 : 1;
            }

            @Override
            public void set(int value) {
                told = value;
            }
        };
    }

    /** What the server answered a moment ago, shown for a while where the title is. */
    public WindowAnswer answer() {
        return WindowAnswer.byOrdinal(answer.get());
    }

    @Override
    public WindowAnswer.Shown answers() {
        return answers;
    }

    /**
     * Leave, a cross and a crown, which take pads off, or the network out of the player's hands, and closing or
     * claiming a network while somebody else's are on it: opening it again brings none back.
     * The bin of an empty network does not: nothing is on it.
     */
    @Override
    public boolean asksTwice(int button) {
        return button == BUTTON_LEAVE ? canLeave()
                : snapshot.opening().takesOff(button) || row(button, BUTTON_MEMBER_BASE, members().size()) >= 0 || row(button, BUTTON_TRANSFER_BASE, members().size()) >= 0;
    }

    @Override
    public List<Component> askedAgain(int button) {
        if (button == BUTTON_LEAVE) {
            return List.of(Component.translatable("gui.actualgenerators.picker.leave.armed"),
                    Component.translatable("gui.actualgenerators.picker.leave.armed.hint"));
        }
        if (button == BUTTON_CLAIM) {
            return List.of(Component.translatable("gui.actualgenerators.picker.claim.armed"),
                    Component.translatable("gui.actualgenerators.picker.shared.armed.hint"));
        }
        if (button == BUTTON_SHARED || button == BUTTON_SHARED_BACK) {
            boolean back = button == BUTTON_SHARED_BACK;
            return List.of(Component.translatable("gui.actualgenerators.picker.shared.armed" + (back ? ".back" : ""),
                            Component.translatable(sharing().step(back, snapshot.opening().teams()).key())),
                    Component.translatable("gui.actualgenerators.picker.shared.armed.hint"));
        }
        int heir = row(button, BUTTON_TRANSFER_BASE, members().size());
        int member = heir >= 0 ? heir : row(button, BUTTON_MEMBER_BASE, members().size());
        String key = heir >= 0 ? "gui.actualgenerators.picker.member.transfer.armed" : "gui.actualgenerators.picker.member.remove.armed";
        List<Component> lines = new ArrayList<>(List.of(Component.translatable(key, member < 0 ? "" : members().get(member).name()),
                Component.translatable(heir >= 0 ? key + ".hint" : removing(key + ".hint"))));
        if (heir >= 0 && sharing() == Sharing.TEAM) {
            // It is their team's from then on: whoever gives it away stays invited, and their team's pads go.
            lines.add(Component.translatable("gui.actualgenerators.picker.member.transfer.armed.team"));
        }
        return lines;
    }

    /** What a line says about the pads of somebody who is taken off: they go only where nothing but the invitation let them in. */
    public String removing(String key) {
        return switch (sharing()) {
            case PRIVATE -> key;
            case TEAM -> key + ".team";
            case PUBLIC -> key + ".public";
        };
    }

    /** Who may use the network the block is on, as of the last snapshot; private for none. */
    public Sharing sharing() {
        return choices().stream().filter(summary -> summary.id().equals(current())).findFirst()
                .map(summary -> summary.access().sharing()).orElse(Sharing.PRIVATE);
    }

    /** Who is invited onto the current network, as of the last snapshot. */
    public List<LinkNetworkManager.Member> members() {
        return snapshot.members();
    }

    /**
     * What a press of one of the lists' buttons is sent as: the row on the snapshot this window has now. The rows
     * go over the wire as numbers, and one pressed while a fresh list was on its way meant another network
     * on it, or another player; the server takes no press of a list it has replaced.
     */
    public int pressOf(int button) {
        return button < LIST_ROOM ? button : button + version % SNAPSHOTS * ROW_BUTTONS;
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

    /** Who may use the network, for whoever owns it. */
    @Override
    public List<Turn> turns() {
        return current() != null && owns() ? List.of(Turn.cycle(SHARED_BUTTON, BUTTON_SHARED, BUTTON_SHARED_BACK)
                .asking(asksTwice(BUTTON_SHARED) || asksTwice(BUTTON_SHARED_BACK))) : List.of();
    }

    @Override
    public boolean clickMenuButton(Player player, int pressed) {
        if (!(player.level() instanceof ServerLevel level)) {
            return false;
        }
        int id = pressed < LIST_ROOM ? pressed : pressed % ROW_BUTTONS;
        if (pressOf(id) != pressed || !mayChange(player) || isTooOften(player)) {
            return false;
        }
        LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
        UUID current = current();
        if (id == BUTTON_LEAVE) {
            if (!canLeave()) {
                return false;
            }
            place.leave(level, player);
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
        if (!asksTwice(id) && Opening.of(manager, player, current).takesOff(id)) {
            // Somebody's pad has come onto it since the window was told: it is told now, and asks first.
            resend(player, level);
            return true;
        }
        if (id == BUTTON_SHARED || id == BUTTON_SHARED_BACK) {
            if (current != null && manager.sharing(current) != sharing()) {
                // Somebody else pressed meanwhile: a step on from there is not the one this window shows.
                resend(player, level);
                return true;
            }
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
            if (current != null && manager.sharing(current) != sharing()) {
                // What becomes of their pads hangs on it, and the first press said so by what the window knew then.
                resend(player, level);
                return true;
            }
            if (current == null || !manager.removeMember(current, player, members.get(member).id())) {
                return false;
            }
            resend(player, level);
            return true;
        }
        int heir = row(id, BUTTON_TRANSFER_BASE, members.size());
        if (heir >= 0) {
            UUID to = members.get(heir).id();
            if (current == null || !manager.isOwner(current, player)) {
                return false;
            }
            if (manager.sharing(current) != sharing()) {
                // Whether the pads of the one who gives it away stay on it hangs on it, as with a member's cross.
                resend(player, level);
                return true;
            }
            if (!manager.canBeHanded(current, to)) {
                WindowAnswer.tell(player, WindowAnswer.HEIR_FULL);
                return true;
            }
            if (!manager.transfer(current, player, to)) {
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
            Windows.openFrom(serverPlayer, viewer -> open(viewer, level, place),
                    viewer -> NetworkOverviewMenu.open(viewer, place, overview, NetworkOverviewMenu.Tab.LIVE));
            return true;
        }
        int index = row(id, BUTTON_PICK_BASE, choices.size());
        if (index >= 0) {
            UUID chosen = choices.get(index).id();
            // The list is a snapshot; the network is asked again now, in case it closed meanwhile.
            if (!manager.canAccess(chosen, player) || place.refuses(level, player)) {
                return false;
            }
            place.join(level, chosen, player);
            LinkingToolItem.remember(player, chosen);
            finish(player);
            return true;
        }
        return false;
    }

    /** Every change here goes to all the network's pads, or makes the whole list anew. */
    private static boolean isTooOften(Player player) {
        return player instanceof ServerPlayer server && !Costly.allows(server);
    }

    /** The row of a list a button id presses, or -1 when the id is not one of that list's rows. */
    private static int row(int id, int base, int size) {
        int at = id - base;
        return at >= 0 && at < Math.min(size, LIST_ROOM) ? at : -1;
    }

    /** Makes a new network with the given name, owned by the player, and puts the block on it. */
    public void create(Player player, String name) {
        if (!mayChange(player) || isTooOften(player)) {
            return;
        }
        if (player.level() instanceof ServerLevel level) {
            if (place.refuses(level, player)) {
                return;
            }
            LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
            if (manager.hasTooManyEmpty(player.getUUID())) {
                WindowAnswer.tell(player, WindowAnswer.TOO_MANY_EMPTY);
                return;
            }
            UUID made = manager.create(name, level.dimension(), player);
            place.join(level, made, player);
            LinkingToolItem.remember(player, made);
        }
        finish(player);
    }

    /** Calls a network something else, whichever the block is on; its owner's call. */
    public void rename(Player player, UUID network, String name) {
        if (mayChange(player) && !isTooOften(player) && player.level() instanceof ServerLevel level
                && LinkNetworkManager.get(level.getServer()).rename(network, player, name)) {
            resend(player, level);
        }
    }

    /** Invites a player by name onto the current network, or says that there is none to invite; the owner's call. */
    public void invite(Player player, String name) {
        UUID current = current();
        if (current != null && mayChange(player) && !isTooOften(player) && player.level() instanceof ServerLevel level) {
            LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
            if (manager.takesNobodyMore(current)) {
                WindowAnswer.tell(player, WindowAnswer.PLAYERS_FULL);
                return;
            }
            manager.invite(current, player, name, letIn -> {
                // The name may have taken a while to look up.
                if (player.containerMenu != this) {
                    return;
                }
                if (letIn) {
                    resend(player, level);
                } else {
                    WindowAnswer.tell(player, manager.takesNobodyMore(current) ? WindowAnswer.PLAYERS_FULL : WindowAnswer.NO_SUCH_PLAYER);
                }
            });
        }
    }

    /** The choice is made: back to the block's window if that is where this came from, else closed. */
    private void finish(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            Windows.back(serverPlayer);
        }
    }

    /**
     * Something about a network or who may use it changed: both ends get a fresh snapshot, this one
     * so the member buttons keep pointing at the right players, the client's so it shows it.
     */
    private void resend(Player player, ServerLevel level) {
        if (player instanceof ServerPlayer serverPlayer) {
            update(Snapshot.of(LinkNetworkManager.get(level.getServer()), serverPlayer, level, place));
            PacketDistributor.sendToPlayer(serverPlayer, new PickerSnapshotPayload(containerId, snapshot));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return place.isBy(player) && mayChange(player);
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
        UUID now = place.network(level);
        return now == null || LinkNetworkManager.get(level.getServer()).canAccess(now, player);
    }
}
