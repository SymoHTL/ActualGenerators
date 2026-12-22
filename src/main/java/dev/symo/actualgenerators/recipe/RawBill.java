package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a multiblock's blocks are crafted out of: the walls, hatches and controllers of ours taken
 * apart through the crafting recipes the world has, a pack's rewritten ones included, down to
 * the first thing that is no block of a machine (an ingot, a brick, a dust). Whole crafts, and what
 * a craft leaves over goes into the next one.
 */
public final class RawBill {
    /** One material: every item that will do, and how many of it. */
    public record Material(List<ItemStack> anyOf, int count) {
    }

    private static final int DEEPEST = 12;

    private final Map<Item, RecipeHolder<CraftingRecipe>> recipes = new HashMap<>();
    private final HolderLookup.Provider registries;

    /** Reads every crafting recipe once: keep the bill, not the manager, while the recipes stay the same. */
    public RawBill(RecipeManager manager, HolderLookup.Provider registries) {
        this.registries = registries;
        for (RecipeHolder<CraftingRecipe> holder : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
            if (holder.value().isSpecial()) {
                continue;
            }
            Item made = holder.value().getResultItem(registries).getItem();
            if (isPart(made)) {
                recipes.merge(made, holder, (first, second) -> named(second, made) && !named(first, made) ? second : first);
            }
        }
    }

    /** A block of a machine of ours: what has a bill of its own. A block of steel is a material. */
    private static boolean isPart(Item item) {
        if (!(item instanceof BlockItem blockItem)
                || !BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(ActualGenerators.MODID)) {
            return false;
        }
        Block block = blockItem.getBlock();
        return block instanceof MachineBlock || block instanceof MultiblockCasingBlock || block instanceof HatchBlock;
    }

    private static boolean named(RecipeHolder<?> holder, Item made) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(made);
        return holder.id().getPath().equals(id.getPath());
    }

    /** Whether any crafting recipe still makes this: a pack takes some of ours out. */
    public boolean makes(Item item) {
        return recipes.containsKey(item);
    }

    /** The materials of these items, the most of anything first. */
    public List<Material> of(Map<Item, Integer> items) {
        Map<List<Item>, Material> materials = new LinkedHashMap<>();
        Map<Item, Integer> left = new HashMap<>();
        items.forEach((item, count) -> take(item, count, left, materials, 0));
        List<Material> sorted = new ArrayList<>(materials.values());
        sorted.sort(Comparator.comparingInt(Material::count).reversed());
        return sorted;
    }

    private void take(Item item, int count, Map<Item, Integer> left, Map<List<Item>, Material> materials, int depth) {
        int spare = Math.min(count, left.getOrDefault(item, 0));
        left.merge(item, -spare, Integer::sum);
        int wanted = count - spare;
        if (wanted <= 0) {
            return;
        }
        RecipeHolder<CraftingRecipe> holder = depth >= DEEPEST ? null : recipes.get(item);
        if (holder == null) {
            add(materials, List.of(new ItemStack(item)), wanted);
            return;
        }
        int yield = Math.max(1, holder.value().getResultItem(registries).getCount());
        int crafts = (wanted + yield - 1) / yield;
        left.merge(item, crafts * yield - wanted, Integer::sum);
        Map<List<Item>, Integer> taken = new LinkedHashMap<>();
        Map<List<Item>, List<ItemStack>> stacks = new HashMap<>();
        for (Ingredient ingredient : holder.value().getIngredients()) {
            if (ingredient.isEmpty() || ingredient.getItems().length == 0) {
                continue;
            }
            List<Item> key = Arrays.stream(ingredient.getItems()).map(ItemStack::getItem).toList();
            taken.merge(key, crafts, Integer::sum);
            stacks.putIfAbsent(key, List.of(ingredient.getItems()));
        }
        taken.forEach((key, amount) -> {
            if (key.size() == 1 && recipes.containsKey(key.getFirst())) {
                take(key.getFirst(), amount, left, materials, depth + 1);
            } else {
                add(materials, stacks.get(key), amount);
            }
        });
    }

    private static void add(Map<List<Item>, Material> materials, List<ItemStack> anyOf, int count) {
        List<Item> key = anyOf.stream().map(ItemStack::getItem).toList();
        materials.merge(key, new Material(anyOf, count), (first, second) -> new Material(first.anyOf(), first.count() + second.count()));
    }
}
