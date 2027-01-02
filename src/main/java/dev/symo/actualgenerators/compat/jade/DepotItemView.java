package dev.symo.actualgenerators.compat.jade;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineSummary;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.Accessor;
import snownee.jade.api.ui.IDisplayHelper;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ItemView;
import snownee.jade.api.view.ViewGroup;

import java.util.List;
import java.util.Optional;

/**
 * The real counts of a Depot for Jade's row of items, at its controller and at its item hatches: the slots Jade reads by itself
 * say an int at most. What else holds items answers nothing here, and Jade goes on to its own ({@link TankFluidView} does the
 * same for fluids).
 */
public final class DepotItemView
        implements IServerExtensionProvider<ItemStack>, IClientExtensionProvider<ItemStack, ItemView> {
    public static final DepotItemView INSTANCE = new DepotItemView();

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "items");
    private static final String KEY_COUNTS = "Counts";

    private DepotItemView() {
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public @Nullable List<ViewGroup<ItemStack>> getGroups(Accessor<?> accessor) {
        List<MachineSummary.Stock> stocks = MachineSummary.stocksOf(accessor.getTarget());
        if (stocks == null) {
            return null;
        }
        CompoundTag counts = new CompoundTag();
        counts.putLongArray(KEY_COUNTS, stocks.stream().mapToLong(MachineSummary.Stock::count).toArray());
        return stocks.isEmpty() ? List.of()
                : List.of(new ViewGroup<>(stocks.stream().map(MachineSummary.Stock::kind).toList(), Optional.empty(), Optional.of(counts)));
    }

    @Override
    public List<ClientViewGroup<ItemView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<ItemStack>> groups) {
        // What an int holds is on the stack, and Jade lists a few kinds with their names then.
        return ClientViewGroup.map(groups, ItemView::new, (group, client) -> {
            long[] counts = group.getExtraData().getLongArray(KEY_COUNTS);
            for (int index = 0; index < Math.min(counts.length, client.views.size()); index++) {
                if (counts[index] > Integer.MAX_VALUE) {
                    client.views.get(index).amountText(IDisplayHelper.get().humanReadableNumber(counts[index], "", false, null));
                }
            }
        });
    }
}
