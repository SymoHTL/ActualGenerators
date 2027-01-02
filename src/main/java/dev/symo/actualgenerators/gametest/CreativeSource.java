package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * FE without end, for a build of the showroom that takes more than any generator of the mod makes. A command block gives it to
 * whatever asks; a sign beside it says so. Only a development run has this: neither this class nor what it registers is in the jar.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class CreativeSource {
    static final Block BLOCK = Blocks.COMMAND_BLOCK;

    private static final IEnergyStorage ENDLESS = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int most, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int most, boolean simulate) {
            return Math.max(0, most);
        }

        @Override
        public int getEnergyStored() {
            return Integer.MAX_VALUE;
        }

        @Override
        public int getMaxEnergyStored() {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    };

    private CreativeSource() {
    }

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        if (!FMLEnvironment.production) {
            event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, blockEntity, side) -> ENDLESS, BLOCK);
        }
    }
}
