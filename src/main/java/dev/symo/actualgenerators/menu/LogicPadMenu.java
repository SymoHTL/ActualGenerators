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
import dev.symo.actualgenerators.logistics.NetworkOverview;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadLook;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.LiveChunks;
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
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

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
    public static final int DATA_SIZE = DATA_ANSWER + 1;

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

    public static final int WIDTH = MachineLayout.WIDTH;
    public static final int HEIGHT = 240;

    // ------------------------------------------------------------------ where things are

    /** The label box, where a title would be: type a label, or pick one the network knows. */
    public static final MachineLayout.Box LABEL_BOX = new MachineLayout.Box("label", 8, 4, 106, 12);
    /** The label's text, a pixel short of the box's arrow. */
    public static final MachineLayout.Box LABEL_TEXT = new MachineLayout.Box("label text", 11, 6, 94, 8);
    /** A row of the label box's list, over the palette while it is open; not part of {@link #chrome}, it is a popover. */
    public static MachineLayout.Box labelRow(int index) {
        return new MachineLayout.Box("label row " + index, 8, 18 + index * 11, 106, 11);
    }

    public static MachineLayout.Box labelRowText(int index) {
        MachineLayout.Box row = labelRow(index);
        return new MachineLayout.Box(row.name() + " text", row.x() + 3, row.y() + 2, 100, 8);
    }

    /** When a picked label is one the network knows: a caption naming it, then the two answers, take its settings or push this pad's onto it. */
    public static final MachineLayout.Box LABEL_CAPTION = new MachineLayout.Box("label caption", 8, 19, 106, 8);
    public static final MachineLayout.Box LABEL_PULL_BUTTON = new MachineLayout.Box("label pull", 8, 29, 106, 12);
    public static final MachineLayout.Box LABEL_PUSH_BUTTON = new MachineLayout.Box("label push", 8, 43, 106, 12);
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
    private static final int UPGRADE_SLOT_Y = 5;
    /** The top right corner: the tier is the one thing a pad is fitted with since reach went to the injector. */
    private static final int TIER_SLOT_X = 153;

    /** The palette: one row of sixteen narrow cells. */
    private static final int PALETTE_X = 8;
    private static final int PALETTE_Y = 24;
    private static final int CELL_WIDTH = 10;
    private static final int CELL_HEIGHT = 14;

    /** The band under the palette: the chosen channel's colour, its name and a pencil. */
    public static final MachineLayout.Box CHANNEL_BAND = new MachineLayout.Box("channel band", 8, 40, 160, 11);
    public static final MachineLayout.Box BAND_TEXT = new MachineLayout.Box("channel band text", 16, 42, 141, 8);

    /**
     * One tab per kind, side by side, joined to the panel below when open: four with room to
     * spare, and in a game with another mod's chemicals five, each eight pixels narrower.
     */
    private static final int TAB_X = 8;
    private static final int TAB_Y = 53;
    private static final int TAB_WIDTH = 38;
    private static final int TAB_WIDTH_OF_FIVE = 30;
    private static final int TAB_GAP = 2;
    private static final int TAB_HEIGHT = 13;
    /** A tab's carry box, then its picture, then its triangles: from the tab's left edge, of four and of five. */
    private static final int CARRY_WIDTH = 9;
    public static final int GLYPH_WIDTH = 7;
    public static final int ARROW_WIDTH = 5;

    /** The panel the open tab joins: drawn behind the link's boxes, never listed, since it holds them all. */
    public static final MachineLayout.Box LINK_PANEL = new MachineLayout.Box("link panel", 8, 65, 160, 76);

    /** The roles, then the Filter slot. */
    private static final int ROLE_Y = 68;
    private static final int ROW_HEIGHT = 12;
    public static final MachineLayout.Box INSERT_BUTTON = new MachineLayout.Box("in button", 12, ROLE_Y, 28, ROW_HEIGHT);
    public static final MachineLayout.Box EXTRACT_BUTTON = new MachineLayout.Box("out button", 42, ROLE_Y, 32, ROW_HEIGHT);
    public static final MachineLayout.Box PUSH_BUTTON = new MachineLayout.Box("push button", 76, ROLE_Y, 38, ROW_HEIGHT);
    private static final int FILTER_SLOT_X = 148;
    private static final int FILTER_SLOT_Y = ROLE_Y;

    /** Under each role the redstone mode it listens to, and beside them the spread: buttons that cycle. */
    private static final int STRIP_Y = 83;
    public static final MachineLayout.Box SPREAD_BUTTON = new MachineLayout.Box("spread button", 118, STRIP_Y, 28, ROW_HEIGHT);
    public static final MachineLayout.Box SPREAD_TEXT = new MachineLayout.Box("spread text", 130, STRIP_Y + 3, 14, 8);

    /** The four numbers: two columns of caption, minus, value and plus, two rows. */
    private static final int FIELD_Y = 98;
    private static final int FIELD_ROW = 14;
    private static final int[] FIELD_X = {12, 88};
    private static final int[] CAPTION_WIDTH = {24, 27};
    private static final int STEPPER_WIDTH = 9;
    private static final int VALUE_WIDTH = 33;

    /** What the numbers make, in words. */
    public static final MachineLayout.Box RATE_LINE = new MachineLayout.Box("rate line", 12, 127, 152, 9);

    /** The network line: a button that reads as text, in the row the Inventory caption had. */
    public static final MachineLayout.Box NETWORK_BUTTON = new MachineLayout.Box("network button", 8, 142, 160, 12);
    public static final MachineLayout.Box NETWORK_TEXT = new MachineLayout.Box("network text", 11, 144, 154, 8);

    private static final int PLAYER_INVENTORY_X = 8;
    private static final int PLAYER_INVENTORY_Y = HEIGHT - 82;
    private static final int HOTBAR_Y = HEIGHT - 24;

    /**
     * Slot indices: a Filter slot per channel and filterable kind, all in one place and one shown,
     * in the pad's own slot order so a menu index is the handler index; then the tier.
     */
    private static final int SLOT_TIER = PadFace.FILTER_SLOTS;
    private static final int PAD_SLOTS = SLOT_TIER + 1;

    /** Where one channel's cell on the palette is. */
    public static MachineLayout.Box channelCell(int channel) {
        return new MachineLayout.Box("channel " + channel, PALETTE_X + channel * CELL_WIDTH, PALETTE_Y,
                CELL_WIDTH, CELL_HEIGHT);
    }

    /** Import is a payload with the clipboard in it, and no button of the menu; it goes by this where it asks first. */
    public static final int PRESS_IMPORT = -11;

    /** Reset; leaving the network; and an import over a pad that has something set, which overwrites all of it. */
    @Override
    public boolean asksTwice(int button) {
        return switch (button) {
            case BUTTON_RESET -> true;
            case BUTTON_NETWORK_LEAVE -> isLinked();
            case PRESS_IMPORT -> face() instanceof PadFace face && face.hasAnythingSet();
            default -> false;
        };
    }

    @Override
    public List<Component> askedAgain(int button) {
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
        List<TransferKind> tabs = new ArrayList<>(List.of(TransferKind.listed()));
        if (!chemicals) {
            tabs.remove(TransferKind.CHEMICAL);
        }
        return tabs;
    }

    /** The tab that opens one kind: a carry box, the kind's picture, this pad's part in it. */
    public static MachineLayout.Box tabButton(TransferKind kind) {
        return tabButton(kind, Chemicals.present());
    }

    public static MachineLayout.Box tabButton(TransferKind kind, boolean chemicals) {
        int width = chemicals ? TAB_WIDTH_OF_FIVE : TAB_WIDTH;
        return new MachineLayout.Box("tab " + kind.name().toLowerCase(Locale.ROOT),
                TAB_X + tabs(chemicals).indexOf(kind) * (width + TAB_GAP), TAB_Y, width, TAB_HEIGHT);
    }

    /** Where a tab's picture begins, from the tab's left edge. */
    public static int tabGlyph() {
        return tabGlyph(Chemicals.present());
    }

    public static int tabGlyph(boolean chemicals) {
        return chemicals ? 13 : 15;
    }

    /** Where a tab's triangles begin, from the tab's left edge. */
    public static int tabArrow() {
        return tabArrow(Chemicals.present());
    }

    public static int tabArrow(boolean chemicals) {
        return chemicals ? 22 : 28;
    }

    /** The box on a tab that says, and sets, whether the channel carries its kind. Inside its tab, so not in {@link #chrome}. */
    public static MachineLayout.Box carryBox(TransferKind kind) {
        return carryBox(kind, Chemicals.present());
    }

    /** Where a click ticks it: the tab's whole left end, four times what is drawn of it. */
    public static MachineLayout.Box carryHit(TransferKind kind, boolean chemicals) {
        MachineLayout.Box tab = tabButton(kind, chemicals);
        return new MachineLayout.Box("carry hit " + kind.name().toLowerCase(Locale.ROOT), tab.x(), tab.y(), TAB_HEIGHT, TAB_HEIGHT);
    }

    public static MachineLayout.Box carryHit(TransferKind kind) {
        return carryHit(kind, Chemicals.present());
    }

    /** The kind's picture on its tab; the dark plate behind it is two pixels wider all round. */
    public static MachineLayout.Box tabPicture(TransferKind kind, boolean chemicals) {
        MachineLayout.Box tab = tabButton(kind, chemicals);
        return new MachineLayout.Box("picture " + kind.name().toLowerCase(Locale.ROOT), tab.x() + tabGlyph(chemicals), tab.y() + 3, 7, 7);
    }

    public static MachineLayout.Box carryBox(TransferKind kind, boolean chemicals) {
        MachineLayout.Box tab = tabButton(kind, chemicals);
        return new MachineLayout.Box("carry " + kind.name().toLowerCase(Locale.ROOT), tab.x() + 2, tab.y() + 2, CARRY_WIDTH, 9);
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
        MachineLayout.Box role = roleButton(action);
        return new MachineLayout.Box("redstone " + action.name().toLowerCase(Locale.ROOT),
                role.x(), STRIP_Y, role.width(), ROW_HEIGHT);
    }

    /** The id a click on an action's redstone button presses: its mode one on, or, for a right click, one back. */
    public static int redstonePress(PadAction action, boolean back) {
        return BUTTON_REDSTONE_BASE + action.ordinal() * 2 + (back ? 1 : 0);
    }

    /** The id a click on the spread button presses: the next spread, or, for a right click, the one before. */
    public static int spreadPress(boolean back) {
        return back ? BUTTON_SPREAD_BACK : BUTTON_SPREAD;
    }

    /** Where a button's word goes: inside its edge, a row lower than its top. */
    public static MachineLayout.Box buttonText(MachineLayout.Box button) {
        return new MachineLayout.Box(button.name() + " text", button.x() + 2, button.y() + 3, button.width() - 4, 8);
    }

    /** On the redstone tab, in Push's place: what a sender reads, one segment a source. */
    public static MachineLayout.Box sourceSegment(SignalSource source) {
        return new MachineLayout.Box("source " + source.shortLabel(), 76 + source.ordinal() * 16, ROLE_Y, 16, ROW_HEIGHT);
    }

    public static MachineLayout.Box segmentText(MachineLayout.Box segment) {
        return new MachineLayout.Box(segment.name() + " text", segment.x() + 1, segment.y() + 3, segment.width() - 2, 8);
    }

    /** A field's caption, muted text that names the number. A click on it types the number too. */
    public static MachineLayout.Box fieldCaption(int field) {
        int column = field % 2;
        return new MachineLayout.Box("field " + field + " caption", FIELD_X[column], fieldY(field) + 3, CAPTION_WIDTH[column], 8);
    }

    public static MachineLayout.Box fieldMinus(int field) {
        int column = field % 2;
        return new MachineLayout.Box("field " + field + " minus", FIELD_X[column] + CAPTION_WIDTH[column], fieldY(field),
                STEPPER_WIDTH, ROW_HEIGHT);
    }

    /** A field's value in a sunk box between its steppers. A click opens it for typing. */
    public static MachineLayout.Box fieldValue(int field) {
        MachineLayout.Box minus = fieldMinus(field);
        return new MachineLayout.Box("field " + field + " value", minus.x() + STEPPER_WIDTH, minus.y(), VALUE_WIDTH, ROW_HEIGHT);
    }

    /** The value's text, right-aligned inside the box's edge. */
    public static MachineLayout.Box fieldValueText(int field) {
        MachineLayout.Box value = fieldValue(field);
        return new MachineLayout.Box(value.name() + " text", value.x() + 2, value.y() + 3, value.width() - 3, 8);
    }

    public static MachineLayout.Box fieldPlus(int field) {
        MachineLayout.Box value = fieldValue(field);
        return new MachineLayout.Box("field " + field + " plus", value.x() + VALUE_WIDTH, value.y(), STEPPER_WIDTH, ROW_HEIGHT);
    }

    /** Where a click on the minus counts: three pixels over the caption's end, which ends short of them. */
    public static MachineLayout.Box minusHit(int field) {
        MachineLayout.Box minus = fieldMinus(field);
        return new MachineLayout.Box(minus.name() + " hit", minus.x() - 3, minus.y(), 12, 12);
    }

    /** Where a click on the plus counts: a pixel past it and two over the value's edge. */
    public static MachineLayout.Box plusHit(int field) {
        MachineLayout.Box plus = fieldPlus(field);
        return new MachineLayout.Box(plus.name() + " hit", plus.x() - 2, plus.y(), 12, 12);
    }

    private static int fieldY(int field) {
        return FIELD_Y + (field / 2) * FIELD_ROW;
    }

    /** Everything the window draws on a kind's tab that is not a slot, so the layout test can see all of it. */
    public static List<MachineLayout.Box> chrome(TransferKind kind) {
        return chrome(kind, Chemicals.present());
    }

    public static List<MachineLayout.Box> chrome(TransferKind kind, boolean chemicals) {
        List<MachineLayout.Box> boxes = new ArrayList<>();
        boxes.add(LABEL_BOX);
        boxes.add(EXPORT_TAB);
        boxes.add(IMPORT_TAB);
        boxes.add(PAUSE_TAB);
        boxes.add(RESET_TAB);
        boxes.add(GUIDE_TAB);
        boxes.add(STATISTICS_TAB);
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            boxes.add(channelCell(channel));
        }
        boxes.add(CHANNEL_BAND);
        for (TransferKind tab : tabs(chemicals)) {
            boxes.add(tabButton(tab, chemicals));
        }
        boxes.add(INSERT_BUTTON);
        boxes.add(EXTRACT_BUTTON);
        if (kind == TransferKind.REDSTONE) {
            for (SignalSource source : SignalSource.values()) {
                boxes.add(sourceSegment(source));
            }
        } else {
            boxes.add(PUSH_BUTTON);
        }
        for (PadAction action : PadAction.values()) {
            if (hasAction(kind, action)) {
                boxes.add(redstoneButton(action));
            }
        }
        if (kind != TransferKind.REDSTONE) {
            boxes.add(SPREAD_BUTTON);
        }
        for (int field = 0; field < FIELD_COUNT; field++) {
            boxes.add(fieldCaption(field));
            boxes.add(fieldMinus(field));
            boxes.add(fieldValue(field));
            boxes.add(fieldPlus(field));
        }
        boxes.add(RATE_LINE);
        boxes.add(NETWORK_BUTTON);
        return boxes;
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
    public record Afar(LinkedPlace place, boolean returnToBlock, UUID network) {
        private static final StreamCodec<ByteBuf, Afar> STREAM_CODEC = StreamCodec.composite(
                LinkedPlace.STREAM_CODEC, Afar::place,
                ByteBufCodecs.BOOL, Afar::returnToBlock,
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
        player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new LogicPadMenu(id, inventory,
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
    void reopen(ServerPlayer player) {
        PadFace face = face();
        if (face == null) {
            return;
        }
        face.rememberView(channel, tab);
        if (afar != null) {
            openFromAfar(player, face, afar);
        } else {
            player.openMenu(new Opener(padBlock, facing), buffer -> writeOpener(buffer, padBlock, facing));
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

    /** The statistics of the pad's network; their back key opens this window again, from where this one was opened. */
    private void openStatistics(ServerPlayer player, PadFace face) {
        LinkedPlace place = afar == null ? new LinkedPlace(padBlock.getBlockPos(), facing) : afar.place;
        PadRef ref = face.ref();
        Afar from = afar;
        StatisticsMenu.openNetwork(player, face.networkId(), place, back -> {
            if (from == null) {
                NetworkPickerMenu.reopen(back, place);
            } else if (!openFromAfar(back, ref, from)) {
                back.closeContainer();
            }
        });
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

    /**
     * The label typed or picked in the window. {@code push} says which way the settings go when
     * the network already knows the label; see {@link LinkNetworkManager#relabel}.
     */
    public void setLabel(String label, boolean push) {
        PadFace face = face();
        if (face == null || !mayUse(face, viewer)) {
            return;
        }
        Optional<LinkNetworkManager> manager = manager(face);
        if (manager.isPresent()) {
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
        if (snapshot.get().applyTo(face, viewer, true).locked()) {
            WindowAnswer.tell(viewer, WindowAnswer.LOCKED);
            return;
        }
        WindowAnswer.tell(viewer, WindowAnswer.IMPORTED);
        afterChange();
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
        FilterMenu.open(serverPlayer, this, slot);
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
     * in or out is this pad's alone: a label hands on settings, never an upgrade.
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
        return link == null ? Distribution.NEAREST_FIRST : link.distribution();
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
            case FIELD_KEEP -> link.keepAmount();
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
            case FIELD_KEEP -> up ? link.keepAmount() < PadChannel.ceilingFor(tab) : link.keepAmount() > 0;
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
        if (banner && missingFilters() > 0) {
            return PadWindowText.banner(LABEL_TEXT, missingFilters());
        }
        return label().isEmpty() ? PadWindowText.labelEmpty(LABEL_TEXT) : PadWindowText.label(LABEL_TEXT, label());
    }

    public PadWindowText.Line bandLine() {
        return PadWindowText.band(BAND_TEXT, activeChannel(), channelName(activeChannel()));
    }

    /** In, Out or Push on its button; one that is off on a kind the channel does not carry is set up for later, and darker. */
    public WindowColours.Look roleLook(int button) {
        PadChannel link = link();
        boolean on = link != null && switch (button) {
            case BUTTON_INSERT -> link.insertEnabled();
            case BUTTON_EXTRACT -> link.extractEnabled();
            default -> link.pushEnabled();
        };
        return WindowColours.Look.switched(on, activeCarried() || !isLinked() ? WindowColours.OFF : WindowColours.ROW);
    }

    /** The word on a role button: {@link #BUTTON_INSERT}, {@link #BUTTON_EXTRACT} or {@link #BUTTON_PUSH}. */
    public static PadWindowText.Line roleLine(int button) {
        String key = switch (button) {
            case BUTTON_INSERT -> "in";
            case BUTTON_EXTRACT -> "out";
            default -> "push";
        };
        return PadWindowText.role(buttonText(roleButton(button)), key);
    }

    public PadWindowText.Line sourceLine(SignalSource source) {
        PadChannel link = link();
        boolean picked = (link == null ? SignalSource.SIGNAL : link.signalSource()) == source;
        return PadWindowText.segment(segmentText(sourceSegment(source)), source.shortLabel(), picked);
    }

    /** The two letters on the spread button: the spread in use. */
    public PadWindowText.Line spreadLine() {
        return PadWindowText.segment(SPREAD_TEXT, spread().shortLabel(), true);
    }

    public PadWindowText.Line captionLine(int field) {
        return PadWindowText.caption(fieldCaption(field), field, activeKind());
    }

    public PadWindowText.Line valueLine(int field) {
        return PadWindowText.value(fieldValueText(field), field, activeKind(), fieldValueOf(field), fieldIsAuto(field));
    }

    /** What the server answered to the last press, for three seconds after it; {@link WindowAnswer#NONE} else. */
    public WindowAnswer answer() {
        return WindowAnswer.byOrdinal(data.get(DATA_ANSWER));
    }

    @Override
    public WindowAnswer.Shown answers() {
        return answers;
    }

    public PadWindowText.Line rateLine() {
        if (answer() != WindowAnswer.NONE) {
            return answer().line(RATE_LINE);
        }
        PadChannel link = link();
        if (link == null) {
            return PadWindowText.rate(RATE_LINE, activeKind(), new PadWindowText.Flow(false, false, false, null,
                    false, false, false, SignalSource.SIGNAL, 1, 1));
        }
        return PadWindowText.rate(RATE_LINE, activeKind(), new PadWindowText.Flow(isLinked(), activeCarried(), paused(), waitsFor(link),
                link.insertEnabled(), link.extractEnabled(), link.pushEnabled(), link.signalSource(),
                link.amount(), link.delayTicks()));
    }

    /** What the network line says while a second right click takes the pad off. */
    public static PadWindowText.Line leaveLine() {
        return PadWindowText.leaving(NETWORK_TEXT);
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

    public PadWindowText.Line networkLine() {
        PadFace face = face();
        if (face == null || !face.isLinked()) {
            return PadWindowText.network(NETWORK_TEXT, null);
        }
        return PadWindowText.network(NETWORK_TEXT,
                new PadWindowText.Network(face.networkName(), networkSize(), injectorCount(), face.inReach(), face.networkColour()));
    }

    public WindowColours.Look networkLook() {
        PadFace face = face();
        boolean linked = face != null && face.isLinked();
        return PadWindowText.networkLook(linked, linked && face.inReach(), linked ? face.networkColour() : 0);
    }

    /** Every line the window draws on the open tab as it stands, the banner in when there is one. */
    public List<PadWindowText.Line> textLines() {
        List<PadWindowText.Line> lines = new ArrayList<>();
        lines.add(labelLine(true));
        lines.add(bandLine());
        lines.add(roleLine(BUTTON_INSERT));
        lines.add(roleLine(BUTTON_EXTRACT));
        if (activeKind() == TransferKind.REDSTONE) {
            for (SignalSource source : SignalSource.values()) {
                lines.add(sourceLine(source));
            }
        } else {
            lines.add(roleLine(BUTTON_PUSH));
            lines.add(spreadLine());
        }
        for (int field = 0; field < FIELD_COUNT; field++) {
            lines.add(captionLine(field));
            lines.add(valueLine(field));
        }
        lines.add(rateLine());
        lines.add(networkLine());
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
            // The label comes off with the rest and nothing is published: a blank pad sets up no other.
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
            openStatistics(serverPlayer, face);
            return true;
        }
        if (id == BUTTON_NETWORK_PICK) {
            if (player instanceof ServerPlayer serverPlayer && face.level() instanceof ServerLevel level) {
                NetworkOverview overview = afar == null ? null : LinkNetworkManager.get(level.getServer()).overview(afar.network);
                if (overview != null) {
                    // From afar the picker would be the pad's, which the player does not stand by.
                    NetworkOverviewMenu.open(serverPlayer, afar.place, afar.returnToBlock, overview, NetworkOverviewMenu.Tab.PADS);
                } else {
                    NetworkPickerMenu.open(serverPlayer, level, padBlock.getBlockPos(), facing, true);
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
            Distribution now = link.distribution();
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
            case FIELD_KEEP -> link.nudgeKeep(step * unit);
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

    /** A slot past a stack gives a stack at a time, by a key and by a swap too. */
    @Override
    public void clicked(int slotId, int button, net.minecraft.world.inventory.ClickType clickType, Player player) {
        if (!BlockSlot.clickedPastAStack(this, slotId, button, clickType, player)) {
            super.clicked(slotId, button, clickType, player);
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
