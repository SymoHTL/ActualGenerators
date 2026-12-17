package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

import dev.symo.actualgenerators.generator.GeothermalTapBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * A generator with nothing to put in it: the pocket in a gauge and the depth in a line; the
 * corium is in the fluid output hatches, each with a window of its own. Before the box stands,
 * the preview row along the bottom; once it does, the warm-up ramp in the same place.
 */
public class GeothermalTapMenu extends MultiblockControllerMenu<GeothermalTapBlockEntity> {
    /** How much of the chunk's pocket is left, in thousandths. */
    public static final int DATA_POCKET_PERMILLE = MULTIBLOCK_DATA_SIZE;
    /** How much of the rating this depth is worth, in thousandths. */
    public static final int DATA_DEPTH_PERMILLE = MULTIBLOCK_DATA_SIZE + 1;
    public static final int DATA_SIZE = MULTIBLOCK_DATA_SIZE + 2;

    /** Server side: reads live values straight off the machine. */
    public GeothermalTapMenu(int containerId, Inventory playerInventory, GeothermalTapBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public GeothermalTapMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, readMachine(playerInventory, extraData.readBlockPos()),
                new SimpleContainerData(DATA_SIZE));
    }

    private GeothermalTapMenu(int containerId,
                              Inventory playerInventory,
                              GeothermalTapBlockEntity machine,
                              ContainerData data) {
        super(ModMenus.GEOTHERMAL_TAP.get(), containerId, playerInventory, machine, data);
    }

    private static GeothermalTapBlockEntity readMachine(Inventory playerInventory, BlockPos pos) {
        if (playerInventory.player.level().getBlockEntity(pos) instanceof GeothermalTapBlockEntity tap) {
            return tap;
        }
        throw new IllegalStateException("no geothermal tap at " + pos);
    }

    @Override
    protected void addMachineSlots() {
        // Nothing goes in; the heat is under the box.
    }

    @Override
    protected int machineSlotCount() {
        return 0;
    }

    @Override
    public boolean hasGauge() {
        return true;
    }

    /** Nothing warms up before there is a bore; until then the preview row stands where the ramp goes. */
    @Override
    public boolean hasRamp() {
        return machine.isFormed();
    }

    @Override
    public List<MachineLayout.Box> extraChrome() {
        return machine.isFormed() ? List.of() : super.extraChrome();
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.GEOTHERMAL_TAP.get();
    }

    public int pocketPermille() {
        return data.get(DATA_POCKET_PERMILLE);
    }

    public int depthPermille() {
        return data.get(DATA_DEPTH_PERMILLE);
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MachineMenu.MachineData<GeothermalTapBlockEntity> {
        MachineData(GeothermalTapBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int extra(int index) {
            int preview = previewData(machine, index);
            if (preview >= 0) {
                return preview;
            }
            return switch (index) {
                case DATA_POCKET_PERMILLE -> machine.pocketCapacity() <= 0
                        ? 0
                        : (int) (machine.pocketRemaining() * PERMILLE / machine.pocketCapacity());
                case DATA_DEPTH_PERMILLE -> permille(machine.depthFactor());
                default -> 0;
            };
        }
    }

    @Override
    public List<Component> readoutLines() {
        MultiblockControllerBlockEntity.Structure structure = structure();
        if (structure == null) {
            return unformedLines();
        }
        int pocket = pocketPermille();
        int depth = depthPermille();
        int rate = energyRate();
        return List.of(
                pocket > 0
                        ? Component.translatable("gui.actualgenerators.pocket", (pocket + 5) / 10)
                        : Component.translatable("gui.actualgenerators.pocket.none")
                                .withStyle(ChatFormatting.DARK_RED),
                depth > 0
                        ? Component.translatable("gui.actualgenerators.tap.box", structure.describe(), (depth + 5) / 10)
                        : Component.translatable("gui.actualgenerators.depth_factor.none")
                                .withStyle(ChatFormatting.DARK_RED),
                rate > 0
                        ? Component.translatable("gui.actualgenerators.rate.generating", TextWidth.number(rate))
                        : Component.translatable("gui.actualgenerators.rate.idle"));
    }

    /** Paid in FE: what running hot costs it is yield, not power. */
    @Override
    public boolean isGenerator() {
        return true;
    }
}
