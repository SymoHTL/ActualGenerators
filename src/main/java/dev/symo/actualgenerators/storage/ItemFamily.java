package dev.symo.actualgenerators.storage;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.stream.IntStream;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/**
 * What a Crate counts as one kind: an item, or the nugget, the ingot and the block of one metal,
 * which are one number in it and can be taken out as any of the three.
 *
 * <p>Two items belong together when nine of one make the other AND the other gives nine back, by
 * the crafting recipes the world has: a mod's metal is a family the day its recipes are there. A
 * chain longer than three (a mod that packs cobblestone nine times over) is cut into threes from
 * its smallest up, and counted in that one: cobblestone, not what is packed out of it. An item that carries anything of its own (a name, an enchantment) is a kind
 * by itself.
 *
 * <p>Cost: one walk over the crafting recipes, the first time a Crate is asked something after the
 * recipes were loaded; a look in a table from then on.
 */
public final class ItemFamily {
    /** How many of one form the next larger one is. */
    public static final int TO_ONE = 9;
    private static final int LONGEST = 3;
    /** How much of its main form a Crate holds is set in the config; everything counts in its smallest form. */
    private final List<ItemStack> forms;
    private final int main;

    private ItemFamily(List<ItemStack> forms) {
        this.forms = List.copyOf(forms);
        this.main = workedWith(forms);
    }

    /** The ingot or the gem where there is one, what comes after a nugget, and the smallest of everything else. */
    private static int workedWith(List<ItemStack> forms) {
        for (int form = 0; form < forms.size(); form++) {
            if (forms.get(form).is(Tags.Items.INGOTS) || forms.get(form).is(Tags.Items.GEMS)) {
                return form;
            }
        }
        return forms.size() > 1 && forms.getFirst().is(Tags.Items.NUGGETS) ? 1 : 0;
    }

    /** One of each form, the smallest first. */
    public List<ItemStack> forms() {
        return forms;
    }

    /** How many of the smallest form one of this form is. */
    public long unit(int form) {
        long unit = 1;
        for (int step = 0; step < form; step++) {
            unit *= TO_ONE;
        }
        return unit;
    }

    /** The form a Crate's size is told in, and the first a hopper gets: the ingot, not its nuggets, and the cobblestone, not what a mod packs out of it. */
    public int main() {
        return main;
    }

    /**
     * Which form the slots of a door show, one after the other: the main one first, then the
     * larger, then the smaller. What takes from the first slot it finds, a hopper, gets ingots.
     */
    public int formAt(int slot) {
        int larger = forms.size() - 1 - main();
        return slot <= larger ? main() + slot : forms.size() - 1 - slot;
    }

    /** The forms the way every door and window shows them: ingot, block, nugget. */
    public List<ItemStack> inOrder() {
        return IntStream.range(0, forms.size()).mapToObj(slot -> forms.get(formAt(slot))).toList();
    }

    /** Which of those slots a form has. */
    public int slotOf(int form) {
        return form >= main() ? form - main() : forms.size() - 1 - form;
    }

    /** Which form a stack is, or -1 for one of another kind. */
    public int formOf(ItemStack stack) {
        for (int form = 0; form < forms.size(); form++) {
            if (ItemStack.isSameItemSameComponents(forms.get(form), stack)) {
                return form;
            }
        }
        return -1;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ItemFamily family && ItemStack.isSameItemSameComponents(forms.getFirst(), family.forms.getFirst());
    }

    @Override
    public int hashCode() {
        return ItemStack.hashItemAndComponents(forms.getFirst());
    }

    // ------------------------------------------------------------------ which there are

    /** The families of one set of recipes; a reload brings a new recipe manager and so a new table. */
    private record Table(WeakReference<RecipeManager> recipes, Map<Item, ItemFamily> families) {
    }

    private static @Nullable Table table;

    /** What a stack counts as in this world; the same object for the same item until the recipes are reloaded. */
    public static ItemFamily of(ServerLevel level, ItemStack stack) {
        if (!stack.isComponentsPatchEmpty()) {
            return new ItemFamily(List.of(stack.copyWithCount(1)));
        }
        return families(level).computeIfAbsent(stack.getItem(), item -> new ItemFamily(List.of(new ItemStack(item))));
    }

    /** Whether a family read before is still what the recipes say. */
    static boolean isCurrent(ServerLevel level, Object recipes) {
        return level.getRecipeManager() == recipes;
    }

    private static Map<Item, ItemFamily> families(ServerLevel level) {
        RecipeManager recipes = level.getRecipeManager();
        if (table == null || table.recipes().get() != recipes) {
            table = new Table(new WeakReference<>(recipes), read(recipes, level.registryAccess()));
        }
        return table.families();
    }

    /** The families a set of recipes makes, by each item that belongs to one. */
    public static Map<Item, ItemFamily> read(RecipeManager recipes, HolderLookup.Provider registries) {
        Map<Item, List<Item>> up = new IdentityHashMap<>();
        Map<Item, List<Item>> down = new IdentityHashMap<>();
        for (RecipeHolder<CraftingRecipe> holder : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
            CraftingRecipe recipe = holder.value();
            if (recipe.isSpecial()) {
                continue;
            }
            List<Ingredient> ingredients = recipe.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
            ItemStack result = recipe.getResultItem(registries);
            if (result.isEmpty() || !result.isComponentsPatchEmpty()) {
                continue;
            }
            if (ingredients.size() == TO_ONE && result.getCount() == 1) {
                sameInAll(ingredients).forEach(item -> up.computeIfAbsent(item, key -> new ArrayList<>()).add(result.getItem()));
            } else if (ingredients.size() == 1 && result.getCount() == TO_ONE) {
                sameInAll(ingredients).forEach(item -> down.computeIfAbsent(item, key -> new ArrayList<>()).add(result.getItem()));
            }
        }
        return chains(up, down);
    }

    /** The items every ingredient of a recipe takes, with nothing special about them. */
    private static List<Item> sameInAll(List<Ingredient> ingredients) {
        List<Item> same = new ArrayList<>();
        for (ItemStack stack : ingredients.getFirst().getItems()) {
            if (stack.isComponentsPatchEmpty() && ingredients.stream().allMatch(ingredient -> ingredient.test(stack))) {
                same.add(stack.getItem());
            }
        }
        return same;
    }

    /** Pairs that go both ways, laid end to end and cut into threes; by name, so two servers agree. */
    private static Map<Item, ItemFamily> chains(Map<Item, List<Item>> up, Map<Item, List<Item>> down) {
        Map<Item, Item> larger = new HashMap<>();
        Map<Item, Item> smaller = new HashMap<>();
        Comparator<Item> byName = Comparator.comparing(BuiltInRegistries.ITEM::getKey);
        for (Item small : up.keySet().stream().sorted(byName).toList()) {
            String mod = BuiltInRegistries.ITEM.getKey(small).getNamespace();
            up.get(small).stream()
                    .filter(large -> large != small && !smaller.containsKey(large)
                            && down.getOrDefault(large, List.of()).contains(small))
                    // Its own mod's block before the game's, and that before anybody else's.
                    .min(Comparator.<Item>comparingInt(large -> {
                        ResourceLocation id = BuiltInRegistries.ITEM.getKey(large);
                        return id.getNamespace().equals(mod) ? 0 : id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) ? 1 : 2;
                    }).thenComparing(byName))
                    .ifPresent(large -> {
                        larger.put(small, large);
                        smaller.put(large, small);
                    });
        }
        Map<Item, ItemFamily> families = new IdentityHashMap<>();
        for (Item start : larger.keySet()) {
            if (smaller.containsKey(start)) {
                continue;
            }
            List<ItemStack> forms = new ArrayList<>();
            for (Item form = start; form != null; form = larger.get(form)) {
                forms.add(new ItemStack(form));
                if (forms.size() == LONGEST || !larger.containsKey(form)) {
                    ItemFamily family = new ItemFamily(forms);
                    forms.forEach(stack -> families.put(stack.getItem(), family));
                    forms = new ArrayList<>();
                }
            }
        }
        return families;
    }
}
