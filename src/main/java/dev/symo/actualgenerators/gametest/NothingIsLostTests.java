package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.machine.Remainders;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.storage.KeepsContents;
import dev.symo.actualgenerators.world.LaidByAMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** No item is ever lost: the ways an item, or what is in or on it, was gone without anybody having used it. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class NothingIsLostTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final BlockPos AT = new BlockPos(2, 1, 2);
    private static final Component NAME = Component.literal("Kept");

    private NothingIsLostTests() {
    }

    /** Each block that takes its contents along, as the item of one that holds something. */
    private static Map<Item, ItemStack> full(GameTestHelper helper) {
        Map<Item, ItemStack> full = new LinkedHashMap<>();
        StoreRigs.crate(helper, AT, new ItemStack(Items.DIAMOND), 64);
        full.put(ModItems.CRATE.get(), item(helper));
        StoreRigs.rack(helper, AT, 0);
        full.put(ModItems.FLUX_RACK.get(), item(helper));
        ItemStack tank = new ItemStack(ModBlocks.STRATUM_TANK.get());
        tank.set(ModDataComponents.FLUID_LAYERS.get(), List.of(new FluidLayer(new FluidStack(Fluids.LAVA, 1), 5_000)));
        full.put(tank.getItem(), tank);
        helper.setBlock(AT, Blocks.AIR);
        for (Map.Entry<Item, ItemStack> each : full.entrySet()) {
            helper.assertTrue(each.getValue().is(each.getKey()) && KeepsContents.holds(each.getValue()), "the rig: a full " + each.getKey());
        }
        return full;
    }

    private static ItemStack item(GameTestHelper helper) {
        return MultiblockControllerBlockEntity.asItem(helper.getBlockState(AT), helper.getBlockEntity(AT));
    }

    /** A full Crate was crafted into a Depot, and the items in it were gone. */
    @GameTest(template = PLATFORM)
    public static void noRecipeOfOursEatsAFullStore(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Map<Item, ItemStack> full = full(helper);
        List<String> wrong = new ArrayList<>();
        int looked = 0;
        for (RecipeHolder<CraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!holder.id().getNamespace().equals(ActualGenerators.MODID)) {
                continue;
            }
            CraftingInput empties = CraftingTests.gridFor(holder.value(), stack -> stack);
            if (empties == null || empties.items().stream().noneMatch(stack -> full.containsKey(stack.getItem()))) {
                continue;
            }
            looked++;
            helper.assertTrue(holder.value().matches(empties, level), "the rig: " + holder.id() + " takes empty ones");
            CraftingInput grid = CraftingTests.gridFor(holder.value(), stack -> full.getOrDefault(stack.getItem(), stack).copyWithCount(1));
            if (holder.value().matches(grid, level) && !KeepsContents.holds(holder.value().assemble(grid, level.registryAccess()))) {
                wrong.add(holder.id().getPath());
            }
        }
        helper.assertTrue(looked > 0, "the rig: no recipe of ours takes a store's block");
        helper.assertTrue(wrong.isEmpty(), "what was in a full one is gone with the recipes " + wrong);
        helper.succeed();
    }

    /** On the ground a full one outlasts what burns an empty one. */
    @GameTest(template = PLATFORM)
    public static void aFullStoreOnTheGroundOutlastsLava(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        for (ItemStack full : full(helper).values()) {
            for (DamageSource source : List.of(level.damageSources().lava(), level.damageSources().inFire(), level.damageSources().explosion(null, null))) {
                for (boolean holds : new boolean[]{true, false}) {
                    Vec3 at = helper.absoluteVec(new Vec3(2.5, 2, 2.5));
                    ItemEntity lying = new ItemEntity(level, at.x, at.y, at.z, holds ? full.copy() : new ItemStack(full.getItem()));
                    lying.hurt(source, 100);
                    if (lying.isRemoved() == holds) {
                        wrong.add((holds ? "a full " : "an empty ") + full.getItem() + (holds ? " is destroyed by " : " outlasts ") + source.getMsgId());
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** Nor does the ground take it after five minutes, as it takes an empty one. Mutation: no life of its own for a full one. */
    @GameTest(template = PLATFORM)
    public static void aFullStoreOnTheGroundIsThereAfterFiveMinutes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        for (ItemStack full : full(helper).values()) {
            for (boolean holds : new boolean[]{true, false}) {
                Vec3 at = helper.absoluteVec(new Vec3(2.5, 2, 2.5));
                ItemEntity lying = new ItemEntity(level, at.x, at.y, at.z, holds ? full.copy() : new ItemStack(full.getItem()));
                CompoundTag old = lying.saveWithoutId(new CompoundTag());
                old.putShort("Age", (short) (5 * 60 * 20 - 1));
                lying.load(old);
                lying.tick();
                lying.tick();
                if (lying.isRemoved() == holds) {
                    wrong.add((holds ? "a full " : "an empty ") + full.getItem() + (holds ? " is gone" : " still lies there"));
                }
                lying.discard();
            }
        }
        helper.assertTrue(wrong.isEmpty(), "after five minutes: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** An anvil's name stays on a block that is set and broken, as it does on the game's chests and furnaces. */
    @GameTest(template = PLATFORM)
    public static void aBlockKeepsTheNameItWasGiven(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        Set<String> wrong = new TreeSet<>();
        int looked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ActualGenerators.MODID) || !(block instanceof EntityBlock)
                    || !(block.asItem() instanceof BlockItem) || block == ModBlocks.LOGIC_PAD.get()) {
                continue;
            }
            looked++;
            ItemStack named = new ItemStack(block);
            named.set(DataComponents.CUSTOM_NAME, NAME);
            level.setBlock(at, block.defaultBlockState(), 2);
            BlockEntity entity = level.getBlockEntity(at);
            entity.applyComponentsFromItemStack(named);
            List<ItemStack> drops = Block.getDrops(block.defaultBlockState(), level, at, entity);
            if (drops.stream().noneMatch(stack -> stack.is(block.asItem()) && NAME.equals(stack.get(DataComponents.CUSTOM_NAME)))) {
                wrong.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
            }
        }
        helper.setBlock(AT, Blocks.AIR);
        helper.assertTrue(looked > 40, "the rig: blocks looked at: " + looked);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " blocks forget the name an anvil gave them: " + wrong);
        helper.succeed();
    }

    /** The Tuning Drill mines as a pickaxe, and gets from an Amethyst Cluster what a pickaxe gets. */
    @GameTest(template = PLATFORM)
    public static void aDrillGetsAWholeAmethystCluster(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Integer> shards = new ArrayList<>();
        for (Item tool : List.of(Items.DIAMOND_PICKAXE, ModItems.TUNING_DRILL.get())) {
            shards.add(Block.getDrops(Blocks.AMETHYST_CLUSTER.defaultBlockState(), level, helper.absolutePos(AT), null, null, new ItemStack(tool))
                    .stream().mapToInt(ItemStack::getCount).sum());
        }
        helper.assertValueEqual(shards, List.of(4, 4), "Amethyst Shards with a pickaxe and with the Tuning Drill");
        helper.succeed();
    }

    /** Water washed a lying Drill Pipe away: a fluid goes into every block that does not say it stands in the way. */
    @GameTest(template = EMPTY)
    public static void noFluidWashesABlockOfOursAway(GameTestHelper helper) {
        Set<String> wrong = new TreeSet<>();
        int looked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ActualGenerators.MODID)
                    || block instanceof LiquidBlock || block instanceof LiquidBlockContainer) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                looked++;
                if (!state.blocksMotion()) {
                    wrong.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
                }
            }
        }
        helper.assertTrue(looked > 100 && wrong.isEmpty(), "washed away by a fluid, of " + looked + " states: " + wrong);
        helper.succeed();
    }

    /** The Annihilation Furnace gives nothing back, so it burns nothing that a hand would have something left of. */
    @GameTest(template = EMPTY)
    public static void theAnnihilationFurnaceBurnsNoContainer(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int burned = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (AnnihilationFurnaceBlockEntity.energyFor(stack) > 0) {
                burned++;
                if (stack.hasCraftingRemainingItem() || !LaidByAMachine.leavesBehind(stack).isEmpty()) {
                    wrong.add(BuiltInRegistries.ITEM.getKey(item).toString());
                }
            }
        }
        helper.assertTrue(burned > 500 && wrong.isEmpty(), "burned with their container, of " + burned + ": " + wrong);
        helper.succeed();
    }

    /** A bucketful leaves its bucket, a potion its bottle, a stone nothing. */
    @GameTest(template = EMPTY)
    public static void whatIsUsedUpLeavesItsContainer(GameTestHelper helper) {
        helper.assertTrue(ItemStack.matches(Remainders.of(new ItemStack(Items.LAVA_BUCKET)), new ItemStack(Items.BUCKET)), "of a Lava Bucket a Bucket");
        helper.assertTrue(ItemStack.matches(Remainders.of(new ItemStack(Items.HONEY_BOTTLE, 3)), new ItemStack(Items.GLASS_BOTTLE, 3)),
                "of three Honey Bottles three Glass Bottles");
        helper.assertTrue(Remainders.of(new ItemStack(Items.STONE, 64)).isEmpty() && Remainders.of(ItemStack.EMPTY).isEmpty(), "of a stone nothing");
        helper.succeed();
    }
}
