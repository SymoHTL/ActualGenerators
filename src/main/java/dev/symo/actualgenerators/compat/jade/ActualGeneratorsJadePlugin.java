package dev.symo.actualgenerators.compat.jade;

import dev.symo.actualgenerators.hole.BlackHoleEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.storage.StoreAddOnBlock;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Puts what a machine is doing into the Jade tooltip, so a base can be read without opening nine
 * windows.
 *
 * <p>The energy bar is Jade's own; only the numbers behind it are ours ({@link
 * MachineEnergyView}), because the capability Jade would read them from is an int and a
 * controller's buffer is not. The same goes for a Stratum Tank's fluids ({@link TankFluidView}).
 *
 * <p>Loaded by Jade itself, so nothing here runs when Jade is absent.
 */
@WailaPlugin
public class ActualGeneratorsJadePlugin implements IWailaPlugin {

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(MachineStatusProvider.INSTANCE, MachineBlockEntity.class);
        registration.registerBlockDataProvider(HatchStatusProvider.INSTANCE, HatchBlockEntity.class);
        registration.registerBlockDataProvider(LogicPadStatusProvider.INSTANCE, LogicPadBlockEntity.class);
        registration.registerBlockDataProvider(AddOnStatusProvider.INSTANCE, StoreAddOnBlockEntity.class);
        // Hatches are machines now, so the one registration covers them; a second would draw the bar twice.
        registration.registerEnergyStorage(MachineEnergyView.INSTANCE, MachineBlockEntity.class);
        registration.registerFluidStorage(TankFluidView.INSTANCE, MachineBlockEntity.class);
        registration.registerItemStorage(DepotItemView.INSTANCE, MachineBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(MachineStatusProvider.INSTANCE, MachineBlock.class);
        registration.registerBlockComponent(HatchStatusProvider.INSTANCE, HatchBlock.class);
        registration.registerBlockComponent(LogicPadStatusProvider.INSTANCE, LogicPadBlock.class);
        registration.registerEntityComponent(BlackHoleProvider.INSTANCE, BlackHoleEntity.class);
        registration.registerBlockComponent(AddOnStatusProvider.INSTANCE, StoreAddOnBlock.class);
        registration.registerEnergyStorageClient(MachineEnergyView.INSTANCE);
        registration.registerFluidStorageClient(TankFluidView.INSTANCE);
        registration.registerItemStorageClient(DepotItemView.INSTANCE);
        // The upper half of a machine two blocks tall has nothing to say of its own.
        registration.addRayTraceCallback((hit, accessor, original) -> accessor instanceof BlockAccessor block
                ? atItsMainBlock(registration, block) : accessor);
    }

    private static Accessor<?> atItsMainBlock(IWailaClientRegistration registration, BlockAccessor looked) {
        BlockPos main = MachineBlock.mainPosOf(looked.getBlockState(), looked.getPosition());
        BlockState there = looked.getLevel().getBlockState(main);
        if (main.equals(looked.getPosition()) || !there.is(looked.getBlock())) {
            return looked;
        }
        BlockEntity machine = looked.getLevel().getBlockEntity(main);
        return registration.blockAccessor().from(looked).hit(looked.getHitResult().withPosition(main))
                .blockState(there).blockEntity(machine).build();
    }
}
