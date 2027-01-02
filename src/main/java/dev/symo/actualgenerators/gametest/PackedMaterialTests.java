package dev.symo.actualgenerators.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MAX_STOP;
import static dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity.MIN_STOP;
import static dev.symo.actualgenerators.recipe.ChemicalRecipe.Kind.GROWING;

/** What is packed in nines on the way to a black hole: the diamonds, Lonsdaleite and Darmstadtium, and the chamber Lonsdaleite grows in. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PackedMaterialTests {
    private static final String EMPTY = "empty";
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final int NINE = 9;
    /** The three that count as another mod's of the same step, and the recipe that unpacks each. */
    private static final Map<String, String> COMPRESSED = Map.of("compressed_diamond", "diamond_block_from_compressed_diamond",
            "double_compressed_diamond", "compressed_diamond_from_double", "triple_compressed_diamond", "double_compressed_diamond_from_triple");

    private PackedMaterialTests() {
    }

    /** Every chain, each nine times as much as the one before it. */
    private static List<List<Item>> chains() {
        return List.of(
                List.of(Items.DIAMOND, Items.DIAMOND_BLOCK, ModItems.COMPRESSED_DIAMOND.get(), ModItems.DOUBLE_COMPRESSED_DIAMOND.get(), ModItems.TRIPLE_COMPRESSED_DIAMOND.get()),
                List.of(ModItems.DARMSTADTIUM_NUGGET.get(), ModItems.DARMSTADTIUM_INGOT.get(), ModItems.DARMSTADTIUM_BLOCK.get()),
                List.of(ModItems.LONSDALEITE_NUGGET.get(), ModItems.LONSDALEITE.get(), ModItems.LONSDALEITE_BLOCK.get()));
    }

    /** Nine of each step make one of the next and come back out of it: nine nuggets, a bar, a block, and every denser diamond. */
    @GameTest(template = EMPTY)
    public static void nineOfEachStepMakeTheNextAndComeBackOutOfIt(GameTestHelper helper) {
        for (List<Item> chain : chains()) {
            for (int step = 1; step < chain.size(); step++) {
                Item less = chain.get(step - 1);
                Item more = chain.get(step);
                helper.assertTrue(crafted(helper, CraftingInput.of(3, 3, Collections.nCopies(NINE, new ItemStack(less)))).is(more), "nine " + less + " make a " + more);
                ItemStack back = crafted(helper, CraftingInput.of(1, 1, List.of(new ItemStack(more))));
                helper.assertTrue(back.is(less) && back.getCount() == NINE, "a " + more + " gives nine " + less + " back, not " + back);
            }
        }
        helper.succeed();
    }

    private static ItemStack crafted(GameTestHelper helper, CraftingInput input) {
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(holder -> holder.value().assemble(input, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
    }

    /**
     * Nobody gets a diamond for nothing: whatever is crafted of or into one of the packed things, of whatever is cheapest in each of its
     * slots, there is as much in what comes out as in what went in at the most. A recipe of another mod is looked at when it takes or
     * makes a thing of ours; what it makes of diamonds alone is its own affair.
     */
    @GameTest(template = EMPTY)
    public static void noRecipeGivesMoreOfThemThanWentIn(GameTestHelper helper) {
        int counted = 0;
        for (List<Item> chain : chains()) {
            for (RecipeHolder<CraftingRecipe> holder : helper.getLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
                ItemStack result = holder.value().getResultItem(helper.getLevel().registryAccess());
                long out = worth(chain, result) * result.getCount();
                if (out == 0 || !isOurAffair(holder, result)) {
                    continue;
                }
                long in = holder.value().getIngredients().stream().filter(ingredient -> !ingredient.isEmpty())
                        .mapToLong(ingredient -> Arrays.stream(ingredient.getItems()).mapToLong(stack -> worth(chain, stack)).min().orElse(0)).sum();
                helper.assertTrue(in >= out, holder.id() + " makes " + out + " of " + in + ", counted in " + chain.getFirst());
                counted++;
            }
        }
        helper.assertTrue(counted >= 2 * (3 + 2 + 2), "recipes counted: " + counted);
        helper.succeed();
    }

    private static boolean isOurAffair(RecipeHolder<CraftingRecipe> holder, ItemStack result) {
        return holder.id().getNamespace().equals(ActualGenerators.MODID)
                || Stream.concat(Stream.of(result), holder.value().getIngredients().stream().flatMap(ingredient -> Arrays.stream(ingredient.getItems())))
                .anyMatch(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(ActualGenerators.MODID));
    }

    /** How many of the first of a chain are in one of this. */
    private static long worth(List<Item> chain, ItemStack stack) {
        int step = chain.indexOf(stack.getItem());
        return step < 0 ? 0 : (long) Math.pow(NINE, step);
    }

    /**
     * Other mods have the same three diamonds, and a crafting grid with two recipes for the same nine blocks gives one of the two. So a
     * recipe of ours that takes one of ours takes the tag, and only what unpacks one names it: no recipe gives ours back for theirs.
     */
    @GameTest(template = EMPTY)
    public static void everyRecipeTakesTheCompressedDiamondsOfOtherModsToo(GameTestHelper helper) {
        FileToIdConverter files = FileToIdConverter.json("recipe");
        List<String> wrong = new ArrayList<>();
        Set<String> tags = new TreeSet<>();
        int[] back = new int[1];
        for (Map.Entry<ResourceLocation, Resource> file : files.listMatchingResources(helper.getLevel().getServer().getResourceManager()).entrySet()) {
            ResourceLocation id = files.fileToId(file.getKey());
            if (!id.getNamespace().equals(ActualGenerators.MODID)) {
                continue;
            }
            JsonObject recipe = json(file.getValue());
            for (String field : recipe.keySet()) {
                if (!field.startsWith("result")) {
                    walk(recipe.get(field), (key, value) -> {
                        String name = value.startsWith(ActualGenerators.MODID + ":") ? value.substring(ActualGenerators.MODID.length() + 1) : "";
                        if (!COMPRESSED.containsKey(name)) {
                            return;
                        }
                        if (key.equals("tag")) {
                            tags.add(name);
                        } else if (id.getPath().equals(COMPRESSED.get(name))) {
                            back[0]++;
                        } else {
                            wrong.add(id + " takes " + value + " and no other mod's");
                        }
                    });
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.assertValueEqual(back[0], COMPRESSED.size(), "recipes that unpack one");
        helper.assertValueEqual(tags, new TreeSet<>(COMPRESSED.keySet()), "the tags that recipes take");
        for (TagKey<Item> tag : List.of(ModTags.Items.COMPRESSED_DIAMOND, ModTags.Items.DOUBLE_COMPRESSED_DIAMOND, ModTags.Items.TRIPLE_COMPRESSED_DIAMOND)) {
            Item ours = NewMachineTests.item(tag.location().getPath());
            helper.assertTrue(new ItemStack(ours).is(tag), ours + " is in its own tag");
            theOthersAreOptional(helper, tag);
        }
        helper.succeed();
    }

    /** Three mods with the same step, and none of them has to be there: an entry that has to be empties the whole tag without its mod. */
    private static void theOthersAreOptional(GameTestHelper helper, TagKey<Item> tag) {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "tags/item/" + tag.location().getPath() + ".json");
        JsonArray values = json(helper.getLevel().getServer().getResourceManager().getResource(file)
                .orElseThrow(() -> new GameTestAssertException(file + " is not there"))).getAsJsonArray("values");
        Set<String> mods = new TreeSet<>();
        for (JsonElement entry : values) {
            if (entry.isJsonObject()) {
                helper.assertTrue(!entry.getAsJsonObject().get("required").getAsBoolean(), file + " has to have " + entry);
                mods.add(ResourceLocation.parse(entry.getAsJsonObject().get("id").getAsString()).getNamespace());
            } else {
                helper.assertValueEqual(ResourceLocation.parse(entry.getAsString()), tag.location(), "what " + file + " has to have");
            }
        }
        helper.assertValueEqual(mods, new TreeSet<>(Set.of("allthecompressed", "compressedblocks", "compressium")), "the mods " + file + " knows");
    }

    private static JsonObject json(Resource resource) {
        try (Reader reader = resource.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException unread) {
            throw new GameTestAssertException("a file that can not be read: " + unread);
        }
    }

    private interface Named {
        void at(String key, String value);
    }

    private static void walk(JsonElement json, Named named) {
        if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(each -> walk(each, named));
        } else if (json.isJsonObject()) {
            json.getAsJsonObject().entrySet().forEach(field -> {
                if (field.getValue().isJsonPrimitive()) {
                    named.at(field.getKey(), field.getValue().getAsString());
                } else {
                    walk(field.getValue(), named);
                }
            });
        }
    }

    /**
     * Lonsdaleite grows in a chamber of every size: its items lie in one plain hatch, and one gold hatch holds all the Corium it
     * takes, which no smaller one does. All of it is used up, and one comes out.
     */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void everyChamberGrowsLonsdaleiteOutOfOneGoldFluidHatch(GameTestHelper helper) {
        ChemicalRecipe recipe = helper.getLevel().getRecipeManager().getAllRecipesFor(GROWING.type()).stream().map(RecipeHolder::value)
                .filter(grown -> grown.results().stream().anyMatch(stack -> stack.is(ModItems.LONSDALEITE.get()))).findFirst().orElseThrow();
        GameTestSequence sequence = helper.startSequence();
        for (int stop = MIN_STOP; stop <= MAX_STOP; stop++) {
            String what = "a chamber of size " + stop;
            MultiblockRigs.PlantHatches doors = MultiblockRigs.PlantHatches.of(CORNER, GROWING, stop);
            BlockPos controller = MultiblockRigs.plantController(CORNER, GROWING, stop);
            int size = stop;
            sequence.thenExecute(() -> {
                        NewMachineTests.build(helper, CORNER, GROWING, size, false);
                        helper.setBlock(doors.itemIn(), ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get());
                        helper.setBlock(doors.fluidIn(), ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.GOLD).get());
                    })
                    .thenExecuteAfter(40, () -> {
                        ChemicalPlantBlockEntity chamber = EnergyBalanceTests.at(helper, controller, ChemicalPlantBlockEntity.class);
                        helper.assertTrue(chamber.isFormed(), "the rig: " + what + " stands");
                        for (SizedIngredient ingredient : recipe.ingredients()) {
                            NewMachineTests.put(helper, doors.itemIn(), ingredient.getItems()[0].getItem(), ingredient.count());
                        }
                        recipe.fluidIngredients().forEach(fluid -> NewMachineTests.fill(helper, doors.fluidIn(),
                                new FluidStack(EnergyBalanceTests.source(fluid), fluid.amount())));
                        EnergyBalanceTests.underWay(helper, chamber);
                        NewMachineTests.power(helper, controller);
                        chamber.wake();
                    })
                    .thenExecuteAfter(5, () -> {
                        ChemicalPlantBlockEntity chamber = EnergyBalanceTests.at(helper, controller, ChemicalPlantBlockEntity.class);
                        helper.assertValueEqual(chamber.lot(), 1, what + ": batches in work, it says " + chamber.halt());
                        helper.assertValueEqual(chamber.inputItems().count(), 0, what + ": items left in the hatch");
                        helper.assertValueEqual(tank(helper, doors.fluidIn()), 0, what + ": Corium left in the hatch");
                        NewMachineTests.load(helper, controller, tag -> tag.putInt("Progress", (int) (ChemicalPlantBlockEntity.WHOLE_OPERATION * 0.999)));
                        EnergyBalanceTests.underWay(helper, chamber);
                    })
                    .thenWaitUntil(() -> {
                        NewMachineTests.power(helper, controller);
                        IItemHandler out = EnergyBalanceTests.at(helper, doors.itemOut(), HatchBlockEntity.class).items();
                        helper.assertTrue(out.getStackInSlot(0).is(ModItems.LONSDALEITE.get()) && out.getStackInSlot(0).getCount() == 1, what + ": one Lonsdaleite comes out");
                    })
                    .thenExecute(() -> {
                        EnergyBalanceTests.at(helper, doors.itemOut(), HatchBlockEntity.class).items().extractItem(0, 64, false);
                        for (BlockPos pos : BlockPos.betweenClosed(CORNER, CORNER.offset(6, 7, 6))) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                    });
        }
        sequence.thenSucceed();
    }

    private static int tank(GameTestHelper helper, BlockPos hatch) {
        return EnergyBalanceTests.at(helper, hatch, HatchBlockEntity.class).tank().getFluidAmount();
    }
}
