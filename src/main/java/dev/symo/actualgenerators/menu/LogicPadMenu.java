package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.AmountExpression;
import dev.symo.actualgenerators.logistics.ChannelSettings;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadLook;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.network.AfarPadPayload;
import dev.symo.actualgenerators.network.ChannelNamesPayload;
import dev.symo.actualgenerators.network.ClipboardPayload;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.ToIntFunction;

/**
 * One pad's window: sixteen channels along the top, the chosen channel's name under them, its
 * kinds as tabs, and on the open tab everything this pad does with that kind on that channel.
 *
 * <p>Three levels, each in its own band. The palette picks a channel; the band under it names it
 * for the whole network. The tabs pick a kind, and each carries a box that says whether the
 * channel carries that kind at all. The panel the open tab joins is that one link
 * ({@link PadChannel}): In, Out and Push, under each the redstone mode it listens to, beside
 * them how the pad spreads what it sends, the Filter slot, the four numbers and, under them, the
 * rate those numbers make. None of it is shared with another kind, so what a click changes is
 * exactly what the open tab says. The redstone tab is the short one: no door, no spread and one
 * number, and where Push would be sit the three things a sender can read off its block.
 *
 *
 * <p>A pad can be set up before it is on any network. What a channel carries then lives on the
 * pad ({@link PadFace#localKinds}); the first network it joins takes those kinds for every
 * channel nobody has given a job yet, and a pad that leaves keeps a copy. Once linked, the
 * network's side (kinds, spread, who is on it) comes through the container data, because only
 * the server knows it; the pad's own side (roles, numbers, upgrades, filters, the network's name,
 * colour and centre) is read off the block entity, which the pad syncs on every change.
 *
 * <p>Every box the screen draws is listed in {@link #chrome(TransferKind)}, and every piece of
 * text it writes is a {@link PadWindowText.Line} from {@link #textLines()} or the popover's
 * builders, so the layout test sees that no two boxes share a pixel and the text test that no
 * line leaves its box.
 */
public class LogicPadMenu extends AbstractContainerMenu implements SecondPress.Asks, WindowAnswer.Holder {
    public static final int DATA_CHANNEL = 0;
    /** The kind whose tab is open, as an ordinal. */
    public static final int DATA_KIND = 1;
    /** Five bits per channel, three channels per slot (a slot is sixteen bits on the wire): one bit per kind the channel carries. */
    public static final int DATA_KINDS_BASE = 2;
    private static final int BITS_PER_CHANNEL = 5;
    private static final int CHANNELS_PER_KIND_SLOT = 3;
    private static final int KIND_SLOTS = (PadFace.CHANNELS + CHANNELS_PER_KIND_SLOT - 1) / CHANNELS_PER_KIND_SLOT;
    public static final int DATA_PADS = DATA_KINDS_BASE + KIND_SLOTS;
    public static final int DATA_INJECTORS = DATA_PADS + 1;
    /** Whether the viewer may use the window at all: the network's owner, the invited, or anyone on a public one. */
    public static final int DATA_ACCESS = DATA_INJECTORS + 1;
    /** How many pads with this pad's label could not be given a filter the last time it was published. */
    public static final int DATA_MISSING_FILTERS = DATA_ACCESS + 1;
    /** Whether the pad's block has a redstone signal: the client's own pad is not told of it. */
    public static final int DATA_SIGNAL = DATA_MISSING_FILTERS + 1;
    /** What the server answered to the last press, while it is said: a {@link WindowAnswer}. */
    public static final int DATA_ANSWER = DATA_SIGNAL + 1;
    /** How many pads with this pad's label have another tier than the label. */
    public static final int DATA_OTHER_TIERS = DATA_ANSWER + 1;
    /** The tier the pad's label stands for, one up; 0 where it says nothing of one. */
    public static final int DATA_LABEL_TIER = DATA_OTHER_TIERS + 1;
    public static final int DATA_SIZE = DATA_LABEL_TIER + 1;

    public static final int BUTTON_INSERT = 1;
    public static final int BUTTON_EXTRACT = 2;
    public static final int BUTTON_PUSH = 3;
    public static final int BUTTON_NETWORK_PICK = 7;
    public static final int BUTTON_NETWORK_LEAVE = 8;
    /** The window of the Filter in the open tab's slot: a right click on it with nothing in the hand. */
    public static final int BUTTON_FILTER = 9;
    /** Export: the pad's settings, as text, onto the player's clipboard. Import comes up as a payload with the text. */
    public static final int BUTTON_EXPORT = 11;
    /** Opens what the pad's network moved over time. */
    public static final int BUTTON_STATISTICS = 12;
    /** {@code BUTTON_CHANNEL_BASE + n} picks channel n, straight off the palette. */
    public static final int BUTTON_CHANNEL_BASE = 16;
    /** See {@link #nudgeButton}: which number, how far, and which way. */
    public static final int BUTTON_NUDGE_BASE = 32;
    /** The bay's Pause tab: this pad stops or runs again, its setup kept. */
    public static final int BUTTON_PAUSE = BUTTON_NUDGE_BASE + 32;
    /** The bay's Reset tab, on its second click: the pad blank, its filters and upgrades back to the player. */
    public static final int BUTTON_RESET = BUTTON_PAUSE + 1;
    /** {@code BUTTON_CARRY_BASE + kind.ordinal()}: the chosen channel carries that kind, for the whole network; again stops it. */
    public static final int BUTTON_CARRY_BASE = BUTTON_RESET + 1;
    /** See {@link #redstonePress}: In's, Out's or Push's redstone mode on the open link, one on or one back. */
    public static final int BUTTON_REDSTONE_BASE = BUTTON_CARRY_BASE + TransferKind.all().length;
    /** {@code BUTTON_SOURCE_BASE + source.ordinal()}: what a redstone sender reads; the redstone tab only. */
    public static final int BUTTON_SOURCE_BASE = BUTTON_REDSTONE_BASE + PadAction.values().length * 2;
    /** How the open link spreads what it sends, one on; not on the redstone tab. */
    public static final int BUTTON_SPREAD = BUTTON_SOURCE_BASE + 3;
    /** The same, one back: a right click. */
    public static final int BUTTON_SPREAD_BACK = BUTTON_SPREAD + 1;
    /** {@code BUTTON_TAB_BASE + kind.ordinal()} opens that kind's tab. */
    public static final int BUTTON_TAB_BASE = BUTTON_SPREAD_BACK + 1;

    public static final int FIELD_KEEP = 0;
    public static final int FIELD_AMOUNT = 1;
    public static final int FIELD_PRIORITY = 2;
    public static final int FIELD_DELAY = 3;
    public static final int FIELD_COUNT = 4;
    /** A plain click, a shift-click (or right click), a ctrl-click. */
    public static final int[] STEPS = {1, 8, 64};

    public static final int WIDTH = 296;
    /** Without the "Inventory" caption. */
    public static final int HEIGHT = 240;

    // ------------------------------------------------------------------ where things are

    /** The label's box, after the pad's picture or the way back: type a label, or pick one the network knows. */
    public static final MachineLayout.Box LABEL_BOX = new MachineLayout.Box("label", 25, 4, 87, 14);
    /** The label's text, short of the box's pencil. */
    public static final MachineLayout.Box LABEL_TEXT = new MachineLayout.Box("label text", 29, 8, 70, 8);
    public static final MachineLayout.Box LABEL_PENCIL = new MachineLayout.Box("label pencil", 101, 8, 7, 7);

    /** The most rows the label box's list has. */
    public static final int LABEL_ROWS = 6;

    /** A row of the label box's list, over the channels while it is open; not part of {@link #chrome}, it is a popover. */
    public static MachineLayout.Box labelRow(int index) {
        return new MachineLayout.Box("label row " + index, 25, 20 + index * 13, 130, 13);
    }

    public static MachineLayout.Box labelRowText(int index) {
        MachineLayout.Box row = labelRow(index);
        return new MachineLayout.Box(row.name() + " text", row.x() + 3, row.y() + 3, row.width() - 6, 8);
    }

    /** The bin of a row, beside it: the label goes off the network and off every pad that wears it, on the second click. */
    public static MachineLayout.Box labelBin(int index) {
        MachineLayout.Box row = labelRow(index);
        return new MachineLayout.Box(row.name() + " delete", row.x() + row.width() + 1, row.y(), row.height(), row.height());
    }

    /** When a picked label is one the network knows: a caption naming it, then the two answers, take its settings or push this pad's onto it. */
    public static final MachineLayout.Box LABEL_CAPTION = new MachineLayout.Box("label caption", 28, 22, 124, 8);
    public static final MachineLayout.Box LABEL_PULL_BUTTON = new MachineLayout.Box("label pull", 25, 33, 130, 14);
    public static final MachineLayout.Box LABEL_PUSH_BUTTON = new MachineLayout.Box("label push", 25, 49, 130, 14);

    /** The network: a key in its colour, a sample of it, the name, and at the right what is on it. */
    public static final MachineLayout.Box NETWORK_BUTTON = new MachineLayout.Box("network button", 116, 4, 150, 14);
    public static final MachineLayout.Box NETWORK_SAMPLE = new MachineLayout.Box("network sample", 121, 9, 4, 4);
    public static final MachineLayout.Box NETWORK_TEXT = new MachineLayout.Box("network text", 129, 8, 132, 8);
    /** The question before leaving, and that there is none: no sample stands before those. */
    private static final MachineLayout.Box NETWORK_WHOLE = new MachineLayout.Box("network text whole", 121, 8, 140, 8);

    /** The tier is the one thing a pad is fitted with since reach went to the injector. */
    private static final int TIER_SLOT_X = 271;
    private static final int UPGRADE_SLOT_Y = 3;

    /**
     * The bay on the right, outside the window proper, Mekanism's way: Export, Import, Pause,
     * Reset and, in a game with GuideME, the Guide page.
     */
    public static final int BAY_WIDTH = 24;
    public static final MachineLayout.Box EXPORT_TAB = new MachineLayout.Box("export tab", WIDTH, 6, BAY_WIDTH, 22);
    public static final MachineLayout.Box IMPORT_TAB = new MachineLayout.Box("import tab", WIDTH, 30, BAY_WIDTH, 22);
    public static final MachineLayout.Box PAUSE_TAB = new MachineLayout.Box("pause tab", WIDTH, 54, BAY_WIDTH, 22);
    public static final MachineLayout.Box RESET_TAB = new MachineLayout.Box("reset tab", WIDTH, 78, BAY_WIDTH, 22);
    /** Its place is kept in every game; the screen draws it only where GuideME is loaded. */
    public static final MachineLayout.Box GUIDE_TAB = new MachineLayout.Box("guide tab", WIDTH, 102, BAY_WIDTH, 22);
    /** Its place is kept on every pad; the screen draws it only on one with a network. */
    public static final MachineLayout.Box STATISTICS_TAB = new MachineLayout.Box("statistics tab", WIDTH, 126, BAY_WIDTH, 22);
    /** The page of the guide the Guide tab opens, a file of the guide's folder. */
    public static final String GUIDE_PAGE = "logic-pads.md";

    /** The four grounds of dark glass: the channels, what one of them does, the player's slots, and the open slot's Filter. */
    public static final MachineLayout.Box CHANNELS_GLASS = new MachineLayout.Box("channels glass", 5, 25, 78, 128);
    public static final MachineLayout.Box LINK_PANEL = new MachineLayout.Box("link panel", 86, 25, 205, 128);
    public static final MachineLayout.Box PLAYER_GLASS = new MachineLayout.Box("player glass", 5, 155, 168, 81);
    public static final MachineLayout.Box FILTER_GLASS = new MachineLayout.Box("filter glass", 176, 155, 115, 81);

    /** The channels: two columns of eight, each with its number after a strip of its colour. */
    private static final int CELL_COLUMNS = 2;
    private static final int CELL_WIDTH = 35;
    private static final int CELL_HEIGHT = 14;
    /** How wide the strip of colour is, inside the cell's edge. */
    public static final int CELL_STRIP = 3;
    private static final MachineLayout.Box[] CELLS = new MachineLayout.Box[PadFace.CHANNELS];
    private static final MachineLayout.Box[] CELL_NUMBERS = new MachineLayout.Box[PadFace.CHANNELS];

    static {
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            MachineLayout.Box cell = new MachineLayout.Box("channel " + channel, 8 + channel % CELL_COLUMNS * (CELL_WIDTH + 2),
                    28 + channel / CELL_COLUMNS * (CELL_HEIGHT + 1), CELL_WIDTH, CELL_HEIGHT);
            CELLS[channel] = cell;
            CELL_NUMBERS[channel] = PadWindowText.part(cell, "number", 7, 4, 12, 8);
        }
    }

    /** Where one channel's cell is. */
    public static MachineLayout.Box channelCell(int channel) {
        return CELLS[channel];
    }

    /** The triangle for one way in a cell: what comes in at the right, what goes out before it, or in its place where nothing comes. */
    public static MachineLayout.Box cellArrow(int channel, boolean out, boolean both) {
        return PadWindowText.part(CELLS[channel], out ? "out" : "in", out && both ? 21 : 28, out ? 4 : 7, 5, 3);
    }

    /** What a cell is filled with: the channel's colour taken well down into the dark, and nearly all the way while it carries nothing. */
    public static int cellGround(int colour, boolean used) {
        return WindowColours.towards(colour, WindowColours.WELL, used ? 0.72F : 0.94F);
    }

    /** How strongly the channel's colour washes the band at its left end, of 255: white stays dark enough for a name on it. */
    public static final int BAND_WASH = 75;

    /** What the band is at that end, where its name stands. */
    public static int bandGround(int colour) {
        return WindowColours.towards(WindowColours.WELL, colour, BAND_WASH / 255F);
    }

    /** The band over the open channel's settings, washed with its colour: its name, its number and a pencil. */
    public static final MachineLayout.Box CHANNEL_BAND = new MachineLayout.Box("channel band", 89, 28, 199, 13);
    public static final MachineLayout.Box BAND_TEXT = new MachineLayout.Box("channel band text", 97, 31, 118, 8);
    public static final MachineLayout.Box BAND_NUMBER = new MachineLayout.Box("channel band number", 216, 31, 58, 8);
    public static final MachineLayout.Box BAND_PENCIL = new MachineLayout.Box("channel band pencil", 278, 31, 7, 7);

    /**
     * One tab per kind, side by side: the open one as wide in every game, with its word, and the shut ones share what is
     * left, three of them, or four in a game with another mod's chemicals.
     */
    private static final int TAB_X = 89;
    private static final int TAB_Y = 44;
    private static final int TAB_HEIGHT = 15;
    private static final int TAB_OPEN = 79;
    private static final int TAB_SHUT = 39;
    private static final int TAB_SHUT_OF_FIVE = 29;
    private static final int TAB_GAP = 1;
    /** From a tab's left edge: how far a click carries the kind, and on the open one where the picture and the word begin. */
    private static final int CARRY_HIT = 12;
    private static final int TAB_WORD = 30;
    private static final int TAB_PICTURE = 13;

    /** The roles, then the Filter slot. */
    private static final int ROLE_Y = 63;
    private static final int KEY_HEIGHT = 15;
    private static final int ROLE_WIDTH = 48;
    public static final MachineLayout.Box INSERT_BUTTON = new MachineLayout.Box("in button", 89, ROLE_Y, ROLE_WIDTH, KEY_HEIGHT);
    public static final MachineLayout.Box EXTRACT_BUTTON = new MachineLayout.Box("out button", 139, ROLE_Y, ROLE_WIDTH, KEY_HEIGHT);
    public static final MachineLayout.Box PUSH_BUTTON = new MachineLayout.Box("push button", 189, ROLE_Y, ROLE_WIDTH, KEY_HEIGHT);
    private static final int FILTER_SLOT_X = 271;
    private static final int FILTER_SLOT_Y = ROLE_Y;
    /** What the slot is, before it. */
    private static final MachineLayout.Box FILTER_WORD = new MachineLayout.Box("filter word", 242, ROLE_Y + 4, 27, 8);

    /** Under each role the redstone mode it listens to, and beside them the spread: buttons that cycle. */
    private static final int STRIP_Y = 80;
    private static final MachineLayout.Box[] REDSTONE_BUTTONS = new MachineLayout.Box[PadAction.values().length];
    public static final MachineLayout.Box SPREAD_BUTTON = new MachineLayout.Box("spread button", 238, 83, 50, 12);
    public static final MachineLayout.Box SPREAD_TEXT = new MachineLayout.Box("spread text", 247, 86, 40, 8);
    /** On the redstone tab, in Push's place: what a sender reads. The stock stands beside the slot whose Filter it counts by. */
    private static final MachineLayout.Box SIGNAL_BUTTON = new MachineLayout.Box("source signal", 189, ROLE_Y, 34, KEY_HEIGHT);
    private static final MachineLayout.Box STOCK_BUTTON = new MachineLayout.Box("source stock", 225, ROLE_Y, 44, KEY_HEIGHT);
    private static final MachineLayout.Box COMPARATOR_BUTTON = new MachineLayout.Box("source comparator", 189, STRIP_Y, 80, KEY_HEIGHT);

    /** The four numbers: two columns of caption, minus, value and plus, two rows. */
    private static final int FIELD_Y = 100;
    private static final int FIELD_ROW = 18;
    private static final int[] FIELD_X = {90, 194};
    private static final int[] CAPTION_WIDTH = {43, 37};
    private static final int STEPPER_WIDTH = 12;
    private static final int VALUE_WIDTH = 33;

    private record Field(MachineLayout.Box caption, MachineLayout.Box captionText, MachineLayout.Box minus, MachineLayout.Box value,
                         MachineLayout.Box valueText, MachineLayout.Box plus) {
        static Field at(int field) {
            int column = field % 2;
            String name = "field " + field;
            int y = FIELD_Y + field / 2 * FIELD_ROW;
            int minus = FIELD_X[column] + CAPTION_WIDTH[column];
            int value = minus + STEPPER_WIDTH;
            return new Field(new MachineLayout.Box(name + " caption", FIELD_X[column], y, CAPTION_WIDTH[column], KEY_HEIGHT),
                    new MachineLayout.Box(name + " caption text", FIELD_X[column], y + 4, CAPTION_WIDTH[column], 8),
                    new MachineLayout.Box(name + " minus", minus, y, STEPPER_WIDTH, KEY_HEIGHT),
                    new MachineLayout.Box(name + " value", value, y, VALUE_WIDTH, KEY_HEIGHT),
                    new MachineLayout.Box(name + " value text", value + 1, y + 4, VALUE_WIDTH - 2, 8),
                    new MachineLayout.Box(name + " plus", value + VALUE_WIDTH, y, STEPPER_WIDTH, KEY_HEIGHT));
        }
    }

    private static final Field[] FIELDS = new Field[FIELD_COUNT];

    static {
        for (int field = 0; field < FIELD_COUNT; field++) {
            FIELDS[field] = Field.at(field);
        }
        for (PadAction action : PadAction.values()) {
            MachineLayout.Box role = roleButton(action);
            REDSTONE_BUTTONS[action.ordinal()] = new MachineLayout.Box("redstone " + action.name().toLowerCase(Locale.ROOT),
                    role.x(), STRIP_Y, role.width(), KEY_HEIGHT);
        }
    }

    /** What the numbers make, in words, after a lamp that says whether the pad moves anything. */
    public static final MachineLayout.Box RATE_LAMP = new MachineLayout.Box("rate lamp", 90, 141, 4, 4);
    public static final MachineLayout.Box RATE_LINE = new MachineLayout.Box("rate line", 99, 140, 189, 8);

    private static final int PLAYER_INVENTORY_X = 9;
    private static final int PLAYER_INVENTORY_Y = 158;
    private static final int HOTBAR_Y = 216;

    /** The Filter's glass: what it is and how long its list, then the list, or in two lines why there is none. */
    public static final MachineLayout.Box FILTER_CAPTION = new MachineLayout.Box("filter caption", 181, 159, 38, 8);
    public static final MachineLayout.Box FILTER_COUNT = new MachineLayout.Box("filter count", 220, 159, 66, 8);
    public static final MachineLayout.Box FILTER_WELL = new MachineLayout.Box("filter well", 179, 171, 110, 57);
    private static final int FILTER_COLUMNS = 6;
    private static final int FILTER_ROWS = 3;
    public static final int FILTER_PLACES = FILTER_COLUMNS * FILTER_ROWS;
    private static final MachineLayout.Box[] FILTER_PLACE = new MachineLayout.Box[FILTER_PLACES];
    private static final MachineLayout.Box[] FILTER_SAYS = {
            new MachineLayout.Box("filter says 1", 182, 191, 104, 8), new MachineLayout.Box("filter says 2", 182, 202, 104, 8)};

    static {
        for (int place = 0; place < FILTER_PLACES; place++) {
            FILTER_PLACE[place] = new MachineLayout.Box("filter place " + place, 180 + place % FILTER_COLUMNS * 18,
                    172 + place / FILTER_COLUMNS * 18 + 1, 18, 18);
        }
    }

    /** Where one of the Filter's entries is shown; its picture stands a pixel in. */
    public static MachineLayout.Box filterPlace(int place) {
        return FILTER_PLACE[place];
    }

    /**
     * Slot indices: a Filter slot per channel and filterable kind, all in one place and one shown,
     * in the pad's own slot order so a menu index is the handler index; then the tier.
     */
    private static final int SLOT_TIER = PadFace.FILTER_SLOTS;
    private static final int PAD_SLOTS = SLOT_TIER + 1;

    /** Import is a payload with the clipboard in it, and no button of the menu; it goes by this where it asks first. */
    public static final int PRESS_IMPORT = -11;
    /** The bin of the first of {@link #labels}, no button of the menu either; the next label's is one less. */
    public static final int PRESS_DELETE_LABEL = PRESS_IMPORT - 1;

    /** Where a label's bin asks first, whatever row it stands in while somebody types. */
    public int binPress(String label) {
        return PRESS_DELETE_LABEL - labels.indexOf(label);
    }

    private @Nullable String labelOfBin(int press) {
        int index = PRESS_DELETE_LABEL - press;
        return mayDeleteLabels() && index >= 0 && index < labels.size() ? labels.get(index) : null;
    }

    /** Whether the label box's list has bins: the labels are a network's, and the viewer may use it. */
    public boolean mayDeleteLabels() {
        return isLinked() && mayChangeNetwork();
    }

    /** Reset; leaving the network; a label's bin; and an import over a pad that has something set, which overwrites all of it. */
    @Override
    public boolean asksTwice(int button) {
        return switch (button) {
            case BUTTON_RESET -> true;
            case BUTTON_NETWORK_LEAVE -> isLinked();
            case PRESS_IMPORT -> face() instanceof PadFace face && face.hasAnythingSet();
            default -> labelOfBin(button) != null;
        };
    }

    @Override
    public List<Component> askedAgain(int button) {
        String label = labelOfBin(button);
        if (label != null) {
            return List.of(Component.translatable("gui.actualgenerators.link.label.delete.armed", label),
                    Component.translatable("gui.actualgenerators.link.label.delete.armed.hint"));
        }
        String key = "gui.actualgenerators.link." + switch (button) {
            case BUTTON_NETWORK_LEAVE -> "network.leave.armed";
            case PRESS_IMPORT -> "import.armed";
            default -> "reset.armed";
        };
        return List.of(Component.translatable(key), Component.translatable(key + ".hint"));
    }

    /** The kinds the window has a tab for, in their order: chemicals only in a game with a mod that has them. */
    public static List<TransferKind> tabs() {
        return tabs(Chemicals.present());
    }

    public static List<TransferKind> tabs(boolean chemicals) {
        return chemicals ? FIVE_TABS : FOUR_TABS;
    }

    private static final List<TransferKind> FIVE_TABS = List.of(TransferKind.listed());
    private static final List<TransferKind> FOUR_TABS = FIVE_TABS.stream().filter(kind -> kind != TransferKind.CHEMICAL).toList();

    /**
     * What stands elsewhere while another tab is open, worked out once: the window asks for it every frame. A tab is the
     * lamp that says whether the channel carries its kind, the kind's picture and, on the open one, its word.
     */
    private record Laid(EnumMap<TransferKind, MachineLayout.Box> tabs, EnumMap<TransferKind, MachineLayout.Box> lamps,
                        EnumMap<TransferKind, MachineLayout.Box> hits, EnumMap<TransferKind, MachineLayout.Box> pictures,
                        MachineLayout.@Nullable Box word, List<Target> targets) {
        private static final Laid[] OF_FOUR = all(false);
        private static final Laid[] OF_FIVE = all(true);

        static Laid of(TransferKind open, boolean chemicals) {
            return (chemicals ? OF_FIVE : OF_FOUR)[open.ordinal()];
        }

        private static Laid[] all(boolean chemicals) {
            Laid[] laid = new Laid[TransferKind.all().length];
            for (TransferKind open : TransferKind.all()) {
                laid[open.ordinal()] = lay(open, chemicals);
            }
            return laid;
        }

        private static Laid lay(TransferKind open, boolean chemicals) {
            Laid laid = new Laid(new EnumMap<>(TransferKind.class), new EnumMap<>(TransferKind.class),
                    new EnumMap<>(TransferKind.class), new EnumMap<>(TransferKind.class),
                    word(open, chemicals), new ArrayList<>());
            for (TransferKind kind : LogicPadMenu.tabs(chemicals)) {
                MachineLayout.Box tab = tab(kind, open, chemicals);
                String name = kind.name().toLowerCase(Locale.ROOT);
                int picture = kind == open ? TAB_PICTURE : CARRY_HIT + (tab.width() - 1 - CARRY_HIT - TAB_PICTURE) / 2;
                laid.tabs.put(kind, tab);
                laid.lamps.put(kind, new MachineLayout.Box("carry " + name, tab.x() + 3, tab.y() + 4, 7, 7));
                laid.hits.put(kind, new MachineLayout.Box("carry hit " + name, tab.x(), tab.y(), CARRY_HIT, tab.height()));
                laid.pictures.put(kind, new MachineLayout.Box("picture " + name, tab.x() + picture, tab.y() + 1, TAB_PICTURE, TAB_PICTURE));
            }
            laid.targets.addAll(aim(laid, open, chemicals));
            return laid;
        }

        private static MachineLayout.Box tab(TransferKind kind, TransferKind open, boolean chemicals) {
            List<TransferKind> tabs = LogicPadMenu.tabs(chemicals);
            int shut = chemicals ? TAB_SHUT_OF_FIVE : TAB_SHUT;
            int place = tabs.indexOf(kind);
            int before = tabs.indexOf(open);
            boolean pastTheOpenOne = before >= 0 && place > before;
            return new MachineLayout.Box("tab " + kind.name().toLowerCase(Locale.ROOT),
                    TAB_X + place * (shut + TAB_GAP) + (pastTheOpenOne ? TAB_OPEN - shut : 0), TAB_Y, kind == open ? TAB_OPEN : shut, TAB_HEIGHT);
        }

        private static MachineLayout.@Nullable Box word(TransferKind open, boolean chemicals) {
            if (!LogicPadMenu.tabs(chemicals).contains(open)) {
                return null;
            }
            MachineLayout.Box tab = tab(open, open, chemicals);
            return new MachineLayout.Box("tab word", tab.x() + TAB_WORD, tab.y() + 4, tab.width() - TAB_WORD - 2, 8);
        }

        private static List<Target> aim(Laid laid, TransferKind open, boolean chemicals) {
            List<Target> targets = new ArrayList<>(List.of(new Target(Part.LABEL, 0, LABEL_BOX), new Target(Part.NETWORK, 0, NETWORK_BUTTON),
                    new Target(Part.EXPORT, 0, EXPORT_TAB), new Target(Part.IMPORT, 0, IMPORT_TAB), new Target(Part.PAUSE, 0, PAUSE_TAB),
                    new Target(Part.RESET, 0, RESET_TAB), new Target(Part.GUIDE, 0, GUIDE_TAB), new Target(Part.STATISTICS, 0, STATISTICS_TAB),
                    new Target(Part.BAND, 0, CHANNEL_BAND), new Target(Part.FILTER, 0, FILTER_GLASS)));
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                targets.add(new Target(Part.CHANNEL, channel, channelCell(channel)));
            }
            for (TransferKind kind : LogicPadMenu.tabs(chemicals)) {
                MachineLayout.Box tab = laid.tabs.get(kind);
                targets.add(new Target(Part.CARRY, kind.ordinal(), laid.hits.get(kind)));
                targets.add(new Target(Part.TAB, kind.ordinal(), PadWindowText.part(tab, "rest", CARRY_HIT, 0, tab.width() - CARRY_HIT, tab.height())));
            }
            for (PadAction action : PadAction.values()) {
                if (hasAction(open, action)) {
                    targets.add(new Target(Part.ROLE, action.ordinal(), roleButton(action)));
                    targets.add(new Target(Part.REDSTONE, action.ordinal(), redstoneButton(action)));
                }
            }
            if (open == TransferKind.REDSTONE) {
                for (SignalSource source : SignalSource.values()) {
                    targets.add(new Target(Part.SOURCE, source.ordinal(), sourceButton(source)));
                }
            } else {
                targets.add(new Target(Part.SPREAD, 0, SPREAD_BUTTON));
            }
            for (int field = 0; field < FIELD_COUNT; field++) {
                if (fieldApplies(field, open)) {
                    targets.add(new Target(Part.NUMBER, field, fieldCaption(field)));
                    targets.add(new Target(Part.MINUS, field, fieldMinus(field)));
                    targets.add(new Target(Part.NUMBER, field, fieldValue(field)));
                    targets.add(new Target(Part.PLUS, field, fieldPlus(field)));
                }
            }
            return targets;
        }
    }

    /** What the mouse can mean something on. */
    public enum Part {
        LABEL, NETWORK, EXPORT, IMPORT, PAUSE, RESET, GUIDE, STATISTICS, CHANNEL, BAND, CARRY, TAB, ROLE, REDSTONE, SOURCE, SPREAD,
        MINUS, NUMBER, PLUS, FILTER
    }

    /** One place of the window a click or the mouse over it means something on: what it is, which of them (a channel, a field, an ordinal), and where. */
    public record Target(Part part, int which, MachineLayout.Box box) {
    }

    /**
     * Every place of the window with a tab open, slots excepted. The screen asks {@link #targetAt} for each click and each
     * tooltip and knows no other place, so what a test reads here is what a player can press.
     */
    public static List<Target> targets(TransferKind open, boolean chemicals) {
        return Collections.unmodifiableList(Laid.of(open, chemicals).targets);
    }

    /** What lies under a point of the window as it stands, or null: what can not be pressed right now is not there. */
    public @Nullable Target targetAt(double x, double y) {
        for (Target target : Laid.of(activeKind(), Chemicals.present()).targets) {
            MachineLayout.Box box = target.box;
            if (x >= box.x() && x < box.x() + box.width() && y >= box.y() && y < box.y() + box.height()) {
                return isThere(target) ? target : null;
            }
        }
        return null;
    }

    private boolean isThere(Target target) {
        return switch (target.part) {
            case STATISTICS -> isLinked();
            case MINUS -> canNudge(target.which, false);
            case PLUS -> canNudge(target.which, true);
            default -> true;
        };
    }

    /** The tab that opens one kind, while the tab of {@code open} is the open one. */
    public static MachineLayout.Box tabButton(TransferKind kind, TransferKind open, boolean chemicals) {
        return Laid.of(open, chemicals).tabs.get(kind);
    }

    /** The lamp on a tab that says, and where a click sets, whether the channel carries its kind. Inside its tab, so not in {@link #chrome}. */
    public static MachineLayout.Box carryBox(TransferKind kind, TransferKind open, boolean chemicals) {
        return Laid.of(open, chemicals).lamps.get(kind);
    }

    /** Where a click sets it: the tab's whole left end. */
    public static MachineLayout.Box carryHit(TransferKind kind, TransferKind open, boolean chemicals) {
        return Laid.of(open, chemicals).hits.get(kind);
    }

    /** The kind's picture on its tab. */
    public static MachineLayout.Box tabPicture(TransferKind kind, TransferKind open, boolean chemicals) {
        return Laid.of(open, chemicals).pictures.get(kind);
    }

    /** What a kind's picture is drawn in: its colour, a lighter one on the open tab, which is lit. */
    public static int tabInk(TransferKind kind, boolean open) {
        return open ? WindowColours.towards(WindowColours.kindInk(kind), WindowColours.TEXT, 0.35F) : WindowColours.kindInk(kind);
    }

    /** The role button a button id stands for. */
    public static MachineLayout.Box roleButton(int button) {
        return switch (button) {
            case BUTTON_INSERT -> INSERT_BUTTON;
            case BUTTON_EXTRACT -> EXTRACT_BUTTON;
            default -> PUSH_BUTTON;
        };
    }

    public static MachineLayout.Box roleButton(PadAction action) {
        return switch (action) {
            case IN -> INSERT_BUTTON;
            case OUT -> EXTRACT_BUTTON;
            case PUSH -> PUSH_BUTTON;
        };
    }

    /** Whether a kind's tab has an action at all: the redstone tab has no Push. */
    public static boolean hasAction(TransferKind kind, PadAction action) {
        return action != PadAction.PUSH || kind != TransferKind.REDSTONE;
    }

    /** The button under a role that says, and cycles, the redstone mode that role listens to. */
    public static MachineLayout.Box redstoneButton(PadAction action) {
        return REDSTONE_BUTTONS[action.ordinal()];
    }

    /** The id a click on an action's redstone button presses: its mode one on, or, for a right click, one back. */
    public static int redstonePress(PadAction action, boolean back) {
        return BUTTON_REDSTONE_BASE + action.ordinal() * 2 + (back ? 1 : 0);
    }

    /** The id a click on the spread button presses: the next spread, or, for a right click, the one before. */
    public static int spreadPress(boolean back) {
        return back ? BUTTON_SPREAD_BACK : BUTTON_SPREAD;
    }

    /** Where a button's word goes: inside its edge, on its middle line. */
    public static MachineLayout.Box buttonText(MachineLayout.Box button) {
        return new MachineLayout.Box(button.name() + " text", button.x() + 2, button.y() + (button.height() - 8) / 2 + 1, button.width() - 4, 8);
    }

    /** On the redstone tab: what a sender reads, one button a source. */
    public static MachineLayout.Box sourceButton(SignalSource source) {
        return switch (source) {
            case SIGNAL -> SIGNAL_BUTTON;
            case COMPARATOR -> COMPARATOR_BUTTON;
            case STOCK -> STOCK_BUTTON;
        };
    }

    /** Before a field's number, what it is. A click on it types the number too. */
    public static MachineLayout.Box fieldCaption(int field) {
        return FIELDS[field].caption;
    }

    public static MachineLayout.Box fieldCaptionText(int field) {
        return FIELDS[field].captionText;
    }

    public static MachineLayout.Box fieldMinus(int field) {
        return FIELDS[field].minus;
    }

    /** A field's value in a sunk box between its steppers. A click opens it for typing. */
    public static MachineLayout.Box fieldValue(int field) {
        return FIELDS[field].value;
    }

    /** The value's text, in the middle of its box. */
    public static MachineLayout.Box fieldValueText(int field) {
        return FIELDS[field].valueText;
    }

    public static MachineLayout.Box fieldPlus(int field) {
        return FIELDS[field].plus;
    }

    /** Everything the window draws on a kind's tab that is not a slot, so the layout test can see all of it. */
    public static List<MachineLayout.Box> chrome(TransferKind kind) {
        return chrome(kind, Chemicals.present());
    }

    public static List<MachineLayout.Box> chrome(TransferKind kind, boolean chemicals) {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(MachineLayout.WIDE_HEADER_PICTURE, LABEL_BOX, NETWORK_BUTTON, EXPORT_TAB,
                IMPORT_TAB, PAUSE_TAB, RESET_TAB, GUIDE_TAB, STATISTICS_TAB, CHANNEL_BAND, RATE_LAMP, RATE_LINE, FILTER_GLASS));
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            boxes.add(channelCell(channel));
        }
        for (TransferKind tab : tabs(chemicals)) {
            boxes.add(tabButton(tab, kind, chemicals));
        }
        for (PadAction action : PadAction.values()) {
            if (hasAction(kind, action)) {
                boxes.add(roleButton(action));
                boxes.add(redstoneButton(action));
            }
        }
        if (kind == TransferKind.REDSTONE) {
            for (SignalSource source : SignalSource.values()) {
                boxes.add(sourceButton(source));
            }
        } else {
            boxes.add(SPREAD_BUTTON);
        }
        if (saysFilter(kind)) {
            boxes.add(FILTER_WORD);
        }
        for (int field = 0; field < FIELD_COUNT; field++) {
            if (fieldApplies(field, kind)) {
                boxes.add(fieldCaption(field));
                boxes.add(fieldMinus(field));
                boxes.add(fieldValue(field));
                boxes.add(fieldPlus(field));
            }
        }
        return boxes;
    }

    /** Whether the slot has its word before it: energy has no slot, and on the redstone tab the stock's button stands there. */
    private static boolean saysFilter(TransferKind kind) {
        return kind != TransferKind.REDSTONE && kind != TransferKind.ENERGY;
    }

    /** The button id that moves one of the four numbers by one of the three steps, either way. */
    public static int nudgeButton(int field, int stepIndex, boolean up) {
        return BUTTON_NUDGE_BASE + field * 8 + stepIndex * 2 + (up ? 1 : 0);
    }

    // ------------------------------------------------------------------ state

    private final LogicPadBlockEntity padBlock;
    private final Direction facing;
    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final Player viewer;
    /** The pad there was when the window opened: its Filters and upgrades are what the slots hold. */
    private final @Nullable PadFace opened;
    private final WindowAnswer.Shown answers = new WindowAnswer.Shown();
    /** The label's other pads have not been told of the last change yet. */
    private boolean owed;
    /** The same of the last tier put in or taken out. */
    private boolean tierOwed;
    /** The tick that was in; they go out in a later one. */
    private int owedSince;

    private int channel;
    private TransferKind tab = TransferKind.ITEM;
    /** The labels the pad's network knew when the window opened and those given in it since, for the label box's list. */
    private final List<String> labels;
    /** Client side: the network's channel names, from the opener and then {@link #acceptChannelNames}. */
    private final String[] channelNames = new String[PadFace.CHANNELS];

    /**
     * The window was opened from a network's overview and not at the pad: the block that overview
     * was opened at, which the viewer has to stay by, and the network it is of.
     */
    public record Afar(LinkedPlace place, UUID network) {
        private static final StreamCodec<ByteBuf, Afar> STREAM_CODEC = StreamCodec.composite(
                LinkedPlace.STREAM_CODEC, Afar::place,
                UUIDUtil.STREAM_CODEC, Afar::network,
                Afar::new);
    }

    /** Where the overview it was opened from stands; null for a window opened at the pad. */
    private final @Nullable Afar afar;
    /** Server side, from afar: how often the pad's clients had been told of it when this one last was. */
    private int toldSyncs;

    /** Server side: reads live values straight off the pad and its network. */
    public LogicPadMenu(int containerId, Inventory playerInventory, LogicPadBlockEntity padBlock, Direction facing) {
        this(containerId, playerInventory, new Opened(padBlock, facing, labelsOf(padBlock, facing),
                channelNamesOf(padBlock, facing), null), null);
    }

    /** Client side: values arrive through the container data sync. */
    public LogicPadMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, Opened.read(playerInventory, extraData), new SimpleContainerData(DATA_SIZE));
    }

    /** What a window opens with, on either side. */
    private record Opened(LogicPadBlockEntity padBlock, Direction facing, List<String> labels, List<String> names, @Nullable Afar afar) {
        static Opened read(Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
            BlockPos pos = buffer.readBlockPos();
            Direction facing = Direction.from3DDataValue(buffer.readByte());
            List<String> labels = buffer.readList(FriendlyByteBuf::readUtf);
            List<String> names = buffer.readList(FriendlyByteBuf::readUtf);
            if (!buffer.readBoolean()) {
                return new Opened(readPad(playerInventory, pos), facing, labels, names, null);
            }
            Afar afar = Afar.STREAM_CODEC.decode(buffer);
            CompoundTag pad = ByteBufCodecs.TRUSTED_COMPOUND_TAG.decode(buffer);
            return new Opened(standIn(playerInventory.player.level(), pos, pad), facing, labels, names, afar);
        }
    }

    /**
     * The pad as the server described it, in no chunk: a client opening one from afar need not have
     * the block at all, and where it has it, the window still goes by what it is told.
     */
    private static LogicPadBlockEntity standIn(Level level, BlockPos pos, CompoundTag pad) {
        LogicPadBlockEntity padBlock = new LogicPadBlockEntity(pos, ModBlocks.LOGIC_PAD.get().defaultBlockState());
        padBlock.loadWithComponents(pad, level.registryAccess());
        padBlock.setLevel(level);
        return padBlock;
    }

    private LogicPadMenu(int containerId, Inventory playerInventory, Opened opened, @Nullable ContainerData synced) {
        super(ModMenus.LOGIC_PAD.get(), containerId);
        this.padBlock = opened.padBlock;
        this.facing = opened.facing;
        this.labels = new ArrayList<>(opened.labels);
        this.afar = opened.afar;
        this.toldSyncs = padBlock.syncs();
        acceptChannelNames(opened.names);
        this.data = synced != null ? synced : new PadData();
        this.access = ContainerLevelAccess.create(padBlock.getLevel(), padBlock.getBlockPos());
        this.viewer = playerInventory.player;

        // Where the player left it, while the server has not been restarted; else the link a
        // player most likely came for: the first one this pad does anything on.
        PadFace face = face();
        this.opened = face;
        if (face != null && face.lastChannel() >= 0 && face.lastKind() != null && tabs().contains(face.lastKind())) {
            channel = face.lastChannel();
            tab = face.lastKind();
        } else if (face != null) {
            search:
            for (int index = 0; index < PadFace.CHANNELS; index++) {
                for (TransferKind kind : tabs()) {
                    if (face.link(index, kind).participates()) {
                        channel = index;
                        tab = kind;
                        break search;
                    }
                }
            }
        }

        IItemHandler filters = face != null ? face.filterHandler() : new ItemStackHandler(PadFace.FILTER_SLOTS);
        for (int index = 0; index < PadFace.CHANNELS; index++) {
            addSlot(new FilterSlot(filters, index, TransferKind.ITEM, FILTER_SLOT_X, FILTER_SLOT_Y));
            addSlot(new FilterSlot(filters, index, TransferKind.FLUID, FILTER_SLOT_X, FILTER_SLOT_Y));
            addSlot(new FilterSlot(filters, index, TransferKind.REDSTONE, FILTER_SLOT_X, FILTER_SLOT_Y));
        }
        for (int index = 0; index < PadFace.CHANNELS; index++) {
            addSlot(new FilterSlot(filters, index, TransferKind.CHEMICAL, FILTER_SLOT_X, FILTER_SLOT_Y));
        }
        IItemHandler upgrades = face != null ? face.upgradeHandler() : new ItemStackHandler(PadFace.UPGRADE_SLOTS);
        addSlot(new UpgradeSlot(upgrades, PadFace.SLOT_TIER, TIER_SLOT_X, UPGRADE_SLOT_Y));
        PlayerSlots.add(this::addSlot, playerInventory, PLAYER_INVENTORY_X, PLAYER_INVENTORY_Y, HOTBAR_Y, PlayerSlots.NONE_LOCKED);
        addDataSlots(data);
    }

    /**
     * Opens a pad's window for a player who stands by the block {@code afar} names. The caller has
     * asked whether they may use the network and whether the pad's claim lets them; the pad comes
     * with the packet, since their client may not have the block.
     */
    public static void openFromAfar(ServerPlayer player, PadFace pad, Afar afar) {
        if (!(pad.level() instanceof ServerLevel level) || !(level.getBlockEntity(pad.hostPos()) instanceof LogicPadBlockEntity padBlock)) {
            return;
        }
        Direction facing = pad.direction();
        Windows.open(player, new SimpleMenuProvider((id, inventory, viewer) -> new LogicPadMenu(id, inventory,
                        new Opened(padBlock, facing, labelsOf(padBlock, facing), channelNamesOf(padBlock, facing), afar), null),
                        new Opener(padBlock, facing).getDisplayName()),
                buffer -> {
                    writeHead(buffer, padBlock, facing);
                    buffer.writeBoolean(true);
                    Afar.STREAM_CODEC.encode(buffer, afar);
                    ByteBufCodecs.TRUSTED_COMPOUND_TAG.encode(buffer, padBlock.tagOf(facing, level.registryAccess()));
                });
    }

    /** The window again after one that was opened out of it, at the same channel, on the same tab, and as far from the pad. */
    private void reopen(ServerPlayer player) {
        PadFace face = face();
        if (face == null) {
            return;
        }
        face.rememberView(channel, tab);
        if (afar != null) {
            openFromAfar(player, face.ref(), afar);
        } else {
            Windows.openAt(player, new LinkedPlace(padBlock.getBlockPos(), facing));
        }
    }

    /**
     * The same for a pad known by its place, where it may be: it has to be loaded, still on that network and in the
     * player's own dimension, and the claim it stands in has to let them use it as if they stood before it.
     */
    static boolean openFromAfar(ServerPlayer player, PadRef ref, Afar afar) {
        PadFace pad = !ref.at().dimension().equals(player.level().dimension()) ? null
                : LinkNetworkManager.get(player.serverLevel().getServer()).loadedPad(ref);
        if (pad == null || !afar.network.equals(pad.networkId()) || !ConfigCardItem.mayTouch(player, ref.at().pos(), ref.face())) {
            return false;
        }
        openFromAfar(player, pad, afar);
        return true;
    }

    /** The block the viewer stands by: the pad's, or the one the overview was opened at. */
    private LinkedPlace standsBy() {
        return afar == null ? new LinkedPlace(padBlock.getBlockPos(), facing) : afar.place;
    }

    /** Whether the window was opened from a network's overview and not at the pad. */
    public boolean isFromAfar() {
        return afar != null;
    }

    /** A pad with settings nobody was told of yet hands them on. */
    void publishOwed() {
        if (owed) {
            owed = false;
            publish();
        }
        if (tierOwed) {
            tierOwed = false;
            publishTier();
        }
    }

    /** What is owed goes out a tick later: the game comes by {@link #broadcastChanges} after every click too, not only once a tick. */
    void handOn() {
        if (owedSince != now()) {
            publishOwed();
        }
    }

    private int now() {
        return viewer.getServer() == null ? 0 : viewer.getServer().getTickCount();
    }

    @Override
    public void removed(Player player) {
        publishOwed();
        super.removed(player);
    }

    /** From afar the pad's own block updates may never reach the client, so the window is told itself. */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        handOn();
        if (afar != null && viewer instanceof ServerPlayer player && toldSyncs != padBlock.syncs()) {
            toldSyncs = padBlock.syncs();
            PacketDistributor.sendToPlayer(player, new AfarPadPayload(containerId, padBlock.tagOf(facing, player.registryAccess())));
        }
    }

    /** Client side, from afar: the pad as it is now. */
    public void acceptPad(CompoundTag pad) {
        if (afar != null) {
            padBlock.loadWithComponents(pad, viewer.registryAccess());
        }
    }

    /** How a pad block hands one of its pads to a player. */
    public record Opener(LogicPadBlockEntity padBlock, Direction facing) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return Component.translatable("block.actualgenerators.logic_pad.face",
                    Component.translatable("gui.actualgenerators.facing." + facing.getName()));
        }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
            return new LogicPadMenu(containerId, inventory, padBlock, facing);
        }
    }

    /** The opening packet of a window opened at the pad. */
    public static void writeOpener(FriendlyByteBuf buffer, LogicPadBlockEntity padBlock, Direction facing) {
        writeHead(buffer, padBlock, facing);
        buffer.writeBoolean(false);
    }

    private static void writeHead(FriendlyByteBuf buffer, LogicPadBlockEntity padBlock, Direction facing) {
        buffer.writeBlockPos(padBlock.getBlockPos());
        buffer.writeByte(facing.get3DDataValue());
        buffer.writeCollection(labelsOf(padBlock, facing), FriendlyByteBuf::writeUtf);
        buffer.writeCollection(channelNamesOf(padBlock, facing), FriendlyByteBuf::writeUtf);
    }

    /** The network's sixteen channel names, on the server; sixteen empties off it or for an unlinked pad. */
    private static List<String> channelNamesOf(LogicPadBlockEntity padBlock, Direction facing) {
        PadFace face = padBlock.face(facing);
        if (face == null || !(padBlock.getLevel() instanceof ServerLevel level)) {
            return LinkNetworkManager.noChannelNames();
        }
        return LinkNetworkManager.get(level.getServer()).channelNames(face.networkId());
    }

    /** The labels the pad's network knows, on the server; nothing off it or for an unlinked pad. */
    private static List<String> labelsOf(LogicPadBlockEntity padBlock, Direction facing) {
        PadFace face = padBlock.face(facing);
        if (face == null || !(padBlock.getLevel() instanceof ServerLevel level)) {
            return List.of();
        }
        return LinkNetworkManager.get(level.getServer()).labels(face.networkId());
    }

    /** The labels the network knew when the window opened, and those given in it since, alphabetical. */
    public List<String> labels() {
        return Collections.unmodifiableList(labels);
    }

    /**
     * A label was given in this window: the network knows it from now on. Typed a second time it was still
     * taken for a new one, and put what this pad was set to in between back without a question.
     */
    public void labelGiven(String label) {
        String clean = LinkNetworkManager.cleanLabel(label);
        if (!clean.isEmpty() && !labels.contains(clean)) {
            labels.add(clean);
            labels.sort(String.CASE_INSENSITIVE_ORDER);
        }
    }

    /** A label's bin, pressed the second time. */
    public void deleteLabel(String label) {
        PadFace face = face();
        if (face == null || !mayUse(face, viewer)) {
            return;
        }
        String clean = LinkNetworkManager.cleanLabel(label);
        manager(face).ifPresent(manager -> manager.deleteLabel(face.networkId(), clean, viewer));
        labelDeleted(clean);
    }

    /** A label was deleted in this window: its list has it no more. */
    public void labelDeleted(String label) {
        labels.remove(label);
    }

    /**
     * What the pad's network calls a channel, empty where nobody named it or the pad is on no
     * network. Live off the network on the server; on the client as the last payload said.
     */
    public String channelName(int channel) {
        PadFace face = face();
        if (face == null || !face.isLinked()) {
            return "";
        }
        int index = Math.floorMod(channel, PadFace.CHANNELS);
        if (face.level() instanceof ServerLevel level) {
            return LinkNetworkManager.get(level.getServer()).channelNames(face.networkId()).get(index);
        }
        return channelNames[index];
    }

    /** Client side: the names the server sent, the opener's or a rename's. */
    public void acceptChannelNames(List<String> names) {
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            channelNames[channel] = channel < names.size() ? ChannelSettings.cleanName(names.get(channel)) : "";
        }
    }

    /**
     * A channel named for the whole network, and every window open on a pad of that network told
     * at once. Only a linked pad's player who may use the network names one.
     */
    public void setChannelName(int channel, String name) {
        PadFace face = face();
        if (face == null || !face.isLinked() || !mayUse(face, viewer)
                || channel < 0 || channel >= PadFace.CHANNELS
                || !(face.level() instanceof ServerLevel level)) {
            return;
        }
        UUID network = face.networkId();
        LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
        manager.setChannelName(network, channel, name);
        List<String> names = manager.channelNames(network);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof LogicPadMenu menu && network.equals(menu.networkId())) {
                PacketDistributor.sendToPlayer(player, new ChannelNamesPayload(menu.containerId, names));
            }
        }
    }

    /** The network of the pad this window is open on, or null. */
    public @Nullable UUID networkId() {
        PadFace face = face();
        return face == null ? null : face.networkId();
    }

    /** Whether the player paused this pad. */
    public boolean paused() {
        PadFace face = face();
        return face != null && face.paused();
    }

    public String label() {
        PadFace face = face();
        return face == null ? "" : face.label();
    }

    /**
     * Pads wearing this pad's label that still lack one of the label's filters: the network's
     * count as it stands ({@link LinkNetworkManager#padsLackingAFilter}), the same in every
     * window of the label, until each pad has one.
     */
    public int missingFilters() {
        return data.get(DATA_MISSING_FILTERS);
    }

    /** Pads wearing this pad's label that have another tier than it, counted the same way ({@link LinkNetworkManager#padsOfAnotherTier}). */
    public int otherTiers() {
        return data.get(DATA_OTHER_TIERS);
    }

    /** The tier this pad's label stands for; null where it says nothing of one. */
    public @Nullable MachineTier labelTier() {
        int said = data.get(DATA_LABEL_TIER);
        return said == 0 ? null : MachineTier.byOrdinal(said - 1);
    }

    /** Whether a tier put into this pad, or taken out, is every other pad's too that wears its label. */
    public boolean tierIsTheLabels() {
        return isLinked() && !label().isEmpty();
    }

    /**
     * The label typed or picked in the window. {@code push} says which way the settings go when
     * the network already knows the label; see {@link LinkNetworkManager#relabel}. A label that this
     * window lists and somebody has deleted since has no settings to take: the player hears it, once.
     */
    public void setLabel(String label, boolean push) {
        PadFace face = face();
        if (face == null || !mayUse(face, viewer) || viewer instanceof ServerPlayer player && !Costly.allows(player)) {
            return;
        }
        Optional<LinkNetworkManager> manager = manager(face);
        if (manager.isPresent()) {
            String clean = LinkNetworkManager.cleanLabel(label);
            if (!push && labels.contains(clean) && !manager.get().knowsLabel(face.networkId(), clean)) {
                labels.remove(clean);
                WindowAnswer.tell(viewer, WindowAnswer.LABEL_GONE);
                return;
            }
            manager.get().relabel(face, label, push, viewer);
        } else {
            face.setLabel(label);
        }
    }

    /** The clipboard's text, applied to this pad: refused whole when it is not a pad's settings, or not the player's to use. */
    public void importText(String text) {
        PadFace face = face();
        if (face == null || !mayUse(face, viewer) || viewer instanceof ServerPlayer player && !Costly.allows(player)) {
            return;
        }
        Optional<PadSnapshot> snapshot = PadSnapshot.parse(text).map(sent -> sent.asSentByAClient(viewer.registryAccess()));
        if (snapshot.isPresent() && !snapshot.get().fitsOnACard()) {
            WindowAnswer.tell(viewer, WindowAnswer.TOO_BIG);
            return;
        }
        if (snapshot.isEmpty()) {
            WindowAnswer.tell(viewer, WindowAnswer.IMPORT_BAD);
            return;
        }
        UUID network = face.networkId();
        if (snapshot.get().applyTo(face, viewer, true).locked()) {
            WindowAnswer.tell(viewer, WindowAnswer.LOCKED);
            return;
        }
        WindowAnswer.tell(viewer, WindowAnswer.IMPORTED);
        afterChange();
        MachineTier tier = face.tier();
        if (tier != MachineTier.NONE && tier == snapshot.get().tier(viewer.registryAccess()) && Objects.equals(network, face.networkId())) {
            afterTierChange();
        } else {
            // The text brought no tier, or brought the pad onto a network whose label has its own.
            manager(face).ifPresent(manager -> manager.settleTier(face, viewer));
        }
    }

    /**
     * A setting was changed by hand: a labelled pad's settings go out to every pad wearing the label.
     * That reads and writes every one of them, so past what a hand does in a tick they go out
     * together at the end of it ({@link Costly}).
     */
    private void afterChange() {
        PadFace face = face();
        if (face != null && !face.label().isEmpty() && viewer instanceof ServerPlayer player && !Costly.allows(player)) {
            owed = true;
            owedSince = now();
            return;
        }
        publish();
    }

    private void publish() {
        PadFace face = face();
        if (face == null || !isTheOneOpened(face) || viewer.level().isClientSide || face.label().isEmpty()) {
            return;
        }
        manager(face).ifPresent(manager -> manager.publish(face, viewer));
    }

    /** A hand put a tier into the pad or took it out: every pad wearing its label gets the same, as {@link #afterChange} hands on a setting. */
    private void afterTierChange() {
        PadFace face = face();
        if (face != null && !face.label().isEmpty() && viewer instanceof ServerPlayer player && !Costly.allows(player)) {
            tierOwed = true;
            owedSince = now();
            return;
        }
        publishTier();
    }

    private void publishTier() {
        PadFace face = face();
        if (face != null && isTheOneOpened(face) && !viewer.level().isClientSide) {
            manager(face).ifPresent(manager -> manager.publishTier(face, viewer));
        }
    }

    private static LogicPadBlockEntity readPad(Inventory playerInventory, BlockPos pos) {
        if (playerInventory.player.level().getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock) {
            return padBlock;
        }
        return standIn(playerInventory.player.level(), pos, new CompoundTag());
    }

    // ------------------------------------------------------------------ slots

    /** The filter slot of the open tab on the open channel, or null on the energy tab, which has none. */
    public @Nullable Slot openFilterSlot() {
        int index = PadFace.filterSlot(activeChannel(), activeKind());
        return index < 0 ? null : slots.get(index);
    }

    /**
     * An entry dropped out of JEI onto the open filter slot:
     * it goes on the end of the Filter in the slot, once, and a labelled pad hands the change on as
     * a drop into the slot does. Nothing for an empty slot, a full list or a player the network is
     * not shared with.
     */
    public void addToOpenFilter(FilterContents.Entry sent) {
        FilterContents.Entry entry = sent.asSentByAClient(viewer.registryAccess());
        PadFace face = face();
        Slot slot = openFilterSlot();
        if (face == null || slot == null || entry.isEmpty() || !mayUse(face, viewer)
                || !(slot.getItem().getItem() instanceof FilterItem)) {
            return;
        }
        FilterContents contents = FilterItem.contents(slot.getItem());
        if (contents.entries().contains(entry) || contents.size() >= FilterContents.MAX_ENTRIES) {
            return;
        }
        FilterContents after = contents.add(entry);
        if (!after.fits(viewer.registryAccess())) {
            return;
        }
        ItemStack written = slot.getItem().copy();
        FilterItem.setContents(written, after);
        slot.set(written);
    }

    /** Whether a right click with nothing in the hand opens a Filter: one lies in the open tab's slot. */
    public boolean opensFilter() {
        return openFilterSlot() instanceof FilterSlot slot && slot.getItem().getItem() instanceof FilterItem && getCarried().isEmpty();
    }

    /**
     * The window of the Filter in the open tab's slot, while it stays in the pad: a right click on the
     * Filter in the pad opens it.
     */
    private boolean openFilter(PadFace face, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !opensFilter() || !(openFilterSlot() instanceof FilterSlot slot)) {
            return false;
        }
        if (FilterMenu.isOpen(serverPlayer.server, slot.getItemHandler(), slot.getSlotIndex())) {
            WindowAnswer.tell(player, WindowAnswer.FILTER_BUSY);
            return true;
        }
        Windows.openFrom(serverPlayer, this::reopen, viewer -> FilterMenu.open(viewer, this, slot));
        return true;
    }

    /** The Filter in one slot of the pad, written over from its own window. */
    void writeFilter(int slot, ItemStack written) {
        slots.get(slot).set(written);
    }

    /** The Filter item for one kind on one channel. All sit in the same place; only the open one shows. */
    public class FilterSlot extends BlockSlot {
        private final int channel;
        private final TransferKind kind;

        FilterSlot(IItemHandler handler, int channel, TransferKind kind, int x, int y) {
            super(handler, PadFace.filterSlot(channel, kind), x, y);
            this.channel = channel;
            this.kind = kind;
        }

        @Override
        public boolean isActive() {
            return channel == activeChannel() && kind == activeKind();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.getItem() instanceof FilterItem;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            afterChange();
        }
    }

    /**
     * An upgrade slot, which the screen draws a hint sprite in so it says what it wants. What goes
     * in or out is every pad's that wears the label, but the slot says so to nobody: the menu does,
     * with the click over ({@link LogicPadMenu#clicked}).
     */
    public class UpgradeSlot extends BlockSlot {
        UpgradeSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }
    }

    // ------------------------------------------------------------------ readouts

    /** The pad this window belongs to, or null once the block has gone. */
    public @Nullable PadFace face() {
        return padBlock.face(facing);
    }

    /** What this pad does with the open tab's kind on the chosen channel, or null once the block has gone. */
    public @Nullable PadChannel link() {
        PadFace face = face();
        return face == null ? null : face.link(activeChannel(), activeKind());
    }

    public Direction facing() {
        return facing;
    }

    public int activeChannel() {
        return Math.floorMod(data.get(DATA_CHANNEL), PadFace.CHANNELS);
    }

    /** The kind whose tab is open. */
    public TransferKind activeKind() {
        return TransferKind.byOrdinal(data.get(DATA_KIND));
    }

    /**
     * What a channel carries, one bit per kind by ordinal: the network's word once the pad is
     * linked, the pad's own before that. Zero is nothing yet.
     */
    public int channelKinds(int channel) {
        int packed = data.get(DATA_KINDS_BASE + channel / CHANNELS_PER_KIND_SLOT);
        return (packed >> ((channel % CHANNELS_PER_KIND_SLOT) * BITS_PER_CHANNEL)) & ChannelSettings.ALL_KINDS;
    }

    public boolean channelCarries(int channel, TransferKind kind) {
        return (channelKinds(channel) & ChannelSettings.bit(kind)) != 0;
    }

    public int activeKinds() {
        return channelKinds(activeChannel());
    }

    /** Whether the chosen channel carries the open tab's kind. */
    public boolean activeCarried() {
        return channelCarries(activeChannel(), activeKind());
    }

    /**
     * The triangles a palette cell or a tab wears: up while this pad sends there, down while it
     * receives, each held while the pad is paused or waits for its redstone signal that way, and so
     * moves nothing. Decided here and not in the screen, so a test on a server reads what the window draws.
     */
    public record Arrows(boolean sends, boolean receives, boolean sendsHeld, boolean receivesHeld) {
        public static final Arrows NONE = new Arrows(false, false, false, false);

        public boolean any() {
            return sends || receives;
        }
    }

    /**
     */
    public Arrows arrows(int channel, TransferKind kind) {
        PadFace face = face();
        if (face == null) {
            return Arrows.NONE;
        }
        PadChannel link = face.link(channel, kind);
        boolean carried = channelCarries(channel, kind);
        boolean sends = PadLook.sends(link, carried);
        boolean receives = PadLook.receives(link, carried);
        return new Arrows(sends, receives,
                sends && (face.paused() || waits(link, PadAction.OUT) != null || !link.extractEnabled())
                        && (face.paused() || waits(link, PadAction.PUSH) != null || !link.pushEnabled()),
                receives && (face.paused() || waits(link, PadAction.IN) != null));
    }

    /** Whether the pad's block has a redstone signal right now. */
    public boolean hasSignal() {
        return data.get(DATA_SIGNAL) != 0;
    }

    /** The redstone mode that keeps an action that is on from running right now, or null. */
    private @Nullable RedstoneMode waits(PadChannel link, PadAction action) {
        boolean on = switch (action) {
            case IN -> link.insertEnabled();
            case OUT -> link.extractEnabled();
            case PUSH -> link.pushEnabled();
        };
        RedstoneMode mode = link.redstoneMode(action);
        return on && !mode.canRun(hasSignal()) ? mode : null;
    }

    /**
     * What the open link waits for, for the line under the numbers, or null while it moves something. The line speaks
     * of what Out sends, so Out is asked first; without Out the link waits when all it has on waits.
     */
    private @Nullable RedstoneMode waitsFor(PadChannel link) {
        if (link.extractEnabled()) {
            return waits(link, PadAction.OUT);
        }
        RedstoneMode in = waits(link, PadAction.IN);
        RedstoneMode push = waits(link, PadAction.PUSH);
        return link.insertEnabled() && in == null || link.pushEnabled() && push == null ? null : in != null ? in : push;
    }

    /** What this pad does on one channel, over every kind: the palette cell's triangles. */
    public Arrows arrows(int channel) {
        boolean sends = false;
        boolean receives = false;
        boolean sending = false;
        boolean receiving = false;
        for (TransferKind kind : TransferKind.all()) {
            Arrows one = arrows(channel, kind);
            sends |= one.sends();
            receives |= one.receives();
            sending |= one.sends() && !one.sendsHeld();
            receiving |= one.receives() && !one.receivesHeld();
        }
        return new Arrows(sends, receives, sends && !sending, receives && !receiving);
    }

    /** How the open link spreads what it sends. */
    public Distribution spread() {
        PadChannel link = link();
        return link == null ? Distribution.NEAREST_FIRST : link.distribution(PadAction.OUT);
    }

    /** The redstone mode one of In, Out and Push listens to on the open link. */
    public RedstoneMode redstoneMode(PadAction action) {
        PadChannel link = link();
        return link == null ? action.startsWith(activeKind()) : link.redstoneMode(action);
    }

    /** Whether the open link has one of In, Out and Push switched on. */
    public boolean roleOn(PadAction action) {
        PadChannel link = link();
        return link != null && switch (action) {
            case IN -> link.insertEnabled();
            case OUT -> link.extractEnabled();
            case PUSH -> link.pushEnabled();
        };
    }

    public boolean isLinked() {
        PadFace face = face();
        return face != null && face.isLinked();
    }

    /** How many pads share this pad's network, this one included. */
    public int networkSize() {
        return data.get(DATA_PADS);
    }

    /** How many Energy Injectors are paying for it. */
    public int injectorCount() {
        return data.get(DATA_INJECTORS);
    }

    /** Whether the viewer may change what the network carries and how it spreads. */
    public boolean mayChangeNetwork() {
        return data.get(DATA_ACCESS) != 0;
    }

    /** The number a field shows for the open link. */
    public int fieldValueOf(int field) {
        PadChannel link = link();
        if (link == null) {
            return 0;
        }
        return switch (field) {
            case FIELD_KEEP -> link.keep(PadAction.IN);
            case FIELD_AMOUNT -> link.amount();
            case FIELD_PRIORITY -> link.priority();
            case FIELD_DELAY -> link.delayTicks();
            default -> 0;
        };
    }

    /** Whether a field is following the pad's tier rather than showing a number the player set. */
    public boolean fieldIsAuto(int field) {
        PadChannel link = link();
        if (link == null) {
            return false;
        }
        return switch (field) {
            case FIELD_AMOUNT -> link.amountIsAuto();
            case FIELD_DELAY -> link.delayIsAuto();
            default -> false;
        };
    }

    /**
     * Whether a field means anything for a kind: energy has no stock to keep, and redstone has
     * only the one number, where Keep sits, which is what the stock source calls full.
     */
    public static boolean fieldApplies(int field, @Nullable TransferKind kind) {
        if (kind == TransferKind.REDSTONE) {
            return field == FIELD_KEEP;
        }
        return field != FIELD_KEEP || kind != TransferKind.ENERGY;
    }

    /**
     * Whether a field's minus or plus moves its number: the field means something on the open
     * tab and the number is not at that end already. The window draws a stepper only then, since a
     * button is shown only while it can be pressed; the ends are
     * the ones {@link PadChannel}'s setters clamp to. Asked on both sides, so of the channel and tab the
     * window shows, never of the fields only the server sets.
     */
    public boolean canNudge(int field, boolean up) {
        PadFace face = face();
        TransferKind tab = activeKind();
        if (face == null || field < 0 || field >= FIELD_COUNT || !fieldApplies(field, tab)) {
            return false;
        }
        PadChannel link = face.link(activeChannel(), tab);
        return switch (field) {
            case FIELD_KEEP -> up ? link.keep(PadAction.IN) < PadChannel.ceilingFor(tab) : link.keep(PadAction.IN) > 0;
            case FIELD_AMOUNT -> up
                    ? link.amount() < face.amountCeiling(tab, link.delayTicks())
                    : link.amount() > PadChannel.unitFor(tab);
            case FIELD_PRIORITY -> up ? link.priority() < PadChannel.MAX_PRIORITY : link.priority() > PadChannel.MIN_PRIORITY;
            default -> up ? link.delayTicks() < PadChannel.MAX_DELAY_TICKS : link.delayTicks() > face.delayFloor(tab);
        };
    }

    // ------------------------------------------------------------------ text

    /** The label box: the banner while the player has not looked at it, else the label or its placeholder. */
    public PadWindowText.Line labelLine(boolean banner) {
        if (banner && (missingFilters() > 0 || otherTiers() > 0)) {
            return PadWindowText.bannerInHeader(LABEL_TEXT, missingFilters(), otherTiers());
        }
        return label().isEmpty() ? PadWindowText.labelEmpty(LABEL_TEXT) : PadWindowText.label(LABEL_TEXT, label());
    }

    /** A channel's number in its cell, quieter while the channel carries nothing. */
    public PadWindowText.Line cellLine(int channel) {
        return PadWindowText.channelCell(CELL_NUMBERS[channel], channel, channelKinds(channel) != 0);
    }

    public PadWindowText.Line bandLine() {
        return PadWindowText.band(BAND_TEXT, activeChannel(), channelName(activeChannel()));
    }

    public PadWindowText.Line bandNumberLine() {
        return PadWindowText.channelNumber(BAND_NUMBER, activeChannel());
    }

    /** The open tab's word; null in a game that has no tab for that kind. */
    public PadWindowText.@Nullable Line tabLine() {
        return tabLine(activeKind(), Chemicals.present());
    }

    public static PadWindowText.@Nullable Line tabLine(TransferKind open, boolean chemicals) {
        MachineLayout.Box word = Laid.of(open, chemicals).word;
        return word == null ? null : PadWindowText.tabWord(word, open);
    }

    /** In, Out or Push on its key, lit in the colour of its way while it is on. */
    public WindowColours.Look roleLook(PadAction action) {
        return roleOn(action) ? WindowColours.Look.lit(wayColour(action)) : new WindowColours.Look(WindowColours.EDGE, WindowColours.OFF);
    }

    public static int wayColour(PadAction action) {
        return switch (action) {
            case IN -> WindowColours.WAY_IN;
            case OUT -> WindowColours.WAY_OUT;
            case PUSH -> WindowColours.WAY_PUSH;
        };
    }

    /** The word on a role's key, after its picture. */
    public static PadWindowText.Line roleLine(PadAction action, boolean on) {
        return PadWindowText.roleWord(buttonText(roleButton(action)), action, on);
    }

    /** The button id of a role. */
    public static int rolePress(PadAction action) {
        return switch (action) {
            case IN -> BUTTON_INSERT;
            case OUT -> BUTTON_EXTRACT;
            case PUSH -> BUTTON_PUSH;
        };
    }

    /** What the open link's redstone sender reads. */
    public SignalSource source() {
        PadChannel link = link();
        return link == null ? SignalSource.SIGNAL : link.signalSource();
    }

    public static PadWindowText.Line sourceLine(SignalSource source, boolean picked) {
        return PadWindowText.sourceWord(buttonText(sourceButton(source)), source, picked);
    }

    /** The spread in use, in a word. */
    public PadWindowText.Line spreadLine() {
        return PadWindowText.spreadWord(SPREAD_TEXT, spread());
    }

    public PadWindowText.Line captionLine(int field) {
        return PadWindowText.caption(fieldCaptionText(field), field, activeKind());
    }

    public PadWindowText.Line valueLine(int field) {
        return PadWindowText.centred(PadWindowText.value(fieldValueText(field), field, activeKind(), fieldValueOf(field), fieldIsAuto(field)));
    }

    /** What the server answered to the last press, for three seconds after it; {@link WindowAnswer#NONE} else. */
    public WindowAnswer answer() {
        return WindowAnswer.byOrdinal(data.get(DATA_ANSWER));
    }

    @Override
    public WindowAnswer.Shown answers() {
        return answers;
    }

    /** What the open link does, with its lamp's colour for its own: green while it moves something, amber while something holds it. */
    public PadWindowText.Line rateLine() {
        if (answer() != WindowAnswer.NONE) {
            return answer().line(RATE_LINE);
        }
        PadChannel link = link();
        if (link == null) {
            return PadWindowText.rate(RATE_LINE, activeKind(), new PadWindowText.Flow(false, false, false, null,
                    false, false, false, SignalSource.SIGNAL, 1, 1));
        }
        PadWindowText.Flow flow = new PadWindowText.Flow(isLinked(), activeCarried(), paused(), waitsFor(link),
                link.insertEnabled(), link.extractEnabled(), link.pushEnabled(), link.signalSource(),
                link.amount(), link.delayTicks());
        return PadWindowText.toned(PadWindowText.rate(RATE_LINE, activeKind(), flow), rateTone(flow));
    }

    private PadWindowText.Tone rateTone(PadWindowText.Flow flow) {
        if (!flow.participates() || flow.linked() && !flow.carried()) {
            return PadWindowText.Tone.MUTED;
        }
        if (flow.paused() || flow.waits() != null) {
            return PadWindowText.Tone.WARN;
        }
        return isInReach() ? PadWindowText.Tone.GOOD : PadWindowText.Tone.MUTED;
    }

    /** What the network's key says while a second right click takes the pad off. */
    public static PadWindowText.Line leaveLine() {
        return PadWindowText.leaving(NETWORK_WHOLE);
    }

    /** The number a text typed for a field works out to; nothing for one that is none. */
    public static OptionalLong typed(int field, TransferKind kind, String text) {
        return AmountExpression.parse(text, field == FIELD_KEEP || field == FIELD_AMOUNT ? kind : null);
    }

    /** What a field's box takes, said while a text in it does not fit. */
    public static WhatFits whatFits(int field) {
        return switch (field) {
            case FIELD_PRIORITY -> WhatFits.PRIORITY;
            case FIELD_DELAY -> WhatFits.TICKS;
            default -> WhatFits.NUMBER;
        };
    }

    /** On a network, and inside its reach. */
    private boolean isInReach() {
        PadFace face = face();
        return face != null && face.isLinked() && face.inReach();
    }

    /** The network's key: its name and what is on it, or that there is none. {@code width} measures as the screen's font does. */
    public PadWindowText.NetworkWords networkWords(ToIntFunction<Component> width) {
        PadFace face = face();
        return networkWords(face == null || !face.isLinked() ? null
                : new PadWindowText.Network(face.networkName(), networkSize(), injectorCount(), face.inReach(), face.networkColour()), width);
    }

    public static PadWindowText.NetworkWords networkWords(PadWindowText.@Nullable Network network, ToIntFunction<Component> width) {
        return PadWindowText.networkInHeader(network == null ? NETWORK_WHOLE : NETWORK_TEXT, network, width);
    }

    public WindowColours.Look networkLook() {
        PadFace face = face();
        boolean linked = face != null && face.isLinked();
        return PadWindowText.networkLook(linked, linked && face.inReach(), linked ? face.networkColour() : 0);
    }

    // ------------------------------------------------------------------ the open slot's Filter

    /** The entries a Filter's glass has places for, how many more there are, and how many there are in all. */
    public record FilterShown(List<FilterContents.Entry> entries, int more, int all) {
        private static final FilterShown NOTHING = new FilterShown(List.of(), 0, 0);

        static FilterShown of(FilterContents contents) {
            List<FilterContents.Entry> entries = contents.entries();
            // The last place says how many more there are, once there are more than places.
            int shown = entries.size() <= FILTER_PLACES ? entries.size() : FILTER_PLACES - 1;
            return new FilterShown(List.copyOf(entries.subList(0, shown)), entries.size() - shown, entries.size());
        }
    }

    /** What was in the slot's Filter when {@link #filterShown} last read it: the same object until the Filter changes. */
    private @Nullable FilterContents filterRead;
    private FilterShown filterShown = FilterShown.NOTHING;

    /** What the open slot's Filter holds, read once for each change of it; nothing without one. */
    public FilterShown filterShown() {
        ItemStack filter = openFilter();
        if (filter.isEmpty()) {
            return FilterShown.NOTHING;
        }
        FilterContents contents = FilterItem.contents(filter);
        if (contents != filterRead) {
            filterRead = contents;
            filterShown = FilterShown.of(contents);
        }
        return filterShown;
    }

    /** The Filter in the open tab's slot, or nothing. */
    private ItemStack openFilter() {
        Slot slot = openFilterSlot();
        return slot != null && slot.getItem().getItem() instanceof FilterItem ? slot.getItem() : ItemStack.EMPTY;
    }

    /** The words of the Filter's glass: its caption and how many entries there are, or why there are none to see. */
    public List<PadWindowText.Line> filterLines() {
        int entries = filterShown().all();
        return entries > 0 ? List.of(PadWindowText.filterWord(FILTER_CAPTION), PadWindowText.filterCount(FILTER_COUNT, entries))
                : filterLines(activeKind(), !openFilter().isEmpty());
    }

    /** The same with no entry in it: what an empty Filter or none at all comes to on a kind's tab. */
    public static List<PadWindowText.Line> filterLines(TransferKind kind, boolean there) {
        List<PadWindowText.Line> lines = new ArrayList<>(List.of(PadWindowText.filterWord(FILTER_CAPTION)));
        lines.addAll(PadWindowText.filterSays(FILTER_SAYS[0], FILTER_SAYS[1], kind, there));
        return lines;
    }

    /** What stands before the slot; null on a tab that has none, or something else there. */
    public PadWindowText.@Nullable Line filterWordLine() {
        return saysFilter(activeKind()) ? PadWindowText.filterWord(FILTER_WORD) : null;
    }

    /** Every line the window draws on the open tab as it stands, the banner in when there is one. */
    public List<PadWindowText.Line> textLines(ToIntFunction<Component> width) {
        TransferKind kind = activeKind();
        List<PadWindowText.Line> lines = new ArrayList<>(networkWords(width).lines());
        lines.add(labelLine(true));
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            lines.add(cellLine(channel));
        }
        lines.add(bandLine());
        lines.add(bandNumberLine());
        PadWindowText.Line tab = tabLine();
        if (tab != null) {
            lines.add(tab);
        }
        for (PadAction action : PadAction.values()) {
            if (hasAction(kind, action)) {
                lines.add(roleLine(action, roleOn(action)));
            }
        }
        if (kind == TransferKind.REDSTONE) {
            for (SignalSource source : SignalSource.values()) {
                lines.add(sourceLine(source, source == source()));
            }
        } else {
            lines.add(spreadLine());
        }
        PadWindowText.Line filter = filterWordLine();
        if (filter != null) {
            lines.add(filter);
        }
        for (int field = 0; field < FIELD_COUNT; field++) {
            if (fieldApplies(field, kind)) {
                lines.add(captionLine(field));
                lines.add(valueLine(field));
            }
        }
        lines.add(rateLine());
        lines.addAll(filterLines());
        return lines;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean clickMenuButton(Player player, int id) {
        PadFace face = face();
        if (face == null || !mayUse(face, player)) {
            return false;
        }
        if (id >= BUTTON_CHANNEL_BASE && id < BUTTON_CHANNEL_BASE + PadFace.CHANNELS) {
            channel = id - BUTTON_CHANNEL_BASE;
            face.rememberView(channel, tab);
            return true;
        }
        if (id >= BUTTON_TAB_BASE && id < BUTTON_TAB_BASE + TransferKind.all().length) {
            TransferKind picked = TransferKind.byOrdinal(id - BUTTON_TAB_BASE);
            if (!tabs().contains(picked)) {
                return false;
            }
            tab = picked;
            face.rememberView(channel, tab);
            return true;
        }
        if (id >= BUTTON_NUDGE_BASE && id < BUTTON_NUDGE_BASE + FIELD_COUNT * 8) {
            if (!nudge(face, id - BUTTON_NUDGE_BASE)) {
                return false;
            }
            afterChange();
            return true;
        }
        if (id == BUTTON_PAUSE) {
            // The pad's own switch: never part of a label's settings, so nothing is published.
            face.setPaused(!face.paused());
            return true;
        }
        if (id == BUTTON_RESET) {
            // The label comes off with the rest and nothing is published: a blank pad sets up no other, and lacks nothing of a label.
            manager(face).ifPresent(manager -> manager.relabel(face, "", false, null));
            for (ItemStack stack : face.blank()) {
                PadSnapshot.giveBack(player, stack);
            }
            return true;
        }
        if (id == BUTTON_EXPORT) {
            if (player instanceof ServerPlayer serverPlayer && Costly.allows(serverPlayer)) {
                String text = PadSnapshot.of(face).toText();
                if (text.length() > PadSnapshot.LONGEST_TEXT) {
                    WindowAnswer.tell(serverPlayer, WindowAnswer.TOO_BIG);
                    return true;
                }
                PacketDistributor.sendToPlayer(serverPlayer, new ClipboardPayload(text));
                WindowAnswer.tell(serverPlayer, WindowAnswer.EXPORTED);
            }
            return true;
        }
        if (id == BUTTON_STATISTICS) {
            if (!face.isLinked() || !(player instanceof ServerPlayer serverPlayer)) {
                return false;
            }
            Windows.openFrom(serverPlayer, this::reopen, viewer -> StatisticsMenu.openNetwork(viewer, face.networkId(), standsBy()));
            return true;
        }
        if (id == BUTTON_NETWORK_PICK) {
            if (player instanceof ServerPlayer serverPlayer && face.level() instanceof ServerLevel level) {
                if (afar != null) {
                    // The picker would be the pad's, which the player does not stand by: the overview it was opened from.
                    Windows.back(serverPlayer);
                } else {
                    Windows.openFrom(serverPlayer, this::reopen, viewer -> NetworkPickerMenu.open(viewer, level, standsBy()));
                }
            }
            return true;
        }
        if (id == BUTTON_FILTER) {
            return openFilter(face, player);
        }
        if (id == BUTTON_NETWORK_LEAVE) {
            if (face.level() instanceof ServerLevel level) {
                new LinkedPlace(padBlock.getBlockPos(), facing).leave(level);
            }
            return true;
        }
        if (!clickLink(face, id)) {
            return false;
        }
        afterChange();
        return true;
    }

    /** A click on the open link or on what the channel carries; false for an id that is none of them, or refused. */
    private boolean clickLink(PadFace face, int id) {
        PadChannel link = face.link(channel, tab);
        TransferKind kind = tab;
        int chosen = channel;
        if (id >= BUTTON_CARRY_BASE && id < BUTTON_CARRY_BASE + TransferKind.all().length) {
            TransferKind carried = TransferKind.byOrdinal(id - BUTTON_CARRY_BASE);
            if (!tabs().contains(carried)) {
                return false;
            }
            setKind(face, carried, !carries(face, carried));
            return true;
        }
        if (id >= BUTTON_REDSTONE_BASE && id < BUTTON_SOURCE_BASE) {
            PadAction action = PadAction.byOrdinal((id - BUTTON_REDSTONE_BASE) / 2);
            if (!hasAction(kind, action)) {
                return false;
            }
            RedstoneMode now = link.redstoneMode(action);
            link.setRedstoneMode(action, (id - BUTTON_REDSTONE_BASE) % 2 == 1 ? now.previous() : now.next());
            return true;
        }
        if (id >= BUTTON_SOURCE_BASE && id < BUTTON_SOURCE_BASE + SignalSource.values().length) {
            if (kind != TransferKind.REDSTONE) {
                return false;
            }
            link.setSignalSource(SignalSource.byOrdinal(id - BUTTON_SOURCE_BASE));
            return true;
        }
        if (id == BUTTON_SPREAD || id == BUTTON_SPREAD_BACK) {
            if (kind == TransferKind.REDSTONE) {
                return false;
            }
            // The pad's own, like the rest of the link: set before the pad is on any network too.
            Distribution now = link.distribution(PadAction.OUT);
            link.setDistribution(id == BUTTON_SPREAD_BACK ? now.previous() : now.next());
            return true;
        }
        boolean on;
        switch (id) {
            case BUTTON_INSERT -> {
                link.toggleInsert();
                on = link.insertEnabled();
            }
            case BUTTON_EXTRACT -> {
                link.toggleExtract();
                on = link.extractEnabled();
            }
            case BUTTON_PUSH -> {
                if (kind == TransferKind.REDSTONE) {
                    return false;
                }
                link.togglePush();
                on = link.pushEnabled();
            }
            default -> {
                return false;
            }
        }
        if (on && !carries(face, kind)) {
            setKind(face, kind, true);
        }
        return true;
    }

    /** A typed number for the open link, clamped exactly as the steppers clamp. */
    public void setNumber(int field, long value) {
        PadFace face = face();
        if (face == null || !mayUse(face, viewer) || field < 0 || field >= FIELD_COUNT || !fieldApplies(field, tab)) {
            return;
        }
        PadChannel link = face.link(channel, tab);
        switch (field) {
            case FIELD_KEEP -> link.setKeep(value);
            case FIELD_AMOUNT -> link.setAmount(value);
            case FIELD_PRIORITY -> link.setPriority(value);
            default -> link.setDelay(value);
        }
        afterChange();
    }

    /** A linked pad is its network's: every click is the owner's or the invited's. An unlinked one is anyone's. */
    private static boolean mayUse(PadFace face, Player player) {
        return !face.isLinked() || manager(face).map(manager -> manager.canAccess(face.networkId(), player)).orElse(true);
    }

    /** Writes the kind where it lives: on the network once linked, on the pad before that. */
    private void setKind(PadFace face, TransferKind kind, boolean on) {
        int chosen = channel;
        if (face.isLinked()) {
            manager(face).ifPresent(manager -> manager.setChannelKind(face.networkId(), chosen, kind, on));
        } else {
            face.setLocalKind(chosen, kind, on);
        }
    }

    /** Whether the chosen channel carries a kind, as the server knows it. */
    private boolean carries(PadFace face, TransferKind kind) {
        return (kindsOf(face, channel, manager(face).orElse(null)) & ChannelSettings.bit(kind)) != 0;
    }

    private boolean nudge(PadFace face, int code) {
        int field = code / 8;
        int stepIndex = (code % 8) / 2;
        if (field >= FIELD_COUNT || stepIndex >= STEPS.length || !fieldApplies(field, tab)) {
            return false;
        }
        int step = STEPS[stepIndex] * ((code & 1) != 0 ? 1 : -1);
        PadChannel link = face.link(channel, tab);
        int unit = PadChannel.unitFor(tab);
        switch (field) {
            case FIELD_KEEP -> link.setKeep((long) link.keep(PadAction.IN) + step * unit);
            case FIELD_AMOUNT -> link.nudgeAmount(step * unit);
            case FIELD_PRIORITY -> link.nudgePriority(step);
            case FIELD_DELAY -> link.nudgeDelay(step);
            default -> {
                return false;
            }
        }
        return true;
    }

    private static Optional<LinkNetworkManager> manager(PadFace face) {
        return face.level() instanceof ServerLevel serverLevel
                ? Optional.of(LinkNetworkManager.get(serverLevel.getServer()))
                : Optional.empty();
    }

    static int kindsOf(PadFace face, int channel, @Nullable LinkNetworkManager manager) {
        if (face.isLinked()) {
            return manager == null ? 0 : manager.channelKinds(face.networkId(), channel);
        }
        return face.localKinds(channel);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < PAD_SLOTS) {
            if (!moveItemStackTo(stack, PAD_SLOTS, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            int filter = PadFace.filterSlot(activeChannel(), activeKind());
            boolean moved = filter >= 0 && stack.getItem() instanceof FilterItem
                    && moveItemStackTo(stack, filter, filter + 1, false);
            if (!moved && !moveItemStackTo(stack, SLOT_TIER, PAD_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        }

        return BlockSlot.movedByAShiftClick(slot, stack, original);
    }

    /**
     * A slot past a stack gives a stack at a time, by a key and by a swap too. A tier that is another one with
     * the click over goes out to the label's pads then and not before: while the game works a click out, what is
     * handed to the inventory or taken out of it is written over by what the click still has to put there.
     */
    @Override
    public void clicked(int slotId, int button, net.minecraft.world.inventory.ClickType clickType, Player player) {
        MachineTier before = opened == null ? MachineTier.NONE : opened.tier();
        if (!BlockSlot.clickedPastAStack(this, slotId, button, clickType, player)) {
            super.clicked(slotId, button, clickType, player);
        }
        if (opened != null && opened.tier() != before && !viewer.level().isClientSide) {
            afterTierChange();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        PadFace face = face();
        return face != null && isTheOneOpened(face) && !padBlock.isRemoved() && (afar == null ? stillValid(access, player, ModBlocks.LOGIC_PAD.get()) : stillValidFromAfar(face, player))
                && mayUse(face, player);
    }

    /**
     * Data loaded into a standing block of pads (a claim that refused one more on it, a command) makes
     * every pad of it anew, with copies of what is in them. The slots of this window are the old pad's:
     * what is taken out of them would be there twice, and what is put in is gone.
     */
    private boolean isTheOneOpened(PadFace face) {
        return viewer.level().isClientSide || face == opened;
    }

    /**
     * From afar the viewer stays by the block the overview was opened at and in the pad's dimension,
     * and the pad stays loaded, where it is and on that network.
     */
    private boolean stillValidFromAfar(PadFace face, Player player) {
        Level level = padBlock.getLevel();
        return afar != null && level != null && player.level() == level && afar.place.isBy(player)
                && (level.isClientSide || !padBlock.isRemoved() && LiveChunks.isThere(level, padBlock.getBlockPos())
                        && afar.network.equals(face.networkId()));
    }

    /** The server-side view of the network and the window, mirrored to the client each tick. */
    private class PadData implements ContainerData {
        @Override
        public int get(int index) {
            PadFace face = face();
            LinkNetworkManager manager = face != null && face.level() instanceof ServerLevel serverLevel
                    ? LinkNetworkManager.get(serverLevel.getServer())
                    : null;
            UUID network = face == null ? null : face.networkId();
            return switch (index) {
                case DATA_CHANNEL -> channel;
                case DATA_KIND -> tab.ordinal();
                case DATA_PADS -> manager == null ? 0 : manager.padCount(network);
                case DATA_INJECTORS -> manager == null ? 0 : manager.injectorCount(network);
                case DATA_ACCESS -> manager == null || network == null || manager.canAccess(network, viewer) ? 1 : 0;
                case DATA_MISSING_FILTERS -> manager == null || face == null ? 0 : manager.padsLackingAFilter(face);
                case DATA_SIGNAL -> face != null && face.isPowered() ? 1 : 0;
                case DATA_ANSWER -> answers.now(viewer.getServer());
                case DATA_OTHER_TIERS -> manager == null ? 0 : manager.padsOfAnotherTier(face);
                case DATA_LABEL_TIER -> manager != null && manager.labelTier(face) instanceof MachineTier tier ? tier.ordinal() + 1 : 0;
                default -> {
                    if (index >= DATA_KINDS_BASE && index < DATA_KINDS_BASE + KIND_SLOTS) {
                        yield face == null ? 0 : packedKinds(face, manager, (index - DATA_KINDS_BASE) * CHANNELS_PER_KIND_SLOT);
                    }
                    yield 0;
                }
            };
        }

        private static int packedKinds(PadFace face, @Nullable LinkNetworkManager manager, int first) {
            int packed = 0;
            for (int offset = 0; offset < CHANNELS_PER_KIND_SLOT && first + offset < PadFace.CHANNELS; offset++) {
                packed |= kindsOf(face, first + offset, manager) << (offset * BITS_PER_CHANNEL);
            }
            return packed;
        }

        @Override
        public void set(int index, int value) {
            // Server side is authoritative; the client's copy is the SimpleContainerData.
        }

        @Override
        public int getCount() {
            return DATA_SIZE;
        }
    }
}
