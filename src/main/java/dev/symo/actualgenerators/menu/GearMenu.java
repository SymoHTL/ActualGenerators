package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.gear.ArcCasterItem;
import dev.symo.actualgenerators.item.gear.ArcCutterItem;
import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.GearStats;
import dev.symo.actualgenerators.item.gear.Tuning;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The window of the Tuning Drill, the Arc Cutter, the Arc Caster and each piece of the Arc Suit:
 * its crystal, its modules with a switch for each, how the drill digs, and what the crystal in it
 * makes of the tool.
 *
 * <p>Like the Flux Coupler it is the window of an item, so everything said there of the slots holds
 * here ({@link ItemContents}).
 */
public class GearMenu extends AbstractContainerMenu {
    /** The drill's three, one after the other, and from {@link #BUTTON_MODULE} the switches of the modules. */
    public static final int BUTTON_MODE = 0;
    public static final int BUTTON_MODULE = 10;

    private static final int SLOT_X = 12;
    private static final int FIRST_ROW = 20;
    private static final int ROW_PITCH = 22;
    private static final int LINES = 5;
    /** The best of what the drill is tuned to, as many as the window has lines for. */
    private static final int TUNED_LINES = LINES - 1;

    private static final int PLAYER_INVENTORY_X = 8;
    private static final int PLAYER_INVENTORY_Y = 112;
    private static final int HOTBAR_Y = 170;

    private final Inventory playerInventory;
    private final int gearSlot;
    /** What the window was opened on; anything else in that slot closes it. */
    private final @Nullable Item kind;
    private final ItemContents contents;
    private final int ownSlots;

    /** Opens it on the tool in this slot of the player's inventory, a piece that is worn included. */
    public static void open(ServerPlayer player, int slot) {
        ItemStack stack = player.getInventory().getItem(slot);
        if (stack.getItem() instanceof Gear) {
            player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new GearMenu(id, inventory, slot),
                    stack.getHoverName()), buffer -> {
                buffer.writeVarInt(slot);
                ByteBufCodecs.registry(Registries.ITEM).encode(buffer, stack.getItem());
            });
        }
    }

    public GearMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        // Which tool it is comes from the server: the client may have something else in that slot by now.
        this(containerId, playerInventory, extraData.readVarInt(), ByteBufCodecs.registry(Registries.ITEM).decode(extraData));
    }

    public GearMenu(int containerId, Inventory playerInventory, int gearSlot) {
        this(containerId, playerInventory, gearSlot, playerInventory.getItem(gearSlot).getItem());
    }

    private GearMenu(int containerId, Inventory playerInventory, int gearSlot, Item tool) {
        super(ModMenus.GEAR.get(), containerId);
        this.playerInventory = playerInventory;
        this.gearSlot = gearSlot;
        this.kind = tool instanceof Gear ? tool : null;
        this.contents = new ItemContents(this::gear, GearPower.SLOT_COUNT);

        if (kind instanceof Gear gear) {
            if (gear.takesCrystal()) {
                addSlot(new GearSlot(contents, GearPower.SLOT_CRYSTAL, SLOT_X, FIRST_ROW, gear));
            }
            for (int place = 0; place < gear.modules().size(); place++) {
                addSlot(new GearSlot(contents, 1 + place, SLOT_X, moduleRow(gear, place), gear));
            }
        }
        this.ownSlots = slots.size();

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(playerSlot(column + row * 9 + 9, PLAYER_INVENTORY_X + column * 18, PLAYER_INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(playerSlot(column, PLAYER_INVENTORY_X + column * 18, HOTBAR_Y));
        }
    }

    private Slot playerSlot(int index, int x, int y) {
        return index == gearSlot ? new LockedSlot(playerInventory, index, x, y) : new Slot(playerInventory, index, x, y);
    }

    /** The tool this window is open on, read back from the inventory each time it is needed. */
    public ItemStack gear() {
        ItemStack stack = playerInventory.getItem(gearSlot);
        return kind != null && stack.is(kind) ? stack : ItemStack.EMPTY;
    }

    /** How many of the slots are the tool's own; the rest are the player's. */
    public int ownSlots() {
        return ownSlots;
    }

    // ---- where everything stands

    private static int moduleRow(Gear gear, int place) {
        return FIRST_ROW + (place + (gear.takesCrystal() ? 1 : 0)) * ROW_PITCH;
    }

    /** One of the drill's three buttons, in a row beside the crystal. */
    public static MachineLayout.Box modeButton(TuningDrillItem.Mode mode) {
        return new MachineLayout.Box("mode " + mode.id(), 40 + mode.ordinal() * 22, FIRST_ROW - 1, 18, 18);
    }

    /** The switch of a module, at the end of its row. */
    public static MachineLayout.Box moduleButton(Gear gear, int place) {
        return new MachineLayout.Box("switch " + gear.modules().get(place).id(), 127, moduleRow(gear, place) - 1, 18, 18);
    }

    private static MachineLayout.Box moduleText(Gear gear, int place) {
        return new MachineLayout.Box("module " + gear.modules().get(place).id(), 34, moduleRow(gear, place) + 4, 90, 9);
    }

    private static MachineLayout.Box textRow(int row) {
        return new MachineLayout.Box("line " + row, SLOT_X, 43 + row * 11, 134, 9);
    }

    /** The picture a button wears: how the drill digs, or what the module does. */
    public static Icons.Icon icon(TuningDrillItem.Mode mode) {
        return switch (mode) {
            case SINGLE -> Icons.ONE_BLOCK;
            case FACE -> Icons.NINE_BLOCKS;
            case VEIN -> Icons.VEIN;
        };
    }

    public static Icons.Icon icon(GearModule module) {
        return switch (module) {
            case SIGHT -> Icons.EYE;
            case BREATHER -> Icons.BUBBLES;
            case FLIGHT -> Icons.WING;
            case SERVO -> Icons.FASTER;
            case DAMPER -> Icons.SPRING;
        };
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
        for (int place = 0; place < gear.modules().size(); place++) {
            boxes.add(moduleButton(gear, place));
        }
        return boxes;
    }

    /** Everything it writes. */
    public static List<MachineLayout.Box> textBoxes(Gear gear) {
        List<MachineLayout.Box> boxes = new ArrayList<>(List.of(WindowText.TITLE, WindowText.INVENTORY));
        for (int place = 0; place < gear.modules().size(); place++) {
            boxes.add(moduleText(gear, place));
        }
        for (int row = firstLine(gear); row < LINES; row++) {
            boxes.add(textRow(row));
        }
        return boxes;
    }

    /** The lines stand below the last module: a chestplate's begin two further down. */
    private static int firstLine(Gear gear) {
        return Math.max(0, gear.modules().size() + (gear.takesCrystal() ? 1 : 0) - 1) * 2;
    }

    // ---- what it says

    private static Component tr(String key, Object... with) {
        return Component.translatable("gui.actualgenerators.gear." + key, with);
    }

    /** What the window of this tool says, the way it is now. */
    public static List<PadWindowText.Line> lines(ItemStack stack) {
        if (!(stack.getItem() instanceof Gear gear)) {
            return List.of();
        }
        List<PadWindowText.Line> lines = new ArrayList<>();
        for (int place = 0; place < gear.modules().size(); place++) {
            GearModule module = gear.modules().get(place);
            lines.add(PadWindowText.line(moduleText(gear, place),
                    ArcSuitItem.isOn(stack, module) ? PadWindowText.Tone.TEXT : PadWindowText.Tone.MUTED, module.tells()));
        }
        int row = firstLine(gear);
        int grade = GearPower.grade(stack);
        if (gear.takesCrystal() && grade < 0) {
            lines.add(PadWindowText.line(textRow(row), PadWindowText.Tone.BAD, tr("no_crystal")));
        } else if (stack.getItem() instanceof TuningDrillItem) {
            lines.add(PadWindowText.line(textRow(row), PadWindowText.Tone.TEXT,
                    tr("digs", TuningDrillItem.mode(stack).label()), TuningDrillItem.mode(stack).label()));
            tuned(TuningDrillItem.tuning(stack), row + 1, lines);
        } else if (stack.getItem() instanceof ArcCutterItem) {
            lines.add(PadWindowText.line(textRow(row), PadWindowText.Tone.TEXT, tr("cuts")));
        } else if (stack.getItem() instanceof ArcCasterItem) {
            lines.add(PadWindowText.line(textRow(row), PadWindowText.Tone.TEXT, tr("damage", Numbers.grouped(Math.round(GearStats.casterDamage(grade))))));
            lines.add(PadWindowText.line(textRow(row + 1), PadWindowText.Tone.TEXT, tr("jumps", Numbers.grouped(GearStats.casterJumps(grade)))));
            lines.add(PadWindowText.line(textRow(row + 2), PadWindowText.Tone.TEXT, tr("reach", Numbers.grouped(GearStats.casterReach(grade)))));
        } else if (gear.takesCrystal()) {
            lines.add(PadWindowText.line(textRow(row), PadWindowText.Tone.TEXT, tr("armour", Numbers.grouped(Math.round(GearStats.armour(grade))))));
            lines.add(PadWindowText.line(textRow(row + 1), PadWindowText.Tone.TEXT, tr("toughness", Numbers.grouped(Math.round(GearStats.toughness(grade))))));
            lines.add(PadWindowText.line(textRow(row + 2), PadWindowText.Tone.TEXT,
                    tr("stands_firm", Numbers.grouped(Math.round(GearStats.standsFirm(grade) * 100)))));
        } else {
            lines.add(PadWindowText.line(textRow(row), PadWindowText.Tone.MUTED, tr("fed")));
        }
        return lines;
    }

    /** What the drill is tuned to, the best first. */
    private static void tuned(Tuning tuning, int row, List<PadWindowText.Line> lines) {
        if (tuning.kinds().isEmpty()) {
            lines.add(PadWindowText.line(textRow(row), PadWindowText.Tone.MUTED, tr("untuned")));
        }
        for (int place = 0; place < Math.min(TUNED_LINES, tuning.kinds().size()); place++) {
            Tuning.Kind kind = tuning.kinds().get(place);
            int percent = TuningDrillItem.gainPermille(kind.cut()) / 10;
            lines.add(PadWindowText.named(textRow(row + place), PadWindowText.Tone.MUTED,
                    BuiltInRegistries.BLOCK.get(kind.block()).getName().getString(), name -> tr("tuned", name, Numbers.grouped(percent))));
        }
    }

    // ---- what a click does

    @Override
    public boolean clickMenuButton(Player player, int id) {
        ItemStack stack = gear();
        if (stack.getItem() instanceof TuningDrillItem && id >= BUTTON_MODE && id < BUTTON_MODE + TuningDrillItem.Mode.values().length) {
            TuningDrillItem.setMode(stack, TuningDrillItem.Mode.values()[id - BUTTON_MODE]);
            return true;
        }
        int place = id - BUTTON_MODULE;
        if (stack.getItem() instanceof ArcSuitItem && hasModule(stack, place)) {
            ArcSuitItem.flip(stack, place);
            return true;
        }
        return false;
    }

    /** A switch is there once there is something to switch. */
    public static boolean hasModule(ItemStack stack, int place) {
        return stack.getItem() instanceof Gear gear && place >= 0 && place < gear.modules().size()
                && !GearPower.in(stack, 1 + place).isEmpty();
    }

    @Override
    public boolean stillValid(Player player) {
        return !gear().isEmpty();
    }

    @Override
    public void broadcastChanges() {
        contents.refreshFromItem();
        super.broadcastChanges();
    }

    @Override
    public void removed(Player player) {
        contents.refreshFromItem();
        super.removed(player);
        contents.writeToItem();
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (LockedSlot.isSwappedAway(clickType, button, gearSlot)) {
            return;
        }
        contents.refreshFromItem();
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (!(index < ownSlots ? moveItemStackTo(stack, ownSlots, slots.size(), true) : moveItemStackTo(stack, 0, ownSlots, false))) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    /** One crystal, or the one module its row is for. */
    private static class GearSlot extends Slot {
        private final Gear gear;

        GearSlot(ItemContents contents, int index, int x, int y, Gear gear) {
            super(contents, index, x, y);
            this.gear = gear;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return gear.slotFor(stack) == getContainerSlot();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
