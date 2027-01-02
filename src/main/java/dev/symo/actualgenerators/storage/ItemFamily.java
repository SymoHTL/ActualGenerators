package dev.symo.actualgenerators.storage;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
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
 * the crafting recipes the world has: a mod's metal is a family the day its recipes are there. Where
 * nine make the other and nothing takes it apart again, the tags decide: an ingot and the storage block
 * of the same name are one metal all the same ({@link #sameByTags}; a pack's mod had written its own
 * recipe over the one that takes a copper block apart, and copper alone had no block). A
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
    /** The namespace of the tags the mods share. */
    private static final String COMMON = "c";
    /** How much of its main form a Crate holds is set in the config; everything counts in its smallest form. */
    private final List<ItemStack> forms;
    private final int main;

    private ItemFamily(List<ItemStack> forms) {
        this.forms = List.copyOf(forms);
        this.main = workedWith(forms);
    }

    /**
     * Which of these forms, the smallest first, is the one people work with: the ingot or the gem where there is
     * one, the dust where there is one (a mod may make nine tiny dusts of one redstone), what comes after a nugget,
     * and the smallest of everything else.
     */
    public static int workedWith(List<ItemStack> forms) {
        for (int form = 0; form < forms.size(); form++) {
            if (forms.get(form).is(Tags.Items.INGOTS) || forms.get(form).is(Tags.Items.GEMS)) {
                return form;
            }
        }
        for (int form = 0; form < forms.size(); form++) {
            if (forms.get(form).is(Tags.Items.DUSTS)) {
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
     * The forms one after the other: the main one first, then the larger, then the smaller. A window shows
     * them so, and a door shows the first of them that may pass.
     */
    public int formAt(int slot) {
        return formAt(slot, main(), forms.size());
    }

    /** The same for a kind of which only its forms are known, as a window knows it. */
    public static int formAt(int slot, int main, int forms) {
        int larger = forms - 1 - main;
        return slot <= larger ? main + slot : forms - 1 - slot;
    }

    /** The first of them in that order that may pass, or -1 for none. */
    int firstForm(Predicate<ItemStack> lets) {
        for (int place = 0; place < forms.size(); place++) {
            int form = formAt(place);
            if (lets.test(forms.get(form))) {
                return form;
            }
        }
        return -1;
    }

    /** The forms the way every window shows them: ingot, block, nugget. */
    public List<ItemStack> inOrder() {
        return IntStream.range(0, forms.size()).mapToObj(slot -> forms.get(formAt(slot))).toList();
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

    private static boolean goesBack(Map<Item, List<Item>> down, Item small, Item large) {
        return down.getOrDefault(large, List.of()).contains(small);
    }

    /**
     * Whether the tags every mod shares call these two one material in two forms: nuggets and the ingot or
     * gem of a name, or an ingot, a gem, a dust or raw ore and the storage block of it.
     */
    private static boolean sameByTags(Item small, Item large) {
        return large.builtInRegistryHolder().tags().map(TagKey::location).filter(tag -> tag.getNamespace().equals(COMMON)).anyMatch(tag -> {
            int cut = tag.getPath().indexOf('/');
            String name = tag.getPath().substring(cut + 1);
            return switch (cut < 0 ? "" : tag.getPath().substring(0, cut)) {
                case "ingots", "gems" -> isTagged(small, "nuggets/" + name);
                case "storage_blocks" -> isTagged(small, "ingots/" + name) || isTagged(small, "gems/" + name) || isTagged(small, "dusts/" + name)
                        || name.startsWith("raw_") && isTagged(small, "raw_materials/" + name.substring("raw_".length()));
                default -> false;
            };
        });
    }

    private static boolean isTagged(Item item, String tag) {
        return item.builtInRegistryHolder().is(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(COMMON, tag)));
    }

    /** Pairs that belong together, laid end to end and cut into threes; by name, so two servers agree. */
    private static Map<Item, ItemFamily> chains(Map<Item, List<Item>> up, Map<Item, List<Item>> down) {
        Map<Item, Item> larger = new HashMap<>();
        Map<Item, Item> smaller = new HashMap<>();
        Comparator<Item> byName = Comparator.comparing(BuiltInRegistries.ITEM::getKey);
        List<Item> packed = up.keySet().stream().sorted(byName).toList();
        // First every pair that goes both ways, then for what is left the ones the tags alone speak for: a block is
        // the ingot's it comes apart into, whoever else's ingot of the same metal has a name that comes before.
        for (BiPredicate<Item, Item> belong : List.<BiPredicate<Item, Item>>of((small, large) -> goesBack(down, small, large), ItemFamily::sameByTags)) {
            for (Item small : packed) {
                if (larger.containsKey(small)) {
                    continue;
                }
                String mod = BuiltInRegistries.ITEM.getKey(small).getNamespace();
                up.get(small).stream()
                        .filter(large -> large != small && !smaller.containsKey(large) && belong.test(small, large))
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
