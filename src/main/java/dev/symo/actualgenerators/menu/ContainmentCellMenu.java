package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.hole.ContainmentCellBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * The window of a Containment Cell: how large its black hole is, in the gauge and in a line, the signal its hatches give for that, how long
 * its power lasts with none coming, that the hatches never stop feeding it, and below, as everywhere, what is wrong.
 */
public class ContainmentCellMenu extends MultiblockControllerMenu<ContainmentCellBlockEntity> {
    /** In tenths of a per cent; nought for no hole at all. */
    public static final int DATA_HOLE_SIZE = MULTIBLOCK_DATA_SIZE;
    public static final int DATA_SIGNAL = MULTIBLOCK_DATA_SIZE + 1;
    public static final int DATA_SIZE = MULTIBLOCK_DATA_SIZE + 2;

    /** Server side: reads live values straight off the machine. */
    public ContainmentCellMenu(int containerId, Inventory playerInventory, ContainmentCellBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public ContainmentCellMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, ContainmentCellBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private ContainmentCellMenu(int containerId, Inventory playerInventory, ContainmentCellBlockEntity machine, ContainerData data) {
        super(ModMenus.CONTAINMENT_CELL.get(), containerId, playerInventory, machine, data);
    }

    @Override
    public boolean hasGauge() {
        return true;
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.CONTAINMENT_CELL.get();
    }

    /** How large the hole is, in tenths of a per cent. */
    public int holeTenths() {
        return data.get(DATA_HOLE_SIZE);
    }

    public int signal() {
        return data.get(DATA_SIGNAL);
    }

    public static Component sizeLine(int tenths) {
        return Component.translatable("gui.actualgenerators.black_hole.size", Numbers.tenths(tenths));
    }

    public static Component signalLine(int signal) {
        return Component.translatable("gui.actualgenerators.black_hole.signal", Numbers.grouped(signal));
    }

    /** What a player has to know before a pipe is put to a hatch: nothing ends the feeding but the supply. */
    public static Component feedingLine() {
        return Component.translatable("gui.actualgenerators.containment_cell.feeding").withStyle(style -> style.withColor(WindowColours.rgb(WindowColours.WAITS)));
    }

    @Override
    public List<Component> readoutLines() {
        if (holeTenths() <= 0) {
            return List.of(Component.translatable("gui.actualgenerators.containment_cell.empty"));
        }
        return List.of(
                sizeLine(holeTenths()),
                signalLine(signal()),
                Component.translatable("gui.actualgenerators.containment_cell.lasts", timeLeft(ticksLeft())),
                feedingLine());
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MultiblockData<ContainmentCellBlockEntity> {
        MachineData(ContainmentCellBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int own(int index) {
            return switch (index) {
                case DATA_HOLE_SIZE -> machine.holeTenths();
                case DATA_SIGNAL -> machine.signal();
                default -> 0;
            };
        }
    }
}
