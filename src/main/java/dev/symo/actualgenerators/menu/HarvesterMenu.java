package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** The Harvester's window: what it cut, and nothing to set but the area. */
public class HarvesterMenu extends AreaMachineMenu<HarvesterBlockEntity> {
    /** Two names with their numbers under them, one pair over the bar and one under it. */
    private static final int[] LINES_Y = {25, 36, 70, 81};

    public HarvesterMenu(int containerId, Inventory playerInventory, HarvesterBlockEntity machine) {
        this(containerId, playerInventory, machine, new AreaData<>(machine));
    }

    public HarvesterMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, read(HarvesterBlockEntity.class, playerInventory, extraData),
                new SimpleContainerData(AREA_DATA_SIZE));
    }

    private HarvesterMenu(int containerId, Inventory playerInventory, HarvesterBlockEntity machine, ContainerData data) {
        super(ModMenus.HARVESTER.get(), containerId, playerInventory, machine, data);
    }

    @Override
    protected void addMachineSlots() {
        addOutputGrid(80, 23);
    }

    @Override
    protected int machineSlotCount() {
        return machine.outputHandler().getSlots();
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.HARVESTER.get();
    }

    @Override
    public boolean hasProgressArrow() {
        return true;
    }

    @Override
    public List<Component> readoutLines() {
        return List.of(named("area"), Component.literal(lengths(area())),
                named("draw"), Component.translatable("gui.actualgenerators.draw.number", draws()));
    }

    @Override
    protected int[] lineTops() {
        return LINES_Y;
    }

    @Override
    public MachineLayout.Box progressBox() {
        return MachineLayout.progressBesideFourRows(8, 75);
    }
}
