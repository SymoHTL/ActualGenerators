package dev.symo.actualgenerators.compat.refinedstorage;

import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.energy.EnergyNetworkComponent;
import com.refinedmods.refinedstorage.api.network.node.GraphNetworkComponent;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.security.SecurityHelper;
import com.refinedmods.refinedstorage.common.api.storage.PlayerActor;
import com.refinedmods.refinedstorage.common.api.support.network.item.NetworkItemPlayerValidator;
import com.refinedmods.refinedstorage.common.api.support.network.item.NetworkItemTargetBlockEntity;
import com.refinedmods.refinedstorage.common.security.BuiltinPermission;
import dev.symo.actualgenerators.logistics.LinkedSystems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * A Config Card used on a block of a Refined Storage network is linked to it, as that mod's wireless grids are, and reaches it
 * from where they would: within the range of a Wireless Transmitter of it that is on. Who may put in and take out is the
 * network's to say.
 */
final class NetworkCardLinks implements LinkedSystems.Kind {
    static final String ID = "refinedstorage";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean linksAt(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof NetworkItemTargetBlockEntity;
    }

    @Override
    public LinkedSystems.Answer reach(ServerPlayer player, ServerLevel level, BlockPos at) {
        Network network = level.getBlockEntity(at) instanceof NetworkItemTargetBlockEntity target ? target.getNetworkForItem() : null;
        if (network == null) {
            return LinkedSystems.Answer.no(LinkedSystems.Reach.GONE);
        }
        if (!hasPower(network)) {
            return LinkedSystems.Answer.no(LinkedSystems.Reach.OFF);
        }
        NetworkItemPlayerValidator.PlayerCoordinates here = new NetworkItemPlayerValidator.PlayerCoordinates(player.level().dimension(), player.position());
        if (network.getComponent(GraphNetworkComponent.class).getContainers(NetworkItemPlayerValidator.class).stream().noneMatch(near -> near.isValid(here))) {
            return LinkedSystems.Answer.no(LinkedSystems.Reach.TOO_FAR);
        }
        if (!SecurityHelper.isAllowed(player, BuiltinPermission.EXTRACT, network)) {
            return LinkedSystems.Answer.no(LinkedSystems.Reach.NOT_YOURS);
        }
        boolean takes = SecurityHelper.isAllowed(player, BuiltinPermission.INSERT, network);
        return new LinkedSystems.Answer(LinkedSystems.Reach.FINE,
                new RefinedStorageCompat.Storage(() -> hasPower(network) ? network : null, level, new PlayerActor(player), takes));
    }

    private static boolean hasPower(Network network) {
        return !RefinedStorageApi.INSTANCE.isEnergyRequired() || network.getComponent(EnergyNetworkComponent.class).getStored() > 0;
    }
}
