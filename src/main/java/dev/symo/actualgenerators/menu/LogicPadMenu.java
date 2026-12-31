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
import dev.symo.actualgenerators.logistics.NetworkLedger;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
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
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * One pad's window: sixteen channels along the top, the chosen channel's name at their end, its kinds as tabs, and on
 * the open tab everything this pad does with that kind on that channel.
 *
 * <p>The strip picks a channel, the tabs pick a kind, and a green line under a tab says that the channel carries that
 * kind at all. Under them stands that one link ({@link PadChannel}) as three cards, In, Push and Out ({@link PadCards}):
 * each has its switch, what it moves or the word why it does not, and under that only its own settings, its own Keep and
 * its own spread among them. None of it is shared with another kind, so what a click changes is exactly what the open tab
 * says. The redstone tab is the short one: no Push, no spread and one number, and on Out's card the three things a sender
 * can read off its block.
 *
 * <p>A left click does the thing. The redstone modes and the spreads are buttons that cycle,
 * a left click the next and a right click the one
 * before, each its own id ({@link #redstonePress}, {@link #spreadPress}): the server steps from
 * what the pad is set to, so two quick clicks are two steps. A number steps by 1, 8 (shift or right)
 * or 64 (ctrl), or is typed: a click on the value opens it for the keyboard and a
 * {@link dev.symo.actualgenerators.network.SetPadNumberPayload} carries what was typed, which
 * {@link #setNumber} clamps the way the steppers would.
 *
 * <p>A pad can be set up before it is on any network. What a channel carries is nobody's setting: a kind is on it while a
 * pad of the network has a card on for it there, which only the server knows and which comes through the container data,
 * like who is on the network. The pad's own side (roles, spread, numbers, upgrades, filters, the network's name, colour and
 * centre) is read off the block entity, which the pad syncs on every change.
 *
 * <p>Every box the screen draws is listed in {@link #chrome()}, and every piece of
 * text it writes is a {@link PadWindowText.Line} from {@link #textLines()} or the popover's
 * builders, so the layout test sees that no two boxes share a pixel and the text test that no
 * line leaves its box.
 */
public class LogicPadMenu extends AbstractContainerMenu implements SecondPress.Asks, Turns, WindowAnswer.Holder {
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
    /**
     * What In, Out and Push of the open link move, for their cards' heads: a {@code float} in two slots each, its low half
     * first, since a slot is sixteen bits on the wire. No number ({@code NaN}) while it is not known.
     */
    public static final int DATA_MOVED_BASE = DATA_LABEL_TIER + 1;
    public static final int DATA_SIZE = DATA_MOVED_BASE + PadAction.values().length * 2;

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
    public static final int BUTTON_PAUSE = BUTTON_NUDGE_BASE + 40;
    /** The bay's Reset tab, on its second click: the pad blank, its filters and upgrades back to the player. */
    public static final int BUTTON_RESET = BUTTON_PAUSE + 1;
    /** See {@link #redstonePress}: In's, Out's or Push's redstone mode on the open link, one on or one back. */
    public static final int BUTTON_REDSTONE_BASE = BUTTON_RESET + 1;
    /** {@code BUTTON_SOURCE_BASE + source.ordinal()}: what a redstone sender reads; the redstone tab only. */
    public static final int BUTTON_SOURCE_BASE = BUTTON_REDSTONE_BASE + PadAction.values().length * 2;
    /** See {@link #spreadPress}: how Out or Push of the open link spreads what it sends, one on or one back; not on the redstone tab. */
    public static final int BUTTON_SPREAD_BASE = BUTTON_SOURCE_BASE + SignalSource.values().length;
    /** {@code BUTTON_TAB_BASE + kind.ordinal()} opens that kind's tab. */
    public static final int BUTTON_TAB_BASE = BUTTON_SPREAD_BASE + 4;

    /** How much In fills the block to. */
    public static final int FIELD_KEEP_IN = 0;
    public static final int FIELD_AMOUNT = 1;
    public static final int FIELD_PRIORITY = 2;
    public static final int FIELD_DELAY = 3;
    /** How much Out leaves in the block; on the redstone tab what the stock is full at. */
    public static final int FIELD_KEEP_OUT = 4;
    public static final int FIELD_COUNT = 5;
    private static final int[] IN_FIELDS = {FIELD_KEEP_IN, FIELD_PRIORITY};
    private static final int[] OUT_FIELDS = {FIELD_KEEP_OUT, FIELD_AMOUNT, FIELD_DELAY};
    private static final int[] PUSH_FIELDS = {};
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

    /** The grounds of dark glass that are no card's ({@link PadCards}): the channels, the player's slots, and the open slot's Filter. */
    public static final MachineLayout.Box CHANNELS_GLASS = new MachineLayout.Box("channels glass", 5, 24, 286, 19);
    public static final MachineLayout.Box PLAYER_GLASS = new MachineLayout.Box("player glass", 5, 156, 168, 80);
    public static final MachineLayout.Box FILTER_GLASS = new MachineLayout.Box("filter glass", 176, 156, 115, 80);

    /**
     * The channels in one row, each with its number. Where this pad does something the cell is filled with the channel's colour
     * and says at its foot which way, by place and by colour: In, Out, Push. Elsewhere it is dark over a quiet line of its colour.
     */
    private static final int CELL_WIDTH = 13;
    private static final int CELL_HEIGHT = 15;
    private static final MachineLayout.Box[] CELLS = new MachineLayout.Box[PadFace.CHANNELS];
    /** Its number, while the channel carries nothing and while it carries something: they never change. */
    private static final PadWindowText.Line[][] CELL_NUMBERS = new PadWindowText.Line[PadFace.CHANNELS][];

    static {
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            MachineLayout.Box cell = new MachineLayout.Box("channel " + channel, 7 + channel * (CELL_WIDTH + 1), 26, CELL_WIDTH, CELL_HEIGHT);
            CELLS[channel] = cell;
            MachineLayout.Box number = PadWindowText.part(cell, "number", 1, 3, 12, 8);
            CELL_NUMBERS[channel] = new PadWindowText.Line[]{PadWindowText.channelCell(number, channel, false), PadWindowText.channelCell(number, channel, true)};
        }
    }

    /** The ways in the order their marks stand in, on a channel's cell and on a kind's tab. */
    private static final List<PadAction> WAYS = List.of(PadAction.IN, PadAction.OUT, PadAction.PUSH);
    private static final int MARK_HEIGHT = 2;

    public static List<PadAction> ways() {
        return WAYS;
    }

    /** Where a way's mark is in a channel's cell: at its foot, inside of the edge. */
    public static MachineLayout.Box cellMark(int channel, PadAction action) {
        return mark(CELLS[channel], 1, CELL_HEIGHT - 1 - MARK_HEIGHT, CELL_WIDTH - 2, action);
    }

    private static MachineLayout.Box mark(MachineLayout.Box in, int dx, int dy, int room, PadAction action) {
        int width = (room - WAYS.size() + 1) / WAYS.size();
        return PadWindowText.part(in, "mark " + action, dx + WAYS.indexOf(action) * (width + 1), dy, width, MARK_HEIGHT);
    }

    /** What a mark is drawn in: the way's colour where the pad has the card on, dark where it has not. */
    public static int markColour(PadAction action, boolean on) {
        return on ? wayColour(action) : WindowColours.UNLIT;
    }

    /** Where one channel's cell is. */
    public static MachineLayout.Box channelCell(int channel) {
        return CELLS[channel];
    }

    /** What a cell is filled with: the channel's colour, as bright as its number still reads on it, where this pad works; dark where it does not. */
    public static int cellGround(int colour, boolean worked) {
        if (!worked) {
            return WindowColours.WELL;
        }
        for (float down = 0.15F; down < 1; down += 0.05F) {
            int ground = WindowColours.towards(colour, WindowColours.WELL, down);
            if (WindowColours.contrast(ground, WindowColours.TEXT) >= WindowColours.WORDS) {
                return ground;
            }
        }
        return WindowColours.WELL;
    }

    /** A channel's colour as a light, lifted where it is too dark to be one: the open cell's edge and the bar before the name. */
    public static int channelLight(int colour) {
        return WindowColours.readableOn(cellGround(colour, true), colour, WindowColours.PICTURES);
    }

    /** The line at the foot of a cell this pad does nothing on: which colour the channel has. */
    public static int idleLine(int colour) {
        return WindowColours.towards(colour, WindowColours.WELL, 0.45F);
    }

    /** The chosen channel's name after the last cell, a bar of its colour before it and a pencil at its end. */
    public static final MachineLayout.Box CHANNEL_NAME = new MachineLayout.Box("channel name", 233, 26, 56, 15);
    public static final MachineLayout.Box NAME_TEXT = new MachineLayout.Box("channel name text", 240, 30, 39, 8);
    public static final MachineLayout.Box NAME_PENCIL = new MachineLayout.Box("channel name pencil", 280, 30, 7, 7);
    /** While it is typed the name's box reaches back over the last cells, which are not there then: a name is longer than the box. */
    public static final MachineLayout.Box NAME_TYPING = new MachineLayout.Box("channel name typing", 161, 26, 128, 15);
    public static final MachineLayout.Box NAME_TYPED = new MachineLayout.Box("channel name typed", 168, 30, 118, 8);

    private static final int PLAYER_INVENTORY_X = 9;
    private static final int PLAYER_INVENTORY_Y = 159;
    private static final int HOTBAR_Y = 217;

    /** The Filter's glass: the slot, beside it what it is, how long its list is and what a click does, and under them the list or in two lines why there is none. */
    private static final int FILTER_SLOT_X = 181;
    private static final int FILTER_SLOT_Y = 161;
    public static final MachineLayout.Box FILTER_WORDS = new MachineLayout.Box("filter words", 201, 159, 87, 21);
    public static final MachineLayout.Box FILTER_CAPTION = new MachineLayout.Box("filter caption", 203, 161, 46, 8);
    public static final MachineLayout.Box FILTER_COUNT = new MachineLayout.Box("filter count", 250, 161, 36, 8);
    public static final MachineLayout.Box FILTER_CLICK = new MachineLayout.Box("filter click", 203, 170, 83, 8);
    public static final MachineLayout.Box FILTER_LIST = new MachineLayout.Box("filter list", 180, 182, 108, 53);
    private static final int FILTER_COLUMNS = 6;
    private static final int FILTER_ROWS = 3;
    public static final int FILTER_PLACES = FILTER_COLUMNS * FILTER_ROWS;
    private static final MachineLayout.Box[] FILTER_PLACE = new MachineLayout.Box[FILTER_PLACES];
    private static final MachineLayout.Box[] FILTER_SAYS = {
            new MachineLayout.Box("filter says 1", 182, 198, 104, 8), new MachineLayout.Box("filter says 2", 182, 209, 104, 8)};

    static {
        for (int place = 0; place < FILTER_PLACES; place++) {
            FILTER_PLACE[place] = new MachineLayout.Box("filter place " + place, FILTER_LIST.x() + 1 + place % FILTER_COLUMNS * 18,
                    FILTER_LIST.y() + 1 + place / FILTER_COLUMNS * 18, 16, 16);
        }
    }

    /** Where the picture of one of the Filter's entries is shown. */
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
            case PRESS_IMPORT -> face() instanceof PadFace face && (face.hasAnythingSet() || hasAFilter());
            default -> labelOfBin(button) != null;
        };
    }

    /**
     * What an answer to the question a known label asks does, and what it takes: to {@code push} hands every pad wearing
     * the label this pad's settings, and fits what they lack out of the inventory of whoever answers.
     */
    public static List<Component> labelAnswer(boolean push) {
        return List.of(Component.translatable("gui.actualgenerators.link.label." + (push ? "push" : "pull") + ".tip"), takes(push));
    }

    /** What the Import tab does with a click, and what that takes: a text that brings a label sets every pad wearing it. */
    public static List<Component> importTooltip() {
        return List.of(Component.translatable("gui.actualgenerators.link.import"),
                Component.translatable("gui.actualgenerators.link.import.hint").withStyle(ChatFormatting.GRAY),
                Component.translatable("gui.actualgenerators.link.takes.label").withStyle(ChatFormatting.GRAY));
    }

    /** Under whatever hands settings to one pad or to many: what they lack for it is the player's to give. */
    static MutableComponent takes(boolean many) {
        return Component.translatable("gui.actualgenerators.link.takes." + (many ? "pads" : "pad")).withStyle(ChatFormatting.GRAY);
    }

    /** Whether a Filter is in the pad, by the window's own slots: the pad a client knows has none ({@link PadFace#saveForClients}). */
    private boolean hasAFilter() {
        return slots.stream().anyMatch(slot -> slot instanceof FilterSlot && slot.hasItem());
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

    /** One kind's tab: its key, the run of its picture and its word, and under them the marks of what this pad does with the kind on the open channel. */
    public record Tab(MachineLayout.Box box, MachineLayout.Box text) {
        private static Tab at(TransferKind kind, int x, int width) {
            MachineLayout.Box box = new MachineLayout.Box("tab " + kind.name().toLowerCase(Locale.ROOT), x, 45, width, 16);
            return new Tab(box, PadWindowText.part(box, "word", 2, 4, width - 4, 8));
        }

        public MachineLayout.Box mark(PadAction action) {
            return LogicPadMenu.mark(box, 3, 12, box.width() - 6, action);
        }

        /** Each as wide as its word is in the language that needs the most, over the whole window in both sets. */
        private static int width(TransferKind kind, boolean chemicals) {
            return switch (kind) {
                case ITEM -> chemicals ? 45 : 63;
                case FLUID -> chemicals ? 46 : 64;
                case CHEMICAL -> 70;
                case ENERGY -> chemicals ? 54 : 73;
                case REDSTONE -> chemicals ? 63 : 80;
            };
        }
    }

    /** Where the tabs stand and what there is to press on each of them, worked out once: the window asks for it every frame. */
    private record Laid(EnumMap<TransferKind, Tab> tabs, EnumMap<TransferKind, List<Target>> targets) {
        private static final Laid OF_FOUR = lay(false);
        private static final Laid OF_FIVE = lay(true);

        static Laid of(boolean chemicals) {
            return chemicals ? OF_FIVE : OF_FOUR;
        }

        private static Laid lay(boolean chemicals) {
            Laid laid = new Laid(new EnumMap<>(TransferKind.class), new EnumMap<>(TransferKind.class));
            int x = CHANNELS_GLASS.x();
            for (TransferKind kind : LogicPadMenu.tabs(chemicals)) {
                int width = Tab.width(kind, chemicals);
                laid.tabs.put(kind, Tab.at(kind, x, width));
                x += width + 2;
            }
            for (TransferKind open : TransferKind.all()) {
                laid.targets.put(open, Collections.unmodifiableList(aim(laid, open)));
            }
            return laid;
        }

        private static List<Target> aim(Laid laid, TransferKind open) {
            List<Target> targets = new ArrayList<>(List.of(new Target(Part.LABEL, 0, LABEL_BOX), new Target(Part.NETWORK, 0, NETWORK_BUTTON),
                    new Target(Part.EXPORT, 0, EXPORT_TAB), new Target(Part.IMPORT, 0, IMPORT_TAB), new Target(Part.PAUSE, 0, PAUSE_TAB),
                    new Target(Part.RESET, 0, RESET_TAB), new Target(Part.GUIDE, 0, GUIDE_TAB), new Target(Part.STATISTICS, 0, STATISTICS_TAB),
                    new Target(Part.NAME, 0, CHANNEL_NAME), new Target(Part.FILTER, 0, FILTER_WORDS), new Target(Part.FILTER, 0, FILTER_LIST)));
            for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
                targets.add(new Target(Part.CHANNEL, channel, channelCell(channel)));
            }
            laid.tabs.forEach((kind, tab) -> targets.add(new Target(Part.TAB, kind.ordinal(), tab.box)));
            PadCards cards = PadCards.of(open);
            for (PadAction action : PadAction.values()) {
                PadCards.Card card = cards.card(action);
                if (card != null) {
                    targets.add(new Target(Part.ROLE, action.ordinal(), card.head()));
                    aim(targets, Part.REDSTONE, action.ordinal(), cards.redstone(action));
                    aim(targets, Part.SPREAD, action.ordinal(), cards.spread(action));
                }
            }
            for (SignalSource source : SignalSource.values()) {
                aim(targets, Part.SOURCE, source.ordinal(), cards.source(source));
            }
            for (int field = 0; field < FIELD_COUNT; field++) {
                PadCards.Stepper number = cards.number(field);
                if (number != null) {
                    targets.addAll(List.of(new Target(Part.NUMBER, field, number.caption()), new Target(Part.MINUS, field, number.minus()),
                            new Target(Part.NUMBER, field, number.value()), new Target(Part.PLUS, field, number.plus())));
                }
            }
            return targets;
        }

        /** A setting's name is pressed as its key is. */
        private static void aim(List<Target> targets, Part part, int which, PadCards.@Nullable Choice choice) {
            if (choice != null) {
                if (choice.caption() != null) {
                    targets.add(new Target(part, which, choice.caption()));
                }
                targets.add(new Target(part, which, choice.key()));
            }
        }
    }

    /** What the mouse can mean something on. */
    public enum Part {
        LABEL, NETWORK, EXPORT, IMPORT, PAUSE, RESET, GUIDE, STATISTICS, CHANNEL, NAME, TAB, ROLE, REDSTONE, SOURCE, SPREAD,
        MINUS, NUMBER, PLUS, FILTER
    }

    /** One place of the window a click or the mouse over it means something on: what it is, which of them (a channel, a field, an ordinal), and where. */
    public record Target(Part part, int which, MachineLayout.Box box) {
    }

    /**
     * Every place of the window with a tab open and all its cards on, slots excepted. The screen asks {@link #targetAt} for each click and each
     * tooltip and knows no other place, so what a test reads here is what a player can press.
     */
    public static List<Target> targets(TransferKind open, boolean chemicals) {
        return Laid.of(chemicals).targets.get(open);
    }

    /** What lies under a point of the window as it stands, or null: what can not be pressed right now is not there. */
    public @Nullable Target targetAt(double x, double y) {
        for (Target target : targets(activeKind(), Chemicals.present())) {
            MachineLayout.Box box = target.box;
            if (x >= box.x() && x < box.x() + box.width() && y >= box.y() && y < box.y() + box.height()) {
                return isThere(target) ? target : null;
            }
        }
        return null;
    }

    /** Whether a click on it means something as the window stands: the settings of a card that is off are not there. */
    public boolean isThere(Target target) {
        return switch (target.part) {
            case STATISTICS -> isLinked();
            case REDSTONE, SPREAD -> roleOn(PadAction.byOrdinal(target.which));
            case SOURCE -> roleOn(PadAction.OUT);
            case NUMBER -> roleOn(cardOf(target.which));
            case MINUS -> roleOn(cardOf(target.which)) && canNudge(target.which, false);
            case PLUS -> roleOn(cardOf(target.which)) && canNudge(target.which, true);
            default -> true;
        };
    }

    /** The redstone and spread buttons and the numbers of the cards that are on, the cards' own switches, and the pause: up, the pad runs. */
    @Override
    public List<Turn> turns() {
        List<Turn> turns = new ArrayList<>();
        for (Target target : targets(activeKind(), Chemicals.present())) {
            if (!isThere(target)) {
                continue;
            }
            PadAction action = PadAction.byOrdinal(target.which);
            switch (target.part) {
                case REDSTONE -> turns.add(Turn.cycle(target.box, redstonePress(action, false), redstonePress(action, true)));
                case SPREAD -> turns.add(Turn.cycle(target.box, spreadPress(action, false), spreadPress(action, true)));
                case ROLE -> turns.add(Turn.toggle(target.box, rolePress(action), roleOn(action)));
                case PAUSE -> turns.add(Turn.toggle(target.box, BUTTON_PAUSE, !paused()));
                default -> {
                }
            }
        }
        PadCards cards = PadCards.of(activeKind());
        for (int field = 0; field < FIELD_COUNT; field++) {
            PadCards.Stepper number = cards.number(field);
            if (number != null && roleOn(cardOf(field))) {
                int which = field;
                turns.add(Turn.number(number.whole(), (size, up) -> canNudge(which, up) ? nudgeButton(which, size, up) : Turn.NOTHING));
            }
        }
        return turns;
    }

    /** The tab of one kind; null in a game that has none for it. */
    public static @Nullable Tab tab(TransferKind kind, boolean chemicals) {
        return Laid.of(chemicals).tabs.get(kind);
    }

    /** What a kind's picture is drawn in: its colour, a lighter one on the open tab, which is lit. */
    public static int tabInk(TransferKind kind, boolean open) {
        return open ? WindowColours.towards(WindowColours.kindInk(kind), WindowColours.TEXT, 0.35F) : WindowColours.kindInk(kind);
    }

    /** The numbers on an action's card, from the top down. */
    public static int[] fieldsOf(PadAction action) {
        return switch (action) {
            case IN -> IN_FIELDS;
            case OUT -> OUT_FIELDS;
            case PUSH -> PUSH_FIELDS;
        };
    }

    /** The card a number stands on. */
    public static PadAction cardOf(int field) {
        return field == FIELD_KEEP_IN || field == FIELD_PRIORITY ? PadAction.IN : PadAction.OUT;
    }

    /** The id a click on an action's redstone button presses: its mode one on, or, for a right click, one back. */
    public static int redstonePress(PadAction action, boolean back) {
        return BUTTON_REDSTONE_BASE + action.ordinal() * 2 + (back ? 1 : 0);
    }

    /** The id a click on Out's or Push's spread button presses: the next spread, or, for a right click, the one before. */
    public static int spreadPress(PadAction action, boolean back) {
        return BUTTON_SPREAD_BASE + (action == PadAction.PUSH ? 2 : 0) + (back ? 1 : 0);
    }

    /** Where a button's word goes: inside its edge, on its middle line. */
    public static MachineLayout.Box buttonText(MachineLayout.Box button) {
        return new MachineLayout.Box(button.name() + " text", button.x() + 2, button.y() + (button.height() - 8) / 2 + 1, button.width() - 4, 8);
    }

    /** Everything the window draws as it stands that is not a slot, so the layout test can see all of it. */
    public List<MachineLayout.Box> chrome() {
        return chrome(activeKind(), Chemicals.present(), this::roleOn);
    }

    /** The same of a kind's tab with those of its cards on. */
    public static List<MachineLayout.Box> chrome(TransferKind kind, boolean chemicals, Predicate<PadAction> on) {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(MachineLayout.WIDE_HEADER_PICTURE, LABEL_BOX, NETWORK_BUTTON, EXPORT_TAB,
                IMPORT_TAB, PAUSE_TAB, RESET_TAB, GUIDE_TAB, STATISTICS_TAB, CHANNEL_NAME, FILTER_WORDS, FILTER_LIST));
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            boxes.add(channelCell(channel));
        }
        Laid.of(chemicals).tabs.values().forEach(tab -> boxes.add(tab.box));
        PadCards.of(kind).addTo(boxes, on);
        return boxes;
    }

    /** The button id that moves one of the numbers by one of the three steps, either way. */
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
    private final OnceATick tellsAfar = new OnceATick();
    /** Server side: what {@link #DATA_MOVED_BASE} tells, by action. */
    private final float[] moved = {Float.NaN, Float.NaN, Float.NaN};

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
                    PadChannel set = face.linkIfSet(index, kind);
                    if (set != null && set.participates()) {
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
        readMoved();
        super.broadcastChanges();
        handOn();
        if (afar != null && viewer instanceof ServerPlayer player && toldSyncs != padBlock.syncs() && tellsAfar.now(player)) {
            toldSyncs = padBlock.syncs();
            PacketDistributor.sendToPlayer(player, new AfarPadPayload(containerId, padBlock.tagOf(facing, player.registryAccess())));
        }
    }

    /**
     * What each card's head says it moves. Asking keeps the network counting, as its Statistics window does, so it is
     * counted only while a window that shows it is open; on the redstone tab the level that is given off and the one that is read.
     */
    private void readMoved() {
        PadFace face = face();
        LinkNetworkManager manager = face == null ? null : manager(face).orElse(null);
        NetworkLedger ledger = manager == null ? null : manager.watch(face.networkId());
        for (PadAction action : PadAction.values()) {
            moved[action.ordinal()] = ledger == null ? Float.NaN : tab != TransferKind.REDSTONE ? ledger.perTick(face.link(channel, tab), action)
                    : !action.worksWith(tab) || !roleOn(action) ? Float.NaN : action == PadAction.IN ? face.signalOut() : face.readSignal(channel);
        }
    }

    /** What an action of the open link moves a tick, or on the redstone tab its level; {@code NaN} while it is not known. */
    public float moved(PadAction action) {
        int low = DATA_MOVED_BASE + action.ordinal() * 2;
        return Float.intBitsToFloat(data.get(low) & 0xFFFF | data.get(low + 1) << Short.SIZE);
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
                || !(face.level() instanceof ServerLevel level)
                || viewer instanceof ServerPlayer namer && !Costly.allows(namer)) {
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
        // Asked before its Filters are read, and again of what that made of them.
        Optional<PadSnapshot> snapshot = PadSnapshot.parse(text).map(sent -> sent.fitsOnACard() ? sent.asSentByAClient(viewer.registryAccess()) : sent);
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
     * The kinds a pad of the network has a card on for on a channel, one bit per kind by ordinal; this pad's own while it is
     * on no network. Zero is nothing.
     */
    public int channelKinds(int channel) {
        int packed = data.get(DATA_KINDS_BASE + channel / CHANNELS_PER_KIND_SLOT);
        return (packed >> ((channel % CHANNELS_PER_KIND_SLOT) * BITS_PER_CHANNEL)) & ChannelSettings.ALL_KINDS;
    }

    public boolean channelCarries(int channel, TransferKind kind) {
        return (channelKinds(channel) & ChannelSettings.bit(kind)) != 0;
    }

    /** Whether this pad has a card of a way on for a kind on a channel, or for any kind where that is null. */
    public boolean worksOn(int channel, @Nullable TransferKind kind, PadAction action) {
        PadFace face = face();
        if (face == null) {
            return false;
        }
        for (TransferKind of : TransferKind.listed()) {
            if ((kind == null || kind == of) && PadWindowText.isOn(face.linkIfSet(channel, of), action)) {
                return true;
            }
        }
        return false;
    }

    /** Whether this pad does anything on a channel: its cell is filled then. */
    public boolean worksOn(int channel) {
        PadFace face = face();
        return face != null && face.cardsOn(channel) != 0;
    }

    /** Whether it does anything with a kind on the open channel: the kind's tab has its marks then. */
    public boolean worksWith(TransferKind kind) {
        PadFace face = face();
        return face != null && (face.cardsOn(activeChannel()) & ChannelSettings.bit(kind)) != 0;
    }

    /** Whether the pad's block has a redstone signal right now. */
    public boolean hasSignal() {
        return data.get(DATA_SIGNAL) != 0;
    }

    /** Why a card that is on moves nothing: a word in its head, the whole of it and what to do about it in the head's tooltip. */
    public enum Held {
        NO_NETWORK("unlinked"),
        TOO_FAR("out_of_reach.tip"),
        PAUSED("rate.paused"),
        /** It wants a redstone signal at the pad's block, and there is none. */
        NO_SIGNAL("rate.waits"),
        /** It wants none, and there is one. */
        A_SIGNAL("rate.waits.off");

        private final String whole;

        Held(String whole) {
            this.whole = "gui.actualgenerators.link." + whole;
        }

        public Component whole() {
            return Component.translatable(whole);
        }

        /** Both ways a signal holds a card are one word, and one thing to do about it. */
        String key() {
            return (this == A_SIGNAL ? NO_SIGNAL : this).name().toLowerCase(Locale.ROOT);
        }

        public Component whatToDo() {
            return Component.translatable("gui.actualgenerators.link.held." + key() + ".hint");
        }
    }

    /** What keeps an action that is on from moving anything right now, the first a player has to see to; null while it runs or is off. */
    public @Nullable Held held(PadAction action) {
        PadFace face = face();
        if (face == null || !roleOn(action)) {
            return null;
        }
        if (!face.isLinked()) {
            return Held.NO_NETWORK;
        }
        if (!face.inReach()) {
            return Held.TOO_FAR;
        }
        if (face.paused()) {
            return Held.PAUSED;
        }
        return !isHeldByRedstone(action) ? null : redstoneMode(action) == RedstoneMode.WITHOUT_SIGNAL ? Held.A_SIGNAL : Held.NO_SIGNAL;
    }

    /** Whether the signal at the pad's block, or that there is none, holds an action that is on: its redstone key is red then. */
    public boolean isHeldByRedstone(PadAction action) {
        return roleOn(action) && !redstoneMode(action).canRun(hasSignal());
    }

    /**
     * What there is to say of a card that is on, under what it does: why it stands still and what to do about it, on the
     * redstone tab what the level is, and for Out what its Amount and Delay come to, since the head says what really went.
     */
    public List<Component> headFacts(PadAction action) {
        PadChannel link = link();
        if (link == null || !roleOn(action)) {
            return List.of();
        }
        TransferKind kind = activeKind();
        Held held = held(action);
        List<Component> facts = new ArrayList<>(held == null ? List.of() : List.of(held.whole(), held.whatToDo()));
        if (kind == TransferKind.REDSTONE) {
            facts.add(Component.translatable("gui.actualgenerators.link.rate." + (action == PadAction.IN ? "gives" : link.signalSource().name().toLowerCase(Locale.ROOT))));
        } else if (action == PadAction.OUT) {
            facts.add(Component.translatable("gui.actualgenerators.link.rate.set", PadWindowText.mostSent(kind, link.amount(), link.delayTicks())));
        }
        return facts;
    }

    /** How Out or Push of the open link spreads what it sends. */
    public Distribution spread(PadAction action) {
        PadChannel link = link();
        return link == null ? Distribution.NEAREST_FIRST : link.distribution(action);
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
            case FIELD_KEEP_IN, FIELD_KEEP_OUT -> link.keep(cardOf(field));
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
     * only the one number, Out's Keep, which is what the stock source calls full.
     */
    public static boolean fieldApplies(int field, TransferKind kind) {
        return switch (kind) {
            case REDSTONE -> field == FIELD_KEEP_OUT;
            case ENERGY -> field != FIELD_KEEP_IN && field != FIELD_KEEP_OUT;
            default -> true;
        };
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
            case FIELD_KEEP_IN, FIELD_KEEP_OUT -> up ? link.keep(cardOf(field)) < PadChannel.MAX_KEEP : link.keep(cardOf(field)) > 0;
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

    /** Whether a channel's number and its cell are bright: it carries something, or it is the open one. */
    public boolean isCellLit(int channel) {
        return channel == activeChannel() || channelKinds(channel) != 0;
    }

    /** A channel's number in its cell, quieter while the channel carries nothing. */
    public PadWindowText.Line cellLine(int channel) {
        return cellLine(channel, isCellLit(channel));
    }

    public static PadWindowText.Line cellLine(int channel, boolean used) {
        return CELL_NUMBERS[channel][used ? 1 : 0];
    }

    /** What the chosen channel is called, or that it can have a name. */
    public PadWindowText.Line nameLine() {
        return PadWindowText.channelName(NAME_TEXT, channelName(activeChannel()));
    }

    /** A kind's picture and word on its tab. */
    public static PadWindowText.Line tabLine(Tab tab, TransferKind kind, boolean open) {
        return PadWindowText.tabWord(tab.text, kind, open);
    }

    public static int wayColour(PadAction action) {
        return switch (action) {
            case IN -> WindowColours.WAY_IN;
            case OUT -> WindowColours.WAY_OUT;
            case PUSH -> WindowColours.WAY_PUSH;
        };
    }

    /** Into the block, out of it, or on at once. */
    private static Icons.Icon arrow(PadAction action) {
        return switch (action) {
            case IN -> Icons.DOWN;
            case OUT -> Icons.UP;
            case PUSH -> Icons.ONWARD;
        };
    }

    /** In, Out or Push in the head of its card, after its arrow. */
    public static PadWindowText.Line roleLine(PadCards.Card card, PadAction action, boolean on) {
        return PadWindowText.roleWord(card.word(), action, on);
    }

    /** What a card's head says before its switch: what it moves, or in a word why it does not; null while it is off or nobody knows yet. */
    public PadWindowText.@Nullable Line noteLine(PadCards.Card card, PadAction action) {
        if (!roleOn(action)) {
            return null;
        }
        Held held = held(action);
        float moved = moved(action);
        return held != null ? PadWindowText.held(card.note(), held) : Float.isNaN(moved) ? null : PadWindowText.moved(card.note(), activeKind(), moved);
    }

    /** What a card does, said on it while it is off. */
    public static List<PadWindowText.Line> sentence(PadCards.Card card, PadAction action, TransferKind kind) {
        return PadWindowText.sentence(card::line, action, kind);
    }

    /** What In does on the redstone tab, under its one setting; nothing on another tab. */
    public static List<PadWindowText.Line> aside(TransferKind kind) {
        PadCards cards = PadCards.of(kind);
        return cards.asideLine(0) == null ? List.of() : PadWindowText.sentence(cards::asideLine, PadAction.IN, kind);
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

    public static PadWindowText.Line sourceLine(PadCards.Choice key, SignalSource source, boolean picked) {
        return PadWindowText.sourceWord(key.text(), source, picked);
    }

    public PadWindowText.Line captionLine(PadCards.Stepper number, int field) {
        return PadWindowText.caption(number.captionText(), field, activeKind());
    }

    public PadWindowText.Line valueLine(PadCards.Stepper number, int field) {
        return PadWindowText.value(number.valueText(), field, activeKind(), fieldValueOf(field), fieldIsAuto(field));
    }

    /** What the server answered to the last press, for three seconds after it; {@link WindowAnswer#NONE} else. */
    public WindowAnswer answer() {
        return WindowAnswer.byOrdinal(data.get(DATA_ANSWER));
    }

    @Override
    public WindowAnswer.Shown answers() {
        return answers;
    }

    /** What the network's key says while a second right click takes the pad off. */
    public static PadWindowText.Line leaveLine() {
        return PadWindowText.leaving(NETWORK_WHOLE);
    }

    /** What the server answered, on the network's key; that one is plain meanwhile. */
    public PadWindowText.Line answerLine() {
        return answer().line(NETWORK_WHOLE);
    }

    /** The number a text typed for a field works out to; nothing for one that is none. */
    public static OptionalLong typed(int field, TransferKind kind, String text) {
        return AmountExpression.parse(text, field == FIELD_PRIORITY || field == FIELD_DELAY ? null : kind);
    }

    /** What a field's box takes, said while a text in it does not fit. */
    public static WhatFits whatFits(int field) {
        return switch (field) {
            case FIELD_PRIORITY -> WhatFits.PRIORITY;
            case FIELD_DELAY -> WhatFits.TICKS;
            default -> WhatFits.NUMBER;
        };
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

    /** The words of the Filter's glass: how many entries there are and that a click opens it, or why there are none to see. */
    public List<PadWindowText.Line> filterLines() {
        return filterLines(activeKind(), !openFilter().isEmpty(), filterShown().all());
    }

    /** The same of a kind's tab with a Filter of that many entries in its slot, or with none. */
    public static List<PadWindowText.Line> filterLines(TransferKind kind, boolean there, int entries) {
        List<PadWindowText.Line> lines = new ArrayList<>();
        // Energy takes no Filter: there is no slot either.
        if (kind != TransferKind.ENERGY) {
            lines.add(PadWindowText.filterWord(FILTER_CAPTION));
            lines.add(PadWindowText.filterClick(FILTER_CLICK, there));
        }
        if (entries > 0) {
            lines.add(PadWindowText.filterCount(FILTER_COUNT, entries));
        } else {
            lines.addAll(PadWindowText.filterSays(FILTER_SAYS[0], FILTER_SAYS[1], kind, there));
        }
        return lines;
    }

    /** Every line the window draws on the open tab as it stands, the banner in when there is one. */
    public List<PadWindowText.Line> textLines(ToIntFunction<Component> width) {
        List<PadWindowText.Line> lines = new ArrayList<>(answer() == WindowAnswer.NONE ? networkWords(width).lines() : List.of(answerLine()));
        lines.add(labelLine(true));
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            lines.add(cellLine(channel));
        }
        lines.add(nameLine());
        for (Written written : openTab(NOTHING_TYPED)) {
            lines.add(written.line);
        }
        return lines;
    }

    /** A small picture before a line, in its two inks. */
    public record Mark(Icons.Icon icon, int ink, int second) {
    }

    /** A line and the ink it is written in: its tone's own, but on a head or a key that is lit in a colour; and the picture before it. */
    public record Written(PadWindowText.Line line, int ink, @Nullable Mark mark) {
        private static Written of(PadWindowText.Line line) {
            return new Written(line, line.tone().colour, null);
        }
    }

    /** No number is being typed: see {@link #openTab}. */
    public static final int NOTHING_TYPED = -1;

    private final Seen seen = new Seen();
    private List<Written> written = List.of();

    /**
     * The words of the tabs, of the open one's cards and of its Filter, without those of the number that is being typed. They
     * are worked out anew only when something they say is another than the last time, since the window asks every frame.
     */
    public List<Written> openTab(int typed) {
        seen.look(System.identityHashCode(Language.getInstance()));
        seen.look(typed);
        seen.look(activeKind().ordinal());
        for (PadAction action : PadAction.values()) {
            Held held = held(action);
            seen.look(roleOn(action) ? 1 : 0);
            seen.look(held == null ? -1 : held.ordinal());
            seen.look(Float.floatToIntBits(moved(action)));
            seen.look(redstoneMode(action).ordinal());
            seen.look(isHeldByRedstone(action) ? 1 : 0);
            seen.look(spread(action).ordinal());
        }
        for (int field = 0; field < FIELD_COUNT; field++) {
            seen.look(fieldValueOf(field));
            seen.look(fieldIsAuto(field) ? 1 : 0);
        }
        seen.look(source().ordinal());
        seen.look(openFilter().isEmpty() ? -1 : filterShown().all());
        if (seen.somethingNew()) {
            written = List.copyOf(writeOpenTab(typed));
        }
        return written;
    }

    /** Numbers in a fixed order, and whether one of them is another than the last time they were looked through. */
    private static final class Seen {
        private final long[] last = new long[3 + PadAction.values().length * 6 + FIELD_COUNT * 2 + 2];
        private int at;
        private boolean something = true;

        void look(long now) {
            something |= last[at] != now;
            last[at++] = now;
        }

        boolean somethingNew() {
            boolean was = something;
            at = 0;
            something = false;
            return was;
        }
    }

    private List<Written> writeOpenTab(int typed) {
        TransferKind kind = activeKind();
        List<Written> words = new ArrayList<>();
        Laid.of(Chemicals.present()).tabs.forEach((each, tab) -> {
            PadWindowText.Line line = tabLine(tab, each, each == kind);
            words.add(new Written(line, each == kind ? WindowColours.inkFor(WindowColours.ACCENT) : line.tone().colour,
                    new Mark(Icons.smallKind(each), tabInk(each, each == kind), WindowColours.LEVER)));
        });
        PadCards cards = PadCards.of(kind);
        for (PadAction action : PadAction.values()) {
            PadCards.Card card = cards.card(action);
            if (card == null) {
                continue;
            }
            boolean on = roleOn(action);
            int ink = WindowColours.headInk(wayColour(action), on);
            words.add(new Written(roleLine(card, action, on), ink, new Mark(arrow(action), ink, ink)));
            if (on) {
                writeCard(cards, card, action, typed, words);
            } else {
                sentence(card, action, kind).forEach(line -> words.add(Written.of(line)));
            }
        }
        filterLines().forEach(line -> words.add(Written.of(line)));
        return words;
    }

    /** What stands on a card that is on: in its head what it moves or why it does not, and under that its settings. */
    private void writeCard(PadCards cards, PadCards.Card card, PadAction action, int typed, List<Written> words) {
        PadWindowText.Line note = noteLine(card, action);
        if (note != null) {
            words.add(Written.of(note));
        }
        if (action == PadAction.OUT) {
            for (SignalSource source : SignalSource.values()) {
                PadCards.Choice key = cards.source(source);
                if (key != null) {
                    words.add(Written.of(sourceLine(key, source, source == source())));
                }
            }
        }
        for (int field : fieldsOf(action)) {
            PadCards.Stepper number = cards.number(field);
            if (number != null && field != typed) {
                words.add(Written.of(captionLine(number, field)));
                words.add(Written.of(valueLine(number, field)));
            }
        }
        PadCards.Choice spread = cards.spread(action);
        if (spread != null) {
            writeName(spread, false, words);
            PadWindowText.Line line = PadWindowText.spreadWord(spread.text(), spread(action));
            int ink = WindowColours.pictureInk(WindowColours.KEY);
            words.add(new Written(line, line.tone().colour, new Mark(Icons.FORK, ink, ink)));
        }
        PadCards.Choice redstone = cards.redstone(action);
        if (redstone != null) {
            boolean holds = isHeldByRedstone(action);
            PadWindowText.Line line = PadWindowText.redstoneWord(redstone.text(), redstoneMode(action), holds);
            writeName(redstone, true, words);
            words.add(new Written(line, holds ? WindowColours.inkFor(WindowColours.MODE_WITH_SIGNAL) : line.tone().colour,
                    new Mark(Icons.LEVER, holds ? WindowColours.REDSTONE_RED : WindowColours.INK_UNLIT, WindowColours.LEVER)));
        }
        if (action == PadAction.IN) {
            aside(activeKind()).forEach(line -> words.add(Written.of(line)));
        }
    }

    private static void writeName(PadCards.Choice key, boolean redstone, List<Written> words) {
        if (key.captionText() != null) {
            words.add(Written.of(PadWindowText.keyName(key.captionText(), redstone)));
        }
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
            face.blank().forEach(InventoryNews.ofThePress(player)::giveBack);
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
                new LinkedPlace(padBlock.getBlockPos(), facing).leave(level, player);
            }
            return true;
        }
        if (!clickLink(face, id)) {
            return false;
        }
        afterChange();
        return true;
    }

    /** A click on the open link; false for an id that is none of its buttons, or refused. */
    private boolean clickLink(PadFace face, int id) {
        PadChannel link = face.link(channel, tab);
        TransferKind kind = tab;
        if (id >= BUTTON_REDSTONE_BASE && id < BUTTON_SOURCE_BASE) {
            PadAction action = PadAction.byOrdinal((id - BUTTON_REDSTONE_BASE) / 2);
            if (!action.worksWith(kind)) {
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
        if (id >= BUTTON_SPREAD_BASE && id < BUTTON_TAB_BASE) {
            if (kind == TransferKind.REDSTONE) {
                return false;
            }
            // The pad's own, like the rest of the link: set before the pad is on any network too.
            PadAction action = id < spreadPress(PadAction.PUSH, false) ? PadAction.OUT : PadAction.PUSH;
            Distribution now = link.distribution(action);
            link.setDistribution(action, id == spreadPress(action, true) ? now.previous() : now.next());
            return true;
        }
        switch (id) {
            case BUTTON_INSERT -> link.toggleInsert();
            case BUTTON_EXTRACT -> link.toggleExtract();
            case BUTTON_PUSH -> {
                if (!PadAction.PUSH.worksWith(kind)) {
                    return false;
                }
                link.togglePush();
            }
            default -> {
                return false;
            }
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
            case FIELD_KEEP_IN, FIELD_KEEP_OUT -> link.setKeep(cardOf(field), value);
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
            case FIELD_KEEP_IN, FIELD_KEEP_OUT -> link.nudgeKeep(cardOf(field), step * unit);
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
        return face.cardsOn(channel);
    }

    /** A double click gathers what is in sight: the Filters of the other channels lie under the one that is shown. */
    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.isActive() && super.canTakeItemForPickAll(stack, slot);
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
            // Shift and a double click ask this of every slot that holds the same, those nobody sees included.
            if (!slot.isActive() || !moveItemStackTo(stack, PAD_SLOTS, slots.size(), true)) {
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
        return face != null && isTheOneOpened(face) && !padBlock.isRemoved() && player.level() == padBlock.getLevel() && (afar == null ? stillValid(access, player, ModBlocks.LOGIC_PAD.get()) : stillValidFromAfar(face, player))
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
            return MachineMenu.inASlot(number(index));
        }

        private int number(int index) {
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
                    if (index >= DATA_MOVED_BASE && index < DATA_SIZE) {
                        int bits = Float.floatToIntBits(moved[(index - DATA_MOVED_BASE) / 2]);
                        yield (index - DATA_MOVED_BASE) % 2 == 0 ? (short) bits : bits >> Short.SIZE;
                    }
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
