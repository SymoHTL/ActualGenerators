package dev.symo.actualgenerators.compat.refinedstorage;

import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.logistics.SystemStore;
import dev.symo.actualgenerators.logistics.WholePush;
import com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSink;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.common.api.autocrafting.PlatformPatternProviderExternalPatternSink;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A pad on Refined Storage's Autocrafter, as the Autocrafter sees it: it takes a pattern whole or not at all, as it
 * does from AE2's Pattern Provider ({@link WholePush}).
 *
 * <p>An Autocrafter asks everybody who has registered here what the block it faces does with a pattern, beside its own ways into slots
 * and tanks. So the pad shows an Autocrafter neither ({@link WholePush#handsOverWhole}), or the pattern would go in twice.
 *
 * <p>It asks first, takes the things out of its network on a yes and then hands them over in the same call, and what is not
 * taken then is gone. So the yes is kept as it was planned, and the second call carries out exactly that.
 */
final class PadPatternSink implements PlatformPatternProviderExternalPatternSink {
    /** Any thing at all keeps a machine from being empty; a whole system is never waited for. */
    private static final WholePush.Busy WITH_ANYTHING = new WholePush.Busy() {
        @Override
        public boolean holds(ItemStack stack) {
            return true;
        }

        @Override
        public boolean holds(FluidStack fluid) {
            return true;
        }

        @Override
        public boolean holds(ResourceLocation chemical) {
            return true;
        }

        @Override
        public boolean isIn(SystemStore system) {
            return false;
        }
    };

    private final ServerLevel level;
    private final BlockPos pos;
    private final Direction towardsThePusher;
    private @Nullable Plan planned;
    /** When it was last asked whether the machine is empty: an Autocrafter asks that every tick, and only while it is set to wait for that. */
    private long askedForAnEmptyOne = Long.MIN_VALUE / 2;

    /** What it said yes to, and when: what goes in later or is another pattern is planned anew. */
    private record Plan(Runnable carriesOut, Map<ResourceKey, Long> what, long at) {
    }

    PadPatternSink(ServerLevel level, BlockPos pos, Direction towardsThePusher) {
        this.level = level;
        this.pos = pos;
        this.towardsThePusher = towardsThePusher;
    }

    private @Nullable PadFace pad() {
        return PadFace.at(level, pos, towardsThePusher);
    }

    private EnumSet<Direction> pusherSides() {
        return EnumSet.of(towardsThePusher.getOpposite());
    }

    /** Things of another kind, as an add-on brings them, go the add-on's own way unless the pattern has an item or a fluid too. */
    @Override
    public boolean applies(ResourceKey resource) {
        return resource instanceof ItemResource || resource instanceof FluidResource;
    }

    @Override
    public ExternalPatternSink.Result accept(Collection<ResourceAmount> resources, Action action) {
        PadFace pad = pad();
        if (pad == null) {
            return ExternalPatternSink.Result.SKIPPED;
        }
        Map<ResourceKey, Long> what = new HashMap<>();
        resources.forEach(each -> what.merge(each.resource(), each.amount(), Long::sum));
        Plan plan = planned;
        planned = null;
        if (action == Action.SIMULATE || plan == null || plan.at != level.getGameTime() || !plan.what.equals(what)) {
            PatternParts parts = partsOf(resources);
            boolean waitsForAnEmptyOne = level.getGameTime() - askedForAnEmptyOne <= 1;
            Runnable carriesOut = parts == null ? null : pad.planWhole(parts, pusherSides(), waitsForAnEmptyOne ? WITH_ANYTHING : null);
            if (carriesOut == null) {
                return ExternalPatternSink.Result.REJECTED;
            }
            plan = new Plan(carriesOut, what, level.getGameTime());
        }
        if (action == Action.SIMULATE) {
            planned = plan;
        } else {
            plan.carriesOut.run();
        }
        return ExternalPatternSink.Result.ACCEPTED;
    }

    /** One of the machines the pad pushes to is empty, which is as good as the one machine an Autocrafter stands at itself. */
    @Override
    public boolean isEmpty() {
        askedForAnEmptyOne = level.getGameTime();
        PadFace pad = pad();
        return pad == null || pad.reachesOneThatIsNot(WITH_ANYTHING, pusherSides());
    }

    /** One part for each kind, in the order the pattern lists them, or null for what a pad does not carry. */
    private static @Nullable PatternParts partsOf(Collection<ResourceAmount> resources) {
        List<ItemStack> items = new ArrayList<>();
        List<FluidStack> fluids = new ArrayList<>();
        for (ResourceAmount each : resources) {
            if (each.amount() > Integer.MAX_VALUE) {
                return null;
            }
            switch (each.resource()) {
                case ItemResource item -> items.add(item.toItemStack(each.amount()));
                case FluidResource fluid -> fluids.add(new FluidStack(fluid.fluid().builtInRegistryHolder(), (int) each.amount(), fluid.components()));
                default -> {
                    return null;
                }
            }
        }
        return new PatternParts(items, fluids, List.of());
    }
}
