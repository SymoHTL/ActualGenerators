package dev.symo.actualgenerators.menu;

import net.minecraft.network.chat.Component;
import java.util.List;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.Block;

public class EnchantmentCombustorMenu extends InOutMachineMenu<EnchantmentCombustorBlockEntity> {
    /** Enchantment levels left on the loaded item. */
    public static final int DATA_LEVELS = IN_OUT_DATA_SIZE;
    public static final int DATA_SIZE = IN_OUT_DATA_SIZE + 1;

    /** Server side: reads live values straight off the machine. */
    public EnchantmentCombustorMenu(int containerId,
                                    Inventory playerInventory,
                                    EnchantmentCombustorBlockEntity machine) {
        this(containerId, playerInventory, machine, new MachineData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public EnchantmentCombustorMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, EnchantmentCombustorBlockEntity.class),
                new SimpleContainerData(DATA_SIZE));
    }

    private EnchantmentCombustorMenu(int containerId,
                                     Inventory playerInventory,
                                     EnchantmentCombustorBlockEntity machine,
                                     ContainerData data) {
        super(ModMenus.ENCHANTMENT_COMBUSTOR.get(), containerId, playerInventory, machine, data);
    }

    @Override
    protected Block machineBlock() {
        return ModBlocks.ENCHANTMENT_COMBUSTOR.get();
    }

    @Override
    public boolean arrowOpensRecipes() {
        return true;
    }

    public int loadedLevels() {
        return data.get(DATA_LEVELS);
    }

    public int energyPerTick() {
        return energyRate();
    }

    /** Live view of the machine, read by the server and mirrored to the client each tick. */
    private static class MachineData extends MachineMenu.MachineData<EnchantmentCombustorBlockEntity> {
        MachineData(EnchantmentCombustorBlockEntity machine) {
            super(machine, DATA_SIZE);
        }

        @Override
        protected int extra(int index) {
            return switch (index) {
                case DATA_PROGRESS_PERMILLE -> permille(machine.progressFraction());
                case DATA_LEVELS -> machine.loadedLevels();
                default -> 0;
            };
        }
    }

    /** Its input and output sit where the readout column would be, so the lines go under them. */
    @Override
    public MachineLayout.Box readoutBox(int line) {
        return MachineLayout.belowSlots(line);
    }

    @Override
    public int readoutLineCount() {
        return 2;
    }

    @Override
    public List<Component> readoutLines() {
        return List.of(
                Component.translatable("gui.actualgenerators.levels", Numbers.grouped(loadedLevels())),
                Component.translatable("gui.actualgenerators.output", TextWidth.number(energyPerTick())));
    }

    /** Paid in FE: what running hot costs it is yield, not power. */
    @Override
    public boolean isGenerator() {
        return true;
    }
}
