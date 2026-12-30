package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.CarriedClock;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.PictureRows;
import dev.symo.actualgenerators.item.gear.ArcCutterItem;
import dev.symo.actualgenerators.item.gear.ArcSuit;
import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.Gait;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearCost;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModuleItem;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.GearStats;
import dev.symo.actualgenerators.item.gear.GearWords;
import dev.symo.actualgenerators.item.gear.Spring;
import dev.symo.actualgenerators.item.gear.SuitLook;
import dev.symo.actualgenerators.item.gear.Tuning;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.item.gear.Undying;
import dev.symo.actualgenerators.item.gear.Uplink;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The window of the Tuning Drill, the Arc Cutter, the Arc Caster and each piece of the Arc Suit:
 * its crystal, its modules with a switch for each, how the drill digs or the cutter fells, and what the crystal in it
 * makes of the tool, beside what the next better one would. A tool's modules stand in a panel off the left edge, as a
 * machine's upgrades do. A piece of the suit has a button for its look, in the same place on every tab.
 *
 * <p>It opens on a use of the item in the hand, crouched at nothing, and on a key ({@link Gear#OPENS}) for what is in the
 * hand or worn. With more than one of these about its player, each has a tab.
 *
 * <p>Like the Flux Coupler it is the window of an item, so everything said there of the slots holds
 * here ({@link ItemContents}).
 */
public class GearMenu extends HeldItemMenu implements Turns {
    /** The drill's three, one after the other, and from {@link #BUTTON_MODULE} the switches of the modules. */
    public static final int BUTTON_MODE = 0;
    public static final int BUTTON_MODULE = 10;
    /** The Servo's slider for a walk: one more for every tenth of its speed, up to {@link #SERVO_STEPS}. */
    private static final int BUTTON_WALK = 20;
    public static final int SERVO_STEPS = 10;
    /** Whether the Servo steps up a block. */
    public static final int BUTTON_STEP = 32;
    /** What a piece of the suit looks like: the next look, and the one before. */
    public static final int BUTTON_LOOK = 33;
    public static final int BUTTON_LOOK_BACK = 34;
    /** Whether the Servo's speed shows in the field of view. */
    public static final int BUTTON_VIEW = 35;
    /** The cutter's two, one after the other. */
    public static final int BUTTON_CUT = 36;
    /** The tabs, by {@link #PLACES}. */
    public static final int BUTTON_TAB = 40;
    /** The Servo's slider for a sprint, as the one for a walk; past the tabs. */
    private static final int BUTTON_SPRINT = 60;
    /** The Spring's slider: one more for every half block it jumps higher than the game does. */
    private static final int BUTTON_HEIGHT = 80;
    /** In the tenths of a block a height is kept in. */
    private static final int HALF_A_BLOCK = 5;

    /** In place of a slot: whatever the player has picked in the hotbar. */
    private static final int IN_HAND = -1;
    private static final int CHEST = Inventory.INVENTORY_SIZE + EquipmentSlot.CHEST.getIndex();
    /** Where a tool or a piece of the suit is at hand: the two hands, then what is worn, from the head down. */
    private static final int[] PLACES = {IN_HAND, Inventory.SLOT_OFFHAND, Inventory.INVENTORY_SIZE + EquipmentSlot.HEAD.getIndex(), CHEST,
            Inventory.INVENTORY_SIZE + EquipmentSlot.LEGS.getIndex(), Inventory.INVENTORY_SIZE + EquipmentSlot.FEET.getIndex()};

    private static final int SLOT_X = 8;
    private static final int FIRST_ROW = 23;
    private static final int ROW_PITCH = 20;
    private static final int SWITCH = 17;
    /** What the Servo's two sliders and two switches take below its row, and the Spring's slider below its. */
    private static final int BELOW_THE_SERVO = 45;
    private static final int BELOW_THE_SPRING = 13;
    /** The window of a piece of the suit has room for its modules below each other: so much more than a machine's, and all four the same. */
    private static final int SUIT_HEIGHT = MachineLayout.HEIGHT + 44;
    /** Beside "Inventory", where a machine's window says how the machine is. */
    public static final MachineLayout.Box LOOK_BUTTON = new MachineLayout.Box("look button", 63, 97, 108, 12).down(SUIT_HEIGHT - MachineLayout.HEIGHT);
    /** Its words stand on the line "Inventory" stands on. */
    private static final MachineLayout.Box LOOK_TEXT = new MachineLayout.Box("look button text", LOOK_BUTTON.x() + 2, WindowText.inventoryBox(SUIT_HEIGHT).y(), LOOK_BUTTON.width() - 4, 8);

    private static final int PLAYER_INVENTORY_X = 8;
    private static final int PLAYER_INVENTORY_Y = 112;
    private static final int HOTBAR_Y = 170;

    /** Which one the window was opened on, whatever lies in its slot by now. */
    private final Item tool;
    /** What the tool's Uplink did last, an {@link Uplink.State} by its place, and until when that stands. */
    private final DataSlot uplink = addDataSlot(DataSlot.standalone());
    private long uplinkStands;
    /** For how many more seconds the Undying Module rests for the player whose window this is. */
    private final DataSlot undyingRests = addDataSlot(DataSlot.standalone());

    /** Opens it on the tool in this slot of the player's inventory, a piece that is worn included. */
    public static void open(ServerPlayer player, int slot) {
        ItemStack stack = player.getInventory().getItem(slot);
        if (stack.getItem() instanceof Gear) {
            GearModules.giveBackWhatIsNoneOfIts(player, stack);
            Windows.open(player, new SimpleMenuProvider((id, inventory, viewer) -> new GearMenu(id, inventory, slot),
                    stack.getHoverName()), buffer -> {
                buffer.writeVarInt(slot);
                ByteBufCodecs.registry(Registries.ITEM).encode(buffer, stack.getItem());
            });
        }
    }

    /** The key was pressed: the window of what is in the hand, else that of the suit that is worn, its chestplate first. False with neither. */
    public static boolean openAtHand(ServerPlayer player) {
        List<Tab> there = atHand(player.getInventory());
        if (there.isEmpty()) {
            return false;
        }
        if (!Costly.allows(player)) {
            return true;
        }
        boolean held = there.getFirst().slot() < Inventory.INVENTORY_SIZE || there.getFirst().slot() == Inventory.SLOT_OFFHAND;
        open(player, there.stream().map(Tab::slot).filter(slot -> !held && slot == CHEST).findFirst().orElse(there.getFirst().slot()));
        return true;
    }

    /** One tool or piece at hand: the press that opens it, and the slot of the player's it is in. */
    public record Tab(int button, int slot, ItemStack stack) {
    }

    private static List<Tab> atHand(Inventory inventory) {
        List<Tab> tabs = new ArrayList<>();
        for (int place = 0; place < PLACES.length; place++) {
            int slot = PLACES[place] == IN_HAND ? inventory.selected : PLACES[place];
            ItemStack stack = inventory.getItem(slot);
            if (stack.getItem() instanceof Gear) {
                tabs.add(new Tab(BUTTON_TAB + place, slot, stack));
            }
        }
        return tabs;
    }

    /** A tab for each tool and piece at hand; none for one alone. */
    public List<Tab> tabs() {
        List<Tab> tabs = atHand(playerInventory);
        return tabs.size() < 2 ? List.of() : tabs;
    }

    public boolean isOpen(Tab tab) {
        return tab.slot() == hostSlot;
    }

    public GearMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        // Which tool it is comes from the server: the client may have something else in that slot by now.
        this(containerId, playerInventory, extraData.readVarInt(), ByteBufCodecs.registry(Registries.ITEM).decode(extraData));
    }

    public GearMenu(int containerId, Inventory playerInventory, int gearSlot) {
        this(containerId, playerInventory, gearSlot, playerInventory.getItem(gearSlot).getItem());
    }

    private GearMenu(int containerId, Inventory playerInventory, int gearSlot, Item tool) {
        super(ModMenus.GEAR.get(), containerId, playerInventory, gearSlot, GearPower.SLOT_COUNT,
                stack -> tool instanceof Gear && stack.is(tool));
        this.tool = tool;
        if (tool instanceof Gear gear) {
            if (gear.takesCrystal()) {
                addSlot(new GearSlot(contents, GearPower.SLOT_CRYSTAL, SLOT_X, FIRST_ROW, gear));
            }
            for (int place = 0; place < places(gear); place++) {
                addSlot(gear.host().isTool()
                        ? new GearSlot(contents, 1 + place, MachineLayout.upgradeSlotX(), MachineLayout.upgradeSlotY(place), gear)
                        : new GearSlot(contents, 1 + place, SLOT_X, moduleRow(gear, place), gear));
            }
        }
        int further = height(tool) - MachineLayout.HEIGHT;
        addPlayerSlots(PLAYER_INVENTORY_X, PLAYER_INVENTORY_Y + further, HOTBAR_Y + further);
        if (playerInventory.player instanceof ServerPlayer player) {
            uplink.set(Uplink.look(player, gear()).ordinal());
            undyingRests.set(Undying.restSeconds(player));
        }
    }

    @Override
    public void broadcastChanges() {
        undyingRests.set(Undying.restSeconds(playerInventory.player));
        super.broadcastChanges();
    }

    /** The tool this window is open on, read back from the inventory each time it is needed. */
    public ItemStack gear() {
        return host();
    }

    // ---- where everything stands

    /** How high the window of this tool or piece is. */
    public static int height(Item tool) {
        return tool instanceof ArcSuitItem ? SUIT_HEIGHT : MachineLayout.HEIGHT;
    }

    public int height() {
        return height(tool);
    }

    /** Slots for modules: one for each of the suit's, and of a tool's as many as the best crystal opens. */
    public static int places(Gear gear) {
        return GearModules.slots(gear);
    }

    /** The panel with this tool's modules. */
    public static MachineLayout.Box panel(Gear tool) {
        return MachineLayout.upgradePanel(places(tool));
    }

    /** The panel off the left edge of this window, or null where it has none: a piece of the suit has its modules in its middle. */
    public @Nullable MachineLayout.Box panel() {
        return gear().getItem() instanceof Gear gear && gear.host().isTool() ? panel(gear) : null;
    }

    /** One of the three lines beside a slot of the panel; the two lower ones leave room for the switch. */
    private static MachineLayout.Box panelLine(int place, int line) {
        MachineLayout.Box whole = MachineLayout.upgradeLine(place, line);
        return line == 0 ? whole : new MachineLayout.Box(whole.name(), whole.x(), whole.y(), whole.width() - SWITCH - 2, whole.height());
    }

    /** The one line beside a free slot of the panel. */
    public static MachineLayout.Box freeLine(int place) {
        return panelLine(place, 1);
    }

    /** Where the row of the suit's module in this place begins: below the crystal's, the rows before it and what those have below them. */
    private static int moduleRow(Gear gear, int place) {
        return FIRST_ROW + (gear.takesCrystal() ? ROW_PITCH : 0)
                + gear.modules().stream().limit(place).mapToInt(module -> ROW_PITCH + below(module)).sum();
    }

    /** What stands below the row of this module and belongs to it. */
    private static int below(GearModule module) {
        return switch (module) {
            case SERVO -> BELOW_THE_SERVO;
            case SPRING -> BELOW_THE_SPRING;
            default -> 0;
        };
    }


    /** One of the drill's three buttons, in a row beside the crystal. */
    public static MachineLayout.Box modeButton(TuningDrillItem.Mode mode) {
        return besideTheCrystal("mode " + mode.id(), mode.ordinal());
    }

    /** One of the cutter's two, where the drill has its first ones. */
    public static MachineLayout.Box cutButton(ArcCutterItem.Cut cut) {
        return besideTheCrystal("cut " + cut.id(), cut.ordinal());
    }

    private static MachineLayout.Box besideTheCrystal(String name, int place) {
        return new MachineLayout.Box(name, 30 + place * 18, FIRST_ROW - 1, 17, 17);
    }

    /** The switch of the module in this place, at the end of its row. */
    public static MachineLayout.Box moduleButton(Gear gear, int place) {
        if (!gear.host().isTool()) {
            return new MachineLayout.Box("switch " + gear.modules().get(place).id(), 131, moduleRow(gear, place) - 1, SWITCH, SWITCH);
        }
        MachineLayout.Box name = panelLine(place, 0);
        return new MachineLayout.Box("switch " + (place + 1), name.x() + name.width() - SWITCH, name.y() + name.height() + 1, SWITCH, SWITCH);
    }

    /** The place of a tab in the bay, counted from the top. */
    public static MachineLayout.Box tab(int index) {
        return new MachineLayout.Box("tab " + index, MachineLayout.WIDTH, 6 + index * 24, MachineLayout.BAY_WIDTH, 22);
    }

    /** A slider below a module's row, with what it is set to beside it: how much of its speed the Servo uses for a walk and for a sprint, and how high the Spring jumps. */
    public enum Slider {
        WALK(GearModule.SERVO, BUTTON_WALK, 44), SPRINT(GearModule.SERVO, BUTTON_SPRINT, 55), HEIGHT(GearModule.SPRING, BUTTON_HEIGHT, 64);

        private final GearModule module;
        private final int firstButton;
        private final int y;

        Slider(GearModule module, int firstButton, int y) {
            this.module = module;
            this.firstButton = firstButton;
            this.y = y;
        }

        public static Slider of(Gait gait) {
            return gait == Gait.WALK ? WALK : SPRINT;
        }

        private Gait gait() {
            return this == WALK ? Gait.WALK : Gait.SPRINT;
        }

        public GearModule module() {
            return module;
        }

        public MachineLayout.Box box() {
            return new MachineLayout.Box(name().toLowerCase(Locale.ROOT) + " slider", 88, y, 60, 9);
        }

        private MachineLayout.Box text() {
            return new MachineLayout.Box(name().toLowerCase(Locale.ROOT), MachineLayout.TEXT_X, y, 76, 9);
        }

        /** There once there is a module to set. */
        public boolean isThere(ItemStack stack) {
            return stack.getItem() instanceof ArcSuitItem suit && switchedAt(stack, suit.modules().indexOf(module)) == module;
        }

        /** The last step, counted from none: a tenth of the Servo's speed each, and half a block of a jump. */
        public int steps() {
            return this == HEIGHT ? Math.max(1, (GearStats.springBlocks() * 10 - Spring.OWN) / HALF_A_BLOCK) : SERVO_STEPS;
        }

        public int step(ItemStack stack) {
            return this == HEIGHT ? (ArcSuitItem.springHeight(stack) - Spring.OWN) / HALF_A_BLOCK
                    : ArcSuitItem.servoLevel(stack, gait()) * SERVO_STEPS / 100;
        }

        /** The press that sets it to this step. */
        public int button(int step) {
            return firstButton + step;
        }

        private void set(ItemStack stack, int step) {
            if (this == HEIGHT) {
                ArcSuitItem.setSpringHeight(stack, Spring.OWN + step * HALF_A_BLOCK);
            } else {
                ArcSuitItem.setServoLevel(stack, gait(), step * 100 / SERVO_STEPS);
            }
        }

        /** What it tells under the pointer. */
        public List<Component> tip(ItemStack stack) {
            return this == HEIGHT ? List.of(tr("height.tip", blocksHigh(stack)), tr("height.how"))
                    : List.of(tr("servo." + gait().id(), Numbers.grouped(ArcSuitItem.servoLevel(stack, gait()))), tr("servo.tip"));
        }
    }

    private static String blocksHigh(ItemStack boots) {
        return Numbers.trimmed(ArcSuitItem.springHeight(boots) / 10.0, 1);
    }

    /** The Servo's two switches, side by side below its sliders: whether it steps up a block, and whether its speed shows in the field of view. */
    public static MachineLayout.Box stepButton() {
        return new MachineLayout.Box("switch step", 60, 66, SWITCH, SWITCH);
    }

    public static MachineLayout.Box viewButton() {
        return new MachineLayout.Box("switch view", 131, 66, SWITCH, SWITCH);
    }

    private static MachineLayout.Box stepText() {
        return new MachineLayout.Box("step", MachineLayout.TEXT_X, stepButton().y() + 5, 48, 9);
    }

    private static MachineLayout.Box viewText() {
        return new MachineLayout.Box("view", 80, viewButton().y() + 5, 49, 9);
    }

    /** Beside the crystal: how the drill digs or the cutter fells, or the first thing the crystal makes of the suit. */
    private static MachineLayout.Box crystalText(Gear gear) {
        int x = gear instanceof TuningDrillItem ? modeButton(TuningDrillItem.Mode.VEIN).x() + 21
                : gear instanceof ArcCutterItem ? cutButton(ArcCutterItem.Cut.WHOLE_TREE).x() + 21 : 30;
        return new MachineLayout.Box("beside the crystal", x, FIRST_ROW + 4, 148 - x, 9);
    }

    private static MachineLayout.Box moduleText(Gear gear, int place) {
        return new MachineLayout.Box("module " + gear.modules().get(place).id(), 30, moduleRow(gear, place) + 4, 98, 9);
    }

    /** A line of what the crystal makes of it: a tool's below its crystal, a piece's below its last module. */
    private static MachineLayout.Box textRow(Gear gear, int row) {
        int last = gear.modules().size() - 1;
        int first = gear.host().isTool() ? 44 : moduleRow(gear, last) + ROW_PITCH + below(gear.modules().get(last)) + 1;
        return new MachineLayout.Box("line " + row, MachineLayout.TEXT_X, first + row * 10, 138, 9);
    }

    /** How many of them there are. */
    private static int lines(Gear gear) {
        return gear.host().isTool() ? 5 : gear.takesCrystal() ? 3 : 1;
    }

    /** The picture a button wears: how the drill digs, how the cutter fells, or what the module does. */
    public static Icons.Icon icon(TuningDrillItem.Mode mode) {
        return switch (mode) {
            case SINGLE -> Icons.ONE_BLOCK;
            case FACE -> Icons.NINE_BLOCKS;
            case VEIN -> Icons.VEIN;
        };
    }

    public static Icons.Icon icon(ArcCutterItem.Cut cut) {
        return cut == ArcCutterItem.Cut.WHOLE_TREE ? Icons.WHOLE_TREE : Icons.ONE_LOG;
    }

    public static Icons.Icon icon(GearModule module) {
        return switch (module) {
            case SIGHT -> Icons.EYE;
            case BREATHER -> Icons.BUBBLES;
            case FLIGHT -> Icons.WING;
            case SERVO -> Icons.FASTER;
            case DAMPER -> Icons.SPRING;
            case BOOSTER -> Icons.ROCKET;
            case MAGNET -> Icons.MAGNET;
            case WIDE_FIELD -> Icons.AREA;
            case INDUCTION -> Icons.SMELT;
            case SEEDER -> Icons.SAPLING;
            case LIVE_EDGE -> Icons.SPREAD;
            case FOCUS -> Icons.TARGET;
            case STUN -> Icons.PAUSE;
            case UPLINK -> Icons.DISH;
            case FEEDER -> Icons.DRUMSTICK;
            case PURIFIER -> Icons.MILK;
            case SHIELD -> Icons.TOTEM;
            case LONG_REACH -> Icons.REACH;
            case FINS -> Icons.FINS;
            case HEAT_GUARD -> Icons.NO_FIRE;
            case SPRING -> Icons.JUMP;
            case SOFT_SOLES -> Icons.SILENT;
        };
    }

    public static Icons.Icon stepIcon() {
        return Icons.STAIRS;
    }

    public static Icons.Icon viewIcon() {
        return Icons.VIEW;
    }

    /** Everything the window of this kind of tool draws that is not a slot, whatever is in it. */
    public static List<MachineLayout.Box> chrome(Gear gear) {
        List<MachineLayout.Box> boxes = new ArrayList<>(textBoxes(gear));
        if (gear.takesCrystal()) {
            boxes.add(MachineLayout.ENERGY_FILL.grow(1));
        }
        if (gear instanceof TuningDrillItem) {
            for (TuningDrillItem.Mode mode : TuningDrillItem.Mode.values()) {
                boxes.add(modeButton(mode));
            }
        }
        if (gear instanceof ArcCutterItem) {
            for (ArcCutterItem.Cut cut : ArcCutterItem.Cut.values()) {
                boxes.add(cutButton(cut));
            }
        }
        for (int place = 0; place < places(gear); place++) {
            boxes.add(moduleButton(gear, place));
        }
        slidersOf(gear).forEach(slider -> boxes.add(slider.box()));
        if (gear.modules().contains(GearModule.SERVO)) {
            boxes.addAll(List.of(stepButton(), viewButton()));
        }
        for (int index = 0; index < PLACES.length; index++) {
            boxes.add(tab(index));
        }
        return boxes;
    }

    private static List<Slider> slidersOf(Gear gear) {
        return Arrays.stream(Slider.values()).filter(slider -> gear.modules().contains(slider.module())).toList();
    }

    /** Everything it writes. */
    public static List<MachineLayout.Box> textBoxes(Gear gear) {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(WindowText.TITLE, WindowText.inventoryBox(gear.host().isTool() ? MachineLayout.HEIGHT : SUIT_HEIGHT)));
        if (gear.host().isTool()) {
            boxes.add(MachineLayout.upgradeTitle());
        }
        for (int place = 0; place < places(gear); place++) {
            if (gear.host().isTool()) {
                for (int line = 0; line < MachineLayout.UPGRADE_ROW_LINES; line++) {
                    boxes.add(panelLine(place, line));
                }
            } else {
                boxes.add(moduleText(gear, place));
            }
        }
        if (gear.takesCrystal()) {
            boxes.add(crystalText(gear));
        }
        for (int row = 0; row < lines(gear); row++) {
            boxes.add(textRow(gear, row));
        }
        slidersOf(gear).forEach(slider -> boxes.add(slider.text()));
        if (gear.modules().contains(GearModule.SERVO)) {
            boxes.addAll(List.of(stepText(), viewText()));
        }
        boxes.add(gear.host().isTool() ? MachineLayout.STATUS : LOOK_BUTTON);
        return boxes;
    }

    // ---- the Uplink, where a machine's window says how the machine is

    /** A pass of the tool's Uplink came to this. It stands for a second, as the reason a machine stands still for does. */
    public void uplinkDid(Uplink.State state) {
        long now = CarriedClock.now(playerInventory.player);
        if (state.ordinal() != uplink.get() && now >= uplinkStands) {
            uplink.set(state.ordinal());
            uplinkStands = now + MachineBlockEntity.HALT_HOLD_TICKS;
        }
    }

    public Uplink.State uplink() {
        return GearModules.isOn(gear(), GearModule.UPLINK) ? Uplink.State.byOrdinal(uplink.get()) : Uplink.State.NOTHING;
    }

    /** Whether the tool charges, or why it does not; null without an Uplink at work in it. */
    public @Nullable MachineMenu.TextLine statusLine() {
        return statusLine(uplink());
    }

    public static @Nullable MachineMenu.TextLine statusLine(Uplink.State state) {
        if (state == Uplink.State.NOTHING) {
            return null;
        }
        int colour = switch (state) {
            case LOW -> MachineMenu.HALT_COLOUR;
            case OUT_OF_RANGE -> MachineMenu.WAITS_COLOUR;
            default -> MachineMenu.WORKS_COLOUR;
        };
        return new MachineMenu.TextLine(MachineLayout.STATUS, uplinkSays(state, "").copy().withStyle(style -> style.withColor(colour)), true);
    }

    /** The same under the pointer, and what to do about it. */
    public static List<Component> statusTip(Uplink.State state) {
        return state == Uplink.State.NOTHING ? List.of() : List.of(uplinkSays(state, ""), uplinkSays(state, ".help"));
    }

    private static Component uplinkSays(Uplink.State state, String more) {
        String key = "uplink." + state.name().toLowerCase(Locale.ROOT) + more;
        return state == Uplink.State.LOW && !more.isEmpty() ? tr(key, Numbers.sent(GearStats.uplinkLeaves())) : tr(key);
    }

    // ---- what it says

    private static Component tr(String key, Object... with) {
        return Component.translatable("gui.actualgenerators.gear." + key, with);
    }

    /** What the window says, the way its item is now. */
    public List<PadWindowText.Line> lines() {
        return said().stream().map(Said::line).toList();
    }

    /** What is told of the line under the pointer. */
    public List<Component> tipOf(MachineLayout.Box line) {
        return said().stream().filter(each -> each.line().box().equals(line)).findFirst().map(Said::tip).orElse(List.of());
    }

    private List<Said> said() {
        return said(gear(), ArcSuit.feeding(playerInventory.player), undyingRests.get());
    }

    /** A line, and what is told of it under the pointer. */
    public record Said(PadWindowText.Line line, List<Component> tip) {
    }

    /**
     * What the window of this tool says.
     *
     * @param feeding      the crystal in the chestplate its player wears, or -1
     * @param undyingRests for how many more seconds the Undying Module rests for that player
     */
    public static List<Said> said(ItemStack stack, int feeding, int undyingRests) {
        if (!(stack.getItem() instanceof Gear gear)) {
            return List.of();
        }
        List<Said> said = new ArrayList<>();
        if (gear.host().isTool()) {
            said.add(plain(PadWindowText.line(MachineLayout.upgradeTitle(), PadWindowText.Tone.TEXT, tr("modules"))));
        }
        for (int place = 0; place < places(gear); place++) {
            if (gear.host().isTool()) {
                inThePanel(stack, gear, place, said);
            } else {
                GearModule module = gear.modules().get(place);
                said.add(new Said(module == GearModule.SHIELD && GearModules.isOn(stack, module) ? undying(moduleText(gear, place), stack, undyingRests)
                        : PadWindowText.line(moduleText(gear, place), toneOf(GearModules.isOn(stack, module)), module.inShort(gear.host()).getFirst()),
                        rowTip(gear, module)));
            }
        }
        int row = 0;
        int grade = GearPower.grade(stack);
        if (gear instanceof TuningDrillItem) {
            said.add(plain(PadWindowText.line(crystalText(gear), PadWindowText.Tone.TEXT, TuningDrillItem.mode(stack).label(stack))));
        }
        if (gear instanceof ArcCutterItem) {
            said.add(plain(PadWindowText.line(crystalText(gear), PadWindowText.Tone.TEXT, ArcCutterItem.cut(stack).label())));
        }
        if (gear instanceof ArcSuitItem) {
            said.add(plain(PadWindowText.aligned(LOOK_TEXT, PadWindowText.Align.CENTRE, 0, PadWindowText.Tone.LIGHT, look(stack))));
        }
        if (!gear.takesCrystal()) {
            fed(stack, gear, feeding, said);
        } else if (grade < 0) {
            said.add(plain(PadWindowText.line(textRow(gear, row), PadWindowText.Tone.BAD, tr("no_crystal"))));
        } else {
            for (GearWords.Stat stat : GearWords.of(stack)) {
                boolean besideTheCrystal = gear instanceof ArcSuitItem && stat.id().equals("blocks");
                said.add(stat(besideTheCrystal ? crystalText(gear) : textRow(gear, row++), stat, grade));
            }
            if (gear instanceof TuningDrillItem) {
                tuned(gear, TuningDrillItem.tuning(stack), row, said);
            }
        }
        return said;
    }

    /** The row of the module that saves from death, while it is switched on: whether it would now, or for how long it still rests. */
    private static PadWindowText.Line undying(MachineLayout.Box row, ItemStack chest, int rests) {
        if (rests > 0) {
            return PadWindowText.line(row, PadWindowText.Tone.MUTED, tr("undying.rests", Numbers.grouped(rests)));
        }
        boolean ready = GearPower.grade(chest) >= 0 && GearPower.energy(chest) >= GearPower.cost(chest, GearCost.UNDYING);
        return PadWindowText.line(row, ready ? PadWindowText.Tone.TEXT : PadWindowText.Tone.BAD, tr(ready ? "undying.ready" : "undying.low"));
    }

    /** What the row of a module of the suit's tells: all of what it does, and what it costs. Nothing where the row says it all. */
    private static List<Component> rowTip(Gear gear, GearModule module) {
        Component does = module.tells(gear.host());
        Component price = module.price(gear.host());
        if (price != null) {
            return List.of(does, price);
        }
        return does.getString().equals(module.inShort(gear.host()).getFirst().getString()) ? List.of() : List.of(does);
    }

    /** A row of the panel: what is in the slot and what it does, or what opens it. All of it is under the pointer. */
    private static void inThePanel(ItemStack stack, Gear gear, int place, List<Said> said) {
        int slot = 1 + place;
        GearModule module = GearModules.in(stack, slot);
        boolean open = GearModules.isOpen(stack, slot);
        Component opens = open ? Component.empty() : metal(GearModules.opensAt(gear, slot));
        List<Component> tip = slotTip(stack, slot);
        if (module == null) {
            if (open) {
                // One word stands beside the middle of its slot.
                said.add(new Said(PadWindowText.line(panelLine(place, 1), PadWindowText.Tone.MUTED, tr("module.free")), tip));
                return;
            }
            said.add(new Said(PadWindowText.line(panelLine(place, 0), PadWindowText.Tone.MUTED, tr("module.opens_with")), tip));
            said.add(new Said(PadWindowText.line(panelLine(place, 1), PadWindowText.Tone.MUTED, opens), tip));
            return;
        }
        boolean works = GearModules.isOn(stack, module);
        said.add(new Said(PadWindowText.line(panelLine(place, 0), works ? PadWindowText.Tone.TEXT : PadWindowText.Tone.MUTED,
                tr("module." + module.id() + ".name")), tip));
        List<Component> lines = !open ? List.of(tr("module.rests.needs"), opens)
                : !GearModules.isSwitchedOn(stack, module) ? List.of(tr("module.is_off"))
                : GearModules.restsForSilkTouch(stack, slot) ? List.of(tr("module.rests.now"), Component.translatable("enchantment.minecraft.silk_touch"))
                : module.inShort(gear.host());
        for (int line = 0; line < lines.size(); line++) {
            said.add(new Said(PadWindowText.line(panelLine(place, 1 + line), !open || !works && line > 0 ? PadWindowText.Tone.BAD : PadWindowText.Tone.MUTED,
                    lines.get(line)), tip));
        }
    }

    /** The crystal of this grade by its metal alone, for a line with no room for more. */
    private static Component metal(int grade) {
        return grade < 0 ? tr("module.closed") : tr("crystal." + GearPower.metal(grade));
    }

    /** What a slot for a module tells: what is in it, or what goes into it. */
    public static List<Component> slotTip(ItemStack stack, int slot) {
        if (!(stack.getItem() instanceof Gear gear)) {
            return List.of();
        }
        GearModule module = GearModules.in(stack, slot);
        List<Component> tip = new ArrayList<>();
        if (module != null) {
            tip.add(GearModules.says(stack, slot, module));
            tip.add(module.tells(gear.host()));
            Component price = module.price(gear.host());
            if (price != null) {
                tip.add(price);
            }
        } else if (!GearModules.isOpen(stack, slot)) {
            int opens = GearModules.opensAt(gear, slot);
            tip.add(opens < 0 ? tr("module.closed") : tr("module.opens_with.tip", GearModules.crystalName(opens)));
        } else {
            tip.add(tr(gear.host().isTool() ? "module.any" : "module.slot"));
        }
        return tip;
    }

    /** What goes into this free slot of a tool as the tool is now, by its pictures; null where nothing does. */
    public static @Nullable PictureRows slotPictures(ItemStack stack, int slot) {
        if (!(stack.getItem() instanceof Gear gear) || !gear.host().isTool() || slot == GearPower.SLOT_CRYSTAL || !GearPower.in(stack, slot).isEmpty()) {
            return null;
        }
        List<GearModule> go = gear.modules().stream().filter(module -> GearModules.whyNotInto(stack, module, slot) == null).toList();
        return go.isEmpty() ? null : new PictureRows(null, GearWords.rows(gear, go), false);
    }

    /** Whether this is a module that finds a free slot in the tool now: it is marked where it lies in the inventory. */
    public boolean goesInNow(ItemStack stack) {
        ItemStack tool = gear();
        int slot = stack.getItem() instanceof GearModuleItem && tool.getItem() instanceof Gear gear ? gear.slotFor(tool, stack) : -1;
        return slot > GearPower.SLOT_CRYSTAL && GearPower.in(tool, slot).isEmpty();
    }

    private static Said plain(PadWindowText.Line line) {
        return new Said(line, List.of());
    }

    /** A number, and the next crystal's after it; which crystal that is, under the pointer. */
    private static Said stat(MachineLayout.Box box, GearWords.Stat stat, int grade) {
        List<Component> tip = new ArrayList<>();
        tip.add(tr("stat." + stat.id() + ".tip"));
        if (stat.better() != null) {
            tip.add(tr("with_next", GearWords.nextCrystal(grade), stat.name(stat.better())));
        }
        // Where the next crystal's does not fit behind it, it stands in the tooltip alone.
        return new Said(PadWindowText.line(box, PadWindowText.Tone.TEXT, stat.line(), stat.name(stat.now())), tip);
    }

    /** A piece without a crystal of its own: what the Servo makes of the one in the chestplate, and where the FE is from. */
    private static void fed(ItemStack stack, Gear gear, int feeding, List<Said> said) {
        if (hasServo(stack)) {
            boolean on = GearModules.isOn(stack, GearModule.SERVO);
            for (Gait gait : Gait.values()) {
                said.add(hurries(stack, gait, feeding, on));
            }
            said.add(plain(PadWindowText.line(stepText(), toneOf(on && GearModules.stepsUp(stack)), tr("step.short"))));
            said.add(plain(PadWindowText.aligned(viewText(), PadWindowText.Align.RIGHT, 0, toneOf(on && GearModules.widensTheView(stack)), tr("view.short"))));
        }
        if (Slider.HEIGHT.isThere(stack)) {
            said.add(plain(PadWindowText.line(Slider.HEIGHT.text(), toneOf(GearModules.isOn(stack, GearModule.SPRING)), tr("height", blocksHigh(stack)))));
        }
        said.add(plain(PadWindowText.line(textRow(gear, 0), feeding < 0 ? PadWindowText.Tone.BAD : PadWindowText.Tone.MUTED,
                tr(feeding < 0 ? "not_fed" : "fed"))));
    }

    /** What the Servo adds to this gait, beside its slider; what the next crystal would add is under the pointer, where there is room for it. */
    private static Said hurries(ItemStack stack, Gait gait, int feeding, boolean on) {
        if (feeding < 0) {
            return plain(PadWindowText.line(Slider.of(gait).text(), PadWindowText.Tone.MUTED, tr(gait.id())));
        }
        GearWords.Stat stat = GearWords.servo(feeding, gait, ArcSuitItem.servoLevel(stack, gait));
        List<Component> tip = new ArrayList<>(List.of(tr("stat." + gait.id() + ".tip")));
        if (stat.better() != null) {
            tip.add(tr("with_next", GearWords.nextCrystal(feeding), stat.name(stat.better())));
        }
        return new Said(PadWindowText.line(Slider.of(gait).text(), toneOf(on), stat.name(stat.now())), tip);
    }

    private static PadWindowText.Tone toneOf(boolean on) {
        return on ? PadWindowText.Tone.TEXT : PadWindowText.Tone.MUTED;
    }

    /** What the drill is tuned to, the best first, as far as the window has lines; all of it under the pointer. */
    private static void tuned(Gear gear, Tuning tuning, int row, List<Said> said) {
        if (tuning.kinds().isEmpty()) {
            said.add(plain(PadWindowText.line(textRow(gear, row), PadWindowText.Tone.MUTED, tr("untuned"))));
        }
        List<Component> all = new ArrayList<>(List.of(tr("tuned.tip")));
        for (Tuning.Kind kind : tuning.kinds()) {
            all.add(tuned(kind, BuiltInRegistries.BLOCK.get(kind.block()).getName()));
        }
        for (int place = 0; place < Math.min(lines(gear) - row, tuning.kinds().size()); place++) {
            Tuning.Kind kind = tuning.kinds().get(place);
            said.add(new Said(PadWindowText.named(textRow(gear, row + place), PadWindowText.Tone.MUTED,
                    BuiltInRegistries.BLOCK.get(kind.block()).getName().getString(), name -> tuned(kind, name)), all));
        }
    }

    private static Component tuned(Tuning.Kind kind, Component name) {
        return tr("tuned", name, Numbers.grouped(TuningDrillItem.gainPermille(kind.cut()) / 10));
    }

    /** What the switch for stepping up tells. */
    public static List<Component> stepTip(ItemStack stack) {
        return List.of(tr("module." + (GearModules.stepsUp(stack) ? "on" : "off"), tr("step")), Component.translatable("gui.actualgenerators.coupler.toggle"));
    }

    /** What the switch for the field of view tells. */
    public static List<Component> viewTip(ItemStack stack) {
        return List.of(tr("module." + (GearModules.widensTheView(stack) ? "on" : "off"), tr("view")), tr("view.tip"),
                Component.translatable("gui.actualgenerators.coupler.toggle"));
    }

    /** What a piece of the suit is set to look like: the words on its button. */
    public static Component look(ItemStack stack) {
        return tr("look", SuitLook.of(stack).label());
    }

    /** What the charge bar tells: how much is there, and what it goes to. */
    public List<Component> chargeTip() {
        ItemStack stack = gear();
        if (!(stack.getItem() instanceof Gear gear) || !gear.takesCrystal()) {
            return List.of();
        }
        List<Component> tip = new ArrayList<>(List.of(GearPower.saysCharge(stack), gear.costs(stack)));
        if (hostSlot == CHEST) {
            for (GearModule module : GearModule.forTheSuit()) {
                Component price = ArcSuit.works(playerInventory.player, module) ? module.priceFrom(stack) : null;
                if (price != null) {
                    tip.add(price);
                }
            }
            double draws = ArcSuit.drawAtMost(playerInventory.player);
            if (draws > 0) {
                tip.add(tr("modules_draw", Numbers.trimmed(GearCost.percent(draws), 5), Numbers.grouped(Math.round(GearCost.ticks(draws) / 1_200))));
            }
        }
        return tip;
    }

    // ---- what a click does

    /** The suit's look, the switch of every module that is fitted, and the Servo's two. */
    @Override
    public List<Turn> turns() {
        List<Turn> turns = new ArrayList<>();
        ItemStack stack = gear();
        if (!(stack.getItem() instanceof Gear gear)) {
            return turns;
        }
        if (gear instanceof ArcSuitItem) {
            turns.add(Turn.cycle(LOOK_BUTTON, BUTTON_LOOK, BUTTON_LOOK_BACK));
        }
        for (int place = 0; place < places(gear); place++) {
            GearModule module = switchedAt(stack, place);
            if (module != null) {
                turns.add(Turn.toggle(moduleButton(gear, place), BUTTON_MODULE + place, GearModules.isSwitchedOn(stack, module)));
            }
        }
        if (hasServo(stack)) {
            turns.add(Turn.toggle(stepButton(), BUTTON_STEP, GearModules.stepsUp(stack)));
            turns.add(Turn.toggle(viewButton(), BUTTON_VIEW, GearModules.widensTheView(stack)));
        }
        return turns;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        ItemStack stack = gear();
        if (stack.getItem() instanceof TuningDrillItem && id >= BUTTON_MODE && id < BUTTON_MODE + TuningDrillItem.Mode.values().length) {
            TuningDrillItem.setMode(stack, TuningDrillItem.Mode.values()[id - BUTTON_MODE]);
            return true;
        }
        if (stack.getItem() instanceof ArcCutterItem && id >= BUTTON_CUT && id < BUTTON_CUT + ArcCutterItem.Cut.values().length) {
            ArcCutterItem.setCut(stack, ArcCutterItem.Cut.values()[id - BUTTON_CUT]);
            return true;
        }
        for (Slider slider : Slider.values()) {
            int step = id - slider.button(0);
            if (step >= 0 && step <= slider.steps() && slider.isThere(stack)) {
                slider.set(stack, step);
                return true;
            }
        }
        if (hasServo(stack) && id == BUTTON_STEP) {
            GearModules.flipStep(stack);
            return true;
        }
        if (hasServo(stack) && id == BUTTON_VIEW) {
            GearModules.flipView(stack);
            return true;
        }
        if (stack.getItem() instanceof ArcSuitItem && (id == BUTTON_LOOK || id == BUTTON_LOOK_BACK)) {
            SuitLook now = SuitLook.of(stack);
            (id == BUTTON_LOOK_BACK ? now.previous() : now.next()).on(stack);
            return true;
        }
        if (id >= BUTTON_TAB) {
            Tab picked = tabs().stream().filter(tab -> tab.button() == id && !isOpen(tab)).findFirst().orElse(null);
            if (picked != null && player instanceof ServerPlayer server && Costly.allows(server)) {
                open(server, picked.slot());
            }
            return picked != null;
        }
        GearModule module = switchedAt(stack, id - BUTTON_MODULE);
        if (module != null) {
            GearModules.flip(stack, module);
            return true;
        }
        return false;
    }

    /** What the switch in this place switches: it is there once there is something to switch, or null. */
    public static @Nullable GearModule switchedAt(ItemStack stack, int place) {
        return stack.getItem() instanceof Gear gear && place >= 0 && place < places(gear) && GearModules.isOpen(stack, 1 + place)
                ? GearModules.in(stack, 1 + place) : null;
    }

    /** The Servo's own switches are there once there is a Servo to set. */
    public static boolean hasServo(ItemStack stack) {
        return Slider.WALK.isThere(stack);
    }

    /** One crystal, or one module: of the suit's the one its row is for, of a tool's any that has its place there. */
    private class GearSlot extends Slot {
        private final Gear gear;

        GearSlot(ItemContents contents, int index, int x, int y, Gear gear) {
            super(contents, index, x, y);
            this.gear = gear;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (stack.getItem() instanceof FluxCrystalItem) {
                return gear.takesCrystal() && getContainerSlot() == GearPower.SLOT_CRYSTAL;
            }
            return getContainerSlot() != GearPower.SLOT_CRYSTAL && stack.getItem() instanceof GearModuleItem item
                    && GearModules.whyNotInto(gear(), item.module(), getContainerSlot()) == null;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
