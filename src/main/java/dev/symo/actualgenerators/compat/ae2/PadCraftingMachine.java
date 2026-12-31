package dev.symo.actualgenerators.compat.ae2;

import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PatternParts;
import dev.symo.actualgenerators.logistics.PatternTargets;
import dev.symo.actualgenerators.logistics.SystemStore;
import dev.symo.actualgenerators.logistics.WholePush;
import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A pad on an AE2 pattern provider, as AE2 sees it: a crafting machine that takes a pattern
 * whole or not at all ({@link PadFace#pushWhole}).
 * Without it AE2 hands the pad what the pad's receivers can place and keeps the rest to send
 * later, so the parts of one pattern went to whichever machines took them, and a pattern whose
 * parts leave through two pads never went at all.
 *
 * <p>All the pads on one provider push as one door, the provider's blocking switch counts per
 * machine (a machine still holding an input of any of the provider's patterns is passed over,
 * as AE2 reads its own switch for a chest), and a pattern no machine takes whole is refused,
 * so AE2 waits and asks again. An unlinked pad is not a crafting machine and AE2 treats it as
 * the inventory it was before.
 */
final class PadCraftingMachine implements ICraftingMachine {
    private static final PatternTargets.Eye AS_AE2_NAMES_IT = new PatternTargets.Eye() {
        @Override
        public PatternTargets.@Nullable Machine look(Level level, BlockPos pos, Direction side) {
            PatternContainerGroup group = PatternContainerGroup.fromMachine(level, pos, side);
            return group == null || group.icon() == null ? null : new PatternTargets.Machine(group.icon().toStack(), group.name());
        }

        /** A cable goes by what is on it on that side. */
        @Override
        public boolean isMadeOfParts(BlockEntity entity) {
            return entity instanceof IPartHost;
        }
    };

    private final PadFace pad;

    /**
     * The last refusal: AE2 asks every pad on a provider in turn for the same pattern, and the
     * pads of one provider are one door, so the answer of the first stands for the rest of the
     * tick. A provider that is a part on a cable, or whatever else pushes, is asked through one side
     * only, and that is part of the question. Server thread only; nothing here holds a level.
     */
    private static @Nullable ResourceKey<Level> refusedIn;
    private static long refusedAt;
    private static long refusedTick = Long.MIN_VALUE;
    private static @Nullable IPatternDetails refusedPattern;
    private static @Nullable Direction refusedThrough;

    PadCraftingMachine(PadFace pad) {
        this.pad = pad;
    }

    @Override
    public boolean acceptsPlans() {
        return pad.isLinked();
    }

    /** What the provider goes by in the Pattern Access Terminal: the machines the pad leads to, each as AE2 would name it itself. */
    @Override
    public PatternContainerGroup getCraftingMachineInfo() {
        Level level = pad.level();
        Direction towardsThePad = pad.direction().getOpposite();
        PatternProviderLogicHost host = level == null ? null : hostAt(level, pad.targetPos(), towardsThePad);
        PatternTargets targets = pad.patternTargets(host == null ? EnumSet.of(towardsThePad) : host.getTargets(), AS_AE2_NAMES_IT);
        return new PatternContainerGroup(AEItemKey.of(targets.picture()), targets.name(), targets.lines());
    }

    @Override
    public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs, Direction ejectionDirection) {
        Level level = pad.level();
        if (level == null || level.isClientSide() || !pattern.supportsPushInputsToExternalInventory()) {
            return false;
        }
        BlockPos pusherPos = pad.targetPos();
        long tick = level.getGameTime();
        Direction through = level.getBlockEntity(pusherPos) instanceof PatternProviderLogicHost ? null : pad.direction();
        if (refusedTick == tick && refusedAt == pusherPos.asLong() && refusedPattern == pattern && refusedThrough == through
                && level.dimension().equals(refusedIn)) {
            return false;
        }
        PatternParts parts = partsOf(pattern, inputs);
        boolean went = parts != null && pushThrough(level, pusherPos, parts);
        if (!went) {
            refusedIn = level.dimension();
            refusedAt = pusherPos.asLong();
            refusedTick = tick;
            refusedPattern = pattern;
            refusedThrough = through;
        }
        return went;
    }

    /** The pattern provider at a place, a block or the part on that side of a cable; null for whatever else pushes patterns. */
    private static @Nullable PatternProviderLogicHost hostAt(Level level, BlockPos pos, Direction side) {
        BlockEntity pusher = level.getBlockEntity(pos);
        if (pusher instanceof PatternProviderLogicHost block) {
            return block;
        }
        return pusher instanceof IPartHost cable && cable.getPart(side) instanceof PatternProviderLogicHost part ? part : null;
    }

    private boolean pushThrough(Level level, BlockPos pusherPos, PatternParts parts) {
        Direction towardsThePad = pad.direction().getOpposite();
        PatternProviderLogicHost host = hostAt(level, pusherPos, towardsThePad);
        if (host == null) {
            // something else that pushes patterns: this pad alone, and no switch to read
            return pad.pushWhole(parts, EnumSet.of(towardsThePad), null);
        }
        PatternProviderLogic logic = host.getLogic();
        return pad.pushWhole(parts, host.getTargets(), logic.isBlocking() ? busyWith(logic.getAvailablePatterns()) : null);
    }

    /**
     * The pattern's inputs, one part per kind of item, fluid or chemical, in the order the pattern
     * lists them. Null for anything a pad does not carry (energy, or whatever else an add-on has
     * AE2 store) and for an amount past an int, which no machine takes in one go.
     */
    private static @Nullable PatternParts partsOf(IPatternDetails pattern, KeyCounter[] inputs) {
        List<ItemStack> items = new ArrayList<>();
        List<FluidStack> fluids = new ArrayList<>();
        List<PatternParts.Dose> chemicals = new ArrayList<>();
        Map<AEKey, Long> merged = new LinkedHashMap<>();
        pattern.pushInputsToExternalInventory(inputs, (what, amount) -> merged.merge(what, amount, Long::sum));
        for (Map.Entry<AEKey, Long> part : merged.entrySet()) {
            long amount = part.getValue();
            if (amount <= 0) {
                continue;
            }
            if (amount > Integer.MAX_VALUE) {
                return null;
            }
            if (part.getKey() instanceof AEItemKey item) {
                items.add(item.toStack((int) amount));
            } else if (part.getKey() instanceof AEFluidKey fluid) {
                fluids.add(fluid.toStack((int) amount));
            } else if (MeChemicals.isOne(part.getKey())) {
                chemicals.add(new PatternParts.Dose(part.getKey().getId(), (int) amount));
            } else {
                return null;
            }
        }
        return new PatternParts(items, fluids, chemicals);
    }

    /** AE2's reading of its blocking switch: a machine holding an input of any of the provider's patterns is busy. */
    private static WholePush.Busy busyWith(List<IPatternDetails> patterns) {
        Set<AEKey> wanted = new HashSet<>();
        for (IPatternDetails pattern : patterns) {
            for (IPatternDetails.IInput input : pattern.getInputs()) {
                for (GenericStack possible : input.getPossibleInputs()) {
                    wanted.add(possible.what().dropSecondary());
                }
            }
        }
        return new WholePush.Busy() {
            @Override
            public boolean holds(ItemStack stack) {
                AEItemKey key = AEItemKey.of(stack);
                return key != null && wanted.contains(key.dropSecondary());
            }

            @Override
            public boolean holds(FluidStack fluid) {
                AEFluidKey key = AEFluidKey.of(fluid);
                return key != null && wanted.contains(key.dropSecondary());
            }

            @Override
            public boolean holds(ResourceLocation chemical) {
                return wanted.stream().anyMatch(key -> MeChemicals.isOne(key) && key.getId().equals(chemical));
            }

            /** By name and as it is now: a system's list is a moment old, and the pattern before this one went in since. */
            @Override
            public boolean isIn(SystemStore system) {
                for (AEKey key : wanted) {
                    if (key instanceof AEItemKey item && system.held(item.toStack()) > 0
                            || key instanceof AEFluidKey fluid && system.held(fluid.toStack(1)) > 0
                            || MeChemicals.isOne(key) && system.heldOfChemical(key.getId()) > 0) {
                        return true;
                    }
                }
                return false;
            }
        };
    }
}
