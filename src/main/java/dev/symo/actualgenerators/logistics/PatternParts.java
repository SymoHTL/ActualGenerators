package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * What a pattern pushed into a pad is made of ({@link WholePush}). A part is counted through all three lists: the
 * items first, then the fluids, then the chemicals, each in the order the pattern names them.
 */
public record PatternParts(List<ItemStack> items, List<FluidStack> fluids, List<Dose> chemicals) {
    /** The kinds a part can be of. */
    static final List<TransferKind> KINDS = List.of(TransferKind.ITEM, TransferKind.FLUID, TransferKind.CHEMICAL);

    /** So many millibuckets of a chemical. */
    public record Dose(ResourceLocation chemical, int amount) {
    }

    public boolean isEmpty() {
        return size() == 0;
    }

    int size() {
        return items.size() + fluids.size() + chemicals.size();
    }

    /** Whether a part of it is of this kind. */
    boolean has(TransferKind kind) {
        return switch (kind) {
            case ITEM -> !items.isEmpty();
            case FLUID -> !fluids.isEmpty();
            case CHEMICAL -> !chemicals.isEmpty();
            default -> false;
        };
    }

    TransferKind kindOf(int part) {
        return part < items.size() ? TransferKind.ITEM : part < items.size() + fluids.size() ? TransferKind.FLUID : TransferKind.CHEMICAL;
    }

    ItemStack item(int part) {
        return items.get(part);
    }

    FluidStack fluid(int part) {
        return fluids.get(part - items.size());
    }

    Dose chemical(int part) {
        return chemicals.get(part - items.size() - fluids.size());
    }

    int amountOf(int part) {
        return switch (kindOf(part)) {
            case ITEM -> item(part).getCount();
            case FLUID -> fluid(part).getAmount();
            default -> chemical(part).amount();
        };
    }

    /** How much a pattern of one single thing brings of it, and nought for a pattern of several things. */
    int amountOfTheOnly() {
        if (items.isEmpty()) {
            return size() == 1 ? amountOf(0) : 0;
        }
        boolean one = size() == items.size() && items.stream().allMatch(part -> ItemStack.isSameItemSameComponents(part, items.getFirst()));
        return one ? items.stream().mapToInt(ItemStack::getCount).sum() : 0;
    }

    /** One of every item of the pattern, or two of the only one: a block that holds no two of it is a stand and not a machine. */
    PatternParts oneOfEachItem() {
        List<ItemStack> kinds = new ArrayList<>();
        int wanted = 0;
        for (ItemStack part : items) {
            wanted += part.getCount();
            if (kinds.stream().noneMatch(kind -> ItemStack.isSameItemSameComponents(kind, part))) {
                kinds.add(part.copyWithCount(1));
            }
        }
        if (kinds.size() == 1 && size() == items.size() && wanted > 1) {
            kinds.getFirst().setCount(2);
        }
        return new PatternParts(kinds, fluids, chemicals);
    }
}
