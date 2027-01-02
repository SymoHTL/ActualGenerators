package dev.symo.actualgenerators.compat.ae2;

import appeng.api.features.GridLinkables;
import appeng.api.features.IGridLinkableHandler;
import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.util.DimensionalBlockPos;
import dev.symo.actualgenerators.logistics.CardLink;
import dev.symo.actualgenerators.logistics.LinkedSystems;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A Config Card in the link slot of a Wireless Access Point is linked to its ME system, as AE2's own wireless terminals are, and
 * reaches it from where they would: within the range of any access point of that system that is on.
 */
final class MeCardLinks implements LinkedSystems.Kind, IGridLinkableHandler {
    static final String ID = "ae2";

    static void init() {
        MeCardLinks links = new MeCardLinks();
        GridLinkables.register(ModItems.CONFIG_CARD.get(), links);
        LinkedSystems.ask(links);
    }

    @Override
    public boolean canLink(ItemStack card) {
        return true;
    }

    @Override
    public void link(ItemStack card, GlobalPos accessPoint) {
        card.set(ModDataComponents.CARD_LINK.get(), new CardLink(ID, accessPoint));
    }

    @Override
    public void unlink(ItemStack card) {
        card.remove(ModDataComponents.CARD_LINK.get());
    }

    @Override
    public String id() {
        return ID;
    }

    /** The access point has a slot for it. */
    @Override
    public boolean linksAt(Level level, BlockPos pos) {
        return false;
    }

    @Override
    public LinkedSystems.Answer reach(ServerPlayer player, ServerLevel level, BlockPos at) {
        IGrid grid = level.getBlockEntity(at) instanceof IWirelessAccessPoint point ? point.getGrid() : null;
        if (grid == null) {
            return LinkedSystems.Answer.no(LinkedSystems.Reach.GONE);
        }
        if (!grid.getEnergyService().isNetworkPowered()) {
            return LinkedSystems.Answer.no(LinkedSystems.Reach.OFF);
        }
        for (Class<?> kind : grid.getMachineClasses()) {
            if (IWirelessAccessPoint.class.isAssignableFrom(kind)) {
                for (Object machine : grid.getMachines(kind)) {
                    IWirelessAccessPoint near = (IWirelessAccessPoint) machine;
                    if (near.isActive() && reaches(near, player)) {
                        return new LinkedSystems.Answer(LinkedSystems.Reach.FINE,
                                new MeSystems.Me(() -> near.isActive() ? near.getGrid() : null, level, IActionSource.ofPlayer(player, near)));
                    }
                }
            }
        }
        return LinkedSystems.Answer.no(LinkedSystems.Reach.TOO_FAR);
    }

    private static boolean reaches(IWirelessAccessPoint point, ServerPlayer player) {
        DimensionalBlockPos place = point.getLocation();
        BlockPos at = place.getPos();
        return place.getLevel() == player.level() && player.distanceToSqr(at.getX(), at.getY(), at.getZ()) < point.getRange() * point.getRange();
    }
}
