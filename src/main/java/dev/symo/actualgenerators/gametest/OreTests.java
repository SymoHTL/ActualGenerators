package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModOres;
import dev.symo.actualgenerators.worldgen.ModOreGeneration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The ores, from the ground to the block of ingots ({@code knowledge/ores.md}).
 *
 * <p>Worldgen is data, and data that is wrong is silent: a biome modifier that names no feature
 * loads without a word and the ore is simply not in the world, which a player finds out forty
 * hours in. So the tests here read what the SERVER ended up with (the biomes after the
 * modifiers ran, the features out of the registry, the loot tables, the recipes) and never the
 * Java that wrote the JSON. What an ore must be is read off {@link ModOres}; where it must be
 * found is every biome tagged {@code minecraft:is_overworld} and no other.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class OreTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final String FIELD = "field";

    /**
     * The rock a vein is laid in: a size 17 vein reaches five blocks from its origin sideways
     * and four up and down, so nothing it lays touches the air around this box, and a share
     * "skipped where it would touch air" skips nothing.
     */
    private static final BlockPos ROCK_MIN = new BlockPos(4, 2, 4);
    private static final BlockPos ROCK_MAX = new BlockPos(18, 14, 18);
    private static final BlockPos ROCK_CENTRE = new BlockPos(11, 8, 11);
    private static final int SEEDS = 20;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static final BlockPos SPOT = new BlockPos(2, 2, 2);

    private OreTests() {
    }

    // ------------------------------------------------------------------ in the world

    @GameTest(template = EMPTY)
    public static void everyOreIsLaidInEveryOverworldBiomeAndInNoOther(GameTestHelper helper) {
        Registry<Biome> biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        List<String> problems = new ArrayList<>();
        int overworld = 0;
        for (Block ore : inTheGround()) {
            int missing = 0;
            String firstMissing = null;
            overworld = 0;
            for (Holder.Reference<Biome> biome : biomes.holders().toList()) {
                boolean laid = laidIn(biome.value()).contains(ore);
                if (biome.is(BiomeTags.IS_OVERWORLD)) {
                    overworld++;
                    if (!laid) {
                        missing++;
                        firstMissing = firstMissing == null ? biome.key().location().toString() : firstMissing;
                    }
                } else if (laid) {
                    problems.add(name(ore) + " is laid in " + biome.key().location() + ", which is not the overworld");
                }
            }
            if (missing > 0) {
                problems.add(name(ore) + " is in no vein of " + missing + " of " + overworld
                        + " overworld biomes (the first: " + firstMissing + ")");
            }
        }
        helper.assertTrue(overworld > 0, "no biome is tagged minecraft:is_overworld, so this looked at nothing");
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * Each vein, laid twenty times into solid stone and twenty times into solid deepslate, by
     * the feature the server loaded: the stone ore in stone, the deepslate ore in deepslate,
     * and nothing else of any kind; Rock Salt lays nothing in deepslate.
     *
     * <p>The ore feature refuses a spot above the ground, and asks the worldgen heightmap where
     * the ground is. A finished chunk works that map out ONCE and never again, so it is worked
     * out here after the rock is in.
     */
    @GameTest(template = FIELD)
    public static void aVeinLaysItsOwnOreInStoneAndInDeepslateAndNothingElse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Registry<ConfiguredFeature<?, ?>> features = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        BlockPos min = helper.absolutePos(ROCK_MIN);
        BlockPos max = helper.absolutePos(ROCK_MAX);
        BlockPos origin = helper.absolutePos(ROCK_CENTRE);
        List<BlockPos> rockBox = BlockPos.betweenClosedStream(min, max).map(BlockPos::immutable).toList();
        Set<String> problems = new LinkedHashSet<>();

        for (Block rock : List.of(Blocks.STONE, Blocks.DEEPSLATE)) {
            for (BlockPos pos : rockBox) {
                level.setBlock(pos, rock.defaultBlockState(), QUIET);
            }
            ChunkPos.rangeClosed(new ChunkPos(min), new ChunkPos(max)).forEach(chunk ->
                    Heightmap.primeHeightmaps(level.getChunk(chunk.x, chunk.z), EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG)));

            for (ModOreGeneration.Vein vein : ModOreGeneration.veins()) {
                ConfiguredFeature<?, ?> feature = features.get(vein.configured());
                if (feature == null) {
                    problems.add("the server has no feature " + vein.configured().location());
                    continue;
                }
                Block expected = rock == Blocks.STONE ? vein.stone().get()
                        : vein.deepslate() == null ? null : vein.deepslate().get();
                int laid = 0;
                for (int seed = 1; seed <= SEEDS; seed++) {
                    feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), origin);
                    for (BlockPos pos : rockBox) {
                        BlockState state = level.getBlockState(pos);
                        if (state.is(rock)) {
                            continue;
                        }
                        if (expected != null && state.is(expected)) {
                            laid++;
                        } else {
                            problems.add(vein.name() + " laid " + name(state.getBlock()) + " in " + name(rock));
                        }
                        level.setBlock(pos, rock.defaultBlockState(), QUIET);
                    }
                }
                if (expected != null && laid == 0) {
                    problems.add(vein.name() + " laid nothing in " + name(rock) + " in " + SEEDS + " tries");
                }
            }
        }
        for (BlockPos pos : rockBox) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
        }

        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // ------------------------------------------------------------------ under a pickaxe

    /**
     * Mined the way a player mines, through the game mode: the least pickaxe the ore asks for
     * gets one lump, the one below it gets nothing, Silk Touch gets the block. A block of lumps
     * or of metal gives itself, to the same pickaxe.
     */
    @GameTest(template = PLATFORM)
    public static void anOreGivesItsLumpToTheRightPickaxeAndNothingToALesserOne(GameTestHelper helper) {
        ServerPlayer player = LinkPortTests.testPlayer(helper);
        var silkTouch = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
        List<String> problems = new ArrayList<>();

        for (ModOres.Metal metal : ModOres.METALS) {
            for (Block ore : List.of(metal.ore().get(), metal.deepslateOre().get())) {
                expect(problems, ore, "the right pickaxe", mine(helper, player, ore, right(metal.pick())), metal.raw().get());
                expect(problems, ore, "a lesser pickaxe", mine(helper, player, ore, lesser(metal.pick())), null);
                ItemStack silk = right(metal.pick());
                silk.enchant(silkTouch, 1);
                expect(problems, ore, "Silk Touch", mine(helper, player, ore, silk), ore.asItem());
            }
            List<Block> storage = List.of(metal.rawBlock().get(), metal.block().get());
            for (Block block : storage) {
                expect(problems, block, "the right pickaxe", mine(helper, player, block, right(metal.pick())), block.asItem());
                expect(problems, block, "a lesser pickaxe", mine(helper, player, block, lesser(metal.pick())), null);
            }
        }

        Block rockSalt = ModOres.ROCK_SALT.get();
        expect(problems, rockSalt, "a wooden pickaxe", mine(helper, player, rockSalt, right(ModOres.Pick.ANY)), ModOres.SALT.get());
        expect(problems, rockSalt, "a bare hand", mine(helper, player, rockSalt, lesser(ModOres.Pick.ANY)), null);
        ItemStack silk = right(ModOres.Pick.ANY);
        silk.enchant(silkTouch, 1);
        expect(problems, rockSalt, "Silk Touch", mine(helper, player, rockSalt, silk), rockSalt.asItem());
        Block saltBlock = ModOres.SALT_BLOCK.get();
        expect(problems, saltBlock, "a wooden pickaxe", mine(helper, player, saltBlock, right(ModOres.Pick.ANY)), saltBlock.asItem());
        expect(problems, saltBlock, "a bare hand", mine(helper, player, saltBlock, lesser(ModOres.Pick.ANY)), null);

        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // ------------------------------------------------------------------ in a furnace and on a table

    @GameTest(template = EMPTY)
    public static void lumpOreAndDustSmeltIntoTheIngotInEitherFurnace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        int looked = 0;
        for (ModOres.Metal metal : ModOres.METALS) {
            if (!metal.smelts()) {
                continue;
            }
            for (ItemLike input : List.of(metal.raw(), metal.ore(), metal.deepslateOre(), metal.dust())) {
                for (RecipeType<? extends AbstractCookingRecipe> furnace : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
                    looked++;
                    ItemStack out = cooked(level, furnace, input.asItem());
                    if (!out.is(metal.ingots())) {
                        problems.add(name(input.asItem()) + " gives " + describe(out) + " in " + furnace
                                + ", not one of " + metal.ingots().location());
                    }
                }
            }
        }
        helper.assertTrue(looked > 0, "no ore of ours smelts, so this looked at nothing");
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * Nine make a block of the right {@code c:} tag (which mod's block, where two have the
     * recipe, is the pack's to say), OUR recipe gives nine of ours back out of our block, and
     * whichever recipe the game picks for our block gives nine of the same {@code c:} tag. In
     * a pack another mod's recipe over the storage-block tag (Oritech's raw nickel) can be the
     * one picked; that is a {@code [compat]} row, not a failure: tags over items.
     */
    @GameTest(template = EMPTY)
    public static void nineMakeABlockAndTheBlockGivesNineBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        for (ModOres.Metal metal : ModOres.METALS) {
            packs(level, problems, metal.raw().get(), metal.raws(), metal.rawBlock().get(), metal.rawStorage());
            packs(level, problems, metal.ingot().get(), metal.ingots(), metal.block().get(), metal.storage());
        }
        packs(level, problems, ModOres.SALT.get(), ModOres.SALT_DUSTS, ModOres.SALT_BLOCK.get(), ModOres.SALT_STORAGE);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /**
     * Wolframite and bauxite are the Electric Blast Furnace's: no cooking recipe of ours takes
     * the lump, the block of lumps or either ore (the EBF's own are blast smelting).
     */
    @GameTest(template = EMPTY)
    public static void nothingOfOursSmeltsWhatTheElectricBlastFurnaceIsFor(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        int looked = 0;
        for (ModOres.Metal metal : ModOres.METALS) {
            if (metal.smelts()) {
                continue;
            }
            for (ItemLike held : List.of(metal.raw(), metal.rawBlock(), metal.ore(), metal.deepslateOre())) {
                looked++;
                ItemStack stack = new ItemStack(held);
                for (RecipeHolder<?> recipe : helper.getLevel().getRecipeManager().getRecipes()) {
                    if (!recipe.id().getNamespace().equals(ActualGenerators.MODID)
                            || !(recipe.value() instanceof AbstractCookingRecipe)) {
                        continue;
                    }
                    for (Ingredient ingredient : recipe.value().getIngredients()) {
                        if (ingredient.test(stack)) {
                            problems.add(recipe.id() + " cooks " + name(stack.getItem()));
                        }
                    }
                }
            }
        }
        helper.assertTrue(looked > 0, "every ore of ours smelts, so this looked at nothing");
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // ------------------------------------------------------------------ helpers

    /** Every block of ours that has to be found in the ground. */
    static List<Block> inTheGround() {
        List<Block> out = new ArrayList<>();
        for (ModOres.Metal metal : ModOres.METALS) {
            out.add(metal.ore().get());
            out.add(metal.deepslateOre().get());
        }
        out.add(ModOres.ROCK_SALT.get());
        return out;
    }

    /** The blocks the ore features of a biome lay, read off the biome as the server runs it (modifiers applied). */
    static Set<Block> laidIn(Biome biome) {
        Set<Block> out = new LinkedHashSet<>();
        for (HolderSet<PlacedFeature> step : biome.getGenerationSettings().features()) {
            for (Holder<PlacedFeature> placed : step) {
                if (placed.value().feature().value().config() instanceof OreConfiguration ore) {
                    for (OreConfiguration.TargetBlockState target : ore.targetStates) {
                        out.add(target.state.getBlock());
                    }
                }
            }
        }
        return out;
    }

    /** The blocks of ours a player can dig up somewhere in the overworld: where {@code CraftingTests} starts. */
    static Set<Block> laidInTheOverworld(ServerLevel level) {
        Set<Block> out = new LinkedHashSet<>();
        level.registryAccess().registryOrThrow(Registries.BIOME).holders()
                .filter(biome -> biome.is(BiomeTags.IS_OVERWORLD))
                .forEach(biome -> out.addAll(laidIn(biome.value())));
        out.removeIf(block -> !BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ActualGenerators.MODID));
        return out;
    }

    private static ItemStack right(ModOres.Pick pick) {
        return new ItemStack(switch (pick) {
            case ANY -> Items.WOODEN_PICKAXE;
            case STONE -> Items.STONE_PICKAXE;
            case IRON -> Items.IRON_PICKAXE;
        });
    }

    /** One step below {@link #right}; below a wooden pickaxe is the hand. */
    private static ItemStack lesser(ModOres.Pick pick) {
        return switch (pick) {
            case ANY -> ItemStack.EMPTY;
            case STONE -> new ItemStack(Items.WOODEN_PICKAXE);
            case IRON -> new ItemStack(Items.STONE_PICKAXE);
        };
    }

    /** Puts the block down, breaks it as the player with the tool in hand, and takes what fell. */
    private static List<ItemStack> mine(GameTestHelper helper, ServerPlayer player, Block block, ItemStack tool) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(SPOT);
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        player.gameMode.destroyBlock(pos);
        helper.assertTrue(level.getBlockState(pos).isAir(), name(block) + " did not break");

        AABB around = new AABB(pos).inflate(2.0);
        List<ItemStack> fell = new ArrayList<>();
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, around)) {
            fell.add(entity.getItem().copy());
            entity.discard();
        }
        level.getEntitiesOfClass(ExperienceOrb.class, around).forEach(ExperienceOrb::discard);
        return fell;
    }

    /** @param one the single item that has to have fallen, or null for nothing at all */
    private static void expect(List<String> problems, Block block, String with, List<ItemStack> fell, Item one) {
        boolean right = one == null
                ? fell.isEmpty()
                : fell.size() == 1 && fell.get(0).is(one) && fell.get(0).getCount() == 1;
        if (!right) {
            problems.add(name(block) + " under " + with + " dropped " + fell.stream().map(OreTests::describe).toList()
                    + ", not " + (one == null ? "nothing" : "1 x " + name(one)));
        }
    }

    private static <T extends AbstractCookingRecipe> ItemStack cooked(ServerLevel level, RecipeType<T> furnace, Item item) {
        return level.getRecipeManager()
                .getRecipeFor(furnace, new SingleRecipeInput(new ItemStack(item)), level)
                .map(recipe -> recipe.value().getResultItem(level.registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    private static void packs(ServerLevel level, List<String> problems, Item one, TagKey<Item> ones, Block block,
                              TagKey<Item> blocks) {
        List<ItemStack> nine = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            nine.add(new ItemStack(one));
        }
        ItemStack packed = crafted(level, CraftingInput.of(3, 3, nine));
        if (!packed.is(blocks) || packed.getCount() != 1) {
            problems.add("nine " + name(one) + " make " + describe(packed) + ", not one of " + blocks.location());
        }
        CraftingInput single = CraftingInput.of(1, 1, List.of(new ItemStack(block)));
        List<ItemStack> ours = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> recipe : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (recipe.id().getNamespace().equals(ActualGenerators.MODID) && recipe.value().matches(single, level)) {
                ours.add(recipe.value().assemble(single, level.registryAccess()));
            }
        }
        if (ours.size() != 1 || !ours.getFirst().is(one) || ours.getFirst().getCount() != 9) {
            problems.add(name(block) + "'s own recipes give back "
                    + (ours.isEmpty() ? "nothing" : ours.stream().map(OreTests::describe).toList())
                    + ", not 9 x " + name(one));
        }
        ItemStack back = crafted(level, single);
        if (!back.is(ones) || back.getCount() != 9) {
            problems.add(name(block) + " gives back " + describe(back) + ", not 9 of " + ones.location());
        } else if (!back.is(one)) {
            LOGGER.info("[compat] {} gives back {}: another mod's recipe over {} is picked", name(block),
                    describe(back), blocks.location());
        }
    }

    private static ItemStack crafted(ServerLevel level, CraftingInput input) {
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    private static ResourceLocation name(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block);
    }

    private static ResourceLocation name(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    private static String describe(ItemStack stack) {
        return stack.isEmpty() ? "nothing" : stack.getCount() + " x " + name(stack.getItem());
    }
}
