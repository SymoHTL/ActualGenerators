package dev.symo.actualgenerators.compat.jade;

import java.util.List;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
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
        MachineEnergyStorage buffer = bufferOf(accessor.getTarget());
        if (buffer == null || buffer.capacity() <= 0) {
            return null;
        }
        long held = Math.min(buffer.stored(), buffer.capacity());
        return List.of(new ViewGroup<>(List.of(EnergyView.of(held, buffer.capacity()))));
    }

    @Override
    public List<ClientViewGroup<EnergyView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<CompoundTag>> groups) {
        return ClientViewGroup.map(groups, tag -> EnergyView.read(tag, "FE"), (group, client) -> {
        });
    }

    /** The buffer behind what is looked at: a machine's own, or through an energy hatch its controller's. */
    static @Nullable MachineEnergyStorage bufferOf(Object target) {
        if (target instanceof HatchBlockEntity hatch) {
            if (hatch.kind() != HatchKind.ENERGY) {
                return null;
            }
            MultiblockControllerBlockEntity controller = hatch.controller();
            return controller == null ? null : controller.energyStorage();
        }
        return target instanceof MachineBlockEntity machine ? machine.energyStorage() : null;
    }
}
