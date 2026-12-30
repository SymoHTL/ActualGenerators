package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The Pump's window: its tank, and while it drains a pool the block it leaves in the hole. */
public class PumpMenu extends AreaMachineMenu<PumpBlockEntity> {
    private static final int FILL_SLOT = 0;

    public PumpMenu(int containerId, Inventory playerInventory, PumpBlockEntity machine) {
        this(containerId, playerInventory, machine, new AreaData<>(machine));
    }

    public PumpMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, read(PumpBlockEntity.class, playerInventory, extraData),
                new SimpleContainerData(AREA_DATA_SIZE));
    }

    private PumpMenu(int containerId, Inventory playerInventory, PumpBlockEntity machine, ContainerData data) {
        super(ModMenus.PUMP.get(), containerId, playerInventory, machine, data);
    }

    @Override
    protected void addMachineSlots() {
        addSlot(new WorkSlot(machine.fillHandler(), 0, 8, 41, () -> mode() == PumpBlockEntity.DRAIN));
        // Seen only while something lies in it: the empty buckets of the powder snow it filled holes with.
        addSlot(new WorkSlot(machine.outputHandler(), 0, 8, 59, () -> false));
    }

    @Override
    protected int machineSlotCount() {
        return 2;
    }

    /** Its tank, or the slot of the empty buckets. */
    @Override
    protected String haltWord(Halt why) {
        return why == Halt.NO_ROOM && machine.outputHandler().insertItem(0, new ItemStack(Items.BUCKET), true).isEmpty()
                ? "tank" : super.haltWord(why);
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.PUMP.get();
    }

    @Override
    public boolean hasProgressArrow() {
        return true;
    }

    @Override
    protected List<Icons.Icon> modeIcons() {
        return List.of(Icons.ENDLESS, Icons.DRAIN);
    }

    @Override
    @Nullable
    public Hint hint(Slot slot) {
        return slot.index == FILL_SLOT
                ? new Hint(Items.COBBLESTONE.getDefaultInstance(), Component.translatable("gui.actualgenerators.pump.fill"))
                : null;
    }

    @Override
    public List<Component> readoutLines() {
        return List.of(areaLine(), Component.empty(), drawLine());
    }

    @Override
    public MachineLayout.Box progressBox() {
        return MachineLayout.progressInTheMiddleRow(30, 110);
    }
}
