package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedPlace;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.stats.CountedBlock;
import dev.symo.actualgenerators.stats.Ledger;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** What an open statistics window is about, on the server: a pad network, or one block that counts for itself. */
sealed interface StatisticsSource {
    /** What is counted of it, and goes on being counted; null for one that is gone. */
    @Nullable Ledger watch();

    /** Whether the player may go on looking. */
    boolean isOpenTo(Player player);

    /** The colour its own window has. */
    int accent();

    /**
     * @param place the pad or the injector the player stands by; null with the Linking Tool, which opens it from anywhere
     */
    record OfNetwork(LinkNetworkManager manager, UUID network, @Nullable LinkedPlace place) implements StatisticsSource {
        @Override
        public @Nullable Ledger watch() {
            return manager.watch(network);
        }

        @Override
        public int accent() {
            return Accents.PADS;
        }

        /** As the overview has it: the network may still be used, and what the window was opened at still stands by the player. */
        @Override
        public boolean isOpenTo(Player player) {
            return manager.canAccess(network, player) && (place == null || place.isBy(player));
        }
    }

    record OfBlock(MachineBlockEntity machine, CountedBlock counted) implements StatisticsSource {
        @Override
        public @Nullable Ledger watch() {
            return !machine.isRemoved() && machine.getLevel() instanceof ServerLevel level ? counted.watch(level) : null;
        }

        @Override
        public int accent() {
            return Accents.of(machine.getBlockState().getBlock());
        }

        /** As its own window has it. */
        @Override
        public boolean isOpenTo(Player player) {
            int reach = machine instanceof MultiblockControllerBlockEntity controller ? controller.reach() : 0;
            return !machine.isRemoved() && player.level() == machine.getLevel() && machine.mayBeSetBy(player)
                    && player.canInteractWithBlock(machine.getBlockPos(), 4.0 + reach);
        }
    }
}
