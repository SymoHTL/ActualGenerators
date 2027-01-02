package dev.symo.actualgenerators.compat.jade;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineSummary;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.Accessor;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.FluidView;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;

import java.util.List;

/**
 * The real figures of a Stratum Tank for Jade's fluid bars, at its controller and at its fluid
 * hatches: the capability Jade reads by itself counts in an int, which ends at 2.1 million buckets.
 * What else holds a fluid answers nothing here, and Jade goes on to its own ({@link MachineEnergyView}
 * does the same for energy).
 */
public final class TankFluidView
        implements IServerExtensionProvider<CompoundTag>, IClientExtensionProvider<CompoundTag, FluidView> {
    public static final TankFluidView INSTANCE = new TankFluidView();

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "fluid");

    private TankFluidView() {
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public @Nullable List<ViewGroup<CompoundTag>> getGroups(Accessor<?> accessor) {
        List<MachineSummary.Fill> fills = MachineSummary.fillsOf(accessor.getTarget());
        return fills.isEmpty() ? null : List.of(new ViewGroup<>(fills.stream().map(TankFluidView::written).toList()));
    }

    private static CompoundTag written(MachineSummary.Fill fill) {
        JadeFluidObject fluid = fill.layer().isEmpty() ? JadeFluidObject.empty()
                : JadeFluidObject.of(fill.layer().fluid().getFluid(), fill.layer().amount(), fill.layer().fluid().getComponentsPatch());
        return FluidView.writeDefault(fluid, fill.most());
    }

    @Override
    public List<ClientViewGroup<FluidView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<CompoundTag>> groups) {
        return ClientViewGroup.map(groups, tag -> {
            FluidView view = FluidView.readDefault(tag);
            if (view != null && StratumTankBlockEntity.isBeyondCounting(tag.getLong("capacity"))) {
                view.max = StorageRing.tooMuch().getString();
            }
            return view;
        }, (group, client) -> {
        });
    }
}
