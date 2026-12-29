package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.item.CarriedClock;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.menu.GearMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The Uplink Module at work: the tool in a hand charges itself out of the Energy Injectors of its player's own
 * networks while the player stands where their pads would reach ({@link LinkNetworkManager#injectorsFor}).
 *
 * <p>It goes as the Flux Coupler does: one pass every {@link FluxCouplerItem#intervalTicks} with the whole interval's worth, at the
 * pace of the crystal in the tool. What is taken out of a buffer is in the crystal, to the FE: moving energy costs nothing. The
 * largest crystal takes more in a pass than an injector holds, so each keeps a share of its buffer for the pads
 * ({@link GearStats#uplinkLeaves}). A tool that is full asks for no network.
 */
public final class Uplink {
    /** What a pass came to, as the tool's window says it. */
    public enum State {
        /** Nothing to say: no Uplink that works in it. */
        NOTHING,
        CHARGING,
        FULL,
        /** No injector of a network of the player's reaches this place. */
        OUT_OF_RANGE,
        /** There is one, and it has no more than it keeps for its pads. */
        LOW;

        private static final State[] ALL = values();

        public static State byOrdinal(int ordinal) {
            return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : NOTHING;
        }
    }

    private Uplink() {
    }

    /** Every tick of a tool in an inventory: a number looked at, and a pass when its turn has come and it is in a hand. */
    static void tick(ServerPlayer player, ItemStack tool) {
        // Told apart by the player, so that not everybody's falls on one tick.
        if ((CarriedClock.now(player) + player.getId()) % FluxCouplerItem.intervalTicks() != 0
                || player.getMainHandItem() != tool && player.getOffhandItem() != tool || player.isSpectator()) {
            return;
        }
        State state = pass(player, tool, false);
        if (player.containerMenu instanceof GearMenu window && window.gear() == tool) {
            window.uplinkDid(state);
        }
    }

    /** What a pass would come to now, with nothing moved. */
    public static State look(ServerPlayer player, ItemStack tool) {
        return pass(player, tool, true);
    }

    private static State pass(ServerPlayer player, ItemStack tool, boolean simulate) {
        if (tool.getCount() != 1 || !GearModules.isOn(tool, GearModule.UPLINK)) {
            return State.NOTHING;
        }
        long room = GearPower.capacity(tool) - GearPower.energy(tool);
        if (room <= 0) {
            return State.FULL;
        }
        List<EnergyInjectorBlockEntity> injectors = LinkNetworkManager.get(player.server).injectorsFor(player);
        if (injectors.isEmpty()) {
            return State.OUT_OF_RANGE;
        }
        long left = Math.min(room, (long) FluxCrystalItem.transferRate(GearPower.crystal(tool)) * FluxCouplerItem.intervalTicks());
        long got = 0;
        for (EnergyInjectorBlockEntity injector : injectors) {
            long gives = Math.min(left - got, spare(injector.energyStorage()));
            if (gives > 0 && !simulate) {
                gives = injector.energyStorage().consume(gives);
                injector.paid(gives);
            }
            got += Math.max(0, gives);
        }
        if (!simulate) {
            GearPower.charge(tool, got);
        }
        return got > 0 ? State.CHARGING : State.LOW;
    }

    /** What an injector holds beyond the share it keeps for the pads of its network. */
    private static long spare(MachineEnergyStorage buffer) {
        int leaves = GearStats.uplinkLeaves();
        // In two parts: a buffer can be as large as a number gets.
        return buffer.stored() - buffer.capacity() / 100 * leaves - buffer.capacity() % 100 * leaves / 100;
    }
}
