package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.AmountExpression;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.PadWindowText.Align;
import dev.symo.actualgenerators.menu.PadWindowText.Line;
import dev.symo.actualgenerators.menu.PadWindowText.Tone;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

/**
 * The window of a Void Add-on: two rows, one of them lit, for when it destroys what comes in, the number of the second to be
 * typed, and the slot for a Filter that says which kinds it may destroy at all.
 */
public class VoidAddOnMenu extends AddOnMenu {
    private static final int DATA_ABOVE = ADD_ON_DATA_SIZE;
    /** A long, four slots. */
    private static final int DATA_KEEP = ADD_ON_DATA_SIZE + 1;
    private static final int DATA_SIZE = ADD_ON_DATA_SIZE + 5;

    /** Destroys what there is no room for. */
    public static final int BUTTON_WHEN_FULL = 0;
    /** Destroys what comes above the number. */
    public static final int BUTTON_ABOVE = 1;

    public static final MachineLayout.Box WHEN_FULL = new MachineLayout.Box("when full", 8, 23, 160, 16);
    public static final MachineLayout.Box ABOVE = new MachineLayout.Box("above", 8, 41, 160, 16);
    /** The number in the second row, clicked to type another. */
    public static final MachineLayout.Box NUMBER = new MachineLayout.Box("number", 48, 43, 68, 12);
    private static final MachineLayout.Box DOES = new MachineLayout.Box("what it does", MachineLayout.TEXT_X, 62, 158, MachineLayout.LINE_HEIGHT);
    private static final MachineLayout.Box LETS = new MachineLayout.Box("which kinds", MachineLayout.TEXT_X, 81, 138, MachineLayout.LINE_HEIGHT);
    public static final MachineLayout.Box FILTER_SLOT = HatchMenu.FILTER_SLOT;
    private static final int FILTER = 0;

    /** Server side: reads the add-on itself. */
    public VoidAddOnMenu(int containerId, Inventory playerInventory, StoreAddOnBlockEntity addOn) {
        this(containerId, playerInventory, addOn, new AddOnData(addOn, DATA_SIZE) {
            @Override
            protected int own(StoreBlockEntity store, int index) {
                return index == DATA_ABOVE ? this.addOn.isAbove() ? 1 : 0 : piece(this.addOn.keep(store), index - DATA_KEEP);
            }
        });
    }

    /** Client side: values arrive through the container data sync. */
    public VoidAddOnMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, buffer, StoreAddOnBlockEntity.class), new SimpleContainerData(DATA_SIZE));
    }

    private VoidAddOnMenu(int containerId, Inventory playerInventory, StoreAddOnBlockEntity addOn, ContainerData data) {
        super(ModMenus.VOID_ADD_ON.get(), containerId, addOn, data);
        addSlot(new HatchMenu.FilterSlot(addOn.filter(), FILTER_SLOT.x() + 1, FILTER_SLOT.y() + 1));
        addPlayerSlots(playerInventory);
    }

    // ------------------------------------------------------------------ what it is set to

    /** Whether it destroys what comes above the number, and not only what has no room. */
    public boolean isAbove() {
        return data.get(DATA_ABOVE) != 0;
    }

    /** How many of each kind stay, items or mB. */
    public long keep() {
        return whole(DATA_KEEP);
    }

    private boolean isOfATank() {
        return controllerBlock() == ModBlocks.STRATUM_TANK.get();
    }

    /** What a text in the number's box sets, or nothing where it is no number from one up. In a tank it is read as an amount of fluid, "4B" included. */
    public OptionalLong typed(String text) {
        OptionalLong number = AmountExpression.parse(text, isOfATank() ? TransferKind.FLUID : TransferKind.ITEM);
        return number.isPresent() && number.getAsLong() < 1 ? OptionalLong.empty() : number;
    }

    /** The server's half of a typed number: who sets one wants it. */
    public void setKeep(long keep) {
        addOn.setKeep(keep);
        addOn.setAbove(true);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_WHEN_FULL || id == BUTTON_ABOVE) {
            addOn.setAbove(id == BUTTON_ABOVE);
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    // ------------------------------------------------------------------ the window

    @Override
    public int width() {
        return MachineLayout.WIDTH;
    }

    @Override
    public int height() {
        return MachineLayout.HEIGHT;
    }

    @Override
    protected List<MachineLayout.Box> boxes() {
        return List.of(WHEN_FULL, ABOVE, NUMBER, FILTER_SLOT);
    }

    @Override
    public List<Line> lines() {
        List<Line> lines = new ArrayList<>();
        lines.add(PadWindowText.line(PadWindowText.part(WHEN_FULL, "word", 5, 4, 150, 8), Tone.LIGHT, Component.translatable("gui.actualgenerators.void_add_on.full")));
        lines.add(PadWindowText.line(PadWindowText.part(ABOVE, "word", 5, 4, 33, 8), Tone.LIGHT, Component.translatable("gui.actualgenerators.void_add_on.above")));
        lines.add(numberLine());
        lines.add(PadWindowText.line(PadWindowText.part(ABOVE, "each", 112, 4, 46, 8), Tone.LIGHT, Component.translatable("gui.actualgenerators.void_add_on.each")));
        lines.add(PadWindowText.line(DOES, Tone.MUTED, Component.translatable("gui.actualgenerators.void_add_on.does." + (isAbove() ? "above" : "full"))));
        lines.add(PadWindowText.line(LETS, Tone.MUTED, letsLine()));
        return lines;
    }

    /** The number as it stands in its box: whole while it has room there. */
    public Line numberLine() {
        MachineLayout.Box box = PadWindowText.part(NUMBER, "text", 3, 2, NUMBER.width() - 6, 8);
        return PadWindowText.aligned(box, Align.CENTRE, 0, Tone.LIGHT, isOfATank()
                ? new Component[]{Component.literal(keep() < FROM_GIGA * 1_000 ? PadWindowText.buckets(keep()) : giga(keep() / 1_000) + " B")}
                : new Component[]{Component.literal(Numbers.grouped(keep())), Component.literal(keep() < FROM_GIGA ? PadWindowText.compact(keep()) : giga(keep()))});
    }

    /** From here on the short form would be "1T", and typed a T is a tick. */
    private static final long FROM_GIGA = 999_500_000_000L;

    private static String giga(long amount) {
        return Numbers.grouped(Math.round(amount / 1e9)) + "G";
    }

    private Component letsLine() {
        List<FilterContents.Entry> named = FilterItem.contents(slots.get(FILTER).getItem()).entries().stream()
                .filter(entry -> entry.on(PadAction.IN) && entry.isAbout(isOfATank() ? TransferKind.FLUID : TransferKind.ITEM)).toList();
        if (named.isEmpty()) {
            return Component.translatable("gui.actualgenerators.void_add_on.lets.all");
        }
        FilterContents.Entry first = named.getFirst();
        return named.size() == 1 && !first.blacklist() && !first.isGroup()
                ? Component.translatable("gui.actualgenerators.hatch.filter.only", first.pictureName())
                : Component.translatable("gui.actualgenerators.hatch.filter.listed");
    }

    // ------------------------------------------------------------------ its slots

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (!BlockSlot.clickedPastAStack(this, slotId, button, type, player)) {
            super.clicked(slotId, button, type, player);
        }
    }

    /** A double click leaves the Filter where it works. */
    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof HatchMenu.FilterSlot) && super.canTakeItemForPickAll(stack, slot);
    }

    /** A Filter goes into its slot, and out of it into the inventory. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index == FILTER) {
            moveItemStackTo(stack, FILTER + 1, slots.size(), true);
        } else if (stack.getItem() instanceof FilterItem) {
            moveItemStackTo(stack, FILTER, FILTER + 1, false);
        }
        return original.isEmpty() ? ItemStack.EMPTY : BlockSlot.movedByAShiftClick(slot, stack, original);
    }
}
