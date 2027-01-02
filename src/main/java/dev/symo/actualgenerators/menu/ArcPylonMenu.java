package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.Experience;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** The Arc Pylon's window: what fell in its area, and the experience in its tank, which an empty hand drinks. */
public class ArcPylonMenu extends AreaMachineMenu<ArcPylonBlockEntity> {
    public ArcPylonMenu(int containerId, Inventory playerInventory, ArcPylonBlockEntity machine) {
        this(containerId, playerInventory, machine, new AreaData<>(machine));
    }

    public ArcPylonMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, read(ArcPylonBlockEntity.class, playerInventory, extraData),
                new SimpleContainerData(AREA_DATA_SIZE));
    }

    private ArcPylonMenu(int containerId, Inventory playerInventory, ArcPylonBlockEntity machine, ContainerData data) {
        super(ModMenus.ARC_PYLON.get(), containerId, playerInventory, machine, data);
    }

    @Override
    protected void addMachineSlots() {
        addOutputGrid(8, 23);
    }

    @Override
    protected int machineSlotCount() {
        return machine.outputHandler().getSlots();
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.ARC_PYLON.get();
    }

    @Override
    protected List<Icons.Icon> modeIcons() {
        return List.of(Icons.HOSTILE, Icons.ALL_MOBS, Icons.EVERYTHING, Icons.PLAYERS);
    }

    /** The experience in the tank, in points. */
    public int points() {
        return Experience.pointsIn(tankFluid());
    }

    @Override
    public boolean emptyHandOn(Tank tank) {
        return points() > 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_TANK && getCarried().isEmpty()) {
            return machine.drink(player);
        }
        return super.clickMenuButton(player, id);
    }
}
