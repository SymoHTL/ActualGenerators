package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A Flux Rack and one to four Flux Crystals in a crafting grid: the crystals go into its cells,
 * the free ones first, and one that takes another's place leaves that one in the grid. Every
 * crystal keeps its charge, the one that goes in and the one that comes out.
 */
public class RackCrystalsRecipe extends CustomRecipe {

    public RackCrystalsRecipe(CraftingBookCategory category) {
        super(category);
    }

    /** What the grid makes and what it leaves in each of its slots. */
    public record Filled(ItemStack rack, NonNullList<ItemStack> left) {
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return filled(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Filled filled = filled(input);
        return filled == null ? ItemStack.EMPTY : filled.rack();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        Filled filled = filled(input);
        return filled == null ? super.getRemainingItems(input) : filled.left();
    }

    /** The rack with the grid's crystals in it, or null when the grid is anything else. */
    public static @Nullable Filled filled(CraftingInput input) {
        ItemStack rack = ItemStack.EMPTY;
        List<Integer> crystals = new ArrayList<>();
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof FluxCrystalItem) {
                crystals.add(slot);
            } else if (stack.is(ModItems.FLUX_RACK) && rack.isEmpty()) {
                rack = stack;
            } else {
                return null;
            }
        }
        if (rack.isEmpty() || crystals.isEmpty() || crystals.size() > FluxRackBlockEntity.CELLS) {
            return null;
        }
        NonNullList<ItemStack> cells = FluxRackBlockEntity.crystalsIn(rack);
        List<Integer> order = new ArrayList<>();
        for (boolean free : new boolean[]{true, false}) {
            for (int cell = 0; cell < cells.size(); cell++) {
                if (cells.get(cell).isEmpty() == free) {
                    order.add(cell);
                }
            }
        }
        NonNullList<ItemStack> left = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int n = 0; n < crystals.size(); n++) {
            int slot = crystals.get(n);
            left.set(slot, cells.set(order.get(n), input.getItem(slot).copyWithCount(1)));
        }
        ItemStack result = rack.copyWithCount(1);
        FluxRackBlockEntity.setCrystals(result, cells);
        return new Filled(result, left);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.RACK_CRYSTALS.get();
    }
}
