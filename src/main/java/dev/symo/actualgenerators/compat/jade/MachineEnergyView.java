package dev.symo.actualgenerators.compat.jade;

import dev.symo.actualgenerators.storage.StorageRing;
import java.util.List;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.MachineSummary;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.Accessor;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.EnergyView;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;

/**
 * The real figures of a buffer for Jade's energy bar.
 *
 * <p>A controller's buffer is a long -- ten netherite hatches lend it eighty billion -- and the
 * FE capability Jade reads by itself is an int, so the bar it drew from that read "full" from
 * two billion up. This is asked before Jade's own provider (a lower priority runs first) and
 * answers with the buffer itself: a machine's, or for an energy hatch its controller's. Any
 * other hatch, and a machine with no buffer, answers nothing and Jade goes on to its own.
 */
public final class MachineEnergyView
        implements IServerExtensionProvider<CompoundTag>, IClientExtensionProvider<CompoundTag, EnergyView> {
    public static final MachineEnergyView INSTANCE = new MachineEnergyView();

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "energy");

    private MachineEnergyView() {
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public @Nullable List<ViewGroup<CompoundTag>> getGroups(Accessor<?> accessor) {
        MachineEnergyStorage buffer = MachineSummary.bufferOf(accessor.getTarget());
        if (buffer == null || buffer.capacity() <= 0) {
            return null;
        }
        long held = Math.min(buffer.stored(), buffer.capacity());
        return List.of(new ViewGroup<>(List.of(EnergyView.of(held, buffer.capacity()))));
    }

    @Override
    public List<ClientViewGroup<EnergyView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<CompoundTag>> groups) {
        return ClientViewGroup.map(groups, tag -> {
            EnergyView view = EnergyView.read(tag, "FE");
            if (view != null && tag.getLong("Capacity") == Long.MAX_VALUE) {
                view.max = StorageRing.tooMuch().getString();
            }
            return view;
        }, (group, client) -> {
        });
    }
}
